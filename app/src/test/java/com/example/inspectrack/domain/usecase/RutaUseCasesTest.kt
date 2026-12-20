package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.model.Zona
import com.example.inspectrack.domain.model.ordenadosPorRuta
import com.example.inspectrack.domain.model.paradaActual
import com.example.inspectrack.domain.model.puedeRegistrarEnRuta
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RutaUseCasesTest {

    private val ahora = FECHA_BASE

    private fun pendiente(
        id: String,
        horas: Long = 24,
        orden: Int? = null,
        autor: AutorRuta? = orden?.let { AutorRuta.INSPECTOR },
        ausente: Instant? = null,
        inspectorId: String = "insp1"
    ): Trabajo = trabajoDeDibujo(id, EstadoTrabajo.PENDIENTE, vencimiento = ahora.plusSeconds(horas * 3600))
        .copy(inspectorId = inspectorId, ordenRuta = orden, rutaDefinidaPor = autor, clienteAusenteFecha = ausente)

    // ---------- Orden ----------

    @Test
    fun ordenadosPorRuta_primeroLaRutaYDespuesPorVencimiento() {
        val lista = listOf(
            pendiente("sinRutaUrgente", horas = 1),
            pendiente("parada2", horas = 100, orden = 2),
            pendiente("sinRutaLejano", horas = 200),
            pendiente("parada1", horas = 300, orden = 1)
        )
        assertEquals(
            listOf("parada1", "parada2", "sinRutaUrgente", "sinRutaLejano"),
            lista.ordenadosPorRuta().map { it.id }
        )
    }

    // ---------- Armar ruta ----------

    @Test
    fun armar_numeraEnOrdenYSacaLosQueNoEstan() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a", orden = 1), pendiente("b"), pendiente("c"))
        val r = ArmarRutaUseCase(repo)("insp1", listOf("c", "b"), AutorRuta.INSPECTOR, ahora)

        assertTrue(r.isSuccess)
        val t = repo.trabajos.value
        assertEquals(1, t.getValue("c").ordenRuta)
        assertEquals(2, t.getValue("b").ordenRuta)
        assertNull(t.getValue("a").ordenRuta)
        assertNull(t.getValue("a").rutaDefinidaPor)
        assertEquals(AutorRuta.INSPECTOR, t.getValue("c").rutaDefinidaPor)
        assertEquals(ahora, t.getValue("c").rutaActualizada)
    }

    @Test
    fun armar_listaVacia_borraLaRuta() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a", orden = 1), pendiente("b", orden = 2))
        ArmarRutaUseCase(repo)("insp1", emptyList(), AutorRuta.INSPECTOR, ahora)
        assertTrue(repo.trabajos.value.values.all { it.ordenRuta == null && it.rutaDefinidaPor == null })
    }

    @Test
    fun armar_inspectorNoPuedeCambiarLaRutaDelSupervisor() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a", orden = 1, autor = AutorRuta.SUPERVISOR), pendiente("b"))
        val r = ArmarRutaUseCase(repo)("insp1", listOf("b", "a"), AutorRuta.INSPECTOR, ahora)

        assertTrue(r.isFailure)
        assertEquals(1, repo.trabajos.value.getValue("a").ordenRuta)
        assertNull(repo.trabajos.value.getValue("b").ordenRuta)
    }

    @Test
    fun armar_supervisorPisaLaRutaDelInspectorYReiniciaLosAusentes() = runTest {
        val repo = TrabajosEnMemoria(
            pendiente("a", orden = 1, ausente = ahora.minusSeconds(60)),
            pendiente("b", orden = 2)
        )
        val r = ArmarRutaUseCase(repo)("insp1", listOf("b", "a"), AutorRuta.SUPERVISOR, ahora)

        assertTrue(r.isSuccess)
        val a = repo.trabajos.value.getValue("a")
        assertEquals(2, a.ordenRuta)
        assertEquals(AutorRuta.SUPERVISOR, a.rutaDefinidaPor)
        assertNull(a.clienteAusenteFecha)
        assertEquals(AutorRuta.SUPERVISOR, repo.trabajos.value.getValue("b").rutaDefinidaPor)
    }

    @Test
    fun armar_trabajoQueNoEsPendienteDelInspector_falla() = runTest {
        val completado = trabajoDeDibujo("x", EstadoTrabajo.COMPLETADO)
        val deOtro = pendiente("y", inspectorId = "insp2")
        val repo = TrabajosEnMemoria(pendiente("a"), completado, deOtro)

        assertTrue(ArmarRutaUseCase(repo)("insp1", listOf("a", "x"), AutorRuta.INSPECTOR, ahora).isFailure)
        assertTrue(ArmarRutaUseCase(repo)("insp1", listOf("y"), AutorRuta.SUPERVISOR, ahora).isFailure)
        assertNull(repo.trabajos.value.getValue("a").ordenRuta)
    }

    @Test
    fun armar_repetidos_falla() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a"))
        assertTrue(ArmarRutaUseCase(repo)("insp1", listOf("a", "a"), AutorRuta.INSPECTOR, ahora).isFailure)
    }

    // ---------- Ruta obligatoria y cliente ausente ----------

    @Test
    fun rutaDelSupervisor_soloDejaRegistrarLaParadaActual() {
        val p1 = pendiente("p1", orden = 1, autor = AutorRuta.SUPERVISOR)
        val p2 = pendiente("p2", orden = 2, autor = AutorRuta.SUPERVISOR)
        val fuera = pendiente("fuera")
        val pendientes = listOf(p1, p2, fuera)

        assertEquals("p1", pendientes.paradaActual()?.id)
        assertTrue(puedeRegistrarEnRuta(p1, pendientes))
        assertFalse(puedeRegistrarEnRuta(p2, pendientes))
        assertFalse(puedeRegistrarEnRuta(fuera, pendientes))
    }

    @Test
    fun clienteAusente_pasaALaSiguienteParadaYSePuedeVolver() {
        val p1 = pendiente("p1", orden = 1, autor = AutorRuta.SUPERVISOR, ausente = ahora)
        val p2 = pendiente("p2", orden = 2, autor = AutorRuta.SUPERVISOR)
        val pendientes = listOf(p1, p2)

        assertEquals("p2", pendientes.paradaActual()?.id)
        assertTrue(puedeRegistrarEnRuta(p2, pendientes))
        assertTrue(puedeRegistrarEnRuta(p1, pendientes)) // el cliente puede volver
    }

    @Test
    fun rutaDelInspector_noBloqueaNada() {
        val p1 = pendiente("p1", orden = 1)
        val p2 = pendiente("p2", orden = 2)
        assertNull(listOf(p1, p2).paradaActual())
        assertTrue(puedeRegistrarEnRuta(p2, listOf(p1, p2)))
    }

    @Test
    fun rutaTerminada_dejaRegistrarLosDeFuera() {
        val p1 = pendiente("p1", orden = 1, autor = AutorRuta.SUPERVISOR, ausente = ahora)
        val fuera = pendiente("fuera")
        assertTrue(puedeRegistrarEnRuta(fuera, listOf(p1, fuera)))
    }

    @Test
    fun marcarClienteAusente_yDeshacer() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a", orden = 1, autor = AutorRuta.SUPERVISOR))
        val uc = MarcarClienteAusenteUseCase(repo)

        assertTrue(uc("a", ausente = true, ahora = ahora).isSuccess)
        val marcado = repo.trabajos.value.getValue("a")
        assertEquals(ahora, marcado.clienteAusenteFecha)
        assertEquals(EstadoTrabajo.PENDIENTE, marcado.estado)
        assertEquals(1, marcado.ordenRuta)

        uc("a", ausente = false, ahora = ahora)
        assertNull(repo.trabajos.value.getValue("a").clienteAusenteFecha)
    }

    @Test
    fun marcarClienteAusente_servidorRechaza_devuelveElError() = runTest {
        val repo = object : com.example.inspectrack.domain.repository.TrabajoRepository by TrabajosEnMemoria(pendiente("a")) {
            override suspend fun marcarClienteAusente(trabajoId: String, fecha: Instant?) {
                throw IllegalStateException("El servidor no aceptó la marca")
            }
        }
        val r = MarcarClienteAusenteUseCase(repo)("a")
        assertTrue(r.isFailure)
        assertEquals("El servidor no aceptó la marca", r.exceptionOrNull()?.message)
    }

    @Test
    fun marcarClienteAusente_completado_falla() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("x", EstadoTrabajo.COMPLETADO))
        assertTrue(MarcarClienteAusenteUseCase(repo)("x").isFailure)
    }

    // ---------- Reasignar, completar e importancia ----------

    @Test
    fun reasignar_sacaElTrabajoDeLaRuta() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a", orden = 1, autor = AutorRuta.SUPERVISOR, ausente = ahora))
        val otro = Usuario("insp2", "Ana", Rol.INSPECTOR, Zona.CAPITAL)

        assertTrue(ReasignarTrabajoUseCase(repo)("a", otro).isSuccess)
        val t = repo.trabajos.value.getValue("a")
        assertEquals("insp2", t.inspectorId)
        assertNull(t.ordenRuta)
        assertNull(t.rutaDefinidaPor)
        assertNull(t.clienteAusenteFecha)
    }

    @Test
    fun registrarResultado_guardaLaFechaDeCompletado() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a"))
        RegistrarResultadoUseCase(ResultadosEnMemoria(), repo)(
            trabajoId = "a",
            inspectorId = "insp1",
            veredicto = Veredicto.APROBADO,
            observaciones = "",
            fecha = ahora
        )
        val t = repo.trabajos.value.getValue("a")
        assertEquals(EstadoTrabajo.COMPLETADO, t.estado)
        assertEquals(ahora, t.fechaCompletado)
    }

    @Test
    fun cambiarImportancia() = runTest {
        val repo = TrabajosEnMemoria(pendiente("a"))
        assertEquals(Importancia.MEDIA, repo.trabajos.value.getValue("a").importancia)
        assertTrue(CambiarImportanciaUseCase(repo)("a", Importancia.ALTA).isSuccess)
        assertEquals(Importancia.ALTA, repo.trabajos.value.getValue("a").importancia)
        assertTrue(CambiarImportanciaUseCase(repo)("nada", Importancia.BAJA).isFailure)
    }

    // ---------- Realizados ----------

    @Test
    fun realizados_filtraPorDiaYOrdenaDelMasReciente() = runTest {
        val zona = java.time.ZoneId.of("America/Argentina/Buenos_Aires")
        val dia = java.time.LocalDate.of(2026, 12, 20)
        fun a(hora: Int) = dia.atTime(hora, 0).atZone(zona).toInstant()
        val trabajos = TrabajosEnMemoria(
            trabajoDeDibujo("hoyTemprano", EstadoTrabajo.COMPLETADO),
            trabajoDeDibujo("hoyTarde", EstadoTrabajo.EN_DIBUJO),
            trabajoDeDibujo("ayer", EstadoTrabajo.COMPLETADO)
        )
        val resultados = object : com.example.inspectrack.domain.repository.ResultadoRepository by ResultadosEnMemoria() {
            val todos = listOf(
                resultadoDe("hoyTemprano", Veredicto.APROBADO).copy(fecha = a(8)),
                resultadoDe("hoyTarde", Veredicto.RECHAZADO).copy(fecha = a(23)),
                resultadoDe("ayer", Veredicto.APROBADO).copy(fecha = a(8).minusSeconds(86400))
            )
            override fun observarEntre(desde: Instant, hasta: Instant) = kotlinx.coroutines.flow.flowOf(
                todos.filter { !it.fecha.isBefore(desde) && it.fecha.isBefore(hasta) }
            )
        }
        val uc = ObtenerRealizadosUseCase(trabajos, resultados, zona)

        assertEquals(listOf("hoyTarde", "hoyTemprano"), uc(dia, dia).first().map { it.trabajo.id })
        assertEquals(3, uc(dia.minusDays(1), dia).first().size)
        // Desde y hasta al revés: se acomodan solos.
        assertEquals(3, uc(dia, dia.minusDays(1)).first().size)
    }
}
