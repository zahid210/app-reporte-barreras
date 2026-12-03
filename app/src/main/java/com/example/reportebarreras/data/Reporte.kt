package com.example.reportebarreras.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class SeveridadReporte(val label: String) {
    BAJA("Baja"),
    MEDIA("Media"),
    ALTA("Alta")
}

@Serializable
data class ReporteEvidencia(
    val id: Long = 0,
    @SerialName("reporte_id") val reporteId: Long = 0,
    @SerialName("foto_url") val fotoUrl: String,
    @SerialName("storage_path") val storagePath: String? = null,
    val orden: Int = 1
)

@Serializable
data class Reporte(
    val id: Long,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
    val descripcion: String,
    val severidad: String = SeveridadReporte.MEDIA.label,
    val estado: String = "Pendiente",
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("reporte_evidencias") val evidencias: List<ReporteEvidencia> = emptyList()
) {
    val primaryPhotoUrl: String?
        get() = evidencias.minByOrNull { it.orden }?.fotoUrl

    val mapsUrl: String?
        get() = if (latitude != null && longitude != null) {
            "https://www.google.com/maps?q=$latitude,$longitude"
        } else {
            null
        }
}

@Serializable
data class NuevoReporte(
    @SerialName("user_id") val userId: String,
    val descripcion: String,
    val severidad: String = SeveridadReporte.MEDIA.label,
    val estado: String = "Pendiente",
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
data class NuevaEvidencia(
    @SerialName("reporte_id") val reporteId: Long,
    @SerialName("foto_url") val fotoUrl: String,
    @SerialName("storage_path") val storagePath: String? = null,
    val orden: Int = 1
)

@Serializable
internal data class ReporteIdResponse(
    val id: Long
)

data class UploadedPhoto(
    val publicUrl: String,
    val storagePath: String
)
