package com.example.inspectrack.presentation.supervisor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.usecase.AnularTrabajoUseCase
import com.example.inspectrack.domain.usecase.CambiarDibujanteUseCase
import com.example.inspectrack.domain.usecase.CambiarImportanciaUseCase
import com.example.inspectrack.domain.usecase.CancelarDerivacionUseCase
import com.example.inspectrack.domain.usecase.DerivarADibujoUseCase
import com.example.inspectrack.domain.usecase.ReasignarTrabajoUseCase
import com.example.inspectrack.domain.usecase.VerHistorialUseCase
import com.example.inspectrack.presentation.ErrorTipo
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.errorDeCarga
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

data class DetalleSupervisor(
    val trabajo: Trabajo,
    /** Nombre del inspector asignado, o "Sin asignar". */
    val inspectorNombre: String,
    /** Resultado del inspector (veredicto, observaciones, quién lo hizo y fotos). */
    val resultado: Resultado? = null,
    /** true cuando ya se terminó de buscar el resultado: distingue "cargando" de "no hay". */
    val resultadoBuscado: Boolean = false,
    /** Resultado del PIT de origen, si el trabajo tiene uno. */
    val inspeccionAnterior: Resultado? = null,
    val anteriorBuscada: Boolean = false
)

/** Algo que se está buscando: [listo] en false mientras no se sabe si [valor] existe. */
private data class Buscado<T>(val valor: T?, val listo: Boolean)

/**
 * Detalle de un trabajo para el supervisor: los datos completos, el resultado del inspector, la
 * inspección anterior del PIT de origen y la derivación a dibujo, con las mismas acciones que la
 * tarjeta del Panel. Todo en vivo: al derivar, cambiar o cancelar, la pantalla se actualiza sola.
 */
