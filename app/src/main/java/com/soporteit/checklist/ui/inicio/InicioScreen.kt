package com.soporteit.checklist.ui.inicio

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soporteit.checklist.R
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.datos.Tema
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.ui.componentes.BarraProgreso
import com.soporteit.checklist.ui.componentes.ChipEstado
import com.soporteit.checklist.ui.componentes.ColoresChip
import com.soporteit.checklist.ui.componentes.EstadoVacio
import com.soporteit.checklist.ui.componentes.Etiqueta
import com.soporteit.checklist.ui.componentes.PantallaCargando
import com.soporteit.checklist.ui.componentes.TituloConMarca
import com.soporteit.checklist.ui.componentes.coloresEstadoIncidencia
import com.soporteit.checklist.ui.componentes.iconoManual
import com.soporteit.checklist.ui.componentes.textoEstadoIncidencia
import com.soporteit.checklist.ui.navegacion.BarraNavegacion
import com.soporteit.checklist.ui.navegacion.Pestana
import com.soporteit.checklist.ui.tema.FuenteMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioScreen(
    hayIncidencia: Boolean,
    onPestana: (Pestana) -> Unit,
    onAbrirIncidencia: (Long) -> Unit,
    onAbrirResumen: (Long) -> Unit,
    viewModel: InicioViewModel = viewModel(factory = InicioViewModel.Fabrica),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val peticion by viewModel.peticion.collectAsStateWithLifecycle()
    val aDescartar by viewModel.aDescartar.collectAsStateWithLifecycle()

    val abrir by rememberUpdatedState(onAbrirIncidencia)
    LaunchedEffect(viewModel) {
        viewModel.abrirIncidencia.collect { abrir(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TituloConMarca(stringResource(R.string.inicio_titulo)) },
                actions = { MenuTema(estado.tema, viewModel::cambiarTema) },
            )
        },
        bottomBar = { BarraNavegacion(Pestana.INICIO, hayIncidencia, onPestana) },
    ) { relleno ->
        when {
            estado.cargando -> PantallaCargando(Modifier.padding(relleno))
            estado.error != null -> EstadoVacio(
                icono = Icons.Filled.ErrorOutline,
                titulo = stringResource(R.string.error_cargar_manuales, estado.error.orEmpty()),
                modifier = Modifier.padding(relleno),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(relleno),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (estado.provisional) {
                    item(key = "provisional") { AvisoProvisional() }
                }
                estado.enCurso?.let { tarjeta ->
                    item(key = "en-curso") {
                        TarjetaIncidenciaEnCurso(
                            tarjeta = tarjeta,
                            onContinuar = {
                                if (tarjeta.terminado) onAbrirResumen(tarjeta.id) else onAbrirIncidencia(tarjeta.id)
                            },
                            onDescartar = { viewModel.pedirDescartar(tarjeta) },
                        )
                    }
                }
                item(key = "cabecera-manuales") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.inicio_nuevo_manual),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            pluralStringResource(R.plurals.inicio_disponibles, estado.manuales.size, estado.manuales.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(estado.manuales, key = { "manual-${it.id}" }) { manual ->
                    TarjetaManual(manual, onNueva = { viewModel.pedirNueva(manual) })
                }
                item(key = "reciente") {
                    TarjetaRegistroReciente(
                        ultima = estado.ultimaCerrada,
                        esteMes = estado.cerradasEsteMes,
                        onAbrir = onAbrirResumen,
                        onVerHistorial = { onPestana(Pestana.HISTORIAL) },
                    )
                }
            }
        }
    }

    peticion?.let { p ->
        if (p.aDescartar != null) {
            AlertDialog(
                onDismissRequest = viewModel::cancelarNueva,
                title = { Text(stringResource(R.string.dialogo_en_curso_titulo)) },
                text = {
                    Text(stringResource(R.string.dialogo_en_curso_texto, p.aDescartar.codigo, p.aDescartar.manualTitulo))
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.cancelarNueva()
                        if (p.aDescartar.terminado) onAbrirResumen(p.aDescartar.id) else onAbrirIncidencia(p.aDescartar.id)
                    }) { Text(stringResource(R.string.dialogo_en_curso_continuar)) }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::aceptarSustitucion,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.dialogo_en_curso_descartar)) }
                },
            )
        } else {
            DialogoNuevaIncidencia(
                manual = p.manual,
                onCancelar = viewModel::cancelarNueva,
                onEmpezar = { equipo, usuario -> viewModel.crear(p.manual, equipo, usuario) },
            )
        }
    }

    aDescartar?.let { tarjeta ->
        AlertDialog(
            onDismissRequest = viewModel::cancelarDescartar,
            title = { Text(stringResource(R.string.dialogo_descartar_titulo)) },
            text = { Text(stringResource(R.string.dialogo_descartar_texto, tarjeta.codigo)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmarDescartar,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.descartar)) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelarDescartar) { Text(stringResource(R.string.cancelar)) } },
        )
    }
}

