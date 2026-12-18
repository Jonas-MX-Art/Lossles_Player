package com.audiopuro.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.audiopuro.app.audio.TransportState
import com.audiopuro.app.data.db.TrackEntity
import com.audiopuro.app.ui.theme.*
import java.util.Locale

@Composable
fun TransportBar(
    track: TrackEntity?,
    transport: TransportState,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit
) {
    val palette = LocalPalette.current
    val duration = maxOf(transport.durationMs, track?.durationMs ?: 0L, 1L)
    var draggingValue by remember { mutableStateOf<Float?>(null) }
    val currentFraction = draggingValue ?: (transport.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(PanelDark)
            .border(1.dp, HairlineBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (track != null) {
            Text(track.title, color = InkPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${track.artist} · ${track.format} · ${track.formattedSampleRate()} · ${track.formattedBitDepth()} · ${track.formattedChannels()}",
                color = palette.accent,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text("Selecciona una pista FLAC o WAV", color = InkMuted, fontSize = 13.sp)
        }

        Slider(
            value = currentFraction,
            onValueChange = { draggingValue = it },
            onValueChangeFinished = {
                draggingValue?.let { onSeek((it * duration).toLong()) }
                draggingValue = null
            },
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = PanelElevated
            )
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownPos = draggingValue?.let { (it * duration).toLong() } ?: transport.positionMs
            Text(formatTime(shownPos), color = InkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text(formatTime(duration), color = InkMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }

        Spacer(Modifier.height(6.dp))

        // Controles ergonómicos inferiores para uso con una mano
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Aleatorio",
                    tint = if (transport.shuffleEnabled) palette.accent else InkMuted
                )
            }
            IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = InkPrimary, modifier = Modifier.size(32.dp))
            }
            FilledIconButton(
                onClick = onPlayPause,
                modifier = Modifier.size(58.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.accent, contentColor = PureBlack)
            ) {
                Icon(
                    imageVector = if (transport.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pausa",
                    modifier = Modifier.size(32.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = InkPrimary, modifier = Modifier.size(32.dp))
            }
            IconButton(onClick = onCycleRepeat) {
                val icon = if (transport.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                val tint = if (transport.repeatMode != Player.REPEAT_MODE_OFF) palette.accent else InkMuted
                Icon(icon, contentDescription = "Repetir", tint = tint)
            }
        }
    }
}

fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60)
}
