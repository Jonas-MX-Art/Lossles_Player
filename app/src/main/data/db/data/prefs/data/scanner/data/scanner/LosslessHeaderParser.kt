package com.audiopuro.app.data.scanner

import android.content.ContentResolver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build

data class TechnicalTrackInfo(
    val title: String,
    val artist: String,
    val album: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val durationMs: Long
)

/**
 * Lee directamente el bloque STREAMINFO (FLAC) o los chunks fmt/data (WAV)
 * para obtener frecuencia de muestreo, profundidad de bits y canales reales.
 */
object LosslessHeaderParser {

    fun parse(
        resolver: ContentResolver,
        uri: Uri,
        fileName: String,
        codec: FormatGuard.LosslessCodec
    ): TechnicalTrackInfo? {
        val buf = ByteArray(65536)
        val readCount = try {
            resolver.openInputStream(uri)?.use { stream ->
                var total = 0
                while (total < buf.size) {
                    val n = stream.read(buf, total, buf.size - total)
                    if (n <= 0) break
                    total += n
                }
                total
            } ?: 0
        } catch (_: Exception) { 0 }

        if (readCount < 12) return null
        val header = buf.copyOf(readCount)
        if (!FormatGuard.verifySignature(header, codec)) return null

        val binary = when (codec) {
            FormatGuard.LosslessCodec.FLAC -> decodeFlacStreamInfo(header)
            FormatGuard.LosslessCodec.WAV -> decodeWavChunks(header)
        }

        var title = fileName.substringBeforeLast('.')
        var artist = "Artista desconocido"
        var album = "Sin álbum"
        var duration = binary.durationMs
        var sampleRate = binary.sampleRate
        var bitDepth = binary.bitDepth
        val channels = binary.channels

        val mmr = MediaMetadataRetriever()
        try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                mmr.setDataSource(pfd.fileDescriptor)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it.trim() }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it.trim() }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it.trim() }

                if (duration <= 0L) {
                    duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
                if (sampleRate <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sampleRate = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                        ?.toIntOrNull() ?: 0
                }
                if (bitDepth <= 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bitDepth = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                        ?.toIntOrNull() ?: 0
                }
            }
        } catch (_: Exception) {
        } finally {
            try { mmr.release() } catch (_: Exception) {}
        }

        return TechnicalTrackInfo(title, artist, album, sampleRate, bitDepth, channels, duration)
    }

    private data class BinarySpecs(
        val sampleRate: Int = 0,
        val bitDepth: Int = 0,
        val channels: Int = 0,
        val durationMs: Long = 0L
    )

    private fun decodeFlacStreamInfo(data: ByteArray): BinarySpecs {
        if (data.size < 42) return BinarySpecs()
        if ((data[4].toInt() and 0x7F) != 0) return BinarySpecs()

        var packed = 0L
        for (i in 18..25) {
            packed = (packed shl 8) or (data[i].toLong() and 0xFFL)
        }
        val sampleRate = ((packed ushr 44) and 0xFFFFFL).toInt()
        val channels = ((packed ushr 41) and 0x7L).toInt() + 1
        val bitDepth = ((packed ushr 36) and 0x1FL).toInt() + 1
        val totalSamples = packed and 0xFFFFFFFFFL
        val durationMs = if (sampleRate > 0 && totalSamples > 0L) (totalSamples * 1000L) / sampleRate else 0L
        return BinarySpecs(sampleRate, bitDepth, channels, durationMs)
    }

    private fun decodeWavChunks(data: ByteArray): BinarySpecs {
        var pos = 12
        var channels = 0
        var sampleRate = 0
        var byteRate = 0
        var bitDepth = 0
        var dataSize = 0L

        while (pos + 8 <= data.size) {
            val id = String(data, pos, 4, Charsets.US_ASCII)
            val size = u32LE(data, pos + 4)
            val body = pos + 8

            if (id == "fmt " && body + 16 <= data.size) {
                channels = u16LE(data, body + 2)
                sampleRate = u32LE(data, body + 4).toInt()
                byteRate = u32LE(data, body + 8).toInt()
                bitDepth = u16LE(data, body + 14)
            } else if (id == "data") {
                dataSize = size
                break
            }
            if (size <= 0L) break
            val next = body.toLong() + size + (size and 1L)
            if (next > Int.MAX_VALUE || next <= pos) break
            pos = next.toInt()
        }
        val durationMs = if (byteRate > 0 && dataSize > 0L) (dataSize * 1000L) / byteRate else 0L
        return BinarySpecs(sampleRate, bitDepth, channels, durationMs)
    }

    private fun u16LE(d: ByteArray, o: Int): Int =
        (d[o].toInt() and 0xFF) or ((d[o + 1].toInt() and 0xFF) shl 8)

    private fun u32LE(d: ByteArray, o: Int): Long =
        (d[o].toLong() and 0xFFL) or
            ((d[o + 1].toLong() and 0xFFL) shl 8) or
            ((d[o + 2].toLong() and 0xFFL) shl 16) or
            ((d[o + 3].toLong() and 0xFFL) shl 24)
}
