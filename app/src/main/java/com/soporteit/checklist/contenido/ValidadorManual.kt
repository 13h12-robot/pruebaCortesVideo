package com.soporteit.checklist.contenido

/**
 * Comprueba la coherencia del contenido: ids únicos, referencias existentes y
 * pasos bien formados. Devuelve la lista de errores (vacía si todo es correcto).
 */
object ValidadorManual {

    fun validar(contenido: ContenidoManuales): List<String> {
        val errores = mutableListOf<String>()
        if (contenido.manuales.isEmpty()) errores += "No hay manuales definidos"

        val idsManual = mutableSetOf<String>()
        contenido.manuales.forEach { manual ->
            if (manual.id.isBlank()) errores += "Hay un manual sin id"
            if (!idsManual.add(manual.id)) errores += "Manual con id repetido: '${manual.id}'"
            errores += validar(manual)
        }
        return errores
    }

    fun validar(manual: Manual): List<String> {
        val errores = mutableListOf<String>()
        val prefijo = "[${manual.id}]"
        if (manual.pasos.isEmpty()) {
            errores += "$prefijo no tiene pasos"
            return errores
        }

        val ids = mutableSetOf<String>()
        manual.pasos.forEach { paso ->
            when {
                paso.id.isBlank() -> errores += "$prefijo hay un paso sin id"
                paso.id == ID_FIN -> errores += "$prefijo '$ID_FIN' es un id reservado"
                !ids.add(paso.id) -> errores += "$prefijo id de paso repetido: '${paso.id}'"
            }
            if (paso.titulo.isBlank()) errores += "$prefijo el paso '${paso.id}' no tiene título"
        }

        fun comprobarDestino(origen: String, destino: String?) {
            if (destino != null && destino != ID_FIN && destino !in ids) {
                errores += "$prefijo '$origen' apunta a '$destino', que no existe"
            }
        }

        manual.pasos.forEach { paso ->
            comprobarDestino(paso.id, paso.siguientePasoId)
            paso.comandos.forEach { comando ->
                if (comando.texto.isBlank()) errores += "$prefijo el paso '${paso.id}' tiene un comando vacío"
            }
            when (paso.tipo) {
                TipoPaso.DECISION -> {
                    if (paso.opciones.size < 2) {
                        errores += "$prefijo la decisión '${paso.id}' necesita al menos 2 opciones"
                    }
                    paso.opciones.forEach { opcion ->
                        if (opcion.texto.isBlank()) errores += "$prefijo una opción de '${paso.id}' no tiene texto"
                        comprobarDestino("${paso.id} › ${opcion.texto}", opcion.siguientePasoId)
                    }
                }
                TipoPaso.ACCION -> if (paso.opciones.isNotEmpty()) {
                    errores += "$prefijo la acción '${paso.id}' no debe tener opciones"
                }
            }
        }
        return errores
    }

    /**
     * Pasos a los que no se puede llegar desde el primero siguiendo cualquier
     * camino. No es un error (se puede saltar a ellos desde el índice) pero
     * suele indicar un despiste al editar el JSON.
     */
    fun pasosInalcanzables(manual: Manual): List<String> {
        if (manual.pasos.isEmpty()) return emptyList()
        val visitados = mutableSetOf<String>()
        val pendientes = ArrayDeque(listOf(manual.primerPaso.id))
        while (pendientes.isNotEmpty()) {
            val id = pendientes.removeFirst()
            if (!visitados.add(id)) continue
            val paso = manual.paso(id) ?: continue
            Navegacion.destinosPosibles(manual, paso)
                .filter { it !in visitados }
                .forEach { pendientes.addLast(it) }
        }
        return manual.pasos.map { it.id }.filter { it !in visitados }
    }
}
