package dev.nyxoraz.audio

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Central real-time voice-processing engine for Nyxoraz Audio Studio.
 *
 * IMPORTANT: Does NOT open a competing Android AudioRecord instance.
 * Wire [processPcm16] directly into Microcord's existing WebRTC capture callback
 * (e.g. `JavaAudioDeviceModule.SamplesReadyCallback` or native capture hook in the
 * upstream `git.hoodnet.work/microcord/microcord` checkout).
 */
class AudioEngine(
    initialSampleRate: Int = 48000,
    initialChannels: Int = 1,
) {
    private val lock = Any()

    @Volatile var bypassed: Boolean = false

    @Volatile var inputGainDb: Float = 0f
        set(value) { field = value.coerceIn(-24f, 18f) }

    val noiseSuppressor = NoiseSuppressor()
    val noiseGate = NoiseGate()
    val equalizer = Equalizer()
    val deEsser = DeEsser()
    val compressor = Compressor()
    val saturation = Saturation()
    val outputLimiter = OutputLimiter()

    private val chain: List<AudioProcessor> = listOf(
        noiseSuppressor,
        noiseGate,
        equalizer,
        deEsser,
        compressor,
        saturation,
        outputLimiter,
    )

    private var sampleRate: Int = initialSampleRate
    private var channels: Int = initialChannels
    private var workBuffer: FloatArray = FloatArray(1920) // 40 ms @ 48 kHz mono

    @Volatile var liveInputPeakDb: Float = AudioMath.MIN_DB
        private set

    @Volatile var liveInputRmsDb: Float = AudioMath.MIN_DB
        private set

    @Volatile var liveOutputPeakDb: Float = AudioMath.MIN_DB
        private set

    @Volatile var clippingPrevented: Boolean = false
        private set

    init {
        prepare(initialSampleRate, initialChannels)
    }

    fun prepare(sampleRate: Int, channels: Int) = synchronized(lock) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        this.channels = channels.coerceIn(1, 2)
        chain.forEach { it.prepare(this.sampleRate, this.channels) }
    }

    /**
     * Processes signed 16-bit interleaved PCM samples in place.
     * Safe for WebRTC audio thread usage: pre-allocates work buffer and avoids GC churn.
     */
    fun processPcm16(
        pcm: ShortArray,
        sampleCount: Int = pcm.size,
        sampleRate: Int = this.sampleRate,
        channels: Int = this.channels,
    ) = synchronized(lock) {
        if (sampleCount <= 0) return
        val safeChannels = channels.coerceIn(1, 2)
        if (sampleRate != this.sampleRate || safeChannels != this.channels) {
            prepare(sampleRate, safeChannels)
        }
        val frameCount = sampleCount / safeChannels
        if (frameCount <= 0) return

        if (workBuffer.size < sampleCount) {
            workBuffer = FloatArray(sampleCount)
        }
        for (i in 0 until sampleCount) {
            workBuffer[i] = pcm[i] / 32768.0f
        }

        processFloatInPlace(workBuffer, frameCount, safeChannels)

        for (i in 0 until sampleCount) {
            val scaled = (AudioMath.sanitize(workBuffer[i]) * 32767.0f).toInt()
            pcm[i] = scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    /**
     * Processes normalized floating-point samples in [-1.0, 1.0] in place.
     */
    fun processFloatInPlace(buffer: FloatArray, frameCount: Int, channels: Int = this.channels) = synchronized(lock) {
        val total = frameCount * channels
        if (total <= 0) return

        // Input metering (post input-gain stage)
        val gainLinear = AudioMath.dbToLinear(inputGainDb)
        var inPeak = 0f
        var inSumSq = 0.0
        for (i in 0 until total) {
            val x = buffer[i] * gainLinear
            buffer[i] = x
            val a = abs(x)
            if (a > inPeak) inPeak = a
            inSumSq += x * x
        }
        liveInputPeakDb = AudioMath.linearToDb(inPeak)
        liveInputRmsDb = AudioMath.linearToDb(sqrt(inSumSq / total).toFloat())

        if (bypassed) {
            var outPeak = 0f
            for (i in 0 until total) {
                val safe = AudioMath.sanitize(buffer[i])
                buffer[i] = safe
                val a = abs(safe)
                if (a > outPeak) outPeak = a
            }
            liveOutputPeakDb = AudioMath.linearToDb(outPeak)
            clippingPrevented = inPeak > 1.0f
            return
        }

        for (stage in chain) {
            stage.process(buffer, frameCount, channels)
        }

        var outPeak = 0f
        var prevented = false
        for (i in 0 until total) {
            val raw = buffer[i]
            if (abs(raw) > 1.0f || raw.isNaN() || raw.isInfinite()) prevented = true
            val safe = AudioMath.sanitize(raw)
            buffer[i] = safe
            val a = abs(safe)
            if (a > outPeak) outPeak = a
        }
        liveOutputPeakDb = AudioMath.linearToDb(outPeak)
        clippingPrevented = prevented || inPeak > AudioMath.dbToLinear(outputLimiter.ceilingDb)
    }

    fun applyPreset(preset: AudioPreset) = synchronized(lock) {
        inputGainDb = preset.inputGainDb
        equalizer.enabled = preset.eqEnabled
        equalizer.setGains(preset.eqLowDb, preset.eqMidDb, preset.eqHighDb)
        compressor.enabled = preset.compressorEnabled
        compressor.thresholdDb = preset.compThresholdDb
        compressor.ratio = preset.compRatio
        compressor.makeupGainDb = preset.compMakeupDb
        noiseSuppressor.enabled = preset.noiseSuppressionEnabled
        noiseSuppressor.strength = preset.noiseSuppressionStrength
        noiseGate.enabled = preset.noiseGateEnabled
        noiseGate.openThresholdDb = preset.gateThresholdDb
        deEsser.enabled = preset.deEsserEnabled
        deEsser.thresholdDb = preset.deEsserThresholdDb
        saturation.enabled = preset.saturationEnabled
        saturation.drive = preset.saturationDrive
        outputLimiter.enabled = true
        outputLimiter.ceilingDb = preset.limiterCeilingDb
        reset()
    }

    fun reset() = synchronized(lock) {
        chain.forEach { it.reset() }
        liveInputPeakDb = AudioMath.MIN_DB
        liveInputRmsDb = AudioMath.MIN_DB
        liveOutputPeakDb = AudioMath.MIN_DB
        clippingPrevented = false
    }

    fun resetToDefaults() {
        bypassed = false
        applyPreset(AudioPresets.FLAT)
    }
}
