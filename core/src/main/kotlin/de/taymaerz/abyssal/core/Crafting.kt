package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

// =====================================================================
// Kreaturenlabor: Kreaturen aus Körperteilen zweier Urwesen basteln
// =====================================================================

/** Die Körperteile einer gebastelten Kreatur. */
enum class PartSlot(private val labelRaw: String) {
    KOPF("Kopf|Head"), RUMPF("Rumpf|Torso"), ARME("Arme|Arms"), BEINE("Beine|Legs"), SCHWANZ("Schwanz|Tail"), FLUEGEL("Flügel|Wings");
    val label: String get() = bi(labelRaw)
}

/** Was eine Gabe bewirkt; [Gift.m] ist ihre Stärke. */
enum class GiftKind(private val labelRaw: String) {
    WUCHT("Wucht|Force"), PANZER("Panzer|Armour"), FLINK("Tempo|Speed"), REICHWEITE("Reichweite|Range"), LEBEN("Leben|Health"),
    REGEN("Heilung|Regeneration"), LEBENSRAUB("Lebensraub|Life steal"), GIFT("Gift|Poison"), FROST("Frost|Frost"),
    BETAEUBUNG("Betäubung|Stun"), FURCHT("Furcht|Fear"), DORNEN("Dornen|Thorns"), AUSWEICHEN("Ausweichen|Dodge"),
    FEUER("Feuer|Fire"), DUNKEL("Dunkel|Dark"), SEGEN("Segen|Blessing");
    val label: String get() = bi(labelRaw)

    /** Kurzbeschreibung mit Stärke. */
    fun describe(m: Float): String = when (this) {
        WUCHT -> tr("+${pct(m)} Schaden", "+${pct(m)} damage")
        PANZER -> tr("−${pct(m)} erlittener Schaden", "−${pct(m)} damage taken")
        FLINK -> tr("+${pct(m)} Tempo", "+${pct(m)} speed")
        REICHWEITE -> tr("+${fmt(m)} Reichweite", "+${fmt(m)} range")
        LEBEN -> tr("+${pct(m)} Leben", "+${pct(m)} health")
        REGEN -> tr("heilt ${fmt(m)} Leben je Sekunde", "heals ${fmt(m)} health per second")
        LEBENSRAUB -> tr("heilt sich um ${pct(m)} des Schadens", "heals ${pct(m)} of the damage dealt")
        GIFT -> tr("Treffer vergiften ${fmt(m)} s lang", "hits poison for ${fmt(m)} s")
        FROST -> tr("Treffer verlangsamen ${fmt(m)} s lang", "hits slow for ${fmt(m)} s")
        BETAEUBUNG -> tr("15 % Chance: ${fmt(m)} s betäubt", "15 % chance: stunned for ${fmt(m)} s")
        FURCHT -> tr("20 % Chance: ${fmt(m)} s verwirrt", "20 % chance: confused for ${fmt(m)} s")
        DORNEN -> tr("wirft ${pct(m)} des Nahkampfschadens zurück", "reflects ${pct(m)} of melee damage")
        AUSWEICHEN -> tr("+${pct(m)} Ausweichen", "+${pct(m)} dodge")
        FEUER -> tr("Feuerschaden, +${pct(m)} Schaden", "fire damage, +${pct(m)} damage")
        DUNKEL -> tr("Dunkelschaden, +${pct(m)} Schaden", "dark damage, +${pct(m)} damage")
        SEGEN -> tr("heilt Verbündete ringsum um ${fmt(m)} je Sekunde", "heals allies nearby by ${fmt(m)} per second")
    }

    private companion object {
        fun pct(m: Float) = "${(m * 100).toInt()} %"
        fun fmt(m: Float) = if (m == m.toInt().toFloat()) m.toInt().toString() else "%.1f".format(m)
    }
}

/** Eine Gabe: aus einem Körperteil oder von der Fraktion. */
class Gift(val key: String, private val labelRaw: String, val kind: GiftKind, val m: Float) {
    val label: String get() = bi(labelRaw)
    val info: String get() = kind.describe(m)
}

private fun g(label: String, kind: GiftKind, m: Float) = Triple(label, kind, m)

/**
 * Die Urwesen des Labors. Jedes liefert Kopf, Rumpf, Arme und Beine, manche auch Schwanz und Flügel.
 * [heads] Köpfe tragen je einen Helm, [hands] greifende Hände je eine Waffe oder einen Schild.
 */
