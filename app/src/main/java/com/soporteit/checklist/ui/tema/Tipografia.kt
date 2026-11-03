package com.soporteit.checklist.ui.tema

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Fuente monoespaciada para comandos, códigos y etiquetas (JetBrains Mono en el diseño). */
val FuenteMono: FontFamily = FontFamily.Monospace

/** Escala del diseño: textos algo mayores que M3 por defecto para leer de un vistazo. */
val Tipografia = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
        labelLarge = labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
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
