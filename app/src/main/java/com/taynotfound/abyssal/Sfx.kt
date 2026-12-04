package com.taynotfound.abyssal

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.exp

/**
 * Kleine Klangmaschine: Alle Geräusche werden beim Start aus Rechteck-, Sinus- und Rauschwellen erzeugt
 * (keine Audiodateien). Klingt bewusst nach alter Spielkonsole.
 */
object Sfx {
    enum class S { SELECT, TAB, OPEN, CLOSE, PAGE, TOGGLE_ON, TOGGLE_OFF, POP, CLICK, DIG, SLAP, THUD, SPELL, HIT, DEATH, COIN, HORN, BLIP, BUILD, FANFARE, PICK, DROP, DENY, HEART, SPAWN, SOUL, STEP_IN }

    var enabled = true
    var volume = 0.75f

    /** Geräusch der Bedienung (Knöpfe, Reiter, Blätter) – einzeln abschaltbar. */
    fun ui(s: S) { if (Settings.uiSounds) play(s, 30) }
    private const val RATE = 22050
    private val tracks = HashMap<S, AudioTrack>()
    private val lastPlayed = HashMap<S, Long>()
    private var ready = false

    fun init() {
        if (ready) return
        ready = true
        try {
            for (s in S.entries) tracks[s] = makeTrack(synth(s))
        } catch (e: Throwable) {
            tracks.clear() // ohne Ton weiterspielen
        }
    }

