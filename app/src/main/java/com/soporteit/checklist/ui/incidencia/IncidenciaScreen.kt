package com.soporteit.checklist.ui.incidencia

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soporteit.checklist.R
import com.soporteit.checklist.contenido.Comando
import com.soporteit.checklist.contenido.Paso
import com.soporteit.checklist.contenido.TipoPaso
import com.soporteit.checklist.dominio.ResultadoPaso
import com.soporteit.checklist.ui.componentes.BarraProgreso
import com.soporteit.checklist.ui.componentes.ChipEstado
import com.soporteit.checklist.ui.componentes.ColoresChip
import com.soporteit.checklist.ui.componentes.EstadoVacio
import com.soporteit.checklist.ui.componentes.Etiqueta
import com.soporteit.checklist.ui.componentes.PantallaCargando
import com.soporteit.checklist.ui.componentes.TarjetaComando
import com.soporteit.checklist.ui.componentes.TituloConMarca
import com.soporteit.checklist.ui.componentes.comoEstadoPaso
import com.soporteit.checklist.ui.componentes.textoEstadoPaso
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidenciaScreen(
    onSalir: () -> Unit,
    onAbrirIndice: () -> Unit,
    onTerminado: () -> Unit,
    viewModel: IncidenciaViewModel = viewModel(factory = IncidenciaViewModel.Fabrica),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val ambito = rememberCoroutineScope()
    val portapapeles = LocalClipboardManager.current
    var dialogoProblema by rememberSaveable { mutableStateOf(false) }

    // Al terminar el recorrido se pasa al resumen.
    val terminado by rememberUpdatedState(onTerminado)
    LaunchedEffect(estado.terminado, estado.cargando) {
        if (!estado.cargando && estado.terminado && estado.error == null) terminado()
    }

    // Atrás del sistema = paso anterior; si no hay, sale al inicio.
    BackHandler(enabled = estado.puedeVolver) { viewModel.volverAtras() }

    val contexto = LocalContext.current
    val onCopiar: (Comando) -> Unit = { comando ->
        portapapeles.setText(AnnotatedString(comando.texto))
        // Desde Android 13 el sistema ya muestra su propio aviso al copiar.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) ambito.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(contexto.getString(R.string.comando_copiado, comando.texto))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onSalir) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_salir_incidencia))
                    }
                },
                title = { TituloConMarca(estado.manualTitulo) },
                actions = {
                    if (estado.paso != null) {
                        val descripcionIndice = stringResource(
                            R.string.cd_abrir_indice,
                            estado.pasosEvaluados,
                            estado.progreso.total,
                        )
                        FilledTonalButton(
                            onClick = onAbrirIndice,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = descripcionIndice },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                stringResource(R.string.incidencia_indice, estado.pasosEvaluados, estado.progreso.total),
                                modifier = Modifier.padding(start = 6.dp).clearAndSetSemantics {},
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            val paso = estado.paso
            if (paso != null && estado.error == null) {
                when (paso.tipo) {
                    TipoPaso.ACCION -> BarraResultados(
                        onProblema = { dialogoProblema = true },
                        onDescartado = { viewModel.marcar(ResultadoPaso.DESCARTADO) },
                        onSaltar = { viewModel.marcar(ResultadoPaso.SALTADO) },
                    )
                    TipoPaso.DECISION -> BarraOpciones(
                        paso = paso,
                        elegida = estado.registroActual?.opcionElegida,
                        onElegir = viewModel::elegirOpcion,
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { relleno ->
        val modificador = Modifier.fillMaxSize().padding(relleno).consumeWindowInsets(relleno)
        when {
            estado.cargando -> PantallaCargando(modificador)
            estado.error != null -> ErrorIncidenciaVista(
                error = estado.error!!,
                modifier = modificador,
                onSalir = onSalir,
                onAbrirIndice = onAbrirIndice,
                onIrAlResumen = onTerminado,
            )
            estado.paso != null -> ContenidoPaso(
                estado = estado,
                paso = estado.paso!!,
                nota = viewModel.nota,
                notaSinGuardar = viewModel.notaSinGuardar,
                onNota = viewModel::onNotaCambiada,
                onCopiar = onCopiar,
                onVolver = viewModel::volverAtras,
                modifier = modificador,
            )
            else -> PantallaCargando(modificador)
        }
    }

    if (dialogoProblema) {
        AlertDialog(
            onDismissRequest = { dialogoProblema = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.dialogo_problema_titulo)) },
            text = { Text(stringResource(R.string.dialogo_problema_texto)) },
            confirmButton = {
                TextButton(onClick = {
                    dialogoProblema = false
                    viewModel.marcar(ResultadoPaso.PROBLEMA)
                }) { Text(stringResource(R.string.dialogo_problema_seguir)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    dialogoProblema = false
                    viewModel.marcar(ResultadoPaso.PROBLEMA, irAlResumen = true)
                }) { Text(stringResource(R.string.dialogo_problema_resumen)) }
            },
        )
    }
}

@Composable
private fun ContenidoPaso(
    estado: IncidenciaUiState,
    paso: Paso,
    nota: String,
    notaSinGuardar: Boolean,
    onNota: (String) -> Unit,
    onCopiar: (Comando) -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        // Cabecera: código, progreso y paso anterior
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Etiqueta(stringResource(R.string.incidencia_codigo_en_curso, estado.codigo), modifier = Modifier.weight(1f))
                    if (estado.puedeVolver) {
                        TextButton(onClick = onVolver, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.cd_paso_anterior), modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                BarraProgreso(
                    etiqueta = stringResource(R.string.incidencia_progreso),
                    valor = stringResource(
                        R.string.incidencia_progreso_valor,
                        estado.progreso.posicion,
                        estado.progreso.total,
                        estado.progreso.porcentaje,
                    ),
                    fraccion = estado.progreso.fraccion,
                )
            }
        }

        Card(
            modifier = Modifier.padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (paso.tipo == TipoPaso.DECISION) {
                        ChipEstado(
                            texto = stringResource(R.string.incidencia_decision),
                            colores = ColoresChip(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f), MaterialTheme.colorScheme.secondary),
                            icono = Icons.AutoMirrored.Filled.HelpOutline,
                        )
                    }
                    paso.categoria?.let { categoria ->
                        ChipEstado(
                            texto = categoria.uppercase(),
                            colores = ColoresChip(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Text(
                    stringResource(R.string.paso_titulo_numerado, estado.numeroPaso, paso.titulo),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )

                estado.registroActual?.let { registro ->
                    val resultado = registro.resultado
                    if (resultado != null) {
                        val texto = if (resultado == ResultadoPaso.DECISION) {
                            stringResource(R.string.incidencia_respondido_antes, registro.opcionElegida.orEmpty())
                        } else {
                            stringResource(R.string.incidencia_marcado_antes, textoEstadoPaso(resultado.comoEstadoPaso()))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.History, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (paso.detalle.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            paso.detalle.forEach { linea ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp).padding(top = 2.dp),
                                    )
                                    Text(linea, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }

                paso.comandos.forEach { comando -> TarjetaComando(comando, onCopiar) }

                SeccionNota(pasoId = paso.id, nota = nota, sinGuardar = notaSinGuardar, onNota = onNota)
            }
        }
    }
}

@Composable
private fun SeccionNota(pasoId: String, nota: String, sinGuardar: Boolean, onNota: (String) -> Unit) {
    var abierta by rememberSaveable(pasoId) { mutableStateOf(nota.isNotBlank()) }
    val estadoDesplegable = stringResource(if (abierta) R.string.estado_desplegado else R.string.estado_plegado)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { abierta = !abierta },
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { stateDescription = estadoDesplegable },
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    stringResource(if (nota.isBlank()) R.string.nota_anadir else R.string.nota_editar),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                Icon(if (abierta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
            }
        }
        AnimatedVisibility(visible = abierta) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = nota,
                    onValueChange = onNota,
                    placeholder = { Text(stringResource(R.string.nota_hint)) },
                    label = { Text(stringResource(R.string.nota_editar)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    val color = if (sinGuardar) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary
                    Icon(if (sinGuardar) Icons.Filled.CloudUpload else Icons.Filled.CloudDone, null, Modifier.size(14.dp), tint = color)
                    Text(
                        stringResource(if (sinGuardar) R.string.nota_guardando else R.string.nota_guardado),
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

/** Botones de resultado fijos abajo, al alcance del pulgar: Problema · Descartado · Saltar. */
@Composable
private fun BarraResultados(onProblema: () -> Unit, onDescartado: () -> Unit, onSaltar: () -> Unit) {
    PanelInferior {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonResultado(
                texto = stringResource(R.string.resultado_problema),
                subtexto = stringResource(R.string.resultado_problema_sub),
                icono = Icons.Filled.Warning,
                descripcion = stringResource(R.string.cd_resultado_problema),
                fondo = MaterialTheme.colorScheme.errorContainer,
                contenido = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onProblema,
                peso = 1f,
            )
            BotonResultado(
                texto = stringResource(R.string.resultado_descartado),
                subtexto = null,
                icono = Icons.Filled.Check,
                descripcion = stringResource(R.string.cd_resultado_descartado),
                fondo = MaterialTheme.colorScheme.tertiaryContainer,
                contenido = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = onDescartado,
                peso = 1.4f,
            )
            BotonResultado(
                texto = stringResource(R.string.resultado_saltar),
                subtexto = stringResource(R.string.resultado_saltar_sub),
                icono = Icons.Filled.FastForward,
                descripcion = stringResource(R.string.cd_resultado_saltar),
                fondo = MaterialTheme.colorScheme.surfaceContainerHighest,
                contenido = MaterialTheme.colorScheme.onSurface,
                onClick = onSaltar,
                peso = 1f,
            )
        }
    }
}

@Composable
private fun RowScope.BotonResultado(
    texto: String,
    subtexto: String?,
    icono: ImageVector,
    descripcion: String,
    fondo: Color,
    contenido: Color,
    onClick: () -> Unit,
    peso: Float,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .weight(peso)
            .heightIn(min = 60.dp)
            .semantics { contentDescription = descripcion },
        colors = ButtonDefaults.buttonColors(containerColor = fondo, contentColor = contenido),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
    ) {
        // El botón ya lleva una descripción completa: el contenido no se lee por separado.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics {}) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                texto,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtexto != null) {
                Text(subtexto, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Opciones de un paso de decisión, también abajo y con botones grandes. */
@Composable
private fun BarraOpciones(paso: Paso, elegida: String?, onElegir: (Int) -> Unit) {
    PanelInferior {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            paso.opciones.forEachIndexed { indice, opcion ->
                val marcada = opcion.texto == elegida
                Button(
                    onClick = { onElegir(indice) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = if (marcada) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                ) {
                    Text(opcion.texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun PanelInferior(contenido: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) { contenido() }
    }
}

@Composable
private fun ErrorIncidenciaVista(
    error: ErrorIncidencia,
    modifier: Modifier,
    onSalir: () -> Unit,
    onAbrirIndice: () -> Unit,
    onIrAlResumen: () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        EstadoVacio(
            icono = Icons.Filled.ErrorOutline,
            titulo = stringResource(
                when (error) {
                    ErrorIncidencia.NO_ENCONTRADA -> R.string.error_incidencia_no_encontrada
                    ErrorIncidencia.MANUAL_NO_DISPONIBLE -> R.string.error_manual_no_disponible
                    ErrorIncidencia.PASO_NO_DISPONIBLE -> R.string.error_paso_no_disponible
                },
            ),
        ) {
            when (error) {
                ErrorIncidencia.NO_ENCONTRADA -> Button(onClick = onSalir) { Text(stringResource(R.string.volver_inicio)) }
                ErrorIncidencia.MANUAL_NO_DISPONIBLE -> Button(onClick = onIrAlResumen) { Text(stringResource(R.string.inicio_ir_resumen)) }
                ErrorIncidencia.PASO_NO_DISPONIBLE -> Button(onClick = onAbrirIndice) {
                    Text(stringResource(R.string.abrir_indice))
                }
            }
        }
    }
}
