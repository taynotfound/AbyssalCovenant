package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject

/** Was ein Reittier seinem Reiter gibt. */
enum class MountTrait(private val labelRaw: String, val speed: Float, val damage: Float, val hp: Float) {
    FLINK("flink|swift", 1.45f, 1f, 1.05f),
    STURM("stürmisch|charging", 1.3f, 1.12f, 1.05f),
    ZAEH("zäh|tough", 1.15f, 1f, 1.3f),
    WILD("wild|fierce", 1.2f, 1.18f, 1f);
    val label: String get() = bi(labelRaw)
    val info: String
        get() = buildList {
            add(tr("+${pct(speed)} % Tempo", "+${pct(speed)} % speed"))
            if (damage > 1f) add(tr("+${pct(damage)} % Schaden", "+${pct(damage)} % damage"))
            if (hp > 1f) add(tr("+${pct(hp)} % Leben", "+${pct(hp)} % health"))
        }.joinToString(", ")
    private fun pct(f: Float) = Math.round((f - 1f) * 100)
}

/** Eine Reittierart: gehört genau einer Fraktion. [look] ist die Tierform (`mt_…`), [skin] ihre Farbe. */
class MountKind(val faction: Faction, val slot: Int, private val labelRaw: String, val look: String, val skin: Char, val trait: MountTrait) {
    val key: String get() = "${faction.name}_$slot"
    val label: String get() = bi(labelRaw)
}

/** Ein ausgebrütetes Reittier; [rider] ist die Kreatur, die es trägt (-1: steht im Hort). */
class Mount(val kind: MountKind, var rider: Int = -1)

object Mounts {
    /** Sekunden, Nahrung und Gold je Reittier. */
    const val HATCH_SECONDS = 25f
    const val FOOD = 20f
    const val GOLD = 8f
    /** Ein Platz je drei Felder: 3 Reittiere bei 9 Feldern. */
    const val TILES_PER_MOUNT = 3
    /** So viele dürfen ohne Reiter warten, dann ruht die Brut. */
    const val SPARE = 2

    private class M(val label: String, val look: String, val skin: Char, val trait: MountTrait)

