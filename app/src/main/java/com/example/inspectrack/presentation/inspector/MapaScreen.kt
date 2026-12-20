package com.example.inspectrack.presentation.inspector

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Urgencia
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.InspectorBottomBar
import com.example.inspectrack.presentation.components.SeccionInspector
import com.example.inspectrack.presentation.components.StateMessage
import com.example.inspectrack.presentation.components.UrgencyChip
import com.example.inspectrack.presentation.components.marcadorNumerado
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.OutlineGrey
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
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Centro por defecto (CABA) mientras no hay trabajos para encuadrar. */
private val CENTRO_POR_DEFECTO = LatLng(-34.6037, -58.3816)

private val PERMISOS_UBICACION = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

@Composable
fun MapaScreen(
    viewModel: MapaViewModel,
    onVerDetalleClick: (String) -> Unit,
    onListaClick: () -> Unit,
    onPerfilClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val trabajoSeleccionado by viewModel.trabajoSeleccionado.collectAsState()

    val context = LocalContext.current
    var permisoUbicacion by remember { mutableStateOf(tienePermisoUbicacion(context)) }
    // Se pide solo al entrar a la pantalla. Si lo niegan, el mapa sigue andando sin "mi ubicación"
    // y se muestra un aviso con "Permitir".
    var permisoPedido by rememberSaveable { mutableStateOf(false) }
    var permisoRechazado by rememberSaveable { mutableStateOf(false) }
    // "No volver a preguntar": Android ya no muestra el diálogo, hay que ir a los Ajustes de la app.
    var permisoBloqueado by rememberSaveable { mutableStateOf(false) }
    val launcherPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        permisoUbicacion = resultado.values.any { it }
        permisoRechazado = !permisoUbicacion
        // Después de un rechazo, si Android ya no "explicaría" el permiso es porque no lo vuelve a pedir.
        val activity = context.buscarActivity()
        permisoBloqueado = !permisoUbicacion && activity != null &&
            PERMISOS_UBICACION.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
    }
    LaunchedEffect(Unit) {
        if (!permisoUbicacion && !permisoPedido) {
            permisoPedido = true
            launcherPermiso.launch(PERMISOS_UBICACION)
        }
    }
    // Al volver de los Ajustes (o de cualquier lado) se revisa si ahora hay permiso.
    LifecycleResumeEffect(Unit) {
        permisoUbicacion = tienePermisoUbicacion(context)
        onPauseOrDispose { }
    }

    MapaContent(
        uiState = uiState,
        sinConexion = sinConexion,
        trabajoSeleccionado = trabajoSeleccionado,
        mostrarMiUbicacion = permisoUbicacion,
        onMarcadorClick = viewModel::seleccionarTrabajo,
        onMapaClick = viewModel::deseleccionarTrabajo,
        onVerDetalleClick = onVerDetalleClick,
        onListaClick = onListaClick,
        onPerfilClick = onPerfilClick,
        onReintentar = viewModel::reintentar,
        modifier = modifier,
        sinPermisoUbicacion = permisoRechazado && !permisoUbicacion,
        permisoBloqueado = permisoBloqueado,
        onPermitirUbicacion = {
            if (permisoBloqueado) {
                abrirAjustesDeLaApp(context)
            } else {
                launcherPermiso.launch(PERMISOS_UBICACION)
            }
        }
    )
}

private fun tienePermisoUbicacion(context: Context): Boolean = PERMISOS_UBICACION.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

/** El Context de Compose suele ser la Activity, pero puede venir envuelto. */
private fun Context.buscarActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.buscarActivity()
    else -> null
}

/** Pantalla de información de la app en Ajustes, donde se activan los permisos a mano. */
private fun abrirAjustesDeLaApp(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Muy raro (Ajustes siempre está); si pasa, el aviso queda visible con la explicación.
    }
}

