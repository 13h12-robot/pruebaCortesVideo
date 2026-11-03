package com.soporteit.checklist.datos.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.soporteit.checklist.dominio.EstadoIncidencia
import com.soporteit.checklist.dominio.ResultadoPaso

@Entity(tableName = "incidencias", indices = [Index("estado")])
data class IncidenciaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val manualId: String,
    /** Copia del título por si el manual desaparece del JSON. */
    val manualTitulo: String,
    val equipo: String,
    val usuario: String,
    val inicio: Long,
    val fin: Long? = null,
    val estado: EstadoIncidencia = EstadoIncidencia.EN_CURSO,
    /** null cuando el recorrido ha terminado y falta cerrar desde el resumen. */
    val pasoActualId: String?,
    /** Pasos anteriores, para volver atrás (guardada como JSON). */
    val pila: List<String> = emptyList(),
    val solucion: String = "",
)

@Entity(
    tableName = "registros_paso",
    primaryKeys = ["incidenciaId", "pasoId"],
    foreignKeys = [
        ForeignKey(
            entity = IncidenciaEntity::class,
            parentColumns = ["id"],
            childColumns = ["incidenciaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RegistroPasoEntity(
    val incidenciaId: Long,
    val pasoId: String,
    val tituloPaso: String,
    val resultado: ResultadoPaso?,
    val opcionElegida: String?,
    val nota: String,
    val orden: Int,
    val marcaTiempo: Long,
)

/** Fila del historial: la incidencia más el número de problemas encontrados. */
data class FilaHistorial(
    @Embedded val incidencia: IncidenciaEntity,
    val problemas: Int,
)

/** Incidencia con todos sus registros, leída en una única transacción (estado siempre coherente). */
data class IncidenciaConRegistros(
    @Embedded val incidencia: IncidenciaEntity,
    @Relation(parentColumn = "id", entityColumn = "incidenciaId")
    val registros: List<RegistroPasoEntity>,
)