    private val table: Map<Faction, List<M>> = mapOf(
        Faction.BUND to listOf(
            M("Höhlenkröte|Cave Toad", "kroete", 'G', MountTrait.ZAEH),
            M("Stollenwarg|Gallery Warg", "wolf", 'T', MountTrait.WILD),
            M("Pilzschnecke|Fungus Snail", "schnecke", 'P', MountTrait.ZAEH),
            M("Grubenkeiler|Pit Boar", "eber", 'T', MountTrait.STURM),
            M("Mooskäfer|Moss Beetle", "kaefer", 'G', MountTrait.FLINK),
        ),
        Faction.ASCHE to listOf(
            M("Glutross|Ember Steed", "ross", 'O', MountTrait.FLINK),
            M("Schlackenechse|Slag Lizard", "echse", 'R', MountTrait.WILD),
            M("Aschenwolf|Ash Wolf", "wolf", 'S', MountTrait.WILD),
            M("Funkenkäfer|Spark Beetle", "kaefer", 'O', MountTrait.FLINK),
            M("Kohlenbock|Coal Buck", "widder", 'D', MountTrait.STURM),
        ),
        Faction.GRAB to listOf(
            M("Gruftwidder|Crypt Ram", "widder", 'S', MountTrait.STURM),
            M("Leichenschnecke|Carrion Snail", "schnecke", 'S', MountTrait.ZAEH),
            M("Schweigehirsch|Silent Stag", "hirsch", 'W', MountTrait.FLINK),
            M("Moderkröte|Rot Toad", "kroete", 'D', MountTrait.ZAEH),
            M("Staubkatze|Dust Cat", "katze", 'S', MountTrait.WILD),
        ),
        Faction.UNTOTE to listOf(
            M("Knochenross|Bone Steed", "knochenross", 'W', MountTrait.FLINK),
            M("Sargläufer|Coffin Walker", "maschine", 'D', MountTrait.ZAEH),
            M("Seuchenwolf|Plague Wolf", "wolf", 'G', MountTrait.WILD),
            M("Grabkäfer|Tomb Beetle", "kaefer", 'P', MountTrait.STURM),
            M("Knochenhirsch|Bone Stag", "hirsch", 'W', MountTrait.STURM),
        ),
        Faction.DAEMONEN to listOf(
            M("Höllenross|Hell Steed", "ross", 'R', MountTrait.STURM),
            M("Pechlindwurm|Pitch Wyrm", "lindwurm", 'D', MountTrait.WILD),
            M("Dornenkeiler|Thorn Boar", "eber", 'R', MountTrait.WILD),
            M("Schwefelkröte|Sulfur Toad", "kroete", 'Y', MountTrait.ZAEH),
            M("Qualkatze|Torment Cat", "katze", 'P', MountTrait.FLINK),
        ),
        Faction.ORKS to listOf(
            M("Kriegswarg|War Warg", "wolf", 'D', MountTrait.WILD),
            M("Hauerkeiler|Tusk Boar", "eber", 'T', MountTrait.STURM),
            M("Trampelhorn|Trample Horn", "elefant", 'S', MountTrait.ZAEH),
            M("Sumpfechse|Swamp Lizard", "echse", 'G', MountTrait.WILD),
            M("Krawallbock|Brawl Buck", "widder", 'T', MountTrait.STURM),
        ),
        Faction.MENSCHEN to listOf(
            M("Schlachtross|Warhorse", "ross", 'T', MountTrait.STURM),
            M("Botenschimmel|Courier Grey", "ross", 'W', MountTrait.FLINK),
            M("Zugochse|Draught Ox", "eber", 'N', MountTrait.ZAEH),
            M("Jagdhirsch|Hunt Stag", "hirsch", 'T', MountTrait.FLINK),
            M("Tanzbär|Dancing Bear", "baer", 'T', MountTrait.WILD),
        ),
        Faction.ELFEN to listOf(
            M("Mondhirsch|Moon Stag", "hirsch", 'B', MountTrait.FLINK),
            M("Silberluchs|Silver Lynx", "katze", 'S', MountTrait.WILD),
            M("Blattfalter|Leaf Moth", "falter", 'G', MountTrait.FLINK),
            M("Quellross|Spring Steed", "ross", 'W', MountTrait.STURM),
            M("Rindenbär|Bark Bear", "baer", 'G', MountTrait.ZAEH),
        ),
        Faction.NORDEN to listOf(
            M("Reifwolf|Rime Wolf", "wolf", 'B', MountTrait.WILD),
            M("Donnerbock|Thunder Buck", "widder", 'W', MountTrait.STURM),
            M("Frostbär|Frost Bear", "baer", 'W', MountTrait.ZAEH),
            M("Wollmammut|Woolly Mammoth", "elefant", 'T', MountTrait.ZAEH),
            M("Achtbeinross|Eight-Legged Steed", "ross", 'S', MountTrait.FLINK),
        ),
        Faction.INDIEN to listOf(
            M("Palastelefant|Palace Elephant", "elefant", 'S', MountTrait.ZAEH),
            M("Goldtiger|Golden Tiger", "katze", 'O', MountTrait.WILD),
            M("Pfauenläufer|Peacock Strider", "strauss", 'B', MountTrait.FLINK),
            M("Tempelstier|Temple Bull", "eber", 'W', MountTrait.STURM),
            M("Flussschlange|River Serpent", "lindwurm", 'G', MountTrait.STURM),
        ),
        Faction.VIETNAM to listOf(
            M("Reisbüffel|Rice Buffalo", "eber", 'D', MountTrait.ZAEH),
            M("Nebeldrache|Mist Drake", "lindwurm", 'G', MountTrait.FLINK),
            M("Bambuskatze|Bamboo Cat", "katze", 'O', MountTrait.WILD),
            M("Lotuskröte|Lotus Toad", "kroete", 'P', MountTrait.ZAEH),
            M("Kranichläufer|Crane Strider", "strauss", 'W', MountTrait.FLINK),
        ),
        Faction.SLAWEN to listOf(
            M("Hüttenbein|Hut Leg", "maschine", 'T', MountTrait.ZAEH),
            M("Waldbär|Forest Bear", "baer", 'T', MountTrait.WILD),
            M("Grauwolf|Grey Wolf", "wolf", 'S', MountTrait.FLINK),
            M("Feuerhengst|Fire Stallion", "ross", 'O', MountTrait.STURM),
            M("Sumpfhirsch|Marsh Stag", "hirsch", 'G', MountTrait.FLINK),
        ),
        Faction.JAPAN to listOf(
            M("Laternenfuchs|Lantern Fox", "wolf", 'O', MountTrait.FLINK),
            M("Donnerkatze|Thunder Cat", "katze", 'B', MountTrait.WILD),
            M("Panzerkarpfen|Armoured Carp", "schnecke", 'R', MountTrait.ZAEH),
            M("Kirschhirsch|Cherry Stag", "hirsch", 'P', MountTrait.FLINK),
            M("Teekröte|Tea Toad", "kroete", 'T', MountTrait.STURM),
        ),
        Faction.MAERCHEN to listOf(
            M("Schaukelross|Rocking Horse", "ross", 'P', MountTrait.STURM),
            M("Zuckerschnecke|Sugar Snail", "schnecke", 'P', MountTrait.ZAEH),
            M("Stiefelkatze|Boot Cat", "katze", 'T', MountTrait.FLINK),
            M("Froschprinz|Frog Prince", "kroete", 'G', MountTrait.WILD),
            M("Großwolf|Big Wolf", "wolf", 'S', MountTrait.WILD),
        ),
        Faction.IRLAND to listOf(
            M("Nebelpony|Mist Pony", "ross", 'G', MountTrait.FLINK),
            M("Kleewidder|Clover Ram", "widder", 'W', MountTrait.STURM),
            M("Torfkeiler|Peat Boar", "eber", 'D', MountTrait.WILD),
            M("Regenschnecke|Rain Snail", "schnecke", 'B', MountTrait.ZAEH),
            M("Hügelhirsch|Hill Stag", "hirsch", 'T', MountTrait.FLINK),
        ),
        Faction.LOVECRAFT to listOf(
            M("Tiefenkröte|Deep Toad", "kroete", 'B', MountTrait.ZAEH),
            M("Sternenfalter|Star Moth", "falter", 'P', MountTrait.FLINK),
            M("Schleimschnecke|Ooze Snail", "schnecke", 'G', MountTrait.ZAEH),
            M("Winkelhund|Angle Hound", "wolf", 'P', MountTrait.WILD),
            M("Abgrundwurm|Abyss Worm", "lindwurm", 'D', MountTrait.STURM),
        ),
        Faction.GNOME to listOf(
            M("Dampfschreiter|Steam Strider", "maschine", 'Y', MountTrait.STURM),
            M("Uhrwerkkäfer|Clockwork Beetle", "kaefer", 'Y', MountTrait.FLINK),
            M("Gartenschnecke|Garden Snail", "schnecke", 'T', MountTrait.ZAEH),
            M("Laufhuhn|Racing Hen", "strauss", 'W', MountTrait.FLINK),
            M("Zahnradbock|Cogwheel Buck", "widder", 'S', MountTrait.WILD),
        ),
        Faction.ZWERGE to listOf(
            M("Stollenwidder|Tunnel Ram", "widder", 'S', MountTrait.STURM),
            M("Grubenbär|Pit Bear", "baer", 'D', MountTrait.ZAEH),
            M("Fasskeiler|Barrel Boar", "eber", 'T', MountTrait.WILD),
            M("Erzkäfer|Ore Beetle", "kaefer", 'O', MountTrait.ZAEH),
            M("Bergziege|Mountain Goat", "widder", 'W', MountTrait.FLINK),
        ),
        Faction.DRACHEN to listOf(
            M("Jungdrake|Young Drake", "lindwurm", 'R', MountTrait.WILD),
            M("Glutechse|Glow Lizard", "echse", 'O', MountTrait.STURM),
            M("Schuppenläufer|Scale Strider", "strauss", 'R', MountTrait.FLINK),
            M("Panzerdrake|Armoured Drake", "lindwurm", 'S', MountTrait.ZAEH),
            M("Aschenfalter|Cinder Moth", "falter", 'O', MountTrait.FLINK),
        ),
        Faction.TIERMENSCHEN to listOf(
            M("Leitwolf|Alpha Wolf", "wolf", 'T', MountTrait.WILD),
            M("Steppenlauf|Steppe Runner", "strauss", 'T', MountTrait.FLINK),
            M("Urbär|Primal Bear", "baer", 'D', MountTrait.ZAEH),
            M("Urhirsch|Primal Stag", "hirsch", 'T', MountTrait.STURM),
            M("Savannenriese|Savanna Giant", "elefant", 'T', MountTrait.ZAEH),
        ),
        Faction.GREMLINS to listOf(
            M("Schrottschreiter|Scrap Strider", "maschine", 'O', MountTrait.WILD),
            M("Kabelkäfer|Cable Beetle", "kaefer", 'G', MountTrait.FLINK),
            M("Ölkröte|Oil Toad", "kroete", 'D', MountTrait.ZAEH),
            M("Rostkeiler|Rust Boar", "eber", 'O', MountTrait.STURM),
            M("Düsenschnecke|Jet Snail", "schnecke", 'Y', MountTrait.FLINK),
        ),
        Faction.GARGOYLE to listOf(
            M("Steinfalter|Stone Moth", "falter", 'S', MountTrait.FLINK),
            M("Domlöwe|Cathedral Lion", "katze", 'S', MountTrait.WILD),
            M("Simswidder|Ledge Ram", "widder", 'D', MountTrait.STURM),
            M("Granitechse|Granite Lizard", "echse", 'S', MountTrait.ZAEH),
            M("Regenrinnenwurm|Gutter Wyrm", "lindwurm", 'B', MountTrait.STURM),
        ),
        Faction.GOLEMS to listOf(
            M("Lehmross|Clay Steed", "ross", 'T', MountTrait.ZAEH),
            M("Eisenschreiter|Iron Strider", "maschine", 'S', MountTrait.STURM),
            M("Kristallkäfer|Crystal Beetle", "kaefer", 'B', MountTrait.FLINK),
            M("Felselefant|Rock Elephant", "elefant", 'D', MountTrait.ZAEH),
            M("Runenbär|Rune Bear", "baer", 'S', MountTrait.WILD),
        ),
        Faction.HUEHNER to listOf(
            M("Rennstrauß|Racing Ostrich", "strauss", 'D', MountTrait.FLINK),
            M("Kampfkapaun|War Capon", "strauss", 'O', MountTrait.WILD),
            M("Kornwurm|Grain Worm", "lindwurm", 'Y', MountTrait.ZAEH),
            M("Hofkeiler|Yard Boar", "eber", 'P', MountTrait.STURM),
            M("Eierschnecke|Egg Snail", "schnecke", 'W', MountTrait.ZAEH),
        ),
        Faction.TAUBEN to listOf(
            M("Dachkatze|Roof Cat", "katze", 'D', MountTrait.WILD),
            M("Denkmalross|Monument Steed", "ross", 'G', MountTrait.ZAEH),
            M("Parkschnecke|Park Snail", "schnecke", 'S', MountTrait.ZAEH),
            M("Markthund|Market Hound", "wolf", 'T', MountTrait.FLINK),
            M("Plastikfalter|Plastic Moth", "falter", 'W', MountTrait.FLINK),
        ),
        Faction.LIEBESWESEN to listOf(
            M("Rosenross|Rose Steed", "ross", 'P', MountTrait.FLINK),
            M("Samtkatze|Velvet Cat", "katze", 'P', MountTrait.WILD),
            M("Herzfalter|Heart Moth", "falter", 'R', MountTrait.FLINK),
            M("Honigbär|Honey Bear", "baer", 'Y', MountTrait.ZAEH),
            M("Perlenschnecke|Pearl Snail", "schnecke", 'W', MountTrait.ZAEH),
        ),
        Faction.LATEINAMERIKA to listOf(
            M("Jaguarläufer|Jaguar Runner", "katze", 'Y', MountTrait.WILD),
            M("Andenkamel|Andes Camel", "widder", 'W', MountTrait.FLINK),
            M("Federschlange|Plume Serpent", "lindwurm", 'G', MountTrait.STURM),
            M("Panzergürtel|Armour Belt", "kaefer", 'T', MountTrait.ZAEH),
            M("Maisechse|Maize Lizard", "echse", 'Y', MountTrait.FLINK),
        ),
        Faction.BAYERN to listOf(
            M("Almkuh|Alpine Cow", "eber", 'W', MountTrait.ZAEH),
            M("Gipfelgams|Summit Chamois", "widder", 'T', MountTrait.FLINK),
            M("Brauross|Brewery Horse", "ross", 'T', MountTrait.STURM),
            M("Isarfrosch|Isar Frog", "kroete", 'G', MountTrait.WILD),
            M("Wirtshausdackel|Tavern Dachshund", "wolf", 'O', MountTrait.FLINK),
        ),
        Faction.PFOTENREICH to listOf(
            M("Saugroboter|Robot Vacuum", "kaefer", 'S', MountTrait.ZAEH),
            M("Schaukelpferd|Rocking Horse", "ross", 'R', MountTrait.FLINK),
            M("Wohnzimmerschildkröte|Living-Room Tortoise", "schnecke", 'G', MountTrait.ZAEH),
            M("Großer Bruder Bernhard|Big Brother Bernard", "baer", 'W', MountTrait.STURM),
            M("Nachbars Kater|The Neighbour's Tomcat", "katze", 'D', MountTrait.WILD),
        ),
        Faction.AEGYPTEN to listOf(
            M("Streitwagenross|Chariot Horse", "ross", 'Y', MountTrait.FLINK),
            M("Nilechse|Nile Lizard", "echse", 'G', MountTrait.WILD),
            M("Heiliger Käfer|Sacred Beetle", "kaefer", 'Q', MountTrait.ZAEH),
            M("Tempelkatze|Temple Cat", "katze", 'X', MountTrait.WILD),
            M("Amunwidder|Ram of Amun", "widder", 'I', MountTrait.STURM),
        ),
        Faction.PFUETZLINGE to listOf(
            M("Onkel Kröte|Uncle Toad", "kroete", 'Z', MountTrait.ZAEH),
            M("Posthornschnecke|Ramshorn Snail", "schnecke", 'J', MountTrait.ZAEH),
            M("Kammmolch|Crested Newt", "echse", 'Q', MountTrait.FLINK),
            M("Entführte Ente|Kidnapped Duck", "strauss", 'Y', MountTrait.FLINK),
            M("Gelbrandkäfer|Diving Beetle", "kaefer", 'T', MountTrait.STURM),
        ),
    )

