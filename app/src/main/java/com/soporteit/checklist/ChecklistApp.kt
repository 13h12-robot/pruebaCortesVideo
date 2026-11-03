package com.soporteit.checklist

import android.app.Application
import com.soporteit.checklist.datos.IncidenciaRepository
import com.soporteit.checklist.datos.ManualRepository
import com.soporteit.checklist.datos.PreferenciasRepository
import com.soporteit.checklist.datos.db.BaseDatos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Inyección de dependencias manual: un único contenedor por proceso. */
class ContenedorApp(app: Application) {
    /** Ámbito que sobrevive a los ViewModels, para guardar cambios pendientes al salir. */
    val ambitoApp = CoroutineScope(SupervisorJob())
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
