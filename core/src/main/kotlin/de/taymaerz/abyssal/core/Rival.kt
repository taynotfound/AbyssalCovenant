package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Der Gegenkult: Ein zweiter Kult gräbt im selben Berg und wetteifert mit dir um Ansehen.
 *
 * Er wird ab Tag [START_DAY] aktiv und wächst jeden Tag. Je feindseliger er ist, desto eher greift er
 * an – auf seine Art: Glut-Kulte überfallen, Stille-Kulte sabotieren, Stimmungs-Kulte plündern
 * deine Expeditionsziele vorher leer. Du kannst ihn mit einer Zelle überfallen oder dir mit Tribut
 * ein paar Tage Ruhe kaufen. Jede Niederlage bremst sein Wachstum; sinkt seine Stärke unter [CRUSHED_AT]
 * oder führst du mit [CRUSH_LEAD] Siegen, ist er zerschlagen.
 *
 * Er hat einen eigenen Zufall, damit die übrige Simulation (und ihre Tests) unberührt bleibt.
 */
class Rival(private val seed: Long) {
    var faction: Faction? = null
    var strength = 14f
    var renown = 0
    var hostility = 20f
    var truceUntilDay = 0
    var raidedDay = -1
    var crushed = false
    var playerWins = 0
    var rivalWins = 0
    private var rolls = 0L

    val active: Boolean get() = faction != null && !crushed
    val name: String get() = faction?.let { NAMES[it.ordinal % NAMES.size].let(::bi) } ?: ""
    fun truce(day: Int) = day < truceUntilDay
    fun tributeCost(): Int = (40 + strength * 2.5f).toInt()

    internal fun rng(day: Int) = Random(seed xor (day.toLong() * 7919L) xor (++rolls shl 24))

    companion object {
        const val START_DAY = 3
        const val CRUSHED_AT = 6f
        /** So viele Siege mehr als er, und der Gegenkult zerfällt. */
        const val CRUSH_LEAD = 5
        const val TRUCE_DAYS = 3
        private val NAMES = listOf(
            "Die Kinder des Kraters|The Children of the Crater",
            "Der Aschebund|The Ash League",
            "Die Bleiche Hand|The Pale Hand",
            "Der Knochenchor|The Bone Choir",
            "Die Rote Zunge|The Red Tongue",
            "Der Schwarze Brunnen|The Black Well",
        )
    }
}

/** Abwehrkraft gegen einen Überfall des Gegenkults: kampfbereite Kreaturen, Fallen, Herold. */
fun Game.rivalDefense(): Float =
    creatures.filter { it.fighting }.sumOf { it.power }.toFloat() * 3f + trap.count { it >= 0 } * 1.5f + warbandSize() * 2f

/** Wird zu Beginn jedes Tages aufgerufen. */
internal fun Game.rivalDay() {
    val r = rival
    // Wohnt schon ein echter Gegner hinter dem Neutrum, braucht es den unsichtbaren nicht.
    if (neighbour != null || r.crushed || !factionChosen || day < Rival.START_DAY) return
    val rnd = r.rng(day)
    if (r.faction == null) {
        val others = Faction.entries.filter { it != faction }
        r.faction = others[rnd.nextInt(others.size)]
        cards.addLast(Card(
            tr("Ein Gegenkult", "A rival cult"),
            tr("Tiefer im Berg graben andere. ${r.name} (${r.faction!!.label}) beansprucht dieselben Adern, dieselben Dörfer, denselben Schläfer. Sie werden wachsen – und sie werden kommen. Du findest sie bei den Zellen.",
                "Others are digging deeper in the mountain. ${r.name} (${r.faction!!.label}) claims the same veins, the same villages, the same Sleeper. They will grow – and they will come. You'll find them under Cells."),
            CardKind.STORY, "🕯",
        ))
        log(tr("Ein Gegenkult regt sich: ${r.name}.", "A rival cult stirs: ${r.name}."))
        return
    }
    val kind = r.faction!!.systemKind
    // Jede Niederlage gegen dich bremst sein Wachstum.
    val growth = 1f / (1f + 0.25f * r.playerWins)
    r.strength += (2.5f + min(day, 16) * 0.5f + rnd.nextFloat() * 3f + (if (kind == FactionSystem.EMBER) 1f else 0f)) * growth
    r.renown += 1 + (r.strength / 12f).toInt() + (if (kind == FactionSystem.SILENCE) 1 else 0)
    if (r.truce(day)) { r.hostility = max(0f, r.hostility - 5f); return }
    if (day == r.truceUntilDay && day > 0) log(tr("Die Ruhe mit ${r.name} ist vorbei.", "The calm with ${r.name} is over."))
    r.hostility = min(100f, r.hostility + 8f + (if (renown > r.renown) 6f else 0f) + (if (kind == FactionSystem.EMBER) 4f else 0f))
    if (rnd.nextFloat() * 100f >= r.hostility) return
    when (kind) {
        FactionSystem.EMBER -> rivalRaid(rnd)
        FactionSystem.SILENCE -> if (rnd.nextBoolean()) rivalSabotage() else rivalRaid(rnd)
        FactionSystem.MOOD -> if (rnd.nextBoolean()) rivalPoach(rnd) else rivalRaid(rnd)
    }
}

