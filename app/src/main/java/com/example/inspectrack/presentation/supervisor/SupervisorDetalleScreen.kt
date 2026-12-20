package com.example.inspectrack.presentation.supervisor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.AutorRuta
import com.example.inspectrack.domain.model.EstadoTrabajo
import com.example.inspectrack.domain.model.Foto
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.domain.model.Resultado
import com.example.inspectrack.domain.model.SyncEstado
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Usuario
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.presentation.UiState
import com.example.inspectrack.presentation.components.ConnectivityBanner
import com.example.inspectrack.presentation.components.ErrorDeCargaMessage
import com.example.inspectrack.presentation.components.FotosEvidencia
import com.example.inspectrack.presentation.components.SelectorImportancia
import com.example.inspectrack.presentation.components.SkeletonCard
import com.example.inspectrack.presentation.components.UrgencyChip
import com.example.inspectrack.presentation.components.VeredictoChip
import com.example.inspectrack.presentation.components.abrirMapa
import com.example.inspectrack.presentation.components.llamarTelefono
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.StatusVenceProntoAmber
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SupervisorDetalleScreen(
    viewModel: SupervisorDetalleViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val sinConexion by viewModel.sinConexion.collectAsState()
    val listaDibujantes by viewModel.listaDibujantes.collectAsState()
    val mensaje by viewModel.mensaje.collectAsState()
    val listaInspectores by viewModel.listaInspectores.collectAsState()
    val anulado by viewModel.anulado.collectAsState()

    // Trabajo anulado: ya no existe, se vuelve al Panel.
    LaunchedEffect(anulado) {
        if (anulado) onBackClick()
    }

    SupervisorDetalleContent(
        uiState = uiState,
        sinConexion = sinConexion,
        listaDibujantes = listaDibujantes,
        onBackClick = onBackClick,
        onReintentar = viewModel::cargar,
        onDerivarADibujo = viewModel::derivarADibujo,
        onCambiarDibujante = viewModel::cambiarDibujante,
        onCancelarDerivacion = viewModel::cancelarDerivacion,
        listaInspectores = listaInspectores,
        onReasignar = viewModel::reasignar,
        onAnular = viewModel::anular,
        onImportancia = viewModel::cambiarImportancia,
        mensaje = mensaje,
        onMensajeMostrado = viewModel::mensajeMostrado,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupervisorDetalleContent(
    uiState: UiState<DetalleSupervisor>,
    sinConexion: Boolean,
    onBackClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    listaDibujantes: List<Usuario> = emptyList(),
    onDerivarADibujo: (Usuario) -> Unit = {},
    onCambiarDibujante: (Usuario) -> Unit = {},
    onCancelarDerivacion: () -> Unit = {},
    listaInspectores: List<Usuario> = emptyList(),
    onReasignar: (Usuario) -> Unit = {},
    onAnular: () -> Unit = {},
    onImportancia: (Importancia) -> Unit = {},
    /** Aviso o error de la última acción, se muestra en un Snackbar. */
    mensaje: String? = null,
    onMensajeMostrado: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Avisos de "Cómo llegar" / "Llamar" cuando no hay una app que los pueda abrir.
    val avisar: (String) -> Unit = { texto -> scope.launch { snackbarHostState.showSnackbar(texto) } }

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
                        if (trabajoActual != null && trabajoActual.servicio.isNotBlank()) {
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryBlue)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (sinConexion) ConnectivityBanner()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (uiState) {
                    is UiState.Loading, is UiState.Empty -> Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkeletonCard()
                        SkeletonCard()
                        SkeletonCard()
                    }

                    is UiState.Error -> ErrorDeCargaMessage(
                        error = uiState,
                        titulo = "Error al cargar el detalle",
                        onReintentar = onReintentar
                    )

                    is UiState.Content -> {
                        val data = uiState.data
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            FranjaEstado(data)
                            if (data.trabajo.estado == EstadoTrabajo.PENDIENTE) {
                                GestionTrabajo(
                                    data = data,
                                    listaInspectores = listaInspectores,
                                    onReasignar = onReasignar,
                                    onAnular = onAnular,
                                    onImportancia = onImportancia
                                )
                            }
                            Ubicacion(trabajo = data.trabajo, avisar = avisar)
                            DatosTrabajo(data)
                            ResultadoDelInspector(data)
                            if (data.trabajo.pitOrigen != null) {
                                InspeccionAnterior(data)
                            }
                            Dibujo(
                                data = data,
                                listaDibujantes = listaDibujantes,
                                onDerivarADibujo = onDerivarADibujo,
                                onCambiarDibujante = onCambiarDibujante,
                                onCancelarDerivacion = onCancelarDerivacion
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Estado del trabajo y, si sigue pendiente, la urgencia. */
@Composable
private fun FranjaEstado(data: DetalleSupervisor) {
    val trabajo = data.trabajo
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EstadoTrabajoBadge(trabajo = trabajo, resultado = data.resultado)
        if (trabajo.estado == EstadoTrabajo.PENDIENTE) {
            UrgencyChip(urgencia = trabajo.urgencia(Instant.now()), vencimiento = trabajo.vencimiento)
        }
    }
}

private val FORMATO_AUSENTE: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())

/** Trabajo pendiente: el supervisor le cambia la importancia, lo pasa a otro inspector o lo anula. */
@Composable
private fun GestionTrabajo(
    data: DetalleSupervisor,
    listaInspectores: List<Usuario>,
    onReasignar: (Usuario) -> Unit,
    onAnular: () -> Unit,
    onImportancia: (Importancia) -> Unit
) {
    Seccion(icono = Icons.Default.ManageAccounts, titulo = "Gestión del trabajo") {
        val trabajo = data.trabajo
        TextoSecundario("Asignado a ${data.inspectorNombre}. Todavía no fue inspeccionado.")
        trabajo.ordenRuta?.let { numero ->
            TextoSecundario(
                when (trabajo.rutaDefinidaPor) {
                    AutorRuta.SUPERVISOR -> "Parada $numero de la ruta que armó el supervisor."
                    else -> "Parada $numero de la ruta que armó el inspector."
                }
            )
        }
        trabajo.clienteAusenteFecha?.let { fecha ->
            Text(
                text = "Cliente ausente el ${FORMATO_AUSENTE.format(fecha)}: hay que volver a visitarlo.",
                style = MaterialTheme.typography.bodyMedium,
                color = StatusVenceProntoAmber
            )
        }
        Text(
            text = "Importancia",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp)
        )
        SelectorImportancia(importancia = trabajo.importancia, onImportancia = onImportancia)
        Row(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectorReasignar(
                trabajo = data.trabajo,
                inspectores = listaInspectores,
                inspectorActual = data.inspectorNombre,
                onConfirmado = onReasignar,
                modifier = Modifier.weight(1f)
            )
            BotonAnularTrabajo(
                trabajo = data.trabajo,
                onConfirmado = onAnular,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun Seccion(
    icono: ImageVector,
    titulo: String,
    contenido: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icono, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            contenido()
        }
    }
}

/** "Etiqueta: valor". Si no hay valor no se muestra nada. */
@Composable
private fun Dato(etiqueta: String, valor: String?) {
    if (valor.isNullOrBlank()) return
    Row {
        Text(
            text = "$etiqueta: ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = valor, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TextoSecundario(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun Ubicacion(trabajo: Trabajo, avisar: (String) -> Unit) {
    val context = LocalContext.current
    Seccion(icono = Icons.Default.Place, titulo = "Ubicación y dirección") {
        Text(text = trabajo.direccion, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        Dato("Entre calles", trabajo.entreCalles)
        Dato("Partido / Localidad", trabajo.partido)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val abierto = abrirMapa(context, trabajo.latitud, trabajo.longitud, trabajo.direccion, trabajo.partido)
                    if (!abierto) {
                        avisar("No hay una app de mapas instalada. Buscá la dirección a mano: ${trabajo.direccion}.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(imageVector = Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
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
                    Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Llamar")
                }
            }
        }
    }
}

@Composable
private fun DatosTrabajo(data: DetalleSupervisor) {
    val trabajo = data.trabajo
    Seccion(icono = Icons.AutoMirrored.Filled.Assignment, titulo = "Datos del trabajo") {
        Dato("Cliente", trabajo.cliente ?: "No informado")
        Dato("N° de cliente", trabajo.nroCliente ?: "-")
        Dato("Teléfonos", trabajo.telefonos.joinToString(", ").ifBlank { "No informados" })
        Dato("Representante técnico", trabajo.representanteTecnico ?: "No asignado")
        Dato("Servicio", trabajo.servicio)
        Dato("Tipo de pedido", trabajo.tipoPedido)
        Dato("PIT", trabajo.nroPit)
        Dato("PIT de origen", trabajo.pitOrigen)
        Dato("Vencimiento", formatearFechaPanel(trabajo.vencimiento))
        Dato("Inspector asignado", data.inspectorNombre)
        Dato("Estado", textoEstado(trabajo.estado))
    }
}

private fun textoEstado(estado: EstadoTrabajo): String = when (estado) {
    EstadoTrabajo.PENDIENTE -> "Pendiente"
    EstadoTrabajo.COMPLETADO -> "Completado"
    EstadoTrabajo.EN_DIBUJO -> "En dibujo"
    EstadoTrabajo.DIBUJO_ENTREGADO -> "Dibujo entregado"
}

@Composable
private fun ResultadoDelInspector(data: DetalleSupervisor) {
    Seccion(icono = Icons.AutoMirrored.Filled.FactCheck, titulo = "Resultado de la inspección") {
        val resultado = data.resultado
        when {
            resultado != null -> DatosResultado(resultado)
            !data.resultadoBuscado -> TextoSecundario("Cargando el resultado del inspector…")
            data.trabajo.estado == EstadoTrabajo.PENDIENTE ->
                TextoSecundario("El inspector todavía no registró el resultado.")
            else -> TextoSecundario(
                "No se encontró el resultado del inspector. Si lo registró sin conexión, " +
                    "aparece cuando su celular lo envíe."
            )
        }
    }
}

@Composable
private fun InspeccionAnterior(data: DetalleSupervisor) {
    Seccion(icono = Icons.Default.History, titulo = "Inspección anterior · PIT ${data.trabajo.pitOrigen}") {
        val anterior = data.inspeccionAnterior
        when {
            anterior != null -> DatosResultado(anterior)
            !data.anteriorBuscada -> TextoSecundario("Buscando la inspección anterior…")
            else -> TextoSecundario("No se encontró una inspección registrada para ese PIT.")
        }
    }
}

/** Veredicto, fecha, quién lo hizo, observaciones y fotos (con Coil; tocando una se ve grande). */
@Composable
private fun DatosResultado(resultado: Resultado) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        VeredictoChip(veredicto = resultado.veredicto)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatearFechaPanel(resultado.fecha),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Dato("Realizada por", resultado.inspectorNombre ?: "No informado")
    Dato("Observaciones", resultado.observaciones.ifBlank { "Sin observaciones" })
    if (resultado.fotos.isEmpty()) {
        TextoSecundario("Sin fotos.")
    } else {
        // Las que todavía no se subieron se avisan con un texto ("2 fotos todavía no se subieron.").
        FotosEvidencia(fotos = resultado.fotos, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Derivación a dibujo: quién lo dibuja, desde cuándo y, si ya lo entregó, el link al CAD. Con las
 * mismas acciones que la tarjeta del Panel. Si el trabajo no está ni se puede derivar, no se muestra.
 */
@Composable
private fun Dibujo(
    data: DetalleSupervisor,
    listaDibujantes: List<Usuario>,
    onDerivarADibujo: (Usuario) -> Unit,
    onCambiarDibujante: (Usuario) -> Unit,
    onCancelarDerivacion: () -> Unit
) {
    val trabajo = data.trabajo
    val sePuedeDerivar = trabajo.estado == EstadoTrabajo.COMPLETADO &&
        data.resultado?.veredicto == Veredicto.APROBADO
    val derivado = trabajo.estado == EstadoTrabajo.EN_DIBUJO || trabajo.estado == EstadoTrabajo.DIBUJO_ENTREGADO
    if (!sePuedeDerivar && !derivado) return

    Seccion(icono = Icons.Default.Draw, titulo = "Dibujo") {
        if (sePuedeDerivar) {
            TextoSecundario("La inspección está aprobada y se puede derivar a un dibujante.")
            SelectorDibujante(
                texto = "Derivar a dibujo",
                trabajo = trabajo,
                dibujantes = listaDibujantes,
                onConfirmado = onDerivarADibujo,
                modifier = Modifier.padding(top = 4.dp)
            )
            return@Seccion
        }

        Dato("Dibujante", trabajo.dibujanteNombre ?: "No informado")
        trabajo.fechaDerivacion?.let { Dato("Derivado el", formatearFechaPanel(it)) }

        when (trabajo.estado) {
            EstadoTrabajo.EN_DIBUJO -> {
                TextoSecundario("Todavía no entregó el dibujo.")
                // Si el supervisor se equivocó: pasarlo a otro dibujante o deshacer la derivación.
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
            EstadoTrabajo.DIBUJO_ENTREGADO -> EntregaDibujo(trabajo = trabajo)
            else -> Unit
        }
    }
}

// PREVIEWS

private val trabajoPreview = Trabajo(
    id = "5",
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
    vencimiento = Instant.now().minusSeconds(86400 * 3),
    estado = EstadoTrabajo.EN_DIBUJO,
    inspectorId = "insp1",
    latitud = null,
    longitud = null,
    dibujanteId = "dib1",
    dibujanteNombre = "Carlos Ruiz",
    fechaDerivacion = Instant.now().minusSeconds(3600)
)

private val resultadoPreview = Resultado(
    trabajoId = "5",
    inspectorId = "insp1",
    veredicto = Veredicto.APROBADO,
    observaciones = "Gabinete y puesta a tierra correctos.",
    fecha = Instant.now().minusSeconds(86400),
    sync = SyncEstado.SINCRONIZADO,
    fotos = listOf(Foto("f1", rutaLocal = null, urlRemota = null)),
    inspectorNombre = "Juan Pérez"
)

@Preview(showBackground = true, name = "Supervisor - Detalle en dibujo")
@Composable
fun SupervisorDetalleEnDibujoPreview() {
    InspecTrackTheme {
        SupervisorDetalleContent(
            uiState = UiState.Content(
                DetalleSupervisor(
                    trabajo = trabajoPreview,
                    inspectorNombre = "Juan Pérez",
                    resultado = resultadoPreview,
                    resultadoBuscado = true,
                    inspeccionAnterior = resultadoPreview.copy(
                        veredicto = Veredicto.RECHAZADO,
                        observaciones = "Falta tapa en caja de medidor.",
                        fotos = emptyList()
                    ),
                    anteriorBuscada = true
                )
            ),
            sinConexion = false,
            onBackClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true, name = "Supervisor - Detalle pendiente sin conexión")
@Composable
fun SupervisorDetallePendientePreview() {
    InspecTrackTheme {
        SupervisorDetalleContent(
            uiState = UiState.Content(
                DetalleSupervisor(
                    trabajo = trabajoPreview.copy(
                        estado = EstadoTrabajo.PENDIENTE,
                        pitOrigen = null,
                        dibujanteId = null,
                        dibujanteNombre = null,
                        fechaDerivacion = null,
                        vencimiento = Instant.now().plusSeconds(86400)
                    ),
                    inspectorNombre = "Juan Pérez",
                    resultadoBuscado = true,
                    anteriorBuscada = true
                )
            ),
            sinConexion = true,
            onBackClick = {},
            onReintentar = {}
        )
    }
}

@Preview(showBackground = true, name = "Supervisor - Detalle con error")
@Composable
fun SupervisorDetalleErrorPreview() {
    InspecTrackTheme {
        SupervisorDetalleContent(
            uiState = UiState.Error("No se pudo conectar con el servidor. Revisá tu conexión e intentá de nuevo."),
            sinConexion = false,
            onBackClick = {},
            onReintentar = {}
        )
    }
}
