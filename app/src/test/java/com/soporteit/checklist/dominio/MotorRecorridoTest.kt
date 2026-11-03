package com.soporteit.checklist.dominio

import com.soporteit.checklist.contenido.ID_FIN
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.contenido.Opcion
import com.soporteit.checklist.contenido.Paso
import com.soporteit.checklist.contenido.TipoPaso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorRecorridoTest {

    /**
     * inicio ─► varios? ─ Sí ─► general ──────────► (fin)
     *                    └ No ─► reiniciar ─► red ─► (último: fin)
     */
    private val manual = Manual(
        id = "m",
        titulo = "Manual",
        pasos = listOf(
            Paso("inicio", TipoPaso.ACCION, "Reproducir"),
            Paso(
                "varios", TipoPaso.DECISION, "¿Varios usuarios?",
                opciones = listOf(Opcion("Sí", "general"), Opcion("No", "reiniciar")),
            ),
            Paso("general", TipoPaso.ACCION, "Incidencia general", siguientePasoId = ID_FIN),
            Paso("reiniciar", TipoPaso.ACCION, "Reiniciar"),
            Paso("red", TipoPaso.ACCION, "Red"),
        ),
    )

    private val m = MotorRecorrido

    /** Marca el paso que está en pantalla, como hace la interfaz. */
    private fun marcar(estado: EstadoRecorrido, resultado: ResultadoPaso, ahora: Long, terminar: Boolean = false): EstadoRecorrido =
        m.marcarAccion(manual, estado, estado.pasoActualId!!, resultado, ahora, terminar)

    private fun elegir(estado: EstadoRecorrido, indice: Int, ahora: Long): EstadoRecorrido =
        m.elegirOpcion(manual, estado, estado.pasoActualId!!, indice, ahora)

    @Test
    fun `empieza en el primer paso sin historial`() {
        val estado = m.iniciar(manual)
        assertEquals("inicio", estado.pasoActualId)
        assertFalse(estado.puedeVolver)
        assertTrue(estado.registros.isEmpty())
    }

    @Test
    fun `una accion sin siguientePasoId pasa al siguiente de la lista`() {
        val estado = marcar(m.iniciar(manual), ResultadoPaso.DESCARTADO, 10)
        assertEquals("varios", estado.pasoActualId)
        assertEquals(listOf("inicio"), estado.pila)
        assertEquals(ResultadoPaso.DESCARTADO, estado.registros["inicio"]!!.resultado)
        assertEquals("Reproducir", estado.registros["inicio"]!!.tituloPaso)
    }

    @Test
    fun `las decisiones siguen la rama elegida`() {
        val enDecision = marcar(m.iniciar(manual), ResultadoPaso.DESCARTADO, 1)
        val rama1 = elegir(enDecision, 0, 2)
        assertEquals("general", rama1.pasoActualId)
        assertEquals("Sí", rama1.registros["varios"]!!.opcionElegida)
        assertEquals(ResultadoPaso.DECISION, rama1.registros["varios"]!!.resultado)

        val rama2 = elegir(enDecision, 1, 2)
        assertEquals("reiniciar", rama2.pasoActualId)
    }

    @Test
    fun `siguientePasoId fin termina el recorrido`() {
        var estado = m.irA(manual, m.iniciar(manual), "general")
        estado = marcar(estado, ResultadoPaso.PROBLEMA, 3)
        assertTrue(estado.terminado)
        assertNull(estado.pasoActualId)
        assertEquals(listOf("inicio", "general"), estado.pila)
    }

    @Test
    fun `el ultimo paso de la lista termina el recorrido`() {
        val estado = marcar(m.irA(manual, m.iniciar(manual), "red"), ResultadoPaso.SALTADO, 1)
        assertTrue(estado.terminado)
    }

    @Test
    fun `problema con terminar va directo al resumen`() {
        val estado = marcar(m.iniciar(manual), ResultadoPaso.PROBLEMA, 1, terminar = true)
        assertTrue(estado.terminado)
        assertEquals(ResultadoPaso.PROBLEMA, estado.registros["inicio"]!!.resultado)
    }

    @Test
    fun `volver atras deshace la navegacion y conserva resultados`() {
        var estado = m.iniciar(manual)
        estado = marcar(estado, ResultadoPaso.DESCARTADO, 1)
        estado = elegir(estado, 1, 2)
        estado = marcar(estado, ResultadoPaso.DESCARTADO, 3)
        assertEquals("red", estado.pasoActualId)

        estado = m.volverAtras(estado)
        assertEquals("reiniciar", estado.pasoActualId)
        estado = m.volverAtras(estado)
        assertEquals("varios", estado.pasoActualId)
        assertEquals("No", estado.registros["varios"]!!.opcionElegida)
        estado = m.volverAtras(estado)
        assertEquals("inicio", estado.pasoActualId)
        assertFalse(estado.puedeVolver)
        assertSame(estado, m.volverAtras(estado))
    }

    @Test
    fun `volver atras desde el resumen regresa al ultimo paso`() {
        val terminado = m.terminar(m.iniciar(manual))
        assertTrue(terminado.terminado)
        assertEquals("inicio", m.volverAtras(terminado).pasoActualId)
    }

    @Test
    fun `cambiar la respuesta de una decision sobrescribe la anterior`() {
        var estado = m.irA(manual, m.iniciar(manual), "varios")
        estado = elegir(estado, 0, 1)
        estado = m.volverAtras(estado)
        estado = elegir(estado, 1, 2)
        assertEquals("No", estado.registros["varios"]!!.opcionElegida)
        assertEquals("reiniciar", estado.pasoActualId)
    }

    @Test
    fun `ir a un paso desde el indice se puede deshacer`() {
        val estado = m.irA(manual, m.iniciar(manual), "red")
        assertEquals("red", estado.pasoActualId)
        assertEquals("inicio", m.volverAtras(estado).pasoActualId)
        assertSame(estado, m.irA(manual, estado, "no-existe"))
        assertSame(estado, m.irA(manual, estado, "red"))
    }

    @Test
    fun `las notas se guardan sin cambiar de paso y conservan el orden`() {
        var estado = m.iniciar(manual)
        estado = m.guardarNota(manual, estado, "inicio", "El usuario ve error 0x80070005", 1)
        assertEquals("inicio", estado.pasoActualId)
        assertNull(estado.registros["inicio"]!!.resultado)
        estado = marcar(estado, ResultadoPaso.PROBLEMA, 2)
        val registro = estado.registros["inicio"]!!
        assertEquals("El usuario ve error 0x80070005", registro.nota)
        assertEquals(ResultadoPaso.PROBLEMA, registro.resultado)
        assertEquals(0, registro.orden)

        estado = elegir(estado, 0, 3)
        assertEquals(1, estado.registros["varios"]!!.orden)
    }

    @Test
    fun `una nota vacia en un paso sin registro no crea registro`() {
        val estado = m.iniciar(manual)
        assertSame(estado, m.guardarNota(manual, estado, "inicio", "  ", 1))
    }

    @Test
    fun `progreso y recuento`() {
        var estado = m.iniciar(manual)
        assertEquals(Progreso(1, 5), m.progreso(manual, estado))
        estado = marcar(estado, ResultadoPaso.DESCARTADO, 1)
        estado = elegir(estado, 1, 2)
        estado = marcar(estado, ResultadoPaso.SALTADO, 3)
        assertEquals(Progreso(5, 5), m.progreso(manual, estado))
        assertEquals(100, m.progreso(manual, m.terminar(estado)).porcentaje)

        assertEquals(EstadoPaso.ACTUAL, m.estadoPaso(estado, "red"))
        assertEquals(EstadoPaso.DECIDIDO, m.estadoPaso(estado, "varios"))
        assertEquals(EstadoPaso.PENDIENTE, m.estadoPaso(estado, "general"))
        assertEquals(Recuento(descartados = 1, problemas = 0, saltados = 1, decididos = 1, pendientes = 2), m.recuento(manual, estado))
    }

    @Test
    fun `marcar como accion un paso de decision no cambia nada`() {
        val enDecision = m.irA(manual, m.iniciar(manual), "varios")
        assertSame(enDecision, m.marcarAccion(manual, enDecision, "varios", ResultadoPaso.DESCARTADO, 1))
        assertSame(enDecision, m.marcarAccion(manual, enDecision, "varios", ResultadoPaso.DECISION, 1))
    }

    @Test
    fun `una doble pulsacion solo marca el paso que se veia`() {
        val inicio = m.iniciar(manual)
        val primera = m.marcarAccion(manual, inicio, "inicio", ResultadoPaso.DESCARTADO, 1)
        // El segundo toque llega con el mismo pasoId, pero el actual ya es la decisión.
        val segunda = m.marcarAccion(manual, primera, "inicio", ResultadoPaso.DESCARTADO, 2)
        assertSame(primera, segunda)

        val tras = m.elegirOpcion(manual, primera, "varios", 1, 3)
        assertSame(tras, m.elegirOpcion(manual, tras, "varios", 1, 4))
        assertEquals("reiniciar", tras.pasoActualId)
    }

    @Test
    fun `una doble pulsacion en volver atras solo retrocede un paso`() {
        var estado = marcar(m.iniciar(manual), ResultadoPaso.DESCARTADO, 1)
        estado = elegir(estado, 1, 2)
        val atras = m.volverAtras(estado, desde = "reiniciar")
        assertEquals("varios", atras.pasoActualId)
        assertSame(atras, m.volverAtras(atras, desde = "reiniciar"))
    }
}
