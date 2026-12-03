package com.taynotfound.abyssal

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.taynotfound.abyssal.core.Aspect
import com.taynotfound.abyssal.core.Balance
import com.taynotfound.abyssal.core.Body
import com.taynotfound.abyssal.core.BuildingType
import com.taynotfound.abyssal.core.Creature
import com.taynotfound.abyssal.core.CreatureState
import com.taynotfound.abyssal.core.ExpeditionTarget
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Lore
import com.taynotfound.abyssal.core.MIN_ROOM_TILES
import com.taynotfound.abyssal.core.Ration
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.SaveGame
import com.taynotfound.abyssal.core.Spell
import com.taynotfound.abyssal.core.Stance
import com.taynotfound.abyssal.core.Tech
import com.taynotfound.abyssal.core.Tithe
import com.taynotfound.abyssal.core.TrapType
import com.taynotfound.abyssal.core.Waves

class MainActivity : Activity(), GameView.Host {

    override lateinit var game: Game
    private lateinit var view: GameView
    private lateinit var hudTop: TextView
    private lateinit var hudCult: TextView
    private lateinit var hudLog: TextView
    private lateinit var modeButtons: LinearLayout
    private lateinit var speedButton: Button
    private var openDialogs = 0
    private var userPaused = false
    private var appPaused = false
    private var firstResume = true
    private val dialogOpen get() = openDialogs > 0

    private fun refreshPause() { view.paused = userPaused || appPaused || openDialogs > 0 }
    private fun dialogShown() { openDialogs++; refreshPause() }
    private fun dialogClosed() { openDialogs = (openDialogs - 1).coerceAtLeast(0); refreshPause() }
    private var lastHud = 0L
    private var speedIndex = 0
    private val speeds = floatArrayOf(1f, 2f, 3f)

    private val prefs by lazy { getSharedPreferences("abyssal", MODE_PRIVATE) }

