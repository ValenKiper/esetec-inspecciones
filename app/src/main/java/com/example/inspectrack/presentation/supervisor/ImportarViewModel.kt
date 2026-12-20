package com.example.inspectrack.presentation.supervisor

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.SegenLeido
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.usecase.AsignarTrabajoUseCase
import com.example.inspectrack.domain.usecase.ImportarSegenUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.temporal.ChronoUnit

enum class PasoImportacion {
    SELECCIONAR_ARCHIVO,
    LEYENDO,
    REVISAR_DATOS,
    EXACTO_ASIGNADO,
    ERROR_ARCHIVO_INVALIDO
}

/** Campos que el supervisor completa a mano cuando el SEGEN no los trae. */
enum class CampoManual { PIT, DIRECCION, TELEFONO }

data class CamposManuales(
    val pit: String = "",
    val direccion: String = "",
    val telefono: String = ""
)

/** PIT leído del SEGEN o, si no vino, el escrito a mano. null = falta (no se puede asignar). */
fun pitFinal(leido: SegenLeido, campos: CamposManuales): String? =
    leido.nroPit?.takeIf { it.isNotBlank() } ?: campos.pit.trim().takeIf { it.isNotBlank() }

/** Dirección leída del SEGEN o, si no vino, la escrita a mano. null = falta (no se puede asignar). */
fun direccionFinal(leido: SegenLeido, campos: CamposManuales): String? =
    leido.direccion?.takeIf { it.isNotBlank() } ?: campos.direccion.trim().takeIf { it.isNotBlank() }

/**
 * Id del trabajo que se crea con este SEGEN: sale del PIT, así un mismo PIT no puede quedar dos veces.
 * Si el PIT se escribió a mano, de ese.
 */
fun idTrabajo(leido: SegenLeido, nroPit: String): String =
    if (leido.nroPit.isNullOrBlank()) "segen_$nroPit" else leido.id ?: "segen_$nroPit"

