package com.taynotfound.abyssal

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Chip-Synthesizer im Stil alter 8-Bit-Konsolen. Reines Kotlin ohne Android, damit sich Lieder auch
 * im Test als WAV rendern lassen.
 *
 * Kanäle: zwei Pulswellen (Melodie, Begleitung), 4-Bit-Dreieck (Bass), Rauschen mit 15-Bit-Schieberegister
 * (Snare, Hi-Hat, Becken) und eine Dreieck-Bassdrum mit Tonhöhensturz (Kick, Tom).
 */
object Chip {
    const val RATE = 22050

    const val LEAD = 0
    const val HARM = 1
    const val BASS = 2
    const val NOISE = 3
    const val KICK = 4
    private const val CHANNELS = 5

    // Schlagzeug-„Noten“
    const val SNARE = 1; const val HAT = 2; const val OPEN = 3; const val CRASH = 4
    const val BD = 1; const val TOM = 2

    class Ev(val ch: Int, val step: Int, val len: Int, val note: Int, val vol: Float, val duty: Float)

    /** Ein Lied: Sechzehntel-Raster, Länge in Schritten, optional Schleife ab [loopStart]. */
    class Song(val name: String, val bpm: Float, val steps: Int, val loopStart: Int, val loop: Boolean, events: List<Ev>) {
        val byCh: Array<Array<Ev>> = Array(CHANNELS) { c -> events.filter { it.ch == c }.sortedBy { it.step }.toTypedArray() }
        val samplesPerStep = RATE * 60.0 / bpm / 4.0
        val seconds get() = steps * samplesPerStep / RATE
    }

