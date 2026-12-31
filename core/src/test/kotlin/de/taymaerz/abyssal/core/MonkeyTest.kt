package de.taymaerz.abyssal.core

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import org.json.JSONObject

/** Zufällige Eingaben für alle Völker, Etagen und Spielarten: kein Absturz, keine kaputten Werte, Spielstände bleiben gleich. */
class MonkeyTest {
    /** Beim Laden absichtlich anders: Aktive sind geheilt, Feldzüge kehren heim, Gefahren sind gerundet. */
    private val RELOADED = setOf("creatures", "lwDanger")
    private val found = ConcurrentHashMap<String, String>()
    private fun note(kind: String, where: String) { found.putIfAbsent(kind, where) }

    private val GERMAN = Regex("\\b(der|das|und|nicht|ist|ein|eine|einen|mit|für|von|auf|wird|dein|deine|noch|kein|keine|Stufe|alle|über|wenn|aus|bei|zum|zur|nur|mehr|oder|sind|dir|du|sie)\\b", RegexOption.IGNORE_CASE)
    private val ENGLISH = Regex("\\b(the|and|with|your|you|not|is|are|of|has|from|when|every|units)\\b", RegexOption.IGNORE_CASE)

    /** Meldungen und Karten bleiben in der eingestellten Sprache und enthalten keine Platzhalter. */
    private fun listen(g: Game, where: String) {
        for (s in g.log + g.cards.flatMap { listOf(it.title, it.text) }) {
            (if (Lang.english) GERMAN else ENGLISH).find(s)?.let { note("Sprache ${if (Lang.english) "EN" else "DE"} '${it.value}' ${s.take(110)}", where) }
            if ("null" in s || "NaN" in s || "|" in s || "\$" in s || "  " in s) note("Platzhalter ${s.take(110)}", where)
        }
    }

    private fun act(g: Game, r: Random, now: Long) {
        val i = r.nextInt(g.W * g.H); val c0 = g.creatures.randomOrNull(r); val f = r.nextInt(g.floors)
        // Meist nahe an begehbarem Boden, damit etwas passiert.
        val near = (0 until 30).map { r.nextInt(g.W * g.H) }.firstOrNull { g.walkable(it) && g.own(it % g.W, it / g.W) && g.floorOf(it / g.W) == f } ?: i
        val x = (near % g.W + r.nextInt(-2, 3)).coerceIn(-1, g.W); val y = (near / g.W + r.nextInt(-2, 3)).coerceIn(-1, g.H); val wx = x + r.nextFloat(); val wy = y + r.nextFloat()
        when (r.nextInt(46)) {
            44 -> { g.setRally(x, y); if (r.nextInt(4) == 0) g.clearRally() }
            45 -> g.holdLine = r.nextBoolean()
            0, 1, 2, 3 -> repeat(6) { if (g.inside(x + it, y)) g.markPath(x + it, y, true) }
            4, 5 -> { val t = RoomType.entries.random(r); for (a in 0..2) for (b in 0..2) g.paintRoom(x + a, y + b, t) }
            6, 7, 8 -> g.placeBuilding(x, y, BuildingType.entries.random(r))
            9, 10 -> g.placeTrap(x, y, TrapType.entries.random(r))
            11, 12 -> g.castSpell(wx, wy, Spell.entries.random(r))
            13, 14 -> g.learn(Tech.entries.random(r))
            15 -> g.digStairs(x, y)
            16 -> g.summonImp()
            17 -> if (g.pickUp(c0?.x ?: wx, c0?.y ?: wy)) g.drop(wx, wy)
            18 -> g.prod(c0?.x ?: wx, c0?.y ?: wy)
            19, 20 -> g.currentChoice()?.let { ch -> g.choose(r.nextInt(ch.options.size)) }
            21 -> g.show?.let { g.flipCard(r.nextInt(5)) }
            22 -> if (g.inside(x, y)) g.demolish(x, y)
            23 -> g.markNiche(x, y, r.nextBoolean())
            24 -> g.startWave()
            25 -> g.useHeroSkill(HeroSkill.entries.random(r))
            26 -> { g.herald.auto = r.nextBoolean(); g.commandHero(wx, wy) }
            27 -> g.forge(Gear.entries.random(r))
            28 -> g.buildShip(ShipType.entries.random(r))
            29 -> g.sendKeg()
            30 -> g.wonders.randomOrNull(r)?.let { g.claimWonder(it); g.spinWheel(it) }
            31 -> g.npcs.randomOrNull(r)?.let { n -> g.setStance(n, Npc.State.entries.random(r)); g.giftNpc(n); if (r.nextInt(4) == 0) g.marchOnNpc(g.creatures.shuffled(r).take(4), n) }
            32 -> if (g.creatures.size > 1) g.combineUnits(g.creatures.random(r), g.creatures.random(r))
            33 -> c0?.let { g.startFusion(it, Aspect.entries.shuffled(r).take(2)) }
            34 -> g.startExpedition(ExpeditionTarget.entries.random(r), Stance.entries.random(r), g.creatures.shuffled(r).take(3), now)
            35 -> g.springGrand(near)
            36 -> { g.hireMercenary(Body.entries.random(r)); g.hireHero(); g.upgradeGuild() }
            37 -> g.creatures.randomOrNull(r)?.let { c -> Trinket.entries.random(r).let { t -> g.buyTrinket(t, c) }; if (r.nextInt(3) == 0) g.sellTrinket(c) }
            38 -> g.mountWallPart(near, WallPart.entries.random(r))
            39 -> { g.addSiegeTower(); g.upgradeEngine(near); g.orderFill(near) }
            40 -> g.wilds.randomOrNull(r)?.let { if (r.nextBoolean()) g.tameWild(it) else g.studyWild(it) }
            41 -> g.startSurface()?.let { } ?: g.sendSurfaceWave(g.creatures.shuffled(r).take(4))
            42 -> { g.proclaim(Commandment.entries.random(r)); g.tradeBasalt() }
            43 -> if (g.creatures.count { it.fighting } < 30) g.spawnCreature(Body.entries.random(r))
        }
    }

