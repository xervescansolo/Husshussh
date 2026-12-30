package dev.nyxoraz.audio

import kotlin.math.abs
import kotlin.math.exp

/**
 * Hysteresis noise gate with hold timer to suppress background hum/keyboard noise
 * between speech phrases without chattering.
 */
class NoiseGate : AudioProcessor {
    override val name: String = "Noise Gate"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var envelope: Float = 0f
    private var gain: Float = 1f
    private var holdCounter: Int = 0
    private var isOpen: Boolean = false

    @Volatile var openThresholdDb: Float = -42f
        set(value) { field = value.coerceIn(-72f, -12f) }

    @Volatile var hysteresisDb: Float = 6f
        set(value) { field = value.coerceIn(0f, 18f) }

    @Volatile var rangeDb: Float = -36f
        set(value) { field = value.coerceIn(-72f, 0f) }

    @Volatile var attackMs: Float = 5f
        set(value) { field = value.coerceIn(0.5f, 50f) }

    @Volatile var holdMs: Float = 80f
        set(value) { field = value.coerceIn(0f, 500f) }

    @Volatile var releaseMs: Float = 160f
        set(value) { field = value.coerceIn(20f, 1000f) }

    val gateOpen: Boolean
        get() = isOpen

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        reset()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled) return
        val floorGain = AudioMath.dbToLinear(rangeDb)
        val attackCoeff = exp(-1.0 / (0.001 * attackMs * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.001 * releaseMs * sampleRate)).toFloat()
        val holdSamples = ((holdMs * 0.001f) * sampleRate).toInt().coerceAtLeast(0)
        val closeThresholdDb = openThresholdDb - hysteresisDb

        for (frame in 0 until frameCount) {
            val base = frame * channels
            var peak = 0f
            for (ch in 0 until channels) {
                val s = abs(buffer[base + ch])
                if (s > peak) peak = s
            }
            val envCoeff = if (peak > envelope) attackCoeff else releaseCoeff
            envelope = envCoeff * envelope + (1f - envCoeff) * peak
            val envDb = AudioMath.linearToDb(envelope)

            if (envDb >= openThresholdDb) {
                isOpen = true
                holdCounter = holdSamples
            } else if (isOpen) {
                if (holdCounter > 0) {
                    holdCounter--
                } else if (envDb < closeThresholdDb) {
                    isOpen = false
                }
            }

            val targetGain = if (isOpen) 1f else floorGain
            val gCoeff = if (targetGain > gain) attackCoeff else releaseCoeff
            gain = gCoeff * gain + (1f - gCoeff) * targetGain

            for (ch in 0 until channels) {
                buffer[base + ch] *= gain
            }
        }
    }

    override fun reset() {
        envelope = 0f
        gain = 1f
        holdCounter = 0
        isOpen = false
    }
}
