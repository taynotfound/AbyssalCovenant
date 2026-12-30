package de.taymaerz.abyssal.core

/** Was aus einer Figur herausfällt, wenn man sie trifft. */
enum class Gore { BLUT, KNOCHEN, STEIN, SCHLEIM, OEL, FEDERN, HOLZ;
    companion object {
        fun of(b: Body): Gore = when {
            b.stats.role == Role.BELAGERER && b.faction != Faction.GOLEMS && b.faction != Faction.TIERMENSCHEN -> HOLZ
            b.faction == Faction.UNTOTE || b.faction == Faction.GRAB -> KNOCHEN
            b.faction == Faction.GOLEMS || b.faction == Faction.GARGOYLE -> STEIN
            b.faction == Faction.LOVECRAFT -> SCHLEIM
            b == Body.GREM_MASCHINENGREMLIN || b == Body.GNOM_AUTOMATON -> OEL
            b.faction == Faction.HUEHNER || b.faction == Faction.TAUBEN -> FEDERN
            else -> BLUT
        }
        fun of(h: Hero): Gore = if (h.gear != null && h.gear != SiegeGear.LEITER) HOLZ else h.look?.let { of(it) } ?: BLUT
    }
}

/** Ein Gefallener auf dem Boden. Eigene Verwundete bleiben als Kreatur liegen und brauchen keine Leiche. */
class Corpse(val x: Float, val y: Float, val hero: HeroType, val body: Body?, val gore: Gore, val cause: Fatality, val left: Boolean, val at: Float)

/** Ein Fleck auf dem Boden, Größe 1 (Spritzer) bis 3 (Lache). */
class Stain(val x: Float, val y: Float, val gore: Gore, val size: Int, val at: Float, val seed: Int)

/**
 * Jede Todesart hat ihre eigene Abschluss-Sequenz: die zehn Schadensarten und dazu, was Fallen, Geschütze und
 * Mauern anrichten. [Game.damageHero] weiß über [Game.blame], wer es war; sonst entscheidet die Schadensart.
 */
enum class Fatality(private val labelRaw: String, private val lineRaw: String) {
    KOPFLOS("Kopflos|Headless", "Er hat den Kopf verloren. Wortwörtlich.|Lost their head. Literally."),
    ASCHE("Gut durch|Well Done", "Innen auch.|On the inside, too."),
    SCHLUND("Der Boden hat Hunger|The Floor Is Hungry", "Hände von unten. Viele Hände.|Hands from below. Many hands."),
    NADELKISSEN("Nadelkissen|Pincushion", "Jetzt mit noch mehr Durchzug.|Now with extra ventilation."),
    BRIEFMARKE("Briefmarke|Postage Stamp", "Passt unter jede Tür.|Fits under any door."),
    EISWUERFEL("Auf Eis gelegt|Put on Ice", "Bitte nicht fallen lassen. Ups.|Please do not drop. Oops."),
    BLUBB("Blubb|Blub", "Das war nicht der Pilz aus dem Kochbuch.|That was not the mushroom from the cookbook."),
    KURZSCHLUSS("Kurzschluss|Short Circuit", "Man sieht sein gutes Herz. Und alles andere.|You can see their kind heart. And everything else."),
    HIMMELFAHRT("Himmelfahrt|Ascension", "Oben war gerade geschlossen.|Upstairs happened to be closed."),
    TROMMELFELL("Aus dem Takt|Out of Tune", "Zugabe gibt es keine.|There will be no encore."),
    AUFGESPIESST("Schaschlik|Shish Kebab", "Paprika fehlt noch.|Just needs some peppers."),
    FEUERWERK("Feuerwerk|Fireworks", "Ooooh! Aaaah!|Ooooh! Aaaah!"),
    ZERRISSEN("Halbe-halbe|Going Halves", "Links behält die Stiefel.|The left side keeps the boots."),
    SCHLINGE("Hängen gelassen|Left Hanging", "Die Hose hielt am längsten durch.|The trousers held out longest."),
    BRATHUHN("Geteert und gefedert|Tarred and Feathered", "Ein stolzer Vogel, kurz.|A proud bird, briefly."),
    ANGENAGELT("An die Wand genagelt|Nailed to the Wall", "Macht sich gut neben dem Kamin.|Looks nice next to the fireplace."),
    KEGELN("Alle Neune|Strike", "Der Fels hatte Vorfahrt.|The boulder had right of way."),
    ABSTURZ("Freier Fall|Free Fall", "Die Leiter war als Einwegware gedacht.|The ladder was meant for single use.");

    val label: String get() = bi(labelRaw)
    val line: String get() = bi(lineRaw)

