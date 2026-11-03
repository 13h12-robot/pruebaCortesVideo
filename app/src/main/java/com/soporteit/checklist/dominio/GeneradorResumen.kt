package com.soporteit.checklist.dominio

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Datos de una incidencia necesarios para el resumen. */
data class DatosResumen(
    val codigo: String,
    val manualTitulo: String,
    val equipo: String,
    val usuario: String,
    val inicio: Long,
    val fin: Long?,
    val estado: EstadoIncidencia,
    val solucion: String,
    /** Registros en el orden en que se recorrieron. */
    val registros: List<RegistroPaso>,
)

/** Formatos de duración (de strings.xml): "%d s", "%d min", "%1$d h %2$02d min". */
data class FormatoDuracion(val segundos: String, val minutos: String, val horas: String)

/**
 * Textos del resumen. Se rellenan desde strings.xml (ver ui/resumen) para que
 * todos los textos de la app vivan allí; los tests usan su propia instancia.
 */
data class EtiquetasResumen(
    val titulo: String,
    val manual: String,
    val equipo: String,
    val usuario: String,
    val fecha: String,
    val duracion: String,
    val estado: String,
    val pasos: String,
    val nota: String,
    val solucion: String,
    val sinDato: String,
    val sinPasos: String,
    /** Patrón de DateTimeFormatter, p. ej. "dd/MM/yyyy HH:mm". */
    val formatoFecha: String,
    val formatoDuracion: FormatoDuracion,
    val resultado: (ResultadoPaso) -> String,
    val estadoIncidencia: (EstadoIncidencia) -> String,
)

object GeneradorResumen {

    /** Texto plano, sin markdown ni emojis, apto para correo, chat o tickets. */
    fun texto(
        datos: DatosResumen,
        etiquetas: EtiquetasResumen,
        ahora: Long,
        zona: ZoneId = ZoneId.systemDefault(),
    ): String = buildString {
        appendLine("${etiquetas.titulo} ${datos.codigo}")
        appendLine("${etiquetas.manual}: ${datos.manualTitulo}")
        appendLine("${etiquetas.equipo}: ${datos.equipo.ifBlank { etiquetas.sinDato }}")
        appendLine("${etiquetas.usuario}: ${datos.usuario.ifBlank { etiquetas.sinDato }}")
        val fecha = DateTimeFormatter.ofPattern(etiquetas.formatoFecha).format(Instant.ofEpochMilli(datos.inicio).atZone(zona))
        appendLine("${etiquetas.fecha}: $fecha")
        appendLine("${etiquetas.duracion}: ${formatearDuracion((datos.fin ?: ahora) - datos.inicio, etiquetas.formatoDuracion)}")
        appendLine("${etiquetas.estado}: ${etiquetas.estadoIncidencia(datos.estado)}")
        appendLine()
        appendLine(etiquetas.pasos.uppercase())
        val conContenido = datos.registros.filter { it.resultado != null || it.nota.isNotBlank() }
        if (conContenido.isEmpty()) appendLine(etiquetas.sinPasos)
        conContenido.forEachIndexed { i, registro ->
            val resultado = registro.resultado?.let { "[${etiquetas.resultado(it)}] " } ?: ""
            val opcion = registro.opcionElegida?.let { " -> $it" } ?: ""
            appendLine("${i + 1}. $resultado${registro.tituloPaso}$opcion")
            if (registro.nota.isNotBlank()) {
                appendLine("   ${etiquetas.nota}: ${registro.nota.trim().replace("\n", "\n   ")}")
            }
        }
        appendLine()
        appendLine(etiquetas.solucion.uppercase())
        append(datos.solucion.trim().ifBlank { etiquetas.sinDato })
    }

    /** "45 s", "18 min", "1 h 05 min" según [formato]. */
    fun formatearDuracion(milisegundos: Long, formato: FormatoDuracion): String {
        val segundos = (milisegundos / 1000).coerceAtLeast(0)
        val minutos = segundos / 60
        return when {
            segundos < 60 -> formato.segundos.format(segundos)
            minutos < 60 -> formato.minutos.format(minutos)
            else -> formato.horas.format(minutos / 60, minutos % 60)
        }
    }

    /** Código visible de una incidencia a partir de su id de base de datos. */
    fun codigo(id: Long): String = "INC-%04d".format(id)
}
