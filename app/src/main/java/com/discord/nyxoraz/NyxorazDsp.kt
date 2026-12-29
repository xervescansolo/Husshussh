package com.discord.nyxoraz

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

class Control(val section: String, val name: String, val min: Float, val max: Float,
              val def: Float, val unit: String, val ready: Boolean = true)

object NyxorazDsp {
    private const val G = "GAIN & DYNAMICS"
    private const val E = "EQ & TONE"
    private const val F = "EFFECTS"
    private const val S = "STEREO & PITCH"
    val controls = listOf(
        Control(G, "Input Gain", 1f, 8f, 1f, "x"), Control(G, "Loudness Drive", 0f, 100f, 0f, "%"),
        Control(G, "Noise Gate", 0f, 100f, 1f, ""), Control(G, "Noise Suppress", 0f, 100f, 0f, "%", false),
        Control(G, "Comp Threshold", -40f, 0f, 0f, "dB"), Control(G, "Comp Ratio", 1f, 20f, 1f, ":1"),
        Control(G, "Limiter Ceiling", -12f, 0f, 0f, "dB"), Control(G, "Trans. Attack", -100f, 100f, 0f, "", false),
        Control(G, "Trans. Sustain", -100f, 100f, 0f, "", false),
        Control(E, "EQ Low (200Hz)", -12f, 12f, 0f, "dB"), Control(E, "EQ Mid (1kHz)", -12f, 12f, 0f, "dB"),
        Control(E, "EQ High (6kHz)", -12f, 12f, 0f, "dB"), Control(E, "De-Esser", 0f, 100f, 0f, "%", false),
        Control(E, "Exciter", 0f, 100f, 0f, "%", false),
        Control(F, "Saturation", 0f, 100f, 0f, "%"), Control(F, "Bitrate Crush", 500f, 2500f, 2500f, ""),
        Control(F, "Reverb", 0f, 100f, 0f, "%", false), Control(F, "Delay Time", 0f, 1000f, 0f, "ms"),
        Control(F, "Delay Feedback", 0f, 90f, 0f, "%"), Control(F, "Delay Mix", 0f, 100f, 0f, "%"),
        Control(F, "Vocal Doubler", 0f, 100f, 0f, "%", false),
        Control(S, "Stereo Width", 0f, 200f, 100f, "%", false), Control(S, "Pitch Shift", -12f, 12f, 0f, "st", false))

    private val index = controls.withIndex().associate { it.value.name to it.index }
    val values = FloatArray(controls.size) { controls[it].def }
    @Volatile var bypass = false
    @Volatile var mute = false
    @Volatile var turbo = false
    @Volatile var peak = 0f

    private fun v(n: String) = values[index.getValue(n)]
    private fun amp(db: Float) = 10f.pow(db / 20f)

    private val low = FloatArray(2)
    private val high = FloatArray(2)
    private val env = FloatArray(2)
    private val delay = Array(2) { FloatArray(48001) }
    private val pos = IntArray(2)

    fun reset() {
        controls.forEachIndexed { i, c -> values[i] = c.def }
        low.fill(0f); high.fill(0f); env.fill(0f); delay.forEach { it.fill(0f) }
    }

    /** 16-bit little-endian PCM, processed in place. */
    fun process(buf: ByteBuffer, bytes: Int, rate: Int, channels: Int) {
        val pcm = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        if (mute) { for (i in 0 until bytes) pcm.put(i, 0); peak = 0f; return }
        if (bypass) return
        val gain = v("Input Gain") * (1f + v("Loudness Drive") / 25f) * (if (turbo) 2f else 1f)
        val gate = v("Noise Gate") / 1000f
        val thr = amp(v("Comp Threshold")); val slope = 1f - 1f / v("Comp Ratio")
        val ceil = amp(v("Limiter Ceiling"))
        val gl = amp(v("EQ Low (200Hz)")); val gm = amp(v("EQ Mid (1kHz)")); val gh = amp(v("EQ High (6kHz)"))
        val aLow = 1f - exp(-2f * PI.toFloat() * 200f / rate)
        val aHigh = 1f - exp(-2f * PI.toFloat() * min(6000f, rate * 0.45f) / rate)
        val release = exp(-1f / (0.08f * rate))
        val sat = v("Saturation") / 100f
        val crush = v("Bitrate Crush")
        val step = if (crush >= 2500f) 0f else 1f / (4f + crush / 20f)
        val d = (v("Delay Time") * rate / 1000f).toInt().coerceIn(0, 48000)
        val fb = v("Delay Feedback") / 100f; val mix = v("Delay Mix") / 100f
        var top = 0f
        for (i in 0 until bytes / 2) {
            val c = if (channels == 2) i and 1 else 0
            var x = pcm.getShort(i * 2) / 32768f
            env[c] = max(abs(x), env[c] * release)
            if (env[c] < gate) x = 0f
            low[c] += aLow * (x - low[c]); high[c] += aHigh * (x - high[c])
            x = low[c] * gl + (high[c] - low[c]) * gm + (x - high[c]) * gh
            val level = env[c]
            if (level > thr) x *= (thr / level).pow(slope)
            x *= gain
            if (sat > 0f) x = x * (1f - sat) + tanh(3f * x) * sat
            if (step > 0f) x = round(x / step) * step
            if (d > 0) {
                val line = delay[c]
                val old = line[(pos[c] - d + line.size) % line.size]
                line[pos[c]] = (x + old * fb).coerceIn(-1f, 1f)
                pos[c] = (pos[c] + 1) % line.size
                x += old * mix
            }
            x = x.coerceIn(-ceil, ceil)
            top = max(top, abs(x))
            pcm.putShort(i * 2, (x * 32767f).toInt().toShort())
        }
        peak = top
    }
}
