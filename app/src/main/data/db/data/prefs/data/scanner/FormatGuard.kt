package com.audiopuro.app.data.scanner

/**
 * Filtro estricto sin pérdida:
 * Solo admite FLAC y WAV validando extensión, MIME y firma binaria.
 * Cualquier otro códec (MP3, M4A, OGG, AAC, OPUS, WMA) es ignorado.
 */
object FormatGuard {

    enum class LosslessCodec(val tag: String) { FLAC("FLAC"), WAV("WAV") }

    private val flacMimes = setOf("audio/flac", "audio/x-flac", "application/flac")
    private val wavMimes = setOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave")

    fun acceptByNameAndMime(fileName: String, rawMime: String?): LosslessCodec? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = rawMime?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return when (ext) {
            "flac" -> if (mime in flacMimes) LosslessCodec.FLAC else null
            "wav" -> if (mime in wavMimes) LosslessCodec.WAV else null
            else -> null
        }
    }

    fun verifySignature(header: ByteArray, codec: LosslessCodec): Boolean {
        if (header.size < 12) return false
        return when (codec) {
            LosslessCodec.FLAC ->
                header[0] == 'f'.code.toByte() &&
                    header[1] == 'L'.code.toByte() &&
                    header[2] == 'a'.code.toByte() &&
                    header[3] == 'C'.code.toByte()

            LosslessCodec.WAV -> {
                val riff = header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte()
                val rf64 = header[0] == 'R'.code.toByte() && header[1] == 'F'.code.toByte() &&
                    header[2] == '6'.code.toByte() && header[3] == '4'.code.toByte()
                val wave = header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte() &&
                    header[10] == 'V'.code.toByte() && header[11] == 'E'.code.toByte()
                (riff || rf64) && wave
            }
        }
    }
}
