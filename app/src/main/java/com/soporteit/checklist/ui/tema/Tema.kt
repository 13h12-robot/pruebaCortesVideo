package com.soporteit.checklist.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.soporteit.checklist.datos.Tema

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Color de acento para texto de comandos, barras de progreso y el paso actual.
 * En oscuro es el cian del diseño (#38BDF8); en claro, un azul que cumple contraste AA sobre blanco.
 */
val LocalAcento = staticCompositionLocalOf { Color(0xFF38BDF8) }

@Composable
fun usaTemaOscuro(tema: Tema): Boolean = when (tema) {
    Tema.SISTEMA -> isSystemInDarkTheme()
    Tema.OSCURO -> true
    Tema.CLARO -> false
}

@Composable
fun TemaChecklist(oscuro: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAcento provides if (oscuro) Color(0xFF38BDF8) else Color(0xFF00668A)) {
        MaterialTheme(
            colorScheme = if (oscuro) EsquemaOscuro else EsquemaClaro,
            typography = Tipografia,
            shapes = Formas,
            content = content,
        )
    }
}
