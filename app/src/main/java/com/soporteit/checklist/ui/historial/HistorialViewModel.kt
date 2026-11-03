package com.soporteit.checklist.ui.historial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.ui.contenedor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val busqueda: String = "",
    val filtro: FiltroHistorial = FiltroHistorial(),
    val manuales: List<OpcionManual> = emptyList(),
    val grupos: List<GrupoDia> = emptyList(),
) {
    val filtrando: Boolean get() = busqueda.isNotBlank() || filtro != FiltroHistorial()
}

class HistorialViewModel(
    incidencias: IncidenciaRepository,
    private val manuales: ManualRepository,
) : ViewModel() {

    private val busqueda = MutableStateFlow("")
    private val filtro = MutableStateFlow(FiltroHistorial())
    private val opcionesManual = MutableStateFlow<List<OpcionManual>>(emptyList())

    val estado: StateFlow<HistorialUiState> = combine(
        incidencias.observarHistorial(),
        busqueda,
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
            busqueda = texto,
            filtro = f,
            manuales = opciones,
            grupos = visibles
                .groupBy { Instant.ofEpochMilli(it.incidencia.fin ?: it.incidencia.inicio).atZone(zona).toLocalDate() }
                .map { (dia, lista) -> GrupoDia(dia, lista) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorialUiState())

    init {
        viewModelScope.launch {
            opcionesManual.value = runCatching { manuales.contenido().manuales.map { OpcionManual(it.id, it.titulo) } }
                .getOrDefault(emptyList())
        }
    }

    fun buscar(texto: String) {
        busqueda.value = texto
    }

    fun filtrarEstado(estado: EstadoIncidencia?) {
        filtro.value = filtro.value.copy(estado = estado)
    }

    fun filtrarManual(manualId: String?) {
        filtro.value = filtro.value.copy(manualId = manualId)
    }

    fun restaurar() {
        busqueda.value = ""
        filtro.value = FiltroHistorial()
    }

    /** Búsqueda sin distinguir mayúsculas ni tildes ("gomez" encuentra "Gómez"). */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    companion object {
        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                HistorialViewModel(c.incidencias, c.manuales)
            }
        }
    }
}
