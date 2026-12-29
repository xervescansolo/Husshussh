package com.discord.nyxoraz

import android.media.AudioRecord
import java.nio.ByteBuffer

object NyxorazHook {
    @Volatile var frames = 0L

    @JvmStatic
    fun run(thread: Any) {
        try {
            val owner = field(thread, "this$0") ?: return
            val buffer = field(owner, "byteBuffer") as? ByteBuffer ?: return
            val record = field(owner, "audioRecord") as? AudioRecord ?: return
            NyxorazDsp.process(buffer, buffer.capacity(), record.sampleRate, record.channelCount)
            frames++
        } catch (e: Exception) {
            android.util.Log.w("Nyxoraz", e)
        }
    }

    private fun field(o: Any, name: String): Any? =
        o.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(o)
}
