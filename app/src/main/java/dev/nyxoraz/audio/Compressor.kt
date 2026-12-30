package dev.nyxoraz.audio

import kotlin.math.abs
import kotlin.math.exp

/**
 * Feed-forward soft-knee dynamics compressor for voice calls.
 * Keeps speech level consistent without harsh pumping or clipping.
 */
class Compressor : AudioProcessor {
    override val name: String = "Compressor"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var envelope: Float = 0f

    @Volatile var thresholdDb: Float = -18f
        set(value) { field = value.coerceIn(-48f, -1f) }

    @Volatile var ratio: Float = 3.0f
        set(value) { field = value.coerceIn(1.0f, 12.0f) }

    @Volatile var kneeDb: Float = 6.0f
        set(value) { field = value.coerceIn(0.0f, 12.0f) }

    @Volatile var attackMs: Float = 8.0f
        set(value) { field = value.coerceIn(1.0f, 100.0f) }

    @Volatile var releaseMs: Float = 120.0f
        set(value) { field = value.coerceIn(20.0f, 1000.0f) }

    @Volatile var makeupGainDb: Float = 2.0f
        set(value) { field = value.coerceIn(0.0f, 12.0f) }

    @Volatile var lastGainReductionDb: Float = 0f
        private set

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        reset()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled) {
            lastGainReductionDb = 0f
            return
        }
        val attackCoeff = exp(-1.0 / (0.001 * attackMs * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.001 * releaseMs * sampleRate)).toFloat()
        val makeupLinear = AudioMath.dbToLinear(makeupGainDb)
        val halfKnee = kneeDb * 0.5f
        var maxGr = 0f

        for (frame in 0 until frameCount) {
            val base = frame * channels
            var peak = 0f
            for (ch in 0 until channels) {
                val s = abs(buffer[base + ch])
                if (s > peak) peak = s
            }
            val coeff = if (peak > envelope) attackCoeff else releaseCoeff
            envelope = coeff * envelope + (1f - coeff) * peak

            val envDb = AudioMath.linearToDb(envelope)
            val gainDb = computeGainReductionDb(envDb, thresholdDb, ratio, halfKnee)
            if (gainDb < maxGr) maxGr = gainDb

            val linearGain = AudioMath.dbToLinear(gainDb) * makeupLinear
            for (ch in 0 until channels) {
                buffer[base + ch] *= linearGain
            }
        }
        lastGainReductionDb = maxGr
    }

    override fun reset() {
        envelope = 0f
        lastGainReductionDb = 0f
    }

    private fun computeGainReductionDb(
        inputDb: Float,
        threshold: Float,
        compRatio: Float,
        halfKnee: Float,
    ): Float {
        if (compRatio <= 1.0f) return 0f
        val slope = 1.0f - (1.0f / compRatio)
        return when {
            inputDb <= threshold - halfKnee -> 0f
            inputDb >= threshold + halfKnee -> -(inputDb - threshold) * slope
            else -> {
                val delta = inputDb - threshold + halfKnee
                val kneeWidth = 2.0f * halfKnee
                if (kneeWidth <= 0f) 0f else -(delta * delta / (2.0f * kneeWidth)) * slope
            }
        }
    }
}
