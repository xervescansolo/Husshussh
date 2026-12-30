package dev.nyxoraz.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Three-band biquad equalizer (Low Shelf 120 Hz, Peaking Mid 1 kHz, High Shelf 8 kHz)
 * implemented using Robert Bristow-Johnson's Audio EQ Cookbook formulas.
 * Safe range: -12 dB to +12 dB per band.
 */
class Equalizer : AudioProcessor {
    override val name: String = "3-Band Equalizer"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var channels: Int = 1

    @Volatile private var lowGainDb: Float = 0f
    @Volatile private var midGainDb: Float = 0f
    @Volatile private var highGainDb: Float = 0f
    @Volatile private var dirty: Boolean = true

    var lowFreqHz: Float = 120f
        set(value) {
            field = value.coerceIn(40f, 400f)
            dirty = true
        }

    var midFreqHz: Float = 1000f
        set(value) {
            field = value.coerceIn(300f, 4000f)
            dirty = true
        }

    var highFreqHz: Float = 8000f
        set(value) {
            field = value.coerceIn(3000f, 16000f)
            dirty = true
        }

    var midQ: Float = 1.0f
        set(value) {
            field = value.coerceIn(0.3f, 4.0f)
            dirty = true
        }

    private val lowBand = Biquad()
    private val midBand = Biquad()
    private val highBand = Biquad()

    fun setGains(lowDb: Float, midDb: Float, highDb: Float) {
        lowGainDb = lowDb.coerceIn(-12f, 12f)
        midGainDb = midDb.coerceIn(-12f, 12f)
        highGainDb = highDb.coerceIn(-12f, 12f)
        dirty = true
    }

    fun getLowGainDb(): Float = lowGainDb
    fun getMidGainDb(): Float = midGainDb
    fun getHighGainDb(): Float = highGainDb

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        this.channels = channels.coerceIn(1, 2)
        lowBand.allocate(this.channels)
        midBand.allocate(this.channels)
        highBand.allocate(this.channels)
        recalculate()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled) return
        if (dirty) recalculate()
        val chCount = channels.coerceIn(1, this.channels)
        for (frame in 0 until frameCount) {
            val base = frame * chCount
            for (ch in 0 until chCount) {
                var x = buffer[base + ch]
                x = lowBand.processSample(x, ch)
                x = midBand.processSample(x, ch)
                x = highBand.processSample(x, ch)
                buffer[base + ch] = x
            }
        }
    }

    override fun reset() {
        lowBand.reset()
        midBand.reset()
        highBand.reset()
    }

    private fun recalculate() {
        val sr = sampleRate.toDouble()
        lowBand.setLowShelf(sr, lowFreqHz.toDouble(), 0.707, lowGainDb.toDouble())
        midBand.setPeaking(sr, midFreqHz.toDouble(), midQ.toDouble(), midGainDb.toDouble())
        highBand.setHighShelf(sr, highFreqHz.toDouble(), 0.707, highGainDb.toDouble())
        dirty = false
    }

    private class Biquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0

        private var z1 = DoubleArray(2)
        private var z2 = DoubleArray(2)

        fun allocate(channels: Int) {
            if (z1.size < channels) {
                z1 = DoubleArray(channels)
                z2 = DoubleArray(channels)
            }
            reset()
        }

        fun reset() {
            z1.fill(0.0)
            z2.fill(0.0)
        }

        fun processSample(input: Float, ch: Int): Float {
            val x = input.toDouble()
            val y = b0 * x + z1[ch]
            z1[ch] = b1 * x - a1 * y + z2[ch]
            z2[ch] = b2 * x - a2 * y
            return if (y.isNaN() || y.isInfinite()) 0f else y.toFloat()
        }

        fun setLowShelf(sr: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freq.coerceIn(20.0, sr * 0.45) / sr
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val rawB0 = a * ((a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha)
            val rawB1 = 2 * a * ((a - 1) - (a + 1) * cosW0)
            val rawB2 = a * ((a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha)
            val rawA0 = (a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha
            val rawA1 = -2 * ((a - 1) + (a + 1) * cosW0)
            val rawA2 = (a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha
            normalize(rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
        }

        fun setHighShelf(sr: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freq.coerceIn(20.0, sr * 0.45) / sr
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val rawB0 = a * ((a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha)
            val rawB1 = -2 * a * ((a - 1) + (a + 1) * cosW0)
            val rawB2 = a * ((a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha)
            val rawA0 = (a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha
            val rawA1 = 2 * ((a - 1) - (a + 1) * cosW0)
            val rawA2 = (a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha
            normalize(rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
        }

        fun setPeaking(sr: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * freq.coerceIn(20.0, sr * 0.45) / sr
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)

            val rawB0 = 1.0 + alpha * a
            val rawB1 = -2.0 * cosW0
            val rawB2 = 1.0 - alpha * a
            val rawA0 = 1.0 + alpha / a
            val rawA1 = -2.0 * cosW0
            val rawA2 = 1.0 - alpha / a
            normalize(rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
        }

        private fun normalize(
            rawB0: Double, rawB1: Double, rawB2: Double,
            rawA0: Double, rawA1: Double, rawA2: Double,
        ) {
            b0 = rawB0 / rawA0
            b1 = rawB1 / rawA0
            b2 = rawB2 / rawA0
            a1 = rawA1 / rawA0
            a2 = rawA2 / rawA0
        }
    }
}
