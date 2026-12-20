package com.example.inspectrack.presentation.inspector

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.inspeccionCompletada
import com.example.inspectrack.domain.model.paradaActual
import com.example.inspectrack.domain.model.puedeRegistrarEnRuta
import com.example.inspectrack.domain.model.rutaArmadaPorSupervisor
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.usecase.MarcarClienteAusenteUseCase
import com.example.inspectrack.domain.usecase.VerHistorialUseCase
import com.example.inspectrack.presentation.ErrorTipo
import com.example.inspectrack.presentation.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Cómo queda este trabajo en la ruta del inspector.
 * @param numero su número en la ruta (null si no está en la ruta).
 * @param deSupervisor la ruta la armó el supervisor: es obligatoria.
 * @param puedeRegistrar false si la ruta del supervisor le pide pasar antes por [paradaActual].
 * @param clienteAusenteFecha cuándo marcó que el cliente no estaba (null si no lo marcó).
 */
data class RutaDetalle(
    val numero: Int? = null,
    val deSupervisor: Boolean = false,
    val puedeRegistrar: Boolean = true,
    val paradaActual: Trabajo? = null,
    val clienteAusenteFecha: Instant? = null
)

/** Adónde ir después de marcar "Cliente ausente". */
sealed interface DestinoTrasAusente {
    /** La siguiente parada de la ruta. */
    data class Parada(val trabajoId: String) : DestinoTrasAusente
    /** No quedan paradas (o el trabajo no estaba en una ruta): volver a la lista. */
    data object Lista : DestinoTrasAusente
}

data class DetalleUiData(
    val trabajo: Trabajo,
    val resultadoAnterior: Resultado? = null,
    val resultadoActual: Resultado? = null
)

class DetalleViewModel(
    private val trabajoId: String,
    private val trabajoRepository: TrabajoRepository,
    private val verHistorialUseCase: VerHistorialUseCase,
    private val resultadoRepository: ResultadoRepository,
    private val conectividadRepository: ConectividadRepository,
    private val authRepository: AuthRepository? = null,
    private val marcarClienteAusenteUseCase: MarcarClienteAusenteUseCase? = null
) : ViewModel() {

    private val _ruta = MutableStateFlow(RutaDetalle())
    val ruta: StateFlow<RutaDetalle> = _ruta.asStateFlow()

    /** Error de "Cliente ausente" (se muestra una vez y se limpia). */
    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    /** Se emite una vez después de marcar "Cliente ausente"; la pantalla navega y llama a [destinoAtendido]. */
    private val _destino = MutableStateFlow<DestinoTrasAusente?>(null)
    val destino: StateFlow<DestinoTrasAusente?> = _destino.asStateFlow()

    /** Últimos pendientes del inspector (para calcular la siguiente parada). */
    private var pendientes: List<Trabajo> = emptyList()

    /** "Cliente ausente" solo existe para el inspector (con los casos de uso que lo permiten). */
    val permiteClienteAusente: Boolean = marcarClienteAusenteUseCase != null

    private val _uiState = MutableStateFlow<UiState<DetalleUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<DetalleUiData>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    init {
        observarConectividad()
        observarRuta()
        cargarDetalle()
    }

    /**
     * Escucha en vivo los pendientes del inspector: así se sabe si la ruta del supervisor le deja
     * registrar este trabajo, y la marca de "Cliente ausente" se ve apenas se toca.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observarRuta() {
        val auth = authRepository ?: return
        auth.usuarioActual
            .filterNotNull()
            .map { it.id }
            .distinctUntilChanged()
            .flatMapLatest { inspectorId -> trabajoRepository.observarDelInspector(inspectorId) }
            .onEach { trabajos ->
                val pendientes = trabajos.filter { it.estado == EstadoTrabajo.PENDIENTE }
                this.pendientes = pendientes
                val este = pendientes.find { it.id == trabajoId }
                _ruta.value = if (este == null) {
                    RutaDetalle()
                } else {
                    val actual = pendientes.paradaActual()
                    RutaDetalle(
                        numero = este.ordenRuta,
                        deSupervisor = pendientes.rutaArmadaPorSupervisor(),
                        puedeRegistrar = puedeRegistrarEnRuta(este, pendientes),
                        paradaActual = actual,
                        clienteAusenteFecha = este.clienteAusenteFecha
                    )
                }
            }
            // Si falla la escucha, no se bloquea nada: el detalle ya muestra su propio error.
            .catch { _ruta.value = RutaDetalle() }
            .launchIn(viewModelScope)
    }

    fun marcarClienteAusente(ausente: Boolean) {
        val marcar = marcarClienteAusenteUseCase ?: return
        viewModelScope.launch {
            val ahora = Instant.now()
            marcar(trabajoId, ausente, ahora)
                .onSuccess { if (ausente) _destino.value = siguienteDestino(ahora) }
                .onFailure { _mensaje.value = it.message ?: "No se pudo marcar el cliente ausente." }
        }
    }

    /**
     * Con la marca puesta, la siguiente parada de la ruta (la de menor número sin cliente ausente,
     * de la ruta del supervisor o de la propia). Si no queda ninguna, la lista.
     */
    private fun siguienteDestino(ahora: Instant): DestinoTrasAusente {
        val marcados = pendientes.map { if (it.id == trabajoId) it.copy(clienteAusenteFecha = ahora) else it }
        val este = marcados.find { it.id == trabajoId }
        if (este?.ordenRuta == null) return DestinoTrasAusente.Lista
        val siguiente = marcados
            .filter { it.ordenRuta != null && it.clienteAusenteFecha == null }
            .minByOrNull { it.ordenRuta!! }
        return siguiente?.let { DestinoTrasAusente.Parada(it.id) } ?: DestinoTrasAusente.Lista
    }

    fun destinoAtendido() {
        _destino.value = null
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    private fun observarConectividad() {
        conectividadRepository.enLinea
            .onEach { enLinea ->
                _sinConexion.value = !enLinea
            }.launchIn(viewModelScope)
    }

    private var cargaJob: Job? = null

    fun cargarDetalle() {
        cargaJob?.cancel()
        cargaJob = viewModelScope.launch {
            _uiState.value = UiState.Loading
            val trabajo = trabajoRepository.obtener(trabajoId)
            if (trabajo == null) {
                // Sin conexión, null casi siempre es que el trabajo nunca se guardó en el celular.
                val enLinea = conectividadRepository.enLinea.first()
                _uiState.value = if (enLinea) {
                    UiState.Error("No se encontró el trabajo.")
                } else {
                    UiState.Error(
                        mensaje = "Este trabajo todavía no está guardado en el celular. " +
                            "Necesitás conexión a Internet para verlo.",
                        tipo = ErrorTipo.SIN_CONEXION
                    )
                }
                return@launch
            }

            val datos = DetalleUiData(
                trabajo = trabajo,
                resultadoAnterior = verHistorialUseCase(trabajo)
            )

            if (trabajo.estado.inspeccionCompletada) {
                // Se sigue escuchando: cuando terminan de subir las fotos, el chip pasa solo de
                // "Pendiente de sincronizar" a "Sincronizado".
                resultadoRepository.observarPorTrabajo(trabajo.id).collect { resultado ->
                    _uiState.value = UiState.Content(datos.copy(resultadoActual = resultado))
                }
            } else {
                _uiState.value = UiState.Content(datos)
            }
        }
    }
}
