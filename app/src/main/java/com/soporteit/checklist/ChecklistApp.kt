package com.soporteit.checklist

import android.app.Application
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.PreferenciasRepository
import com.soporteit.checklist.datos.db.BaseDatos
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Inyección de dependencias manual: un único contenedor por proceso. */
class ContenedorApp(app: Application) {
    /** Ámbito que sobrevive a los ViewModels, para guardar cambios pendientes al salir. */
    val ambitoApp = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, error ->
            // Un fallo al guardar lo último pendiente no debe cerrar la app.
            Log.e("ChecklistApp", "Error en una tarea en segundo plano", error)
        },
    )
    val manuales = ManualRepository(app)
    val incidencias = IncidenciaRepository(BaseDatos.crear(app))
    val preferencias = PreferenciasRepository(app)
}

class ChecklistApp : Application() {
    lateinit var contenedor: ContenedorApp
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = ContenedorApp(this)
    }
}
