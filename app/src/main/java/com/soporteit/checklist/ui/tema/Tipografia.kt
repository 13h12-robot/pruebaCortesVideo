package com.soporteit.checklist.ui.tema

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.soporteit.checklist.R

/** Fuente de texto del diseño (Geist, licencia OFL; ver docs/licencias). Incluida en la app: sin red. */
val FuenteTexto: FontFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

/**
 * Fuente monoespaciada para comandos, códigos y etiquetas. El diseño usa JetBrains Mono;
 * se usa Geist Mono (misma familia que el texto) porque está disponible en TTF con licencia OFL.
 */
val FuenteMono: FontFamily = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
    Font(R.font.geist_mono_semibold, FontWeight.SemiBold),
    Font(R.font.geist_mono_bold, FontWeight.Bold),
)

private fun TextStyle.conTexto() = copy(fontFamily = FuenteTexto)

/** Escala del diseño: textos algo mayores que M3 por defecto para leer de un vistazo. */
val Tipografia = Typography().run {
    Typography(
        displayLarge = displayLarge.conTexto(),
        displayMedium = displayMedium.conTexto(),
        displaySmall = displaySmall.conTexto(),
        headlineLarge = headlineLarge.conTexto(),
        titleSmall = titleSmall.conTexto(),
        bodySmall = bodySmall.conTexto(),
        labelMedium = labelMedium.conTexto(),
        labelSmall = labelSmall.conTexto(),
        headlineMedium = headlineMedium.conTexto().copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.conTexto().copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.conTexto().copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.conTexto().copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.conTexto().copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = bodyMedium.conTexto().copy(fontSize = 15.sp, lineHeight = 22.sp),
        labelLarge = labelLarge.conTexto().copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    )
}

/** Etiqueta pequeña en mayúsculas y monoespaciada ("MANUAL ACTIVO", "PASO ACTUAL"). */
val EstiloEtiqueta = TextStyle(
    fontFamily = FuenteMono,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.8.sp,
)

/** Texto de comandos copiables. */
val EstiloCodigo = TextStyle(
    fontFamily = FuenteMono,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
)
