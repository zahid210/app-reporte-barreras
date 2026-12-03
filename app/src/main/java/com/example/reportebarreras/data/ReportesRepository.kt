package com.example.reportebarreras.data

interface ReportesRepository {
    suspend fun retrieveUserSession(): String?
    suspend fun logout(): Result<Unit>
    suspend fun login(email: String, password: String): Result<String>
    suspend fun signUp(email: String, password: String): Result<Unit>
    fun getCurrentUserEmail(): String?
    fun getCurrentUserId(): String?
    suspend fun uploadImage(bytes: ByteArray): Result<UploadedPhoto>
    suspend fun saveReporte(
        descripcion: String,
        latitude: Double?,
        longitude: Double?,
        evidencias: List<UploadedPhoto>
    ): Result<Long>
    suspend fun getReportesByCurrentUser(
        limit: Int = 20,
        offset: Int = 0,
        forceRefresh: Boolean = false
    ): Result<List<Reporte>>
}