enum class Species(
    private val labelRaw: String, val look: Body,
    val hp: Float, val attack: Float, val speed: Float, val range: Float, val armor: ArmorClass,
    val heads: Int, val hands: Int, val legs: Boolean,
    head: Triple<String, GiftKind, Float>, body: Triple<String, GiftKind, Float>,
    arms: Triple<String, GiftKind, Float>, legsGift: Triple<String, GiftKind, Float>,
    tail: Triple<String, GiftKind, Float>? = null, wings: Triple<String, GiftKind, Float>? = null,
) {
    WOLF("Höhlenwolf|Cave Wolf", Body.NORD_FENRISWOLF, 60f, 9f, 1.4f, 1.1f, ArmorClass.LEICHT, 1, 0, true,
        g("Reißzähne|Rending Fangs", GiftKind.WUCHT, 0.1f), g("Rudelfell|Pack Pelt", GiftKind.FLINK, 0.1f),
        g("Pfotenhieb|Paw Swipe", GiftKind.WUCHT, 0.05f), g("Hetzläufe|Hunting Legs", GiftKind.FLINK, 0.15f),
        tail = g("Buschiger Schwanz|Bushy Tail", GiftKind.AUSWEICHEN, 0.05f)),
    BAER("Grottenbär|Grotto Bear", Body.TIER_BAERENSCHAMANE, 120f, 11f, 0.8f, 1.1f, ArmorClass.SCHWER, 1, 2, true,
        g("Brüllen|Roar", GiftKind.FURCHT, 1f), g("Dickes Fell|Thick Fur", GiftKind.PANZER, 0.12f),
        g("Prankenschlag|Paw Strike", GiftKind.BETAEUBUNG, 0.5f), g("Bärenstand|Bear Stance", GiftKind.LEBEN, 0.1f)),
    SPINNE("Grabspinne|Tomb Spider", Body.GRABSPINNE, 50f, 7f, 1.3f, 2.5f, ArmorClass.LEICHT, 1, 2, true,
        g("Giftbiss|Venom Bite", GiftKind.GIFT, 3f), g("Spinndrüsen|Silk Glands", GiftKind.FROST, 1.5f),
        g("Fangbeine|Catching Legs", GiftKind.LEBENSRAUB, 0.1f), g("Achtbeinig|Eight-legged", GiftKind.FLINK, 0.15f)),
    SKORPION("Aschenskorpion|Ash Scorpion", Body.LAT_CIPACTLI, 70f, 9f, 1.0f, 1.2f, ArmorClass.SCHWER, 1, 2, true,
        g("Facettenblick|Compound Eyes", GiftKind.REICHWEITE, 0.5f), g("Chitinpanzer|Chitin Shell", GiftKind.PANZER, 0.15f),
        g("Scheren|Pincers", GiftKind.BETAEUBUNG, 0.5f), g("Wüstenläufer|Desert Runner", GiftKind.FLINK, 0.1f),
        tail = g("Giftstachel|Venom Sting", GiftKind.GIFT, 4f)),
    FLEDERMAUS("Riesenfledermaus|Giant Bat", Body.GARG_FLEDERMAUS, 35f, 6f, 1.6f, 1.1f, ArmorClass.LEICHT, 1, 0, true,
        g("Echoortung|Echolocation", GiftKind.AUSWEICHEN, 0.1f), g("Leichtbau|Light Frame", GiftKind.FLINK, 0.1f),
        g("Daumenkrallen|Thumb Claws", GiftKind.WUCHT, 0.05f), g("Kopfüber|Upside Down", GiftKind.REGEN, 1f),
        wings = g("Ledrige Schwingen|Leathery Wings", GiftKind.AUSWEICHEN, 0.15f)),
    KRAKE("Tiefenkrake|Deep Kraken", Body.LOVE_SHOGGOTH, 80f, 8f, 0.8f, 1.8f, ArmorClass.GEIST, 1, 4, false,
        g("Tintenwolke|Ink Cloud", GiftKind.FURCHT, 1.5f), g("Schleimhaut|Slime Skin", GiftKind.REGEN, 2f),
        g("Saugnäpfe|Suckers", GiftKind.LEBENSRAUB, 0.15f), g("Kriechen|Crawling", GiftKind.PANZER, 0.05f)),
    ECHSE("Glutechse|Ember Lizard", Body.DRACH_BRUT, 65f, 8f, 1.1f, 1.1f, ArmorClass.SCHWER, 1, 2, true,
        g("Glutzunge|Ember Tongue", GiftKind.FEUER, 0.1f), g("Schuppen|Scales", GiftKind.PANZER, 0.1f),
        g("Klauen|Claws", GiftKind.WUCHT, 0.1f), g("Echsenspurt|Lizard Dash", GiftKind.FLINK, 0.1f),
        tail = g("Nachwachsender Schwanz|Regrowing Tail", GiftKind.REGEN, 2f)),
    AFFE("Höhlenaffe|Cave Ape", Body.TIER_STIERMENSCH, 90f, 10f, 1.1f, 1.1f, ArmorClass.LEICHT, 1, 2, true,
        g("Grimasse|Grimace", GiftKind.FURCHT, 1f), g("Muskelberg|Mountain of Muscle", GiftKind.LEBEN, 0.15f),
        g("Werferarme|Throwing Arms", GiftKind.REICHWEITE, 1f), g("Kletterer|Climber", GiftKind.AUSWEICHEN, 0.1f),
        tail = g("Greifschwanz|Grasping Tail", GiftKind.FLINK, 0.05f)),
    MANTIS("Sichelmantis|Scythe Mantis", Body.LOVE_MIGO, 45f, 12f, 1.3f, 1.2f, ArmorClass.LEICHT, 1, 2, true,
        g("Lauerblick|Lurking Gaze", GiftKind.WUCHT, 0.1f), g("Grüner Leib|Green Body", GiftKind.AUSWEICHEN, 0.1f),
        g("Sichelarme|Scythe Arms", GiftKind.WUCHT, 0.2f), g("Sprungbeine|Leaping Legs", GiftKind.FLINK, 0.15f),
        wings = g("Hautflügel|Membrane Wings", GiftKind.FLINK, 0.1f)),
    GREIF("Höhlengreif|Cave Griffin", Body.INDIEN_GARUDA, 70f, 9f, 1.4f, 1.1f, ArmorClass.LEICHT, 1, 0, true,
        g("Adlerauge|Eagle Eye", GiftKind.REICHWEITE, 1f), g("Federkleid|Plumage", GiftKind.AUSWEICHEN, 0.1f),
        g("Fänge|Talons", GiftKind.BETAEUBUNG, 0.5f), g("Löwenpranken|Lion Paws", GiftKind.WUCHT, 0.1f),
        tail = g("Löwenschweif|Lion Tail", GiftKind.LEBEN, 0.05f), wings = g("Greifenschwingen|Griffin Wings", GiftKind.FLINK, 0.2f)),
    SCHLANGE("Felsenpython|Rock Python", Body.INDIEN_NAGA, 55f, 8f, 1.2f, 1.5f, ArmorClass.LEICHT, 1, 0, false,
        g("Giftzähne|Venom Fangs", GiftKind.GIFT, 3f), g("Würgeleib|Constrictor Body", GiftKind.FROST, 1.5f),
        g("Umschlingen|Coiling", GiftKind.BETAEUBUNG, 0.4f), g("Schlängeln|Slithering", GiftKind.AUSWEICHEN, 0.15f),
        tail = g("Rassel|Rattle", GiftKind.FURCHT, 1f)),
    KROETE("Schlundkröte|Maw Toad", Body.BAY_TATZELWURM, 60f, 6f, 0.9f, 2.5f, ArmorClass.LEICHT, 1, 0, true,
        g("Klebzunge|Sticky Tongue", GiftKind.REICHWEITE, 1.5f), g("Krötenhaut|Toad Skin", GiftKind.DORNEN, 0.15f),
        g("Patschhände|Slap Hands", GiftKind.PANZER, 0.05f), g("Froschsprung|Frog Leap", GiftKind.FLINK, 0.15f)),
    KAEFER("Panzerkäfer|Armoured Beetle", Body.GNOM_AUTOMATON, 90f, 8f, 0.8f, 1.1f, ArmorClass.SCHWER, 1, 2, true,
        g("Geweihzangen|Antler Mandibles", GiftKind.BETAEUBUNG, 0.6f), g("Panzerdecken|Wing Cases", GiftKind.PANZER, 0.2f),
        g("Grabbeine|Digging Legs", GiftKind.LEBEN, 0.05f), g("Sechsbeinig|Six-legged", GiftKind.PANZER, 0.05f),
        wings = g("Deckflügel|Elytra", GiftKind.DORNEN, 0.1f)),
    HOELLENHUND("Höllenhund|Hellhound", Body.GRUBENHUND, 75f, 10f, 1.3f, 1.1f, ArmorClass.LEICHT, 2, 0, true,
        g("Zwei Mäuler|Two Maws", GiftKind.FEUER, 0.15f), g("Schwefelfell|Sulphur Pelt", GiftKind.DORNEN, 0.1f),
        g("Krallen|Claws", GiftKind.WUCHT, 0.1f), g("Höllenhatz|Hell Chase", GiftKind.FLINK, 0.15f),
        tail = g("Flammenschweif|Flame Tail", GiftKind.GIFT, 2f)),
    HYDRA("Höhlenhydra|Cave Hydra", Body.DRACH_LINDWURM, 110f, 9f, 0.8f, 1.5f, ArmorClass.SCHWER, 3, 0, false,
        g("Drei Häupter|Three Heads", GiftKind.REGEN, 3f), g("Schlangenleib|Serpent Body", GiftKind.LEBEN, 0.15f),
        g("Stummel|Stumps", GiftKind.PANZER, 0.05f), g("Kriechen|Crawling", GiftKind.PANZER, 0.05f),
        tail = g("Peitschenschwanz|Whip Tail", GiftKind.BETAEUBUNG, 0.5f)),
    GOLEM("Steingolem|Stone Golem", Body.GOLEM_LEHM, 150f, 10f, 0.6f, 1.1f, ArmorClass.SCHWER, 1, 2, true,
        g("Runenauge|Rune Eye", GiftKind.DUNKEL, 0.1f), g("Steinleib|Stone Body", GiftKind.PANZER, 0.2f),
        g("Felsfäuste|Boulder Fists", GiftKind.BETAEUBUNG, 0.6f), g("Säulenbeine|Pillar Legs", GiftKind.LEBEN, 0.1f));

    val label: String get() = bi(labelRaw)

    private val gifts: Map<PartSlot, Gift> = buildMap {
        fun put(s: PartSlot, t: Triple<String, GiftKind, Float>?) { if (t != null) put(s, Gift("$name.${s.name}", t.first, t.second, t.third)) }
        put(PartSlot.KOPF, head); put(PartSlot.RUMPF, body); put(PartSlot.ARME, arms); put(PartSlot.BEINE, legsGift)
        put(PartSlot.SCHWANZ, tail); put(PartSlot.FLUEGEL, wings)
    }

    val hasTail: Boolean get() = PartSlot.SCHWANZ in gifts
    val hasWings: Boolean get() = PartSlot.FLUEGEL in gifts
    fun gift(slot: PartSlot): Gift? = gifts[slot]
    /** Hat dieses Urwesen das Teil überhaupt? */
    fun has(slot: PartSlot): Boolean = slot in gifts

    /** Wie das Teil heißt, z. B. „Giftstachel des Aschenskorpions“. */
    fun partName(slot: PartSlot): String = gift(slot)?.label ?: tr("keins", "none")
}

