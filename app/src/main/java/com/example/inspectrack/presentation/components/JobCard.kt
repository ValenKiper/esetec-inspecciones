package com.example.inspectrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.inspectrack.domain.model.Veredicto
import com.example.inspectrack.domain.model.inspeccionCompletada
import com.example.inspectrack.domain.model.urgencia
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.OutlineGrey
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.StatusEnPlazoGreen
import com.example.inspectrack.presentation.theme.StatusVenceProntoAmber
import com.example.inspectrack.presentation.theme.StatusVencidoRed
import java.time.Instant

@Composable
fun JobCard(
    trabajo: Trabajo,
    modifier: Modifier = Modifier,
    resultado: Resultado? = null,
    ahora: Instant = Instant.now(),
    /** Muestra el número de parada (solo pendientes en una ruta). */
    mostrarRuta: Boolean = true,
    onClick: () -> Unit
) {
    val completado = trabajo.estado.inspeccionCompletada
    val urgenciaCalculada = trabajo.urgencia(ahora)
    // Pendiente: la barra marca la urgencia. Completado: el veredicto (gris si todavía no se leyó).
    val colorBarra = if (completado) {
        resultado?.veredicto?.color() ?: MaterialTheme.colorScheme.outlineVariant
    } else {
        when (urgenciaCalculada) {
            Urgencia.VENCIDO -> StatusVencidoRed
            Urgencia.VENCE_PRONTO -> StatusVenceProntoAmber
            Urgencia.EN_PLAZO -> StatusEnPlazoGreen
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .defaultMinSize(minHeight = 48.dp)
        ) {
            // Barra lateral de color por urgencia
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(colorBarra)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp)
            ) {
                // Número de parada (si está en la ruta) y dirección en negrita
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val numero = trabajo.ordenRuta
                    if (mostrarRuta && !completado && numero != null) {
                        NumeroParada(
                            numero = numero,
                            tamanio = 24.dp,
                            color = if (trabajo.clienteAusenteFecha != null) OutlineGrey else PrimaryBlue
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = trabajo.direccion,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // PIT y Tipo de Pedido / Servicio
                Text(
                    text = lineaPitServicio(trabajo, conTipoPedido = true),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!completado && trabajo.clienteAusenteFecha != null) {
                    Text(
                        text = "Cliente ausente · hay que volver",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusVenceProntoAmber
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Pendiente: chip de vencimiento. Completado: veredicto y sincronización.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!completado) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UrgencyChip(
                                urgencia = urgenciaCalculada,
                                vencimiento = trabajo.vencimiento,
                                ahora = ahora
                            )
                            ImportanciaChip(importancia = trabajo.importancia)
                        }
                    } else if (resultado != null) {
                        VeredictoChip(veredicto = resultado.veredicto)
                    } else {
                        Text(
                            text = "Completado",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (resultado != null) {
                        // Mismo cálculo que el Detalle: Firestore sin confirmar o alguna foto sin URL.
                        SyncChip(sync = resultado.sync)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun JobCardVencidoPreview() {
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
        nroCliente = "10203",
        telefonos = listOf("1144556677"),
        representanteTecnico = "Ing. Rossi",
        vencimiento = Instant.now().minusSeconds(86400),
        estado = EstadoTrabajo.PENDIENTE,
        inspectorId = "insp1",
        latitud = -34.6245,
        longitud = -58.4521
    )
    InspecTrackTheme {
        JobCard(trabajo = trabajo, onClick = {})
    }
}

@Preview(showBackground = true)
@Composable
fun JobCardConResultadoPreview() {
    val trabajo = Trabajo(
        id = "2",
        nroPit = "2600035902",
        pitOrigen = "2600034871",
        servicio = "Medición",
        tipoPedido = "Re-inspección",
        direccion = "Alberdi 1450",
        entreCalles = null,
        partido = "CABA",
        cliente = "Empresa S.A.",
        nroCliente = "40506",
        telefonos = emptyList(),
        representanteTecnico = null,
        vencimiento = Instant.now().plusSeconds(18000),
        estado = EstadoTrabajo.COMPLETADO,
        inspectorId = "insp1",
        latitud = null,
        longitud = null
    )
    val resultado = Resultado(
        trabajoId = "2",
        inspectorId = "insp1",
        veredicto = Veredicto.APROBADO,
        observaciones = "OK",
        fecha = Instant.now(),
        sync = SyncEstado.PENDIENTE,
        fotos = emptyList()
    )
    InspecTrackTheme {
        JobCard(trabajo = trabajo, resultado = resultado, onClick = {})
    }
}

@Preview(showBackground = true)
@Composable
fun JobCardCompletadoRechazadoSincronizadoPreview() {
    val trabajo = Trabajo(
        id = "5",
        nroPit = "2600034871",
        pitOrigen = null,
        servicio = "Medidor Trifásico",
        tipoPedido = "Inspección Inicial",
        direccion = "Alberdi 1450",
        entreCalles = null,
        partido = "CABA",
        cliente = null,
        nroCliente = null,
        telefonos = emptyList(),
        representanteTecnico = null,
        vencimiento = Instant.now().minusSeconds(86400 * 10),
        estado = EstadoTrabajo.COMPLETADO,
        inspectorId = "insp1",
        latitud = null,
        longitud = null
    )
    val resultado = Resultado(
        trabajoId = "5",
        inspectorId = "insp1",
        veredicto = Veredicto.RECHAZADO,
        observaciones = "Falta tapa en caja de medidor.",
        fecha = Instant.now().minusSeconds(86400 * 10),
        sync = SyncEstado.SINCRONIZADO,
        fotos = emptyList()
    )
    InspecTrackTheme {
        JobCard(trabajo = trabajo, resultado = resultado, onClick = {})
    }
}
