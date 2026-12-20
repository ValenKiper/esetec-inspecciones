package com.example.inspectrack.presentation.inspector

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.rutaArmadaPorSupervisor
import com.example.inspectrack.domain.model.tieneRuta
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.usecase.ObtenerTrabajosCompletadosUseCase
import com.example.inspectrack.domain.usecase.ObtenerTrabajosPriorizadosUseCase
import com.example.inspectrack.presentation.PrimerIngresoSinConexion
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.errorDeCarga
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Tarjeta de la Lista. [resultado] solo se usa en la pestaña "Completados". */
enum class OrdenLista { VENCIMIENTO, RUTA_PROPIA, RUTA_SUPERVISOR }

data class ItemLista(
    val trabajo: Trabajo,
    val resultado: Resultado? = null
)

class ListaViewModel(
    private val obtenerTrabajosPriorizadosUseCase: ObtenerTrabajosPriorizadosUseCase,
    private val obtenerTrabajosCompletadosUseCase: ObtenerTrabajosCompletadosUseCase,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<ItemLista>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<ItemLista>>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    private val _tabSeleccionada = MutableStateFlow(0) // 0: Pendientes, 1: Completados
    val tabSeleccionada: StateFlow<Int> = _tabSeleccionada.asStateFlow()

    private val _cantidadPendientes = MutableStateFlow(0)
    val cantidadPendientes: StateFlow<Int> = _cantidadPendientes.asStateFlow()

    /** Filtros de la pestaña Pendientes. Vacío = sin filtrar. */
    private val _filtroVencimiento = MutableStateFlow<Set<Urgencia>>(emptySet())
    val filtroVencimiento: StateFlow<Set<Urgencia>> = _filtroVencimiento.asStateFlow()

    private val _filtroImportancia = MutableStateFlow<Set<Importancia>>(emptySet())
    val filtroImportancia: StateFlow<Set<Importancia>> = _filtroImportancia.asStateFlow()

    /** Cómo están ordenados los pendientes: por la ruta (del inspector o del supervisor) o por vencimiento. */
    private val _ordenRuta = MutableStateFlow(OrdenLista.VENCIMIENTO)
    val ordenRuta: StateFlow<OrdenLista> = _ordenRuta.asStateFlow()

    private val _ultimaActualizacion = MutableStateFlow<String?>(null)
    val ultimaActualizacion: StateFlow<String?> = _ultimaActualizacion.asStateFlow()

    private val primerIngreso = PrimerIngresoSinConexion(MENSAJE_PRIMER_INGRESO)
    private var cargaJob: Job? = null

    init {
        conectividadRepository.enLinea
            .onEach { enLinea -> _sinConexion.value = !enLinea }
            .launchIn(viewModelScope)
        cargarTrabajos()
    }

    fun seleccionarTab(index: Int) {
        _tabSeleccionada.value = index
    }

    fun alternarFiltroVencimiento(urgencia: Urgencia) {
        _filtroVencimiento.update { if (urgencia in it) it - urgencia else it + urgencia }
    }

    fun alternarFiltroImportancia(importancia: Importancia) {
        _filtroImportancia.update { if (importancia in it) it - importancia else it + importancia }
    }

    fun quitarFiltros() {
        _filtroVencimiento.value = emptySet()
        _filtroImportancia.value = emptySet()
    }

    fun reintentar() {
        _uiState.value = UiState.Loading
        cargarTrabajos()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun cargarTrabajos() {
        // Cancela la escucha anterior: con Firestore cada recolección abre un snapshot listener.
        cargaJob?.cancel()
        // Se espera al usuario logueado (sin id inicial inventado) y se escucha solo con el suyo.
        // Pendientes y completados salen de casos de uso distintos: el de pendientes descarta los
        // completados (también lo usa el Mapa), así que no sirve para la pestaña "Completados".
        // Firestore comparte un solo listener para las dos consultas, porque son la misma.
        val trabajos = authRepository.usuarioActual
            .filterNotNull()
            .map { it.id }
            .distinctUntilChanged()
            .flatMapLatest { inspectorId ->
                combine(
                    obtenerTrabajosPriorizadosUseCase(inspectorId),
                    obtenerTrabajosCompletadosUseCase(inspectorId)
                ) { pendientes, completados -> pendientes to completados }
            }

        // La pestaña y la conectividad solo cambian qué se muestra: no vuelven a abrir la escucha.
        val filtros = combine(_filtroVencimiento, _filtroImportancia) { v, i -> v to i }
        cargaJob = combine(trabajos, conectividadRepository.enLinea, _tabSeleccionada, filtros) { (pendientes, completados), enLinea, tab, (porVencimiento, porImportancia) ->
            _cantidadPendientes.value = pendientes.size
            _ordenRuta.value = when {
                pendientes.rutaArmadaPorSupervisor() -> OrdenLista.RUTA_SUPERVISOR
                pendientes.tieneRuta() -> OrdenLista.RUTA_PROPIA
                else -> OrdenLista.VENCIMIENTO
            }

            val error = primerIngreso.evaluar(
                enLinea = enLinea,
                sinDatos = pendientes.isEmpty() && completados.isEmpty()
            )
            if (error != null) {
                _uiState.value = error
                return@combine
            }

            val listaFiltrada = if (tab == 0) {
                val ahora = Instant.now()
                pendientes
                    .filter { porVencimiento.isEmpty() || it.urgencia(ahora) in porVencimiento }
                    .filter { porImportancia.isEmpty() || it.importancia in porImportancia }
                    .map { ItemLista(trabajo = it) }
            } else {
                completados.map { ItemLista(trabajo = it.trabajo, resultado = it.resultado) }
            }
            _uiState.value = if (listaFiltrada.isEmpty()) UiState.Empty else UiState.Content(listaFiltrada)
            if (enLinea && _ultimaActualizacion.value == null) {
                _ultimaActualizacion.value = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            }
        }
            // Error de Firestore (por ejemplo, lectura rechazada): pantalla de error con "Reintentar".
            .catch { e -> _uiState.value = errorDeCarga(e, "No se pudieron cargar tus trabajos.") }
            .launchIn(viewModelScope)
    }

    private companion object {
        const val MENSAJE_PRIMER_INGRESO =
            "Necesitás conexión a Internet para cargar tus asignaciones por primera vez."
    }
}
