package com.example.inspectrack.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.inspectrack.di.AppContainer
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.usecase.SinEnviar
import com.example.inspectrack.presentation.ViewModelFactory
import com.example.inspectrack.presentation.arranque.ArranqueScreen
import com.example.inspectrack.presentation.arranque.ArranqueViewModel
import com.example.inspectrack.presentation.components.ConfirmarCerrarSesionDialog
import com.example.inspectrack.presentation.components.SeccionSupervisor
import com.example.inspectrack.presentation.dibujante.DibujanteDetalleScreen
import com.example.inspectrack.presentation.dibujante.DibujanteDetalleViewModel
import com.example.inspectrack.presentation.dibujante.DibujanteListaScreen
import com.example.inspectrack.presentation.dibujante.DibujanteListaViewModel
import com.example.inspectrack.presentation.inspector.DetalleScreen
import com.example.inspectrack.presentation.inspector.DetalleViewModel
import com.example.inspectrack.presentation.inspector.ListaScreen
import com.example.inspectrack.presentation.inspector.ListaViewModel
import com.example.inspectrack.presentation.inspector.MapaScreen
import com.example.inspectrack.presentation.inspector.MapaViewModel
import com.example.inspectrack.presentation.inspector.RegistrarScreen
import com.example.inspectrack.presentation.inspector.RegistrarViewModel
import com.example.inspectrack.presentation.login.LoginScreen
import com.example.inspectrack.presentation.login.LoginViewModel
import com.example.inspectrack.presentation.ruta.RutaScreen
import com.example.inspectrack.presentation.ruta.RutaViewModel
import com.example.inspectrack.presentation.supervisor.ImportarScreen
import com.example.inspectrack.presentation.supervisor.ImportarViewModel
import com.example.inspectrack.presentation.supervisor.InspectoresScreen
import com.example.inspectrack.presentation.supervisor.InspectoresViewModel
import com.example.inspectrack.presentation.supervisor.PanelScreen
import com.example.inspectrack.presentation.supervisor.PanelViewModel
import com.example.inspectrack.presentation.supervisor.RealizadosScreen
import com.example.inspectrack.presentation.supervisor.RealizadosViewModel
import com.example.inspectrack.presentation.supervisor.SupervisorDetalleScreen
import com.example.inspectrack.presentation.supervisor.SupervisorDetalleViewModel
import com.example.inspectrack.presentation.supervisor.TrabajosInspectorScreen
import com.example.inspectrack.presentation.supervisor.TrabajosInspectorViewModel
import kotlinx.coroutines.launch

/** Rutas de la app. Las que llevan `{trabajoId}` reciben el id del trabajo como argumento. */
object Rutas {
    const val ARRANQUE = "arranque"
    const val LOGIN = "login"
    const val LISTA = "lista"
    const val MAPA = "mapa"
    const val DETALLE = "detalle/{trabajoId}"
    const val REGISTRAR = "registrar/{trabajoId}"
    const val PANEL = "panel"
    const val IMPORTAR = "importar"
    const val SUPERVISOR_DETALLE = "panel/detalle/{trabajoId}"
    const val DIBUJANTE_LISTA = "dibujante"
    const val DIBUJANTE_DETALLE = "dibujante/detalle/{trabajoId}"
    /** El inspector arma (o ve) su propia ruta. */
    const val MI_RUTA = "ruta"
    const val REALIZADOS = "realizados"
    const val INSPECTORES = "inspectores"
    const val INSPECTOR_TRABAJOS = "inspectores/{inspectorId}"
    /** El supervisor le arma la ruta a un inspector. */
    const val RUTA_INSPECTOR = "inspectores/{inspectorId}/ruta"

    const val ARG_TRABAJO_ID = "trabajoId"
    const val ARG_INSPECTOR_ID = "inspectorId"

    fun detalle(trabajoId: String) = "detalle/$trabajoId"
    fun registrar(trabajoId: String) = "registrar/$trabajoId"
    fun dibujanteDetalle(trabajoId: String) = "dibujante/detalle/$trabajoId"
    fun supervisorDetalle(trabajoId: String) = "panel/detalle/$trabajoId"
    fun inspectorTrabajos(inspectorId: String) = "inspectores/$inspectorId"
    fun rutaInspector(inspectorId: String) = "inspectores/$inspectorId/ruta"
}

