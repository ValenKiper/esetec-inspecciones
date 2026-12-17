package com.example.inspectrack.presentation.supervisor

import com.example.inspectrack.data.repository.FakeConectividadRepository
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.model.Zona
import com.example.inspectrack.domain.repository.AuthRepository
import com.example.inspectrack.domain.repository.ConectividadRepository
import com.example.inspectrack.domain.repository.ResultadoRepository
import com.example.inspectrack.domain.repository.TrabajoRepository
import com.example.inspectrack.domain.usecase.AnularTrabajoUseCase
import com.example.inspectrack.domain.usecase.CambiarDibujanteUseCase
import com.example.inspectrack.domain.usecase.CancelarDerivacionUseCase
import com.example.inspectrack.domain.usecase.DerivarADibujoUseCase
import com.example.inspectrack.domain.usecase.ReasignarTrabajoUseCase
import com.example.inspectrack.domain.usecase.VerHistorialUseCase
import com.example.inspectrack.presentation.ErrorTipo
import com.example.inspectrack.presentation.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SupervisorDetalleViewModelTest {

    /** Trabajos en vivo: observar() vuelve a emitir con cada guardar(). */
    private class TrabajosEnVivo(vararg iniciales: Trabajo) : TrabajoRepository {
        val trabajos = MutableStateFlow(iniciales.associateBy { it.id })
        /** Si no es null, observar() falla con este mensaje (como un listener rechazado). */
        var errorLectura: String? = null

        override fun observarDelInspector(inspectorId: String): Flow<List<Trabajo>> = flowOf(emptyList())
        override fun observarTodos(): Flow<List<Trabajo>> = trabajos.map { it.values.toList() }
        override fun observar(id: String): Flow<Trabajo?> {
            val error = errorLectura
            return if (error != null) flow { throw IllegalStateException(error) } else super.observar(id)
        }
        override suspend fun obtener(id: String): Trabajo? = trabajos.value[id]
        override suspend fun obtenerPorPit(nroPit: String): Trabajo? = trabajos.value.values.find { it.nroPit == nroPit }
        override suspend fun guardar(trabajo: Trabajo) {
            trabajos.value = trabajos.value + (trabajo.id to trabajo)
        }
        override suspend fun eliminar(trabajoId: String) {
            trabajos.value = trabajos.value - trabajoId
        }
    }

    private class Resultados(vararg iniciales: Resultado) : ResultadoRepository {
        private val resultados = iniciales.associateBy { it.trabajoId }
        override fun observarPorPit(nroPit: String): Flow<Resultado?> = flowOf(null)
        override fun observarPorTrabajo(trabajoId: String): Flow<Resultado?> = flowOf(resultados[trabajoId])
        override suspend fun registrar(resultado: Resultado) {}
        override suspend fun contarSinEnviar(inspectorId: String): Int = 0
    }

    private class Auth : AuthRepository {
        override val usuarioActual: Flow<Usuario?> = flowOf(supervisor)
        override fun observarInspectores(): Flow<List<Usuario>> = flowOf(listOf(inspector, inspector2))
        override fun observarDibujantes(zona: Zona): Flow<List<Usuario>> = flowOf(listOf(dibujanteA, dibujanteB))
        override suspend fun iniciarSesion(email: String, clave: String): Result<Usuario> =
            Result.failure(UnsupportedOperationException())
        override suspend fun enviarRecuperacionClave(email: String): Result<Unit> = Result.success(Unit)
        override suspend fun restaurarSesion(): Usuario? = null
        override suspend fun cerrarSesion() {}
    }

    private class Conectividad(enLinea: Boolean) : ConectividadRepository {
        override val enLinea: Flow<Boolean> = MutableStateFlow(enLinea)
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel(
        trabajos: TrabajosEnVivo,
        resultados: Resultados = Resultados(),
        conectividad: ConectividadRepository = FakeConectividadRepository()
    ) = SupervisorDetalleViewModel(
        trabajoId = "t1",
        trabajoRepository = trabajos,
        resultadoRepository = resultados,
        verHistorialUseCase = VerHistorialUseCase(trabajos, resultados),
        authRepository = Auth(),
        conectividadRepository = conectividad,
        derivarADibujoUseCase = DerivarADibujoUseCase(trabajos, resultados),
        cambiarDibujanteUseCase = CambiarDibujanteUseCase(trabajos),
        cancelarDerivacionUseCase = CancelarDerivacionUseCase(trabajos),
        reasignarTrabajoUseCase = ReasignarTrabajoUseCase(trabajos),
        anularTrabajoUseCase = AnularTrabajoUseCase(trabajos)
    )

    private fun SupervisorDetalleViewModel.datos(): DetalleSupervisor {
        val estado = uiState.value
        assertTrue("Se esperaba Content y llegó $estado", estado is UiState.Content)
        return (estado as UiState.Content).data
    }

    @Test
    fun completado_muestraResultadoConNombreDelInspectorYDibujantes() {
        val vm = crearViewModel(
            TrabajosEnVivo(trabajo("t1", EstadoTrabajo.COMPLETADO)),
            Resultados(resultado("t1", Veredicto.APROBADO))
        )

        val datos = vm.datos()
        assertEquals("Juan Pérez", datos.inspectorNombre)
        assertTrue(datos.resultadoBuscado)
        assertEquals(Veredicto.APROBADO, datos.resultado?.veredicto)
        // El resultado no traía el nombre: se completa con la lista de inspectores.
        assertEquals("Juan Pérez", datos.resultado?.inspectorNombre)
        assertEquals(listOf(dibujanteA, dibujanteB), vm.listaDibujantes.value)
    }

    @Test
    fun pendiente_sinResultado_quedaBuscadoYSinResultado() {
        val vm = crearViewModel(TrabajosEnVivo(trabajo("t1", EstadoTrabajo.PENDIENTE, inspectorId = null)))

        val datos = vm.datos()
        assertEquals("Sin asignar", datos.inspectorNombre)
        assertTrue(datos.resultadoBuscado)
        assertNull(datos.resultado)
        assertTrue(datos.anteriorBuscada)
        assertNull(datos.inspeccionAnterior)
    }

    @Test
    fun conPitOrigen_muestraLaInspeccionAnterior() {
        val vm = crearViewModel(
            TrabajosEnVivo(
                trabajo("t1", EstadoTrabajo.PENDIENTE, pitOrigen = "PIT-t0"),
                trabajo("t0", EstadoTrabajo.COMPLETADO)
            ),
            Resultados(resultado("t0", Veredicto.RECHAZADO))
        )

        val datos = vm.datos()
        assertTrue(datos.anteriorBuscada)
        assertEquals(Veredicto.RECHAZADO, datos.inspeccionAnterior?.veredicto)
        assertEquals("t0", datos.inspeccionAnterior?.trabajoId)
    }

    @Test
    fun derivarADibujo_actualizaElDetalleEnVivo() {
        val trabajos = TrabajosEnVivo(trabajo("t1", EstadoTrabajo.COMPLETADO))
        val vm = crearViewModel(trabajos, Resultados(resultado("t1", Veredicto.APROBADO)))

        vm.derivarADibujo(dibujanteA)

        val trabajo = vm.datos().trabajo
        assertEquals(EstadoTrabajo.EN_DIBUJO, trabajo.estado)
        assertEquals("dibA", trabajo.dibujanteId)
        assertEquals("Ana Gómez", trabajo.dibujanteNombre)
        assertNotNull(trabajo.fechaDerivacion)
        assertNull(vm.mensaje.value)
    }

    @Test
    fun cambiarDibujante_yCancelarDerivacion_actualizanElDetalle() {
        val trabajos = TrabajosEnVivo(
            trabajo("t1", EstadoTrabajo.EN_DIBUJO).copy(dibujanteId = "dibA", dibujanteNombre = "Ana Gómez")
        )
        val vm = crearViewModel(trabajos, Resultados(resultado("t1", Veredicto.APROBADO)))

        vm.cambiarDibujante(dibujanteB)
        assertEquals("dibB", vm.datos().trabajo.dibujanteId)

        vm.cancelarDerivacion()
        val trabajo = vm.datos().trabajo
        assertEquals(EstadoTrabajo.COMPLETADO, trabajo.estado)
        assertNull(trabajo.dibujanteId)
        assertNull(trabajo.fechaDerivacion)
    }

    @Test
    fun derivarUnRechazado_muestraElMensajeYNoCambiaElTrabajo() {
        val trabajos = TrabajosEnVivo(trabajo("t1", EstadoTrabajo.COMPLETADO))
        val vm = crearViewModel(trabajos, Resultados(resultado("t1", Veredicto.RECHAZADO)))

        vm.derivarADibujo(dibujanteA)

        assertEquals("Solo se pueden derivar a dibujo las inspecciones aprobadas.", vm.mensaje.value)
        assertEquals(EstadoTrabajo.COMPLETADO, vm.datos().trabajo.estado)
        vm.mensajeMostrado()
        assertNull(vm.mensaje.value)
    }

    @Test
    fun trabajoInexistente_sinConexion_pideConexion() {
        val vm = crearViewModel(TrabajosEnVivo(), conectividad = Conectividad(enLinea = false))

        val estado = vm.uiState.value as UiState.Error
        assertEquals(ErrorTipo.SIN_CONEXION, estado.tipo)
    }

    @Test
    fun trabajoInexistente_conConexion_esErrorComun() {
        val vm = crearViewModel(TrabajosEnVivo(), conectividad = Conectividad(enLinea = true))

        val estado = vm.uiState.value as UiState.Error
        assertEquals(ErrorTipo.GENERICO, estado.tipo)
    }

    @Test
    fun errorDeLectura_muestraElMensaje_yReintentarVuelveACargar() {
        val trabajos = TrabajosEnVivo(trabajo("t1", EstadoTrabajo.PENDIENTE))
        trabajos.errorLectura = "No tenés permiso para ver estos trabajos."
        val vm = crearViewModel(trabajos)

        assertEquals("No tenés permiso para ver estos trabajos.", (vm.uiState.value as UiState.Error).mensaje)

        trabajos.errorLectura = null
        vm.cargar()
        assertEquals("t1", vm.datos().trabajo.id)
    }

    @Test
    fun reasignar_pendiente_cambiaElInspectorYAvisa() {
        val vm = crearViewModel(TrabajosEnVivo(trabajo("t1", EstadoTrabajo.PENDIENTE)))
        assertEquals(listOf(inspector, inspector2), vm.listaInspectores.value)

        vm.reasignar(inspector2)

        val datos = vm.datos()
        assertEquals("insp2", datos.trabajo.inspectorId)
        assertEquals("Laura Gómez", datos.inspectorNombre)
        assertEquals("Trabajo reasignado a Laura Gómez.", vm.mensaje.value)
    }

    @Test
    fun reasignar_completado_muestraElErrorYNoCambia() {
        val vm = crearViewModel(
            TrabajosEnVivo(trabajo("t1", EstadoTrabajo.COMPLETADO)),
            Resultados(resultado("t1", Veredicto.APROBADO))
        )

        vm.reasignar(inspector2)

        assertEquals("insp1", vm.datos().trabajo.inspectorId)
        assertEquals("Solo se pueden reasignar trabajos pendientes.", vm.mensaje.value)
    }

    @Test
    fun anular_pendiente_borraElTrabajoYMarcaAnulado() {
        val trabajos = TrabajosEnVivo(trabajo("t1", EstadoTrabajo.PENDIENTE))
        val vm = crearViewModel(trabajos)

        vm.anular()

        assertTrue(vm.anulado.value)
        assertNull(trabajos.trabajos.value["t1"])
        assertNull(vm.mensaje.value)
    }

    @Test
    fun anular_completado_noBorraYMuestraElError() {
        val trabajos = TrabajosEnVivo(trabajo("t1", EstadoTrabajo.COMPLETADO))
        val vm = crearViewModel(trabajos, Resultados(resultado("t1", Veredicto.APROBADO)))

        vm.anular()

        assertTrue(!vm.anulado.value)
        assertNotNull(trabajos.trabajos.value["t1"])
        assertEquals(
            "Solo se pueden anular trabajos pendientes. Este ya fue inspeccionado.",
            vm.mensaje.value
        )
    }

    private companion object {
        val supervisor = Usuario(id = "sup1", nombre = "Sup", rol = Rol.SUPERVISOR, zona = Zona.CAPITAL)
        val inspector = Usuario(id = "insp1", nombre = "Juan Pérez", rol = Rol.INSPECTOR, zona = Zona.CAPITAL)
        val inspector2 = Usuario(id = "insp2", nombre = "Laura Gómez", rol = Rol.INSPECTOR, zona = Zona.CAPITAL)
        val dibujanteA = Usuario(id = "dibA", nombre = "Ana Gómez", rol = Rol.DIBUJANTE, zona = Zona.CAPITAL)
        val dibujanteB = Usuario(id = "dibB", nombre = "Beto Díaz", rol = Rol.DIBUJANTE, zona = Zona.CAPITAL)

        fun trabajo(
            id: String,
            estado: EstadoTrabajo,
            inspectorId: String? = "insp1",
            pitOrigen: String? = null
        ) = Trabajo(
            id = id,
            nroPit = "PIT-$id",
            pitOrigen = pitOrigen,
            servicio = "Svc",
            tipoPedido = "Tipo",
            direccion = "Dir $id",
            entreCalles = null,
            partido = null,
            cliente = null,
            nroCliente = null,
            telefonos = emptyList(),
            representanteTecnico = null,
            vencimiento = Instant.parse("2026-11-20T12:00:00Z"),
            estado = estado,
            inspectorId = inspectorId,
            latitud = null,
            longitud = null
        )

        fun resultado(trabajoId: String, veredicto: Veredicto) = Resultado(
            trabajoId = trabajoId,
            inspectorId = "insp1",
            veredicto = veredicto,
            observaciones = "Obs",
            fecha = Instant.parse("2026-11-21T12:00:00Z"),
            sync = SyncEstado.SINCRONIZADO,
            fotos = emptyList()
        )
    }
}
