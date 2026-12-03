package com.example.reportebarreras.ui.report

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.reportebarreras.data.Reporte
import com.example.reportebarreras.data.ReportesRepository
import com.example.reportebarreras.data.SupabaseRepository
import com.example.reportebarreras.data.UploadedPhoto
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

    companion object {
        const val MAX_PHOTOS = 3
    }

    var photoPaths by mutableStateOf<List<String>>(emptyList())
        private set

    var descripcion by mutableStateOf("")
        private set

    var isUploading by mutableStateOf(false)
        private set

    var isLoggingOut by mutableStateOf(false)
        private set

    var isListening by mutableStateOf(false)
        private set

    var currentLatitude by mutableStateOf<Double?>(null)
        private set

    var currentLongitude by mutableStateOf<Double?>(null)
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

    var statusUpdatesCount by mutableStateOf(0)
        private set

    val hasStatusUpdates: Boolean
        get() = statusUpdatesCount > 0

    val canAddMorePhotos: Boolean
        get() = photoPaths.size < MAX_PHOTOS

    val hasGpsFix: Boolean
        get() = currentLatitude != null && currentLongitude != null

    val isGpsReady: Boolean
        get() = locationPermissionGranted && gpsEnabled && hasGpsFix

    val canSubmit: Boolean
        get() = photoPaths.isNotEmpty() &&
            descripcion.isNotBlank() &&
            isGpsReady &&
            !isUploading &&
            !isLoggingOut

    fun onDescripcionChange(newValue: String) {
        descripcion = newValue
    }

    fun appendVoiceText(text: String) {
        if (text.isBlank()) return
        descripcion = if (descripcion.isBlank()) text.trim() else "$descripcion\n${text.trim()}"
    }

    fun onPhotoCaptured(path: String) {
        if (photoPaths.size >= MAX_PHOTOS) {
            deleteTempFile(path)
            showFeedback("Máximo $MAX_PHOTOS fotos por reporte.", isError = true)
            return
        }
        photoPaths = photoPaths + path
    }

    fun removePhoto(path: String) {
        deleteTempFile(path)
        photoPaths = photoPaths.filterNot { it == path }
    }

    fun resetPhotos() {
        photoPaths.forEach { deleteTempFile(it) }
        photoPaths = emptyList()
    }

    fun onLocationUpdate(location: Location?) {
        onCoordinatesUpdate(location?.latitude, location?.longitude)
    }

    fun onCoordinatesUpdate(latitude: Double?, longitude: Double?) {
        currentLatitude = latitude
        currentLongitude = longitude
    }

    fun onGpsStatusChanged(enabled: Boolean) {
        gpsEnabled = enabled
        if (!enabled) {
            currentLatitude = null
            currentLongitude = null
        }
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

    fun checkStatusUpdates(countChanges: (userId: String, reportes: List<Reporte>) -> Int) {
        val userId = repository.getCurrentUserId() ?: return
        viewModelScope.launch {
            repository.getReportesByCurrentUser(limit = 50, offset = 0, forceRefresh = true)
                .onSuccess { list ->
                    statusUpdatesCount = countChanges(userId, list)
                }
        }
    }

    fun clearStatusBadge() {
        statusUpdatesCount = 0
    }

    private fun clearForm() {
        photoPaths.forEach { deleteTempFile(it) }
        photoPaths = emptyList()
        descripcion = ""
    }

    private fun deleteTempFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun enviarReporte(onSuccess: () -> Unit = {}) {
        val currentPhotos = photoPaths
        if (isUploading || currentPhotos.isEmpty() || descripcion.isBlank()) return
        if (!locationPermissionGranted) {
            showFeedback("Otorga el permiso de ubicación para enviar el reporte.", isError = true)
            return
        }
        val lat = currentLatitude
        val lng = currentLongitude
        if (!gpsEnabled || lat == null || lng == null) {
            showFeedback("Activa el GPS y espera a obtener tu ubicación para enviar el reporte.", isError = true)
            return
        }

        viewModelScope.launch {
            isUploading = true
            try {
                val uploadedEvidencias = mutableListOf<UploadedPhoto>()

                for (path in currentPhotos) {
                    val imageBytes = withContext(ioDispatcher) {
                        imageCompressor(path)
                    }
                    val uploadResult = repository.uploadImage(imageBytes)
                    val uploaded = uploadResult.getOrElse {
                        showFeedback(
                            "No se pudo subir la foto (${uploadedEvidencias.size + 1}/${currentPhotos.size}). Verifica tu conexión.",
                            isError = true
                        )
                        return@launch
                    }
                    uploadedEvidencias += uploaded
                }

                val saveResult = repository.saveReporte(
                    descripcion = descripcion,
                    latitude = lat,
                    longitude = lng,
                    evidencias = uploadedEvidencias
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
        photoPaths.forEach { deleteTempFile(it) }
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