class ImportarViewModel(
    private val importarSegenUseCase: ImportarSegenUseCase,
    private val asignarTrabajoUseCase: AsignarTrabajoUseCase,
    private val trabajoRepository: TrabajoRepository,
    private val authRepository: AuthRepository,
    private val conectividadRepository: ConectividadRepository
) : ViewModel() {

    private val _step = MutableStateFlow(PasoImportacion.SELECCIONAR_ARCHIVO)
    val step: StateFlow<PasoImportacion> = _step.asStateFlow()

    private val _segenLeido = MutableStateFlow<SegenLeido?>(null)
    val segenLeido: StateFlow<SegenLeido?> = _segenLeido.asStateFlow()

    private val _inspectorSeleccionado = MutableStateFlow<String?>(null)
    val inspectorSeleccionado: StateFlow<String?> = _inspectorSeleccionado.asStateFlow()

    /** La elige el supervisor antes de asignar; por defecto Media. */
    private val _importancia = MutableStateFlow(Importancia.MEDIA)
    val importancia: StateFlow<Importancia> = _importancia.asStateFlow()

    private val _listaInspectores = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val listaInspectores: StateFlow<List<Pair<String, String>>> = _listaInspectores.asStateFlow()

    private val _trabajoAsignado = MutableStateFlow<Trabajo?>(null)
    val trabajoAsignado: StateFlow<Trabajo?> = _trabajoAsignado.asStateFlow()

    private val _sinConexion = MutableStateFlow(false)
    val sinConexion: StateFlow<Boolean> = _sinConexion.asStateFlow()

    private val _camposManuales = MutableStateFlow(CamposManuales())
    val camposManuales: StateFlow<CamposManuales> = _camposManuales.asStateFlow()

    /** Mientras se ubica la dirección escrita a mano y se guarda el trabajo. */
    private val _asignando = MutableStateFlow(false)
    val asignando: StateFlow<Boolean> = _asignando.asStateFlow()

    /**
     * Trabajo que ya existe con el mismo PIT. Mientras no sea null no se puede asignar: si no, se
     * pisaría el trabajo existente (volvería a Pendiente aunque ya esté inspeccionado o en dibujo).
     */
    private val _trabajoExistente = MutableStateFlow<Trabajo?>(null)
    val trabajoExistente: StateFlow<Trabajo?> = _trabajoExistente.asStateFlow()

    /** true = el último trabajo se asignó sin conexión: Firestore lo envía cuando vuelva. */
    private val _asignadoSinConexion = MutableStateFlow(false)
    val asignadoSinConexion: StateFlow<Boolean> = _asignadoSinConexion.asStateFlow()

    init {
        conectividadRepository.enLinea
            .onEach { enLinea ->
                _sinConexion.value = !enLinea
            }.launchIn(viewModelScope)

        authRepository.observarInspectores()
            .onEach { inspectores ->
                val lista = inspectores.map { it.id to it.nombre }
                _listaInspectores.value = lista
                if (_inspectorSeleccionado.value == null || lista.none { it.first == _inspectorSeleccionado.value }) {
                    _inspectorSeleccionado.value = lista.firstOrNull()?.first
                }
            }.launchIn(viewModelScope)
    }

    /**
     * Lee el archivo elegido y lo interpreta. [leerBytes] abre el archivo (puede fallar: por ejemplo,
     * un archivo de Drive sin conexión o un permiso revocado) y se ejecuta fuera del hilo principal.
     * Si no se puede leer o no es un SEGEN válido, se muestra la pantalla de archivo inválido.
     */
    fun procesarArchivo(leerBytes: () -> ByteArray) {
        viewModelScope.launch {
            _step.value = PasoImportacion.LEYENDO
            try {
                val bytes = withContext(Dispatchers.IO) { leerBytes() }
                if (bytes.isEmpty()) {
                    _step.value = PasoImportacion.ERROR_ARCHIVO_INVALIDO
                    return@launch
                }
                val leido = importarSegenUseCase(bytes)
                _segenLeido.value = leido
                _camposManuales.value = CamposManuales()
                // Si el SEGEN trae el PIT, se avisa ya si está repetido (antes de elegir inspector).
                _trabajoExistente.value = leido.nroPit?.takeIf { it.isNotBlank() }
                    ?.let { trabajoRepository.obtener(idTrabajo(leido, it)) }
                _step.value = PasoImportacion.REVISAR_DATOS
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo leer el SEGEN", e)
                _step.value = PasoImportacion.ERROR_ARCHIVO_INVALIDO
            }
        }
    }

    fun seleccionarImportancia(importancia: Importancia) {
        _importancia.value = importancia
    }

    fun seleccionarInspector(id: String) {
        _inspectorSeleccionado.value = id
    }

    fun actualizarCampoManual(campo: CampoManual, valor: String) {
        _camposManuales.value = when (campo) {
            CampoManual.PIT -> {
                // Cambió el PIT escrito a mano: el aviso de repetido era del anterior.
                _trabajoExistente.value = null
                _camposManuales.value.copy(pit = valor)
            }
            CampoManual.DIRECCION -> _camposManuales.value.copy(direccion = valor)
            CampoManual.TELEFONO -> _camposManuales.value.copy(telefono = valor)
        }
    }

    /**
     * Crea el trabajo con lo que se leyó del SEGEN y lo que se completó a mano. No inventa datos:
     * PIT y dirección son obligatorios (si faltan no se asigna) y lo demás que no se leyó queda vacío.
     */
    fun asignarTrabajo() {
        if (_asignando.value || _trabajoExistente.value != null) return
        val leido = _segenLeido.value ?: return
        val inspectorId = _inspectorSeleccionado.value ?: return
        val campos = _camposManuales.value
        val nroPit = pitFinal(leido, campos) ?: return
        val direccion = direccionFinal(leido, campos) ?: return

        val telefonosFinales = when {
            !leido.telefonos.isNullOrEmpty() -> leido.telefonos
            campos.telefono.isNotBlank() -> listOf(campos.telefono.trim())
            else -> emptyList()
        }

        viewModelScope.launch {
            _asignando.value = true
            try {
                // Se vuelve a revisar al asignar: el PIT pudo escribirse a mano, o importarse desde
                // otro celular mientras tanto.
                val id = idTrabajo(leido, nroPit)
                val existente = trabajoRepository.obtener(id)
                if (existente != null) {
                    _trabajoExistente.value = existente
                    return@launch
                }

                // Si la dirección se escribió a mano, se ubica ahora para que aparezca en el mapa.
                val ubicado = if (leido.direccion.isNullOrBlank()) {
                    importarSegenUseCase.ubicar(leido.copy(direccion = direccion))
                } else {
                    leido
                }

                val trabajo = Trabajo(
                    // Mismo criterio que el lector: el id sale del PIT (si el PIT se escribió a mano, de ese).
                    id = id,
                    nroPit = nroPit,
                    pitOrigen = leido.pitOrigen,
                    // Lo que no se leyó queda vacío (igual que un trabajo de Firestore sin ese dato).
                    servicio = leido.servicio.orEmpty(),
                    tipoPedido = leido.tipoPedido.orEmpty(),
                    direccion = direccion,
                    entreCalles = leido.entreCalles,
                    partido = leido.partido,
                    cliente = leido.cliente,
                    nroCliente = leido.nroCliente,
                    telefonos = telefonosFinales,
                    representanteTecnico = leido.representanteTecnico,
                    // El SEGEN no trae vencimiento: el lector aplica el plazo de 3 días desde la importación.
                    vencimiento = leido.vencimiento ?: Instant.now().plus(PLAZO_DIAS, ChronoUnit.DAYS),
                    estado = EstadoTrabajo.PENDIENTE,
                    inspectorId = inspectorId,
                    // Si la dirección no se pudo ubicar, el trabajo queda sin marcador en el mapa.
                    latitud = ubicado.latitud,
                    longitud = ubicado.longitud,
                    importancia = _importancia.value
                )

                asignarTrabajoUseCase(trabajo, inspectorId)
                _asignadoSinConexion.value = _sinConexion.value
                _trabajoAsignado.value = trabajo
                _step.value = PasoImportacion.EXACTO_ASIGNADO
            } finally {
                _asignando.value = false
            }
        }
    }

    fun importarOtro() {
        _segenLeido.value = null
        _trabajoAsignado.value = null
        _asignadoSinConexion.value = false
        _trabajoExistente.value = null
        _camposManuales.value = CamposManuales()
        _importancia.value = Importancia.MEDIA
        _step.value = PasoImportacion.SELECCIONAR_ARCHIVO
    }

    private companion object {
        const val TAG = "InspecTrackSegen"
        const val PLAZO_DIAS = 3L
    }
}
