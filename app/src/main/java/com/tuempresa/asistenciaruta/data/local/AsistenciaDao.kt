package com.tuempresa.asistenciaruta.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AsistenciaDao {
    @Query("SELECT * FROM ubicaciones")
    fun observarUbicaciones(): Flow<List<UbicacionEntity>>

    @Query("SELECT * FROM ubicaciones")
    suspend fun obtenerUbicacionesSync(): List<UbicacionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardarUbicacion(ubicacion: UbicacionEntity)

    @Delete
    suspend fun eliminarUbicacion(ubicacion: UbicacionEntity)

    @Query("SELECT * FROM configuracion_horario WHERE id = 1")
    fun observarConfiguracion(): Flow<ConfiguracionHorarioEntity?>

    @Query("SELECT * FROM configuracion_horario WHERE id = 1")
    suspend fun obtenerConfiguracionSync(): ConfiguracionHorarioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardarConfiguracion(config: ConfiguracionHorarioEntity)

    @Query("SELECT * FROM registros_asistencia ORDER BY timestamp DESC")
    fun observarRegistros(): Flow<List<RegistroEventoEntity>>

    @Insert
    suspend fun insertarRegistro(registro: RegistroEventoEntity)
}
