package com.audiopuro.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAtMs: Long
)

@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["treeUri"],
            childColumns = ["folderUri"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("folderUri"), Index("title")]
)
data class TrackEntity(
    @PrimaryKey val uri: String,
    val folderUri: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val format: String,       // Solo "FLAC" o "WAV"
    val mimeType: String,
    val sampleRateHz: Int,
    val bitDepth: Int,        // 16, 24, 32 o 0 si no está declarado
    val channels: Int,
    val durationMs: Long
) {
    fun formattedSampleRate(): String = when {
        sampleRateHz <= 0 -> "— kHz"
        sampleRateHz % 1000 == 0 -> "${sampleRateHz / 1000} kHz"
        else -> String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
    }

    fun formattedBitDepth(): String = if (bitDepth > 0) "${bitDepth}-bit" else "PCM"

    fun formattedChannels(): String = when (channels) {
        1 -> "Mono"
        2 -> "Estéreo"
        in 3..8 -> "$channels ch"
        else -> "— ch"
    }
}