@Composable
private fun MenuTema(tema: Tema, onCambiar: (Tema) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { abierto = true }) {
            Icon(iconoTema(tema), contentDescription = stringResource(R.string.cd_tema))
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            listOf(
                Tema.OSCURO to R.string.tema_oscuro,
                Tema.CLARO to R.string.tema_claro,
                Tema.SISTEMA to R.string.tema_sistema,
            ).forEach { (opcion, texto) ->
                DropdownMenuItem(
                    text = { Text(stringResource(texto)) },
                    leadingIcon = { Icon(iconoTema(opcion), contentDescription = null) },
                    trailingIcon = if (opcion == tema) {
                        { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        abierto = false
                        onCambiar(opcion)
                    },
                )
            }
        }
    }
}

private fun iconoTema(tema: Tema): ImageVector = when (tema) {
    Tema.OSCURO -> Icons.Filled.DarkMode
    Tema.CLARO -> Icons.Filled.LightMode
    Tema.SISTEMA -> Icons.Filled.BrightnessAuto
}

@Composable
private fun AvisoProvisional() {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                stringResource(R.string.inicio_contenido_provisional),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun TarjetaIncidenciaEnCurso(tarjeta: TarjetaEnCurso, onContinuar: () -> Unit, onDescartar: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChipEstado(
                    texto = if (tarjeta.terminado) stringResource(R.string.inicio_pendiente_cierre) else stringResource(R.string.estado_en_curso),
                    colores = ColoresChip(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.primary),
                )
                Text(
                    tarjeta.codigo,
                    fontFamily = FuenteMono,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                Etiqueta(stringResource(R.string.inicio_manual_activo))
                Text(tarjeta.manualTitulo, style = MaterialTheme.typography.titleLarge)
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilaDato(stringResource(R.string.etiqueta_equipo), tarjeta.equipo)
                    FilaDato(stringResource(R.string.etiqueta_usuario), tarjeta.usuario)
                    tarjeta.ultimoPasoCompletado?.let { ultimo ->
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp),
                            )
                            Column {
                                Etiqueta(stringResource(R.string.inicio_ultimo_paso), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(ultimo, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            tarjeta.progreso?.let { p ->
                BarraProgreso(
                    etiqueta = stringResource(R.string.progreso_paso, p.posicion, p.total),
                    valor = stringResource(R.string.progreso_porcentaje, p.porcentaje),
                    fraccion = p.fraccion,
                )
            }
            Button(
                onClick = onContinuar,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    stringResource(if (tarjeta.terminado) R.string.inicio_ir_resumen else R.string.inicio_continuar),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.size(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
            TextButton(
                onClick = onDescartar,
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.descartar)) }
        }
    }
}

@Composable
private fun FilaDato(etiqueta: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            valor.ifBlank { stringResource(R.string.sin_dato) },
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun TarjetaManual(manual: Manual, onNueva: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(iconoManual(manual.icono), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            manual.titulo,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ChipEstado(
                            texto = pluralStringResource(R.plurals.pasos_count, manual.pasos.size, manual.pasos.size),
                            colores = ColoresChip(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.primary),
                        )
                    }
                    if (manual.descripcion.isNotBlank()) {
                        Text(
                            manual.descripcion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    manual.duracionEstimada?.let { duracion ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Schedule, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(duracion, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            FilledTonalButton(
                onClick = onNueva,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.inicio_nueva_incidencia), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun TarjetaRegistroReciente(
    ultima: FilaHistorial?,
    esteMes: Int,
    onAbrir: (Long) -> Unit,
    onVerHistorial: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Etiqueta(stringResource(R.string.inicio_registro_reciente), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(
                    pluralStringResource(R.plurals.inicio_cerradas_mes, esteMes, esteMes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (ultima == null) {
                Text(
                    stringResource(R.string.inicio_sin_historial),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val inc = ultima.incidencia
                Surface(
                    onClick = { onAbrir(inc.id) },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                inc.equipo.ifBlank { GeneradorResumen.codigo(inc.id) },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val hace = DateUtils.getRelativeTimeSpanString(
                                inc.fin ?: inc.inicio,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            ).toString()
                            Text(
                                stringResource(R.string.inicio_cerrada_hace, hace.lowercase()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ChipEstado(textoEstadoIncidencia(inc.estado), coloresEstadoIncidencia(inc.estado))
                    }
                }
            }
            Surface(
                onClick = onVerHistorial,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.inicio_ver_historial), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun DialogoNuevaIncidencia(manual: Manual, onCancelar: () -> Unit, onEmpezar: (String, String) -> Unit) {
    var equipo by rememberSaveable { mutableStateOf("") }
    var usuario by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = {
            Column {
                Text(stringResource(R.string.dialogo_nueva_titulo))
                Text(manual.titulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = equipo,
                    onValueChange = { equipo = it },
                    label = { Text(stringResource(R.string.dialogo_nueva_equipo)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = usuario,
                    onValueChange = { usuario = it },
                    label = { Text(stringResource(R.string.dialogo_nueva_usuario)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.dialogo_nueva_opcional),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onEmpezar(equipo, usuario) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.empezar))
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(R.string.cancelar)) } },
    )
}
