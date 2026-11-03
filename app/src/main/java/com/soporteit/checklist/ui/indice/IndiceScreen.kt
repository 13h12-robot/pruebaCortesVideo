package com.soporteit.checklist.ui.indice

import com.soporteit.checklist.ui.tema.LocalAcento
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soporteit.checklist.R
import com.soporteit.checklist.dominio.EstadoPaso
import com.soporteit.checklist.ui.componentes.ChipEstado
import com.soporteit.checklist.ui.componentes.EstadoVacio
import com.soporteit.checklist.ui.componentes.Etiqueta
import com.soporteit.checklist.ui.componentes.PantallaCargando
import com.soporteit.checklist.ui.componentes.TituloConMarca
import com.soporteit.checklist.ui.componentes.coloresEstadoPaso
import com.soporteit.checklist.ui.componentes.iconoEstadoPaso
import com.soporteit.checklist.ui.componentes.textoEstadoPaso
import com.soporteit.checklist.ui.tema.FuenteMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndiceScreen(
    onVolver: () -> Unit,
    onIrAResumen: () -> Unit,
    viewModel: IndiceViewModel = viewModel(factory = IndiceViewModel.Fabrica),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val volver by rememberUpdatedState(onVolver)
    LaunchedEffect(viewModel) { viewModel.saltoHecho.collect { volver() } }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_volver))
                    }
                },
                title = { TituloConMarca(stringResource(R.string.indice_titulo)) },
            )
        },
        bottomBar = {
            if (!estado.cargando && !estado.noDisponible) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 8.dp) {
                    Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(16.dp)) {
                        val actual = estado.numeroActual
                        Button(
                            onClick = if (actual != null) onVolver else onIrAResumen,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text(
                                if (actual != null) {
                                    stringResource(R.string.indice_continuar, actual)
                                } else {
                                    stringResource(R.string.indice_ir_resumen)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { relleno ->
        if (estado.cargando) {
            PantallaCargando(Modifier.padding(relleno))
            return@Scaffold
        }
        if (estado.noDisponible) {
            EstadoVacio(
                icono = Icons.Filled.ErrorOutline,
                titulo = stringResource(R.string.error_incidencia_no_encontrada),
                modifier = Modifier.padding(relleno),
            ) { Button(onClick = onVolver) { Text(stringResource(R.string.cd_volver)) } }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(relleno),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "cabecera") { Cabecera(estado) }
            item(key = "filtros") { Filtros(estado, viewModel::filtrar) }
            val visibles = estado.visibles
            if (visibles.isEmpty()) {
                item(key = "vacio") {
                    EstadoVacio(
                        icono = Icons.Filled.FilterListOff,
                        titulo = stringResource(R.string.indice_vacio_titulo),
                        texto = stringResource(R.string.indice_vacio_texto),
                    )
                }
            }
            items(visibles, key = { "paso-${it.paso.id}" }) { elemento ->
                FilaPaso(elemento, onClick = { viewModel.irA(elemento.paso.id) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cabecera(estado: IndiceUiState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Etiqueta(stringResource(R.string.inicio_manual_activo), modifier = Modifier.weight(1f))
                if (estado.equipo.isNotBlank()) {
                    Text(estado.equipo, fontFamily = FuenteMono, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(estado.manualTitulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            val r = estado.recuento
            val total = estado.elementos.size.coerceAtLeast(1)
            val c = MaterialTheme.colorScheme
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val ok = r.descartados + r.decididos
                Contador(pluralStringResource(R.plurals.contador_ok, ok, ok), c.tertiary)
                Contador(pluralStringResource(R.plurals.contador_problemas, r.problemas, r.problemas), c.error)
                Contador(pluralStringResource(R.plurals.contador_saltados, r.saltados, r.saltados), c.onSurfaceVariant)
                Contador(pluralStringResource(R.plurals.contador_pendientes, r.pendientes, r.pendientes), c.onSurfaceVariant)
            }
            // Barra segmentada por estado
            Row(
                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.surfaceVariant),
            ) {
                listOf(
                    (r.descartados + r.decididos) to c.tertiary,
                    r.problemas to c.error,
                    r.saltados to c.outline,
                ).forEach { (n, color) ->
                    if (n > 0) Box(Modifier.weight(n.toFloat() / total).fillMaxSize().background(color))
                }
                val resto = total - (r.descartados + r.decididos + r.problemas + r.saltados)
                if (resto > 0) Box(Modifier.weight(resto.toFloat() / total).fillMaxSize())
            }
        }
    }
}

@Composable
private fun Contador(texto: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(start = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun Filtros(estado: IndiceUiState, onFiltro: (FiltroIndice) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            FiltroIndice.TODOS to R.string.filtro_todos,
            FiltroIndice.PROBLEMAS to R.string.filtro_problemas,
            FiltroIndice.DESCARTADOS to R.string.filtro_descartados,
            FiltroIndice.SALTADOS to R.string.filtro_saltados,
            FiltroIndice.PENDIENTES to R.string.filtro_pendientes,
        ).forEach { (filtro, texto) ->
            FilterChip(
                selected = estado.filtro == filtro,
                onClick = { onFiltro(filtro) },
                label = { Text(stringResource(texto, estado.cuenta(filtro))) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun FilaPaso(elemento: ElementoIndice, onClick: () -> Unit) {
    val actual = elemento.estado == EstadoPaso.ACTUAL
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = if (actual) c.surfaceContainerHighest else c.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (actual) Box(Modifier.width(5.dp).fillMaxHeight().background(LocalAcento.current))
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val colores = coloresEstadoPaso(elemento.estado)
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(colores.fondo),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("%02d".format(elemento.numero), fontFamily = FuenteMono, style = MaterialTheme.typography.labelMedium, color = colores.texto)
                    }
                    Column(Modifier.weight(1f)) {
                        if (actual) Etiqueta(stringResource(R.string.estado_paso_actual))
                        Text(
                            elemento.paso.titulo,
                            style = if (actual) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val secundario = elemento.opcionElegida ?: elemento.paso.categoria
                        if (secundario != null) {
                            Text(
                                secundario,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!actual) {
                        ChipEstado(
                            texto = textoEstadoPaso(elemento.estado),
                            colores = coloresEstadoPaso(elemento.estado),
                            icono = iconoEstadoPaso(elemento.estado),
                        )
                    }
                }
                if (elemento.nota.isNotBlank()) {
                    Surface(color = c.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
                        Text(
                            elemento.nota,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FuenteMono,
                            color = c.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}
