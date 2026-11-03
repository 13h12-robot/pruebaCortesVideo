package com.soporteit.checklist.ui.navegacion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.soporteit.checklist.R

enum class Pestana { INICIO, INCIDENCIA, HISTORIAL }

/** Barra inferior del diseño: Inicio · Incidencia · Historial. */
@Composable
fun BarraNavegacion(
    actual: Pestana,
    hayIncidencia: Boolean,
    onPestana: (Pestana) -> Unit,
) {
    NavigationBar {
        NavigationBarItem(
            selected = actual == Pestana.INICIO,
            onClick = { onPestana(Pestana.INICIO) },
            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_inicio)) },
        )
        NavigationBarItem(
            selected = actual == Pestana.INCIDENCIA,
            onClick = { onPestana(Pestana.INCIDENCIA) },
            enabled = hayIncidencia,
            icon = { Icon(Icons.Filled.Terminal, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_incidencia)) },
        )
        NavigationBarItem(
            selected = actual == Pestana.HISTORIAL,
            onClick = { onPestana(Pestana.HISTORIAL) },
            icon = { Icon(Icons.Filled.History, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_historial)) },
        )
    }
}
