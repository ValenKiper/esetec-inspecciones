package com.example.inspectrack.domain.usecase

import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Zona
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reasignar y anular trabajos (acciones del supervisor sobre un trabajo pendiente). */
class GestionTrabajoUseCaseTest {

    private val laura = Usuario(id = "insp2", nombre = "Laura Gómez", rol = Rol.INSPECTOR, zona = Zona.CAPITAL)
    private val carlos = Usuario(id = "dib1", nombre = "Carlos Ruiz", rol = Rol.DIBUJANTE, zona = Zona.CAPITAL)

    @Test
    fun reasignar_pendiente_cambiaElInspector() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", EstadoTrabajo.PENDIENTE))

        val resultado = ReasignarTrabajoUseCase(repo)("t1", laura)

        assertTrue(resultado.isSuccess)
        assertEquals("insp2", repo.trabajos.value["t1"]?.inspectorId)
    }

    @Test
    fun reasignar_completado_falla() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", EstadoTrabajo.COMPLETADO))

        val resultado = ReasignarTrabajoUseCase(repo)("t1", laura)

        assertTrue(resultado.isFailure)
        assertEquals("insp1", repo.trabajos.value["t1"]?.inspectorId)
    }

    @Test
    fun reasignar_alMismoInspector_falla() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", EstadoTrabajo.PENDIENTE))
        val juan = laura.copy(id = "insp1", nombre = "Juan Pérez")

        val resultado = ReasignarTrabajoUseCase(repo)("t1", juan)

        assertEquals("El trabajo ya está asignado a Juan Pérez.", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun reasignar_aUnDibujante_falla() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", EstadoTrabajo.PENDIENTE))

        val resultado = ReasignarTrabajoUseCase(repo)("t1", carlos)

        assertTrue(resultado.isFailure)
        assertEquals("insp1", repo.trabajos.value["t1"]?.inspectorId)
    }

    @Test
    fun reasignar_trabajoInexistente_falla() = runTest {
        val resultado = ReasignarTrabajoUseCase(TrabajosEnMemoria())("nada", laura)

        assertEquals("No se encontró el trabajo.", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun anular_pendiente_loBorra() = runTest {
        val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", EstadoTrabajo.PENDIENTE))

        val resultado = AnularTrabajoUseCase(repo)("t1")

        assertTrue(resultado.isSuccess)
        assertNull(repo.trabajos.value["t1"])
    }

    @Test
    fun anular_yaInspeccionado_noLoBorra() = runTest {
        EstadoTrabajo.entries.filter { it != EstadoTrabajo.PENDIENTE }.forEach { estado ->
            val repo = TrabajosEnMemoria(trabajoDeDibujo("t1", estado))

            val resultado = AnularTrabajoUseCase(repo)("t1")

            assertTrue("Con $estado no se tenía que poder anular", resultado.isFailure)
            assertNotNull(repo.trabajos.value["t1"])
        }
    }
}
