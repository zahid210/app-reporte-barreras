package com.example.reportebarreras.ui.report

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.reportebarreras.data.ReportesRepository
import com.example.reportebarreras.data.SupabaseRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class UiFeedback(
    val message: String,
    val isError: Boolean
)

class CreateReportViewModel(
    private val repository: ReportesRepository = SupabaseRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val imageCompressor: (String) -> ByteArray = ::compressImageForUpload
) : ViewModel() {

    var photoPath by mutableStateOf<String?>(null)
        private set

    var descripcion by mutableStateOf("")
        private set

    var isUploading by mutableStateOf(false)
        private set

    var isLoggingOut by mutableStateOf(false)
        private set

    var isListening by mutableStateOf(false)
        private set

    var currentLocation by mutableStateOf<Location?>(null)
        private set

    var gpsEnabled by mutableStateOf(false)
        private set

    var locationPermissionGranted by mutableStateOf(false)
        private set

    var cameraPermissionGranted by mutableStateOf(false)
        private set

    var audioPermissionGranted by mutableStateOf(false)
        private set

    var feedback by mutableStateOf<UiFeedback?>(null)
        private set

    fun onDescripcionChange(newValue: String) {
        descripcion = newValue
    }

    fun appendVoiceText(text: String) {
        if (text.isBlank()) return
        descripcion = if (descripcion.isBlank()) text.trim() else "$descripcion\n${text.trim()}"
    }

    fun onPhotoCaptured(path: String) {
        deleteTempFile(photoPath)
        photoPath = path
    }

    fun onLocationUpdate(location: Location?) {
        currentLocation = location
    }

    fun onGpsStatusChanged(enabled: Boolean) {
        gpsEnabled = enabled
        if (!enabled) currentLocation = null
    }

    fun onPermissionsUpdated(location: Boolean, camera: Boolean, audio: Boolean) {
        locationPermissionGranted = location
        cameraPermissionGranted = camera
        audioPermissionGranted = audio
    }

    fun onListeningChanged(listening: Boolean) {
        isListening = listening
    }

    fun showFeedback(message: String, isError: Boolean) {
        feedback = UiFeedback(message = message, isError = isError)
    }

    fun clearFeedback() {
        feedback = null
    }

    fun resetPhoto() {
        deleteTempFile(photoPath)
        photoPath = null
    }

    private fun clearForm() {
        deleteTempFile(photoPath)
        photoPath = null
        descripcion = ""
    }

    private fun deleteTempFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun enviarReporte(userEmail: String, onSuccess: () -> Unit = {}) {
        val currentPath = photoPath ?: return
        if (isUploading || descripcion.isBlank()) return

        viewModelScope.launch {
            isUploading = true
            try {
                val imageBytes = withContext(ioDispatcher) {
                    imageCompressor(currentPath)
                }

                val uploadResult = repository.uploadImage(imageBytes)
                val fotoUrl = uploadResult.getOrElse {
                    showFeedback("No se pudo subir la foto. Verifica tu conexión e intenta de nuevo.", isError = true)
                    return@launch
                }

                val mapsUrl = currentLocation?.let {
                    "https://www.google.com/maps?q=${it.latitude},${it.longitude}"
                }

                val saveResult = repository.saveReporte(
                    userEmail = userEmail,
                    descripcion = descripcion,
                    fotoUrl = fotoUrl,
                    latitude = currentLocation?.latitude,
                    longitude = currentLocation?.longitude,
                    mapsUrl = mapsUrl
                )

                saveResult
                    .onSuccess {
                        clearForm()
                        showFeedback("Reporte enviado correctamente.", isError = false)
                        onSuccess()
                    }
                    .onFailure {
                        showFeedback("No se pudo guardar el reporte. Intenta de nuevo.", isError = true)
                    }
            } catch (_: Exception) {
                showFeedback("Ocurrió un error inesperado al enviar el reporte.", isError = true)
            } finally {
                isUploading = false
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        if (isLoggingOut || isUploading) return
        viewModelScope.launch {
            isLoggingOut = true
            try {
                repository.logout()
                clearForm()
                onLoggedOut()
            } finally {
                isLoggingOut = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        deleteTempFile(photoPath)
    }
}

private fun compressImageForUpload(path: String, maxDimension: Int = 1600): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return File(path).readBytes()
    }

    val largestSide = max(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (largestSide / sampleSize > maxDimension) {
        sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = BitmapFactory.decodeFile(path, decodeOpts) ?: return File(path).readBytes()

    return try {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        stream.toByteArray()
    } finally {
        bitmap.recycle()
    }
}
