package dev.nyxoraz.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioEngineTest {

    private fun sineBuffer(freqHz: Double, sampleRate: Int, frames: Int, amplitude: Float): FloatArray {
        return FloatArray(frames) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    @Test
    fun bypassPassesSignalThroughUnchangedWithinSafetyBounds() {
        val engine = AudioEngine(initialSampleRate = 48000, initialChannels = 1)
        engine.bypassed = true
        val input = sineBuffer(440.0, 48000, 480, 0.5f)
        val working = input.copyOf()

        engine.processFloatInPlace(working, frameCount = 480, channels = 1)

        for (i in working.indices) {
            assertEquals(input[i], working[i], 1e-5f)
        }
        assertFalse(engine.clippingPrevented)
    }

    @Test
    fun outputLimiterPreventsClippingOnHotSignal() {
        val engine = AudioEngine(initialSampleRate = 48000, initialChannels = 1)
        engine.applyPreset(AudioPresets.FLAT)
        engine.inputGainDb = 18f // +18 dB pushes 0.5 peak far above 0 dBFS
        val ceiling = AudioMath.dbToLinear(-0.3f)
        val working = sineBuffer(1000.0, 48000, 960, 0.5f)

        engine.processFloatInPlace(working, frameCount = 960, channels = 1)

        val maxAbs = working.maxOf { abs(it) }
        assertTrue("Expected limiter ceiling <= $ceiling, got $maxAbs", maxAbs <= ceiling + 1e-4f)
        assertTrue(engine.clippingPrevented)
    }

    @Test
    fun nanAndInfiniteSamplesAreSanitizedToZero() {
        val engine = AudioEngine(initialSampleRate = 48000, initialChannels = 1)
        val working = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0.25f)

        engine.processFloatInPlace(working, frameCount = 4, channels = 1)

        for (sample in working) {
            assertFalse(sample.isNaN())
            assertFalse(sample.isInfinite())
            assertTrue(abs(sample) <= 1.0f)
        }
    }

    @Test
    fun compressorReducesGainOnLoudInput() {
        val comp = Compressor().apply {
            prepare(48000, 1)
            thresholdDb = -20f
            ratio = 4.0f
            makeupGainDb = 0f
            attackMs = 2f
        }
        val working = sineBuffer(1000.0, 48000, 4800, 0.8f) // ~ -1.9 dBFS

        comp.process(working, frameCount = 4800, channels = 1)

        assertTrue("Expected negative gain reduction, got ${comp.lastGainReductionDb}", comp.lastGainReductionDb < -6.0f)
    }

    @Test
    fun noiseGateAttenuatesQuietFloorBelowThreshold() {
        val gate = NoiseGate().apply {
            prepare(48000, 1)
            openThresholdDb = -30f
            hysteresisDb = 6f
            rangeDb = -36f
            attackMs = 1f
            holdMs = 0f
            releaseMs = 20f
        }
        val quiet = sineBuffer(500.0, 48000, 9600, 0.002f) // ~ -54 dBFS
        val inRms = quiet.maxOf { abs(it) }

        gate.process(quiet, frameCount = 9600, channels = 1)

        assertFalse(gate.gateOpen)
        val tailMax = quiet.takeLast(480).maxOf { abs(it) }
        assertTrue("Expected attenuated tail < $inRms, got $tailMax", tailMax < inRms * 0.1f)
    }

    @Test
    fun equalizerBoostsAndCutsTargetBands() {
        val eqBoost = Equalizer().apply {
            prepare(48000, 1)
            setGains(lowDb = 0f, midDb = 6f, highDb = 0f)
        }
        val eqFlat = Equalizer().apply {
            prepare(48000, 1)
            setGains(0f, 0f, 0f)
        }
        val a = sineBuffer(1000.0, 48000, 2400, 0.2f)
        val b = a.copyOf()

        eqBoost.process(a, 2400, 1)
        eqFlat.process(b, 2400, 1)

        val boostedPeak = a.takeLast(1200).maxOf { abs(it) }
        val flatPeak = b.takeLast(1200).maxOf { abs(it) }
        assertTrue("Expected +6 dB mid boost ($boostedPeak > $flatPeak)", boostedPeak > flatPeak * 1.5f)
    }

    @Test
    fun pcm16RoundTripKeepsValuesWithinValidShortRange() {
        val engine = AudioEngine(initialSampleRate = 48000, initialChannels = 1)
        engine.applyPreset(AudioPresets.PODCAST_VOICE)
        val pcm = ShortArray(480) { i ->
            (12000.0 * sin(2.0 * PI * 440.0 * i / 48000.0)).toInt().toShort()
        }

        engine.processPcm16(pcm, pcm.size, 48000, 1)

        assertTrue(engine.liveInputPeakDb > -30f)
        assertTrue(engine.liveOutputPeakDb <= 0f)
    }

    @Test
    fun resetToDefaultsClearsBypassAndRestoresFlatPreset() {
        val engine = AudioEngine()
        engine.bypassed = true
        engine.inputGainDb = 12f
        engine.applyPreset(AudioPresets.NOISE_CUT)

        engine.resetToDefaults()

        assertFalse(engine.bypassed)
        assertEquals(0f, engine.inputGainDb, 1e-4f)
        assertFalse(engine.equalizer.enabled)
        assertTrue(engine.outputLimiter.enabled)
    }
}
