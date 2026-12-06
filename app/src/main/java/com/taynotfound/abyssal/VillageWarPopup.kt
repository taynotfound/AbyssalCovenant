package com.taynotfound.abyssal

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.taynotfound.abyssal.core.Body
import com.taynotfound.abyssal.core.VillageWar
import com.taynotfound.abyssal.core.tr

/**
 * Hot-Seat-Oberfläche für „Krieg der Dörfer“: 2–12 Spieler geben ein Gerät reihum weiter.
 *
 * Ablauf: Spielerzahl wählen → jeder wählt seine drei Einheiten → reihum angreifen, mustern oder
 * einen gefallenen Krieger zurückholen. Kein Netzwerk, alles lokal auf diesem Gerät.
 */
class VillageWarPopup(private val act: Context, private val onClose: () -> Unit) : FrameLayout(act) {

    internal var war = VillageWar()
    private var players = 4
    private val picked = mutableListOf<Body>()
    private var lastRaid: VillageWar.Raid? = null
    private var lastNote: String? = null

    init {
        setBackgroundColor(Color.argb(240, 6, 4, 2))
        isClickable = true
        rebuild()
    }

    /** Nur für Tests: Spielstand vorbereiten und neu zeichnen. */
    internal fun prepareForTest(count: Int, withUnits: Boolean = false) {
        war = VillageWar(1)
        war.start(count)
        if (withUnits) repeat(count) {
            war.chooseUnits(Body.entries.filter { it.roster && it.faction == war.current.faction }.take(3))
        }
        rebuild()
    }

