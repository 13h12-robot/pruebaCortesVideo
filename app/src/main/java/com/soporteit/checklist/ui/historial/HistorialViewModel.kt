package com.soporteit.checklist.ui.historial

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.ui.contenedor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Filtro por estado (null = todas) y por manual (null = todos). */
data class FiltroHistorial(val estado: EstadoIncidencia? = null, val manualId: String? = null)

data class OpcionManual(val id: String, val titulo: String)

data class GrupoDia(val dia: LocalDate, val filas: List<FilaHistorial>)

data class HistorialUiState(
    val cargando: Boolean = true,
    val total: Int = 0,
    val resueltas: Int = 0,
    val escaladas: Int = 0,
    val filtro: FiltroHistorial = FiltroHistorial(),
    val manuales: List<OpcionManual> = emptyList(),
    val grupos: List<GrupoDia> = emptyList(),
) {
}

@OptIn(FlowPreview::class)
class HistorialViewModel(
    incidencias: IncidenciaRepository,
    private val manuales: ManualRepository,
) : ViewModel() {

    /** Texto del buscador: estado de Compose para el TextField; la lista se filtra con un pequeño retardo. */
    var busqueda by mutableStateOf("")
        private set

    private val filtro = MutableStateFlow(FiltroHistorial())
    private val opcionesManual = MutableStateFlow<List<OpcionManual>>(emptyList())

    val estado: StateFlow<HistorialUiState> = combine(
        incidencias.observarHistorial(),
        snapshotFlow { busqueda }.debounce(RETARDO_BUSQUEDA_MS),
        filtro,
        opcionesManual,
    ) { filas, texto, f, opciones ->
        val zona = ZoneId.systemDefault()
        val consulta = normalizar(texto)
        val visibles = filas.filter { fila ->
            val inc = fila.incidencia
            (f.estado == null || inc.estado == f.estado) &&
                (f.manualId == null || inc.manualId == f.manualId) &&
                (consulta.isEmpty() || normalizar("${inc.equipo} ${inc.usuario} ${inc.manualTitulo} ${inc.solucion}").contains(consulta))
        }
        HistorialUiState(
            cargando = false,
            total = filas.size,
            resueltas = filas.count { it.incidencia.estado == EstadoIncidencia.RESUELTA },
            escaladas = filas.count { it.incidencia.estado == EstadoIncidencia.ESCALADA },
            filtro = f,
            manuales = opciones,
            grupos = visibles
                .groupBy { Instant.ofEpochMilli(it.incidencia.fin ?: it.incidencia.inicio).atZone(zona).toLocalDate() }
                .map { (dia, lista) -> GrupoDia(dia, lista) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorialUiState())

    init {
        viewModelScope.launch {
            opcionesManual.value = try {
                manuales.contenido().manuales.map { OpcionManual(it.id, it.titulo) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList() // sin manuales legibles: se muestra el historial sin filtro por manual
            }
        }
    }

    fun buscar(texto: String) {
        busqueda = texto
    }

    fun filtrarEstado(estado: EstadoIncidencia?) {
        filtro.value = filtro.value.copy(estado = estado)
    }

    fun filtrarManual(manualId: String?) {
        filtro.value = filtro.value.copy(manualId = manualId)
    }

    fun restaurar() {
        busqueda = ""
        filtro.value = FiltroHistorial()
    }

    /** Búsqueda sin distinguir mayúsculas ni tildes ("gomez" encuentra "Gómez"). */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(MARCAS_DIACRITICAS, "")

    companion object {
        private const val RETARDO_BUSQUEDA_MS = 150L
        private val MARCAS_DIACRITICAS = Regex("\\p{M}+")

        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                HistorialViewModel(c.incidencias, c.manuales)
            }
        }
    }
}
