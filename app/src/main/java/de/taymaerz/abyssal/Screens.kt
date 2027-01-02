package de.taymaerz.abyssal

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import de.taymaerz.abyssal.core.weakTo
import de.taymaerz.abyssal.core.ClutchKind
import de.taymaerz.abyssal.core.Garrison
import de.taymaerz.abyssal.core.entrances
import de.taymaerz.abyssal.core.garrisonNeed
import de.taymaerz.abyssal.core.garrisonProblem
import de.taymaerz.abyssal.core.sentries
import de.taymaerz.abyssal.core.postSentries
import de.taymaerz.abyssal.core.nests
import de.taymaerz.abyssal.core.troopCap
import de.taymaerz.abyssal.core.troopCount
import de.taymaerz.abyssal.core.train
import de.taymaerz.abyssal.core.powers
import de.taymaerz.abyssal.core.tactic
import de.taymaerz.abyssal.core.expected
import de.taymaerz.abyssal.core.answersTo
import de.taymaerz.abyssal.core.wantsHoldAdvice
import de.taymaerz.abyssal.core.Trophy
import de.taymaerz.abyssal.core.flipCard
import de.taymaerz.abyssal.core.canSpin
import de.taymaerz.abyssal.core.claimWonder
import de.taymaerz.abyssal.core.spinWheel
import de.taymaerz.abyssal.core.echoStrength
import de.taymaerz.abyssal.core.inAfterlife
import de.taymaerz.abyssal.core.meetWiderpart
import de.taymaerz.abyssal.core.twistAt
import de.taymaerz.abyssal.core.tone
import de.taymaerz.abyssal.core.Alliance
import de.taymaerz.abyssal.core.Tribute
import de.taymaerz.abyssal.core.WinRule
import de.taymaerz.abyssal.core.allied
import de.taymaerz.abyssal.core.foesLeft
import de.taymaerz.abyssal.core.grudgeOf
import de.taymaerz.abyssal.core.payTribute
import de.taymaerz.abyssal.core.regardOf
import de.taymaerz.abyssal.core.sendTribute
import de.taymaerz.abyssal.core.setAlly
import de.taymaerz.abyssal.core.setStance
import de.taymaerz.abyssal.core.stanceProblem
import de.taymaerz.abyssal.core.standing
import de.taymaerz.abyssal.core.tributeFee
import de.taymaerz.abyssal.core.tributeRegard
import de.taymaerz.abyssal.core.Spell
import de.taymaerz.abyssal.core.pinSpell
import de.taymaerz.abyssal.core.spellBlock
import de.taymaerz.abyssal.core.spellLevel
import de.taymaerz.abyssal.core.spellInfo
import de.taymaerz.abyssal.core.spellSlots
import de.taymaerz.abyssal.core.spellbook
import de.taymaerz.abyssal.core.waveFactor
import de.taymaerz.abyssal.core.Ammo
import de.taymaerz.abyssal.core.Armory
import de.taymaerz.abyssal.core.Gear
import de.taymaerz.abyssal.core.GearSlot
import de.taymaerz.abyssal.core.ammoCap
import de.taymaerz.abyssal.core.canWear
import de.taymaerz.abyssal.core.cancelForge
import de.taymaerz.abyssal.core.dress
import de.taymaerz.abyssal.core.forge
import de.taymaerz.abyssal.core.missingGear
import de.taymaerz.abyssal.core.Artifact
import de.taymaerz.abyssal.core.buyTrinket
import de.taymaerz.abyssal.core.passTrinket
import de.taymaerz.abyssal.core.sellTrinket
import de.taymaerz.abyssal.core.trinketTraderHere
import de.taymaerz.abyssal.core.CreatureDesign
import de.taymaerz.abyssal.core.Crafted
import de.taymaerz.abyssal.core.Species
import de.taymaerz.abyssal.core.PartSlot
import de.taymaerz.abyssal.core.Item
import de.taymaerz.abyssal.core.ItemSlot
import de.taymaerz.abyssal.core.Inventory
import de.taymaerz.abyssal.core.hatchDesign
import de.taymaerz.abyssal.core.equip
import de.taymaerz.abyssal.core.unequip
import de.taymaerz.abyssal.core.buyItem
import de.taymaerz.abyssal.core.sellItem
import de.taymaerz.abyssal.core.dropItem
import de.taymaerz.abyssal.core.itemPrice
import de.taymaerz.abyssal.core.shipCap
import de.taymaerz.abyssal.core.shipCount
import de.taymaerz.abyssal.core.buildShip
import de.taymaerz.abyssal.core.buyPrice
import de.taymaerz.abyssal.core.sellPrice
import de.taymaerz.abyssal.core.trade
import de.taymaerz.abyssal.core.rumourPrice
import de.taymaerz.abyssal.core.buyRumour
import de.taymaerz.abyssal.core.reputation
import de.taymaerz.abyssal.core.guildPriceFactor
import de.taymaerz.abyssal.core.upgradePrice
import de.taymaerz.abyssal.core.guildOffers
import de.taymaerz.abyssal.core.hirePrice
import de.taymaerz.abyssal.core.hireMercenary
import de.taymaerz.abyssal.core.trainElite
import de.taymaerz.abyssal.core.trainPrice
import de.taymaerz.abyssal.core.hireHero
import de.taymaerz.abyssal.core.poachTargets
import de.taymaerz.abyssal.core.poachProblem
import de.taymaerz.abyssal.core.poach
import de.taymaerz.abyssal.core.poachPrice
import de.taymaerz.abyssal.core.upgradeGuild
import de.taymaerz.abyssal.core.Guild
import de.taymaerz.abyssal.core.payRivalTribute
import de.taymaerz.abyssal.core.raidRival
import de.taymaerz.abyssal.core.rivalDefense
import de.taymaerz.abyssal.core.rivalRaidChance
import de.taymaerz.abyssal.core.surfaceMissing
import de.taymaerz.abyssal.core.surfaceWaiting
import de.taymaerz.abyssal.core.surfaceGate
import de.taymaerz.abyssal.core.startSurface
import de.taymaerz.abyssal.core.sendSurfaceWave
import de.taymaerz.abyssal.core.npcAssaultChance
import de.taymaerz.abyssal.core.assaultNpc
import de.taymaerz.abyssal.core.marchOnNpc
import de.taymaerz.abyssal.core.puppetHeroes
import de.taymaerz.abyssal.core.maxPower
import de.taymaerz.abyssal.core.wallStyle
import de.taymaerz.abyssal.core.wallRun
import de.taymaerz.abyssal.core.wallPart
import de.taymaerz.abyssal.core.wallPartCost
import de.taymaerz.abyssal.core.isMoat
import de.taymaerz.abyssal.core.isNiche
import de.taymaerz.abyssal.core.grand
import de.taymaerz.abyssal.core.grandCount
import de.taymaerz.abyssal.core.Puzzle
import de.taymaerz.abyssal.core.PuzzleKind
import de.taymaerz.abyssal.core.PuzzlePrize
import de.taymaerz.abyssal.core.PuzzleStep
import de.taymaerz.abyssal.core.pressPuzzle
import de.taymaerz.abyssal.core.prizeGold
import de.taymaerz.abyssal.core.partFits
import de.taymaerz.abyssal.core.orderFill
import de.taymaerz.abyssal.core.orderFillRun
import de.taymaerz.abyssal.core.herbHealing
import de.taymaerz.abyssal.core.herbRecovery
import de.taymaerz.abyssal.core.ferrySeats
import de.taymaerz.abyssal.core.mountWallPart
import de.taymaerz.abyssal.core.mountWallRun
import de.taymaerz.abyssal.core.siegeTowerName
import de.taymaerz.abyssal.core.siegeTowerProblem
import de.taymaerz.abyssal.core.addSiegeTower
import de.taymaerz.abyssal.core.setSlot
import de.taymaerz.abyssal.core.npcChoice
import de.taymaerz.abyssal.core.Popularity
import de.taymaerz.abyssal.core.popularityFactors
import de.taymaerz.abyssal.core.rationLock
import de.taymaerz.abyssal.core.pourShare
import de.taymaerz.abyssal.core.sendKeg
import de.taymaerz.abyssal.core.titheLock
import de.taymaerz.abyssal.core.structureMax
import de.taymaerz.abyssal.core.engineUpgradeProblem
import de.taymaerz.abyssal.core.upgradeEngine
import de.taymaerz.abyssal.core.marchOnPeer
import de.taymaerz.abyssal.core.recallSortie
import de.taymaerz.abyssal.core.npcLinked
import de.taymaerz.abyssal.core.annexNpc
import de.taymaerz.abyssal.core.puppetNpc
import de.taymaerz.abyssal.core.destroyNpc
import de.taymaerz.abyssal.core.allowNpcHeart
import de.taymaerz.abyssal.core.occupyNpcHeart
import de.taymaerz.abyssal.core.giftNpc
import de.taymaerz.abyssal.core.assaultBeast
import de.taymaerz.abyssal.core.beastChance
import de.taymaerz.abyssal.core.resolveSite
import de.taymaerz.abyssal.core.Aspect
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Market
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Card
import de.taymaerz.abyssal.core.CardKind
import de.taymaerz.abyssal.core.Commandment
import de.taymaerz.abyssal.core.Creature
import de.taymaerz.abyssal.core.CreatureState
import de.taymaerz.abyssal.core.Balance
import de.taymaerz.abyssal.core.ExpeditionTarget
import de.taymaerz.abyssal.core.Legend
import de.taymaerz.abyssal.core.Herald
import de.taymaerz.abyssal.core.HeraldAbility
import de.taymaerz.abyssal.core.Discipline
import de.taymaerz.abyssal.core.HeroTrait
import de.taymaerz.abyssal.core.HeroDesign
import de.taymaerz.abyssal.core.Battalion
import de.taymaerz.abyssal.core.drills
import de.taymaerz.abyssal.core.Duty
import de.taymaerz.abyssal.core.Mounts
import de.taymaerz.abyssal.core.assignMounts
import de.taymaerz.abyssal.core.battalionOf
import de.taymaerz.abyssal.core.mountBroodBlock
import de.taymaerz.abyssal.core.mountCap
import de.taymaerz.abyssal.core.bannerOf
import de.taymaerz.abyssal.core.useBattalionAbility
import de.taymaerz.abyssal.core.tameWild
import de.taymaerz.abyssal.core.studyWild
import de.taymaerz.abyssal.core.Origin
import de.taymaerz.abyssal.core.assignDiscipline
import de.taymaerz.abyssal.core.trainDiscipline
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Imp
import de.taymaerz.abyssal.core.MIN_ROOM_TILES
import de.taymaerz.abyssal.core.Ration
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Slot
import de.taymaerz.abyssal.core.Stance
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tithe
import de.taymaerz.abyssal.core.Diplomacy
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.UnitUpgrades
import de.taymaerz.abyssal.core.factionTrapOf
import de.taymaerz.abyssal.core.chiefAt
import de.taymaerz.abyssal.core.hatchable
import de.taymaerz.abyssal.core.rosterOf
import de.taymaerz.abyssal.core.story
import de.taymaerz.abyssal.core.tr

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
            if (s.folding) fold(s)
        }
        s.folding = dock != null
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
        if (a.sheetDock == Dock.CREATURES && creatureTab == 2 && broodSeen.isNotEmpty() && a.sheet?.page == tr("Kreaturen", "Creatures") && broodState() != broodSeen) refresh()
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

    /** Überschrift eines Abschnitts. Auf langen Seiten lässt er sich auf- und zuklappen; [open]: von Anfang an offen. */
    private class Section(val title: String, val open: Boolean)
    private fun Sheet.section(t: String, open: Boolean = false) = add(Ui.section(a, t).apply { tag = Section(t, open) })
    private val folds = HashMap<String, Boolean>()

    /** Lange Blätter werden kurz: Jeder Abschnitt schrumpft auf seine Überschrift, nur der erste steht offen. */
    private fun fold(s: Sheet) {
        val kids = (0 until s.content.childCount).map { s.content.getChildAt(it) }
        val heads = kids.indices.filter { kids[it].tag is Section }
        if (!Ui.brief || heads.size < 2 || kids.size <= 9) return
        for ((n, h) in heads.withIndex()) {
            val sec = kids[h].tag as Section; val head = kids[h] as TextView
            val body = kids.subList(h + 1, heads.getOrNull(n + 1) ?: kids.size).filter { it.tag != FREE }
            if (body.isEmpty()) continue
            val key = s.page + "/" + sec.title.substringBefore(" · ").filterNot { it.isDigit() }
            fun paint(open: Boolean) {
                head.text = (if (open) "–  " else "+  ") + sec.title.uppercase()
                body.forEach { it.visibility = if (open) View.VISIBLE else View.GONE }
            }
            head.background = Ui.panelBg(a, 10f, Color.parseColor("#2A231D"), Color.parseColor("#211B16"), Pal.BORDER, 1f)
            head.setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
            (head.layoutParams as LinearLayout.LayoutParams).apply { topMargin = dp(6f); bottomMargin = dp(6f) }
            Ui.pressFeedback(head)
            var open = folds[key] ?: (sec.open || h == 0 || body.any { it.tag == Ui.HIGHLIGHT })
            paint(open)
            head.setOnClickListener { open = !open; folds[key] = open; Sfx.ui(Sfx.S.TAB); paint(open) }
        }
    }

    internal var showSecrets = false
    /** Was noch verborgen ist, wird nur gezählt. Ein Tipp verrät, was es freilegt. */
    private fun secrets(s: Sheet, n: Int) {
        if (n == 0 && !showSecrets) return
        s.add(Ui.card(a, iconPreview(Icon.EYE, null, Pal.VIOLET), if (showSecrets) tr("Geheimnisse wieder verbergen", "Hide the secrets again") else if (n == 1) tr("1 Geheimnis", "1 secret") else tr("$n Geheimnisse", "$n secrets"),
            if (showSecrets) "" else tr("Forschung und Ausbau legen sie frei.", "Research and expansion reveal them."), state = stateChip(if (showSecrets) "–" else "?", Pal.VIOLET), sound = false) { showSecrets = !showSecrets; refresh() }.apply { tag = FREE }, 4f)
    }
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

    /** Markt-Artefakt: eigenes Bild mit Seltenheitsschein, sonst das Relikt-Zeichen. */
    private fun artifactPreview(art: de.taymaerz.abyssal.core.Artifact) = artifactSpriteName(art)?.let { sp ->
        PreviewView(a) { c, w, h, _ ->
            Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(art.rarity.color, 70))
            Px.sprite(c, Sprites.get(sp), w / 2, h / 2, w * 0.8f)
        }
    } ?: iconPreview(Icon.RELIC, art.rarity.color, art.rarity.color)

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
        val own = t?.let { baseProp(g.faction, it).ifEmpty { "r_" + it.name.lowercase() } }
        if (own != null && Sprites.has(own)) Px.sprite(c, Sprites.get(own), w / 2, h / 2, w * 0.72f)
        else Icons.draw(c, if (t == null) Icon.TRASH else a.overlay.roomIcon(t), w / 2, h / 2, w * 0.5f)
    }

    private fun trapPreview(t: TrapType) = worldPreview(19f) { c, time -> pr.drawTrapPreview(c, t, time) }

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
            val b = buf?.takeIf { it.width == aw * 2 && it.height == ah * 2 } ?: android.graphics.Bitmap.createBitmap(aw * 2, ah * 2, android.graphics.Bitmap.Config.ARGB_8888).also { buf = it }
            b.eraseColor(Color.TRANSPARENT)
            val bc = Canvas(b); bc.scale(2f, 2f)
            // Ein Feld = 16 Kunstpixel, Feldmitte in die Bildmitte
            bc.translate(((aw - 16) / 2).toFloat(), ((ah - 16) / 2).toFloat())
            bc.scale(16f, 16f)
            draw(bc, t)
            val l = kotlin.math.floor((w - aw * k) / 2); val tp = kotlin.math.floor((h - ah * k) / 2)
            dst.set(l, tp, l + aw * k, tp + ah * k)
            c.drawBitmap(Sprites.fine(b), null, dst, blit)
        }
    }

    private fun buildingPreview(b: BuildingType) = worldPreview(19f) { c, t -> pr.drawBuilding(c, 0.5f, 0.5f, b, t) }

    private fun creaturePreview(cr: Creature) = worldPreview(if (cr.mount != null) 24f else 17f) { c, t -> pr.drawCreature(c, cr, 0.5f, if (cr.mount != null) 0.72f else 0.5f, 1f, t) }

    private fun bodyPreview(b: Body) = creaturePreview(Creature(0, b))

    private fun impPreview() = worldPreview(12f) { c, t -> val imp = Imp(0.5f, 0.5f); pr.drawImp(c, imp, t, 1f) }

    // =====================================================================
    // Bauen
    // =====================================================================

    private var buildTab = 0

    fun build(tab: Int = -1) {
        if (tab >= 0) buildTab = tab
        open(Dock.BUILD) { s ->
            s.header(Icon.HAMMER, tr("Bauen", "Build"), tr("${g.basalt.toInt()} Basalt · ${g.gold.toInt()} Gold · Stufe ${g.settlementName}", "${g.basalt.toInt()} basalt · ${g.gold.toInt()} gold · tier ${g.settlementName}"))
            s.setTabs(listOf(tr("Graben", "Dig"), tr("Räume", "Rooms"), tr("Bauten", "Buildings"), tr("Wehr", "Defence"), tr("Fallen", "Traps")), buildTab) { buildTab = it; refresh(); s.scrollToTop() }
            when (buildTab) {
                0 -> buildDig(s)
                1 -> buildRooms(s)
                2 -> buildBuildings(s)
                3 -> buildDefences(s)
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
        val hl = g.objective?.hint == de.taymaerz.abyssal.core.Hint.DIG
        s.add(Ui.card(a, iconPreview(Icon.PICK), tr("Graben", "Dig"), tr("Wische über Fels, um Felder zu markieren – Wege sind immer drei Felder breit. Wichtel schlagen sie frei: +6 Basalt je Feld, ${String.format("%.1f", g.digSeconds())} s Arbeit.", "Swipe over rock to mark tiles – paths are always three tiles wide. Imps break them free: +6 basalt per tile, ${String.format("%.1f", g.digSeconds())} s of work."),
            state = stateChip(tr("${g.imps.size} Wichtel", "${g.imps.size} imps"), Pal.GOLD), highlighted = hl) { pick(Mode.Dig, tr("Wische über Fels. Nochmal wischen hebt die Markierung auf.", "Swipe over rock. Swipe again to clear the mark.")) })
        s.add(Ui.card(a, iconPreview(Icon.PICK, Pal.FUNGUS, Pal.FUNGUS), tr("Nische aushöhlen", "Hollow out a niche"),
            tr("Höhlt einen Felsblock nur zu einem Drittel aus. Er bleibt Wand, trägt aber eine Wandfalle: Stacheln, Fallbeil, Pfeilschlitz oder Pech – ein Wichtel darin bedient sie selbst.",
                "Hollows out a block of rock by only a third. It stays a wall but holds a wall trap: spikes, drop blade, arrow slit or pitch – an imp inside works it by itself."),
            state = g.tiles.count { it == de.taymaerz.abyssal.core.Tile.NISCHE }.takeIf { it > 0 }?.let { stateChip("×$it", Pal.GOLD) }) {
            pick(Mode.Niche, tr("Tippe auf Fels direkt an einem Gang.", "Tap rock right next to a corridor."))
        })
        if (g.floors > 1) s.add(Ui.card(a, iconPreview(Icon.PICK, Pal.GOLD, Pal.GOLD), tr("Treppe hinab", "Stairs down"),
            tr("Gräbt eine Treppe zur nächsten Etage. Unten gibt es alte Gänge, Truhen und reichere Adern, aber auch ein Loch, aus dem Helden steigen können. Unzerstörbar.", "Digs stairs to the next floor. Below are old tunnels, chests and richer veins, but also a hole heroes can climb out of. Indestructible."),
            (a.gameView.floor + 1).let { f -> if (f < g.floors) costs(gold = de.taymaerz.abyssal.core.Floors.gold(f).toInt(), basalt = de.taymaerz.abyssal.core.Floors.basalt(f).toInt()) else emptyList() },
            state = stateChip(tr("Etage ${a.gameView.floor + 1}/${g.floors}", "Floor ${a.gameView.floor + 1}/${g.floors}"), Pal.GOLD), enabled = a.gameView.floor + 1 < g.floors) {
            pick(Mode.Stairs, tr("Tippe auf ein freies Gangfeld.", "Tap a free corridor tile."))
        })
        s.add(Ui.card(a, impPreview(), tr("Grubenwichtel rufen", "Summon a pit imp"), tr("Mehr Wichtel graben, reparieren und forschen schneller.", "More imps dig, repair and research faster."),
            costs(gold = de.taymaerz.abyssal.core.Balance.IMP_COST_GOLD.toInt()), state = stateChip("${g.imps.size}/${de.taymaerz.abyssal.core.Balance.MAX_IMPS}", Pal.DIM)) {
            act(g.summonImp(), tr("Ein Wichtel kriecht aus dem Herzstein.", "An imp crawls out of the Heartstone."))
        })
        s.section(tr("Werkzeuge", "Tools"))
        s.add(Ui.card(a, roomPreview(null), tr("Raum entfernen", "Remove room"), tr("Wische über Raumfelder. Kosten werden nicht erstattet.", "Swipe over room tiles. Costs are not refunded.")) { pick(Mode.Room(null), tr("Wische über Raumfelder.", "Swipe over room tiles.")) })
        s.add(Ui.card(a, iconPreview(Icon.TRASH, Pal.DANGER, Pal.DANGER), tr("Abreißen", "Demolish"), tr("Tippe auf einen Bau oder eine Falle.", "Tap a building or a trap.")) { pick(Mode.Demolish, tr("Tippe auf einen Bau oder eine Falle.", "Tap a building or a trap.")) })
    }

    private var lastForeign: de.taymaerz.abyssal.core.Faction? = null

    /** Übernommene Fraktionen bekommen im Baumenü eine eigene Seite (Abschnitt). */
    private fun foreignHeader(s: Sheet, f: de.taymaerz.abyssal.core.Faction?) {
        if (f == null || f == g.faction || f == lastForeign) return
        lastForeign = f
        s.section(tr("Übernommen: ${f.label}", "Annexed: ${f.label}"))
    }

    private fun buildRooms(s: Sheet) {
        lastForeign = null
        s.para(tr("Räume malst du auf freien Boden. Sie arbeiten erst ab $MIN_ROOM_TILES Feldern – größer ist besser. Gestrichelte Ränder zeigen: noch zu klein.", "Paint rooms on open floor. They only work from $MIN_ROOM_TILES tiles – bigger is better. Dashed edges mean: still too small."))
        var hidden = 0
        val objRoom = when (g.objectiveIndex) { 1 -> RoomType.FARM; 5 -> RoomType.BRUT; 9 -> RoomType.ALTAR; else -> null }
        for (t in RoomType.entries.filter { it.faction == null || it.faction in g.ownedFactions() }.sortedBy { if (it.faction == null || it.faction == g.faction) 0 else 1 }) {
            val locked = t.needsHall && g.settlementLevel < 2
            if (locked && !showSecrets && t != objRoom && g.roomTiles(t) == 0) { hidden++; continue }
            foreignHeader(s, t.faction)
            val n = g.roomTiles(t)
            val state = when {
                locked -> stateChip(tr("Halle nötig", "Hall needed"), Pal.MUTED)
                n >= MIN_ROOM_TILES -> stateChip(tr("$n Felder ✓", "$n tiles ✓"), Pal.GOOD)
                n > 0 -> stateChip("$n/$MIN_ROOM_TILES", Pal.EMBER)
                else -> null
            }
            val desc = t.info + (if (t == RoomType.HEILGARTEN && g.herbHealing() > 0f) tr("\nJetzt: +${"%.1f".format(g.herbHealing())} Leben je Sekunde, Genesung +${(g.herbRecovery() * 100).toInt()} %.", "\nNow: +${"%.1f".format(g.herbHealing())} health per second, recovery +${(g.herbRecovery() * 100).toInt()} %.") else "") + if (locked) tr("\nBraucht die Siedlungsstufe Halle (Forschung: Stollenbau).", "\nNeeds settlement tier Hall (research: Tunnelling).") else ""
            s.add(Ui.card(a, roomPreview(t), t.label, desc, costs(basalt = t.basaltPerTile, gold = t.goldPerTile), state, enabled = !locked, highlighted = t == objRoom) {
                if (locked) a.toast(tr("Erst als Halle möglich – erforsche Stollenbau.", "Only possible as a Hall – research Tunnelling.")) else pick(Mode.Room(t), tr("Wische über freien Boden: ${t.label}.", "Swipe over open floor: ${t.label}."))
            })
        }
        s.para(tr("Kosten je Feld.", "Cost per tile."), Pal.MUTED, 12f)
        secrets(s, hidden)
    }

    private fun buildBuildings(s: Sheet) {
        lastForeign = null
        s.para(tr("Bauten stehen auf einem freien Gangfeld und wirken sofort: Unterhaltung hebt die Hingabe, Abschreckung die Furcht.", "Buildings stand on a free corridor tile and work at once: entertainment raises devotion, intimidation raises fear."))
        val houses = worksTypes.filter { g.buildingCount(it) > 0 }
        if (houses.isNotEmpty()) s.add(buttons(*houses.map { h -> Ui.button(a, h.label, primary = false) { works(h) } }.toTypedArray()))
        var group = 0; var hidden = 0
        for (b in BuildingType.entries.filter { it.engine == null && (it.faction == null || it.faction in g.ownedFactions()) }.sortedBy { buildingGroup(it) }) {
            val locked = b.requires?.let { !g.has(it) } ?: false
            if (locked && !showSecrets && g.buildingCount(b) == 0) { hidden++; continue }
            if (buildingGroup(b) != group) {
                group = buildingGroup(b)
                when (group) {
                    1 -> s.section(tr("Burganlagen", "Castle Defences"))
                    2 -> s.section(tr("Sagenhafte Verteidigung", "Legendary Defences"))
                }
            }
            foreignHeader(s, b.faction)
            val count = when (b) {
                BuildingType.BRUECKE -> g.tiles.count { it == de.taymaerz.abyssal.core.Tile.BRUECKE }
                BuildingType.STRASSE -> g.road.count { it }
                else -> g.buildingCount(b)
            }
            val effect = buildList {
                if (b.devotion > 0) add(tr("+Hingabe", "+Devotion")); if (b.fear > 0) add(tr("+Furcht", "+Fear"))
            }.joinToString(" · ")
            s.add(Ui.card(a, buildingPreview(b), b.label, b.info + (if (locked) tr("\nBraucht Forschung: ${b.requires!!.label}.", "\nNeeds research: ${b.requires!!.label}.") else ""),
                costs(basalt = b.basalt, gold = b.gold),
                state = if (locked) IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) } else if (count > 0) stateChip("×$count", Pal.GOLD) else stateChip(effect, Pal.DIM),
                enabled = !locked, highlighted = g.objectiveIndex == 7 && !locked && count == 0) {
                if (locked) a.toast(tr("Erst erforschen: ${b.requires!!.label}.", "Research first: ${b.requires!!.label}.")) else pick(Mode.Build(b), when {
                    b == BuildingType.BRUECKE -> tr("Tippe auf tiefes Wasser neben festem Boden.", "Tap deep water next to solid ground.")
                    b == BuildingType.STRASSE -> tr("Tippe auf einen Gang oder eine Brücke.", "Tap a corridor or a bridge.")
                    b.needsWater -> tr("Tippe auf ein freies Gangfeld direkt am Wasser.", "Tap a free corridor tile right by the water.")
                    b.trampled -> tr("Tippe auf den Anfang der Linie, dann auf das Ende.", "Tap the start of the line, then the end.")
                    else -> tr("Tippe auf ein freies Gangfeld.", "Tap a free corridor tile.")
                })
            })
        }
        secrets(s, hidden)
    }

    /** Wehr: Mauern, Tore und Geschütze. Mauern und Gräben zieht man als Linie. */
    private fun buildDefences(s: Sheet) {
        s.para(tr("Helden müssen Mauern und Tore erst einreißen. Kreaturen direkt an einer Mauer kämpfen vom Wehrgang: mehr Reichweite, weniger Schaden. Antippen eines Wehrbaus baut ihn aus (bis Stufe ${de.taymaerz.abyssal.core.Defenses.MAX_LEVEL + 1}).",
            "Heroes must tear down walls and gates first. Creatures right at a wall fight from the wall-walk: more range, less damage. Tap a defence to upgrade it (up to level ${de.taymaerz.abyssal.core.Defenses.MAX_LEVEL + 1})."), Pal.DIM, 12f)
        var hidden = 0
        for (b in BuildingType.entries.filter { it.engine != null }) {
            val locked = b.requires?.let { !g.has(it) } ?: false
            if (locked && !showSecrets && g.buildingCount(b) == 0) { hidden++; continue }
            val count = g.buildingCount(b)
            val line = b.engine == de.taymaerz.abyssal.core.Engine.WALL || b.engine == de.taymaerz.abyssal.core.Engine.MOAT
            s.add(Ui.card(a, buildingPreview(b), b.label,
                b.info + tr(" · ${b.hp.toInt()} Leben", " · ${b.hp.toInt()} health") + (if (line) tr("\nAls Linie: Anfang und Ende antippen.", "\nAs a line: tap start and end.") else "") +
                    (if (locked) tr("\nBraucht Forschung: ${b.requires!!.label}.", "\nNeeds research: ${b.requires!!.label}.") else ""),
                costs(basalt = b.basalt, gold = b.gold),
                state = if (locked) IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) } else if (count > 0) stateChip("×$count", Pal.GOLD) else null,
                enabled = !locked) {
                if (locked) a.toast(tr("Erst erforschen: ${b.requires!!.label}.", "Research first: ${b.requires!!.label}."))
                else pick(Mode.Build(b), if (line) tr("Tippe auf den Anfang der Linie, dann auf das Ende.", "Tap the start of the line, then the end.") else tr("Tippe auf ein freies Gangfeld.", "Tap a free corridor tile."))
            })
        }
        s.para(tr("Feuerbecken entzünden Pechkessel, Speerschleudern und Torpfeile in ${de.taymaerz.abyssal.core.Defenses.BRAZIER_REACH.toInt()} Feldern Umkreis. Pech brennt auch neben einem Feuerkorb.", "Fire baskets ignite pitch cauldrons, bolt throwers and gate arrows within ${de.taymaerz.abyssal.core.Defenses.BRAZIER_REACH.toInt()} tiles. Pitch also burns next to a brazier."), Pal.MUTED, 12f)
        secrets(s, hidden)
    }

    /** Ein Wehrbau: Stufe, Leben, Ausbau. */
    fun engine(i: Int) {
        if (g.isNiche(i)) { niche(i); return }
        val b = g.building.getOrNull(i)?.takeIf { it >= 0 }?.let { BuildingType.entries[it] } ?: return
        if (g.isMoat(i)) { moat(i); return }
        open(null) { s ->
            s.header(Icon.HAMMER, b.label, b.info)
            s.add(liveText({ tr("Stufe ${g.engineLevel[i] + 1} von ${de.taymaerz.abyssal.core.Defenses.MAX_LEVEL + 1} · Leben ${g.structureHp[i].toInt()}/${g.structureMax(i).toInt()}",
                "Level ${g.engineLevel[i] + 1} of ${de.taymaerz.abyssal.core.Defenses.MAX_LEVEL + 1} · health ${g.structureHp[i].toInt()}/${g.structureMax(i).toInt()}") }, 14f, Pal.GOLD))
            if (g.building[i] != b.ordinal) return@open
            val problem = g.engineUpgradeProblem(i)
            if (g.engineLevel[i] < de.taymaerz.abyssal.core.Defenses.MAX_LEVEL && b.engine != de.taymaerz.abyssal.core.Engine.MOAT && b.engine != de.taymaerz.abyssal.core.Engine.BRAZIER) {
                val (cb, cg) = de.taymaerz.abyssal.core.Defenses.upgradeCost(b, g.engineLevel[i])
                s.para(tr("Ausbau: +${(de.taymaerz.abyssal.core.Defenses.LEVEL_DAMAGE * 100).toInt()} % Schaden, +${(de.taymaerz.abyssal.core.Defenses.LEVEL_HP * 100).toInt()} % Leben, voll ausgebessert.",
                    "Upgrade: +${(de.taymaerz.abyssal.core.Defenses.LEVEL_DAMAGE * 100).toInt()} % damage, +${(de.taymaerz.abyssal.core.Defenses.LEVEL_HP * 100).toInt()} % health, fully repaired."), Pal.DIM, 12f)
                s.add(Ui.row(a, *costs(basalt = cb, gold = cg).toTypedArray()), 4f)
                s.add(Ui.button(a, tr("Ausbauen", "Upgrade"), enabled = problem == null) { act(g.upgradeEngine(i), tr("Ausgebaut.", "Upgraded.")) }, 6f)
                problem?.let { s.para(it, Pal.EMBER, 12f) }
            } else s.para(tr("Voll ausgebaut.", "Fully upgraded."), Pal.MUTED, 12f)
            if (b.engine == de.taymaerz.abyssal.core.Engine.WALL || b.engine == de.taymaerz.abyssal.core.Engine.GATEHOUSE) wallParts(s, i)
        }
    }

    /** Eine Felsnische: welche Wandfalle steckt drin? */
    private fun niche(i: Int) {
        open(null) { s ->
            s.header(Icon.PICK, tr("Felsnische", "Rock Niche"), g.wallPart(i)?.label ?: tr("leer", "empty"))
            if (!g.isNiche(i)) return@open
            s.para(tr("Zu einem Drittel ausgehöhlt: Niemand kommt hindurch, aber die Falle darin trifft, wer davor steht. Der Wichtel drinnen braucht keine Hilfe. Leere Nischen gräbst du mit „Graben“ ganz frei.",
                "Hollowed out by a third: nobody gets through, but the trap inside hits whoever stands before it. The imp inside needs no help. Dig empty niches out completely with “Dig”."), Pal.DIM, 12.5f)
            fittings(s, i)
        }
    }

    /** Ein Graben: Pflöcke, Krokodil oder zuschütten. */
    private fun moat(i: Int) {
        val b = BuildingType.entries[g.building[i]]
        open(null) { s ->
            s.header(Icon.SHIELD, b.label, b.info)
            if (!g.isMoat(i)) { s.para(tr("Hier ist wieder fester Boden.", "Solid ground again."), Pal.DIM); return@open }
            s.add(liveText({ tr("Tiefe ${(g.structureHp[i] / g.structureMax(i) * 100).toInt()} %", "Depth ${(g.structureHp[i] / g.structureMax(i) * 100).toInt()} %") }, 14f, Pal.GOLD))
            s.para(tr("Jede Einheit kann Gräben zuschütten: Angreifer werfen beim Waten Schutt hinein, Belagerer doppelt so viel. Wichtel mit Werkstatt heben ihn wieder aus.",
                "Any unit can fill in moats: attackers throw in rubble while wading, siege units twice as much. Imps with a workshop dig it out again."), Pal.DIM, 12.5f)
            fittings(s, i)
            s.section(tr("Zuschütten", "Fill In"))
            s.para(tr("Drei freie Kreaturen schaufeln den Graben zu, sobald kein Feind da ist. Danach ist hier ein Gang.", "Three idle creatures shovel the moat full once no enemy is around. Afterwards this is a corridor."), Pal.DIM, 12f)
            val run = g.wallRun(i).size
            s.add(Ui.button(a, if (g.fillMark[i]) tr("Schütttrupp abziehen", "Call off the crew") else tr("Dieses Feld zuschütten", "Fill in this tile"), primary = false) { act(g.orderFill(i)); refresh() })
            if (run > 1 && !g.fillMark[i]) s.add(Ui.button(a, tr("Ganzen Graben zuschütten ($run Felder)", "Fill in the whole moat ($run tiles)"), primary = false) { act(g.orderFillRun(i), tr("Schaufeln raus!", "Shovels out!")) }, 4f)
        }
    }

    /** Anbauten eines Mauerfelds und die Besatzung. */
    private fun wallParts(s: Sheet, i: Int) {
        val style = g.faction.wallStyle
        s.section(tr("Wehrgang", "Wall-walk"))
        s.para("${style.label}: ${style.info}.", Pal.GOLD, 12.5f)
        s.add(Ui.card(a, iconPreview(Icon.FOLLOWERS, null, if (g.autoMan) Pal.GOOD else Pal.MUTED), tr("Mauern besetzen sich von selbst", "Walls man themselves"),
            tr("Naht ein Feind, steigen Fernkämpfer und ein Drittel der Nahkämpfer hinauf. Nahkämpfer unten erreichen sie nicht.", "When an enemy nears, ranged units and a third of the melee units climb up. Melee enemies below cannot reach them."),
            state = stateChip(if (g.autoMan) tr("an", "on") else tr("aus", "off"), if (g.autoMan) Pal.GOOD else Pal.MUTED, fill = g.autoMan)) { g.autoMan = !g.autoMan; refresh() })
        fittings(s, i)
    }

    private fun fittings(s: Sheet, i: Int) {
        val wall = !g.isNiche(i) && !g.isMoat(i)
        s.section(tr("Anbauten", "Fittings"))
        val run = g.wallRun(i).size
        for (p in de.taymaerz.abyssal.core.WallPart.entries.filter { g.partFits(i, it) }) {
            val on = g.wallPart(i) == p
            val locked = p.requires != null && !g.has(p.requires!!)
            val (cb, cg) = g.wallPartCost(p)
            s.add(Ui.card(a, iconPreview(if (p.tower) Icon.HAMMER else Icon.SHIELD, null, if (on) Pal.GOLD else Pal.TEXT), p.label,
                p.info + (if (p.crew && wall) tr("\nBraucht jemanden oben.", "\nNeeds someone up there.") else "") + (if (locked) tr("\nBraucht Forschung: ${p.requires!!.label}.", "\nNeeds research: ${p.requires!!.label}.") else ""),
                costs(basalt = cb, gold = cg), state = if (on) stateChip(tr("angebracht", "fitted"), Pal.GOLD, fill = true) else null, enabled = !locked && !on) {
                act(g.mountWallPart(i, p), tr("${p.label} angebracht.", "${p.label} fitted."))
            })
            if (!locked && !p.tower && run > 1) s.add(Ui.button(a, if (wall) tr("${p.label}: ganze Mauer ($run Felder)", "${p.label}: whole wall ($run tiles)") else tr("${p.label}: ganzer Graben ($run Felder)", "${p.label}: whole moat ($run tiles)"), primary = false) {
                val (n, e) = g.mountWallRun(i, p)
                act(e, tr("$n Felder ausgestattet.", "$n tiles fitted."))
            }, 2f)
        }
    }

    private var takeTower = false
    /** Schalter: den Belagerungsturm der eigenen Fraktion auf den Feldzug mitnehmen. */
    private fun towerChoice(s: Sheet) {
        val problem = g.siegeTowerProblem()
        s.add(Ui.card(a, iconPreview(Icon.HAMMER, null, if (takeTower) Pal.GOLD else Pal.TEXT), g.faction.siegeTowerName,
            tr("Belagerungsturm für den Feldzug: fängt die Hälfte der Treffer ab, +30 % Schaden am Herzstein; bei Mitspielern lässt er seine Brücke auf die Mauer fallen.", "Siege tower for the campaign: absorbs half of all hits, +30 % damage to the Heartstone; against players it drops its bridge onto the wall."),
            costs(basalt = de.taymaerz.abyssal.core.Walls.TOWER_BASALT, gold = de.taymaerz.abyssal.core.Walls.TOWER_GOLD),
            state = stateChip(if (takeTower) tr("kommt mit", "comes along") else tr("bleibt hier", "stays"), if (takeTower) Pal.GOLD else Pal.MUTED, fill = takeTower)) {
            if (!takeTower && problem != null) a.toast(problem) else { takeTower = !takeTower; refresh() }
        })
    }
    private fun launch(err: String?): String? { if (err == null && takeTower) { g.addSiegeTower()?.let { a.toast(it) }; takeTower = false }; return err }

    /** Reihenfolge im Baumenü: eigene und allgemeine Bauten, Burganlagen, sagenhafte Verteidigung, übernommene Völker. */
    private fun buildingGroup(b: BuildingType) = when {
        b.legend -> 2
        b.castle -> 1
        b.faction == null || b.faction == g.faction -> 0
        else -> 3
    }

    private fun trapGroup(t: TrapType) = when {
        t.water -> 5
        t.legend -> 3
        t.castle -> 2
        t.grand != null && t.faction == g.faction -> 1
        t.faction == null || t.faction == g.faction -> 0
        else -> 4
    }

    /** Sagt, um wie viel Fallen, Türme und Zauber durch die überstandenen Wellen schon besser sind. */
    private fun growthNote(s: Sheet) {
        val pct = Math.round((g.craftGrowth - 1f) * 100)
        if (pct > 0) s.para(tr("Erfahrung aus ${g.waveIndex} Wellen: **+$pct % Schaden** auf Fallen, Türme, Geschütze und Zauber.", "Experience from ${g.waveIndex} waves: **+$pct % damage** for traps, towers, engines and spells."), Pal.TEXT, 13f)
    }

    private fun buildTraps(s: Sheet) {
        lastForeign = null
        val workshop = g.roomWorks(RoomType.WERKSTATT)
        s.para(if (workshop) tr("Fallen liegen auf Gangfeldern und lösen bei Helden aus. Wichtel reparieren leere Fallen in der Werkstatt.", "Traps lie on corridor tiles and trigger on heroes. Imps repair spent traps in the workshop.")
        else tr("Fallen brauchen eine Werkstatt mit mindestens $MIN_ROOM_TILES Feldern.", "Traps need a workshop of at least $MIN_ROOM_TILES tiles."), if (workshop) Pal.DIM else Pal.EMBER)
        growthNote(s)
        var group = 0; var hidden = 0
        for (t in TrapType.entries.filter { it.faction == null || it.faction in g.ownedFactions() }.sortedBy { trapGroup(it) }) {
            if (!g.has(t.requires) && !showSecrets && g.trap.none { it == t.ordinal }) { hidden++; continue }
            if (trapGroup(t) != group) {
                group = trapGroup(t)
                when (group) {
                    1 -> {
                        s.section(tr("Großfalle", "Grand Trap"))
                        s.para(tr("Wichtel mit Werkstatt bauen sie in drei Schritten auf, auch nach jedem Auslösen neu. Tippe sie an, wenn Helden darin stehen. Eine feindliche Heilerin in der Nähe entschärft sie in ${de.taymaerz.abyssal.core.GrandTraps.SPOT_SECONDS.toInt()} Sekunden. Höchstens ${de.taymaerz.abyssal.core.GrandTraps.MAX}, jetzt ${g.grandCount()}.",
                            "Imps with a workshop assemble it in three steps, again after every use. Tap it when heroes stand inside. An enemy healer nearby disarms it in ${de.taymaerz.abyssal.core.GrandTraps.SPOT_SECONDS.toInt()} seconds. At most ${de.taymaerz.abyssal.core.GrandTraps.MAX}, now ${g.grandCount()}."), Pal.DIM, 12f)
                        s.add(Ui.card(a, iconPreview(Icon.TRAP, null, if (g.grandAuto) Pal.GOOD else Pal.MUTED), tr("Von selbst auslösen", "Spring by themselves"),
                            tr("Ab drei Helden in der Falle, wenn alle verbliebenen darin stehen, oder unter einem Anführer.", "From three heroes inside, when all that remain stand in it, or under a leader."),
                            state = stateChip(if (g.grandAuto) tr("an", "on") else tr("aus", "off"), if (g.grandAuto) Pal.GOOD else Pal.MUTED, fill = g.grandAuto)) { g.grandAuto = !g.grandAuto; refresh() })
                    }
                    2 -> s.section(tr("Burgfallen", "Castle Traps"))
                    3 -> s.section(tr("Sagenfallen", "Legendary Traps"))
                    5 -> { s.section(tr("Wasserfallen", "Water Traps")); s.para(tr("Liegen im tiefen Wasser und greifen nach Helden am Ufer oder auf Brücken. Jeden Morgen sind sie wieder scharf.", "Lie in deep water and reach for heroes on the shore or on bridges. Every morning they are armed again."), Pal.DIM, 12f) }
                }
            }
            foreignHeader(s, t.faction)
            val locked = !g.has(t.requires) || !workshop
            s.add(Ui.card(a, trapPreview(t), t.label, (t.grand?.let { p -> "${t.info}.\n${p.kind.label} (${p.damage.label}): ${p.kind.info}." } ?: tr("${t.info} · ${t.uses} Ladungen", "${t.info} · ${t.uses} charges")) + if (!g.has(t.requires)) tr("\nBraucht Forschung: ${t.requires.label}.", "\nNeeds research: ${t.requires.label}.") else "",
                costs(basalt = t.basalt), enabled = !locked, highlighted = g.objectiveIndex == 11 && !locked) {
                if (locked) a.toast(if (!workshop) tr("Baue zuerst eine Werkstatt ($MIN_ROOM_TILES Felder).", "Build a workshop first ($MIN_ROOM_TILES tiles).") else tr("Erst erforschen: ${t.requires.label}.", "Research first: ${t.requires.label}."))
                else pick(Mode.Trap(t), if (t.water) tr("Tippe auf tiefes Wasser nahe dem Weg der Helden.", "Tap deep water near the heroes' path.") else tr("Tippe auf ein freies Gangfeld im Weg der Helden.", "Tap a free corridor tile in the heroes' path."))
            })
        }
        secrets(s, hidden)
    }

    // =====================================================================
    // Kreaturen
    // =====================================================================

    private var creatureTab = 0

    /** Tipp auf den Reittierhort: eigener Reiter im Kreaturen-Menü. */
    fun openMounts() { creatureTab = 3; creatures() }
    fun openWardrobe(b: Body? = null) { b?.let { dressing = it }; creatureTab = 6; creatures() }
    // ---------- Neutrale Gebäude ----------

    private var wheelNote: String? = null

    fun wonder(w: de.taymaerz.abyssal.core.Wonder) {
        wheelNote = null
        open(null) { s ->
            val here = w in g.wonders; val left = w.until - g.day
            s.header(Icon.MAP, w.kind.label, if (!here) tr("Schon weitergezogen", "Already moved on") else if (left <= 1) tr("Zieht heute Nacht weiter", "Moves on tonight") else tr("Bleibt noch $left Tage", "Stays $left more days"))
            val (label, color) = when (w.holder) {
                de.taymaerz.abyssal.core.Holder.DU -> tr("Dient dir", "Serves you") to Pal.GOOD
                de.taymaerz.abyssal.core.Holder.FEIND -> tr("Dient dem Feind", "Serves the enemy") to Pal.DANGER
                else -> tr("Herrenlos", "Unclaimed") to Pal.MUTED
            }
            s.add(Ui.card(a, PreviewView(a) { c, cw, ch, t -> Px.halo(c, cw / 2, ch / 2, cw * 0.5f, Renderer.withAlpha(color, 60)); Px.sprite(c, Sprites.get("w_" + w.kind.name.lowercase() + (if ((t * 1.6f).toInt() % 2 == 0) "_a" else "")), cw / 2, ch / 2, cw * 0.95f) }, label, w.kind.info, state = stateChip(label, color), onClick = null))
            s.para(tr("Es dient, wer zuletzt allein davorstand. Ziehen alle ab, bleibt es dabei.", "It serves whoever last stood before it alone. If everyone leaves, it stays that way."), Pal.DIM, 13f)
            if (here && w.holder != de.taymaerz.abyssal.core.Holder.DU) s.add(Ui.button(a, tr("Drei Leute hinschicken", "Send three people")) {
                val e = g.claimWonder(w)
                if (e != null) { Sfx.play(Sfx.S.DENY); a.toast(e) } else { Sfx.play(Sfx.S.HORN); a.sheet?.close(); a.toast(tr("Sie sind unterwegs.", "They are on their way.")) }
            }, 10f)
            if (g.canSpin(w)) s.add(Ui.button(a, tr("Am Rad drehen", "Spin the wheel")) { wheelNote = g.spinWheel(w); Sfx.play(Sfx.S.STREAK); refresh() }, 10f)
            else if (here && w.kind == de.taymaerz.abyssal.core.WonderKind.GLUECKSRAD && w.holder == de.taymaerz.abyssal.core.Holder.DU) s.para(wheelNote ?: tr("Heute schon gedreht. Morgen wieder.", "Already spun today. Again tomorrow."), Pal.GOLD, 15f)
        }
    }

    // ---------- Bewertung der Welle ----------

    private fun rankColor(r: de.taymaerz.abyssal.core.ShowRank) = when (r) {
        de.taymaerz.abyssal.core.ShowRank.F, de.taymaerz.abyssal.core.ShowRank.E -> Pal.MUTED
        de.taymaerz.abyssal.core.ShowRank.D, de.taymaerz.abyssal.core.ShowRank.C -> Pal.TEXT
        de.taymaerz.abyssal.core.ShowRank.B, de.taymaerz.abyssal.core.ShowRank.A -> Pal.GOOD
        de.taymaerz.abyssal.core.ShowRank.S, de.taymaerz.abyssal.core.ShowRank.SS -> Pal.GOLD
        de.taymaerz.abyssal.core.ShowRank.SSS -> Pal.DANGER
    }

    private fun prizeIcon(k: de.taymaerz.abyssal.core.PrizeKind) = when (k) {
        de.taymaerz.abyssal.core.PrizeKind.GOLD -> Icon.GOLD; de.taymaerz.abyssal.core.PrizeKind.BASALT -> Icon.BASALT
        de.taymaerz.abyssal.core.PrizeKind.ESSENZ -> Icon.ESSENCE; de.taymaerz.abyssal.core.PrizeKind.NAHRUNG -> Icon.FOOD
        de.taymaerz.abyssal.core.PrizeKind.ERFAHRUNG -> Icon.STAR; de.taymaerz.abyssal.core.PrizeKind.EINHEIT -> Icon.CREATURE
        de.taymaerz.abyssal.core.PrizeKind.RELIKT -> Icon.RELIC; de.taymaerz.abyssal.core.PrizeKind.NIETE -> Icon.SKULL
    }

    fun show(w: de.taymaerz.abyssal.core.Show) {
        open(null) { s ->
            s.header(Icon.STAR, tr("Welle ${w.wave}: Bewertung", "Wave ${w.wave}: Verdict"), tr("${w.score} von 100 Punkten", "${w.score} of 100 points"))
            val col = rankColor(w.rank)
            s.add(Ui.column(a).apply { addView(PreviewView(a, true) { c, cw, ch, t ->
                Px.halo(c, cw / 2, ch / 2, ch * 0.8f, Renderer.withAlpha(col, 70))
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = Pal.SERIF; textAlign = android.graphics.Paint.Align.CENTER }
                // Der Stempel fällt groß herein.
                p.textSize = ch * 0.72f * (1f + 1.2f * (1f - (t / 0.22f).coerceIn(0f, 1f)))
                val y = ch / 2 + p.textSize * 0.35f; val o = a.dp(2f).toFloat()
                p.color = Color.BLACK; for (dx in -1..1) for (dy in -1..1) c.drawText(w.rank.label, cw / 2 + dx * o, y + dy * o, p)
                p.color = col; c.drawText(w.rank.label, cw / 2, y, p)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, a.dp(96f))) })
            s.para(w.rank.line, Pal.TEXT, 14f)
            s.para(tr("Längste Kombo: ${w.combo} · Schadensarten: ${w.kinds} · Verluste: ${w.losses} · Herzschaden: ${w.heartLost}", "Longest combo: ${w.combo} · Damage types: ${w.kinds} · Losses: ${w.losses} · Heart damage: ${w.heartLost}"), Pal.DIM, 12f)
            s.section(if (w.picked < 0) tr("Zieh eine Karte", "Draw a card") else tr("Das hättest du haben können", "What you could have had"))
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
            w.cards.forEachIndexed { i, p ->
                val v = PreviewView(a, w.picked < 0) { c, cw, ch, t ->
                    val lift = if (w.picked < 0) kotlin.math.sin(t * 2.5f + i) * a.dp(2f) else 0f
                    val r = android.graphics.RectF(a.dp(3f).toFloat(), a.dp(4f) + lift, cw - a.dp(3f), ch - a.dp(4f) + lift)
                    val mine = w.picked == i
                    Px.frame(c, r, if (w.picked < 0) Color.parseColor("#4A1420") else if (mine) Pal.PANEL2 else Pal.PANEL, if (mine || w.picked < 0) Pal.GOLD else Pal.BORDER)
                    if (w.picked < 0) { Icons.draw(c, Icon.EYE, cw / 2, r.centerY(), cw * 0.42f, Pal.GOLD) }
                    else {
                        Icons.draw(c, prizeIcon(p.kind), cw / 2, r.top + r.height() * 0.26f, cw * 0.36f)
                        val tp = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = a.dp(11f) * Pal.textScale; typeface = Pal.SANS_BOLD; color = if (mine) Pal.TEXT else Pal.MUTED }
                        val l = android.text.StaticLayout.Builder.obtain(p.label, 0, p.label.length, tp, (cw - a.dp(12f)).toInt().coerceAtLeast(1)).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build()
                        c.save(); c.translate(a.dp(6f).toFloat(), r.top + r.height() * 0.46f); l.draw(c); c.restore()
                    }
                }
                v.contentDescription = if (w.picked < 0) tr("Verdeckte Karte ${i + 1}", "Face-down card ${i + 1}") else p.label
                if (w.picked < 0) v.setOnClickListener {
                    val e = g.flipCard(i)
                    if (e != null) { Sfx.play(Sfx.S.DENY); a.toast(e) } else { Sfx.play(if (p.kind == de.taymaerz.abyssal.core.PrizeKind.NIETE) Sfx.S.PLUMPS else Sfx.S.COIN) }
                    refresh()
                }
                row.addView(v, LinearLayout.LayoutParams(0, a.dp(132f), 1f))
            }
            s.add(row, 6f)
            if (w.picked >= 0) s.add(Ui.button(a, tr("Einstecken", "Pocket it")) { a.sheet?.close() }, 10f)
            tallyBars(s, tr("Wer hat gekämpft?", "Who did the fighting?"), g.tally.last)
            if (g.tally.star.isNotEmpty()) s.para(tr("Beste Einheit: **${g.tally.star}** mit ${g.tally.starDamage} Schaden", "Best unit: **${g.tally.star}** with ${g.tally.starDamage} damage"), Pal.TEXT, 13f)
            if (g.wantsHoldAdvice()) {
                s.para(tr("Grubba: „Deine Fallen und Türme langweilen sich! Die Leute kämpfen **davor**. Lass sie warten, dann läuft der Feind erst hinein.“", "Grubba: \"Your traps and towers are bored! Your people fight **in front** of them. Make them wait, and the enemy walks in first.\""), Pal.TEXT, 13f)
                s.add(Ui.button(a, tr("Stellung halten", "Hold the line")) { g.holdLine = true; if (Coop.guest) Coop.send(Coop.hold(true)); refresh() }, 6f)
            }
            if (g.waveIndex > 1) tallyBars(s, tr("Ganze Partie", "Whole match"), g.tally.total)
        }
    }

    /** Je Quelle ein Balken mit Anteil am Schaden. */
    private fun tallyBars(s: Sheet, title: String, sums: FloatArray) {
        val shares = de.taymaerz.abyssal.core.Tally.shares(sums)
        if (shares.isEmpty()) return
        s.section(title)
        val v = PreviewView(a, false) { c, cw, ch, _ ->
            val rowH = ch / shares.size; val u = a.dp(3f).toFloat()
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = a.dp(12f) * Pal.textScale; typeface = Pal.SANS_BOLD }
            val left = cw * 0.44f; val right = cw - p.measureText("100 %") - u * 2
            val top = shares.maxOf { it.second }.coerceAtLeast(1)
            shares.forEachIndexed { i, (d, pct) ->
                val y = i * rowH; val base = y + rowH / 2 - (p.ascent() + p.descent()) / 2
                p.color = Pal.TEXT; c.drawText(d.label, a.dp(3f).toFloat(), base, p)
                val w0 = ((right - left) * pct / top / u).toInt().coerceAtLeast(1) * u; val h0 = y + rowH * 0.2f; val h1 = y + rowH * 0.8f
                p.color = Color.BLACK; c.drawRect(left - 2, h0 - 2, left + w0 + 2, h1 + 2, p)
                p.color = d.color; c.drawRect(left, h0, left + w0, h1, p)
                p.color = Renderer.withAlpha(Color.WHITE, 70); c.drawRect(left, h0, left + w0, h0 + u, p)
                p.color = Pal.MUTED; c.drawText("$pct %", left + w0 + u * 2, base, p)
            }
        }
        v.contentDescription = shares.joinToString { "${it.first.label} ${it.second} %" }
        s.add(Ui.column(a).apply { addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, a.dp(24f * Pal.textScale * shares.size))) }, 2f)
    }

    // ---------- Rätselstein ----------

    /** Runen von „Merk dir das“ sind verdeckt. */
    private var runesHidden = false
    private var puzzleHint: String? = null

    fun puzzle() {
        runesHidden = (g.puzzle?.state ?: 0) > 0; puzzleHint = null
        open(null) { s ->
            val p = g.puzzle
            if (p == null) { // eben erledigt oder über Nacht versunken
                s.header(Icon.EYE, tr("Rätselstein", "Riddle Stone"), null)
                s.add(Ui.card(a, stonePreview(), tr("Der Stein ist fort", "The stone is gone"), g.puzzleNote.ifEmpty { tr("Er versank über Nacht.", "It sank overnight.") }, onClick = null))
                s.para(tr("Bisher gelöst: ${g.puzzlesSolved} von ${g.puzzlesSeen}.", "Solved so far: ${g.puzzlesSolved} of ${g.puzzlesSeen}."), Pal.MUTED, 12.5f)
                s.add(Ui.button(a, tr("Schließen", "Close")) { a.sheet?.close() })
                return@open
            }
            s.header(Icon.EYE, p.kind.label, tr("Preis: ", "Prize: ") + (if (p.prize == PuzzlePrize.GOLD) "${g.prizeGold()} Gold" else p.prize.label) + tr(" · Versuche: ${p.tries}", " · Tries: ${p.tries}"))
            s.add(Ui.card(a, stonePreview(), tr("Rätselstein", "Riddle Stone"), p.riddle?.ask ?: p.kind.rule, onClick = null))
            puzzleHint?.let { s.para(it, Pal.EMBER, 13f) }
            when (p.kind) {
                PuzzleKind.LICHTER -> {
                    s.para(tr("Noch ${p.moves} Züge.", "${p.moves} moves left."), if (p.moves <= 3) Pal.EMBER else Pal.DIM)
                    for (row in 0..2) s.add(tileRow((0..2).map { col -> val n = row * 3 + col; val on = p.state shr n and 1 == 1
                        runeTile(n % 4, on, tr("Rune ${n + 1}", "Rune ${n + 1}")) { pressStone(n) } }), 4f)
                }
                PuzzleKind.KISTEN -> p.chests.forEachIndexed { n, line ->
                    s.add(Ui.card(a, iconPreview(Icon.LOCK), tr("Kiste ${n + 1}", "Chest ${n + 1}"), "„${line.text(n)}“") { pressStone(n) })
                }
                PuzzleKind.WAAGE -> {
                    s.section(tr("Gesucht: ${p.goal} · Aufgelegt: ${p.weight}", "Wanted: ${p.goal} · On the scales: ${p.weight}"))
                    for (row in 0..1) s.add(tileRow((0..2).map { col -> val n = row * 3 + col; val on = p.state shr n and 1 == 1
                        Ui.button(a, "${p.values[n]}", primary = on) { pressStone(n) } }), 4f)
                    s.add(Ui.button(a, tr("Wiegen", "Weigh")) { pressStone(Puzzle.WEIGH) }, 10f)
                }
                PuzzleKind.FOLGE -> if (!runesHidden) {
                    s.add(tileRow(p.values.map { runeTile(it, true, null, null) }), 4f)
                    s.add(Ui.button(a, tr("Hab ich", "Got it")) { runesHidden = true; refresh() }, 10f)
                } else {
                    s.para(tr("Getroffen: ${p.state} von ${p.values.size}.", "Matched: ${p.state} of ${p.values.size}."))
                    s.add(tileRow((0..3).map { n -> runeTile(n, true, tr("Rune ${n + 1}", "Rune ${n + 1}")) { pressStone(n) } }), 4f)
                }
                PuzzleKind.SPHINX -> p.options.forEachIndexed { n, o -> s.add(Ui.button(a, p.riddle!!.answers[o], primary = false) { pressStone(n) }, 6f) }
                PuzzleKind.REIHE -> {
                    s.para(p.values.joinToString("   ") + "   ?", Pal.GOLD, 22f)
                    s.add(tileRow(p.options.mapIndexed { n, o -> Ui.button(a, "$o", primary = false) { pressStone(n) } }), 4f)
                }
            }
        }
    }

    private fun pressStone(n: Int) {
        val p = g.puzzle ?: return
        val step = g.pressPuzzle(n)
        puzzleHint = null
        when (step) {
            PuzzleStep.WEITER -> Sfx.play(Sfx.S.TICK)
            PuzzleStep.FALSCH -> { Sfx.play(Sfx.S.DENY); runesHidden = false; puzzleHint = tr("Daneben. Der Stein kichert. Noch ${p.tries} Versuch.", "Wrong. The stone giggles. ${p.tries} try left.") }
            PuzzleStep.GELOEST -> Sfx.play(Sfx.S.FANFARE)
            PuzzleStep.VERPATZT -> Sfx.play(Sfx.S.GOB3)
        }
        refresh()
    }

    private fun stonePreview() = PreviewView(a) { c, w, h, _ -> Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(Pal.GOLD, 60)); Px.sprite(c, Sprites.get("raetselstein"), w / 2, h / 2, w * 0.9f) }

    private fun tileRow(views: List<View>) = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        views.forEach { addView(it, LinearLayout.LayoutParams(0, if (it is PreviewView) dp(64f) else ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(3f); rightMargin = dp(3f) }) }
    }

    /** Eine Runenplatte; jede Rune hat Form und Farbe, damit man sie auch ohne Farbsehen unterscheidet. */
    private fun runeTile(rune: Int, on: Boolean, label: String?, onClick: (() -> Unit)? = null) = PreviewView(a) { c, w, h, _ ->
        val p = Paint(); val u = kotlin.math.floor(minOf(w, h) / 11f)
        val x0 = kotlin.math.floor((w - 5 * u) / 2); val y0 = kotlin.math.floor((h - 5 * u) / 2)
        p.color = Color.parseColor("#0D0B09"); c.drawRect(0f, 0f, w, h, p)
        p.color = if (on) Color.parseColor("#4A3E34") else Color.parseColor("#26201B"); c.drawRect(u / 2, u / 2, w - u / 2, h - u / 2, p)
        p.color = if (on) RUNE_COLORS[rune] else Color.parseColor("#4E443B")
        RUNES[rune].forEachIndexed { y, line -> line.forEachIndexed { x, ch -> if (ch == '#') c.drawRect(x0 + x * u, y0 + y * u, x0 + (x + 1) * u, y0 + (y + 1) * u, p) } }
    }.apply {
        contentDescription = label?.let { it + (if (on) tr(", leuchtet", ", lit") else tr(", dunkel", ", dark")) }
        if (onClick != null) { Ui.pressFeedback(this); setOnClickListener { onClick() } }
    }

    fun openTrinkets() { creatureTab = 5; creatures() }

    fun creatures() {
        open(Dock.CREATURES) { s ->
            s.header(Icon.CREATURE, tr("Kreaturen", "Creatures"), tr("${g.troopCount()}/${g.troopCap()} Kreaturen · ${g.food.toInt()} ${g.faction.food}", "${g.troopCount()}/${g.troopCap()} creatures · ${g.food.toInt()} ${g.faction.food}"))
            // Reiter erscheinen erst, wenn es dort etwas zu tun gibt.
            val tabs = listOf(
                0 to tr("Truppe", "Troops"), 2 to tr("Ausbilden", "Train"),
                1 to tr("Fusion", "Fusion"), 3 to tr("Reittiere", "Mounts"), 4 to tr("Ausbau", "Upgrades"), 5 to tr("Artefakte", "Artefacts"), 6 to tr("Kleider", "Wardrobe"),
            ).filter { (k, _) -> k == creatureTab || when (k) {
                1 -> g.settlementLevel >= 2 || g.roomTiles(RoomType.ALTAR) > 0 || g.designs.isNotEmpty()
                3 -> g.mounts.isNotEmpty() || g.roomTiles(RoomType.REITTIERHORT) > 0
                4 -> g.waveIndex >= 1
                5 -> g.trinketTraderHere || g.creatures.any { it.trinket != null }
                6 -> g.waveIndex >= 2
                else -> true
            } }
            s.setTabs(tabs.map { it.second }, tabs.indexOfFirst { it.first == creatureTab }) { creatureTab = tabs[it].first; refresh(); s.scrollToTop() }
            when (creatureTab) {
                0 -> creatureList(s)
                1 -> fusionHub(s)
                2 -> brood(s)
                3 -> mountSection(s)
                4 -> upgrades(s)
                5 -> trinketSection(s)
                else -> wardrobe(s)
            }
        }
    }

    /** Alles, was verschmilzt, an einem Ort: Labor (zwei Urwesen), Einheiten verschmelzen, Dämonen-Aspekte, Ritual. */
    fun openFusion() { creatureTab = 1; creatures() }

    private fun fusionHub(s: Sheet) {
        val altar = g.roomWorks(RoomType.ALTAR)
        if (!altar) {
            val hall = g.has(de.taymaerz.abyssal.core.Tech.STOLLENBAU)
            s.add(Ui.card(a, iconPreview(Icon.FUSION, null, Pal.EMBER), tr("Erst ein Fusionsaltar", "First a fusion altar"),
                if (hall) tr("Male unter Bauen → Räume einen Fusionsaltar (mind. $MIN_ROOM_TILES Felder). Bis dahin kannst du im Labor schon Kreaturen entwerfen.",
                    "Paint a fusion altar under Build → Rooms (at least $MIN_ROOM_TILES tiles). Until then you can already design creatures in the lab.")
                else tr("Der Fusionsaltar braucht die Halle: erforsche zuerst Stollenbau. Entwerfen kannst du im Labor schon jetzt.",
                    "The fusion altar needs the Hall: research Tunnelling first. You can already design in the lab now."),
                state = stateChip(if (hall) tr("Räume", "rooms") else tr("Forschung", "research"), Pal.GOLD)) {
                if (hall) build(1) else a.sheet?.close()
            })
        }
        // 1. Zwei Urwesen zu einer neuen Kreatur, Körperteil für Körperteil
        s.section(tr("Kreaturenlabor: zwei Urwesen verschmelzen", "Creature lab: fuse two primal beasts"))
        s.para(tr("Wähle zwei von ${Species.entries.size} Urwesen und für jedes Körperteil, von welchem es stammt – Kopf vom Bären, Arme vom Kraken, Flügel von der Fledermaus. Bis zu ${CreatureDesign.MAX_DESIGNS} Entwürfe, ausbrüten am Fusionsaltar.",
            "Pick two of ${Species.entries.size} primal beasts and choose for every body part where it comes from – head of the bear, arms of the kraken, wings of the bat. Up to ${CreatureDesign.MAX_DESIGNS} designs, hatched at the fusion altar."), Pal.DIM, 12f)
        s.add(Ui.button(a, if (g.designs.isEmpty()) tr("Labor öffnen: erste Kreatur basteln", "Open the lab: craft your first creature") else tr("Labor öffnen (${g.designs.size}/${CreatureDesign.MAX_DESIGNS} Entwürfe)", "Open the lab (${g.designs.size}/${CreatureDesign.MAX_DESIGNS} designs)")) { creatureLab() }, 4f)
        for (d in g.designs) {
            s.add(Ui.card(a, craftedPreview(d), d.name, craftSummary(d), costs(essence = d.essenceCost, food = d.foodCost),
                state = stateChip(tr("Ausbrüten", "Hatch"), if (altar) Pal.GOLD else Pal.MUTED), enabled = altar) { act(g.hatchDesign(d), tr("${d.name} erwacht.", "${d.name} awakens.")) })
        }
        // 2. Zwei fertige Einheiten zu einer
        s.section(tr("Einheiten verschmelzen", "Combine units"))
        s.para(tr("Zwei bereite Einheiten werden zu einer, stärker als jede Hälfte (25 Essenz). Wähle die erste:", "Two ready units become one, stronger than either half (25 essence). Pick the first:"), Pal.DIM, 12f)
        val ready = g.creatures.filter { it.available && !it.isHerald && it.hybrid == null }
        if (ready.size < 2) s.para(tr("Dafür brauchst du zwei bereite Einheiten.", "You need two ready units for that."), Pal.MUTED, 12f)
        else s.add(unitStrip(ready) { c -> if (altar) fusion(c) else a.toast(tr("Erst einen Fusionsaltar bauen.", "Build a fusion altar first.")) })
        // 3. Dämonen-Aspekte
        s.section(tr("Dämonen-Aspekte", "Demonic aspects"))
        s.para(tr("Kopf, Arme, Rücken: Jeder Aspekt macht stärker und instabiler. Über der Bindung deines Kults (${g.binding}) droht Chaos. Wähle eine Kreatur:",
            "Head, arms, back: every aspect makes it stronger and less stable. Above your cult's binding (${g.binding}) chaos looms. Pick a creature:"), Pal.DIM, 12f)
        val fusable = g.creatures.filter { it.available && !it.isHerald }
        if (fusable.isEmpty()) s.para(tr("Keine bereite Kreatur.", "No ready creature."), Pal.MUTED, 12f)
        else s.add(unitStrip(fusable) { c -> if (altar) fusion(c) else a.toast(tr("Erst einen Fusionsaltar bauen.", "Build a fusion altar first.")) })
        // 4. Ritual
        s.section(tr("Ritual der Legenden", "Rite of Legends"))
        s.para(tr("Opfere eine verschmolzene Einheit und wecke Einhorn, Dschinn, Phönix oder Leviathan.", "Sacrifice a combined unit and wake the Unicorn, Genie, Phoenix or Leviathan."), Pal.DIM, 12f)
        s.add(Ui.button(a, tr("Sagenhafte Wesen", "Legendary Beings"), primary = false, enabled = altar) { legends() }, 8f)
    }

    /** Eine waagerechte Reihe antippbarer Kreaturen. */
    private fun unitStrip(list: List<Creature>, pick: (Creature) -> Unit): View {
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in list.take(40)) {
            val cell = Ui.column(a).apply { gravity = Gravity.CENTER_HORIZONTAL; isClickable = true; setOnClickListener { pick(c) } }
            cell.addView(LinearLayoutFrame(creaturePreview(c)), LinearLayout.LayoutParams(dp(64f), dp(64f)))
            cell.addView(Ui.text(a, c.name, 10.5f, Pal.TEXT).apply { gravity = Gravity.CENTER; maxLines = 2 }, LinearLayout.LayoutParams(dp(72f), ViewGroup.LayoutParams.WRAP_CONTENT))
            row.addView(cell, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6f) })
        }
        return android.widget.HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun stateLabel(c: Creature): Pair<String, Int> = when (c.state) {
        CreatureState.AKTIV -> (if (c.held) tr("in der Hand", "in hand") else tr("bereit", "ready")) to Pal.GOOD
        CreatureState.FUSION -> tr("Fusion ${c.timer.toInt()} s", "fusing ${c.timer.toInt()} s") to Pal.VIOLET
        CreatureState.VERWUNDET -> tr("verwundet", "wounded") to Pal.DANGER
        CreatureState.EXPEDITION -> tr("auf Expedition", "on expedition") to Pal.BLUE
    }

    /** Sammelpunkt und Verhalten der ganzen Truppe. */
    private fun rallySection(s: Sheet) {
        s.section(tr("Aufstellung", "Deployment"))
        s.add(Ui.card(a, iconPreview(Icon.SHIELD), tr("Sammelpunkt", "Rally point"),
            tr("Hier wartet deine Truppe zwischen den Wellen. Am besten hinter Mauern und Fallen.", "Your troops wait here between waves. Best behind walls and traps."),
            state = if (g.rally >= 0) stateChip(tr("gesetzt", "set"), Pal.GOOD) else null) {
            pick(Mode.Rally, tr("Tippe auf ein Bodenfeld in deinem Berg.", "Tap a floor tile in your mountain."))
        })
        s.add(Ui.segmented(a, listOf(tr("Entgegenlaufen", "Charge"), tr("Stellung halten", "Hold the line")), if (g.holdLine) 1 else 0) { g.holdLine = it == 1; if (Coop.guest) Coop.send(Coop.hold(g.holdLine)); refresh() })
        s.para(if (g.holdLine) tr("Sie warten, bis der Feind nah ist. So arbeiten erst Fallen und Türme.", "They wait until the enemy is close, so traps and towers go first.")
            else tr("Sie laufen dem Feind entgegen, sobald er den Berg betritt.", "They run to meet the enemy as soon as it enters the mountain."), Pal.MUTED, 12f)
    }

    /** Bataillone: Stärke, Formation, Fähigkeiten zum Auslösen und der Automatik-Schalter. */
    private fun battalionSection(s: Sheet) {
        if (g.battalions.isEmpty()) {
            s.para(tr("Ab ${Battalion.MIN} Einheiten des gleichen Typs bildet sich ein Bataillon, mit ${Battalion.MAX} ist es voll.",
                "From ${Battalion.MIN} units of the same kind a battalion forms; with ${Battalion.MAX} it is full."), Pal.MUTED, 12f)
            return
        }
        s.section(tr("Bataillone", "Battalions"))
        for (b in g.battalions) {
            val banner = g.bannerOf(b)
            s.add(Ui.card(a, banner?.let { creaturePreview(it) } ?: bodyPreview(b.body), b.name,
                tr("${b.size}/${Battalion.MAX} · ${b.role.label} · ${b.kills} Helden erschlagen\nFormation: −${((1f - b.guard) * 100).toInt()} % Schaden, +${((b.might - 1f) * 100).toInt()} % Wucht",
                    "${b.size}/${Battalion.MAX} · ${b.role.label} · ${b.kills} heroes slain\nFormation: −${((1f - b.guard) * 100).toInt()} % damage taken, +${((b.might - 1f) * 100).toInt()} % force"),
                state = stateChip(if (b.auto) tr("Auto", "auto") else tr("Hand", "manual"), if (b.auto) Pal.GOOD else Pal.MUTED, fill = b.auto), sound = false) {
                b.auto = !b.auto; refresh()
            })
            s.add(Ui.segmented(a, Duty.entries.map { it.label }, b.duty.ordinal) { b.duty = Duty.entries[it]; g.assignMounts(); refresh() })
            s.para(b.duty.info + g.mounts.count { m -> m.rider in b.members }.let { n -> if (n > 0) tr(" Beritten: $n von ${b.size}.", " Mounted: $n of ${b.size}.") else "" }, Pal.DIM, 12f)
            val forms = de.taymaerz.abyssal.core.Formation.known(b.body)
            s.para(tr("Formation: ${b.formation.nameFor(b.body.faction)}", "Formation: ${b.formation.nameFor(b.body.faction)}") + (if (b.autoFormation) tr(" (selbst gewählt)", " (chosen by them)") else "") + "\n" + b.formation.info, Pal.TEXT, 12f)
            for ((n, part) in (listOf<de.taymaerz.abyssal.core.Formation?>(null) + forms).chunked(3).withIndex()) {
                val on = part.indexOfFirst { if (it == null) b.autoFormation else !b.autoFormation && it == b.formation }
                s.add(Ui.segmented(a, part.map { it?.nameFor(b.body.faction) ?: tr("Auto", "Auto") }, on) { i ->
                    val f = part[i]
                    b.autoFormation = f == null; if (f != null) b.formation = f
                    refresh()
                }, if (n == 0) 4f else 2f)
            }
            if (de.taymaerz.abyssal.core.Spears.of(b.body) > 0) s.para(tr("Wurfspeere: ${de.taymaerz.abyssal.core.Spears.of(b.body)} je Kopf und Welle, danach Nahkampf.", "Throwing spears: ${de.taymaerz.abyssal.core.Spears.of(b.body)} each per wave, then melee."), Pal.DIM, 12f)
            val row = Ui.column(a)
            for (ab in b.body.drills) {
                val has = ab in b.abilities
                val cd = (b.cooldowns[ab] ?: 0f).toInt()
                val label = when {
                    !has -> tr("${ab.label} (ab ${b.sizeFor(ab)})", "${ab.label} (from ${b.sizeFor(ab)})")
                    b.isActive(ab) -> tr("${ab.label} – wirkt", "${ab.label} – active")
                    cd > 0 -> "${ab.label} – $cd s"
                    else -> ab.label
                }
                row.addView(Ui.button(a, label, primary = has && cd <= 0, enabled = has && b.ready(ab)) {
                    act(g.useBattalionAbility(b, ab), ab.info)
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4f) })
            }
            s.add(row)
        }
    }

    /** Bewohner der Biome, die gerade im Berg leben, und gezähmte Tiere. */
    private fun dwellerSection(s: Sheet) {
        val alive = g.wilds.filter { it.alive }
        if (alive.isEmpty() && g.pets.isEmpty()) return
        s.section(tr("Bewohner und Gefährten", "Dwellers and companions"))
        s.para(tr("Bestiarium: ${g.dwellersMet.size} von ${de.taymaerz.abyssal.core.Dwellers.all.size} Bewohnern gesehen.", "Bestiary: ${g.dwellersMet.size} of ${de.taymaerz.abyssal.core.Dwellers.all.size} dwellers seen."), Pal.MUTED, 12f)
        for (w in alive) {
            val k = w.kind
            val what = when (k.nature) {
                de.taymaerz.abyssal.core.Nature.SAMMLER -> tr("+${k.amount} ${k.yield.label} je Tag", "+${k.amount} ${k.yield.label} per day")
                de.taymaerz.abyssal.core.Nature.ZAHM -> if (w.tame) tr("gezähmt: +${k.amount * 2} ${k.yield.label} je Tag, beißt Helden", "tamed: +${k.amount * 2} ${k.yield.label} per day, bites heroes")
                    else tr("zähmen für ${de.taymaerz.abyssal.core.Dwellers.TAME_FOOD.toInt()} Nahrung", "tame for ${de.taymaerz.abyssal.core.Dwellers.TAME_FOOD.toInt()} food")
                de.taymaerz.abyssal.core.Nature.SCHEU -> tr("studieren: +${k.amount} ${k.yield.label}", "study: +${k.amount} ${k.yield.label}")
                de.taymaerz.abyssal.core.Nature.FEIND -> tr("Leben ${w.hp.toInt()}/${k.hp.toInt()} · Beute ${k.amount} ${k.yield.label}", "health ${w.hp.toInt()}/${k.hp.toInt()} · spoils ${k.amount} ${k.yield.label}")
            }
            val btn = when {
                k.nature == de.taymaerz.abyssal.core.Nature.ZAHM && !w.tame -> Ui.button(a, tr("Zähmen", "Tame")) { act(g.tameWild(w), tr("${k.label} ist gezähmt.", "${k.label} is tamed.")) }
                k.nature == de.taymaerz.abyssal.core.Nature.SCHEU -> Ui.button(a, tr("Studieren", "Study")) { act(g.studyWild(w), tr("Studiert.", "Studied.")) }
                else -> null
            }
            s.add(Ui.card(a, creaturePreview(Creature(0, k.look).also { pr.spriteOverride[it] = dwellerSpriteName(k) }), k.label, "${k.biome.label} · ${k.nature.label}\n${k.info}\n$what", state = btn, onClick = null))
        }
        for (p in g.pets) s.add(Ui.card(a, portrait(animalSpriteName(p)), p.label, tr("Gefährte · ${p.perk}", "Companion · ${p.perk}"),
            state = stateChip(tr("Gefährte", "companion"), Pal.GOLD, fill = true), onClick = null))
    }

    private var openTroop: String? = null

    /** Was eine Einheit kann: ihre mythischen Kräfte, kurz. */
    private fun powerLine(b: Body) = b.powers.joinToString(" · ") { it.label }
    private fun powerRules(b: Body) = b.powers.joinToString("\n") { "${it.label}: ${it.rule}" }

    /** Grundgarnison: erst Wachen an jeden Eingang, dann darf der Rest angreifen. */
    private fun garrisonSection(s: Sheet) {
        val doors = g.entrances().size; val need = g.garrisonNeed(); val now = g.sentries().size
        val free = (g.creatures.count { it.available && !it.isHerald && !it.allied } - need).coerceAtLeast(0)
        s.section(tr("Grundgarnison · $now/$need", "Base garrison · $now/$need"))
        s.add(Ui.segmented(a, (0..Garrison.MAX).map { "$it" }, g.sentriesPerGate) { g.sentriesPerGate = it; g.postSentries(); refresh() })
        s.para(if (need == 0) tr("Niemand bewacht die Eingänge. Alle dürfen angreifen.", "Nobody guards the entrances. Everyone may attack.")
            else tr("Wachen je Eingang ($doors). Sie bleiben, auch wenn du angreifst. Für einen Feldzug frei: $free.", "Guards per entrance ($doors). They stay even when you attack. Free for a campaign: $free."),
            if (now < need) Pal.EMBER else Pal.DIM, 12.5f)
    }

    private fun creatureList(s: Sheet) {
        garrisonSection(s)
        val altar = g.roomWorks(RoomType.ALTAR)
        s.section(tr("Deine Truppe · ${g.creatures.size}", "Your troops · ${g.creatures.size}"), open = true)
        if (g.creatures.none { !it.isHerald }) s.add(Ui.card(a, iconPreview(Icon.EGG), tr("Noch niemand da", "Nobody here yet"), tr("Bilde deine ersten Kreaturen aus.", "Train your first creatures."), highlighted = true) { creatureTab = 2; refresh(); s.scrollToTop() })
        // Gleiche stehen zusammen: eine Zeile je Art, ein Tipp zeigt die Einzelnen.
        for ((key, list) in g.creatures.groupBy { if (it.isHerald || it.craft != null || it.hybrid != null) "#${it.id}" else it.body.name }) {
            val c = list.first()
            if (list.size == 1) { troopCard(s, c, altar); continue }
            val ready = list.count { it.available }; val posted = list.count { it.sentry >= 0 }
            s.add(Ui.card(a, bodyPreview(c.body), "${list.size}× ${c.body.label}", powerLine(c.body) + "\n" + tr("$ready bereit", "$ready ready") + (if (posted > 0) tr(" · $posted auf Wache", " · $posted on guard") else ""),
                state = stateChip(if (openTroop == key) "–" else "+", Pal.GOLD), highlighted = openTroop == key) { openTroop = if (openTroop == key) null else key; refresh() })
            if (openTroop == key) { s.para(powerRules(c.body), Pal.TEXT, 12.5f); for (one in list) troopCard(s, one, altar) }
        }
        labSection(s)
        rallySection(s)
        battalionSection(s)
        dwellerSection(s)
        conversionSection(s, altar)
    }

    private fun troopCard(s: Sheet, c: Creature, altar: Boolean) {
            val (st, col) = stateLabel(c)
            val desc = buildString {
                if (c.body.powers.isNotEmpty()) append(powerLine(c.body) + "\n")
                if (c.sentry >= 0) append(tr("Auf Wache am Eingang\n", "On guard at the entrance\n"))
                append(tr("${c.body.stats.role.label} · ${c.damageType.label} · Rüstung ${c.armor.label}", "${c.body.stats.role.label} · ${c.damageType.label} · armour ${c.armor.label}"))
                c.mount?.let { append(tr("\nReitet: ${it.label} (${it.trait.info})", "\nRides: ${it.label} (${it.trait.info})")) }
                c.trinket?.let { append(tr("\nArtefakt: ${it.label}", "\nArtefact: ${it.label}")) }
                listOfNotNull(c.arms, c.mail).takeIf { it.isNotEmpty() }?.let { w -> append(tr("\nTrägt: ", "\nWears: ") + w.joinToString(", ") { it.label }) }
                if (!c.isHerald) append(tr("\nZufriedenheit: ${c.mind.cheer.toInt()} von 100", "\nContentment: ${c.mind.cheer.toInt()} of 100") + (if (c.mind.cheer < 30f) tr(" – murrt", " – grumbling") else "") + (if (c.mind.drunk > 0f) tr(" · betrunken", " · drunk") else "") + (if (c.mind.rage > 0f) tr(" · Blutrage", " · blood rage") else ""))
                c.trait?.let { append(tr("\nMerkmal: ${it.label}", "\nTrait: ${it.label}")) }
                append(tr("\nLeben ${c.hp.toInt()}/${c.maxHp.toInt()} · Angriff ${c.attack.toInt()} · Instabilität ${c.instability}/${g.binding}", "\nHealth ${c.hp.toInt()}/${c.maxHp.toInt()} · attack ${c.attack.toInt()} · instability ${c.instability}/${g.binding}"))
                if (c.isHerald) append(tr("\nVorbote Stufe ${g.herald.level}", "\nHerald level ${g.herald.level}") + g.herald.abilities.joinToString("") { " · ${it.label}" })
            }
            // Der Altar öffnet auch die Einheiten-Verschmelzung – Aspekte dürfen schon voll sein.
            val canFuse = altar && c.available && !c.isHerald
            s.add(Ui.card(a, creaturePreview(c), c.name, desc, state = stateChip(st, col), highlighted = canFuse && g.objectiveIndex == 9) {
                if (canFuse) fusion(c)
                else if (c.available) { a.sheet?.close(); a.gameView.focus(c.x, c.y) }
                else a.toast(tr("${c.body.label} ist gerade $st.", "${c.body.label} is $st right now."))
            })
    }

    private fun conversionSection(s: Sheet, altar: Boolean) {
        if (!g.converterPulpit() && !g.has(BuildingType.KANZEL.requires!!) && !altar) return
        s.section(tr("Bekehrung", "Conversion"))
        if (!g.converterPulpit()) {
            s.para(tr("Eine Bekehrungskanzel (${BuildingType.KANZEL.basalt} Basalt, ${BuildingType.KANZEL.gold} Gold, Forschung ${BuildingType.KANZEL.requires?.label}) wirbt Bekehrer an. Sie überreden Helden unter ${(Balance.CONVERT_PERCENT * 100).toInt()} % Leben: Die laufen über und kämpfen für die Höhle.",
                "A conversion pulpit (${BuildingType.KANZEL.basalt} basalt, ${BuildingType.KANZEL.gold} gold, research ${BuildingType.KANZEL.requires?.label}) recruits converters. They persuade heroes below ${(Balance.CONVERT_PERCENT * 100).toInt()} % health: they defect and fight for the cave."), Pal.DIM, 12f)
        } else {
            val ready = g.converters() < Balance.MAX_CONVERTERS && g.essence >= Balance.CONVERTER_ESSENCE && g.gold >= Balance.CONVERTER_GOLD
            s.para(tr("Bekehrer ${g.converters()}/${Balance.MAX_CONVERTERS} · Helden unter ${(Balance.CONVERT_PERCENT * 100).toInt()} % Leben wechseln die Seiten.",
                "Converters ${g.converters()}/${Balance.MAX_CONVERTERS} · heroes below ${(Balance.CONVERT_PERCENT * 100).toInt()} % health switch sides."), Pal.DIM, 12f)
            s.add(Ui.card(
                a, bodyPreview(Body.BEKEHRER), Body.BEKEHRER.label,
                tr("${Body.BEKEHRER.info}\nAnwerben: ${Balance.CONVERTER_ESSENCE.toInt()} Essenz, ${Balance.CONVERTER_GOLD.toInt()} Gold",
                    "${Body.BEKEHRER.info}\nRecruit: ${Balance.CONVERTER_ESSENCE.toInt()} essence, ${Balance.CONVERTER_GOLD.toInt()} gold"),
                state = stateChip(if (ready) tr("anwerben", "recruit") else tr("nicht möglich", "not possible"), if (ready) Pal.GOLD else Pal.MUTED),
                highlighted = ready,
            ) { act(g.recruitConverter(), tr("Bekehrer angeworben.", "Converter recruited.")) })
        }

        if (altar) {
            s.section(tr("Ritual der Legenden", "Rite of Legends"))
            s.para(tr("Vier sagenhafte Wesen warten am Altar: Einhorn, Dschinn, Phönix und Leviathan. Sie kosten eine verschmolzene Einheit als Opfer.",
                "Four legendary beings wait at the altar: Unicorn, Genie, Phoenix and Leviathan. They cost a fused unit as an offering."), Pal.DIM, 12f)
            s.add(Ui.button(a, tr("Sagenhafte Wesen", "Legendary Beings"), primary = false) { legends() }, 8f)
        }
    }

    /** Ritual der Legenden: ein Opfer am Altar weckt ein sagenhaftes Wesen. */
    private fun legends() {
        open(Dock.CREATURES) { s ->
            s.header(Icon.FUSION, tr("Sagenhafte Wesen", "Legendary Beings"), tr("Ritual am Fusionsaltar", "Rite at the fusion altar"))
            s.para(tr("Vier uralte Wesen lassen sich am Altar wecken. Jedes verlangt eine geopferte, verschmolzene Einheit, Essenz, Gold und einen Vorboten auf der genannten Stufe. Eines davon reicht: Sie werden nicht ausgebrütet und können nicht verschmolzen werden.",
                "Four ancient beings can be woken at the altar. Each demands a sacrificed fused unit, essence, gold and a herald at the named level. One of each is enough: they do not hatch and cannot be combined."), Pal.DIM, 12.5f)
            val offerings = g.creatures.count { it.hybrid != null && !it.isHerald }
            if (offerings == 0) s.para(tr("Du hast noch keine verschmolzene Einheit zum Opfern. Verschmelze am Altar zuerst zwei Einheiten.",
                "You have no fused unit to offer yet. First combine two units at the altar."), Pal.EMBER)
            for (l in Legend.entries) {
                val dwells = g.creatures.any { it.body == l.body && it.state != CreatureState.VERWUNDET }
                val missing = g.legendReady(l)
                val st = l.body.stats
                val desc = tr("${l.info}\n${st.role.label} · Leben ${st.hp.toInt()} · Angriff ${st.attack.toInt()} · ${st.damageType.label} · ${st.armor.label}\nRitual: ${l.essence.toInt()} Essenz, ${l.gold.toInt()} Gold, Vorbote Stufe ${l.heraldLevel}",
                    "${l.info}\n${st.role.label} · health ${st.hp.toInt()} · attack ${st.attack.toInt()} · ${st.damageType.label} · ${st.armor.label}\nRite: ${l.essence.toInt()} essence, ${l.gold.toInt()} gold, herald level ${l.heraldLevel}")
                s.add(Ui.card(
                    a, bodyPreview(l.body), l.label, desc,
                    state = stateChip(
                        if (dwells) tr("weilt hier", "dwells here") else if (missing == null) tr("bereit", "ready") else tr("nicht bereit", "not ready"),
                        if (dwells) Pal.MUTED else if (missing == null) Pal.GOLD else Pal.DIM,
                    ),
                    highlighted = missing == null && !dwells,
                ) {
                    when {
                        dwells -> a.toast(tr("${l.label} ist bereits in der Halle.", "${l.label} is already in the hall."))
                        missing != null -> a.toast(missing)
                        else -> legendSacrifice(l)
                    }
                })
            }
            s.add(buttons(Ui.button(a, tr("Zurück", "Back"), primary = false) { creatures() }), 10f)
        }
    }

    private fun legendSacrifice(l: Legend) {
        open(Dock.CREATURES) { s ->
            s.header(Icon.FUSION, tr("Opfer für ${l.label}", "Offering for ${l.label}"), tr("Eine verschmolzene Einheit", "A fused unit"))
            val offerings = g.creatures.filter { it.hybrid != null && it.available && !it.isHerald }
            if (offerings.isEmpty()) s.para(tr("Keine verschmolzene Einheit ist bereit.", "No fused unit is ready."), Pal.EMBER)
            for (c in offerings) {
                s.add(Ui.card(
                    a, creaturePreview(c), c.name,
                    tr("Leben ${c.hp.toInt()}/${c.maxHp.toInt()} · Angriff ${c.attack.toInt()} · ${c.damageType.label}",
                        "Health ${c.hp.toInt()}/${c.maxHp.toInt()} · attack ${c.attack.toInt()} · ${c.damageType.label}"),
                    state = stateChip(tr("opfern", "offer"), Pal.DANGER),
                ) { act(g.bindLegend(l, c), tr("${l.label} erwacht.", "${l.label} awakens."), close = true) })
            }
            s.add(buttons(Ui.button(a, tr("Zurück", "Back"), primary = false) { legends() }), 10f)
        }
    }

    /** Reittierhort: die fünf Tiere des Volks, wie viele es gibt und wer sie reitet. */
    private fun trinketPreview(t: de.taymaerz.abyssal.core.Trinket) = PreviewView(a) { c, w, h, _ ->
        Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(t.color, 70)); val z = w * 0.62f
        c.drawBitmap(Sprites.fine(Sprites.get(trinketSpriteName(t))), null, android.graphics.RectF((w - z) / 2, (h - z) / 2, (w + z) / 2, (h + z) / 2), android.graphics.Paint().apply { isFilterBitmap = false })
    }

    /** Wer das nächste gekaufte oder weitergereichte Artefakt bekommt (Nummer der Kreatur). */
    private var trinketFor = -1

    private fun trinketSection(s: Sheet) {
        s.para(tr("Artefakte trägt man am Leib, und jedes tut etwas Absurdes. Fällt der Träger, liegt es am Boden, und die nächste Einheit hebt es auf – auch ein Gegner. Je Einheit eines. (Relikte weiht man, Kleinode liegen in der Markthalle.)",
            "Artefacts are worn, and each does something absurd. When the bearer falls it lies on the ground and the next unit picks it up – even a foe. One per unit. (Relics are consecrated, curios lie in the Trade Hall.)"))
        val units = g.creatures.filter { it.available && !it.allied }
        val to = units.firstOrNull { it.id == trinketFor } ?: units.firstOrNull { it.trinket == null }
        s.section(tr("Artefaktehändler", "Artefact Trader"))
        if (Coop.guest) s.para(tr("Mit dem Händler verhandelt nur der Gastgeber.", "Only the host deals with the trader."), Pal.MUTED, 12.5f)
        else if (!g.trinketTraderHere) s.para(tr("Er zieht durch die Stollen und kommt jeden dritten Tag vorbei.", "He wanders the tunnels and drops by every third day."), Pal.MUTED, 12.5f)
        else {
            s.para(tr("Er steht bis morgen neben dem Herzstein. ${g.gold.toInt()} Gold in der Kasse.", "He stands beside the Heartstone until tomorrow. ${g.gold.toInt()} gold in the coffers."), Pal.DIM, 12.5f)
            for (t in g.trinketOffers.toList()) s.add(Ui.card(a, trinketPreview(t), t.label, t.info + (to?.let { tr("\nFür: ${it.name}", "\nFor: ${it.name}") } ?: ""), costs(gold = t.price),
                enabled = to != null && g.gold >= t.price) { to?.let { act(g.buyTrinket(t, it), tr("${it.name} trägt: ${t.label}", "${it.name} wears: ${t.label}")) } })
        }
        if (Coop.guest) return
        val worn = units.filter { it.trinket != null }
        if (worn.isNotEmpty()) s.section(tr("Getragen", "Worn"))
        for (c in worn) {
            val t = c.trinket!!
            s.add(Ui.card(a, trinketPreview(t), t.label, tr("Träger: ${c.name}\n${t.info}", "Bearer: ${c.name}\n${t.info}"), onClick = null))
            if (to != null && to !== c) s.add(Ui.button(a, tr("An ${to.name} geben", "Give to ${to.name}"), primary = false) { act(g.passTrinket(c, to), tr("Weitergereicht.", "Handed over.")) })
            if (g.trinketTraderHere) s.add(Ui.button(a, tr("Verkaufen: +${(t.price * de.taymaerz.abyssal.core.TrinketTrader.SELL).toInt()} Gold", "Sell: +${(t.price * de.taymaerz.abyssal.core.TrinketTrader.SELL).toInt()} gold"), primary = false) { act(g.sellTrinket(c), tr("Verkauft.", "Sold.")) })
        }
        s.section(tr("Wer bekommt das nächste?", "Who gets the next one?"))
        for (c in units) s.add(Ui.card(a, creaturePreview(c), c.name, c.trinket?.let { tr("Trägt ${it.label} (wird getauscht)", "Wears ${it.label} (will be swapped)") } ?: tr("Hat noch keines", "Has none yet"),
            state = if (c === to) stateChip(tr("gewählt", "chosen"), Pal.GOLD, fill = true) else null, highlighted = c === to) { trinketFor = c.id; refresh() })
    }

    private fun mountSection(s: Sheet) {
        s.section(tr("Reittierhort", "Mount Brood"))
        val cap = g.mountCap()
        s.para(tr("Der Hort brütet zufällig eines von fünf Tieren deines Volks (${Mounts.FOOD.toInt()} Nahrung, ${Mounts.GOLD.toInt()} Gold, ${Mounts.HATCH_SECONDS.toInt()} s). Je drei Felder ein Platz. Es sitzen von selbst auf: Helden, dann Angriffs-, dann Verteidigungs-Bataillone, dann alle übrigen.",
            "The brood randomly breeds one of five beasts of your people (${Mounts.FOOD.toInt()} food, ${Mounts.GOLD.toInt()} gold, ${Mounts.HATCH_SECONDS.toInt()} s). One place per three tiles. Riders mount up by themselves: heroes, then attack, then defence battalions, then everyone else."), Pal.DIM, 12f)
        val block = g.mountBroodBlock()
        s.para(tr("Reittiere ${g.mounts.size}/$cap · ", "Mounts ${g.mounts.size}/$cap · ") + (block ?: tr("es brütet.", "breeding.")), if (block == null) Pal.GOOD else Pal.EMBER, 12.5f)
        val names = g.creatures.associateBy { it.id }
        for (k in Mounts.of(g.faction)) {
            val own = g.mounts.filter { it.kind === k }
            val riders = own.mapNotNull { names[it.rider]?.name }
            s.add(Ui.card(a, PreviewView(a) { c, w, h, _ -> val b = Sprites.get(mountSpriteName(k)); val z = w * 0.86f
                c.drawBitmap(Sprites.fine(b), null, android.graphics.RectF((w - z) / 2, (h - z) / 2, (w + z) / 2, (h + z) / 2), android.graphics.Paint().apply { isFilterBitmap = false }) },
                k.label, "${k.trait.label}: ${k.trait.info}" + (if (riders.isEmpty()) "" else tr("\nReiter: ", "\nRiders: ") + riders.joinToString(", ")),
                state = if (own.isEmpty()) null else stateChip("${own.size}×", Pal.GOLD, fill = true), onClick = null))
        }
    }

    private var broodSeen = ""
    private fun broodState() = g.clutches.joinToString { "${it.id}" } + "|" + g.trainQueue.size + "|" + g.nests()

    /** Ausbilden: Nahrung und Gold nach Balancepunkten zahlen, dann liegt ein Ei (Baby, Grab, Kokon …) in der Brutkammer. */
    private fun brood(s: Sheet) {
        broodSeen = broodState()
        val kind = ClutchKind.of(g.faction); val nests = g.nests()
        if (nests == 0) s.add(Ui.card(a, roomPreview(RoomType.BRUT), tr("Erst eine Brutkammer", "First a brood chamber"), tr("Mindestens $MIN_ROOM_TILES Felder. Tippen zum Bauen.", "At least $MIN_ROOM_TILES tiles. Tap to build."), highlighted = true) { build(1) })
        else {
            s.para(tr("Nester ${g.clutches.size}/$nests · Platz ${g.troopCount()}/${g.troopCap()}", "Nests ${g.clutches.size}/$nests · room ${g.troopCount()}/${g.troopCap()}") +
                (if (g.trainQueue.isNotEmpty()) tr(" · vorgemerkt: ", " · queued: ") + g.trainQueue.joinToString { it.label } else ""), Pal.GOLD, 13f)
            for (k in g.clutches) {
                val box = Ui.column(a).apply { background = Ui.panelBg(a, 12f); setPadding(dp(12f), dp(8f), dp(12f), dp(10f)) }
                box.addView(liveText({ "${k.kind.label}: ${k.body.label} · ${k.left.toInt().coerceAtLeast(0)} s" }, 13.5f, Pal.TEXT, bold = true))
                box.addView(liveBar({ k.progress }, Pal.GOLD, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(6f) })
                s.add(box, 4f)
            }
            if (g.trainQueue.isNotEmpty()) s.add(Ui.button(a, tr("Vormerkungen streichen", "Clear the queue"), primary = false) { g.trainQueue.clear(); refresh() }, 4f)
            s.add(Ui.segmented(a, listOf(tr("Nachschub von selbst", "Automatic reinforcements"), tr("Nur auf Befehl", "On command only")), if (g.autoTrain) 0 else 1) { g.autoTrain = it == 0; refresh() }, 6f)
            if (g.autoTrain) s.para(tr("Freie Nester füllt: ${g.broodBody.label}. Halte eine Karte gedrückt, um das zu ändern.", "Free nests are filled with: ${g.broodBody.label}. Press and hold a card to change it."), Pal.MUTED, 12f)
            s.para(tr("Helden zertreten, was in der Brutkammer liegt. Schütze sie!", "Heroes trample whatever lies in the brood chamber. Protect it!"), Pal.MUTED, 12f)
        }
        var hidden = 0
        for (b in g.roster()) {
            val unlocked = g.unitUnlocked(b)
            if (!unlocked && !showSecrets) { hidden++; continue }
            val st = b.stats; val bp = de.taymaerz.abyssal.core.BalancePoints
            s.add(Ui.card(a, bodyPreview(b), b.label, powerRules(b) + "\n" + b.info + "\n" + tr("${st.role.label} · Leben ${st.hp.toInt()} · Angriff ${st.attack.toInt()} · ${st.damageType.label} · ${bp.of(b).toInt()} BP · ${bp.hatchSeconds(b).toInt()} s",
                "${st.role.label} · health ${st.hp.toInt()} · attack ${st.attack.toInt()} · ${st.damageType.label} · ${bp.of(b).toInt()} BP · ${bp.hatchSeconds(b).toInt()} s") +
                if (unlocked) "" else tr("\nForschung ${b.requires?.label ?: "—"} · Gebäude ${b.needsBuilding?.label ?: "—"}", "\nResearch ${b.requires?.label ?: "—"} · building ${b.needsBuilding?.label ?: "—"}"),
                costs(food = bp.hatchFood(b).toInt(), gold = bp.hatchGold(b).toInt()),
                state = when {
                    !unlocked -> IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) }
                    g.autoTrain && g.broodBody == b -> stateChip(tr("Nachschub", "auto"), Pal.GOLD, fill = true)
                    else -> stateChip(tr("Ausbilden", "Train"), Pal.GOOD)
                }, enabled = unlocked) {
                if (!unlocked) a.toast(tr("Noch nicht entdeckt.", "Not discovered yet."))
                else {
                    val waiting = g.trainQueue.size
                    val err = g.train(b)
                    if (err != null) { a.toast(err); Sfx.play(Sfx.S.DENY) } else {
                        Sfx.play(Sfx.S.COIN)
                        a.toast(if (g.trainQueue.size > waiting) tr("${b.label} ist vorgemerkt.", "${b.label} is queued.") else "${kind.label}: ${b.label}"); refresh()
                    }
                }
            }.apply { setOnLongClickListener { if (unlocked) { g.broodBody = b; g.autoTrain = true; Sfx.ui(Sfx.S.SELECT); refresh() }; true } })
        }
        secrets(s, hidden)
    }

    private fun fusion(c: Creature) {
        val chosen = mutableListOf<Aspect>()
        open(Dock.CREATURES) { s ->
            s.folding = false
            s.header(Icon.FUSION, tr("Fusionsaltar", "Fusion Altar"), c.name)
            val top = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val preview = Creature(0, c.body).apply { aspects += c.aspects; aspects += chosen; trait = c.trait }
            top.addView(LinearLayoutFrame(creaturePreview(preview)), LinearLayout.LayoutParams(dp(96f), dp(96f)).apply { rightMargin = dp(12f) })
            val info = Ui.column(a)
            val (inst, chaos) = g.fusionPreview(c, chosen)
            info.addView(Ui.text(a, tr("Instabilität $inst / Bindung ${g.binding}", "Instability $inst / binding ${g.binding}"), 14f, if (inst > g.binding) Pal.DANGER else Pal.TEXT, bold = true))
            info.addView(Ui.bar(a, { inst / (g.binding + 3f) }, if (inst > g.binding) Pal.DANGER else Pal.VIOLET, 10f) { g.binding / (g.binding + 3f) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10f)).apply { topMargin = dp(6f) })
            info.addView(Ui.text(a, if (chaos > 0) tr("Chaos-Gefahr ${(chaos * 100).toInt()} %: Die Kreatur könnte mutieren.", "Chaos risk ${(chaos * 100).toInt()} %: the creature may mutate.") else tr("Stabil: kein Chaos.", "Stable: no chaos."), 12.5f, if (chaos > 0) Pal.EMBER else Pal.GOOD).apply { setPadding(0, dp(6f), 0, 0) })
            top.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            s.add(top)
            s.para(tr("Ein Aspekt pro Slot, höchstens ${g.maxAspects}. Die weiße Linie ist die Bindung deines Kults: Darüber droht Chaos.", "One aspect per slot, at most ${g.maxAspects}. The white line is your cult's binding: above it, chaos looms."), Pal.MUTED, 12f)
            for (slot in Slot.entries) {
                s.section(slot.label)
                val taken = c.aspects.firstOrNull { it.slot == slot }
                if (taken != null) { s.para(tr("Belegt: ${taken.label} – ${taken.info}", "Taken: ${taken.label} – ${taken.info}"), Pal.GOLD); continue }
                for (asp in Aspect.entries.filter { it.slot == slot }) {
                    val locked = !g.has(asp.requires)
                    val on = asp in chosen
                    s.add(Ui.card(a, null, asp.label, tr("${asp.info} · Instabilität ${asp.instability}", "${asp.info} · instability ${asp.instability}") + if (locked) tr("\nBraucht Forschung: ${asp.requires.label}.", "\nNeeds research: ${asp.requires.label}.") else "",
                        state = if (on) stateChip(tr("gewählt", "chosen"), Pal.GOLD, fill = true) else if (locked) IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) } else null,
                        enabled = !locked, highlighted = on) {
                        when {
                            locked -> a.toast(tr("Erst erforschen: ${asp.requires.label}.", "Research first: ${asp.requires.label}."))
                            on -> { chosen.remove(asp); refresh() }
                            c.aspects.size + chosen.size >= g.maxAspects -> a.toast(tr("Höchstens ${g.maxAspects} Aspekte.", "At most ${g.maxAspects} aspects."))
                            else -> { chosen.removeAll { it.slot == slot }; chosen += asp; refresh() }
                        }
                    })
                }
            }
            s.section(tr("Mit einer anderen Einheit verschmelzen", "Combine with another unit"))
            s.para(tr("Zwei bereite Einheiten werden zu einer: Der Name der zweiten kommt zum ersten, Leben und Schaden verbinden sich. Die zweite Einheit verschwindet. Kostet 25 Essenz.", "Two ready units become one: the second's name joins the first, health and damage combine. The second unit vanishes. Costs 25 essence."), Pal.DIM, 12f)
            val partners = g.creatures.filter { it !== c && it.available && !it.isHerald && it.hybrid == null }
            if (partners.isEmpty()) s.para(tr("Keine zweite bereite Einheit da.", "No second ready unit around."), Pal.EMBER)
            for (p in partners) {
                val hp = ((c.maxHp + p.maxHp) * 0.6f).toInt()
                val dmg = (maxOf(c.attack, p.attack) * 1.25f).toInt()
                s.add(Ui.card(
                    a, creaturePreview(p),
                    tr("${c.body.label} ${p.body.label}", "${c.body.label} ${p.body.label}"),
                    tr("Leben $hp · Angriff $dmg · ${p.damageType.label}", "Health $hp · attack $dmg · ${p.damageType.label}"),
                    state = stateChip(tr("25 Essenz", "25 essence"), if (g.essence >= 25f) Pal.GOLD else Pal.MUTED),
                ) { act(g.combineUnits(c, p), tr("Verschmolzen.", "Combined."), close = true) })
            }
            val cost = g.fusionEssence(chosen.size).toInt()
            s.add(Ui.row(a, *costs(essence = cost).toTypedArray(), Ui.text(a, tr("Dauer ${(de.taymaerz.abyssal.core.Balance.FUSION_SECONDS_PER_ASPECT * chosen.size).toInt()} s", "Duration ${(de.taymaerz.abyssal.core.Balance.FUSION_SECONDS_PER_ASPECT * chosen.size).toInt()} s"), 12.5f, Pal.DIM)), 10f)
            s.add(buttons(
                Ui.button(a, tr("Zurück", "Back"), primary = false) { creatures() },
                Ui.button(a, tr("Verschmelzen", "Fuse"), enabled = chosen.isNotEmpty()) { act(g.startFusion(c, chosen.toList()), tr("Die Fusion beginnt.", "The fusion begins."), close = true) },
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
    private var techBranch = 0

    fun research() {
        if (selectedTech == null || g.has(selectedTech!!)) selectedTech = Tech.entries.firstOrNull { g.canResearch(it) && it.branchIndex == techBranch } ?: Tech.entries.firstOrNull { g.canResearch(it) }
        selectedTech?.let { techBranch = it.branchIndex }
        open(Dock.RESEARCH) { s ->
            s.header(Icon.RESEARCH, tr("Forschung", "Research"), null)
            s.add(Ui.row(a,
                IconView(a, Icon.RESEARCH).apply { layoutParams = LinearLayout.LayoutParams(dp(18f), dp(18f)) },
                liveText({ tr("${g.research.toInt()} Forschungspunkte · +${String.format("%.1f", g.researchRate() * 60)}/min", "${g.research.toInt()} research points · +${String.format("%.1f", g.researchRate() * 60)}/min") }, 13.5f, Pal.TEXT, bold = true),
            ))
            val names = Tech.branchNames.mapIndexed { k, n -> if (k == Tech.BRANCHES.size - 1) g.faction.techStrand else n }
            s.add(Ui.segmentedRows(a, names, techBranch) { techBranch = it; selectedTech = Tech.entries.firstOrNull { t -> t.branchIndex == it && g.canResearch(t) }; refresh() }, 6f)
            s.add(liveText({ val next = (4..6).firstOrNull { !g.eraOpen(it) }
                if (next == null) tr("Alle Siegel der Tiefe sind gebrochen.", "All seals of the deep are broken.")
                else tr("Nächstes Siegel: Ära ${Tech.eraNames[next - 1]} nach ${g.sealWaves(next)} Wellen (jetzt ${g.waveIndex}).", "Next seal: ${Tech.eraNames[next - 1]} era after ${g.sealWaves(next)} waves (now ${g.waveIndex}).") }, 12f, Pal.DIM), 4f)
            s.add(TechTreeView(a, g, selectedTech, techBranch) { selectedTech = it; refresh() }, 10f)
            val t = selectedTech ?: run { s.para(tr("Alles erforscht. Der Bund weiß, was er wissen muss.", "Everything researched. The Covenant knows what it needs to know."), Pal.GOLD); surfaceSection(s); return@open }
            val panel = Ui.column(a).apply {
                background = Ui.panelBg(a, 14f)
                setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            }
            panel.addView(Ui.text(a, t.label, 18f, Pal.GOLD, serif = true))
            panel.addView(Ui.text(a, tr("${if (t.system != null) g.faction.techStrand else t.branch} · Ära ${t.era}", "${if (t.system != null) g.faction.techStrand else t.branch} · era ${t.era}") +
                (t.requires2?.let { tr(" · braucht auch ${it.label}", " · also needs ${it.label}") } ?: ""), 12f, Pal.MUTED))
            panel.addView(Ui.text(a, t.effect, 14f, Pal.TEXT).apply { setPadding(0, dp(6f), 0, dp(8f)) })
            val done = g.has(t)
            val can = g.canResearch(t)
            val cost = g.researchCost(t)
            when {
                done -> panel.addView(stateChip(tr("erforscht", "researched"), Pal.GOLD))
                !can -> panel.addView(Ui.text(a, g.techLock(t) ?: "", 13f, Pal.EMBER))
                else -> {
                    if (cost < t.cost) panel.addView(Ui.text(a, tr("Halber Preis dank großer Pilzfarm!", "Half price thanks to a big mushroom farm!"), 12.5f, Pal.GOOD))
                    panel.addView(Ui.button(a, tr("Erforschen · $cost FP", "Research · $cost RP"), enabled = g.research >= cost) { act(g.learn(t), tr("Erforscht: ${t.label}", "Researched: ${t.label}")) },
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4f) })
                }
            }
            s.add(panel, 10f)
            s.para(tr("Forschungspunkte kommen von Wichteln und vom Tempel.", "Research points come from imps and the temple."), Pal.MUTED, 12f)
            surfaceSection(s)
        }
    }

    private val surfTeam = mutableSetOf<Int>()

    /** „Oberwelt entdecken“: Voraussetzungen, Start, Fortschritt, Wellen nach oben. */
    private fun surfaceSection(s: Sheet) {
        val S = de.taymaerz.abyssal.core.Surface
        s.section(tr("Oberwelt entdecken", "Discover the Surface"))
        if (!g.surfaceStarted) {
            val missing = g.surfaceMissing()
            s.para(tr("Die Forschung nach allen Forschungen. 1 % dauert ${S.SECONDS_PER_PERCENT} s; alle ${S.STEP} % muss eine Welle eigener Kreaturen nach oben, bevor es weitergeht.",
                "The research beyond all research. 1 % takes ${S.SECONDS_PER_PERCENT} s; every ${S.STEP} % a wave of your creatures must go up before it continues."), Pal.DIM, 12f)
            s.para(tr("Kosten: ${S.COST_GOLD.toInt()} Gold · ${S.COST_BASALT.toInt()} Basalt · ${S.COST_ESSENCE.toInt()} Essenz · ${S.COST_RELICS} Relikte",
                "Cost: ${S.COST_GOLD.toInt()} gold · ${S.COST_BASALT.toInt()} basalt · ${S.COST_ESSENCE.toInt()} essence · ${S.COST_RELICS} relics"), Pal.GOLD, 13f)
            if (missing.isNotEmpty()) s.para(tr("Erst komplett: ", "Complete first: ") + missing.joinToString(" · "), Pal.EMBER, 12f)
            s.add(Ui.button(a, tr("Oberwelt entdecken", "Discover the Surface"), enabled = missing.isEmpty()) { act(g.startSurface(), tr("Der Blick geht nach oben.", "Eyes turn upward.")) }, 4f)
            return
        }
        s.add(liveText({
            val p = g.surfaceProgress
            when {
                p >= 100f -> tr("100 % – die Oberwelt ist entdeckt.", "100 % – the surface is discovered.")
                g.surfaceWaiting() -> tr("${p.toInt()} % – wartet auf eine Welle nach oben.", "${p.toInt()} % – waiting for a wave to go up.")
                else -> tr("${String.format("%.1f", p)} % · nächster Halt bei ${g.surfaceGate()} %", "${String.format("%.1f", p)} % · next stop at ${g.surfaceGate()} %")
            }
        }, 14f, Pal.GOLD, bold = true))
        for (p in g.surfaceParties) s.para(tr("Oben: ${p.ids.size} Kreaturen, zurück in ${p.remaining.toInt()} s", "Up there: ${p.ids.size} creatures, back in ${p.remaining.toInt()} s"), Pal.DIM, 12f)
        if (!g.surfaceWaiting()) return
        s.para(tr("Wähle 1–${S.MAX_PARTY} Kreaturen. Sie steigen durchs Tor hinauf und kehren nach ${S.PARTY_SECONDS.toInt()} s mit Beute und Bericht zurück.",
            "Choose 1–${S.MAX_PARTY} creatures. They climb up through the gate and return after ${S.PARTY_SECONDS.toInt()} s with loot and a report."), Pal.DIM, 12f)
        val avail = g.creatures.filter { it.available && !it.isHerald }
        surfTeam.retainAll(avail.map { it.id }.toSet())
        for (c in avail) {
            val on = c.id in surfTeam
            s.add(Ui.card(a, creaturePreview(c), c.name, tr("Stärke ${c.power}", "Strength ${c.power}"),
                state = if (on) stateChip(tr("dabei", "in"), Pal.GOLD, fill = true) else null, highlighted = on) {
                if (on) surfTeam.remove(c.id) else if (surfTeam.size < S.MAX_PARTY) surfTeam += c.id else a.toast(tr("Höchstens ${S.MAX_PARTY}.", "${S.MAX_PARTY} at most."))
                refresh()
            })
        }
        s.add(Ui.button(a, tr("Welle nach oben schicken", "Send a wave up"), enabled = surfTeam.isNotEmpty()) {
            act(g.sendSurfaceWave(g.creatures.filter { it.id in surfTeam }), tr("Die Welle steigt hinauf.", "The wave climbs up."))
            surfTeam.clear()
        }, 4f)
    }

    // =====================================================================
    // Kult
    // =====================================================================

    private var cultTab = 0

    fun cult() {
        open(Dock.CULT) { s ->
            musicHint = Music.Track.TEMPLE
            if (s.isNew) Sfx.ui(Sfx.S.PORTAL)
            s.header(Icon.EYE, tr("Kult", "Cult"), tr("${g.followers}/${g.followerCap} Anhänger · Rang ${g.rank.label}", "${g.followers}/${g.followerCap} followers · rank ${g.rank.label}"))
            s.setTabs(listOf(tr("Gebote", "Commandments"), tr("Gemeinde", "Flock"), tr("Handel", "Trade"), tr("Diplomatie", "Diplomacy")), cultTab) { cultTab = it; refresh(); s.scrollToTop() }
            when (cultTab) {
                0 -> commandments(s)
                1 -> community(s)
                2 -> trade(s)
                else -> diplomacy(s)
            }
        }
    }

    private fun commandments(s: Sheet) {
        val next = g.nextRank
        val rankBox = Ui.column(a).apply { background = Ui.panelBg(a, 14f); setPadding(dp(14f), dp(12f), dp(14f), dp(12f)) }
        rankBox.addView(Ui.row(a,
            IconView(a, Icon.STAR, Pal.GOLD).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) },
            Ui.text(a, g.rank.label, 18f, Pal.GOLD, serif = true),
            Ui.text(a, tr("· ${g.commandments.size}/${g.commandmentSlots} Gebote", "· ${g.commandments.size}/${g.commandmentSlots} commandments"), 13f, Pal.DIM),
        ))
        if (next != null) {
            val prev = g.rank.renown
            rankBox.addView(Ui.bar(a, { (g.renown - prev).toFloat() / (next.renown - prev) }, Pal.GOLD, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(8f) })
            rankBox.addView(Ui.text(a, tr("Ansehen ${g.renown}/${next.renown} bis ${next.label}. Ansehen gibt es für Ziele, Forschung und abgewehrte Wellen.", "Renown ${g.renown}/${next.renown} to ${next.label}. Renown comes from goals, research and repelled waves."), 12f, Pal.DIM).apply { setPadding(0, dp(6f), 0, 0) })
        } else rankBox.addView(Ui.text(a, tr("Höchster Rang erreicht.", "Highest rank reached."), 12f, Pal.GOLD))
        s.add(rankBox)
        val todayUsed = g.commandmentDay == g.day && g.commandments.isNotEmpty()
        s.para(
            tr("Gebote sind Regeln für deine Gemeinde: jedes hat einen Nutzen und einen Preis. Verkünden kostet 10 Essenz, ein neues Gebot pro Tag. Widerrufen kostet 3 Hingabe.", "Commandments are rules for your flock: each has a benefit and a price. Proclaiming costs 10 essence, one new commandment per day. Revoking costs 3 devotion.") +
                if (todayUsed) tr("\nHeute wurde schon verkündet.", "\nYou've already proclaimed today.") else "",
            Pal.DIM, 12.5f,
        )
        if (g.commandments.isNotEmpty()) {
            s.section(tr("Es gilt", "In force"))
            for (c in g.commandments) s.add(commandmentCard(c, true))
        }
        s.section(tr("Verkünden", "Proclaim"))
        for (c in Commandment.entries.filter { it !in g.commandments }) s.add(commandmentCard(c, false))
    }

    private fun commandmentCard(c: Commandment, active: Boolean): View {
        val desc = android.text.SpannableStringBuilder().apply {
            append("▲ ${c.pro}", android.text.style.ForegroundColorSpan(Pal.GOOD), 0)
            append("    ")
            append("▼ ${c.con}", android.text.style.ForegroundColorSpan(Color.parseColor("#E08080")), 0)
        }
        val full = g.commandments.size >= g.commandmentSlots
        val state = if (active) Ui.button(a, tr("Widerrufen", "Revoke"), primary = false) {
            a.screens.confirm(tr("Gebot widerrufen?", "Revoke commandment?"), tr("„${c.label}“ wird aufgehoben. Das kostet 3 Hingabe.", "“${c.label}” will be lifted. That costs 3 devotion."), tr("Widerrufen", "Revoke")) { g.revoke(c); cult() }
        }.apply { setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.5f * Pal.textScale); minHeight = dp(36f); setPadding(dp(10f), dp(6f), dp(10f), dp(6f)) }
        else null
        return Ui.card(a, iconPreview(Icon.TABLET, null, if (active) Pal.GOLD else Pal.VIOLET), tr("„${c.label}“", "“${c.label}”"), desc,
            if (active) emptyList() else costs(essence = 10), state, enabled = active || !full, highlighted = active) {
            if (!active) act(g.proclaim(c), tr("Verkündet: „${c.label}“", "Proclaimed: “${c.label}”"))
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
        moodRow(tr("Hingabe", "Devotion"), Icon.DEVOTION, { g.devotion }, Pal.VIOLET)
        moodRow(tr("Furcht", "Fear"), Icon.FEAR, { g.fear }, Pal.DANGER)
        s.add(liveText({ tr("Stimmung ${g.mood.toInt()} · ${g.moodLabel} · Arbeit ×${String.format("%.2f", g.workMultiplier)}", "Mood ${g.mood.toInt()} · ${g.moodLabel} · work ×${String.format("%.2f", g.workMultiplier)}") }, 13f, Pal.GOLD, bold = true).apply { setPadding(dp(4f), dp(8f), 0, 0) })
        s.para(tr("Unter 30 droht Unruhe, über 70 werden sie fanatisch.", "Below 30 unrest looms, above 70 they turn fanatical."), Pal.MUTED, 12f)

        s.section(tr("Beliebtheit", "Popularity"))
        moodRow(tr("Beliebtheit", "Popularity"), Icon.FOLLOWERS, { g.popularity }, Pal.GOOD)
        s.add(liveText({
            val f = g.popularityFactors()
            val sum = f.sumOf { it.value.toDouble() }.toInt()
            f.joinToString("\n") { (if (it.value > 0) "▲ +" else if (it.value < 0) "▼ " else "· ") + "${it.value.toInt()}  ${it.label}" } +
                "\n" + tr("Summe ${if (sum >= 0) "+" else ""}$sum · Anhänger ${g.followers}/${g.followerCap}", "Total ${if (sum >= 0) "+" else ""}$sum · followers ${g.followers}/${g.followerCap}")
        }, 12.5f))
        s.para(tr("Über ${Popularity.ARRIVE_AT.toInt()} kommen Anwärter – je beliebter, desto schneller. Unter ${Popularity.LEAVE_AT.toInt()} laufen Anhänger davon. Speisen-Vielfalt bringt bis zu +3, Schenken und Tavernen bis zu +4, Glaube bis zu +4; Furcht kostet Beliebtheit, treibt aber die Arbeit an.",
            "Above ${Popularity.ARRIVE_AT.toInt()} aspirants arrive – the more popular, the faster. Below ${Popularity.LEAVE_AT.toInt()} followers run away. Variety of food gives up to +3, taverns up to +4, faith up to +4; fear costs popularity but drives the work."), Pal.MUTED, 12f)

        s.section(tr("Ration", "Rations"))
        s.add(Ui.segmented(a, Ration.entries.map { it.label.replaceFirstChar(Char::uppercase) }, g.ration.ordinal) { val r = Ration.entries[it]; val l = g.rationLock(r); if (l != null) a.toast(l) else g.ration = r; refresh() })
        s.para(tr("Mehr Essen macht froh, leert aber die Pilzfarm. Verbrauch ${String.format("%.1f", g.foodUse() * 60)}/min, Ertrag ${String.format("%.1f", g.foodRate() * 60)}/min.", "More food makes them happy but empties the farm. Use ${String.format("%.1f", g.foodUse() * 60)}/min, yield ${String.format("%.1f", g.foodRate() * 60)}/min."), Pal.DIM, 12f)
        s.section(tr("Zehnt", "Tithe"))
        s.add(Ui.segmented(a, Tithe.entries.map { it.label.replaceFirstChar(Char::uppercase) }, g.tithe.ordinal) { val t = Tithe.entries[it]; val l = g.titheLock(t); if (l != null) a.toast(l) else g.tithe = t; refresh() })
        s.para(tr("Ein hoher Zehnt bringt Gold, kostet aber Hingabe. Gerade ${String.format("%.1f", g.goldRate() * 60)} Gold/min.", "A high tithe brings gold but costs devotion. Currently ${String.format("%.1f", g.goldRate() * 60)} gold/min."), Pal.DIM, 12f)
        drinks(s)

        s.section(tr("Aktionen", "Actions"))
        s.add(Ui.card(a, iconPreview(Icon.FIRE), tr("Wichtel anfeuern", "Rally the imps"), tr("30 s schneller graben. Kostet 5 Hingabe, dann 90 s Pause.", "Dig faster for 30 s. Costs 5 devotion, then 90 s cooldown."),
            state = if (g.encourageCooldown > 0) stateChip("${g.encourageCooldown.toInt()} s", Pal.MUTED) else null, enabled = g.encourageCooldown <= 0) {
            act(g.encourage(), tr("„Tiefer!“ – „Und weiter!“", "“Deeper!” – “Onward!”"))
        })
        s.add(Ui.card(a, iconPreview(Icon.RELIC), tr("Relikt weihen", "Consecrate relic"), tr("Ein Relikt aus einer Expedition: Bindung +1 (höchstens 3). Jetzt ${g.relics} Relikte, Bindung ${g.binding}.", "A relic from an expedition: binding +1 (at most 3). Now ${g.relics} relics, binding ${g.binding}."),
            enabled = g.relics > 0 && g.relicBinding < 3) { act(g.consecrateRelic(), tr("Das Relikt ist geweiht. Bindung +1.", "The relic is consecrated. Binding +1.")) })
        if (!g.waveActive && g.waveIndex < 5 && !g.waveDoneToday) {
            s.add(Ui.card(a, iconPreview(Icon.SWORD, Pal.DANGER, Pal.DANGER), tr("Die Lichtwacht herausfordern", "Challenge the Lightwatch"), tr("Die nächste Welle sofort rufen, statt auf die Dämmerung zu warten.", "Call the next wave now instead of waiting for dusk.")) {
                a.screens.confirm(tr("Welle jetzt rufen?", "Call the wave now?"), tr("Welle ${g.waveIndex + 1} greift sofort an.", "Wave ${g.waveIndex + 1} attacks at once."), tr("Rufen", "Call")) { g.startWave() }
            })
        }
    }

    private fun trade(s: Sheet) {
        val open = g.waveIndex >= 3
        s.para(if (open) tr("Die Zwerge der Eisenzunft handeln mit dir – solange keiner davon erfährt.", "The dwarves of the Iron Guild trade with you – as long as nobody finds out.")
        else tr("Die Eisenzunft handelt erst, wenn du drei Wellen überstanden hast (${g.waveIndex}/3).", "The Iron Guild only trades once you've survived three waves (${g.waveIndex}/3)."), if (open) Pal.DIM else Pal.EMBER)
        s.add(Ui.card(a, iconPreview(Icon.BASALT), tr("Basalt verkaufen", "Sell basalt"), tr("100 Basalt gegen 60 Gold.", "100 basalt for 60 gold."), costs(basalt = 100), enabled = open) { act(g.tradeBasalt(), tr("+60 Gold", "+60 gold")) })
        s.add(Ui.card(a, iconPreview(Icon.SHIELD), tr("Lichtwacht aufhalten", "Delay the Lightwatch"), tr("Die Zwerge verzögern die heutige Welle um eine Minute. Einmal pro Tag.", "The dwarves delay today's wave by a minute. Once per day."),
            costs(gold = 150), enabled = open && !g.tradeUsedToday && !g.waveDoneToday) { act(g.tradeDelay(), tr("Die Welle kommt eine Minute später.", "The wave comes a minute later.")) })
    }

    // =====================================================================
    // Zellen (Expeditionen)
    // =====================================================================

    private var exTarget = ExpeditionTarget.HELLBACH
    private var exStance = Stance.AUSGEWOGEN
    private val exTeam = mutableSetOf<Int>()
    /** Für einen Feldzug gegen den Kult dürfen mehr mit als auf eine Expedition. */
    private val teamCap: Int get() = if (cellTab == 0) 3 else if (g.pvp != null || g.npcs.any { it.hostile && g.npcLinked(it) }) de.taymaerz.abyssal.core.Warfront.SORTIE_MAX else 3

    private var cellTab = 0
    /** Der Reiter „Gegner“: Feldzüge gegen Kulte, Nachbarn und Mitspieler. */
    fun foes() { cellTab = 1; cells() }

    /** Antippbare Reihe: Wer geht mit? */
    private fun teamStrip(s: Sheet, avail: List<Creature>) {
        if (avail.isEmpty()) { s.para(tr("Keine Kreatur ist frei.", "No creature is free."), Pal.EMBER); return }
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in avail) {
            val on = c.id in exTeam
            val cell = Ui.column(a).apply {
                gravity = Gravity.CENTER_HORIZONTAL; isClickable = true; setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
                if (on) background = Ui.panelBg(a, 12f, Color.parseColor("#443A32"), Color.parseColor("#332A23"), Pal.GOLD, 1.6f)
                setOnClickListener {
                    if (on) exTeam.remove(c.id) else if (exTeam.size < teamCap) exTeam += c.id else a.toast(tr("Höchstens $teamCap Kreaturen.", "$teamCap creatures at most."))
                    Sfx.ui(Sfx.S.SELECT); refresh()
                }
            }
            cell.addView(LinearLayoutFrame(creaturePreview(c)), LinearLayout.LayoutParams(dp(60f), dp(60f)))
            cell.addView(Ui.text(a, c.name, 10.5f, if (on) Pal.GOLD else Pal.TEXT).apply { gravity = Gravity.CENTER; maxLines = 2 }, LinearLayout.LayoutParams(dp(70f), ViewGroup.LayoutParams.WRAP_CONTENT))
            cell.addView(Ui.text(a, tr("Stärke ${c.power}", "Strength ${c.power}") + (if (c.sentry >= 0) " · " + tr("Wache", "guard") else ""), 9.5f, Pal.DIM).apply { gravity = Gravity.CENTER })
            row.addView(cell, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6f) })
        }
        s.add(android.widget.HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(row) }, 4f)
        val strike = avail.filter { g.battalionOf(it)?.duty == Duty.ANGRIFF }.sortedByDescending { it.mount != null }.take(teamCap)
        if (strike.isNotEmpty()) s.add(Ui.button(a, tr("Angriffs-Bataillone wählen (${strike.size})", "Pick attack battalions (${strike.size})"), primary = false) {
            exTeam.clear(); exTeam += strike.map { it.id }; refresh()
        }, 4f)
        if (cellTab == 1 && g.garrisonNeed() > 0) s.add(Ui.button(a, tr("Alle außer der Grundgarnison", "Everyone but the base garrison"), primary = false) {
            exTeam.clear(); exTeam += avail.filter { it.sentry < 0 }.sortedByDescending { it.power }.take(minOf(teamCap, (avail.size - g.garrisonNeed()).coerceAtLeast(0))).map { it.id }; refresh()
        }, 4f)
    }

    /** Lage am Feind: Kulte, der Nachbar hinter dem Neutrum, Mitspieler, Niemandsland. */
    private fun foeTab(s: Sheet) {
        val avail = g.creatures.filter { it.available && !it.isHerald }
        teamStrip(s, avail)
        val team = g.creatures.filter { it.id in exTeam }
        if (team.isNotEmpty()) g.garrisonProblem(team)?.let { s.para(it, Pal.EMBER, 12.5f) }
        rivalSection(s, team)
        frontSection(s, team)
        for (n in g.npcs) { npcSection(s, team, n); diplomacy(s, n) }
        noMansSection(s, team)
    }

    private fun hasFoes() = g.pvp != null || g.rival.faction != null

    fun cells() {
        exTeam.retainAll(g.creatures.filter { it.available && !it.isHerald }.map { it.id }.toSet())
        open(Dock.CELLS) { s ->
            s.header(Icon.MAP, tr("Zellen", "Cells"), if (cellTab == 1 && hasFoes()) tr("Wähle, wer mitzieht, dann den Gegner.", "Choose who goes, then the enemy.") else tr("Expeditionen laufen weiter – auch bei geschlossener App.", "Expeditions keep running – even with the app closed."))
            if (!hasFoes()) cellTab = 0
            else s.setTabs(listOf(tr("Expedition", "Expedition"), tr("Gegner", "Enemies")), cellTab) { cellTab = it; refresh(); s.scrollToTop() }
            if (cellTab == 1) { foeTab(s); return@open }
            s.folding = false
            if (g.expeditions.isNotEmpty()) {
                s.section(tr("Unterwegs", "Under way"))
                for (ex in g.expeditions) {
                    val box = Ui.column(a).apply { background = Ui.panelBg(a, 14f); setPadding(dp(14f), dp(10f), dp(14f), dp(12f)) }
                    box.addView(Ui.text(a, ex.target.label, 15f, Pal.TEXT, bold = true))
                    box.addView(liveText({
                        val left = ((ex.endMs - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                        tr("${ex.stance.label} · ${ex.creatureIds.size} Kreaturen · noch ${left / 3600}:%02d:%02d", "${ex.stance.label} · ${ex.creatureIds.size} creatures · ${left / 3600}:%02d:%02d left").format(left / 60 % 60, left % 60)
                    }, 12.5f))
                    box.addView(liveBar({ ((System.currentTimeMillis() - ex.startMs).toFloat() / ex.durationMs) }, Pal.BLUE, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(8f) })
                    s.add(box, 6f)
                }
            }
            s.section(tr("Ziel", "Target"))
            if (s.isNew) Sfx.ui(Sfx.S.PORTAL)
            musicHint = when (exTarget) { ExpeditionTarget.HELLBACH -> Music.Track.HELLBACH; ExpeditionTarget.LUCAN -> Music.Track.LUCAN; ExpeditionTarget.EISENMUND -> Music.Track.DWARVES }
            for (t in ExpeditionTarget.entries) {
                val busy = g.expeditions.any { it.target == t }
                val loot = buildList {
                    if (t.gold > 0) add(tr("${t.gold} Gold", "${t.gold} gold")); if (t.basalt > 0) add(tr("${t.basalt} Basalt", "${t.basalt} basalt")); if (t.food > 0) add(tr("${t.food} Nahrung", "${t.food} food"))
                    if (t.essence > 0) add(tr("${t.essence} Essenz", "${t.essence} essence")); if (t.relics > 0) add(tr("Relikt möglich", "relic possible"))
                }.joinToString(", ")
                val hours = if (g.testExpeditions) "${t.hours * 30} s (Test)" else "${t.hours} h"
                s.add(Ui.card(a, iconPreview(Icon.MAP, null, if (t == exTarget) Pal.GOLD else Pal.BLUE), t.label, tr("$hours · Gefahr ${t.danger}\nBeute: $loot", "$hours · danger ${t.danger}\nLoot: $loot"),
                    state = if (busy) stateChip(tr("unterwegs", "under way"), Pal.BLUE) else if (t == exTarget) stateChip(tr("gewählt", "chosen"), Pal.GOLD, fill = true) else null,
                    enabled = !busy, highlighted = t == exTarget && !busy) { if (!busy) { if (exTarget != t) Sfx.ui(Sfx.S.PORTAL); exTarget = t; refresh() } })
            }
            s.section(tr("Haltung", "Stance"))
            s.add(Ui.segmented(a, Stance.entries.map { it.label }, exStance.ordinal) { exStance = Stance.entries[it]; refresh() })
            s.para(exStance.info, Pal.DIM, 12f)
            s.section(tr("Zelle (1–3 Kreaturen)", "Cell (1–3 creatures)"))
            teamStrip(s, g.creatures.filter { it.available && !it.isHerald })
            val team = g.creatures.filter { it.id in exTeam }
            val chance = g.expeditionChance(exTarget, exStance, team.sumOf { it.power })
            s.add(Ui.text(a, tr("Erfolgschance ${(chance * 100).toInt()} %", "Success chance ${(chance * 100).toInt()} %"), 15f, if (chance > 0.6f) Pal.GOOD else Pal.EMBER, bold = true).apply { setPadding(dp(4f), dp(10f), 0, dp(4f)) })
            s.para(tr("Die Kreaturen fehlen während der Expedition bei der Verteidigung.", "The creatures are missing from the defence during the expedition."), Pal.MUTED, 12f)
            s.add(Ui.button(a, tr("Aufbrechen", "Set out"), enabled = team.isNotEmpty() && g.expeditions.none { it.target == exTarget }) {
                act(g.startExpedition(exTarget, exStance, team, System.currentTimeMillis()), tr("Die Zelle bricht auf.", "The cell sets out."), close = true)
                exTeam.clear()
            }, 4f)
        }
    }

    /** PvP: Niemandsland – Horte mythischer Wesen und entdeckte Fundorte. */
    private fun noMansSection(s: Sheet, team: List<de.taymaerz.abyssal.core.Creature>) {
        if (g.pvp == null) return
        val open = g.sites.filter { it.found && !it.resolved }
        val beasts = g.beasts.filter { it.alive }
        if (open.isEmpty() && beasts.isEmpty()) return
        s.section(tr("Niemandsland", "No man's land"))
        for (b in beasts) {
            val chance = if (team.isEmpty()) null else (g.beastChance(b, team) * 100).toInt()
            s.add(Ui.card(a, iconPreview(Icon.SKULL, null, b.kind.color), b.kind.label,
                tr("${b.kind.info}\nLeben ${b.hp.toInt()}/${b.kind.hp.toInt()} · Beute ${b.kind.gold.toInt()} Gold, ${b.kind.relics} Relikte, ${b.kind.essence.toInt()} Essenz",
                    "${b.kind.info}\nHealth ${b.hp.toInt()}/${b.kind.hp.toInt()} · spoils ${b.kind.gold.toInt()} gold, ${b.kind.relics} relics, ${b.kind.essence.toInt()} essence") +
                    (chance?.let { tr("\nAngriff mit dieser Zelle: $it %", "\nAssault with this cell: $it %") } ?: tr("\nWähle oben 1–5 Kreaturen für einen Angriff.", "\nChoose 1–5 creatures above to attack.")),
                enabled = team.isNotEmpty() && b.assaultDay != g.day) {
                act(g.assaultBeast(b, team, System.currentTimeMillis()), tr("Die Zelle greift an.", "The cell attacks."), close = true)
                exTeam.clear()
            })
        }
        for (st in open) {
            if (st.timer > 0f) { s.para(tr("${st.kind.label}: Die Zelle ist unten – noch ${st.timer.toInt()} s.", "${st.kind.label}: the cell is below – ${st.timer.toInt()} s left."), Pal.DIM, 12f); continue }
            s.para("${st.kind.icon} ${st.kind.label}", Pal.GOLD, 14f)
            s.para(st.kind.story, Pal.MUTED, 12f)
            val (bold, careful) = siteChoices(st.kind)
            s.add(Ui.button(a, bold) { act(g.resolveSite(st, 0, team), tr("Es ist entschieden.", "It is decided."), close = true); exTeam.clear() }, 4f)
            s.add(Ui.button(a, careful, primary = false) { act(g.resolveSite(st, 1), tr("Es ist entschieden.", "It is decided.")) }, 4f)
        }
    }

    private fun siteChoices(k: de.taymaerz.abyssal.core.SiteKind): Pair<String, String> = when (k) {
        de.taymaerz.abyssal.core.SiteKind.HOELLENPORTAL -> tr("Portal öffnen (+150 Essenz/Tag, Dämonen)", "Open the portal (+150 essence/day, demons)") to tr("Versiegeln (300 Essenz)", "Seal it (300 essence)")
        de.taymaerz.abyssal.core.SiteKind.HADES -> tr("Dem Fährmann eine Kreatur opfern", "Sacrifice a creature to the ferryman") to tr("Seelen ernten (+500 Essenz, −25 Hingabe)", "Harvest souls (+500 essence, −25 devotion)")
        de.taymaerz.abyssal.core.SiteKind.LOCH -> tr("Mit der gewählten Zelle hinabsteigen", "Descend with the chosen cell") to tr("Lassen", "Leave it")
        de.taymaerz.abyssal.core.SiteKind.ZWISCHENEBENE -> tr("Hinabsteigen (+25 % Forschung, 2 Relikte)", "Descend (+25 % research, 2 relics)") to tr("Zuschütten", "Fill it in")
        de.taymaerz.abyssal.core.SiteKind.YETI, de.taymaerz.abyssal.core.SiteKind.MAMMUT, de.taymaerz.abyssal.core.SiteKind.DINOSAURIER -> tr("Auftauen (70 % Verbündeter)", "Thaw it (70 % ally)") to tr("Im Eis lassen", "Leave it in the ice")
        de.taymaerz.abyssal.core.SiteKind.ZOMBIEVIRUS -> tr("Erforschen (+200 Forschung, 40 % Seuche)", "Study it (+200 research, 40 % plague)") to tr("Vernichten (100 Essenz)", "Destroy it (100 essence)")
        de.taymaerz.abyssal.core.SiteKind.KAMPFSTOFF -> tr("Bergen (3 Wellen Gift, 30 % Leck)", "Recover it (3 waves of poison, 30 % leak)") to tr("Zumauern", "Wall it up")
        de.taymaerz.abyssal.core.SiteKind.YGGDRASIL -> tr("Pakt mit den Riesen (${de.taymaerz.abyssal.core.NoMansLand.GIANT_TRIBUTE.toInt()} Gold/Tag)", "Pact with the giants (${de.taymaerz.abyssal.core.NoMansLand.GIANT_TRIBUTE.toInt()} gold/day)") to tr("Ablehnen – drei Riesen greifen an", "Refuse – three giants attack")
    }

    /** PvP: Feldzüge gegen KI-Dörfer und Mitspieler – wer zuerst ein Dorf einnimmt, gewinnt. */
    private fun frontSection(s: Sheet, team: List<de.taymaerz.abyssal.core.Creature>) {
        if (!g.versus && g.neighbour?.hostile != true) return
        val others = g.villages.filter { it.hostile } to g.peers.values.filter { !it.left }
        if (others.first.isEmpty() && others.second.isEmpty()) return
        s.section(if (g.solo) tr("Der Gegner hinter dem Neutrum", "The enemy beyond the Neutrum") else tr("Front – Dorf einnehmen", "Front – take a village"), open = true)
        val sortie = g.sortie
        if (sortie != null && sortie.foe !in g.npcs) {
            s.add(liveText({ val r = g.sortie; if (r == null) tr("Der Feldzug ist zurück.", "The campaign is back.") else {
                val where = when (r.phase) {
                    de.taymaerz.abyssal.core.RaidPhase.OUT -> tr("marschiert", "marching")
                    de.taymaerz.abyssal.core.RaidPhase.SIEGE -> tr("kämpft in der Halle", "fighting in the hall")
                    de.taymaerz.abyssal.core.RaidPhase.AWAY -> tr("stürmt das Dorf", "storming the village")
                    de.taymaerz.abyssal.core.RaidPhase.HOME -> tr("auf dem Heimweg", "on the way home")
                }
                tr("Feldzug gegen ${r.target}: ${r.members.size} Kreaturen · $where · ${r.kills} erschlagen · ${r.heartDealt.toInt()} Schaden am Herzstein",
                    "Campaign against ${r.target}: ${r.members.size} creatures · $where · ${r.kills} slain · ${r.heartDealt.toInt()} damage to the Heartstone") } }, 13f, Pal.GOLD))
            s.add(Ui.button(a, tr("Zurückrufen", "Recall"), primary = false, enabled = sortie.phase == de.taymaerz.abyssal.core.RaidPhase.OUT || sortie.phase == de.taymaerz.abyssal.core.RaidPhase.SIEGE) {
                act(g.recallSortie(), tr("Sie kehren um.", "They turn back."))
            }, 4f)
            return
        }
        s.para(if (team.isEmpty()) tr("Wähle oben bis zu ${de.taymaerz.abyssal.core.Warfront.SORTIE_MAX} Kreaturen. Sie ziehen durch die Stollen, schlagen die Wachen und zerschlagen den Herzstein – das Dorf ist eingenommen und die Partie gewonnen.",
                "Choose up to ${de.taymaerz.abyssal.core.Warfront.SORTIE_MAX} creatures above. They march through the tunnels, beat the guards and shatter the Heartstone – the village is taken and the match is won.")
            else tr("${team.size} Kreaturen bereit.", "${team.size} creatures ready."), Pal.MUTED, 12f)
        if (team.isNotEmpty()) towerChoice(s)
        for (v in others.first) {
            val linked = g.npcLinked(v)
            s.add(Ui.card(a, iconPreview(Icon.SKULL, null, Pal.DANGER), v.name,
                tr("KI · Herzstein ${v.heartHp.toInt()}/${v.heartMax.toInt()} · ${v.guards.size} Wachen · Stärke ${v.strength.toInt()}" + if (linked) "" else " · kein Stollen",
                    "AI · Heartstone ${v.heartHp.toInt()}/${v.heartMax.toInt()} · ${v.guards.size} guards · strength ${v.strength.toInt()}" + if (linked) "" else " · no tunnel"),
                state = stateChip(tr("KI", "AI"), Pal.DANGER)) {})
            s.add(Ui.button(a, tr("Feldzug gegen ${v.chief}", "Campaign against ${v.chief}"), enabled = team.isNotEmpty() && linked) {
                act(launch(g.marchOnNpc(team, v)), tr("Der Feldzug bricht auf.", "The campaign sets out."), close = true)
                exTeam.clear()
            }, 4f)
        }
        for (p in others.second) {
            val pact = g.allied(p.seat); val mine = p.seat in g.allySeats; val theirs = p.seat in g.alliedBy
            s.add(Ui.card(a, iconPreview(if (pact) Icon.HEART else Icon.FOLLOWERS, null, if (pact) Pal.GOOD else Pal.GOLD), p.name,
                tr("Mitspieler · Herzstein ${p.heart} · Ruhm ${p.renown}", "Player · Heartstone ${p.heart} · renown ${p.renown}") +
                    (if (pact) tr("\nIhr gewinnt gemeinsam, sobald einer von euch ein Dorf einnimmt.", "\nYou win together as soon as either of you takes a village.") else if (theirs) tr("\nBietet dir ein Bündnis an.", "\nOffers you an alliance.") else if (mine) tr("\nDein Bündnisangebot steht.", "\nYour offer of alliance stands.") else ""),
                state = stateChip(if (pact) tr("Verbündet", "ally") else tr("Mensch", "human"), if (pact) Pal.GOOD else Pal.GOLD)) {})
            s.add(buttons(
                Ui.button(a, if (pact) tr("Bündnis kündigen", "End alliance") else if (mine) tr("Angebot zurückziehen", "Withdraw offer") else if (theirs) tr("Bündnis annehmen", "Accept alliance") else tr("Bündnis anbieten", "Offer alliance"), primary = theirs && !mine) {
                    act(g.setAlly(p.seat, !mine), if (mine) tr("Zurückgenommen.", "Withdrawn.") else if (theirs) tr("Ihr seid verbündet.", "You are allied.") else tr("Das Angebot ist unterwegs.", "The offer is on its way."))
                },
                Ui.button(a, tr("Tribut: ${Alliance.TRIBUTE} Gold", "Tribute: ${Alliance.TRIBUTE} gold"), primary = false, enabled = g.gold >= Alliance.TRIBUTE) { act(g.sendTribute(p.seat, Tribute.GOLD), tr("Der Tribut ist unterwegs.", "The tribute is on its way.")) },
            ), 4f)
            if (pact) continue
            s.add(Ui.button(a, tr("Feldzug gegen ${p.name}", "Campaign against ${p.name}"), enabled = team.isNotEmpty()) {
                act(launch(g.marchOnPeer(team, p.seat)), tr("Der Feldzug bricht auf.", "The campaign sets out."), close = true)
                exTeam.clear()
            }, 4f)
        }
    }

    /** Diplomatie mit einem Kult: Ansehen, Tribut und Haltung (nur im Einzelspiel, solange sein Herzstein steht). */
    private fun diplomacy(s: Sheet, n: de.taymaerz.abyssal.core.Npc) {
        if (!g.solo || !n.standing) return
        val reg = g.regardOf(n)
        s.para(tr("Ansehen $reg von 100 · Waffenruhe ab ${Alliance.TRUCE_AT}, Bündnis ab ${Alliance.ALLY_AT}", "Regard $reg of 100 · truce from ${Alliance.TRUCE_AT}, alliance from ${Alliance.ALLY_AT}") +
            (g.grudgeOf(n)?.let { tr("\nErzfeind: ${it.name}. Fällt dessen Herzstein durch dich, steigt dein Ansehen um 40.", "\nNemesis: ${it.name}. If you shatter that Heartstone, your regard rises by 40.") } ?: ""),
            if (reg >= Alliance.ALLY_AT) Pal.GOOD else if (reg >= Alliance.TRUCE_AT) Pal.GOLD else Pal.DIM, 12.5f)
        s.add(buttons(*Tribute.entries.map { t ->
            Ui.button(a, "${Alliance.TRIBUTE} ${t.label}\n+${g.tributeRegard(t)}", primary = false, enabled = n.giftDay != g.day) { act(g.payTribute(n, t), tr("Der Tribut kommt an.", "The tribute arrives.")) }
        }.toTypedArray()), 4f)
        s.para(tr("Tribut einmal am Tag. ${(g.tributeFee * 100).toInt()} % gehen unterwegs verloren", "Tribute once a day. ${(g.tributeFee * 100).toInt()} % is lost on the way") +
            (if (g.tributeFee > Alliance.FEE_MARKET) tr(", mit einem Markt nur ${(Alliance.FEE_MARKET * 100).toInt()} %.", ", only ${(Alliance.FEE_MARKET * 100).toInt()} % with a market.") else "."), Pal.MUTED, 12f)
        val hostile = de.taymaerz.abyssal.core.Npc.State.HOSTILE; val truce = de.taymaerz.abyssal.core.Npc.State.TRUCE; val ally = de.taymaerz.abyssal.core.Npc.State.ALLY
        fun offer(to: de.taymaerz.abyssal.core.Npc.State, label: String, done: String) {
            val why = g.stanceProblem(n, to)
            s.add(Ui.button(a, label, enabled = why == null) { act(g.setStance(n, to), done) }, 4f)
            if (why != null) s.para(why, Pal.MUTED, 12f)
        }
        if (n.state == hostile) offer(truce, tr("Waffenruhe anbieten", "Offer a truce"), tr("Die Waffen ruhen.", "Arms are laid down."))
        if (n.state == truce) offer(ally, tr("Bündnis schließen", "Seal an alliance"), tr("Ihr seid verbündet.", "You are allied."))
        if (n.state != hostile) s.add(Ui.button(a, tr("Krieg erklären", "Declare war"), primary = false) {
            confirm(tr("Krieg erklären?", "Declare war?"), tr("Du brichst den Pakt mit ${n.name}. Dein Ansehen sinkt bei allen Kulten, angreifen kannst du erst morgen.", "You break the pact with ${n.name}. Your regard drops with every cult, and you can only attack tomorrow."),
                tr("Krieg", "War")) { act(g.setStance(n, hostile), tr("Der Krieg ist erklärt.", "War is declared.")) }
        }, 4f)
    }

    /** Ein Kult im Neutrum: Lage, Angriff über die Treppe und die Wahl nach dem Sieg. */
    private fun npcSection(s: Sheet, team: List<de.taymaerz.abyssal.core.Creature>, n: de.taymaerz.abyssal.core.Npc) {
        s.section(if (g.npcs.size > 1) tr("Neutrum ${n.index + 1} von ${g.npcs.size}", "Neutrum ${n.index + 1} of ${g.npcs.size}") else tr("Kult im Neutrum", "Cult in the Neutrum"))
        s.add(Ui.button(a, tr("Auf der Karte zeigen", "Show on the map"), primary = false) { a.sheet?.close(); a.gameView.focus(n.heartX + 0.5f, n.heartY + 0.5f) }, 4f)
        when (n.state) {
            de.taymaerz.abyssal.core.Npc.State.HOSTILE -> {
                s.add(Ui.card(a, iconPreview(Icon.SKULL, null, Pal.DANGER), n.name,
                    tr("Feindlich · Herzstein ${n.heartHp.toInt()}/${de.taymaerz.abyssal.core.Npc.HEART_HP.toInt()} · Stärke ${n.strength.toInt()} · Wachen ${n.garrison} · Forschung ${n.techs().size}",
                        "Hostile · Heartstone ${n.heartHp.toInt()}/${de.taymaerz.abyssal.core.Npc.HEART_HP.toInt()} · strength ${n.strength.toInt()} · guards ${n.garrison} · research ${n.techs().size}"),
                    state = stateChip(tr("Feind", "enemy"), Pal.DANGER)) {})
                val sortie = g.sortie
                if (sortie != null && sortie.foe != n) s.para(tr("Dein Feldzug ist gerade gegen ${sortie.target} unterwegs.", "Your campaign is currently out against ${sortie.target}."), Pal.MUTED, 12f)
                else if (g.npcLinked(n)) {
                    if (sortie != null) {
                        val where = when (sortie.phase) {
                            de.taymaerz.abyssal.core.RaidPhase.OUT -> tr("marschiert durch den Stollen", "marching through the tunnel")
                            de.taymaerz.abyssal.core.RaidPhase.SIEGE -> tr("kämpft in seiner Halle", "fighting in its hall")
                            else -> tr("auf dem Heimweg", "on the way home")
                        }
                        s.add(liveText({ val r = g.sortie; if (r == null) tr("Der Feldzug ist zurück.", "The campaign is back.") else
                            tr("Feldzug: ${r.members.size} Kreaturen · $where · ${r.kills} erschlagen · ${r.heartDealt.toInt()} Schaden am Herzstein",
                                "Campaign: ${r.members.size} creatures · $where · ${r.kills} slain · ${r.heartDealt.toInt()} damage to the Heartstone") }, 13f, Pal.GOLD))
                        s.add(Ui.button(a, tr("Zurückrufen", "Recall"), primary = false, enabled = sortie.phase != de.taymaerz.abyssal.core.RaidPhase.HOME) {
                            act(g.recallSortie(), tr("Sie kehren um.", "They turn back."))
                        }, 4f)
                    } else {
                        s.para(if (team.isEmpty()) tr("Ein Stollen verbindet dein Gebiet mit seiner Halle. Wähle oben bis zu ${de.taymaerz.abyssal.core.Warfront.SORTIE_MAX} Kreaturen: Sie marschieren hindurch, kämpfen gegen seine Wachen und schlagen auf seinen Herzstein. Wer fällt, kommt verwundet heim.",
                                "A tunnel links your land to its hall. Choose up to ${de.taymaerz.abyssal.core.Warfront.SORTIE_MAX} creatures above: they march through, fight its guards and strike its Heartstone. Whoever falls comes home wounded.")
                            else tr("${team.size} Kreaturen bereit. ${n.guards.size} Wachen stehen in der Halle.", "${team.size} creatures ready. ${n.guards.size} guards stand in the hall."), Pal.MUTED, 12f)
                        if (team.isNotEmpty()) towerChoice(s)
                        s.add(Ui.button(a, tr("Feldzug durch den Stollen", "March through the tunnel"), enabled = team.isNotEmpty()) {
                            act(launch(g.marchOnNpc(team, n)), tr("Der Feldzug bricht auf.", "The campaign sets out."), close = true)
                            exTeam.clear()
                        }, 4f)
                    }
                } else {
                    val done = n.assaultDay == g.day
                    s.para(when {
                        done -> tr("Heute wurde schon angegriffen.", "An assault was already made today.")
                        team.isEmpty() -> tr("Kein Stollen führt hin. Wähle oben 1–3 Kreaturen: Sie steigen über die Treppe in seine Halle.", "No tunnel leads there. Choose 1–3 creatures above: they climb the stairs into its hall.")
                        else -> tr("Angriff mit dieser Zelle: ${(g.npcAssaultChance(team, n) * 100).toInt()} % Erfolg. Scheitert er, kommt sie verwundet zurück.", "Assault with this cell: ${(g.npcAssaultChance(team, n) * 100).toInt()} % success. If it fails, the cell returns wounded.")
                    }, Pal.MUTED, 12f)
                    s.add(Ui.button(a, tr("Über die Treppe angreifen", "Assault via the stairs"), enabled = team.isNotEmpty() && !done) {
                        act(g.assaultNpc(team, System.currentTimeMillis(), n), tr("Die Zelle steigt hinab.", "The cell descends."), close = true)
                        exTeam.clear()
                    }, 4f)
                }
            }
            de.taymaerz.abyssal.core.Npc.State.TRUCE, de.taymaerz.abyssal.core.Npc.State.ALLY -> {
                val ally = n.state == de.taymaerz.abyssal.core.Npc.State.ALLY
                s.add(Ui.card(a, iconPreview(Icon.HEART, null, if (ally) Pal.GOOD else Pal.GOLD), n.name,
                    (if (ally) tr("Schickt zu jeder Welle Helfer, hält die Lichtwacht aus seiner Treppe fern und schlägt täglich gegen eure Feinde.", "Sends helpers for every wave, keeps the Lightwatch out of its stairs and strikes your enemies daily.")
                    else tr("Greift dich nicht an, hilft dir aber auch nicht.", "Does not attack you, but does not help either.")) +
                        tr("\nHerzstein ${n.heartHp.toInt()} · Stärke ${n.strength.toInt()}", "\nHeartstone ${n.heartHp.toInt()} · strength ${n.strength.toInt()}"),
                    state = stateChip(if (ally) tr("Verbündet", "ally") else tr("Waffenruhe", "truce"), if (ally) Pal.GOOD else Pal.GOLD)) {})
            }
            de.taymaerz.abyssal.core.Npc.State.DEFEATED -> {
                s.para(tr("Sein Herzstein ist zerstört. Was geschieht mit ${n.name}?", "Its Heartstone is destroyed. What becomes of ${n.name}?"), Pal.GOLD, 14f)
                for (o in g.npcChoice(n).options) s.add(Ui.card(a, null, o.label, o.detail, sound = false) { act(o.apply(g), tr("Es ist entschieden.", "It is decided."), close = true) }, 6f)
            }
            de.taymaerz.abyssal.core.Npc.State.RUINS -> {
                s.para(tr("Das Land ist deins. Neuen Herzstein zulassen?", "The land is yours. Allow a new Heartstone?"), Pal.GOLD, 15f)
                s.para(tr("Alles ist platt gemacht und frei bebaubar. Ja: Du gibst das Land zurück und ein leerer Herzstein entsteht, den ein Held besetzen kann (nur solange du dort nichts gebaut hast). Nein: Das Land bleibt endgültig deins.",
                    "Everything is levelled and free to build on. Yes: you give the land back and an empty Heartstone arises that a hero may claim (only while you have built nothing there). No: the land stays yours for good."), Pal.DIM, 12f)
                s.add(Ui.button(a, tr("Ja", "Yes"), primary = false) { act(g.allowNpcHeart(true, n), tr("Der Herzstein wartet.", "The Heartstone waits.")) }, 4f)
                s.add(Ui.button(a, tr("Nein", "No")) { act(g.allowNpcHeart(false, n), tr("Das Land gehört dir.", "The land is yours.")) }, 4f)
            }
            de.taymaerz.abyssal.core.Npc.State.ANNEXED -> s.para(tr("Übernommen: Sein Gebiet gehört dir, sein Volk gräbt dort, was du markierst (1,3× schnell). Von den Völkern darf dort nur der ${n.faction.label} bauen.", "Annexed: its land is yours, its people dig what you mark there (1.3× fast). Of all peoples, only the ${n.faction.label} may build there."), Pal.GOOD, 12f)
            de.taymaerz.abyssal.core.Npc.State.PUPPET, de.taymaerz.abyssal.core.Npc.State.NEUTRAL -> {
                val puppet = n.state == de.taymaerz.abyssal.core.Npc.State.PUPPET
                val col = when { n.loyalty >= 50 -> Pal.GOOD; n.loyalty >= 0 -> Pal.GOLD; else -> Pal.DANGER }
                s.add(Ui.card(a, iconPreview(if (puppet) Icon.STAR else Icon.CANDLE, null, col), n.name,
                    (if (puppet) tr("Marionettenstaat unter ${n.ruler}", "Puppet state under ${n.ruler}") else tr("Neutral · gegründet von ${n.founder?.label} (${n.ruler})", "Neutral · founded by ${n.founder?.label} (${n.ruler})")) +
                        tr("\n${n.style?.label}: ${n.style?.info}\nLoyalität ${n.loyalty} %", "\n${n.style?.label}: ${n.style?.info}\nLoyalty ${n.loyalty} %"),
                    state = stateChip("${n.loyalty} %", col)) {})
                s.para(if (puppet) tr("Er zahlt täglich Steuern, wie viel, entscheidet er selbst. ${n.towers.size} Speerschleudern sichern Treppe und Grenze. Seine Treue folgt deiner Hingabe (über 50 steigt sie, darunter sinkt sie). Steuern und Verbündete hängen an ihr. Fällt sie unter 0, sagt er sich los.",
                        "He pays taxes daily, how much is up to him. ${n.towers.size} bolt throwers guard stairs and border. His loyalty follows your devotion (above 50 it rises, below it falls). Taxes and allies depend on it. Below 0 it breaks away.")
                    else tr("Allen gegenüber neutral. Ab ${de.taymaerz.abyssal.core.Npc.JOIN_LOYALTY} % Loyalität schließt sie sich dir als Marionettenstaat an. Ihre Treue folgt deiner Hingabe.",
                        "Neutral to everyone. At ${de.taymaerz.abyssal.core.Npc.JOIN_LOYALTY} % loyalty it joins you as a puppet state. Its loyalty follows your devotion."), Pal.MUTED, 12f)
                s.add(Ui.button(a, tr("Geschenk: ${de.taymaerz.abyssal.core.Npc.GIFT_GOLD.toInt()} Gold → +${de.taymaerz.abyssal.core.Npc.GIFT_LOYALTY} % Loyalität", "Gift: ${de.taymaerz.abyssal.core.Npc.GIFT_GOLD.toInt()} gold → +${de.taymaerz.abyssal.core.Npc.GIFT_LOYALTY} % loyalty"),
                    primary = false, enabled = n.giftDay != g.day && g.gold >= de.taymaerz.abyssal.core.Npc.GIFT_GOLD) {
                    act(g.giftNpc(n), tr("Das Geschenk kommt an.", "The gift arrives."))
                }, 4f)
            }
            de.taymaerz.abyssal.core.Npc.State.FOREIGN -> {
                val who = n.foreignName.ifBlank { tr("ein Mitspieler", "another player") }
                val (text, col) = when (n.foreignKind) {
                    de.taymaerz.abyssal.core.Npc.State.DEFEATED -> tr("$who hat seinen Herzstein zerstört und entscheidet gerade über sein Schicksal.", "$who destroyed its Heartstone and is deciding its fate.") to Pal.GOLD
                    de.taymaerz.abyssal.core.Npc.State.ANNEXED -> tr("Übernommen von $who: Gebiet, Truppen und Forschung gehören ihm.", "Annexed by $who: its land, troops and research are theirs.") to Pal.MUTED
                    de.taymaerz.abyssal.core.Npc.State.PUPPET -> tr("Marionettenstaat von $who unter ${n.ruler} – dir feindlich. Seine Trupps kommen seltener aus deiner Treppe. Fällt seine Treue zu $who, wird er neutral, und du kannst ihn umwerben.",
                        "Puppet state of $who under ${n.ruler} – hostile to you. Its squads climb out of your stairs less often. If its loyalty to $who fails, it turns neutral and you may court it.") to Pal.DANGER
                    de.taymaerz.abyssal.core.Npc.State.RUINS -> tr("Von $who vernichtet. Er entscheidet, ob ein neuer Herzstein entstehen darf.", "Annihilated by $who. They decide whether a new Heartstone may arise.") to Pal.MUTED
                    else -> tr("Das Neutrum gehört $who.", "The Neutrum belongs to $who.") to Pal.MUTED
                }
                s.add(Ui.card(a, iconPreview(Icon.SKULL, null, col), n.name, text, state = stateChip(who, col)) {})
            }
            de.taymaerz.abyssal.core.Npc.State.YOURS -> s.para(tr("Das Gebiet gehört dir. Markiere Fels, das alte Kultvolk gräbt ihn frei.", "The land is yours. Mark rock and the old cult folk dig it out."), Pal.GOOD, 12f)
            de.taymaerz.abyssal.core.Npc.State.VACANT -> {
                s.para(tr("Ein leerer Herzstein wartet auf einen Helden. Jeden Tag kann ihn ein fremder Held besetzen (${(de.taymaerz.abyssal.core.Npc.CLAIM_CHANCE * 100).toInt()} %) und eine neutrale Freistatt gründen.",
                    "An empty Heartstone waits for a hero. Each day a foreign hero may claim it (${(de.taymaerz.abyssal.core.Npc.CLAIM_CHANCE * 100).toInt()} %) and found a neutral free hold."), Pal.DIM, 12f)
                val hero = g.puppetHeroes().firstOrNull()
                val start = de.taymaerz.abyssal.core.Npc.startLoyalty(de.taymaerz.abyssal.core.Npc.Founder.PLAYER, g.devotion)
                s.add(Ui.card(a, iconPreview(Icon.STAR, null, Pal.GOLD), tr("Deinen Helden einsetzen", "Install your hero"),
                    if (hero != null) tr("${hero.name} verlässt dich und besetzt den Herzstein: ein Marionettenstaat (${de.taymaerz.abyssal.core.Npc.styleFor(hero).label}). Loyalität −30 % + Beliebtheit = $start %.",
                        "${hero.name} leaves you and claims the Heartstone: a puppet state (${de.taymaerz.abyssal.core.Npc.styleFor(hero).label}). Loyalty −30 % + popularity = $start %.")
                    else tr("Bedingung: ein Söldnerheld oder ein Veteran.", "Requires a mercenary hero or a veteran."),
                    enabled = hero != null) {
                    act(g.occupyNpcHeart(n), tr("Der Herzstein ist besetzt.", "The Heartstone is claimed."), close = true)
                })
            }
        }
    }

    /** Der Gegenkult: Lage, Überfall mit der gewählten Zelle, Tribut. */
    private fun rivalSection(s: Sheet, team: List<de.taymaerz.abyssal.core.Creature>) {
        val r = g.rival
        if (r.faction == null) return
        s.section(tr("Gegenkult", "Rival cult"))
        if (r.crushed) {
            s.add(Ui.card(a, iconPreview(Icon.SKULL, null, Pal.MUTED), r.name, tr("Zerschlagen. Ihre Hallen stehen leer. Siege ${r.playerWins} : ${r.rivalWins}.", "Crushed. Their halls stand empty. Victories ${r.playerWins} : ${r.rivalWins}."), enabled = false) {})
            return
        }
        val mood = when {
            r.truce(g.day) -> tr("Ruhe bis Tag ${r.truceUntilDay}", "calm until day ${r.truceUntilDay}") to Pal.GOOD
            r.hostility >= 60f -> tr("kampfbereit", "ready for war") to Pal.EMBER
            r.hostility >= 30f -> tr("lauernd", "lurking") to Pal.GOLD
            else -> tr("ruhig", "quiet") to Pal.DIM
        }
        val danger = if (g.rivalDefense() >= r.strength) tr("Deine Wachen halten ihnen stand.", "Your guards can hold them off.") else tr("Deine Wachen sind ihnen unterlegen.", "Your guards are outmatched.")
        s.add(Ui.card(a, iconPreview(Icon.CANDLE, null, Pal.EMBER), r.name,
            tr("${r.faction!!.label} · Stärke ${r.strength.toInt()} · Ruhm ${r.renown} (du ${g.renown})\nAbwehr ${g.rivalDefense().toInt()} · $danger\nSiege ${r.playerWins} : ${r.rivalWins}",
                "${r.faction!!.label} · strength ${r.strength.toInt()} · renown ${r.renown} (you ${g.renown})\nDefence ${g.rivalDefense().toInt()} · $danger\nVictories ${r.playerWins} : ${r.rivalWins}"),
            state = stateChip(mood.first, mood.second)) {})
        val chance = g.rivalRaidChance(team)
        val raided = r.raidedDay == g.day
        s.para(when {
            raided -> tr("Heute wurde schon ein Überfall gewagt.", "A raid was already attempted today.")
            team.isEmpty() -> tr("Wähle oben 1–3 Kreaturen für einen Überfall.", "Choose 1–3 creatures above for a raid.")
            else -> tr("Überfall mit dieser Zelle: ${(chance * 100).toInt()} % Erfolg. Scheitert er, kommt sie verwundet zurück.", "Raid with this cell: ${(chance * 100).toInt()} % success. If it fails, the cell returns wounded.")
        }, Pal.MUTED, 12f)
        s.add(Ui.button(a, tr("Gegenkult überfallen", "Raid the rival cult"), enabled = team.isNotEmpty() && !raided) {
            act(g.raidRival(team, System.currentTimeMillis()), tr("Die Zelle schlägt zu.", "The cell strikes."), close = true)
            exTeam.clear()
        }, 4f)
        s.add(Ui.button(a, tr("Tribut zahlen (${r.tributeCost()} Gold, ${de.taymaerz.abyssal.core.Rival.TRUCE_DAYS} Tage Ruhe)", "Pay tribute (${r.tributeCost()} gold, ${de.taymaerz.abyssal.core.Rival.TRUCE_DAYS} days of calm)"),
            primary = false, enabled = !r.truce(g.day) && g.gold >= r.tributeCost()) {
            act(g.payRivalTribute(), tr("Für ein paar Tage herrscht Ruhe.", "There will be calm for a few days."))
        }, 4f)
    }

    // =====================================================================
    // Markthalle
    // =====================================================================

    private var marketTab = 0
    private var orderMarkup = 1f

    private fun smallButton(label: String, onClick: () -> Unit) =
        Ui.button(a, label, primary = false, onClick = onClick).apply {
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f * Pal.textScale)
            minHeight = dp(36f)
            setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
        }

    // =====================================================================
    // Werke: Werft, Wasserbrutplatz, Markt, Taverne, Söldnergilde
    // =====================================================================

    private val worksTypes = listOf(BuildingType.WERFT, BuildingType.WASSERBRUT, BuildingType.MARKT, BuildingType.TAVERNE, BuildingType.SOELDNERGILDE,
        BuildingType.WAFFENSCHMIEDE, BuildingType.PFEILMACHEREI, BuildingType.KUGELGIESSEREI)
    fun hasWorksMenu(b: BuildingType) = b in worksTypes
    private var lastRumour: String? = null

    fun works(b: BuildingType) {
        open(Dock.BUILD) { s ->
            when (b) {
                BuildingType.WERFT -> shipyard(s)
                BuildingType.WASSERBRUT -> hatchery(s)
                BuildingType.MARKT -> bazaar(s)
                BuildingType.TAVERNE -> tavern(s)
                BuildingType.SOELDNERGILDE -> guildSheet(s)
                BuildingType.WAFFENSCHMIEDE -> smithy(s)
                BuildingType.PFEILMACHEREI -> munitions(s, false)
                BuildingType.KUGELGIESSEREI -> munitions(s, true)
                else -> s.para(b.info)
            }
            val others = worksTypes.filter { it != b && g.buildingCount(it) > 0 }
            if (others.isNotEmpty()) {
                s.section(tr("Weitere Häuser", "Other houses"))
                for (o in others) s.add(Ui.card(a, buildingPreview(o), o.label, o.info, onClick = { works(o) }))
            }
        }
    }

    /** Zauberbuch: eigene, allgemeine und erbeutete Zauber; Antippen wirkt sie oder legt sie auf die Leiste. */
    private var pinning = false
    fun spells() {
        open(Dock.SPELLS) { s ->
            val book = g.spellbook(); val bar = g.spellSlots()
            s.header(Icon.SPELL, tr("Zauberbuch", "Spellbook"), tr("${g.essence.toInt()} Essenz · ${book.size} von ${Spell.entries.size} Zaubern", "${g.essence.toInt()} essence · ${book.size} of ${Spell.entries.size} spells"))
            s.para(tr("Jedes Volk hat drei eigene Zauber. Zerschlägst du einen fremden Herzstein, gehören dir seine drei sofort und ohne Forschung. Ab ${Spell.MASTERY[0]} und ${Spell.MASTERY[1]} Würfen wird ein Zauber je 20 % stärker.",
                "Every people has three spells of its own. Shatter a foreign Heartstone and its three are yours at once, without research. After ${Spell.MASTERY[0]} and ${Spell.MASTERY[1]} casts a spell grows 20 % stronger each time."), Pal.DIM, 12.5f)
            if (g.waveFactor > 1) s.para(tr("Du hast einen Herzstein zerstört: Jede Welle ist dreimal so groß.", "You shattered a Heartstone: every wave is three times as large."), Pal.EMBER, 12.5f)
            s.section(tr("Antippen heißt …", "Tapping means …"))
            s.add(Ui.segmented(a, listOf(tr("Zaubern", "Cast"), tr("Auf die Leiste legen", "Put on the bar")), if (pinning) 1 else 0) { pinning = it == 1; refresh() })
            for (f in listOf(g.faction, null) + (book.mapNotNull { it.faction }.distinct() - g.faction)) {
                s.section(if (f == null) tr("Für alle Völker", "For every people") else if (f == g.faction) f.label else tr("Erbeutet: ${f.label}", "Captured: ${f.label}"))
                for (sp in Spell.of(f)) {
                    val why = g.spellBlock(sp); val lvl = g.spellLevel(sp); val n = g.spellCasts[sp] ?: 0
                    val next = Spell.MASTERY.getOrNull(lvl - 1)
                    s.add(Ui.card(a, PreviewView(a) { c, w, h, _ -> spellIcon(c, sp.motif, w / 2, h / 2, minOf(w, h) * 0.8f, if (why == null) 255 else 110) },
                        sp.label + (if (lvl > 1) " " + "I".repeat(lvl) else ""),
                        g.spellInfo(sp) + tr("\nUmkreis ${"%.1f".format(sp.radius).replace('.', ',')}", "\nRadius ${"%.1f".format(sp.radius)}") + (if (next != null) tr(" · Meisterschaft $n/$next", " · mastery $n/$next") else tr(" · gemeistert", " · mastered")) +
                            "\n„${sp.saying}“" + (why?.let { "\n$it" } ?: ""), costs(essence = sp.essence),
                        state = if (sp in bar) stateChip(tr("Leiste", "Bar"), Pal.GOLD) else null, enabled = why == null) {
                        when {
                            why != null -> a.toast(why)
                            pinning -> { g.pinSpell(sp); refresh() }
                            else -> { a.overlay.spellBarOpen = true; a.onSpell(sp); a.sheet?.close() }
                        }
                    })
                }
            }
            val shut = de.taymaerz.abyssal.core.Faction.entries.count { f -> f != g.faction && Spell.of(f).none { it in book } }
            s.para(tr("$shut weitere Völker hüten noch je drei Zauber.", "$shut more peoples still guard three spells each."), Pal.MUTED, 12.5f)
        }
    }

    private fun gearPreview(g: Gear) = worldPreview(18f) { c, _ -> pr.drawGearIcon(c, g) }
    private var gearTab = 0
    private var dressing: Body? = null

    /** Waffenschmiede: Aufträge, Lager und alle 25 Stücke. */
    private fun smithy(s: Sheet) {
        val y = g.armory
        s.header(Icon.ANVIL, BuildingType.WAFFENSCHMIEDE.label, tr("${g.basalt.toInt()} Basalt · ${g.gold.toInt()} Gold", "${g.basalt.toInt()} basalt · ${g.gold.toInt()} gold"))
        if (Coop.guest) { s.para(tr("Aufträge erteilt nur der Gastgeber.", "Only the host places orders."), Pal.MUTED, 12.5f); return }
        s.para(tr("Lege in der Ankleidekammer fest, wer was tragen soll. Sobald ein Stück fertig ist, geht die passende Einheit zwischen zwei Wellen selbst zur Schmiede und legt es an.",
            "Decide in the wardrobe who should wear what. Once a piece is ready, the matching unit walks to the smithy between waves and puts it on."), Pal.DIM, 12.5f)
        s.add(buttons(Ui.button(a, tr("Zur Ankleidekammer", "To the wardrobe")) { openWardrobe() }))
        s.section(tr("Aufträge", "Orders"))
        s.add(liveText({
            val now = y.queue.firstOrNull()
            if (now == null) tr("Der Amboss ist kalt.", "The anvil is cold.")
            else tr("${now.label}: noch ${kotlin.math.ceil(now.seconds - y.progress).toInt()} s", "${now.label}: ${kotlin.math.ceil(now.seconds - y.progress).toInt()} s left") +
                (if (y.queue.size > 1) tr(" · danach ", " · then ") + y.queue.drop(1).groupingBy { it }.eachCount().entries.joinToString(", ") { (k, n) -> if (n > 1) "$n× ${k.label}" else k.label } else "")
        }))
        s.add(Ui.segmented(a, listOf(tr("Nur auf Befehl", "Only on order"), tr("Fehlendes selbst schmieden", "Forge what is missing")), if (y.auto) 1 else 0) { y.auto = it == 1; refresh() })
        if (y.queue.isNotEmpty()) s.add(Ui.button(a, tr("Letzten Auftrag zurücknehmen", "Cancel the last order"), primary = false) { g.cancelForge(); refresh() })
        s.section(tr("Waren", "Wares"))
        s.add(Ui.segmented(a, GearSlot.entries.map { it.label }, gearTab) { gearTab = it; refresh() })
        for (p in Gear.entries.filter { it.slot.ordinal == gearTab }) {
            val n = y.count(p); val miss = g.missingGear(p)
            s.add(Ui.card(a, gearPreview(p), p.label, p.info + tr("\n${p.seconds.toInt()} s Arbeit", "\n${p.seconds.toInt()} s of work") + (if (miss > 0) tr(" · es fehlen noch $miss", " · $miss still missing") else ""),
                costs(basalt = p.basalt, gold = p.gold), state = if (n > 0) stateChip(tr("Lager $n", "Stock $n"), Pal.GOLD) else null, highlighted = miss > 0,
                enabled = g.basalt >= p.basalt && g.gold >= p.gold) { act(g.forge(p), tr("${p.label} in Auftrag.", "${p.label} ordered.")) })
        }
    }

    /** Ankleidekammer: links die Startausrüstung, rechts der Plan, darunter alles, was die Einheit tragen kann. */
    private fun wardrobe(s: Sheet) {
        s.para(tr("Was du hier wählst, gilt für alle Einheiten dieser Art. Die Waffenschmiede stellt es her, und jeder holt sich sein Stück selbst ab.",
            "What you choose here applies to every unit of this kind. The weapon smithy makes it, and everyone fetches their own piece."), Pal.DIM, 12.5f)
        if (Coop.guest) { s.para(tr("Einkleiden kann nur der Gastgeber.", "Only the host can dress the troops."), Pal.MUTED, 12.5f); return }
        if (g.buildingCount(BuildingType.WAFFENSCHMIEDE) == 0) s.para(tr("Noch steht keine Waffenschmiede. Du kannst schon planen, geschmiedet wird erst danach.", "There is no weapon smithy yet. You can plan already; forging starts once it stands."), Pal.EMBER, 12.5f)
        val wearers = g.creatures.filter { it.canWear() }
        val kinds = wearers.map { it.body }.distinct()
        if (kinds.isEmpty()) { s.para(tr("Noch niemand zum Einkleiden da.", "Nobody to dress yet."), Pal.MUTED, 12.5f); return }
        val b = dressing?.takeIf { it in kinds } ?: kinds.first()
        s.add(unitStrip(kinds.map { k -> Creature(0, k).apply { g.armory.wardrobe[k]?.let { arms = it.arms; mail = it.mail } } }) { dressing = it.body; refresh() })
        val plan = g.armory.loadout(b); val mine = wearers.filter { it.body == b }
        s.section(b.label)
        val dressed = Creature(0, b).apply { arms = plan.arms; mail = plan.mail }
        val plain = Creature(0, b)
        s.add(Ui.card(a, creaturePreview(plain), tr("Startausrüstung", "Starting gear"), tr("${b.stats.role.label} · Rüstung ${b.stats.armor.label}\nLeben ${plain.maxHp.toInt()} · Angriff ${"%.1f".format(plain.attack)} · ${plain.damageType.label} · Reichweite ${"%.1f".format(plain.range)}",
            "${b.stats.role.label} · armour ${b.stats.armor.label}\nHealth ${plain.maxHp.toInt()} · attack ${"%.1f".format(plain.attack)} · ${plain.damageType.label} · range ${"%.1f".format(plain.range)}"), onClick = null))
        val worn = mine.count { it.arms == plan.arms && it.mail == plan.mail }
        s.add(Ui.card(a, creaturePreview(dressed), tr("Dein Plan", "Your plan"), listOfNotNull(plan.arms, plan.mail).joinToString(" + ") { it.label }.ifEmpty { tr("Noch nichts gewählt", "Nothing chosen yet") } +
            tr("\nLeben ${dressed.maxHp.toInt()} · Angriff ${"%.1f".format(dressed.attack)} · ${dressed.damageType.label} · Reichweite ${"%.1f".format(dressed.range)}", "\nHealth ${dressed.maxHp.toInt()} · attack ${"%.1f".format(dressed.attack)} · ${dressed.damageType.label} · range ${"%.1f".format(dressed.range)}"),
            state = if (plan.empty) null else stateChip(tr("$worn/${mine.size} tragen es", "$worn/${mine.size} wear it"), if (worn == mine.size) Pal.GOOD else Pal.EMBER), onClick = null))
        for (mail in listOf(false, true)) {
            s.section(if (mail) GearSlot.RUESTUNG.label else tr("Waffe", "Weapon"))
            val now = if (mail) plan.mail else plan.arms
            if (now != null) s.add(Ui.button(a, tr("${now.label} ablegen", "Take off ${now.label}"), primary = false) { act(g.dress(b, null, mail)) })
            for (p in Gear.entries.filter { it.weapon != mail && it.fits(b) }) {
                val n = g.armory.count(p)
                s.add(Ui.card(a, creaturePreview(Creature(0, b).apply { if (mail) this.mail = p else arms = p }), p.label, p.info, costs(basalt = p.basalt, gold = p.gold),
                    state = if (p == now) stateChip(tr("gewählt", "chosen"), Pal.GOLD, fill = true) else if (n > 0) stateChip(tr("Lager $n", "Stock $n"), Pal.GOLD) else null, highlighted = p == now) { act(g.dress(b, p, mail)) })
            }
        }
    }

    /** Pfeilmacherei und Kugelgießerei: welche Sorte, wie viel im Lager. */
    private fun munitions(s: Sheet, shot: Boolean) {
        val y = g.armory; val house = if (shot) BuildingType.KUGELGIESSEREI else BuildingType.PFEILMACHEREI
        s.header(Icon.ANVIL, house.label, tr("${g.basalt.toInt()} Basalt · ${g.gold.toInt()} Gold", "${g.basalt.toInt()} basalt · ${g.gold.toInt()} gold"))
        if (Coop.guest) { s.para(tr("Die Werkstatt hört nur auf den Gastgeber.", "The workshop only listens to the host."), Pal.MUTED, 12.5f); return }
        s.para((if (shot) tr("Belagerer, Steinwerfer, Schleudern und Ballisten laden von selbst.", "Besiegers, hurlers, catapults and ballistas load by themselves.")
            else tr("Fernkämpfer legen von selbst auf. Wem die Wurfspeere ausgehen, der bekommt für ${Armory.BATCH} Pfeile einen neuen Satz.", "Ranged units nock by themselves. Whoever runs out of javelins gets a new set for ${Armory.BATCH} arrows.")) +
            tr(" Jede Werkstatt macht alle ${Armory.AMMO_SECONDS.toInt()} s ${Armory.BATCH} Stück und lagert ${Armory.STORE} je Sorte. Tippe an, was sie herstellen soll.", " Each workshop makes ${Armory.BATCH} every ${Armory.AMMO_SECONDS.toInt()} s and stores ${Armory.STORE} of each kind. Tap what it should make."), Pal.DIM, 12.5f)
        for (k in Ammo.entries.filter { it.shot == shot }) {
            val on = y.chosen(shot) == k
            s.add(Ui.card(a, iconPreview(if (k == Ammo.BRANDPFEIL || k == Ammo.BRANDKUGEL) Icon.FIRE else if (shot) Icon.BASALT else Icon.SWORD), k.label, k.info + tr("\nLager ${y.ammo[k.ordinal]}/${g.ammoCap(k)}", "\nStock ${y.ammo[k.ordinal]}/${g.ammoCap(k)}"),
                costs(basalt = k.basalt, gold = k.gold), state = if (on) stateChip(tr("wird gemacht", "in production"), Pal.GOLD, fill = true) else null, highlighted = on) { if (shot) y.shot = k else y.arrow = k; refresh() })
        }
    }

    private fun shipyard(s: Sheet) {
        s.header(Icon.ANVIL, BuildingType.WERFT.label, tr("Hafen: ${g.shipCount}/${g.shipCap} Schiffe", "Harbour: ${g.shipCount}/${g.shipCap} ships"))
        s.para(tr("Jede Werft fasst ${de.taymaerz.abyssal.core.Works.SHIPS_PER_YARD} Schiffe. Fischer und Händler arbeiten jeden Morgen, Galeeren beschießen Helden am Ufer, Fährkähne setzen deine Einheiten über (${g.ferrySeats} Plätze).",
            "Each shipyard holds ${de.taymaerz.abyssal.core.Works.SHIPS_PER_YARD} ships. Fishers and traders work every morning, galleys shoot heroes by the shore, ferry punts carry your units across (${g.ferrySeats} seats)."), Pal.DIM, 12.5f)
        for (t in de.taymaerz.abyssal.core.ShipType.entries) {
            val n = g.ships[t] ?: 0
            s.add(Ui.card(a, iconPreview(if (t == de.taymaerz.abyssal.core.ShipType.GALEERE) Icon.SWORD else if (t == de.taymaerz.abyssal.core.ShipType.FISCHERBOOT) Icon.FOOD else if (t == de.taymaerz.abyssal.core.ShipType.FAEHRE) Icon.FOLLOWERS else Icon.GOLD), t.label, t.info,
                costs(basalt = t.basalt, gold = t.gold), state = if (n > 0) stateChip("×$n", Pal.GOLD) else null, enabled = g.shipCount < g.shipCap) {
                act(g.buildShip(t), tr("${t.label} läuft vom Stapel.", "${t.label} launched."))
            })
        }
    }

    private fun hatchery(s: Sheet) {
        val yards = g.buildingCount(BuildingType.WASSERBRUT)
        val water = g.creatures.count { it.body in de.taymaerz.abyssal.core.Works.AQUATIC }
        s.header(Icon.EGG, BuildingType.WASSERBRUT.label, tr("Wassergeschöpfe: $water/${yards * de.taymaerz.abyssal.core.Works.WATER_PER_HATCHERY}", "Water creatures: $water/${yards * de.taymaerz.abyssal.core.Works.WATER_PER_HATCHERY}"))
        s.para(tr("Alle ${de.taymaerz.abyssal.core.Works.HATCH_SECONDS.toInt()} Sekunden schlüpft hier ein Wassergeschöpf (${de.taymaerz.abyssal.core.Works.HATCH_FOOD.toInt()} Nahrung), höchstens ${de.taymaerz.abyssal.core.Works.WATER_PER_HATCHERY} je Brutplatz. Am Ufer kämpfen sie mit +30 % Wucht.",
            "Every ${de.taymaerz.abyssal.core.Works.HATCH_SECONDS.toInt()} seconds a water creature hatches here (${de.taymaerz.abyssal.core.Works.HATCH_FOOD.toInt()} food), at most ${de.taymaerz.abyssal.core.Works.WATER_PER_HATCHERY} per hatchery. By the shore they fight with +30 % force."), Pal.DIM, 12.5f)
        for (b in de.taymaerz.abyssal.core.Works.AQUATIC) s.add(Ui.card(a, bodyPreview(b), b.label, b.info, onClick = null))
    }

    private fun bazaar(s: Sheet) {
        s.header(Icon.GOLD, BuildingType.MARKT.label, tr("${g.gold.toInt()} Gold", "${g.gold.toInt()} gold"))
        s.para(tr("Kaufe und verkaufe jeden Rohstoff. Feilschen deines Vorboten drückt die Preise.", "Buy and sell every resource. Your herald's haggling improves the prices."), Pal.DIM, 12.5f)
        for (w in de.taymaerz.abyssal.core.Ware.entries) {
            val lot = if (w == de.taymaerz.abyssal.core.Ware.RELIKT) 1 else 10
            val big = if (w == de.taymaerz.abyssal.core.Ware.RELIKT) 3 else 50
            s.section(w.label)
            s.para(tr("Kauf $lot: ${g.buyPrice(w, lot)} Gold · Verkauf $lot: ${g.sellPrice(w, lot)} Gold", "Buy $lot: ${g.buyPrice(w, lot)} gold · sell $lot: ${g.sellPrice(w, lot)} gold"), Pal.MUTED, 12f)
            s.add(buttons(
                Ui.button(a, "+$lot") { act(g.trade(w, lot, buy = true)) },
                Ui.button(a, "+$big") { act(g.trade(w, big, buy = true)) },
                Ui.button(a, "−$lot", primary = false) { act(g.trade(w, lot, buy = false)) },
                Ui.button(a, "−$big", primary = false) { act(g.trade(w, big, buy = false)) },
            ))
        }
    }

    /** Ausschank und das Fass für den Feind. */
    private fun drinks(s: Sheet) {
        s.section(tr("Ausschank", "Pouring"))
        s.add(Ui.segmented(a, de.taymaerz.abyssal.core.Pour.entries.map { it.label }, g.pour.ordinal) { g.pour = de.taymaerz.abyssal.core.Pour.entries[it]; refresh() })
        val folk = g.creatures.filter { !it.isHerald }
        s.para(tr("Je mehr ausgeschenkt wird, desto zufriedener sind alle – und desto mehr sind voll. Betrunkene laufen und schlagen nur mit 30 % Tempo. Schenken versorgen ${(g.pourShare() * 100).toInt()} %. Zufriedenheit im Schnitt ${if (folk.isEmpty()) 0 else folk.map { it.mind.cheer }.average().toInt()} von 100, betrunken: ${folk.count { it.mind.drunk > 0f }}.",
            "The more you pour, the happier everyone is – and the more are plastered. Drunks walk and strike at 30 % speed. Taverns serve ${(g.pourShare() * 100).toInt()} %. Average contentment ${if (folk.isEmpty()) 0 else folk.map { it.mind.cheer }.average().toInt()} of 100, drunk: ${folk.count { it.mind.drunk > 0f }}."), Pal.DIM, 12f)
        s.add(Ui.card(a, iconPreview(Icon.FIRE), tr("Dem Feind ein Fass schicken", "Send the enemy a keg"), tr("Bis zu ${de.taymaerz.abyssal.core.Moods.PER_KEG} Angreifer greifen zu, zwei von dreien sind danach 35 s lang betrunken.", "Up to ${de.taymaerz.abyssal.core.Moods.PER_KEG} attackers help themselves; two in three are drunk for 35 s."),
            costs(gold = de.taymaerz.abyssal.core.Moods.KEG_GOLD.toInt(), food = de.taymaerz.abyssal.core.Moods.KEG_FOOD.toInt()), state = if (g.kegSips > 0) stateChip(tr("${g.kegSips} Schluck", "${g.kegSips} sips"), Pal.GOLD) else null) { act(g.sendKeg(), tr("Prost!", "Cheers!")) })
    }

    private fun tavern(s: Sheet) {
        s.header(Icon.EYE, BuildingType.TAVERNE.label, tr("${g.gold.toInt()} Gold", "${g.gold.toInt()} gold"))
        s.para(tr("Wer genug zahlt, hört, was man sich erzählt.", "Pay enough and you hear what people say."), Pal.DIM, 12.5f)
        lastRumour?.let { s.para("„$it“", Pal.GOLD, 13.5f) }
        for (r in de.taymaerz.abyssal.core.Rumour.entries) {
            s.add(Ui.card(a, iconPreview(when (r) {
                de.taymaerz.abyssal.core.Rumour.FUNDORT -> Icon.MAP
                de.taymaerz.abyssal.core.Rumour.FEINDESLAND -> Icon.EYE
                de.taymaerz.abyssal.core.Rumour.WELLE -> Icon.SUN
            }), r.label, r.info, costs(gold = g.rumourPrice(r))) {
                val (ok, text) = g.buyRumour(r)
                if (ok) { lastRumour = text; refresh() } else a.toast(text)
            })
        }
    }

    private fun guildSheet(s: Sheet) {
        val gd = g.guild
        s.header(Icon.GOLD, gd.label, tr("Ruf ${g.reputation}/100 · Söldnerpreise ×${"%.2f".format(g.guildPriceFactor)} · Kasse ${gd.treasury.toInt()}",
            "Reputation ${g.reputation}/100 · mercenary prices ×${"%.2f".format(g.guildPriceFactor)} · chest ${gd.treasury.toInt()}"))
        if (gd.tier == 0) {
            s.para(tr("Die Gilde öffnet morgen früh ihre Tore.", "The guild opens its gates tomorrow morning."), Pal.MUTED, 12.5f)
            return
        }
        // Raubzug: schon die einfache Gilde zieht los (klein, jeden zweiten Tag)
        if (gd.tier >= 1) {
            s.section(tr("Raubzüge", "Raids"))
            s.add(liveText({
                val r = g.guild.raid
                if (r != null) {
                    val n = r.alive.size
                    val where = when (r.phase) {
                        de.taymaerz.abyssal.core.RaidPhase.OUT -> if (r.goal >= 0) tr("marschieren durch den Stollen", "marching through the tunnel") else tr("ziehen zum Tor", "marching to the gate")
                        de.taymaerz.abyssal.core.RaidPhase.AWAY -> tr("kämpfen im Feindesland (${r.awayLeft.toInt()} s)", "fighting in enemy land (${r.awayLeft.toInt()} s)")
                        de.taymaerz.abyssal.core.RaidPhase.SIEGE -> tr("stürmen die Halle des Kults (${r.heartDealt.toInt()} Schaden)", "storming the cult's hall (${r.heartDealt.toInt()} damage)")
                        de.taymaerz.abyssal.core.RaidPhase.HOME -> tr("rennen heim", "running home")
                    }
                    tr("Gegen ${r.target}: $n Söldner $where · ${r.kills}/${de.taymaerz.abyssal.core.Raids.KILLS} erschlagen, ${r.buildings} Bauwerke · Marktwert ${r.value.toInt()} Gold",
                        "Against ${r.target}: $n mercenaries $where · ${r.kills}/${de.taymaerz.abyssal.core.Raids.KILLS} slain, ${r.buildings} buildings · market value ${r.value.toInt()} gold")
                }
                else if (g.guild.nextRaidDay <= g.day) tr("Der nächste Raubzug bricht in Kürze auf.", "The next raid sets out shortly.")
                else tr("Nächster Raubzug an Tag ${g.guild.nextRaidDay}.", "Next raid on day ${g.guild.nextRaidDay}.")
            }))
            s.para(tr("Erfolgreich: ${gd.runs}" + (if (gd.tier == 2) " von ${Guild.RUNS_TO_GRAND} bis zur Großen Gilde" else "") + ". Beute: ${(Guild.LOOT_SHARE * 100).toInt()} % des Werts, davon ${(Guild.PLAYER_SHARE * 100).toInt()} % für dich.",
                "Successful: ${gd.runs}" + (if (gd.tier == 2) " of ${Guild.RUNS_TO_GRAND} to the Grand Guild" else "") + ". Spoils: ${(Guild.LOOT_SHARE * 100).toInt()} % of the value, ${(Guild.PLAYER_SHARE * 100).toInt()} % of that for you."), Pal.MUTED, 12f)
        }
        if (gd.tier == 1) {
            s.add(Ui.card(a, buildingPreview(BuildingType.SOELDNERGILDE), tr("Prunkvoll ausbauen", "Make it splendid"),
                tr("13 Söldner zur Wahl und tägliche, volle Raubzüge ins Feindesland. Die Gildenkasse zahlt mit.", "13 mercenaries to choose from and full daily raids into enemy land. The guild chest chips in."),
                costs(gold = g.upgradePrice)) { act(g.upgradeGuild(), tr("Die Gilde glänzt.", "The guild gleams.")) })
        }
        s.section(tr("Söldner zum Anheuern", "Mercenaries for hire"))
        val offers = g.guildOffers()
        if (offers.isEmpty()) s.para(tr("Alle angeheuert. Morgen kommen neue.", "All hired. New ones come tomorrow."), Pal.MUTED, 12f)
        for (b in offers.distinct()) {
            val n = offers.count { it == b }
            s.add(Ui.card(a, bodyPreview(b), b.label, tr("Stufe ${b.tier} · ${b.info}", "Tier ${b.tier} · ${b.info}"), costs(gold = g.hirePrice(b)),
                state = if (n > 1) stateChip("×$n", Pal.GOLD) else null) { act(g.hireMercenary(b), tr("${b.label} angeheuert.", "${b.label} hired.")) })
        }
        if (gd.tier >= 3) {
            s.section(tr("Elitetraining", "Elite training"))
            for (b in gd.elite.distinct()) s.add(Ui.card(a, bodyPreview(b), b.label, tr("Ausgebildet, erfahren, sofort kampfbereit.", "Trained, seasoned, ready to fight."), costs(gold = g.trainPrice(b))) {
                act(g.trainElite(b), tr("${b.label} ausgebildet.", "${b.label} trained."))
            })
            gd.heroOffer?.let { h ->
                s.section(tr("Held der Woche", "Hero of the week"))
                s.add(Ui.card(a, mercSpriteName(h.name)?.let { portrait(it) } ?: bodyPreview(h.look), h.name, tr("Ein Söldnerheld: 3,5-faches Leben, 2,8-facher Schaden.", "A mercenary hero: 3.5× health, 2.8× damage."), costs(gold = h.price)) {
                    act(g.hireHero(), tr("${h.name} schließt sich an.", "${h.name} joins."))
                })
            }
        }
        val targets = g.poachTargets()
        s.section(tr("Helden abwerben", "Poach heroes"))
        s.para(tr("Braucht Ruf ab ${Guild.HIGH_REPUTATION}, eine mindestens gleich große Gilde, ${g.poachPrice} Gold – und ${g.herald.name} muss beliebter sein als das Ziel (Beliebtheit ${g.herald.popularity}).",
            "Needs reputation ${Guild.HIGH_REPUTATION}+, a guild at least as large, ${g.poachPrice} gold – and ${g.herald.name} must be more popular than the target (popularity ${g.herald.popularity})."), Pal.MUTED, 12f)
        if (targets.isEmpty()) s.para(tr("Gerade kein feindlicher Held in Reichweite.", "No enemy hero within reach right now."), Pal.MUTED, 12f)
        for (t in targets) {
            val problem = g.poachProblem(t)
            s.add(Ui.card(a, iconPreview(Icon.SWORD), t.name, tr("Dient ${t.owner} · Beliebtheit ${t.popularity} · Gildenstufe ${t.guildTier}", "Serves ${t.owner} · popularity ${t.popularity} · guild tier ${t.guildTier}") + (problem?.let { "\n$it" } ?: ""),
                costs(gold = g.poachPrice), enabled = problem == null) { act(g.poach(t.key)) })
        }
    }

    fun market() {
        g.ensureMarket()
        open(null) { s ->
            s.header(
                Icon.RELIC, tr("Markthalle", "Trade Hall"),
                tr("Kleinode ${g.artifacts.size}/${Artifact.entries.size} · ${g.gold.toInt()} Gold · Tag ${g.day}",
                    "Curios ${g.artifacts.size}/${Artifact.entries.size} · ${g.gold.toInt()} gold · day ${g.day}"),
            )
            val locked = g.marketLockedMessage()
            if (locked != null) {
                s.para(locked, Pal.EMBER, 13.5f)
                s.para(tr("Dann hängen hier jeden Tag Kleinode und Söldner fremder Kulte aus, und Sammler schreiben dir Angebote in die Post. Kleinode sammelst du über den ganzen Spielstand.", "From then on curios and mercenaries of foreign cults hang here every day, and collectors write you offers. You collect curios across the whole run."), Pal.DIM, 12.5f)
                return@open
            }
            s.para(tr("Der Marktplatz anderer Kulte: links das Brett mit den Angeboten des Tages, in der Post Angebote an dich. Kleinode bleiben und wirken dauerhaft – verkaufst du eines, ist der Vorteil fort.", "The marketplace of other cults: the board holds today's offers, the mail holds offers to you. Curios stay and work permanently – sell one and the benefit is gone."), Pal.DIM, 12.5f)
            s.setTabs(
                listOf(tr("Markt", "Market"), tr("Gesuche", "Orders"), tr("Sammlung", "Collection"), tr("Post", "Mail") + " (${g.marketOffers.size})"),
                marketTab,
            ) { marketTab = it; refresh(); s.scrollToTop() }
            when (marketTab) {
                0 -> marketBoard(s)
                1 -> marketOrders(s)
                2 -> marketCollection(s)
                else -> marketMail(s)
            }
        }
    }

    private fun marketBoard(s: Sheet) {
        s.section(tr("Heute am Brett", "On the board today"))
        if (g.marketListings.isEmpty()) s.para(tr("Alles leergekauft. Morgen hängt Neues aus.", "Bought empty. New offers tomorrow."), Pal.MUTED, 12.5f)
        for (l in g.marketListings.toList()) {
            val art = l.artifact
            val body = l.body
            if (art != null) {
                val value = Market.value(art, g.marketMood).toInt()
                s.add(Ui.card(
                    a, artifactPreview(art), art.label,
                    tr("${art.rarity.label} · ${art.effect}\n${l.seller} · Marktwert $value Gold",
                        "${art.rarity.label} · ${art.effect}\n${l.seller} · market value $value gold"),
                    costs(gold = l.price.toInt()),
                    state = if (g.gold >= l.price) stateChip(tr("kaufen", "buy"), Pal.GOLD) else stateChip(tr("zu teuer", "too dear"), Pal.MUTED),
                    enabled = g.gold >= l.price,
                ) { act(g.buyListing(l), tr("Gekauft: ${l.label}", "Bought: ${l.label}")) })
            } else if (body != null) {
                s.add(Ui.card(
                    a, bodyPreview(body), body.label,
                    tr("Söldner aus ${body.faction.label} · Stufe ${body.tier}\n${body.info}\n${l.seller}",
                        "Mercenary of ${body.faction.label} · tier ${body.tier}\n${body.info}\n${l.seller}"),
                    costs(gold = l.price.toInt()),
                    state = if (g.gold >= l.price) stateChip(tr("anwerben", "hire"), Pal.GOLD) else stateChip(tr("zu teuer", "too dear"), Pal.MUTED),
                    enabled = g.gold >= l.price,
                ) { act(g.buyListing(l), tr("Angeworben: ${l.label}", "Hired: ${l.label}")) })
            }
        }
        s.para(tr("Das Brett wechselt jeden Tag und die Preise schwanken. Wer ein bestimmtes Kleinod will, stellt unter Gesuche ein Gesuch mit eigenem Preis.", "The board changes daily and prices move. If you want a particular curio, place an order with your own price under Orders."), Pal.MUTED, 12f)
    }

    private fun marketOrders(s: Sheet) {
        s.para(tr("Ein Gesuch wird sofort bezahlt. Ist der Preis gut, liefert jemand innerhalb von bis zu ${Market.ORDER_DAYS} Tagen; sonst kommt das Gold zurück. Höchstens ${Market.MAX_ORDERS} Gesuche gleichzeitig.", "An order is paid up front. If the price is good, someone delivers within ${Market.ORDER_DAYS} days at most; otherwise the gold comes back. At most ${Market.MAX_ORDERS} orders at once."), Pal.DIM, 12.5f)
        if (g.marketOrders.isNotEmpty()) {
            s.section(tr("Meine Gesuche", "My orders"))
            for (o in g.marketOrders.toList()) {
                val value = Market.value(o.artifact, g.marketMood).toInt()
                s.add(Ui.card(
                    a, artifactPreview(o.artifact), o.artifact.label,
                    tr("Geboten: ${o.price.toInt()} Gold · Marktwert $value Gold · noch ${o.daysLeft} Tag(e)",
                        "Offered: ${o.price.toInt()} gold · market value $value gold · ${o.daysLeft} day(s) left"),
                    state = smallButton(tr("Zurückziehen", "Withdraw")) { g.cancelOrder(o); refresh() },
                    highlighted = true, onClick = null,
                ))
            }
        }
        s.section(tr("Preis", "Price"))
        val markups = listOf(0.8f, 1f, 1.1f, 1.25f)
        s.add(Ui.segmented(a, listOf("−20 %", tr("Marktwert", "Market"), "+10 %", "+25 %"), markups.indexOf(orderMarkup).coerceAtLeast(0)) {
            orderMarkup = markups[it]; refresh()
        })
        s.para(tr("Ein niedriger Preis wird selten erfüllt, ein hoher fast immer. Sofort kaufen geht nur am Brett.", "A low price is rarely met, a high one almost always. Buying instantly only works on the board."), Pal.MUTED, 12f)
        s.section(tr("Fehlende Kleinode", "Missing curios"))
        val missing = Artifact.entries.filter { it !in g.artifacts }.sortedWith(compareBy({ it.rarity.ordinal }, { it.value }))
        if (missing.isEmpty()) s.para(tr("Die Sammlung ist vollständig. Respekt.", "The collection is complete. Respect."), Pal.GOOD, 13f)
        for (art in missing) {
            val price = g.orderPrice(art, orderMarkup).toInt()
            val running = g.marketOrders.any { it.artifact == art }
            s.add(Ui.card(
                a, artifactPreview(art), art.label,
                tr("${art.rarity.label} · ${art.effect} · Wert ${Market.value(art, g.marketMood).toInt()} Gold",
                    "${art.rarity.label} · ${art.effect} · value ${Market.value(art, g.marketMood).toInt()} gold"),
                costs(gold = price),
                state = if (running) stateChip(tr("läuft", "running"), Pal.BLUE) else null,
                enabled = !running && g.gold >= price && g.marketOrders.size < Market.MAX_ORDERS,
            ) { act(g.placeOrder(art, orderMarkup), tr("Gesuch aufgegeben: ${art.label}", "Order placed: ${art.label}")) })
        }
    }

    private fun marketCollection(s: Sheet) {
        val owned = g.artifacts.sortedWith(compareByDescending<Artifact> { it.rarity.ordinal }.thenByDescending { it.value })
        s.para(tr("Alles, was im Berg liegt, wirkt dauerhaft – ${owned.size}/${Artifact.entries.size} gesammelt. Ein Verkauf bringt ${(Market.INSTANT_SELL * 100).toInt()} % des Marktwerts und kostet den Vorteil.", "Everything in the mountain works permanently – ${owned.size}/${Artifact.entries.size} collected. A sale brings ${(Market.INSTANT_SELL * 100).toInt()} % of the market value and costs you the benefit."), Pal.DIM, 12.5f)
        if (owned.isEmpty()) s.para(tr("Noch kein Kleinod. Brett und Post sind der schnellste Weg zum ersten.", "No curio yet. The board and the mail are the fastest way to the first one."), Pal.MUTED, 12.5f)
        for (art in owned) {
            val price = (Market.value(art, g.marketMood) * Market.INSTANT_SELL).toInt()
            s.add(Ui.card(
                a, artifactPreview(art), art.label,
                tr("${art.rarity.label} · ▲ ${art.effect}\n${art.info}", "${art.rarity.label} · ▲ ${art.effect}\n${art.info}"),
                state = smallButton(tr("Für $price Gold", "For $price gold")) {
                    act(g.sellArtifact(art), tr("Verkauft: ${art.label}", "Sold: ${art.label}"))
                },
                highlighted = true, onClick = null,
            ))
        }
        val missing = Artifact.entries.filter { it !in g.artifacts }
        if (missing.isEmpty()) return
        s.section(tr("Noch nicht gesammelt (${missing.size})", "Not collected yet (${missing.size})"))
        for (art in missing.sortedWith(compareBy({ it.rarity.ordinal }, { it.value }))) {
            s.add(Ui.card(
                a, iconPreview(Icon.LOCK, Pal.MUTED, Pal.MUTED), art.label,
                tr("${art.rarity.label} · ${art.effect}", "${art.rarity.label} · ${art.effect}"),
                enabled = false, onClick = null,
            ))
        }
    }

    private fun marketMail(s: Sheet) {
        s.para(tr("Sammler und fremde Kulte schreiben dir. Die Post füllt sich jeden Tag neu (höchstens ${Market.MAX_MAIL} Angebote), offene Angebote verfallen nach ${Market.OFFER_DAYS} Tagen.", "Collectors and foreign cults write to you. The mail refills every day (at most ${Market.MAX_MAIL} offers); open offers expire after ${Market.OFFER_DAYS} days."), Pal.DIM, 12.5f)
        if (g.marketOffers.isEmpty()) {
            s.para(tr("Nichts in der Post.", "Nothing in the mail."), Pal.MUTED, 13f)
            return
        }
        for (o in g.marketOffers.toList()) {
            val art = o.artifact
            val body = o.body
            if (o.bid && art != null) {
                val value = Market.value(art, g.marketMood).toInt()
                s.add(Ui.card(
                    a, iconPreview(Icon.GOLD, null, Pal.GOLD), tr("${o.who} will ${art.label}", "${o.who} wants ${art.label}"),
                    tr("Bietet ${o.price.toInt()} Gold (Marktwert $value). Das Kleinod verlässt dafür die Sammlung. Gültig bis Tag ${o.day}.",
                        "Offers ${o.price.toInt()} gold (market value $value). The curio leaves the collection for it. Valid until day ${o.day}."),
                    state = smallButton(tr("Ablehnen", "Decline")) { g.declineOffer(o); refresh() },
                    highlighted = o.price > value,
                ) { act(g.acceptOffer(o), tr("Verkauft: ${art.label}", "Sold: ${art.label}")) })
            } else if (body != null) {
                s.add(Ui.card(
                    a, bodyPreview(body), tr("${o.who} bietet ${body.label}", "${o.who} offers ${body.label}"),
                    tr("Söldner aus ${body.faction.label} · Stufe ${body.tier} · ${o.price.toInt()} Gold\nGültig bis Tag ${o.day}.",
                        "Mercenary of ${body.faction.label} · tier ${body.tier} · ${o.price.toInt()} gold\nValid until day ${o.day}."),
                    costs(gold = o.price.toInt()),
                    state = smallButton(tr("Ablehnen", "Decline")) { g.declineOffer(o); refresh() },
                    enabled = g.gold >= o.price,
                ) { act(g.acceptOffer(o), tr("Angeworben: ${body.label}", "Hired: ${body.label}")) })
            } else if (art != null) {
                s.add(Ui.card(
                    a, artifactPreview(art), tr("${o.who} bietet ${art.label}", "${o.who} offers ${art.label}"),
                    tr("${art.rarity.label} · ${art.effect} · ${o.price.toInt()} Gold\nGültig bis Tag ${o.day}.",
                        "${art.rarity.label} · ${art.effect} · ${o.price.toInt()} gold\nValid until day ${o.day}."),
                    costs(gold = o.price.toInt()),
                    state = smallButton(tr("Ablehnen", "Decline")) { g.declineOffer(o); refresh() },
                    enabled = g.gold >= o.price,
                ) { act(g.acceptOffer(o), tr("Gekauft: ${art.label}", "Bought: ${art.label}")) })
            }
        }
    }

    // =====================================================================
    // Menü, Handbuch, Karten, Bestätigung
    // =====================================================================

    fun menu() {
        open(null) { s ->
            s.folding = true
            s.header(Icon.MENU, "Velthar", tr("Alpha ${a.packageManager.getPackageInfo(a.packageName, 0).versionName} · Tag ${g.day} · Basis ${g.baseLives}/${de.taymaerz.abyssal.core.Balance.BASE_LIVES} · Integrität ${g.baseIntegrity.toInt()} %", "Alpha ${a.packageManager.getPackageInfo(a.packageName, 0).versionName} · day ${g.day} · base ${g.baseLives}/${de.taymaerz.abyssal.core.Balance.BASE_LIVES} · integrity ${g.baseIntegrity.toInt()} %"))
            fun item(icon: Icon, title: String, desc: String, state: View? = null, onClick: () -> Unit) =
                s.add(Ui.card(a, iconPreview(icon), title, desc, state = state, onClick = onClick))
            item(Icon.PLAY, tr("Fortsetzen", "Continue"), tr("Zurück in den Berg.", "Back into the mountain.")) { a.sheet?.close() }
            s.section(tr("Dein Bund", "Your Covenant"), open = true)
            item(Icon.STAR, g.herald.name + (if (g.herald.freePoints > 0) " ★${g.herald.freePoints}" else ""), tr("Stufe ${g.herald.level} von ${Herald.MAX_LEVEL} · Gefolge ${g.warbandSize()}/${g.herald.warbandCap}", "Level ${g.herald.level} of ${Herald.MAX_LEVEL} · retinue ${g.warbandSize()}/${g.herald.warbandCap}")) { herald() }
            item(Icon.BRAIN, tr("Siege", "Victories"), if (g.inAfterlife || g.solo && g.winRule == WinRule.VERNICHTUNG) g.winRule.info else tr("Drei Wege zum Sieg: Wellen, Technologie, Wirtschaft.", "Three paths to victory: waves, technology, economy.")) { goals() }
            item(Icon.SWORD, tr("Fraktion", "Faction"), g.faction.label + " · " + g.faction.system) { factionInfo() }
            if (g.marketOpen) item(
                Icon.RELIC, tr("Markthalle", "Trade Hall"),
                if (g.marketOpen)
                    tr("Kleinode ${g.artifacts.size}/${Artifact.entries.size} · ${g.marketOffers.size} Angebote in der Post · ${g.marketOrders.size} Gesuche",
                        "Curios ${g.artifacts.size}/${Artifact.entries.size} · ${g.marketOffers.size} offers in the mail · ${g.marketOrders.size} orders")
                else tr("Öffnet nach der ersten geschlagenen Welle.", "Opens after the first wave is beaten."),
                state = if (g.marketOpen && g.marketOffers.isNotEmpty()) stateChip("${g.marketOffers.size}", Pal.GOLD, fill = true) else null,
            ) { market() }
            item(Icon.BOOK, tr("Chronik", "Chronicle"), tr("Was bisher geschah. ${a.chronicle.size} Einträge.", "What has happened so far. ${a.chronicle.size} entries.")) { chronicle() }
            s.section(tr("Nachschlagen", "Look things up"))
            item(Icon.BOOK, tr("Handbuch", "Handbook"), tr("Alle Regeln zum Nachlesen.", "All the rules to look up.")) { handbook() }
            item(Icon.CANDLE, tr("Tipps wiederholen", "Repeat tips"), tr("Grubba erklärt alles noch einmal.", "Grubba explains everything again.")) { a.resetTips(); a.sheet?.close(); a.toast(tr("Grubba erzählt wieder.", "Grubba is talking again.")) }
            s.section(tr("Mit anderen", "With others"))
            item(Icon.FOLLOWERS, tr("Koop-Kampagne", "Co-op campaign"),
                when (Coop.role) {
                    Coop.Role.HOST -> tr("Offen · Code ${Coop.code} · ${Coop.guests.size} Mitwächter", "Open · code ${Coop.code} · ${Coop.guests.size} watchers")
                    Coop.Role.GUEST -> tr("Mitwächter bei ${Coop.hostName}", "Watcher with ${Coop.hostName}")
                    Coop.Role.NONE -> tr("Gemeinsam denselben Herzstein verteidigen.", "Defend the same Heartstone together.")
                },
                state = if (Coop.active) stateChip(tr("aktiv", "active"), Pal.GOOD, fill = true) else null,
            ) { coop() }
            item(Icon.SWORD, tr("Mehrspieler", "Multiplayer"),
                when (Pvp.phase) {
                    Pvp.Phase.SEARCH -> tr("Sucht Gegner … ${Pvp.waited} s", "Searching … ${Pvp.waited} s")
                    Pvp.Phase.LOBBY -> tr("Raum ${Pvp.code} · ${Pvp.players.size} Spieler · wartet auf Start", "Room ${Pvp.code} · ${Pvp.players.size} players · waiting to start")
                    Pvp.Phase.MATCH -> tr("Im Spiel · ${Pvp.players.size} Spieler", "In game · ${Pvp.players.size} players")
                    Pvp.Phase.NONE -> tr("Spiel suchen oder Raum öffnen. Nimm ein Dorf ein.", "Find a match or open a room. Take a village.")
                },
                state = if (Pvp.active) stateChip(tr("aktiv", "active"), Pal.GOOD, fill = true) else null,
            ) { pvp() }
            item(Icon.STAR, tr("Spielerprofil", "Player profile"), tr("${Profiles.active.name} · Level ${Profiles.active.level}. Skills, Statistik, Meilensteine.", "${Profiles.active.name} · level ${Profiles.active.level}. Skills, statistics, milestones.")) { profile() }
            s.section(tr("Spiel", "Game"))
            item(Icon.GEAR, tr("Einstellungen", "Settings"), tr("Musik, Geräusche, Vibration, Effekte, Grubba.", "Music, sounds, vibration, effects, Grubba, language.")) { settings() }
            item(Icon.TABLET, tr("Nach Update suchen", "Check for updates"), tr("Fragt GitHub nach einem neueren Build.", "Asks GitHub for a newer build.")) { a.sheet?.close(); a.checkForUpdates(false) }
            item(Icon.MOON, tr("Titelbildschirm", "Title screen"), tr("Das Spiel wird gespeichert.", "The game is saved.")) { a.sheet?.close(); a.showTitle() }
            item(Icon.SKULL, tr("Neues Spiel", "New game"), tr("Beginnt einen neuen Bund. Der jetzige geht verloren.", "Starts a new Covenant. The current one is lost.")) {
                confirm(tr("Neues Spiel beginnen?", "Start a new game?"), tr("Dein bisheriger Bund geht dabei verloren.", "Your current Covenant will be lost."), tr("Neu beginnen", "Start over")) { newGameSetup(a::startNewGame) }
            }
        }
    }

    /** Alles, was gemeldet wurde, zum Nachlesen – die neuesten zuerst. */
    fun chronicle() {
        open(null) { s ->
            s.header(Icon.BOOK, tr("Chronik", "Chronicle"), tr("Was bisher geschah", "What has happened so far"))
            if (a.chronicle.isEmpty()) s.para(tr("Noch ist nichts geschehen.", "Nothing has happened yet."), Pal.DIM)
            for ((day, c) in a.chronicle.asReversed()) s.add(Ui.card(a, iconPreview(a.overlay.iconFor(c), null, when (c.kind) { CardKind.GOOD -> Pal.GOOD; CardKind.BAD -> Pal.DANGER; else -> Pal.GOLD }), c.title,
                tr("Tag $day", "Day $day") + "\n" + c.text.replace("**", ""), sound = false, onClick = null))
        }
    }

    /** Eingabefeld für Name, Code und Server (Koop, PvP). */
    private fun field(value: String, hint: String, max: Int, caps: Boolean, set: (String) -> Unit) = android.widget.EditText(a).apply {
        setText(value); this.hint = hint; isSingleLine = true
        inputType = android.text.InputType.TYPE_CLASS_TEXT or (if (caps) android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS else android.text.InputType.TYPE_TEXT_VARIATION_URI)
        filters = arrayOf(android.text.InputFilter.LengthFilter(max))
        setTextColor(Pal.TEXT); setHintTextColor(Pal.MUTED); typeface = Pal.SANS_BOLD
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f * Pal.textScale)
        background = Ui.panelBg(a, 10f, android.graphics.Color.parseColor("#1F1A16"), android.graphics.Color.parseColor("#181410"), Pal.BORDER, 1f)
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) { set(e?.toString() ?: "") }
        })
    }

    /** Koop-Kampagne: eigene Partie öffnen, beitreten oder verlassen. */
    fun coop() {
        val prefs = a.prefs
        var name = prefs.getString("mpName", null) ?: ""
        var server = prefs.getString("mpServer", null) ?: Online.DEFAULT_SERVER
        var code = ""
        fun remember() = prefs.edit().putString("mpName", name.trim()).putString("mpServer", server.trim()).apply()
        open(null) { s ->
            s.header(Icon.FOLLOWERS, tr("Koop-Kampagne", "Co-op campaign"), tr("Bis zu vier Spieler, ein Herzstein.", "Up to four players, one Heartstone."))
            when (Coop.role) {
                Coop.Role.HOST -> {
                    s.add(Ui.text(a, Coop.code, 40f, Pal.GOLD, bold = true).apply { gravity = android.view.Gravity.CENTER; letterSpacing = 0.2f })
                    s.para(tr("Gib diesen Code weiter. Mitwächter sehen deinen Berg live und helfen auf der Karte: graben, Räume, bauen, Fallen, Zauber, Hand. Forschung, Kult, Zellen und Kreaturen bleiben bei dir.",
                        "Share this code. Watchers see your mountain live and help on the map: digging, rooms, building, traps, spells, the hand. Research, cult, cells and creatures stay with you."), Pal.DIM, 13f)
                    s.section(tr("Mitwächter", "Watchers"))
                    s.add(liveText({ if (Coop.guests.isEmpty()) tr("Noch niemand – warte auf Beitritte …", "Nobody yet – waiting for someone to join …") else Coop.guests.joinToString(" · ") }, 14f))
                    Coop.problem?.let { s.para(it, Pal.EMBER, 12f) }
                    s.add(Ui.button(a, tr("Code teilen", "Share code"), primary = false) { TurnAlerts.share(a, Coop.code, tr("Koop-Kampagne", "Co-op campaign")) }, 6f)
                    s.add(Ui.button(a, tr("Koop beenden", "End co-op")) { a.leaveCoop(); refresh() }, 4f)
                }
                Coop.Role.GUEST -> {
                    s.para(tr("Du wachst mit ${Coop.hostName} über den Herzstein. Deine Aktionen auf der Karte gehen an ${Coop.hostName}; dein eigener Spielstand ruht so lange.",
                        "You keep watch over the Heartstone with ${Coop.hostName}. Your actions on the map go to ${Coop.hostName}; your own save rests meanwhile."), Pal.DIM, 13f)
                    s.add(liveText({ tr("Dabei: ", "Present: ") + (listOf(Coop.hostName) + Coop.guests).joinToString(" · ") }, 14f))
                    Coop.problem?.let { s.para(it, Pal.EMBER, 12f) }
                    s.add(Ui.button(a, tr("Verlassen und zum eigenen Bund", "Leave and return to your Covenant")) { a.leaveCoop(); a.sheet?.close() }, 6f)
                }
                Coop.Role.NONE -> {
                    s.section(tr("Dein Name", "Your name"))
                    s.add(field(name, tr("Name", "Name"), 20, false) { name = it })
                    s.section(tr("Eigene Partie öffnen", "Open your game"))
                    s.para(tr("Dein jetziger Bund wird geteilt. Du bleibst Gastgeber und dein Gerät rechnet.", "Your current Covenant is shared. You stay host and your device runs the simulation."), Pal.DIM, 12f)
                    s.add(Ui.button(a, tr("Als Gastgeber öffnen", "Open as host"), enabled = g.factionChosen) {
                        remember()
                        Coop.host(server, name.trim().ifEmpty { tr("Gastgeber", "Host") }) { err -> if (err != null) a.toast(err) else refresh() }
                    }, 4f)
                    s.section(tr("Beitreten", "Join"))
                    s.add(field(code, "ABCDE", 5, true) { code = it.uppercase() })
                    s.add(Ui.button(a, tr("Als Mitwächter beitreten", "Join as watcher")) {
                        if (code.trim().length != 5) { a.toast(tr("Der Code hat fünf Zeichen.", "The code has five characters.")); return@button }
                        remember()
                        a.joinCoop(server, code, name.trim().ifEmpty { tr("Wächter", "Watcher") }) { err -> if (err != null) a.toast(err) else { a.sheet?.close(); a.toast(tr("Du wachst jetzt mit.", "You are keeping watch now.")) } }
                    }, 6f)
                    s.section(tr("Server", "Server"))
                    s.add(field(server, Online.DEFAULT_SERVER, 120, false) { server = it })
                }
            }
        }
    }

    /** Multiplayer PvP: Raum öffnen, beitreten, starten, Mitspieler sehen, verlassen. */
    fun pvp() {
        val prefs = a.prefs
        var name = prefs.getString("mpName", null) ?: ""
        var server = prefs.getString("mpServer", null) ?: Online.DEFAULT_SERVER
        var code = ""
        fun remember() = prefs.edit().putString("mpName", name.trim()).putString("mpServer", server.trim()).apply()
        fun roster(): String = Pvp.players.joinToString("\n") { p ->
            val me = if (p.seat == Pvp.seat) tr(" (du)", " (you)") else ""
            val host = if (p.seat == 0) tr(" · Gastgeber", " · host") else ""
            val state = when {
                p.left -> tr(" · gegangen", " · left")
                Pvp.inMatch -> tr(" · Tag ${p.day} · Welle ${p.wave} · Herz ${p.heart} · Ruhm ${p.renown}", " · day ${p.day} · wave ${p.wave} · heart ${p.heart} · renown ${p.renown}") + if (p.over) tr(" · fertig", " · done") else ""
                else -> ""
            }
            "${p.seat + 1}. ${p.name}$me$host$state"
        }.ifEmpty { tr("Verbinde …", "Connecting …") }
        val n = de.taymaerz.abyssal.core.PvpLayout
        val lengths = listOf("short" to tr("Kurz", "Short"), "normal" to tr("Normal", "Normal"), "long" to tr("Lang", "Long"), "epic" to tr("Episch", "Epic"))
        var length = prefs.getString("mpLength", null) ?: "normal"
        var size = prefs.getInt("mpSize", 2)
        fun lengthLabel(k: String) = lengths.firstOrNull { it.first == k }?.second ?: k
        open(null) { s ->
            s.header(Icon.SWORD, tr("Mehrspieler", "Multiplayer"), tr("Nimm ein Dorf ein – gegen Menschen oder KI.", "Take a village – against people or AI."))
            when (Pvp.phase) {
                Pvp.Phase.SEARCH -> {
                    s.para(tr("Suche Gegner auf deiner Stufe …", "Looking for opponents at your level …"), Pal.GOLD, 15f)
                    s.add(liveText({ tr("Gewartet: ${Pvp.waited} s · Suchfenster ±${Pvp.window} Elo · ${Pvp.queue} in der Schlange\nNach 30 s füllt die KI die freien Plätze auf.",
                        "Waited: ${Pvp.waited} s · search window ±${Pvp.window} Elo · ${Pvp.queue} in queue\nAfter 30 s the AI fills the free seats.") }, 13f))
                    Pvp.problem?.let { s.para(it, Pal.EMBER, 12f) }
                    s.add(Ui.button(a, tr("Suche abbrechen", "Cancel search"), primary = false) { Pvp.cancelSearch(); refresh() }, 6f)
                }
                Pvp.Phase.LOBBY -> {
                    s.add(Ui.text(a, Pvp.code, 40f, Pal.GOLD, bold = true).apply { gravity = android.view.Gravity.CENTER; letterSpacing = 0.2f })
                    s.para(tr("Gib den Code weiter. Jeder baut sein Dorf; Stollen verbinden alle Dörfer mit dem Kult im Neutrum. Wer zuerst ein Dorf einnimmt, gewinnt.",
                        "Share the code. Everyone builds a village; tunnels link every village to the cult in the Neutrum. Whoever takes a village first wins."), Pal.DIM, 13f)
                    s.section(tr("Spieler", "Players"))
                    s.add(liveText({ roster() + (if (Pvp.ai > 0) "\n" + tr("+ ${Pvp.ai} KI-Dörfer", "+ ${Pvp.ai} AI villages") else "") }, 14f))
                    s.add(liveText({ val p = (Pvp.players.size + Pvp.ai).coerceAtLeast(1); tr("Karte: $p Dörfer, ${n.neutrumCount(p)} Neutren · Länge ${lengthLabel(Pvp.length)}", "Map: $p villages, ${n.neutrumCount(p)} Neutra · length ${lengthLabel(Pvp.length)}") }, 12f))
                    Pvp.problem?.let { s.para(it, Pal.EMBER, 12f) }
                    if (Pvp.host) {
                        s.section(tr("KI-Gegner", "AI opponents"))
                        s.add(buttons(
                            Ui.button(a, "−", primary = false, enabled = Pvp.ai > 0) { Pvp.setAi(Pvp.ai - 1) { err -> if (err != null) a.toast(err); refresh() } },
                            Ui.button(a, "+", primary = false, enabled = Pvp.players.size + Pvp.ai < n.MAX_PLAYERS) { Pvp.setAi(Pvp.ai + 1) { err -> if (err != null) a.toast(err); refresh() } },
                        ), 4f)
                    }
                    s.add(Ui.button(a, tr("Code teilen", "Share code"), primary = false) { TurnAlerts.share(a, Pvp.code, tr("Herzstein Mehrspieler", "Herzstein multiplayer")) }, 6f)
                    if (Pvp.host) s.add(Ui.button(a, tr("Spiel starten", "Start game")) {
                        Pvp.start { err -> if (err != null) a.toast(err) else a.toast(tr("Startet …", "Starting …")) }
                    }, 4f)
                    else s.para(tr("Warte, bis ${Pvp.nameOf(0)} startet …", "Waiting for ${Pvp.nameOf(0)} to start …"), Pal.MUTED, 12f)
                    s.add(Ui.button(a, tr("Raum verlassen", "Leave room"), primary = false) { a.leavePvp(); refresh() }, 4f)
                }
                Pvp.Phase.MATCH -> {
                    s.para(tr("Ziel: Nimm ein Dorf ein – zerschlage seinen Herzstein. Stollen führen von jedem Dorf zum Kult im Neutrum und weiter zu allen anderen. Feldzüge schickst du im Zellen-Menü los.",
                        "Goal: take a village – shatter its Heartstone. Tunnels lead from every village to the cult in the Neutrum and on to all the others. Send campaigns from the cells menu."), Pal.DIM, 13f)
                    s.section(tr("Spieler", "Players"))
                    s.add(liveText({ roster() + g.villages.joinToString("") { "\n${it.seat + 1}. ${it.name} · " + (if (it.hostile) tr("Herz ${it.heartHp.toInt()}", "heart ${it.heartHp.toInt()}") else tr("erobert", "taken")) } }, 14f))
                    Pvp.problem?.let { s.para(it, Pal.EMBER, 12f) }
                    s.add(Ui.button(a, tr("Partie verlassen und zum eigenen Bund", "Leave the match and return to your Covenant")) { a.leavePvp(); a.sheet?.close() }, 6f)
                }
                Pvp.Phase.NONE -> {
                    if (a.keptMatch() != null) s.add(Ui.button(a, tr("Zurück ins laufende Spiel", "Back to the running game")) { resumeMatch() }, 6f)
                    s.section(tr("Dein Name", "Your name"))
                    s.add(field(name, tr("Name (zählt für die Rangliste)", "Name (counts for the leaderboard)"), 20, false) { name = it })
                    s.section(tr("Spiellänge", "Game length"))
                    for ((k, label) in lengths) s.add(Ui.button(a, label + (if (k == length) " ✓" else ""), primary = k == length) { length = k; prefs.edit().putString("mpLength", k).apply(); refresh() }, 4f)
                    s.section(tr("Spieler je Partie", "Players per match"))
                    s.add(buttons(*(2..n.MAX_PLAYERS).map { k -> Ui.button(a, "$k" + (if (k == size) " ✓" else ""), primary = k == size) { size = k; prefs.edit().putInt("mpSize", k).apply(); refresh() } }.toTypedArray()), 4f)
                    s.add(Ui.button(a, tr("Spiel suchen", "Find a match")) {
                        remember(); a.prepareForPvp()
                        Pvp.search(server, name.trim().ifEmpty { tr("Spieler", "Player") }, length, size) { err -> if (err != null) a.toast(err) else refresh() }
                    }, 8f)
                    s.para(tr("Gegner auf deiner Stufe (Elo). Findet sich nach 30 s niemand, übernehmen KI-Dörfer die freien Plätze – sie bauen, forschen und greifen an wie Menschen.",
                        "Opponents at your level (Elo). If nobody turns up within 30 s, AI villages take the free seats – they build, research and attack like people."), Pal.DIM, 12f)
                    s.section(tr("Eigener Raum", "Private room"))
                    s.add(Ui.button(a, tr("Raum öffnen", "Open a room"), primary = false) {
                        remember(); a.prepareForPvp()
                        Pvp.create(server, name.trim().ifEmpty { tr("Spieler 1", "Player 1") }, length) { err -> if (err != null) a.toast(err) else refresh() }
                    }, 4f)
                    s.add(field(code, "ABCDE", 5, true) { code = it.uppercase() })
                    s.add(Ui.button(a, tr("Beitreten", "Join"), primary = false) {
                        if (code.trim().length != 5) { a.toast(tr("Der Code hat fünf Zeichen.", "The code has five characters.")); return@button }
                        remember(); a.prepareForPvp()
                        Pvp.join(server, code, name.trim().ifEmpty { tr("Spieler", "Player") }) { err -> if (err != null) a.toast(err) else refresh() }
                    }, 6f)
                    s.section(tr("Server", "Server"))
                    s.add(field(server, Online.DEFAULT_SERVER, 120, false) { server = it })
                }
            }
        }
    }

    /** Alles, was sich einstellen lässt. Erreichbar aus dem Menü und vom Titelbild. */
    // =====================================================================
    // Kreaturenlabor (Hauptmenü): bis zu drei eigene Kreaturen basteln
    // =====================================================================

    fun labDesigns(): List<CreatureDesign> = CreatureDesign.listFromJson(a.prefs.getString("creatureDesigns", null))
    private fun saveLabDesigns(list: List<CreatureDesign>) {
        a.prefs.edit().putString("creatureDesigns", CreatureDesign.listToJson(list)).apply()
        a.syncDesigns()
    }

    private fun craftedPreview(d: CreatureDesign) = creaturePreview(Creature(0, d.look).apply { craft = Crafted(d); hp = maxHp })

    private fun craftSummary(d: CreatureDesign): String {
        val st = d.stats
        val s = st.stats
        return tr("${d.a.label} × ${d.b.label} · ${d.faction.label}\nLeben ${s.hp.toInt()} · Angriff ${s.attack.toInt()} · Tempo ${"%.1f".format(s.speed)} · Reichweite ${"%.1f".format(s.range)} · ${s.armor.label}\n" +
            "${st.heads} Kopf · ${st.hands} Hände" + (if (st.tail) " · Schwanz" else "") + (if (st.wings) " · Flügel" else "") +
            (if (d.chosen.isNotEmpty()) "\nGaben: " + d.chosen.joinToString(", ") { it.label } else ""),
            "${d.a.label} × ${d.b.label} · ${d.faction.label}\nHealth ${s.hp.toInt()} · attack ${s.attack.toInt()} · speed ${"%.1f".format(s.speed)} · range ${"%.1f".format(s.range)} · ${s.armor.label}\n" +
            "${st.heads} head · ${st.hands} hands" + (if (st.tail) " · tail" else "") + (if (st.wings) " · wings" else "") +
            (if (d.chosen.isNotEmpty()) "\nGifts: " + d.chosen.joinToString(", ") { it.label } else ""))
    }

    fun creatureLab() {
        open(null) { s ->
            val list = labDesigns()
            s.header(Icon.FUSION, tr("Kreaturenlabor", "Creature Lab"), tr("${list.size} von ${CreatureDesign.MAX_DESIGNS} Kreaturen", "${list.size} of ${CreatureDesign.MAX_DESIGNS} creatures"))
            s.para(tr("Nimm zwei Urwesen und bestimme für jedes Körperteil, von welchem es stammt. Die Teile bestimmen Werte, Köpfe und greifende Hände – und damit, wie viele Helme und Waffen die Kreatur später tragen kann. Danach wählst du bis zu ${CreatureDesign.MAX_GIFTS} Gaben aus Körperteilen und Fraktion. Im Spiel brütest du sie am Fusionsaltar aus.",
                "Take two primal beasts and choose for every body part which one it comes from. The parts set the stats, heads and grasping hands – and so how many helmets and weapons the creature can carry later. Then pick up to ${CreatureDesign.MAX_GIFTS} gifts from body parts and faction. In game you hatch them at the fusion altar."), Pal.DIM, 12.5f)
            for (d in list) {
                s.add(Ui.card(a, craftedPreview(d), d.name, craftSummary(d), onClick = { creatureEditor(d, 0) }))
                s.add(buttons(
                    Ui.button(a, tr("Bearbeiten", "Edit"), primary = false) { creatureEditor(d, 0) },
                    Ui.button(a, tr("Löschen", "Delete"), primary = false) {
                        confirm(tr("${d.name} löschen?", "Delete ${d.name}?"), tr("Der Entwurf geht verloren. Bereits ausgebrütete Kreaturen bleiben.", "The design is lost. Creatures already hatched remain."), tr("Löschen", "Delete")) {
                            saveLabDesigns(labDesigns().filter { it.id != d.id }); creatureLab()
                        }
                    },
                ), 2f)
            }
            if (list.size < CreatureDesign.MAX_DESIGNS) s.add(Ui.button(a, tr("Neue Kreatur basteln", "Craft a new creature")) {
                creatureEditor(CreatureDesign.starter("lab-${System.currentTimeMillis()}", if (a.game.factionChosen) a.game.faction else Faction.BUND), 0)
            }, 8f)
            if (a.inGame) s.add(Ui.button(a, tr("Zurück zur Fusion", "Back to fusion"), primary = false) { openFusion() }, 4f)
        }
    }

    internal fun creatureEditor(start: CreatureDesign, step: Int) {
        var d = start
        open(null) { s ->
            fun set(n: CreatureDesign) { d = n.pruned(); creatureEditor(d, step) }
            s.header(Icon.FUSION, if (step == 0) tr("Körper", "Body") else tr("Gaben", "Gifts"), d.name)
            s.add(craftedPreview(d), 2f)
            s.para(craftSummary(d), Pal.DIM, 12.5f)
            if (step == 0) {
                s.section(tr("Name", "Name"))
                s.add(field(d.name, tr("Name", "Name"), 24, false) { d = d.copy(name = it) })
                fun cycler(label: String, value: String, prev: () -> Unit, next: () -> Unit) {
                    s.section(label)
                    s.add(buttons(Ui.button(a, "◀", primary = false) { prev() }, Ui.text(a, value, 14f, Pal.TEXT, bold = true).apply { gravity = android.view.Gravity.CENTER }, Ui.button(a, "▶", primary = false) { next() }))
                }
                val sp = Species.entries; val fa = Faction.entries
                cycler(tr("Fraktion (bestimmt eine Gabe)", "Faction (grants one gift)"), d.faction.label,
                    { set(d.copy(faction = fa[(d.faction.ordinal - 1 + fa.size) % fa.size])) }, { set(d.copy(faction = fa[(d.faction.ordinal + 1) % fa.size])) })
                cycler(tr("Urwesen A", "Beast A"), d.a.label, { set(d.copy(a = sp[(d.a.ordinal - 1 + sp.size) % sp.size])) }, { set(d.copy(a = sp[(d.a.ordinal + 1) % sp.size])) })
                cycler(tr("Urwesen B", "Beast B"), d.b.label, { set(d.copy(b = sp[(d.b.ordinal - 1 + sp.size) % sp.size])) }, { set(d.copy(b = sp[(d.b.ordinal + 1) % sp.size])) })
                s.section(tr("Körperteile", "Body parts"))
                for (slot in PartSlot.entries) {
                    val fromB = slot in d.fromB
                    s.para(slot.label, Pal.GOLD, 12f)
                    s.add(buttons(
                        Ui.button(a, "A: " + d.a.partName(slot), primary = !fromB) { set(d.copy(fromB = d.fromB - slot)) },
                        Ui.button(a, "B: " + d.b.partName(slot), primary = fromB) { set(d.copy(fromB = d.fromB + slot)) },
                    ))
                }
                s.add(buttons(
                    Ui.button(a, tr("Zurück", "Back"), primary = false) { creatureLab() },
                    Ui.button(a, tr("Weiter: Gaben", "Next: gifts")) { creatureEditor(d, 1) },
                ), 10f)
            } else {
                s.para(tr("Wähle bis zu ${CreatureDesign.MAX_GIFTS} Gaben. Zur Wahl stehen die Gaben der gewählten Körperteile und die deiner Fraktion.",
                    "Choose up to ${CreatureDesign.MAX_GIFTS} gifts. You can pick from the gifts of the chosen body parts and of your faction."), Pal.DIM, 12.5f)
                for (gf in d.available) {
                    val on = gf.key in d.gifts
                    val from = if (gf.key.startsWith("faction.")) d.faction.label else {
                        val (sp, sl) = gf.key.split(".").let { Species.valueOf(it[0]) to PartSlot.valueOf(it[1]) }
                        "${sl.label} · ${sp.label}"
                    }
                    s.add(Ui.card(a, iconPreview(Icon.STAR), gf.label, "$from\n${gf.kind.label}: ${gf.info}",
                        state = stateChip(if (on) "✓" else "", if (on) Pal.GOOD else Pal.MUTED, fill = on), sound = false) {
                        if (on) set(d.copy(gifts = d.gifts - gf.key))
                        else if (d.gifts.size >= CreatureDesign.MAX_GIFTS) a.toast(tr("Höchstens ${CreatureDesign.MAX_GIFTS} Gaben.", "At most ${CreatureDesign.MAX_GIFTS} gifts."))
                        else set(d.copy(gifts = d.gifts + gf.key))
                    })
                }
                s.add(buttons(
                    Ui.button(a, tr("Zurück", "Back"), primary = false) { creatureEditor(d, 0) },
                    Ui.button(a, tr("Kreatur speichern", "Save creature")) {
                        d.problem()?.let { a.toast(it); return@button }
                        val list = labDesigns().toMutableList()
                        val i = list.indexOfFirst { it.id == d.id }
                        if (i >= 0) list[i] = d else if (list.size < CreatureDesign.MAX_DESIGNS) list += d else { a.toast(tr("Es passen nur ${CreatureDesign.MAX_DESIGNS} Kreaturen ins Labor.", "Only ${CreatureDesign.MAX_DESIGNS} creatures fit in the lab.")); return@button }
                        saveLabDesigns(list)
                        a.toast(tr("${d.name} gespeichert.", "${d.name} saved."))
                        creatureLab()
                    },
                ), 10f)
            }
        }
    }

    /** Im Spiel: die Entwürfe ausbrüten und die gebastelten Kreaturen ausrüsten. */
    private fun labSection(s: Sheet) {
        val crafted = g.creatures.filter { it.craft != null }
        if (crafted.isEmpty() && g.settlementLevel < 2) return
        if (crafted.isEmpty()) {
            s.add(Ui.card(a, iconPreview(Icon.FUSION, null, Pal.VIOLET), tr("Fusion: eigene Kreaturen basteln", "Fusion: craft your own creatures"),
                tr("Zwei Urwesen verschmelzen, Einheiten vereinen, Dämonen-Aspekte – alles im Reiter Fusion.", "Fuse two primal beasts, combine units, demonic aspects – all in the Fusion tab."),
                state = stateChip(tr("Fusion", "Fusion"), Pal.VIOLET, fill = true)) { openFusion() })
            return
        }
        s.section(tr("Gebastelte Kreaturen", "Crafted creatures"))
        for (c in crafted) {
            val cr = c.craft!!
            s.add(Ui.card(a, creaturePreview(c), c.name, tr("${cr.design.name} · Leben ${c.hp.toInt()}/${c.maxHp.toInt()} · Angriff ${c.attack.toInt()} · ${cr.worn.size} Teile angelegt · Tasche ${Inventory.BAG - cr.inv.freeBag}/${Inventory.BAG}",
                "${cr.design.name} · health ${c.hp.toInt()}/${c.maxHp.toInt()} · attack ${c.attack.toInt()} · ${cr.worn.size} items worn · bag ${Inventory.BAG - cr.inv.freeBag}/${Inventory.BAG}"),
                state = stateChip(tr("Inventar", "Inventory"), Pal.GOLD, fill = true)) { inventory(c) })
        }
    }

    private enum class BagMode { ANLEGEN, VERKAUFEN, WEGWERFEN }
    private var bagMode = BagMode.ANLEGEN

    /** Farbe nach Wert, wie Metallstufen: Bronze, Eisen, Gold, Runen. */
    private fun itemColor(i: Item): Int = when {
        i.gold < 50 -> Color.parseColor("#B07A48")
        i.gold < 150 -> Color.parseColor("#B8C0C8")
        i.gold < 300 -> Pal.GOLD
        else -> Color.parseColor("#7FD0FF")
    }

    /** Ein Feld im Inventar: Symbol und Kurzname. */
    private fun itemCell(item: Item?, empty: String, size: Float, onTap: (() -> Unit)?): View {
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = Ui.panelBg(a, 8f, Color.parseColor("#3A2F26"), Color.parseColor("#2A221C"), if (item != null) itemColor(item) else Pal.BORDER, if (item != null) 1.6f else 1f)
            setPadding(dp(2f), dp(2f), dp(2f), dp(2f))
            if (onTap != null) setOnClickListener { onTap() }
        }
        val icon = item?.let { "i_" + it.name.lowercase() }?.takeIf { Sprites.has(it) }
        if (icon != null) box.addView(android.widget.ImageView(a).apply {
            setImageDrawable(android.graphics.drawable.BitmapDrawable(a.resources, Sprites.get(icon)).apply { paint.isFilterBitmap = false })
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(size * 0.5f), dp(size * 0.5f))
        })
        else box.addView(Ui.text(a, item?.slot?.glyph ?: empty, if (item != null) 20f else 16f, if (item != null) itemColor(item) else Pal.MUTED).apply { gravity = Gravity.CENTER; alpha = if (item != null) 1f else 0.35f })
        box.addView(Ui.text(a, item?.label ?: "", 8.5f, Pal.DIM).apply { gravity = Gravity.CENTER; maxLines = 2 })
        box.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(3f), dp(3f), dp(3f), dp(3f)) }
        return box
    }

    private fun spacerCell(size: Float) = View(a).apply { layoutParams = LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(3f), dp(3f), dp(3f), dp(3f)) } }

    /** Inventar nach RuneScape: Ausrüstung, Werte, 28 Taschenplätze, Händler. */
    fun inventory(c: Creature) {
        val cr = c.craft ?: return
        open(Dock.CREATURES) { s ->
            s.header(Icon.SHIELD, c.name, tr("${cr.design.name} · Leben ${c.hp.toInt()}/${c.maxHp.toInt()} · ${g.gold.toInt()} Gold", "${cr.design.name} · health ${c.hp.toInt()}/${c.maxHp.toInt()} · ${g.gold.toInt()} gold"))
            // Ausrüstung: Anordnung wie in RuneScape, Plätze nur, wo der Körper sie hergibt
            s.section(tr("Ausrüstung", "Worn equipment"))
            val slots = cr.slots
            val counts = slots.groupingBy { it.type }.eachCount()
            fun cell(type: ItemSlot, index: Int = 0): View {
                val es = slots.firstOrNull { it.type == type && it.index == index } ?: return spacerCell(62f)
                val item = cr.inv.worn[es.key]
                return itemCell(item, type.glyph, 62f) {
                    if (item == null) a.toast(tr("${es.label(counts[type] ?: 1)}: leer. Lege etwas aus der Tasche an.", "${es.label(counts[type] ?: 1)}: empty. Equip something from the bag."))
                    else act(g.unequip(c, es.key), tr("${item.label} abgelegt.", "${item.label} removed."))
                }
            }
            fun row(vararg v: View) = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; v.forEach { addView(it) } }
            s.add(row(spacerCell(62f), cell(ItemSlot.HELM), spacerCell(62f)))
            s.add(row(cell(ItemSlot.UMHANG), cell(ItemSlot.AMULETT), cell(ItemSlot.SCHWANZ)))
            s.add(row(cell(ItemSlot.HAND, 0), cell(ItemSlot.RUESTUNG), cell(ItemSlot.HAND, 1)))
            s.add(row(spacerCell(62f), cell(ItemSlot.BEINSCHUTZ), spacerCell(62f)))
            s.add(row(cell(ItemSlot.HANDSCHUHE), cell(ItemSlot.STIEFEL), cell(ItemSlot.RING)))
            val extra = slots.filter { (it.type == ItemSlot.HELM || it.type == ItemSlot.HAND) && it.index > (if (it.type == ItemSlot.HAND) 1 else 0) }
            if (extra.isNotEmpty()) {
                s.para(tr("Weitere Köpfe und Hände", "More heads and hands"), Pal.MUTED, 11.5f)
                extra.chunked(4).forEach { ch -> s.add(row(*ch.map { cell(it.type, it.index) }.toTypedArray())) }
            }
            // Werte wie im Ausrüstungsfenster
            s.section(tr("Ausrüstungswerte", "Equipment stats"))
            val gifts = cr.gifts.entries.filter { it.value > 0f }.joinToString("\n") { "• ${it.key.label}: ${it.key.describe(it.value)}" }
            s.para(tr("Angriff ${c.attack.toInt()} (Gegenstände +${cr.itemAtk.toInt()}) · Abwehr −${(cr.guard * 100).toInt()} % · Leben ${c.maxHp.toInt()} · Tempo ${"%.2f".format(c.speed)} · Reichweite ${"%.1f".format(c.range)}",
                "Attack ${c.attack.toInt()} (items +${cr.itemAtk.toInt()}) · defence −${(cr.guard * 100).toInt()} % · health ${c.maxHp.toInt()} · speed ${"%.2f".format(c.speed)} · range ${"%.1f".format(c.range)}") +
                (if (gifts.isNotEmpty()) "\n$gifts" else ""), Pal.DIM, 12.5f)
            // Tasche: 4 × 7
            s.section(tr("Tasche (${Inventory.BAG - cr.inv.freeBag}/${Inventory.BAG})", "Bag (${Inventory.BAG - cr.inv.freeBag}/${Inventory.BAG})"))
            s.add(buttons(
                Ui.button(a, tr("Anlegen", "Wield"), primary = bagMode == BagMode.ANLEGEN) { bagMode = BagMode.ANLEGEN; refresh() },
                Ui.button(a, tr("Verkaufen", "Sell"), primary = bagMode == BagMode.VERKAUFEN) { bagMode = BagMode.VERKAUFEN; refresh() },
                Ui.button(a, tr("Wegwerfen", "Drop"), primary = bagMode == BagMode.WEGWERFEN) { bagMode = BagMode.WEGWERFEN; refresh() },
            ))
            for (r in 0 until 7) {
                s.add(row(*(0 until 4).map { col ->
                    val k = r * 4 + col
                    val item = cr.inv.bag[k]
                    itemCell(item, "", 62f, if (item == null) null else ({
                        when (bagMode) {
                            BagMode.ANLEGEN -> act(g.equip(c, k), tr("${item.label} angelegt.", "${item.label} equipped."))
                            BagMode.VERKAUFEN -> act(g.sellItem(c, k), tr("${item.label} für ${(item.gold * de.taymaerz.abyssal.core.Lab.SELL_SHARE).toInt()} Gold verkauft.", "${item.label} sold for ${(item.gold * de.taymaerz.abyssal.core.Lab.SELL_SHARE).toInt()} gold."))
                            BagMode.WEGWERFEN -> { g.dropItem(c, k); refresh() }
                        }
                    }))
                }.toTypedArray()))
            }
            // Händler
            s.section(tr("Händler", "Trader"))
            if (g.buildingCount(BuildingType.MARKT) == 0) s.para(tr("Ausrüstung kaufst du auf dem Markt – baue einen. Erschlagene Helden lassen manchmal etwas fallen.", "Equipment is bought at the market – build one. Slain heroes sometimes drop something."), Pal.EMBER, 12f)
            else {
                // Nur was an diesen Körper passt, nach Platz und Preis; der Rest als eine Zeile.
                val (fit, unfit) = Item.entries.partition { item -> slots.any { item.fits(it.type) } }
                for (item in fit.sortedWith(compareBy({ it.slot.ordinal }, { it.gold }))) {
                    val price = g.itemPrice(item)
                    s.add(Ui.card(a, itemCell(item, "", 44f, null), item.label, item.slot.label + " · " + item.info,
                        costs(gold = price), enabled = g.gold >= price) { act(g.buyItem(c, item), tr("${item.label} gekauft.", "${item.label} bought.")) })
                }
                if (unfit.isNotEmpty()) s.para(tr("${unfit.size} weitere Gegenstände passen nicht an diesen Körper (${unfit.map { it.slot.label }.distinct().joinToString()}).",
                    "${unfit.size} more items do not fit this body (${unfit.map { it.slot.label }.distinct().joinToString()})."), Pal.MUTED, 11.5f)
            }
        }
    }

    // =====================================================================
    // Heldenschmiede (Hauptmenü)
    // =====================================================================

    /** Die gespeicherten eigenen Helden. */
    private fun customHeroes(): List<HeroDesign> = HeroDesign.listFromJson(a.prefs.getString("heroDesigns", null))
    private fun saveCustomHeroes(list: List<HeroDesign>) = a.prefs.edit().putString("heroDesigns", HeroDesign.listToJson(list)).apply()

    /** Der Held, mit dem das nächste Spiel beginnt (null: der klassische Vorbote). */
    fun chosenHero(): HeroDesign? {
        val id = a.prefs.getString("heroChosen", "") ?: ""
        if (id.isEmpty()) return null
        return (HeroDesign.PRESETS + customHeroes()).firstOrNull { it.id == id }
    }

    private fun designSummary(d: HeroDesign): String =
        Discipline.entries.filter { d.eff(it) > 0 }.sortedByDescending { d.eff(it) }.take(5).joinToString(" · ") { "${it.short} ${d.eff(it)}" } +
            (d.gift?.let { tr("\nGabe: ${it.label}", "\nGift: ${it.label}") } ?: "") +
            (if (d.traits.isNotEmpty()) "\n" + d.traits.joinToString(", ") { it.label } else "")

    /** Die Heldenschmiede: vorgefertigte und eigene Helden wählen, neue schmieden. */
    fun heroForge() {
        open(null) { s ->
            s.header(Icon.STAR, tr("Heldenschmiede", "Hero Forge"), tr("Wähle oder schmiede deinen Vorboten", "Choose or forge your herald"))
            s.para(tr("Der gewählte Held führt jedes neue Spiel als Vorbote an. Er wächst über Disziplinen, Fähigkeiten und Eigenschaften.",
                "The chosen hero leads every new game as the herald. He grows through disciplines, abilities and traits."), Pal.DIM, 12.5f)
            val chosen = a.prefs.getString("heroChosen", "") ?: ""
            fun pick(d: HeroDesign) {
                val sel = chosen == d.id
                val desc = (if (d.title.isNotBlank()) d.title + " · " else "") + d.origin.label + "\n" + designSummary(d) +
                    (if (d.lore.isNotBlank()) "\n" + d.lore else "")
                s.add(Ui.card(a, bodyPreview(d.look), d.name, desc,
                    state = if (sel) stateChip(tr("gewählt", "chosen"), Pal.GOOD, fill = true) else null, highlighted = sel) {
                    a.prefs.edit().putString("heroChosen", d.id).apply()
                    a.toast(tr("${d.name} führt dein nächstes Spiel an.", "${d.name} leads your next game."))
                    refresh()
                })
            }
            s.add(Ui.button(a, tr("Neuen Helden schmieden", "Forge a new hero")) { heroEditor(null) }, 2f)
            val mine = customHeroes()
            if (mine.isNotEmpty()) {
                s.section(tr("Deine Helden", "Your heroes"))
                for (d in mine) {
                    pick(d)
                    s.add(Ui.row(a,
                        Ui.button(a, tr("Bearbeiten", "Edit"), primary = false) { heroEditor(d) },
                        Ui.button(a, tr("Löschen", "Delete"), primary = false) {
                            confirm(tr("${d.name} löschen?", "Delete ${d.name}?"), tr("Der Entwurf geht verloren. Laufende Spiele behalten ihn.", "The design is lost. Running games keep it."), tr("Löschen", "Delete")) {
                                saveCustomHeroes(customHeroes().filter { it.id != d.id })
                                if (chosen == d.id) a.prefs.edit().putString("heroChosen", "").apply()
                                heroForge()
                            }
                        },
                    ), 0f)
                }
            }
            s.section(tr("Helden der Tiefe", "Heroes of the deep"))
            pick(HeroDesign.classic())
            HeroDesign.PRESETS.forEach { pick(it) }
        }
    }

    private var draft: HeroDesign? = null

    /** Der Editor: Name, Herkunft, Gestalt, Schmiedepunkte, Wesenszüge und Gabe. */
    private fun heroEditor(edit: HeroDesign?) {
        draft = edit ?: HeroDesign("custom-" + System.currentTimeMillis(), "", "", Origin.KRIEGSHERR, Origin.KRIEGSHERR.look, emptyMap())
        open(null) { s ->
            val d = draft!!
            fun set(n: HeroDesign) { draft = n; refresh() }
            s.header(Icon.STAR, if (edit == null) tr("Held schmieden", "Forge a hero") else d.name,
                tr("Schmiedepunkte: ${d.left} von ${HeroDesign.BUDGET} frei", "Forge points: ${d.left} of ${HeroDesign.BUDGET} left"))

            s.section(tr("Name und Titel", "Name and title"))
            s.add(heroField(d.name, tr("Name", "Name"), 24) { draft = draft!!.copy(name = it) })
            s.add(heroField(d.title, tr("Titel, z. B. „der Unbeugsame“", "Title, e.g. “the Unbowed”"), 28) { draft = draft!!.copy(title = it) }, 6f)

            s.section(tr("Gestalt", "Shape"))
            val looks = HeroDesign.LOOKS
            val li = looks.indexOf(d.look).coerceAtLeast(0)
            s.add(Ui.card(a, bodyPreview(d.look), d.look.label, tr("${li + 1} von ${looks.size}", "${li + 1} of ${looks.size}"),
                state = Ui.row(a,
                    Ui.button(a, "◀", primary = false) { set(d.copy(look = looks[(li - 1 + looks.size) % looks.size])) },
                    Ui.button(a, "▶", primary = false) { set(d.copy(look = looks[(li + 1) % looks.size])) },
                ), onClick = null))

            s.section(tr("Herkunft", "Origin"))
            for (o in Origin.entries) {
                val sel = o == d.origin
                s.add(Ui.card(a, null, o.label, o.info + "\n" + o.start.joinToString(" · ") { (dd, n) -> "${dd.short} $n" },
                    state = if (sel) stateChip(tr("gewählt", "chosen"), Pal.GOOD, fill = true) else null, highlighted = sel) {
                    set(d.copy(origin = o, look = if (d.look == d.origin.look) o.look else d.look))
                })
            }

            s.section(tr("Disziplinen", "Disciplines"))
            s.para(tr("Jeder Zusatzpunkt kostet einen Schmiedepunkt, höchstens ${HeroDesign.MAX_EXTRA} je Disziplin.", "Every extra point costs one forge point, at most ${HeroDesign.MAX_EXTRA} per discipline."), Pal.DIM, 12f)
            for (dd in Discipline.entries) {
                val ex = d.extra[dd] ?: 0
                val e = d.eff(dd)
                s.add(Ui.card(a, null, "${dd.label}  $e", dd.info + (if (ex > 0) tr("\nZusatz +$ex", "\nExtra +$ex") else ""),
                    state = Ui.row(a,
                        Ui.button(a, "−", primary = false, enabled = ex > 0) { set(d.copy(extra = d.extra + (dd to ex - 1))) },
                        Ui.button(a, "+", enabled = ex < HeroDesign.MAX_EXTRA && d.left > 0) { set(d.copy(extra = d.extra + (dd to ex + 1))) },
                    ), onClick = null))
            }

            s.section(tr("Wesenszüge (höchstens ${HeroDesign.MAX_TRAITS}, je ${HeroDesign.TRAIT_COST} Punkt)", "Dispositions (at most ${HeroDesign.MAX_TRAITS}, ${HeroDesign.TRAIT_COST} point each)"))
            for (t in HeroTrait.entries.filter { it.born }) {
                val on = t in d.traits
                val can = on || (d.traits.size < HeroDesign.MAX_TRAITS && d.left >= HeroDesign.TRAIT_COST)
                s.add(Ui.card(a, null, t.label, "${t.info}\n${t.shiftText}",
                    state = if (on) stateChip(tr("gewählt", "chosen"), Pal.GOOD, fill = true) else null, highlighted = on, enabled = can) {
                    if (can) set(d.copy(traits = if (on) d.traits - t else d.traits + t))
                })
            }

            s.section(tr("Gabe (${HeroDesign.GIFT_COST} Punkte)", "Gift (${HeroDesign.GIFT_COST} points)"))
            s.para(tr("Eine Fähigkeit von Anfang an, ganz gleich, was die Disziplinen sagen.", "One ability from the start, whatever the disciplines say."), Pal.DIM, 12f)
            s.add(Ui.card(a, null, tr("Keine Gabe", "No gift"), tr("Die Punkte bleiben für Disziplinen und Wesenszüge.", "The points stay for disciplines and dispositions."),
                state = if (d.gift == null) stateChip(tr("gewählt", "chosen"), Pal.GOOD, fill = true) else null, highlighted = d.gift == null) { set(d.copy(gift = null)) })
            for (ab in HeraldAbility.entries.filter { !it.isDeed }) {
                val on = d.gift == ab
                val reached = ab.req.all { (dd, n) -> d.eff(dd) >= n }
                val can = on || d.left + (if (d.gift != null) HeroDesign.GIFT_COST else 0) >= HeroDesign.GIFT_COST
                s.add(Ui.card(a, iconPreview(Icon.STAR, null, if (on) Pal.GOLD else Pal.MUTED), ab.label,
                    ab.info + "\n" + tr("Sonst ab: ", "Otherwise from: ") + ab.how + (if (reached) tr(" – schon erreicht", " – already reached") else ""),
                    state = if (on) stateChip(tr("gewählt", "chosen"), Pal.GOOD, fill = true) else null, highlighted = on, enabled = can && !reached) {
                    if (can && !reached) set(d.copy(gift = ab))
                })
            }

            s.section(tr("Geschichte", "Story"))
            s.add(heroField(d.lore, tr("Ein, zwei Sätze über deinen Helden (freiwillig)", "A sentence or two about your hero (optional)"), 200, multi = true) { draft = draft!!.copy(lore = it) })

            s.add(Ui.button(a, tr("Held speichern", "Save hero")) {
                val fin = draft!!.copy(name = draft!!.name.trim(), title = draft!!.title.trim(), lore = draft!!.lore.trim())
                fin.problem()?.let { a.toast(it); return@button }
                val list = customHeroes().filter { it.id != fin.id }
                if (list.size >= 12 && edit == null) { a.toast(tr("Höchstens 12 eigene Helden.", "At most 12 own heroes.")); return@button }
                saveCustomHeroes(list + fin)
                a.prefs.edit().putString("heroChosen", fin.id).apply()
                a.toast(tr("${fin.name} ist geschmiedet und führt dein nächstes Spiel an.", "${fin.name} is forged and leads your next game."))
                heroForge()
            }, 12f)
            s.add(Ui.button(a, tr("Zurück", "Back"), primary = false) { heroForge() }, 6f)
        }
    }

    private fun heroField(value: String, hint: String, max: Int, multi: Boolean = false, set: (String) -> Unit) = android.widget.EditText(a).apply {
        setText(value); this.hint = hint; isSingleLine = !multi
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            (if (multi) android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        filters = arrayOf(android.text.InputFilter.LengthFilter(max))
        setTextColor(Pal.TEXT); setHintTextColor(Pal.MUTED); typeface = Pal.SANS_BOLD
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f * Pal.textScale)
        background = Ui.panelBg(a, 10f, android.graphics.Color.parseColor("#1F1A16"), android.graphics.Color.parseColor("#181410"), Pal.BORDER, 1f)
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) { set(e?.toString() ?: "") }
        })
    }

    private var profileTab = 0

    /** Das Spielerprofil: Übersicht, Skilltree, Statistik, Meilensteine, Profile. */
    fun profile(tab: Int = profileTab) {
        profileTab = tab
        open(null) { s ->
            val p = Profiles.active
            s.header(Icon.STAR, p.name, tr("Spielerlevel ${p.level} · ${p.wins} Siege · ${p.losses} Niederlagen", "Player level ${p.level} · ${p.wins} wins · ${p.losses} losses"))
            s.setTabs(listOf(tr("Partien", "Games"), "Skills" + (if (p.points > 0) " ★${p.points}" else ""), tr("Gesamt", "Total"), tr("Ziele", "Goals"), tr("Profile", "Profiles")), profileTab) { profileTab = it; refresh() }
            when (profileTab) {
                0 -> profileMatches(s, p)
                1 -> profileSkills(s, p)
                2 -> { s.section(tr("Alle Partien", "All games")); statTable(s, listOf(tr("Partien", "Games") to "${p.wins + p.losses}", tr("Siegquote", "Win rate") to (if (p.wins + p.losses == 0) "–" else "${p.wins * 100 / (p.wins + p.losses)} %"), tr("Gespielte Völker", "Peoples played") to "${p.factionsPlayed.size}") + de.taymaerz.abyssal.core.Stat.entries.map { it.label to "${p.total(it)}" }) }
                3 -> { trophyRoom(s, p); s.section(tr("Meilensteine", "Milestones")); for (m in de.taymaerz.abyssal.core.Milestone.entries.sortedByDescending { it in p.milestones }) {
                    val done = m in p.milestones
                    s.add(Ui.card(a, iconPreview(if (done) Icon.STAR else Icon.LOCK), m.label, m.info, state = stateChip(if (done) tr("erreicht", "done") else "${m.value(p).coerceAtMost(m.goal)}/${m.goal}", if (done) Pal.GOLD else Pal.MUTED), enabled = done, onClick = null))
                } }
                else -> profileList(s)
            }
        }
    }

    private var trophyOpen = -1

    /** Trophäenkammer: ein Regal mit 16 Plätzen. Antippen zeigt, was da steht oder woher es kommt. */
    private fun trophyRoom(s: Sheet, p: de.taymaerz.abyssal.core.PlayerProfile) {
        // Die laufende Partie zählt erst am Ende zum Profil, zu sehen ist ihre Beute sofort.
        val live = if (a.inGame && !g.stats.recorded) g.stats.trophies else emptyMap()
        fun count(t: Trophy) = (p.trophies[t] ?: 0) + (live[t] ?: 0)
        val all = Trophy.entries; val cols = 4; val rows = all.size / cols
        s.section(tr("Trophäenkammer", "Trophy Room") + " · ${all.count { count(it) > 0 }}/${all.size}")
        val shelf = PreviewView(a, animate = true) { c, w, h, time ->
            val cw = w / cols; val ch = h / rows; val u = minOf(cw, ch) / 26f
            fun r(x: Float, y: Float, rw: Float, rh: Float, col: Int) { trophyPaint.color = col; c.drawRect(x, y, x + rw, y + rh, trophyPaint) }
            r(0f, 0f, w, h, Color.parseColor("#1B1310"))
            for ((i, t) in all.withIndex()) {
                val x = i % cols * cw; val y = i / cols * ch; val n = count(t)
                if (i == trophyOpen) r(x, y, cw, ch, Color.parseColor("#3A2418"))
                r(x, y + ch - 4 * u, cw, 3 * u, Color.parseColor("#5A3A22")); r(x, y + ch - 4 * u, cw, u, Color.parseColor("#8F5E34")); r(x + cw - u, y, u, ch, Color.parseColor("#2B1E19"))
                val bx = x + cw / 2; val by = y + ch - 4 * u
                if (n == 0) { r(bx - 2 * u, by - 12 * u, 4 * u, 2 * u, Color.parseColor("#4A3A30")); r(bx + u, by - 11 * u, 2 * u, 4 * u, Color.parseColor("#4A3A30")); r(bx - u, by - 7 * u, 2 * u, 2 * u, Color.parseColor("#4A3A30")); r(bx - u, by - 3 * u, 2 * u, 2 * u, Color.parseColor("#4A3A30")); continue }
                c.save(); c.translate(bx, by); c.scale(16 * u, 16 * u)
                if (t.head) pr.drawPike(c, t, 0f, 0f, time, 9)
                else { val bmp = Sprites.get("tr_" + t.name.lowercase()); trophyRect.set(-0.5f, -0.96f, 0.5f, 0.04f); c.drawBitmap(Sprites.fine(bmp), null, trophyRect, trophyPix) }
                c.restore()
                for (k in 0 until minOf(n - 1, 5)) r(x + (2 + k * 3) * u, y + 2 * u, 2 * u, 2 * u, Pal.GOLD)
            }
        }
        shelf.contentDescription = tr("Trophäenregal", "Trophy shelf")
        shelf.setOnTouchListener { v, e ->
            if (e.actionMasked == android.view.MotionEvent.ACTION_UP) { trophyOpen = (e.y / v.height * rows).toInt().coerceIn(0, rows - 1) * cols + (e.x / v.width * cols).toInt().coerceIn(0, cols - 1); Sfx.ui(Sfx.S.TAB); v.performClick(); refresh() }
            true
        }
        s.add(FrameLayout(a).apply { addView(shelf, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260f).toInt())) }, 4f)
        val t = all.getOrNull(trophyOpen)
        when {
            t == null -> s.para(tr("Köpfe der Anführer und Fundstücke aus besonderen Wellen. Tippe auf einen Platz.", "Heads of leaders and finds from special waves. Tap a slot."), Pal.DIM, 13f)
            count(t) > 0 -> s.para("**${t.label}** ×${count(t)}\n${t.story}", Pal.TEXT, 14f)
            else -> s.para(tr("Noch leer. Zu holen bei: **${t.source}**.", "Still empty. To be won from: **${t.source}**."), Pal.DIM, 14f)
        }
    }
    private val trophyPaint = android.graphics.Paint()
    private val trophyPix = android.graphics.Paint().apply { isFilterBitmap = false }
    private val trophyRect = android.graphics.RectF()

    private fun statTable(s: Sheet, rows: List<Pair<String, String>>) {
        for ((k, v) in rows) {
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(4f), dp(4f), dp(4f), dp(4f)) }
            row.addView(Ui.text(a, k, 14f, Pal.DIM), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Ui.text(a, v, 14f, Pal.TEXT, bold = true))
            s.add(row, 0f)
        }
    }

    private fun profileMatches(s: Sheet, p: de.taymaerz.abyssal.core.PlayerProfile) {
        if (p.matches.isEmpty()) s.para(tr("Noch keine Partie beendet. Nach jeder Partie steht hier, was du gebaut, gegraben, besiegt und verloren hast.", "No game finished yet. After each game you see here what you built, dug, defeated and lost."), Pal.DIM, 14f)
        p.matches.forEachIndexed { n, m ->
            val at = android.text.format.DateFormat.getDateFormat(a).format(java.util.Date(m.whenMs))
            val open = n == matchOpen
            s.add(Ui.card(a, iconPreview(if (m.won) Icon.STAR else Icon.SKULL), (if (m.won) tr("Sieg", "Victory") else tr("Niederlage", "Defeat")) + " · " + m.faction.label,
                "$at · ${m.difficulty.label}\n" + tr("${m[de.taymaerz.abyssal.core.Stat.WELLEN]} Wellen · ${m[de.taymaerz.abyssal.core.Stat.HELDEN]} Helden · ${m[de.taymaerz.abyssal.core.Stat.GEBAEUDE]} Bauten", "${m[de.taymaerz.abyssal.core.Stat.WELLEN]} waves · ${m[de.taymaerz.abyssal.core.Stat.HELDEN]} heroes · ${m[de.taymaerz.abyssal.core.Stat.GEBAEUDE]} buildings"),
                highlighted = open) { matchOpen = if (open) -1 else n; refresh() })
            if (open) statTable(s, de.taymaerz.abyssal.core.Stat.entries.map { it.label to "${m[it]}" })
        }
    }
    private var matchOpen = 0

    private fun profileSkills(s: Sheet, p: de.taymaerz.abyssal.core.PlayerProfile) {
        if (p.points > 0) {
            s.section(tr("Ein Punkt – wähle einen von dreien", "One point – choose one of three"))
            for (k in p.offer) s.add(Ui.card(a, iconPreview(Icon.STAR), k.label, "${k.branch.label} · ${k.info}", state = stateChip("${p.rank(k)}→${p.rank(k) + 1}", Pal.GOLD, fill = true), highlighted = true, sound = false) {
                val err = p.learn(k)
                if (err != null) { a.toast(err); Sfx.play(Sfx.S.DENY) } else { Sfx.play(Sfx.S.LEVEL); Profiles.save() }
                refresh()
            })
        }
        s.para(tr("Jeder Sieg bringt einen Punkt. Jeder Punkt hebt dein Spielerlevel um eins und gilt ab der nächsten Partie. Gegen andere Menschen zählen Skills nicht, dort sind alle gleich.", "Every victory earns a point. Every point raises your player level by one and counts from the next game on. Skills do not count against other people; there everyone is equal."), Pal.DIM, 12.5f)
        for (b in de.taymaerz.abyssal.core.SkillBranch.entries) {
            s.section(b.label)
            for (k in de.taymaerz.abyssal.core.PlayerSkill.entries.filter { it.branch == b }) {
                val n = p.rank(k); val max = de.taymaerz.abyssal.core.PlayerSkill.MAX
                s.add(Ui.card(a, null, k.label, k.info + (if (n == 0 && !p.open(k)) tr(" · erst nach ${k.below?.label}", " · only after ${k.below?.label}") else ""),
                    state = stateChip("■".repeat(n) + "□".repeat(max - n), if (n > 0) Pal.GOLD else Pal.MUTED), enabled = n > 0 || p.open(k), onClick = null))
            }
        }
    }

    private fun profileList(s: Sheet) {
        var name = Profiles.active.name
        s.section(tr("Name", "Name"))
        s.add(field(name, tr("Dein Name", "Your name"), 16, false) { name = it }, 0f)
        s.add(Ui.button(a, tr("Umbenennen", "Rename"), primary = false) { if (name.isNotBlank()) { Profiles.active.name = name.trim(); Profiles.save(); refresh() } }, 6f)
        s.section(tr("Profile auf diesem Gerät", "Profiles on this device"))
        Profiles.all.forEachIndexed { i, q ->
            val on = q === Profiles.active
            s.add(Ui.card(a, iconPreview(if (on) Icon.CHECK else Icon.FOLLOWERS), q.name, tr("Level ${q.level} · ${q.wins} Siege", "Level ${q.level} · ${q.wins} wins"), highlighted = on,
                state = if (on) null else smallButton(tr("Löschen", "Delete")) { confirm(tr("${q.name} löschen?", "Delete ${q.name}?"), tr("Skills, Statistik und Meilensteine dieses Profils gehen verloren.", "This profile's skills, statistics and milestones will be lost."), tr("Löschen", "Delete")) { Profiles.delete(q); profile(4) } }) { Profiles.select(i); refresh() })
        }
        if (Profiles.all.size < Profiles.MAX) s.add(Ui.button(a, tr("Neues Profil", "New profile")) { Profiles.create(); refresh() }, 6f)
    }

    fun settings() {
        open(null) { s ->
            s.header(Icon.GEAR, tr("Einstellungen", "Settings"), tr("Ton, Gefühl und Grubba", "Sound, feel and Grubba"))
            val levels = listOf(tr("Aus", "Off"), "25", "50", "75", "100")
            fun label(t: String, d: String) {
                s.add(Ui.text(a, t, 15f, Pal.TEXT, bold = true).apply { setPadding(dp(4f), dp(6f), 0, 0) })
                s.add(Ui.text(a, d, 12f, Pal.DIM).apply { setPadding(dp(4f), 0, 0, dp(6f)) })
            }
            fun toggle(icon: Icon, title: String, desc: String, on: Boolean, set: (Boolean) -> Unit) =
                s.add(Ui.card(a, iconPreview(icon), title, desc, state = stateChip(if (on) tr("an", "on") else tr("aus", "off"), if (on) Pal.GOOD else Pal.MUTED), sound = false) {
                    set(!on)
                    Sfx.ui(if (!on) Sfx.S.TOGGLE_ON else Sfx.S.TOGGLE_OFF)
                    refresh()
                })

            s.folding = true
            s.section("Sprache · Language")
            s.add(Ui.segmented(a, listOf("Deutsch", "English"), if (Settings.english) 1 else 0) { Settings.setEnglish(it == 1); a.languageChanged(); refresh() }, 0f)
            s.add(View(a), 8f)
            toggle(Icon.EYE, tr("Leicht lesbare Schrift", "Easy-read font"), tr("Klare Schrift statt Pixelschrift, z. B. bei Legasthenie.", "A clear font instead of the pixel font, e.g. for dyslexia."), Settings.readableFont) { Settings.setReadableFont(it); a.languageChanged() }
            s.section(tr("Ton", "Sound"))
            label(tr("Musik", "Music"), tr("8-Bit-Soundtrack: Titel, Tag, Nacht, Wellen, Belagerung.", "8-bit soundtrack: title, day, night, waves, siege."))
            s.add(Ui.segmented(a, levels, Settings.musicLevel) { Settings.setMusic(it); refresh() }, 0f)
            label(tr("Effekte", "Effects"), tr("Graben, Treffer, Zauber, Fanfaren.", "Digging, hits, spells, fanfares."))
            s.add(Ui.segmented(a, levels, Settings.sfxLevel) { Settings.setSfx(it); Sfx.play(Sfx.S.COIN); refresh() }, 0f)
            s.add(View(a), 8f)
            toggle(Icon.HAND, tr("Knopfgeräusche", "Button sounds"), tr("Klicks, Reiter und Blätter.", "Clicks, tabs and sheets."), Settings.uiSounds) { Settings.setUiSounds(it) }
            toggle(Icon.CREATURE, tr("Höhlenambiente", "Cave ambience"), tr("Tropfen, Wind, Knarren und Fledermäuse – die Höhle ist nie ganz still.", "Drips, wind, creaking and bats – the cave is never fully silent."), Settings.ambience) { Settings.setAmbience(it) }

            s.section(tr("Gefühl", "Feel"))
            toggle(Icon.MOON, tr("Ruhige Meldungen", "Calm messages"), tr("Nur Wichtiges als schmale Zeile, nichts springt ungefragt auf. Alles Weitere steht in der Chronik.", "Only what matters, as a slim line; nothing pops up unasked. Everything else is in the chronicle."), Settings.calm) { Settings.setCalm(it) }
            toggle(Icon.HAMMER, tr("Vibration", "Vibration"), tr("Kurzes Rütteln bei Tippen, Graben und Greifen.", "A short buzz when tapping, digging and grabbing."), Settings.haptics) { Settings.setHaptics(it) }
            toggle(Icon.FIRE, tr("Bildschirmwackeln", "Screen shake"), tr("Einschläge und Herztreffer lassen die Höhle beben.", "Impacts and heart hits make the cave shake."), Settings.shake) { Settings.setShake(it) }
            toggle(Icon.MUSHROOM, tr("Höhlenpartikel", "Cave particles"), tr("Staub, Sporen, Funken und Nebel.", "Dust, spores, sparks and mist."), Settings.particles) { Settings.setParticles(it) }

            s.section(tr("Blut und Abgänge", "Blood and Exits"))
            toggle(Icon.CREATURE, tr("Sprechblasen", "Speech bubbles"), tr("Einheiten plaudern, fluchen und lallen.", "Units chat, curse and slur."), Settings.chatter) { Settings.setChatter(it) }
            toggle(Icon.CREATURE, tr("Zwischenfälle erklären", "Explain mishaps"), tr("Ein kleines Fenster sagt, was Ziege, Frosch und Co. angerichtet haben. Aus: nur das Geräusch.", "A small window says what goat, frog and friends have done. Off: only the sound."), Settings.mishapInfo) { Settings.setMishapInfo(it) }
            toggle(Icon.SKULL, tr("Blut und Leichen", "Blood and corpses"), tr("Flecken und Gefallene auf dem Boden. Aus: In den Sequenzen fliegt Konfetti.", "Stains and the fallen on the ground. Off: confetti flies in the finishers."), Settings.blood) { Settings.setBlood(it) }
            s.para(tr("Finisher: Eigene Sequenz je Todesart, das Spiel hält solange an. Tippen überspringt.", "Finishers: a sequence of its own for each kind of death; the game pauses meanwhile. Tap to skip."), Pal.DIM, 12.5f)
            s.add(Ui.segmented(a, listOf(tr("Aus", "Off"), tr("Besondere", "Special"), tr("Jeder Tod", "Every death")), Settings.finishers) { Settings.setFinishers(it); refresh() }, 0f)

            s.section("Grubba")
            toggle(Icon.CANDLE, tr("Tipps", "Tips"), tr("Grubba meldet sich mit Ratschlägen. Ziele erklärt er immer.", "Grubba chimes in with advice. He always explains goals."), Settings.tips) { Settings.setTips(it) }
            toggle(Icon.SKULL, tr("Stimmen", "Voices"), tr("Grubba brabbelt, der Erzähler raunt beim Schreiben.", "Grubba babbles, the narrator murmurs while writing."), Settings.voices) { Settings.setVoices(it) }
            label(tr("Textgeschwindigkeit", "Text speed"), tr("Wie schnell Grubba und die Geschichte schreiben.", "How fast Grubba and the story write."))
            s.add(Ui.segmented(a, listOf(tr("Langsam", "Slow"), "Normal", tr("Schnell", "Fast"), tr("Sofort", "Instant")), Settings.textSpeed) { Settings.setTextSpeed(it); refresh() }, 0f)
            s.add(View(a), 8f)
            s.add(Ui.card(a, iconPreview(Icon.BOOK), tr("Tipps wiederholen", "Repeat tips"), tr("Grubba erklärt alles noch einmal.", "Grubba explains everything again.")) { a.resetTips(); a.toast(tr("Grubba erzählt wieder.", "Grubba is talking again.")) })

            s.section(tr("Spiel", "Game"))
            toggle(Icon.BRAIN, tr("Späherbericht", "Scout report"), tr("Zeigt, welche Felder die Lichtwacht als gefährlich gelernt hat.", "Shows which tiles the Lightwatch has learned are dangerous."), a.gameView.showDanger) { a.gameView.showDanger = it }
            toggle(Icon.MAP, tr("Schnelle Expeditionen", "Fast expeditions"), tr("Zum Ausprobieren: Expeditionen dauern Sekunden statt Stunden.", "For testing: expeditions take seconds instead of hours."), g.testExpeditions) { g.testExpeditions = it }
            s.add(Ui.text(a, tr("Version ${a.packageManager.getPackageInfo(a.packageName, 0).versionName}", "Version ${a.packageManager.getPackageInfo(a.packageName, 0).versionName}"), 11f, Pal.MUTED).apply { setPadding(dp(4f), dp(12f), 0, 0) })
        }
    }

    fun handbook() {
        open(null) { s ->
            s.folding = true
            s.header(Icon.BOOK, tr("Handbuch", "Handbook"), tr("Was Grubba weiß", "What Grubba knows"))
            for ((title, text) in Tutorial.handbook) {
                s.section(title)
                s.para(text, Pal.TEXT, 14f)
            }
        }
    }

    /** Wer in der nächsten Welle kommt und was dagegen hilft. */
    fun scouting() {
        if (g.inAfterlife || g.waveIndex >= g.waveCount) { goals(); return }
        open(null) { s ->
            val all = g.expected()
            s.header(Icon.SWORD, tr("Welle ${g.waveIndex + 1} von ${g.waveCount}", "Wave ${g.waveIndex + 1} of ${g.waveCount}"),
                if (g.waveActive) tr("Wer noch steht", "Who is still standing") else tr("Was die Späher sehen", "What the scouts can see"))
            if (all.isEmpty()) s.para(tr("Niemand mehr. Schön ruhig hier.", "Nobody left. Nice and quiet."), Pal.DIM, 13f)
            for (e in all) {
                val face = de.taymaerz.abyssal.core.Hero(e.type, 0.5f, if (e.type == de.taymaerz.abyssal.core.HeroType.BANNER) 0.76f else 0.62f)
                if (e.type == de.taymaerz.abyssal.core.HeroType.ALDRIC) face.chief = g.chiefAt(g.waveIndex)
                val zoom = if (e.type == de.taymaerz.abyssal.core.HeroType.BANNER) 0.72f else 1f
                val mine = g.answersTo(e.type)
                val armor = e.type.stats.armor
                s.add(Ui.card(a, PreviewView(a, animate = true) { c, w, h, t -> c.save(); c.scale(w, h); c.scale(zoom, zoom, 0.5f, 1f); pr.drawHero(c, face, t); c.restore() },
                    face.chief?.label ?: e.type.label,
                    e.type.tactic + tr("\nRüstung: ${armor.label}. Es hilft: ${armor.weakTo().joinToString { it.label }}.", "\nArmour: ${armor.label}. What helps: ${armor.weakTo().joinToString { it.label }}.") + "\n" +
                        (if (mine.isEmpty()) tr("Dagegen hast du noch niemanden.", "You have nobody suited for this yet.")
                        else tr("Du hast: ", "You have: ") + mine.take(3).joinToString { "${it.second} × ${it.first.label}" } + "."),
                    state = stateChip(e.amount, if (e.type == de.taymaerz.abyssal.core.HeroType.ALDRIC) Pal.DANGER else Pal.GOLD), sound = false, onClick = null))
            }
            if (!g.waveActive) {
                s.para(if (g.scoutedWave == g.waveIndex) tr("Genau gezählt. Verstärkung in letzter Minute ist trotzdem möglich.", "Counted exactly. Last-minute reinforcements are still possible.")
                    else tr("Genaue Zahlen kennt nur die Taverne: Gerücht „${de.taymaerz.abyssal.core.Rumour.WELLE.label}“ für ${g.rumourPrice(de.taymaerz.abyssal.core.Rumour.WELLE)} Gold.", "Only the tavern knows exact numbers: rumour “${de.taymaerz.abyssal.core.Rumour.WELLE.label}” for ${g.rumourPrice(de.taymaerz.abyssal.core.Rumour.WELLE)} gold."), Pal.DIM, 13f)
                if (g.scoutedWave != g.waveIndex && g.buildingCount(BuildingType.TAVERNE) > 0) s.add(Ui.button(a, tr("Genau zählen lassen", "Have them counted")) {
                    val (ok, text) = g.buyRumour(de.taymaerz.abyssal.core.Rumour.WELLE); if (ok) refresh() else a.toast(text)
                })
            }
            forecastSection(s)
            grudgeSection(s)
        }
    }

    /** Die drei Siegwege mit Fortschritt. */
    fun goals() {
        open(null) { s ->
            s.header(Icon.BRAIN, tr("Siege", "Victory Paths"), if (g.inAfterlife || g.solo && g.winRule == WinRule.VERNICHTUNG) g.winRule.label else tr("Drei Wege, den Berg zu gewinnen", "Three ways to win the mountain"))
            val waves = g.waveCount
            val chose = g.victory
            fun path(icon: Icon, kind: de.taymaerz.abyssal.core.WinKind, progress: String, extra: String) {
                val won = chose && g.winKind == kind
                s.add(Ui.card(a, iconPreview(icon), kind.label, kind.info + " " + extra, state = stateChip(progress, if (won) Pal.GOOD else Pal.GOLD), sound = false) {})
            }
            if (g.inAfterlife) {
                val w = g.meetWiderpart()
                if (w == null) { s.para(g.winRule.info, Pal.TEXT, 14f); return@open }
                val name = de.taymaerz.abyssal.core.bi(w.name); val mine = (g.heartHp / g.heartMax * 100f).toInt()
                s.para(g.winRule.info, Pal.DIM, 13f)
                fun heartBar(v: () -> Float, color: Int) = s.add(Ui.column(a).apply { addView(liveBar(v, color, 10f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10f))) }, 4f)
                s.section(tr("Dein Herzstein: $mine %", "Your Heartstone: $mine %")); heartBar({ g.heartHp / g.heartMax }, Pal.GOOD)
                s.section("$name: ${kotlin.math.ceil(w.heart).toInt()} %"); heartBar({ w.heart / 100f }, Pal.VIOLET)
                s.para(tr("${w.faction.label} · ${w.army.size} Kämpfer. Zuletzt hast du ${w.lastSent} Kopien geschickt und ${w.lastHurt} Herz genommen.", "${w.faction.label} · ${w.army.size} fighters. Last time you sent ${w.lastSent} copies and took ${w.lastHurt} heart."), Pal.TEXT, 13f)
                val kinds = w.army.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6)
                for ((b, n) in kinds) s.add(Ui.card(a, bodyPreview(b), "$n × ${b.label}", tr("Kommt als Kopie zu dir.", "Comes to you as a copy."), onClick = null))
                s.section(tr("Nächste Runde", "Next round"))
                s.para(tr("Runde ${g.waveIndex + 1} von $waves, Kopien mit ${(g.echoStrength() * 100).toInt()} % Kraft. ${g.shades.size} Schatten deiner Gefallenen gehen in voller Stärke mit. Stehen nach der letzten Runde beide, gewinnt der heilere Herzstein.",
                    "Round ${g.waveIndex + 1} of $waves, copies at ${(g.echoStrength() * 100).toInt()} % strength. ${g.shades.size} shades of your fallen go along at full strength. If both stand after the last round, the healthier Heartstone wins."), Pal.TEXT, 13f)
                return@open
            }
            if (g.solo && g.winRule == WinRule.VERNICHTUNG) {
                val left = g.foesLeft()
                path(Icon.SKULL, de.taymaerz.abyssal.core.WinKind.ANNIHILATION, "${g.npcs.size - left.size}/${g.npcs.size}",
                    if (left.isEmpty()) tr("Es fehlt nur noch ein zerschlagener Herzstein: Mit lauter Verbündeten gibt es nichts zu gewinnen.", "Only a shattered Heartstone is missing: with nothing but allies there is nothing to win.")
                    else tr("Noch zu besiegen: ${left.joinToString { it.name }}.", "Still to defeat: ${left.joinToString { it.name }}."))
                s.para((if (g.alliedVictory) tr("Verbündeter Sieg ist an: Verbündete Kulte dürfen stehen bleiben.", "Allied victory is on: allied cults may remain standing.") else tr("Verbündeter Sieg ist aus: Auch Verbündete müssen fallen.", "Allied victory is off: allies must fall, too.")) +
                    tr(" Wellen, Forschung und Gold beenden die Partie nicht.", " Waves, research and gold do not end the match."), Pal.MUTED, 12.5f)
                return@open
            }
            path(Icon.SHIELD, de.taymaerz.abyssal.core.WinKind.SURVIVE, "${g.waveIndex}/$waves", tr("Abgewehrte Wellen: ${g.waveIndex} von $waves.", "Waves repelled: ${g.waveIndex} of $waves."))
            path(Icon.BRAIN, de.taymaerz.abyssal.core.WinKind.TECHNOLOGY, "${Tech.entries.count { g.has(it) && g.techAvailable(it) }}/${Tech.entries.count { g.techAvailable(it) }}", tr("Erforschte Technologien: ${Tech.entries.count { g.has(it) && g.techAvailable(it) }} von ${Tech.entries.count { g.techAvailable(it) }}.", "Technologies researched: ${Tech.entries.count { g.has(it) && g.techAvailable(it) }} of ${Tech.entries.count { g.techAvailable(it) }}."))
            path(Icon.GOLD, de.taymaerz.abyssal.core.WinKind.ECONOMY, "${g.hoard.toInt()}/${de.taymaerz.abyssal.core.Balance.ECONOMY_GOAL.toInt()}", tr("Gold im Lager: ${g.hoard.toInt()} von ${de.taymaerz.abyssal.core.Balance.ECONOMY_GOAL.toInt()}.", "Gold in store: ${g.hoard.toInt()} of ${de.taymaerz.abyssal.core.Balance.ECONOMY_GOAL.toInt()}."))
            s.para(tr("Der erste Weg, der das Ziel erreicht, beendet den Lauf – auch mitten in einer Welle. Für den Wirtschaftssieg muss das Gold gleichzeitig im Lager liegen; Ausgegebenes zählt nicht. Schatzkammern schaffen den Platz dafür (Lager jetzt: ${g.storage.toInt()}).", "Whichever path reaches its goal first ends the run – even mid-wave. For the economy victory the gold must be in your stores at the same time; spent gold does not count. Treasuries make room for it (storage now: ${g.storage.toInt()})."), Pal.MUTED, 12f)
            forecastSection(s)
            grudgeSection(s)
        }
    }

    /** Was über die nächsten Wellen bekannt ist: die heutige und die nächste besondere. */
    private fun forecastSection(s: Sheet) {
        if (g.inAfterlife || g.versus) return
        fun stage(who: de.taymaerz.abyssal.core.Hero) = PreviewView(a, animate = true) { c, w, h, time -> c.save(); c.scale(w, h); pr.drawHero(c, who, time); c.restore() }
        fun chip(wave: Int): View { val now = wave == g.waveIndex
            return stateChip(if (now) (if (g.waveActive) tr("jetzt", "now") else tr("als Nächstes", "up next")) else tr("Welle ${wave + 1}", "wave ${wave + 1}"), if (now) Pal.DANGER else Pal.GOLD, fill = now) }
        (g.waveIndex until g.waveCount).firstOrNull { de.taymaerz.abyssal.core.Waves.isBossWave(it, g.waveCount) }?.let { i ->
            val b = g.chiefAt(i)
            s.section(tr("Nächster Anführer", "Next Leader"))
            s.add(Ui.card(a, stage(de.taymaerz.abyssal.core.Hero(de.taymaerz.abyssal.core.HeroType.ALDRIC, 0.5f, 0.6f).also { it.chief = b }), b?.label ?: de.taymaerz.abyssal.core.HeroType.ALDRIC.label,
                b?.let { it.hint + "\n" + it.entry } ?: tr("Der Letzte und Schlimmste. Sein Lichtstoß heilt die Helden um ihn und versengt deine Kreaturen.", "The last and the worst. His holy pulse heals the heroes around him and scorches your creatures."),
                state = chip(i), sound = false, onClick = null))
        }
        val next = (g.waveIndex until g.waveCount).firstOrNull { g.twistAt(it) != null } ?: return
        val t = g.twistAt(next)!!
        s.section(tr("Nächste besondere Welle", "Next Special Wave"))
        val face = de.taymaerz.abyssal.core.Hero(g.waves[next].groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key, 0.5f, 0.68f).also { it.twist = t }
        s.add(Ui.card(a, stage(face), t.label, t.hint + "\n" + t.story, state = chip(next), sound = false, onClick = null))
    }

    /** Steckbriefe der Helden, die entkommen sind und wiederkommen. */
    private fun grudgeSection(s: Sheet) {
        if (g.grudges.isEmpty() && g.grudgesSettled == 0) return
        s.section(tr("Offene Rechnungen", "Open Debts"))
        if (g.grudges.isEmpty()) s.para(tr("Keine. Beglichen: ${g.grudgesSettled}.", "None. Settled: ${g.grudgesSettled}."), Pal.DIM, 13f)
        for (r in g.grudges) {
            val here = g.heroes.any { it.grudge === r }
            val face = de.taymaerz.abyssal.core.Hero(r.type, 0.5f, 0.62f).also { it.grudge = r }
            s.add(Ui.card(a, PreviewView(a, animate = true) { c, w, h, t -> c.save(); c.scale(w, h); pr.drawHero(c, face, t); c.restore() }, r.name,
                tr("${r.type.label}, Groll-Stufe ${r.rank}. Gepanzert gegen ${r.hardened.label}, Schwäche: ${r.fears.label}. Kopfgeld: ${r.bounty.toInt()} Gold.", "${r.type.label}, grudge level ${r.rank}. Armoured against ${r.hardened.label}, weakness: ${r.fears.label}. Bounty: ${r.bounty.toInt()} gold.") +
                    (r.victim?.let { tr(" Hat $it niedergeschlagen.", " Struck down $it.") } ?: ""),
                state = stateChip(if (here) tr("im Berg", "inside") else tr("Welle ${maxOf(r.returns, g.waveIndex) + 1}", "wave ${maxOf(r.returns, g.waveIndex) + 1}"), Pal.DANGER, fill = here), sound = false, onClick = null))
        }
    }

    fun cardDetail(card: Card) {
        open(null) { s ->
            s.header(a.overlay.iconFor(card), card.title, when (card.kind) { CardKind.GOOD -> tr("Gute Nachricht", "Good news"); CardKind.BAD -> tr("Gefahr", "Danger"); else -> tr("Bericht", "Report") })
            s.para(card.text, Pal.TEXT, 15f)
            s.add(Ui.button(a, tr("Verstanden", "Got it")) { a.sheet?.close() }, 10f)
        }
    }

    /** Porträt einer Figur, groß und pixelgenau. */
    private fun portrait(name: String) = PreviewView(a) { c, w, h, t ->
        Px.halo(c, w / 2, h / 2, w * 0.5f, Renderer.withAlpha(Pal.VIOLET, 50))
        val sprite = when {
            name.startsWith("animal:") -> runCatching { animalSpriteName(de.taymaerz.abyssal.core.Animal.valueOf(name.removePrefix("animal:"))) }.getOrDefault("rotzahn")
            name.startsWith("body:") -> runCatching { bodySpriteName(Body.valueOf(name.removePrefix("body:"))) }.getOrDefault("rotzahn")
            else -> when (name) {
            "dream" -> if (kotlin.math.sin(t * 3f) > 0f) "sigil#hot" else "sigil"
            "beben" -> if (kotlin.math.sin(t * 20f) > 0f) "mahnmal" else "mahnmal#cool"
            "grubba" -> if (kotlin.math.sin(t * 7f) > 0f) "grubba_talk" else "grubba"
            else -> name
        } }
        val shake = if (name == "beben" && kotlin.math.sin(t * 31f) > 0f) Px.u else 0f
        Px.sprite(c, Sprites.get(sprite), w / 2 + shake, h / 2, w * 0.9f)
    }.also { liveViews += it }

    /** Ein Ereignis oder Traum: Figur, Text und die Wahlmöglichkeiten. */
    fun choice(ch: de.taymaerz.abyssal.core.Choice) {
        open(null) { s ->
            s.header(if (ch.key == "traum") Icon.EYE else Icon.BOOK, ch.title, ch.speaker)
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(portrait(ch.portrait), LinearLayout.LayoutParams(dp(84f), dp(84f)).apply { rightMargin = dp(12f) })
            row.addView(Ui.text(a, ch.text, 14.5f, Pal.TEXT), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            s.add(row, 4f)
            s.section(if (ch.key == "traum") tr("Welcher Traum wird wahr?", "Which dream comes true?") else tr("Deine Entscheidung", "Your decision"))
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
            if (ch.key == "beute" && g.rewards.isNotEmpty()) {
                s.section(tr("Bisherige Belohnungen", "Rewards so far"))
                s.para(g.rewards.joinToString("\n") { "• ${it.label}: ${it.info}" })
            }
            if (ch.key == "traum" && g.boons.isNotEmpty()) {
                s.section(tr("Erfüllte Träume", "Fulfilled dreams"))
                s.para(g.boons.joinToString("\n") { "• ${it.label}: ${it.text}" })
            }
            s.para(tr("Schließen geht – die Wahl wartet dann ein wenig.", "You can close this – the choice will wait a little."), Pal.MUTED, 12f)
        }
    }

    // =====================================================================
    // Fraktion, Aufwertungen, Diplomatie
    // =====================================================================

    /** Zu Spielbeginn: eine von drei Fraktionen wählen. */
    fun factionChoice() {
        open(null) { s ->
            s.header(Icon.SWORD, tr("Wähle deine Fraktion", "Choose your faction"), tr("Der langfristige Plan", "The long-term plan"))
            s.para(tr("Jede Fraktion hat sieben Einheiten mit je drei Verbesserungen, eigene Nahrung, eine eigene Falle, eine eigene Hand und ein eigenes System. Die Wahl gilt für den ganzen Spielstand.", "Every faction has seven units with three upgrades each, its own food, its own trap, its own hand and its own system. The choice lasts for the whole save."), Pal.DIM, 13f)
            for (f in Faction.entries) {
                val units = rosterOf(f)
                s.add(Ui.card(
                    a, factionPreview(f), f.label,
                    f.motto + "\n" + f.systemInfo + "\n" + f.tone.label + ": " + f.tone.info + "\n\n" +
                        tr("Nahrung: ${f.food} · Falle: ${factionTrapOf(f).label}\n${f.hand}", "Food: ${f.food} · trap: ${factionTrapOf(f).label}\n${f.hand}") + "\n" +
                        tr("Einheiten: " + units.joinToString { it.label }, "Units: " + units.joinToString { it.label }),
                    state = stateChip(f.system, f.accent),
                ) {
                    factionStory(f)
                }, 8f)
            }
            s.para(tr("Später lässt sich die Fraktion nicht mehr wechseln – nur ein neues Spiel beginnt eine andere.", "You cannot change the faction later – only a new game starts a different one."), Pal.MUTED, 12f)
        }
    }

    /** Bild eines Volks: seine Anführerin oder sein Anführer vorn, zwei typische Einheiten dahinter. */
    private fun factionPreview(f: Faction, wide: Boolean = false): PreviewView {
        val units = rosterOf(f).filter { it.stats.role != de.taymaerz.abyssal.core.Role.BELAGERER }
        val line = if (wide) units else factionFaces(f)
        return PreviewView(a) { c, w, h, t ->
            Px.halo(c, w / 2, h / 2, minOf(w, h) * 0.6f, Renderer.withAlpha(f.color, 90))
            if (wide) {
                val step = w / line.size
                for ((i, b) in line.withIndex()) {
                    val hop = if (((t * 1.5f + i * 0.4f) % line.size).toInt() == i) Px.u * 2 else 0f
                    Px.sprite(c, Sprites.get(bodySpriteName(b)), step * (i + 0.5f), h * 0.55f - hop, minOf(step, h * 0.9f))
                }
            } else {
                Px.sprite(c, Sprites.get(bodySpriteName(line[1])), w * 0.27f, h * 0.34f, w * 0.52f)
                Px.sprite(c, Sprites.get(bodySpriteName(line[2])), w * 0.73f, h * 0.34f, w * 0.52f)
                Px.sprite(c, Sprites.get(bodySpriteName(line[0])), w * 0.5f, h * 0.62f, w * 0.72f)
            }
        }.also { if (wide) liveViews += it }
    }

    /** Startgeschichte eines Volks; erst der Knopf legt die Wahl fest. */
    fun factionStory(f: Faction) {
        open(null) { s ->
            s.header(Icon.SWORD, f.label, f.motto)
            s.add(Ui.column(a).apply { addView(factionPreview(f, wide = true), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76f))) }, 4f)
            s.para(f.story, Pal.TEXT, 15f)
            s.para(f.systemInfo, Pal.DIM, 13f)
            s.para(f.tone.label + ": " + f.tone.info, Pal.DIM, 13f)
            s.add(Ui.button(a, tr("Mit diesem Volk beginnen", "Begin with this people")) {
                val err = g.chooseFaction(f)
                if (err != null) a.toast(err) else { Sfx.play(Sfx.S.FANFARE); a.sheet?.close(); a.enterGame() }
            }, 10f)
            s.add(Ui.button(a, tr("Zurück zur Auswahl", "Back to the selection"), primary = false) { factionChoice() }, 6f)
        }
    }

    /** Im Menü: eigene Fraktion, Einheiten und Verbesserungen nachlesen. */
    fun factionInfo() {
        open(null) { s ->
            val f = g.faction
            s.header(Icon.SWORD, f.label, f.system)
            s.para(f.motto, Pal.TEXT, 14f)
            s.para(f.systemInfo, Pal.DIM, 13f)
            s.para(f.tone.label + ": " + f.tone.info, Pal.DIM, 13f)
            s.section(tr("Wie alles begann", "How it all began"))
            s.para(f.story, Pal.TEXT, 14f)
            s.section(tr("Eigene Zahlen", "Your numbers"))
            s.para(tr("Nahrung ${f.food} · Falle ${factionTrapOf(f).label} · ${f.hand}", "Food ${f.food} · trap ${factionTrapOf(f).label} · ${f.hand}"), Pal.DIM, 13f)
            s.para(tr("Technologiestrang: ${f.techStrand}", "Technology strand: ${f.techStrand}"), Pal.MUTED, 12f)
            s.section(tr("Die sieben Einheiten", "The seven units"))
            for (b in g.roster()) {
                val unlocked = g.unitUnlocked(b)
                s.add(Ui.card(
                    a, bodyPreview(b), b.label,
                    tr("${b.stats.role.label} · ${g.tierName(b.tier)} · Verbesserung ${g.upgradeLevel(b)}/3", "${b.stats.role.label} · ${g.tierName(b.tier)} · upgrade ${g.upgradeLevel(b)}/3") +
                        if (unlocked) "" else tr("\nGesperrt – Forschung und Gebäude fehlen.", "\nLocked – research and building missing."),
                    state = if (unlocked) stateChip(tr("frei", "unlocked"), Pal.GOOD) else stateChip(tr("gesperrt", "locked"), Pal.MUTED),
                    enabled = false, onClick = {},
                ))
            }
        }
    }

    private var heroSlot = 0

    /** Der Vorbote: Heldenbogen mit Disziplinen, Fähigkeiten und Eigenschaften. */
    fun herald() {
        open(null) { s ->
            val h = g.herald
            g.heraldPointsHint = false
            pr.heraldLook = h.look
            s.header(Icon.STAR, h.name + (if (h.title.isNotBlank()) " " + h.title else ""),
                tr("${h.origin.label} · Stufe ${h.level} von ${Herald.MAX_LEVEL}", "${h.origin.label} · level ${h.level} of ${Herald.MAX_LEVEL}"))
            val champ = g.champion
            val top = Ui.column(a).apply { background = Ui.panelBg(a, 14f); setPadding(dp(14f), dp(10f), dp(14f), dp(12f)) }
            top.addView(liveText({
                if (h.maxed) tr("Erfahrung ${h.xp.toInt()} · höchste Stufe", "Experience ${h.xp.toInt()} · highest level")
                else tr("Erfahrung ${h.xp.toInt()} / ${h.nextLevelXp.toInt()}", "Experience ${h.xp.toInt()} / ${h.nextLevelXp.toInt()}")
            }, 13f))
            top.addView(liveBar({ h.progress }, Pal.GOLD, 8f), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8f)).apply { topMargin = dp(8f) })
            top.addView(liveText({
                val c = g.champion
                (if (c == null) tr("Er ist gerade nicht im Berg.", "He is not in the mountain right now.")
                else tr("Leben ${c.hp.toInt()}/${c.maxHp.toInt()} · Angriff ${c.attack.toInt()} · Gefolge ${g.warbandSize()}/${h.warbandCap}",
                    "Health ${c.hp.toInt()}/${c.maxHp.toInt()} · attack ${c.attack.toInt()} · retinue ${g.warbandSize()}/${h.warbandCap}")) +
                    tr("\nBeliebtheit ${h.popularity} · Feilschen ${if (h.haggle > 0f) "−" else ""}${(h.haggle * 100).toInt()} % · Kraft ${h.power.toInt()}/${h.maxPower.toInt()}",
                        "\nPopularity ${h.popularity} · haggling ${if (h.haggle > 0f) "−" else ""}${(h.haggle * 100).toInt()} % · power ${h.power.toInt()}/${h.maxPower.toInt()}")
            }, 12.5f, Pal.TEXT), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8f) })
            s.add(Ui.card(a, champ?.let { creaturePreview(it) } ?: bodyPreview(h.look), h.name, h.origin.info, onClick = null), 2f)
            s.add(top, 2f)

            // ---------- Kampffähigkeiten und Schnellleiste ----------
            s.para(tr("Fällt ${h.name}, ist die Partie zu Ende.", "If ${h.name} falls, the game is over."), Pal.DANGER, 13f)
            s.section(tr("Kampffähigkeiten", "Combat skills"))
            s.para(tr("Wähle einen Platz, dann die Fähigkeit, die dort liegen soll. In der Leiste genügt ein Tipp: Ziele sucht sie sich selbst.", "Pick a slot, then the skill to put there. In the bar one tap is enough: skills find their own targets."), Pal.DIM, 12.5f)
            s.add(buttons(*h.slots.indices.map { k ->
                Ui.button(a, "${k + 1}", primary = k == heroSlot) { heroSlot = k; refresh() }
            }.toTypedArray()), 4f)
            for (sk in de.taymaerz.abyssal.core.HeroSkill.entries) {
                val own = h.level >= sk.level; val at = h.slots.indexOf(sk)
                s.add(Ui.card(a, iconPreview(a.overlay.skillIcon(sk), null, if (own) sk.color else Pal.MUTED), sk.label,
                    sk.info + tr("\n${sk.cost} Kraft · lädt ${sk.cooldown.toInt()} s", "\n${sk.cost} power · recharges ${sk.cooldown.toInt()} s"),
                    state = when {
                        !own -> stateChip(tr("Stufe ${sk.level}", "level ${sk.level}"), Pal.MUTED)
                        at >= 0 -> stateChip(tr("Platz ${at + 1}", "slot ${at + 1}"), Pal.GOLD, fill = true)
                        else -> null
                    }, enabled = own) { act(h.setSlot(heroSlot, sk)) })
            }

            // ---------- Disziplinen ----------
            s.section(tr("Disziplinen", "Disciplines"))
            s.para(
                tr("Mit jeder Stufe bekommt der Held ${Herald.POINTS_PER_LEVEL} Punkte zum Vergeben. Training kostet Gold und Zeit und bringt einen weiteren Punkt. Höchstwert ${Herald.MAX_DISCIPLINE}, Eigenschaften können darüber hinaus wirken.",
                    "Every level gives the hero ${Herald.POINTS_PER_LEVEL} points to assign. Training costs gold and time and adds one more point. Maximum ${Herald.MAX_DISCIPLINE}; traits can push past it."),
                Pal.DIM, 12.5f,
            )
            if (h.freePoints > 0) s.para(tr("★ ${h.freePoints} Punkte frei – tippe auf „+“.", "★ ${h.freePoints} points free – tap “+”."), Pal.GOLD, 14f)
            h.training?.let { d ->
                s.add(liveText({ h.training?.let { tr("Training: ${it.label} – noch ${h.trainLeft.toInt()} s", "Training: ${it.label} – ${h.trainLeft.toInt()} s left") } ?: tr("Training beendet.", "Training complete.") }, 13f, Pal.GOLD))
            }
            for (d in Discipline.entries) {
                val b = h.base(d); val e = h.eff(d)
                val shift = e - b
                val title = "${d.label}  $b" + (if (shift != 0) (if (shift > 0) "  (+$shift)" else "  (−${-shift})") else "")
                val buttons = mutableListOf<View>()
                if (h.freePoints > 0 && b < Herald.MAX_DISCIPLINE) buttons += Ui.button(a, "+") { act(g.assignDiscipline(d)) }
                if (h.training == null && b < Herald.MAX_DISCIPLINE) {
                    val cost = h.trainCost(d).toInt()
                    buttons += Ui.button(a, tr("Trainieren $cost G", "Train $cost g"), primary = false, enabled = g.gold >= cost) {
                        act(g.trainDiscipline(d), tr("Das Training beginnt.", "Training begins."))
                    }
                }
                s.add(Ui.card(a, null, title, d.info,
                    state = if (buttons.isEmpty()) null else Ui.column(a).apply { buttons.forEachIndexed { k, v -> addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { if (k > 0) topMargin = dp(4f) }) } },
                    onClick = null))
            }

            // ---------- Fähigkeiten ----------
            s.section(tr("Fähigkeiten", "Abilities"))
            for (ab in HeraldAbility.entries.sortedBy { !h.has(it) }) {
                val own = h.has(ab)
                s.add(Ui.card(
                    a, iconPreview(Icon.STAR, null, if (own) Pal.GOLD else Pal.MUTED), ab.label,
                    ab.info + "\n" + (if (ab.isDeed) tr("Tat: ", "Deed: ") else tr("Braucht: ", "Needs: ")) + ab.how,
                    state = if (own) stateChip(if (ab in h.granted) tr("Gabe", "gift") else tr("frei", "unlocked"), Pal.GOOD, fill = true)
                    else stateChip(if (ab.isDeed) tr("Tat", "deed") else tr("gesperrt", "locked"), Pal.MUTED),
                    enabled = own, onClick = null,
                ))
            }

            // ---------- Eigenschaften ----------
            s.section(tr("Eigenschaften", "Traits"))
            s.para(tr("Eigenschaften entstehen aus dem, was der Held erlebt, und verschieben seine Disziplinen.", "Traits grow out of what the hero lives through and shift his disciplines."), Pal.DIM, 12.5f)
            for (t in HeroTrait.entries.filter { it in h.traits || !it.born }) {
                val own = t in h.traits
                s.add(Ui.card(a, null, t.label, "${t.info}\n${t.shiftText}" + (if (!own) "\n" + t.how else ""),
                    state = if (own) stateChip(tr("hat er", "has it"), Pal.GOOD, fill = true) else null,
                    enabled = own, onClick = null))
            }
            s.para(tr("Erlebt: ${h.waves} Wellen · ${h.kills} Helden erschlagen · ${h.falls}-mal gefallen · ${h.sites} Fundorte · ${h.beasts} Wesen",
                "Lived through: ${h.waves} waves · ${h.kills} heroes slain · fell ${h.falls} times · ${h.sites} sites · ${h.beasts} beasts"), Pal.MUTED, 12f)
        }
    }

    /** Drei Verbesserungen je Einheit, für alle Kreaturen dieser Art. */
    private fun upgrades(s: Sheet) {
        s.para(tr("Jede Einheit hat drei Verbesserungen. Sie gelten für alle Kreaturen dieser Art – auch für später geschlüpfte.", "Every unit has three upgrades. They apply to all creatures of that kind – including later hatchlings."), Pal.DIM, 12.5f)
        var hidden = 0
        for (b in g.roster()) {
            val unlocked = g.unitUnlocked(b)
            if (!unlocked && !showSecrets) { hidden++; continue }
            s.section(b.label + " · " + g.tierName(b.tier))
            if (!unlocked) s.para(tr("Gesperrt. Forschung: ${b.requires?.label ?: "—"} · Gebäude: ${b.needsBuilding?.label ?: "—"}", "Locked. Research: ${b.requires?.label ?: "—"} · building: ${b.needsBuilding?.label ?: "—"}"), Pal.MUTED, 12f)
            for (u in UnitUpgrades.of(b)) {
                val owned = u.id in g.unitUpgrades
                val open = g.upgradeUnlocked(u)
                s.add(Ui.card(
                    a, null, u.label, u.info,
                    if (owned) emptyList() else costs(basalt = u.basalt, gold = u.gold, essence = u.essence),
                    state = when {
                        owned -> stateChip(tr("gilt", "active"), Pal.GOOD, fill = true)
                        !open -> IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) }
                        else -> null
                    },
                    enabled = !owned && open,
                    onClick = { act(g.buyUpgrade(u), tr("Verbessert: ${u.label}", "Upgraded: ${u.label}")) },
                ))
            }
        }
        secrets(s, hidden)
    }

    /** Gesandtschaft: Zahlen fremder Fraktionen kaufen. */
    private fun diplomacy(s: Sheet) {
        s.para(tr("Die Gesandtschaft kauft Zahlen fremder Fraktionen: je ein dauerhafter Vorteil für Gold und Essenz. Sie forscht außerdem mit.", "The embassy buys numbers from other factions: one lasting benefit each for gold and essence. It also adds research."), Pal.DIM, 12.5f)
        if (!g.embassyBuilt()) {
            s.add(Ui.card(
                a, buildingPreview(BuildingType.GESANDTSCHAFT), BuildingType.GESANDTSCHAFT.label,
                tr("Zuerst bauen (Forschung: ${BuildingType.GESANDTSCHAFT.requires?.label}). Bauten stehen auf einem freien Gangfeld.", "Build it first (research: ${BuildingType.GESANDTSCHAFT.requires?.label}). Buildings stand on a free corridor tile."),
                costs(basalt = BuildingType.GESANDTSCHAFT.basalt, gold = BuildingType.GESANDTSCHAFT.gold),
                state = IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) },
                enabled = false, onClick = {},
            ))
        }
        s.section(tr("Spione", "Spies"))
        val missing = g.spyReady()
        s.para(tr("Ein Spion bricht in eine fremde Fraktion auf und stiehlt eine Technologie, die du noch nicht kennst. Chance ${(g.spyChance() * 100).toInt()} % – jede Bekehrungskanzel dient als Tarnung. Wird er gefasst, kostet es Furcht.",
            "A spy sets out into a foreign faction and steals a technology you do not know yet. Chance ${(g.spyChance() * 100).toInt()} % – every conversion pulpit serves as cover. If he is caught, it costs fear."), Pal.DIM, 12.5f)
        s.add(Ui.card(
            a, iconPreview(Icon.SKULL, null, Pal.VIOLET), tr("Spion senden", "Send a spy"),
            tr("Kosten: ${Balance.SPY_GOLD} Gold, ${Balance.SPY_ESSENCE} Essenz · ${g.spiesSent} bisher entsandt",
                "Costs: ${Balance.SPY_GOLD} gold, ${Balance.SPY_ESSENCE} essence · ${g.spiesSent} sent so far") +
                (missing?.let { "\n$it" } ?: ""),
            state = stateChip(if (missing == null) tr("bereit", "ready") else tr("wartet", "waiting"), if (missing == null) Pal.GOLD else Pal.MUTED),
            highlighted = missing == null,
        ) { act(g.sendSpy(), tr("Der Spion ist unterwegs.", "The spy is on his way.")) })
        for (p in Diplomacy.offersFor(g.faction)) {
            val bought = p.key in g.pacts
            s.add(Ui.card(
                a, iconPreview(Icon.TABLET, null, p.faction.color), p.label,
                p.info + "\n" + tr("von ${p.faction.label} · ${p.faction.techStrand}", "from ${p.faction.label} · ${p.faction.techStrand}"),
                if (bought) emptyList() else costs(gold = p.gold, essence = p.essence),
                state = when {
                    bought -> stateChip(tr("gekauft", "bought"), Pal.GOOD, fill = true)
                    !g.embassyBuilt() -> IconView(a, Icon.LOCK, Pal.MUTED).apply { layoutParams = LinearLayout.LayoutParams(dp(22f), dp(22f)) }
                    else -> stateChip(p.faction.label, p.faction.color)
                },
                enabled = !bought && g.embassyBuilt(),
                onClick = { act(g.buyPact(p), tr("Gekauft: ${p.label}", "Bought: ${p.label}")) },
            ))
        }
    }

    /** Neues Spiel: Spiellänge, Schwierigkeit und Zahl der NPCs wählen (gemerkt für das nächste Mal). */
    fun newGameSetup(onStart: (de.taymaerz.abyssal.core.GameLength, de.taymaerz.abyssal.core.Difficulty, Int, WinRule, Boolean, Int) -> Unit) {
        val lengths = de.taymaerz.abyssal.core.GameLength.entries
        val diffs = de.taymaerz.abyssal.core.Difficulty.entries
        var len = lengths.firstOrNull { it.name == a.prefs.getString("newLength", null) } ?: de.taymaerz.abyssal.core.GameLength.KURZ
        var diff = diffs.firstOrNull { it.name == a.prefs.getString("newDifficulty", null) } ?: de.taymaerz.abyssal.core.Difficulty.NORMAL
        var rule = WinRule.entries.firstOrNull { it.name == a.prefs.getString("newRule", null) } ?: WinRule.KLASSISCH
        var together = a.prefs.getBoolean("newAlliedVictory", true)
        var deep = a.prefs.getInt("newFloors", de.taymaerz.abyssal.core.Floors.MAX).coerceIn(1, de.taymaerz.abyssal.core.Floors.MAX)
        var npcs = a.prefs.getInt("newNpcs", 1).coerceIn(0, de.taymaerz.abyssal.core.PvpLayout.MAX_SOLO)
        open(null) { s ->
            s.folding = true
            s.header(Icon.SWORD, tr("Neues Spiel", "New Game"), tr("Wie lange und wie hart?", "How long and how hard?"))
            s.section(tr("Spiellänge", "Game length") + " · ${len.label}", open = true)
            for (l in lengths) s.add(Ui.button(a, "${l.label} · ${tr("${l.waves} Wellen", "${l.waves} waves")}" + (if (l == len) " ✓" else ""), primary = l == len) { len = l; refresh() }, 4f)
            s.para(tr("Klassisch ist die erzählte Kampagne. Längere Partien würfeln ihre Wellen aus und lassen Bruder Aldric alle 25 Wellen zurückkehren.",
                "Classic is the narrated campaign. Longer games roll their waves at random and bring Brother Aldric back every 25 waves."), Pal.DIM, 12f)
            s.section(tr("Schwierigkeit", "Difficulty") + " · ${diff.label}")
            for (d in diffs) s.add(Ui.button(a, d.label + (if (d == diff) " ✓" else ""), primary = d == diff) { diff = d; refresh() }, 4f)
            s.para(tr("Bestimmt Zahl, Zähigkeit und Wachstum der Helden je Welle.", "Sets the number, toughness and growth of heroes per wave."), Pal.DIM, 12f)
            s.section(tr("Etagen", "Floors") + " · $deep")
            s.add(Ui.segmented(a, (1..de.taymaerz.abyssal.core.Floors.MAX).map { "$it" }, deep - 1) { deep = it + 1; refresh() }, 4f)
            s.para(tr("Tiefere Etagen bleiben verschlossen, bis du eine Treppe gräbst. Unten warten Truhen, reichere Adern und ein zweiter Eingang für Helden.", "Deeper floors stay sealed until you dig stairs. Below wait chests, richer veins and a second entrance for heroes."), Pal.DIM, 12f)
            s.section(tr("Siegbedingung", "Victory condition") + " · ${rule.label}")
            for (w in WinRule.entries) s.add(Ui.button(a, w.label + (if (w == rule) " ✓" else ""), primary = w == rule) { rule = w; if (w == WinRule.VERNICHTUNG && npcs == 0) npcs = 1; refresh() }, 4f)
            s.para(rule.info, Pal.DIM, 12f)
            if (rule == WinRule.VERNICHTUNG) {
                s.add(Ui.segmented(a, listOf(tr("Verbündeter Sieg", "Allied victory"), tr("Nur einer bleibt", "Only one remains")), if (together) 0 else 1) { together = it == 0; refresh() }, 4f)
                s.para(if (together) tr("Verbündete Kulte dürfen stehen bleiben. Mindestens einen Herzstein musst du trotzdem zerschlagen.", "Allied cults may remain standing. You still have to shatter at least one Heartstone.")
                    else tr("Auch Verbündete müssen am Ende fallen.", "Allies must fall in the end, too."), Pal.DIM, 12f)
            }
            if (rule == WinRule.NACHLEBEN) s.para(tr("Keine NPCs: Hier gibt es nur euch zwei.", "No NPCs: it is just the two of you."), Pal.DIM, 12f)
            else { s.section(tr("Gegner im Berg", "Enemies in the mountain") + " · " + (if (npcs == 0) tr("keine", "none") else (if (npcs == 1) tr("1 Neutrum", "1 Neutrum") else tr("$npcs Neutren", "$npcs Neutrums")) + tr(" + Nachbar", " + neighbour")))
            val first = if (rule == WinRule.VERNICHTUNG) 1 else 0
            s.add(Ui.segmented(a, (first..de.taymaerz.abyssal.core.PvpLayout.MAX_SOLO).map { "$it" }, npcs - first) { npcs = it + first; refresh() }, 4f)
            s.para(tr("Vor deinem Tor liegen so viele Neutren, jedes mit einem eigenen Kult. Dahinter wartet ein Gegner, dessen Reich so groß ist wie deines. Alles, was dich angreift, kommt durch dein Tor. Fällt sein Herzstein, gewinnst du.",
                "That many Neutrums lie before your gate, each with its own cult. Beyond them waits an enemy whose realm is as large as yours. Everything that attacks you comes through your gate. If its Heartstone falls, you win."), Pal.DIM, 12f) }
            s.add(buttons(
                Ui.button(a, tr("Abbrechen", "Cancel"), primary = false) { a.sheet?.close() },
                Ui.button(a, tr("Beginnen", "Begin")) {
                    a.prefs.edit().putString("newLength", len.name).putString("newDifficulty", diff.name).putInt("newNpcs", npcs).putInt("newFloors", deep).putString("newRule", rule.name).putBoolean("newAlliedVictory", together).apply()
                    a.sheet?.close(); onStart(len, diff, if (rule == WinRule.NACHLEBEN) 0 else npcs, rule, together, deep)
                },
            ).apply { tag = FREE }, 12f)
        }
    }

    fun notice(title: String, text: String) {
        open(null) { s ->
            s.header(Icon.SKULL, title, null)
            s.para(text, Pal.TEXT, 15f)
            s.add(buttons(Ui.button(a, tr("Verstanden", "Got it")) { a.sheet?.close() }), 12f)
        }
    }

    /** Unterbrochenes PvP-Spiel: weiterspielen oder aufgeben. */
    fun resumeMatch() {
        open(null) { s ->
            s.header(Icon.SWORD, tr("Dein PvP-Spiel läuft noch", "Your PvP Game Is Still On"), null)
            s.para(tr("Die App wurde mittendrin beendet. Dein Dorf ist so aufgehoben, wie du es verlassen hast, eine laufende Schlacht geht weiter.", "The app was closed halfway through. Your village is kept as you left it, and a battle in progress carries on."), Pal.TEXT, 15f)
            s.add(Ui.button(a, tr("Weiterspielen", "Resume")) { a.resumeMatch { err -> if (err != null) { a.toast(err); Sfx.play(Sfx.S.DENY); if (a.keptMatch() == null) a.sheet?.close() } } }, 10f)
            s.add(Ui.button(a, tr("Aufgeben", "Forfeit"), primary = false) { a.sheet?.close(); a.dropMatch() }, 6f)
            s.para(tr("Du kannst auch später über „Mehrspieler“ zurück, der Server wartet knapp zwei Stunden.", "You can also return later via “Multiplayer”; the server waits just under two hours."), Pal.DIM, 13f)
        }
    }

    fun confirm(title: String, text: String, okLabel: String, onOk: () -> Unit) {
        open(null) { s ->
            s.header(Icon.SKULL, title, null)
            s.para(text, Pal.TEXT, 15f)
            s.add(buttons(
                Ui.button(a, tr("Abbrechen", "Cancel"), primary = false) { a.sheet?.close() },
                Ui.button(a, okLabel) { a.sheet?.close(); onOk() },
            ), 12f)
        }
    }
}

/** Merkmal von Ansichten, die nie mit einem Abschnitt zuklappen. */
private const val FREE = "immer sichtbar"

private val RUNES = listOf(listOf("..#..", ".###.", "#.#.#", "..#..", "..#.."), listOf("#...#", "##.##", "#.#.#", "#...#", "#...#"), listOf(".###.", "#...#", "#.#.#", "#...#", ".###."), listOf("####.", "...#.", "..#..", ".#...", ".####"))
private val RUNE_COLORS = intArrayOf(0xFFFFB347.toInt(), 0xFF5FC8F0.toInt(), 0xFF9AD05A.toInt(), 0xFFFF7AA8.toInt())
