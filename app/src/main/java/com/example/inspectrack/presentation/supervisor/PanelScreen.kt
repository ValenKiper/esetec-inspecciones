package com.example.inspectrack.presentation.supervisor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.SeccionSupervisor
import com.example.inspectrack.presentation.components.SkeletonCard
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.SupervisorBottomBar
import com.example.inspectrack.presentation.components.lineaPitServicio
import com.example.inspectrack.presentation.components.textoVencimiento
import com.example.inspectrack.presentation.components.unirConPunto
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.PrimaryBlueContainer
import com.example.inspectrack.presentation.theme.StatusEnPlazoGreen
import com.example.inspectrack.presentation.theme.StatusVenceProntoAmber
import com.example.inspectrack.presentation.theme.StatusVenceProntoContainer
import com.example.inspectrack.presentation.theme.StatusVencidoContainer
import com.example.inspectrack.presentation.theme.StatusVencidoRed
import java.time.Instant

@Composable
fun PanelScreen(
    viewModel: PanelViewModel,
    onPerfilClick: () -> Unit,
    onImportarClick: () -> Unit,
    onTrabajoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSeccionClick: (SeccionSupervisor) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val zonaSupervisor by viewModel.zonaSupervisor.collectAsState()
    val contadorPendientes by viewModel.contadorPendientes.collectAsState()
    val contadorPorVencer by viewModel.contadorPorVencer.collectAsState()
    val contadorVencidos by viewModel.contadorVencidos.collectAsState()
    val inspectorFiltro by viewModel.inspectorFiltro.collectAsState()
    val filtroPorVencer by viewModel.filtroPorVencer.collectAsState()
    val listaInspectores by viewModel.listaInspectores.collectAsState()
    val estadoDatosDemo by viewModel.estadoDatosDemo.collectAsState()
    val listaDibujantes by viewModel.listaDibujantes.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()

    PanelContent(
        uiState = uiState,
        sinConexion = sinConexion,
        zonaSupervisor = zonaSupervisor,
        contadorPendientes = contadorPendientes,
        contadorPorVencer = contadorPorVencer,
        contadorVencidos = contadorVencidos,
        inspectorFiltro = inspectorFiltro,
        filtroPorVencer = filtroPorVencer,
        listaInspectores = listaInspectores,
        onSeleccionarInspector = viewModel::seleccionarInspectorFiltro,
        onToggleFiltroPorVencer = viewModel::toggleFiltroPorVencer,
        onPerfilClick = onPerfilClick,
        onImportarClick = onImportarClick,
        onReintentar = viewModel::reintentar,
        estadoDatosDemo = estadoDatosDemo,
        onCargarDatosDemo = if (viewModel.datosDemoDisponible) viewModel::cargarDatosDemo else null,
        listaDibujantes = listaDibujantes,
        onDerivarADibujo = viewModel::derivarADibujo,
        onCambiarDibujante = viewModel::cambiarDibujante,
        onCancelarDerivacion = viewModel::cancelarDerivacion,
        mensaje = mensaje,
        onMensajeMostrado = viewModel::mensajeMostrado,
        onQuitarFiltros = viewModel::quitarFiltros,
        onTrabajoClick = onTrabajoClick,
        modifier = modifier,
        onSeccionClick = onSeccionClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelContent(
    uiState: UiState<List<ItemTrabajoPanel>>,
    sinConexion: Boolean,
    zonaSupervisor: String,
    contadorPendientes: Int,
    contadorPorVencer: Int,
    contadorVencidos: Int,
    inspectorFiltro: String?,
    filtroPorVencer: Boolean,
    listaInspectores: List<Pair<String, String>>,
    onSeleccionarInspector: (String?) -> Unit,
    onToggleFiltroPorVencer: () -> Unit,
    onPerfilClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    onImportarClick: () -> Unit = {},
    estadoDatosDemo: EstadoDatosDemo = EstadoDatosDemo.Inactivo,
    /** null = no se muestra el botón de datos de demo. */
    onCargarDatosDemo: (() -> Unit)? = null,
    listaDibujantes: List<Usuario> = emptyList(),
    onDerivarADibujo: (trabajoId: String, dibujante: Usuario) -> Unit = { _, _ -> },
    onCambiarDibujante: (trabajoId: String, dibujante: Usuario) -> Unit = { _, _ -> },
    onCancelarDerivacion: (trabajoId: String) -> Unit = {},
    /** Error de la última derivación, se muestra en un Snackbar. */
    mensaje: String? = null,
    onMensajeMostrado: () -> Unit = {},
    onQuitarFiltros: () -> Unit = {},
    /** Abre el Detalle del trabajo. */
    onTrabajoClick: (String) -> Unit = {},
    onSeccionClick: (SeccionSupervisor) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) {
        if (mensaje != null) {
            snackbarHostState.showSnackbar(mensaje)
            onMensajeMostrado()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            SupervisorBottomBar(seccionActual = SeccionSupervisor.PANEL, onSeccionClick = onSeccionClick)
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = unirConPunto("Panel", zonaSupervisor),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onImportarClick) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Importar SEGEN",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    IconButton(onClick = onPerfilClick) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Perfil supervisor",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryBlue
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (sinConexion) {
                ConnectivityBanner()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tres contadores superiores
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContadorCard(
                        titulo = "Pendientes",
                        valor = contadorPendientes,
                        backgroundColor = PrimaryBlueContainer,
                        contentColor = PrimaryBlue,
                        modifier = Modifier.weight(1f)
                    )
                    ContadorCard(
                        titulo = "Por vencer",
                        valor = contadorPorVencer,
                        backgroundColor = StatusVenceProntoContainer,
                        contentColor = StatusVenceProntoAmber,
                        modifier = Modifier.weight(1f)
                    )
                    ContadorCard(
                        titulo = "Vencidos",
                        valor = contadorVencidos,
                        backgroundColor = StatusVencidoContainer,
                        contentColor = StatusVencidoRed,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Filtros
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dropdown Inspectores
                    var dropdownExpanded by remember { mutableStateOf(false) }
                    val nombreFiltroActual = if (inspectorFiltro == null) {
                        "Todos los inspectores"
                    } else {
                        listaInspectores.find { it.first == inspectorFiltro }?.second ?: "Todos los inspectores"
                    }

                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(text = nombreFiltroActual)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null
                            )
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Todos los inspectores") },
                                onClick = {
                                    onSeleccionarInspector(null)
                                    dropdownExpanded = false
                                }
                            )
                            listaInspectores.forEach { (id, nombre) ->
                                DropdownMenuItem(
                                    text = { Text(nombre) },
                                    onClick = {
                                        onSeleccionarInspector(id)
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Chip "Por vencer"
                    FilterChip(
                        selected = filtroPorVencer,
                        onClick = onToggleFiltroPorVencer,
                        label = { Text("Por vencer") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }

                if (onCargarDatosDemo != null) {
                    BotonDatosDemo(estado = estadoDatosDemo, onClick = onCargarDatosDemo)
                }
            }

            // Lista de tarjetas del panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (uiState) {
                    is UiState.Loading -> {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SkeletonCard()
                            SkeletonCard()
                            SkeletonCard()
                        }
                    }

                    is UiState.Empty -> {
                        val hayFiltros = inspectorFiltro != null || filtroPorVencer
                        if (hayFiltros) {
                            StateMessage(
                                icono = Icons.Default.FilterList,
                                titulo = "Ningún trabajo con estos filtros",
                                texto = "Probá con otro inspector o quitá los filtros para ver todos los trabajos.",
                                botonTexto = "Quitar filtros",
                                onClick = onQuitarFiltros
                            )
                        } else {
                            StateMessage(
                                icono = Icons.Default.Inbox,
                                titulo = "Todavía no hay trabajos",
                                texto = "Importá un SEGEN para crear y asignar el primero."
                            )
                        }
                    }

                    is UiState.Error -> {
                        ErrorDeCargaMessage(
                            error = uiState,
                            titulo = "Error al cargar el panel",
                            onReintentar = onReintentar
                        )
                    }

                    is UiState.Content -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = uiState.data,
                                key = { it.trabajo.id }
                            ) { item ->
                                CardTrabajoPanel(
                                    item = item,
                                    listaDibujantes = listaDibujantes,
                                    onDerivarADibujo = { dibujante -> onDerivarADibujo(item.trabajo.id, dibujante) },
                                    onCambiarDibujante = { dibujante -> onCambiarDibujante(item.trabajo.id, dibujante) },
                                    onCancelarDerivacion = { onCancelarDerivacion(item.trabajo.id) },
                                    onClick = { onTrabajoClick(item.trabajo.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Solo builds debug: sube a Firestore los trabajos de prueba. */
@Composable
private fun BotonDatosDemo(estado: EstadoDatosDemo, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(
            onClick = onClick,
            enabled = estado !is EstadoDatosDemo.Cargando,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
        ) {
            Text(if (estado is EstadoDatosDemo.Cargando) "Cargando datos de demo…" else "Cargar datos de demo")
        }
        when (estado) {
            is EstadoDatosDemo.Listo -> Text(
                text = estado.mensaje,
                style = MaterialTheme.typography.bodySmall,
                color = StatusEnPlazoGreen
            )
            is EstadoDatosDemo.Fallo -> Text(
                text = estado.mensaje,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            else -> Unit
        }
    }
}

@Composable
private fun ContadorCard(
    titulo: String,
    valor: Int,
    backgroundColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = valor.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = titulo,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
        }
    }
}

@Composable
private fun CardTrabajoPanel(
    item: ItemTrabajoPanel,
    listaDibujantes: List<Usuario> = emptyList(),
    onDerivarADibujo: (Usuario) -> Unit = {},
    onCambiarDibujante: (Usuario) -> Unit = {},
    onCancelarDerivacion: () -> Unit = {},
    onClick: () -> Unit = {}
) {
    val trabajo = item.trabajo
    val resultado = item.resultado

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trabajo.direccion,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EstadoTrabajoBadge(trabajo = trabajo, resultado = resultado)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = lineaPitServicio(trabajo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inspector: ${item.inspectorNombre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = textoVencimiento(trabajo.vencimiento),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ---------- Dibujo ----------
            when (trabajo.estado) {
                EstadoTrabajo.COMPLETADO -> {
                    // Solo las inspecciones aprobadas se pueden derivar a dibujo.
                    if (resultado?.veredicto == Veredicto.APROBADO) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SelectorDibujante(
                            texto = "Derivar a dibujo",
                            trabajo = trabajo,
                            dibujantes = listaDibujantes,
                            onConfirmado = onDerivarADibujo
                        )
                    }
                }

                EstadoTrabajo.EN_DIBUJO -> {
                    trabajo.fechaDerivacion?.let { fecha ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Derivado el ${formatearFechaPanel(fecha)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Si el supervisor se equivocó: pasarlo a otro dibujante o deshacer la derivación.
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectorDibujante(
                            texto = "Cambiar dibujante",
                            trabajo = trabajo,
                            dibujantes = listaDibujantes.filter { it.id != trabajo.dibujanteId },
                            onConfirmado = onCambiarDibujante,
                            modifier = Modifier.weight(1f)
                        )
                        BotonCancelarDerivacion(
                            trabajo = trabajo,
                            onConfirmado = onCancelarDerivacion,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                EstadoTrabajo.DIBUJO_ENTREGADO -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    EntregaDibujo(trabajo = trabajo)
                }

                EstadoTrabajo.PENDIENTE -> Unit
            }
        }
    }
}

// PREVIEWS

@Preview(showBackground = true, name = "Panel - Botón datos de demo (debug)")
@Composable
fun PanelScreenDatosDemoPreview() {
    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Empty,
            sinConexion = false,
            zonaSupervisor = "Capital",
            contadorPendientes = 0,
            contadorPorVencer = 0,
            contadorVencidos = 0,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = emptyList(),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {},
            estadoDatosDemo = EstadoDatosDemo.Listo("Listo: 6 trabajos y 1 resultado de historial para Juan Pérez."),
            onCargarDatosDemo = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PanelScreenLoadingPreview() {
    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Loading,
            sinConexion = false,
            zonaSupervisor = "Capital",
            contadorPendientes = 0,
            contadorPorVencer = 0,
            contadorVencidos = 0,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = emptyList(),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PanelScreenEmptyPreview() {
    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Empty,
            sinConexion = false,
            zonaSupervisor = "Capital",
            contadorPendientes = 0,
            contadorPorVencer = 0,
            contadorVencidos = 0,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = emptyList(),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PanelScreenContentPreview() {
    val itemsEjemplo = listOf(
        ItemTrabajoPanel(
            trabajo = Trabajo(
                id = "1",
                nroPit = "2600035871",
                pitOrigen = null,
                servicio = "Electricidad",
                tipoPedido = "Acometida",
                direccion = "Av. Rivadavia 6120",
                entreCalles = null,
                partido = "CABA",
                cliente = "Carlos Rodríguez",
                nroCliente = "10203",
                telefonos = emptyList(),
                representanteTecnico = null,
                vencimiento = Instant.now().minusSeconds(86400),
                estado = EstadoTrabajo.PENDIENTE,
                inspectorId = "insp1",
                latitud = null,
                longitud = null
            ),
            inspectorNombre = "Juan Pérez",
            urgencia = Urgencia.VENCIDO
        ),
        ItemTrabajoPanel(
            trabajo = Trabajo(
                id = "5",
                nroPit = "2600034871",
                pitOrigen = null,
                servicio = "Medidor Trifásico",
                tipoPedido = "Inspección Inicial",
                direccion = "Alberdi 1450",
                entreCalles = null,
                partido = "CABA",
                cliente = "Empresa S.A.",
                nroCliente = "40506",
                telefonos = emptyList(),
                representanteTecnico = null,
                vencimiento = Instant.now().minusSeconds(86400 * 10),
                estado = EstadoTrabajo.COMPLETADO,
                inspectorId = "insp1",
                latitud = null,
                longitud = null
            ),
            resultado = Resultado(
                trabajoId = "5",
                inspectorId = "insp1",
                veredicto = Veredicto.RECHAZADO,
                observaciones = "Falta tapa en caja de medidor",
                fecha = Instant.now(),
                sync = SyncEstado.SINCRONIZADO,
                fotos = emptyList()
            ),
            inspectorNombre = "Juan Pérez",
            urgencia = Urgencia.EN_PLAZO
        )
    )

    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Content(itemsEjemplo),
            sinConexion = false,
            zonaSupervisor = "Capital",
            contadorPendientes = 4,
            contadorPorVencer = 2,
            contadorVencidos = 1,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = listOf("insp1" to "Juan Pérez"),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PanelScreenContentOfflinePreview() {
    val itemsEjemplo = listOf(
        ItemTrabajoPanel(
            trabajo = Trabajo(
                id = "1",
                nroPit = "2600035871",
                pitOrigen = null,
                servicio = "Electricidad",
                tipoPedido = "Acometida",
                direccion = "Av. Rivadavia 6120",
                entreCalles = null,
                partido = "CABA",
                cliente = null,
                nroCliente = null,
                telefonos = emptyList(),
                representanteTecnico = null,
                vencimiento = Instant.now(),
                estado = EstadoTrabajo.PENDIENTE,
                inspectorId = "insp1",
                latitud = null,
                longitud = null
            ),
            inspectorNombre = "Juan Pérez"
        )
    )

    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Content(itemsEjemplo),
            sinConexion = true,
            zonaSupervisor = "Capital",
            contadorPendientes = 1,
            contadorPorVencer = 1,
            contadorVencidos = 0,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = listOf("insp1" to "Juan Pérez"),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PanelScreenErrorPreview() {
    InspecTrackTheme {
        PanelContent(
            uiState = UiState.Error("No se pudo obtener la lista consolidada de trabajos."),
            sinConexion = false,
            zonaSupervisor = "Capital",
            contadorPendientes = 0,
            contadorPorVencer = 0,
            contadorVencidos = 0,
            inspectorFiltro = null,
            filtroPorVencer = false,
            listaInspectores = emptyList(),
            onSeleccionarInspector = {},
            onToggleFiltroPorVencer = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}
