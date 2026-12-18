package com.example.inspectrack.presentation.supervisor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.Trabajo
import com.example.inspectrack.domain.model.Usuario

// Acciones del supervisor sobre un trabajo PENDIENTE: reasignarlo a otro inspector o anularlo.

/**
 * Botón con la lista de inspectores (sin el asignado). Elegir uno no reasigna directo: primero
 * pide confirmación y recién con "Reasignar" llama a [onConfirmado].
 */
@Composable
internal fun SelectorReasignar(
    trabajo: Trabajo,
    inspectores: List<Usuario>,
    inspectorActual: String,
    onConfirmado: (Usuario) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuAbierto by remember { mutableStateOf(false) }
    var elegido by remember { mutableStateOf<Usuario?>(null) }
    val disponibles = inspectores.filter { it.id != trabajo.inspectorId }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { menuAbierto = true },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
        ) {
            Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reasignar")
        }
        DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
            if (disponibles.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No hay otros inspectores disponibles") },
                    onClick = { menuAbierto = false },
                    enabled = false
                )
            }
            disponibles.forEach { inspector ->
                DropdownMenuItem(
                    text = { Text(inspector.nombre) },
                    onClick = {
                        menuAbierto = false
                        elegido = inspector
                    }
                )
            }
        }
    }

    elegido?.let { inspector ->
        AlertDialog(
            onDismissRequest = { elegido = null },
            title = { Text("Reasignar trabajo", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "¿Pasar el trabajo de ${trabajo.direccion} (PIT ${trabajo.nroPit}) de " +
                        "$inspectorActual a ${inspector.nombre}? Le deja de aparecer a $inspectorActual."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        elegido = null
                        onConfirmado(inspector)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Reasignar")
                }
            },
            dismissButton = {
                TextButton(onClick = { elegido = null }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/** Anula (borra) el trabajo, con confirmación porque no se puede deshacer. */
@Composable
internal fun BotonAnularTrabajo(
    trabajo: Trabajo,
    onConfirmado: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmando by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { confirmando = true },
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
    ) {
        Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Anular")
    }

    if (confirmando) {
        AlertDialog(
            onDismissRequest = { confirmando = false },
            title = { Text("Anular trabajo", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "¿Anular el trabajo de ${trabajo.direccion} (PIT ${trabajo.nroPit})? " +
                        "Se borra y deja de aparecerle al inspector. No se puede deshacer."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmando = false
                        onConfirmado()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Anular", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmando = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text("Volver")
                }
            }
        )
    }
}
