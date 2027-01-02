package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

// =====================================================================
// Bündnisse: Feind, Waffenruhe, Verbündeter – mit Kulten und Mitspielern
// =====================================================================

/** Woran eine Einzelspielpartie entschieden wird. */
enum class WinRule(private val labelRaw: String, private val infoRaw: String) {
    KLASSISCH("Klassisch|Classic", "Überstehe alle Wellen, erforsche alles oder horte genug Gold.|Survive every wave, research everything or hoard enough gold."),
    VERNICHTUNG("Alle Gegner vernichten|Annihilate all enemies", "Nur wer jeden Herzstein der NPCs zerschlägt, gewinnt. Wellen, Forschung und Gold entscheiden nichts.|Only shattering every NPC Heartstone wins. Waves, research and gold decide nothing."),
    NACHLEBEN("Nachleben|Afterlife", "Statt der Lichtwacht hast du ein Gegenüber. In jeder Runde werden alle Kämpfer kopiert: deine Kopien fallen bei ihm ein, seine bei dir. Sie werden jede Runde stärker, und deine Gefallenen gehen als Schatten mit. Wer länger lebt, gewinnt.|Instead of the Lightwatch you have a counterpart. Each round every fighter is copied: your copies invade them, theirs invade you. They grow stronger every round, and your fallen go along as shades. Whoever lives longer wins.");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/**
 * Bündnisse nach dem Muster von Age of Empires 2: Haltungen gegenüber jedem anderen, Tribute mit Abschlag und der
 * verbündete Sieg.
 *
 * - **Kulte (Einzelspiel):** Jeder hat ein Ansehen von dir ([Npc.regard]) und einen Erzfeind ([Game.grudgeOf]).
 *   Ab [TRUCE_AT] nimmt er eine Waffenruhe an, ab [ALLY_AT] ein Bündnis. Er kann beides auch selbst aufkündigen.
 * - **Mitspieler:** Ein Bündnis gilt, sobald beide es wollen ([Game.allySeats] und [Game.alliedBy]).
 */
object Alliance {
    const val TRUCE_AT = 20
    const val ALLY_AT = 60
    /** Darunter kündigt der Kult das Bündnis, noch tiefer auch die Waffenruhe. */
    const val ALLY_LOST = 25
    const val TRUCE_LOST = -10
    /** Von einem Tribut geht so viel unterwegs verloren – mit Markt weniger. */
    const val FEE = 0.3f
    const val FEE_MARKET = 0.1f
    const val TRIBUTE = 100
    /** Gold, das einen Punkt Ansehen kauft. */
    const val GOLD_PER_POINT = 5f
    /** Ein verbündeter Kult schwächt fremde Herzsteine nur bis hierher; den letzten Schlag führst du. */
    const val ALLY_FLOOR = 0.2f
    /** Höchster Tribut, den ein Mitspieler auf einmal schicken kann. */
    const val MAX_TRIBUTE = 500
}

/** Was man als Tribut schicken kann. */
enum class Tribute(private val labelRaw: String, val worth: Float) {
    GOLD("Gold|Gold", 1f), BASALT("Basalt|Basalt", Ware.BASALT.value), NAHRUNG("Nahrung|Food", Ware.NAHRUNG.value);
    val label: String get() = bi(labelRaw)
}

/** Anfängliches Ansehen: gleiches Volk hält zusammen, sonst entscheidet der Startwert. */
internal fun Game.firstRegard(n: Npc): Int =
    -30 + Random(layoutSeed xor 0x414C4C59L xor n.index * 0x9E3779B9L).nextInt(31) + (if (n.faction == faction) 30 else 0)

fun Game.regardOf(n: Npc): Int = n.regard ?: firstRegard(n).also { n.regard = it }

internal fun Game.changeRegard(n: Npc, by: Int) { n.regard = (regardOf(n) + by).coerceIn(-100, 100) }

/** Der Erzfeind eines Kults: der nächste in der Reihe (reihum hat so jeder genau einen). Bei nur einem Kult keiner. */
fun Game.grudgeOf(n: Npc): Npc? = if (!solo || npcs.size < 2) null else npcs[(n.index + 1) % npcs.size]

/** Lebt der Kult noch unter seinem eigenen Herzstein? */
val Npc.standing: Boolean get() = state == Npc.State.HOSTILE || state == Npc.State.TRUCE || state == Npc.State.ALLY

/** Kulte, die für den Vernichtungssieg noch fallen müssen; Verbündete zählen beim verbündeten Sieg nicht. */
fun Game.foesLeft(): List<Npc> = (npcs + listOfNotNull(neighbour)).filter { it.standing && !(alliedVictory && it.state == Npc.State.ALLY) }

private fun Game.fightingWith(n: Npc) = sortie?.foe === n || guild.raid?.let { it.foe === n && !it.done } == true

/** Warum die Haltung [to] gegenüber [n] gerade nicht geht, oder null. */
fun Game.stanceProblem(n: Npc, to: Npc.State): String? = when {
    !solo -> tr("Im Mehrspieler verhandeln Kulte nicht.", "In multiplayer, cults do not negotiate.")
    !n.standing -> tr("${n.name} ist besiegt. Mit Trümmern verhandelt man nicht.", "${n.name} is defeated. One does not negotiate with rubble.")
    n.state == to -> tr("Das gilt schon.", "That already holds.")
    to == Npc.State.HOSTILE -> null
    fightingWith(n) -> tr("Deine Leute kämpfen gerade gegen ihn. Ruf sie erst zurück.", "Your people are fighting them right now. Call them back first.")
    to == Npc.State.TRUCE && n.state == Npc.State.ALLY -> null
    to == Npc.State.TRUCE && regardOf(n) < Alliance.TRUCE_AT -> tr("Sein Ansehen von dir ist zu niedrig (${regardOf(n)} von ${Alliance.TRUCE_AT}).", "Their regard for you is too low (${regardOf(n)} of ${Alliance.TRUCE_AT}).")
    to == Npc.State.ALLY && n.state != Npc.State.TRUCE -> tr("Erst braucht es eine Waffenruhe.", "A truce must come first.")
    to == Npc.State.ALLY && regardOf(n) < Alliance.ALLY_AT -> tr("Sein Ansehen von dir ist zu niedrig (${regardOf(n)} von ${Alliance.ALLY_AT}).", "Their regard for you is too low (${regardOf(n)} of ${Alliance.ALLY_AT}).")
    to == Npc.State.ALLY && grudgeOf(n)?.state == Npc.State.ALLY -> tr("Du bist mit seinem Erzfeind verbündet: ${grudgeOf(n)!!.name}.", "You are allied with their nemesis: ${grudgeOf(n)!!.name}.")
    to == Npc.State.ALLY || to == Npc.State.TRUCE -> null
    else -> tr("Das geht nicht.", "That is not possible.")
}

/** Ändert die Haltung: Waffenruhe, Bündnis oder Krieg. Wer einen Pakt bricht, verliert Ansehen bei allen. */
fun Game.setStance(n: Npc, to: Npc.State): String? {
    stanceProblem(n, to)?.let { return it }
    val was = n.state
    n.state = to
    when (to) {
        Npc.State.TRUCE -> {
            callOff(n)
            cards.addLast(Card(tr("Waffenruhe", "Truce"), if (was == Npc.State.ALLY) tr("Das Bündnis mit ${n.name} ist beendet. Ihr lasst euch in Ruhe.", "The alliance with ${n.name} is over. You leave each other alone.")
                else tr("${n.name} legt die Waffen nieder. Keine Trupps mehr, solange die Ruhe hält.", "${n.name} lays down arms. No more squads while the truce holds."), CardKind.GOOD, "🕊"))
        }
        Npc.State.ALLY -> {
            callOff(n)
            for (o in npcs) if (o !== n && o.standing && grudgeOf(o) === n) changeRegard(o, -15)
            cards.addLast(Card(tr("Bündnis geschlossen", "Alliance Sealed"),
                tr("${n.name} kämpft jetzt an deiner Seite: Helfer zu jeder Welle, keine Lichtwacht mehr aus seiner Treppe, und täglich ein Schlag gegen eure Feinde.",
                    "${n.name} now fights at your side: helpers for every wave, no more Lightwatch from their stairs, and a daily blow against your enemies."), CardKind.MAJOR, "🤝"))
        }
        else -> {
            // Verrat: Alle sehen zu.
            n.pactDay = day
            n.attackTimer = max(n.attackTimer, 60f)
            changeRegard(n, if (was == Npc.State.ALLY) -60 else -30)
            for (o in npcs) if (o !== n && o.standing) changeRegard(o, (if (was == Npc.State.ALLY) -20 else -10) + (if (grudgeOf(o) === n) 15 else 0))
            cards.addLast(Card(if (was == Npc.State.ALLY) tr("Verrat", "Betrayal") else tr("Die Ruhe ist vorbei", "The Truce Is Over"),
                tr("Du erklärst ${n.name} den Krieg. Angreifen kannst du ab morgen; wer noch lebt, traut dir weniger.", "You declare war on ${n.name}. You may attack from tomorrow; whoever still stands trusts you less."), CardKind.BAD, "🗡"))
        }
    }
    checkVictory()
    return null
}

/** Trupps des Kults ziehen ab. */
private fun Game.callOff(n: Npc) { heroes.removeAll { it.npc && it.band == n.band }; n.guards.clear() }

/** Anteil, der unterwegs verloren geht. */
val Game.tributeFee: Float get() = if (buildingCount(BuildingType.MARKT) > 0) Alliance.FEE_MARKET else Alliance.FEE

private fun Game.pay(t: Tribute, amount: Int): String? {
    val have = when (t) { Tribute.GOLD -> gold; Tribute.BASALT -> basalt; Tribute.NAHRUNG -> food }
    if (have < amount) return tr("Dafür fehlt ${t.label} ($amount).", "Not enough ${t.label.lowercase()} ($amount).")
    when (t) { Tribute.GOLD -> gold -= amount; Tribute.BASALT -> basalt -= amount; Tribute.NAHRUNG -> food -= amount }
    return null
}

/** Wie viel Ansehen ein Tribut bringt. */
fun Game.tributeRegard(t: Tribute, amount: Int = Alliance.TRIBUTE): Int = (amount * (1f - tributeFee) * t.worth / Alliance.GOLD_PER_POINT).roundToInt()

/** Tribut an einen Kult: hebt sein Ansehen von dir. Einmal am Tag. */
fun Game.payTribute(n: Npc, t: Tribute): String? {
    if (!solo || !n.standing) return tr("Dort ist niemand, der Tribut annimmt.", "No one there accepts tribute.")
    if (n.giftDay == day) return tr("Heute kam schon ein Tribut an.", "Tribute already arrived today.")
    pay(t, Alliance.TRIBUTE)?.let { return it }
    n.giftDay = day
    changeRegard(n, tributeRegard(t))
    log(tr("Tribut an ${n.name}: Ansehen ${regardOf(n)}.", "Tribute to ${n.name}: regard ${regardOf(n)}."))
    return null
}

/** Ein Herzstein ist gefallen: Wer den Kult hasste, dankt es dir; die anderen werden vorsichtig. */
internal fun Game.regardAfterFall(fallen: Npc) {
    if (!solo) return
    for (o in npcs) if (o !== fallen && o.standing) changeRegard(o, if (grudgeOf(o) === fallen) 40 else -10)
}

/** Ein geschlagener Kult fleht einmal um Frieden. */
internal fun Game.maybePlead(n: Npc) {
    if (!solo || n.pleaded || !n.hostile || n.heartHp <= 0f || n.heartHp > Npc.HEART_HP * 0.35f) return
    n.pleaded = true
    n.regard = max(regardOf(n), Alliance.TRUCE_AT + 5)
    cards.addLast(Card(tr("${n.chief} bittet um Frieden", "${n.chief} Sues for Peace"),
        tr("Der Herzstein von ${n.name} ist fast gebrochen. Ruf deine Leute zurück, dann nimmt er im Zellen-Menü eine Waffenruhe an. Oder schlag weiter zu.",
            "The Heartstone of ${n.name} is nearly broken. Call your people back and they will accept a truce in the cells menu. Or keep striking."), CardKind.INFO, "🏳"))
}

/** Täglich für Kulte in Waffenruhe oder Bündnis. */
internal fun Game.allianceDay(n: Npc) {
    n.strength += 0.7f
    n.garrison = min(Npc.MAX_GARRISON, n.garrison + 1)
    n.heartHp = min(Npc.HEART_HP, n.heartHp + 40f)
    changeRegard(n, ((devotion - 50f) / 15f).roundToInt().coerceIn(-3, 3))
    if (n.state == Npc.State.ALLY) {
        val foe = grudgeOf(n)?.takeIf { it.hostile } ?: npcs.filter { it.hostile }.minByOrNull { it.heartHp }
        if (foe != null) {
            val floor = Npc.HEART_HP * Alliance.ALLY_FLOOR
            val dmg = min(max(0f, foe.heartHp - floor), 20f + n.strength * 5f)
            foe.heartHp -= dmg
            foe.garrison = max(1, foe.garrison - 1)
            if (dmg >= 1f) log(tr("${n.name} greift ${foe.name} an: Herzstein −${dmg.toInt()}.", "${n.name} attacks ${foe.name}: Heartstone −${dmg.toInt()}."))
        }
        if (regardOf(n) < Alliance.ALLY_LOST) {
            n.state = Npc.State.TRUCE
            cards.addLast(Card(tr("Bündnis gekündigt", "Alliance Ended"), tr("${n.name} traut dir nicht mehr und verlässt das Bündnis. Die Waffen ruhen noch.", "${n.name} no longer trusts you and leaves the alliance. For now, arms stay down."), CardKind.BAD, "🕊"))
        }
    } else if (regardOf(n) < Alliance.TRUCE_LOST) {
        n.state = Npc.State.HOSTILE
        n.attackTimer = max(n.attackTimer, 60f)
        cards.addLast(Card(tr("Waffenruhe gebrochen", "Truce Broken"), tr("${n.name} hat genug von dir und greift wieder an.", "${n.name} has had enough of you and attacks again."), CardKind.BAD, "🗡"))
    }
}

// ---------------------------------------------------------------------
// Mitspieler
// ---------------------------------------------------------------------

/** Ein Bündnis mit einem Mitspieler gilt nur, wenn beide es wollen. */
fun Game.allied(seat: Int): Boolean = versus && seat in allySeats && seat in alliedBy

/** Bietet ein Bündnis an, nimmt es an oder kündigt es. */
fun Game.setAlly(seat: Int, on: Boolean): String? {
    val p = peers[seat] ?: return tr("Diesen Mitspieler gibt es nicht.", "There is no such player.")
    if (!on) {
        if (allied(seat)) allyBroken[seat] = day
        allySeats -= seat
        log(tr("Kein Bündnis mehr mit ${p.name}.", "No longer allied with ${p.name}."))
        return null
    }
    if (p.left) return tr("${p.name} hat die Partie verlassen.", "${p.name} has left the match.")
    if (sortie?.seat == seat && sortie?.phase != RaidPhase.HOME) return tr("Dein Heer zieht gerade gegen ${p.name}. Ruf es erst zurück.", "Your army is marching on ${p.name}. Call it back first.")
    // Es muss jemand übrig bleiben, den man besiegen kann.
    val others = livePeers.count { it.seat != seat && it.seat !in allySeats } + villages.count { it.hostile }
    if (others == 0) return tr("Dann gäbe es keinen Gegner mehr. Einer muss Feind bleiben.", "Then no opponent would be left. One must stay an enemy.")
    allySeats += seat
    if (allied(seat)) sealed(p.name) else log(tr("Bündnis angeboten: ${p.name} muss noch zustimmen.", "Alliance offered: ${p.name} still has to agree."))
    return null
}

private fun Game.sealed(who: String) {
    cards.addLast(Card(tr("Bündnis geschlossen", "Alliance Sealed"), tr("Du und $who seid verbündet: keine Feldzüge, keine Raubzüge, kein Abwerben. Nimmt einer von euch ein Dorf ein, gewinnt ihr beide.",
        "You and $who are allied: no campaigns, no raids, no poaching. If either of you takes a village, you both win."), CardKind.MAJOR, "🤝"))
}

/** Ein Mitspieler hat mitgeteilt, mit wem er verbündet sein will. */
internal fun Game.readAllies(seat: Int, who: String, wants: Boolean) {
    val was = allied(seat)
    if (wants) { if (!alliedBy.add(seat)) return } else if (!alliedBy.remove(seat)) return
    when {
        allied(seat) -> sealed(who)
        wants -> cards.addLast(Card(tr("$who bietet ein Bündnis an", "$who Offers an Alliance"), tr("Annehmen kannst du im Zellen-Menü unter „Front“.", "You can accept in the cells menu under “Front”."), CardKind.INFO, "🤝"))
        was -> {
            allySeats -= seat; allyBroken[seat] = day
            cards.addLast(Card(tr("Bündnis gebrochen", "Alliance Broken"), tr("$who hat euer Bündnis gekündigt. Ab morgen könnt ihr euch angreifen.", "$who has ended your alliance. From tomorrow you can attack each other."), CardKind.BAD, "🗡"))
        }
    }
}

/** Warum ein Mitspieler gerade nicht angegriffen werden darf, oder null. */
fun Game.allyShield(seat: Int): String? = when {
    allied(seat) -> tr("${peerName(seat)} ist dein Verbündeter.", "${peerName(seat)} is your ally.")
    allyBroken[seat] == day -> tr("Bis heute Nacht gilt das alte Bündnis noch.", "The old alliance still holds until tonight.")
    else -> null
}

/** Tribut an einen Mitspieler: kommt mit Abschlag bei ihm an. */
fun Game.sendTribute(seat: Int, t: Tribute, amount: Int = Alliance.TRIBUTE): String? {
    val p = peers[seat]?.takeIf { !it.left } ?: return tr("Diesen Mitspieler gibt es nicht mehr.", "That player is gone.")
    if (amount !in 1..Alliance.MAX_TRIBUTE) return tr("So viel trägt keine Karawane.", "No caravan carries that much.")
    pay(t, amount)?.let { return it }
    sendAct(seat, PvpAct.TRIBUTE, name = t.name, kills = (amount * (1f - tributeFee)).roundToInt())
    log(tr("Tribut unterwegs zu ${p.name}.", "Tribute on its way to ${p.name}."))
    return null
}

internal fun Game.receiveTribute(who: String, act: PvpAct) {
    val t = Tribute.entries.firstOrNull { it.name == act.name } ?: return
    val n = act.kills.coerceIn(0, Alliance.MAX_TRIBUTE)
    when (t) { Tribute.GOLD -> gold += n; Tribute.BASALT -> basalt += n; Tribute.NAHRUNG -> food += n }
    clampResources()
    cards.addLast(Card(tr("Tribut von $who", "Tribute from $who"), tr("+$n ${t.label}", "+$n ${t.label.lowercase()}"), CardKind.GOOD, "🎁"))
}
