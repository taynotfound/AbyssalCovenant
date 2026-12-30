package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** Wo ein Stück aus der Waffenschmiede getragen wird. Nah- und Fernwaffen teilen sich die Hand. */
enum class GearSlot(private val labelRaw: String) { NAHKAMPF("Nahkampf|Melee"), FERNKAMPF("Fernkampf|Ranged"), RUESTUNG("Rüstung|Armour");
    val label: String get() = bi(labelRaw)
}

/**
 * Die 25 Stücke der Waffenschmiede. Anders als die Gegenstände des Labors ([Item]) passen sie jeder normalen Einheit
 * und wirken anteilig: Ein starker Kämpfer hat mehr von einem guten Schwert.
 */
enum class Gear(
    private val labelRaw: String, val slot: GearSlot, val basalt: Int, val gold: Int, val seconds: Float,
    /** Anteile: Schaden, Leben, Tempo. [guard] = so viel Schaden prallt ab. [reach] = zusätzliche Felder. */
    val atk: Float = 0f, val hp: Float = 0f, val spd: Float = 0f, val guard: Float = 0f, val reach: Float = 0f,
    val type: DamageType? = null, private val cryRaw: String,
) {
    SCHARTENSCHWERT("Schartenschwert|Notched Sword", GearSlot.NAHKAMPF, 10, 8, 6f, atk = 0.10f, cryRaw = "Rostig. Schartig. Meins!|Rusty. Notched. Mine!"),
    LANGSCHWERT("Langschwert|Longsword", GearSlot.NAHKAMPF, 20, 20, 9f, atk = 0.18f, type = DamageType.HIEB, cryRaw = "Seht nur, wie es glänzt!|Look how it shines!"),
    ZWEIHAENDER("Zweihänder|Greatsword", GearSlot.NAHKAMPF, 35, 40, 14f, atk = 0.32f, spd = -0.08f, type = DamageType.HIEB, cryRaw = "Das Ding ist größer als ich!|This thing is bigger than me!"),
    STREITAXT("Streitaxt|Battle Axe", GearSlot.NAHKAMPF, 30, 28, 11f, atk = 0.25f, spd = -0.04f, type = DamageType.HIEB, cryRaw = "Holz hacken war gestern!|No more chopping wood!"),
    KRIEGSHAMMER("Kriegshammer|War Hammer", GearSlot.NAHKAMPF, 35, 25, 12f, atk = 0.24f, spd = -0.05f, type = DamageType.WUCHT, cryRaw = "Alles sieht aus wie ein Nagel!|Everything looks like a nail!"),
    HELLEBARDE("Hellebarde|Halberd", GearSlot.NAHKAMPF, 28, 30, 12f, atk = 0.16f, reach = 0.6f, type = DamageType.STICH, cryRaw = "Bleibt mir vom Leib!|Keep your distance!"),
    MORGENSTERN("Morgenstern|Morning Star", GearSlot.NAHKAMPF, 25, 35, 11f, atk = 0.22f, type = DamageType.WUCHT, cryRaw = "Guten Morgen, ihr Gesichter!|Good morning, faces!"),
    FLAMMENKLINGE("Flammenklinge|Flame Blade", GearSlot.NAHKAMPF, 30, 70, 18f, atk = 0.28f, type = DamageType.FEUER, cryRaw = "Aua! Heiß! Großartig!|Ow! Hot! Glorious!"),
    BRATPFANNE("Bratpfanne|Frying Pan", GearSlot.NAHKAMPF, 15, 12, 7f, atk = 0.12f, guard = 0.05f, type = DamageType.SCHALL, cryRaw = "Erst hauen, dann Spiegelei!|First a whack, then fried eggs!"),

    JAGDBOGEN("Jagdbogen|Hunting Bow", GearSlot.FERNKAMPF, 12, 12, 7f, atk = 0.10f, reach = 0.3f, cryRaw = "Heute gibt es Heldenbraten!|Roast hero tonight!"),
    LANGBOGEN("Langbogen|Longbow", GearSlot.FERNKAMPF, 20, 30, 11f, atk = 0.12f, reach = 0.9f, type = DamageType.STICH, cryRaw = "Ich treffe die Wimper der Mücke!|I can hit a gnat's eyelash!"),
    ARMBRUST("Armbrust|Crossbow", GearSlot.FERNKAMPF, 28, 28, 11f, atk = 0.24f, type = DamageType.STICH, cryRaw = "Klick. Klack. Umgefallen.|Click. Clack. Down."),
    REPETIERARMBRUST("Repetierarmbrust|Repeating Crossbow", GearSlot.FERNKAMPF, 40, 55, 16f, atk = 0.34f, spd = -0.05f, type = DamageType.STICH, cryRaw = "Rattatatat! Noch mal!|Ratatatat! Again!"),
    DONNERBUECHSE("Donnerbüchse|Blunderbuss", GearSlot.FERNKAMPF, 40, 60, 17f, atk = 0.42f, reach = -0.5f, type = DamageType.WUCHT, cryRaw = "WAS? ICH HÖRE NICHTS MEHR!|WHAT? I CAN'T HEAR A THING!"),
    FEUERSCHLEUDER("Feuerschleuder|Fire Sling", GearSlot.FERNKAMPF, 25, 45, 13f, atk = 0.20f, type = DamageType.FEUER, cryRaw = "Wer hat Löschwasser? Niemand? Schön!|Anyone got water? No? Good!"),
    RUNENSTAB("Runenstab|Rune Staff", GearSlot.FERNKAMPF, 25, 75, 19f, atk = 0.26f, reach = 0.4f, type = DamageType.DUNKEL, cryRaw = "Er flüstert. Er sagt lustige Sachen.|It whispers. It says funny things."),

    LEDERWAMS("Lederwams|Leather Jerkin", GearSlot.RUESTUNG, 10, 10, 6f, guard = 0.06f, cryRaw = "Riecht nach Kuh. Ich liebe Kuh.|Smells of cow. I love cow."),
    KETTENHEMD("Kettenhemd|Chainmail", GearSlot.RUESTUNG, 25, 25, 10f, guard = 0.12f, cryRaw = "Es klimpert, wenn ich tanze!|It jingles when I dance!"),
    PLATTENPANZER("Plattenpanzer|Plate Armour", GearSlot.RUESTUNG, 45, 50, 16f, hp = 0.10f, guard = 0.18f, spd = -0.08f, cryRaw = "Jetzt kratzt mich nichts. Außer es juckt.|Nothing scratches me now. Unless it itches."),
    TOPFHELM("Topfhelm|Bucket Helm", GearSlot.RUESTUNG, 18, 15, 8f, hp = 0.06f, guard = 0.07f, cryRaw = "Ist es schon Nacht?|Is it night already?"),
    TURMSCHILD("Turmschild|Tower Shield", GearSlot.RUESTUNG, 35, 30, 12f, guard = 0.17f, spd = -0.06f, cryRaw = "Ich habe jetzt eine eigene Tür!|I have my own door now!"),
    DORNENPANZER("Dornenpanzer|Spiked Armour", GearSlot.RUESTUNG, 35, 45, 14f, atk = 0.08f, guard = 0.11f, cryRaw = "Umarmungen nur noch auf eigene Gefahr!|Hugs at your own risk!"),
    SCHATTENMANTEL("Schattenmantel|Shadow Cloak", GearSlot.RUESTUNG, 15, 55, 14f, spd = 0.15f, guard = 0.05f, cryRaw = "Ihr seht mich nicht. Hallo? Seht ihr?|You can't see me. Hello? See?"),
    PELZMANTEL("Pelzmantel|Fur Coat", GearSlot.RUESTUNG, 12, 20, 8f, hp = 0.14f, cryRaw = "Flauschig! Wer war das mal?|Fluffy! Who used to be this?"),
    RUNENRUESTUNG("Runenrüstung|Rune Armour", GearSlot.RUESTUNG, 50, 90, 22f, hp = 0.15f, guard = 0.15f, spd = 0.05f, cryRaw = "Es leuchtet! ES LEUCHTET!|It glows! IT GLOWS!");

    val label: String get() = bi(labelRaw)
    /** Was die Einheit ruft, wenn sie das Stück bekommt. */
    internal val cry: String get() = cryRaw
    val weapon: Boolean get() = slot != GearSlot.RUESTUNG
    /** Werte in Worten, z. B. „+18 % Schaden · Hieb“. */
    val info: String get() = buildList {
        fun pct(v: Float) = (if (v > 0) "+" else "−") + Math.round(kotlin.math.abs(v) * 100) + " %"
        if (atk != 0f) add(pct(atk) + tr(" Schaden", " damage"))
        if (guard != 0f) add(tr("${Math.round(guard * 100)} % prallen ab", "${Math.round(guard * 100)} % bounces off"))
        if (hp != 0f) add(pct(hp) + tr(" Leben", " health"))
        if (spd != 0f) add(pct(spd) + tr(" Tempo", " speed"))
        if (reach != 0f) add((if (reach > 0) "+" else "−") + (if (tr("de", "en") == "de") "%.1f".format(kotlin.math.abs(reach)).replace('.', ',') else "%.1f".format(kotlin.math.abs(reach))) + tr(" Reichweite", " range"))
        type?.let { add(it.label) }
    }.joinToString(" · ")

    /** Ob eine Einheit dieser Art das Stück tragen kann. */
    fun fits(b: Body): Boolean = when (slot) {
        GearSlot.RUESTUNG -> true
        GearSlot.FERNKAMPF -> b.stats.range >= RANGED
        GearSlot.NAHKAMPF -> b.stats.range < RANGED
    }

    companion object {
        const val RANGED = 2.5f
        fun byName(n: String): Gear? = entries.firstOrNull { it.name == n }
    }
}

