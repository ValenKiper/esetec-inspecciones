package com.example.inspectrack.presentation.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.model.inspeccionCompletada
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.FotosEvidencia
import com.example.inspectrack.presentation.components.PrimaryBottomButton
import com.example.inspectrack.presentation.components.SkeletonCard
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.SyncChip
import com.example.inspectrack.presentation.components.UrgencyChip
import com.example.inspectrack.presentation.components.VeredictoChip
import com.example.inspectrack.presentation.components.abrirMapa
import com.example.inspectrack.presentation.components.llamarTelefono
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DetalleScreen(
    viewModel: DetalleViewModel,
    onBackClick: () -> Unit,
    onRegistrarResultadoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Después de "Cliente ausente": abre la siguiente parada (reemplazando esta pantalla). */
    onIrAParada: (String) -> Unit = {},
    /** Después de "Cliente ausente" sin más paradas: vuelve a la lista. */
    onVolverALista: () -> Unit = onBackClick
) {
    val uiState by viewModel.uiState.collectAsState()
    val destino by viewModel.destino.collectAsState()
    LaunchedEffect(destino) {
        when (val d = destino) {
            null -> Unit
            is DestinoTrasAusente.Parada -> {
                viewModel.destinoAtendido()
                onIrAParada(d.trabajoId)
            }
            DestinoTrasAusente.Lista -> {
                viewModel.destinoAtendido()
                onVolverALista()
            }
        }
    }
    val sinConexion by viewModel.sinConexion.collectAsState()
    val ruta by viewModel.ruta.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()

    DetalleContent(
        uiState = uiState,
        sinConexion = sinConexion,
        onBackClick = onBackClick,
        onRegistrarResultadoClick = onRegistrarResultadoClick,
        onReintentar = viewModel::cargarDetalle,
        modifier = modifier,
        ruta = ruta,
        onClienteAusente = if (viewModel.permiteClienteAusente) viewModel::marcarClienteAusente else null,
        mensaje = mensaje,
        onMensajeMostrado = viewModel::mensajeMostrado
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleContent(
    uiState: UiState<DetalleUiData>,
    sinConexion: Boolean,
    onBackClick: () -> Unit,
    onRegistrarResultadoClick: (String) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Lugar del trabajo en la ruta y si la ruta del supervisor deja registrarlo. */
    ruta: RutaDetalle = RutaDetalle(),
    /** null = no se ofrece "Cliente ausente". true marca, false deshace. */
    onClienteAusente: ((Boolean) -> Unit)? = null,
    mensaje: String? = null,
    onMensajeMostrado: () -> Unit = {}
) {
    val context = LocalContext.current
    // Avisos de "Cómo llegar" / "Llamar" cuando no hay una app que los pueda abrir.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val avisar: (String) -> Unit = { mensaje -> scope.launch { snackbarHostState.showSnackbar(mensaje) } }
    LaunchedEffect(mensaje) {
        if (mensaje != null) {
            snackbarHostState.showSnackbar(mensaje)
            onMensajeMostrado()
        }
    }

    val trabajoActual = (uiState as? UiState.Content)?.data?.trabajo

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (trabajoActual != null) "PIT ${trabajoActual.nroPit}" else "Detalle de trabajo",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        if (trabajoActual != null) {
                            Text(
                                text = trabajoActual.servicio,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryBlue
                )
            )
        },
        bottomBar = {
            if ((trabajoActual != null) && !trabajoActual.estado.inspeccionCompletada) {
                AccionesPendiente(
                    ruta = ruta,
                    onRegistrar = { onRegistrarResultadoClick(trabajoActual.id) },
                    onClienteAusente = onClienteAusente
                )
            }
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

                    is UiState.Error -> {
                        ErrorDeCargaMessage(
                            error = uiState,
                            titulo = "Error al cargar el detalle",
                            onReintentar = onReintentar
                        )
                    }

                    is UiState.Empty -> {
                        StateMessage(
                            icono = Icons.Default.ErrorOutline,
                            titulo = "Trabajo no encontrado",
                            texto = "El trabajo solicitado no está disponible."
                        )
                    }

                    is UiState.Content -> {
                        val data = uiState.data
                        val trabajo = data.trabajo
                        val resultadoAnterior = data.resultadoAnterior
                        val resultadoActual = data.resultadoActual

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Franja de arriba: urgencia si está pendiente, fecha de inspección si se completó
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (trabajo.estado.inspeccionCompletada) {
                                    Text(
                                        text = resultadoActual?.let { "Completado el ${formatearFecha(it.fecha)}" }
                                            ?: "Completado",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    resultadoActual?.let { VeredictoChip(veredicto = it.veredicto) }
                                } else {
                                    Text(
                                        text = "Estado de urgencia:",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    UrgencyChip(
                                        urgencia = trabajo.urgencia(Instant.now()),
                                        vencimiento = trabajo.vencimiento
                                    )
                                }
                            }

                            // Sección Dirección
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Ubicación y dirección",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = trabajo.direccion,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (!trabajo.entreCalles.isNullOrBlank()) {
                                        Text(
                                            text = "Entre calles: ${trabajo.entreCalles}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (!trabajo.partido.isNullOrBlank()) {
                                        Text(
                                            text = "Partido / Localidad: ${trabajo.partido}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val abierto = abrirMapa(
                                                    context = context,
                                                    latitud = trabajo.latitud,
                                                    longitud = trabajo.longitud,
                                                    direccion = trabajo.direccion,
                                                    partido = trabajo.partido
                                                )
                                                if (!abierto) {
                                                    avisar("No hay una app de mapas instalada. Buscá la dirección a mano: ${trabajo.direccion}.")
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Directions,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = "Cómo llegar")
                                        }

                                        val telefonoPrincipal = trabajo.telefonos.firstOrNull()
                                        if (!telefonoPrincipal.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (!llamarTelefono(context, telefonoPrincipal)) {
                                                        avisar("Este dispositivo no puede hacer llamadas. Llamá desde otro teléfono al $telefonoPrincipal.")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Call,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(text = "Llamar")
                                            }
                                        }
                                    }
                                }
                            }

                            // Sección Cliente
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Datos del cliente",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "Cliente: ${trabajo.cliente ?: "No informado"}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "N° de cliente: ${trabajo.nroCliente ?: "-"}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Representante técnico: ${trabajo.representanteTecnico ?: "No asignado"}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (trabajo.telefonos.isNotEmpty()) {
                                        Text(
                                            text = "Teléfonos: ${trabajo.telefonos.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }

                            // Sección Inspección Anterior
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (trabajo.pitOrigen != null) "Inspección anterior · PIT ${trabajo.pitOrigen}" else "Inspección anterior",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    if (resultadoAnterior != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            VeredictoChip(veredicto = resultadoAnterior.veredicto)
                                            val fechaStr = formatearFecha(resultadoAnterior.fecha)
                                            Text(
                                                text = fechaStr,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        resultadoAnterior.inspectorNombre?.let { nombre ->
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Realizada por: $nombre",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "Observaciones: ${resultadoAnterior.observaciones.ifBlank { "Sin observaciones" }}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )

                                        if (resultadoAnterior.fotos.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            FotosEvidencia(fotos = resultadoAnterior.fotos)
                                        }
                                    } else {
                                        Text(
                                            text = "Sin inspección anterior",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Si el trabajo ya está completado, mostrar el resultado registrado
                            if (trabajo.estado.inspeccionCompletada && resultadoActual != null) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Inspección registrada",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            SyncChip(sync = resultadoActual.sync)
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            VeredictoChip(veredicto = resultadoActual.veredicto)
                                            val fechaStr = formatearFecha(resultadoActual.fecha)
                                            Text(
                                                text = fechaStr,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "Observaciones: ${resultadoActual.observaciones.ifBlank { "Sin observaciones" }}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )

                                        if (resultadoActual.fotos.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            FotosEvidencia(fotos = resultadoActual.fotos)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val FORMATO_FECHA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault())

private fun formatearFecha(fecha: Instant): String = FORMATO_FECHA.format(fecha)

/**
 * Botones de abajo de un trabajo pendiente: "Registrar resultado" y "Cliente ausente".
 * Si la ruta obligatoria del supervisor le pide pasar antes por otra parada, lo explica y no deja
 * registrar ni marcar ausente.
 */
@Composable
private fun AccionesPendiente(
    ruta: RutaDetalle,
    onRegistrar: () -> Unit,
    onClienteAusente: ((Boolean) -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!ruta.puedeRegistrar) {
            val parada = ruta.paradaActual
            Text(
                text = if (parada != null) {
                    "Tu supervisor armó tu ruta. Primero tenés que pasar por la parada ${parada.ordenRuta}: ${parada.direccion}."
                } else {
                    "Tu supervisor armó tu ruta. Seguí el orden de las paradas."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (ruta.numero != null) {
            Text(
                text = if (ruta.deSupervisor) {
                    "Parada ${ruta.numero} de la ruta de tu supervisor"
                } else {
                    "Parada ${ruta.numero} de tu ruta"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (ruta.clienteAusenteFecha != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Marcaste cliente ausente el ${formatearFecha(ruta.clienteAusenteFecha)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                if (onClienteAusente != null) {
                    TextButton(
                        onClick = { onClienteAusente(false) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Deshacer")
                    }
                }
            }
        }

        PrimaryBottomButton(
            texto = "Registrar resultado",
            enabled = ruta.puedeRegistrar,
            onClick = onRegistrar
        )

        if (onClienteAusente != null && ruta.puedeRegistrar && ruta.clienteAusenteFecha == null) {
            OutlinedButton(
                onClick = { onClienteAusente(true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PersonOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (ruta.numero != null) "Cliente ausente, seguir con la ruta" else "Cliente ausente")
            }
        }
    }
}

// PREVIEWS

@Preview(showBackground = true)
@Composable
fun DetalleScreenLoadingPreview() {
    InspecTrackTheme {
        DetalleContent(
            uiState = UiState.Loading,
            sinConexion = false,
            onBackClick = {},
            onRegistrarResultadoClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DetalleScreenPendienteConHistorialPreview() {
    val trabajo = Trabajo(
        id = "2",
        nroPit = "2600035902",
        pitOrigen = "2600034871",
        servicio = "Gabinete de Medición",
        tipoPedido = "Re-inspección",
        direccion = "Alberdi 1450",
        entreCalles = "Pueyrredón y Picheuta",
        partido = "CABA",
        cliente = "Empresa S.A.",
        nroCliente = "CLI-40506",
        telefonos = listOf("1133221100"),
        representanteTecnico = "Tec. Fernández",
        vencimiento = Instant.now().plusSeconds(18000),
        estado = EstadoTrabajo.PENDIENTE,
        inspectorId = "insp1",
        latitud = -34.6288,
        longitud = -58.4412
    )

    val resultadoAnterior = Resultado(
        trabajoId = "5",
        inspectorId = "insp1",
        veredicto = Veredicto.RECHAZADO,
        observaciones = "Falta tapa en caja de medidor y puesta a tierra sin certificar.",
        fecha = Instant.now().minusSeconds(86400 * 10),
        sync = SyncEstado.SINCRONIZADO,
        fotos = emptyList()
    )

    InspecTrackTheme {
        DetalleContent(
            uiState = UiState.Content(
                DetalleUiData(
                    trabajo = trabajo,
                    resultadoAnterior = resultadoAnterior
                )
            ),
            sinConexion = false,
            onBackClick = {},
            onRegistrarResultadoClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DetalleScreenSinHistorialPreview() {
    val trabajo = Trabajo(
        id = "1",
        nroPit = "2600035871",
        pitOrigen = null,
        servicio = "Electricidad",
        tipoPedido = "Acometida",
        direccion = "Av. Rivadavia 6120",
        entreCalles = "Carabobo y Puan",
        partido = "CABA",
        cliente = "Carlos Rodríguez",
        nroCliente = "CLI-10203",
        telefonos = emptyList(),
        representanteTecnico = null,
        vencimiento = Instant.now().minusSeconds(86400),
        estado = EstadoTrabajo.PENDIENTE,
        inspectorId = "insp1",
        latitud = null,
        longitud = null
    )

    InspecTrackTheme {
        DetalleContent(
            uiState = UiState.Content(
                DetalleUiData(
                    trabajo = trabajo,
                    resultadoAnterior = null
                )
            ),
            sinConexion = false,
            onBackClick = {},
            onRegistrarResultadoClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DetalleScreenOfflinePreview() {
    val trabajo = Trabajo(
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
        vencimiento = Instant.now().minusSeconds(86400),
        estado = EstadoTrabajo.PENDIENTE,
        inspectorId = "insp1",
        latitud = null,
        longitud = null
    )

    InspecTrackTheme {
        DetalleContent(
            uiState = UiState.Content(
                DetalleUiData(
                    trabajo = trabajo,
                    resultadoAnterior = null
                )
            ),
            sinConexion = true,
            onBackClick = {},
            onRegistrarResultadoClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun DetalleScreenCompletadoPreview() {
    val trabajo = Trabajo(
        id = "5",
        nroPit = "2600034871",
        pitOrigen = null,
        servicio = "Medidor Trifásico",
        tipoPedido = "Inspección Inicial",
        direccion = "Alberdi 1450",
        entreCalles = null,
        partido = "CABA",
        cliente = "Empresa S.A.",
        nroCliente = "CLI-40506",
        telefonos = listOf("1133221100"),
        representanteTecnico = "Tec. Fernández",
        vencimiento = Instant.now().minusSeconds(86400 * 10),
        estado = EstadoTrabajo.COMPLETADO,
        inspectorId = "insp1",
        latitud = null,
        longitud = null
    )

    val resultadoActual = Resultado(
        trabajoId = "5",
        inspectorId = "insp1",
        veredicto = Veredicto.APROBADO,
        observaciones = "Puesta a tierra instalada y probada correctamente.",
        fecha = Instant.now().minusSeconds(86400),
        sync = SyncEstado.PENDIENTE,
        fotos = emptyList()
    )

    InspecTrackTheme {
        DetalleContent(
            uiState = UiState.Content(
                DetalleUiData(
                    trabajo = trabajo,
                    resultadoAnterior = null,
                    resultadoActual = resultadoActual
                )
            ),
            sinConexion = false,
            onBackClick = {},
            onRegistrarResultadoClick = {},
            onReintentar = {}
        )
    }
}
