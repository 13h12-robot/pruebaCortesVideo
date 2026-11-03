package com.soporteit.checklist.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class GeneradorResumenTest {

    private val zona = ZoneId.of("Europe/Madrid")
    private val inicio = LocalDateTime.of(2026, 11, 3, 9, 15).atZone(zona).toInstant().toEpochMilli()

    private val formato = FormatoDuracion("%d s", "%d min", "%1${'$'}d h %2${'$'}02d min")

    private val etiquetas = EtiquetasResumen(
        titulo = "INCIDENCIA", manual = "Manual", equipo = "Equipo", usuario = "Usuario",
        fecha = "Fecha", duracion = "Duración", estado = "Estado", pasos = "Pasos realizados",
        nota = "Nota", solucion = "Solución aplicada", sinDato = "—", sinPasos = "(ninguno)",
        formatoFecha = "dd/MM/yyyy HH:mm", formatoDuracion = formato,
        resultado = { it.name.lowercase() }, estadoIncidencia = { it.name },
    )

    private fun registro(id: String, orden: Int, resultado: ResultadoPaso?, nota: String = "", opcion: String? = null) =
        RegistroPaso(id, "Título $id", resultado, opcion, nota, orden, 0)

    private val datos = DatosResumen(
        codigo = "INC-0007",
        manualTitulo = "Detectar errores",
        equipo = "PC-FINANZAS-04",
        usuario = "",
        inicio = inicio,
        fin = inicio + 18 * 60_000 + 30_000,
        estado = EstadoIncidencia.RESUELTA,
        solucion = "  Reinstalado el driver Wi-Fi.  ",
        registros = listOf(
            registro("a", 0, ResultadoPaso.DESCARTADO),
            registro("b", 1, ResultadoPaso.DECISION, opcion = "No, solo a este usuario"),
            registro("c", 2, null),
            registro("d", 3, ResultadoPaso.PROBLEMA, nota = "DNS secundario\nsin respuesta"),
        ),
    )

    @Test
    fun `genera el texto plano completo`() {
        val texto = GeneradorResumen.texto(datos, etiquetas, ahora = 0, zona = zona)
        val esperado = """
            INCIDENCIA INC-0007
            Manual: Detectar errores
            Equipo: PC-FINANZAS-04
            Usuario: —
            Fecha: 03/11/2026 09:15
            Duración: 18 min
            Estado: RESUELTA

            PASOS REALIZADOS
            1. [descartado] Título a
            2. [decision] Título b -> No, solo a este usuario
            3. [problema] Título d
               Nota: DNS secundario
               sin respuesta

            SOLUCIÓN APLICADA
            Reinstalado el driver Wi-Fi.
        """.trimIndent()
        assertEquals(esperado, texto)
    }

    @Test
    fun `una incidencia en curso usa la hora actual para la duracion`() {
        val texto = GeneradorResumen.texto(
            datos.copy(fin = null, registros = emptyList(), solucion = ""),
            etiquetas,
            ahora = inicio + 2 * 3_600_000 + 5 * 60_000,
            zona = zona,
        )
        assertTrue(texto.contains("Duración: 2 h 05 min"))
        assertTrue(texto.contains("(ninguno)"))
        assertTrue(texto.endsWith("SOLUCIÓN APLICADA\n—"))
        assertFalse(texto.contains("**"))
    }

    @Test
    fun `formatea duraciones`() {
        assertEquals("0 s", GeneradorResumen.formatearDuracion(-5, formato))
        assertEquals("45 s", GeneradorResumen.formatearDuracion(45_000, formato))
        assertEquals("1 min", GeneradorResumen.formatearDuracion(60_000, formato))
        assertEquals("1 h 00 min", GeneradorResumen.formatearDuracion(3_600_000, formato))
    }

    @Test
    fun `codigo de incidencia`() {
        assertEquals("INC-0042", GeneradorResumen.codigo(42))
        assertEquals("INC-12345", GeneradorResumen.codigo(12345))
    }
}
