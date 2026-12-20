package com.example.inspectrack.data.demo

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.urgencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class DatosVolumenTest {

    private val ahora = Instant.parse("2026-12-20T15:00:00Z")
    private val zona = ZoneId.of("America/Argentina/Buenos_Aires")
    private val inspectores = listOf(
        DatosVolumen.InspectorVolumen("uidA", "Juan"),
        DatosVolumen.InspectorVolumen("uidB", "Ana")
    )
    private val lote = DatosVolumen.generar(inspectores, ahora, zona)

    @Test
    fun cadaInspectorTienePendientesYCompletados() {
        inspectores.forEach { insp ->
            val suyos = lote.trabajos.filter { it.inspectorId == insp.id }
            assertEquals(DatosVolumen.PENDIENTES_POR_INSPECTOR, suyos.count { it.estado == EstadoTrabajo.PENDIENTE })
            assertEquals(DatosVolumen.COMPLETADOS_POR_INSPECTOR, suyos.count { it.estado == EstadoTrabajo.COMPLETADO })
        }
        assertEquals(lote.trabajos.size, lote.trabajos.map { it.id }.toSet().size)
        assertEquals(lote.trabajos.size, lote.trabajos.map { it.nroPit }.toSet().size)
    }

    @Test
    fun pendientesConTodasLasUrgenciasEImportancias() {
        val pendientes = lote.trabajos.filter { it.estado == EstadoTrabajo.PENDIENTE }
        assertEquals(Urgencia.entries.toSet(), pendientes.map { it.urgencia(ahora) }.toSet())
        assertEquals(Importancia.entries.toSet(), pendientes.map { it.importancia }.toSet())
        assertTrue(pendientes.all { it.latitud != null && it.longitud != null })
    }

    @Test
    fun completadosDesdeEl20DelMesPasadoHastaHoy() {
        val desde = java.time.LocalDate.of(2026, 11, 20)
        val hoy = java.time.LocalDate.of(2026, 12, 20)
        val dias = lote.resultados.map { it.fecha.atZone(zona).toLocalDate() }
        assertTrue(dias.all { !it.isBefore(desde) && !it.isAfter(hoy) })
        assertTrue(lote.resultados.all { !it.fecha.isAfter(ahora) })
        assertTrue(dias.any { it.monthValue == 11 } && dias.any { it.monthValue == 12 })
        // Cada completado tiene su resultado con la misma fecha.
        val completados = lote.trabajos.filter { it.estado == EstadoTrabajo.COMPLETADO }.associateBy { it.id }
        assertTrue(lote.resultados.all { completados[it.trabajoId]?.fechaCompletado == it.fecha })
    }
}
