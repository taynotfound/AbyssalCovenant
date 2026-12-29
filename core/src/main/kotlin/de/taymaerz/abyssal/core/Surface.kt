package de.taymaerz.abyssal.core

import kotlin.math.min
import kotlin.random.Random

/**
 * „Oberwelt entdecken“ – die Forschung nach allen Forschungen.
 *
 * Freigeschaltet, wenn Kult und Magie (die Fusionsbindungen) ganz erforscht und alle Pakte der Diplomatie
 * gekauft sind. Der Start kostet absurd viel ([COST_GOLD] Gold, [COST_BASALT] Basalt, [COST_ESSENCE] Essenz,
 * [COST_RELICS] Relikte). Danach steigt der Fortschritt um 1 % je [SECONDS_PER_PERCENT] Sekunden.
 * Alle [STEP] % hält er an: Erst wenn eine Welle eigener Kreaturen nach oben geschickt wurde, geht es weiter.
 * Die Welle kehrt nach [PARTY_SECONDS] Sekunden mit Beute und einem Bericht zurück.
 *
 * Wie die Oberwelt aussieht, steht noch nicht fest – bei 100 % ist sie „entdeckt“.
 */
object Surface {
    /** Bleibt unter [Balance.ECONOMY_GOAL]: Sonst käme beim Ansparen immer erst der Wirtschaftssieg. */
    const val COST_GOLD = 1500f
    const val COST_BASALT = 3000f
    const val COST_ESSENCE = 1000f
    const val COST_RELICS = 10
    const val SECONDS_PER_PERCENT = 1.9f
    const val STEP = 8
    const val PARTY_SECONDS = 180f
    const val MAX_PARTY = 5

    /** Kult-Zweig. */
    val CULT = listOf(Tech.KERZENWACHS, Tech.GESANGSKUNST, Tech.MAHNMALE)
    /** Magie: die Bindungen der Fusion. */
    val MAGIC = listOf(Tech.ERSTE_BINDUNG, Tech.ZWEITE_BINDUNG, Tech.DRITTE_BINDUNG)

    internal val REPORTS = listOf(
        "Oben ist der Himmel so weit, dass zwei Goblins vor Angst geweint haben.|Up there the sky is so wide that two goblins wept with fear.",
        "Sie fanden eine Straße aus glattem Stein, die nirgends endet.|They found a road of smooth stone that ends nowhere.",
        "Ein Dorf schlief. Niemand hat sie gesehen – glauben sie.|A village slept. Nobody saw them – they think.",
        "Die Sonne brennt. Wer zurückkam, schwört, dass sie wandert.|The sun burns. Those who returned swear it moves.",
        "Sie brachten Erde mit, die nach Regen riecht.|They brought back earth that smells of rain.",
        "Hinter den Hügeln stehen Türme mit Glocken. Die Lichtwacht wohnt dort nicht allein.|Behind the hills stand towers with bells. The Lightwatch does not live there alone.",
    )
}

/** Eine Welle, die gerade oben ist. */
class SurfaceParty(val ids: List<Int>, var remaining: Float, val power: Int)

/** Ob die Voraussetzungen erfüllt sind: Kult und Magie komplett, Diplomatie komplett. */
fun Game.surfaceUnlocked(): Boolean =
    (Surface.CULT + Surface.MAGIC).all { has(it) } && Diplomacy.offersFor(faction).all { it.key in pacts }

/** Was noch fehlt, als kurze Liste (leer = freigeschaltet). */
fun Game.surfaceMissing(): List<String> = buildList {
    val cult = Surface.CULT.count { has(it) }; val magic = Surface.MAGIC.count { has(it) }
    val offers = Diplomacy.offersFor(faction); val bought = offers.count { it.key in pacts }
    if (cult < Surface.CULT.size) add(tr("Kult $cult/${Surface.CULT.size}", "Cult $cult/${Surface.CULT.size}"))
    if (magic < Surface.MAGIC.size) add(tr("Magie (Bindungen) $magic/${Surface.MAGIC.size}", "Magic (bindings) $magic/${Surface.MAGIC.size}"))
    if (bought < offers.size) add(tr("Diplomatie (Pakte) $bought/${offers.size}", "Diplomacy (pacts) $bought/${offers.size}"))
}

/** Der nächste Halt (8, 16, … 96), an dem eine Welle nach oben muss; 100, wenn keiner mehr kommt. */
fun Game.surfaceGate(): Int = min(100, (surfaceWaves + 1) * Surface.STEP)

/** Steht die Forschung gerade still, weil eine Welle nach oben muss? */
fun Game.surfaceWaiting(): Boolean = surfaceStarted && surfaceGate() < 100 && surfaceProgress >= surfaceGate()

