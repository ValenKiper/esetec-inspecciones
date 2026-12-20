package com.example.inspectrack.presentation.ruta

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.ImportanciaChip
import com.example.inspectrack.presentation.components.NumeroParada
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.UrgencyChip
import com.example.inspectrack.presentation.components.marcadorNumerado
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.StatusEnPlazoGreen
import com.example.inspectrack.presentation.theme.StatusVenceProntoAmber
import com.example.inspectrack.presentation.theme.StatusVencidoRed
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CENTRO_POR_DEFECTO = LatLng(-34.6037, -58.3816)

@Composable
fun RutaScreen(
    viewModel: RutaViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val nombreInspector by viewModel.nombreInspector.collectAsState()
    val estadoGuardado by viewModel.estadoGuardado.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()

    RutaContent(
        uiState = uiState,
        sinConexion = sinConexion,
        esSupervisor = viewModel.esSupervisor,
        nombreInspector = nombreInspector,
        guardando = estadoGuardado == EstadoGuardado.Guardando,
        mensaje = mensaje,
        onMensajeMostrado = viewModel::mensajeMostrado,
        onTocarTrabajo = viewModel::tocarTrabajo,
        onMover = viewModel::mover,
        onDeshacer = viewModel::deshacerUltimo,
        onLimpiar = viewModel::limpiar,
        onGuardar = viewModel::guardar,
        onDescartar = viewModel::descartarCambios,
        onReintentar = viewModel::reintentar,
        onBackClick = onBackClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RutaContent(
    uiState: UiState<RutaUiData>,
    sinConexion: Boolean,
    esSupervisor: Boolean,
    nombreInspector: String?,
    guardando: Boolean,
    mensaje: String?,
    onMensajeMostrado: () -> Unit,
    onTocarTrabajo: (String) -> Unit,
    onMover: (String, Int) -> Unit,
    onDeshacer: () -> Unit,
    onLimpiar: () -> Unit,
    onGuardar: () -> Unit,
    onDescartar: () -> Unit,
    onReintentar: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    ahora: Instant = Instant.now()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) {
        if (mensaje != null) {
            snackbarHostState.showSnackbar(mensaje)
            onMensajeMostrado()
        }
    }

    val datos = (uiState as? UiState.Content)?.data
    val hayCambios = datos?.hayCambios == true
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }
    var confirmarBorrar by rememberSaveable { mutableStateOf(false) }
    val volver = { if (hayCambios) confirmarSalida = true else onBackClick() }
    BackHandler(enabled = hayCambios) { confirmarSalida = true }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            title = { Text("¿Salir sin guardar?") },
            text = { Text("Los cambios en la ruta se van a perder.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSalida = false
                    onDescartar()
                    onBackClick()
                }) { Text("Salir sin guardar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSalida = false }) { Text("Seguir editando") }
            }
        )
    }
    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Borrar toda la ruta?") },
            text = { Text("Se quitan los números de todas las paradas. Para que quede borrada, después tocá Guardar.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrar = false
                    onLimpiar()
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            !esSupervisor -> if (datos?.soloLectura == true) "Mi ruta" else "Armar mi ruta"
                            nombreInspector != null -> "Ruta de $nombreInspector"
                            else -> "Ruta del inspector"
                        },
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = volver) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        },
        bottomBar = {
            if (datos != null && !datos.soloLectura) {
                BarraAcciones(
                    datos = datos,
                    guardando = guardando,
                    onDeshacer = onDeshacer,
                    onBorrar = { confirmarBorrar = true },
                    onGuardar = onGuardar
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (sinConexion) ConnectivityBanner()

            when (uiState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is UiState.Empty -> StateMessage(
                    icono = Icons.Default.Inbox,
                    titulo = if (esSupervisor) "Sin trabajos pendientes" else "No tenés trabajos pendientes",
                    texto = if (esSupervisor) {
                        "Este inspector no tiene trabajos pendientes para ordenar."
                    } else {
                        "Cuando te asignen trabajos, vas a poder ordenar tu ruta acá."
                    }
                )

                is UiState.Error -> ErrorDeCargaMessage(
                    error = uiState,
                    titulo = "Error al cargar la ruta",
                    onReintentar = onReintentar
                )

                is UiState.Content -> {
                    val data = uiState.data
                    Instrucciones(data = data, esSupervisor = esSupervisor)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        MapaRuta(
                            data = data,
                            ahora = ahora,
                            onMarcadorClick = onTocarTrabajo
                        )
                    }
                    ListaParadas(
                        data = data,
                        ahora = ahora,
                        onTocarTrabajo = onTocarTrabajo,
                        onMover = onMover,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Instrucciones(data: RutaUiData, esSupervisor: Boolean) {
    val (icono, texto) = when {
        data.soloLectura -> Icons.Default.Lock to
            "Tu supervisor armó esta ruta. Seguí las paradas en orden; si el cliente no está, marcá \"Cliente ausente\" en el trabajo y pasá a la siguiente."
        esSupervisor && data.autorGuardado == AutorRuta.INSPECTOR -> null to
            "El inspector ya armó su ruta. Si la guardás, pasa a ser obligatoria para él."
        esSupervisor -> null to
            "Tocá los trabajos en el orden en que el inspector los tiene que visitar. Al guardar, la ruta es obligatoria para él."
        else -> null to "Tocá los trabajos en el orden en que los vas a visitar. Tocá de nuevo uno para sacarlo."
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icono != null) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MapaRuta(
    data: RutaUiData,
    ahora: Instant,
    onMarcadorClick: (String) -> Unit
) {
    if (LocalInspectionMode.current) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFE5E3DF)))
        return
    }
    val conUbicacion = data.pendientes.filter { it.latitud != null && it.longitud != null }
    val camara = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(CENTRO_POR_DEFECTO, 12f)
    }
    var mapaCargado by remember { mutableStateOf(false) }
    var yaEncuadrado by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(mapaCargado, conUbicacion.isEmpty()) {
        if (!mapaCargado || yaEncuadrado || conUbicacion.isEmpty()) return@LaunchedEffect
        val puntos = conUbicacion.map { LatLng(it.latitud!!, it.longitud!!) }
        val update = if (puntos.size == 1) {
            CameraUpdateFactory.newLatLngZoom(puntos.first(), 15f)
        } else {
            CameraUpdateFactory.newLatLngBounds(LatLngBounds.builder().apply { puntos.forEach(::include) }.build(), 120)
        }
        camara.move(update)
        yaEncuadrado = true
    }
    val densidad = LocalDensity.current.density

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = camara,
        uiSettings = MapUiSettings(mapToolbarEnabled = false),
        onMapLoaded = { mapaCargado = true }
    ) {
        // Línea que une las paradas en orden, para ver el recorrido.
        val recorrido = data.enRuta.mapNotNull { t -> t.latitud?.let { lat -> t.longitud?.let { LatLng(lat, it) } } }
        if (recorrido.size >= 2) {
            Polyline(points = recorrido, color = PrimaryBlue.copy(alpha = 0.6f), width = 8f)
        }
        conUbicacion.forEach { trabajo ->
            val posicion = LatLng(trabajo.latitud!!, trabajo.longitud!!)
            val numero = data.numeroDe[trabajo.id]
            val estado = remember(trabajo.id, posicion) { MarkerState(position = posicion) }
            val icono = if (numero != null) {
                remember(numero, trabajo.clienteAusenteFecha != null) {
                    marcadorNumerado(
                        numero,
                        if (trabajo.clienteAusenteFecha != null) Color(0xFF74777F) else PrimaryBlue,
                        densidad
                    )
                }
            } else {
                BitmapDescriptorFactory.defaultMarker(hue(trabajo.urgencia(ahora)))
            }
            Marker(
                state = estado,
                icon = icono,
                title = trabajo.direccion,
                snippet = numero?.let { "Parada $it" } ?: "Sin número",
                zIndex = if (numero != null) 1f else 0f,
                onClick = {
                    onMarcadorClick(trabajo.id)
                    true // true = no centra la cámara: así se pueden tocar varios seguidos.
                }
            )
        }
    }
}

