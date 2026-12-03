package com.example.reportebarreras.data

import android.content.Context

object ReportStatusTracker {
    private const val PREFS_NAME = "reportes_status_tracker"

    private fun keyForUser(userId: String) = "seen_statuses_$userId"

    fun countStatusChanges(context: Context, userId: String, reportes: List<Reporte>): Int {
        if (reportes.isEmpty()) return 0
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(keyForUser(userId), null)

        if (stored == null) {
            val processedCount = reportes.count { !it.estado.equals("Pendiente", ignoreCase = true) }
            if (processedCount == 0) {
                markAllSeen(context, userId, reportes)
            }
            return processedCount
        }

        val seenMap = stored.mapNotNull { entry ->
            val sep = entry.indexOf(':')
            if (sep <= 0) null else entry.substring(0, sep) to entry.substring(sep + 1)
        }.toMap()

        return reportes.count { reporte ->
            val previousEstado = seenMap[reporte.id.toString()]
            when {
                previousEstado != null -> previousEstado != reporte.estado
                else -> !reporte.estado.equals("Pendiente", ignoreCase = true)
            }
        }
    }

    fun markAllSeen(context: Context, userId: String, reportes: List<Reporte>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = reportes.map { "${it.id}:${it.estado}" }.toSet()
        prefs.edit().putStringSet(keyForUser(userId), encoded).apply()
    }
}
