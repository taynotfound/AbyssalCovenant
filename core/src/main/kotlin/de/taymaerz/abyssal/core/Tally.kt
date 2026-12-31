package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.min
import kotlin.math.roundToInt

/** Wer den Angreifern Schaden zufügt. Namen stehen im Spielstand. */
enum class Dealer(private val labelRaw: String, val color: Int) {
    TRUPPE("Truppe|Troops", 0xFF7FB04A.toInt()),
    HAUPTHELD("Hauptheld|Main hero", 0xFFE8B04A.toInt()),
    FALLEN("Fallen|Traps", 0xFFD8603A.toInt()),
    BAUTEN("Türme und Mauern|Towers and walls", 0xFF9AA4B8.toInt()),
    ZAUBER("Zauber|Spells", 0xFFB07AE8.toInt()),
    REST("Zufall und Unfug|Chance and mischief", 0xFF7A6A58.toInt()),
    ;
    val label: String get() = bi(labelRaw)
}

/**
 * Der Schlachtbericht: zählt je Welle und für die ganze Partie, wer wie viel Schaden gemacht hat,
 * damit man sieht, was sich gelohnt hat. Gezählt wird nur, was wirklich Leben gekostet hat.
 */
class Tally {
    val wave = FloatArray(Dealer.entries.size)
    val total = FloatArray(Dealer.entries.size)
    /** Die zuletzt abgeschlossene Welle. */
    val last = FloatArray(Dealer.entries.size)
    private val byUnit = HashMap<Int, Float>()
    var star: String = ""; internal set
    var starDamage = 0; internal set
    internal var dealer = Dealer.REST

    internal fun count(amount: Float, d: Dealer, source: Creature?) {
        if (amount <= 0f || !amount.isFinite()) return
        wave[d.ordinal] += amount; total[d.ordinal] += amount
        if (source != null && !source.isHerald) byUnit.merge(source.id, amount, Float::plus)
    }

    internal fun begin() { wave.fill(0f); byUnit.clear() }

    internal fun finish(units: List<Creature>) {
        wave.copyInto(last)
        val best = byUnit.entries.filter { e -> units.any { it.id == e.key } }.maxByOrNull { it.value }
        star = best?.let { b -> units.first { it.id == b.key }.name } ?: ""; starDamage = best?.value?.roundToInt() ?: 0
        begin()
    }

    internal fun json() = JSONObject().put("w", sums(wave)).put("t", sums(total)).put("l", sums(last)).put("s", star).put("d", starDamage)
    private fun sums(a: FloatArray) = JSONObject().also { o -> for (d in Dealer.entries) if (a[d.ordinal] > 0f) o.put(d.name, a[d.ordinal].roundToInt()) }

    internal fun read(o: JSONObject?) {
        begin(); total.fill(0f); last.fill(0f); star = ""; starDamage = 0
        if (o == null) return
        for ((k, a) in listOf("w" to wave, "t" to total, "l" to last)) o.optJSONObject(k)?.let { s -> for (d in Dealer.entries) a[d.ordinal] = s.optInt(d.name).coerceAtLeast(0).toFloat() }
        star = o.optString("s").take(60); starDamage = o.optInt("d").coerceAtLeast(0)
    }

    companion object {
        /** Anteile in Prozent, größter zuerst; wer nichts beitrug, fehlt. */
        fun shares(a: FloatArray): List<Pair<Dealer, Int>> {
            val sum = a.sum(); if (sum < 1f) return emptyList()
            return Dealer.entries.filter { a[it.ordinal] > 0f }.sortedByDescending { a[it.ordinal] }.map { it to (a[it.ordinal] * 100 / sum).roundToInt() }
        }
    }
}

/** Alles, was [f] an Schaden auslöst, geht auf das Konto von [d]. */
internal inline fun <T> Game.dealing(d: Dealer, f: () -> T): T {
    val old = tally.dealer
    tally.dealer = d
    try { return f() } finally { tally.dealer = old }
}

internal fun Game.tallyHit(h: Hero, dmg: Float, source: Creature?) {
    if (h.npc) return
    if (tally.dealer != Dealer.REST) h.lastDealer = tally.dealer
    tally.count(min(dmg, h.hp), tally.dealer, source)
}

/** Eine Zeile für die Karte nach der Welle. */
internal fun Game.tallyLine(): String = Tally.shares(tally.last).filter { it.second > 0 }.takeIf { it.isNotEmpty() }
    ?.let { l -> tr("\nSchaden: ", "\nDamage: ") + l.joinToString(" · ") { "${it.first.label} ${it.second} %" } } ?: ""

/**
 * Rat nach der Welle: Wer Fallen und Türme gebaut hat, seine Leute aber entgegenlaufen lässt, kämpft davor statt dahinter.
 * Gemessen machen Fallen und Geschütze dann 0–4 % des Schadens, bei „Stellung halten“ bis zur Hälfte.
 */
fun Game.wantsHoldAdvice(): Boolean {
    if (holdLine || inAfterlife || tally.last.sum() < 50f) return false
    val works = trap.indices.count { trap[it] >= 0 || building[it] >= 0 && BuildingType.entries[building[it]].let { b -> b.engine == Engine.BALLISTA || b.engine == Engine.CATAPULT || b.engine == Engine.GATEHOUSE || b.defense != null } }
    return works >= 3 && tally.last[Dealer.FALLEN.ordinal] + tally.last[Dealer.BAUTEN.ordinal] < tally.last.sum() * 0.08f
}
