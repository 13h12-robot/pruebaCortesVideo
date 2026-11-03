package com.soporteit.checklist.ui.indice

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
import com.soporteit.checklist.dominio.EstadoPaso
import com.soporteit.checklist.dominio.MotorRecorrido
import com.soporteit.checklist.dominio.Recuento
import com.soporteit.checklist.ui.contenedor
import com.soporteit.checklist.ui.navegacion.RutaIndice
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FiltroIndice { TODOS, PROBLEMAS, DESCARTADOS, SALTADOS, PENDIENTES }

data class ElementoIndice(
    val numero: Int,
    val paso: Paso,
    val estado: EstadoPaso,
    val nota: String,
    val opcionElegida: String?,
)

data class IndiceUiState(
    val cargando: Boolean = true,
    /** La incidencia o su manual ya no existen. */
    val noDisponible: Boolean = false,
    val manualTitulo: String = "",
    val equipo: String = "",
    val elementos: List<ElementoIndice> = emptyList(),
    val recuento: Recuento = Recuento(0, 0, 0, 0, 0),
    val numeroActual: Int? = null,
    val filtro: FiltroIndice = FiltroIndice.TODOS,
) {
    val visibles: List<ElementoIndice>
        get() = elementos.filter { cumple(it.estado, filtro) }

    fun cuenta(filtro: FiltroIndice): Int = elementos.count { cumple(it.estado, filtro) }

    private fun cumple(estado: EstadoPaso, filtro: FiltroIndice) = when (filtro) {
        FiltroIndice.TODOS -> true
        FiltroIndice.PROBLEMAS -> estado == EstadoPaso.PROBLEMA
        FiltroIndice.DESCARTADOS -> estado == EstadoPaso.DESCARTADO || estado == EstadoPaso.DECIDIDO
        FiltroIndice.SALTADOS -> estado == EstadoPaso.SALTADO
        FiltroIndice.PENDIENTES -> estado == EstadoPaso.PENDIENTE || estado == EstadoPaso.ACTUAL
    }
}

class IndiceViewModel(
    private val id: Long,
    private val manuales: ManualRepository,
    private val incidencias: IncidenciaRepository,
) : ViewModel() {

    private val filtro = MutableStateFlow(FiltroIndice.TODOS)
    private var manual: Manual? = null

    private val datos = incidencias.observarSesion(id).map { sesion ->
        val manual = sesion?.let { manuales.manual(it.incidencia.manualId) }
        this.manual = manual
        if (sesion == null || manual == null) return@map IndiceUiState(cargando = false, noDisponible = true)
        val recorrido = sesion.recorrido
        IndiceUiState(
            cargando = false,
            manualTitulo = manual.titulo,
            equipo = sesion.incidencia.equipo,
            elementos = manual.pasos.mapIndexed { i, paso ->
                val registro = recorrido.registros[paso.id]
                ElementoIndice(
                    numero = i + 1,
                    paso = paso,
                    estado = MotorRecorrido.estadoPaso(recorrido, paso.id),
                    nota = registro?.nota.orEmpty(),
                    opcionElegida = registro?.opcionElegida,
                )
            },
            recuento = MotorRecorrido.recuento(manual, recorrido),
            numeroActual = recorrido.pasoActualId?.let { manual.posicion(it).takeIf { p -> p >= 0 }?.plus(1) },
        )
    }

    val estado: StateFlow<IndiceUiState> = combine(datos, filtro) { d, f -> d.copy(filtro = f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IndiceUiState())

    fun filtrar(nuevo: FiltroIndice) {
        filtro.value = nuevo
    }

    private val _saltoHecho = Channel<Unit>(Channel.CONFLATED)

    /** Emite cuando el salto está guardado, para volver a la pantalla del paso. */
    val saltoHecho: Flow<Unit> = _saltoHecho.receiveAsFlow()

    private var saltando = false

    /** Salta al paso elegido. Ignora toques repetidos mientras se guarda el primero. */
    fun irA(pasoId: String) {
        val m = manual ?: return
        if (saltando) return
        saltando = true
        viewModelScope.launch {
            incidencias.aplicar(id) { estado, _ -> MotorRecorrido.irA(m, estado, pasoId) }
            _saltoHecho.send(Unit)
        }
    }

    companion object {
        val Fabrica = viewModelFactory {
            initializer {
                val c = contenedor
                IndiceViewModel(createSavedStateHandle().toRoute<RutaIndice>().id, c.manuales, c.incidencias)
            }
        }
    }
}
