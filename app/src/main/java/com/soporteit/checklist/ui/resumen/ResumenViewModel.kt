package com.soporteit.checklist.ui.resumen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.Sesion
import com.soporteit.checklist.dominio.DatosResumen
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.dominio.MotorRecorrido
import com.soporteit.checklist.dominio.RegistroPaso
import com.soporteit.checklist.dominio.ResultadoPaso
import com.soporteit.checklist.ui.contenedor
import com.soporteit.checklist.ui.navegacion.RutaResumen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ResumenUiState(
    val cargando: Boolean = true,
    val noEncontrada: Boolean = false,
    val codigo: String = "",
    val manualTitulo: String = "",
    val inicio: Long = 0,
    val fin: Long? = null,
    val estado: EstadoIncidencia = EstadoIncidencia.EN_CURSO,
    val equipo: String = "",
    val usuario: String = "",
    val solucion: String = "",
    val registros: List<RegistroPaso> = emptyList(),
    val totalPasos: Int = 0,
) {
    val abierta: Boolean get() = estado == EstadoIncidencia.EN_CURSO
    val evaluados: Int get() = registros.count { it.resultado != null }
    val problemas: List<RegistroPaso> get() = registros.filter { it.resultado == ResultadoPaso.PROBLEMA }
    fun cuenta(resultado: ResultadoPaso): Int = registros.count { it.resultado == resultado }
}

sealed interface EventoResumen {
    data class Cerrada(val codigo: String) : EventoResumen
    data object Borrada : EventoResumen
}

/** Campos editables del resumen mientras la incidencia está abierta. */
data class Borrador(
    val equipo: String = "",
    val usuario: String = "",
    val solucion: String = "",
    val estadoCierre: EstadoIncidencia = EstadoIncidencia.RESUELTA,
)

@OptIn(FlowPreview::class)
class ResumenViewModel(
    private val id: Long,
    private val manuales: ManualRepository,
    private val incidencias: IncidenciaRepository,
    private val ambitoApp: CoroutineScope,
) : ViewModel() {

    private val _borrador = MutableStateFlow<Borrador?>(null)

    /** null hasta que se cargan los datos guardados. */
    val borrador: StateFlow<Borrador?> = _borrador.asStateFlow()

    val estado: StateFlow<ResumenUiState> = incidencias.observarSesion(id)
        .map { construirEstado(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResumenUiState())

    private val _eventos = Channel<EventoResumen>(Channel.BUFFERED)
    val eventos: Flow<EventoResumen> = _eventos.receiveAsFlow()

    private var guardadoPendiente = false

    init {
        // Autoguardado de los campos editables (solo mientras está abierta).
        viewModelScope.launch {
            _borrador.drop(1).debounce(RETARDO_MS).collect { b ->
                if (b != null) guardarBorrador(b)
            }
        }
    }

    private suspend fun construirEstado(sesion: Sesion?): ResumenUiState {
        if (sesion == null) return ResumenUiState(cargando = false, noEncontrada = true)
        val inc = sesion.incidencia
        if (_borrador.value == null) {
            _borrador.value = Borrador(inc.equipo, inc.usuario, inc.solucion)
        }
        val manual = manuales.manual(inc.manualId)
        return ResumenUiState(
            cargando = false,
            codigo = GeneradorResumen.codigo(inc.id),
            manualTitulo = inc.manualTitulo,
            inicio = inc.inicio,
            fin = inc.fin,
            estado = inc.estado,
            equipo = inc.equipo,
            usuario = inc.usuario,
            solucion = inc.solucion,
            registros = sesion.registrosOrdenados,
            totalPasos = manual?.pasos?.size ?: sesion.recorrido.registros.size,
        )
    }

    fun editar(cambio: (Borrador) -> Borrador) {
        val actual = _borrador.value ?: return
        _borrador.value = cambio(actual)
        guardadoPendiente = true
    }

    private suspend fun guardarBorrador(b: Borrador) {
        if (!guardadoPendiente) return
        guardadoPendiente = false
        incidencias.actualizarDatos(id, b.equipo, b.usuario, b.solucion)
    }

    fun cerrar() {
        val b = _borrador.value ?: return
        val codigo = estado.value.codigo
        viewModelScope.launch {
            guardadoPendiente = false
            incidencias.cerrar(id, b.estadoCierre, b.equipo, b.usuario, b.solucion)
            _eventos.send(EventoResumen.Cerrada(codigo))
        }
    }

    fun borrar() {
        viewModelScope.launch {
            incidencias.borrar(id)
            _eventos.send(EventoResumen.Borrada)
        }
    }

    /** Si el recorrido había terminado, vuelve al último paso antes de reabrir el modo incidencia. */
    fun volverAPasos(hecho: () -> Unit) {
        viewModelScope.launch {
            _borrador.value?.let { guardarBorrador(it) }
            incidencias.aplicar(id) { recorrido, _ ->
                if (recorrido.terminado) MotorRecorrido.volverAtras(recorrido) else recorrido
            }
            hecho()
        }
    }

    /** Datos para el texto compartido: usa lo que hay en pantalla, aunque no esté guardado aún. */
    fun datosResumen(): DatosResumen {
        val e = estado.value
        val b = _borrador.value
        val abierta = e.abierta && b != null
        return DatosResumen(
            codigo = e.codigo,
            manualTitulo = e.manualTitulo,
            equipo = if (abierta) b!!.equipo else e.equipo,
            usuario = if (abierta) b!!.usuario else e.usuario,
            inicio = e.inicio,
            fin = e.fin,
            estado = e.estado,
            solucion = if (abierta) b!!.solucion else e.solucion,
            registros = e.registros,
        )
    }

    override fun onCleared() {
        val b = _borrador.value
        if (guardadoPendiente && b != null) {
            guardadoPendiente = false
            ambitoApp.launch { incidencias.actualizarDatos(id, b.equipo, b.usuario, b.solucion) }
        }
    }

    companion object {
        private const val RETARDO_MS = 600L

        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                ResumenViewModel(createSavedStateHandle().toRoute<RutaResumen>().id, c.manuales, c.incidencias, c.ambitoApp)
            }
        }
    }
}
