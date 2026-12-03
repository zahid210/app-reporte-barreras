package com.example.reportebarreras.data

import android.util.Log
import com.example.reportebarreras.BuildConfig
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.util.UUID

object SupabaseRepository : ReportesRepository {

    private const val TAG = "SupabaseRepository"
    private const val BUCKET_REPORTES = "reportes"
    private const val TABLE_REPORTES = "reportes"
    private const val TABLE_EVIDENCIAS = "reporte_evidencias"
    private const val CACHE_TTL_MS = 45_000L

    private val client get() = SupabaseClient.client

    @Volatile
    private var cachedUserId: String? = null
    @Volatile
    private var cachedFirstPage: List<Reporte>? = null
    @Volatile
    private var cachedLimit: Int = 0
    @Volatile
    private var cachedAtMs: Long = 0L

    private fun invalidateCache() {
        cachedUserId = null
        cachedFirstPage = null
        cachedLimit = 0
        cachedAtMs = 0L
    }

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
            invalidateCache()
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

    override fun getCurrentUserId(): String? {
        return client.auth.currentSessionOrNull()?.user?.id
            ?: client.auth.currentUserOrNull()?.id
    }

    override suspend fun uploadImage(bytes: ByteArray): Result<UploadedPhoto> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("La imagen capturada está vacía"))
        }
        return try {
            val userId = getCurrentUserId() ?: "anon"
            val storagePath = "$userId/reporte_${UUID.randomUUID()}.jpg"
            val bucket = client.storage.from(BUCKET_REPORTES)
            bucket.upload(path = storagePath, data = bytes)
            val publicUrl = bucket.publicUrl(storagePath)
            if (publicUrl.isBlank()) {
                Result.failure(IllegalStateException("No se obtuvo la URL pública de la imagen"))
            } else {
                logDebug("Imagen subida correctamente: $storagePath")
                Result.success(UploadedPhoto(publicUrl = publicUrl, storagePath = storagePath))
            }
        } catch (e: Exception) {
            logError("Error al subir imagen a Storage", e)
            Result.failure(e)
        }
    }

    override suspend fun saveReporte(
        descripcion: String,
        latitude: Double?,
        longitude: Double?,
        evidencias: List<UploadedPhoto>
    ): Result<Long> {
        val userId = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("Sesión no activa. Inicia sesión nuevamente."))
        if (evidencias.isEmpty()) {
            return Result.failure(IllegalArgumentException("Debes adjuntar al menos una foto"))
        }

        return try {
            val nuevoReporte = NuevoReporte(
                userId = userId,
                descripcion = descripcion.trim(),
                estado = "Pendiente",
                latitude = latitude,
                longitude = longitude
            )

            val inserted = client.postgrest[TABLE_REPORTES]
                .insert(nuevoReporte) {
                    select(Columns.raw("id"))
                }.decodeSingle<ReporteIdResponse>()

            val rowsEvidencias = evidencias.mapIndexed { index, photo ->
                NuevaEvidencia(
                    reporteId = inserted.id,
                    fotoUrl = photo.publicUrl,
                    storagePath = photo.storagePath,
                    orden = index + 1
                )
            }
            client.postgrest[TABLE_EVIDENCIAS].insert(rowsEvidencias)
            invalidateCache()

            logDebug("Reporte guardado con ${rowsEvidencias.size} evidencia(s)")
            Result.success(inserted.id)
        } catch (e: Exception) {
            logError("Error al guardar reporte", e)
            Result.failure(e)
        }
    }

    override suspend fun getReportesByCurrentUser(
        limit: Int,
        offset: Int,
        forceRefresh: Boolean
    ): Result<List<Reporte>> {
        val userId = getCurrentUserId()
            ?: return Result.failure(IllegalStateException("Sesión no activa"))

        val now = System.currentTimeMillis()
        if (!forceRefresh &&
            offset == 0 &&
            cachedUserId == userId &&
            cachedLimit == limit &&
            cachedFirstPage != null &&
            (now - cachedAtMs) < CACHE_TTL_MS
        ) {
            return Result.success(cachedFirstPage!!)
        }

        return try {
            val columns = Columns.raw(
                "id, created_at, updated_at, descripcion, estado, latitude, longitude, " +
                    "reporte_evidencias(id, reporte_id, foto_url, storage_path, orden)"
            )
            val reportes = client.from(TABLE_REPORTES)
                .select(columns) {
                    filter {
                        eq("user_id", userId)
                    }
                    order("created_at", order = Order.DESCENDING)
                    range(offset.toLong(), (offset + limit - 1).toLong())
                }.decodeList<Reporte>()

            if (offset == 0) {
                cachedUserId = userId
                cachedFirstPage = reportes
                cachedLimit = limit
                cachedAtMs = System.currentTimeMillis()
            }

            Result.success(reportes)
        } catch (e: Exception) {
            logError("Error al obtener reportes", e)
            Result.failure(e)
        }
    }
}
