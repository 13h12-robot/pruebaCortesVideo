package com.soporteit.checklist.datos

import androidx.room.withTransaction
import com.soporteit.checklist.contenido.Manual
import com.soporteit.checklist.datos.db.BaseDatos
import com.soporteit.checklist.datos.db.FilaHistorial
import com.soporteit.checklist.datos.db.IncidenciaEntity
import com.soporteit.checklist.datos.db.RegistroPasoEntity
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.EstadoRecorrido
import com.soporteit.checklist.dominio.MotorRecorrido
import com.soporteit.checklist.dominio.RegistroPaso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Una incidencia con su recorrido reconstruido desde la base de datos. */
data class Sesion(
    val incidencia: IncidenciaEntity,
    val recorrido: EstadoRecorrido,
) {
    /** Registros en el orden en que se recorrieron. */
    val registrosOrdenados: List<RegistroPaso> get() = recorrido.registros.values.sortedBy { it.orden }
}

/**
 * Única puerta de entrada a las incidencias. Cada cambio se guarda en el
 * momento (en una transacción), de modo que si se cierra la app o el sistema
 * la mata, se retoma exactamente en el mismo paso.
 */
class IncidenciaRepository(
    private val db: BaseDatos,
    private val reloj: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.incidenciaDao()

    /** Serializa las operaciones de lectura-modificación-escritura. */
    private val mutex = Mutex()

    fun observarEnCurso(): Flow<IncidenciaEntity?> = dao.observarEnCurso()

    fun observarHistorial(): Flow<List<FilaHistorial>> = dao.observarHistorial()

    fun observarSesion(id: Long): Flow<Sesion?> =
        dao.observarConRegistros(id)
            .map { fila -> fila?.let { Sesion(it.incidencia, recorrido(it.incidencia, it.registros)) } }
            .distinctUntilChanged()

    /** Crea una incidencia nueva descartando cualquier otra que siguiera en curso. */
    suspend fun crear(manual: Manual, equipo: String, usuario: String): Long = mutex.withLock {
        db.withTransaction {
            dao.enCurso().forEach { dao.borrar(it.id) }
            dao.insertar(
                IncidenciaEntity(
                    manualId = manual.id,
                    manualTitulo = manual.titulo,
                    equipo = equipo.trim(),
                    usuario = usuario.trim(),
                    inicio = reloj(),
                    pasoActualId = MotorRecorrido.iniciar(manual).pasoActualId,
                ),
            )
        }
    }

    suspend fun borrar(id: Long) = mutex.withLock { dao.borrar(id) }

    /**
     * Aplica un cambio del [MotorRecorrido] y guarda solo lo que ha cambiado.
     * Ejemplo: `aplicar(id) { MotorRecorrido.volverAtras(it) }`.
     */
    suspend fun aplicar(id: Long, cambio: (estado: EstadoRecorrido, ahora: Long) -> EstadoRecorrido) =
        mutex.withLock {
            db.withTransaction {
                val incidencia = dao.obtener(id) ?: return@withTransaction
                if (incidencia.estado != EstadoIncidencia.EN_CURSO) return@withTransaction
                val antes = recorrido(incidencia, dao.registros(id))
                val despues = cambio(antes, reloj())
                if (despues == antes) return@withTransaction
                if (despues.pasoActualId != antes.pasoActualId || despues.pila != antes.pila) {
                    dao.actualizar(incidencia.copy(pasoActualId = despues.pasoActualId, pila = despues.pila))
                }
                val cambiados = despues.registros.values.filter { antes.registros[it.pasoId] != it }
                if (cambiados.isNotEmpty()) dao.guardarRegistros(cambiados.map { it.aEntidad(id) })
            }
        }

    /** Guarda los datos editables del resumen mientras la incidencia sigue abierta. */
    suspend fun actualizarDatos(id: Long, equipo: String, usuario: String, solucion: String) = mutex.withLock {
        val incidencia = dao.obtener(id) ?: return@withLock
        if (incidencia.estado != EstadoIncidencia.EN_CURSO) return@withLock
        val nueva = incidencia.copy(equipo = equipo.trim(), usuario = usuario.trim(), solucion = solucion)
        if (nueva != incidencia) dao.actualizar(nueva)
    }

    suspend fun cerrar(id: Long, estado: EstadoIncidencia, equipo: String, usuario: String, solucion: String) {
        require(estado != EstadoIncidencia.EN_CURSO)
        mutex.withLock {
            val incidencia = dao.obtener(id) ?: return@withLock
            if (incidencia.estado != EstadoIncidencia.EN_CURSO) return@withLock
            dao.actualizar(
                incidencia.copy(
                    estado = estado,
                    fin = reloj(),
                    equipo = equipo.trim(),
                    usuario = usuario.trim(),
                    solucion = solucion.trim(),
                ),
            )
        }
    }

    private fun recorrido(incidencia: IncidenciaEntity, registros: List<RegistroPasoEntity>) = EstadoRecorrido(
        pasoActualId = incidencia.pasoActualId,
        pila = incidencia.pila,
        registros = registros.associate { it.pasoId to it.aDominio() },
    )

    private fun RegistroPasoEntity.aDominio() = RegistroPaso(
        pasoId = pasoId,
        tituloPaso = tituloPaso,
        resultado = resultado,
        opcionElegida = opcionElegida,
        nota = nota,
        orden = orden,
        marcaTiempo = marcaTiempo,
    )

    private fun RegistroPaso.aEntidad(incidenciaId: Long) = RegistroPasoEntity(
        incidenciaId = incidenciaId,
        pasoId = pasoId,
        tituloPaso = tituloPaso,
        resultado = resultado,
        opcionElegida = opcionElegida,
        nota = nota,
        orden = orden,
        marcaTiempo = marcaTiempo,
    )
}
