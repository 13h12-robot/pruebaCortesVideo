package com.soporteit.checklist.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.soporteit.checklist.R
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.EstadoPaso
import com.soporteit.checklist.dominio.FormatoDuracion
import com.soporteit.checklist.dominio.ResultadoPaso
import com.soporteit.checklist.ui.tema.EstiloEtiqueta
import com.soporteit.checklist.ui.tema.LocalAcento

/**
 * Etiqueta pequeña en mayúsculas ("MANUAL ACTIVO").
 * @param encabezado true si titula una sección (TalkBack permite saltar entre encabezados).
 */
@Composable
fun Etiqueta(
    texto: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    encabezado: Boolean = false,
) {
    Text(
        text = texto.uppercase(),
        style = EstiloEtiqueta,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = if (encabezado) modifier.semantics { heading() } else modifier,
    )
}

/** Formatos de duración leídos de strings.xml. */
@Composable
fun formatoDuracion(): FormatoDuracion {
    val segundos = stringResource(R.string.duracion_segundos)
    val minutos = stringResource(R.string.duracion_minutos)
    val horas = stringResource(R.string.duracion_horas)
    return remember(segundos, minutos, horas) { FormatoDuracion(segundos, minutos, horas) }
}

/** Título de la barra superior con la marca encima, como en el diseño. */
@Composable
fun TituloConMarca(titulo: String) {
    Column {
        Etiqueta(stringResource(R.string.marca))
        Text(titulo, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Immutable
data class ColoresChip(val fondo: Color, val texto: Color)

/** Píldora de estado con icono opcional. */
@Composable
fun ChipEstado(texto: String, colores: ColoresChip, icono: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colores.fondo)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icono != null) Icon(icono, contentDescription = null, tint = colores.texto, modifier = Modifier.size(14.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium, color = colores.texto, maxLines = 1)
    }
}

@Composable
fun coloresEstadoPaso(estado: EstadoPaso): ColoresChip {
    val c = MaterialTheme.colorScheme
    return when (estado) {
        EstadoPaso.DESCARTADO -> ColoresChip(c.tertiary.copy(alpha = 0.15f), c.tertiary)
        EstadoPaso.PROBLEMA -> ColoresChip(c.errorContainer, c.onErrorContainer)
        EstadoPaso.SALTADO -> ColoresChip(c.surfaceVariant, c.onSurfaceVariant)
        EstadoPaso.DECIDIDO -> ColoresChip(c.secondary.copy(alpha = 0.15f), c.secondary)
        EstadoPaso.ACTUAL -> ColoresChip(c.primary.copy(alpha = 0.15f), c.primary)
        EstadoPaso.PENDIENTE -> ColoresChip(c.surfaceContainerHighest, c.onSurfaceVariant)
    }
}

fun iconoEstadoPaso(estado: EstadoPaso): ImageVector = when (estado) {
    EstadoPaso.DESCARTADO -> Icons.Filled.Check
    EstadoPaso.PROBLEMA -> Icons.Filled.Warning
    EstadoPaso.SALTADO -> Icons.Filled.FastForward
    EstadoPaso.DECIDIDO -> Icons.AutoMirrored.Filled.HelpOutline
    EstadoPaso.ACTUAL -> Icons.Filled.PlayArrow
    EstadoPaso.PENDIENTE -> Icons.Outlined.Circle
}

@Composable
fun textoEstadoPaso(estado: EstadoPaso): String = stringResource(
    when (estado) {
        EstadoPaso.PENDIENTE -> R.string.estado_paso_pendiente
        EstadoPaso.ACTUAL -> R.string.estado_paso_actual
        EstadoPaso.DESCARTADO -> R.string.estado_paso_descartado
        EstadoPaso.PROBLEMA -> R.string.estado_paso_problema
        EstadoPaso.SALTADO -> R.string.estado_paso_saltado
        EstadoPaso.DECIDIDO -> R.string.estado_paso_decidido
    },
)

fun ResultadoPaso.comoEstadoPaso(): EstadoPaso = when (this) {
    ResultadoPaso.DESCARTADO -> EstadoPaso.DESCARTADO
    ResultadoPaso.PROBLEMA -> EstadoPaso.PROBLEMA
    ResultadoPaso.SALTADO -> EstadoPaso.SALTADO
    ResultadoPaso.DECISION -> EstadoPaso.DECIDIDO
}

@Composable
fun textoEstadoIncidencia(estado: EstadoIncidencia): String = stringResource(
    when (estado) {
        EstadoIncidencia.EN_CURSO -> R.string.estado_en_curso
        EstadoIncidencia.RESUELTA -> R.string.estado_resuelta
        EstadoIncidencia.ESCALADA -> R.string.estado_escalada
    },
)

@Composable
fun coloresEstadoIncidencia(estado: EstadoIncidencia): ColoresChip {
    val c = MaterialTheme.colorScheme
    return when (estado) {
        EstadoIncidencia.EN_CURSO -> ColoresChip(c.primary.copy(alpha = 0.15f), c.primary)
        EstadoIncidencia.RESUELTA -> ColoresChip(c.tertiary.copy(alpha = 0.15f), c.tertiary)
        EstadoIncidencia.ESCALADA -> ColoresChip(c.secondaryContainer, c.onSecondaryContainer)
    }
}

fun iconoEstadoIncidencia(estado: EstadoIncidencia): ImageVector = when (estado) {
    EstadoIncidencia.EN_CURSO -> Icons.Filled.PlayArrow
    EstadoIncidencia.RESUELTA -> Icons.Filled.CheckCircle
    EstadoIncidencia.ESCALADA -> Icons.Filled.Warning
}

/** Icono de un manual a partir del campo "icono" del JSON. */
fun iconoManual(nombre: String?): ImageVector = when (nombre) {
    "terminal" -> Icons.Filled.Terminal
    "speed" -> Icons.Filled.Speed
    else -> Icons.Filled.Build
}

/** "Paso X de N" + porcentaje + barra. */
@Composable
fun BarraProgreso(etiqueta: String, valor: String, fraccion: Float, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(
            progress = { fraccion },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = LocalAcento.current,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** Estado vacío / error centrado. */
@Composable
fun EstadoVacio(
    icono: ImageVector,
    titulo: String,
    texto: String? = null,
    modifier: Modifier = Modifier,
    accion: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (texto != null) {
            Text(
                texto,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (accion != null) {
            Spacer(Modifier.height(4.dp))
            accion()
        }
    }
}

@Composable
fun PantallaCargando(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.cargando), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Bloque "etiqueta / valor" de los datos de la incidencia. */
@Composable
fun DatoCelda(etiqueta: String, valor: String, modifier: Modifier = Modifier, colorValor: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(modifier, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(10.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(valor, style = MaterialTheme.typography.labelLarge, color = colorValor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