    private fun check(g: Game, tag: String) {
        fun num(n: String, v: Float, lo: Float = 0f) { if (!v.isFinite() || v < lo) note("Wert $n", "$tag = $v") }
        num("gold", g.gold); num("food", g.food); num("basalt", g.basalt); num("essence", g.essence); num("heart", g.heartHp, -9999f); num("fear", g.fear); num("devotion", g.devotion)
        for (c in g.creatures) { if (c.state != CreatureState.EXPEDITION) num("Kreatur hp ${c.state}", c.hp, -0.01f); if (!c.x.isFinite() || !c.y.isFinite() || !g.inside(c.x.toInt(), c.y.toInt())) note("Kreatur außerhalb ${c.state}", "$tag ${c.body} ${c.x} ${c.y}") }
        for (h in g.heroes) { num("Held hp", h.hp, -9999f); if (!h.x.isFinite() || !h.y.isFinite() || !g.inside(h.x.toInt(), h.y.toInt())) note("Held außerhalb", "$tag ${h.type} ${h.x} ${h.y}") }
        for (m in g.imps) if (!g.inside(m.x.toInt(), m.y.toInt()) || !g.walkable(m.x.toInt(), m.y.toInt()) && g.tiles[g.idx(m.x.toInt(), m.y.toInt())] != Tile.HEART) note("Wichtel im Fels", "$tag ${m.x} ${m.y} ${g.tiles[g.idx(m.x.toInt(), m.y.toInt())]}")
    }

    private fun diff(a: Any?, b: Any?, path: String): String? = when {
        a is JSONObject && b is JSONObject -> (a.keySet() + b.keySet()).firstNotNullOfOrNull { k -> diff(a.opt(k), b.opt(k), "$path/$k") }
        a is org.json.JSONArray && b is org.json.JSONArray -> if (a.length() != b.length()) "$path Länge ${a.length()}→${b.length()}" else (0 until a.length()).firstNotNullOfOrNull { diff(a.opt(it), b.opt(it), "$path/#") }
        a is Number && b is Number -> if (kotlin.math.abs(a.toDouble() - b.toDouble()) > 0.02 + kotlin.math.abs(a.toDouble()) * 1e-4) "$path $a→$b" else null
        // Auf 0 gerundete Restzeiten fehlen danach.
        a is Number && b == null && kotlin.math.abs(a.toDouble()) < 0.01 -> null
        else -> if (a.toString() == b.toString()) null else "$path ${a.toString().take(60)}→${b.toString().take(60)}"
    }

