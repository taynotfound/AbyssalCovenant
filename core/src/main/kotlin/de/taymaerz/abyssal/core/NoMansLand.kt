package de.taymaerz.abyssal.core

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Niemandsland (nur PvP): das Land zwischen den Zonen und der Ring um die ganze Karte.
 *
 * - Graben dauert [DIG]-mal so lang, bauen geht nicht.
 * - Mitten hindurch läuft **Grenzgestein** ([Tile.GRENZE]): nicht zu graben, nicht zu überwinden – mit zufälligen
 *   Lücken. Die Lücken sind so gelegt, dass jedes Gebiet jedes andere erreichen kann.
 * - [RESOURCES]-mal so viele Adern wie in einem Gebiet.
 * - **Mythische Wesen** hausen in Horten ([Beast]) und
 * - **Fundorte** ([Site]) warten im Fels: Wer sie freigräbt, löst ein Ereignis mit massiven Folgen aus.
 */
object NoMansLand {
    const val DIG = 10f
    const val RESOURCES = 5f
    /** Reichweite, in der ein Wesen alles angreift, was sich seinem Hort nähert. */
    const val AURA = 2.2f

    /** Legt Grenzgestein, Adern, Horte und Fundorte. Gleicher Zufall für alle Spieler. */
    fun lay(g: Game, l: PvpLayout, r: Random) {
        border(g, l, r)
        g.placeNoMansVeins(r)
        val spots = candidates(g, l)
        // Horte: eine kleine Höhle mit einem mythischen Wesen darin.
        val lairs = pick(spots, l.players * 2 + 2, 8f, r, emptyList())
        for ((x, y) in lairs) {
            for (dy in -1..1) for (dx in -1..1) g.tiles[g.idx(x + dx, y + dy)] = Tile.FLOOR
            g.beasts += Beast(Mythic.entries[r.nextInt(Mythic.entries.size)], x, y)
        }
        // Fundorte: im Fels verborgen, jede Art höchstens einmal, solange es Arten gibt.
        val kinds = SiteKind.entries.shuffled(r).toMutableList()
        for ((x, y) in pick(spots, l.players * 3 + 3, 7f, r, lairs)) {
            val k = kinds.removeFirstOrNull() ?: SiteKind.entries[r.nextInt(SiteKind.entries.size)]
            g.tiles[g.idx(x, y)] = Tile.ROCK
            g.sites += Site(k, x, y)
        }
        g.mapVersion++
    }

