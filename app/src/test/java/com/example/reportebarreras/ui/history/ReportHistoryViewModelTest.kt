package com.example.reportebarreras.ui.history

import com.example.reportebarreras.FakeReportesRepository
import com.example.reportebarreras.MainDispatcherRule
import com.example.reportebarreras.data.Reporte
import com.example.reportebarreras.data.ReporteEvidencia
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ReportHistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun sampleReporte(id: Long) = Reporte(
        id = id,
        createdAt = "2026-12-03T15:30:00+00:00",
        descripcion = "Barrera $id",
        severidad = "Alta",
        estado = "Pendiente",
        latitude = -12.065,
        longitude = -75.204,
        evidencias = listOf(
            ReporteEvidencia(id = 2L, reporteId = id, fotoUrl = "https://example.com/${id}_2.jpg", orden = 2),
            ReporteEvidencia(id = 1L, reporteId = id, fotoUrl = "https://example.com/${id}_1.jpg", orden = 1)
        )
    )

    @Test
    fun cargarReportes_paginatesCorrectlyAndStopsWhenPartialPageReturned() = runTest {
        val repo = FakeReportesRepository().apply {
            getReportesHandler = { _, offset ->
                when (offset) {
                    0 -> Result.success(listOf(sampleReporte(1), sampleReporte(2)))
                    2 -> Result.success(listOf(sampleReporte(3)))
                    else -> Result.success(emptyList())
                }
            }
        }
        val vm = ReportHistoryViewModel(repository = repo, pageSize = 2)

        vm.cargarReportes(refresh = true)
        advanceUntilIdle()

        assertEquals(2, vm.reportes.size)
        assertTrue(vm.hasMore)
        assertFalse(vm.isInitialLoading)
        assertFalse(vm.isLoadingMore)

        vm.cargarReportes()
        advanceUntilIdle()

        assertEquals(3, vm.reportes.size)
        assertFalse(vm.hasMore)

        vm.cargarReportes()
        advanceUntilIdle()
        assertEquals(2, repo.getReportesCalls)
    }

    @Test
    fun cargarReportes_onFailure_setsErrorMessage() = runTest {
        val repo = FakeReportesRepository().apply {
            getReportesHandler = { _, _ -> Result.failure(RuntimeException("Timeout")) }
        }
        val vm = ReportHistoryViewModel(repository = repo, pageSize = 20)

        vm.cargarReportes(refresh = true)
        advanceUntilIdle()

        assertTrue(vm.reportes.isEmpty())
        assertNotNull(vm.errorMessage)
        assertFalse(vm.isInitialLoading)
    }

    @Test
    fun reporteDerivedProperties_returnPrimaryPhotoAndMapsUrl() {
        val reporte = sampleReporte(10L)
        assertEquals("https://example.com/10_1.jpg", reporte.primaryPhotoUrl)
        assertEquals("https://www.google.com/maps?q=-12.065,-75.204", reporte.mapsUrl)
        assertTrue(isValidMapsUrl(reporte.mapsUrl))
    }

    @Test
    fun isValidMapsUrl_acceptsGoogleMapsHttpsOnly() {
        assertTrue(isValidMapsUrl("https://www.google.com/maps?q=-12.065,-75.204"))
        assertTrue(isValidMapsUrl("https://maps.google.com/?q=-12.065,-75.204"))

        assertFalse(isValidMapsUrl(null))
        assertFalse(isValidMapsUrl(""))
        assertFalse(isValidMapsUrl("http://www.google.com/maps?q=0,0"))
        assertFalse(isValidMapsUrl("tel:911"))
        assertFalse(isValidMapsUrl("https://evil.example.com/maps"))
    }

    @Test
    fun formatReporteDate_convertsUtcToTargetTimeZone() {
        val limaTz = TimeZone.getTimeZone("GMT-5")
        val formatted = formatReporteDate("2026-12-03T15:30:00.123456+00:00", targetTimeZone = limaTz)

        assertTrue("Expected 10:30 in GMT-5, got: $formatted", formatted.contains("10:30"))
        assertTrue("Expected 2026 in formatted date, got: $formatted", formatted.contains("2026"))
    }
}
