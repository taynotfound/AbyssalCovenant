package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/**
 * Die Fähigkeiten des Vorboten. Die meisten schalten **Disziplinen** frei ([req]: Mindestwerte
 * der wirksamen Disziplinen). Taten ([deed]) gibt es nur durch Ereignisse oder den Spielverlauf.
 */
enum class HeraldAbility(
    private val labelRaw: String,
    private val infoRaw: String,
    val req: List<Pair<Discipline, Int>> = emptyList(),
    private val deedRaw: String? = null,
) {
    WUCHT("Wucht|Clout", "Der Vorbote schlägt 25 % härter.|The herald strikes 25 % harder.",
        listOf(Discipline.KRAFT to 4)),
    GEFOLGE("Gefolge|Retinue", "Zwei weitere Einheiten folgen ihm.|Two more units follow him.",
        listOf(Discipline.CHARISMA to 4)),
    RUDELRUF("Rudelruf|Pack Call", "Kreaturen in seiner Nähe kämpfen 10 % härter.|Creatures near him fight 10 % harder.",
        listOf(Discipline.CHARISMA to 5, Discipline.MENTAL to 3)),
    HORNHAUT("Hornhaut|Hornhide", "Der Vorbote hält 30 % mehr aus.|The herald endures 30 % more.",
        listOf(Discipline.VITALITAET to 4)),
    SCHRECKEN("Schrecken|Dread", "Helden in seiner Nähe werden langsamer.|Nearby heroes slow down.",
        listOf(Discipline.MENTAL to 5, Discipline.IMAGINATION to 3)),
    REGEN("Regeneration|Regeneration", "Der Vorbote heilt sich ständig selbst.|The herald heals itself constantly.",
        listOf(Discipline.VITALITAET to 6, Discipline.MENTAL to 2)),
    WIRBEL("Wirbelhieb|Whirling Blow", "Jeder Hieb trifft bis zu zwei weitere Helden daneben mit halber Wucht.|Every blow also hits up to two heroes beside the target for half damage.",
        listOf(Discipline.GESCHICK to 5, Discipline.KRAFT to 3)),
    FELDSCHER("Feldscher|Field Surgeon", "Kreaturen in seiner Nähe heilen 2 Leben je Sekunde.|Creatures near him heal 2 health per second.",
        listOf(Discipline.BILDUNG to 4, Discipline.VITALITAET to 3)),
    STRATEGE("Stratege|Strategist", "Kreaturen in seiner Nähe nehmen 10 % weniger Schaden.|Creatures near him take 10 % less damage.",
        listOf(Discipline.INTELLIGENZ to 5, Discipline.RAUM to 3)),
    BAUMEISTER("Baumeister|Master Builder", "Räume und Bauten kosten 15 % weniger Basalt.|Rooms and buildings cost 15 % less basalt.",
        listOf(Discipline.RAUM to 6)),
    SCHATZSPUERER("Schatzspürer|Treasure Sense", "+10 % Gold. Im Niemandsland erspäht er jeden Morgen einen verborgenen Fundort.|+10 % gold. In the no man's land he spots a hidden site every morning.",
        listOf(Discipline.WAHRNEHMUNG to 5)),
    KRAEMERSEELE("Krämerseele|Merchant's Soul", "Händler verlangen 15 % weniger, +10 % Gold.|Traders charge 15 % less, +10 % gold.",
        listOf(Discipline.FEILSCHEN to 5, Discipline.CHARISMA to 2)),
    KRIEGSGESANG("Kriegsgesang|War Chant", "Mehr Hingabe, und alle Kreaturen schlagen 5 % härter.|More devotion, and all creatures strike 5 % harder.",
        listOf(Discipline.KUNST to 5, Discipline.CHARISMA to 3)),
    GELEHRSAMKEIT("Gelehrsamkeit|Erudition", "+15 % Forschung.|+15 % research.",
        listOf(Discipline.INTELLIGENZ to 6, Discipline.BILDUNG to 4)),
    TRAUMWEBER("Traumweber|Dreamweaver", "+15 % Essenz.|+15 % essence.",
        listOf(Discipline.IMAGINATION to 6, Discipline.KUNST to 2)),
    EISERN("Eiserner Wille|Iron Will", "Einmal je Welle übersteht er einen tödlichen Schlag mit einem Viertel seines Lebens.|Once per wave he survives a deadly blow with a quarter of his health.",
        listOf(Discipline.MENTAL to 7)),

    // ---- Taten: nur durch Ereignisse und den Spielverlauf ----
    BESTIENBANN("Bestienbann|Beastbane", "Mythische Wesen beißen deine Kreaturen nicht mehr, Angriffe auf ihre Horte gelingen öfter.|Mythic beasts no longer bite your creatures, assaults on their lairs succeed more often.",
        deedRaw = "Ein mythisches Wesen erschlagen|Slay a mythic beast"),
    FAEHRMANN("Fährmannsgruß|Ferryman's Greeting", "Einmal je Partie schickt der Fährmann ihn mit vollem Leben zurück, statt ihn zu behalten.|Once per game the ferryman sends him back at full health instead of keeping him.",
        deedRaw = "Das Tor zum Hades geöffnet|Opened the gate to Hades"),
    HELDENTOETER("Heldentöter|Heroslayer", "+20 % Schaden.|+20 % damage.",
        deedRaw = "40 Helden eigenhändig erschlagen|Slain 40 heroes by his own hand"),
    RIESENFREUND("Riesenfreund|Giantfriend", "Ein weiterer Riese kämpft in jeder Welle mit.|One more giant fights in every wave.",
        deedRaw = "Einen Pakt mit den Riesen geschlossen|Made a pact with the giants");

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val isDeed: Boolean get() = deedRaw != null
    /** Wie man die Fähigkeit bekommt, als Satz. */
    val how: String
        get() = deedRaw?.let { bi(it) } ?: req.joinToString(", ") { (d, n) -> "${d.label} $n" }
}