/** Munition: Pfeile verschießen Fernkämpfer, Kugeln Belagerer und Geschütze. */
enum class Ammo(
    private val labelRaw: String, val shot: Boolean, val basalt: Int, val gold: Int, val bonus: Float, private val infoRaw: String,
) {
    KRIEGSPFEIL("Kriegspfeile|War Arrows", false, 2, 0, 0.25f, "+25 % Schaden|+25 % damage"),
    BRANDPFEIL("Brandpfeile|Fire Arrows", false, 2, 3, 0.10f, "+10 % Schaden, das Ziel brennt|+10 % damage, the target burns"),
    GIFTPFEIL("Giftpfeile|Poison Arrows", false, 2, 3, 0.10f, "+10 % Schaden, das Ziel wird vergiftet|+10 % damage, the target is poisoned"),
    STEINKUGEL("Steinkugeln|Stone Shot", true, 4, 0, 0.20f, "+20 % Schaden|+20 % damage"),
    EISENKUGEL("Eisenkugeln|Iron Shot", true, 6, 4, 0.40f, "+40 % Schaden|+40 % damage"),
    BRANDKUGEL("Brandkugeln|Fire Shot", true, 5, 6, 0.15f, "+15 % Schaden, Getroffene brennen|+15 % damage, those hit burn");

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val maker: BuildingType get() = if (shot) BuildingType.KUGELGIESSEREI else BuildingType.PFEILMACHEREI
}

