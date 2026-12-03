package com.example.reportebarreras.ui.history

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
fun ReporteCardSkeleton() {
    val darkTheme = isSystemInDarkTheme()
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    val placeholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) alpha * 0.28f else alpha * 0.16f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(placeholderColor)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(92.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(placeholderColor)
                    )
                    Box(
                        modifier = Modifier
                            .width(86.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholderColor)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(13.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholderColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(placeholderColor)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(50))
                            .background(placeholderColor)
                    )
                }
            }
        }
    }
}

@Composable
fun ReporteCard(reporte: Reporte) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()

    val fechaFormateada = remember(reporte.createdAt) {
        formatReporteDate(reporte.createdAt)
    }

    val (statusBg, statusFg) = if (darkTheme) {
        when (reporte.estado.lowercase()) {
            "atendido" -> Color(0xFF1B3522) to Color(0xFF81C784)
            "en revisión" -> Color(0xFF152A40) to Color(0xFF64B5F6)
            "rechazado" -> Color(0xFF3C1D21) to Color(0xFFE57373)
            else -> Color(0xFF3A3014) to Color(0xFFFFD54F)
        }
    } else {
        when (reporte.estado.lowercase()) {
            "atendido" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
            "en revisión" -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
            "rechazado" -> Color(0xFFFFEBEE) to Color(0xFFC62828)
            else -> Color(0xFFFFF8E1) to Color(0xFFB26A00)
        }
    }

    val mapsUrl = reporte.mapsUrl
    val canOpenMap = isValidMapsUrl(mapsUrl)
    val totalPhotos = reporte.evidencias.size
    val extraPhotosCount = (totalPhotos - 1).coerceAtLeast(0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        tonalElevation = 0.dp,
        shadowElevation = if (darkTheme) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.size(92.dp)) {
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
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = "+$extraPhotosCount",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 92.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = reporte.estado,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = fechaFormateada,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        maxLines = 1
                    )
                }

                Text(
                    text = reporte.descripcion.ifBlank { "Sin descripción..." },
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (totalPhotos > 1) "$totalPhotos fotos" else "",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )

                    if (canOpenMap && mapsUrl != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            modifier = Modifier.clickable {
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
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Ver mapa",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Sin ubicación",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        }
    }
}