/** Die Gabe jeder Fraktion für gebastelte Kreaturen. */
object FactionGifts {
    private val table: Map<String, Triple<String, GiftKind, Float>> = mapOf(
        "BUND" to g("Bundeseid|Covenant Oath", GiftKind.PANZER, 0.1f),
        "ASCHE" to g("Glutblut|Ember Blood", GiftKind.FEUER, 0.15f),
        "GRAB" to g("Grabeskälte|Grave Chill", GiftKind.FROST, 1.5f),
        "UNTOTE" to g("Untotes Fleisch|Undead Flesh", GiftKind.REGEN, 1.5f),
        "DAEMONEN" to g("Höllenbrand|Hellfire", GiftKind.GIFT, 3f),
        "ORKS" to g("Waaagh|Waaagh", GiftKind.WUCHT, 0.2f),
        "MENSCHEN" to g("Drill|Drill", GiftKind.PANZER, 0.12f),
        "ELFEN" to g("Elfenschritt|Elven Step", GiftKind.AUSWEICHEN, 0.15f),
        "NORDEN" to g("Berserkerblut|Berserker Blood", GiftKind.LEBENSRAUB, 0.15f),
        "INDIEN" to g("Karma|Karma", GiftKind.SEGEN, 2f),
        "VIETNAM" to g("Dschungelpfad|Jungle Path", GiftKind.FLINK, 0.2f),
        "SLAWEN" to g("Bärenkraft|Bear Strength", GiftKind.LEBEN, 0.2f),
        "JAPAN" to g("Iaido|Iaido", GiftKind.BETAEUBUNG, 0.6f),
        "MAERCHEN" to g("Fluch der Hexe|Witch's Curse", GiftKind.FURCHT, 2f),
        "IRLAND" to g("Feenglück|Fairy Luck", GiftKind.AUSWEICHEN, 0.12f),
        "LOVECRAFT" to g("Wahnsinn|Madness", GiftKind.FURCHT, 2.5f),
        "GNOME" to g("Tüftelei|Tinkering", GiftKind.REICHWEITE, 1f),
        "ZWERGE" to g("Ahnenstahl|Ancestral Steel", GiftKind.PANZER, 0.15f),
        "DRACHEN" to g("Drachenfeuer|Dragonfire", GiftKind.FEUER, 0.2f),
        "TIERMENSCHEN" to g("Rudelinstinkt|Pack Instinct", GiftKind.FLINK, 0.15f),
        "GREMLINS" to g("Sabotage|Sabotage", GiftKind.BETAEUBUNG, 0.8f),
        "GARGOYLE" to g("Steinhaut|Stone Skin", GiftKind.DORNEN, 0.2f),
        "GOLEMS" to g("Granitleib|Granite Body", GiftKind.LEBEN, 0.25f),
        "HUEHNER" to g("Hackordnung|Pecking Order", GiftKind.WUCHT, 0.12f),
        "TAUBEN" to g("Schwarmflug|Swarm Flight", GiftKind.AUSWEICHEN, 0.1f),
        "LIEBESWESEN" to g("Betörung|Enchantment", GiftKind.FURCHT, 1.5f),
        "LATEINAMERIKA" to g("Nagual|Nagual", GiftKind.LEBENSRAUB, 0.12f),
        "BAYERN" to g("Gemütlichkeit|Cosiness", GiftKind.REGEN, 2f),
        "PFOTENREICH" to g("Treuer Blick|Puppy Eyes", GiftKind.BETAEUBUNG, 0.8f),
        "AEGYPTEN" to g("Einbalsamiert|Embalmed", GiftKind.PANZER, 0.12f),
        "PFUETZLINGE" to g("Glitschig|Slippery", GiftKind.AUSWEICHEN, 0.12f),
    )