fun Game.startSurface(): String? {
    if (surfaceStarted) return tr("Die Oberwelt wird schon erforscht.", "The surface is already being explored.")
    if (!surfaceUnlocked()) return tr("Erst Kult, Magie und Diplomatie komplett: ", "First complete cult, magic and diplomacy: ") + surfaceMissing().joinToString()
    if (gold < Surface.COST_GOLD || basalt < Surface.COST_BASALT || essence < Surface.COST_ESSENCE || relics < Surface.COST_RELICS) {
        return tr("Braucht ${Surface.COST_GOLD.toInt()} Gold, ${Surface.COST_BASALT.toInt()} Basalt, ${Surface.COST_ESSENCE.toInt()} Essenz und ${Surface.COST_RELICS} Relikte.",
            "Needs ${Surface.COST_GOLD.toInt()} gold, ${Surface.COST_BASALT.toInt()} basalt, ${Surface.COST_ESSENCE.toInt()} essence and ${Surface.COST_RELICS} relics.")
    }
    gold -= Surface.COST_GOLD; basalt -= Surface.COST_BASALT; essence -= Surface.COST_ESSENCE; relics -= Surface.COST_RELICS
    surfaceStarted = true
    surfaceProgress = 0f
    log(tr("Die Forschung „Oberwelt entdecken“ beginnt.", "The research “Discover the Surface” begins."))
    cards.addLast(Card(tr("Oberwelt entdecken", "Discover the Surface"),
        tr("Der Bund richtet den Blick nach oben. Alle ${Surface.STEP} % muss eine Welle hinauf, bevor es weitergeht.",
            "The Covenant turns its gaze upward. Every ${Surface.STEP} % a wave must go up before research continues."), CardKind.MAJOR, "☀"))
    return null
}

/** Schickt eine Welle (1–[Surface.MAX_PARTY] Kreaturen) nach oben; nur, wenn die Forschung darauf wartet. */
fun Game.sendSurfaceWave(team: List<Creature>): String? {
    if (!surfaceWaiting()) return tr("Gerade muss keine Welle nach oben.", "No wave needs to go up right now.")
    if (team.isEmpty() || team.size > Surface.MAX_PARTY) return tr("Eine Welle besteht aus 1 bis ${Surface.MAX_PARTY} Kreaturen.", "A wave consists of 1 to ${Surface.MAX_PARTY} creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    team.forEach { it.state = CreatureState.EXPEDITION }
    surfaceParties += SurfaceParty(team.map { it.id }, Surface.PARTY_SECONDS, team.sumOf { it.power })
    surfaceWaves++
    log(tr("Eine Welle von ${team.size} steigt nach oben. Die Forschung geht weiter.", "A wave of ${team.size} climbs up. Research continues."))
    return null
}

internal fun Game.updateSurface(dt: Float) {
    if (surfaceStarted && surfaceProgress < 100f) {
        val gate = surfaceGate().toFloat()
        if (surfaceProgress < gate) {
            surfaceProgress = min(gate, surfaceProgress + dt / Surface.SECONDS_PER_PERCENT)
            if (surfaceProgress >= gate) {
                if (gate >= 100f) {
                    cards.addLast(Card(tr("Die Oberwelt ist entdeckt", "The Surface Is Discovered"),
                        tr("100 %. Der Bund kennt jetzt den Weg nach oben. Was dort wartet, wird sich zeigen.", "100 %. The Covenant now knows the way up. What waits there remains to be seen."),
                        CardKind.MAJOR, "☀"))
                    gainRenown(10)
                } else {
                    cards.addLast(Card(tr("${gate.toInt()} %: Eine Welle muss hinauf", "${gate.toInt()} %: A wave must go up"),
                        tr("Die Forschung hält an, bis du im Forschungsmenü eine Welle nach oben schickst.", "Research pauses until you send a wave up in the research menu."), CardKind.INFO, "☀"))
                }
            }
        }
    }
    if (surfaceParties.isEmpty()) return
    for (p in surfaceParties.toList()) {
        p.remaining -= dt
        if (p.remaining > 0f) continue
        surfaceParties.remove(p)
        val back = creatures.filter { it.id in p.ids }
        back.forEach { it.state = CreatureState.AKTIV; it.x = gateX + 0.5f; it.y = gateY + 1.5f; it.xp += 15f }
        val g = 40f * p.power; val e = 8f * p.power
        gold = min(storage, gold + g); essence = min(essenceCap, essence + e)
        val report = bi(Surface.REPORTS[Random(surfaceWaves * 31L + p.power).nextInt(Surface.REPORTS.size)])
        cards.addLast(Card(tr("Rückkehr aus der Oberwelt", "Return from the Surface"),
            tr("$report\n\n${back.size} Kreaturen sind zurück: +${g.toInt()} Gold, +${e.toInt()} Essenz.", "$report\n\n${back.size} creatures are back: +${g.toInt()} gold, +${e.toInt()} essence."),
            CardKind.GOOD, "☀"))
    }
}