private fun Game.rivalRaid(rnd: Random) {
    val r = rival
    val attack = r.strength * (0.75f + rnd.nextFloat() * 0.5f)
    val defense = rivalDefense()
    if (defense >= attack) {
        r.strength *= 0.85f
        r.hostility = max(0f, r.hostility - 10f)
        r.playerWins++
        gainRenown(2)
        cards.addLast(Card(
            tr("Überfall abgewehrt", "Raid repelled"),
            tr("${r.name} schlich sich in der Nacht ans Tor – und lief in deine Wachen. Sie ziehen sich zurück. +2 Ruhm.",
                "${r.name} crept up to the gate in the night – and ran into your guards. They retreat. +2 renown."),
            CardKind.GOOD, "🛡",
        ))
        log(tr("${r.name}: Überfall abgewehrt.", "${r.name}: raid repelled."))
    } else {
        val g = min(gold * 0.25f, r.strength * 4f)
        val f = food * 0.15f
        gold -= g; food -= f
        r.strength += 2f
        r.hostility = max(0f, r.hostility - 25f)
        r.rivalWins++
        cards.addLast(Card(
            tr("Überfall durch ${r.name}", "Raid by ${r.name}"),
            tr("Sie kamen durchs Tor, während alle schliefen. −${g.toInt()} Gold, −${f.toInt()} Nahrung.\n\nMehr Kreaturen im Dienst und mehr Fallen schrecken sie ab.",
                "They came through the gate while everyone slept. −${g.toInt()} gold, −${f.toInt()} food.\n\nMore creatures on duty and more traps deter them."),
            CardKind.BAD, "🗡",
        ))
        log(tr("${r.name} plündert die Vorräte.", "${r.name} plunders the stores."))
    }
}

private fun Game.rivalSabotage() {
    val r = rival
    devotion = max(0f, devotion - 6f); fear = min(100f, fear + 6f)
    r.hostility = max(0f, r.hostility - 15f)
    cards.addLast(Card(
        tr("Flüstern in den Gängen", "Whispers in the tunnels"),
        tr("Boten von ${r.name} säen Zweifel unter deinen Anhängern. −6 Hingabe, +6 Furcht.",
            "Envoys of ${r.name} sow doubt among your followers. −6 devotion, +6 fear."),
        CardKind.BAD, "🕯",
    ))
    log(tr("${r.name} sabotiert die Gemeinde.", "${r.name} sabotages the flock."))
}

private fun Game.rivalPoach(rnd: Random) {
    val r = rival
    val t = ExpeditionTarget.entries[rnd.nextInt(ExpeditionTarget.entries.size)]
    lastRaidMs[t.ordinal] = max(lastRaidMs[t.ordinal], lastNowMs)
    r.strength += 1.5f
    r.hostility = max(0f, r.hostility - 15f)
    cards.addLast(Card(
        tr("${t.label} geplündert", "${t.label} plundered"),
        tr("${r.name} war schneller. Dort gibt es vorerst weniger zu holen.", "${r.name} got there first. There is less to take there for now."),
        CardKind.BAD, "🗺",
    ))
    log(tr("${r.name} plündert ${t.label}.", "${r.name} plunders ${t.label}."))
}

