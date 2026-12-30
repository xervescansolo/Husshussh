package dev.nyxoraz.ui

import dev.nyxoraz.audio.AudioEngine
import dev.nyxoraz.audio.AudioPreset
import dev.nyxoraz.audio.AudioPresets

/**
 * State controller bridging the Nyxoraz Audio Studio UI to the live [AudioEngine].
 * Every setter updates real DSP parameters used on the voice-call audio thread;
 * there are no decorative or stubbed controls.
 */
class AudioStudioController(
    val engine: AudioEngine,
) {
    data class MeterSnapshot(
        val inputPeakDb: Float,
        val inputRmsDb: Float,
        val outputPeakDb: Float,
        val gainReductionDb: Float,
        val gateOpen: Boolean,
        val clippingPrevented: Boolean,
    )

    var activePresetId: String = AudioPresets.FLAT.id
        private set

    fun pollMeters(): MeterSnapshot = MeterSnapshot(
        inputPeakDb = engine.liveInputPeakDb,
        inputRmsDb = engine.liveInputRmsDb,
        outputPeakDb = engine.liveOutputPeakDb,
        gainReductionDb = engine.compressor.lastGainReductionDb,
        gateOpen = engine.noiseGate.gateOpen,
        clippingPrevented = engine.clippingPrevented,
    )

    fun setInputGainDb(db: Float) { engine.inputGainDb = db }
    fun setEqGains(lowDb: Float, midDb: Float, highDb: Float) { engine.equalizer.setGains(lowDb, midDb, highDb) }
    fun setEqEnabled(enabled: Boolean) { engine.equalizer.enabled = enabled }
    fun setCompressor(enabled: Boolean, thresholdDb: Float, ratio: Float, makeupDb: Float) {
        engine.compressor.enabled = enabled
        engine.compressor.thresholdDb = thresholdDb
        engine.compressor.ratio = ratio
        engine.compressor.makeupGainDb = makeupDb
    }
    fun setNoiseSuppression(enabled: Boolean, strength: Float) {
        engine.noiseSuppressor.enabled = enabled
        engine.noiseSuppressor.strength = strength
    }
    fun setNoiseGate(enabled: Boolean, thresholdDb: Float) {
        engine.noiseGate.enabled = enabled
        engine.noiseGate.openThresholdDb = thresholdDb
    }
    fun setDeEsser(enabled: Boolean, thresholdDb: Float) {
        engine.deEsser.enabled = enabled
        engine.deEsser.thresholdDb = thresholdDb
    }
    fun setSaturation(enabled: Boolean, drive: Float) {
        engine.saturation.enabled = enabled
        engine.saturation.drive = drive
    }
    fun setLimiterCeilingDb(ceilingDb: Float) { engine.outputLimiter.ceilingDb = ceilingDb }
    fun setBypassed(bypassed: Boolean) { engine.bypassed = bypassed }

    fun selectPreset(preset: AudioPreset) {
        activePresetId = preset.id
        engine.applyPreset(preset)
    }

    fun reset() {
        activePresetId = AudioPresets.FLAT.id
        engine.resetToDefaults()
    }
}
