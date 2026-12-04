package com.taynotfound.abyssal

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * Spielt die Chip-Musik in einem eigenen Thread: Stücke werden weich übergeblendet,
 * kurze Fanfaren (Jingles) liegen obendrauf und drücken die Musik solange leiser.
 */
object Music {
    enum class Track { TITLE, STORY, DAY, NIGHT, WAVE, SIEGE, RIFT, GOBLINS, ALDRIC, LETTER, DWARVES, VESSA, SLEEPER, HELLBACH, LUCAN, TEMPLE }
    enum class Jingle { HORN, WAVE_WON, DEFEAT, VICTORY, TUSCH }

    @Volatile var enabled = true
        set(v) { field = v; if (!v) want = null else want = lastWanted }
    @Volatile private var paused = false
    @Volatile private var want: Track? = null
    @Volatile private var lastWanted: Track? = null
    @Volatile private var pendingJingle: Jingle? = null
    private var thread: Thread? = null

    private const val VOLUME = 0.7f
    /** Lautstärke aus den Einstellungen (0..1). */
    @Volatile var volume = 0.75f
    private const val BLOCK = 441              // 20 ms
    private const val FADE_PER_BLOCK = 0.025f  // ca. 0,8 s Überblendung

    fun init() {
        if (thread != null) return
        thread = Thread({ loop() }, "chip-music").apply { isDaemon = true; priority = Thread.MAX_PRIORITY - 1; start() }
    }

    /** Gewünschtes Hintergrundstück; dasselbe Stück läuft einfach weiter. */
    fun play(t: Track?) { lastWanted = t; if (enabled) want = t }

    fun jingle(j: Jingle) { if (enabled) pendingJingle = j }

    /** Welches Stück zu welcher Geschichtsseite gehört. */
    fun forStory(pageTitle: String?): Track = when (pageTitle) {
        "Der Riss" -> Track.RIFT
        "Der Bund", "Grubba Rotzahn" -> Track.GOBLINS
        "Der erste Angriff" -> Track.ALDRIC
        "Ein Brief" -> Track.LETTER
        "Die Eisenzunft" -> Track.DWARVES
        "Vessa" -> Track.VESSA
        "Das Ende der Welle" -> Track.SLEEPER
        else -> Track.STORY
    }

    fun pause() { paused = true }
    fun resume() { paused = false }

    private fun song(t: Track) = when (t) {
        Track.TITLE -> Songs.title
        Track.STORY -> Songs.story
        Track.DAY -> Songs.day
        Track.NIGHT -> Songs.night
        Track.WAVE -> Songs.wave
        Track.SIEGE -> Songs.siege
        Track.RIFT -> Songs.rift
        Track.GOBLINS -> Songs.goblins
        Track.ALDRIC -> Songs.aldric
        Track.LETTER -> Songs.letter
        Track.DWARVES -> Songs.dwarves
        Track.VESSA -> Songs.vessa
        Track.SLEEPER -> Songs.sleeper
        Track.HELLBACH -> Songs.hellbach
        Track.LUCAN -> Songs.lucan
        Track.TEMPLE -> Songs.temple
    }

    private fun song(j: Jingle) = when (j) {
        Jingle.HORN -> Songs.horn
        Jingle.WAVE_WON -> Songs.waveWon
        Jingle.DEFEAT -> Songs.defeat
        Jingle.VICTORY -> Songs.victory
        Jingle.TUSCH -> Songs.tusch
    }

    private class Layer(val track: Track?, val player: Chip.Player, var gain: Float)

    private fun loop() {
        val track: AudioTrack
        try {
            val min = AudioTrack.getMinBufferSize(Chip.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Chip.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(min, BLOCK * 2 * 6))
                .build()
            track.play()
        } catch (_: Throwable) {
            return // ohne Musik weiterspielen
        }
        val layers = ArrayList<Layer>()
        var jingle: Chip.Player? = null
        var duck = 1f
        val mix = FloatArray(BLOCK)
        val pcm = ShortArray(BLOCK)
        var playing = true
        while (true) {
            try {
                if (paused) {
                    if (playing) { track.pause(); playing = false }
                    Thread.sleep(60); continue
                }
                if (!playing) { track.play(); playing = true }

                // Stückwechsel: neues Stück blendet ein, alte blenden aus
                val w = want
                val top = layers.lastOrNull()
                if (w != null && (top == null || top.track != w)) layers += Layer(w, Chip.Player(song(w)), 0f)
                if (w == null && top != null && top.track != null) layers += Layer(null, Chip.Player(Songs.tusch), 0f) // Stille: alles ausblenden
                pendingJingle?.let { pendingJingle = null; jingle = Chip.Player(song(it)) }

                // Nichts zu spielen: nicht unnötig rechnen
                if (jingle == null && layers.all { it.track == null }) { layers.clear(); if (w == null) { Thread.sleep(40); continue } }

                mix.fill(0f)
                val current = layers.lastOrNull()
                for (l in layers) {
                    l.gain = if (l === current) minOf(1f, l.gain + FADE_PER_BLOCK) else l.gain - FADE_PER_BLOCK * 1.5f
                    if (l.track != null) l.player.render(mix, BLOCK, maxOf(0f, l.gain) * duck * VOLUME * volume)
                }
                layers.removeAll { it !== current && it.gain <= 0f }
                val j = jingle
                duck += ((if (j != null) 0.3f else 1f) - duck) * 0.08f
                if (j != null) {
                    j.render(mix, BLOCK, VOLUME * volume * 1.1f)
                    if (j.finished) jingle = null
                }
                for (i in 0 until BLOCK) pcm[i] = (mix[i].coerceIn(-1f, 1f) * 32000f).toInt().toShort()
                track.write(pcm, 0, BLOCK)
            } catch (_: InterruptedException) {
                return
            } catch (_: Throwable) {
                Thread.sleep(100)
            }
        }
    }
}
