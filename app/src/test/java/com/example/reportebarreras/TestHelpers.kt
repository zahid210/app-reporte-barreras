package com.example.reportebarreras

import com.example.reportebarreras.data.Reporte
import com.example.reportebarreras.data.ReportesRepository
import com.example.reportebarreras.data.UploadedPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeReportesRepository : ReportesRepository {
    var sessionEmail: String? = "user@uncp.edu.pe"
    var sessionUserId: String? = "00000000-0000-0000-0000-000000000001"
    var loginResult: Result<String> = Result.success("user@uncp.edu.pe")
    var signUpResult: Result<Unit> = Result.success(Unit)
    var logoutResult: Result<Unit> = Result.success(Unit)
    var uploadImageResult: Result<UploadedPhoto> = Result.success(
        UploadedPhoto(
            publicUrl = "https://example.supabase.co/storage/v1/object/public/reportes/test.jpg",
            storagePath = "user-1/test.jpg"
        )
    )
    var saveReporteResult: Result<Long> = Result.success(42L)
    var getReportesHandler: (limit: Int, offset: Int) -> Result<List<Reporte>> = { _, _ ->
        Result.success(emptyList())
    }

    var saveCalls = 0
    var lastSavedEvidenciasCount = 0
    var lastSavedSeveridad: String? = null
    var uploadCalls = 0
    var logoutCalls = 0
    var getReportesCalls = 0

    override suspend fun retrieveUserSession(): String? = sessionEmail
    override suspend fun logout(): Result<Unit> {
        logoutCalls++
        return logoutResult
    }

    override suspend fun login(email: String, password: String): Result<String> = loginResult
    override suspend fun signUp(email: String, password: String): Result<Unit> = signUpResult
    override fun getCurrentUserEmail(): String? = sessionEmail
    override fun getCurrentUserId(): String? = sessionUserId

    override suspend fun uploadImage(bytes: ByteArray): Result<UploadedPhoto> {
        uploadCalls++
        return uploadImageResult
    }

    override suspend fun saveReporte(
        descripcion: String,
        severidad: String,
        latitude: Double?,
        longitude: Double?,
        evidencias: List<UploadedPhoto>
    ): Result<Long> {
        saveCalls++
        lastSavedSeveridad = severidad
        lastSavedEvidenciasCount = evidencias.size
        return saveReporteResult
    }

    override suspend fun getReportesByCurrentUser(
        limit: Int,
        offset: Int
    ): Result<List<Reporte>> {
        getReportesCalls++
        return getReportesHandler(limit, offset)
    }
}
