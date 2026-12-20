package com.example.inspectrack.presentation.supervisor

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.Rol
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Zona
import com.example.inspectrack.domain.model.rutaArmadaPorSupervisor
import com.example.inspectrack.domain.model.tieneRuta
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.JobCard
import com.example.inspectrack.presentation.components.SeccionSupervisor
import com.example.inspectrack.presentation.components.SkeletonCard
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.SupervisorBottomBar
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.StatusVenceProntoAmber
import com.example.inspectrack.presentation.theme.StatusVencidoRed

// ---------- Lista de inspectores ----------

@Composable
fun InspectoresScreen(
    viewModel: InspectoresViewModel,
    onInspectorClick: (String) -> Unit,
    onSeccionClick: (SeccionSupervisor) -> Unit,
    onPerfilClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val busqueda by viewModel.busqueda.collectAsState()
    InspectoresContent(
        uiState = uiState,
        sinConexion = sinConexion,
        busqueda = busqueda,
        onBuscar = viewModel::buscar,
        onInspectorClick = onInspectorClick,
        onSeccionClick = onSeccionClick,
        onPerfilClick = onPerfilClick,
        onReintentar = viewModel::reintentar,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectoresContent(
    uiState: UiState<List<ResumenInspector>>,
    sinConexion: Boolean,
    busqueda: String,
    onBuscar: (String) -> Unit,
    onInspectorClick: (String) -> Unit,
    onSeccionClick: (SeccionSupervisor) -> Unit,
    onPerfilClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Inspectores", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onPerfilClick) {
                        Icon(Icons.Default.AccountCircle, "Perfil supervisor", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        },
        bottomBar = {
            SupervisorBottomBar(seccionActual = SeccionSupervisor.INSPECTORES, onSeccionClick = onSeccionClick)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (sinConexion) ConnectivityBanner()
            OutlinedTextField(
                value = busqueda,
                onValueChange = onBuscar,
                placeholder = { Text("Buscar inspector") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (busqueda.isNotEmpty()) {
                        IconButton(onClick = { onBuscar("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Borrar búsqueda")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (uiState) {
                    is UiState.Loading -> Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) { SkeletonCard(); SkeletonCard() }

                    is UiState.Empty -> StateMessage(
                        icono = Icons.Default.PersonSearch,
                        titulo = if (busqueda.isBlank()) "No hay inspectores" else "Ningún inspector se llama así",
                        texto = if (busqueda.isBlank()) "Los inspectores se cargan desde la consola de Firebase."
                        else "Revisá el nombre o borrá la búsqueda."
                    )

                    is UiState.Error -> ErrorDeCargaMessage(uiState, "Error al cargar los inspectores", onReintentar)

                    is UiState.Content -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.data, key = { it.inspector.id }) { resumen ->
                            CardInspector(resumen, onClick = { onInspectorClick(resumen.inspector.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardInspector(resumen: ResumenInspector, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(resumen.inspector.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when (resumen.pendientes) {
                        0 -> "Sin trabajos pendientes"
                        1 -> "1 pendiente"
                        else -> "${resumen.pendientes} pendientes"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (resumen.vencidos > 0) {
                        Text("${resumen.vencidos} vencidos", style = MaterialTheme.typography.labelMedium, color = StatusVencidoRed)
                    }
                    if (resumen.porVencer > 0) {
                        Text("${resumen.porVencer} por vencer", style = MaterialTheme.typography.labelMedium, color = StatusVenceProntoAmber)
                    }
                    when (resumen.ruta) {
                        AutorRuta.SUPERVISOR -> Text("Ruta del supervisor", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue)
                        AutorRuta.INSPECTOR -> Text("Armó su ruta", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue)
                        null -> Unit
                    }
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

// ---------- Trabajos de un inspector ----------

@Composable
fun TrabajosInspectorScreen(
    viewModel: TrabajosInspectorViewModel,
    onBackClick: () -> Unit,
    onTrabajoClick: (String) -> Unit,
    onArmarRutaClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val nombre by viewModel.nombre.collectAsState()
    val tab by viewModel.tab.collectAsState()
    TrabajosInspectorContent(
        uiState = uiState,
        sinConexion = sinConexion,
        nombre = nombre,
        tab = tab,
        onTab = viewModel::seleccionarTab,
        onBackClick = onBackClick,
        onTrabajoClick = onTrabajoClick,
        onArmarRutaClick = { onArmarRutaClick(viewModel.inspectorId) },
        onReintentar = viewModel::reintentar,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrabajosInspectorContent(
    uiState: UiState<TrabajosInspectorUiData>,
    sinConexion: Boolean,
    nombre: String?,
    tab: Int,
    onTab: (Int) -> Unit,
    onBackClick: () -> Unit,
    onTrabajoClick: (String) -> Unit,
    onArmarRutaClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val datos = (uiState as? UiState.Content)?.data
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        nombre ?: "Inspector",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(selected = tab == 0, onClick = { onTab(0) }, text = { Text("Pendientes · ${datos?.pendientes?.size ?: 0}") })
                Tab(selected = tab == 1, onClick = { onTab(1) }, text = { Text("Completados · ${datos?.completados?.size ?: 0}") })
            }
            if (sinConexion) ConnectivityBanner()

            if (tab == 0 && datos != null && datos.pendientes.isNotEmpty()) {
                val pendientes = datos.pendientes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            pendientes.rutaArmadaPorSupervisor() -> "Ruta armada por el supervisor (obligatoria)"
                            pendientes.tieneRuta() -> "Ruta armada por el inspector"
                            else -> "Sin ruta · ordenados por vencimiento"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = onArmarRutaClick, modifier = Modifier.defaultMinSize(minHeight = 40.dp)) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (pendientes.rutaArmadaPorSupervisor()) "Editar ruta" else "Armar ruta")
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (uiState) {
                    is UiState.Loading -> Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) { SkeletonCard(); SkeletonCard() }

                    is UiState.Empty -> StateMessage(
                        icono = Icons.Default.Inbox,
                        titulo = "Sin trabajos asignados",
                        texto = "Este inspector todavía no tiene trabajos."
                    )

                    is UiState.Error -> ErrorDeCargaMessage(uiState, "Error al cargar los trabajos", onReintentar)

                    is UiState.Content -> {
                        val lista = if (tab == 0) uiState.data.pendientes else uiState.data.completados
                        if (lista.isEmpty()) {
                            StateMessage(
                                icono = Icons.Default.Inbox,
                                titulo = if (tab == 0) "Sin trabajos pendientes" else "Sin trabajos completados",
                                texto = if (tab == 0) "Este inspector no tiene trabajos por hacer." else "Todavía no completó ninguno."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(lista, key = { it.id }) { trabajo ->
                                    JobCard(trabajo = trabajo, onClick = { onTrabajoClick(trabajo.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun InspectoresScreenPreview() {
    InspecTrackTheme {
        InspectoresContent(
            uiState = UiState.Content(
                listOf(
                    ResumenInspector(Usuario("insp1", "Juan Pérez", Rol.INSPECTOR, Zona.entries.first()), 5, 1, 2, AutorRuta.SUPERVISOR)
                )
            ),
            sinConexion = false,
            busqueda = "",
            onBuscar = {},
            onInspectorClick = {},
            onSeccionClick = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}
