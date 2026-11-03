package com.soporteit.checklist.ui.incidencia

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
import kotlinx.coroutines.flow.asStateFlow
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

    // --- Nota del paso actual: se edita en local y se guarda con un pequeño retardo ---
    private val _nota = MutableStateFlow("")
    val nota: StateFlow<String> = _nota.asStateFlow()
    private var pasoDeLaNota: String? = null
    private val notaPendiente = MutableStateFlow<NotaPendiente?>(null)

    init {
        viewModelScope.launch {
            notaPendiente.filterNotNull().debounce(RETARDO_NOTA_MS).collect { guardarNota(it) }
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

    /** Al cambiar de paso, carga en el editor la nota guardada de ese paso. */
    private fun sincronizarNota(pasoId: String?, recorrido: EstadoRecorrido) {
        if (pasoId == pasoDeLaNota) return
        pasoDeLaNota = pasoId
        _nota.value = pasoId?.let { recorrido.registros[it]?.nota }.orEmpty()
    }

    fun onNotaCambiada(texto: String) {
        _nota.value = texto
        pasoDeLaNota?.let { notaPendiente.value = NotaPendiente(it, texto) }
    }

    fun marcar(resultado: ResultadoPaso, irAlResumen: Boolean = false) = ejecutar { estado, ahora ->
        MotorRecorrido.marcarAccion(requireManual(), estado, resultado, ahora, terminar = irAlResumen)
    }

    fun elegirOpcion(indice: Int) = ejecutar { estado, ahora ->
        MotorRecorrido.elegirOpcion(requireManual(), estado, indice, ahora)
    }

    fun volverAtras() = ejecutar { estado, _ -> MotorRecorrido.volverAtras(estado) }

    /** Guarda la nota pendiente antes de cualquier movimiento para no perderla. */
    private fun ejecutar(cambio: (EstadoRecorrido, Long) -> EstadoRecorrido) {
        if (manual == null) return
        viewModelScope.launch {
            vaciarNotaPendiente()
            incidencias.aplicar(id, cambio)
        }
    }

    private suspend fun vaciarNotaPendiente() {
        val pendiente = notaPendiente.value ?: return
        notaPendiente.value = null
        guardarNota(pendiente)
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
