package com.example.reportebarreras.data

interface ReportesRepository {
    suspend fun retrieveUserSession(): String?
    suspend fun logout(): Result<Unit>
    suspend fun login(email: String, password: String): Result<String>
    suspend fun signUp(email: String, password: String): Result<Unit>
    fun getCurrentUserEmail(): String?
    suspend fun uploadImage(bytes: ByteArray): Result<String>
    suspend fun saveReporte(
        userEmail: String,
        descripcion: String,
        fotoUrl: String,
        latitude: Double?,
        longitude: Double?,
        mapsUrl: String?
    ): Result<Unit>
    suspend fun getReportesByUser(
        email: String,
        limit: Int = 20,
        offset: Int = 0
    ): Result<List<Reporte>>
}
