package de.taymaerz.abyssal

import kotlin.math.exp

/**
 * Kleine Klangmaschine: Alle Geräusche werden beim Start aus Rechteck-, Sinus- und Rauschwellen erzeugt
 * (keine Audiodateien). Klingt bewusst nach alter Spielkonsole.
 */
object Sfx {
    enum class S { PRESS, TICK, TOCK, MARK, PORTAL, WHOOSH, BUILT, TRAPPED, GOB0, GOB1, GOB2, GOB3, GOB4, GOB5, NAR0, NAR1, NAR2, NAR3, SELECT, TAB, OPEN, CLOSE, PAGE, TOGGLE_ON, TOGGLE_OFF, POP, CLICK, DIG, SLAP, THUD, SPELL, HIT, DEATH, COIN, HORN, BLIP, BUILD, FANFARE, PICK, DROP, DENY, HEART, SPAWN, SOUL, STEP_IN, LEVEL, STREAK, BELL, DREAM, BOSS,
        ROOM, HATCH, FUSE, HERALD, BASE_HIT, BASE_DOWN, REPAIR, DAWN, DRIP, RUMBLE, WIND, CREAK, BATS, WAVE_CALL,
        GOAT, CROAK, CAW, CHEESE, OINK, SNEEZE, PLUMPS, STRIKE,
    }

    var enabled = true
    var volume = 0.75f

    /** Geräusch der Bedienung (Knöpfe, Reiter, Blätter) – einzeln abschaltbar. */
    fun ui(s: S) { if (Settings.uiSounds) play(s, 30) }

    private var voiceI = 0
    /** Eine Silbe sprechen: Grubba kehlig und hoch, der Erzähler tief und weich. */
    fun voice(goblin: Boolean) {
        if (!Settings.voices) return
        voiceI = (voiceI + 1 + (Math.random() * 3).toInt())
        val s = if (goblin) S.entries[S.GOB0.ordinal + voiceI % 6] else S.entries[S.NAR0.ordinal + voiceI % 4]
        play(s, 0)
    }
    private const val RATE = Chip.RATE
    /**
     * Alle Geräusche liegen fertig berechnet im Speicher und werden im einen Audio-Thread von [Music]
     * gemischt. (Früher hatte jedes Geräusch eine eigene AudioTrack – Android erlaubt aber nur etwa 32 pro App,
     * danach blieb die Musik stumm.)
     */
    private val clips = arrayOfNulls<FloatArray>(S.entries.size)
    private val lastPlayed = LongArray(S.entries.size)
    private var ready = false

    fun init() {
        if (ready) return
        ready = true
        for (s in S.entries) {
            try { clips[s.ordinal] = synth(s) } catch (e: Throwable) { android.util.Log.w("AbyssalAudio", "Geräusch $s", e) }
        }
    }

    /** Nur für Tests: der fertig berechnete Klang (null, wenn die Erzeugung scheiterte). */
    internal fun clip(s: S): FloatArray? = clips.getOrNull(s.ordinal)