/** Was eine Einheitenart tragen soll. */
class Loadout(var arms: Gear? = null, var mail: Gear? = null) {
    val empty: Boolean get() = arms == null && mail == null
}

/** Schmiede, Lager, Ankleidekammer und Munition einer Partie. */
class Armory {
    /** Fertige Stücke, die auf einen Träger warten. */
    val stock = IntArray(Gear.entries.size)
    val queue = ArrayList<Gear>()
    var progress = 0f
    /** Schmiedet von selbst nach, was in der Ankleidekammer bestellt ist. */
    var auto = true
    val wardrobe = HashMap<Body, Loadout>()
    val ammo = IntArray(Ammo.entries.size)
    var arrow = Ammo.KRIEGSPFEIL
    var shot = Ammo.STEINKUGEL
    internal var ammoTimer = 0f
    internal var tick = 0f

    fun loadout(b: Body): Loadout = wardrobe.getOrPut(b) { Loadout() }
    fun count(g: Gear) = stock[g.ordinal]
    fun chosen(shotKind: Boolean) = if (shotKind) shot else arrow

    companion object {
        const val QUEUE_MAX = 30
        /** Alle so viele Sekunden stellt jede Werkstatt [BATCH] Stück her und lagert höchstens [STORE] je Werkstatt. */
        const val AMMO_SECONDS = 8f
        const val BATCH = 5
        const val STORE = 60
        /** So viel Gold und Basalt rührt die selbstständige Schmiede nicht an. */
        const val RESERVE = 40f
    }
}