/** Aviso cuando no hay permiso de ubicación: el mapa funciona, pero sin mostrar dónde está el inspector. */
@Composable
private fun AvisoPermisoUbicacion(
    bloqueado: Boolean,
    onPermitir: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.LocationOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Sin permiso de ubicación",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (bloqueado) {
                    "Para ver dónde estás, activá la ubicación en Ajustes › Permisos."
                } else {
                    "El mapa no puede mostrar dónde estás."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(
            onClick = onPermitir,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Text("Permitir")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaContent(
    uiState: UiState<MapaUiData>,
    sinConexion: Boolean,
    trabajoSeleccionado: Trabajo?,
    mostrarMiUbicacion: Boolean,
    onMarcadorClick: (Trabajo) -> Unit,
    onMapaClick: () -> Unit,
    onVerDetalleClick: (String) -> Unit,
    onListaClick: () -> Unit,
    onPerfilClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    ahora: Instant = Instant.now(),
    /** true = se rechazó el permiso de ubicación: se muestra el aviso con "Permitir". */
    sinPermisoUbicacion: Boolean = false,
    /** true = "no volver a preguntar": "Permitir" lleva a los Ajustes de la app. */
    permisoBloqueado: Boolean = false,
    onPermitirUbicacion: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mapa de trabajos",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onPerfilClick) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Perfil de usuario",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        },
        bottomBar = {
            InspectorBottomBar(
                seccionActual = SeccionInspector.MAPA,
                onListaClick = onListaClick,
                onMapaClick = {}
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

            if (sinPermisoUbicacion) {
                AvisoPermisoUbicacion(bloqueado = permisoBloqueado, onPermitir = onPermitirUbicacion)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Mientras carga o con contenido, el mapa es el mismo composable (no se recrea al llegar los datos).
                if (uiState is UiState.Loading || uiState is UiState.Content) {
                    MapaGoogle(
                        trabajos = (uiState as? UiState.Content)?.data?.trabajos.orEmpty(),
                        mostrarMiUbicacion = mostrarMiUbicacion,
                        ahora = ahora,
                        onMarcadorClick = onMarcadorClick,
                        onMapaClick = onMapaClick
                    )
                }

                when (uiState) {
                    is UiState.Loading -> Unit

                    is UiState.Empty -> {
                        StateMessage(
                            icono = Icons.Default.Inbox,
                            titulo = "No tenés trabajos pendientes",
                            texto = "Cuando tu supervisor te asigne uno, va a aparecer en el mapa."
                        )
                    }

                    is UiState.Error -> {
                        ErrorDeCargaMessage(
                            error = uiState,
                            titulo = "Error al cargar el mapa",
                            onReintentar = onReintentar
                        )
                    }

                    is UiState.Content -> {
                        if (uiState.data.sinUbicacion > 0) {
                            AvisoSinUbicacion(
                                cantidad = uiState.data.sinUbicacion,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(12.dp)
                            )
                        }

                        if (trabajoSeleccionado != null) {
                            TarjetaTrabajoMapa(
                                trabajo = trabajoSeleccionado,
                                ahora = ahora,
                                onVerDetalleClick = { onVerDetalleClick(trabajoSeleccionado.id) },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapaGoogle(
    trabajos: List<Trabajo>,
    mostrarMiUbicacion: Boolean,
    ahora: Instant,
    onMarcadorClick: (Trabajo) -> Unit,
    onMapaClick: () -> Unit
) {
    // Los @Preview no pueden dibujar Google Maps: se muestra un fondo en su lugar.
    if (LocalInspectionMode.current) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFE5E3DF))
        )
        return
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(CENTRO_POR_DEFECTO, 12f)
    }
    var mapaCargado by remember { mutableStateOf(false) }
    var yaEncuadrado by rememberSaveable { mutableStateOf(false) }

    // Al cargar los trabajos por primera vez, ajusta la cámara para que se vean todos los marcadores.
    LaunchedEffect(mapaCargado, trabajos) {
        if (!mapaCargado || yaEncuadrado || trabajos.isEmpty()) return@LaunchedEffect
        val puntos = trabajos.map { LatLng(it.latitud!!, it.longitud!!) }
        val update = if (puntos.size == 1) {
            CameraUpdateFactory.newLatLngZoom(puntos.first(), 15f)
        } else {
            val bounds = LatLngBounds.builder().apply { puntos.forEach(::include) }.build()
            CameraUpdateFactory.newLatLngBounds(bounds, 120)
        }
        cameraPositionState.move(update)
        yaEncuadrado = true
    }

    val densidad = LocalDensity.current.density

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(isMyLocationEnabled = mostrarMiUbicacion),
        uiSettings = MapUiSettings(
            myLocationButtonEnabled = mostrarMiUbicacion,
            mapToolbarEnabled = false
        ),
        onMapLoaded = { mapaCargado = true },
        onMapClick = { onMapaClick() }
    ) {
        trabajos.forEach { trabajo ->
            val posicion = LatLng(trabajo.latitud!!, trabajo.longitud!!)
            val markerState = remember(trabajo.id, posicion) { MarkerState(position = posicion) }
            val urgencia = trabajo.urgencia(ahora)
            val numero = trabajo.ordenRuta
            // En la ruta: círculo con el número de parada, del color de la urgencia.
            val icono = if (numero != null) {
                remember(numero, urgencia, trabajo.clienteAusenteFecha != null) {
                    marcadorNumerado(
                        numero,
                        if (trabajo.clienteAusenteFecha != null) OutlineGrey else colorSegunUrgencia(urgencia),
                        densidad
                    )
                }
            } else {
                BitmapDescriptorFactory.defaultMarker(hueSegunUrgencia(urgencia))
            }
            Marker(
                state = markerState,
                icon = icono,
                onClick = {
                    onMarcadorClick(trabajo)
                    false // false = el mapa también centra la cámara en el marcador.
                }
            )
        }
    }
}

private fun colorSegunUrgencia(urgencia: Urgencia): Color = when (urgencia) {
    Urgencia.VENCIDO -> StatusVencidoRed
    Urgencia.VENCE_PRONTO -> StatusVenceProntoAmber
    Urgencia.EN_PLAZO -> StatusEnPlazoGreen
}

private fun hueSegunUrgencia(urgencia: Urgencia): Float = when (urgencia) {
    Urgencia.VENCIDO -> BitmapDescriptorFactory.HUE_RED
    Urgencia.VENCE_PRONTO -> BitmapDescriptorFactory.HUE_ORANGE
    Urgencia.EN_PLAZO -> BitmapDescriptorFactory.HUE_GREEN
}

@Composable
private fun TarjetaTrabajoMapa(
    trabajo: Trabajo,
    ahora: Instant,
    onVerDetalleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    val vencimientoTexto = trabajo.vencimiento.atZone(ZoneId.systemDefault()).format(formato)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = trabajo.direccion,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = listOfNotNull(trabajo.ordenRuta?.let { "Parada $it" }, "PIT ${trabajo.nroPit}").joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Vencimiento: $vencimientoTexto",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            UrgencyChip(
                urgencia = trabajo.urgencia(ahora),
                vencimiento = trabajo.vencimiento,
                ahora = ahora
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onVerDetalleClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Ver detalle")
            }
        }
    }
}

@Composable
private fun AvisoSinUbicacion(cantidad: Int, modifier: Modifier = Modifier) {
    val texto = if (cantidad == 1) "1 trabajo sin ubicación en el mapa" else "$cantidad trabajos sin ubicación en el mapa"
    Text(
        text = texto,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// PREVIEWS

private fun trabajoDePrueba(id: String, vencimiento: Instant, latitud: Double?, longitud: Double?) = Trabajo(
    id = id,
    nroPit = "26000358$id",
    pitOrigen = null,
    servicio = "Electricidad",
    tipoPedido = "Acometida",
    direccion = "Av. Rivadavia 6120",
    entreCalles = "Carabobo y Puan",
    partido = "CABA",
    cliente = "Carlos Rodríguez",
    nroCliente = "10203",
    telefonos = listOf("1144556677"),
    representanteTecnico = null,
    vencimiento = vencimiento,
    estado = EstadoTrabajo.PENDIENTE,
    inspectorId = "insp1",
    latitud = latitud,
    longitud = longitud
)

@Composable
private fun MapaPreview(
    uiState: UiState<MapaUiData>,
    trabajoSeleccionado: Trabajo? = null,
    sinConexion: Boolean = false,
    sinPermisoUbicacion: Boolean = false,
    permisoBloqueado: Boolean = false
) {
    InspecTrackTheme {
        MapaContent(
            uiState = uiState,
            sinConexion = sinConexion,
            trabajoSeleccionado = trabajoSeleccionado,
            mostrarMiUbicacion = false,
            onMarcadorClick = {},
            onMapaClick = {},
            onVerDetalleClick = {},
            onListaClick = {},
            onPerfilClick = {},
            onReintentar = {},
            sinPermisoUbicacion = sinPermisoUbicacion,
            permisoBloqueado = permisoBloqueado
        )
    }
}

@Preview(showBackground = true, name = "Mapa - Sin permiso de ubicación")
@Composable
fun MapaSinPermisoPreview() = MapaPreview(
    uiState = UiState.Content(MapaUiData(trabajos = emptyList(), sinUbicacion = 0)),
    sinPermisoUbicacion = true
)

@Preview(showBackground = true, name = "Mapa - Permiso bloqueado (no volver a preguntar)")
@Composable
fun MapaPermisoBloqueadoPreview() = MapaPreview(
    uiState = UiState.Content(MapaUiData(trabajos = emptyList(), sinUbicacion = 0)),
    sinPermisoUbicacion = true,
    permisoBloqueado = true
)

@Preview(showBackground = true, name = "Mapa - Cargando")
@Composable
fun MapaLoadingPreview() = MapaPreview(UiState.Loading)

@Preview(showBackground = true, name = "Mapa - Sin trabajos")
@Composable
fun MapaEmptyPreview() = MapaPreview(UiState.Empty)

@Preview(showBackground = true, name = "Mapa - Error")
@Composable
fun MapaErrorPreview() = MapaPreview(UiState.Error("No se pudieron cargar los trabajos del mapa."))

@Preview(showBackground = true, name = "Mapa - Con trabajos")
@Composable
fun MapaContentPreview() {
    val ahora = Instant.now()
    MapaPreview(
        UiState.Content(
            MapaUiData(
                trabajos = listOf(trabajoDePrueba("1", ahora.minusSeconds(86400), -34.6245, -58.4521)),
                sinUbicacion = 2
            )
        )
    )
}

@Preview(showBackground = true, name = "Mapa - Marcador seleccionado")
@Composable
fun MapaSeleccionadoPreview() {
    val trabajo = trabajoDePrueba("1", Instant.now().plusSeconds(18000), -34.6245, -58.4521)
    MapaPreview(
        uiState = UiState.Content(MapaUiData(trabajos = listOf(trabajo), sinUbicacion = 0)),
        trabajoSeleccionado = trabajo
    )
}

@Preview(showBackground = true, name = "Mapa - Sin conexión")
@Composable
fun MapaSinConexionPreview() {
    val trabajo = trabajoDePrueba("1", Instant.now().plusSeconds(86400 * 5), -34.6245, -58.4521)
    MapaPreview(
        uiState = UiState.Content(MapaUiData(trabajos = listOf(trabajo), sinUbicacion = 0)),
        trabajoSeleccionado = trabajo,
        sinConexion = true
    )
}
