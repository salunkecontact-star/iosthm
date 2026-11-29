package com.example.iostheme

import android.content.Context
import android.media.*
import android.net.Uri
import kotlin.math.*

/** Synthesized iOS-style sounds (no audio files needed) + optional custom notification sound. */
object Sound {
    private const val SR = 44100

    private fun tone(decay: Double, vararg n: Pair<Double, Int>): ShortArray {
        val a = ShortArray(n.sumOf { SR * it.second / 1000 })
        var o = 0
        for ((f, ms) in n) {
            for (i in 0 until SR * ms / 1000) {
                val t = i.toDouble() / SR
                val env = min(1.0, t / 0.002) * exp(-t * decay)
                val s = (sin(2 * PI * f * t) + 0.3 * sin(4 * PI * f * t)) * env
                a[o++] = (s * 0.5 * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return a
    }

    private class Clip(private val data: ShortArray) {
        private var t: AudioTrack? = null
        fun play() {
            runCatching {
                val tr = t ?: AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                    )
                    .setBufferSizeInBytes(data.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC).build()
                    .also { it.write(data, 0, data.size); t = it }
                tr.stop(); tr.reloadStaticData(); tr.play()
            }
        }
    }

    private val click by lazy { Clip(tone(350.0, 1900.0 to 22)) }
    private val del by lazy { Clip(tone(350.0, 1350.0 to 22)) }
    private val mod by lazy { Clip(tone(350.0, 1550.0 to 22)) }
    private val chime by lazy { Clip(tone(12.0, 1319.0 to 110, 1568.0 to 110, 1976.0 to 350)) }

    /** Keyboard key sound: 0 = letter, 1 = delete, 2 = modifier / space / return. */
    fun key(type: Int) {
        when (type) { 0 -> click.play(); 1 -> del.play(); else -> mod.play() }
    }

    fun set(c: Context, uri: Uri) =
        c.getSharedPreferences("p", 0).edit().putString("sound", uri.toString()).apply()

    /** Notification / charge / connect sound: your picked file, else the built-in chime. */
    fun play(c: Context) {
        val s = c.getSharedPreferences("p", 0).getString("sound", null)
        if (s == null) { chime.play(); return }
        runCatching { RingtoneManager.getRingtone(c, Uri.parse(s)).play() }
    }
}