    private fun play(n: Int, until: Long, seedBase: Long, steps: Int) {
        val seed = seedBase + n; val r = Random(seed); val fac = Faction.entries[n % Faction.entries.size]; val floors = if (n % 2 == 0) 4 else 1; val npcs = n % 3
        val tag0 = "Lauf $n $fac Etagen $floors NPC $npcs"; var at = "Start"
        try {
            // Jede fünfte Partie ist ein PvP-Feld mit KI-Dörfern.
            val pvp = n % 5 == 4
            var g = if (pvp) Game(seed, pvpPlayers = 2 + n % 3, pvpSeat = 0, pvpAi = 1 + n % 3) else Game(seed, soloNpcs = npcs, floors = floors); g.chooseFaction(fac); if (!pvp) g.winRule = WinRule.entries[n % WinRule.entries.size]
            var now = 1_800_000_000_000L; val seen = HashSet<String>()
            for (t in 0 until steps) {
                if (System.nanoTime() > until || g.gameOver || g.victory) return
                g.gold = g.gold.coerceAtLeast(250f).coerceAtMost(1500f); g.basalt = maxOf(g.basalt, 200f); g.food = maxOf(g.food, 80f); g.essence = maxOf(g.essence, 80f); g.research = maxOf(g.research, 60f)
                if (r.nextInt(3) > 0) g.heartHp = g.heartMax
                at = "Eingabe $t"; act(g, r, now); if (g.currentChoice() != null && t % 20 == 0) g.choose(0)
                at = "Schritt $t"; repeat(5) { now += 200; g.update(0.2f, now) }
                listen(g, "$fac $at"); g.cards.clear()
                if (t % 25 == 0) check(g, "$tag0 $at")
                if (!pvp && t % 250 == 249 && !g.gameOver && !g.victory) {
                    at = "Speichern $t"; g.regroupBattalions(); g.assignMounts(); val s = SaveGame.save(g, now); val l = SaveGame.load(s).first; val s2 = SaveGame.save(l, now)
                    val a = JSONObject(s); val b = JSONObject(s2)
                    for (k in a.keySet() + b.keySet() - RELOADED - (if (g.heroes.isNotEmpty()) setOf("mounts") else emptySet() /* Reittiere wechseln in der Schlacht nicht, beim Laden schon */)) diff(a.opt(k), b.opt(k), k)?.let { d -> if (seen.add(k)) note("Spielstand $k", "$tag0 $at: $d") }
                    g = l
                }
            }
        } catch (e: Throwable) {
            val st = e.stackTrace.filter { it.className.startsWith("de.taymaerz") }.take(4).joinToString(" < ") { "${it.fileName}:${it.lineNumber}" }
            note("${e::class.simpleName} ${e.message?.take(80)} @ ${st.substringBefore(" < ")}", "$tag0 $at $st")
        }
    }

    @Test
    fun nothingBreaksUnderRandomInput() {
        // Im normalen Testlauf immer dieselben zwölf kurzen Partien; MONKEY_SECONDS sucht so lange in immer neuen weiter.
        val secs = System.getenv("MONKEY_SECONDS")?.toLong(); val base = (System.getenv("MONKEY_SEED") ?: "1000").toLong()
        val until = System.nanoTime() + (secs ?: 600) * 1_000_000_000L; val next = java.util.concurrent.atomic.AtomicInteger()
        Lang.english = System.getenv("MONKEY_EN") != null
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4); val pool = Executors.newFixedThreadPool(threads)
        repeat(threads) { pool.execute { while (System.nanoTime() < until) { val n = next.getAndIncrement(); if (secs == null && n >= 12) break; play(n, until, base, if (secs == null) 260 else 2500) } } }
        pool.shutdown(); assertTrue(pool.awaitTermination((secs ?: 600) + 60, TimeUnit.SECONDS), "Eine Partie hängt")
        println("MONKEY Läufe ${next.get()}"); for ((k, v) in found) println("MONKEY $k :: $v")
        assertTrue(found.isEmpty(), found.entries.joinToString("\n") { "${it.key} :: ${it.value}" })
    }

    /** Der Fund des ersten langen Laufs: Eine Adoption mitten im Schlag ließ das Spiel abstürzen. */
    @Test
    fun adoptingInTheMiddleOfAFightIsSafe() {
        val g = Game(5); g.chooseFaction(Faction.PFOTENREICH); repeat(6) { g.spawnCreature(g.broodBody).xp = 300f }
        var t = 0
        while (g.creatures.none { it.body == Body.PFOT_MENSCH } && t++ < 6000) {
            g.heartHp = g.heartMax; g.food = 200f; g.cards.clear()
            if (g.heroes.size < 6) g.heroes += Hero(HeroType.KNAPPE, g.heartX + 0.5f, g.heartY - 3f).also { it.hp = 5f }
            g.update(0.1f, 1L)
        }
        assertTrue(g.creatures.any { it.body == Body.PFOT_MENSCH })
    }
}