    private val kinds: Map<Faction, List<MountKind>> =
        Faction.entries.associateWith { f -> table[f].orEmpty().mapIndexed { i, m -> MountKind(f, i, m.label, m.look, m.skin, m.trait) } }
    private val byKey = kinds.values.flatten().associateBy { it.key }

    /** Die Reittiere eines Volks (fünf). */
    fun of(f: Faction): List<MountKind> = kinds.getValue(f)
    fun find(key: String): MountKind? = byKey[key]

    /** Wer selbst auf vier Beinen, acht Beinen oder dem Bauch läuft, steigt auf kein Tier. */
    private val BEASTS = listOf("GRUBENHUND", "WOLF", "NGHE", "LOEWEN", "CHUPACABRA", "NAHUAL", "KATER", "KITSUNE", "WOLPERTINGER",
        "HABERGEISS", "ALEBRIJE", "EINHORN", "SPINNE", "MIGO", "SKORPION", "SHOGGOTH", "TIEFENWESEN", "STERNENSCHRECK", "WASSERMANN",
        "MAKARA", "NAGA", "SCHLANGEN", "LAMIA", "TATZELWURM", "LINDWURM", "RONG", "ZMEY", "MAER_DRACHE", "CIPACTLI", "WYVERN", "SPHINX", "MUTTER")
    /** Schwimmer, die trotzdem gern oben sitzen: Pfützlinge halten jedes Reittier für ein Karussell. */
    private val EAGER = setOf(Body.PFUE_KAULQUAPPE, Body.PFUE_SPUCKLING, Body.PFUE_AXOLOTL, Body.PFUE_SEIFE)
    fun rideable(b: Body): Boolean =
        b.stats.role != Role.BELAGERER && b.tier != 4 && (b !in Works.AQUATIC || b in EAGER) && BEASTS.none { it in b.name }
}