    fun hz(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private class Voice {
        var ev: Ev? = null
        var t = 0            // Samples seit Anschlag
        var phase = 0.0
        var lenS = 0         // Haltedauer in Samples
        var lfsr = 1
        var nph = 0.0
        var tone = 0.0
        var freq = 0.0
        var clock = 0.0; var short = false; var dec = 0.1f
        fun start(e: Ev, sps: Double) {
            ev = e; t = 0; lenS = (e.len * sps).toInt()
            freq = hz(e.note)
            // Rauschparameter einmal je Anschlag statt je Sample
            when (e.note) {
                SNARE -> { clock = 9000.0; short = false; dec = 0.075f }
                HAT -> { clock = 22050.0; short = true; dec = 0.022f }
                OPEN -> { clock = 22050.0; short = true; dec = 0.13f }
                else -> { clock = 15000.0; short = false; dec = 0.55f }
            }
        }
    }

    /** Spielt ein Lied ab und mischt es in einen Puffer. */
    class Player(val song: Song) {
        private var pos = 0.0
        private var lastStep = -1
        private val idx = IntArray(CHANNELS)
        private val voices = Array(CHANNELS) { Voice() }
        private val echo = FloatArray((song.samplesPerStep * 3).toInt().coerceAtLeast(1))
        private var echoI = 0
        private var lp = 0f
        var finished = false; private set
        private var tail = 0

        fun render(out: FloatArray, n: Int, gain: Float) {
            if (finished) return
            val sps = song.samplesPerStep
            for (i in 0 until n) {
                val step = floor(pos / sps).toInt()
                if (step != lastStep) {
                    if (step >= song.steps) {
                        if (song.loop) {
                            pos -= (song.steps - song.loopStart) * sps
                            lastStep = song.loopStart - 1
                            for (c in 0 until CHANNELS) idx[c] = song.byCh[c].indexOfFirst { it.step >= song.loopStart }.let { if (it < 0) song.byCh[c].size else it }
                            continue
                        }
                        // Ausklingen lassen, dann fertig
                        if (++tail > RATE) { finished = true; return }
                    } else {
                        lastStep = step
                        for (c in 0 until CHANNELS) {
                            val evs = song.byCh[c]
                            while (idx[c] < evs.size && evs[idx[c]].step <= step) {
                                val e = evs[idx[c]++]
                                if (e.step == step) voices[c].start(e, sps)
                            }
                        }
                    }
                }
                var lead = sample(LEAD)
                // Hall-Echo nur auf der Melodie: punktierte Achtel
                val d = echo[echoI]
                echo[echoI] = lead + d * 0.32f
                echoI = (echoI + 1) % echo.size
                lead += d * 0.3f
                var s = lead + sample(HARM) + sample(BASS) + sample(NOISE) + sample(KICK)
                s *= 0.42f
                // leichter Tiefpass gegen schrilles Aliasing
                lp += (s - lp) * 0.62f
                out[i] += lp * gain
                pos += 1.0
            }
        }

        private fun sample(c: Int): Float {
            val v = voices[c]
            val e = v.ev ?: return 0f
            val sec = v.t / RATE.toFloat()
            v.t++
            return when (c) {
                LEAD, HARM -> {
                    var f = v.freq
                    if (c == LEAD && sec > 0.16f) f *= 1.0 + 0.0055 * sin(2 * PI * 5.6 * sec) // Vibrato bei langen Tönen
                    v.phase = (v.phase + f / RATE) % 1.0
                    val sq = if (v.phase < e.duty) 1f else -1f
                    val env = gate(v, sec, attack = 0.003f, decay = 0.14f, sustain = if (c == LEAD) 0.62f else 0.5f, release = 0.06f)
                    if (env <= 0f && v.t > v.lenS) v.ev = null
                    sq * env * e.vol
                }
                BASS -> {
                    v.phase = (v.phase + v.freq / RATE) % 1.0
                    val tri = (4.0 * abs(v.phase - 0.5) - 1.0).toFloat()
                    val q = floor((tri + 1f) * 7.5f) / 7.5f - 1f   // 16 Stufen wie beim Konsolen-Dreieck
                    val env = gate(v, sec, attack = 0.002f, decay = 0.2f, sustain = 0.85f, release = 0.025f)
                    if (env <= 0f && v.t > v.lenS) v.ev = null
                    q * env * e.vol
                }
                NOISE -> {
                    val dec = v.dec
                    v.nph += v.clock / RATE
                    while (v.nph >= 1.0) {
                        v.nph -= 1.0
                        val fb = (v.lfsr xor (v.lfsr shr (if (v.short) 6 else 1))) and 1
                        v.lfsr = (v.lfsr shr 1) or (fb shl 14)
                    }
                    var s = (if (v.lfsr and 1 == 1) 1f else -1f) * exp(-sec / dec)
                    if (e.note == SNARE) {
                        // Körper der Snare: kurzer Dreiecks-Ton
                        v.tone = (v.tone + 185.0 / RATE) % 1.0
                        s = s * 0.8f + (4.0 * abs(v.tone - 0.5) - 1.0).toFloat() * exp(-sec / 0.035f) * 0.7f
                    }
                    if (sec > dec * 7f) v.ev = null
                    s * e.vol
                }
                else -> {
                    val tom = e.note == TOM
                    val f = if (tom) 95.0 + 140.0 * exp(-sec / 0.05) else 42.0 + 120.0 * exp(-sec / 0.028)
                    v.phase = (v.phase + f / RATE) % 1.0
                    val tri = (4.0 * abs(v.phase - 0.5) - 1.0).toFloat()
                    val q = floor((tri + 1f) * 7.5f) / 7.5f - 1f
                    val dec = if (tom) 0.16f else 0.13f
                    if (sec > dec * 6f) v.ev = null
                    q * exp(-sec / dec) * e.vol * 1.5f
                }
            }
        }

        private fun gate(v: Voice, sec: Float, attack: Float, decay: Float, sustain: Float, release: Float): Float {
            val held = v.t <= v.lenS
            val a = if (sec < attack) sec / attack else sustain + (1f - sustain) * exp(-(sec - attack) / decay)
            if (held) return a
            val r = (v.t - v.lenS) / (RATE * release)
            return if (r >= 1f) 0f else a * (1f - r)
        }
    }

    /** Ganzes Lied (oder [maxSec] Sekunden) als Fließkomma-Samples, für Tests und Vorschau. */
    fun render(song: Song, maxSec: Float): FloatArray {
        val n = (maxSec * RATE).toInt()
        val out = FloatArray(n)
        val p = Player(song)
        var i = 0
        val buf = FloatArray(512)
        while (i < n && !p.finished) {
            buf.fill(0f)
            val k = minOf(512, n - i)
            p.render(buf, k, 1f)
            System.arraycopy(buf, 0, out, i, k)
            i += k
        }
        return out
    }
}

/**
 * Kleine Notationssprache für Lieder.
 * Melodie: "D5:4 A4:2 r:2 …" (Notenname mit Oktave, Länge in Sechzehnteln; r = Pause, | wird ignoriert).
 * Akkorde: "Dm Bb F C" (je ein Takt) oder mit Länge "Dm:8 C:8"; Arten: Dur, m, 7, sus4, dim.
 * Schlagzeug: 16 Zeichen je Takt: k Kick, s Snare, h Hat, o offene Hat, c Becken, t Tom,
 * x Kick+Hat, S Kick+Snare, X Kick+Becken, . nichts.
 */
class SongBuilder(private val name: String, private val bpm: Float, val barSteps: Int = 16) {
    private val ev = ArrayList<Chip.Ev>()
    private var maxStep = 0

