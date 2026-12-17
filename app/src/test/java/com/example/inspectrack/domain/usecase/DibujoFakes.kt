package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import java.time.Instant

/**
 * Repositorio en memoria para los tests de dibujo. No sobreescribe derivarADibujo, entregarDibujo
 * ni observarDelDibujante: usa las versiones por defecto de la interfaz (obtener + guardar).
 */
internal class TrabajosEnMemoria(vararg iniciales: Trabajo) : TrabajoRepository {
    val trabajos = MutableStateFlow(iniciales.associateBy { it.id })

    override fun observarDelInspector(inspectorId: String): Flow<List<Trabajo>> =
        flowOf(trabajos.value.values.filter { it.inspectorId == inspectorId })
    override fun observarTodos(): Flow<List<Trabajo>> = flowOf(trabajos.value.values.toList())
    override suspend fun obtener(id: String): Trabajo? = trabajos.value[id]
    override suspend fun obtenerPorPit(nroPit: String): Trabajo? = trabajos.value.values.find { it.nroPit == nroPit }
    override suspend fun guardar(trabajo: Trabajo) {
        trabajos.value = trabajos.value + (trabajo.id to trabajo)
    }
    override suspend fun eliminar(trabajoId: String) {
        trabajos.value = trabajos.value - trabajoId
    }
}

internal class ResultadosEnMemoria(vararg iniciales: Resultado) : ResultadoRepository {
    private val resultados = iniciales.associateBy { it.trabajoId }
    override fun observarPorPit(nroPit: String): Flow<Resultado?> = flowOf(null)
    override fun observarPorTrabajo(trabajoId: String): Flow<Resultado?> = flowOf(resultados[trabajoId])
    override suspend fun registrar(resultado: Resultado) {}
    override suspend fun contarSinEnviar(inspectorId: String): Int = 0
}

internal val FECHA_BASE: Instant = Instant.parse("2026-11-20T12:00:00Z")

internal fun trabajoDeDibujo(
    id: String,
    estado: EstadoTrabajo,
    vencimiento: Instant = FECHA_BASE,
    dibujanteId: String? = null,
    fechaEntregaDibujo: Instant? = null
) = Trabajo(
    id = id,
    nroPit = "PIT-$id",
    pitOrigen = null,
    servicio = "Svc",
    tipoPedido = "Tipo",
    direccion = "Dir $id",
    entreCalles = null,
    partido = null,
    cliente = null,
    nroCliente = null,
    telefonos = emptyList(),
    representanteTecnico = null,
    vencimiento = vencimiento,
    estado = estado,
    inspectorId = "insp1",
    latitud = null,
    longitud = null,
    dibujanteId = dibujanteId,
    dibujanteNombre = dibujanteId?.let { "Carlos Ruiz" },
    fechaDerivacion = dibujanteId?.let { FECHA_BASE },
    fechaEntregaDibujo = fechaEntregaDibujo
)

internal fun resultadoDe(trabajoId: String, veredicto: Veredicto) = Resultado(
    trabajoId = trabajoId,
    inspectorId = "insp1",
    veredicto = veredicto,
    observaciones = "Obs",
    fecha = FECHA_BASE,
    sync = SyncEstado.SINCRONIZADO,
    fotos = emptyList()
)
