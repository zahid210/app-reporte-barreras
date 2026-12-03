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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.reportebarreras.BuildConfig
import com.example.reportebarreras.data.ReportStatusTracker
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import java.io.File

object CreateReportRoute {
    const val ROUTE = "report/{email}"
    fun createRoute(email: String) = "report/${Uri.encode(email)}"
}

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

    // Auto-ocultar el toast personalizado
    LaunchedEffect(vm.feedback) {
        if (vm.feedback != null) {
            delay(2800L)
            vm.clearFeedback()
        }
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
    val micAlpha = if (vm.isListening && isAnimationEnabled) animatedAlpha else 1f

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
                fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                    if (lastLoc != null && !vm.hasGpsFix) {
                        vm.onLocationUpdate(lastLoc)
                    }
                }
                fusedLocationClient.requestLocationUpdates(request, locationCallback, context.mainLooper)
            } catch (e: SecurityException) {
                if (BuildConfig.DEBUG) Log.e("CreateReportScreen", "Sin permiso de ubicación", e)
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    startLocationUpdates()
                    vm.checkStatusUpdates { userId, reportes ->
                        ReportStatusTracker.countStatusChanges(context, userId, reportes)
                    }
                }
                Lifecycle.Event.ON_PAUSE -> fusedLocationClient.removeLocationUpdates(locationCallback)
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startLocationUpdates()
            vm.checkStatusUpdates { userId, reportes ->
                ReportStatusTracker.countStatusChanges(context, userId, reportes)
            }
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { focusManager.clearFocus() }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val contentWidth = maxWidth - 48.dp
            val cameraHeight = contentWidth.coerceIn(260.dp, 320.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
            ) {
                // 1. HEADER COMPACTO (Saludo + GPS pill + Historial + Salir)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hola, ${userEmail.substringBefore("@")}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        val gpsLabel = when {
                            !vm.locationPermissionGranted -> "GPS sin permiso · Toca aquí"
                            !vm.gpsEnabled -> "GPS apagado · Activar"
                            vm.hasGpsFix -> "GPS activo"
                            else -> "Buscando señal GPS…"
                        }
                        val gpsBg = if (vm.isGpsReady) {
                            Color(0xFF2E7D32).copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        }
                        val gpsFg = if (vm.isGpsReady) {
                            Color(0xFF2E7D32)
                        } else {
                            MaterialTheme.colorScheme.primary
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = gpsBg,
                            modifier = Modifier.clickable(enabled = !vm.isGpsReady) {
                                if (!vm.locationPermissionGranted) {
                                    permissionsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                                } else if (!vm.gpsEnabled) {
                                    gpsSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (vm.isGpsReady) Icons.Default.LocationOn else Icons.Default.LocationOff,
                                    contentDescription = null,
                                    tint = gpsFg,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = gpsLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = gpsFg
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            vm.clearStatusBadge()
                            onGoToHistory()
                        },
                        enabled = !vm.isUploading && !vm.isLoggingOut
                    ) {
                        BadgedBox(
                            badge = {
                                if (vm.hasStatusUpdates) {
                                    Badge(
                                        containerColor = Color(0xFFD32F2F),
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (vm.statusUpdatesCount > 9) "9+" else vm.statusUpdatesCount.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = if (vm.hasStatusUpdates) {
                                    "Ver mis reportes (hay cambios de estado)"
                                } else {
                                    "Ver mis reportes"
                                },
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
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

                // 2. CÁMARA PROPORCIONADA (altura equilibrada, nunca invasiva)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cameraHeight),
                    shape = RoundedCornerShape(18.dp),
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // 3. BOTONES DE CÁMARA
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        enabled = vm.photoPaths.isNotEmpty() && !vm.isUploading,
                        onClick = { vm.resetPhotos() },
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = if (vm.photoPaths.isEmpty()) "Limpiar" else "Limpiar (${vm.photoPaths.size})",
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        enabled = vm.cameraPermissionGranted && vm.canAddMorePhotos && !vm.isUploading,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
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
                        Text(label, color = Color.White, fontSize = 13.sp)
                    }
                }

                // 4. MINIATURAS FUERA DE LA CÁMARA (fila horizontal espaciada, máx. 3)
                if (vm.photoPaths.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(vm.photoPaths, key = { it }) { path ->
                            Box(modifier = Modifier.size(68.dp)) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = "Foto adjunta del reporte",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .clickable(enabled = !vm.isUploading) { vm.removePhoto(path) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Eliminar foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. DESCRIPCIÓN CON MICRÓFONO INTEGRADO
                OutlinedTextField(
                    value = vm.descripcion,
                    onValueChange = { vm.onDescripcionChange(it) },
                    placeholder = {
                        Text(
                            text = if (vm.isListening) "Escuchando..." else "Describe la barrera...",
                            fontSize = 14.sp,
                            color = if (vm.isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                vibrateShort(context)
                                startVoiceInput()
                            },
                            enabled = vm.audioPermissionGranted && !vm.isUploading && !vm.isListening
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Entrada de voz",
                                modifier = Modifier.alpha(micAlpha),
                                tint = if (vm.isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                    enabled = !vm.isUploading,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )

                // 6. BOTÓN PRINCIPAL DE ENVÍO
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    enabled = vm.canSubmit,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    onClick = {
                        focusManager.clearFocus()
                        vm.enviarReporte()
                    }
                ) {
                    val submitLabel = when {
                        vm.isUploading -> "Enviando..."
                        !vm.locationPermissionGranted -> "Activa permiso GPS para enviar"
                        !vm.gpsEnabled -> "Activa el GPS para enviar"
                        !vm.hasGpsFix -> "Esperando señal GPS..."
                        else -> "Enviar reporte"
                    }
                    Text(
                        text = submitLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }

        // TOAST PERSONALIZADO MINIMALISTA (flotante en la parte superior)
        AnimatedVisibility(
            visible = vm.feedback != null,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            vm.feedback?.let { feedback ->
                val accentColor = if (feedback.isError) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color(0xFF2E7D32)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (feedback.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = feedback.message,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
