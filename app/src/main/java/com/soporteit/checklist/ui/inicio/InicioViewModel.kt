package com.soporteit.checklist.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.soporteit.checklist.contenido.ContenidoManuales
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.PreferenciasRepository
import com.soporteit.checklist.datos.Tema
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.dominio.GeneradorResumen
import com.soporteit.checklist.dominio.MotorRecorrido
import com.soporteit.checklist.dominio.Progreso
import com.soporteit.checklist.ui.contenedor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Tarjeta de la incidencia en curso. */
data class TarjetaEnCurso(
    val id: Long,
    val codigo: String,
    val manualTitulo: String,
    val equipo: String,
    val usuario: String,
    val ultimoPasoCompletado: String?,
    /** null si el manual ya no existe en el JSON. */
    val progreso: Progreso?,
    /** Recorrido terminado, falta cerrar en el resumen. */
    val terminado: Boolean,
)

data class InicioUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val provisional: Boolean = false,
    val manuales: List<Manual> = emptyList(),
    val enCurso: TarjetaEnCurso? = null,
    val ultimaCerrada: FilaHistorial? = null,
    val cerradasEsteMes: Int = 0,
    val tema: Tema = Tema.OSCURO,
)

/** Petición pendiente de confirmación al pulsar "Nueva incidencia". */
data class PeticionNueva(val manual: Manual, val aDescartar: TarjetaEnCurso?)

@OptIn(ExperimentalCoroutinesApi::class)
class InicioViewModel(
    private val manuales: ManualRepository,
    private val incidencias: IncidenciaRepository,
    private val preferencias: PreferenciasRepository,
) : ViewModel() {

    private val contenido = MutableStateFlow<Result<ContenidoManuales>?>(null)

    private val enCurso: Flow<TarjetaEnCurso?> = incidencias.observarEnCurso()
        .flatMapLatest { incidencia ->
            if (incidencia == null) flowOf(null) else incidencias.observarSesion(incidencia.id)
        }
        .map { sesion ->
            sesion?.let {
                val manual = manuales.manual(it.incidencia.manualId)
                TarjetaEnCurso(
                    id = it.incidencia.id,
                    codigo = GeneradorResumen.codigo(it.incidencia.id),
                    manualTitulo = it.incidencia.manualTitulo,
                    equipo = it.incidencia.equipo,
                    usuario = it.incidencia.usuario,
                    ultimoPasoCompletado = it.recorrido.registros.values
                        .filter { r -> r.resultado != null }
                        .maxByOrNull { r -> r.marcaTiempo }
                        ?.tituloPaso,
                    progreso = manual?.let { m -> MotorRecorrido.progreso(m, it.recorrido) },
                    terminado = it.recorrido.terminado,
                )
            }
        }

    val estado: StateFlow<InicioUiState> = combine(
        contenido,
        enCurso,
        incidencias.observarHistorial(),
        preferencias.tema,
    ) { contenido, enCurso, historial, tema ->
        InicioUiState(
            cargando = contenido == null,
            error = contenido?.exceptionOrNull()?.let { it.message ?: it.toString() },
            provisional = contenido?.getOrNull()?.provisional == true,
            manuales = contenido?.getOrNull()?.manuales.orEmpty(),
            enCurso = enCurso,
            ultimaCerrada = historial.firstOrNull(),
            cerradasEsteMes = historial.count { esDeEsteMes(it.incidencia.fin ?: it.incidencia.inicio) },
            tema = tema,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioUiState())

    private val _peticion = MutableStateFlow<PeticionNueva?>(null)
    val peticion: StateFlow<PeticionNueva?> = _peticion

    private val _aDescartar = MutableStateFlow<TarjetaEnCurso?>(null)
    val aDescartar: StateFlow<TarjetaEnCurso?> = _aDescartar

    private val _abrirIncidencia = Channel<Long>(Channel.BUFFERED)

    /** Id de la incidencia recién creada, para navegar a ella. */
    val abrirIncidencia: Flow<Long> = _abrirIncidencia.receiveAsFlow()

    init {
        viewModelScope.launch {
            contenido.value = try {
                Result.success(manuales.contenido())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    fun pedirNueva(manual: Manual) {
        _peticion.value = PeticionNueva(manual, estado.value.enCurso)
    }

    fun cancelarNueva() {
        _peticion.value = null
    }

    /** El técnico acepta descartar la incidencia en curso: pasa a pedir equipo y usuario. */
    fun aceptarSustitucion() {
        _peticion.value = _peticion.value?.copy(aDescartar = null)
    }

    fun crear(manual: Manual, equipo: String, usuario: String) {
        _peticion.value = null
        viewModelScope.launch {
            _abrirIncidencia.send(incidencias.crear(manual, equipo, usuario))
        }
    }

    fun pedirDescartar(tarjeta: TarjetaEnCurso) {
        _aDescartar.value = tarjeta
    }

    fun cancelarDescartar() {
        _aDescartar.value = null
    }

    fun confirmarDescartar() {
        val tarjeta = _aDescartar.value ?: return
        _aDescartar.value = null
        viewModelScope.launch { incidencias.borrar(tarjeta.id) }
    }

    fun cambiarTema(tema: Tema) {
        viewModelScope.launch { preferencias.guardarTema(tema) }
    }

    private fun esDeEsteMes(milis: Long): Boolean {
        val zona = ZoneId.systemDefault()
        val fecha = Instant.ofEpochMilli(milis).atZone(zona).toLocalDate()
        val hoy = java.time.LocalDate.now(zona)
        return fecha.year == hoy.year && fecha.month == hoy.month
    }

    companion object {
        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                InicioViewModel(c.manuales, c.incidencias, c.preferencias)
            }
        }
    }
}
