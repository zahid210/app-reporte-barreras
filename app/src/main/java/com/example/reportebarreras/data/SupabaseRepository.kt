package com.example.reportebarreras.data

import android.util.Log
import com.example.reportebarreras.BuildConfig
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.util.UUID

object SupabaseRepository : ReportesRepository {

    private const val TAG = "SupabaseRepository"
    private const val BUCKET_REPORTES = "reportes"
    private const val TABLE_REPORTES = "reportes"

    private val client get() = SupabaseClient.client

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    private fun logError(message: String, error: Throwable) {
        if (BuildConfig.DEBUG) Log.e(TAG, message, error)
    }

    override suspend fun retrieveUserSession(): String? {
        return try {
            client.auth.awaitInitialization()
            client.auth.currentUserOrNull()?.email
        } catch (e: Exception) {
            logError("No se pudo recuperar la sesión", e)
            null
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            client.auth.signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            logError("Error al cerrar sesión", e)
            Result.failure(e)
        }
    }

    override suspend fun login(email: String, password: String): Result<String> {
        return try {
            val cleanEmail = email.trim().lowercase()
            client.auth.signInWith(Email) {
                this.email = cleanEmail
                this.password = password.trim()
            }
            val verifiedEmail = getCurrentUserEmail() ?: cleanEmail
            Result.success(verifiedEmail)
        } catch (e: Exception) {
            logError("Error en login", e)
            Result.failure(e)
        }
    }

    override suspend fun signUp(email: String, password: String): Result<Unit> {
        return try {
            client.auth.signUpWith(Email) {
                this.email = email.trim().lowercase()
                this.password = password.trim()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            logError("Error en registro", e)
            Result.failure(e)
        }
    }

    override fun getCurrentUserEmail(): String? {
        return client.auth.currentSessionOrNull()?.user?.email
    }

    override suspend fun uploadImage(bytes: ByteArray): Result<String> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("La imagen capturada está vacía"))
        }
        return try {
            val fileName = "reporte_${UUID.randomUUID()}.jpg"
            val bucket = client.storage.from(BUCKET_REPORTES)
            bucket.upload(path = fileName, data = bytes)
            val publicUrl = bucket.publicUrl(fileName)
            if (publicUrl.isBlank()) {
                Result.failure(IllegalStateException("No se obtuvo la URL pública de la imagen"))
            } else {
                logDebug("Imagen subida correctamente")
                Result.success(publicUrl)
            }
        } catch (e: Exception) {
            logError("Error al subir imagen a Storage", e)
            Result.failure(e)
        }
    }

    override suspend fun saveReporte(
        userEmail: String,
        descripcion: String,
        fotoUrl: String,
        latitude: Double?,
        longitude: Double?,
        mapsUrl: String?
    ): Result<Unit> {
        if (fotoUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("La URL de la foto es obligatoria"))
        }
        return try {
            val nuevoReporte = NuevoReporte(
                userEmail = userEmail,
                descripcion = descripcion.trim(),
                fotoUrl = fotoUrl,
                latitude = latitude,
                longitude = longitude,
                mapsUrl = mapsUrl
            )
            client.postgrest[TABLE_REPORTES].insert(nuevoReporte)
            logDebug("Reporte insertado correctamente")
            Result.success(Unit)
        } catch (e: Exception) {
            logError("Error al guardar reporte", e)
            Result.failure(e)
        }
    }

    override suspend fun getReportesByUser(
        email: String,
        limit: Int,
        offset: Int
    ): Result<List<Reporte>> {
        return try {
            val reportes = client.from(TABLE_REPORTES)
                .select {
                    filter {
                        eq("user_email", email)
                    }
                    order("created_at", order = Order.DESCENDING)
                    range(offset.toLong(), (offset + limit - 1).toLong())
                }.decodeList<Reporte>()
            Result.success(reportes)
        } catch (e: Exception) {
            logError("Error al obtener reportes", e)
            Result.failure(e)
        }
    }
}
