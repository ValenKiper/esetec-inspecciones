package com.example.inspectrack.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.inspectrack.presentation.theme.InspecTrackTheme

enum class SeccionSupervisor { PANEL, REALIZADOS, INSPECTORES }

/** Barra inferior del supervisor: Panel, Realizados e Inspectores. */
@Composable
fun SupervisorBottomBar(
    seccionActual: SeccionSupervisor,
    onSeccionClick: (SeccionSupervisor) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(modifier = modifier) {
        listOf(
            Triple(SeccionSupervisor.PANEL, "Panel", Icons.Default.Dashboard),
            Triple(SeccionSupervisor.REALIZADOS, "Realizados", Icons.Default.TaskAlt),
            Triple(SeccionSupervisor.INSPECTORES, "Inspectores", Icons.Default.Groups)
        ).forEach { (seccion, texto, icono) ->
            NavigationBarItem(
                selected = seccion == seccionActual,
                onClick = { if (seccion != seccionActual) onSeccionClick(seccion) },
                icon = { Icon(icono, contentDescription = null) },
                label = { Text(texto) }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SupervisorBottomBarPreview() {
    InspecTrackTheme {
        SupervisorBottomBar(seccionActual = SeccionSupervisor.REALIZADOS, onSeccionClick = {})
    }
}