/**
 * Der Vorbote: der Held des Bundes. Er kämpft mit, sammelt Erfahrung und steigt auf.
 *
 * Sein Heldenbogen hat drei Teile:
 * - **Disziplinen** ([base]) werden vergeben (zwei Punkte je Stufe) und trainiert (Gold und Zeit).
 * - **Fähigkeiten** ([abilities]) schalten die Disziplinen frei, manche nur Taten ([granted]).
 * - **Eigenschaften** ([traits]) entstehen im Spielverlauf und verschieben die Disziplinen.
 *
 * Die Werte gelten für die Kreatur [Body.VORBOTE]; Stufe und Disziplinen legt
 * [Game.applyChampionStats] auf sie.
 */
class Herald {
    companion object {
        const val MAX_LEVEL = 10
        /** Erfahrung, ab der Stufe 1…10 erreicht ist (Index = Stufe − 1). */
        val thresholds = intArrayOf(0, 50, 120, 210, 320, 450, 600, 770, 960, 1170)
        /** So oft wirbt der Vorbote eine neue Einheit an. */
        const val SPAWN_SECONDS = 25f
        /** Erfahrung je Schadenspunkt und je gefallenem Helden. */
        const val XP_PER_DAMAGE = 0.35f
        const val XP_PER_KILL = 12f
        /** Disziplinpunkte je neuer Stufe. */
        const val POINTS_PER_LEVEL = 2
        /** Höchster Grundwert einer Disziplin; mit Eigenschaften kann der wirksame Wert darüber liegen. */
        const val MAX_DISCIPLINE = 10
        /** Ein Training dauert so lange (vor dem Bildungsbonus). */
        const val TRAIN_SECONDS = 120f
    }

    var level = 1
    var xp = 0f
    /** Zeit bis zur nächsten Einheit für das Gefolge. */
    var spawnTimer = 0f

    // ---------- Der Heldenbogen ----------

    var name: String = tr("Vorbote", "Herald")
    var title: String = ""
    var origin: Origin = Origin.VORBOTE
    var look: Body = Body.VORBOTE
    /** Die Entwurfskennung aus der Heldenschmiede (leer: der klassische Vorbote). */
    var designId: String = ""
    val base = IntArray(Discipline.entries.size)
    val traits = linkedSetOf<HeroTrait>()
    val granted = linkedSetOf<HeraldAbility>()
    var freePoints = 0
    var training: Discipline? = null
    var trainLeft = 0f

    // ---------- Im Kampf ----------

    /** Kämpft er selbstständig oder folgt er deinen Befehlen? */
    var auto = true
    /** Kraft für [HeroSkill]s. */
    var power = 100f
    val skillCd = FloatArray(HeroSkill.entries.size)
    /** Die vier Plätze der Schnellleiste. */
    val slots = arrayOf(HeroSkill.SPALTHIEB, HeroSkill.KRIEGSRUF, HeroSkill.STURMSPRUNG, HeroSkill.LEBENSQUELL)
    var skillUses = 0
    /** Kriegsruf und Steinhaut wirken noch so lange. */
    var cry = 0f
    var stone = 0f
    /** Zielfeld eines Laufbefehls (−1: keiner) und befohlenes Ziel. */
    var order = -1
    var orderTarget: Hero? = null
    var fleeing = false
    var think = 0f
    /** Fährmannsgruß schon verbraucht; Welle, in der der Eiserne Wille zuletzt half. */
    var ferryUsed = false
    var ironWave = -1

