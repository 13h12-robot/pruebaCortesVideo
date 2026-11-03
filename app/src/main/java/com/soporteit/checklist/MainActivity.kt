package com.soporteit.checklist

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.soporteit.checklist.datos.Tema
import com.soporteit.checklist.ui.navegacion.AppNavHost
import com.soporteit.checklist.ui.tema.TemaChecklist
import com.soporteit.checklist.ui.tema.usaTemaOscuro

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val contenedor = (application as ChecklistApp).contenedor

        setContent {
            val tema by contenedor.preferencias.tema.collectAsStateWithLifecycle(initialValue = Tema.OSCURO)
            val oscuro = usaTemaOscuro(tema)

            // Iconos de la barra de estado acordes al tema de la app (no al del sistema).
            LaunchedEffect(oscuro) {
                val estilo = if (oscuro) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
            }

            TemaChecklist(oscuro = oscuro) {
                // Fondo raíz del tema: evita destellos oscuros en tema claro durante las transiciones.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavHost(contenedor)
                }
            }
        }
    }
}