/** Kann diese Kreatur ein Reittier führen? */
internal fun Creature.canRide(): Boolean =
    !allied && stats.role != Role.BELAGERER && (isHerald || mercName != null || Mounts.rideable(body)) &&
        mind.dizzy <= 0f && state != CreatureState.VERWUNDET && state != CreatureState.FUSION

/** Reihenfolge am Hort: 0 Hauptheld, 1 Söldnerhelden, 2 Angriffs-, 3 Verteidigungs-Bataillone, 4 alle übrigen. */
fun Game.mountRank(c: Creature): Int = when {
    c.isHerald -> 0
    c.mercName != null -> 1
    else -> when (battalionOf(c)?.duty) { Duty.ANGRIFF -> 2; Duty.VERTEIDIGUNG -> 3; null -> 4 }
}

/** Plätze im Hort; ein zu kleiner Hort brütet nicht. */
fun Game.mountCap(): Int = roomTiles(RoomType.REITTIERHORT).let { if (it < MIN_ROOM_TILES) 0 else it / Mounts.TILES_PER_MOUNT }

/** Sitzt auf ([m]) oder steigt ab (null); das Leben bleibt im gleichen Verhältnis. */
private fun Creature.saddle(m: MountKind?) {
    if (mount === m) return
    val share = if (maxHp > 0f) hp / maxHp else 1f
    mount = m
    hp = maxHp * share
}

