package de.taymaerz.abyssal

import android.content.SharedPreferences
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Milestone
import de.taymaerz.abyssal.core.PlayerProfile
import org.json.JSONArray
import org.json.JSONObject

/** Die Spielerprofile auf diesem Gerät, gespeichert in den App-Einstellungen. */
object Profiles {
    const val MAX = 6
    private var prefs: SharedPreferences? = null
    val all = mutableListOf(PlayerProfile("Velthar"))
    private var index = 0
    val active: PlayerProfile get() = all[index]

    fun load(p: SharedPreferences) {
        prefs = p
        all.clear(); index = 0
        runCatching {
            val o = JSONObject(p.getString("profiles", null) ?: return@runCatching)
            val a = o.getJSONArray("list")
            for (i in 0 until a.length()) all += PlayerProfile.read(a.getJSONObject(i))
            index = o.optInt("active").coerceIn(0, (all.size - 1).coerceAtLeast(0))
        }
        if (all.isEmpty()) all += PlayerProfile("Velthar")
    }

    fun save() {
        prefs?.edit()?.putString("profiles", JSONObject().put("active", index).put("list", JSONArray(all.map { it.toJson() })).toString())?.apply()
    }

    /** Verbucht das Ende einer Partie im aktiven Profil. */
    fun record(g: Game): List<Milestone> = active.record(g, System.currentTimeMillis()).also { save() }

    fun select(i: Int) { if (i in all.indices) { index = i; save() } }
    fun create() {
        if (all.size >= MAX) return
        var n = all.size + 1
        while (all.any { it.name == "Velthar $n" }) n++
        all += PlayerProfile("Velthar $n"); index = all.size - 1; save()
    }
    fun delete(p: PlayerProfile) { val keep = active; if (p === keep) return; all.remove(p); index = all.indexOf(keep); save() }
}