    fun play(s: S, minGapMs: Long = 60, gain: Float = 1f) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - lastPlayed[s.ordinal] < minGapMs) return
        lastPlayed[s.ordinal] = now
        val c = clips[s.ordinal] ?: return
        Music.sfx(c, volume * gain.coerceIn(0f, 1f))
    }

    // ---------------------------------------------------------------- Klangerzeugung

    private var seed = 12345
    private fun noise(): Float { seed = seed * 1103515245 + 12345; return ((seed ushr 16) and 0x7fff) / 16384f - 1f }
    private fun square(phase: Double) = if ((phase % 1.0) < 0.5) 1f else -1f
    /** Dreieck mit 16 Stufen wie beim Konsolen-Chip, kein weicher Sinus. */
    private fun tri4(phase: Double): Float { val t = (4.0 * kotlin.math.abs(phase % 1.0 - 0.5) - 1.0).toFloat(); return kotlin.math.floor((t + 1f) * 7.5f) / 7.5f - 1f }

    private fun buf(sec: Float) = FloatArray((RATE * sec).toInt())

    /**
     * Eine Sprechsilbe im Stil alter Rollenspiele: Konsonant als Rauschstoß, dann ein Vokal mit Tonhöhenbogen.
     * Goblin: hoch, kehlig (Rechteck 25 %, rau moduliert). Erzähler: tief, weich (4-Bit-Dreieck).
     */
    private fun syllable(v: Int, goblin: Boolean): FloatArray {
        val pitches = if (goblin) floatArrayOf(240f, 290f, 210f, 330f, 260f, 190f) else floatArrayOf(118f, 132f, 105f, 145f)
        val f0 = pitches[v]
        val dur = if (goblin) 0.075f else 0.11f
        val out = buf(dur + 0.02f)
        val n = (dur * RATE).toInt()
        var ph = 0.0
        val cons = if (goblin) 0.012f else 0.02f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            // Tonhöhe: Goblins kippen nach oben, der Erzähler sinkt leicht
            val f = f0 * (if (goblin) 1f + 0.25f * t - 0.35f * t * t else 1.05f - 0.1f * t)
            ph = (ph + f / RATE) % 1.0
            val sec = i / RATE.toFloat()
            var s = if (goblin) (if (ph < 0.25) 1f else -1f) * (0.75f + 0.25f * kotlin.math.sin(2 * Math.PI * 45 * sec).toFloat()) else tri4(ph)
            val env = kotlin.math.min(1f, sec / 0.006f) * (1f - t).let { it * it * (3 - 2 * it) }
            s *= env * (if (goblin) 0.16f else 0.26f)
            if (sec < cons) s += noise() * (if (goblin) 0.12f else 0.06f) * (1f - sec / cons)
            out[i] += s
        }
        return out
    }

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

    private fun synth(s: S): FloatArray {
        val b: FloatArray = when (s) {
            // Bedienung: kurze, klare Rechteck-Töne
            // Finger landet auf einem Knopf: ganz kurzer, tiefer Klick
            S.PRESS -> buf(0.03f).also { tone(it, 0f, 0.02f, 300f, 260f, 0.16f, 0, 10f); tone(it, 0f, 0.012f, 0f, 0f, 0.08f, 2, 30f) }
            // Uhr vor der Welle: Tick und (in den letzten Sekunden) Tock
            S.TICK -> buf(0.05f).also { tone(it, 0f, 0.03f, 1800f, 1800f, 0.12f, 0, 14f); tone(it, 0f, 0.01f, 0f, 0f, 0.1f, 2, 40f) }
            S.TOCK -> buf(0.08f).also { tone(it, 0f, 0.06f, 1100f, 1100f, 0.2f, 0, 8f); tone(it, 0f, 0.012f, 0f, 0f, 0.12f, 2, 40f) }
            // Feld markieren (Graben, Raum, Bau): heller Mini-Tick
            S.MARK -> buf(0.035f).also { tone(it, 0f, 0.025f, 2200f, 2000f, 0.08f, 0, 12f) }
            // Eine andere Welt betreten: Sog nach unten, dann Schimmer nach oben
            S.PORTAL -> buf(0.7f).also {
                tone(it, 0f, 0.35f, 900f, 120f, 0.16f, 0, 2f); tone(it, 0f, 0.4f, 0f, 0f, 0.1f, 2, 3f)
                for ((i, f) in listOf(392f, 523f, 659f, 784f, 1047f).withIndex()) tone(it, 0.3f + i * 0.06f, 0.12f, f, f, 0.1f, 0, 5f)
            }
            // Szenenwechsel (Geschichte, Spielstart): Windstoß
            S.WHOOSH -> buf(0.4f).also { tone(it, 0f, 0.38f, 0f, 0f, 0.18f, 2, 3f); tone(it, 0f, 0.3f, 200f, 500f, 0.06f, 1, 4f) }
            // Bau fertig: drei Hammerschläge und ein heller Ton
            S.BUILT -> buf(0.55f).also {
                for (i in 0 until 3) { tone(it, i * 0.11f, 0.05f, 0f, 0f, 0.25f, 2, 20f); tone(it, i * 0.11f, 0.06f, 700f, 640f, 0.12f, 0, 10f) }
                tone(it, 0.34f, 0.18f, 1047f, 1047f, 0.13f, 0, 4f)
            }
            // Falle scharf: Feder spannt, Klacken
            S.TRAPPED -> buf(0.2f).also { tone(it, 0f, 0.12f, 300f, 1200f, 0.12f, 0, 3f); tone(it, 0.13f, 0.04f, 0f, 0f, 0.25f, 2, 25f) }
            S.GOB0, S.GOB1, S.GOB2, S.GOB3, S.GOB4, S.GOB5 -> syllable(s.ordinal - S.GOB0.ordinal, goblin = true)
            S.NAR0, S.NAR1, S.NAR2, S.NAR3 -> syllable(s.ordinal - S.NAR0.ordinal, goblin = false)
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
            // Kreatur steigt auf: schnelle Dur-Leiter bis zur Oktave
            S.LEVEL -> buf(0.6f).also {
                for ((i, f) in listOf(523f, 659f, 784f, 1047f, 1319f).withIndex()) tone(it, i * 0.06f, 0.1f, f, f, 0.14f, 0, 4f)
                tone(it, 0.3f, 0.28f, 1568f, 1568f, 0.12f, 0, 3f)
            }
            // Gemetzel: Schwerthieb und Kriegsschrei-Stoß
            S.STREAK -> buf(0.35f).also { tone(it, 0f, 0.12f, 0f, 0f, 0.3f, 2, 10f); tone(it, 0.02f, 0.25f, 880f, 330f, 0.18f, 0, 3f); tone(it, 0.1f, 0.2f, 440f, 440f, 0.12f, 0, 4f) }
            // Sturmglocke: tiefer Schlag mit Obertönen
            S.BELL -> buf(1.2f).also { tone(it, 0f, 1.1f, 330f, 328f, 0.2f, 1, 3f); tone(it, 0f, 0.8f, 792f, 790f, 0.08f, 1, 4f); tone(it, 0f, 0.05f, 0f, 0f, 0.15f, 2, 30f) }
            // Traum des Schläfers: verschwommener Schimmer abwärts
            S.DREAM -> buf(1.0f).also {
                for ((i, f) in listOf(1568f, 1319f, 1175f, 988f, 784f, 659f).withIndex()) tone(it, i * 0.1f, 0.35f, f, f * 0.99f, 0.07f, 1, 3f)
                tone(it, 0f, 0.9f, 98f, 92f, 0.15f, 1, 2f)
            }
            // Aldrics Lichtstoß: heller Akkord, der aufbrandet
            S.BOSS -> buf(0.8f).also { tone(it, 0f, 0.7f, 262f, 262f, 0.14f, 0, 2.5f); tone(it, 0f, 0.7f, 392f, 392f, 0.1f, 0, 2.5f); tone(it, 0.05f, 0.6f, 523f, 1047f, 0.08f, 1, 3f); tone(it, 0f, 0.3f, 0f, 0f, 0.12f, 2, 6f) }
            S.HORN -> buf(1.1f).also {
                tone(it, 0f, 0.5f, 110f, 110f, 0.3f, 0, 1.5f); tone(it, 0f, 0.5f, 165f, 165f, 0.18f, 0, 1.5f)
                tone(it, 0.5f, 0.6f, 98f, 98f, 0.3f, 0, 2.5f); tone(it, 0.5f, 0.6f, 147f, 147f, 0.18f, 0, 2.5f)
            }
            // Raumfeld gesetzt: weicher Lehmklatsch
            S.ROOM -> buf(0.14f).also { tone(it, 0f, 0.12f, 0f, 0f, 0.2f, 2, 16f); tone(it, 0f, 0.1f, 240f, 180f, 0.16f, 1, 10f) }
            // Ei schlüpft: Knacken und ein helles Piepsen
            S.HATCH -> buf(0.3f).also {
                tone(it, 0f, 0.05f, 0f, 0f, 0.3f, 2, 22f); tone(it, 0.04f, 0.04f, 0f, 0f, 0.22f, 2, 24f)
                tone(it, 0.09f, 0.16f, 900f, 1400f, 0.14f, 0, 5f); tone(it, 0.12f, 0.12f, 1300f, 1700f, 0.1f, 0, 7f)
            }
            // Verschmelzung: Blubbern, das nach oben schluckt
            S.FUSE -> buf(0.6f).also {
                tone(it, 0f, 0.5f, 300f, 90f, 0.18f, 0, 3f); tone(it, 0f, 0.6f, 0f, 0f, 0.12f, 2, 5f)
                for ((i, f) in listOf(523f, 784f, 1047f).withIndex()) tone(it, 0.2f + i * 0.08f, 0.14f, f, f * 1.02f, 0.09f, 1, 5f)
            }
            // Vorbote steigt auf: kleine Krönung
            S.HERALD -> buf(0.7f).also {
                for ((i, f) in listOf(659f, 784f, 988f, 1319f).withIndex()) tone(it, i * 0.08f, 0.16f, f, f, 0.13f, 0, 3f)
                tone(it, 0.34f, 0.3f, 1568f, 1568f, 0.1f, 1, 3f); tone(it, 0f, 0.3f, 196f, 196f, 0.1f, 0, 3f)
            }
            // Mauer splittert
            S.BASE_HIT -> buf(0.28f).also {
                tone(it, 0f, 0.24f, 180f, 60f, 0.35f, 1, 8f); tone(it, 0f, 0.2f, 0f, 0f, 0.3f, 2, 9f)
                tone(it, 0.02f, 0.1f, 900f, 400f, 0.08f, 0, 12f)
            }
            // Basis fällt: langer Einsturz
            S.BASE_DOWN -> buf(1.6f).also {
                tone(it, 0f, 1.4f, 70f, 30f, 0.5f, 1, 1.6f); tone(it, 0f, 1.5f, 0f, 0f, 0.25f, 2, 1.4f)
                for ((i, f) in listOf(320f, 240f, 170f, 120f).withIndex()) tone(it, i * 0.18f, 0.3f, f, f * 0.7f, 0.12f, 0, 4f)
            }
            // Reparatur: zwei Hammerschläge und ein frischer Ton
            S.REPAIR -> buf(0.4f).also {
                for (i in 0 until 2) { tone(it, i * 0.12f, 0.04f, 0f, 0f, 0.2f, 2, 24f); tone(it, i * 0.12f, 0.06f, 900f, 860f, 0.14f, 0, 9f) }
                tone(it, 0.26f, 0.12f, 1175f, 1175f, 0.1f, 0, 5f)
            }
            // Neuer Tag: weiches Glockenpaar
            S.DAWN -> buf(1.1f).also { tone(it, 0f, 1.0f, 523f, 523f, 0.12f, 1, 2.5f); tone(it, 0.18f, 0.9f, 784f, 784f, 0.08f, 1, 2.5f) }
            // Ambiente: Wassertropfen
            S.DRIP -> buf(0.35f).also { tone(it, 0f, 0.1f, 1600f, 900f, 0.12f, 1, 7f); tone(it, 0.06f, 0.2f, 900f, 500f, 0.05f, 1, 6f) }
            // Ambiente: fernes Grollen
            S.RUMBLE -> buf(1.6f).also { tone(it, 0f, 1.5f, 0f, 0f, 0.16f, 2, 1.2f); tone(it, 0f, 1.4f, 55f, 42f, 0.14f, 1, 1.4f) }
            // Ambiente: Höhlenwind
            S.WIND -> buf(1.4f).also { tone(it, 0f, 1.3f, 0f, 0f, 0.12f, 2, 1.6f); tone(it, 0f, 1.2f, 140f, 220f, 0.03f, 1, 1.5f) }
            // Ambiente: Balken knarren
            S.CREAK -> buf(0.7f).also { tone(it, 0f, 0.6f, 220f, 300f, 0.08f, 0, 4f); tone(it, 0.05f, 0.4f, 310f, 240f, 0.05f, 0, 5f) }
            // Ambiente: Fledermäuse schwirren
            S.BATS -> buf(0.6f).also { for ((i, f) in listOf(2400f, 2900f, 2100f, 3200f).withIndex()) tone(it, i * 0.1f, 0.06f, f, f * 1.1f, 0.06f, 0, 18f) }
            // Zwischenfälle. Ziege: zitterndes Meckern
            S.GOAT -> buf(0.75f).also { for (i in 0 until 9) tone(it, i * 0.07f, 0.06f, 520f - i * 12f, 470f - i * 12f, 0.24f, 0, 1.5f) }
            // Frosch: zwei knarrende Quaker
            S.CROAK -> buf(0.7f).also { for (q in 0..1) for (i in 0 until 6) tone(it, q * 0.34f + i * 0.035f, 0.03f, 150f + i * 22f, 170f + i * 22f, 0.3f, 0, 3f) }
            // Elster: heiseres Schäckern
            S.CAW -> buf(0.6f).also { for (i in 0 until 5) { tone(it, i * 0.1f, 0.06f, 1500f, 1050f, 0.16f, 0, 4f); tone(it, i * 0.1f, 0.05f, 0f, 0f, 0.12f, 2, 6f) } }
            // Käse: rumpelt schneller und schneller
            S.CHEESE -> buf(1.3f).also { var t = 0f; var g = 0.22f; while (t < 1.2f) { tone(it, t, 0.09f, 110f, 60f, 0.34f, 1, 5f); tone(it, t, 0.03f, 0f, 0f, 0.1f, 2, 14f); t += g; g *= 0.86f; if (g < 0.05f) g = 0.05f } }
            // Schwein: Grunzen, dann Quieken
            S.OINK -> buf(0.8f).also { for (i in 0 until 5) tone(it, i * 0.045f, 0.04f, 130f, 95f, 0.3f, 0, 2f); tone(it, 0.3f, 0.4f, 900f, 1900f, 0.18f, 0, 1.6f) }
            // Niesen: ha … ha … TSCHI
            S.SNEEZE -> buf(0.95f).also { tone(it, 0f, 0.14f, 300f, 380f, 0.14f, 1, 1f); tone(it, 0.24f, 0.16f, 360f, 480f, 0.18f, 1, 1f); tone(it, 0.52f, 0.36f, 0f, 0f, 0.5f, 2, 5f); tone(it, 0.52f, 0.2f, 700f, 240f, 0.22f, 0, 5f) }
            // Plumpsklo: Knall und langes Blubbern
            S.PLUMPS -> buf(1.3f).also { tone(it, 0f, 0.5f, 90f, 32f, 0.55f, 1, 3f); tone(it, 0f, 0.35f, 0f, 0f, 0.4f, 2, 5f); for (i in 0 until 8) tone(it, 0.45f + i * 0.09f, 0.07f, 120f + (i * 53 % 90), 260f, 0.2f, 1, 3f) }
            // Streik: Trillerpfeife
            S.STRIKE -> buf(0.9f).also { for (i in 0 until 22) tone(it, i * 0.035f, 0.033f, if (i % 2 == 0) 2300f else 2550f, 2400f, 0.13f, 0, 1f) }
            // Wellenbeginn: kurzes Signalhorn
            S.WAVE_CALL -> buf(0.55f).also { tone(it, 0f, 0.2f, 147f, 147f, 0.28f, 0, 2f); tone(it, 0.22f, 0.3f, 196f, 196f, 0.24f, 0, 2.5f) }
        }
        for (i in b.indices) b[i] = b[i].coerceIn(-1f, 1f) * 0.92f
        return b
    }
}
