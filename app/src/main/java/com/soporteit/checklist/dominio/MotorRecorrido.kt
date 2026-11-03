package com.soporteit.checklist.dominio

import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.contenido.Navegacion
import com.soporteit.checklist.contenido.TipoPaso

/**
 * Lógica pura de navegación de una incidencia. Cada operación recibe el estado
 * actual y devuelve uno nuevo; no tiene efectos secundarios, así que el
 * ViewModel solo tiene que persistir el resultado.
 */
object MotorRecorrido {

    fun iniciar(manual: Manual): EstadoRecorrido =
        EstadoRecorrido(pasoActualId = manual.primerPaso.id)

    /**
     * Marca el paso de acción actual y avanza al siguiente.
     * @param terminar si es true, en vez de avanzar termina el recorrido (ir al resumen).
     */
    fun marcarAccion(
        manual: Manual,
        estado: EstadoRecorrido,
        resultado: ResultadoPaso,
        ahora: Long,
        terminar: Boolean = false,
    ): EstadoRecorrido {
        require(resultado != ResultadoPaso.DECISION) { "Usa elegirOpcion para las decisiones" }
        val paso = pasoActual(manual, estado) ?: return estado
        require(paso.tipo == TipoPaso.ACCION) { "El paso '${paso.id}' no es una acción" }
        val registros = estado.registros.actualizar(paso.id, paso.titulo, ahora) {
            it.copy(resultado = resultado, opcionElegida = null, marcaTiempo = ahora)
        }
        val destino = if (terminar) null else Navegacion.siguienteDeAccion(manual, paso)
        return avanzar(estado.copy(registros = registros), destino)
    }

    /** Responde la decisión actual con la opción [indice] y sigue su rama. */
    fun elegirOpcion(manual: Manual, estado: EstadoRecorrido, indice: Int, ahora: Long): EstadoRecorrido {
        val paso = pasoActual(manual, estado) ?: return estado
        require(paso.tipo == TipoPaso.DECISION) { "El paso '${paso.id}' no es una decisión" }
        val opcion = paso.opciones.getOrNull(indice) ?: return estado
        val registros = estado.registros.actualizar(paso.id, paso.titulo, ahora) {
            it.copy(resultado = ResultadoPaso.DECISION, opcionElegida = opcion.texto, marcaTiempo = ahora)
        }
        return avanzar(estado.copy(registros = registros), Navegacion.siguienteDeOpcion(opcion))
    }

    /** Deshace el último movimiento. Los resultados ya marcados se conservan. */
    fun volverAtras(estado: EstadoRecorrido): EstadoRecorrido {
        if (estado.pila.isEmpty()) return estado
        return estado.copy(pasoActualId = estado.pila.last(), pila = estado.pila.dropLast(1))
    }

    /** Salta a cualquier paso (desde el índice). Queda en la pila para poder volver. */
    fun irA(manual: Manual, estado: EstadoRecorrido, pasoId: String): EstadoRecorrido {
        if (manual.paso(pasoId) == null || pasoId == estado.pasoActualId) return estado
        return avanzar(estado, pasoId)
    }

    /** Termina el recorrido sin marcar el paso actual (ir al resumen). */
    fun terminar(estado: EstadoRecorrido): EstadoRecorrido =
        if (estado.terminado) estado else avanzar(estado, null)

    /** Guarda (o borra, si está en blanco) la nota de un paso. */
    fun guardarNota(manual: Manual, estado: EstadoRecorrido, pasoId: String, nota: String, ahora: Long): EstadoRecorrido {
        val paso = manual.paso(pasoId) ?: return estado
        val existente = estado.registros[pasoId]
        if (existente == null && nota.isBlank()) return estado
        if (existente?.nota == nota) return estado
        val registros = estado.registros.actualizar(paso.id, paso.titulo, ahora) { it.copy(nota = nota) }
        return estado.copy(registros = registros)
    }

    fun progreso(manual: Manual, estado: EstadoRecorrido): Progreso {
        val total = manual.pasos.size
        val actual = estado.pasoActualId ?: return Progreso(total, total)
        val posicion = manual.posicion(actual)
        return Progreso(if (posicion < 0) 0 else posicion + 1, total)
    }

    fun estadoPaso(estado: EstadoRecorrido, pasoId: String): EstadoPaso {
        if (pasoId == estado.pasoActualId) return EstadoPaso.ACTUAL
        return when (estado.registros[pasoId]?.resultado) {
            ResultadoPaso.DESCARTADO -> EstadoPaso.DESCARTADO
            ResultadoPaso.PROBLEMA -> EstadoPaso.PROBLEMA
            ResultadoPaso.SALTADO -> EstadoPaso.SALTADO
            ResultadoPaso.DECISION -> EstadoPaso.DECIDIDO
            null -> EstadoPaso.PENDIENTE
        }
    }

    fun recuento(manual: Manual, estado: EstadoRecorrido): Recuento {
        val resultados = manual.pasos.map { estado.registros[it.id]?.resultado }
        return Recuento(
            descartados = resultados.count { it == ResultadoPaso.DESCARTADO },
            problemas = resultados.count { it == ResultadoPaso.PROBLEMA },
            saltados = resultados.count { it == ResultadoPaso.SALTADO },
            decididos = resultados.count { it == ResultadoPaso.DECISION },
            pendientes = resultados.count { it == null },
        )
    }

    private fun pasoActual(manual: Manual, estado: EstadoRecorrido) =
        estado.pasoActualId?.let { manual.paso(it) }

    private fun avanzar(estado: EstadoRecorrido, destino: String?): EstadoRecorrido {
        val pila = estado.pasoActualId?.let { estado.pila + it } ?: estado.pila
        return estado.copy(pasoActualId = destino, pila = pila)
    }

    private inline fun Map<String, RegistroPaso>.actualizar(
        pasoId: String,
        titulo: String,
        ahora: Long,
        cambio: (RegistroPaso) -> RegistroPaso,
    ): Map<String, RegistroPaso> {
        val base = this[pasoId] ?: RegistroPaso(
            pasoId = pasoId,
            tituloPaso = titulo,
            orden = (values.maxOfOrNull { it.orden } ?: -1) + 1,
            marcaTiempo = ahora,
        )
        return this + (pasoId to cambio(base.copy(tituloPaso = titulo)))
    }
}
