package com.taynotfound.abyssal

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.taynotfound.abyssal.core.Aspect
import com.taynotfound.abyssal.core.Body
import com.taynotfound.abyssal.core.BuildingType
import com.taynotfound.abyssal.core.Card
import com.taynotfound.abyssal.core.CardKind
import com.taynotfound.abyssal.core.Commandment
import com.taynotfound.abyssal.core.Creature
import com.taynotfound.abyssal.core.CreatureState
import com.taynotfound.abyssal.core.ExpeditionTarget
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Imp
import com.taynotfound.abyssal.core.MIN_ROOM_TILES
import com.taynotfound.abyssal.core.Ration
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Slot
import com.taynotfound.abyssal.core.Stance
import com.taynotfound.abyssal.core.Tech
import com.taynotfound.abyssal.core.Tithe
import com.taynotfound.abyssal.core.TrapType
import com.taynotfound.abyssal.core.hatchable

/** Alle Menüblätter. Jedes Blatt baut seinen Inhalt neu auf, wenn sich etwas ändert. */
class Screens(private val a: MainActivity) {
    private val g: Game get() = a.game
    private val pr = Renderer()
    private val live = mutableListOf<Pair<TextView, () -> String>>()
    private val liveViews = mutableListOf<View>()
    private var liveTimer = 0f
    private var rebuild: (() -> Unit)? = null

    private fun dp(v: Float) = a.dp(v)

    // =====================================================================
    // Gerüst
    // =====================================================================

    private fun open(dock: Dock?, fill: (Sheet) -> Unit): Sheet {
        a.sheet?.let { old -> a.sheet = null; old.close() }
        lateinit var s: Sheet
        s = Sheet(a, a.root, a.insetBottom) {
            if (a.sheet === s) { a.sheet = null; a.sheetDock = null; rebuild = null; a.refreshPause() }
        }
        a.sheet = s
        a.sheetDock = dock
        a.refreshPause()
        rebuild = {
            musicHint = null
            live.clear(); liveViews.clear()
            s.content.removeAllViews()
            fill(s)
        }
        rebuild!!()
        s.isNew = false
        s.show()
        return s
    }

    private fun refresh() = rebuild?.invoke()

    /** Musik des gerade offenen Blatts (Kult-Tempel, Expeditionsziele), sonst null. */
    var musicHint: Music.Track? = null
        private set

    fun tick(dt: Float) {
        liveTimer += dt
        if (liveTimer < 0.25f) return
        liveTimer = 0f
        live.forEach { (t, f) -> t.text = f() }
        liveViews.forEach { it.invalidate() }
    }

    private fun act(result: String?, ok: String? = null, close: Boolean = false) {
        if (result != null) a.toast(result) else {
            ok?.let { a.toast(it) }
            if (close) a.sheet?.close() else refresh()
        }
    }

