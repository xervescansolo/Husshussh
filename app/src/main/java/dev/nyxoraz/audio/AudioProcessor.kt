package dev.nyxoraz.audio

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

/**
 * Common interface for real-time mono/interleaved PCM DSP stages inside [AudioEngine].
 * Implementations must avoid allocations inside [process] so they stay safe on
 * WebRTC's audio capture thread.
 */
interface AudioProcessor {
    val name: String
    var enabled: Boolean

    fun prepare(sampleRate: Int, channels: Int)
    fun process(buffer: FloatArray, frameCount: Int, channels: Int)
    fun reset()
}

object AudioMath {
    const val MIN_DB = -96.0f
    const val EPSILON = 1e-9f

    fun dbToLinear(db: Float): Float =
        if (db <= MIN_DB) 0f else 10.0.pow((db / 20.0)).toFloat()

    fun linearToDb(linear: Float): Float {
        val safe = abs(linear)
        return if (safe <= EPSILON) MIN_DB else (20.0 * log10(safe.toDouble())).toFloat()
    }

    fun sanitize(sample: Float): Float =
        when {
            sample.isNaN() || sample.isInfinite() -> 0f
            sample > 1.0f -> 1.0f
            sample < -1.0f -> -1.0f
            else -> sample
        }
}
