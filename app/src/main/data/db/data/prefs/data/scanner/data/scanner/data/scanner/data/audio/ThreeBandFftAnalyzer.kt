package com.audiopuro.app.audio

import android.media.audiofx.Visualizer
import androidx.media3.common.C
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sqrt

data class FrequencyBandsState(
    val lows: Float = 0f,     // 20 Hz - 250 Hz
    val mids: Float = 0f,     // 250 Hz - 4.000 Hz
    val highs: Float = 0f,    // 4.000 Hz - 20.000 Hz
    val peak: Float = 0f,     // Pico instantáneo general
    val peakHold: Float = 0f, // Retención de pico con caída suave
    val active: Boolean = false
)

class ThreeBandFftAnalyzer(private val scope: CoroutineScope) {

    private val _bands = MutableStateFlow(FrequencyBandsState())
    val bands = _bands.asStateFlow()

    private var visualizer: Visualizer? = null
    private var currentSessionId = C.AUDIO_SESSION_ID_UNSET
    private var loopJob: Job? = null

    @Volatile private var rawLow = 0f
    @Volatile private var rawMid = 0f
    @Volatile private var rawHigh = 0f
    @Volatile private var rawPeak = 0f

    private var smoothLow = 0f
    private var smoothMid = 0f
    private var smoothHigh = 0f
    private var smoothPeak = 0f
    private var holdPeak = 0f
    private var holdTicks = 0

    fun bind(sessionId: Int, hasPermission: Boolean, isPlaying: Boolean) {
        if (!hasPermission || !isPlaying || sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) {
            detach()
            return
        }
        if (currentSessionId == sessionId && visualizer != null) {
            runCatching { if (visualizer?.enabled == false) visualizer?.enabled = true }
            ensureLoop()
            return
        }

        detach()

        runCatching {
            val range = Visualizer.getCaptureSizeRange()
            val size = 1024.coerceIn(range[0], range[1])
            val vis = Visualizer(sessionId).apply {
                captureSize = size
                scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, wave: ByteArray?, sr: Int) {
                            if (wave == null || wave.isEmpty()) return
                            var maxPeak = 0f
                            for (b in wave) {
                                val amp = abs((b.toInt() and 0xFF) - 128) / 128f
                                if (amp > maxPeak) maxPeak = amp
                            }
                            rawPeak = maxPeak.coerceIn(0f, 1f)
                        }

                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, srMilliHz: Int) {
                            if (fft == null || fft.size < 4 || srMilliHz <= 0) return
                            computeBands(fft, srMilliHz / 1000f)
                        }
                    },
                    (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10000),
                    true,
                    true
                )
                enabled = true
            }
            visualizer = vis
            currentSessionId = sessionId
            ensureLoop()
        }.onFailure {
            detach()
        }
    }

    private fun computeBands(fft: ByteArray, sampleRateHz: Float) {
        val bins = fft.size / 2
        val hzPerBin = sampleRateHz / fft.size.toFloat()

        var lowSq = 0.0; var lowN = 0
        var midSq = 0.0; var midN = 0
        var highSq = 0.0; var highN = 0

        for (k in 1 until bins) {
            val re = fft[2 * k].toFloat()
            val im = fft[2 * k + 1].toFloat()
            val mag = hypot(re, im).toDouble()
            val freq = k * hzPerBin
            when {
                freq in 20f..250f -> { lowSq += mag * mag; lowN++ }
                freq > 250f && freq <= 4000f -> { midSq += mag * mag; midN++ }
                freq > 4000f && freq <= 20000f -> { highSq += mag * mag; highN++ }
            }
        }

        rawLow = toDbNormalized(lowSq, lowN)
        rawMid = toDbNormalized(midSq, midN)
        rawHigh = toDbNormalized(highSq, highN)
    }

    private fun toDbNormalized(sumSq: Double, count: Int): Float {
        if (count == 0 || sumSq <= 0.0) return 0f
        val rms = sqrt(sumSq / count)
        val db = 20.0 * log10((rms + 1e-4) / 96.0)
        return ((db + 52.0) / 52.0).toFloat().coerceIn(0f, 1f)
    }

    private fun ensureLoop() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            while (isActive) {
                smoothLow = envelope(smoothLow, rawLow)
                smoothMid = envelope(smoothMid, rawMid)
                smoothHigh = envelope(smoothHigh, rawHigh)
                smoothPeak = envelope(smoothPeak, rawPeak, attack = 0.65f, decay = 0.86f)

                if (smoothPeak >= holdPeak) {
                    holdPeak = smoothPeak
                    holdTicks = 18
                } else if (holdTicks > 0) {
                    holdTicks--
                } else {
                    holdPeak = (holdPeak - 0.02f).coerceAtLeast(smoothPeak)
                }

                _bands.value = FrequencyBandsState(
                    lows = smoothLow,
                    mids = smoothMid,
                    highs = smoothHigh,
                    peak = smoothPeak,
                    peakHold = holdPeak,
                    active = visualizer != null
                )
                delay(22L)
            }
        }
    }

    private fun envelope(curr: Float, target: Float, attack: Float = 0.48f, decay: Float = 0.82f): Float {
        return if (target > curr) curr + (target - curr) * attack
        else (curr * decay).let { if (it < 0.005f) 0f else it }
    }

    fun detach() {
        rawLow = 0f; rawMid = 0f; rawHigh = 0f; rawPeak = 0f
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        currentSessionId = C.AUDIO_SESSION_ID_UNSET
        _bands.value = _bands.value.copy(active = false)
    }

    fun shutdown() {
        loopJob?.cancel()
        detach()
        _bands.value = FrequencyBandsState()
    }
}
