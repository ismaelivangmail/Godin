package com.tuempresa.asistenciaruta

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.tuempresa.asistenciaruta.data.local.*
import com.tuempresa.asistenciaruta.data.remote.*
import com.tuempresa.asistenciaruta.domain.*
import com.tuempresa.asistenciaruta.ui.screens.CameraChecadorScreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.crearCanal(this)
        val eventoDesdeNotif = intent.getStringExtra("ABRIR_CAMARA_EVENTO")

        setContent {
            MaterialTheme {
                AppPrincipal(eventoInicialCamara = eventoDesdeNotif)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPrincipal(eventoInicialCamara: String?) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val dao = db.asistenciaDao()
    val scope = rememberCoroutineScope()

    val ubicaciones by dao.observarUbicaciones().collectAsState(initial = emptyList())
    val config by dao.observarConfiguracion().collectAsState(initial = ConfiguracionHorarioEntity())
    val registros by dao.observarRegistros().collectAsState(initial = emptyList())

    var tabSeleccionado by remember { mutableIntStateOf(0) }
    var eventoCamaraActivo by remember { mutableStateOf(eventoInicialCamara) }

    val permisosLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val permisos = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permisos.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permisosLauncher.launch(permisos.toTypedArray())
    }

    if (eventoCamaraActivo != null) {
        CameraChecadorScreen(
            tipoEvento = eventoCamaraActivo!!,
            onEvidenciaGuardada = { uri ->
                scope.launch {
                    dao.insertarRegistro(
                        RegistroEventoEntity(
                            tipoEvento = eventoCamaraActivo!!,
                            timestamp = System.currentTimeMillis(),
                            rutaFotoEvidencia = uri?.toString()
                        )
                    )
                    eventoCamaraActivo = null
                }
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Control de Asistencia y Ruta") })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tabSeleccionado == 0,
                    onClick = { tabSeleccionado = 0 },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Ruta") },
                    label = { Text("Ruta y Tráfico") }
                )
                NavigationBarItem(
                    selected = tabSeleccionado == 1,
                    onClick = { tabSeleccionado = 1 },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = "Config") },
                    label = { Text("Horarios/Lugares") }
                )
                NavigationBarItem(
                    selected = tabSeleccionado == 2,
                    onClick = { tabSeleccionado = 2 },
                    icon = { Icon(Icons.Default.History, contentDescription = "Historial") },
                    label = { Text("Bitácora") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (tabSeleccionado) {
                0 -> PantallaMapaYRuta(ubicaciones, onAbrirCamara = { eventoCamaraActivo = it })
                1 -> PantallaConfiguracion(ubicaciones, config ?: ConfiguracionHorarioEntity(), dao)
                2 -> PantallaBitacora(registros)
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun PantallaMapaYRuta(
    ubicaciones: List<UbicacionEntity>,
    onAbrirCamara: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var infoRuta by remember { mutableStateOf("Selecciona un destino para calcular transporte público y tráfico") }
    var origenActual by remember { mutableStateOf(LatLng(19.6345, -99.3067)) } // Default Nicolás Romero / CDMX
    var destinoSeleccionado by remember { mutableStateOf<UbicacionEntity?>(null) }

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(origenActual, 13f)
    }

    LaunchedEffect(Unit) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                origenActual = LatLng(loc.latitude, loc.longitude)
                cameraState.position = CameraPosition.fromLatLngZoom(origenActual, 14f)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        GoogleMap(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            cameraPositionState = cameraState,
            properties = MapProperties(isTrafficEnabled = true, isMyLocationEnabled = true)
        ) {
            ubicaciones.forEach { u ->
                Marker(
                    state = MarkerState(position = LatLng(u.latitud, u.longitud)),
                    title = "${u.nombre} (${u.tipo})"
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Estimación en Tiempo Real:", style = MaterialTheme.typography.titleSmall)
                Text(infoRuta, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text("Calcular traslado hacia:", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ubicaciones.forEach { destino ->
                FilterChip(
                    selected = destinoSeleccionado?.id == destino.id,
                    onClick = {
                        destinoSeleccionado = destino
                        scope.launch {
                            infoRuta = "Calculando ruta en transporte público y tráfico..."
                            try {
                                val api = GoogleRoutesApi.create()
                                val transit = api.calcularRuta(
                                    apiKey = BuildConfig.MAPS_API_KEY,
                                    request = RouteRequest(
                                        origin = LocationWrapper(LatLngWrapper(LatLngData(origenActual.latitude, origenActual.longitude))),
                                        destination = LocationWrapper(LatLngWrapper(LatLngData(destino.latitud, destino.longitud))),
                                        travelMode = "TRANSIT"
                                    )
                                )
                                val drive = api.calcularRuta(
                                    apiKey = BuildConfig.MAPS_API_KEY,
                                    request = RouteRequest(
                                        origin = LocationWrapper(LatLngWrapper(LatLngData(origenActual.latitude, origenActual.longitude))),
                                        destination = LocationWrapper(LatLngWrapper(LatLngData(destino.latitud, destino.longitud))),
                                        travelMode = "DRIVE",
                                        routingPreference = "TRAFFIC_AWARE"
                                    )
                                )
                                val minTransit = (transit.routes?.firstOrNull()?.duration?.removeSuffix("s")?.toLongOrNull() ?: 0L) / 60
                                val minDrive = (drive.routes?.firstOrNull()?.duration?.removeSuffix("s")?.toLongOrNull() ?: 0L) / 60
                                infoRuta = "Hacia ${destino.nombre}:\n• Transporte Público: $minTransit min\n• Auto con tráfico actual: $minDrive min"
                            } catch (e: Exception) {
                                infoRuta = "Configura tu MAPS_API_KEY para ver tiempos exactos. Capa de tráfico activa en el mapa."
                            }
                        }
                    },
                    label = { Text(destino.nombre) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Chequeo Manual con Evidencia Opcional:", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onAbrirCamara("CHECADA_ENTRADA") }) { Text("Entrada") }
            Button(onClick = { onAbrirCamara("SALIDA_COMIDA") }) { Text("Comida") }
            Button(onClick = { onAbrirCamara("REGRESO_COMIDA") }) { Text("Regreso") }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun PantallaConfiguracion(
    ubicaciones: List<UbicacionEntity>,
    configActual: ConfiguracionHorarioEntity,
    dao: AsistenciaDao
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nombreLugar by remember { mutableStateOf("") }
    var tipoLugar by remember { mutableStateOf("DOMICILIO") }

    var horaEntrada by remember { mutableStateOf(configActual.horaEntrada) }
    var margenEntrada by remember { mutableStateOf(configActual.margenEntradaMinutos.toString()) }
    var horaComida by remember { mutableStateOf(configActual.horaSalidaComida) }
    var alertaComida by remember { mutableStateOf(configActual.alertaAntesComidaMin.toString()) }
    var horaRegresoComida by remember { mutableStateOf(configActual.horaRegresoComida) }
    var horaSalida by remember { mutableStateOf(configActual.horaSalidaTrabajo) }
    var alertaSalida by remember { mutableStateOf(configActual.alertaAntesSalidaMin.toString()) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("1. Registrar Ubicación Actual (GPS)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = nombreLugar,
                onValueChange = { nombreLugar = it },
                label = { Text("Nombre (Ej. Casa Principal, Casa Padres, Oficina)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tipoLugar == "DOMICILIO", onClick = { tipoLugar = "DOMICILIO" }, label = { Text("Domicilio") })
                FilterChip(selected = tipoLugar == "TRABAJO", onClick = { tipoLugar = "TRABAJO" }, label = { Text("Trabajo/Oficina") })
            }
            Button(onClick = {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                fused.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null && nombreLugar.isNotBlank()) {
                        scope.launch {
                            dao.guardarUbicacion(
                                UbicacionEntity(
                                    nombre = nombreLugar,
                                    tipo = tipoLugar,
                                    latitud = loc.latitude,
                                    longitud = loc.longitude
                                )
                            )
                            GeofenceManager(context).registrarGeocercas(dao.obtenerUbicacionesSync())
                            nombreLugar = ""
                        }
                    }
                }
            }) {
                Text("Guardar Ubicación GPS Actual")
            }
        }

        items(ubicaciones) { u ->
            ListItem(
                headlineContent = { Text("${u.nombre} (${u.tipo})") },
                supportingContent = { Text("Lat: ${u.latitud}, Lng: ${u.longitud}") },
                trailingContent = {
                    IconButton(onClick = { scope.launch { dao.eliminarUbicacion(u) } }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                    }
                }
            )
        }

        item {
            HorizontalDivider()
            Text("2. Horarios y Alertas Configurables", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = horaEntrada, onValueChange = { horaEntrada = it }, label = { Text("Hora Entrada (HH:mm)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = margenEntrada, onValueChange = { margenEntrada = it }, label = { Text("Rango detección entrada (± min)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = horaComida, onValueChange = { horaComida = it }, label = { Text("Hora Salida Comida (HH:mm)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = alertaComida, onValueChange = { alertaComida = it }, label = { Text("Minutos antes alerta comida") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = horaRegresoComida, onValueChange = { horaRegresoComida = it }, label = { Text("Hora Regreso Comida (HH:mm)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = horaSalida, onValueChange = { horaSalida = it }, label = { Text("Hora Salida Trabajo (HH:mm)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = alertaSalida, onValueChange = { alertaSalida = it }, label = { Text("Minutos antes alerta tráfico salida") }, modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = {
                scope.launch {
                    val nuevaConfig = ConfiguracionHorarioEntity(
                        horaEntrada = horaEntrada,
                        margenEntradaMinutos = margenEntrada.toIntOrNull() ?: 30,
                        horaSalidaComida = horaComida,
                        alertaAntesComidaMin = alertaComida.toIntOrNull() ?: 10,
                        horaRegresoComida = horaRegresoComida,
                        horaSalidaTrabajo = horaSalida,
                        alertaAntesSalidaMin = alertaSalida.toIntOrNull() ?: 15
                    )
                    dao.guardarConfiguracion(nuevaConfig)
                    AlarmScheduler.programarAlertasDiarias(context, nuevaConfig)
                    GeofenceManager(context).registrarGeocercas(dao.obtenerUbicacionesSync())
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text("Guardar Horarios y Activar Alertas")
            }
        }
    }
}

@Composable
fun PantallaBitacora(registros: List<RegistroEventoEntity>) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()) }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        items(registros) { reg ->
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(reg.tipoEvento, style = MaterialTheme.typography.titleSmall)
                    Text("Fecha/Hora: ${sdf.format(Date(reg.timestamp))}")
                    Text(if (reg.rutaFotoEvidencia != null) "Evidencia fotográfica guardada" else "Sin fotografía adjunta")
                }
            }
        }
    }
}