    private fun add(ch: Int, step: Int, len: Int, note: Int, vol: Float, duty: Float = 0.5f) {
        ev += Chip.Ev(ch, step, len, note, vol, duty)
        maxStep = maxOf(maxStep, step + len)
    }

    private fun noteNum(s: String): Int {
        val semis = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
        var i = 1
        var n = semis[s[0]] ?: error("Note $s")
        if (i < s.length && s[i] == '#') { n++; i++ } else if (i < s.length && s[i] == 'b') { n--; i++ }
        val oct = s.substring(i).toInt()
        return 12 * (oct + 1) + n
    }

    /** Melodie ab Takt [bar]; gibt die Länge in Sechzehnteln zurück. */
    fun mel(ch: Int, bar: Int, text: String, vol: Float, duty: Float = 0.25f, transpose: Int = 0): Int {
        var step = bar * barSteps
        val start = step
        var len = 4
        for (tok in text.split(' ', '\n', '\t').filter { it.isNotBlank() && it != "|" }) {
            val parts = tok.split(':')
            if (parts.size > 1) len = parts[1].toInt()
            if (parts[0] != "r") add(ch, step, len, noteNum(parts[0]) + transpose, vol, duty)
            step += len
        }
        return step - start
    }

    private fun chords(text: String): List<Triple<Int, IntArray, Int>> {
        // (Grundton als Halbton 0..11, Akkordtöne relativ, Länge)
        val out = ArrayList<Triple<Int, IntArray, Int>>()
        for (tok in text.split(' ').filter { it.isNotBlank() && it != "|" }) {
            val parts = tok.split(':')
            val c = parts[0]
            val len = if (parts.size > 1) parts[1].toInt() else barSteps
            var i = 1
            var root = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)[c[0]] ?: error("Akkord $c")
            if (i < c.length && c[i] == '#') { root++; i++ } else if (i < c.length && c[i] == 'b') { root--; i++ }
            val q = c.substring(i)
            val tones = when (q) {
                "m" -> intArrayOf(0, 3, 7, 12)
                "7" -> intArrayOf(0, 4, 7, 10)
                "sus4" -> intArrayOf(0, 5, 7, 12)
                "dim" -> intArrayOf(0, 3, 6, 12)
                "5" -> intArrayOf(0, 7, 12, 19)
                else -> intArrayOf(0, 4, 7, 12)
            }
            out += Triple((root + 12) % 12, tones, len)
        }
        return out
    }

