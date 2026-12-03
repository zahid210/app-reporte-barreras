package com.example.reportebarreras.ui.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.reportebarreras.data.ReportesRepository
import com.example.reportebarreras.data.SupabaseRepository
import kotlinx.coroutines.launch

class LoginViewModel(
    private val repository: ReportesRepository = SupabaseRepository
) : ViewModel() {

    var user by mutableStateOf("")
        private set

    var pass by mutableStateOf("")
        private set

    var errorMessage by mutableStateOf("")
        private set

    var isStatusError by mutableStateOf(true)
        private set

    var isLoading by mutableStateOf(false)
        private set

    fun onUserChange(newValue: String) {
        user = newValue
        if (errorMessage.isNotEmpty()) errorMessage = ""
    }

    fun onPassChange(newValue: String) {
        pass = newValue
        if (errorMessage.isNotEmpty()) errorMessage = ""
    }

    fun login(onLoginSuccess: (String) -> Unit) {
        if (isLoading) return
        if (user.isBlank() || pass.isBlank()) {
            isStatusError = true
            errorMessage = "Por favor, ingresa email y contraseña"
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = ""

            val emailClean = user.trim().lowercase()
            repository.login(emailClean, pass)
                .onSuccess { verifiedEmail ->
                    onLoginSuccess(verifiedEmail)
                }
                .onFailure {
                    isStatusError = true
                    errorMessage = "Error al iniciar sesión. Verifica tus datos o conexión."
                }
            isLoading = false
        }
    }

    fun register() {
        if (isLoading) return
        if (user.isBlank() || pass.isBlank()) {
            isStatusError = true
            errorMessage = "Ingresa datos para el registro"
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = ""

            repository.signUp(user.trim().lowercase(), pass)
                .onSuccess {
                    isStatusError = false
                    errorMessage = "Registro exitoso. Revisa tu correo si requiere confirmación o inicia sesión."
                }
                .onFailure {
                    isStatusError = true
                    errorMessage = "Error en el registro. Verifica tus datos o si el usuario ya existe."
                }
            isLoading = false
        }
    }
}
