package de.taymaerz.abyssal

import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Das laufende PvP-Spiel auf dem Gerät: Beendet Android die App im Hintergrund, geht es danach hier weiter.
 * Eine Datei statt der Einstellungen, weil ein großer Berg einige hundert Kilobyte hat.
 */
object MatchFile {
    /** So lange hält der Server ein verlassenes Spiel (zwei Stunden), etwas knapper gerechnet. */
    const val KEEP_MS = 115L * 60 * 1000
    private val io = Executors.newSingleThreadExecutor { Thread(it, "match").apply { isDaemon = true } }

    class Kept(val session: JSONObject, val save: String)

    private fun file(dir: File) = File(dir, "pvp-match.gz")

    /** Schreibt erst daneben und tauscht dann, damit ein Abbruch nichts Halbes hinterlässt. */
    fun write(dir: File, session: JSONObject, save: String, now: Long, wait: Boolean) {
        val text = JSONObject().put("at", now).put("session", session).put("save", save).toString()
        val job = io.submit { runCatching {
            val tmp = File(dir, "pvp-match.tmp")
            GZIPOutputStream(tmp.outputStream()).use { it.write(text.toByteArray()) }
            if (!tmp.renameTo(file(dir))) tmp.delete()
        } }
        if (wait) runCatching { job.get(2, java.util.concurrent.TimeUnit.SECONDS) }
    }

    /** Das aufgehobene Spiel, sofern es noch laufen kann. Unlesbares und Altes wird weggeräumt. */
    fun read(dir: File, now: Long): Kept? {
        val f = file(dir); if (!f.exists()) return null
        return runCatching {
            val o = JSONObject(GZIPInputStream(f.inputStream()).use { String(it.readBytes()) })
            require(now - o.getLong("at") in -60_000L..KEEP_MS)
            Kept(o.getJSONObject("session"), o.getString("save"))
        }.getOrElse { clear(dir); null }
    }

    fun clear(dir: File) { runCatching { io.submit { file(dir).delete() }.get(2, java.util.concurrent.TimeUnit.SECONDS) } }
}