    // Was er erlebt hat: Daraus entstehen Eigenschaften und Taten.
    var kills = 0
    var falls = 0
    var waves = 0
    var sites = 0
    var beasts = 0
    var fearDays = 0
    var loveDays = 0
    var richDays = 0

    init { adopt(HeroDesign.classic()) }

    fun base(d: Discipline) = base[d.ordinal]

    /** Der wirksame Wert: Grundwert plus alle Eigenschaften, nie unter null. */
    fun eff(d: Discipline): Int = max(0, base[d.ordinal] + traits.sumOf { it.shift(d) })

    fun meets(a: HeraldAbility): Boolean = !a.isDeed && a.req.all { (d, n) -> eff(d) >= n }

    val abilities: List<HeraldAbility>
        get() = HeraldAbility.entries.filter { it in granted || meets(it) }

    fun has(a: HeraldAbility) = a in granted || meets(a)

    /** Wie viele Einheiten das Gefolge fasst. */
    val warbandCap: Int get() = 1 + level / 2 + (if (has(HeraldAbility.GEFOLGE)) 2 else 0) + eff(Discipline.CHARISMA) / 3

    /** Leben und Schaden als Vielfaches der Grundwerte. */
    val hpMult: Float
        get() = (1f + 0.10f * (level - 1) + 0.07f * (eff(Discipline.VITALITAET) - 2) +
            (if (has(HeraldAbility.HORNHAUT)) 0.3f else 0f)).coerceAtLeast(0.5f)
    val damageMult: Float
        get() = (1f + 0.08f * (level - 1) + 0.06f * (eff(Discipline.KRAFT) - 2) +
            (if (has(HeraldAbility.WUCHT)) 0.25f else 0f) + (if (has(HeraldAbility.HELDENTOETER)) 0.2f else 0f)).coerceAtLeast(0.5f)
    /** Geschick: schneller schlagen und laufen. */
    val cooldownMult: Float get() = 1f / (1f + 0.04f * eff(Discipline.GESCHICK))
    val speedMult: Float get() = 1f + 0.02f * eff(Discipline.GESCHICK)
    /** Bildung: Erfahrung und Training. */
    val xpMult: Float get() = 1f + 0.06f * eff(Discipline.BILDUNG)
    val trainSeconds: Float get() = TRAIN_SECONDS / (1f + 0.05f * eff(Discipline.BILDUNG))
    /** Was Händler weniger verlangen (0…0,5). */
    val haggle: Float
        get() = (0.03f * eff(Discipline.FEILSCHEN) + (if (has(HeraldAbility.KRAEMERSEELE)) 0.15f else 0f)).coerceAtMost(0.5f)
    /** Wie beliebt er ist: Charisma, Kunst und Taten (für Diplomatie und das Abwerben von Helden). */
    val popularity: Int
        get() = 8 * eff(Discipline.CHARISMA) + 3 * eff(Discipline.KUNST) + 2 * level + 5 * granted.size
    /** Räume und Bauten: Faktor auf die Basaltkosten. */
    val buildMult: Float
        get() = (1f - 0.015f * eff(Discipline.RAUM)) * (if (has(HeraldAbility.BAUMEISTER)) 0.85f else 1f)

    /** Was der Held der ganzen Höhle bringt (zu den Geboten und Pakten addiert). */
    fun mods(): Mods = Mods(
        research = 0.03f * eff(Discipline.INTELLIGENZ) + 0.01f * eff(Discipline.BILDUNG) +
            (if (has(HeraldAbility.GELEHRSAMKEIT)) 0.15f else 0f),
        essence = 0.03f * eff(Discipline.IMAGINATION) + (if (has(HeraldAbility.TRAUMWEBER)) 0.15f else 0f),
        dig = 0.03f * eff(Discipline.RAUM),
        devotion = 0.004f * eff(Discipline.KUNST) + (if (has(HeraldAbility.KRIEGSGESANG)) 0.02f else 0f),
        gold = 0.02f * eff(Discipline.FEILSCHEN) + (if (has(HeraldAbility.SCHATZSPUERER)) 0.1f else 0f) +
            (if (has(HeraldAbility.KRAEMERSEELE)) 0.1f else 0f),
        expedition = 0.01f * eff(Discipline.MENTAL) + 0.015f * eff(Discipline.WAHRNEHMUNG),
        followerCap = eff(Discipline.CHARISMA) / 2,
        creatureDamage = if (has(HeraldAbility.KRIEGSGESANG)) 0.05f else 0f,
    )

    val maxed: Boolean get() = level >= MAX_LEVEL
    val levelStartXp: Float get() = thresholds[level - 1].toFloat()
    val nextLevelXp: Float get() = if (maxed) xp else thresholds[level].toFloat()

