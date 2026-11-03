package com.soporteit.checklist.datos

import android.content.Context
import com.soporteit.checklist.contenido.ContenidoManuales
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.contenido.ManualParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Lee assets/manuales.json una sola vez y lo mantiene en memoria. */
class ManualRepository(private val context: Context) {

    private val mutex = Mutex()
    private var cache: ContenidoManuales? = null

    suspend fun contenido(): ContenidoManuales = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            context.assets.open(FICHERO).bufferedReader().use { ManualParser.parsear(it.readText()) }
        }.also { cache = it }
    }

    /** null si el manual no existe o el JSON no se puede leer (las pantallas muestran un aviso). */
    suspend fun manual(id: String): Manual? = try {
        contenido().manuales.find { it.id == id }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val FICHERO = "manuales.json"
    }
}
