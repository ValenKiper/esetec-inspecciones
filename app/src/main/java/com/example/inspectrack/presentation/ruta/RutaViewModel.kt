package com.example.inspectrack.presentation.ruta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.rutaArmadaPorSupervisor
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.usecase.ArmarRutaUseCase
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pantalla "Armar ruta".
 * @param pendientes trabajos pendientes del inspector (con y sin ubicación).
 * @param borrador ids en el orden de visita que se está armando (el primero es la parada 1).
 * @param soloLectura el inspector está viendo una ruta que armó su supervisor: no la puede cambiar.
 * @param autorGuardado quién armó la ruta que está guardada (null si no hay ruta guardada).
 * @param hayCambios el borrador es distinto de la ruta guardada.
 */
data class RutaUiData(
    val pendientes: List<Trabajo>,
    val borrador: List<String>,
    val soloLectura: Boolean,
    val autorGuardado: AutorRuta?,
    val hayCambios: Boolean
) {
    /** Número de parada de cada trabajo del borrador. */
    val numeroDe: Map<String, Int> = borrador.withIndex().associate { (i, id) -> id to i + 1 }
    val enRuta: List<Trabajo> = borrador.mapNotNull { id -> pendientes.find { it.id == id } }
    val fueraDeRuta: List<Trabajo> = pendientes.filter { it.id !in numeroDe }.sortedBy { it.vencimiento }
}

sealed interface EstadoGuardado {
    data object Inactivo : EstadoGuardado
    data object Guardando : EstadoGuardado
}

/**
 * Arma la ruta de un inspector: la usa el propio inspector ([inspectorId] null = el usuario actual)
 * y el supervisor, para cualquier inspector (no es obligatorio armarla).
 */
