package com.soporteit.checklist.contenido

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Valida el assets/manuales.json REAL que se empaqueta en la app.
 * Si alguien edita el JSON y deja un id repetido o un siguientePasoId roto,
 * `./gradlew test` falla con la lista de errores.
 */
class ManualesJsonValidacionTest {

    private fun ficheroManuales(): File =
        listOf("src/main/assets/manuales.json", "app/src/main/assets/manuales.json")
            .map(::File)
            .firstOrNull { it.exists() }
            ?: error("No se encuentra manuales.json (directorio actual: ${File(".").absolutePath})")

    private val contenido by lazy { ManualParser.parsear(ficheroManuales().readText()) }

    @Test
    fun `el json de assets se parsea`() {
        assertTrue(contenido.manuales.isNotEmpty())
    }

    @Test
    fun `el json de assets no tiene ids repetidos ni referencias rotas`() {
        val errores = ValidadorManual.validar(contenido)
        if (errores.isNotEmpty()) fail("manuales.json no es válido:\n - " + errores.joinToString("\n - "))
    }

    @Test
    fun `todos los pasos son alcanzables desde el primero`() {
        contenido.manuales.forEach { manual ->
            assertEquals(
                "Pasos inalcanzables en '${manual.id}'",
                emptyList<String>(),
                ValidadorManual.pasosInalcanzables(manual),
            )
        }
    }

    @Test
    fun `cada manual tiene al menos una decision`() {
        contenido.manuales.forEach { manual ->
            assertTrue(
                "'${manual.id}' no tiene pasos de decisión",
                manual.pasos.any { it.tipo == TipoPaso.DECISION },
            )
        }
    }
}
