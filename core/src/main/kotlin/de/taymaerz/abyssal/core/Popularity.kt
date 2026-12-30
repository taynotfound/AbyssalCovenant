package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/**
 * Beliebtheit (0–100): Was die Anhänger vom Bund halten. Jede Sekunde wirkt die Summe der Faktoren –
 * Rationen, Vielfalt der Speisen, Zehnt, Schank, Glaube, Furcht, Enge und Forschung.
 * Über 50 kommen neue Anwärter (je beliebter, desto schneller), unter 25 laufen welche davon.
 */
object Popularity {
    const val START = 50f
    /** Wie stark die Summe der Faktoren je Sekunde wirkt. */
    const val RATE = 0.05f
    const val ARRIVE_AT = 50f
    const val LEAVE_AT = 25f
    /** So viele Anhänger versorgt eine Schenke mit Pilzbier (mit Braukunst doppelt so viele). */
    const val DRINK_PER_TAVERN = 8
}

/** Ein Faktor der Beliebtheit mit Anzeige-Name und Wert je Sekunde (in Zehnteln wie bei Stronghold: −8 … +8). */
class PopFactor(val label: String, val value: Float)

/** Alle Speisen, die gerade wachsen: eigene Fraktion, übernommene Fraktionen und die Pilzfarm. */
fun Game.foodVariety(): Int =
    (ownedFactions().map { foodRoomOf(it) } + RoomType.FARM).distinct().count { roomWorks(it) }

/** Wie viele Anhänger Bier und Gerüchte bekommen (Schenken und Tavernen). */
fun Game.drinkCovered(): Int =
    (buildingCount(BuildingType.SCHENKE) + buildingCount(BuildingType.TAVERNE)) * Popularity.DRINK_PER_TAVERN * (if (has(Tech.BRAUKUNST)) 2 else 1)

fun Game.popularityFactors(): List<PopFactor> {
    val out = ArrayList<PopFactor>()
    if (food <= 0f && ration != Ration.KEINE) out += PopFactor(tr("Hunger: die Speicher sind leer", "Hunger: the stores are empty"), -8f)
    else out += PopFactor(tr("Rationen: ${ration.label}", "Rations: ${ration.label}"), ration.popularity)
    if (ration.ordinal >= Ration.NORMAL.ordinal && food > 0f) {
        val v = (foodVariety() - 1).coerceIn(0, 3)
        if (v > 0) out += PopFactor(tr("Vielfalt der Speisen", "Variety of food"), v.toFloat())
    }
    out += PopFactor(tr("Zehnt: ${tithe.label}", "Tithe: ${tithe.label}"), tithe.popularity)
    val share = if (followers <= 0) 0f else drinkCovered().toFloat() / followers
    out += PopFactor(tr("Schank (${(min(1f, share) * 100).toInt()} % versorgt)", "Drink (${(min(1f, share) * 100).toInt()} % served)"), (min(1f, share) * 4f * pour.popularity).toInt().toFloat())
    out += PopFactor(tr("Glaube", "Faith"), (devotion / 25f).toInt().coerceIn(0, 4).toFloat())
    val dread = (fear / 25f).toInt().coerceIn(0, 4)
    if (dread > 0) out += PopFactor(tr("Furcht (treibt die Arbeit an)", "Fear (drives the work)"), -dread.toFloat())
    if (followers >= followerCap) out += PopFactor(tr("Enge: kein Platz mehr", "Crowding: no more room"), -2f)
    if (mood < 30f) out += PopFactor(tr("Unruhe", "Unrest"), -2f)
    if (mods.popularity != 0f) out += PopFactor(tr("Forschung und Gebote", "Research and commandments"), mods.popularity)
    return out
}

fun Game.popularityTrend(): Float = popularityFactors().sumOf { it.value.toDouble() }.toFloat()

/** Ob ein Rationen- oder Zehnt-Satz schon erlaubt ist. */
fun Game.rationLock(r: Ration): String? = r.requires?.takeIf { !has(it) }?.let { tr("Braucht Forschung: ${it.label}.", "Needs research: ${it.label}.") }
fun Game.titheLock(t: Tithe): String? = t.requires?.takeIf { !has(it) }?.let { tr("Braucht Forschung: ${it.label}.", "Needs research: ${it.label}.") }

/** Einmal je Sekunde aus der Wirtschaft: Beliebtheit bewegen, Anwärter kommen oder gehen. */
internal fun Game.popularitySecond() {
    if (rationLock(ration) != null) ration = Ration.REICHLICH
    if (titheLock(tithe) != null) tithe = Tithe.HOCH
    // Geschenke gehen nur, solange Gold da ist.
    if (tithe == Tithe.GESCHENKE && gold <= 0f) {
        gold = 0f; tithe = Tithe.KEINER
        log(tr("Die Kasse ist leer – keine Geschenke mehr.", "The coffers are empty – no more gifts."))
    }
    popularity = (popularity + popularityTrend() * Popularity.RATE).coerceIn(0f, 100f)
    followerTimer += 1f
    if (popularity >= Popularity.ARRIVE_AT) {
        val every = max(10f, 40f - (popularity - Popularity.ARRIVE_AT) * 0.6f)
        if (followerTimer >= every) {
            followerTimer = 0f
            if (followers < followerCap) { followers++; log(tr("Ein neuer Anwärter kommt in den Berg.", "A new aspirant comes into the mountain.")) }
        }
    } else if (popularity < Popularity.LEAVE_AT) {
        if (followerTimer >= 30f) {
            followerTimer = 0f
            if (followers > 3) { followers--; log(tr("Ein Anhänger verlässt den Bund – der Bund ist ihm verhasst.", "A follower leaves the Covenant – they have come to hate it.")) }
        }
    } else if (followerTimer > 60f) followerTimer = 0f
}
