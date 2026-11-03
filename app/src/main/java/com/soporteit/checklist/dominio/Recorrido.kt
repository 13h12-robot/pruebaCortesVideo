package com.soporteit.checklist.dominio

/** Resultado registrado en un paso. */
enum class ResultadoPaso {
    DESCARTADO,
    PROBLEMA,
    SALTADO,

    /** Paso de decisión respondido: la opción elegida va en [RegistroPaso.opcionElegida]. */
    DECISION,
}

/** Estado global de una incidencia. */
enum class EstadoIncidencia { EN_CURSO, RESUELTA, ESCALADA }

/** Estado de un paso tal y como se pinta en el índice. */
enum class EstadoPaso { PENDIENTE, ACTUAL, DESCARTADO, PROBLEMA, SALTADO, DECIDIDO }

/**
 * Lo que se ha hecho en un paso. Guarda una copia del título para que el
 * historial siga siendo legible aunque luego se edite o borre el paso del JSON.
 */
data class RegistroPaso(
    val pasoId: String,
    val tituloPaso: String,
    val resultado: ResultadoPaso? = null,
    val opcionElegida: String? = null,
    val nota: String = "",
    /** Orden en que se tocó el paso por primera vez (para el resumen). */
    val orden: Int,
    val marcaTiempo: Long,
)

/**
 * Posición del técnico dentro del árbol de un manual.
 *
 * @property pasoActualId paso en pantalla; null cuando el recorrido ha terminado.
 * @property pila pasos visitados antes del actual, para "volver atrás".
 * @property registros resultados y notas por id de paso.
 */
data class EstadoRecorrido(
    val pasoActualId: String?,
    val pila: List<String> = emptyList(),
    val registros: Map<String, RegistroPaso> = emptyMap(),
) {
    val terminado: Boolean get() = pasoActualId == null
    val puedeVolver: Boolean get() = pila.isNotEmpty()
}

/** Progreso para la barra: "Paso [posicion] de [total]". */
data class Progreso(val posicion: Int, val total: Int) {
    val fraccion: Float get() = if (total == 0) 0f else posicion.toFloat() / total
    val porcentaje: Int get() = (fraccion * 100).toInt()
}

/** Recuento de estados para el índice y el resumen. */
data class Recuento(
    val descartados: Int,
    val problemas: Int,
    val saltados: Int,
    val decididos: Int,
    val pendientes: Int,
)
