package com.audiopuro.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audiopuro.app.audio.FrequencyBandsState
import com.audiopuro.app.ui.theme.*

@Composable
fun FftMeterView(
    bands: FrequencyBandsState,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PanelDark)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "FFT REAL · SALIDA PLANA (SIN DSP)",
                color = InkMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (bands.active) "ACTIVO" else "PAUSA",
                color = if (bands.active) palette.accent else InkMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(10.dp))

        if (!hasPermission) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelElevated)
                    .clickable(onClick = onRequestPermission)
                    .padding(12.dp)
            ) {
                Text(
                    "Tocar para habilitar analizador FFT (Android requiere permiso de audio para leer la sesión)",
                    color = InkPrimary,
                    fontSize = 12.sp
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().height(96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MeterBand("BAJAS", "20–250 Hz", bands.lows, palette.accent, Modifier.weight(1f))
                MeterBand("MEDIAS", "250–4k Hz", bands.mids, palette.secondary, Modifier.weight(1f))
                MeterBand("ALTAS", "4k–20k Hz", bands.highs, palette.accent, Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PEAK", color = InkMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.width(8.dp))
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    val cr = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    drawRoundRect(PanelElevated, size = size, cornerRadius = cr)
                    val w = size.width * bands.peak.coerceIn(0f, 1f)
                    if (w > 0f) {
                        val c = if (bands.peak > 0.9f) Color(0xFFEF4444) else palette.accent
                        drawRoundRect(c, size = Size(w, size.height), cornerRadius = cr)
                    }
                    val holdX = size.width * bands.peakHold.coerceIn(0f, 1f)
                    if (holdX > 2.dp.toPx()) {
                        drawLine(InkPrimary, Offset(holdX, 0f), Offset(holdX, size.height), 2.dp.toPx())
                    }
                }
            }
        }
    }
}

@Composable
private fun MeterBand(
    title: String,
    subtitle: String,
    value: Float,
    color: Color,
    modifier: Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(PanelElevated)
                .padding(4.dp)
        ) {
            val segments = 12
            val gap = 2.5.dp.toPx()
            val segH = (size.height - gap * (segments - 1)) / segments
            val lit = (value.coerceIn(0f, 1f) * segments).toInt()
            for (i in 0 until segments) {
                val y = size.height - ((i + 1) * segH + i * gap)
                val segColor = when {
                    i >= lit -> Color(0xFF1F1F26)
                    i >= segments - 2 -> Color(0xFFEF4444)
                    else -> color
                }
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(0f, y),
                    size = Size(size.width, segH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(title, color = InkPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(subtitle, color = InkMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
    }
}
