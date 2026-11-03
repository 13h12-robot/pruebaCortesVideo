package com.soporteit.checklist.datos.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidenciaDao {

    @Query("SELECT * FROM incidencias WHERE estado = 'EN_CURSO' ORDER BY inicio DESC LIMIT 1")
    fun observarEnCurso(): Flow<IncidenciaEntity?>

    @Query("SELECT * FROM incidencias WHERE estado = 'EN_CURSO' ORDER BY inicio DESC")
    suspend fun enCurso(): List<IncidenciaEntity>

    @Query("SELECT * FROM incidencias WHERE id = :id")
    fun observar(id: Long): Flow<IncidenciaEntity?>

    @Query("SELECT * FROM incidencias WHERE id = :id")
    suspend fun obtener(id: Long): IncidenciaEntity?

    @Query(
        """
        SELECT i.*, (
            SELECT COUNT(*) FROM registros_paso r
            WHERE r.incidenciaId = i.id AND r.resultado = 'PROBLEMA'
        ) AS problemas
        FROM incidencias i
        WHERE i.estado != 'EN_CURSO'
        ORDER BY COALESCE(i.fin, i.inicio) DESC
        """,
    )
    fun observarHistorial(): Flow<List<FilaHistorial>>

    @Insert
    suspend fun insertar(incidencia: IncidenciaEntity): Long

    @Update
    suspend fun actualizar(incidencia: IncidenciaEntity)

    @Query("DELETE FROM incidencias WHERE id = :id")
    suspend fun borrar(id: Long)

    @Query("SELECT * FROM registros_paso WHERE incidenciaId = :id ORDER BY orden")
    fun observarRegistros(id: Long): Flow<List<RegistroPasoEntity>>

    @Query("SELECT * FROM registros_paso WHERE incidenciaId = :id ORDER BY orden")
    suspend fun registros(id: Long): List<RegistroPasoEntity>

    @Upsert
    suspend fun guardarRegistros(registros: List<RegistroPasoEntity>)
}
