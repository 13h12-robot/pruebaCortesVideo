package com.soporteit.checklist.contenido

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Id reservado: un siguientePasoId con este valor termina el recorrido y lleva al resumen. */
const val ID_FIN = "fin"

/** Raíz de assets/manuales.json. */
@Serializable
data class ContenidoManuales(
    val version: Int = 1,
    /** true mientras el contenido sea de ejemplo y no el de los manuales oficiales. */
    val provisional: Boolean = false,
    val manuales: List<Manual>,
)

@Serializable
data class Manual(
    val id: String,
    val titulo: String,
    val descripcion: String = "",
    /** Nombre del icono a mostrar: "terminal", "speed"… (ver iconoManual() en ui/componentes/Comunes.kt). */
    val icono: String? = null,
    /** Texto libre, p. ej. "~15 min". */
    val duracionEstimada: String? = null,
    val pasos: List<Paso>,
) {
    private val indicePorId: Map<String, Int> by lazy {
        pasos.withIndex().associate { it.value.id to it.index }
    }

    fun paso(id: String): Paso? = indicePorId[id]?.let { pasos[it] }

    /** Posición (0..n-1) del paso dentro de la lista, o -1 si no existe. */
    fun posicion(id: String): Int = indicePorId[id] ?: -1

    val primerPaso: Paso get() = pasos.first()
}

@Serializable
enum class TipoPaso {
    /** Se marca como Descartado / Problema encontrado / Saltar. */
    @SerialName("accion")
    ACCION,

    /** Pregunta con opciones; cada opción lleva a un paso distinto. */
    @SerialName("decision")
    DECISION,
}

@Serializable
data class Paso(
    /** Identificador estable: no cambiarlo una vez publicado (lo usa el historial). */
    val id: String,
    val tipo: TipoPaso,
    val titulo: String,
    val detalle: List<String> = emptyList(),
    val comandos: List<Comando> = emptyList(),
    val categoria: String? = null,
    /** Solo para pasos de decisión. */
    val opciones: List<Opcion> = emptyList(),
    /** Si falta, se pasa al siguiente paso de la lista (o al resumen si es el último). */
    val siguientePasoId: String? = null,
)

@Serializable
data class Comando(
    val etiqueta: String,
    val texto: String,
)

@Serializable
data class Opcion(
    val texto: String,
    val siguientePasoId: String,
)
