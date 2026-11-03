package com.soporteit.checklist.contenido

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorManualTest {

    private fun accion(id: String, siguiente: String? = null) =
        Paso(id = id, tipo = TipoPaso.ACCION, titulo = "Paso $id", siguientePasoId = siguiente)

    private fun decision(id: String, vararg destinos: String) = Paso(
        id = id,
        tipo = TipoPaso.DECISION,
        titulo = "¿$id?",
        opciones = destinos.map { Opcion("Ir a $it", it) },
    )

    private fun manual(vararg pasos: Paso) = Manual(id = "m", titulo = "M", pasos = pasos.toList())

    @Test
    fun `un manual correcto no tiene errores`() {
        val m = manual(decision("a", "b", "c"), accion("b", ID_FIN), accion("c"))
        assertEquals(emptyList<String>(), ValidadorManual.validar(m))
    }

    @Test
    fun `detecta ids de paso repetidos`() {
        val errores = ValidadorManual.validar(manual(accion("a"), accion("a")))
        assertTrue(errores.single().contains("repetido"))
    }

    @Test
    fun `detecta siguientePasoId inexistente en acciones y opciones`() {
        val errores = ValidadorManual.validar(manual(accion("a", "zzz"), decision("b", "a", "yyy")))
        assertEquals(2, errores.size)
        assertTrue(errores.any { it.contains("'zzz'") })
        assertTrue(errores.any { it.contains("'yyy'") })
    }

    @Test
    fun `detecta decisiones con menos de dos opciones y acciones con opciones`() {
        val malaDecision = decision("a", "b")
        val malaAccion = accion("b").copy(opciones = listOf(Opcion("x", "a")))
        val errores = ValidadorManual.validar(manual(malaDecision, malaAccion))
        assertEquals(2, errores.size)
    }

    @Test
    fun `fin es un id reservado`() {
        val errores = ValidadorManual.validar(manual(accion(ID_FIN)))
        assertTrue(errores.single().contains("reservado"))
    }

    @Test
    fun `detecta manuales con id repetido o sin pasos`() {
        val contenido = ContenidoManuales(
            manuales = listOf(manual(accion("a")), Manual(id = "m", titulo = "Otro", pasos = emptyList())),
        )
        val errores = ValidadorManual.validar(contenido)
        assertTrue(errores.any { it.contains("Manual con id repetido") })
        assertTrue(errores.any { it.contains("no tiene pasos") })
    }

    @Test
    fun `calcula pasos inalcanzables`() {
        val m = manual(accion("a", "c"), accion("b"), accion("c", ID_FIN))
        assertEquals(listOf("b"), ValidadorManual.pasosInalcanzables(m))
    }
}
