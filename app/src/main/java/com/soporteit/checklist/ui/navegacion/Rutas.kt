package com.soporteit.checklist.ui.navegacion

import kotlinx.serialization.Serializable

@Serializable
object RutaInicio

@Serializable
object RutaHistorial

/** Modo incidencia: un paso por pantalla. */
@Serializable
data class RutaIncidencia(val id: Long)

@Serializable
data class RutaIndice(val id: Long)

@Serializable
data class RutaResumen(val id: Long)