private fun hue(urgencia: Urgencia): Float = when (urgencia) {
    Urgencia.VENCIDO -> BitmapDescriptorFactory.HUE_RED
    Urgencia.VENCE_PRONTO -> BitmapDescriptorFactory.HUE_ORANGE
    Urgencia.EN_PLAZO -> BitmapDescriptorFactory.HUE_GREEN
}

@Composable
private fun ListaParadas(
    data: RutaUiData,
    ahora: Instant,
    onTocarTrabajo: (String) -> Unit,
    onMover: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, tonalElevation = 2.dp, shadowElevation = 6.dp) {
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                Encabezado(
                    if (data.enRuta.isEmpty()) "Ruta vacía: todavía no numeraste ningún trabajo"
                    else "Ruta · ${data.enRuta.size} de ${data.pendientes.size} trabajos"
                )
            }
            items(data.enRuta, key = { "r_" + it.id }) { trabajo ->
                FilaParada(
                    trabajo = trabajo,
                    numero = data.numeroDe.getValue(trabajo.id),
                    total = data.enRuta.size,
                    ahora = ahora,
                    editable = !data.soloLectura,
                    onClick = { onTocarTrabajo(trabajo.id) },
                    onMover = { delta -> onMover(trabajo.id, delta) }
                )
            }
            if (data.fueraDeRuta.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Encabezado(
                        if (data.soloLectura) "Fuera de la ruta · ${data.fueraDeRuta.size}"
                        else "Sin número · tocá para sumarlos a la ruta"
                    )
                }
                items(data.fueraDeRuta, key = { "f_" + it.id }) { trabajo ->
                    FilaParada(
                        trabajo = trabajo,
                        numero = null,
                        total = data.enRuta.size,
                        ahora = ahora,
                        editable = !data.soloLectura,
                        onClick = { onTocarTrabajo(trabajo.id) },
                        onMover = {}
                    )
                }
            }
        }
    }
}

