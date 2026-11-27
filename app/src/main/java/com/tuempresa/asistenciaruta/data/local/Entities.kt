package com.tuempresa.asistenciaruta.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ubicaciones")
data class UbicacionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nombre: String,
    val tipo: String, // "DOMICILIO" o "TRABAJO"
    val latitud: Double,
    val longitud: Double,
    val radioMetros: Float = 150f
)

@Entity(tableName = "configuracion_horario")
data class ConfiguracionHorarioEntity(
    @PrimaryKey val id: Int = 1,
    val horaEntrada: String = "09:00",
    val margenEntradaMinutos: Int = 30,
    val horaSalidaComida: String = "14:00",
    val alertaAntesComidaMin: Int = 10,
    val horaRegresoComida: String = "15:00",
    val horaSalidaTrabajo: String = "18:00",
    val alertaAntesSalidaMin: Int = 15,
    val domicilioDestinoId: Int = 1
)

@Entity(tableName = "registros_asistencia")
data class RegistroEventoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val tipoEvento: String,
    val timestamp: Long,
    val rutaFotoEvidencia: String? = null,
    val notasTrafico: String? = null
)
