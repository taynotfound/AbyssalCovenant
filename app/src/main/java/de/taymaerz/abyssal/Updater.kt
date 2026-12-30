package de.taymaerz.abyssal

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sucht auf GitHub nach einem neueren Build. Der CI-Workflow schreibt dafür eine Zeile
 * „versionCode: 100 + Laufnummer“ in den Text der „latest“-Vorabversion; daran erkennt die App,
 * ob sie veraltet ist. Alte Releases ohne diese Zeile werden ignoriert.
 */
object Updater {
    /** Ein veröffentlichter Build, der neuer als der installierte ist. */
    data class Release(val versionCode: Int, val notes: String, val apkUrl: String, val pageUrl: String)

    const val RELEASES = "https://api.github.com/repos/taynotfound/AbyssalCovenant/releases?per_page=10"
    const val PAGE = "https://github.com/taynotfound/AbyssalCovenant/releases/latest"

    private val MARKER = Regex("(?i)versioncode\\s*[:=]\\s*(\\d+)")
    private val main = Handler(Looper.getMainLooper())

    val installed: Int get() = BuildConfig.VERSION_CODE

    /** Fragt im Hintergrund ab; [done] läuft auf dem Hauptthread (Release oder null plus Fehlertext). */
    fun check(done: (Release?, String?) -> Unit) {
        Thread {
            var found: Release? = null
            var error: String? = null
            try {
                found = findRelease(fetch(RELEASES), installed)
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            }
            main.post { done(found, error) }
        }.apply { isDaemon = true }.start()
    }

    /** Rein und testbar: JSON der Release-Liste rein, neuester passender Build raus. */
    fun findRelease(json: String, installed: Int): Release? {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return null
        var best: Release? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optBoolean("draft")) continue
            val body = o.optString("body")
            val version = MARKER.find(body)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            if (version <= installed) continue
            val apk = apkUrl(o) ?: continue
            // Eine benannte Version und „latest“ können derselbe Build sein: Dann gilt die ausführlichere Beschreibung.
            val notes = cleanNotes(body)
            if (best == null || version > best.versionCode || version == best.versionCode && notes.length > best.notes.length) {
                best = Release(version, notes, apk, o.optString("html_url", PAGE))
            }
        }
        return best
    }

    private fun apkUrl(o: JSONObject): String? {
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                a.optString("browser_download_url").takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return null
    }

    /** Hinweise für Besucher der GitHub-Seite; das Pop-up erklärt das Installieren selbst. */
    private val NOISE = listOf("Automatischer Build von", "APK auf dem Handy", "Die App erkennt die Zeile", "Alpha-Version. APK herunterladen")

    /** Der Release-Text ohne die Maschinenzeile, ohne leere Ränder, gekürzt fürs Pop-up. */
    fun cleanNotes(body: String): String =
        body.lines().filterNot { l -> MARKER.containsMatchIn(l) || NOISE.any { l.trim().startsWith(it) } }
            .joinToString("\n") { if (it.startsWith("- ")) "• " + it.drop(2) else it }.trim()
            .let { if (it.length <= 2500) it else it.take(2500).substringBeforeLast('\n') + "\n…" }

    private fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 9000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "AbyssalCovenant")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("GitHub antwortet mit $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