/** Ob eine Einheit Stücke aus der Schmiede trägt: alle außer dem Haupthelden, Verbündeten und Laborgeschöpfen. */
fun Creature.canWear(): Boolean = !isHerald && !allied && craft == null

private fun Game.wish(c: Creature, mail: Boolean): Gear? {
    val l = armory.wardrobe[c.body] ?: return null
    val g = if (mail) l.mail else l.arms
    return g?.takeIf { it != (if (mail) c.mail else c.arms) }
}

/** Ändert die Ankleidekammer. [g] = null nimmt das Stück aus dem Plan; die Einheiten legen es sofort ab. */
fun Game.dress(b: Body, g: Gear?, mail: Boolean): String? {
    if (g != null && !g.fits(b)) return tr("${b.label} kann das nicht führen.", "${b.label} cannot wield that.")
    if (g != null && mail == g.weapon) return tr("Das passt nicht dorthin.", "That does not go there.")
    val l = armory.loadout(b)
    if (mail) l.mail = g else l.arms = g
    if (g == null) for (c in creatures) if (c.body == b && c.canWear()) {
        val old = (if (mail) c.mail else c.arms) ?: continue
        armory.stock[old.ordinal]++
        if (mail) c.mail = null else c.arms = null
        c.hp = min(c.hp, c.maxHp)
    }
    return null
}

/** Wie viele Stücke von [g] noch fehlen, damit alle Einheiten tragen, was die Ankleidekammer vorsieht. */
fun Game.missingGear(g: Gear): Int {
    val need = creatures.count { it.canWear() && wish(it, !g.weapon) == g }
    return max(0, need - armory.count(g) - armory.queue.count { it == g })
}

/** Gibt ein Stück in Auftrag; bezahlt wird sofort. */
fun Game.forge(g: Gear): String? {
    if (buildingCount(BuildingType.WAFFENSCHMIEDE) == 0) return tr("Dafür brauchst du eine Waffenschmiede.", "You need a weapon smithy for that.")
    if (armory.queue.size >= Armory.QUEUE_MAX) return tr("Der Schmied hat alle Hände voll zu tun.", "The smith has their hands full.")
    if (basalt < g.basalt || gold < g.gold) return tr("Nicht genug Basalt oder Gold.", "Not enough basalt or gold.")
    basalt -= g.basalt; gold -= g.gold
    armory.queue += g
    return null
}

/** Nimmt den letzten Auftrag zurück und erstattet ihn. */
fun Game.cancelForge(): Boolean {
    val g = armory.queue.removeLastOrNull() ?: return false
    basalt += g.basalt; gold += g.gold
    if (armory.queue.isEmpty()) armory.progress = 0f
    return true
}

fun Game.ammoCap(a: Ammo): Int = Armory.STORE * buildingCount(a.maker)