@Composable
fun AppNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val trabajoIdArg = listOf(navArgument(Rutas.ARG_TRABAJO_ID) { type = NavType.StringType })
    val inspectorIdArg = listOf(navArgument(Rutas.ARG_INSPECTOR_ID) { type = NavType.StringType })

    // Barra inferior del supervisor: el Panel queda siempre en la base del historial y cada sección
    // conserva su estado (filtros, scroll) al ir y volver.
    val irASeccionSupervisor: (SeccionSupervisor) -> Unit = { seccion ->
        when (seccion) {
            SeccionSupervisor.PANEL -> navController.popBackStack(Rutas.PANEL, inclusive = false)
            else -> navController.navigate(
                if (seccion == SeccionSupervisor.REALIZADOS) Rutas.REALIZADOS else Rutas.INSPECTORES
            ) {
                popUpTo(Rutas.PANEL) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Cierra la sesión (y borra el perfil guardado) y vuelve al Login borrando todo el historial.
    val scope = rememberCoroutineScope()
    val cerrarSesionAhora: () -> Unit = {
        scope.launch {
            container.authRepository.cerrarSesion()
            navController.navigate(Rutas.LOGIN) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Antes de cerrar sesión siempre se pide confirmación. Si quedan inspecciones (inspector) o
    // entregas de dibujo (dibujante) sin enviar, el diálogo además lo avisa, porque sin sesión no se
    // envían. null = no hay diálogo abierto.
    var sinEnviar by remember { mutableStateOf<SinEnviar?>(null) }
    val cerrarSesion: () -> Unit = {
        scope.launch {
            sinEnviar = container.contarInspeccionesSinEnviarUseCase()
        }
    }

    sinEnviar?.let { pendientes ->
        ConfirmarCerrarSesionDialog(
            cantidad = pendientes.cantidad,
            sonEntregasDeDibujo = pendientes.sonEntregasDeDibujo,
            onConfirmar = {
                sinEnviar = null
                cerrarSesionAhora()
            },
            onCancelar = { sinEnviar = null }
        )
    }

    // Lista para el inspector, Panel para el supervisor, sus dibujos para el dibujante. Saca del
    // historial la pantalla anterior (Arranque o Login) para que "atrás" no vuelva a ella.
    val entrarSegunRol: (Usuario, String) -> Unit = { usuario, rutaAnterior ->
        val destino = when (usuario.rol) {
            Rol.INSPECTOR -> Rutas.LISTA
            Rol.SUPERVISOR -> Rutas.PANEL
            Rol.DIBUJANTE -> Rutas.DIBUJANTE_LISTA
        }
        navController.navigate(destino) {
            popUpTo(rutaAnterior) { inclusive = true }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Rutas.ARRANQUE,
        modifier = modifier
    ) {
        // Pantalla de carga: si quedó una sesión iniciada, saltea el Login (funciona sin conexión).
        composable(Rutas.ARRANQUE) {
            val vm: ArranqueViewModel = viewModel(
                factory = ViewModelFactory(container) { ArranqueViewModel(it.authRepository) }
            )
            ArranqueScreen(
                viewModel = vm,
                onSesionRecuperada = { usuario -> entrarSegunRol(usuario, Rutas.ARRANQUE) },
                onIrAlLogin = {
                    navController.navigate(Rutas.LOGIN) {
                        popUpTo(Rutas.ARRANQUE) { inclusive = true }
                    }
                }
            )
        }

        composable(Rutas.LOGIN) {
            val vm: LoginViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    LoginViewModel(it.authRepository, it.conectividadRepository)
                }
            )
            LoginScreen(
                viewModel = vm,
                onLoginExitoso = { usuario -> entrarSegunRol(usuario, Rutas.LOGIN) }
            )
        }

        // ---------- Inspector ----------
        composable(Rutas.LISTA) {
            val vm: ListaViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    ListaViewModel(
                        it.obtenerTrabajosPriorizadosUseCase,
                        it.obtenerTrabajosCompletadosUseCase,
                        it.authRepository,
                        it.conectividadRepository
                    )
                }
            )
            ListaScreen(
                viewModel = vm,
                onTrabajoClick = { trabajoId -> navController.navigate(Rutas.detalle(trabajoId)) },
                onPerfilClick = cerrarSesion,
                onMapaClick = {
                    navController.navigate(Rutas.MAPA) { launchSingleTop = true }
                },
                onArmarRutaClick = { navController.navigate(Rutas.MI_RUTA) { launchSingleTop = true } }
            )
        }

        composable(Rutas.MI_RUTA) {
            val vm: RutaViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    RutaViewModel(
                        inspectorId = null,
                        autor = AutorRuta.INSPECTOR,
                        trabajoRepository = it.trabajoRepository,
                        authRepository = it.authRepository,
                        conectividadRepository = it.conectividadRepository,
                        armarRutaUseCase = it.armarRutaUseCase
                    )
                }
            )
            RutaScreen(viewModel = vm, onBackClick = { navController.popBackStack() })
        }

        composable(Rutas.MAPA) {
            val vm: MapaViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    MapaViewModel(
                        it.obtenerTrabajosPriorizadosUseCase,
                        it.obtenerTrabajosCompletadosUseCase,
                        it.authRepository,
                        it.conectividadRepository
                    )
                }
            )
            MapaScreen(
                viewModel = vm,
                onVerDetalleClick = { trabajoId -> navController.navigate(Rutas.detalle(trabajoId)) },
                // Lista siempre queda debajo del Mapa en el historial, así que volver es sacar el Mapa.
                onListaClick = { navController.popBackStack(Rutas.LISTA, inclusive = false) },
                onPerfilClick = cerrarSesion
            )
        }

        composable(Rutas.DETALLE, arguments = trabajoIdArg) { entry ->
            val trabajoId = entry.arguments?.getString(Rutas.ARG_TRABAJO_ID).orEmpty()
            val vm: DetalleViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    DetalleViewModel(
                        trabajoId,
                        it.trabajoRepository,
                        it.verHistorialUseCase,
                        it.resultadoRepository,
                        it.conectividadRepository,
                        it.authRepository,
                        it.marcarClienteAusenteUseCase
                    )
                }
            )
            DetalleScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onRegistrarResultadoClick = { id -> navController.navigate(Rutas.registrar(id)) },
                // Cliente ausente: la siguiente parada reemplaza a esta, así "atrás" vuelve a la lista.
                onIrAParada = { id ->
                    navController.navigate(Rutas.detalle(id)) {
                        popUpTo(Rutas.DETALLE) { inclusive = true }
                    }
                },
                onVolverALista = { navController.popBackStack(Rutas.LISTA, inclusive = false) }
            )
        }

        composable(Rutas.REGISTRAR, arguments = trabajoIdArg) { entry ->
            val trabajoId = entry.arguments?.getString(Rutas.ARG_TRABAJO_ID).orEmpty()
            val vm: RegistrarViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    RegistrarViewModel(
                        trabajoId,
                        it.registrarResultadoUseCase,
                        it.trabajoRepository,
                        it.authRepository,
                        it.conectividadRepository,
                        it.fotoRepository
                    )
                }
            )
            RegistrarScreen(
                viewModel = vm,
                onCerrarClick = { navController.popBackStack() },
                // Vuelve directo a la Lista, sacando Detalle y Registrar del historial.
                onVolverAMisTrabajos = { navController.popBackStack(Rutas.LISTA, inclusive = false) }
            )
        }

        // ---------- Supervisor ----------
        composable(Rutas.PANEL) {
            val vm: PanelViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    PanelViewModel(
                        it.trabajoRepository,
                        it.resultadoRepository,
                        it.authRepository,
                        it.conectividadRepository,
                        it.derivarADibujoUseCase,
                        it.cambiarDibujanteUseCase,
                        it.cancelarDerivacionUseCase,
                        cargarDatosDemo = it.cargadorDatosDemo?.let { cargador -> cargador::cargar }
                    )
                }
            )
            PanelScreen(
                viewModel = vm,
                onPerfilClick = cerrarSesion,
                onImportarClick = { navController.navigate(Rutas.IMPORTAR) },
                onTrabajoClick = { trabajoId -> navController.navigate(Rutas.supervisorDetalle(trabajoId)) },
                onSeccionClick = irASeccionSupervisor
            )
        }

        composable(Rutas.REALIZADOS) {
            val vm: RealizadosViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    RealizadosViewModel(it.obtenerRealizadosUseCase, it.authRepository, it.conectividadRepository)
                }
            )
            RealizadosScreen(
                viewModel = vm,
                onTrabajoClick = { trabajoId -> navController.navigate(Rutas.supervisorDetalle(trabajoId)) },
                onSeccionClick = irASeccionSupervisor,
                onPerfilClick = cerrarSesion
            )
        }

        composable(Rutas.INSPECTORES) {
            val vm: InspectoresViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    InspectoresViewModel(it.trabajoRepository, it.authRepository, it.conectividadRepository)
                }
            )
            InspectoresScreen(
                viewModel = vm,
                onInspectorClick = { id -> navController.navigate(Rutas.inspectorTrabajos(id)) },
                onSeccionClick = irASeccionSupervisor,
                onPerfilClick = cerrarSesion
            )
        }

        composable(Rutas.INSPECTOR_TRABAJOS, arguments = inspectorIdArg) { entry ->
            val inspectorId = entry.arguments?.getString(Rutas.ARG_INSPECTOR_ID).orEmpty()
            val vm: TrabajosInspectorViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    TrabajosInspectorViewModel(inspectorId, it.trabajoRepository, it.authRepository, it.conectividadRepository)
                }
            )
            TrabajosInspectorScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onTrabajoClick = { trabajoId -> navController.navigate(Rutas.supervisorDetalle(trabajoId)) },
                onArmarRutaClick = { id -> navController.navigate(Rutas.rutaInspector(id)) }
            )
        }

        composable(Rutas.RUTA_INSPECTOR, arguments = inspectorIdArg) { entry ->
            val inspectorId = entry.arguments?.getString(Rutas.ARG_INSPECTOR_ID).orEmpty()
            val vm: RutaViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    RutaViewModel(
                        inspectorId = inspectorId,
                        autor = AutorRuta.SUPERVISOR,
                        trabajoRepository = it.trabajoRepository,
                        authRepository = it.authRepository,
                        conectividadRepository = it.conectividadRepository,
                        armarRutaUseCase = it.armarRutaUseCase
                    )
                }
            )
            RutaScreen(viewModel = vm, onBackClick = { navController.popBackStack() })
        }

        composable(Rutas.SUPERVISOR_DETALLE, arguments = trabajoIdArg) { entry ->
            val trabajoId = entry.arguments?.getString(Rutas.ARG_TRABAJO_ID).orEmpty()
            val vm: SupervisorDetalleViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    SupervisorDetalleViewModel(
                        trabajoId,
                        it.trabajoRepository,
                        it.resultadoRepository,
                        it.verHistorialUseCase,
                        it.authRepository,
                        it.conectividadRepository,
                        it.derivarADibujoUseCase,
                        it.cambiarDibujanteUseCase,
                        it.cancelarDerivacionUseCase,
                        it.reasignarTrabajoUseCase,
                        it.anularTrabajoUseCase,
                        it.cambiarImportanciaUseCase
                    )
                }
            )
            SupervisorDetalleScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Rutas.IMPORTAR) {
            val vm: ImportarViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    ImportarViewModel(
                        it.importarSegenUseCase,
                        it.asignarTrabajoUseCase,
                        it.trabajoRepository,
                        it.authRepository,
                        it.conectividadRepository
                    )
                }
            )
            ImportarScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onVerPanelClick = { navController.popBackStack(Rutas.PANEL, inclusive = false) }
            )
        }

        // ---------- Dibujante ----------
        composable(Rutas.DIBUJANTE_LISTA) {
            val vm: DibujanteListaViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    DibujanteListaViewModel(
                        it.authRepository,
                        it.conectividadRepository,
                        it.obtenerTrabajosDibujanteUseCase
                    )
                }
            )
            DibujanteListaScreen(
                viewModel = vm,
                onTrabajoClick = { trabajoId -> navController.navigate(Rutas.dibujanteDetalle(trabajoId)) },
                // Avisa si quedan entregas de dibujo sin enviar, igual que con el inspector.
                onPerfilClick = cerrarSesion
            )
        }

        composable(Rutas.DIBUJANTE_DETALLE, arguments = trabajoIdArg) { entry ->
            val trabajoId = entry.arguments?.getString(Rutas.ARG_TRABAJO_ID).orEmpty()
            val vm: DibujanteDetalleViewModel = viewModel(
                factory = ViewModelFactory(container) {
                    DibujanteDetalleViewModel(
                        trabajoId,
                        it.trabajoRepository,
                        it.resultadoRepository,
                        it.authRepository,
                        it.conectividadRepository,
                        it.entregarDibujoUseCase
                    )
                }
            )
            DibujanteDetalleScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