@Composable
private fun Encabezado(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

private val FORMATO_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())

@Composable
private fun FilaParada(
    trabajo: Trabajo,
    numero: Int?,
    total: Int,
    ahora: Instant,
    editable: Boolean,
    onClick: () -> Unit,
    onMover: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = editable, onClick = onClick)
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (numero != null) {
            NumeroParada(
                numero = numero,
                color = if (trabajo.clienteAusenteFecha != null) Color(0xFF74777F) else PrimaryBlue
            )
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(colorUrgencia(trabajo.urgencia(ahora)).copy(alpha = 0.18f), CircleShape)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trabajo.direccion,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PIT ${trabajo.nroPit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (trabajo.latitud == null || trabajo.longitud == null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        Icons.Default.LocationOff,
                        contentDescription = "Sin ubicación en el mapa",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            trabajo.clienteAusenteFecha?.let {
                Text(
                    text = "Cliente ausente · ${FORMATO_HORA.format(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusVenceProntoAmber
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UrgencyChip(urgencia = trabajo.urgencia(ahora), vencimiento = trabajo.vencimiento, ahora = ahora)
                ImportanciaChip(importancia = trabajo.importancia)
            }
        }
        if (numero != null && editable) {
            IconButton(onClick = { onMover(-1) }, enabled = numero > 1) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir parada $numero")
            }
            IconButton(onClick = { onMover(1) }, enabled = numero < total) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Bajar parada $numero")
            }
            IconButton(onClick = onClick) {
                Icon(Icons.Default.Close, contentDescription = "Sacar de la ruta")
            }
        }
    }
}

private fun colorUrgencia(urgencia: Urgencia): Color = when (urgencia) {
    Urgencia.VENCIDO -> StatusVencidoRed
    Urgencia.VENCE_PRONTO -> StatusVenceProntoAmber
    Urgencia.EN_PLAZO -> StatusEnPlazoGreen
}

@Composable
private fun BarraAcciones(
    datos: RutaUiData,
    guardando: Boolean,
    onDeshacer: () -> Unit,
    onBorrar: () -> Unit,
    onGuardar: () -> Unit
) {
    Surface(shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDeshacer, enabled = datos.borrador.isNotEmpty() && !guardando) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Deshacer la última parada")
            }
            OutlinedButton(
                onClick = onBorrar,
                enabled = datos.borrador.isNotEmpty() && !guardando,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) { Text("Borrar") }
            Button(
                onClick = onGuardar,
                enabled = datos.hayCambios && !guardando,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                if (guardando) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (datos.borrador.isEmpty() && datos.hayCambios) "Guardar sin ruta" else "Guardar ruta")
                }
            }
        }
    }
}

// PREVIEWS

private fun trabajoPrueba(id: String, horas: Long, orden: Int? = null) = Trabajo(
    id = id,
    nroPit = "2600035$id",
    pitOrigen = null,
    servicio = "Electricidad",
    tipoPedido = "Acometida",
    direccion = "Av. Rivadavia 61$id",
    entreCalles = null,
    partido = "CABA",
    cliente = null,
    nroCliente = null,
    telefonos = emptyList(),
    representanteTecnico = null,
    vencimiento = Instant.now().plusSeconds(horas * 3600),
    estado = EstadoTrabajo.PENDIENTE,
    inspectorId = "insp1",
    latitud = -34.6,
    longitud = -58.4,
    ordenRuta = orden
)

@Preview(showBackground = true, heightDp = 800)
@Composable
fun RutaScreenEditandoPreview() {
    val pendientes = listOf(trabajoPrueba("1", 10), trabajoPrueba("2", 70), trabajoPrueba("3", -5))
    InspecTrackTheme {
        RutaContent(
            uiState = UiState.Content(
                RutaUiData(
                    pendientes = pendientes,
                    borrador = listOf("3", "1"),
                    soloLectura = false,
                    autorGuardado = null,
                    hayCambios = true
                )
            ),
            sinConexion = false,
            esSupervisor = false,
            nombreInspector = null,
            guardando = false,
            mensaje = null,
            onMensajeMostrado = {},
            onTocarTrabajo = {},
            onMover = { _, _ -> },
            onDeshacer = {},
            onLimpiar = {},
            onGuardar = {},
            onDescartar = {},
            onReintentar = {},
            onBackClick = {}
        )
    }
}