internal fun Game.updateArmory(dt: Float) {
    val a = armory
    a.tick += dt
    if (a.tick < 0.5f) return
    val span = a.tick
    a.tick = 0f
    val smithies = buildingCount(BuildingType.WAFFENSCHMIEDE)
    if (smithies > 0) {
        if (a.auto && a.queue.isEmpty()) Gear.entries.firstOrNull { missingGear(it) > 0 && basalt - it.basalt >= Armory.RESERVE && gold - it.gold >= Armory.RESERVE }?.let { forge(it) }
        a.queue.firstOrNull()?.let { g ->
            a.progress += span * (1f + 0.6f * (smithies - 1))
            if (a.progress >= g.seconds) {
                a.progress = 0f; a.queue.removeAt(0); a.stock[g.ordinal]++
                forgeEvents++
                building.indices.firstOrNull { building[it] == BuildingType.WAFFENSCHMIEDE.ordinal }?.let {
                    effects += Effect(EffectKind.TEXT, it % W + 0.5f, it / W - 0.4f, 0f, 0f, 0xFFFFB347.toInt(), 1.4f, 0f, g.label)
                }
            }
        }
    }
    a.ammoTimer += span
    if (a.ammoTimer >= Armory.AMMO_SECONDS) {
        a.ammoTimer = 0f
        for (kind in listOf(a.arrow, a.shot)) repeat(buildingCount(kind.maker)) {
            if (a.ammo[kind.ordinal] >= ammoCap(kind) || basalt < kind.basalt + Armory.RESERVE / 2 || gold < kind.gold) return@repeat
            basalt -= kind.basalt; gold -= kind.gold
            a.ammo[kind.ordinal] = min(ammoCap(kind), a.ammo[kind.ordinal] + Armory.BATCH)
        }
    }
}

