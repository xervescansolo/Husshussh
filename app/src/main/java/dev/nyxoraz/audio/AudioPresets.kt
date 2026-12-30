package dev.nyxoraz.audio

/**
 * Serializable preset definition for Nyxoraz Audio Studio.
 */
data class AudioPreset(
    val id: String,
    val name: String,
    val inputGainDb: Float = 0f,
    val eqEnabled: Boolean = true,
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val compressorEnabled: Boolean = true,
    val compThresholdDb: Float = -18f,
    val compRatio: Float = 3.0f,
    val compMakeupDb: Float = 2.0f,
    val noiseSuppressionEnabled: Boolean = true,
    val noiseSuppressionStrength: Float = 0.5f,
    val noiseGateEnabled: Boolean = true,
    val gateThresholdDb: Float = -42f,
    val deEsserEnabled: Boolean = true,
    val deEsserThresholdDb: Float = -24f,
    val saturationEnabled: Boolean = false,
    val saturationDrive: Float = 0.25f,
    val limiterCeilingDb: Float = -0.3f,
)

object AudioPresets {
    val FLAT = AudioPreset(
        id = "flat",
        name = "Natural / Flat",
        inputGainDb = 0f,
        eqEnabled = false,
        compressorEnabled = false,
        noiseSuppressionEnabled = false,
        noiseGateEnabled = false,
        deEsserEnabled = false,
        saturationEnabled = false,
        limiterCeilingDb = -0.3f,
    )

    val PODCAST_VOICE = AudioPreset(
        id = "podcast",
        name = "Podcast Voice",
        inputGainDb = 2.0f,
        eqEnabled = true,
        eqLowDb = 2.0f,
        eqMidDb = 1.5f,
        eqHighDb = 2.5f,
        compressorEnabled = true,
        compThresholdDb = -20f,
        compRatio = 3.5f,
        compMakeupDb = 3.0f,
        noiseSuppressionEnabled = true,
        noiseSuppressionStrength = 0.55f,
        noiseGateEnabled = true,
        gateThresholdDb = -40f,
        deEsserEnabled = true,
        deEsserThresholdDb = -24f,
        saturationEnabled = true,
        saturationDrive = 0.2f,
        limiterCeilingDb = -0.5f,
    )

    val CRISP_STUDIO = AudioPreset(
        id = "crisp_studio",
        name = "Crisp Studio",
        inputGainDb = 1.5f,
        eqEnabled = true,
        eqLowDb = -1.5f,
        eqMidDb = 2.0f,
        eqHighDb = 3.5f,
        compressorEnabled = true,
        compThresholdDb = -18f,
        compRatio = 3.0f,
        compMakeupDb = 2.5f,
        noiseSuppressionEnabled = true,
        noiseSuppressionStrength = 0.45f,
        noiseGateEnabled = true,
        gateThresholdDb = -44f,
        deEsserEnabled = true,
        deEsserThresholdDb = -22f,
        saturationEnabled = false,
        limiterCeilingDb = -0.3f,
    )

    val NOISE_CUT = AudioPreset(
        id = "noise_cut",
        name = "Noise Cut",
        inputGainDb = 1.0f,
        eqEnabled = true,
        eqLowDb = -3.0f,
        eqMidDb = 1.5f,
        eqHighDb = 0.5f,
        compressorEnabled = true,
        compThresholdDb = -22f,
        compRatio = 4.0f,
        compMakeupDb = 2.0f,
        noiseSuppressionEnabled = true,
        noiseSuppressionStrength = 0.85f,
        noiseGateEnabled = true,
        gateThresholdDb = -36f,
        deEsserEnabled = true,
        deEsserThresholdDb = -24f,
        saturationEnabled = false,
        limiterCeilingDb = -0.5f,
    )

    val factoryPresets: List<AudioPreset> = listOf(
        FLAT,
        PODCAST_VOICE,
        CRISP_STUDIO,
        NOISE_CUT,
    )
}
