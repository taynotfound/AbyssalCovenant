package de.taymaerz.abyssal.core

import kotlin.math.max

/**
 * Kettenreaktionen: Trifft eine Schadensart auf einen Helden, dem schon etwas anderes anhaftet, passiert mehr.
 * Es zählt jede Quelle: Kreaturen, Fallen, Türme und Zauber. Je Held höchstens alle [REST] Sekunden eine.
 */
enum class Reaction(private val labelRaw: String, private val shoutRaw: String, private val infoRaw: String, val color: Int) {
    VERPUFFUNG("Verpuffung|Deflagration", "Verpufft!|Kaboom!", "**Gift + Feuer**: Die Dämpfe gehen hoch und reißen alle daneben mit. Wer daneben auch vergiftet ist, verpufft gleich mit.|**Poison + fire**: the fumes go up and take everyone nearby along. Anyone nearby who is poisoned too goes up as well.", 0xFFFFA030.toInt()),
    ZERSPLITTERN("Zersplittern|Shatter", "Klirr!|Crunch!", "**Frost + Wucht**: Der Schlag trifft Eis. +60 % Schaden.|**Frost + blunt**: the blow lands on ice. +60 % damage.", 0xFFB8ECFF.toInt()),
    DAMPF("Dampf|Steam", "Zisch!|Hiss!", "**Feuer auf Nasse oder Gefrorene, Frost auf Brennende**: Heißer Dampf blendet alle im Umkreis kurz.|**Fire on the wet or frozen, frost on the burning**: hot steam briefly blinds everyone around.", 0xFFE0E8F0.toInt()),
    KURZSCHLUSS("Kurzschluss|Short Circuit", "Bzzzt!|Bzzzt!", "**Nass oder gefroren + Blitz**: Der Strom lähmt auch alle Nassen daneben.|**Wet or frozen + lightning**: the current stuns every wet hero nearby too.", 0xFFFFF060.toInt()),
    FLAMBIERT("Flambiert|Flambéed", "Flambiert!|Flambéed!", "**Betrunken + Feuer**: Brennt lichterloh. Schenk ihnen also ruhig ein.|**Drunk + fire**: burns merrily. So do keep pouring.", 0xFFFF7040.toInt());

    val label: String get() = bi(labelRaw)
    val shout: String get() = bi(shoutRaw)
    val info: String get() = bi(infoRaw)

    companion object {
        const val REST = 2.5f
        /** So lange bleibt jemand nach einem Frosttreffer vereist und nach einem Wasserschwall nass. */
        const val CHILL = 3f
        const val WET = 6f
        const val REACH = 1.5f
        const val SHATTER = 0.6f
    }
}

/** Welche Reaktion ein Treffer von [type] bei [h] auslöst. */
internal fun reactionOf(h: Hero, type: DamageType): Reaction? = when {
    h.react > 0f -> null
    type == DamageType.FEUER && h.poison > 0f -> Reaction.VERPUFFUNG
    type == DamageType.FEUER && (h.wet > 0f || h.chill > 0f) -> Reaction.DAMPF
    type == DamageType.FEUER && h.mind.drunk > 0f && h.burn <= 0f -> Reaction.FLAMBIERT
    type == DamageType.FROST && h.burn > 0f -> Reaction.DAMPF
    type == DamageType.WUCHT && h.chill > 0f -> Reaction.ZERSPLITTERN
    type == DamageType.BLITZ && (h.wet > 0f || h.chill > 0f) -> Reaction.KURZSCHLUSS
    else -> null
}

/** Löst [r] bei [h] aus; [dmg] ist der Treffer davor. */
internal fun Game.react(h: Hero, r: Reaction, dmg: Float) {
    h.react = Reaction.REST
    stats.reactionEvents++
    effects += Effect(EffectKind.TEXT, h.x, h.y - 1f, 0f, 0f, r.color, 1.1f, 0f, r.shout)
    fun near(reach: Float) = heroes.filter { it !== h && it.hp > 0f && dist(it.x, it.y, h.x, h.y) <= reach && floorOf(it.y.toInt()) == floorOf(h.y.toInt()) }
    when (r) {
        Reaction.VERPUFFUNG -> {
            h.poison = 0f
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, r.color, 0.5f, Reaction.REACH)
            val blast = 8f + 0.4f * dmg.coerceAtMost(60f)
            // Erst die Nachbarn: Fällt der Held selbst, hat es trotzdem geknallt.
            for (o in near(Reaction.REACH)) if (o in heroes) hurtHero(o, blast, DamageType.FEUER)
            if (h in heroes && h.hp > 0f) hurtHero(h, blast, DamageType.FEUER)
        }
        Reaction.ZERSPLITTERN -> {
            h.slow = 0f
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, r.color, 0.35f, 0.7f)
            if (h in heroes && h.hp > 0f) hurtHero(h, dmg * Reaction.SHATTER, DamageType.FROST)
            h.chill = 0f
        }
        Reaction.DAMPF -> {
            h.burn = 0f; h.chill = 0f; h.wet = 0f
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, r.color, 0.7f, Reaction.REACH)
            for (o in near(Reaction.REACH) + h) if (!o.boss) o.blind = max(o.blind, 1.2f)
        }
        Reaction.KURZSCHLUSS -> {
            for (o in near(Reaction.REACH * 1.4f)) if (o.wet > 0f || o.chill > 0f) {
                effects += Effect(EffectKind.HIT, h.x, h.y, o.x, o.y, r.color, 0.3f, type = DamageType.BLITZ)
                if (!o.boss) o.stun = max(o.stun, 1f); o.wet = 0f; o.chill = 0f
            }
            if (!h.boss) h.stun = max(h.stun, 1f); h.wet = 0f; h.chill = 0f
        }
        Reaction.FLAMBIERT -> { h.burn = max(h.burn, 4f); h.burnTick = 0.3f }
    }
}
