package com.soporteit.checklist.contenido

import kotlinx.serialization.json.Json

/** Convierte el texto de manuales.json en el modelo. Sin dependencias de Android. */
object ManualParser {

    private val json = Json {
        // Permite añadir campos nuevos al JSON sin romper versiones antiguas de la app.
        ignoreUnknownKeys = true
        isLenient = false
    }

    /** Lanza [kotlinx.serialization.SerializationException] si el JSON está mal formado. */
    fun parsear(texto: String): ContenidoManuales =
        json.decodeFromString(ContenidoManuales.serializer(), texto)
}
