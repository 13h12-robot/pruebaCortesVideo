package com.soporteit.checklist.contenido

import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualParserTest {

    private val ejemplo = """
        {
          "version": 1,
          "manuales": [{
            "id": "detectar-errores",
            "titulo": "Detectar errores",
            "descripcion": "Árbol de descarte",
            "pasos": [
              {
                "id": "alcance-varios-usuarios",
                "tipo": "decision",
                "titulo": "¿Afecta a varios usuarios?",
                "categoria": "Alcance",
                "detalle": ["Pregunta a compañeros del mismo departamento."],
                "opciones": [
                  { "texto": "Sí", "siguientePasoId": "red-conectividad" },
                  { "texto": "No", "siguientePasoId": "perfil-otro-usuario" }
                ]
              },
              {
                "id": "red-conectividad",
                "tipo": "accion",
                "titulo": "Comprobar conectividad y DNS",
                "comandos": [{ "etiqueta": "Configuración IP", "texto": "ipconfig /all" }],
                "siguientePasoId": "fin"
              },
              {
                "id": "perfil-otro-usuario",
                "tipo": "accion",
                "titulo": "Probar con otro perfil de usuario",
                "campoNuevoDesconocido": 42
              }
            ]
          }]
        }
    """.trimIndent()

    @Test
    fun `parsea manuales, pasos, opciones y comandos`() {
        val contenido = ManualParser.parsear(ejemplo)
        assertEquals(1, contenido.manuales.size)
        assertFalse(contenido.provisional)
        val manual = contenido.manuales.single()
        assertEquals("detectar-errores", manual.id)
        assertEquals(3, manual.pasos.size)

        val decision = manual.pasos[0]
        assertEquals(TipoPaso.DECISION, decision.tipo)
        assertEquals("Alcance", decision.categoria)
        assertEquals(listOf("red-conectividad", "perfil-otro-usuario"), decision.opciones.map { it.siguientePasoId })

        val accion = manual.paso("red-conectividad")!!
        assertEquals(TipoPaso.ACCION, accion.tipo)
        assertEquals(Comando("Configuración IP", "ipconfig /all"), accion.comandos.single())
        assertEquals(ID_FIN, accion.siguientePasoId)
    }

    @Test
    fun `los campos opcionales tienen valores por defecto`() {
        val paso = ManualParser.parsear(ejemplo).manuales.single().paso("perfil-otro-usuario")!!
        assertTrue(paso.detalle.isEmpty())
        assertTrue(paso.comandos.isEmpty())
        assertTrue(paso.opciones.isEmpty())
        assertNull(paso.categoria)
        assertNull(paso.siguientePasoId)
    }

    @Test
    fun `posicion y busqueda por id`() {
        val manual = ManualParser.parsear(ejemplo).manuales.single()
        assertEquals(1, manual.posicion("red-conectividad"))
        assertEquals(-1, manual.posicion("no-existe"))
        assertNull(manual.paso("no-existe"))
        assertEquals("alcance-varios-usuarios", manual.primerPaso.id)
    }

    @Test(expected = SerializationException::class)
    fun `un tipo de paso desconocido falla`() {
        ManualParser.parsear(ejemplo.replace("\"tipo\": \"accion\"", "\"tipo\": \"otro\""))
    }

    @Test(expected = SerializationException::class)
    fun `una opcion sin siguientePasoId falla`() {
        ManualParser.parsear(ejemplo.replace(", \"siguientePasoId\": \"red-conectividad\"", ""))
    }
}
