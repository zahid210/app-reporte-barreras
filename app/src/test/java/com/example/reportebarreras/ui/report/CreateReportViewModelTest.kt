package com.example.reportebarreras.ui.report

import com.example.reportebarreras.FakeReportesRepository
import com.example.reportebarreras.MainDispatcherRule
import com.example.reportebarreras.data.SeveridadReporte
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateReportViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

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
    fun enviarReporte_whenUploadFails_preservesFormAndDoesNotSave() = runTest {
        val repo = FakeReportesRepository().apply {
            uploadImageResult = Result.failure(RuntimeException("Sin red"))
        }
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )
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

        vm.onSeveridadSelected(SeveridadReporte.ALTA)
        vm.onPhotoCaptured("/tmp/non_existent_test_photo_1.jpg")
        vm.onPhotoCaptured("/tmp/non_existent_test_photo_2.jpg")
        vm.onDescripcionChange("Vereda rota con desnivel")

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
}
