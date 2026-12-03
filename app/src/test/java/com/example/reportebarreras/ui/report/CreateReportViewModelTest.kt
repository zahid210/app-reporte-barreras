package com.example.reportebarreras.ui.report

import com.example.reportebarreras.FakeReportesRepository
import com.example.reportebarreras.MainDispatcherRule
import com.example.reportebarreras.data.NuevaEvidencia
import com.example.reportebarreras.data.SeveridadReporte
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateReportViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun CreateReportViewModel.enableGpsFix() {
        onPermissionsUpdated(location = true, camera = true, audio = true)
        onGpsStatusChanged(true)
        onCoordinatesUpdate(-12.065, -75.204)
    }

    @Test
    fun resetPhotos_preservesDescripcion() {
        val repo = FakeReportesRepository()
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )

        vm.onPhotoCaptured("/tmp/non_existent_test_photo_1.jpg")
        vm.onPhotoCaptured("/tmp/non_existent_test_photo_2.jpg")
        vm.onDescripcionChange("Rampa bloqueada en pabellón A")

        vm.resetPhotos()

        assertTrue(vm.photoPaths.isEmpty())
        assertEquals("Rampa bloqueada en pabellón A", vm.descripcion)
    }

    @Test
    fun enviarReporte_whenGpsDisabled_blocksSubmission() = runTest {
        val repo = FakeReportesRepository()
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )
        vm.onPermissionsUpdated(location = true, camera = true, audio = true)
        vm.onGpsStatusChanged(false)
        vm.onPhotoCaptured("/tmp/non_existent_test_photo.jpg")
        vm.onDescripcionChange("Vereda rota")

        assertFalse(vm.canSubmit)

        var onSuccessCalled = false
        vm.enviarReporte { onSuccessCalled = true }
        advanceUntilIdle()

        assertFalse(onSuccessCalled)
        assertEquals(0, repo.uploadCalls)
        assertEquals(0, repo.saveCalls)
        assertEquals(true, vm.feedback?.isError)
    }

    @Test
    fun enviarReporte_whenUploadFails_preservesFormAndDoesNotSave() = runTest {
        val repo = FakeReportesRepository().apply {
            uploadImageResult = Result.failure(RuntimeException("Sin red"))
        }
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )
        vm.enableGpsFix()
        vm.onPhotoCaptured("/tmp/non_existent_test_photo.jpg")
        vm.onDescripcionChange("Escalón sin rampa")

        var onSuccessCalled = false
        vm.enviarReporte { onSuccessCalled = true }
        advanceUntilIdle()

        assertFalse(onSuccessCalled)
        assertEquals(1, repo.uploadCalls)
        assertEquals(0, repo.saveCalls)
        assertEquals(1, vm.photoPaths.size)
        assertEquals("Escalón sin rampa", vm.descripcion)
        assertEquals(true, vm.feedback?.isError)
    }

    @Test
    fun enviarReporte_withMultiplePhotosAndSeveridad_clearsFormOnSuccess() = runTest {
        val repo = FakeReportesRepository()
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )
        vm.enableGpsFix()
        vm.onSeveridadSelected(SeveridadReporte.ALTA)
        vm.onPhotoCaptured("/tmp/non_existent_test_photo_1.jpg")
        vm.onPhotoCaptured("/tmp/non_existent_test_photo_2.jpg")
        vm.onDescripcionChange("Vereda rota con desnivel")

        assertTrue(vm.canSubmit)

        var onSuccessCalled = false
        vm.enviarReporte { onSuccessCalled = true }
        advanceUntilIdle()

        assertTrue(onSuccessCalled)
        assertEquals(2, repo.uploadCalls)
        assertEquals(1, repo.saveCalls)
        assertEquals(2, repo.lastSavedEvidenciasCount)
        assertEquals("Alta", repo.lastSavedSeveridad)
        assertTrue(vm.photoPaths.isEmpty())
        assertEquals("", vm.descripcion)
        assertEquals(SeveridadReporte.MEDIA, vm.severidad)
        assertEquals(false, vm.feedback?.isError)
        assertFalse(vm.isUploading)
    }

    @Test
    fun nuevaEvidenciaBulkSerialization_hasIdenticalKeysForPostgrest() {
        val list = listOf(
            NuevaEvidencia(reporteId = 1L, fotoUrl = "https://a.jpg", storagePath = "u/a.jpg", orden = 1),
            NuevaEvidencia(reporteId = 1L, fotoUrl = "https://b.jpg", storagePath = "u/b.jpg", orden = 2)
        )
        val encoded = Json.encodeToString(list)
        val elements = Json.parseToJsonElement(encoded).jsonArray

        assertEquals(2, elements.size)
        val keys0 = elements[0].jsonObject.keys
        val keys1 = elements[1].jsonObject.keys
        assertEquals(keys0, keys1)
        assertTrue(keys0.contains("orden"))
    }
}
