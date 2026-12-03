package com.example.reportebarreras.ui.history

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.reportebarreras.data.Reporte
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal fun formatReporteDate(
    isoDate: String,
    targetTimeZone: TimeZone = TimeZone.getDefault()
): String {
    return try {
        val cleaned = isoDate.substringBefore(".").substringBefore("+").substringBefore("Z")
        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("es-ES")).apply {
            timeZone = targetTimeZone
        }
        val date = inputFormat.parse(cleaned)
        if (date != null) outputFormat.format(date) else isoDate
    } catch (_: Exception) {
        isoDate.take(16).replace("T", " ")
    }
}

internal fun isValidMapsUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val normalized = url.trim()
    return normalized.startsWith("https://www.google.com/maps") ||
        normalized.startsWith("https://maps.google.com")
}

@Composable
fun ReporteCard(reporte: Reporte) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()

    val fechaFormateada = remember(reporte.createdAt) {
        formatReporteDate(reporte.createdAt)
    }

    val (backgroundColor, badgeColor) = if (darkTheme) {
        when (reporte.estado.lowercase()) {
            "atendido" -> Color(0xFF1B2E1E) to Color(0xFF81C784)
            "en revisión" -> Color(0xFF162638) to Color(0xFF64B5F6)
            "rechazado" -> Color(0xFF361B1E) to Color(0xFFE57373)
            else -> Color(0xFF332B14) to Color(0xFFFFD54F)
        }
    } else {
        when (reporte.estado.lowercase()) {
            "atendido" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
            "en revisión" -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
            "rechazado" -> Color(0xFFFFEBEE) to Color(0xFFC62828)
            else -> Color(0xFFFFF8E1) to Color(0xFFB26A00)
        }
    }

    val primaryTextColor = if (darkTheme) Color(0xFFF0F0F0) else Color(0xFF1C1B1F)
    val secondaryTextColor = if (darkTheme) Color(0xFFBDBDBD) else Color(0xFF49454F)
    val mapsUrl = reporte.mapsUrl
    val canOpenMap = isValidMapsUrl(mapsUrl)
    val extraPhotosCount = (reporte.evidencias.size - 1).coerceAtLeast(0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.size(100.dp)) {
                AsyncImage(
                    model = reporte.primaryPhotoUrl,
                    contentDescription = "Foto principal del reporte",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                if (extraPhotosCount > 0) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = "+$extraPhotosCount",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = fechaFormateada,
                        fontSize = 11.sp,
                        color = secondaryTextColor
                    )

                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, badgeColor)
                    ) {
                        Text(
                            text = reporte.estado.uppercase(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Severidad: ${reporte.severidad}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = reporte.descripcion.ifBlank { "Sin descripción..." },
                    fontSize = 13.sp,
                    color = primaryTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (canOpenMap && mapsUrl != null) {
                    Button(
                        onClick = {
                            val uri = mapsUrl.trim().toUri()
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(
                                    context,
                                    "No hay una aplicación disponible para abrir el mapa.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.height(48.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Ver mapa", fontSize = 12.sp, color = Color.White)
                    }
                } else {
                    Text(
                        text = "Sin ubicación GPS",
                        fontSize = 11.sp,
                        color = secondaryTextColor
                    )
                }
            }
        }
    }
}
