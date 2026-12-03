package com.example.reportebarreras.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Reporte(
    val id: Long,
    @SerialName("created_at") val createdAt: String,
    val descripcion: String? = null,
    @SerialName("foto_url") val fotoUrl: String? = null,
    val estado: String = "Pendiente",
    @SerialName("maps_url") val mapsUrl: String? = null
)

@Serializable
data class NuevoReporte(
    @SerialName("user_email") val userEmail: String,
    val descripcion: String,
    @SerialName("foto_url") val fotoUrl: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("maps_url") val mapsUrl: String? = null
)
