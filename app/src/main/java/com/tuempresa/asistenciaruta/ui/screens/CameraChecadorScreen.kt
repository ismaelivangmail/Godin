package com.tuempresa.asistenciaruta.ui.screens

import android.net.Uri
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import java.io.File
import java.util.concurrent.Executors

@Composable
fun CameraChecadorScreen(
    tipoEvento: String,
    onEvidenciaGuardada: (Uri?) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var autoCaptura by remember { mutableStateOf(true) }
    var estadoTexto by remember { mutableStateOf("Apunta al reloj checador o toma la foto manual") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var capturado by remember { mutableStateOf(false) }

    fun capturarFoto() {
        if (capturado) return
        capturado = true
        val archivo = File(context.filesDir, "evidencia_${tipoEvento}_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(archivo).build()

        imageCapture?.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    onEvidenciaGuardada(Uri.fromFile(archivo))
                }
                override fun onError(exception: ImageCaptureException) {
                    capturado = false
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    imageCapture = ImageCapture.Builder().build()

                    val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(Executors.newSingleThreadExecutor()) { proxy ->
                                val mediaImage = proxy.image
                                if (mediaImage != null && autoCaptura && !capturado) {
                                    val image = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                    labeler.process(image)
                                        .addOnSuccessListener { labels ->
                                            val detectado = labels.any {
                                                (it.text.contains("Electronic", true) ||
                                                 it.text.contains("Clock", true) ||
                                                 it.text.contains("Display", true) ||
                                                 it.text.contains("Computer", true)) && it.confidence > 0.78f
                                            }
                                            if (detectado) {
                                                estadoTexto = "¡Checador detectado! Tomando evidencia..."
                                                capturarFoto()
                                            }
                                        }
                                        .addOnCompleteListener { proxy.close() }
                                } else {
                                    proxy.close()
                                }
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture,
                        analyzer
                    )
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Evento: $tipoEvento", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = estadoTexto, color = Color.LightGray)
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = autoCaptura, onCheckedChange = { autoCaptura = it })
                Text("Disparo automático frente al checador", color = Color.White)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { capturarFoto() }) {
                    Text("Tomar Foto Ahora")
                }
                OutlinedButton(onClick = { onEvidenciaGuardada(null) }) {
                    Text("Registrar Sin Foto", color = Color.White)
                }
            }
        }
    }
}
