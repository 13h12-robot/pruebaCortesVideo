package com.soporteit.checklist.datos.db

import androidx.room.TypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Conversores {
    private val serializador = ListSerializer(String.serializer())

    @TypeConverter
    fun listaATexto(lista: List<String>): String = Json.encodeToString(serializador, lista)

    @TypeConverter
    fun textoALista(texto: String): List<String> =
        if (texto.isBlank()) emptyList() else Json.decodeFromString(serializador, texto)
}