class SupervisorDetalleViewModel(
    private val trabajoId: String,
    private val trabajoRepository: TrabajoRepository,
    private val resultadoRepository: ResultadoRepository,
    private val verHistorialUseCase: VerHistorialUseCase,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository,
    private val derivarADibujoUseCase: DerivarADibujoUseCase,
    private val cambiarDibujanteUseCase: CambiarDibujanteUseCase,
    private val cancelarDerivacionUseCase: CancelarDerivacionUseCase,
    private val reasignarTrabajoUseCase: ReasignarTrabajoUseCase,
    private val anularTrabajoUseCase: AnularTrabajoUseCase,
    private val cambiarImportanciaUseCase: CambiarImportanciaUseCase? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<DetalleSupervisor>>(UiState.Loading)
    val uiState: StateFlow<UiState<DetalleSupervisor>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    /** Dibujantes de la zona del supervisor, para derivar o cambiar de dibujante. */
    private val _listaDibujantes = MutableStateFlow<List<Usuario>>(emptyList())
    val listaDibujantes: StateFlow<List<Usuario>> = _listaDibujantes.asStateFlow()

    /** Inspectores, para reasignar un trabajo pendiente. */
    private val _listaInspectores = MutableStateFlow<List<Usuario>>(emptyList())
    val listaInspectores: StateFlow<List<Usuario>> = _listaInspectores.asStateFlow()

    /** true cuando el trabajo se anuló: la pantalla vuelve al Panel. */
    private val _anulado = MutableStateFlow(false)
    val anulado: StateFlow<Boolean> = _anulado.asStateFlow()

    /** Aviso o error de la última acción (se muestra una vez y se limpia). */
    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private var cargaJob: Job? = null

    init {
        observarConectividadYDibujantes()
        cargar()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observarConectividadYDibujantes() {
        conectividadRepository.enLinea
            .onEach { _sinConexion.value = !it }
            .launchIn(viewModelScope)

        authRepository.usuarioActual
            .map { it?.zona }
            .distinctUntilChanged()
            .flatMapLatest { zona -> if (zona == null) flowOf(emptyList()) else authRepository.observarDibujantes(zona) }
            .catch { emit(emptyList()) }
            .onEach { _listaDibujantes.value = it }
            .launchIn(viewModelScope)

        authRepository.observarInspectores()
            .catch { emit(emptyList()) }
            .onEach { _listaInspectores.value = it }
            .launchIn(viewModelScope)
    }

    /** Escucha el trabajo y su resultado. Si la lectura falla, muestra el error con "Reintentar". */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun cargar() {
        cargaJob?.cancel()
        _uiState.value = UiState.Loading

        val trabajo = trabajoRepository.observar(trabajoId)

        // Se sigue escuchando: las fotos pueden terminar de subirse mientras está abierto, y el
        // resultado aparece solo si el inspector lo registra en ese momento.
        val resultado: Flow<Buscado<Resultado>> = resultadoRepository.observarPorTrabajo(trabajoId)
            .map { Buscado(it, listo = true) }
            .onStart { emit(Buscado(null, listo = false)) }

        // El PIT de origen no cambia: se busca una sola vez y no con cada cambio del trabajo.
        val anterior: Flow<Buscado<Resultado>> = trabajo
            .distinctUntilChangedBy { it?.pitOrigen }
            .flatMapLatest { t ->
                if (t?.pitOrigen == null) {
                    flowOf(Buscado(null, listo = true))
                } else {
                    flow {
                        emit(Buscado(null, listo = false))
                        emit(Buscado(verHistorialUseCase(t), listo = true))
                    }
                }
            }

        // Sin la lista de inspectores igual se puede mostrar el detalle (con el nombre del resultado).
        val inspectores = authRepository.observarInspectores()
            .onStart { emit(emptyList()) }
            .catch { emit(emptyList()) }

        cargaJob = combine(
            trabajo,
            resultado,
            anterior,
            inspectores,
            conectividadRepository.enLinea
        ) { t, r, a, insp, enLinea ->
            if (t == null) {
                trabajoNoEncontrado(enLinea)
            } else {
                UiState.Content(
                    DetalleSupervisor(
                        trabajo = t,
                        inspectorNombre = nombreInspector(t, r.valor, insp),
                        resultado = r.valor?.conNombre(insp),
                        resultadoBuscado = r.listo,
                        inspeccionAnterior = a.valor?.conNombre(insp),
                        anteriorBuscada = a.listo
                    )
                )
            }
        }
            .catch { e -> emit(errorDeCarga(e, "No se pudo cargar el trabajo.")) }
            .onEach { _uiState.value = it }
            .launchIn(viewModelScope)
    }

    fun derivarADibujo(dibujante: Usuario) {
        viewModelScope.launch {
            derivarADibujoUseCase(trabajoId, dibujante)
                .onFailure { _mensaje.value = it.message ?: "No se pudo derivar el trabajo." }
        }
    }

    fun cambiarDibujante(dibujante: Usuario) {
        viewModelScope.launch {
            cambiarDibujanteUseCase(trabajoId, dibujante)
                .onFailure { _mensaje.value = it.message ?: "No se pudo cambiar el dibujante." }
        }
    }

    fun cancelarDerivacion() {
        viewModelScope.launch {
            cancelarDerivacionUseCase(trabajoId)
                .onFailure { _mensaje.value = it.message ?: "No se pudo cancelar la derivación." }
        }
    }

    fun reasignar(inspector: Usuario) {
        viewModelScope.launch {
            reasignarTrabajoUseCase(trabajoId, inspector)
                .onSuccess { _mensaje.value = "Trabajo reasignado a ${inspector.nombre}." }
                .onFailure { _mensaje.value = it.message ?: "No se pudo reasignar el trabajo." }
        }
    }

    fun cambiarImportancia(importancia: Importancia) {
        val cambiar = cambiarImportanciaUseCase ?: return
        viewModelScope.launch {
            cambiar(trabajoId, importancia)
                .onFailure { _mensaje.value = it.message ?: "No se pudo cambiar la importancia." }
        }
    }

    fun anular() {
        viewModelScope.launch {
            anularTrabajoUseCase(trabajoId)
                .onSuccess {
                    // Deja de escuchar el trabajo: borrado, mostraría "No se encontró el trabajo".
                    cargaJob?.cancel()
                    _anulado.value = true
                }
                .onFailure { _mensaje.value = it.message ?: "No se pudo anular el trabajo." }
        }
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    private fun trabajoNoEncontrado(enLinea: Boolean): UiState.Error =
        if (enLinea) {
            UiState.Error("No se encontró el trabajo. Puede que lo hayan borrado.")
        } else {
            // Sin conexión, casi siempre es que el trabajo nunca se guardó en el celular.
            UiState.Error(
                mensaje = "Este trabajo todavía no está guardado en el celular. " +
                    "Necesitás conexión a Internet para verlo.",
                tipo = ErrorTipo.SIN_CONEXION
            )
        }

    private fun nombreInspector(trabajo: Trabajo, resultado: Resultado?, inspectores: List<Usuario>): String {
        val id = trabajo.inspectorId ?: return "Sin asignar"
        return inspectores.find { it.id == id }?.nombre
            ?: resultado?.takeIf { it.inspectorId == id }?.inspectorNombre
            ?: id
    }

    /** Resultados viejos pueden no tener guardado el nombre de quien inspeccionó: se busca por id. */
    private fun Resultado.conNombre(inspectores: List<Usuario>): Resultado =
        if (inspectorNombre != null) this
        else copy(inspectorNombre = inspectores.find { it.id == inspectorId }?.nombre)
}