    /** Grenzgestein auf der Mittellinie zwischen den Zonen, mit Lücken, bis alles verbunden ist. */
    private fun border(g: Game, l: PvpLayout, r: Random) {
        val w = g.W; val h = g.H; val n = w * h
        // Mehrquellen-Suche: Welche Zone liegt jedem Feld des Niemandslands am nächsten?
        val near = IntArray(n) { Int.MIN_VALUE }
        val dist = IntArray(n) { Int.MAX_VALUE }
        val queue = ArrayDeque<Int>()
        for (i in 0 until n) {
            val id = l.zoneId(i % w, i / w)
            if (id >= 0) { near[i] = id; dist[i] = 0; queue += i }
        }
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val x = i % w; val y = i / w
            for ((nx, ny) in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) {
                if (nx !in 0 until w || ny !in 0 until h) continue
                val j = ny * w + nx
                if (dist[j] != Int.MAX_VALUE) continue
                dist[j] = dist[i] + 1; near[j] = near[i]; queue += j
            }
        }
        val seed = r.nextInt()
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (l.zoneId(x, y) != PvpLayout.NIEMAND || dist[i] < 2) continue
            val right = near[i + 1]; val down = near[i + w]
            if ((right != near[i] && l.zoneId(x + 1, y) == PvpLayout.NIEMAND) || (down != near[i] && l.zoneId(x, y + 1) == PvpLayout.NIEMAND)) {
                // Zufällige Unterbrechungen: wo das Rauschen hoch ist, klafft eine Lücke.
                if (Biome.noise(x * 0.13f, y * 0.13f, seed) < 0.7f) g.tiles[i] = Tile.GRENZE
            }
        }
        connect(g, l, r)
    }

    /** Bricht Lücken ins Grenzgestein, bis von jedem Herzstein jeder andere erreichbar ist (Fels gilt als grabbar). */
    private fun connect(g: Game, l: PvpLayout, r: Random) {
        val w = g.W
        fun passable(i: Int) = when (g.tiles[i]) { Tile.HARD, Tile.GRENZE, Tile.WASSER, Tile.NEUTRUM -> false; else -> true }
        val hearts = l.territories.map { g.idx(it.x0 + Game.HEART_X, it.y0 + Game.HEART_Y - 2) }
        repeat(400) {
            val seen = BooleanArray(g.tiles.size)
            val q = ArrayDeque(listOf(hearts[0])); seen[hearts[0]] = true
            while (q.isNotEmpty()) {
                val i = q.removeFirst()
                for (j in intArrayOf(i + 1, i - 1, i + w, i - w)) if (j in seen.indices && !seen[j] && passable(j)) { seen[j] = true; q += j }
            }
            if (hearts.all { seen[it] }) return
            // Grenzstein oder Wasser zwischen Erreichtem und Unerreichtem: dort eine Lücke brechen.
            val cut = g.tiles.indices.filter { i ->
                (g.tiles[i] == Tile.GRENZE || g.tiles[i] == Tile.WASSER) &&
                    intArrayOf(i + 1, i - 1, i + w, i - w).let { nb -> nb.any { it in seen.indices && seen[it] } && nb.any { it in seen.indices && !seen[it] && passable(it) } }
            }
            if (cut.isEmpty()) return
            val c = cut[r.nextInt(cut.size)]
            for (j in intArrayOf(c, c + 1, c - 1, c + w, c - w)) if (j in g.tiles.indices && (g.tiles[j] == Tile.GRENZE || g.tiles[j] == Tile.WASSER)) g.tiles[j] = Tile.ROCK
        }
    }

    /** Felder tief im Niemandsland: nicht am Grenzgestein, mindestens 3 Felder von jeder Zone. */
    private fun candidates(g: Game, l: PvpLayout): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for (y in 3 until g.H - 3) for (x in 3 until g.W - 3) {
            var ok = true
            loop@ for (dy in -3..3) for (dx in -3..3) {
                if (l.zoneId(x + dx, y + dy) != PvpLayout.NIEMAND || g.tiles[g.idx(x + dx, y + dy)] == Tile.GRENZE) { ok = false; break@loop }
            }
            if (ok) out += x to y
        }
        return out
    }

    private fun pick(spots: List<Pair<Int, Int>>, count: Int, apart: Float, r: Random, avoid: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        val pool = spots.shuffled(r)
        for (p in pool) {
            if (out.size >= count) break
            if ((out + avoid).any { hypot((it.first - p.first).toFloat(), (it.second - p.second).toFloat()) < apart }) continue
            out += p
        }
        return out
    }

    // ------------------------------------------------------------------ Lauf

    fun update(g: Game, dt: Float) {
        if (g.pvp == null) return
        // Wesen verteidigen ihren Hort: Was zu nah kommt, nimmt Schaden.
        for (b in g.beasts) {
            if (!b.alive) continue
            b.cooldown -= dt
            if (b.cooldown > 0f) continue
            if (g.herald.has(HeraldAbility.BESTIENBANN)) continue
            val prey = g.creatures.filter { it.fighting && hypot(it.x - b.x - 0.5f, it.y - b.y - 0.5f) < AURA }.minByOrNull { it.hp }
            if (prey != null) {
                b.cooldown = 1f
                g.damageCreature(prey, b.kind.attack, b.kind.damage, null)
                g.effects += Effect(EffectKind.HIT, b.x + 0.5f, b.y + 0.5f, prey.x, prey.y, b.kind.color, 0.3f)
            }
        }
        // Fundorte werden entdeckt, sobald ein offenes Feld an sie grenzt.
        for (s in g.sites) {
            if (s.found) continue
            if (listOf(s.x + 1 to s.y, s.x - 1 to s.y, s.x to s.y + 1, s.x to s.y - 1).any { (x, y) -> g.walkable(x, y) }) discover(g, s)
        }
        // Expeditionen ins bodenlose Loch.
        for (s in g.sites) if (s.kind == SiteKind.LOCH && s.timer > 0f) {
            s.timer -= dt
            if (s.timer <= 0f) returnFromHole(g, s)
        }
        // Biokampfstoff: Gift zehrt an den Helden, solange er wirkt.
        if (g.noMans.poisonWaves > 0 && g.waveActive) {
            for (h in g.heroes.toList()) if (!h.npc) h.hp -= h.maxHp * 0.02f * dt
            g.heroes.removeAll { it.hp <= 0f && !it.npc }
        }
        if (g.waveIndex != g.noMans.lastWave) {
            if (g.noMans.poisonWaves > 0) g.noMans.poisonWaves--
            g.noMans.lastWave = g.waveIndex
        }
    }

    fun newDay(g: Game) {
        val s = g.noMans
        if (s.portalOpen) {
            g.essence = min(g.essenceCap, g.essence + 150f)
            g.fear = min(100f, g.fear + 10f)
            s.portalDays++
            if (s.portalDays % 2 == 0) climbOut(g, SiteKind.HOELLENPORTAL, HeroType.SCHILDRITTER, 2, 2.5f,
                tr("Dämonen steigen aus dem Höllenportal und stürmen deinen Herzstein!", "Demons climb out of the hell portal and storm your Heartstone!"))
        }
        if (s.giantPact) {
            if (g.gold >= GIANT_TRIBUTE) g.gold -= GIANT_TRIBUTE
            else {
                s.giantPact = false
                g.cards.addLast(Card(tr("Der Pakt bricht", "The pact breaks"),
                    tr("Du konntest den Riesen den Tribut nicht zahlen. Sie kommen die Wurzel herab – diesmal als Feinde.", "You could not pay the giants their tribute. They come down the root – as enemies this time."), CardKind.BAD, "🌳"))
                climbOut(g, SiteKind.YGGDRASIL, HeroType.PALADIN, 3, 3f, null)
            }
        }
        if (s.plague > 0) {
            s.plague--
            // Seuche: Jede Kreatur verliert ein Drittel ihres Lebens, Schwache sterben.
            g.creatures.filter { !it.isHerald }.forEach { it.hp -= it.maxHp * 0.34f }
            val dead = g.creatures.count { it.hp <= 0f && !it.isHerald }
            g.creatures.removeAll { it.hp <= 0f && !it.isHerald }
            if (dead > 0) g.log(tr("Die Seuche rafft $dead Kreaturen dahin.", "The plague takes $dead creatures."))
        }
    }

    private fun discover(g: Game, s: Site) {
        s.found = true
        g.tiles[g.idx(s.x, s.y)] = Tile.FLOOR
        g.mapVersion++
        g.cards.addLast(Card(tr("Fund im Niemandsland: ${s.kind.label}", "Find in no man's land: ${s.kind.label}"),
            s.kind.story + tr("\nEntscheide im Zellen-Menü unter „Niemandsland“.", "\nDecide in the cells menu under “No man's land”."), CardKind.MAJOR, s.kind.icon))
    }

    /** Feinde steigen aus einem Fundort und laufen auf deinen Herzstein zu. */
    private fun climbOut(g: Game, kind: SiteKind, type: HeroType, n: Int, hpScale: Float, text: String?) {
        val s = g.sites.firstOrNull { it.kind == kind } ?: return
        repeat(n) {
            val h = Hero(type, s.x + 0.5f, s.y + 0.5f)
            h.maxHp = type.stats.hp * hpScale; h.hp = h.maxHp
            g.heroes += h
        }
        if (text != null) g.cards.addLast(Card(kind.label, text, CardKind.BAD, kind.icon))
    }

    private fun returnFromHole(g: Game, s: Site) {
        val team = g.creatures.filter { it.id in s.team }
        team.forEach { it.state = CreatureState.AKTIV; it.x = s.x + 0.5f; it.y = s.y + 0.5f }
        s.team = emptyList()
        val roll = Random(g.day * 811L + s.x * 31 + s.y).nextFloat()
        val text = when {
            roll < 0.6f -> {
                g.gold += 800f; g.relics += 2; g.essence = min(g.essenceCap, g.essence + 200f)
                team.forEach { it.xp += 60f }
                tr("Aus der Tiefe zurück: Schätze einer versunkenen Welt – +800 Gold, +2 Relikte, +200 Essenz.", "Back from the depths: treasures of a sunken world – +800 gold, +2 relics, +200 essence.")
            }
            roll < 0.85f -> {
                val lost = team.firstOrNull { !it.isHerald }
                if (lost != null) g.creatures.remove(lost)
                tr("Das Loch hat einen geholt${lost?.let { ": ${it.name}" } ?: ""}. Die anderen kommen mit leeren Händen zurück.", "The hole took one${lost?.let { ": ${it.name}" } ?: ""}. The others return empty-handed.")
            }
            else -> {
                g.beasts += Beast(Mythic.entries[(roll * 1000).toInt() % Mythic.entries.size], s.x, s.y)
                tr("Etwas ist ihnen gefolgt. Ein mythisches Wesen haust jetzt am Rand des Lochs.", "Something followed them. A mythic beast now dwells at the hole's rim.")
            }
        }
        s.resolved = true
        g.cards.addLast(Card(SiteKind.LOCH.label, text, CardKind.INFO, SiteKind.LOCH.icon))
    }

    const val GIANT_TRIBUTE = 60f
    const val SEAL_ESSENCE = 300f
    const val HADES_ESSENCE = 500f
}