/** Friedenszeit: Liegt ein bestelltes Stück bereit, geht die Einheit zur Schmiede und legt es an. true: unterwegs. */
internal fun Game.gearErrand(c: Creature, dt: Float): Boolean {
    if (armory.wardrobe.isEmpty() || !c.canWear()) return false
    c.errandWait -= dt
    val want = c.errand
    if (want == null) {
        if (c.errandWait > 0f) return false
        c.errandWait = 1f
        val g = wish(c, false)?.takeIf { free(it) > 0 } ?: wish(c, true)?.takeIf { free(it) > 0 } ?: return false
        val at = tileOf(c.x, c.y)
        val smithy = building.indices.filter { building[it] == BuildingType.WAFFENSCHMIEDE.ordinal }
            .minByOrNull { dist(it % W + 0.5f, it / W + 0.5f, c.x, c.y) } ?: return false
        val door = neighbors(smithy % W, smithy / W).map { (x, y) -> idx(x, y) }.filter { walkable(it) && building[it] < 0 }
            .minByOrNull { dist(it % W + 0.5f, it / W + 0.5f, c.x, c.y) } ?: smithy
        val way = bfsPath(at, door)
        if (way.isEmpty() && at != door) { c.errandWait = 12f; return false }
        c.errand = g; c.path = way
        return true
    }
    // Inzwischen anders bestellt oder die Schmiede ist weg: zurück zum Alltag.
    if (wish(c, !want.weapon) != want || armory.count(want) <= 0 || buildingCount(BuildingType.WAFFENSCHMIEDE) == 0) {
        c.errand = null; c.path = emptyList(); return false
    }
    if (c.path.isEmpty()) { equip(c, want); return true }
    if (moveAlong(c.path.first(), c.speed * 0.8f, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) c.path = c.path.drop(1)
    return true
}

private fun Game.free(g: Gear): Int = armory.count(g) - creatures.count { it.errand == g }

private fun Game.equip(c: Creature, g: Gear) {
    c.errand = null; c.errandWait = 0.5f
    armory.stock[g.ordinal]--
    (if (g.weapon) c.arms else c.mail)?.let { armory.stock[it.ordinal]++ }
    val share = c.hp / c.maxHp
    if (g.weapon) c.arms = g else c.mail = g
    c.hp = c.maxHp * share
    equipEvents++
    effects += Effect(EffectKind.TEXT, c.x, c.y - 1f, 0f, 0f, 0xFFFFE89A.toInt(), 1.4f, 0f, g.label)
    rejoice(c, g.cry)
}

/** Wer die Truppe verlässt (Verschmelzung), gibt seine Stücke ins Lager zurück. */
internal fun Game.returnGear(c: Creature) {
    c.arms?.let { armory.stock[it.ordinal]++ }; c.mail?.let { armory.stock[it.ordinal]++ }
    c.arms = null; c.mail = null; c.errand = null
}

/** Nimmt einen Schuss aus dem Lager: zuerst die gewählte Sorte, dann, was noch da ist. */
internal fun Game.loadAmmo(shot: Boolean): Ammo? {
    val first = armory.chosen(shot)
    val a = first.takeIf { armory.ammo[it.ordinal] > 0 } ?: Ammo.entries.firstOrNull { it.shot == shot && armory.ammo[it.ordinal] > 0 } ?: return null
    armory.ammo[a.ordinal]--
    return a
}

/** Munition einer Einheit: Belagerer laden Kugeln, Fernkämpfer Pfeile, Nahkämpfer nichts. */
internal fun Game.loadAmmo(c: Creature): Ammo? = when {
    c.stats.role == Role.BELAGERER -> loadAmmo(true)
    c.range >= Gear.RANGED -> loadAmmo(false)
    else -> null
}

internal fun Ammo?.might(): Float = 1f + (this?.bonus ?: 0f)

/** Brand- und Giftmunition wirkt nach. */
internal fun Ammo?.afterHit(h: Hero) {
    when (this) {
        Ammo.BRANDPFEIL, Ammo.BRANDKUGEL -> { h.burn = max(h.burn, 3f); h.burnTick = 0f }
        Ammo.GIFTPFEIL -> h.poison = max(h.poison, 4f)
        else -> {}
    }
}

/** Werfer, die leer sind, bekommen aus der Pfeilmacherei mitten in der Welle Nachschub. */
internal fun Game.resupply(c: Creature): Boolean {
    if (c.spears > 0 || Spears.of(c.body) == 0) return false
    val kind = Ammo.entries.firstOrNull { !it.shot && armory.ammo[it.ordinal] >= Armory.BATCH } ?: return false
    armory.ammo[kind.ordinal] -= Armory.BATCH
    c.spears = Spears.of(c.body)
    effects += Effect(EffectKind.TEXT, c.x, c.y - 1f, 0f, 0f, 0xFFE8DCC2.toInt(), 1.2f, 0f, tr("Nachschub!", "Resupplied!"))
    return true
}

internal fun Armory.toJson(): JSONObject = JSONObject().apply {
    put("stock", JSONObject().also { o -> for (g in Gear.entries) if (count(g) > 0) o.put(g.name, count(g)) })
    put("queue", JSONArray(queue.map { it.name })); put("progress", progress.toDouble()); put("auto", auto)
    put("wardrobe", JSONObject().also { o -> for ((b, l) in wardrobe) if (!l.empty) o.put(b.name, "${l.arms?.name ?: ""}|${l.mail?.name ?: ""}") })
    put("ammo", JSONObject().also { o -> for (a in Ammo.entries) if (ammo[a.ordinal] > 0) o.put(a.name, ammo[a.ordinal]) })
    put("arrow", arrow.name); put("shot", shot.name)
}

internal fun Armory.read(o: JSONObject) {
    o.optJSONObject("stock")?.let { s -> for (g in Gear.entries) stock[g.ordinal] = s.optInt(g.name, 0).coerceIn(0, 999) }
    queue.clear()
    o.optJSONArray("queue")?.let { q -> for (i in 0 until min(q.length(), Armory.QUEUE_MAX)) Gear.byName(q.optString(i))?.let { queue += it } }
    progress = o.optDouble("progress", 0.0).toFloat(); auto = o.optBoolean("auto", true)
    wardrobe.clear()
    o.optJSONObject("wardrobe")?.let { w -> for (b in Body.entries) if (w.has(b.name)) {
        val (x, y) = (w.optString(b.name) + "|").split("|")
        wardrobe[b] = Loadout(Gear.byName(x)?.takeIf { it.weapon && it.fits(b) }, Gear.byName(y)?.takeIf { !it.weapon })
    } }
    o.optJSONObject("ammo")?.let { s -> for (a in Ammo.entries) ammo[a.ordinal] = s.optInt(a.name, 0).coerceIn(0, 9999) }
    Ammo.entries.firstOrNull { it.name == o.optString("arrow") && !it.shot }?.let { arrow = it }
    Ammo.entries.firstOrNull { it.name == o.optString("shot") && it.shot }?.let { shot = it }
}
