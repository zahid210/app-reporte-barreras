package com.example.reportebarreras.ui.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.reportebarreras.data.Reporte
import com.example.reportebarreras.data.ReportesRepository
import com.example.reportebarreras.data.SupabaseRepository
import kotlinx.coroutines.launch

class ReportHistoryViewModel(
    private val repository: ReportesRepository = SupabaseRepository,
    private val pageSize: Int = 20
) : ViewModel() {

    var reportes by mutableStateOf<List<Reporte>>(emptyList())
        private set

    var isInitialLoading by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var hasMore by mutableStateOf(true)
        private set

    private var currentPage = 0
    private var loadedEmail: String? = null

    fun cargarReportes(userEmail: String, refresh: Boolean = false) {
        if (isInitialLoading || isLoadingMore) return
        if (!refresh && loadedEmail == userEmail && !hasMore) return

        val isFirstPage = refresh || loadedEmail != userEmail || reportes.isEmpty()
        if (refresh || loadedEmail != userEmail) {
            currentPage = 0
            reportes = emptyList()
            hasMore = true
            loadedEmail = userEmail
        }

        viewModelScope.launch {
            if (isFirstPage) {
                isInitialLoading = true
            } else {
                isLoadingMore = true
            }
            errorMessage = null

            repository.getReportesByUser(
                email = userEmail,
                limit = pageSize,
                offset = currentPage * pageSize
            ).onSuccess { results ->
                if (results.size < pageSize) hasMore = false
                reportes = reportes + results
                currentPage++
            }.onFailure {
                errorMessage = "No se pudieron cargar los reportes."
            }

            isInitialLoading = false
            isLoadingMore = false
        }
    }
}
