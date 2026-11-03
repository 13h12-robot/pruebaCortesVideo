package com.soporteit.checklist.contenido

/** Reglas para resolver el paso siguiente según el modelo del JSON. */
object Navegacion {

    /**
     * Paso siguiente de una acción: su siguientePasoId o, si falta, el siguiente
     * de la lista. Devuelve null cuando el recorrido termina (id "fin" o último paso).
     */
    fun siguienteDeAccion(manual: Manual, paso: Paso): String? {
        paso.siguientePasoId?.let { return it.takeUnless { id -> id == ID_FIN } }
        val posicion = manual.posicion(paso.id)
        return manual.pasos.getOrNull(posicion + 1)?.id
    }

    /** Paso al que lleva una opción de decisión, o null si termina el recorrido. */
    fun siguienteDeOpcion(opcion: Opcion): String? =
        opcion.siguientePasoId.takeUnless { it == ID_FIN }

    /** Todos los destinos posibles de un paso (sin incluir el fin). */
    fun destinosPosibles(manual: Manual, paso: Paso): List<String> = when (paso.tipo) {
        TipoPaso.ACCION -> listOfNotNull(siguienteDeAccion(manual, paso))
        TipoPaso.DECISION -> paso.opciones.mapNotNull { siguienteDeOpcion(it) }
    }
}
