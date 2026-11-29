package com.bleu.tunneldash.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural game audio. Every sound is synthesised in code, so the app needs no audio files.
 *  - engine: a looping buzz whose pitch rises with speed
 *  - crash: impact click + noise crunch + low thump + metallic ring
 *  - close call: a quick whoosh with a bright "ding"
 * All calls are safe to make from the main thread and never throw (audio problems are ignored).
 */
internal class GameAudio {
    private val sampleRate = 22_050
    private var engine: AudioTrack? = null
    private var crash: AudioTrack? = null
    private var closeCall: AudioTrack? = null
    private var engineRunning = false
    private var released = false

    /** Builds all sounds ahead of time (call off the main thread) so nothing hitches mid-run. */
    @Synchronized
    fun warmUp() {
        engineTrack()
        crashTrack()
        closeCallTrack()
        coinTrack()
        powerTrack()
        shieldTrack()
    }

    @Synchronized
    fun startEngine() {
        if (released || engineRunning) return
        val t = engineTrack() ?: return
        runCatching {
            t.setVolume(0.35f)
            t.play()
            engineRunning = true
        }
    }

    @Synchronized
    fun stopEngine() {
        if (!engineRunning) return
        engineRunning = false
        runCatching { engine?.pause() }
    }

    /** [fraction] is 0..1 from base speed to top speed. */
    @Synchronized
    fun setSpeed(fraction: Float, running: Boolean) {
        if (!engineRunning) return
        val t = engine ?: return
        val rate = 0.9f + 0.9f * fraction.coerceIn(0f, 1f)
        val volume = if (running) 0.5f + 0.2f * fraction else 0.3f
        runCatching {
            t.playbackRate = (sampleRate * rate).toInt()
            t.setVolume(volume)
        }
    }

    @Synchronized
    fun playCrash() = playOnce(crashTrack(), 1f)

    @Synchronized
    fun playCloseCall() = playOnce(closeCallTrack(), 0.7f)

    @Synchronized
    fun playCoin() = playOnce(coinTrack(), 0.55f)

    @Synchronized
    fun playPowerUp() = playOnce(powerTrack(), 0.7f)

    @Synchronized
    fun playShieldBreak() = playOnce(shieldTrack(), 0.8f)

    @Synchronized
    fun release() {
        released = true
        engineRunning = false
        for (t in listOf(engine, crash, closeCall, coin, power, shield)) runCatching { t?.stop(); t?.release() }
        engine = null
        crash = null
        closeCall = null
        coin = null
        power = null
        shield = null
    }

    /* ---- internals ---- */

    private var coin: AudioTrack? = null
    private var power: AudioTrack? = null
    private var shield: AudioTrack? = null

    private fun engineTrack(): AudioTrack? {
        if (engine == null && !released) engine = buildTrack(engineSamples(), loop = true)
        return engine
    }

    private fun crashTrack(): AudioTrack? {
        if (crash == null && !released) crash = buildTrack(crashSamples(), loop = false)
        return crash
    }

    private fun closeCallTrack(): AudioTrack? {
        if (closeCall == null && !released) closeCall = buildTrack(closeCallSamples(), loop = false)
        return closeCall
    }

    private fun coinTrack(): AudioTrack? {
        if (coin == null && !released) coin = buildTrack(coinSamples(), loop = false)
        return coin
    }

    private fun powerTrack(): AudioTrack? {
        if (power == null && !released) power = buildTrack(powerSamples(), loop = false)
        return power
    }

    private fun shieldTrack(): AudioTrack? {
        if (shield == null && !released) shield = buildTrack(shieldSamples(), loop = false)
        return shield
    }

    private fun playOnce(track: AudioTrack?, volume: Float) {
        if (released || track == null) return
        runCatching {
            track.stop()
            track.reloadStaticData()
            track.setVolume(volume)
            track.play()
        }
    }

    private fun buildTrack(samples: ShortArray, loop: Boolean): AudioTrack? = runCatching {
        val track = AudioTrack.Builder()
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
        if (loop) track.setLoopPoints(0, samples.size, -1)
        track
    }.getOrNull()

    private fun toPcm(value: Double, gain: Double): Short =
        (value.coerceIn(-1.0, 1.0) * gain * Short.MAX_VALUE).toInt().toShort()