    // ================================================================ Lebenszyklus

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        loadOrNew()
        buildUi()
    }

    override fun onPause() {
        super.onPause()
        save()
        appPaused = true
        refreshPause()
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) { firstResume = false; return }
        if (::view.isInitialized) {
            // Zeit seit dem Pausieren wie offline anrechnen
            val last = prefs.getLong("savedAt", 0L)
            if (last > 0) game.applyOffline(last, System.currentTimeMillis())?.let { game.cards.addLast(it) }
            appPaused = false
            refreshPause()
        }
    }

    private fun loadOrNew() {
        val json = prefs.getString("save", null)
        val now = System.currentTimeMillis()
        if (json != null) {
            try {
                val (g, savedAt) = SaveGame.load(json)
                game = g
                game.applyOffline(savedAt, now)?.let { game.cards.addLast(it) }
                return
            } catch (e: Exception) {
                toast("Spielstand defekt, neues Spiel.")
            }
        }
        newGame()
    }

    private fun newGame() {
        game = Game()
        Lore.intro.forEach { (t, s) -> game.cards.addLast(com.taynotfound.abyssal.core.Card(t, s)) }
        game.cards.addLast(com.taynotfound.abyssal.core.Card("So spielst du", HELP))
    }

    private fun save() {
        val now = System.currentTimeMillis()
        prefs.edit().putString("save", SaveGame.save(game, now)).putLong("savedAt", now).apply()
    }

    // ================================================================ Oberfläche

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0612"))
        }
        val hud = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1A0F22"))
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
        }
        hudTop = hudText(14f, "#FFE8B0").also { it.typeface = Typeface.DEFAULT_BOLD }
        hudCult = hudText(12f, "#D8C8F0")
        hudLog = hudText(11f, "#A090C0").also { it.maxLines = 2 }
        hud.addView(hudTop); hud.addView(hudCult); hud.addView(hudLog)
        root.addView(hud)

        view = GameView(this, this)
        root.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        modeButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        modeButtons.addView(button("✋ Ansicht") { setMode(Mode.Look) })
        modeButtons.addView(button("⛏ Graben") { setMode(Mode.Dig) })
        modeButtons.addView(button("🏠 Räume") { roomMenu() })
        modeButtons.addView(button("🕯 Bauten") { buildingMenu() })
        modeButtons.addView(button("⚙ Fallen") { trapMenu() })
        modeButtons.addView(button("✨ Zauber") { spellMenu() })
        modeButtons.addView(button("🧹 Abriss") { setMode(Mode.Demolish) })
        root.addView(HorizontalScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#1A0F22")); addView(modeButtons)
        })

        val menu = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        menu.addView(button("🧬 Fusion") { fusionMenu() })
        menu.addView(button("📜 Forschung") { researchMenu() })
        menu.addView(button("👥 Kult") { cultMenu() })
        menu.addView(button("🗺 Zellen") { expeditionMenu() })
        speedButton = button("▶ 1×") { cycleSpeed() }
        menu.addView(speedButton)
        menu.addView(button("☰") { mainMenu() })
        root.addView(HorizontalScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#120818")); addView(menu)
        })
        setContentView(root)
        highlightMode()
    }

    private fun hudText(size: Float, color: String) = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(Color.parseColor(color))
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(Color.parseColor("#F0E0FF"))
        setBackgroundColor(Color.parseColor("#2E1B40"))
        minWidth = 0; minimumWidth = 0
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48f)).apply { setMargins(dp(2f), dp(3f), dp(2f), dp(3f)) }
        setOnClickListener { action() }
    }

    private fun setMode(m: Mode) {
        view.mode = m
        highlightMode()
    }

    private fun highlightMode() {
        val idx = when (view.mode) {
            Mode.Look -> 0; Mode.Dig -> 1; is Mode.Room -> 2; is Mode.Build -> 3; is Mode.Trap -> 4; is Mode.Cast -> 5; Mode.Demolish -> 6
        }
        for (i in 0 until modeButtons.childCount) {
            modeButtons.getChildAt(i).setBackgroundColor(Color.parseColor(if (i == idx) "#6A3F90" else "#2E1B40"))
        }
    }

    private fun cycleSpeed() {
        speedIndex = (speedIndex + 1) % (speeds.size + 1)
        userPaused = speedIndex == speeds.size
        refreshPause()
        if (userPaused) {
            speedButton.text = "⏸ Pause"
        } else {
            view.speed = speeds[speedIndex]; speedButton.text = "▶ ${speeds[speedIndex].toInt()}×"
        }
    }

    override fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ================================================================ Pro Bild

    override fun onFrame() {
        if (!dialogOpen && game.cards.isNotEmpty()) showCard()
        val now = System.currentTimeMillis()
        if (now - lastHud < 200) return
        lastHud = now
        val g = game
        val cap = g.storage.toInt()
        val net = g.foodRate() - g.foodUse()
        hudTop.text = "💰 ${g.gold.toInt()}/$cap   🪨 ${g.basalt.toInt()}   🍄 ${g.food.toInt()} (${sign(net)})   ✨ ${g.essence.toInt()}   🏺 ${g.relics}   📜 ${g.research.toInt()}"
        val wave = when {
            g.victory -> "Sieg!"
            g.gameOver -> "Verloren"
            g.waveActive -> "⚔ Welle ${g.waveIndex + 1} läuft · ${g.heroes.size + g.waveQueue.size} Helden"
            g.secondsToWave >= 0 -> "Welle ${g.waveIndex + 1} in ${fmt(g.secondsToWave)}"
            else -> "Welle heute abgewehrt"
        }
        hudCult.text = "Tag ${g.day} · ${g.phaseName} · $wave · ❤ ${g.heartHp.toInt()}\n" +
            "🙏 Hingabe ${g.devotion.toInt()}  😨 Furcht ${g.fear.toInt()}  Stimmung ${g.mood.toInt()} (${g.moodLabel})  👥 ${g.followers}  👺 ${g.imps.size}  🐲 ${g.creatures.count { it.state == CreatureState.AKTIV }}/${g.creatures.size}"
        hudLog.text = g.log.take(2).joinToString("\n")
    }

    private fun sign(v: Float) = (if (v >= 0) "+" else "") + String.format("%.1f", v) + "/s"
    private fun fmt(s: Float): String { val t = s.toInt(); return "%d:%02d".format(t / 60, t % 60) }

    private fun showCard() {
        val card = game.cards.removeFirst()
        dialogShown()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(card.title)
            .setMessage(card.text)
            .setCancelable(false)
            .setPositiveButton(if (game.cards.isEmpty()) "Tiefer!" else "Weiter", null)
            .setOnDismissListener { dialogClosed() }
            .show()
    }

    /** Öffnet einen Auswahldialog; das Spiel pausiert, solange er offen ist. */
    private fun choose(title: String, items: List<String>, onPick: (Int) -> Unit) {
        dialogShown()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setItems(items.toTypedArray()) { _, which -> onPick(which) }
            .setOnDismissListener { dialogClosed() }
            .setNegativeButton("Zurück", null)
            .show()
    }

    private fun result(err: String?, ok: String? = null) {
        if (err != null) toast(err) else if (ok != null) toast(ok)
    }

    // ================================================================ Menüs

    private fun roomMenu() {
        val types = RoomType.entries
        val items = types.map { t ->
            val lock = if (t.needsHall && game.settlementLevel < 2) " 🔒 Halle" else ""
            "${t.icon} ${t.label} – ${t.basaltPerTile} Basalt" + (if (t.goldPerTile > 0) ", ${t.goldPerTile} Gold" else "") + " je Feld$lock\n    ${t.info}"
        } + "✖ Raum entfernen"
        choose("Räume (wirken ab $MIN_ROOM_TILES Feldern)", items) { i ->
            setMode(Mode.Room(types.getOrNull(i)))
        }
    }

    private fun buildingMenu() {
        val types = BuildingType.entries
        val items = types.map { b ->
            val lock = b.requires?.takeIf { !game.has(it) }?.let { " 🔒 ${it.label}" } ?: ""
            "${b.icon} ${b.label} – ${b.basalt} Basalt" + (if (b.gold > 0) ", ${b.gold} Gold" else "") + "$lock\n    ${b.info}"
        }
        choose("Unterhaltung & Abschreckung", items) { i -> setMode(Mode.Build(types[i])) }
    }

    private fun trapMenu() {
        val types = TrapType.entries
        val items = types.map { t ->
            val lock = if (!game.has(t.requires)) " 🔒 ${t.requires.label}" else ""
            "${t.icon} ${t.label} – ${t.basalt} Basalt, ${t.uses} Ladungen$lock\n    ${t.info}"
        }
        choose("Fallen (brauchen eine Werkstatt)", items) { i -> setMode(Mode.Trap(types[i])) }
    }

    private fun spellMenu() {
        val spells = Spell.entries
        val items = spells.map { s ->
            val lock = s.requires?.takeIf { !game.has(it) }?.let { " 🔒 ${it.label}" } ?: ""
            "${s.label} (${s.school}) – ${s.essence} Essenz$lock\n    ${s.info}"
        }
        choose("Zauber", items) { i -> setMode(Mode.Cast(spells[i])) }
    }

    private fun researchMenu() {
        val techs = Tech.entries
        val items = techs.map { t ->
            val status = when {
                game.has(t) -> "✓"
                game.canResearch(t) -> "${game.researchCost(t)} FP"
                else -> "🔒 ${t.requires?.label}"
            }
            "${t.label} [$status]\n    ${t.era} · ${t.branch}: ${t.effect}"
        }
        choose("Forschung – ${game.research.toInt()} FP (+${String.format("%.2f", game.researchRate())}/s)", items) { i ->
            result(game.learn(techs[i]), "${techs[i].label} erforscht!")
        }
    }

    private fun cultMenu() {
        val g = game
        val items = mutableListOf(
            "🍄 Ration: ${g.ration.label} (antippen zum Wechseln)",
            "💰 Zehnt: ${g.tithe.label} (antippen zum Wechseln)",
            "👺 Wichtel beschwören (${Balance.IMP_COST_GOLD.toInt()} Gold) – ${g.imps.size}/${Balance.MAX_IMPS}",
            "📣 Anfeuern: Wichtel 30 s schneller (−5 Hingabe)",
            "🏺 Relikt weihen: Bindung +1 (${g.relics} Relikte)",
            "⚔ Welle jetzt rufen",
        )
        if (g.waveIndex >= 3) {
            items += "⚒ Eisenzunft: 100 Basalt → 60 Gold"
            items += "⚒ Eisenzunft: 150 Gold → Welle 1 min später"
        }
        val title = "Der Bund · Stimmung ${g.mood.toInt()} (${g.moodLabel})\n" +
            "Siedlung: ${g.settlementName} · Bindung ${g.binding}\n" +
            "Gold +${String.format("%.2f", g.goldRate())}/s · Nahrung ${sign(g.foodRate() - g.foodUse())}"
        choose(title, items) { i ->
            when (i) {
                0 -> { g.ration = Ration.entries[(g.ration.ordinal + 1) % Ration.entries.size]; cultMenu() }
                1 -> { g.tithe = Tithe.entries[(g.tithe.ordinal + 1) % Tithe.entries.size]; cultMenu() }
                2 -> result(g.summonImp())
                3 -> result(g.encourage())
                4 -> result(g.consecrateRelic())
                5 -> when {
                    g.waveActive -> toast("Die Welle läuft bereits.")
                    g.waveDoneToday || g.waveIndex >= Waves.list.size -> toast("Heute kommt keine Welle mehr.")
                    else -> g.startWave()
                }
                6 -> result(g.tradeBasalt())
                7 -> result(g.tradeDelay())
            }
        }
    }

    private fun creatureLine(c: Creature): String {
        val state = when (c.state) {
            CreatureState.AKTIV -> "bereit"
            CreatureState.FUSION -> "Fusion ${c.timer.toInt()} s"
            CreatureState.VERWUNDET -> if (c.injuredUntilMs > 0) "verletzt ${((c.injuredUntilMs - System.currentTimeMillis()) / 60000).coerceAtLeast(0)} min" else "verwundet ${c.timer.toInt()} s"
            CreatureState.EXPEDITION -> "auf Expedition"
        }
        return "${c.name}" + (c.trait?.let { " · ${it.label}" } ?: "") + "\n    ${c.damageType.label}, ${c.armor.label}, Angriff ${c.attack.toInt()} · $state"
    }

    private fun fusionMenu() {
        val g = game
        val list = g.creatures.toList()
        val items = listOf("🥚 Brut-Körper: ${g.broodBody.label} (${g.broodBody.info})") + list.map { creatureLine(it) }
        val altar = if (g.roomWorks(RoomType.ALTAR)) "Altar bereit" else "Kein Fusionsaltar (≥ $MIN_ROOM_TILES Felder, Stufe Halle)"
        choose("Fusion · $altar · Bindung ${g.binding} · ✨ ${g.essence.toInt()}", items) { i ->
            if (i == 0) {
                choose("Welche Goblins sollen schlüpfen?", Body.entries.map { b ->
                    "${b.label} – ${b.stats.role.label}\n    Leben ${b.stats.hp.toInt()}, Tempo ${b.stats.speed}, Reichweite ${b.stats.range} · ${b.info}"
                }) { b -> g.broodBody = Body.entries[b] }
            } else fuse(list[i - 1])
        }
    }

    private fun fuse(c: Creature) {
        val g = game
        if (!c.available) { toast("Die Kreatur ist gerade nicht verfügbar."); return }
        val options = Aspect.entries.filter { a -> g.has(a.requires) && c.aspects.none { it.slot == a.slot } }
        if (options.isEmpty()) { toast("Keine freien Slots oder keine erforschten Aspekte."); return }
        val checked = BooleanArray(options.size)
        val labels = options.map { "${it.slot.label}: ${it.label} (Instabilität ${it.instability})\n    ${it.info}" }.toTypedArray()
        dialogShown()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("${c.body.label}: Aspekte wählen (max. ${g.maxAspects - c.aspects.size}, ${Balance.ESSENCE_PER_ASPECT.toInt()} Essenz je Aspekt)")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton("Weiter") { _, _ ->
                val add = options.filterIndexed { i, _ -> checked[i] }
                if (add.isEmpty()) return@setPositiveButton
                val (inst, chaos) = g.fusionPreview(c, add)
                AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Fusion bestätigen")
                    .setMessage(
                        "${c.body.label} + ${add.joinToString(" + ") { it.label }}\n\n" +
                            "Instabilität $inst gegen Bindung ${g.binding}\n" +
                            (if (chaos > 0f) "⚠ Chaos-Risiko: ${(chaos * 100).toInt()} %. Was dann passiert, weiß niemand." else "Die Bindung hält.") +
                            "\n\nKosten: ${(Balance.ESSENCE_PER_ASPECT * add.size).toInt()} Essenz",
                    )
                    .setPositiveButton("Verschmelzen") { _, _ -> result(g.startFusion(c, add), "Die Fusion beginnt …") }
                    .setNegativeButton("Abbrechen", null)
                    .show()
            }
            .setNegativeButton("Abbrechen", null)
            .setOnDismissListener { dialogClosed() }
            .show()
    }

    private fun expeditionMenu() {
        val g = game
        val now = System.currentTimeMillis()
        val running = g.expeditions.map { e ->
            val left = ((e.endMs - now) / 1000).coerceAtLeast(0)
            "⏳ ${e.target.label} (${e.stance.label}) – noch ${left / 3600} h ${(left % 3600) / 60} min ${left % 60} s"
        }
        choose("Zellen (Offline-Expeditionen)", running + "➕ Neue Zelle aussenden") { i ->
            if (i == running.size) pickTarget()
        }
    }

    private fun pickTarget() {
        val g = game
        val targets = ExpeditionTarget.entries
        choose("Ziel", targets.map { t ->
            val loot = listOf(t.gold to "Gold", t.basalt to "Basalt", t.food to "Nahrung", t.essence to "Essenz", t.relics to "Relikte")
                .filter { it.first > 0 }.joinToString(", ") { it.second }
            val h = if (g.testExpeditions) "${t.hours * 30} s (Test)" else "${t.hours} h"
            "${t.label}\n    $h · Gefahr ${t.danger} · $loot"
        }) { ti ->
            val stances = Stance.entries
            choose("Haltung", stances.map { "${it.label}\n    ${it.info}" }) { si ->
                pickTeam(targets[ti], stances[si])
            }
        }
    }

    private fun pickTeam(target: ExpeditionTarget, stance: Stance) {
        val g = game
        val free = g.creatures.filter { it.available }
        if (free.isEmpty()) { toast("Keine Kreatur ist frei."); return }
        val checked = BooleanArray(free.size)
        dialogShown()
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Zelle wählen (1–3 Kreaturen)")
            .setMultiChoiceItems(free.map { it.name }.toTypedArray(), checked) { _, w, c -> checked[w] = c }
            .setPositiveButton("Aufbrechen") { _, _ ->
                val team = free.filterIndexed { i, _ -> checked[i] }
                result(g.startExpedition(target, stance, team, System.currentTimeMillis()), "Die Zelle bricht auf. Du kannst die App jetzt schließen.")
                save()
            }
            .setNegativeButton("Abbrechen", null)
            .setOnDismissListener { dialogClosed() }
            .show()
    }

    private fun mainMenu() {
        choose("Abyssal Covenant", listOf(
            "❓ Anleitung",
            "📖 Prolog erneut lesen",
            "⏱ Test-Expeditionen: ${if (game.testExpeditions) "an (2 h = 1 min)" else "aus"}",
            "💾 Speichern",
            "🔄 Neues Spiel",
        )) { i ->
            when (i) {
                0 -> game.cards.addLast(com.taynotfound.abyssal.core.Card("So spielst du", HELP))
                1 -> Lore.intro.forEach { (t, s) -> game.cards.addLast(com.taynotfound.abyssal.core.Card(t, s)) }
                2 -> { game.testExpeditions = !game.testExpeditions; toast("Gilt für neue Zellen.") }
                3 -> { save(); toast("Gespeichert.") }
                4 -> AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Neues Spiel?").setMessage("Der aktuelle Spielstand geht verloren.")
                    .setPositiveButton("Ja") { _, _ ->
                        newGame(); setMode(Mode.Look); save()
                    }
                    .setNegativeButton("Nein", null).show()
            }
        }
    }

    companion object {
        val HELP = """
            Ziel: Halte fünf Wellen der Lichtwacht vom Herzstein fern.

            ⛏ Graben: Über Fels wischen markiert Felder. Deine Wichtel schlagen sie frei und bringen Basalt.
            🏠 Räume: Über freien Boden wischen. Ein Raum arbeitet ab 9 Feldern. Pilzfarm → Nahrung, Brutkammer → Goblins, Schatzkammer → Lager, Werkstatt → Fallen. Tempel und Fusionsaltar brauchen Stollenbau.
            🕯 Bauten: Schenke und Gesangshalle heben die Hingabe, Mahnmal und Wachturm die Furcht. Die Stimmung wirkt auf Zehnt und Arbeit.
            🧬 Fusion: Goblin + Dämonen-Aspekte. Zu viel Instabilität für deine Bindung → Chaos.
            ⚔ Kampf läuft automatisch. Du hilfst mit Zaubern und Fallen. Schwere Rüstung? Feuer oder Dunkel!
            🗺 Zellen: Schick bis zu 3 Kreaturen auf Raubzug – sie kommen zurück, auch wenn die App geschlossen ist.

            Zwei Finger: zoomen und verschieben. Im Ansicht-Modus mit einem Finger verschieben und Dinge antippen.
        """.trimIndent()
    }
}