    fun of(f: Faction): Gift {
        val t = table[f.name] ?: g("Kultsegen|Cult Blessing", GiftKind.WUCHT, 0.1f)
        return Gift("faction.${f.name}", t.first, t.second, t.third)
    }
}

/** Werte, die aus den Teilen entstehen. */
class CraftStats(val stats: UnitStats, val heads: Int, val hands: Int, val legs: Boolean, val tail: Boolean, val wings: Boolean)

/** Ein Entwurf aus dem Kreaturenlabor: zwei Urwesen, je Teil eine Quelle, bis zu drei Gaben. */
data class CreatureDesign(
    val id: String,
    val name: String,
    val faction: Faction,
    val a: Species,
    val b: Species,
    /** Welche Teile vom zweiten Urwesen kommen; alles andere vom ersten. */
    val fromB: Set<PartSlot> = emptySet(),
    val gifts: Set<String> = emptySet(),
) {
    fun source(slot: PartSlot): Species = if (slot in fromB) b else a

    /** Das Teil dieses Slots, oder null, wenn die Quelle es nicht hat (z. B. kein Schwanz). */
    fun part(slot: PartSlot): Species? = source(slot).takeIf { it.has(slot) }

    /** Wie die Kreatur aussieht: der Rumpf bestimmt die Gestalt. */
    val look: Body get() = source(PartSlot.RUMPF).look

    val stats: CraftStats get() {
        val kopf = source(PartSlot.KOPF); val rumpf = source(PartSlot.RUMPF); val arme = source(PartSlot.ARME); val beine = source(PartSlot.BEINE)
        val wings = part(PartSlot.FLUEGEL) != null
        val hp = rumpf.hp * 0.6f + kopf.hp * 0.1f + arme.hp * 0.15f + beine.hp * 0.15f
        val atk = arme.attack * 0.6f + kopf.attack * 0.4f
        val speed = beine.speed * (if (wings) 1.15f else 1f)
        val range = max(arme.range, kopf.range)
        val role = if (range >= 2f) Role.FERN else Role.FRONT
        return CraftStats(UnitStats(hp, speed, atk, DamageType.HIEB, range, rumpf.armor, role), kopf.heads, arme.hands, beine.legs,
            part(PartSlot.SCHWANZ) != null, wings)
    }

    /** Welche Gaben zur Wahl stehen: die der gewählten Teile und die der Fraktion. */
    val available: List<Gift> get() = PartSlot.entries.mapNotNull { s -> part(s)?.gift(s) } + FactionGifts.of(faction)

    val chosen: List<Gift> get() = available.filter { it.key in gifts }

    /** Was das Ausbrüten kostet. */
    val essenceCost: Int get() = stats.stats.let { (it.hp * 0.3f + it.attack * 3f + it.speed * 10f + gifts.size * 15f).toInt() }
    val foodCost: Int get() = 30

    fun problem(): String? = when {
        name.isBlank() -> tr("Die Kreatur braucht einen Namen.", "The creature needs a name.")
        name.length > 24 -> tr("Der Name ist zu lang (höchstens 24 Zeichen).", "The name is too long (24 characters at most).")
        gifts.size > MAX_GIFTS -> tr("Höchstens $MAX_GIFTS Gaben.", "At most $MAX_GIFTS gifts.")
        gifts.any { k -> available.none { it.key == k } } -> tr("Eine Gabe passt nicht mehr zu den Teilen.", "A gift no longer fits the parts.")
        else -> null
    }

    /** Gaben, die nach einem Teiletausch nicht mehr passen, fallen weg. */
    fun pruned(): CreatureDesign = copy(gifts = gifts.filter { k -> available.any { it.key == k } }.toSet())

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("faction", faction.name); put("a", a.name); put("b", b.name)
        put("fromB", JSONArray(fromB.map { it.name })); put("gifts", JSONArray(gifts.toList()))
    }

    companion object {
        const val MAX_GIFTS = 3
        const val MAX_DESIGNS = 3

        fun fromJson(o: JSONObject): CreatureDesign? = runCatching {
            val fb = o.optJSONArray("fromB") ?: JSONArray()
            val gs = o.optJSONArray("gifts") ?: JSONArray()
            CreatureDesign(
                o.getString("id"), o.getString("name"), Faction.valueOf(o.getString("faction")),
                Species.valueOf(o.getString("a")), Species.valueOf(o.getString("b")),
                (0 until fb.length()).mapNotNull { runCatching { PartSlot.valueOf(fb.getString(it)) }.getOrNull() }.toSet(),
                (0 until gs.length()).map { gs.getString(it) }.toSet(),
            )
        }.getOrNull()

        fun listToJson(list: List<CreatureDesign>): String = JSONArray(list.map { it.toJson() }).toString()
        fun listFromJson(s: String?): List<CreatureDesign> = runCatching {
            val a = JSONArray(s ?: "[]")
            (0 until a.length()).mapNotNull { fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())

        /** Ein erster Vorschlag für das Labor. */
        fun starter(id: String, faction: Faction) = CreatureDesign(id, tr("Skorpionbär", "Scorpion Bear"), faction, Species.BAER, Species.SKORPION, setOf(PartSlot.SCHWANZ, PartSlot.ARME))
    }
}