    companion object {
        fun of(t: DamageType): Fatality = when (t) {
            DamageType.HIEB -> KOPFLOS
            DamageType.FEUER -> ASCHE
            DamageType.DUNKEL -> SCHLUND
            DamageType.STICH -> NADELKISSEN
            DamageType.WUCHT -> BRIEFMARKE
            DamageType.FROST -> EISWUERFEL
            DamageType.GIFT -> BLUBB
            DamageType.BLITZ -> KURZSCHLUSS
            DamageType.HEILIG -> HIMMELFAHRT
            DamageType.SCHALL -> TROMMELFELL
        }

        fun of(t: TrapEffect): Fatality? = when (t) {
            TrapEffect.SPIKES -> AUFGESPIESST
            TrapEffect.SPARK -> FEUERWERK
            TrapEffect.CHAIN -> ZERRISSEN
            TrapEffect.SNARE -> SCHLINGE
            TrapEffect.PITCH -> BRATHUHN
            TrapEffect.BURN -> ASCHE
            TrapEffect.FROST -> EISWUERFEL
            // Nur der Vorgabewert: Welche Sequenz es wird, entscheidet die Art der Großfalle.
            TrapEffect.GRAND -> KEGELN
            TrapEffect.MIST -> null
        }
    }
}

/**
 * Eine fällige Abschluss-Sequenz. [rank] 2: dein Hauptheld oder ein Anführer stirbt, 1: ein besonderer Tod
 * (Paladin, der Letzte einer Welle, vom Haupthelden gefällt), 0: jeder andere.
 */
class Finish(
    val cause: Fatality, val rank: Int, val name: String, val killer: String,
    val victimHero: HeroType?, val victimBody: Body?, val killerHero: HeroType?, val killerBody: Body?,
    val gore: Gore, val merc: String? = null, val killerMerc: String? = null,
    val victimChief: Chief? = null, val killerChief: Chief? = null,
)

internal const val CORPSE_SECONDS = 90f
private const val MAX_CORPSES = 40
private const val MAX_STAINS = 110

/** Solange [f] läuft, geht jeder Tod auf das Konto von [cause]. */
internal inline fun Game.blaming(cause: Fatality?, f: () -> Unit) {
    val old = blame
    blame = cause
    try { f() } finally { blame = old }
}

internal fun Game.stain(x: Float, y: Float, gore: Gore, size: Int) {
    if (gore == Gore.HOLZ && size < 3) return
    stains += Stain(x + looseRng.nextFloat() * 0.6f - 0.3f, y + 0.3f + looseRng.nextFloat() * 0.3f - 0.1f, gore, size, totalTime, looseRng.nextInt(1 shl 16))
    if (stains.size > MAX_STAINS) stains.removeAt(0)
}

internal fun Game.fallenHero(h: Hero, type: DamageType, source: Creature?) {
    val cause = blame ?: Fatality.of(type)
    val gore = Gore.of(h)
    corpses += Corpse(h.x, h.y, h.type, h.look, gore, cause, h.facing < 0, totalTime)
    if (corpses.size > MAX_CORPSES) corpses.removeAt(0)
    if (cause != Fatality.HIMMELFAHRT) stain(h.x, h.y, gore, 3)
    if (h.gear == null && h.look == null) {
        if (moodRng.nextInt(4) == 0) effects += Effect(EffectKind.TEXT, h.x, h.y - 1.7f, 0f, 0f, 0xFFF4EBD8.toInt(), 2.4f, 0f, "„${bi(Moods.LAST_WORDS.random(moodRng))}“")
        else if (moodRng.nextInt(4) == 0) log("${h.title}: ${bi(Moods.OBITS.random(moodRng))}")
    }
    val last = waveActive && !h.npc && echoes.isEmpty() && waveQueue.isEmpty() && stairQueue.isEmpty() && heroes.none { !it.npc }
    val rank = when {
        h.boss -> 2
        h.type == HeroType.PALADIN || last || source?.isHerald == true || source?.mercName != null -> 1
        else -> 0
    }
    if (h.gear == null || h.gear == SiegeGear.LEITER)
        finish(Finish(cause, rank, h.look?.label ?: h.title, source?.let { if (it.isHerald) herald.name else it.mercName ?: it.displayLabel } ?: "", h.type, h.look, null, source?.body, gore, null, source?.mercName, h.chief))
}

internal fun Game.fallenCreature(c: Creature, type: DamageType, source: Hero?) {
    if (inAfterlife && c.fighting && !c.allied && shades.size < Afterlife.MAX_ARMY) shades += c.body
    val gore = Gore.of(c.body)
    stain(c.x, c.y, gore, 3)
    if (!c.isHerald && c.mercName == null) return
    finish(Finish(blame ?: Fatality.of(type), if (c.isHerald) 2 else 1, if (c.isHerald) herald.name else c.mercName!!, source?.let { it.look?.label ?: it.title } ?: "",
        null, c.body, source?.type, source?.look, gore, c.mercName, killerChief = source?.chief))
}

private fun Game.finish(f: Finish) {
    finishes.addLast(f)
    while (finishes.size > 6) finishes.remove(finishes.minBy { it.rank })
}

internal fun Game.updateGore() {
    corpses.removeAll { totalTime - it.at > CORPSE_SECONDS }
    stains.removeAll { totalTime - it.at > CORPSE_SECONDS }
}