    internal fun rebuild() {
        removeAllViews()
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.panelBg(act, 14f, Pal.PANEL, Pal.PANEL2, Pal.GOLD, 1.6f)
            setPadding(act.dp(14f), act.dp(12f), act.dp(14f), act.dp(12f))
            isClickable = true
        }
        val head = Ui.column(act)
        head.addView(Ui.text(act, tr("Krieg der Dörfer", "War of Villages"), 20f, Pal.GOLD, bold = true, serif = true))
        head.addView(Ui.text(act, subtitle(), 12f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, 0) })
        card.addView(head)

        val scroll = ScrollView(act).apply { isVerticalScrollBarEnabled = false }
        val col = Ui.column(act)
        scroll.addView(col)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = act.dp(8f) })

        when {
            !war.villages.isEmpty() && war.over -> finish(col)
            war.villages.isEmpty() -> setup(col)
            war.waitingForUnits -> choose(col)
            else -> play(col)
        }

        card.addView(Ui.button(act, tr("Zurück zum Titel", "Back to title"), primary = false) { onClose() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })
        addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            setMargins(act.dp(10f), act.dp(10f), act.dp(10f), act.dp(10f))
        })
    }

    private fun subtitle(): String = when {
        war.villages.isEmpty() -> tr("2–12 Spieler, ein Gerät – reihum.", "2–12 players, one device – taking turns.")
        war.over -> tr("Der Krieg ist entschieden.", "The war is decided.")
        war.waitingForUnits -> tr("Dorf ${war.current.player} wählt seine drei Einheiten.", "Village ${war.current.player} picks its three units.")
        else -> tr("Runde ${war.round} · Dorf ${war.current.player} ist am Zug.", "Round ${war.round} · village ${war.current.player} is up.")
    }

    // ------------------------------------------------------------------ Aufbau

    private fun setup(col: LinearLayout) {
        col.addView(Ui.text(act, tr(
            "Jeder Spieler führt ein Dorf seiner Fraktion, wählt drei Einheiten aus der eigenen Schar und greift dann reihum die anderen Dörfer an. Ein Dorf fällt, wenn die Palisade bricht und kein Krieger mehr steht. Wer zuletzt steht, gewinnt. Eine Razzia löscht kein frisches Dorf aus: Nur angeschlagene Krieger fallen (höchstens ${VillageWar.RAID_MAX_KILLS} je Seite), und im eigenen Zug flickt jedes Dorf ${VillageWar.WALL_MENDING.toInt()} Palisade – eine Eroberung braucht mehrere Züge.\n\nAlles läuft auf diesem Gerät: Das Gerät wandert einfach weiter.",
            "Every player runs a village of their faction, picks three units from their own horde and then attacks the other villages in turn. A village falls when its palisade breaks and no warrior is left standing. The last one standing wins.\n\nEverything runs on this device: just pass it along.",
        ), 13f, Pal.TEXT))

        val row = Ui.row(act, spacingDp = 8f)
        row.addView(Ui.button(act, "–", primary = false) { players = (players - 1).coerceAtLeast(VillageWar.MIN_PLAYERS); rebuild() })
        row.addView(Ui.text(act, tr("$players Spieler", "$players players"), 16f, Pal.GOLD, bold = true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Ui.button(act, "+", primary = false) { players = (players + 1).coerceAtMost(VillageWar.MAX_PLAYERS); rebuild() })
        col.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(14f) })

        col.addView(Ui.button(act, tr("Krieg beginnen", "Begin the war")) {
            Sfx.play(Sfx.S.HORN)
            lastNote = war.start(players)
            rebuild()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })

        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER)) }
        col.addView(Ui.text(act, tr(
            "Jede Fraktion kommt nur einmal vor; die Reihenfolge wird ausgelost.",
            "Each faction appears only once; the order is drawn at random.",
        ), 12f, Pal.MUTED).apply { setPadding(0, act.dp(8f), 0, 0) })
    }

    private fun choose(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, tr("Gerät an Spieler ${v.player} geben", "Pass the device to player ${v.player}"), 15f, Pal.GOLD, bold = true))
        col.addView(Ui.text(act, tr("Dein Dorf: ${v.faction.label} · ${v.faction.techStrand}", "Your village: ${v.faction.label} · ${v.faction.techStrand}"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, act.dp(6f)) })
        col.addView(Ui.text(act, tr(
            "Wähle genau ${VillageWar.PICK} Einheiten aus den sieben deiner Fraktion. Danach ist der Nächste dran.",
            "Pick exactly ${VillageWar.PICK} of your faction's seven units. Then it is the next player's turn.",
        ), 12.5f, Pal.TEXT))
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(4f), 0, 0) }) }

        for (b in Body.entries.filter { it.roster && it.faction == v.faction }) {
            val on = b in picked
            val st = b.stats
            col.addView(Ui.card(
                act, null, b.label,
                tr("${b.info}\nLeben ${st.hp.toInt()} · Angriff ${st.attack.toInt()} · Stufe ${b.tier}",
                    "${b.info}\nHealth ${st.hp.toInt()} · attack ${st.attack.toInt()} · tier ${b.tier}"),
                state = if (on) Ui.chip(act, "${picked.indexOf(b) + 1}", Pal.GOLD, fill = true) else null,
                highlighted = on,
            ) { toggle(b) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }

        col.addView(Ui.button(act, tr("Bestätigen (${picked.size}/${VillageWar.PICK})", "Confirm (${picked.size}/${VillageWar.PICK})"), enabled = picked.size == VillageWar.PICK) {
            val error = war.chooseUnits(picked.toList())
            if (error == null) {
                Sfx.play(Sfx.S.BUILT)
                picked.clear()
                lastNote = null
            } else lastNote = error
            rebuild()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })
    }

    // ------------------------------------------------------------------ Spielzug

    private fun play(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, tr("Spieler ${v.player} · ${v.name} (${v.faction.label}) ist am Zug.", "Player ${v.player} · ${v.name} (${v.faction.label}) is up."), 14.5f, Pal.GOLD, bold = true))
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(2f), 0, 0) }) }
        lastRaid?.let { r ->
            val text = buildString {
                appendLine(r.lines.joinToString("\n"))
                append(tr("Verluste: ${r.attackerLosses} eigene, ${r.defenderLosses} fremde · ${r.ticks} Schlagwechsel", "Losses: ${r.attackerLosses} own, ${r.defenderLosses} theirs · ${r.ticks} exchanges"))
                if (r.conquered) append(tr("\nBeute: ${r.loot} Gold.", "\nLoot: ${r.loot} gold."))
            }
            col.addView(Ui.text(act, text, 12.5f, if (r.conquered) Pal.GOOD else Pal.TEXT).apply {
                setPadding(act.dp(8f), act.dp(6f), act.dp(8f), act.dp(6f))
                background = Ui.panelBg(act, 10f)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }

        col.addView(Ui.text(act, tr("Palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} Gold", "Palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} gold"),
            13f, Pal.TEXT, bold = true).apply { setPadding(0, act.dp(8f), 0, act.dp(2f)) })
        for (w in v.warriors) {
            col.addView(Ui.text(act, "· ${w.body.label}: ${w.hp.toInt()} / ${w.maxHp.toInt()}", 12f, if (w.alive) Pal.DIM else Pal.DANGER))
        }

        val acts = Ui.row(act, spacingDp = 8f)
        acts.addView(Ui.button(act, tr("Muster (${VillageWar.MUSTER_COST} Gold)", "Muster (${VillageWar.MUSTER_COST} gold)"), primary = false) {
            val error = war.muster()
            if (error == null) Sfx.play(Sfx.S.BUILT) else Sfx.play(Sfx.S.DENY)
            lastNote = error; lastRaid = null; rebuild()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        acts.addView(Ui.button(act, tr("Krieger zurück (${VillageWar.RECRUIT_COST})", "Revive (${VillageWar.RECRUIT_COST})"), primary = false) {
            val error = war.recruit()
            if (error == null) Sfx.play(Sfx.S.HATCH) else Sfx.play(Sfx.S.DENY)
            lastNote = error; lastRaid = null; rebuild()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(acts, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(8f) })

        col.addView(sectionTitle(tr("Angreifen", "Attack")))
        for (t in war.villages.filter { it !== v && !it.fallen }) {
            col.addView(Ui.card(
                act, null, tr("${t.name} · ${t.faction.label}", "${t.name} · ${t.faction.label}"),
                tr("Palisade ${t.walls.toInt()} · Krieger ${t.aliveWarriors.size} · Macht ${t.might.toInt()} · ${t.gold} Gold",
                    "Palisade ${t.walls.toInt()} · warriors ${t.aliveWarriors.size} · might ${t.might.toInt()} · ${t.gold} gold"),
                state = Ui.chip(act, tr("angreifen", "attack"), Pal.EMBER),
            ) { raid(t) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }

        col.addView(sectionTitle(tr("Chronik", "Chronicle")))
        val lines = war.log.takeLast(6).reversed()
        if (lines.isEmpty()) col.addView(Ui.text(act, tr("Noch nichts geschehen.", "Nothing has happened yet."), 12f, Pal.MUTED))
        for (line in lines) col.addView(Ui.text(act, "· $line", 12f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, 0) })

        col.addView(sectionTitle(tr("Dörfer", "Villages")))
        for (t in war.villages) {
            val mark = when {
                t.fallen -> tr("gefallen", "fallen")
                t === v -> tr("du", "you")
                else -> tr("steht", "standing")
            }
            col.addView(Ui.text(act, "${t.name} · ${t.faction.label} · $mark", 12f,
                when {
                    t.fallen -> Pal.DANGER
                    t === v -> Pal.GOLD
                    else -> Pal.DIM
                }))
        }
    }

    private fun raid(target: VillageWar.Village) {
        val raid = war.attack(target)
        lastNote = null
        lastRaid = raid
        if (raid != null) Sfx.play(if (raid.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.9f)
        rebuild()
    }

    // ------------------------------------------------------------------ Ende

    private fun finish(col: LinearLayout) {
        val w = war.winner
        col.addView(Ui.text(act, if (w != null) tr("${w.name} (${w.faction.label}) steht allein.", "${w.name} (${w.faction.label}) stands alone.") else tr("Niemand steht mehr.", "Nobody is left standing."), 15f, Pal.GOLD, bold = true))
        col.addView(Ui.text(act, tr("Endstand nach Runde ${war.round}:", "Final standings after round ${war.round}:"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(4f), 0, act.dp(6f)) })
        for ((i, v) in war.standings().withIndex()) {
            col.addView(Ui.text(act, "${i + 1}. ${v.name} · ${v.faction.label} · ${v.gold} Gold${if (v.fallen) tr(" · gefallen", " · fallen") else ""}", 13f,
                if (i == 0) Pal.GOLD else Pal.DIM).apply { setPadding(0, act.dp(3f), 0, 0) })
        }
        col.addView(Ui.text(act, tr("Erbeutet: ${war.standings().sumOf { it.plundered.toInt() }} Gold · ${war.log.size} Einträge", "Plundered: ${war.standings().sumOf { it.plundered.toInt() }} gold · ${war.log.size} entries"), 12f, Pal.MUTED).apply { setPadding(0, act.dp(8f), 0, 0) })
        col.addView(Ui.button(act, tr("Neuer Krieg", "New war")) {
            war = VillageWar()
            picked.clear(); lastRaid = null; lastNote = null
            rebuild()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(12f) })
    }

    private fun sectionTitle(text: String) = Ui.text(act, text, 15f, Pal.GOLD, bold = true, serif = true)
        .apply { setPadding(0, act.dp(14f), 0, act.dp(4f)) }

    private fun toggle(b: Body) {
        when {
            b in picked -> picked.remove(b)
            picked.size >= VillageWar.PICK -> {
                lastNote = tr("Höchstens ${VillageWar.PICK} Einheiten.", "At most ${VillageWar.PICK} units.")
                Sfx.play(Sfx.S.DENY)
            }
            else -> picked += b
        }
        rebuild()
    }
}