/** Verteilt die Reittiere neu: erst Verluste, dann freie Tiere, zuletzt Tausch nach Rang (nur in Ruhe). */
fun Game.assignMounts() {
    val byId = creatures.associateBy { it.id }
    for (m in mounts) if (m.rider >= 0 && byId[m.rider]?.canRide() != true) m.rider = -1
    val riding = mounts.filter { it.rider >= 0 }.associateBy { it.rider }
    for (c in creatures) c.saddle(riding[c.id]?.kind)
    val waiting = creatures.filter { it.mount == null && it.fighting && it.canRide() }
        .sortedWith(compareBy<Creature> { mountRank(it) }.thenByDescending { it.level }.thenBy { it.id })
    for (c in waiting) {
        val m = mounts.firstOrNull { it.rider < 0 } ?: if (heroes.isNotEmpty()) break else {
            val rank = mountRank(c)
            // Ein Höherer braucht es: das Tier des Niedrigsten wechselt den Reiter.
            val low = mounts.filter { r -> byId[r.rider]?.let { it.fighting && mountRank(it) > rank } == true }
                .maxByOrNull { mountRank(byId.getValue(it.rider)) } ?: break
            byId.getValue(low.rider).saddle(null)
            low
        }
        m.rider = c.id
        c.saddle(m.kind)
        effects += Effect(EffectKind.TEXT, c.x, c.y - 0.9f, 0f, 0f, 0xFFFFE080.toInt(), 1.2f, 0f, tr("Aufgesessen!", "Saddle up!"))
    }
}

