package com.jarvis.assistant.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a brief synthetic two-tone chime when opening a live voice session.
 */
object ChimePlayer {
    private const val SAMPLE_RATE = 24000

    fun playStartChime() {
        Thread({
            try {
                val tone1 = generateTone(587.33, 65, 0.16) // D5
                val gap = ShortArray(SAMPLE_RATE * 25 / 1000)
                val tone2 = generateTone(880.0, 95, 0.18) // A5
                val combined = ShortArray(tone1.size + gap.size + tone2.size)
                System.arraycopy(tone1, 0, combined, 0, tone1.size)
                System.arraycopy(gap, 0, combined, tone1.size, gap.size)
                System.arraycopy(tone2, 0, combined, tone1.size + gap.size, tone2.size)

                val byteLen = combined.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteLen)
                    .build()

                track.write(combined, 0, combined.size)
                track.play()
                Thread.sleep(260)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Chime is subtle feedback; ignore audio errors gracefully
            }
        }, "jarvis-chime").start()
    }

    private fun generateTone(freqHz: Double, durationMs: Int, amplitude: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val samples = ShortArray(count)
        val fadeSamples = (count * 0.18).toInt().coerceAtLeast(1)
        for (i in 0 until count) {
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val value = sin(2.0 * PI * freqHz * i / SAMPLE_RATE) * amplitude * env
            samples[i] = (value * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }
}
