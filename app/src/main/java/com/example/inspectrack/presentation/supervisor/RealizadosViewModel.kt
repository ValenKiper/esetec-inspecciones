package com.example.inspectrack.presentation.supervisor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.usecase.ObtenerRealizadosUseCase
import com.example.inspectrack.domain.usecase.TrabajoCompletado
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.errorDeCarga
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Período de la pantalla Realizados. Los días son de la zona horaria del celular, ambos incluidos. */
sealed interface PeriodoRealizados {
    data object Hoy : PeriodoRealizados
    data object Ayer : PeriodoRealizados
    data object EstaSemana : PeriodoRealizados
    data object EsteMes : PeriodoRealizados
    data class Rango(val desde: LocalDate, val hasta: LocalDate) : PeriodoRealizados

    fun dias(hoy: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
        Hoy -> hoy to hoy
        Ayer -> hoy.minusDays(1) to hoy.minusDays(1)
        EstaSemana -> hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to hoy
        EsteMes -> hoy.withDayOfMonth(1) to hoy
        is Rango -> if (desde <= hasta) desde to hasta else hasta to desde
    }
}

data class ItemRealizado(
    val completado: TrabajoCompletado,
    val inspectorNombre: String
)

data class RealizadosUiData(
    val items: List<ItemRealizado>,
    val aprobados: Int,
    val rechazados: Int
)

/**
 * Todos los trabajos realizados en un período (hoy, ayer, esta semana, este mes o un rango), con
 * filtro por inspector. La certificación y el Excel se hacen en el módulo web.
 */
class RealizadosViewModel(
    private val obtenerRealizadosUseCase: ObtenerRealizadosUseCase,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<RealizadosUiData>>(UiState.Loading)
    val uiState: StateFlow<UiState<RealizadosUiData>> = _uiState.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    private val _periodo = MutableStateFlow<PeriodoRealizados>(PeriodoRealizados.Hoy)
    val periodo: StateFlow<PeriodoRealizados> = _periodo.asStateFlow()

    private val _inspectorFiltro = MutableStateFlow<String?>(null)
    val inspectorFiltro: StateFlow<String?> = _inspectorFiltro.asStateFlow()

    /** (id, nombre) de los inspectores, para el filtro. */
    private val _inspectores = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val inspectores: StateFlow<List<Pair<String, String>>> = _inspectores.asStateFlow()

    private var cargaJob: Job? = null

    init {
        conectividadRepository.enLinea
            .onEach { _sinConexion.value = !it }
            .launchIn(viewModelScope)
        authRepository.observarInspectores()
            .onEach { lista -> _inspectores.value = lista.map { it.id to it.nombre }.sortedBy { it.second } }
            .catch { }
            .launchIn(viewModelScope)
        cargar()
    }

    fun hoy(): LocalDate = LocalDate.now(clock)

    fun seleccionarPeriodo(periodo: PeriodoRealizados) {
        _periodo.value = periodo
    }

    fun seleccionarInspector(inspectorId: String?) {
        _inspectorFiltro.value = inspectorId
    }

    fun reintentar() {
        _uiState.value = UiState.Loading
        cargar()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun cargar() {
        cargaJob?.cancel()
        val realizados = _periodo.flatMapLatest { periodo ->
            _uiState.value = UiState.Loading
            val (desde, hasta) = periodo.dias(hoy())
            obtenerRealizadosUseCase(desde, hasta)
        }
        cargaJob = combine(realizados, _inspectorFiltro, _inspectores) { lista, inspectorId, inspectores ->
            val nombres = inspectores.toMap()
            val items = lista
                .filter { inspectorId == null || it.trabajo.inspectorId == inspectorId || it.resultado?.inspectorId == inspectorId }
                .map { completado ->
                    val id = completado.resultado?.inspectorId ?: completado.trabajo.inspectorId
                    ItemRealizado(
                        completado = completado,
                        inspectorNombre = completado.resultado?.inspectorNombre
                            ?: nombres[id]
                            ?: "Inspector sin nombre"
                    )
                }
            if (items.isEmpty()) {
                UiState.Empty
            } else {
                UiState.Content(
                    RealizadosUiData(
                        items = items,
                        aprobados = items.count { it.completado.resultado?.veredicto == Veredicto.APROBADO },
                        rechazados = items.count { it.completado.resultado?.veredicto == Veredicto.RECHAZADO }
                    )
                )
            }
        }
            .onEach { _uiState.value = it }
            .catch { e -> _uiState.value = errorDeCarga(e, "No se pudieron cargar los trabajos realizados.") }
            .launchIn(viewModelScope)
    }
}