// =====================================================================
// Ausrüstung und Inventar (nach RuneScape: Ausrüstung plus 28 Taschenplätze)
// =====================================================================

/** Wo ein Gegenstand getragen wird. [HAND] nimmt Waffen und Schilde. */
enum class ItemSlot(private val labelRaw: String, val glyph: String) {
    HELM("Helm|Helmet", "⛑"), AMULETT("Amulett|Amulet", "📿"), UMHANG("Umhang|Cape", "🧣"), WAFFE("Waffe|Weapon", "⚔"),
    SCHILD("Schild|Shield", "🛡"), RUESTUNG("Rüstung|Body", "🥋"), BEINSCHUTZ("Beinschutz|Legs", "👖"), STIEFEL("Stiefel|Boots", "🥾"),
    HANDSCHUHE("Handschuhe|Gloves", "🧤"), RING("Ring|Ring", "💍"), SCHWANZ("Schwanzzier|Tail Gear", "🦂"), HAND("Hand|Hand", "✋");
    val label: String get() = bi(labelRaw)
}

/** Gegenstände: Werte, die sich addieren, und manchmal eine Gabe. */
enum class Item(
    private val labelRaw: String, val slot: ItemSlot, val gold: Int,
    val atk: Float = 0f, val def: Float = 0f, val hp: Float = 0f, val spd: Float = 0f, val range: Float = 0f,
    val kind: GiftKind? = null, val m: Float = 0f,
) {
    LEDERKAPPE("Lederkappe|Leather Cap", ItemSlot.HELM, 20, def = 0.03f),
    EISENHELM("Eisenhelm|Iron Helm", ItemSlot.HELM, 60, def = 0.06f, hp = 10f),
    HOERNERHELM("Hörnerhelm|Horned Helm", ItemSlot.HELM, 90, atk = 2f, def = 0.05f),
    KRONE("Krone der Tiefe|Crown of the Deep", ItemSlot.HELM, 300, def = 0.08f, kind = GiftKind.FURCHT, m = 1f),
    ZAHNKETTE("Zahnkette|Tooth Necklace", ItemSlot.AMULETT, 40, atk = 2f),
    GLUTAMULETT("Amulett der Glut|Ember Amulet", ItemSlot.AMULETT, 150, kind = GiftKind.FEUER, m = 0.05f),
    SEELENSTEIN("Seelenstein|Soulstone", ItemSlot.AMULETT, 200, kind = GiftKind.REGEN, m = 1f),
    FELLUMHANG("Rattenfellumhang|Rat-fur Cape", ItemSlot.UMHANG, 30, def = 0.02f, spd = 0.05f),
    SCHATTENMANTEL("Schattenmantel|Shadow Cloak", ItemSlot.UMHANG, 160, kind = GiftKind.AUSWEICHEN, m = 0.08f),
    DRACHENCAPE("Drachenhautcape|Dragonhide Cape", ItemSlot.UMHANG, 260, def = 0.06f, hp = 15f),
    KNOCHENKEULE("Knochenkeule|Bone Club", ItemSlot.WAFFE, 25, atk = 3f),
    EISENSCHWERT("Eisenschwert|Iron Sword", ItemSlot.WAFFE, 70, atk = 5f),
    KRIEGSAXT("Kriegsaxt|War Axe", ItemSlot.WAFFE, 140, atk = 8f, spd = -0.05f),
    SPEER("Speer|Spear", ItemSlot.WAFFE, 90, atk = 4f, range = 0.8f),
    GIFTDOLCH("Giftdolch|Venom Dagger", ItemSlot.WAFFE, 120, atk = 3f, kind = GiftKind.GIFT, m = 2f),
    RUNENHAMMER("Runenhammer|Rune Hammer", ItemSlot.WAFFE, 260, atk = 7f, kind = GiftKind.BETAEUBUNG, m = 0.4f),
    SCHLEUDER("Schleuder|Sling", ItemSlot.WAFFE, 60, atk = 2f, range = 2f),
    LANGBOGEN("Langbogen|Longbow", ItemSlot.WAFFE, 160, atk = 4f, range = 3f),
    DRACHENZAHN("Drachenzahnklinge|Dragon-tooth Blade", ItemSlot.WAFFE, 420, atk = 10f, kind = GiftKind.FEUER, m = 0.1f),
    HOLZSCHILD("Holzschild|Wooden Shield", ItemSlot.SCHILD, 40, def = 0.06f),
    TURMSCHILD("Turmschild|Tower Shield", ItemSlot.SCHILD, 130, def = 0.12f, spd = -0.08f),
    DORNENSCHILD("Dornenschild|Thorn Shield", ItemSlot.SCHILD, 180, def = 0.07f, kind = GiftKind.DORNEN, m = 0.1f),
    LEDERWAMS("Lederwams|Leather Jerkin", ItemSlot.RUESTUNG, 50, def = 0.05f),
    KETTENHEMD("Kettenhemd|Chainmail", ItemSlot.RUESTUNG, 140, def = 0.1f),
    PLATTENPANZER("Plattenpanzer|Plate Armour", ItemSlot.RUESTUNG, 300, def = 0.16f, spd = -0.08f),
    LEDERHOSE("Lederhose|Leather Chaps", ItemSlot.BEINSCHUTZ, 30, def = 0.03f),
    EISENSCHIENEN("Eisenschienen|Iron Greaves", ItemSlot.BEINSCHUTZ, 110, def = 0.07f),
    LAUFSCHUHE("Laufschuhe|Running Boots", ItemSlot.STIEFEL, 60, spd = 0.1f),
    EISENSTIEFEL("Eisenstiefel|Iron Boots", ItemSlot.STIEFEL, 70, def = 0.04f),
    FAEUSTLINGE("Fäustlinge|Mittens", ItemSlot.HANDSCHUHE, 25, atk = 1f),
    KAMPFHANDSCHUHE("Kampfhandschuhe|Combat Gloves", ItemSlot.HANDSCHUHE, 90, atk = 3f),
    RING_KRAFT("Ring der Kraft|Ring of Strength", ItemSlot.RING, 150, atk = 3f),
    RING_HEILUNG("Ring der Heilung|Ring of Healing", ItemSlot.RING, 180, kind = GiftKind.REGEN, m = 1.5f),
    RING_BLUT("Ring des Blutes|Ring of Blood", ItemSlot.RING, 220, kind = GiftKind.LEBENSRAUB, m = 0.08f),
    SCHWANZKLINGE("Schwanzklinge|Tail Blade", ItemSlot.SCHWANZ, 80, atk = 3f),
    STACHELKUGEL("Stachelkugel|Spiked Ball", ItemSlot.SCHWANZ, 160, atk = 4f, kind = GiftKind.BETAEUBUNG, m = 0.3f);

    val label: String get() = bi(labelRaw)

    /** Kurz: was er bringt. */
    val info: String get() = buildList {
        if (atk != 0f) add(tr("Angriff ${sign(atk)}", "Attack ${sign(atk)}"))
        if (def != 0f) add(tr("Abwehr +${(def * 100).toInt()} %", "Defence +${(def * 100).toInt()} %"))
        if (hp != 0f) add(tr("Leben +${hp.toInt()}", "Health +${hp.toInt()}"))
        if (spd != 0f) add(tr("Tempo ${if (spd > 0) "+" else ""}${(spd * 100).toInt()} %", "Speed ${if (spd > 0) "+" else ""}${(spd * 100).toInt()} %"))
        if (range != 0f) add(tr("Reichweite +$range", "Range +$range"))
        kind?.let { add(it.describe(m)) }
    }.joinToString(" · ")

    private fun sign(v: Float) = (if (v > 0) "+" else "") + (if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString())

    /** Passt der Gegenstand in diesen Ausrüstungsplatz? */
    fun fits(s: ItemSlot): Boolean = slot == s || (s == ItemSlot.HAND && (slot == ItemSlot.WAFFE || slot == ItemSlot.SCHILD))
}

