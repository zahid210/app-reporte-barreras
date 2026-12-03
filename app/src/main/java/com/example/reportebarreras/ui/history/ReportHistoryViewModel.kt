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

    var isRefreshing by mutableStateOf(false)
        private set

    var hasLoadedOnce by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var hasMore by mutableStateOf(true)
        private set

    private var currentPage = 0

    fun cargarReportes(refresh: Boolean = false, forceNetwork: Boolean = false) {
        if (isInitialLoading || isLoadingMore || isRefreshing) return
        if (!refresh && !hasMore) return

        val isPullRefresh = refresh && forceNetwork && reportes.isNotEmpty()
        val isFirstPage = refresh || reportes.isEmpty()

        if (refresh && !isPullRefresh) {
            currentPage = 0
            reportes = emptyList()
            hasMore = true
        }

        viewModelScope.launch {
            when {
                isPullRefresh -> isRefreshing = true
                isFirstPage -> isInitialLoading = true
                else -> isLoadingMore = true
            }
            errorMessage = null

            val targetOffset = if (isPullRefresh) 0 else currentPage * pageSize
            repository.getReportesByCurrentUser(
                limit = pageSize,
                offset = targetOffset,
                forceRefresh = forceNetwork
            ).onSuccess { results ->
                hasMore = results.size >= pageSize
                if (isPullRefresh) {
                    reportes = results
                    currentPage = 1
                } else {
                    reportes = reportes + results
                    currentPage++
                }
            }.onFailure {
                errorMessage = "No se pudieron cargar los reportes."
            }

            isInitialLoading = false
            isRefreshing = false
            isLoadingMore = false
            hasLoadedOnce = true
        }
    }

    fun refrescarReportes() {
        cargarReportes(refresh = true, forceNetwork = true)
    }
}