    private fun Sheet.add(v: View, topDp: Float = 0f) {
        content.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(topDp) })
    }

    private fun Sheet.section(t: String) = add(Ui.section(a, t))
    private fun Sheet.para(t: CharSequence, color: Int = Pal.DIM, sp: Float = 13.5f) = add(Ui.text(a, t, sp, color).apply { setPadding(dp(4f), dp(2f), dp(4f), dp(6f)) })

    private fun liveText(f: () -> String, sp: Float = 13f, color: Int = Pal.DIM, bold: Boolean = false) =
        Ui.text(a, f(), sp, color, bold).also { live += it to f }

    private fun liveBar(frac: () -> Float, color: Int, h: Float = 8f, marker: (() -> Float)? = null) =
        Ui.bar(a, frac, color, h, marker).also { liveViews += it }

    private fun buttons(vararg b: View): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        b.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = dp(8f) })
        }
    }

    private fun stateChip(label: String, color: Int, fill: Boolean = false) = Ui.chip(a, label, color, fill)

    private fun costs(basalt: Int = 0, gold: Int = 0, essence: Int = 0, research: Int = 0, food: Int = 0): List<View> = buildList {
        if (basalt > 0) add(Ui.cost(a, Icon.BASALT, basalt, g.basalt >= basalt))
        if (gold > 0) add(Ui.cost(a, Icon.GOLD, gold, g.gold >= gold))
        if (essence > 0) add(Ui.cost(a, Icon.ESSENCE, essence, g.essence >= essence))
        if (research > 0) add(Ui.cost(a, Icon.RESEARCH, research, g.research >= research))
        if (food > 0) add(Ui.cost(a, Icon.FOOD, food, g.food >= food))
    }

    // ---------- Vorschaubilder ----------

    private fun iconPreview(icon: Icon, tint: Int? = null, glow: Int = Icons.color(icon)) = PreviewView(a) { c, w, h, _ ->
        Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(glow, 60))
        Icons.draw(c, icon, w / 2, h / 2, w * 0.66f, tint ?: Icons.color(icon))
    }

    private fun roomPreview(t: RoomType?) = PreviewView(a) { c, w, h, _ ->
        val col = t?.color ?: Pal.DANGER
        val u = Px.u
        val r = RectF(kotlin.math.floor(w * 0.1f / u) * u, kotlin.math.floor(h * 0.1f / u) * u, kotlin.math.floor(w * 0.9f / u) * u, kotlin.math.floor(h * 0.9f / u) * u)
        Px.frame(c, r, Px.darken(col, 0.62f), Px.darken(col, 0.2f))
        // Fliesenfugen als Pixelreihen
        val p = Paint(0).apply { color = Px.darken(col, 0.78f) }
        for (i in 1..2) {
            val x = kotlin.math.floor((r.left + r.width() * i / 3) / u) * u; val y = kotlin.math.floor((r.top + r.height() * i / 3) / u) * u
            c.drawRect(x, r.top + 2 * u, x + u, r.bottom - 2 * u, p); c.drawRect(r.left + 2 * u, y, r.right - 2 * u, y + u, p)
        }
        Icons.draw(c, if (t == null) Icon.TRASH else a.overlay.roomIcon(t), w / 2, h / 2, w * 0.5f)
    }

    /**
     * Spielwelt-Vorschau: wird in Kunstpixeln (16 je Feld) in ein kleines Bild gezeichnet
     * und dann ganzzahlig vergrößert – genau so scharf wie auf dem Spielfeld.
     */
    private fun worldPreview(across: Float = 18f, draw: (Canvas, Float) -> Unit): PreviewView {
        var buf: android.graphics.Bitmap? = null
        val blit = Paint(0).apply { isFilterBitmap = false }
        val dst = RectF()
        return PreviewView(a, animate = true) { c, w, h, t ->
            val k = kotlin.math.max(1, kotlin.math.round(w / across).toInt())
            val aw = kotlin.math.ceil(w / k).toInt(); val ah = kotlin.math.ceil(h / k).toInt()
            if (aw <= 0 || ah <= 0) return@PreviewView
            val b = buf?.takeIf { it.width == aw && it.height == ah } ?: android.graphics.Bitmap.createBitmap(aw, ah, android.graphics.Bitmap.Config.ARGB_8888).also { buf = it }
            b.eraseColor(Color.TRANSPARENT)
            val bc = Canvas(b)
            // Ein Feld = 16 Kunstpixel, Feldmitte in die Bildmitte
            bc.translate(((aw - 16) / 2).toFloat(), ((ah - 16) / 2).toFloat())
            bc.scale(16f, 16f)
            draw(bc, t)
            val l = kotlin.math.floor((w - aw * k) / 2); val tp = kotlin.math.floor((h - ah * k) / 2)
            dst.set(l, tp, l + aw * k, tp + ah * k)
            c.drawBitmap(b, null, dst, blit)
        }
    }

    private fun buildingPreview(b: BuildingType) = worldPreview(19f) { c, t -> pr.drawBuilding(c, 0.5f, 0.5f, b, t) }

    private fun creaturePreview(cr: Creature) = worldPreview(17f) { c, t -> pr.drawCreature(c, cr, 0.5f, 0.5f, 1f, t) }

    private fun bodyPreview(b: Body) = creaturePreview(Creature(0, b))

    private fun impPreview() = worldPreview(12f) { c, t -> val imp = Imp(0.5f, 0.5f); pr.drawImp(c, imp, t, 1f) }

    // =====================================================================
    // Bauen
    // =====================================================================

    private var buildTab = 0

    fun build(tab: Int = -1) {
        if (tab >= 0) buildTab = tab
        open(Dock.BUILD) { s ->
            s.header(Icon.HAMMER, "Bauen", "${g.basalt.toInt()} Basalt · ${g.gold.toInt()} Gold · Stufe ${g.settlementName}")
            s.setTabs(listOf("Graben", "Räume", "Bauten", "Fallen"), buildTab) { buildTab = it; refresh(); s.scrollToTop() }
            when (buildTab) {
                0 -> buildDig(s)
                1 -> buildRooms(s)
                2 -> buildBuildings(s)
                else -> buildTraps(s)
            }
        }
    }

    private fun pick(m: Mode, hint: String) {
        a.setMode(m)
        a.sheet?.close()
        a.toast(hint)
    }

    private fun buildDig(s: Sheet) {
        val hl = g.objective?.hint == com.taynotfound.abyssal.core.Hint.DIG
        s.add(Ui.card(a, iconPreview(Icon.PICK), "Graben", "Wische über Fels, um Felder zu markieren. Wichtel schlagen sie frei: +6 Basalt je Feld, ${String.format("%.1f", g.digSeconds())} s Arbeit.",
            state = stateChip("${g.imps.size} Wichtel", Pal.GOLD), highlighted = hl) { pick(Mode.Dig, "Wische über Fels. Nochmal wischen hebt die Markierung auf.") })
        s.add(Ui.card(a, impPreview(), "Grubenwichtel rufen", "Mehr Wichtel graben, reparieren und forschen schneller.",
            costs(gold = com.taynotfound.abyssal.core.Balance.IMP_COST_GOLD.toInt()), state = stateChip("${g.imps.size}/${com.taynotfound.abyssal.core.Balance.MAX_IMPS}", Pal.DIM)) {
            act(g.summonImp(), "Ein Wichtel kriecht aus dem Herzstein.")
        })
        s.section("Werkzeuge")
        s.add(Ui.card(a, roomPreview(null), "Raum entfernen", "Wische über Raumfelder. Kosten werden nicht erstattet.") { pick(Mode.Room(null), "Wische über Raumfelder.") })
        s.add(Ui.card(a, iconPreview(Icon.TRASH, Pal.DANGER, Pal.DANGER), "Abreißen", "Tippe auf einen Bau oder eine Falle.") { pick(Mode.Demolish, "Tippe auf einen Bau oder eine Falle.") })
    }

    private fun buildRooms(s: Sheet) {
        s.para("Räume malst du auf freien Boden. Sie arbeiten erst ab $MIN_ROOM_TILES Feldern – größer ist besser. Gestrichelte Ränder zeigen: noch zu klein.")
        val objRoom = when (g.objectiveIndex) { 1 -> RoomType.FARM; 5 -> RoomType.BRUT; 9 -> RoomType.ALTAR; else -> null }
        for (t in RoomType.entries) {
            val locked = t.needsHall && g.settlementLevel < 2
            val n = g.roomTiles(t)
            val state = when {
                locked -> stateChip("Halle nötig", Pal.MUTED)
                n >= MIN_ROOM_TILES -> stateChip("$n Felder ✓", Pal.GOOD)
                n > 0 -> stateChip("$n/$MIN_ROOM_TILES", Pal.EMBER)
                else -> null
            }
            val desc = t.info + if (locked) "\nBraucht die Siedlungsstufe Halle (Forschung: Stollenbau)." else ""
            s.add(Ui.card(a, roomPreview(t), t.label, desc, costs(basalt = t.basaltPerTile, gold = t.goldPerTile), state, enabled = !locked, highlighted = t == objRoom) {
                if (locked) a.toast("Erst als Halle möglich – erforsche Stollenbau.") else pick(Mode.Room(t), "Wische über freien Boden: ${t.label}.")
            })
        }
        s.para("Kosten je Feld.", Pal.MUTED, 12f)
    }

    private fun buildBuildings(s: Sheet) {
        s.para("Bauten stehen auf einem freien Gangfeld und wirken sofort: Unterhaltung hebt die Hingabe, Abschreckung die Furcht.")
        for (b in BuildingType.entries) {
            val locked = b.requires?.let { !g.has(it) } ?: false
            val count = g.buildingCount(b)
            val effect = buildList {
                if (b.devotion > 0) add("+Hingabe"); if (b.fear > 0) add("+Furcht")
            }.joinToString(" · ")
            s.add(Ui.card(a, buildingPreview(b), b.label, b.info + (if (locked) "\nBraucht Forschung: ${b.requires!!.label}." else ""),
                costs(basalt = b.basalt, gold = b.gold),
                state = if (locked) IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) } else if (count > 0) stateChip("×$count", Pal.GOLD) else stateChip(effect, Pal.DIM),
                enabled = !locked, highlighted = g.objectiveIndex == 7 && !locked && count == 0) {
                if (locked) a.toast("Erst erforschen: ${b.requires!!.label}.") else pick(Mode.Build(b), "Tippe auf ein freies Gangfeld.")
            })
        }
    }

    private fun buildTraps(s: Sheet) {
        val workshop = g.roomWorks(RoomType.WERKSTATT)
        s.para(if (workshop) "Fallen liegen auf Gangfeldern und lösen bei Helden aus. Wichtel reparieren leere Fallen in der Werkstatt."
        else "Fallen brauchen eine Werkstatt mit mindestens $MIN_ROOM_TILES Feldern.", if (workshop) Pal.DIM else Pal.EMBER)
        for (t in TrapType.entries) {
            val locked = !g.has(t.requires) || !workshop
            s.add(Ui.card(a, iconPreview(Icon.TRAP, null, Pal.EMBER), t.label, "${t.info} · ${t.uses} Ladungen" + if (!g.has(t.requires)) "\nBraucht Forschung: ${t.requires.label}." else "",
                costs(basalt = t.basalt), enabled = !locked, highlighted = g.objectiveIndex == 11 && !locked) {
                if (locked) a.toast(if (!workshop) "Baue zuerst eine Werkstatt ($MIN_ROOM_TILES Felder)." else "Erst erforschen: ${t.requires.label}.")
                else pick(Mode.Trap(t), "Tippe auf ein freies Gangfeld im Weg der Helden.")
            })
        }
    }

    // =====================================================================
    // Kreaturen
    // =====================================================================

    private var creatureTab = 0

    fun creatures() {
        open(Dock.CREATURES) { s ->
            s.header(Icon.CREATURE, "Kreaturen", "${g.creatures.size} Goblins · ${g.food.toInt()} Nahrung")
            s.setTabs(listOf("Schar", "Brut"), creatureTab) { creatureTab = it; refresh(); s.scrollToTop() }
            if (creatureTab == 0) creatureList(s) else brood(s)
        }
    }

    private fun stateLabel(c: Creature): Pair<String, Int> = when (c.state) {
        CreatureState.AKTIV -> (if (c.held) "in der Hand" else "bereit") to Pal.GOOD
        CreatureState.FUSION -> "Fusion ${c.timer.toInt()} s" to Pal.VIOLET
        CreatureState.VERWUNDET -> "verwundet" to Pal.DANGER
        CreatureState.EXPEDITION -> "auf Expedition" to Pal.BLUE
    }

    private fun creatureList(s: Sheet) {
        val altar = g.roomWorks(RoomType.ALTAR)
        if (g.creatures.isEmpty()) {
            s.para("Noch keine Kreaturen. Eine Brutkammer ($MIN_ROOM_TILES Felder) lässt Goblins schlüpfen – je 10 Nahrung.", Pal.EMBER)
            return
        }
        s.para(if (altar) "Tippe eine Kreatur an, um sie am Fusionsaltar zu verbessern." else "Ein Fusionsaltar (braucht die Halle) gibt deinen Goblins Dämonen-Aspekte.")
        for (c in g.creatures) {
            val (st, col) = stateLabel(c)
            val desc = buildString {
                append("${c.body.stats.role.label} · ${c.damageType.label} · Rüstung ${c.armor.label}")
                c.trait?.let { append("\nMerkmal: ${it.label}") }
                append("\nLeben ${c.hp.toInt()}/${c.maxHp.toInt()} · Angriff ${c.attack.toInt()} · Instabilität ${c.instability}/${g.binding}")
            }
            val canFuse = altar && c.available && c.aspects.size < g.maxAspects
            s.add(Ui.card(a, creaturePreview(c), c.name, desc, state = stateChip(st, col), highlighted = canFuse && g.objectiveIndex == 9) {
                if (canFuse) fusion(c)
                else if (c.available) { a.sheet?.close(); a.gameView.focus(c.x, c.y) }
                else a.toast("${c.body.label} ist gerade $st.")
            })
        }
    }

    private fun brood(s: Sheet) {
        val n = g.roomTiles(RoomType.BRUT)
        s.para(if (n >= MIN_ROOM_TILES) "Die Brutkammer ($n Felder) lässt regelmäßig einen Goblin schlüpfen. Jeder kostet 10 Nahrung. Wähle, welcher Körper als Nächstes kommt."
        else "Baue eine Brutkammer mit mindestens $MIN_ROOM_TILES Feldern. Dann schlüpfen hier Goblins.", if (n >= MIN_ROOM_TILES) Pal.DIM else Pal.EMBER)
        for (b in Body.entries.filter { it.hatchable }) {
            val st = b.stats
            s.add(Ui.card(a, bodyPreview(b), b.label, "${b.info}\n${st.role.label} · Leben ${st.hp.toInt()} · Angriff ${st.attack.toInt()} · ${st.damageType.label}",
                state = if (g.broodBody == b) stateChip("gewählt", Pal.GOLD, fill = true) else null, highlighted = g.broodBody == b) {
                g.broodBody = b; refresh()
            })
        }
    }

    private fun fusion(c: Creature) {
        val chosen = mutableListOf<Aspect>()
        open(Dock.CREATURES) { s ->
            s.header(Icon.FUSION, "Fusionsaltar", c.name)
            val top = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val preview = Creature(0, c.body).apply { aspects += c.aspects; aspects += chosen; trait = c.trait }
            top.addView(LinearLayoutFrame(creaturePreview(preview)), LinearLayout.LayoutParams(dp(96f), dp(96f)).apply { rightMargin = dp(12f) })
            val info = Ui.column(a)
            val (inst, chaos) = g.fusionPreview(c, chosen)
            info.addView(Ui.text(a, "Instabilität $inst / Bindung ${g.binding}", 14f, if (inst > g.binding) Pal.DANGER else Pal.TEXT, bold = true))
            info.addView(Ui.bar(a, { inst / (g.binding + 3f) }, if (inst > g.binding) Pal.DANGER else Pal.VIOLET, 10f) { g.binding / (g.binding + 3f) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10f)).apply { topMargin = dp(6f) })
            info.addView(Ui.text(a, if (chaos > 0) "Chaos-Gefahr ${(chaos * 100).toInt()} %: Die Kreatur könnte mutieren." else "Stabil: kein Chaos.", 12.5f, if (chaos > 0) Pal.EMBER else Pal.GOOD).apply { setPadding(0, dp(6f), 0, 0) })
            top.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            s.add(top)
            s.para("Ein Aspekt pro Slot, höchstens ${g.maxAspects}. Die weiße Linie ist die Bindung deines Kults: Darüber droht Chaos.", Pal.MUTED, 12f)
            for (slot in Slot.entries) {
                s.section(slot.label)
                val taken = c.aspects.firstOrNull { it.slot == slot }
                if (taken != null) { s.para("Belegt: ${taken.label} – ${taken.info}", Pal.GOLD); continue }
                for (asp in Aspect.entries.filter { it.slot == slot }) {
                    val locked = !g.has(asp.requires)
                    val on = asp in chosen
                    s.add(Ui.card(a, null, asp.label, "${asp.info} · Instabilität ${asp.instability}" + if (locked) "\nBraucht Forschung: ${asp.requires.label}." else "",
                        state = if (on) stateChip("gewählt", Pal.GOLD, fill = true) else if (locked) IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) } else null,
                        enabled = !locked, highlighted = on) {
                        when {
                            locked -> a.toast("Erst erforschen: ${asp.requires.label}.")
                            on -> { chosen.remove(asp); refresh() }
                            c.aspects.size + chosen.size >= g.maxAspects -> a.toast("Höchstens ${g.maxAspects} Aspekte.")
                            else -> { chosen.removeAll { it.slot == slot }; chosen += asp; refresh() }
                        }
                    })
                }
            }
            val cost = g.fusionEssence(chosen.size).toInt()
            s.add(Ui.row(a, *costs(essence = cost).toTypedArray(), Ui.text(a, "Dauer ${(com.taynotfound.abyssal.core.Balance.FUSION_SECONDS_PER_ASPECT * chosen.size).toInt()} s", 12.5f, Pal.DIM)), 10f)
            s.add(buttons(
                Ui.button(a, "Zurück", primary = false) { creatures() },
                Ui.button(a, "Verschmelzen", enabled = chosen.isNotEmpty()) { act(g.startFusion(c, chosen.toList()), "Die Fusion beginnt.", close = true) },
            ), 10f)
        }
    }

    /** Rahmen für ein Vorschaubild. */
    @Suppress("FunctionName")
    private fun LinearLayoutFrame(v: View) = android.widget.FrameLayout(a).apply {
        background = Ui.panelBg(a, 16f, Color.parseColor("#15110E"), Color.parseColor("#0D0B09"), Pal.BORDER_HI, 1.2f)
        addView(v, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    // =====================================================================
    // Forschung
    // =====================================================================

    private var selectedTech: Tech? = null

    fun research() {
        if (selectedTech == null || g.has(selectedTech!!)) selectedTech = Tech.entries.firstOrNull { g.canResearch(it) }
        open(Dock.RESEARCH) { s ->
            s.header(Icon.RESEARCH, "Forschung", null)
            s.add(Ui.row(a,
                IconView(a, Icon.RESEARCH).apply { layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)) },
                liveText({ "${g.research.toInt()} Forschungspunkte · +${String.format("%.1f", g.researchRate() * 60)}/min" }, 13.5f, Pal.TEXT, bold = true),
            ))
            s.add(TechTreeView(a, g, selectedTech) { selectedTech = it; refresh() }, 10f)
            val t = selectedTech ?: run { s.para("Alles erforscht. Der Bund weiß, was er wissen muss.", Pal.GOLD); return@open }
            val panel = Ui.column(a).apply {
                background = Ui.panelBg(a, 14f)
                setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            }
            panel.addView(Ui.text(a, t.label, 18f, Pal.GOLD, serif = true))
            panel.addView(Ui.text(a, "${t.branch} · Ära ${t.era}", 12f, Pal.MUTED))
            panel.addView(Ui.text(a, t.effect, 14f, Pal.TEXT).apply { setPadding(0, dp(6f), 0, dp(8f)) })
            val done = g.has(t)
            val can = g.canResearch(t)
            val cost = g.researchCost(t)
            when {
                done -> panel.addView(stateChip("erforscht", Pal.GOLD))
                !can -> panel.addView(Ui.text(a, "Braucht zuerst: ${t.requires?.label}", 13f, Pal.EMBER))
                else -> {
                    if (cost < t.cost) panel.addView(Ui.text(a, "Halber Preis dank großer Pilzfarm!", 12.5f, Pal.GOOD))
                    panel.addView(Ui.button(a, "Erforschen · $cost FP", enabled = g.research >= cost) { act(g.learn(t), "Erforscht: ${t.label}") },
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4f) })
                }
            }
            s.add(panel, 10f)
            s.para("Forschungspunkte kommen von Wichteln und vom Tempel.", Pal.MUTED, 12f)
        }
    }

    // =====================================================================
    // Kult
    // =====================================================================

    private var cultTab = 0

    fun cult() {
        open(Dock.CULT) { s ->
            musicHint = Music.Track.TEMPLE
            if (s.isNew) Sfx.ui(Sfx.S.PORTAL)
            s.header(Icon.EYE, "Kult", "${g.followers}/${g.followerCap} Anhänger · Rang ${g.rank.label}")
            s.setTabs(listOf("Gebote", "Gemeinde", "Handel"), cultTab) { cultTab = it; refresh(); s.scrollToTop() }
            when (cultTab) {
                0 -> commandments(s)
                1 -> community(s)
                else -> trade(s)
            }
        }
    }

    private fun commandments(s: Sheet) {
        val next = g.nextRank
        val rankBox = Ui.column(a).apply { background = Ui.panelBg(a, 14f); setPadding(dp(14f), dp(12f), dp(14f), dp(12f)) }
        rankBox.addView(Ui.row(a,
            IconView(a, Icon.STAR, Pal.GOLD).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) },
            Ui.text(a, g.rank.label, 18f, Pal.GOLD, serif = true),
            Ui.text(a, "· ${g.commandments.size}/${g.commandmentSlots} Gebote", 13f, Pal.DIM),
        ))
        if (next != null) {
            val prev = g.rank.renown
            rankBox.addView(Ui.bar(a, { (g.renown - prev).toFloat() / (next.renown - prev) }, Pal.GOLD, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(8f) })
            rankBox.addView(Ui.text(a, "Ansehen ${g.renown}/${next.renown} bis ${next.label}. Ansehen gibt es für Ziele, Forschung und abgewehrte Wellen.", 12f, Pal.DIM).apply { setPadding(0, dp(6f), 0, 0) })
        } else rankBox.addView(Ui.text(a, "Höchster Rang erreicht.", 12f, Pal.GOLD))
        s.add(rankBox)
        val todayUsed = g.commandmentDay == g.day && g.commandments.isNotEmpty()
        s.para(
            "Gebote sind Regeln für deine Gemeinde: jedes hat einen Nutzen und einen Preis. Verkünden kostet 10 Essenz, ein neues Gebot pro Tag. Widerrufen kostet 3 Hingabe." +
                if (todayUsed) "\nHeute wurde schon verkündet." else "",
            Pal.DIM, 12.5f,
        )
        if (g.commandments.isNotEmpty()) {
            s.section("Es gilt")
            for (c in g.commandments) s.add(commandmentCard(c, true))
        }
        s.section("Verkünden")
        for (c in Commandment.entries.filter { it !in g.commandments }) s.add(commandmentCard(c, false))
    }

    private fun commandmentCard(c: Commandment, active: Boolean): View {
        val desc = android.text.SpannableStringBuilder().apply {
            append("▲ ${c.pro}", android.text.style.ForegroundColorSpan(Pal.GOOD), 0)
            append("    ")
            append("▼ ${c.con}", android.text.style.ForegroundColorSpan(Color.parseColor("#E08080")), 0)
        }
        val full = g.commandments.size >= g.commandmentSlots
        val state = if (active) Ui.button(a, "Widerrufen", primary = false) {
            a.screens.confirm("Gebot widerrufen?", "„${c.label}“ wird aufgehoben. Das kostet 3 Hingabe.", "Widerrufen") { g.revoke(c); cult() }
        }.apply { setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f); minHeight = dp(36f); setPadding(dp(10f), dp(6f), dp(10f), dp(6f)) }
        else null
        return Ui.card(a, iconPreview(Icon.TABLET, null, if (active) Pal.GOLD else Pal.VIOLET), "„${c.label}“", desc,
            if (active) emptyList() else costs(essence = 10), state, enabled = active || !full, highlighted = active) {
            if (!active) act(g.proclaim(c), "Verkündet: „${c.label}“")
        }
    }

    private fun community(s: Sheet) {
        fun moodRow(label: String, icon: Icon, v: () -> Float, color: Int) {
            val box = Ui.column(a)
            box.addView(Ui.row(a,
                IconView(a, icon).apply { layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)) },
                liveText({ "$label ${v().toInt()}" }, 13.5f, Pal.TEXT, bold = true),
            ))
            box.addView(liveBar({ v() / 100f }, color, 9f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9f)).apply { topMargin = dp(5f) })
            s.add(box, 6f)
        }
        moodRow("Hingabe", Icon.DEVOTION, { g.devotion }, Pal.VIOLET)
        moodRow("Furcht", Icon.FEAR, { g.fear }, Pal.DANGER)
        s.add(liveText({ "Stimmung ${g.mood.toInt()} · ${g.moodLabel} · Arbeit ×${String.format("%.2f", g.workMultiplier)}" }, 13f, Pal.GOLD, bold = true).apply { setPadding(dp(4f), dp(8f), 0, 0) })
        s.para("Unter 30 droht Unruhe, über 70 werden sie fanatisch.", Pal.MUTED, 12f)

        s.section("Ration")
        s.add(Ui.segmented(a, Ration.entries.map { it.label.replaceFirstChar(Char::uppercase) }, g.ration.ordinal) { g.ration = Ration.entries[it]; refresh() })
        s.para("Mehr Essen macht froh, leert aber die Pilzfarm. Verbrauch ${String.format("%.1f", g.foodUse() * 60)}/min, Ertrag ${String.format("%.1f", g.foodRate() * 60)}/min.", Pal.DIM, 12f)
        s.section("Zehnt")
        s.add(Ui.segmented(a, Tithe.entries.map { it.label.replaceFirstChar(Char::uppercase) }, g.tithe.ordinal) { g.tithe = Tithe.entries[it]; refresh() })
        s.para("Ein hoher Zehnt bringt Gold, kostet aber Hingabe. Gerade ${String.format("%.1f", g.goldRate() * 60)} Gold/min.", Pal.DIM, 12f)

        s.section("Aktionen")
        s.add(Ui.card(a, iconPreview(Icon.FIRE), "Wichtel anfeuern", "30 s schneller graben. Kostet 5 Hingabe, dann 90 s Pause.",
            state = if (g.encourageCooldown > 0) stateChip("${g.encourageCooldown.toInt()} s", Pal.MUTED) else null, enabled = g.encourageCooldown <= 0) {
            act(g.encourage(), "„Tiefer!“ – „Und weiter!“")
        })
        s.add(Ui.card(a, iconPreview(Icon.RELIC), "Relikt weihen", "Ein Relikt aus einer Expedition: Bindung +1 (höchstens 3). Jetzt ${g.relics} Relikte, Bindung ${g.binding}.",
            enabled = g.relics > 0 && g.relicBinding < 3) { act(g.consecrateRelic(), "Das Relikt ist geweiht. Bindung +1.") })
        if (!g.waveActive && g.waveIndex < 5 && !g.waveDoneToday) {
            s.add(Ui.card(a, iconPreview(Icon.SWORD, Pal.DANGER, Pal.DANGER), "Die Lichtwacht herausfordern", "Die nächste Welle sofort rufen, statt auf die Dämmerung zu warten.") {
                a.screens.confirm("Welle jetzt rufen?", "Welle ${g.waveIndex + 1} greift sofort an.", "Rufen") { g.startWave() }
            })
        }
    }

    private fun trade(s: Sheet) {
        val open = g.waveIndex >= 3
        s.para(if (open) "Die Zwerge der Eisenzunft handeln mit dir – solange keiner davon erfährt."
        else "Die Eisenzunft handelt erst, wenn du drei Wellen überstanden hast (${g.waveIndex}/3).", if (open) Pal.DIM else Pal.EMBER)
        s.add(Ui.card(a, iconPreview(Icon.BASALT), "Basalt verkaufen", "100 Basalt gegen 60 Gold.", costs(basalt = 100), enabled = open) { act(g.tradeBasalt(), "+60 Gold") })
        s.add(Ui.card(a, iconPreview(Icon.SHIELD), "Lichtwacht aufhalten", "Die Zwerge verzögern die heutige Welle um eine Minute. Einmal pro Tag.",
            costs(gold = 150), enabled = open && !g.tradeUsedToday && !g.waveDoneToday) { act(g.tradeDelay(), "Die Welle kommt eine Minute später.") })
    }

    // =====================================================================
    // Zellen (Expeditionen)
    // =====================================================================

    private var exTarget = ExpeditionTarget.HELLBACH
    private var exStance = Stance.AUSGEWOGEN
    private val exTeam = mutableSetOf<Int>()

    fun cells() {
        exTeam.retainAll(g.creatures.filter { it.available }.map { it.id }.toSet())
        open(Dock.CELLS) { s ->
            s.header(Icon.MAP, "Zellen", "Expeditionen laufen in Echtzeit weiter – auch bei geschlossener App.")
            if (g.expeditions.isNotEmpty()) {
                s.section("Unterwegs")
                for (ex in g.expeditions) {
                    val box = Ui.column(a).apply { background = Ui.panelBg(a, 14f); setPadding(dp(14f), dp(10f), dp(14f), dp(12f)) }
                    box.addView(Ui.text(a, ex.target.label, 15f, Pal.TEXT, bold = true))
                    box.addView(liveText({
                        val left = ((ex.endMs - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                        "${ex.stance.label} · ${ex.creatureIds.size} Kreaturen · noch ${left / 3600}:%02d:%02d".format(left / 60 % 60, left % 60)
                    }, 12.5f))
                    box.addView(liveBar({ ((System.currentTimeMillis() - ex.startMs).toFloat() / ex.durationMs) }, Pal.BLUE, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(8f) })
                    s.add(box, 6f)
                }
            }
            s.section("Ziel")
            if (s.isNew) Sfx.ui(Sfx.S.PORTAL)
            musicHint = when (exTarget) { ExpeditionTarget.HELLBACH -> Music.Track.HELLBACH; ExpeditionTarget.LUCAN -> Music.Track.LUCAN; ExpeditionTarget.EISENMUND -> Music.Track.DWARVES }
            for (t in ExpeditionTarget.entries) {
                val busy = g.expeditions.any { it.target == t }
                val loot = buildList {
                    if (t.gold > 0) add("${t.gold} Gold"); if (t.basalt > 0) add("${t.basalt} Basalt"); if (t.food > 0) add("${t.food} Nahrung")
                    if (t.essence > 0) add("${t.essence} Essenz"); if (t.relics > 0) add("Relikt möglich")
                }.joinToString(", ")
                val hours = if (g.testExpeditions) "${t.hours * 30} s (Test)" else "${t.hours} h"
                s.add(Ui.card(a, iconPreview(Icon.MAP, null, if (t == exTarget) Pal.GOLD else Pal.BLUE), t.label, "$hours · Gefahr ${t.danger}\nBeute: $loot",
                    state = if (busy) stateChip("unterwegs", Pal.BLUE) else if (t == exTarget) stateChip("gewählt", Pal.GOLD, fill = true) else null,
                    enabled = !busy, highlighted = t == exTarget && !busy) { if (!busy) { if (exTarget != t) Sfx.ui(Sfx.S.PORTAL); exTarget = t; refresh() } })
            }
            s.section("Haltung")
            s.add(Ui.segmented(a, Stance.entries.map { it.label }, exStance.ordinal) { exStance = Stance.entries[it]; refresh() })
            s.para(exStance.info, Pal.DIM, 12f)
            s.section("Zelle (1–3 Kreaturen)")
            val avail = g.creatures.filter { it.available }
            if (avail.isEmpty()) s.para("Keine Kreatur ist frei.", Pal.EMBER)
            for (c in avail) {
                val on = c.id in exTeam
                s.add(Ui.card(a, creaturePreview(c), c.name, "Stärke ${c.power} · Leben ${c.hp.toInt()}/${c.maxHp.toInt()}",
                    state = if (on) stateChip("dabei", Pal.GOLD, fill = true) else null, highlighted = on) {
                    if (on) exTeam.remove(c.id) else if (exTeam.size < 3) exTeam += c.id else a.toast("Höchstens drei Kreaturen.")
                    refresh()
                })
            }
            val team = g.creatures.filter { it.id in exTeam }
            val chance = g.expeditionChance(exTarget, exStance, team.sumOf { it.power })
            s.add(Ui.text(a, "Erfolgschance ${(chance * 100).toInt()} %", 15f, if (chance > 0.6f) Pal.GOOD else Pal.EMBER, bold = true).apply { setPadding(dp(4f), dp(10f), 0, dp(4f)) })
            s.para("Die Kreaturen fehlen während der Expedition bei der Verteidigung.", Pal.MUTED, 12f)
            s.add(Ui.button(a, "Aufbrechen", enabled = team.isNotEmpty() && g.expeditions.none { it.target == exTarget }) {
                act(g.startExpedition(exTarget, exStance, team, System.currentTimeMillis()), "Die Zelle bricht auf.", close = true)
                exTeam.clear()
            }, 4f)
        }
    }

    // =====================================================================
    // Menü, Handbuch, Karten, Bestätigung
    // =====================================================================

    fun menu() {
        open(null) { s ->
            s.header(Icon.MENU, "Abyssal Covenant", "Alpha ${a.packageManager.getPackageInfo(a.packageName, 0).versionName} · Tag ${g.day}")
            fun item(icon: Icon, title: String, desc: String, state: View? = null, onClick: () -> Unit) =
                s.add(Ui.card(a, iconPreview(icon), title, desc, state = state, onClick = onClick))
            item(Icon.PLAY, "Fortsetzen", "Zurück in den Berg.") { a.sheet?.close() }
            item(Icon.BOOK, "Handbuch", "Alle Regeln zum Nachlesen.") { handbook() }
            item(Icon.GEAR, "Einstellungen", "Musik, Geräusche, Vibration, Effekte, Grubba.") { settings() }
            item(Icon.CANDLE, "Tipps wiederholen", "Grubba erklärt alles noch einmal.") { a.resetTips(); a.sheet?.close(); a.toast("Grubba erzählt wieder.") }
            item(Icon.MOON, "Titelbildschirm", "Das Spiel wird gespeichert.") { a.sheet?.close(); a.showTitle() }
            item(Icon.SKULL, "Neues Spiel", "Beginnt einen neuen Bund. Der jetzige geht verloren.") {
                confirm("Neues Spiel beginnen?", "Dein bisheriger Bund geht dabei verloren.", "Neu beginnen") { a.startNewGame() }
            }
        }
    }

    /** Alles, was sich einstellen lässt. Erreichbar aus dem Menü und vom Titelbild. */
    fun settings() {
        open(null) { s ->
            s.header(Icon.GEAR, "Einstellungen", "Ton, Gefühl und Grubba")
            val levels = listOf("Aus", "25", "50", "75", "100")
            fun label(t: String, d: String) {
                s.add(Ui.text(a, t, 15f, Pal.TEXT, bold = true).apply { setPadding(dp(4f), dp(6f), 0, 0) })
                s.add(Ui.text(a, d, 12f, Pal.DIM).apply { setPadding(dp(4f), 0, 0, dp(6f)) })
            }
            fun toggle(icon: Icon, title: String, desc: String, on: Boolean, set: (Boolean) -> Unit) =
                s.add(Ui.card(a, iconPreview(icon), title, desc, state = stateChip(if (on) "an" else "aus", if (on) Pal.GOOD else Pal.MUTED), sound = false) {
                    set(!on)
                    Sfx.ui(if (!on) Sfx.S.TOGGLE_ON else Sfx.S.TOGGLE_OFF)
                    refresh()
                })

            s.section("Ton")
            label("Musik", "8-Bit-Soundtrack: Titel, Tag, Nacht, Wellen, Belagerung.")
            s.add(Ui.segmented(a, levels, Settings.musicLevel) { Settings.setMusic(it); refresh() }, 0f)
            label("Effekte", "Graben, Treffer, Zauber, Fanfaren.")
            s.add(Ui.segmented(a, levels, Settings.sfxLevel) { Settings.setSfx(it); Sfx.play(Sfx.S.COIN); refresh() }, 0f)
            s.add(View(a), 8f)
            toggle(Icon.HAND, "Knopfgeräusche", "Klicks, Reiter und Blätter.", Settings.uiSounds) { Settings.setUiSounds(it) }

            s.section("Gefühl")
            toggle(Icon.HAMMER, "Vibration", "Kurzes Rütteln bei Tippen, Graben und Greifen.", Settings.haptics) { Settings.setHaptics(it) }
            toggle(Icon.FIRE, "Bildschirmwackeln", "Einschläge und Herztreffer lassen die Höhle beben.", Settings.shake) { Settings.setShake(it) }
            toggle(Icon.MUSHROOM, "Höhlenpartikel", "Staub, Sporen, Funken und Nebel.", Settings.particles) { Settings.setParticles(it) }

            s.section("Grubba")
            toggle(Icon.CANDLE, "Tipps", "Grubba meldet sich mit Ratschlägen. Ziele erklärt er immer.", Settings.tips) { Settings.setTips(it) }
            toggle(Icon.SKULL, "Stimmen", "Grubba brabbelt, der Erzähler raunt beim Schreiben.", Settings.voices) { Settings.setVoices(it) }
            label("Textgeschwindigkeit", "Wie schnell Grubba und die Geschichte schreiben.")
            s.add(Ui.segmented(a, listOf("Langsam", "Normal", "Schnell", "Sofort"), Settings.textSpeed) { Settings.setTextSpeed(it); refresh() }, 0f)
            s.add(View(a), 8f)
            s.add(Ui.card(a, iconPreview(Icon.BOOK), "Tipps wiederholen", "Grubba erklärt alles noch einmal.") { a.resetTips(); a.toast("Grubba erzählt wieder.") })

            s.section("Spiel")
            toggle(Icon.BRAIN, "Späherbericht", "Zeigt, welche Felder die Lichtwacht als gefährlich gelernt hat.", a.gameView.showDanger) { a.gameView.showDanger = it }
            toggle(Icon.MAP, "Schnelle Expeditionen", "Zum Ausprobieren: Expeditionen dauern Sekunden statt Stunden.", g.testExpeditions) { g.testExpeditions = it }
            s.add(Ui.text(a, "Version ${a.packageManager.getPackageInfo(a.packageName, 0).versionName}", 11f, Pal.MUTED).apply { setPadding(dp(4f), dp(12f), 0, 0) })
        }
    }

    fun handbook() {
        open(null) { s ->
            s.header(Icon.BOOK, "Handbuch", "Was Grubba weiß")
            for ((title, text) in Tutorial.handbook) {
                s.add(Ui.text(a, title, 17f, Pal.GOLD, serif = true).apply { setPadding(dp(4f), dp(14f), 0, dp(4f)) })
                s.para(text, Pal.TEXT, 14f)
            }
        }
    }

    fun cardDetail(card: Card) {
        open(null) { s ->
            s.header(a.overlay.iconFor(card), card.title, when (card.kind) { CardKind.GOOD -> "Gute Nachricht"; CardKind.BAD -> "Gefahr"; else -> "Bericht" })
            s.para(card.text, Pal.TEXT, 15f)
            s.add(Ui.button(a, "Verstanden") { a.sheet?.close() }, 10f)
        }
    }

    /** Porträt einer Figur, groß und pixelgenau. */
    private fun portrait(name: String) = PreviewView(a) { c, w, h, t ->
        Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(Pal.VIOLET, 50))
        val sprite = when (name) {
            "dream" -> if (kotlin.math.sin(t * 3f) > 0f) "sigil#hot" else "sigil"
            "beben" -> if (kotlin.math.sin(t * 20f) > 0f) "mahnmal" else "mahnmal#cool"
            "grubba" -> if (kotlin.math.sin(t * 7f) > 0f) "grubba_talk" else "grubba"
            else -> name
        }
        val shake = if (name == "beben" && kotlin.math.sin(t * 31f) > 0f) Px.u else 0f
        Px.sprite(c, Sprites.get(sprite), w / 2 + shake, h / 2, w * 0.9f)
    }.also { liveViews += it }

    /** Ein Ereignis oder Traum: Figur, Text und die Wahlmöglichkeiten. */
    fun choice(ch: com.taynotfound.abyssal.core.Choice) {
        open(null) { s ->
            s.header(if (ch.key == "traum") Icon.EYE else Icon.BOOK, ch.title, ch.speaker)
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(portrait(ch.portrait), LinearLayout.LayoutParams(dp(84f), dp(84f)).apply { rightMargin = dp(12f) })
            row.addView(Ui.text(a, ch.text, 14.5f, Pal.TEXT), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            s.add(row, 4f)
            s.section(if (ch.key == "traum") "Welcher Traum wird wahr?" else "Deine Entscheidung")
            ch.options.forEachIndexed { i, o ->
                s.add(Ui.card(a, null, o.label, o.detail, sound = false) {
                    val err = g.choose(i)
                    if (err != null) { a.toast(err); Sfx.play(Sfx.S.DENY) }
                    else {
                        Sfx.play(if (ch.key == "traum") Sfx.S.DREAM else Sfx.S.SELECT)
                        a.choiceSnoozeUntil = 0L
                        a.sheet?.close()
                    }
                }, 6f)
            }
            if (g.boons.isNotEmpty()) {
                s.section("Erfüllte Träume")
                s.para(g.boons.joinToString("\n") { "• ${it.label}: ${it.text}" })
            }
            s.para("Schließen geht – die Wahl wartet dann ein wenig.", Pal.MUTED, 12f)
        }
    }

    fun confirm(title: String, text: String, okLabel: String, onOk: () -> Unit) {
        open(null) { s ->
            s.header(Icon.SKULL, title, null)
            s.para(text, Pal.TEXT, 15f)
            s.add(buttons(
                Ui.button(a, "Abbrechen", primary = false) { a.sheet?.close() },
                Ui.button(a, okLabel) { a.sheet?.close(); onOk() },
            ), 12f)
        }
    }
}