/** Ein Ausrüstungsplatz: Art und Nummer (z. B. zweiter Kopf, dritte Hand). */
data class EquipSlot(val type: ItemSlot, val index: Int) {
    val key: String get() = "${type.name}#$index"
    fun label(count: Int): String = if (count > 1) "${type.label} ${index + 1}" else type.label
}

/** Ausrüstung und Tasche einer gebastelten Kreatur. */
class Inventory {
    val worn = mutableMapOf<String, Item>()
    val bag = arrayOfNulls<Item>(BAG)

    val freeBag: Int get() = bag.count { it == null }

    fun add(i: Item): Boolean {
        val k = bag.indexOfFirst { it == null }
        if (k < 0) return false
        bag[k] = i
        return true
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("worn", JSONObject().apply { worn.forEach { (k, v) -> put(k, v.name) } })
        put("bag", JSONArray(bag.map { it?.name ?: "" }))
    }

    fun read(o: JSONObject) {
        worn.clear()
        o.optJSONObject("worn")?.let { w -> w.keys().forEach { k -> runCatching { worn[k] = Item.valueOf(w.getString(k)) } } }
        val a = o.optJSONArray("bag") ?: JSONArray()
        for (i in 0 until min(BAG, a.length())) bag[i] = a.getString(i).takeIf { it.isNotEmpty() }?.let { runCatching { Item.valueOf(it) }.getOrNull() }
    }

