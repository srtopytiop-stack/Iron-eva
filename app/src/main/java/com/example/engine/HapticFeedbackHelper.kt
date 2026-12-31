package com.example.engine

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.audio.ForgeAudioSynth

/**
 * Bridges CombatEngine events to both procedural AudioTrack SFX and tactile Android haptics.
 */
class HapticFeedbackHelper(
    context: Context,
    private val audioSynth: ForgeAudioSynth
) : CombatEventListener {

    @Volatile
    var hapticsEnabled: Boolean = true

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    override fun onHit(isCounter: Boolean, isHeavy: Boolean) {
        audioSynth.playHit(isCounter, isHeavy)
        pulse(if (isCounter) 58L else if (isHeavy) 36L else 18L, if (isCounter) 255 else if (isHeavy) 195 else 115)
    }

    override fun onBlock() {
        audioSynth.playBlock()
        pulse(14L, 95)
    }

    override fun onClash() {
        audioSynth.playClash()
        pulse(72L, 255)
    }

    override fun onLowParry() {
        audioSynth.playLowParry()
        pulse(42L, 230)
    }

    override fun onPowerCrush() {
        audioSynth.playPowerCrush()
        pulse(32L, 200)
    }

    override fun onElectric() {
        audioSynth.playElectric()
        pulse(28L, 185)
    }

    override fun onRageArt() {
        audioSynth.playRageArt()
        pulse(110L, 255)
    }

    override fun onRoundStart() {
        audioSynth.playRoundChime()
    }

    override fun onKo() {
        audioSynth.playKo()
        pulse(135L, 255)
    }

    override fun onSidestep() {
        audioSynth.playSidestep()
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: SecurityException) {
        }
    }
}
