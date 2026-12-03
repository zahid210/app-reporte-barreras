package com.example.reportebarreras

import com.example.reportebarreras.data.Reporte
import com.example.reportebarreras.data.ReportesRepository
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
    var sessionEmail: String? = null
    var loginResult: Result<String> = Result.success("user@uncp.edu.pe")
    var signUpResult: Result<Unit> = Result.success(Unit)
    var logoutResult: Result<Unit> = Result.success(Unit)
    var uploadImageResult: Result<String> = Result.success("https://example.supabase.co/storage/v1/object/public/reportes/test.jpg")
    var saveReporteResult: Result<Unit> = Result.success(Unit)
    var getReportesHandler: (email: String, limit: Int, offset: Int) -> Result<List<Reporte>> = { _, _, _ ->
        Result.success(emptyList())
    }

    var saveCalls = 0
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

    override suspend fun uploadImage(bytes: ByteArray): Result<String> {
        uploadCalls++
        return uploadImageResult
    }

    override suspend fun saveReporte(
        userEmail: String,
        descripcion: String,
        fotoUrl: String,
        latitude: Double?,
        longitude: Double?,
        mapsUrl: String?
    ): Result<Unit> {
        saveCalls++
        return saveReporteResult
    }

    override suspend fun getReportesByUser(
        email: String,
        limit: Int,
        offset: Int
    ): Result<List<Reporte>> {
        getReportesCalls++
        return getReportesHandler(email, limit, offset)
    }
}