/** Warum im Hort gerade nichts schlüpft (null: es brütet). */
fun Game.mountBroodBlock(): String? = when {
    mountCap() == 0 -> tr("Der Hort braucht mindestens $MIN_ROOM_TILES Felder.", "The brood needs at least $MIN_ROOM_TILES tiles.")
    mounts.size >= mountCap() -> tr("Der Hort ist voll. Mehr Felder schaffen Platz.", "The brood is full. More tiles make room.")
    mounts.count { it.rider < 0 } >= Mounts.SPARE -> tr("${Mounts.SPARE} Tiere warten schon auf Reiter.", "${Mounts.SPARE} mounts are already waiting for riders.")
    food < Mounts.FOOD || gold < Mounts.GOLD -> tr("Es fehlen Nahrung oder Gold (${Mounts.FOOD.toInt()} Nahrung, ${Mounts.GOLD.toInt()} Gold).", "Not enough food or gold (${Mounts.FOOD.toInt()} food, ${Mounts.GOLD.toInt()} gold).")
    else -> null
}

/** Jede Sekunde: brüten und verteilen. */
internal fun Game.mountSecond() {
    if (mountBroodBlock() == null) {
        mountTimer += 1f
        if (mountTimer >= Mounts.HATCH_SECONDS) {
            mountTimer = 0f
            food -= Mounts.FOOD; gold -= Mounts.GOLD
            val k = Mounts.of(faction).random(rng)
            val first = mounts.isEmpty()
            mounts += Mount(k)
            hatchEvents++
            log(tr("Im Hort geschlüpft: ${k.label} (${k.trait.label}).", "Hatched in the brood: ${k.label} (${k.trait.label})."))
            if (first) cards.addLast(Card(tr("Das erste Reittier", "The first mount"),
                tr("${k.label}: ${k.trait.info}. Einheiten sitzen von selbst auf – zuerst deine Helden, dann Angriffs-Bataillone, dann Verteidigungs-Bataillone.",
                    "${k.label}: ${k.trait.info}. Units mount up by themselves – your heroes first, then attack battalions, then defence battalions."), CardKind.GOOD, "🐎"))
        }
    }
    if (mounts.isNotEmpty() || creatures.any { it.mount != null }) assignMounts()
}

internal fun Game.mountsJson() = JSONArray(mounts.map { JSONObject().put("k", it.kind.key).put("r", it.rider) })

internal fun Game.readMounts(a: JSONArray?) {
    mounts.clear()
    if (a == null) return
    val taken = HashSet<Int>()
    for (i in 0 until a.length()) {
        val o = a.optJSONObject(i) ?: continue
        val k = Mounts.find(o.optString("k")) ?: continue
        val r = o.optInt("r", -1)
        mounts += Mount(k, if (r >= 0 && taken.add(r)) r else -1)
    }
    assignMounts()
}