    fun play(s: S, minGapMs: Long = 60) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - (lastPlayed[s] ?: 0L) < minGapMs) return
        lastPlayed[s] = now
        val t = tracks[s] ?: return
        try {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            t.reloadStaticData()
            t.setVolume(volume)
            t.play()
        } catch (_: Throwable) {}
    }

    private fun makeTrack(data: ShortArray): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(data.size * 2)
            .build()
        t.write(data, 0, data.size)
        return t
    }

    // ---------------------------------------------------------------- Klangerzeugung

    private var seed = 12345
    private fun noise(): Float { seed = seed * 1103515245 + 12345; return ((seed ushr 16) and 0x7fff) / 16384f - 1f }
    private fun square(phase: Double) = if ((phase % 1.0) < 0.5) 1f else -1f
    /** Dreieck mit 16 Stufen wie beim Konsolen-Chip, kein weicher Sinus. */
    private fun tri4(phase: Double): Float { val t = (4.0 * kotlin.math.abs(phase % 1.0 - 0.5) - 1.0).toFloat(); return kotlin.math.floor((t + 1f) * 7.5f) / 7.5f - 1f }

    private fun buf(sec: Float) = FloatArray((RATE * sec).toInt())

    /** Ton mit Frequenzverlauf f(t) und Hüllkurve. */
    private fun tone(out: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, vol: Float, wave: Int = 0, decay: Float = 6f) {
        var phase = 0.0
        val s0 = (start * RATE).toInt(); val n = (dur * RATE).toInt()
        for (i in 0 until n) {
            val k = s0 + i; if (k >= out.size) break
            val t = i.toFloat() / n
            val f = f0 + (f1 - f0) * t
            phase += f / RATE
            val v = when (wave) { 0 -> square(phase); 1 -> tri4(phase); else -> noise() }
            val env = exp(-decay * t) * minOf(1f, i / (RATE * 0.004f))
            out[k] += v * env * vol
        }
    }

    private fun synth(s: S): ShortArray {
        val b: FloatArray = when (s) {
            // Bedienung: kurze, klare Rechteck-Töne
            S.SELECT -> buf(0.07f).also { tone(it, 0f, 0.03f, 1200f, 1200f, 0.2f, 0, 6f); tone(it, 0.03f, 0.035f, 1600f, 1600f, 0.16f, 0, 8f) }
            S.TAB -> buf(0.06f).also { tone(it, 0f, 0.025f, 700f, 700f, 0.18f, 0, 5f); tone(it, 0.03f, 0.025f, 940f, 940f, 0.16f, 0, 5f) }
            S.OPEN -> buf(0.16f).also { tone(it, 0f, 0.14f, 260f, 780f, 0.16f, 0, 3f); tone(it, 0f, 0.05f, 0f, 0f, 0.08f, 2, 18f) }
            S.CLOSE -> buf(0.14f).also { tone(it, 0f, 0.12f, 700f, 240f, 0.15f, 0, 3f) }
            S.PAGE -> buf(0.18f).also { tone(it, 0f, 0.12f, 0f, 0f, 0.12f, 2, 9f); tone(it, 0.02f, 0.08f, 520f, 620f, 0.12f, 0, 6f) }
            S.TOGGLE_ON -> buf(0.12f).also { tone(it, 0f, 0.04f, 660f, 660f, 0.18f, 0, 4f); tone(it, 0.05f, 0.06f, 990f, 990f, 0.18f, 0, 5f) }
            S.TOGGLE_OFF -> buf(0.12f).also { tone(it, 0f, 0.04f, 990f, 990f, 0.16f, 0, 4f); tone(it, 0.05f, 0.06f, 520f, 520f, 0.16f, 0, 5f) }
            S.POP -> buf(0.06f).also { tone(it, 0f, 0.05f, 380f, 820f, 0.13f, 0, 7f) }
            S.CLICK -> buf(0.05f).also { tone(it, 0f, 0.04f, 900f, 700f, 0.25f, 0, 8f) }
            S.BLIP -> buf(0.035f).also { tone(it, 0f, 0.03f, 520f, 560f, 0.12f, 0, 4f) }
            S.DIG -> buf(0.12f).also { tone(it, 0f, 0.1f, 0f, 0f, 0.35f, 2, 14f); tone(it, 0f, 0.05f, 1400f, 900f, 0.18f, 0, 10f) }
            S.SLAP -> buf(0.12f).also { tone(it, 0f, 0.08f, 0f, 0f, 0.5f, 2, 18f); tone(it, 0f, 0.1f, 300f, 180f, 0.25f, 0, 9f) }
            S.THUD -> buf(0.3f).also { tone(it, 0f, 0.28f, 110f, 45f, 0.7f, 1, 7f); tone(it, 0f, 0.1f, 0f, 0f, 0.3f, 2, 20f) }
            S.SPELL -> buf(0.5f).also { tone(it, 0f, 0.45f, 0f, 0f, 0.25f, 2, 4f); tone(it, 0f, 0.4f, 220f, 880f, 0.2f, 0, 3f) }
            S.HIT -> buf(0.08f).also { tone(it, 0f, 0.07f, 420f, 160f, 0.22f, 0, 7f); tone(it, 0f, 0.03f, 0f, 0f, 0.2f, 2, 12f) }
            S.DEATH -> buf(0.4f).also { tone(it, 0f, 0.38f, 500f, 60f, 0.3f, 0, 4f) }
            S.COIN -> buf(0.3f).also { tone(it, 0f, 0.08f, 988f, 988f, 0.2f, 0, 2f); tone(it, 0.08f, 0.2f, 1319f, 1319f, 0.2f, 0, 5f) }
            S.BUILD -> buf(0.18f).also { tone(it, 0f, 0.06f, 0f, 0f, 0.4f, 2, 15f); tone(it, 0.05f, 0.12f, 200f, 200f, 0.25f, 0, 8f) }
            S.FANFARE -> buf(0.7f).also {
                tone(it, 0f, 0.14f, 523f, 523f, 0.18f, 0, 2f); tone(it, 0.14f, 0.14f, 659f, 659f, 0.18f, 0, 2f)
                tone(it, 0.28f, 0.4f, 784f, 784f, 0.2f, 0, 3f)
            }
            // Kreatur am Haken: kurzer Aufwärts-Triller
            S.PICK -> buf(0.12f).also { tone(it, 0f, 0.05f, 440f, 660f, 0.2f, 0, 3f); tone(it, 0.05f, 0.06f, 880f, 990f, 0.16f, 0, 6f) }
            // Absetzen: dumpfer Plumps
            S.DROP -> buf(0.16f).also { tone(it, 0f, 0.14f, 220f, 90f, 0.3f, 0, 8f); tone(it, 0f, 0.04f, 0f, 0f, 0.2f, 2, 20f) }
            // Geht nicht: zwei tiefe Schnarrtöne
            S.DENY -> buf(0.24f).also { tone(it, 0f, 0.08f, 150f, 150f, 0.22f, 0, 2f); tone(it, 0.11f, 0.11f, 110f, 110f, 0.22f, 0, 3f) }
            // Herzstein getroffen: tiefer Schlag mit Knacken
            S.HEART -> buf(0.35f).also { tone(it, 0f, 0.32f, 90f, 40f, 0.55f, 1, 6f); tone(it, 0f, 0.07f, 0f, 0f, 0.35f, 2, 16f); tone(it, 0.02f, 0.1f, 600f, 300f, 0.1f, 0, 10f) }
            // Kreatur oder Imp erscheint: aufsteigendes Arpeggio
            S.SPAWN -> buf(0.3f).also { for ((i, f) in listOf(523f, 659f, 784f, 1047f).withIndex()) tone(it, i * 0.05f, 0.08f, f, f, 0.13f, 0, 5f) }
            // Seele steigt auf: fallendes, schimmerndes Glissando
            S.SOUL -> buf(0.5f).also { tone(it, 0f, 0.45f, 1400f, 700f, 0.08f, 1, 4f); tone(it, 0.03f, 0.42f, 1410f, 705f, 0.06f, 0, 5f) }
            // Held tritt ein: Rüstungsklirren
            S.STEP_IN -> buf(0.18f).also { tone(it, 0f, 0.03f, 0f, 0f, 0.2f, 2, 25f); tone(it, 0f, 0.15f, 1250f, 1180f, 0.08f, 0, 9f); tone(it, 0.06f, 0.1f, 1660f, 1600f, 0.06f, 0, 12f) }
            S.HORN -> buf(1.1f).also {
                tone(it, 0f, 0.5f, 110f, 110f, 0.3f, 0, 1.5f); tone(it, 0f, 0.5f, 165f, 165f, 0.18f, 0, 1.5f)
                tone(it, 0.5f, 0.6f, 98f, 98f, 0.3f, 0, 2.5f); tone(it, 0.5f, 0.6f, 147f, 147f, 0.18f, 0, 2.5f)
            }
        }
        return ShortArray(b.size) { (b[it].coerceIn(-1f, 1f) * 30000).toInt().toShort() }
    }
}