/** Chance, dass eine Zelle aus [team] den Gegenkult erfolgreich überfällt. */
fun Game.rivalRaidChance(team: List<Creature>): Float {
    val score = team.sumOf { it.power } * 6f + 4f
    return (score / (score + rival.strength)).coerceIn(0.05f, 0.95f)
}

/** Überfall auf den Gegenkult. Einmal pro Tag, 1–3 freie Kreaturen. */
fun Game.raidRival(team: List<Creature>, nowMs: Long): String? {
    val r = rival
    if (!r.active) return tr("Es gibt keinen Gegenkult zu überfallen.", "There is no rival cult to raid.")
    if (team.isEmpty() || team.size > 3) return tr("Eine Zelle besteht aus 1 bis 3 Kreaturen.", "A cell consists of 1 to 3 creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    if (r.raidedDay == day) return tr("Heute wurde schon ein Überfall gewagt.", "A raid was already attempted today.")
    val rnd = r.rng(day)
    r.raidedDay = day
    val chance = rivalRaidChance(team)
    val wasTruce = r.truce(day)
    r.truceUntilDay = 0
    if (rnd.nextFloat() < chance) {
        val g = r.strength * 3f; val e = r.strength
        gold += g; essence = min(essenceCap, essence + e)
        r.strength *= 0.65f
        r.hostility = min(100f, r.hostility + 15f)
        r.playerWins++
        gainRenown(3)
        team.forEach { it.xp += 10f }
        var text = tr("Deine Zelle bricht in die Hallen von ${r.name} ein. +${g.toInt()} Gold, +${e.toInt()} Essenz, +3 Ruhm.",
            "Your cell breaks into the halls of ${r.name}. +${g.toInt()} gold, +${e.toInt()} essence, +3 renown.")
        if (wasTruce) text += tr("\n\nDer Waffenstillstand ist gebrochen.", "\n\nThe truce is broken.")
        if (r.strength < Rival.CRUSHED_AT || r.playerWins >= r.rivalWins + Rival.CRUSH_LEAD) {
            r.crushed = true
            relics++
            gainRenown(5)
            text += tr("\n\n${r.name} ist zerschlagen. Ihr Reliquiar gehört jetzt dir. +1 Relikt, +5 Ruhm.",
                "\n\n${r.name} is crushed. Their reliquary is yours now. +1 relic, +5 renown.")
            log(tr("${r.name} ist zerschlagen.", "${r.name} is crushed."))
        }
        cards.addLast(Card(tr("Überfall gelungen", "Raid succeeded"), text, if (r.crushed) CardKind.MAJOR else CardKind.GOOD, "⚔"))
    } else {
        r.strength += 2f
        r.hostility = min(100f, r.hostility + 10f)
        r.rivalWins++
        team.forEach { it.state = CreatureState.VERWUNDET; it.injuredUntilMs = nowMs + 30 * 60_000L / (if (testExpeditions) 120 else 1) }
        cards.addLast(Card(tr("Überfall gescheitert", "Raid failed"),
            tr("${r.name} hatte Wachen aufgestellt. Deine Zelle schleppt sich verwundet zurück.", "${r.name} had posted guards. Your cell limps home wounded."),
            CardKind.BAD, "⚔"))
    }
    log(tr("Überfall auf ${r.name}.", "Raid on ${r.name}."))
    return null
}

/** Tribut: kauft [Rival.TRUCE_DAYS] Tage Ruhe und senkt die Feindseligkeit. */
fun Game.payRivalTribute(): String? {
    val r = rival
    if (!r.active) return tr("Es gibt keinen Gegenkult.", "There is no rival cult.")
    if (r.truce(day)) return tr("Die Ruhe hält noch.", "The calm still holds.")
    val cost = r.tributeCost()
    if (gold < cost) return tr("Der Tribut kostet $cost Gold.", "The tribute costs $cost gold.")
    gold -= cost
    r.strength += cost / 40f
    r.truceUntilDay = day + Rival.TRUCE_DAYS
    r.hostility = 0f
    log(tr("Tribut an ${r.name}: $cost Gold für ${Rival.TRUCE_DAYS} Tage Ruhe.", "Tribute to ${r.name}: $cost gold for ${Rival.TRUCE_DAYS} days of calm."))
    return null
}
