package com.discord.nyxoraz

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.widget.*

object NyxorazPanel {
    private val BG = Color.parseColor("#130D1F")
    private val ACCENT = Color.parseColor("#B46CFF")

    fun show(context: Context) {
        val dialog = Dialog(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(32, 32, 32, 32)
        }
        fun text(s: String, color: Int = Color.WHITE) = TextView(context).apply { text = s; setTextColor(color) }
        root.addView(text("Nyxoraz  Broadcast Console", ACCENT).apply { textSize = 18f })
        val refresh = mutableListOf<() -> Unit>()
        var section = ""
        NyxorazDsp.controls.forEachIndexed { i, c ->
            if (c.section != section) { section = c.section; root.addView(text("\n$section", ACCENT)) }
            val label = text("", if (c.ready) Color.WHITE else Color.GRAY)
            val bar = SeekBar(context).apply { max = 1000; isEnabled = c.ready }
            fun sync() {
                bar.progress = ((NyxorazDsp.values[i] - c.min) / (c.max - c.min) * 1000).toInt()
                label.text = if (c.ready) "%s   %.1f%s".format(c.name, NyxorazDsp.values[i], c.unit)
                             else "${c.name}   (soon)"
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
            sync(); refresh += ::sync
            root.addView(label); root.addView(bar)
        }
        val row = LinearLayout(context)
        fun button(name: String, action: (Button) -> Unit) = row.addView(Button(context).apply {
            text = name; setOnClickListener { action(this) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        fun mark(b: Button, on: Boolean) = b.setTextColor(if (on) ACCENT else Color.GRAY)
        button("Turbo") { NyxorazDsp.turbo = !NyxorazDsp.turbo; mark(it, NyxorazDsp.turbo) }
        button("Bypass") { NyxorazDsp.bypass = !NyxorazDsp.bypass; mark(it, NyxorazDsp.bypass) }
        button("Mute") { NyxorazDsp.mute = !NyxorazDsp.mute; mark(it, NyxorazDsp.mute) }
        button("Reset") { NyxorazDsp.reset(); refresh.forEach { f -> f() } }
        root.addView(row)
        dialog.setContentView(ScrollView(context).apply { addView(root) })
        dialog.show()
    }
}