    companion object {
        /** Wie in RuneScape: 28 Plätze, 4 × 7. */
        const val BAG = 28
    }
}

/** Was eine gebastelte Kreatur im Spiel ausmacht: Entwurf, Inventar und die daraus berechneten Werte. */
class Crafted(val design: CreatureDesign) {
    val inv = Inventory()
    private var cache: CraftStats? = null
    private var giftCache: Map<GiftKind, Float>? = null

    val base: CraftStats get() = cache ?: design.stats.also { cache = it }

    /** Alle Ausrüstungsplätze, die der Körper hergibt. */
    val slots: List<EquipSlot> get() {
        val s = base
        return buildList {
            repeat(s.heads) { add(EquipSlot(ItemSlot.HELM, it)) }
            add(EquipSlot(ItemSlot.AMULETT, 0))
            add(EquipSlot(ItemSlot.UMHANG, 0))
            repeat(s.hands) { add(EquipSlot(ItemSlot.HAND, it)) }
            add(EquipSlot(ItemSlot.RUESTUNG, 0))
            if (s.legs) { add(EquipSlot(ItemSlot.BEINSCHUTZ, 0)); add(EquipSlot(ItemSlot.STIEFEL, 0)) }
            if (s.hands > 0) add(EquipSlot(ItemSlot.HANDSCHUHE, 0))
            add(EquipSlot(ItemSlot.RING, 0))
            if (s.tail) add(EquipSlot(ItemSlot.SCHWANZ, 0))
        }
    }

    val worn: List<Item> get() = slots.mapNotNull { inv.worn[it.key] }

    /** Summe der Gaben aus Entwurf und Ausrüstung, je Art. */
    val gifts: Map<GiftKind, Float> get() = giftCache ?: run {
        val m = mutableMapOf<GiftKind, Float>()
        design.chosen.forEach { m[it.kind] = (m[it.kind] ?: 0f) + it.m }
        worn.forEach { i -> i.kind?.let { m[it] = (m[it] ?: 0f) + i.m } }
        m.also { giftCache = it }
    }

    fun gift(k: GiftKind): Float = gifts[k] ?: 0f

    fun changed() { giftCache = null }

    val itemAtk: Float get() = worn.sumOf { it.atk.toDouble() }.toFloat()
    val itemDef: Float get() = worn.sumOf { it.def.toDouble() }.toFloat()
    val itemHp: Float get() = worn.sumOf { it.hp.toDouble() }.toFloat()
    val itemSpd: Float get() = worn.sumOf { it.spd.toDouble() }.toFloat()
    val itemRange: Float get() = worn.sumOf { it.range.toDouble() }.toFloat()

    /** Anteil, um den der erlittene Schaden sinkt (höchstens 60 %). */
    val guard: Float get() = (itemDef + gift(GiftKind.PANZER)).coerceAtMost(0.6f)

    fun toJson(): JSONObject = JSONObject().apply { put("design", design.toJson()); put("inv", inv.toJson()) }

    companion object {
        fun read(o: JSONObject): Crafted? {
            val d = o.optJSONObject("design")?.let { CreatureDesign.fromJson(it) } ?: return null
            return Crafted(d).also { c -> o.optJSONObject("inv")?.let { c.inv.read(it) } }
        }
    }
}

// =====================================================================
// Im Spiel: ausbrüten, ausrüsten, handeln, Beute
// =====================================================================

object Lab {
    /** Chance, dass ein erschlagener Held etwas fallen lässt (geht in die Tasche des Siegers). */
    const val DROP_CHANCE = 0.08f
    const val SELL_SHARE = 0.5f
    const val MAX_ALIVE = 6
}

/** Eine gebastelte Kreatur ausbrüten. Braucht einen Fusionsaltar. */
/** Spielbeginn (jeder Modus): Die Kreaturen aus deinem Labor ziehen mit – je Entwurf eine, höchstens [Lab.MAX_ALIVE]. */
fun Game.bringLabCreatures(): Int {
    var n = 0
    for (d in designs.filter { it.problem() == null }.take(Lab.MAX_ALIVE)) {
        val c = spawnCreature(d.look)
        c.craft = Crafted(d)
        c.hp = c.maxHp
        n++
    }
    if (n > 0) cards.addLast(Card(tr("Aus dem Labor", "From the Lab"),
        tr("$n deiner gebastelten Kreaturen ziehen mit in diese Partie.", "$n of your crafted creatures join you in this match."), CardKind.GOOD, "🧬"))
    return n
}

fun Game.hatchDesign(d: CreatureDesign): String? {
    d.problem()?.let { return it }
    if (!roomWorks(RoomType.ALTAR)) return tr("Gebastelte Kreaturen entstehen am Fusionsaltar (mind. $MIN_ROOM_TILES Felder).", "Crafted creatures are made at the fusion altar (at least $MIN_ROOM_TILES tiles).")
    if (creatures.count { it.craft != null } >= Lab.MAX_ALIVE) return tr("Höchstens ${Lab.MAX_ALIVE} gebastelte Kreaturen zugleich.", "At most ${Lab.MAX_ALIVE} crafted creatures at once.")
    if (essence < d.essenceCost || food < d.foodCost) return tr("Braucht ${d.essenceCost} Essenz und ${d.foodCost} Nahrung.", "Needs ${d.essenceCost} essence and ${d.foodCost} food.")
    essence -= d.essenceCost; food -= d.foodCost
    val c = spawnCreature(d.look)
    c.craft = Crafted(d)
    c.hp = c.maxHp
    fuseEvents++
    cards.addLast(Card(tr("${d.name} erwacht", "${d.name} awakens"),
        tr("Aus ${d.a.label} und ${d.b.label} entstanden: Leben ${c.maxHp.toInt()}, Angriff ${c.attack.toInt()}, ${d.stats.heads} Kopf/Köpfe, ${d.stats.hands} greifende Hände. Rüste sie im Inventar aus.",
            "Made from ${d.a.label} and ${d.b.label}: health ${c.maxHp.toInt()}, attack ${c.attack.toInt()}, ${d.stats.heads} head(s), ${d.stats.hands} grasping hands. Equip it in its inventory."),
        CardKind.GOOD, "🧬"))
    return null
}

