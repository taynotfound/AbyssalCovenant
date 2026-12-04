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
    /** Für Fehlersuche: geschriebene Blöcke, aktuelles Wunschstück. */
    @Volatile var blocksWritten = 0L; private set
    @Volatile var peak = 0f; private set
    val debugWant get() = want

    private const val VOLUME = 0.7f
    /** Lautstärke aus den Einstellungen (0..1). */
    @Volatile var volume = 0.75f
    private const val BLOCK = 256              // ca. 12 ms – kurz, damit Klicks sofort kommen
    private const val FADE_PER_BLOCK = BLOCK / (Chip.RATE * 0.8f)  // 0,8 s Überblendung

    /** Ein laufendes Geräusch im Mischer. */
    private class Shot(val data: FloatArray, val vol: Float) { var pos = 0 }
    private val shotQueue = java.util.concurrent.ConcurrentLinkedQueue<Shot>()

    /** Geräusch abspielen (aus [Sfx]); läuft über dieselbe Tonausgabe wie die Musik. */
    fun sfx(data: FloatArray, vol: Float) { if (!paused && thread != null) shotQueue.add(Shot(data, vol)) }

    fun init() {
        if (thread != null) return
        thread = Thread({ loop() }, "chip-music").apply { isDaemon = true; priority = Thread.MAX_PRIORITY - 1; start() }
    }

    /** Gewünschtes Hintergrundstück; dasselbe Stück läuft einfach weiter. */
    fun play(t: Track?) { lastWanted = t; if (enabled) want = t }

    fun jingle(j: Jingle) { if (enabled) pendingJingle = j }

    /** Welches Stück zu welcher Geschichtsseite gehört. */
    fun forStory(pageTitle: String?): Track = when (pageTitle) {
        "Der Riss", "The Rift" -> Track.RIFT
        "Der Bund", "The Covenant", "Grubba Rotzahn" -> Track.GOBLINS
        "Der erste Angriff", "The First Attack" -> Track.ALDRIC
        "Ein Brief", "A Letter" -> Track.LETTER
        "Die Eisenzunft", "The Iron Guild" -> Track.DWARVES
        "Vessa" -> Track.VESSA
        "Das Ende der Welle", "The End of the Wave" -> Track.SLEEPER
        else -> Track.STORY
    }

    fun pause() { paused = true; shotQueue.clear() }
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

    private fun openTrack(): AudioTrack? = try {
        val min = AudioTrack.getMinBufferSize(Chip.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Chip.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(min, BLOCK * 2 * 4))
            .build()
        if (t.state != AudioTrack.STATE_INITIALIZED) { t.release(); android.util.Log.w("AbyssalAudio", "AudioTrack nicht bereit"); null }
        else { t.play(); t }
    } catch (e: Throwable) {
        android.util.Log.w("AbyssalAudio", "AudioTrack fehlgeschlagen", e); null
    }

    private fun loop() {
        try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO) } catch (_: Throwable) {}
        var track: AudioTrack? = null
        val layers = ArrayList<Layer>()
        val shots = ArrayList<Shot>()
        var jingle: Chip.Player? = null
        var duck = 1f
        val mix = FloatArray(BLOCK)
        val pcm = ShortArray(BLOCK)
        var playing = false
        while (true) {
            try {
                // Tonausgabe öffnen; klappt es nicht (z. B. Gerät belegt), in einer Sekunde erneut versuchen
                val out = track ?: openTrack()?.also { track = it; playing = true } ?: run { Thread.sleep(1000); null }
                if (out == null) continue
                if (paused) {
                    if (playing) { out.pause(); playing = false }
                    shots.clear()
                    Thread.sleep(60); continue
                }
                if (!playing) { out.play(); playing = true }

                // Stückwechsel: neues Stück blendet ein, alte blenden aus
                val w = want
                val top = layers.lastOrNull()
                if (w != null && (top == null || top.track != w)) layers += Layer(w, Chip.Player(song(w)), 0f)
                if (w == null && top != null && top.track != null) layers += Layer(null, Chip.Player(Songs.tusch), 0f) // Stille: alles ausblenden
                pendingJingle?.let { pendingJingle = null; jingle = Chip.Player(song(it)) }
                while (true) { val sh = shotQueue.poll() ?: break; shots += sh; if (shots.size > 16) shots.removeAt(0) }

                // Nichts zu tun: kurz schlafen (kurz, damit Klicks schnell kommen)
                if (jingle == null && shots.isEmpty() && layers.all { it.track == null }) {
                    layers.clear()
                    if (w == null) { Thread.sleep(8); continue }
                }

                mix.fill(0f)
                val current = layers.lastOrNull()
                for (l in layers) {
                    l.gain = if (l === current) minOf(1f, l.gain + FADE_PER_BLOCK) else l.gain - FADE_PER_BLOCK * 1.5f
                    if (l.track != null) l.player.render(mix, BLOCK, maxOf(0f, l.gain) * duck * VOLUME * volume)
                }
                layers.removeAll { it !== current && it.gain <= 0f }
                val j = jingle
                duck += ((if (j != null) 0.3f else 1f) - duck) * 0.05f
                if (j != null) {
                    j.render(mix, BLOCK, VOLUME * volume * 1.1f)
                    if (j.finished) jingle = null
                }
                // Geräusche dazumischen
                val it = shots.iterator()
                while (it.hasNext()) {
                    val sh = it.next()
                    val n = minOf(BLOCK, sh.data.size - sh.pos)
                    for (i in 0 until n) mix[i] += sh.data[sh.pos + i] * sh.vol
                    sh.pos += n
                    if (sh.pos >= sh.data.size) it.remove()
                }
                var pk = 0f
                for (i in 0 until BLOCK) { val v = mix[i].coerceIn(-1f, 1f); if (kotlin.math.abs(v) > pk) pk = kotlin.math.abs(v); pcm[i] = (v * 32000f).toInt().toShort() }
                peak = maxOf(pk, peak * 0.999f)
                val written = out.write(pcm, 0, BLOCK)
                blocksWritten++
                if (written < 0) { android.util.Log.w("AbyssalAudio", "write $written"); out.release(); track = null }
            } catch (_: InterruptedException) {
                return
            } catch (e: Throwable) {
                android.util.Log.w("AbyssalAudio", "Mischer", e)
                Thread.sleep(100)
            }
        }
    }
}
