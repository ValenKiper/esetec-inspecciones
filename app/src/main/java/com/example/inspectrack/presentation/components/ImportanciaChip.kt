package com.example.inspectrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.inspectrack.domain.model.Importancia
import com.example.inspectrack.presentation.theme.InspecTrackTheme
import com.example.inspectrack.presentation.theme.OnSurfaceVariant
import com.example.inspectrack.presentation.theme.PrimaryBlue
import com.example.inspectrack.presentation.theme.PrimaryBlueContainer

/** Colores e ícono de cada importancia (con texto, para no depender solo del color). */
fun Importancia.colores(): Triple<Color, Color, ImageVector> = when (this) {
    Importancia.ALTA -> Triple(PrimaryBlue, Color.White, Icons.Default.KeyboardDoubleArrowUp)
    Importancia.MEDIA -> Triple(PrimaryBlueContainer, PrimaryBlue, Icons.Default.Remove)
    Importancia.BAJA -> Triple(Color(0xFFECEEF2), OnSurfaceVariant, Icons.Default.KeyboardDoubleArrowDown)
}

@Composable
fun ImportanciaChip(importancia: Importancia, modifier: Modifier = Modifier) {
    val (fondo, contenido, icono) = importancia.colores()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icono, contentDescription = null, tint = contenido, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Importancia ${importancia.etiqueta.lowercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = contenido
        )
    }
}

/** Alta / Media / Baja en botones segmentados (lo usa el supervisor). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorImportancia(
    importancia: Importancia,
    onImportancia: (Importancia) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        Importancia.entries.forEachIndexed { i, opcion ->
            SegmentedButton(
                selected = opcion == importancia,
                onClick = { onImportancia(opcion) },
                enabled = habilitado,
                shape = SegmentedButtonDefaults.itemShape(index = i, count = Importancia.entries.size),
                label = { Text(opcion.etiqueta) }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ImportanciaChipPreview() {
    InspecTrackTheme {
        Row {
            Importancia.entries.forEach {
                ImportanciaChip(it, modifier = Modifier.padding(4.dp))
            }
        }
    }
}