/** Einen Gegenstand aus der Tasche anlegen; der bisherige wandert in die Tasche zurück. */
fun Game.equip(c: Creature, bagIndex: Int): String? {
    val cr = c.craft ?: return tr("Nur gebastelte Kreaturen tragen Ausrüstung.", "Only crafted creatures wear equipment.")
    val item = cr.inv.bag.getOrNull(bagIndex) ?: return null
    val fitting = cr.slots.filter { item.fits(it.type) }
    if (fitting.isEmpty()) return tr("${item.label} passt nicht an diesen Körper (kein Platz für ${item.slot.label}).", "${item.label} does not fit this body (no place for ${item.slot.label}).")
    val target = fitting.firstOrNull { cr.inv.worn[it.key] == null } ?: fitting.first()
    val old = cr.inv.worn[target.key]
    cr.inv.bag[bagIndex] = old
    cr.inv.worn[target.key] = item
    afterEquip(c)
    return null
}

/** Einen getragenen Gegenstand ablegen. */
fun Game.unequip(c: Creature, slotKey: String): String? {
    val cr = c.craft ?: return null
    val item = cr.inv.worn[slotKey] ?: return null
    if (!cr.inv.add(item)) return tr("Die Tasche ist voll.", "The bag is full.")
    cr.inv.worn.remove(slotKey)
    afterEquip(c)
    return null
}

private fun Game.afterEquip(c: Creature) {
    val frac = c.hp / c.maxHp
    c.craft?.changed()
    c.hp = (c.maxHp * frac).coerceAtLeast(1f)
}

/** Beim Händler (Markt) kaufen. */
fun Game.buyItem(c: Creature, item: Item): String? {
    val cr = c.craft ?: return null
    if (buildingCount(BuildingType.MARKT) == 0) return tr("Ausrüstung gibt es auf dem Markt – baue einen.", "Equipment is sold at the market – build one.")
    val p = itemPrice(item)
    if (gold < p) return tr("${item.label} kostet $p Gold.", "${item.label} costs $p gold.")
    if (cr.inv.freeBag == 0) return tr("Die Tasche ist voll.", "The bag is full.")
    gold -= p
    cr.inv.add(item)
    return null
}

fun Game.itemPrice(item: Item): Int = (item.gold * (1f - herald.haggle)).toInt().coerceAtLeast(1)

/** Aus der Tasche verkaufen (halber Preis). */
fun Game.sellItem(c: Creature, bagIndex: Int): String? {
    val cr = c.craft ?: return null
    val item = cr.inv.bag.getOrNull(bagIndex) ?: return null
    cr.inv.bag[bagIndex] = null
    gold = min(storage, gold + (item.gold * Lab.SELL_SHARE).toInt())
    return null
}

/** Einen Gegenstand fallen lassen (weg ist er). */
fun Game.dropItem(c: Creature, bagIndex: Int) { c.craft?.inv?.bag?.set(bagIndex, null) }

/** Ein erschlagener Held lässt manchmal etwas fallen – es landet in der Tasche des Siegers. */
internal fun Game.craftLoot(killer: Creature?) {
    val cr = killer?.craft ?: return
    if (rng.nextFloat() >= Lab.DROP_CHANCE || cr.inv.freeBag == 0) return
    val pool = Item.entries.filter { it.gold <= 160 + waveIndex * 20 }
    val i = pool[rng.nextInt(pool.size)]
    cr.inv.add(i)
    log(tr("${killer.name} findet ${i.label}.", "${killer.name} finds ${i.label}."))
}

/** Treffer einer gebastelten Kreatur: Gift, Frost, Betäubung, Furcht, Lebensraub. */
internal fun Game.craftOnHit(c: Creature, h: Hero, dmg: Float) {
    val cr = c.craft ?: return
    cr.gift(GiftKind.GIFT).takeIf { it > 0f }?.let { h.burn = max(h.burn, it) }
    cr.gift(GiftKind.FROST).takeIf { it > 0f }?.let { h.slow = max(h.slow, it) }
    cr.gift(GiftKind.BETAEUBUNG).takeIf { it > 0f && rng.nextFloat() < 0.15f }?.let { h.stun = max(h.stun, it) }
    cr.gift(GiftKind.FURCHT).takeIf { it > 0f && rng.nextFloat() < 0.2f }?.let { h.confused = max(h.confused, it) }
    cr.gift(GiftKind.LEBENSRAUB).takeIf { it > 0f }?.let { c.hp = min(c.maxHp, c.hp + dmg * it) }
}

/** Jede Sekunde ein Stück: Heilung und Segen. */
internal fun Game.craftTick(c: Creature, dt: Float) {
    val cr = c.craft ?: return
    cr.gift(GiftKind.REGEN).takeIf { it > 0f }?.let { c.hp = min(c.maxHp, c.hp + it * dt) }
    cr.gift(GiftKind.SEGEN).takeIf { it > 0f }?.let { s ->
        creatures.forEach { o -> if (o !== c && o.fighting && dist(o.x, o.y, c.x, c.y) < 2.5f) o.hp = min(o.maxHp, o.hp + s * dt) }
    }
}
