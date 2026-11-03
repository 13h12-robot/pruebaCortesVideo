package com.soporteit.checklist.datos

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Tema { SISTEMA, OSCURO, CLARO }

private val Context.dataStore by preferencesDataStore(name = "preferencias")

class PreferenciasRepository(private val context: Context) {

    private val claveTema = stringPreferencesKey("tema")

    /** Oscuro por defecto: se usa en salas de servidores y pasillos con poca luz. */
    val tema: Flow<Tema> = context.dataStore.data.map { prefs ->
        prefs[claveTema]?.let { valor -> Tema.entries.firstOrNull { it.name == valor } } ?: Tema.OSCURO
    }

    suspend fun guardarTema(tema: Tema) {
        context.dataStore.edit { it[claveTema] = tema.name }
    }
}
