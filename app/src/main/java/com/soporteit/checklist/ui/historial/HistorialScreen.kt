package com.soporteit.checklist.ui.historial

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soporteit.checklist.R
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.ui.componentes.ChipEstado
import com.soporteit.checklist.ui.componentes.EstadoVacio
import com.soporteit.checklist.ui.componentes.Etiqueta
import com.soporteit.checklist.ui.componentes.PantallaCargando
import com.soporteit.checklist.ui.componentes.TituloConMarca
import com.soporteit.checklist.ui.componentes.coloresEstadoIncidencia
import com.soporteit.checklist.ui.componentes.formatoDuracion
import com.soporteit.checklist.ui.componentes.iconoEstadoIncidencia
import com.soporteit.checklist.ui.componentes.textoEstadoIncidencia
import com.soporteit.checklist.ui.navegacion.BarraNavegacion
import com.soporteit.checklist.ui.navegacion.Pestana
import com.soporteit.checklist.ui.tema.FuenteMono
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(
    hayIncidencia: Boolean,
    onPestana: (Pestana) -> Unit,
    onAbrirResumen: (Long) -> Unit,
    viewModel: HistorialViewModel = viewModel(factory = HistorialViewModel.Fabrica),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { TituloConMarca(stringResource(R.string.historial_titulo)) }) },
        bottomBar = { BarraNavegacion(Pestana.HISTORIAL, hayIncidencia, onPestana) },
    ) { relleno ->
        if (estado.cargando) {
            PantallaCargando(Modifier.padding(relleno))
            return@Scaffold
        }
        LazyColumn(
            // Con el teclado abierto (buscador) la lista se puede seguir desplazando hasta el final.
            modifier = Modifier.fillMaxSize().padding(relleno).consumeWindowInsets(relleno).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "cabecera") { Cabecera(estado) }
            item(key = "busqueda") {
                Busqueda(
                    estado = estado,
                    busqueda = viewModel.busqueda,
                    onBuscar = viewModel::buscar,
                    onEstado = viewModel::filtrarEstado,
                    onManual = viewModel::filtrarManual,
                )
            }
            when {
                estado.total == 0 -> item(key = "vacio") {
                    EstadoVacio(
                        icono = Icons.Filled.History,
                        titulo = stringResource(R.string.historial_vacio_titulo),
                        texto = stringResource(R.string.historial_vacio_texto),
                    )
                }
                estado.grupos.isEmpty() -> item(key = "sin-resultados") {
                    EstadoVacio(
                        icono = Icons.Filled.SearchOff,
                        titulo = stringResource(R.string.historial_sin_resultados_titulo),
                        texto = stringResource(R.string.historial_sin_resultados_texto),
                    ) {
                        OutlinedButton(onClick = viewModel::restaurar) { Text(stringResource(R.string.historial_restaurar)) }
                    }
                }
            }
            estado.grupos.forEach { grupo ->
                item(key = "dia-${grupo.dia}") { SeparadorDia(grupo.dia) }
                items(grupo.filas, key = { it.incidencia.id }) { fila ->
                    TarjetaIncidencia(fila, onClick = { onAbrirResumen(fila.incidencia.id) })
                }
            }
        }
    }
}

@Composable
private fun Cabecera(estado: HistorialUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.historial_subtitulo),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val c = MaterialTheme.colorScheme
            Contador(Icons.Filled.Folder, stringResource(R.string.historial_total), estado.total, c.primary, Modifier.weight(1f))
            Contador(Icons.Filled.CheckCircle, stringResource(R.string.filtro_resueltas_corto), estado.resueltas, c.tertiary, Modifier.weight(1f))
            Contador(Icons.Filled.Warning, stringResource(R.string.filtro_escaladas_corto), estado.escaladas, c.secondary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Contador(icono: ImageVector, texto: String, valor: Int, color: Color, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, null, Modifier.size(18.dp), tint = color)
            Column(Modifier.padding(start = 8.dp)) {
                Text(texto, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text("$valor", style = MaterialTheme.typography.titleMedium, color = color)
            }
        }
    }
}

