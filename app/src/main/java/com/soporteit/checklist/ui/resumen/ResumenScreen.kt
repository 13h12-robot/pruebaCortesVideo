package com.soporteit.checklist.ui.resumen

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.soporteit.checklist.R
import com.soporteit.checklist.dominio.DatosResumen
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.EtiquetasResumen
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.dominio.RegistroPaso
import com.soporteit.checklist.dominio.ResultadoPaso
import com.soporteit.checklist.ui.componentes.ChipEstado
import com.soporteit.checklist.ui.componentes.DatoCelda
import com.soporteit.checklist.ui.componentes.EstadoVacio
import com.soporteit.checklist.ui.componentes.Etiqueta
import com.soporteit.checklist.ui.componentes.PantallaCargando
import com.soporteit.checklist.ui.componentes.TituloConMarca
import com.soporteit.checklist.ui.componentes.comoEstadoPaso
import com.soporteit.checklist.ui.componentes.coloresEstadoIncidencia
import com.soporteit.checklist.ui.componentes.coloresEstadoPaso
import com.soporteit.checklist.ui.componentes.iconoEstadoIncidencia
import com.soporteit.checklist.ui.componentes.iconoEstadoPaso
import com.soporteit.checklist.ui.componentes.textoEstadoIncidencia
import com.soporteit.checklist.ui.componentes.textoEstadoPaso
import com.soporteit.checklist.ui.tema.FuenteMono
import com.soporteit.checklist.ui.componentes.formatoDuracion
import java.time.Instant
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumenScreen(
    onVolver: () -> Unit,
    onVolverAPasos: () -> Unit,
    onBorrada: () -> Unit,
    viewModel: ResumenViewModel = viewModel(factory = ResumenViewModel.Fabrica),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var dialogoBorrar by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val borrada by rememberUpdatedState(onBorrada)
    val aPasos by rememberUpdatedState(onVolverAPasos)
    LaunchedEffect(viewModel) {
        viewModel.eventos.collect { evento ->
            when (evento) {
                is EventoResumen.Cerrada -> snackbar.showSnackbar(contexto.getString(R.string.resumen_cerrada_ok, evento.codigo))
                EventoResumen.Borrada -> borrada()
                EventoResumen.VolverAPasos -> aPasos()
            }
        }
    }

    val etiquetas = etiquetasResumen()
    val compartir = { compartirResumen(contexto, viewModel.datosResumen(), etiquetas) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_volver))
                    }
                },
                title = { TituloConMarca(stringResource(R.string.resumen_titulo)) },
                actions = {
                    if (!estado.cargando && !estado.abierta) {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_mas_opciones))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.resumen_borrar)) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    dialogoBorrar = true
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!estado.cargando && !estado.noEncontrada) {
                BarraAcciones(abierta = estado.abierta, onCerrar = viewModel::cerrar, onCompartir = compartir)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { relleno ->
        val modificador = Modifier.fillMaxSize().padding(relleno).consumeWindowInsets(relleno)
        when {
            estado.cargando -> PantallaCargando(modificador)
            estado.noEncontrada -> EstadoVacio(
                icono = Icons.Filled.ErrorOutline,
                titulo = stringResource(R.string.error_incidencia_no_encontrada),
                modifier = modificador,
            )
            else -> Contenido(
                estado = estado,
                borrador = viewModel.borrador,
                onEditar = viewModel::editar,
                onVolverAPasos = viewModel::volverAPasos,
                modifier = modificador,
            )
        }
    }

    if (dialogoBorrar) {
        AlertDialog(
            onDismissRequest = { dialogoBorrar = false },
            title = { Text(stringResource(R.string.dialogo_borrar_titulo)) },
            text = { Text(stringResource(R.string.dialogo_borrar_texto, estado.codigo)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogoBorrar = false
                        viewModel.borrar()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.borrar)) }
            },
            dismissButton = { TextButton(onClick = { dialogoBorrar = false }) { Text(stringResource(R.string.cancelar)) } },
        )
    }
}

