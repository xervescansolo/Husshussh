package dev.nyxoraz.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Lightweight zero-latency noise suppression stage:
 * - High-pass rumble filter (~85 Hz) to cut AC hum and handling thumps
 * - Adaptive noise-floor soft expander to attenuate stationary hiss
 */
class NoiseSuppressor : AudioProcessor {
    override val name: String = "Noise Suppression"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var prevIn = FloatArray(2)
    private var prevOut = FloatArray(2)
    private var noiseFloor = 0.002f
    private var env = 0f

    @Volatile var strength: Float = 0.5f
        set(value) { field = value.coerceIn(0f, 1f) }

    @Volatile var highPassHz: Float = 85f
        set(value) { field = value.coerceIn(40f, 200f) }

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        reset()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled || strength <= 0.001f) return
        val rc = 1.0f / (2.0f * PI.toFloat() * highPassHz)
        val dt = 1.0f / sampleRate.toFloat()
        val alpha = rc / (rc + dt)
        val attack = exp(-1.0 / (0.005 * sampleRate)).toFloat()
        val release = exp(-1.0 / (0.120 * sampleRate)).toFloat()

        for (frame in 0 until frameCount) {
            val base = frame * channels
            var framePeak = 0f
            for (ch in 0 until channels) {
                val x = buffer[base + ch]
                val y = alpha * (prevOut[ch] + x - prevIn[ch])
                prevIn[ch] = x
                prevOut[ch] = y
                buffer[base + ch] = y
                val a = abs(y)
                if (a > framePeak) framePeak = a
            }
            val envCoeff = if (framePeak > env) attack else release
            env = envCoeff * env + (1f - envCoeff) * framePeak

            if (env < noiseFloor * 1.4f) {
                noiseFloor = 0.999f * noiseFloor + 0.001f * env.coerceAtLeast(0.0005f)
            }
            val snrRatio = env / (noiseFloor + AudioMath.EPSILON)
            val targetGain = if (snrRatio >= 3.0f) {
                1.0f
            } else {
                val minGain = 1.0f - 0.85f * strength
                val t = ((snrRatio - 1.0f) / 2.0f).coerceIn(0f, 1f)
                minGain + (1.0f - minGain) * t
            }
            for (ch in 0 until channels) {
                buffer[base + ch] *= targetGain
            }
        }
    }

    override fun reset() {
        prevIn.fill(0f)
        prevOut.fill(0f)
        noiseFloor = 0.002f
        env = 0f
    }
}

/**
 * Split-band voice de-esser targeting harsh sibilance around 5.5–8 kHz.
 */
class DeEsser : AudioProcessor {
    override val name: String = "De-Esser"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var sidechainEnv: Float = 0f
    private var lpState: Float = 0f

    @Volatile var thresholdDb: Float = -24f
        set(value) { field = value.coerceIn(-48f, -6f) }

    @Volatile var maxReductionDb: Float = 6f
        set(value) { field = value.coerceIn(0f, 12f) }

    @Volatile var splitFreqHz: Float = 5500f
        set(value) { field = value.coerceIn(3000f, 9000f) }

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        reset()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled || maxReductionDb <= 0.1f) return
        val w = 2.0f * PI.toFloat() * splitFreqHz / sampleRate
        val lpCoeff = (1.0f - exp(-w.toDouble())).toFloat().coerceIn(0.05f, 0.95f)
        val attack = exp(-1.0 / (0.002 * sampleRate)).toFloat()
        val release = exp(-1.0 / (0.060 * sampleRate)).toFloat()

        for (frame in 0 until frameCount) {
            val base = frame * channels
            var mono = 0f
            for (ch in 0 until channels) mono += buffer[base + ch]
            mono /= channels

            lpState += lpCoeff * (mono - lpState)
            val highBand = mono - lpState
            val highAbs = abs(highBand)

            val c = if (highAbs > sidechainEnv) attack else release
            sidechainEnv = c * sidechainEnv + (1f - c) * highAbs

            val envDb = AudioMath.linearToDb(sidechainEnv)
            val excessDb = (envDb - thresholdDb).coerceAtLeast(0f)
            val reductionDb = (excessDb * 0.75f).coerceAtMost(maxReductionDb)
            val highGain = AudioMath.dbToLinear(-reductionDb)

            if (reductionDb > 0.05f) {
                for (ch in 0 until channels) {
                    val x = buffer[base + ch]
                    buffer[base + ch] = x - highBand * (1f - highGain)
                }
            }
        }
    }

    override fun reset() {
        sidechainEnv = 0f
        lpState = 0f
    }
}

/**
 * Gentle analog-style tanh soft saturation for voice warmth, normalized so unity
 * loudness is preserved and never creates harsh digital clipping.
 */
class Saturation : AudioProcessor {
    override val name: String = "Saturation"
    override var enabled: Boolean = false

    @Volatile var drive: Float = 0.25f
        set(value) { field = value.coerceIn(0f, 1f) }

    @Volatile var mix: Float = 0.35f
        set(value) { field = value.coerceIn(0f, 1f) }

    override fun prepare(sampleRate: Int, channels: Int) = Unit

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        if (!enabled || drive <= 0.001f || mix <= 0.001f) return
        val k = 1.0 + drive * 3.5
        val norm = tanh(k).toFloat().coerceAtLeast(0.1f)
        val total = frameCount * channels
        for (i in 0 until total) {
            val dry = buffer[i]
            val wet = (tanh(k * dry) / norm).toFloat()
            buffer[i] = dry + (wet - dry) * mix
        }
    }

    override fun reset() = Unit
}

/**
 * Always-last safety peak limiter preventing clipping or painfully loud output.
 * Default ceiling is -0.3 dBFS (0.966 linear).
 */
class OutputLimiter : AudioProcessor {
    override val name: String = "Output Limiter"
    override var enabled: Boolean = true

    private var sampleRate: Int = 48000
    private var gain: Float = 1.0f

    @Volatile var ceilingDb: Float = -0.3f
        set(value) { field = value.coerceIn(-12f, -0.1f) }

    @Volatile var releaseMs: Float = 60f
        set(value) { field = value.coerceIn(15f, 400f) }

    override fun prepare(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate.coerceAtLeast(8000)
        reset()
    }

    override fun process(buffer: FloatArray, frameCount: Int, channels: Int) {
        val ceiling = AudioMath.dbToLinear(ceilingDb)
        val releaseCoeff = exp(-1.0 / (0.001 * releaseMs * sampleRate)).toFloat()

        for (frame in 0 until frameCount) {
            val base = frame * channels
            if (enabled) {
                var peak = 0f
                for (ch in 0 until channels) {
                    val s = abs(buffer[base + ch])
                    if (s > peak) peak = s
                }
                val desiredGain = if (peak > ceiling) ceiling / peak else 1.0f
                gain = if (desiredGain < gain) {
                    desiredGain // instantaneous attack to prevent clipping
                } else {
                    releaseCoeff * gain + (1f - releaseCoeff) * desiredGain
                }
                for (ch in 0 until channels) {
                    val limited = buffer[base + ch] * gain
                    buffer[base + ch] = AudioMath.sanitize(limited).coerceIn(-ceiling, ceiling)
                }
            } else {
                // Hard safety guard even if user disables limiter
                for (ch in 0 until channels) {
                    buffer[base + ch] = AudioMath.sanitize(buffer[base + ch])
                }
            }
        }
    }

    override fun reset() {
        gain = 1.0f
    }
}