/** Ein mythisches Wesen in seinem Hort im Niemandsland. */
class Beast(val kind: Mythic, val x: Int, val y: Int) {
    var hp = kind.hp
    var cooldown = 0f
    var assaultDay = -1
    val alive: Boolean get() = hp > 0f
}

enum class Mythic(
    private val labelRaw: String, private val infoRaw: String, val hp: Float, val attack: Float, val damage: DamageType,
    /** Abwehr gegen einen Angriff ([assaultBeast]). */
    val power: Float, val gold: Float, val essence: Float, val relics: Int, val color: Int,
    /** Gestalt in der Darstellung. */
    val look: Body,
) {
    LINDWURM("Lindwurm|Wyrm", "Ein flügelloser Drache, der Gold hortet.|A wingless dragon that hoards gold.", 900f, 30f, DamageType.FEUER, 40f, 900f, 50f, 1, 0xFFC04020.toInt(), Body.DRACH_LINDWURM),
    BASILISK("Basilisk|Basilisk", "Sein Blick versteinert.|Its gaze turns to stone.", 500f, 40f, DamageType.DUNKEL, 30f, 400f, 200f, 1, 0xFF60A040.toInt(), Body.TIER_SCHLANGENMENSCH),
    STEINRIESE("Steinriese|Stone Giant", "Ein Berg, der aufgestanden ist.|A mountain that stood up.", 1400f, 25f, DamageType.HIEB, 45f, 600f, 0f, 2, 0xFF908070.toInt(), Body.MAER_RIESE),
    MANTIKOR("Mantikor|Manticore", "Löwenleib, Skorpionstachel, Menschenantlitz.|Lion's body, scorpion's sting, human face.", 650f, 35f, DamageType.DUNKEL, 32f, 500f, 120f, 1, 0xFFC08040.toInt(), Body.TIER_LOEWENMENSCH),
    HYDRA("Hydra|Hydra", "Schlägst du einen Kopf ab, wachsen zwei nach.|Cut off one head and two grow back.", 1100f, 28f, DamageType.HIEB, 42f, 700f, 150f, 1, 0xFF3A8A70.toInt(), Body.SLAW_ZMEY),
    BEHEMOTH("Behemoth|Behemoth", "Das größte aller Landtiere.|The greatest of all land beasts.", 1800f, 22f, DamageType.HIEB, 50f, 1000f, 0f, 2, 0xFF6A5040.toInt(), Body.INDIEN_ELEFANT),
    SALAMANDER("Salamanderkönig|Salamander King", "Lebt im Feuer und trinkt Lava.|Lives in fire and drinks lava.", 600f, 38f, DamageType.FEUER, 30f, 450f, 180f, 1, 0xFFFF7020.toInt(), Body.DAEMON_HETZER),
    FROSTWYRM("Frostwyrm|Frost Wyrm", "Sein Atem lässt Stein gefrieren.|Its breath freezes stone.", 1000f, 32f, DamageType.HIEB, 44f, 800f, 100f, 2, 0xFF80C0F0.toInt(), Body.DRACH_URDRACHE),
    GREIF("Greif|Griffin", "Halb Adler, halb Löwe, ganz Raubtier.|Half eagle, half lion, all predator.", 550f, 36f, DamageType.HIEB, 28f, 500f, 60f, 1, 0xFFE0C060.toInt(), Body.INDIEN_GARUDA),
    CHIMAERE("Chimäre|Chimera", "Drei Köpfe, drei Launen, ein Hunger.|Three heads, three moods, one hunger.", 800f, 34f, DamageType.FEUER, 38f, 650f, 140f, 1, 0xFFB050A0.toInt(), Body.IRL_FOMORI);

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Ein verborgener Fundort im Niemandsland. */
class Site(val kind: SiteKind, val x: Int, val y: Int) {
    var found = false
    var resolved = false
    /** Expedition ins Loch: Restzeit und Teilnehmer. */
    var timer = 0f
    var team: List<Int> = emptyList()
}

enum class SiteKind(private val labelRaw: String, private val storyRaw: String, val icon: String) {
    HOELLENPORTAL("Höllenportal|Hell Portal", "Hinter dem Fels glüht ein Riss in eine Hölle. Hitze, Schreie, Macht.|Behind the rock glows a rift into a hell. Heat, screams, power.", "🔥"),
    HADES("Tor zum Hades|Gate to Hades", "Eine Treppe aus schwarzem Stein führt hinab zum Fluss der Toten. Der Fährmann wartet.|A stair of black stone leads down to the river of the dead. The ferryman waits.", "💀"),
    LOCH("Bodenloses Loch|Bottomless Pit", "Ein Schacht, so tief, dass kein Stein je aufschlägt. Etwas glitzert weit unten.|A shaft so deep no stone ever lands. Something glitters far below.", "🕳"),
    ZWISCHENEBENE("Treppe zur Zwischenebene|Stair to the Midrealm", "Eine Wendeltreppe führt in eine Ebene zwischen den Welten.|A spiral stair leads into a realm between worlds.", "🌀"),
    YETI("Eingefrorener Yeti|Frozen Yeti", "Im Eis ein riesiger, zotteliger Schatten. Er atmet noch.|In the ice a huge, shaggy shadow. It still breathes.", "❄"),
    MAMMUT("Eingefrorenes Mammut|Frozen Mammoth", "Stoßzähne so lang wie ein Gang ragen aus dem Eis.|Tusks as long as a corridor jut from the ice.", "🦣"),
    DINOSAURIER("Eingefrorener Dinosaurier|Frozen Dinosaur", "Ein Echsenkönig aus der Urzeit, im Eis erstarrt.|A lizard king from primeval times, locked in ice.", "🦖"),
    ZOMBIEVIRUS("Zombie-Virus|Zombie Virus", "Versiegelte Gefäße. Darin etwas, das die Toten wieder gehen lässt.|Sealed vessels. Inside, something that makes the dead walk again.", "🧟"),
    KAMPFSTOFF("Uralter Kampfstoff|Ancient Bioweapon", "Die Reste einer Epoche, die sich selbst auslöschte. Die Fässer sind noch voll.|The remains of an era that wiped itself out. The barrels are still full.", "☣"),
    YGGDRASIL("Wurzel des Yggdrasil|Root of Yggdrasil", "Eine Weltenbaumwurzel bricht durch die Decke. Oben rumpeln Schritte – Riesen.|A world-tree root breaks through the ceiling. Above, footsteps rumble – giants.", "🌳");

    val label: String get() = bi(labelRaw)
    val story: String get() = bi(storyRaw)
}

/** Dauerhafte Folgen der Funde. */
class NoMansState {
    var portalOpen = false
    var portalDays = 0
    var giantPact = false
    /** Zwischenebene betreten: dauerhaft +25 % Forschung. */
    var midrealm = false
    var plague = 0
    var poisonWaves = 0
    var lastWave = 0
}

/** Chance, mit [team] ein mythisches Wesen in seinem Hort zu bezwingen. */
fun Game.beastChance(b: Beast, team: List<Creature>): Float {
    val score = team.sumOf { it.power } * 6f + team.sumOf { it.level } * 2f + 4f
    val bonus = 0.02f * herald.eff(Discipline.WAHRNEHMUNG) + (if (herald.has(HeraldAbility.BESTIENBANN)) 0.1f else 0f)
    return (score / (score + b.kind.power * b.hp / b.kind.hp) + bonus).coerceIn(0.05f, 0.95f)
}

/** Angriff auf einen Hort. Einmal pro Tag und Wesen, 1–5 freie Kreaturen. */
fun Game.assaultBeast(b: Beast, team: List<Creature>, nowMs: Long): String? {
    if (!b.alive) return tr("Das Wesen ist schon bezwungen.", "The beast is already slain.")
    if (team.isEmpty() || team.size > 5) return tr("Ein Angriff braucht 1 bis 5 Kreaturen.", "An assault needs 1 to 5 creatures.")
    if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
    if (b.assaultDay == day) return tr("Heute wurde dieses Wesen schon angegriffen.", "This beast was already attacked today.")
    b.assaultDay = day
    val r = Random(day * 7193L + b.x * 31 + b.y + team.sumOf { it.id })
    if (r.nextFloat() < beastChance(b, team)) {
        b.hp = 0f
        herald.beasts++
        checkHeroGrowth()
        gold += b.kind.gold; relics += b.kind.relics; essence = min(essenceCap, essence + b.kind.essence)
        team.forEach { it.xp += 40f }
        gainRenown(3)
        cards.addLast(Card(tr("${b.kind.label} bezwungen!", "${b.kind.label} slain!"),
            tr("Dein Trupp fällt das Wesen. Beute: +${b.kind.gold.toInt()} Gold, +${b.kind.relics} Relikte, +${b.kind.essence.toInt()} Essenz.",
                "Your squad fells the beast. Spoils: +${b.kind.gold.toInt()} gold, +${b.kind.relics} relics, +${b.kind.essence.toInt()} essence."), CardKind.GOOD, "⚔"))
        mapVersion++
    } else {
        b.hp = max(b.kind.hp * 0.2f, b.hp - b.kind.hp * 0.25f)
        team.forEach { it.state = CreatureState.VERWUNDET; it.injuredUntilMs = nowMs + 30 * 60_000L / (if (testExpeditions) 120 else 1) }
        cards.addLast(Card(tr("Zurückgeschlagen", "Repelled"),
            tr("${b.kind.label} wirft deinen Trupp zurück, ist aber verletzt (${b.hp.toInt()}/${b.kind.hp.toInt()}).",
                "${b.kind.label} throws your squad back but is wounded (${b.hp.toInt()}/${b.kind.hp.toInt()})."), CardKind.BAD, "⚔"))
    }
    return null
}

/** Die Wahl an einem entdeckten Fundort: 0 = die kühne Wahl, 1 = die vorsichtige. [team] nur fürs Loch. */
fun Game.resolveSite(s: Site, choice: Int, team: List<Creature> = emptyList()): String? {
    if (!s.found) return tr("Noch nicht entdeckt.", "Not discovered yet.")
    if (s.resolved || s.timer > 0f) return tr("Darüber ist schon entschieden.", "That has already been decided.")
    val st = noMans
    val r = Random(day * 104723L + s.x * 17 + s.y)
    val text: String = when (s.kind) {
        SiteKind.HOELLENPORTAL -> if (choice == 0) {
            st.portalOpen = true
            tr("Das Portal steht offen: täglich +150 Essenz und +10 Furcht – doch jeden zweiten Tag steigen Dämonen herauf.", "The portal stands open: +150 essence and +10 fear every day – but every other day demons climb up.")
        } else {
            if (essence < NoMansLand.SEAL_ESSENCE) return tr("Zum Versiegeln fehlt Essenz (${NoMansLand.SEAL_ESSENCE.toInt()}).", "Not enough essence to seal (${NoMansLand.SEAL_ESSENCE.toInt()}).")
            essence -= NoMansLand.SEAL_ESSENCE; relics += 1; devotion = min(100f, devotion + 15f)
            tr("Versiegelt. Deine Anhänger atmen auf: +15 Hingabe, ein Relikt aus dem Siegelstein.", "Sealed. Your followers breathe again: +15 devotion, a relic from the seal stone.")
        }
        SiteKind.HADES -> if (choice == 0) {
            val victim = creatures.filter { !it.isHerald }.maxByOrNull { it.level } ?: return tr("Der Fährmann will ein Opfer – du hast keines.", "The ferryman wants a sacrifice – you have none.")
            creatures.remove(victim)
            val legend = Body.entries.filter { it.name.startsWith("LEG_") }.let { it[r.nextInt(it.size)] }
            spawnCreature(legend)
            tr("${victim.name} fährt über den Fluss. Zurück kommt ein ${legend.label} – ein sagenhaftes Wesen, das dir dient.", "${victim.name} crosses the river. Back comes a ${legend.label} – a legendary being that serves you.")
        } else {
            essence = min(essenceCap, essence + NoMansLand.HADES_ESSENCE); devotion = max(0f, devotion - 25f)
            tr("Du erntest Seelen vom Ufer: +${NoMansLand.HADES_ESSENCE.toInt()} Essenz. Deine Anhänger schaudern: −25 Hingabe.", "You harvest souls from the shore: +${NoMansLand.HADES_ESSENCE.toInt()} essence. Your followers shudder: −25 devotion.")
        }
        SiteKind.LOCH -> if (choice == 0) {
            if (team.isEmpty() || team.size > 5 || team.any { !it.available }) return tr("Wähle 1–5 freie Kreaturen für den Abstieg.", "Choose 1–5 free creatures for the descent.")
            team.forEach { it.state = CreatureState.EXPEDITION }
            s.team = team.map { it.id }; s.timer = 180f
            return null.also { log(tr("${team.size} Kreaturen steigen ins bodenlose Loch.", "${team.size} creatures descend into the bottomless pit.")) }
        } else tr("Du lässt das Loch, wie es ist. Manchmal hörst du es atmen.", "You leave the pit as it is. Sometimes you hear it breathe.")
        SiteKind.ZWISCHENEBENE -> if (choice == 0) {
            st.midrealm = true; relics += 2
            tr("Die Zwischenebene öffnet sich: dauerhaft +25 % Forschung, zwei Relikte. Was dort noch wartet, zeigt sich später.", "The midrealm opens: +25 % research for good, two relics. What else waits there will show later.")
        } else tr("Du verschließt die Treppe mit Geröll.", "You seal the stair with rubble.")
        SiteKind.YETI, SiteKind.MAMMUT, SiteKind.DINOSAURIER -> if (choice == 0) thaw(s, r) else tr("Du lässt es im Eis schlafen.", "You let it sleep in the ice.")
        SiteKind.ZOMBIEVIRUS -> if (choice == 0) {
            research += 200f
            if (r.nextFloat() < 0.4f) { st.plague = 3; tr("Deine Forscher lernen viel (+200 Forschung) – doch ein Gefäß zerbricht. Drei Tage Seuche!", "Your researchers learn much (+200 research) – but a vessel breaks. Three days of plague!") }
            else tr("Die Proben geben ihr Wissen preis: +200 Forschung.", "The samples give up their knowledge: +200 research.")
        } else {
            if (essence < 100f) return tr("Zum Vernichten fehlt Essenz (100).", "Not enough essence to destroy it (100).")
            essence -= 100f
            tr("Im Feuer vernichtet. Gut so.", "Destroyed in fire. Good.")
        }
        SiteKind.KAMPFSTOFF -> if (choice == 0) {
            st.poisonWaves = 3
            if (r.nextFloat() < 0.3f) { devotion = max(0f, devotion - 30f); food *= 0.5f; tr("Geborgen – die nächsten drei Wellen siechen dahin. Doch ein Fass leckt: −30 Hingabe, die Hälfte der Nahrung verdorben.", "Recovered – the next three waves will wither. But a barrel leaks: −30 devotion, half the food spoiled.") }
            else tr("Geborgen: Die nächsten drei Wellen siechen im Gift dahin.", "Recovered: the next three waves will wither in the poison.")
        } else tr("Du lässt die Fässer, wo sie sind, und mauerst den Gang zu.", "You leave the barrels where they are and wall up the passage.")
        SiteKind.YGGDRASIL -> if (choice == 0) {
            st.giantPact = true
            tr("Pakt mit den Riesen: täglich ${NoMansLand.GIANT_TRIBUTE.toInt()} Gold Tribut, dafür kämpfen zu jeder Welle zwei Riesen an deiner Seite. Bleibt der Tribut aus, kommen sie als Feinde.", "Pact with the giants: ${NoMansLand.GIANT_TRIBUTE.toInt()} gold tribute daily, and two giants fight at your side every wave. Miss the tribute and they come as enemies.")
        } else {
            repeat(3) {
                val h = Hero(HeroType.PALADIN, s.x + 0.5f, s.y + 0.5f)
                h.maxHp = HeroType.PALADIN.stats.hp * 3f; h.hp = h.maxHp
                heroes += h
            }
            relics += 3
            tr("Du schlägst den Pakt aus. Drei Riesen steigen herab und greifen an – besiegt, bleibt ihr Gut: drei Relikte schon jetzt aus der Wurzel.", "You refuse the pact. Three giants climb down and attack – their goods remain: three relics from the root already.")
        }
    }
    s.resolved = true
    herald.sites++
    if (s.kind == SiteKind.HADES && choice == 0) grantDeed(HeraldAbility.FAEHRMANN)
    cards.addLast(Card(s.kind.label, text, if (choice == 0) CardKind.MAJOR else CardKind.INFO, s.kind.icon))
    checkHeroGrowth()
    mapVersion++
    return null
}

/** Auftauen: meist ein mächtiger Verbündeter, manchmal ein wütendes Ungeheuer. */
private fun Game.thaw(s: Site, r: Random): String {
    val body = when (s.kind) {
        SiteKind.MAMMUT -> Body.INDIEN_ELEFANT
        SiteKind.DINOSAURIER -> Body.DRACH_URDRACHE
        else -> Body.NORD_EISRIESE
    }
    return if (r.nextFloat() < 0.7f) {
        val c = spawnCreature(body)
        c.x = s.x + 0.5f; c.y = s.y + 0.5f
        tr("Das Eis bricht. ${s.kind.label.substringAfter(' ')} schüttelt sich – und folgt dir als ${body.label}.", "The ice breaks. ${s.kind.label.substringAfter(' ')} shakes itself – and follows you as ${body.label}.")
    } else {
        beasts += Beast(if (s.kind == SiteKind.YETI) Mythic.FROSTWYRM else Mythic.BEHEMOTH, s.x, s.y)
        tr("Das Eis bricht – und es erwacht rasend. Es verteidigt jetzt die Stelle als mythisches Wesen.", "The ice breaks – and it wakes in a rage. It now guards the spot as a mythic beast.")
    }
}

/** Eine Taverne (später) oder Kundschafter: deckt einen noch verborgenen Fundort auf. */
fun Game.revealSite(r: Random = rng): Site? {
    val s = sites.filter { !it.found }.let { if (it.isEmpty()) null else it[r.nextInt(it.size)] } ?: return null
    s.found = true
    cards.addLast(Card(tr("Gerücht: ${s.kind.label}", "Rumour: ${s.kind.label}"), s.kind.story, CardKind.INFO, s.kind.icon))
    mapVersion++
    return s
}