    fun bass(bar: Int, text: String, style: String, vol: Float = 0.9f, oct: Int = 2) {
        var step = bar * barSteps
        for ((root, tones, len) in chords(text)) {
            val r = 12 * (oct + 1) + root
            val fifth = r + tones[2]
            var i = 0
            while (i < len) {
                when (style) {
                    "whole" -> { add(Chip.BASS, step + i, len, r, vol); i = len }
                    "half" -> { add(Chip.BASS, step + i, 8, r, vol); i += 8 }
                    "pulse" -> { add(Chip.BASS, step + i, 3, if (i % 16 == 8) fifth else r, vol); i += 4 }
                    "walk" -> { add(Chip.BASS, step + i, 3, listOf(r, fifth, r + 12, fifth)[(i / 4) % 4], vol); i += 4 }
                    "drive" -> { add(Chip.BASS, step + i, 2, r, vol); i += 2 }
                    "octave" -> { add(Chip.BASS, step + i, 2, if ((i / 2) % 2 == 0) r else r + 12, vol); i += 2 }
                    "gallop" -> {
                        add(Chip.BASS, step + i, 2, r, vol); add(Chip.BASS, step + i + 2, 1, r, vol); add(Chip.BASS, step + i + 3, 1, if ((i / 4) % 2 == 1) r + 12 else r, vol)
                        i += 4
                    }
                    // Dreiertakt: Grundton auf der Eins
                    "waltz" -> { if (i % 12 == 0) add(Chip.BASS, step + i, 3, r, vol); i += 4 }
                    "drive16" -> { add(Chip.BASS, step + i, 1, if (i % 8 == 6) r + 12 else r, vol); i += 1 }
                    else -> error("Bass $style")
                }
            }
            step += len
        }
    }

    fun arp(bar: Int, text: String, style: String, vol: Float, duty: Float = 0.25f, oct: Int = 4) {
        var step = bar * barSteps
        for ((root, tones, len) in chords(text)) {
            val r = 12 * (oct + 1) + root
            val notes = tones.map { r + it }
            var i = 0
            while (i < len) {
                when (style) {
                    "up16" -> { add(Chip.HARM, step + i, 1, notes[i % 4], vol, duty); i += 1 }
                    "updown16" -> { add(Chip.HARM, step + i, 1, notes[intArrayOf(0, 1, 2, 3, 2, 1)[i % 6]], vol, duty); i += 1 }
                    "alberti" -> { add(Chip.HARM, step + i, 2, notes[intArrayOf(0, 2, 1, 2)[(i / 2) % 4]], vol, duty); i += 2 }
                    "slow" -> { add(Chip.HARM, step + i, 4, notes[(i / 4) % 4], vol, duty); i += 4 }
                    "stab" -> { if (i % 4 == 2) add(Chip.HARM, step + i, 1, notes[(i / 4) % 2 * 2], vol, duty); i += 1 }
                    "waltz" -> { if (i % 12 != 0) add(Chip.HARM, step + i, 3, notes[(i / 4) % 2 + 1], vol, duty); i += 4 }
                    "hold" -> { add(Chip.HARM, step + i, len, notes[1], vol, duty); i = len }
                    else -> error("Arp $style")
                }
            }
            step += len
        }
    }

    fun drums(bar: Int, text: String, vol: Float = 0.8f) {
        var step = bar * barSteps
        for (pat in text.split(' ', '\n').filter { it.isNotBlank() && it != "|" }) {
            for (ch in pat) {
                when (ch) {
                    'k' -> add(Chip.KICK, step, 1, Chip.BD, vol)
                    't' -> add(Chip.KICK, step, 1, Chip.TOM, vol)
                    's' -> add(Chip.NOISE, step, 1, Chip.SNARE, vol * 0.7f)
                    'h' -> add(Chip.NOISE, step, 1, Chip.HAT, vol * 0.35f)
                    'o' -> add(Chip.NOISE, step, 1, Chip.OPEN, vol * 0.35f)
                    'c' -> add(Chip.NOISE, step, 1, Chip.CRASH, vol * 0.45f)
                    'x' -> { add(Chip.KICK, step, 1, Chip.BD, vol); add(Chip.NOISE, step, 1, Chip.HAT, vol * 0.35f) }
                    'S' -> { add(Chip.KICK, step, 1, Chip.BD, vol); add(Chip.NOISE, step, 1, Chip.SNARE, vol * 0.7f) }
                    'X' -> { add(Chip.KICK, step, 1, Chip.BD, vol); add(Chip.NOISE, step, 1, Chip.CRASH, vol * 0.45f) }
                }
                step++
            }
        }
    }

    fun build(bars: Int, loopBar: Int = 0, loop: Boolean = true) = Chip.Song(name, bpm, bars * barSteps, loopBar * barSteps, loop, ev)
}
