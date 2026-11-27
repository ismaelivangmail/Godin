package com.tuempresa.asistenciaruta.domain

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tuempresa.asistenciaruta.BuildConfig
import com.tuempresa.asistenciaruta.data.local.AppDatabase
import com.tuempresa.asistenciaruta.data.local.ConfiguracionHorarioEntity
import com.tuempresa.asistenciaruta.data.remote.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Calendar

object AlarmScheduler {
    @SuppressLint("ScheduleExactAlarm")
    fun programarAlertasDiarias(context: Context, config: ConfiguracionHorarioEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // 1. Alerta antes de comida
        val salidaComida = LocalTime.parse(config.horaSalidaComida).minusMinutes(config.alertaAntesComidaMin.toLong())
        programarUnaAlarma(context, alarmManager, salidaComida, 101, "SALIDA_COMIDA")

        // 2. Alerta regreso de comida
        val regresoComida = LocalTime.parse(config.horaRegresoComida)
        programarUnaAlarma(context, alarmManager, regresoComida, 102, "REGRESO_COMIDA")

        // 3. Alerta tráfico y tiempo estimado antes de salida
        val alertaSalida = LocalTime.parse(config.horaSalidaTrabajo).minusMinutes(config.alertaAntesSalidaMin.toLong())
        programarUnaAlarma(context, alarmManager, alertaSalida, 103, "ALERTA_SALIDA_TRAFICO")
    }

    @SuppressLint("ScheduleExactAlarm")
    private fun programarUnaAlarma(
        context: Context,
        alarmManager: AlarmManager,
        hora: LocalTime,
        requestCode: Int,
        tipoAlerta: String
    ) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hora.hour)
            set(Calendar.MINUTE, hora.minute)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val intent = Intent(context, AlarmaNotificacionReceiver::class.java).apply {
            putExtra("TIPO_ALERTA", tipoAlerta)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            pendingIntent
        )
    }
}

class AlarmaNotificacionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tipo = intent.getStringExtra("TIPO_ALERTA") ?: return
        val db = AppDatabase.getInstance(context)

        CoroutineScope(Dispatchers.IO).launch {
            val config = db.asistenciaDao().obtenerConfiguracionSync() ?: ConfiguracionHorarioEntity()
            when (tipo) {
                "SALIDA_COMIDA" -> {
                    NotificationHelper.mostrarNotificacionChecada(
                        context,
                        "Próxima salida a comer",
                        "Faltan ${config.alertaAntesComidaMin} min para tu horario de alimentos (${config.horaSalidaComida}). Toca para registrar con evidencia opcional.",
                        "SALIDA_COMIDA",
                        201
                    )
                }
                "REGRESO_COMIDA" -> {
                    NotificationHelper.mostrarNotificacionChecada(
                        context,
                        "Regreso de alimentos",
                        "Es hora de registrar tu regreso de comida (${config.horaRegresoComida}). Toca para evidencia fotográfica opcional.",
                        "REGRESO_COMIDA",
                        202
                    )
                }
                "ALERTA_SALIDA_TRAFICO" -> {
                    val ubicaciones = db.asistenciaDao().obtenerUbicacionesSync()
                    val trabajo = ubicaciones.firstOrNull { it.tipo == "TRABAJO" }
                    val domicilios = ubicaciones.filter { it.tipo == "DOMICILIO" }

                    var detalleRutas = "Revisa el tráfico hacia tus domicilios."
                    if (trabajo != null && domicilios.isNotEmpty()) {
                        val api = GoogleRoutesApi.create()
                        val resultados = domicilios.map { dom ->
                            try {
                                val respTransit = api.calcularRuta(
                                    apiKey = BuildConfig.MAPS_API_KEY,
                                    request = RouteRequest(
                                        origin = LocationWrapper(LatLngWrapper(LatLngData(trabajo.latitud, trabajo.longitud))),
                                        destination = LocationWrapper(LatLngWrapper(LatLngData(dom.latitud, dom.longitud))),
                                        travelMode = "TRANSIT"
                                    )
                                )
                                val seg = respTransit.routes?.firstOrNull()?.duration?.removeSuffix("s")?.toLongOrNull() ?: 0L
                                "${dom.nombre}: ${seg / 60} min en transporte público"
                            } catch (e: Exception) {
                                "${dom.nombre}: Consulta en el mapa"
                            }
                        }
                        detalleRutas = resultados.joinToString(" | ")
                    }

                    NotificationHelper.mostrarNotificacionChecada(
                        context,
                        "Hora de salida (${config.horaSalidaTrabajo})",
                        detalleRutas,
                        "SALIDA_OFICINA",
                        203
                    )
                }
            }
        }
    }
}
