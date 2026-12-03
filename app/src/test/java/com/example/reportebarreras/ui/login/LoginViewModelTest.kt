package com.example.reportebarreras.ui.login

import com.example.reportebarreras.FakeReportesRepository
import com.example.reportebarreras.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loginWithBlankFields_setsValidationError() {
        val repo = FakeReportesRepository()
        val vm = LoginViewModel(repo)
        var navigatedEmail: String? = null

        vm.login { navigatedEmail = it }

        assertNull(navigatedEmail)
        assertTrue(vm.errorMessage.isNotBlank())
        assertTrue(vm.isStatusError)
    }

    @Test
    fun loginSuccess_invokesCallbackWithVerifiedEmail() = runTest {
        val repo = FakeReportesRepository().apply {
            loginResult = Result.success("usuario@uncp.edu.pe")
        }
        val vm = LoginViewModel(repo)
        vm.onUserChange("USUARIO@uncp.edu.pe")
        vm.onPassChange("secreto123")

        var navigatedEmail: String? = null
        vm.login { navigatedEmail = it }
        advanceUntilIdle()

        assertEquals("usuario@uncp.edu.pe", navigatedEmail)
        assertFalse(vm.isLoading)
        assertEquals("", vm.errorMessage)
    }

    @Test
    fun loginFailure_setsErrorMessage() = runTest {
        val repo = FakeReportesRepository().apply {
            loginResult = Result.failure(RuntimeException("Invalid credentials"))
        }
        val vm = LoginViewModel(repo)
        vm.onUserChange("usuario@uncp.edu.pe")
        vm.onPassChange("wrong")

        var called = false
        vm.login { called = true }
        advanceUntilIdle()

        assertFalse(called)
        assertTrue(vm.isStatusError)
        assertTrue(vm.errorMessage.isNotBlank())
    }

    @Test
    fun registerSuccess_showsNonErrorMessage() = runTest {
        val repo = FakeReportesRepository().apply {
            signUpResult = Result.success(Unit)
        }
        val vm = LoginViewModel(repo)
        vm.onUserChange("nuevo@uncp.edu.pe")
        vm.onPassChange("secreto123")

        vm.register()
        advanceUntilIdle()

        assertFalse(vm.isStatusError)
        assertTrue(vm.errorMessage.contains("Registro exitoso"))
    }
}
