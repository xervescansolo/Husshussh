package com.discord.nyxoraz

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import androidx.core.view.children
import com.discord.R

class NyxorazActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusText: TextView
    private lateinit var statusDot: android.view.View
    private lateinit var meterL: ProgressBar
    private lateinit var meterR: ProgressBar
    private lateinit var latency: TextView
    private val rows = mutableListOf<Triple<Int, TextView, SeekBar>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nyxoraz)

        statusText = findViewById(R.id.nx_status_text)
        statusDot = findViewById(R.id.nx_status_dot)
        meterL = findViewById(R.id.nx_meter_l)
        meterR = findViewById(R.id.nx_meter_r)
        latency = findViewById(R.id.nx_latency)

        findViewById<ImageButton>(R.id.nx_close).setOnClickListener { finish() }
        var locked = false
        findViewById<ImageButton>(R.id.nx_lock).setOnClickListener {
            locked = !locked
            rows.forEach { it.third.isEnabled = !locked }
        }

        val profile = findViewById<Spinner>(R.id.nx_profile)
        profile.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Custom", "Clean Boost", "Loud & Clear", "Broadcast", "Night Mode"))

        val sections = findViewById<LinearLayout>(R.id.nx_sections)
        var section = ""
        NyxorazDsp.controls.forEachIndexed { i, c ->
            if (c.section != section) {
                section = c.section
                val header = TextView(this).apply {
                    text = section
                    setTextColor(resources.getColor(R.color.nx_accent, theme))
                    textSize = 11f
                    setPadding(0, 28, 0, 4)
                }
                sections.addView(header)
            }
            val row = layoutInflater.inflate(R.layout.nx_row_slider, sections, false)
            val name = row.findViewById<TextView>(R.id.nx_row_name)
            val value = row.findViewById<TextView>(R.id.nx_row_value)
            val bar = row.findViewById<SeekBar>(R.id.nx_row_bar)
            bar.isEnabled = c.ready
            name.alpha = if (c.ready) 1f else 0.4f
            fun sync() {
                bar.progress = ((NyxorazDsp.values[i] - c.min) / (c.max - c.min) * 1000).toInt()
                name.text = if (c.ready) c.name else "${c.name}  (soon)"
                value.text = "%.1f%s".format(NyxorazDsp.values[i], c.unit)
            }
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    if (!user) return
                    NyxorazDsp.values[i] = c.min + (c.max - c.min) * p / 1000f
                    sync()
                }
                override fun onStartTrackingTouch(s: SeekBar) = Unit
                override fun onStopTrackingTouch(s: SeekBar) = Unit
            })
            sync()
            rows += Triple(i, value, bar)
            sections.addView(row)
        }

        val buttons = findViewById<GridLayout>(R.id.nx_buttons)
        fun addButton(label: String, toggles: Boolean, action: (Button) -> Unit) {
            val b = Button(this).apply {
                text = label
                background = resources.getDrawable(R.drawable.nx_button_bg, theme)
                setTextColor(Color.WHITE)
                textSize = 11f
                isAllCaps = false
            }
            b.setOnClickListener {
                action(b)
                if (toggles) { b.isSelected = !b.isSelected }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0; height = 110
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(4, 4, 4, 4)
            }
            buttons.addView(b, lp)
        }
        addButton("Turbo", true) { NyxorazDsp.turbo = !NyxorazDsp.turbo }
        addButton("Bypass", true) { NyxorazDsp.bypass = !NyxorazDsp.bypass }
        addButton("Mute", true) { NyxorazDsp.mute = !NyxorazDsp.mute }
        addButton("Reset", false) {
            NyxorazDsp.reset()
            rows.forEach { (i, value, bar) ->
                val c = NyxorazDsp.controls[i]
                bar.progress = ((NyxorazDsp.values[i] - c.min) / (c.max - c.min) * 1000).toInt()
                value.text = "%.1f%s".format(NyxorazDsp.values[i], c.unit)
            }
        }
        addButton("Undo", false) {}
        addButton("Redo", false) {}
        addButton("A/B: A", true) {}
        addButton("Auto", true) {}
        addButton("Rec", true) {}
        addButton("MIDI", false) {}
        addButton("Sync", true) {}
        addButton("Presets", false) {}
        addButton("Copy Clip", false) {}
        addButton("Paste Clip", false) {}
        addButton("Save File", false) {}
        addButton("Load File", false) {}

        tick()
    }

    private fun tick() {
        val wasActive = NyxorazHook.frames > 0
        val live = NyxorazHook.frames != lastFrames
        lastFrames = NyxorazHook.frames
        statusText.text = if (NyxorazDsp.mute) "MUTED" else if (!wasActive) "WAITING FOR MIC" else if (live) "LIVE" else "MIC IDLE"
        statusDot.setBackgroundColor(if (live) resources.getColor(R.color.nx_safe, theme) else resources.getColor(R.color.nx_text_dim, theme))
        val level = (NyxorazDsp.peak * 100).toInt().coerceIn(0, 100)
        meterL.progress = level; meterR.progress = level
        latency.text = "%.1fms".format(if (live) 2.7f else 0f)
        handler.postDelayed(::tick, 200)
    }

    private var lastFrames = 0L

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
