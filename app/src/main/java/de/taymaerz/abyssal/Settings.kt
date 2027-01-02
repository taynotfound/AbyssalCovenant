package de.taymaerz.abyssal

import android.content.SharedPreferences
import android.view.View

/** Alle einstellbaren Dinge an einem Ort, gespeichert in den App-Einstellungen. */
object Settings {
    private var prefs: SharedPreferences? = null

    /** Lautstärken in Stufen 0..4 (aus, 25 %, 50 %, 75 %, 100 %). */
    var musicLevel = 3; private set
    var sfxLevel = 3; private set
    var uiSounds = true; private set
    var haptics = true; private set
    var shake = true; private set
    var particles = true; private set
    var tips = true; private set
    /** Flecken und Leichen auf dem Feld; ohne sie regnet es in den Abschluss-Sequenzen Konfetti. */
    var blood = true; private set
    /** Sprechblasen der Einheiten. */
    var chatter = true; private set
    /** Abschluss-Sequenzen: 0 aus, 1 besondere Tode, 2 jeder Tod. */
    var finishers = 1; private set
    /** Ständige Höhlengeräusche (Tropfen, Wind, Knarren, Fledermäuse). */
    var ambience = true; private set
    var voices = true; private set
    /** 0 langsam, 1 normal, 2 schnell, 3 sofort. */
    var textSpeed = 1; private set
    /** Sprache: Englisch oder Deutsch. Ohne Wahl folgt sie der Gerätesprache. */
    var english = false; private set
    /** Zwischenfälle erklären sich in einem kleinen Fenster; [mishapMuted]: Namen, die das nicht mehr sollen (Geräusch bleibt). */
    var mishapInfo = true; private set
    var mishapMuted: Set<String> = emptySet(); private set
    /** Ruhige Meldungen: nur Wichtiges als schmale Zeile, nichts springt ungefragt auf; alles steht in der Chronik. */
    var calm = true; private set
    /** Leicht lesbare Schrift (Atkinson Hyperlegible) statt der Pixelschrift, z. B. bei Legasthenie. */
    var readableFont = false; private set

    val musicVolume get() = musicLevel / 4f
    val sfxVolume get() = sfxLevel / 4f
    /** Zeichen pro Millisekunde für Grubbas Schreibmaschine. */
    val typeRate get() = when (textSpeed) { 0 -> 0.028f; 1 -> 0.05f; 2 -> 0.1f; else -> 100f }

    fun load(p: SharedPreferences) {
        prefs = p
        // Alte Schalter übernehmen
        musicLevel = p.getInt("musicLevel", if (p.getBoolean("music", true)) 3 else 0)
        sfxLevel = p.getInt("sfxLevel", if (p.getBoolean("sound", true)) 3 else 0)
        uiSounds = p.getBoolean("uiSounds", true)
        haptics = p.getBoolean("haptics", true)
        shake = p.getBoolean("shake", true)
        particles = p.getBoolean("particles", true)
        tips = p.getBoolean("tipsOn", true)
        blood = p.getBoolean("blood", true)
        chatter = p.getBoolean("chatter", true)
        mishapInfo = p.getBoolean("mishapInfo", true)
        mishapMuted = p.getStringSet("mishapMuted", null)?.toSet() ?: emptySet()
        finishers = p.getInt("finishers", 1)
        calm = p.getBoolean("calm", true)
        ambience = p.getBoolean("ambience", true)
        voices = p.getBoolean("voices", true)
        textSpeed = p.getInt("textSpeed", 1)
        english = p.getBoolean("english", java.util.Locale.getDefault().language != "de")
        readableFont = p.getBoolean("readableFont", false)
        apply()
    }

    private fun apply() {
        Music.volume = musicVolume
        Music.enabled = musicLevel > 0
        Sfx.volume = sfxVolume
        Sfx.enabled = sfxLevel > 0
        de.taymaerz.abyssal.core.Lang.english = english
        Pal.useReadableFont(readableFont)
    }

    private fun save() {
        prefs?.edit()
            ?.putInt("musicLevel", musicLevel)?.putInt("sfxLevel", sfxLevel)
            ?.putBoolean("uiSounds", uiSounds)?.putBoolean("haptics", haptics)?.putBoolean("shake", shake)
            ?.putBoolean("particles", particles)?.putBoolean("tipsOn", tips)?.putBoolean("blood", blood)?.putBoolean("chatter", chatter)?.putInt("finishers", finishers)?.putBoolean("ambience", ambience)?.putBoolean("voices", voices)?.putInt("textSpeed", textSpeed)?.putBoolean("english", english)?.putBoolean("readableFont", readableFont)
            ?.putBoolean("mishapInfo", mishapInfo)?.putStringSet("mishapMuted", mishapMuted)?.putBoolean("calm", calm)
            ?.apply()
        apply()
    }

    fun setMusic(l: Int) { musicLevel = l.coerceIn(0, 4); save() }
    fun setSfx(l: Int) { sfxLevel = l.coerceIn(0, 4); save() }
    fun setUiSounds(v: Boolean) { uiSounds = v; save() }
    fun setHaptics(v: Boolean) { haptics = v; save() }
    fun setShake(v: Boolean) { shake = v; save() }
    fun setParticles(v: Boolean) { particles = v; save() }
    fun setTips(v: Boolean) { tips = v; save() }
    fun setBlood(v: Boolean) { blood = v; save() }
    fun setChatter(v: Boolean) { chatter = v; save() }
    /** Wieder einschalten heißt: alle erklären sich noch einmal. */
    fun setMishapInfo(v: Boolean) { mishapInfo = v; if (v) mishapMuted = emptySet(); save() }
    fun muteMishap(name: String) { mishapMuted = mishapMuted + name; save() }
    fun setCalm(v: Boolean) { calm = v; save() }
    fun setFinishers(v: Int) { finishers = v.coerceIn(0, 2); save() }
    fun setAmbience(v: Boolean) { ambience = v; save() }
    fun setVoices(v: Boolean) { voices = v; save() }
    fun setEnglish(v: Boolean) { english = v; save() }
    fun setReadableFont(v: Boolean) { readableFont = v; save() }
    fun setTextSpeed(v: Int) { textSpeed = v.coerceIn(0, 3); save() }
}

/** Vibration nur, wenn sie eingeschaltet ist. */
fun View.buzz(type: Int) { if (Settings.haptics) performHapticFeedback(type) }
