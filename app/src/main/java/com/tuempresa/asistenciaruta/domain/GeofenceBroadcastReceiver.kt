package com.tuempresa.asistenciaruta.domain

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.tuempresa.asistenciaruta.data.local.AppDatabase
import com.tuempresa.asistenciaruta.data.local.RegistroEventoEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

class GeofenceBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return
        if (geofencingEvent.hasError()) return

        val transicion = geofencingEvent.geofenceTransition
        val triggeringGeofences = geofencingEvent.triggeringGeofences ?: return
        val db = AppDatabase.getInstance(context)

        CoroutineScope(Dispatchers.IO).launch {
            for (geofence in triggeringGeofences) {
                val id = geofence.requestId
                when {
                    id.startsWith("DOMICILIO") && transicion == Geofence.GEOFENCE_TRANSITION_EXIT -> {
                        db.asistenciaDao().insertarRegistro(
                            RegistroEventoEntity(
                                tipoEvento = "SALIDA_DOMICILIO ($id)",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                    id.startsWith("DOMICILIO") && transicion == Geofence.GEOFENCE_TRANSITION_ENTER -> {
                        db.asistenciaDao().insertarRegistro(
                            RegistroEventoEntity(
                                tipoEvento = "LLEGADA_DOMICILIO ($id)",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                    id.startsWith("TRABAJO") && transicion == Geofence.GEOFENCE_TRANSITION_ENTER -> {
                        db.asistenciaDao().insertarRegistro(
                            RegistroEventoEntity(
                                tipoEvento = "LLEGADA_OFICINA",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                        val config = db.asistenciaDao().obtenerConfiguracionSync()
                        val partes = (config?.horaEntrada ?: "09:00").split(":")
                        val horaEntrada = LocalTime.of(partes[0].toInt(), partes[1].toInt())
                        val margen = (config?.margenEntradaMinutos ?: 30).toLong()
                        val ahora = LocalTime.now()

                        if (abs(ChronoUnit.MINUTES.between(horaEntrada, ahora)) <= margen) {
                            NotificationHelper.mostrarNotificacionChecada(
                                context = context,
                                titulo = "Llegaste a tu oficina",
                                mensaje = "Realiza tu chequeo de entrada (±$margen min). Toca para tomar foto de evidencia (opcional).",
                                tipoEvento = "CHECADA_ENTRADA"
                            )
                        }
                    }
                }
            }
        }
    }
}
