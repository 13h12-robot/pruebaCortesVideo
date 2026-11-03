package com.soporteit.checklist.ui.navegacion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.soporteit.checklist.ContenedorApp
import com.soporteit.checklist.ui.historial.HistorialScreen
import com.soporteit.checklist.ui.incidencia.IncidenciaScreen
import com.soporteit.checklist.ui.indice.IndiceScreen
import com.soporteit.checklist.ui.inicio.InicioScreen
import com.soporteit.checklist.ui.resumen.ResumenScreen

@Composable
fun AppNavHost(contenedor: ContenedorApp, navController: NavHostController = rememberNavController()) {
    val enCurso by remember(contenedor) { contenedor.incidencias.observarEnCurso() }
        .collectAsStateWithLifecycle(initialValue = null)

    fun abrirIncidencia(id: Long) = navController.navigate(RutaIncidencia(id)) {
        popUpTo(RutaInicio)
        launchSingleTop = true
    }

    val onPestana: (Pestana) -> Unit = { pestana ->
        when (pestana) {
            // Al cambiar de pestaña se guarda el estado de la anterior (filtros del historial, etc.).
            Pestana.INICIO -> navController.navigate(RutaInicio) {
                popUpTo(RutaInicio) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            Pestana.INCIDENCIA -> enCurso?.let { abrirIncidencia(it.id) }
            Pestana.HISTORIAL -> navController.navigate(RutaHistorial) {
                popUpTo(RutaInicio) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    NavHost(navController = navController, startDestination = RutaInicio) {
        composable<RutaInicio> {
            InicioScreen(
                hayIncidencia = enCurso != null,
                onPestana = onPestana,
                onAbrirIncidencia = ::abrirIncidencia,
                onAbrirResumen = { id -> navController.navigate(RutaResumen(id)) },
            )
        }
        composable<RutaHistorial> {
            HistorialScreen(
                hayIncidencia = enCurso != null,
                onPestana = onPestana,
                onAbrirResumen = { id -> navController.navigate(RutaResumen(id)) },
            )
        }
        composable<RutaIncidencia> { entrada ->
            val id = entrada.toRoute<RutaIncidencia>().id
            IncidenciaScreen(
                onSalir = { navController.popBackStack(RutaInicio, inclusive = false) },
                onAbrirIndice = { navController.navigate(RutaIndice(id)) },
                onTerminado = {
                    navController.navigate(RutaResumen(id)) {
                        popUpTo<RutaIncidencia> { inclusive = true }
                    }
                },
            )
        }
        composable<RutaIndice> { entrada ->
            val id = entrada.toRoute<RutaIndice>().id
            IndiceScreen(
                // Pop dirigido: aunque llegue dos veces, solo cierra el índice.
                onVolver = { navController.popBackStack<RutaIndice>(inclusive = true) },
                onIrAResumen = {
                    navController.navigate(RutaResumen(id)) {
                        popUpTo(RutaInicio)
                    }
                },
            )
        }
        composable<RutaResumen> { entrada ->
            val id = entrada.toRoute<RutaResumen>().id
            ResumenScreen(
                onVolver = { navController.popBackStack() },
                onVolverAPasos = {
                    navController.navigate(RutaIncidencia(id)) {
                        popUpTo(RutaInicio)
                    }
                },
                onBorrada = { navController.popBackStack() },
            )
        }
    }
}