@Composable
private fun Contenido(
    estado: ResumenUiState,
    borrador: Borrador?,
    onEditar: ((Borrador) -> Borrador) -> Unit,
    onVolverAPasos: () -> Unit,
    modifier: Modifier,
) {
    val editable = estado.abierta && borrador != null
    val formatoFecha = stringResource(R.string.formato_fecha_hora)
    // Reloj para la duración de una incidencia abierta (se refresca cada 30 s).
    val ahora by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    Column(
        modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Cabecera
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChipEstado(
                    texto = stringResource(R.string.resumen_evaluados, estado.evaluados, estado.totalPasos),
                    colores = coloresEstadoIncidencia(estado.estado),
                    icono = iconoEstadoIncidencia(estado.estado),
                )
                Text(
                    stringResource(R.string.resumen_intervencion),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Text(estado.manualTitulo, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (estado.abierta) {
                        stringResource(R.string.resumen_en_curso_texto)
                    } else {
                        stringResource(R.string.resumen_cerrada_texto, formatearFecha(estado.fin ?: estado.inicio, formatoFecha))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (estado.abierta) {
                    TextButton(onClick = onVolverAPasos, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.resumen_volver_pasos), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        // Datos de la incidencia
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Etiqueta(stringResource(R.string.resumen_datos), encabezado = true)
                if (editable) {
                    OutlinedTextField(
                        value = borrador!!.equipo,
                        onValueChange = { v -> onEditar { it.copy(equipo = v) } },
                        label = { Text(stringResource(R.string.etiqueta_equipo)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = borrador.usuario,
                        onValueChange = { v -> onEditar { it.copy(usuario = v) } },
                        label = { Text(stringResource(R.string.etiqueta_usuario)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    DatoCelda(stringResource(R.string.etiqueta_equipo), estado.equipo.ifBlank { stringResource(R.string.sin_dato) }, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary)
                    DatoCelda(stringResource(R.string.etiqueta_usuario), estado.usuario.ifBlank { stringResource(R.string.sin_dato) }, Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatoCelda(stringResource(R.string.etiqueta_fecha), formatearFecha(estado.inicio, formatoFecha), Modifier.weight(1.4f))
                    DatoCelda(
                        stringResource(R.string.etiqueta_duracion),
                        GeneradorResumen.formatearDuracion((estado.fin ?: ahora) - estado.inicio, formatoDuracion()),
                        Modifier.weight(1f),
                        MaterialTheme.colorScheme.tertiary,
                    )
                    DatoCelda(stringResource(R.string.etiqueta_codigo), estado.codigo, Modifier.weight(1f))
                }
            }
        }

        // Diagnóstico: recuento
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Etiqueta(stringResource(R.string.resumen_diagnostico), color = MaterialTheme.colorScheme.onSurfaceVariant, encabezado = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val c = MaterialTheme.colorScheme
                Recuento(
                    estado.cuenta(ResultadoPaso.DESCARTADO) + estado.cuenta(ResultadoPaso.DECISION),
                    stringResource(R.string.resumen_descartados), Icons.Filled.CheckCircle, c.tertiary, c.surfaceContainer, Modifier.weight(1f),
                )
                Recuento(
                    estado.cuenta(ResultadoPaso.PROBLEMA),
                    stringResource(R.string.resumen_problemas), Icons.Filled.Error, c.error, c.errorContainer.copy(alpha = 0.3f), Modifier.weight(1f),
                )
                Recuento(
                    estado.cuenta(ResultadoPaso.SALTADO),
                    stringResource(R.string.resumen_saltados), Icons.Filled.FastForward, c.outline, c.surfaceContainer, Modifier.weight(1f),
                )
            }
        }

        // Problemas destacados
        if (estado.problemas.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta(stringResource(R.string.resumen_problemas_registrados, estado.problemas.size), color = MaterialTheme.colorScheme.error, encabezado = true)
                estado.problemas.forEach { TarjetaRegistro(it) }
            }
        }

        // Todos los pasos realizados
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Etiqueta(stringResource(R.string.resumen_pasos_realizados), color = MaterialTheme.colorScheme.onSurfaceVariant, encabezado = true)
            val conContenido = estado.registros.filter { it.resultado != null || it.nota.isNotBlank() }
            if (conContenido.isEmpty()) {
                Text(stringResource(R.string.resumen_sin_pasos), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            conContenido.forEach { TarjetaRegistro(it) }
        }

        // Solución y estado
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Build, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Etiqueta(stringResource(R.string.resumen_solucion), modifier = Modifier.padding(start = 6.dp), encabezado = true)
                }
                if (editable) {
                    OutlinedTextField(
                        value = borrador!!.solucion,
                        onValueChange = { v -> onEditar { it.copy(solucion = v) } },
                        placeholder = { Text(stringResource(R.string.resumen_solucion_hint)) },
                        minLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Etiqueta(stringResource(R.string.etiqueta_estado), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val opciones = listOf(EstadoIncidencia.RESUELTA, EstadoIncidencia.ESCALADA)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        opciones.forEachIndexed { i, opcion ->
                            SegmentedButton(
                                selected = borrador.estadoCierre == opcion,
                                onClick = { onEditar { it.copy(estadoCierre = opcion) } },
                                shape = SegmentedButtonDefaults.itemShape(i, opciones.size),
                                modifier = Modifier.heightIn(min = 52.dp),
                                icon = { SegmentedButtonDefaults.Icon(borrador.estadoCierre == opcion) },
                            ) { Text(textoEstadoIncidencia(opcion), style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                } else {
                    Text(estado.solucion.ifBlank { stringResource(R.string.sin_dato) }, style = MaterialTheme.typography.bodyLarge)
                    ChipEstado(textoEstadoIncidencia(estado.estado), coloresEstadoIncidencia(estado.estado), iconoEstadoIncidencia(estado.estado))
                }
            }
        }
    }
}

@Composable
private fun Recuento(valor: Int, texto: String, icono: ImageVector, color: Color, fondo: Color, modifier: Modifier) {
    Surface(modifier, color = fondo, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icono, null, Modifier.size(16.dp), tint = color)
                Text("$valor", style = MaterialTheme.typography.headlineSmall, color = color, modifier = Modifier.padding(start = 4.dp))
            }
            Text(texto, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TarjetaRegistro(registro: RegistroPaso) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(registro.tituloPaso, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                registro.resultado?.let { r ->
                    val e = r.comoEstadoPaso()
                    ChipEstado(textoEstadoPaso(e), coloresEstadoPaso(e), iconoEstadoPaso(e))
                }
            }
            registro.opcionElegida?.let {
                Text(stringResource(R.string.resumen_opcion_elegida, it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            if (registro.nota.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.small) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.EditNote, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(registro.nota, style = MaterialTheme.typography.bodyMedium, fontFamily = FuenteMono)
                    }
                }
            }
        }
    }
}

@Composable
private fun BarraAcciones(abierta: Boolean, onCerrar: () -> Unit, onCompartir: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (abierta) {
                Button(
                    onClick = onCerrar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Text(stringResource(R.string.resumen_guardar_cerrar), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
                }
            }
            val contenidoCompartir: @Composable () -> Unit = {
                Icon(Icons.Filled.Share, contentDescription = null)
                Text(stringResource(R.string.resumen_compartir), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            if (abierta) {
                FilledTonalButton(onClick = onCompartir, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.medium) {
                    contenidoCompartir()
                }
            } else {
                Button(onClick = onCompartir, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = MaterialTheme.shapes.medium) {
                    contenidoCompartir()
                }
            }
        }
    }
}

@Composable
private fun etiquetasResumen(): EtiquetasResumen {
    val descartado = stringResource(R.string.compartir_resultado_descartado)
    val problema = stringResource(R.string.compartir_resultado_problema)
    val saltado = stringResource(R.string.compartir_resultado_saltado)
    val decision = stringResource(R.string.compartir_resultado_decision)
    val enCurso = stringResource(R.string.estado_en_curso)
    val resuelta = stringResource(R.string.estado_resuelta)
    val escalada = stringResource(R.string.estado_escalada)
    return EtiquetasResumen(
        titulo = stringResource(R.string.compartir_titulo),
        manual = stringResource(R.string.etiqueta_manual),
        equipo = stringResource(R.string.etiqueta_equipo),
        usuario = stringResource(R.string.etiqueta_usuario),
        fecha = stringResource(R.string.etiqueta_fecha),
        duracion = stringResource(R.string.etiqueta_duracion),
        estado = stringResource(R.string.etiqueta_estado),
        pasos = stringResource(R.string.compartir_pasos),
        nota = stringResource(R.string.etiqueta_nota),
        solucion = stringResource(R.string.resumen_solucion),
        sinDato = stringResource(R.string.sin_dato),
        sinPasos = stringResource(R.string.compartir_sin_pasos),
        formatoFecha = stringResource(R.string.formato_fecha_hora),
        formatoDuracion = formatoDuracion(),
        resultado = {
            when (it) {
                ResultadoPaso.DESCARTADO -> descartado
                ResultadoPaso.PROBLEMA -> problema
                ResultadoPaso.SALTADO -> saltado
                ResultadoPaso.DECISION -> decision
            }
        },
        estadoIncidencia = {
            when (it) {
                EstadoIncidencia.EN_CURSO -> enCurso
                EstadoIncidencia.RESUELTA -> resuelta
                EstadoIncidencia.ESCALADA -> escalada
            }
        },
    )
}

private fun compartirResumen(contexto: Context, datos: DatosResumen, etiquetas: EtiquetasResumen) {
    val texto = GeneradorResumen.texto(datos, etiquetas, ahora = System.currentTimeMillis())
    val asunto = contexto.getString(
        R.string.compartir_asunto,
        datos.codigo,
        datos.equipo.ifBlank { datos.manualTitulo },
    )
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, asunto)
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    contexto.startActivity(Intent.createChooser(envio, contexto.getString(R.string.compartir_elegir)))
}

private fun formatearFecha(milis: Long, patron: String): String =
    DateTimeFormatter.ofPattern(patron).format(Instant.ofEpochMilli(milis).atZone(ZoneId.systemDefault()))
