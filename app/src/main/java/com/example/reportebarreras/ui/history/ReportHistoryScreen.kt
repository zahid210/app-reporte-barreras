package com.example.reportebarreras.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reportebarreras.data.ReportStatusTracker
import com.example.reportebarreras.data.SupabaseRepository

object ReportHistoryRoute {
    const val ROUTE = "history"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportHistoryScreen(
    onBack: () -> Unit,
    vm: ReportHistoryViewModel = viewModel()
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        vm.cargarReportes(refresh = true)
    }

    // Marcar estados actuales como vistos para limpiar el badge
    LaunchedEffect(vm.reportes) {
        val userId = SupabaseRepository.getCurrentUserId()
        if (userId != null && vm.reportes.isNotEmpty()) {
            ReportStatusTracker.markAllSeen(context, userId, vm.reportes)
        }
    }

    val shouldLoadMore = remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            totalItems > 0 &&
                lastVisibleItem >= totalItems - 3 &&
                vm.hasMore &&
                !vm.isInitialLoading &&
                !vm.isLoadingMore
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value) {
            vm.cargarReportes()
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Mis Reportes",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = vm.isRefreshing,
            onRefresh = { vm.refrescarReportes() },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            when {
                (vm.isInitialLoading || !vm.hasLoadedOnce) && vm.reportes.isEmpty() -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "Cargando reportes..." },
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                        userScrollEnabled = false
                    ) {
                        items(5) {
                            ReporteCardSkeleton()
                        }
                    }
                }

                vm.errorMessage != null && vm.reportes.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .semantics { contentDescription = vm.errorMessage ?: "Error" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = vm.errorMessage ?: "Error al cargar reportes.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = { vm.cargarReportes(refresh = true, forceNetwork = true) },
                            shape = MaterialTheme.shapes.large
                        ) {
                            Text("Reintentar")
                        }
                    }
                }

                vm.reportes.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Sin reportes todavía",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Tus reportes enviados aparecerán aquí.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
                    ) {
                        items(
                            items = vm.reportes,
                            key = { it.id }
                        ) { reporte ->
                            ReporteCard(reporte = reporte)
                        }

                        if (vm.isLoadingMore) {
                            item(key = "loading_more_skeleton") {
                                ReporteCardSkeleton()
                            }
                        } else if (vm.errorMessage != null) {
                            item(key = "pagination_error_footer") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = vm.errorMessage ?: "",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    TextButton(onClick = { vm.cargarReportes() }) {
                                        Text("Reintentar carga")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
