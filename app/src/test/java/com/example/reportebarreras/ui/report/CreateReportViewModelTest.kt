package com.example.reportebarreras.ui.report

import com.example.reportebarreras.FakeReportesRepository
import com.example.reportebarreras.MainDispatcherRule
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
    fun resetPhoto_preservesDescripcion() {
        val repo = FakeReportesRepository()
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )

        vm.onPhotoCaptured("/tmp/non_existent_test_photo.jpg")
        vm.onDescripcionChange("Rampa bloqueada en pabellón A")

        vm.resetPhoto()

        assertNull(vm.photoPath)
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
        vm.enviarReporte("user@uncp.edu.pe") { onSuccessCalled = true }
        advanceUntilIdle()

        assertFalse(onSuccessCalled)
        assertEquals(1, repo.uploadCalls)
        assertEquals(0, repo.saveCalls)
        assertNotNull(vm.photoPath)
        assertEquals("Escalón sin rampa", vm.descripcion)
        assertEquals(true, vm.feedback?.isError)
    }

    @Test
    fun enviarReporte_whenSuccess_clearsFormAndShowsSuccessFeedback() = runTest {
        val repo = FakeReportesRepository()
        val vm = CreateReportViewModel(
            repository = repo,
            ioDispatcher = mainDispatcherRule.dispatcher,
            imageCompressor = { byteArrayOf(1, 2, 3) }
        )
        vm.onPhotoCaptured("/tmp/non_existent_test_photo.jpg")
        vm.onDescripcionChange("Vereda rota")

        var onSuccessCalled = false
        vm.enviarReporte("user@uncp.edu.pe") { onSuccessCalled = true }
        advanceUntilIdle()

        assertTrue(onSuccessCalled)
        assertEquals(1, repo.uploadCalls)
        assertEquals(1, repo.saveCalls)
        assertNull(vm.photoPath)
        assertEquals("", vm.descripcion)
        assertEquals(false, vm.feedback?.isError)
        assertFalse(vm.isUploading)
    }
}
