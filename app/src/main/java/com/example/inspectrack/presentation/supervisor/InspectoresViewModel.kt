package com.example.inspectrack.presentation.supervisor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.inspeccionCompletada
import com.example.inspectrack.domain.model.ordenadosPorRuta
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.errorDeCarga
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.text.Normalizer
import java.time.Instant

/** Un inspector con el resumen de sus trabajos pendientes. */
data class ResumenInspector(
    val inspector: Usuario,
    val pendientes: Int,
    val vencidos: Int,
    val porVencer: Int,
    /** Quién armó su ruta actual (null = sin ruta). */
    val ruta: AutorRuta?
)

/** Pantalla "Inspectores" del supervisor: buscar un inspector y entrar a sus trabajos. */
class InspectoresViewModel(
    private val trabajoRepository: TrabajoRepository,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<ResumenInspector>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<ResumenInspector>>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    private val _busqueda = MutableStateFlow("")
    val busqueda: StateFlow<String> = _busqueda.asStateFlow()

    private var cargaJob: Job? = null

    init {
        conectividadRepository.enLinea
            .onEach { _sinConexion.value = !it }
            .launchIn(viewModelScope)
        cargar()
    }

    fun buscar(texto: String) {
        _busqueda.value = texto
    }

    fun reintentar() {
        _uiState.value = UiState.Loading
        cargar()
    }

    private fun cargar() {
        cargaJob?.cancel()
        cargaJob = combine(
            authRepository.observarInspectores(),
            trabajoRepository.observarTodos(),
            _busqueda
        ) { inspectores, trabajos, busqueda ->
            val ahora = Instant.now()
            val pendientesPorInspector = trabajos
                .filter { it.estado == EstadoTrabajo.PENDIENTE }
                .groupBy { it.inspectorId }
            val clave = normalizar(busqueda)
            val lista = inspectores
                .filter { clave.isBlank() || normalizar(it.nombre).contains(clave) }
                .map { inspector ->
                    val suyos = pendientesPorInspector[inspector.id].orEmpty()
                    ResumenInspector(
                        inspector = inspector,
                        pendientes = suyos.size,
                        vencidos = suyos.count { it.urgencia(ahora) == Urgencia.VENCIDO },
                        porVencer = suyos.count { it.urgencia(ahora) == Urgencia.VENCE_PRONTO },
                        ruta = suyos.firstOrNull { it.ordenRuta != null }?.rutaDefinidaPor
                    )
                }
                .sortedBy { normalizar(it.inspector.nombre) }
            if (lista.isEmpty()) UiState.Empty else UiState.Content(lista)
        }
            .onEach { _uiState.value = it }
            .catch { e -> _uiState.value = errorDeCarga(e, "No se pudieron cargar los inspectores.") }
            .launchIn(viewModelScope)
    }
}

/** Para buscar sin importar mayúsculas ni acentos ("perez" encuentra "Pérez"). */
internal fun normalizar(texto: String): String =
    Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD)
        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")

data class TrabajosInspectorUiData(
    val pendientes: List<Trabajo>,
    val completados: List<Trabajo>
)

/** Trabajos asignados a un inspector, para que el supervisor los vea y, si quiere, le arme la ruta. */
class TrabajosInspectorViewModel(
    val inspectorId: String,
    private val trabajoRepository: TrabajoRepository,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<TrabajosInspectorUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<TrabajosInspectorUiData>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    private val _nombre = MutableStateFlow<String?>(null)
    val nombre: StateFlow<String?> = _nombre.asStateFlow()

    private val _tab = MutableStateFlow(0) // 0: Pendientes, 1: Completados
    val tab: StateFlow<Int> = _tab.asStateFlow()

    private var cargaJob: Job? = null

    init {
        conectividadRepository.enLinea
            .onEach { _sinConexion.value = !it }
            .launchIn(viewModelScope)
        authRepository.observarInspectores()
            .onEach { lista -> _nombre.value = lista.find { it.id == inspectorId }?.nombre }
            .catch { }
            .launchIn(viewModelScope)
        cargar()
    }

    fun seleccionarTab(index: Int) {
        _tab.value = index
    }

    fun reintentar() {
        _uiState.value = UiState.Loading
        cargar()
    }

    private fun cargar() {
        cargaJob?.cancel()
        cargaJob = trabajoRepository.observarDelInspector(inspectorId)
            .onEach { trabajos ->
                val suyos = trabajos.filter { it.inspectorId == inspectorId }
                _uiState.value = if (suyos.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Content(
                        TrabajosInspectorUiData(
                            pendientes = suyos.filter { it.estado == EstadoTrabajo.PENDIENTE }.ordenadosPorRuta(),
                            completados = suyos.filter { it.estado.inspeccionCompletada }
                                .sortedByDescending { it.fechaCompletado ?: it.vencimiento }
                        )
                    )
                }
            }
            .catch { e -> _uiState.value = errorDeCarga(e, "No se pudieron cargar los trabajos del inspector.") }
            .launchIn(viewModelScope)
    }
}
