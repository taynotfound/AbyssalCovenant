package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.max

// =====================================================================
// PvP: ein Kult für alle Spieler
// =====================================================================
//
// Jedes Gerät rechnet den Kult im Neutrum weiter selbst (Graben, Trupps), aber was mit ihm geschieht, ist gemeinsam:
// - Schaden am Herzstein zählt für alle. Jeder meldet, wie viel er insgesamt angerichtet hat; die anderen ziehen den
//   Zuwachs ab. Das tägliche Nachheilen bleibt dabei erhalten.
// - Den Ausgang (besiegt, übernommen, Marionette, vernichtet, leerer Herzstein, Freistatt) beschreibt ein Datensatz mit
//   Fassungsnummer. Wer etwas ändert, erhöht die Fassung; die höchste Fassung gilt, bei Gleichstand der kleinere Sitz.
// - Gehört der Kult danach einem Mitspieler, steht er bei allen anderen auf [Npc.State.FOREIGN]. Dessen Marionette ist
//   ihnen feindlich, wie es sich für die Feinde des Herrn gehört.
// - Einen leeren Herzstein sehen alle; jeder kann ihn mit seinem Vorboten besetzen. Fremde Helden würfelt nur, wer ihn
//   freigegeben hat, damit nicht auf jedem Gerät ein anderer Held einzieht.

/** Was dieser Spieler über den Kult mitschickt (null ohne Kult). */
fun Game.npcShare(n: Npc? = npc): JSONObject? {
    if (n == null || !versus) return null
    val me = pvp?.seat ?: return null
    // Eigene Änderung? Dann eine neue Fassung ausgeben.
    if (n.state != Npc.State.FOREIGN && n.state != n.sharedState) {
        n.shareVer++; n.shareSeat = me; n.sharedState = n.state
    }
    val o = JSONObject().put("d", n.dealt.toInt())
    if (n.shareVer == 0) return o
    o.put("v", n.shareVer).put("st", n.sharedState.name)
    // Weitergereicht, wenn der Urheber ein anderer ist: so erfährt es auch, wer ihn gerade nicht hört.
    if (n.shareSeat != me) o.put("o", n.shareSeat)
    n.ruler?.let { o.put("r", it) }
    n.style?.let { o.put("y", it.name) }
    n.founder?.let { o.put("f", it.name) }
    return o
}

/** Den Kult-Datensatz eines Mitspielers lesen: Schaden übernehmen, neuere Ausgänge anwenden. */
fun Game.readNpcShare(seat: Int, who: String, o: JSONObject?, n: Npc? = npc) {
    if (n == null) return
    val me = pvp?.seat ?: return
    if (o == null || seat == me) return
    // 1. Schaden am Herzstein
    val d = o.optInt("d", 0).toFloat()
    val before = n.peerDealt[seat] ?: 0f
    if (d > before) {
        n.peerDealt[seat] = d
        if (n.state == Npc.State.HOSTILE) n.heartHp = max(0f, n.heartHp - (d - before))
    }
    // 2. Ausgang
    val v = o.optInt("v", 0)
    if (v == 0) return
    val origin = if (o.has("o")) o.optInt("o", seat) else seat
    if (origin == me) return
    val newer = v > n.shareVer || (v == n.shareVer && origin < n.shareSeat)
    if (!newer) return
    val st = runCatching { Npc.State.valueOf(o.optString("st")) }.getOrNull() ?: return
    if (st == Npc.State.FOREIGN || st == Npc.State.HOSTILE) return
    val name = peers[origin]?.name ?: who
    val wasMine = n.state == Npc.State.DEFEATED || n.state == Npc.State.RUINS
    n.shareVer = v; n.shareSeat = origin; n.sharedState = st
    n.ruler = o.optString("r").ifBlank { n.ruler }
    o.optString("y").takeIf { it.isNotBlank() }?.let { y -> runCatching { Npc.Style.valueOf(y) }.getOrNull()?.let { n.style = it } }
    o.optString("f").takeIf { it.isNotBlank() }?.let { f -> runCatching { Npc.Founder.valueOf(f) }.getOrNull()?.let { n.founder = it } }
    val cult = n.name.ifBlank { tr("der Kult", "the cult") }
    fun heart(on: Boolean) {
        val t = if (on) Tile.HEART else Tile.FLOOR
        for (y in n.heartY - 1..n.heartY + 1) for (x in n.heartX - 1..n.heartX + 1) tiles[idx(x, y)] = t
        mapVersion++
    }
    val msg: String = when (st) {
        Npc.State.VACANT -> {
            n.state = Npc.State.VACANT; n.foreignOwner = -1
            heart(true)
            tr("$name hat den Kult vernichtet und einen neuen Herzstein zugelassen. Er glimmt leer im Neutrum – dein Vorbote kann ihn besetzen.",
                "$name destroyed the cult and allowed a new Heartstone. It glows empty in the Neutrum – your herald may claim it.")
        }
        Npc.State.NEUTRAL -> {
            n.state = Npc.State.NEUTRAL; n.foreignOwner = -1
            // Die Freistatt kennt dich erst jetzt: Treue wie bei einem Kultkrieger als Gründer
            val by = if (n.founder == Npc.Founder.PLAYER) Npc.Founder.NPC else (n.founder ?: Npc.Founder.WAVE)
            n.loyalty = Npc.startLoyalty(by, devotion)
            heart(true)
            tr("${n.name} ist eine neutrale Freistatt. Loyalität dir gegenüber ${n.loyalty} %; ab ${Npc.JOIN_LOYALTY} % schließt sie sich dir an.",
                "${n.name} is a neutral free hold. Loyalty towards you ${n.loyalty} %; at ${Npc.JOIN_LOYALTY} % it joins you.")
        }
        else -> {
            n.state = Npc.State.FOREIGN; n.foreignKind = st; n.foreignOwner = origin; n.foreignName = name
            when (st) {
                Npc.State.DEFEATED -> {
                    n.heartHp = 0f
                    if (wasMine) tr("$name war schneller: Der Herzstein des Kults gehört ihm, er entscheidet über sein Schicksal.",
                        "$name was quicker: the cult's Heartstone is theirs to decide.")
                    else tr("$name hat den Herzstein von $cult zerstört und entscheidet über sein Schicksal.",
                        "$name destroyed the Heartstone of $cult and decides its fate.")
                }
                Npc.State.ANNEXED -> tr("$name hat $cult übernommen: Gebiet, Truppen und Forschung gehören jetzt ihm.",
                    "$name annexed $cult: its land, troops and research are theirs now.")
                Npc.State.PUPPET -> tr("${n.name} ist jetzt ein Marionettenstaat von $name – und dir feindlich. Seine Trupps kommen seltener, aber sie kommen.",
                    "${n.name} is now a puppet state of $name – and hostile to you. Its squads come less often, but they come.")
                Npc.State.RUINS -> { n.flatten(this); heart(false); tr("$name hat $cult vernichtet.", "$name annihilated $cult.") }
                Npc.State.YOURS -> { heart(false); tr("$name hat das Neutrum in Besitz genommen.", "$name took the Neutrum for themselves.") }
                else -> return
            }
        }
    }
    cards.addLast(Card(tr("Der Kult im Neutrum", "The cult in the Neutrum"), msg, if (st == Npc.State.VACANT) CardKind.INFO else CardKind.MAJOR, "👑"))
}