    /** Fortschritt zur nächsten Stufe, 0…1. */
    val progress: Float
        get() = if (maxed) 1f else ((xp - levelStartXp) / (nextLevelXp - levelStartXp)).coerceIn(0f, 1f)

    /** Fügt Erfahrung hinzu und gibt zurück, wie viele Stufen dabei erreicht wurden. Jede bringt Disziplinpunkte. */
    fun addXp(amount: Float): Int {
        if (maxed) return 0
        val before = level
        xp += amount
        while (level < MAX_LEVEL && xp >= thresholds[level]) level++
        freePoints += (level - before) * POINTS_PER_LEVEL
        return level - before
    }

    /** Einen freien Punkt in eine Disziplin geben. */
    fun assign(d: Discipline): String? {
        if (freePoints <= 0) return tr("Keine Punkte frei – sie kommen mit jeder Stufe.", "No points free – they come with every level.")
        if (base[d.ordinal] >= MAX_DISCIPLINE) return tr("${d.label} ist schon auf dem Höchstwert.", "${d.label} is already at its maximum.")
        base[d.ordinal]++
        freePoints--
        return null
    }

    /** Training kostet Gold, je höher der Wert, desto mehr. */
    fun trainCost(d: Discipline): Float = 40f + 30f * base[d.ordinal]

    /** Nimmt einen Heldenentwurf an: Name, Gestalt, Herkunft, Disziplinen, Wesenszüge, Gaben. */
    fun adopt(d: HeroDesign) {
        name = d.name.ifBlank { tr("Vorbote", "Herald") }
        title = d.title
        origin = d.origin
        look = d.look
        designId = d.id
        base.fill(0)
        for (dd in Discipline.entries) base[dd.ordinal] = d.points(dd)
        traits.clear(); traits += d.traits
        granted.clear(); d.gift?.let { granted += it }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name); put("title", title); put("origin", origin.name); put("look", look.name); put("design", designId)
        put("base", JSONArray(base.toList()))
        put("traits", JSONArray(traits.map { it.name }))
        put("granted", JSONArray(granted.map { it.name }))
        put("free", freePoints)
        training?.let { put("training", it.name); put("trainLeft", trainLeft.toDouble()) }
        put("kills", kills); put("falls", falls); put("waves", waves); put("sites", sites); put("beasts", beasts)
        put("auto", auto); put("power", power.toDouble()); put("ferry", ferryUsed); put("iron", ironWave)
        put("slots", JSONArray(slots.map { it.name }))
        put("fearDays", fearDays); put("loveDays", loveDays); put("richDays", richDays)
    }

    fun readJson(o: JSONObject) {
        name = o.optString("name", name); title = o.optString("title", "")
        origin = runCatching { Origin.valueOf(o.getString("origin")) }.getOrDefault(Origin.VORBOTE)
        look = runCatching { Body.valueOf(o.getString("look")) }.getOrDefault(Body.VORBOTE)
        designId = o.optString("design", "")
        o.optJSONArray("base")?.let { a -> for (i in 0 until minOf(a.length(), base.size)) base[i] = a.getInt(i).coerceIn(0, MAX_DISCIPLINE) }
        traits.clear(); o.optJSONArray("traits")?.let { a -> for (i in 0 until a.length()) runCatching { traits += HeroTrait.valueOf(a.getString(i)) } }
        granted.clear(); o.optJSONArray("granted")?.let { a -> for (i in 0 until a.length()) runCatching { granted += HeraldAbility.valueOf(a.getString(i)) } }
        freePoints = o.optInt("free", 0)
        auto = o.optBoolean("auto", true); power = o.optDouble("power", 100.0).toFloat(); ferryUsed = o.optBoolean("ferry"); ironWave = o.optInt("iron", -1)
        o.optJSONArray("slots")?.let { a ->
            val read = (0 until a.length()).mapNotNull { k -> runCatching { HeroSkill.valueOf(a.getString(k)) }.getOrNull() }.distinct()
            if (read.size == slots.size) for (k in slots.indices) slots[k] = read[k]
        }
        training = o.optString("training", "").takeIf { it.isNotEmpty() }?.let { runCatching { Discipline.valueOf(it) }.getOrNull() }
        trainLeft = o.optDouble("trainLeft", 0.0).toFloat()
        kills = o.optInt("kills"); falls = o.optInt("falls"); waves = o.optInt("waves"); sites = o.optInt("sites")
        beasts = o.optInt("beasts"); fearDays = o.optInt("fearDays"); loveDays = o.optInt("loveDays"); richDays = o.optInt("richDays")
    }
}
