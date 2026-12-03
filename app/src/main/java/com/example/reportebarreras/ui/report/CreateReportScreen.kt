package com.example.reportebarreras.ui.report

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.reportebarreras.BuildConfig
import com.example.reportebarreras.data.SeveridadReporte
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.io.File

object CreateReportRoute {
    const val ROUTE = "report/{email}"
    fun createRoute(email: String) = "report/${Uri.encode(email)}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateReportScreen(
    userEmail: String,
    onLogout: () -> Unit,
    onGoToHistory: () -> Unit,
    modifier: Modifier = Modifier,
    vm: CreateReportViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }

    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeRecognizer?.destroy()
            activeRecognizer = null
        }
    }

    LaunchedEffect(vm.feedback) {
        val currentFeedback = vm.feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = currentFeedback.message,
            duration = SnackbarDuration.Short
        )
        vm.clearFeedback()
    }

    val isAnimationEnabled = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "mic_alpha")
    val animatedAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "mic_alpha_anim"
    )
    val alpha = if (isAnimationEnabled) animatedAlpha else 1f

    val gpsSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        vm.onGpsStatusChanged(lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true)
    }

    val permissionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { p ->
        val locationGranted = p[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val cameraGranted = p[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val audioGranted = p[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        vm.onPermissionsUpdated(
            location = locationGranted,
            camera = cameraGranted,
            audio = audioGranted
        )

        if (locationGranted) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val enabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
            vm.onGpsStatusChanged(enabled)
            if (!enabled) {
                gpsSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }
    }

    LaunchedEffect(Unit) {
        val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCamera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        vm.onPermissionsUpdated(location = hasLocation, camera = hasCamera, audio = hasAudio)

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        vm.onGpsStatusChanged(lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true)

        val missing = buildList {
            if (!hasLocation) add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (!hasCamera) add(Manifest.permission.CAMERA)
            if (!hasAudio) add(Manifest.permission.RECORD_AUDIO)
        }
        if (missing.isNotEmpty()) {
            permissionsLauncher.launch(missing.toTypedArray())
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                vm.onGpsStatusChanged(lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(res: LocationResult) {
                vm.onLocationUpdate(res.lastLocation)
            }
        }
    }

    DisposableEffect(lifecycleOwner, vm.locationPermissionGranted, vm.gpsEnabled) {
        fun startLocationUpdates() {
            if (!vm.locationPermissionGranted || !vm.gpsEnabled) return
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
                .setMinUpdateIntervalMillis(3000L)
                .setMinUpdateDistanceMeters(5f)
                .build()
            try {
                fusedLocationClient.requestLocationUpdates(request, locationCallback, context.mainLooper)
            } catch (e: SecurityException) {
                if (BuildConfig.DEBUG) Log.e("CreateReportScreen", "Sin permiso de ubicación", e)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startLocationUpdates()
                Lifecycle.Event.ON_PAUSE -> fusedLocationClient.removeLocationUpdates(locationCallback)
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startLocationUpdates()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    fun startVoiceInput() {
        if (vm.isListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            vm.showFeedback("El reconocimiento de voz no está disponible en este dispositivo.", isError = true)
            return
        }

        activeRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        activeRecognizer = recognizer

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PE")
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p0: Bundle?) {
                vm.onListeningChanged(true)
            }

            override fun onResults(res: Bundle?) {
                res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                    vm.appendVoiceText(it)
                }
                vm.onListeningChanged(false)
                recognizer.destroy()
                if (activeRecognizer === recognizer) activeRecognizer = null
            }

            override fun onError(errorCode: Int) {
                vm.onListeningChanged(false)
                recognizer.destroy()
                if (activeRecognizer === recognizer) activeRecognizer = null
                if (errorCode != SpeechRecognizer.ERROR_NO_MATCH && errorCode != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    vm.showFeedback("No se pudo iniciar el dictado por voz.", isError = true)
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(p0: Float) {}
            override fun onBufferReceived(p0: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p0: Bundle?) {}
            override fun onEvent(p0: Int, p1: Bundle?) {}
        })
        recognizer.startListening(intent)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 12.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { focusManager.clearFocus() }
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Hola,",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Text(
                            text = userEmail.substringBefore("@"),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = onGoToHistory,
                        enabled = !vm.isUploading && !vm.isLoggingOut
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = "Ver mis reportes",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = { vm.logout(onLogout) },
                        enabled = !vm.isUploading && !vm.isLoggingOut
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Cerrar sesión",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                val gpsText = when {
                    !vm.locationPermissionGranted -> "GPS sin permiso"
                    !vm.gpsEnabled -> "GPS apagado (toca para activar)"
                    vm.currentLocation != null -> "GPS activo"
                    else -> "Buscando GPS…"
                }

                if (!vm.gpsEnabled && vm.locationPermissionGranted) {
                    AssistChip(
                        onClick = {
                            gpsSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        },
                        shape = RoundedCornerShape(25),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        label = { Text(text = gpsText, fontSize = 12.sp, color = Color.White) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            labelColor = Color.White
                        )
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(25),
                        color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Text(
                            text = gpsText,
                            fontSize = 12.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // CÁMARA CARD (siempre lista para capturar hasta 5 fotos)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(2.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (vm.cameraPermissionGranted && vm.canAddMorePhotos) {
                        CameraPreviewComponent(Modifier.fillMaxSize(), imageCapture)
                    } else if (vm.photoPaths.isNotEmpty()) {
                        AsyncImage(
                            model = File(vm.photoPaths.last()),
                            contentDescription = "Última foto capturada de la barrera",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "Permiso de cámara requerido",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // BOTONES CÁMARA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        enabled = vm.photoPaths.isNotEmpty() && !vm.isUploading,
                        onClick = { vm.resetPhotos() },
                        shape = RoundedCornerShape(25),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                    ) { Text("Limpiar (${vm.photoPaths.size})") }

                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        enabled = vm.cameraPermissionGranted && vm.canAddMorePhotos && !vm.isUploading,
                        shape = RoundedCornerShape(25),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        onClick = {
                            val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
                            imageCapture.takePicture(
                                ImageCapture.OutputFileOptions.Builder(file).build(),
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                        vm.onPhotoCaptured(file.absolutePath)
                                    }

                                    override fun onError(e: ImageCaptureException) {
                                        if (BuildConfig.DEBUG) Log.e("CreateReportScreen", "Error al tomar foto", e)
                                        vm.showFeedback("No se pudo capturar la foto. Intenta nuevamente.", isError = true)
                                    }
                                }
                            )
                        }
                    ) {
                        val label = if (vm.photoPaths.isEmpty()) {
                            "Tomar foto"
                        } else {
                            "Agregar (${vm.photoPaths.size}/${CreateReportViewModel.MAX_PHOTOS})"
                        }
                        Text(label, color = Color.White)
                    }
                }

                // MINIATURAS DE FOTOS CAPTURADAS
                if (vm.photoPaths.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(vm.photoPaths, key = { it }) { path ->
                            Box(modifier = Modifier.size(76.dp)) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = "Foto adjunta del reporte",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { vm.removePhoto(path) },
                                    enabled = !vm.isUploading,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(24.dp)
                                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Eliminar foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // SELECTOR DE SEVERIDAD
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nivel de severidad",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeveridadReporte.entries.forEach { nivel ->
                            FilterChip(
                                selected = vm.severidad == nivel,
                                onClick = { vm.onSeveridadSelected(nivel) },
                                enabled = !vm.isUploading,
                                label = { Text(nivel.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // DESCRIPCIÓN
                OutlinedTextField(
                    value = vm.descripcion,
                    onValueChange = { vm.onDescripcionChange(it) },
                    placeholder = { Text("Describe la barrera...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    enabled = !vm.isUploading,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )

                // MICRÓFONO
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            vibrateShort(context)
                            startVoiceInput()
                        },
                        enabled = vm.audioPermissionGranted && !vm.isUploading && !vm.isListening
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Entrada de voz",
                            tint = if (vm.isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                    if (vm.isListening) {
                        Text(
                            "Escuchando...",
                            modifier = Modifier.alpha(alpha),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(48.dp)
                    .align(Alignment.CenterHorizontally),
                enabled = vm.photoPaths.isNotEmpty() && vm.descripcion.isNotBlank() && !vm.isUploading && !vm.isLoggingOut,
                shape = RoundedCornerShape(25),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                onClick = { vm.enviarReporte() }
            ) {
                Text(
                    if (vm.isUploading) "Enviando..." else "Enviar reporte",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
