package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin procedural WebAudio-equivalent PCM synthesizer running on its own thread.
 * Generates zero-asset fighting SFX (hits, counter-hits, clashes, low parry, armor absorb,
 * rage drops, KO gongs, announcer chimes) plus a subtle pulsing arcade BGM bed.
 */
class ForgeAudioSynth {
    private enum class SfxKind {
        HIT_LIGHT, HIT_HEAVY, COUNTER_HIT, BLOCK, CLASH,
        LOW_PARRY, POWER_CRUSH, ELECTRIC, RAGE_ART,
        ROUND_CHIME, KO_GONG, UI_TAP, SIDESTEP
    }

    private class ActiveVoice(
        val kind: SfxKind,
        var ageSamples: Int = 0,
        val durationSamples: Int
    )

    private val queue = ConcurrentLinkedQueue<SfxKind>()
    private val voices = ArrayList<ActiveVoice>(16)
    private val random = Random(91)

    @Volatile private var running = false
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var bgmVolume: Float = 0.35f
    @Volatile var bgmActive: Boolean = false

    private var audioThread: Thread? = null
    private var bgmSample: Long = 0L

    @Synchronized
    fun start() {
        if (running) return
        running = true
        audioThread = Thread(::renderLoop, "ForgeAudioSynth").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
            start()
        }
    }

    @Synchronized
    fun stop() {
        running = false
        val t = audioThread
        audioThread = null
        t?.interrupt()
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(200L)
            } catch (_: InterruptedException) {
            }
        }
    }

    fun playHit(isCounter: Boolean, isHeavy: Boolean) {
        queue.offer(
            when {
                isCounter -> SfxKind.COUNTER_HIT
                isHeavy -> SfxKind.HIT_HEAVY
                else -> SfxKind.HIT_LIGHT
            }
        )
    }

    fun playBlock() = queue.offer(SfxKind.BLOCK)
    fun playClash() = queue.offer(SfxKind.CLASH)
    fun playLowParry() = queue.offer(SfxKind.LOW_PARRY)
    fun playPowerCrush() = queue.offer(SfxKind.POWER_CRUSH)
    fun playElectric() = queue.offer(SfxKind.ELECTRIC)
    fun playRageArt() = queue.offer(SfxKind.RAGE_ART)
    fun playRoundChime() = queue.offer(SfxKind.ROUND_CHIME)
    fun playKo() = queue.offer(SfxKind.KO_GONG)
    fun playUiTap() = queue.offer(SfxKind.UI_TAP)
    fun playSidestep() = queue.offer(SfxKind.SIDESTEP)

    private fun renderLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormatBuilderCompat.build(sampleRate)
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 2)
                .build()
        } catch (_: Exception) {
            running = false
            return
        }

        val chunk = ShortArray(512)
        try {
            track.play()
            while (running) {
                while (true) {
                    val next = queue.poll() ?: break
                    if (voices.size < 14) {
                        voices.add(ActiveVoice(next, 0, durationFor(next, sampleRate)))
                    }
                }

                val sfxGain = sfxVolume.coerceIn(0f, 1f)
                val bgmGain = if (bgmActive) bgmVolume.coerceIn(0f, 1f) * 0.22f else 0f

                for (i in chunk.indices) {
                    var mix = 0f

                    // Subtle dark industrial synth bass pulse BGM
                    if (bgmGain > 0.001f) {
                        val t = bgmSample.toFloat() / sampleRate
                        val step = ((t * 4.0).toInt()) % 16
                        val root = when {
                            step < 8 -> 55.0f
                            step < 12 -> 65.4f
                            else -> 49.0f
                        }
                        val gate = 1f - ((t * 4.0f) % 1f)
                        val bass = sin(2.0 * PI * root * t).toFloat() * gate * gate
                        val kickEnv = if (step % 4 == 0) (1f - ((t * 4.0f) % 1f)).let { it * it * it } else 0f
                        val kick = sin(2.0 * PI * (48f + kickEnv * 110f) * t).toFloat() * kickEnv
                        mix += (bass * 0.55f + kick * 0.65f) * bgmGain
                        bgmSample++
                    }

                    // Active SFX voices
                    var vIdx = voices.size - 1
                    while (vIdx >= 0) {
                        val v = voices[vIdx]
                        val progress = v.ageSamples.toFloat() / v.durationSamples.toFloat()
                        if (progress >= 1f) {
                            voices.removeAt(vIdx)
                        } else {
                            mix += synthesizeVoice(v.kind, v.ageSamples.toFloat() / sampleRate, progress) * sfxGain
                            v.ageSamples++
                        }
                        vIdx--
                    }

                    val clamped = mix.coerceIn(-0.98f, 0.98f)
                    chunk[i] = (clamped * 32767f).toInt().toShort()
                }

                track.write(chunk, 0, chunk.size)
            }
        } catch (_: Exception) {
            // Safely release on interruption or device audio error
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun durationFor(kind: SfxKind, sr: Int): Int = when (kind) {
        SfxKind.HIT_LIGHT -> (sr * 0.14f).toInt()
        SfxKind.HIT_HEAVY -> (sr * 0.24f).toInt()
        SfxKind.COUNTER_HIT -> (sr * 0.42f).toInt()
        SfxKind.BLOCK -> (sr * 0.12f).toInt()
        SfxKind.CLASH -> (sr * 0.36f).toInt()
        SfxKind.LOW_PARRY -> (sr * 0.32f).toInt()
        SfxKind.POWER_CRUSH -> (sr * 0.22f).toInt()
        SfxKind.ELECTRIC -> (sr * 0.28f).toInt()
        SfxKind.RAGE_ART -> (sr * 0.68f).toInt()
        SfxKind.ROUND_CHIME -> (sr * 0.45f).toInt()
        SfxKind.KO_GONG -> (sr * 0.95f).toInt()
        SfxKind.UI_TAP -> (sr * 0.05f).toInt()
        SfxKind.SIDESTEP -> (sr * 0.11f).toInt()
    }

    private fun synthesizeVoice(kind: SfxKind, t: Float, p: Float): Float {
        val env = (1f - p) * (1f - p)
        val noise = random.nextFloat() * 2f - 1f
        return when (kind) {
            SfxKind.HIT_LIGHT -> {
                val thump = sin(2.0 * PI * (150.0 - p * 95.0) * t).toFloat()
                (thump * 0.55f + noise * 0.35f) * env
            }
            SfxKind.HIT_HEAVY -> {
                val thump = sin(2.0 * PI * (115.0 - p * 78.0) * t).toFloat()
                (thump * 0.72f + noise * 0.45f) * env
            }
            SfxKind.COUNTER_HIT -> {
                val sub = sin(2.0 * PI * (92.0 - p * 56.0) * t).toFloat()
                val ring = sin(2.0 * PI * (480.0 - p * 180.0) * t).toFloat()
                (sub * 0.80f + ring * 0.28f + noise * 0.38f) * env
            }
            SfxKind.BLOCK -> {
                val wood = sin(2.0 * PI * (240.0 - p * 110.0) * t).toFloat()
                (wood * 0.45f + noise * 0.22f) * env
            }
            SfxKind.CLASH -> {
                val m1 = sin(2.0 * PI * 760.0 * t).toFloat()
                val m2 = sin(2.0 * PI * 1143.0 * t).toFloat()
                val m3 = sin(2.0 * PI * 1620.0 * t).toFloat()
                (m1 * 0.35f + m2 * 0.32f + m3 * 0.25f + noise * 0.25f) * env
            }
            SfxKind.LOW_PARRY -> {
                val chime1 = sin(2.0 * PI * (880.0 + p * 220.0) * t).toFloat()
                val chime2 = sin(2.0 * PI * (1320.0) * t).toFloat()
                (chime1 * 0.45f + chime2 * 0.38f) * env
            }
            SfxKind.POWER_CRUSH -> {
                val bass = sin(2.0 * PI * (140.0 - p * 50.0) * t).toFloat()
                val grit = sin(2.0 * PI * 290.0 * t).toFloat()
                (bass * 0.62f + grit * 0.28f) * env
            }
            SfxKind.ELECTRIC -> {
                val zap = sin(2.0 * PI * (340.0 + sin(t * 90.0) * 180.0) * t).toFloat()
                (zap * 0.38f + noise * 0.42f) * env
            }
            SfxKind.RAGE_ART -> {
                val drop = sin(2.0 * PI * (110.0 - p * 72.0) * t).toFloat()
                val shimmer = sin(2.0 * PI * (520.0 + p * 280.0) * t).toFloat()
                (drop * 0.78f + shimmer * 0.26f + noise * 0.18f) * (1f - p * 0.9f)
            }
            SfxKind.ROUND_CHIME -> {
                val bell1 = sin(2.0 * PI * 523.25 * t).toFloat()
                val bell2 = sin(2.0 * PI * 783.99 * t).toFloat()
                (bell1 * 0.45f + bell2 * 0.30f) * env
            }
            SfxKind.KO_GONG -> {
                val gong = sin(2.0 * PI * 112.0 * t).toFloat() * 0.55f +
                    sin(2.0 * PI * 168.0 * t).toFloat() * 0.32f +
                    sin(2.0 * PI * 244.0 * t).toFloat() * 0.20f +
                    noise * 0.12f * (1f - p)
                gong * (1f - p)
            }
            SfxKind.UI_TAP -> sin(2.0 * PI * (680.0 + p * 260.0) * t).toFloat() * 0.28f * env
            SfxKind.SIDESTEP -> noise * 0.24f * sin(p * PI.toFloat())
        }
    }

    private object AudioFormatBuilderCompat {
        fun build(sampleRate: Int): AudioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
    }
}