class RutaViewModel(
    private val inspectorId: String?,
    private val autor: AutorRuta,
    private val trabajoRepository: TrabajoRepository,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository,
    private val armarRutaUseCase: ArmarRutaUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<RutaUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<RutaUiData>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    /** Nombre del inspector para el título (solo cuando la arma el supervisor). */
    private val _nombreInspector = MutableStateFlow<String?>(null)
    val nombreInspector: StateFlow<String?> = _nombreInspector.asStateFlow()

    private val _estadoGuardado = MutableStateFlow<EstadoGuardado>(EstadoGuardado.Inactivo)
    val estadoGuardado: StateFlow<EstadoGuardado> = _estadoGuardado.asStateFlow()

    /** Mensaje para el Snackbar ("Ruta guardada" o un error). Se muestra una vez y se limpia. */
    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    val esSupervisor: Boolean = autor == AutorRuta.SUPERVISOR

    /** null hasta la primera carga: entonces se copia la ruta guardada. */
    private val borrador = MutableStateFlow<List<String>?>(null)
    private var ultimosPendientes: List<Trabajo> = emptyList()
    private var cargaJob: Job? = null

    init {
        conectividadRepository.enLinea
            .onEach { _sinConexion.value = !it }
            .launchIn(viewModelScope)
        if (inspectorId != null) {
            authRepository.observarInspectores()
                .map { lista -> lista.find { it.id == inspectorId }?.nombre }
                .onEach { _nombreInspector.value = it }
                .catch { }
                .launchIn(viewModelScope)
        }
        cargar()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun idInspector(): Flow<String> =
        if (inspectorId != null) flowOf(inspectorId)
        else authRepository.usuarioActual.filterNotNull().map { it.id }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun cargar() {
        cargaJob?.cancel()
        val pendientes = idInspector().flatMapLatest { id ->
            trabajoRepository.observarDelInspector(id).map { trabajos ->
                trabajos.filter { it.inspectorId == id && it.estado == EstadoTrabajo.PENDIENTE }
            }
        }
        cargaJob = combine(pendientes, borrador) { lista, actual -> lista to actual }
            .onEach { (lista, actual) ->
                ultimosPendientes = lista
                val guardada = rutaGuardada(lista)
                val soloLectura = autor == AutorRuta.INSPECTOR && lista.rutaArmadaPorSupervisor()
                if ((actual == null || soloLectura) && actual != guardada) {
                    // Primera carga (o ruta del supervisor, que el inspector solo mira): la guardada.
                    // Al cambiar el borrador, combine vuelve a emitir y se arma la pantalla.
                    borrador.value = guardada
                    return@onEach
                }
                if (actual == null) return@onEach
                // Si un trabajo dejó de estar pendiente (se registró o se reasignó), sale del borrador.
                val ids = lista.map { it.id }.toSet()
                val limpio = actual.filter { it in ids }
                if (limpio != actual) {
                    borrador.value = limpio
                    return@onEach
                }
                _uiState.value = if (lista.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Content(
                        RutaUiData(
                            pendientes = lista,
                            borrador = actual,
                            soloLectura = soloLectura,
                            autorGuardado = lista.firstOrNull { it.ordenRuta != null }?.rutaDefinidaPor,
                            hayCambios = actual != guardada
                        )
                    )
                }
            }
            .catch { e -> _uiState.value = errorDeCarga(e, "No se pudieron cargar los trabajos.") }
            .launchIn(viewModelScope)
    }

    private fun rutaGuardada(pendientes: List<Trabajo>): List<String> =
        pendientes.filter { it.ordenRuta != null }.sortedBy { it.ordenRuta }.map { it.id }

    private fun editable(): Boolean {
        val datos = (_uiState.value as? UiState.Content)?.data ?: return false
        return !datos.soloLectura && _estadoGuardado.value == EstadoGuardado.Inactivo
    }

    /** Si el trabajo no está en la ruta, pasa a ser la próxima parada; si está, sale (y se renumera). */
    fun tocarTrabajo(trabajoId: String) {
        if (!editable()) return
        borrador.update { actual ->
            val lista = actual.orEmpty()
            if (trabajoId in lista) lista - trabajoId else lista + trabajoId
        }
    }

    /** Mueve una parada un lugar antes (-1) o después (+1). */
    fun mover(trabajoId: String, delta: Int) {
        if (!editable()) return
        borrador.update { actual ->
            val lista = actual.orEmpty().toMutableList()
            val i = lista.indexOf(trabajoId)
            val j = i + delta
            if (i < 0 || j !in lista.indices) return@update actual
            lista.add(j, lista.removeAt(i))
            lista
        }
    }

    fun deshacerUltimo() {
        if (!editable()) return
        borrador.update { it.orEmpty().dropLast(1) }
    }

    fun limpiar() {
        if (!editable()) return
        borrador.value = emptyList()
    }

    /** Vuelve a la ruta guardada, descartando los cambios. */
    fun descartarCambios() {
        borrador.value = rutaGuardada(ultimosPendientes)
    }

    fun guardar() {
        if (!editable()) return
        val orden = borrador.value.orEmpty()
        viewModelScope.launch {
            _estadoGuardado.value = EstadoGuardado.Guardando
            val id = inspectorId ?: authRepository.usuarioActual.first()?.id
            val resultado = if (id == null) {
                Result.failure(IllegalStateException("No se encontró tu usuario. Volvé a iniciar sesión."))
            } else {
                armarRutaUseCase(id, orden, autor)
            }
            resultado
                .onSuccess {
                    _mensaje.value = when {
                        orden.isEmpty() -> "Ruta borrada"
                        _sinConexion.value -> "Ruta guardada. Se va a enviar cuando vuelva la conexión."
                        else -> "Ruta guardada"
                    }
                }
                .onFailure { _mensaje.value = it.message ?: "No se pudo guardar la ruta." }
            _estadoGuardado.value = EstadoGuardado.Inactivo
        }
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    fun reintentar() {
        _uiState.value = UiState.Loading
        cargar()
    }
}
