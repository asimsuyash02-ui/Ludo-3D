package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class VibrationLevel(val label: String, val multiplier: Float, val maxAmplitude: Int) {
    OFF("Off", 0f, 0),
    LOW("Low", 0.45f, 65),
    MODERATE("Moderate", 0.80f, 130),
    HIGH("High", 1.15f, 225);

    companion object {
        fun fromRaw(raw: String?): VibrationLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MODERATE
    }
}

/**
 * Warm, cozy tabletop sound design crafted specifically for Ludo & Snakes & Ladders.
 * Synthesized at 44.1 kHz with smooth attack ramps, low-pass filtering, velvety felt-mat
 * dice shakes, gentle marimba harmonics, and balanced volume.
 */
class FeedbackManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var soundEnabled: Boolean = true
    var vibrationLevel: VibrationLevel = VibrationLevel.MODERATE
    var hapticsEnabled: Boolean
        get() = vibrationLevel != VibrationLevel.OFF
        set(value) {
            if (!value) vibrationLevel = VibrationLevel.OFF
            else if (vibrationLevel == VibrationLevel.OFF) vibrationLevel = VibrationLevel.MODERATE
        }

    private val sampleRate = 44100
    private val hopCounter = AtomicInteger(0)

    // Pre-synthesized warm felt-mat & wooden tabletop PCM sounds
    private val diceRollPcm: ShortArray by lazy { buildVelvetCupDiceRoll() }
    private val chatPopPcm: ShortArray by lazy { buildSoftChatPop() }
    private val leaveBasePcm: ShortArray by lazy { buildLeaveBaseMarimba() }
    private val stepHopsPcm: List<ShortArray> by lazy {
        // Gentle pentatonic pitch variations so hopping sounds rhythmic, never robotic
        listOf(270.0, 294.0, 320.0, 305.0).map { buildSoftPawnTap(it) }
    }
    private val capturePcm: ShortArray by lazy { buildCaptureKnock() }
    private val ladderPcm: ShortArray by lazy {
        buildMarimbaPhrase(doubleArrayOf(329.63, 392.00, 440.00, 523.25), stepSec = 0.085, gain = 0.25)
    }
    private val snakePcm: ShortArray by lazy { buildSoftSnakeGlide() }
    private val victoryPcm: ShortArray by lazy { buildWarmVictoryChord() }

    private fun playPcm(samples: ShortArray) {
        if (!soundEnabled) return
        scope.launch {
            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / sampleRate + 80L
                Thread.sleep(durationMs)
                track.stop()
            } catch (_: Exception) {
                // Safe no-op on restricted audio environments
            } finally {
                runCatching { track?.release() }
            }
        }
    }

    /** Smooth one-pole low-pass filter to remove harsh digital edges and add wooden warmth. */
    private fun lowPass(samples: DoubleArray, cutoffHz: Double): DoubleArray {
        val rc = 1.0 / (2.0 * PI * cutoffHz)
        val dt = 1.0 / sampleRate
        val alpha = dt / (rc + dt)
        val out = DoubleArray(samples.size)
        var prev = 0.0
        for (i in samples.indices) {
            prev += alpha * (samples[i] - prev)
            out[i] = prev
        }
        return out
    }

    /** Smooth cosine attack + release fade so every sound starts and ends click-free. */
    private fun attackEnvelope(t: Double, duration: Double, attackSec: Double, decayRate: Double): Double {
        val attack = if (t < attackSec) 0.5 * (1.0 - cos(PI * (t / attackSec))) else 1.0
        val releaseWindow = 0.014
        val release = if (t > duration - releaseWindow) {
            val rem = ((duration - t) / releaseWindow).coerceIn(0.0, 1.0)
            0.5 * (1.0 - cos(PI * rem))
        } else 1.0
        return attack * exp(-t * decayRate) * release
    }

    private fun toPcm16(buffer: DoubleArray, masterGain: Double): ShortArray {
        val out = ShortArray(buffer.size)
        for (i in buffer.indices) {
            val clamped = (buffer[i] * masterGain).coerceIn(-0.92, 0.92)
            out[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /**
     * Soft leather dice-cup swirl followed by a warm muffled felt-mat landing thud.
     * Completely free of sharp high-pitched clicks — cozy even on repeated rolls.
     */
    private fun buildVelvetCupDiceRoll(): ShortArray {
        val duration = 0.44
        val total = (sampleRate * duration).toInt()
        val buf = DoubleArray(total)
        val rng = Random(42)

        // Part 1: Three velvety shaker whooshes (leather cup swirl)
        val swishCenters = doubleArrayOf(0.055, 0.135, 0.215)
        val swishWidths = doubleArrayOf(0.036, 0.034, 0.038)
        val swishGains = doubleArrayOf(0.45, 0.65, 0.50)

        var noiseLp = 0.0
        var noiseHpPrev = 0.0
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            // Smooth pink-ish filtered grain (band-limited noise, zero hiss)
            val white = rng.nextDouble() * 2.0 - 1.0
            noiseLp += 0.18 * (white - noiseLp)
            val grain = noiseLp - noiseHpPrev
            noiseHpPrev = noiseHpPrev * 0.88 + noiseLp * 0.12

            var env = 0.0
            for (k in swishCenters.indices) {
                val d = (t - swishCenters[k]) / swishWidths[k]
                env += swishGains[k] * exp(-d * d * 2.4)
            }
            buf[i] += grain * env * 1.15
        }

        // Part 2: Warm felt-mat double-settle thud when the die lands
        val thudTimes = doubleArrayOf(0.285, 0.355)
        val thudFreqs = doubleArrayOf(155.0, 128.0)
        val thudGains = doubleArrayOf(0.85, 0.40)
        for (idx in thudTimes.indices) {
            val start = (thudTimes[idx] * sampleRate).toInt()
            val len = (0.075 * sampleRate).toInt()
            var phase = 0.0
            for (j in 0 until len) {
                val p = start + j
                if (p >= total) break
                val t = j.toDouble() / sampleRate
                val f = thudFreqs[idx] * (1.0 + 0.35 * exp(-t * 58.0))
                phase += 2.0 * PI * f / sampleRate
                val env = attackEnvelope(t, 0.075, 0.004, 48.0)
                buf[p] += sin(phase) * env * thudGains[idx]
            }
        }

        return toPcm16(lowPass(buf, cutoffHz = 1280.0), masterGain = 0.34)
    }

    /** Gentle soft bubble pop for in-game chat messages. */
    private fun buildSoftChatPop(): ShortArray {
        val duration = 0.09
        val count = (sampleRate * duration).toInt()
        val buf = DoubleArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val f = 410.0 + 240.0 * (t / duration)
            phase += 2.0 * PI * f / sampleRate
            buf[i] = sin(phase) * attackEnvelope(t, duration, 0.004, 34.0)
        }
        return toPcm16(lowPass(buf, cutoffHz = 1400.0), masterGain = 0.20)
    }

    /** Ultra-gentle wooden pawn tap with subtle pitch variation for each step. */
    private fun buildSoftPawnTap(baseFreq: Double): ShortArray {
        val duration = 0.085
        val count = (sampleRate * duration).toInt()
        val buf = DoubleArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val freq = baseFreq * (1.0 + 0.22 * exp(-t * 60.0))
            phase += 2.0 * PI * freq / sampleRate
            val env = attackEnvelope(t, duration, 0.003, 44.0)
            buf[i] = sin(phase) * 0.85 + sin(phase * 2.0) * exp(-t * 80.0) * 0.15
            buf[i] *= env
        }
        return toPcm16(lowPass(buf, cutoffHz = 950.0), masterGain = 0.22)
    }

    /** Joyful warm marimba double-pop when a pawn leaves base on rolling a 6. */
    private fun buildLeaveBaseMarimba(): ShortArray {
        return buildMarimbaPhrase(doubleArrayOf(293.66, 392.00, 523.25), stepSec = 0.072, gain = 0.26)
    }

    /** Satisfying wooden "gotcha" knock + warm resolving chime when capturing a rival pawn. */
    private fun buildCaptureKnock(): ShortArray {
        val duration = 0.34
        val total = (sampleRate * duration).toInt()
        val buf = DoubleArray(total)

        // Subtle warm low thud (like knocking opponent's wooden piece off)
        val thudLen = (0.095 * sampleRate).toInt()
        var thudPhase = 0.0
        for (i in 0 until thudLen) {
            val t = i.toDouble() / sampleRate
            val f = 190.0 * (1.0 + 0.5 * exp(-t * 50.0))
            thudPhase += 2.0 * PI * f / sampleRate
            buf[i] += sin(thudPhase) * attackEnvelope(t, 0.095, 0.003, 36.0) * 0.90
        }

        // Smooth warm resolving marimba note right after the thud
        val notes = doubleArrayOf(392.00, 523.25)
        notes.forEachIndexed { idx, freq ->
            val start = ((0.065 + idx * 0.075) * sampleRate).toInt()
            val len = (0.18 * sampleRate).toInt()
            for (j in 0 until len) {
                val p = start + j
                if (p >= total) break
                val t = j.toDouble() / sampleRate
                val env = attackEnvelope(t, 0.18, 0.005, 16.0)
                val tone = sin(2.0 * PI * freq * t) * 0.84 + sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 28.0) * 0.16
                buf[p] += tone * env * 0.72
            }
        }
        return toPcm16(lowPass(buf, cutoffHz = 1250.0), masterGain = 0.32)
    }

    /** Rounded wooden marimba phrase for ladders, leaving base, and bonuses. */
    private fun buildMarimbaPhrase(notes: DoubleArray, stepSec: Double, gain: Double): ShortArray {
        val noteTail = 0.24
        val total = ((notes.size * stepSec + noteTail) * sampleRate).toInt()
        val buf = DoubleArray(total)
        notes.forEachIndexed { nIdx, freq ->
            val start = (nIdx * stepSec * sampleRate).toInt()
            val len = (noteTail * sampleRate).toInt()
            for (j in 0 until len) {
                val p = start + j
                if (p >= total) break
                val t = j.toDouble() / sampleRate
                val env = attackEnvelope(t, noteTail, 0.006, 15.0)
                val tone = sin(2.0 * PI * freq * t) * 0.86 +
                    sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 32.0) * 0.14
                buf[p] += tone * env * 0.75
            }
        }
        return toPcm16(lowPass(buf, cutoffHz = 1400.0), masterGain = gain)
    }

    /** Gentle soft descending glide for sliding down a snake (no harsh siren buzz). */
    private fun buildSoftSnakeGlide(): ShortArray {
        val duration = 0.36
        val count = (sampleRate * duration).toInt()
        val buf = DoubleArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = t / duration
            val smoothFrac = frac * frac * (3.0 - 2.0 * frac)
            val wobble = sin(2.0 * PI * 7.5 * t) * 9.0
            val freq = 420.0 - 210.0 * smoothFrac + wobble
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * frac).coerceAtLeast(0.0) * exp(-t * 2.2)
            buf[i] = sin(phase) * env * 0.85
        }
        return toPcm16(lowPass(buf, cutoffHz = 850.0), masterGain = 0.24)
    }

    /** Warm rounded celebratory chord roll when a player wins the match. */
    private fun buildWarmVictoryChord(): ShortArray {
        val notes = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 659.25) // Warm C major add octave
        val stepSec = 0.095
        val tailSec = 0.65
        val total = ((notes.size * stepSec + tailSec) * sampleRate).toInt()
        val buf = DoubleArray(total)
        notes.forEachIndexed { nIdx, freq ->
            val start = (nIdx * stepSec * sampleRate).toInt()
            val len = ((total - start).coerceAtMost((tailSec * sampleRate).toInt()))
            for (j in 0 until len) {
                val t = j.toDouble() / sampleRate
                val dur = len.toDouble() / sampleRate
                val env = attackEnvelope(t, dur, 0.008, 4.6)
                val tone = sin(2.0 * PI * freq * t) * 0.82 +
                    sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 14.0) * 0.14 +
                    sin(2.0 * PI * freq * 3.0 * t) * exp(-t * 22.0) * 0.04
                buf[start + j] += tone * env * 0.45
            }
        }
        return toPcm16(lowPass(buf, cutoffHz = 1650.0), masterGain = 0.30)
    }

    private fun vibrate(durationMs: Long, baseAmplitude: Int = 85) {
        val level = vibrationLevel
        if (level == VibrationLevel.OFF) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator ?: return
            val scaledMs = (durationMs * level.multiplier).toLong().coerceIn(8L, 260L)
            val scaledAmp = (baseAmplitude * level.multiplier).toInt().coerceIn(1, level.maxAmplitude.coerceAtLeast(1)).coerceIn(1, 255)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(scaledMs, scaledAmp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(scaledMs)
            }
        } catch (_: Exception) {}
    }

    fun previewVibration(level: VibrationLevel) {
        val previous = vibrationLevel
        vibrationLevel = level
        if (level != VibrationLevel.OFF) {
            vibrate(28L, 140)
        }
        // Keep chosen level if caller already updated it; otherwise restore
        vibrationLevel = level
        if (previous == VibrationLevel.OFF && level == VibrationLevel.OFF) return
    }

    fun playChatPop() {
        vibrate(10L, 45)
        playPcm(chatPopPcm)
    }

    fun playDiceRoll() {
        vibrate(28L, 110)
        playPcm(diceRollPcm)
    }

    fun playLeaveBase() {
        vibrate(32L, 120)
        playPcm(leaveBasePcm)
    }

    fun playStep() {
        vibrate(10L, 48)
        val idx = hopCounter.getAndIncrement() % stepHopsPcm.size
        playPcm(stepHopsPcm[idx])
    }

    fun playCapture() {
        vibrate(62L, 175)
        playPcm(capturePcm)
    }

    fun playLadderClimb() {
        vibrate(36L, 115)
        playPcm(ladderPcm)
    }

    fun playSnakeSlide() {
        vibrate(68L, 140)
        playPcm(snakePcm)
    }

    fun playVictory() {
        vibrate(130L, 200)
        playPcm(victoryPcm)
    }

    fun release() {
        scope.cancel()
    }
}
