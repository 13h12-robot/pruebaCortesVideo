package com.soporteit.checklist.ui.incidencia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.contenido.Paso
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.Sesion
import com.soporteit.checklist.dominio.EstadoRecorrido
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.dominio.MotorRecorrido
import com.soporteit.checklist.dominio.Progreso
import com.soporteit.checklist.dominio.RegistroPaso
import com.soporteit.checklist.dominio.ResultadoPaso
import com.soporteit.checklist.ui.contenedor
import com.soporteit.checklist.ui.navegacion.RutaIncidencia
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ErrorIncidencia { NO_ENCONTRADA, MANUAL_NO_DISPONIBLE, PASO_NO_DISPONIBLE }

data class IncidenciaUiState(
    val cargando: Boolean = true,
    val error: ErrorIncidencia? = null,
    val codigo: String = "",
    val manualTitulo: String = "",
    val paso: Paso? = null,
    /** Número del paso dentro del manual (1..n). */
    val numeroPaso: Int = 0,
    val progreso: Progreso = Progreso(0, 0),
    val pasosEvaluados: Int = 0,
    val puedeVolver: Boolean = false,
    val terminado: Boolean = false,
    /** Lo marcado antes en este paso (si se ha vuelto atrás). */
    val registroActual: RegistroPaso? = null,
)

private data class NotaPendiente(val pasoId: String, val texto: String)

@OptIn(FlowPreview::class)
class IncidenciaViewModel(
    private val id: Long,
    private val manuales: ManualRepository,
    private val incidencias: IncidenciaRepository,
    private val ambitoApp: CoroutineScope,
) : ViewModel() {

    private var manual: Manual? = null

    val estado: StateFlow<IncidenciaUiState> = incidencias.observarSesion(id)
        .map { sesion -> construirEstado(sesion) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IncidenciaUiState())

    // --- Nota del paso actual: estado de Compose (para el TextField) guardado con un pequeño retardo ---

    /** Texto del editor de notas. Se lee desde la UI y solo se cambia con [onNotaCambiada]. */
    var nota by mutableStateOf("")
        private set

    /** true mientras hay texto escrito que aún no está en la base de datos. */
    var notaSinGuardar by mutableStateOf(false)
        private set

    private var pasoDeLaNota: String? = null
    private val notaPendiente = MutableStateFlow<NotaPendiente?>(null)

    /** Evita que una doble pulsación lance dos movimientos seguidos. */
    private var enVuelo = false

    init {
        viewModelScope.launch {
            notaPendiente.filterNotNull().debounce(RETARDO_NOTA_MS).collect { pendiente ->
                guardarNota(pendiente)
                if (notaPendiente.compareAndSet(pendiente, null)) notaSinGuardar = false
            }
        }
    }

    private suspend fun construirEstado(sesion: Sesion?): IncidenciaUiState {
        if (sesion == null) return IncidenciaUiState(cargando = false, error = ErrorIncidencia.NO_ENCONTRADA)
        val m = manual ?: manuales.manual(sesion.incidencia.manualId)?.also { manual = it }
        val base = IncidenciaUiState(
            cargando = false,
            codigo = GeneradorResumen.codigo(sesion.incidencia.id),
            manualTitulo = sesion.incidencia.manualTitulo,
            puedeVolver = sesion.recorrido.puedeVolver,
            terminado = sesion.recorrido.terminado,
        )
        if (m == null) return base.copy(error = ErrorIncidencia.MANUAL_NO_DISPONIBLE)
        val recorrido = sesion.recorrido
        val pasoId = recorrido.pasoActualId
        val paso = pasoId?.let { m.paso(it) }
        sincronizarNota(pasoId, recorrido)
        return base.copy(
            error = if (pasoId != null && paso == null) ErrorIncidencia.PASO_NO_DISPONIBLE else null,
            paso = paso,
            numeroPaso = paso?.let { m.posicion(it.id) + 1 } ?: 0,
            progreso = MotorRecorrido.progreso(m, recorrido),
            pasosEvaluados = recorrido.registros.values.count { it.resultado != null },
            registroActual = pasoId?.let { recorrido.registros[it] },
        )
    }

    /**
     * Carga en el editor la nota guardada del paso actual: al cambiar de paso y también
     * cuando la base de datos cambia sin que haya nada escrito pendiente de guardar
     * (p. ej. el guardado final de otra pantalla que acaba de cerrarse).
     */
    private fun sincronizarNota(pasoId: String?, recorrido: EstadoRecorrido) {
        val guardada = pasoId?.let { recorrido.registros[it]?.nota }.orEmpty()
        if (pasoId != pasoDeLaNota) {
            pasoDeLaNota = pasoId
            nota = guardada
        } else if (notaPendiente.value == null && nota != guardada) {
            nota = guardada
        }
    }

    fun onNotaCambiada(texto: String) {
        nota = texto
        val pasoId = pasoDeLaNota ?: return
        notaPendiente.value = NotaPendiente(pasoId, texto)
        notaSinGuardar = true
    }

    fun marcar(resultado: ResultadoPaso, irAlResumen: Boolean = false) {
        val pasoId = estado.value.paso?.id ?: return
        ejecutar { e, ahora -> MotorRecorrido.marcarAccion(requireManual(), e, pasoId, resultado, ahora, irAlResumen) }
    }

    fun elegirOpcion(indice: Int) {
        val pasoId = estado.value.paso?.id ?: return
        ejecutar { e, ahora -> MotorRecorrido.elegirOpcion(requireManual(), e, pasoId, indice, ahora) }
    }

    fun volverAtras() {
        val desde = estado.value.paso?.id ?: return
        ejecutar { e, _ -> MotorRecorrido.volverAtras(e, desde) }
    }

    /** Guarda la nota pendiente antes de cualquier movimiento para no perderla. */
    private fun ejecutar(cambio: (EstadoRecorrido, Long) -> EstadoRecorrido) {
        if (manual == null || enVuelo) return
        enVuelo = true
        viewModelScope.launch {
            try {
                vaciarNotaPendiente()
                incidencias.aplicar(id, cambio)
            } finally {
                enVuelo = false
            }
        }
    }

    private suspend fun vaciarNotaPendiente() {
        val pendiente = notaPendiente.value ?: return
        notaPendiente.value = null
        guardarNota(pendiente)
        notaSinGuardar = false
    }

    private suspend fun guardarNota(pendiente: NotaPendiente) {
        val m = manual ?: return
        incidencias.aplicar(id) { estado, ahora ->
            MotorRecorrido.guardarNota(m, estado, pendiente.pasoId, pendiente.texto, ahora)
        }
    }

    private fun requireManual(): Manual = checkNotNull(manual)

    override fun onCleared() {
        // El ViewModel muere (salir de la pantalla, cerrar la app): guarda lo último escrito.
        val pendiente = notaPendiente.value ?: return
        notaPendiente.value = null
        ambitoApp.launch { guardarNota(pendiente) }
    }

    companion object {
        private const val RETARDO_NOTA_MS = 600L

        val Fabrica = viewModelFactory {
            initializer {
                val ruta = createSavedStateHandle().toRoute<RutaIncidencia>()
                val c = contenedor
                IncidenciaViewModel(ruta.id, c.manuales, c.incidencias, c.ambitoApp)
            }
        }
    }
}