@Composable
private fun Busqueda(
    estado: HistorialUiState,
    busqueda: String,
    onBuscar: (String) -> Unit,
    onEstado: (EstadoIncidencia?) -> Unit,
    onManual: (String?) -> Unit,
) {
    val foco = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = busqueda,
            onValueChange = onBuscar,
            placeholder = { Text(stringResource(R.string.historial_buscar)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (busqueda.isNotEmpty()) {
                {
                    IconButton(onClick = { onBuscar("") }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_limpiar_busqueda))
                    }
                }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val f = estado.filtro
            FilterChip(
                selected = f.estado == null && f.manualId == null,
                onClick = {
                    onEstado(null)
                    onManual(null)
                },
                label = { Text(stringResource(R.string.filtro_todas)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            FilterChip(
                selected = f.estado == EstadoIncidencia.RESUELTA,
                onClick = { onEstado(if (f.estado == EstadoIncidencia.RESUELTA) null else EstadoIncidencia.RESUELTA) },
                label = { Text(stringResource(R.string.estado_resuelta)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            FilterChip(
                selected = f.estado == EstadoIncidencia.ESCALADA,
                onClick = { onEstado(if (f.estado == EstadoIncidencia.ESCALADA) null else EstadoIncidencia.ESCALADA) },
                label = { Text(stringResource(R.string.estado_escalada)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            estado.manuales.forEach { manual ->
                FilterChip(
                    selected = f.manualId == manual.id,
                    onClick = { onManual(if (f.manualId == manual.id) null else manual.id) },
                    label = { Text(manual.titulo) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun SeparadorDia(dia: LocalDate) {
    val hoy = LocalDate.now()
    val fecha = DateTimeFormatter.ofPattern(stringResource(R.string.formato_dia)).format(dia)
    val texto = when (dia) {
        hoy -> stringResource(R.string.historial_hoy, fecha)
        hoy.minusDays(1) -> stringResource(R.string.historial_ayer, fecha)
        else -> fecha
    }
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Etiqueta(texto, encabezado = true, color = if (dia == hoy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(start = 8.dp).weight(1f))
    }
}

@Composable
private fun TarjetaIncidencia(fila: FilaHistorial, onClick: () -> Unit) {
    val inc = fila.incidencia
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = c.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        inc.equipo.ifBlank { stringResource(R.string.historial_sin_equipo) },
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FuenteMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (inc.usuario.isNotBlank()) {
                        Text(inc.usuario, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChipEstado(textoEstadoIncidencia(inc.estado), coloresEstadoIncidencia(inc.estado), iconoEstadoIncidencia(inc.estado))
                    Text(
                        DateTimeFormatter.ofPattern(stringResource(R.string.formato_hora)).format(Instant.ofEpochMilli(inc.fin ?: inc.inicio).atZone(ZoneId.systemDefault())),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant,
                    )
                }
            }
            Surface(color = c.surfaceContainer, shape = MaterialTheme.shapes.small) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(inc.manualTitulo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.Timer, null, Modifier.size(14.dp), tint = c.onSurfaceVariant)
                        Text(
                            GeneradorResumen.formatearDuracion((inc.fin ?: inc.inicio) - inc.inicio, formatoDuracion()),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    if (fila.problemas > 0) {
                        Text(
                            pluralStringResource(R.plurals.historial_problemas, fila.problemas, fila.problemas),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.error,
                        )
                    }
                    if (inc.solucion.isNotBlank()) {
                        Etiqueta(
                            stringResource(
                                if (inc.estado == EstadoIncidencia.ESCALADA) R.string.historial_motivo_escalado else R.string.historial_solucion,
                            ),
                            color = if (inc.estado == EstadoIncidencia.ESCALADA) c.secondary else c.onSurfaceVariant,
                        )
                        Text(inc.solucion, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Text(
                GeneradorResumen.codigo(inc.id),
                fontFamily = FuenteMono,
                style = MaterialTheme.typography.labelSmall,
                color = c.onSurfaceVariant,
            )
        }
    }
}
