package com.example.inspectrack.presentation.supervisor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.usecase.TrabajoCompletado
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.SeccionSupervisor
import com.example.inspectrack.presentation.components.SkeletonCard
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.SupervisorBottomBar
import com.example.inspectrack.presentation.components.VeredictoChip
import com.example.inspectrack.presentation.components.lineaPitServicio
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val FORMATO_DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())

@Composable
fun RealizadosScreen(
    viewModel: RealizadosViewModel,
    onTrabajoClick: (String) -> Unit,
    onSeccionClick: (SeccionSupervisor) -> Unit,
    onPerfilClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val periodo by viewModel.periodo.collectAsState()
    val inspectorFiltro by viewModel.inspectorFiltro.collectAsState()
    val inspectores by viewModel.inspectores.collectAsState()

    RealizadosContent(
        uiState = uiState,
        sinConexion = sinConexion,
        periodo = periodo,
        hoy = viewModel.hoy(),
        inspectorFiltro = inspectorFiltro,
        inspectores = inspectores,
        onPeriodo = viewModel::seleccionarPeriodo,
        onInspector = viewModel::seleccionarInspector,
        onTrabajoClick = onTrabajoClick,
        onSeccionClick = onSeccionClick,
        onPerfilClick = onPerfilClick,
        onReintentar = viewModel::reintentar,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RealizadosContent(
    uiState: UiState<RealizadosUiData>,
    sinConexion: Boolean,
    periodo: PeriodoRealizados,
    hoy: LocalDate,
    inspectorFiltro: String?,
    inspectores: List<Pair<String, String>>,
    onPeriodo: (PeriodoRealizados) -> Unit,
    onInspector: (String?) -> Unit,
    onTrabajoClick: (String) -> Unit,
    onSeccionClick: (SeccionSupervisor) -> Unit,
    onPerfilClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var elegirFechas by rememberSaveable { mutableStateOf(false) }
    if (elegirFechas) {
        DialogoRangoFechas(
            inicial = periodo.dias(hoy),
            hoy = hoy,
            onConfirmar = { desde, hasta ->
                elegirFechas = false
                onPeriodo(PeriodoRealizados.Rango(desde, hasta))
            },
            onCancelar = { elegirFechas = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text("Realizados", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                },
                actions = {
                    IconButton(onClick = onPerfilClick) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Perfil supervisor",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        },
        bottomBar = {
            SupervisorBottomBar(seccionActual = SeccionSupervisor.REALIZADOS, onSeccionClick = onSeccionClick)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (sinConexion) ConnectivityBanner()

            // Período
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    PeriodoRealizados.Hoy to "Hoy",
                    PeriodoRealizados.Ayer to "Ayer",
                    PeriodoRealizados.EstaSemana to "Esta semana",
                    PeriodoRealizados.EsteMes to "Este mes"
                ).forEach { (opcion, texto) ->
                    FilterChip(
                        selected = periodo == opcion,
                        onClick = { onPeriodo(opcion) },
                        label = { Text(texto) }
                    )
                }
                FilterChip(
                    selected = periodo is PeriodoRealizados.Rango,
                    onClick = { elegirFechas = true },
                    label = { Text("Elegir fechas") },
                    leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            // Rango elegido e inspector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (desde, hasta) = periodo.dias(hoy)
                Text(
                    text = if (desde == hasta) FORMATO_DIA.format(desde)
                    else "Del ${FORMATO_DIA.format(desde)} al ${FORMATO_DIA.format(hasta)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                FiltroInspector(inspectorFiltro, inspectores, onInspector)
            }

            if (uiState is UiState.Content) {
                val d = uiState.data
                Text(
                    text = "${d.items.size} realizados · ${d.aprobados} aprobados · ${d.rechazados} rechazados",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (uiState) {
                    is UiState.Loading -> Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkeletonCard()
                        SkeletonCard()
                    }

                    is UiState.Empty -> StateMessage(
                        icono = Icons.Default.EventBusy,
                        titulo = "No hay trabajos realizados",
                        texto = if (inspectorFiltro != null) {
                            "Este inspector no registró inspecciones en el período elegido."
                        } else {
                            "Nadie registró inspecciones en el período elegido. Probá con otras fechas."
                        }
                    )

                    is UiState.Error -> ErrorDeCargaMessage(
                        error = uiState,
                        titulo = "Error al cargar los realizados",
                        onReintentar = onReintentar
                    )

                    is UiState.Content -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.data.items, key = { it.completado.trabajo.id }) { item ->
                            CardRealizado(item = item, onClick = { onTrabajoClick(item.completado.trabajo.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltroInspector(
    inspectorFiltro: String?,
    inspectores: List<Pair<String, String>>,
    onInspector: (String?) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { abierto = true },
            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
        ) {
            Text(
                text = inspectores.find { it.first == inspectorFiltro }?.second ?: "Todos",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(text = { Text("Todos los inspectores") }, onClick = {
                onInspector(null)
                abierto = false
            })
            inspectores.forEach { (id, nombre) ->
                DropdownMenuItem(text = { Text(nombre) }, onClick = {
                    onInspector(id)
                    abierto = false
                })
            }
        }
    }
}

@Composable
private fun CardRealizado(item: ItemRealizado, onClick: () -> Unit) {
    val trabajo = item.completado.trabajo
    val resultado = item.completado.resultado
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = trabajo.direccion,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (resultado != null) VeredictoChip(veredicto = resultado.veredicto)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = lineaPitServicio(trabajo, conTipoPedido = true),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = listOfNotNull(item.inspectorNombre, resultado?.fecha?.let { FORMATO_FECHA_HORA.format(it) })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Elegir desde y hasta (por ejemplo, del 24 del mes pasado a la fecha de cierre). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoRangoFechas(
    inicial: Pair<LocalDate, LocalDate>,
    hoy: LocalDate,
    onConfirmar: (LocalDate, LocalDate) -> Unit,
    onCancelar: () -> Unit
) {
    // El selector trabaja con milisegundos de la medianoche UTC de cada día.
    fun aMillis(dia: LocalDate) = dia.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun aDia(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
    val estado = rememberDateRangePickerState(
        initialSelectedStartDateMillis = aMillis(inicial.first),
        initialSelectedEndDateMillis = aMillis(inicial.second),
        yearRange = (hoy.year - 3)..hoy.year
    )
    DatePickerDialog(
        onDismissRequest = onCancelar,
        confirmButton = {
            val inicio = estado.selectedStartDateMillis
            TextButton(
                onClick = {
                    val desde = aDia(inicio!!)
                    onConfirmar(desde, estado.selectedEndDateMillis?.let(::aDia) ?: desde)
                },
                enabled = inicio != null
            ) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    ) {
        DateRangePicker(
            state = estado,
            title = { Text("Período", modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
            modifier = Modifier.weight(1f)
        )
    }
}

// PREVIEWS

@Preview(showBackground = true, heightDp = 700)
@Composable
fun RealizadosScreenPreview() {
    val trabajo = Trabajo(
        id = "1", nroPit = "2600035871", pitOrigen = null, servicio = "Electricidad", tipoPedido = "Acometida",
        direccion = "Av. Rivadavia 6120", entreCalles = null, partido = "CABA", cliente = null, nroCliente = null,
        telefonos = emptyList(), representanteTecnico = null, vencimiento = Instant.now(),
        estado = EstadoTrabajo.COMPLETADO, inspectorId = "insp1", latitud = null, longitud = null
    )
    val resultado = Resultado(
        trabajoId = "1", inspectorId = "insp1", veredicto = Veredicto.APROBADO, observaciones = "",
        fecha = Instant.now(), sync = SyncEstado.SINCRONIZADO, fotos = emptyList(), inspectorNombre = "Juan Pérez"
    )
    InspecTrackTheme {
        RealizadosContent(
            uiState = UiState.Content(
                RealizadosUiData(listOf(ItemRealizado(TrabajoCompletado(trabajo, resultado), "Juan Pérez")), 1, 0)
            ),
            sinConexion = false,
            periodo = PeriodoRealizados.Hoy,
            hoy = LocalDate.now(),
            inspectorFiltro = null,
            inspectores = listOf("insp1" to "Juan Pérez"),
            onPeriodo = {},
            onInspector = {},
            onTrabajoClick = {},
            onSeccionClick = {},
            onPerfilClick = {},
            onReintentar = {}
        )
    }
}