    /** One second of engine buzz. Every frequency is a whole number of Hz, so the loop is seamless. */
    private fun engineSamples(): ShortArray {
        val n = sampleRate
        val out = ShortArray(n)
        val f0 = 90.0
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val w = 2 * PI * f0 * t
            var s = sin(w) + 0.6 * sin(2 * w) + 0.45 * sin(3 * w) +
                0.3 * sin(4 * w) + 0.2 * sin(5 * w) + 0.12 * sin(6 * w)
            s *= 0.78 + 0.22 * sin(2 * PI * 6 * t) // slow wobble gives it a rough idle
            out[i] = toPcm(s / 2.7, 0.8)
        }
        return out
    }

    private fun crashSamples(): ShortArray {
        val n = (sampleRate * 1.1).toInt()
        val out = ShortArray(n)
        val rnd = Random(7)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val noise = rnd.nextDouble() * 2 - 1
            // Crunch: noise that starts bright and gets darker as it dies away
            lp += (0.65 * exp(-t * 4.0) + 0.06) * (noise - lp)
            val crunch = lp * exp(-t * 5.5)
            // Thump: a sine that drops in pitch
            phase += 2 * PI * (70 + 220 * exp(-t * 9.0)) / sampleRate
            val thump = sin(phase) * exp(-t * 6.0)
            // Metallic ring
            val ring = (sin(2 * PI * 310 * t) + 0.6 * sin(2 * PI * 497 * t)) * exp(-t * 14.0) * 0.25
            // Sharp impact click
            val click = if (i < 120) (rnd.nextDouble() * 2 - 1) * (1 - i / 120.0) else 0.0
            out[i] = toPcm(crunch * 1.6 + thump * 0.9 + ring + click * 0.8, 0.9)
        }
        return out
    }

    private fun closeCallSamples(): ShortArray {
        val dur = 0.38
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rnd = Random(11)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val env = sin(PI * t / dur).let { it * it }
            val noise = rnd.nextDouble() * 2 - 1
            lp += (0.05 + 0.45 * env) * (noise - lp)      // brightness swells then fades: "whoosh"
            val whoosh = lp * env * 2.2
            val td = t - 0.05
            val ding = if (td > 0) {
                (sin(2 * PI * 1320 * td) + 0.4 * sin(2 * PI * 1760 * td)) * exp(-td * 18.0) * 0.35
            } else 0.0
            out[i] = toPcm(whoosh + ding, 0.8)
        }
        return out
    }

    /** Short bright "bling" for coin pickups — two quick bell partials. */
    private fun coinSamples(): ShortArray {
        val dur = 0.16
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val env = exp(-t * 22.0)
            val s = sin(2 * PI * 1568 * t) * 0.7 + sin(2 * PI * 2093 * t) * 0.45 +
                sin(2 * PI * 3136 * t) * 0.2 * exp(-t * 40.0)
            out[i] = toPcm(s * env, 0.75)
        }
        return out
    }

    /** Rising four-note chime for power-up pickups. */
    private fun powerSamples(): ShortArray {
        val dur = 0.42
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5) // C5 E5 G5 C6
        val noteLen = dur / notes.size
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val idx = minOf(notes.size - 1, (t / noteLen).toInt())
            val f = notes[idx]
            val localT = t - idx * noteLen
            val env = exp(-localT * 9.0) * sin(PI * minOf(1.0, localT / noteLen * 3))
            val s = sin(2 * PI * f * t) + 0.35 * sin(2 * PI * f * 2 * t)
            out[i] = toPcm(s * env, 0.7)
        }
        return out
    }

    /** Glassy shatter for a popped shield: noise burst + falling metallic tone. */
    private fun shieldSamples(): ShortArray {
        val dur = 0.45
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rnd = Random(23)
        var lp = 0.0
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val noise = rnd.nextDouble() * 2 - 1
            lp += (0.5 * exp(-t * 9.0) + 0.05) * (noise - lp)
            val glass = lp * exp(-t * 7.0) * 1.4
            phase += 2 * PI * (1400 - 900 * minOf(1.0, t * 3.0)) / sampleRate
            val tone = sin(phase) * exp(-t * 9.0) * 0.5
            out[i] = toPcm(glass + tone, 0.85)
        }
        return out
    }
}
