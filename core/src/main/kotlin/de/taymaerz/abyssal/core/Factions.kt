package de.taymaerz.abyssal.core

/**
 * Fraktionen: Jede hat sieben Einheiten, je drei Verbesserungen, eigene Nahrung, eigene Falle,
 * eigene Hand und ein eigenes System. Die Fraktion wird zu Spielbeginn gewählt und gilt für den
 * ganzen Spielstand.
 *
 * Die Mechanik kommt aus drei Systemen (Stimmung, Glut, Stille), die Fraktionen geben ihnen nur
 * einen eigenen Namen. So bleiben alle Fraktionen spielbar, ohne dass jede eigene Regeln braucht.
 */
enum class FactionSystem { MOOD, EMBER, SILENCE }

enum class HandStyle { CARRY, BRAND, GRIP }

enum class Faction(
    private val labelRaw: String,
    private val mottoRaw: String,
    val color: Int,
    val accent: Int,
    private val foodRaw: String,
    val systemKind: FactionSystem,
    private val systemRaw: String,
    private val techRaw: String,
    val handStyle: HandStyle = HandStyle.CARRY,
    /** Einfärbung der Einheiten-Sprites ("" = natürlich, "#hot", "#cool", "#purple"). */
    val tint: String = "",
) {
    BUND(
        "Der Bund der Tiefe|The Deep Covenant", "Goblins, Pilze und Gebote|Goblins, mushrooms and commandments",
        0xFF9AD05A.toInt(), 0xFFE8D040.toInt(), "Pilze|Mushrooms", FactionSystem.MOOD, "Stimmung|Mood", "Fleisch und Pilz|Flesh and Fungus",
    ),
    ASCHE(
        "Aschenzirkel|Circle of Ash", "Glut, Brand und schnelle Beute|Embers, fire and quick spoils",
        0xFFFF7A20.toInt(), 0xFFFFD040.toInt(), "Glutkristalle|Ember crystals", FactionSystem.EMBER, "Glut|Embers", "Brandmal|Brand Mark",
        HandStyle.BRAND, "#hot",
    ),
    GRAB(
        "Die Stille|The Silence", "Gruft, Knochen und Furcht|Crypt, bone and fear",
        0xFF8A9AC0.toInt(), 0xFFB0C0E0.toInt(), "Gruftmoos|Crypt moss", FactionSystem.SILENCE, "Stille|Silence", "Knochensprache|Bone Speech",
        HandStyle.GRIP, "#cool",
    ),

    UNTOTE(
        "Die Untoten|The Undead", "Knochen, Gräber, alte Schwüre|Bones, graves, old oaths",
        0xFFA8B0C0.toInt(), 0xFFD8E0F0.toInt(), "Grabfrüchte|Grave fruit", FactionSystem.SILENCE, "Totenstille|Dead Silence", "Knochensprache|Bone Speech",
        HandStyle.GRIP, "#cool",
    ),
    DAEMONEN(
        "Die Dämonen|The Demons", "Schwefel, Ketten, falsche Verträge|Sulfur, chains, false contracts",
        0xFFE0503A.toInt(), 0xFFFFC040.toInt(), "Schwefelkristalle|Sulfur crystals", FactionSystem.EMBER, "Höllenglut|Hellfire", "Blutmale|Blood Runes",
        HandStyle.BRAND, "#hot",
    ),
    ORKS(
        "Die Orks|The Orcs", "Waaagh, Wurzeln, schlechte Laune|Waaagh, roots, bad temper",
        0xFF8A9A3A.toInt(), 0xFFC8D060.toInt(), "Wurzelbrei|Root mash", FactionSystem.MOOD, "Kriegsstimmung|War Mood", "Kriegstrommel|War Drum",
    ),
    MENSCHEN(
        "Die Menschen|The Humans", "Glaube, Getreide, Wappenröcke|Faith, grain, tabards",
        0xFFC8A060.toInt(), 0xFFFFE0A0.toInt(), "Getreide|Grain", FactionSystem.MOOD, "Glaube|Faith", "Wappenkunde|Heraldry",
    ),
    ELFEN(
        "Die Elfen|The Elves", "Sterne, Lieder, lange Erinnerung|Stars, songs, long memory",
        0xFF9AD8C0.toInt(), 0xFFE0FFF0.toInt(), "Sternenfrüchte|Starfruit", FactionSystem.MOOD, "Einklang|Harmony", "Sternenlied|Star Song",
        HandStyle.CARRY, "#hot",
    ),
    NORDEN(
        "Midgards Erben|Heirs of Midgard", "Frost, Runen, Riesen|Frost, runes, giants",
        0xFF7AA0C0.toInt(), 0xFFC8E0FF.toInt(), "Frostbeeren|Frostberries", FactionSystem.MOOD, "Kampfmut|Battle Spirit", "Runenkunst|Rune Craft",
        HandStyle.CARRY, "#cool",
    ),
    INDIEN(
        "Hof der Naga|Court of the Naga", "Dharma, Naga, bunte Himmel|Dharma, nagas, bright skies",
        0xFFE0A040.toInt(), 0xFFFFE080.toInt(), "Soma|Soma", FactionSystem.MOOD, "Dharma|Dharma", "Mantren|Mantras",
        HandStyle.CARRY, "#hot",
    ),
    VIETNAM(
        "Der Lotusthron|The Lotus Throne", "Reis, Drachen, Mondlicht|Rice, dragons, moonlight",
        0xFF50B080.toInt(), 0xFFB0F0D0.toInt(), "Wasserreis|Water rice", FactionSystem.SILENCE, "Mondstille|Moon Silence", "Drachenlinien|Dragon Lines",
        HandStyle.GRIP, "#cool",
    ),
    SLAWEN(
        "Baba Jagas Gefolge|Baba Yaga's Retinue", "Wald, Sumpf, alte Bannworte|Forest, swamp, old banewords",
        0xFF7A6A50.toInt(), 0xFFC0A070.toInt(), "Waldpilze|Forest mushrooms", FactionSystem.SILENCE, "Waldesstille|Forest Silence", "Bannworte|Banewords",
        HandStyle.GRIP, "#cool",
    ),
    JAPAN(
        "Die Nachtparade|The Night Parade", "Ehre, Klingen, Kirschblüten|Honour, blades, blossoms",
        0xFFD06A80.toInt(), 0xFFFFC0D0.toInt(), "Reiskuchen|Rice cakes", FactionSystem.MOOD, "Ehre|Honour", "Schwertkunst|Sword Craft",
        HandStyle.CARRY, "#hot",
    ),
    MAERCHEN(
        "Märchen|Fairy Tales", "Wunder, Wünsche, Pfefferkuchen|Wonders, wishes, gingerbread",
        0xFFE8A0C0.toInt(), 0xFFFFE0F0.toInt(), "Pfefferkuchen|Gingerbread", FactionSystem.MOOD, "Wunderglaube|Wonder Faith", "Märchenformel|Tale Formula",
        HandStyle.CARRY, "#hot",
    ),
    IRLAND(
        "Das Hügelvolk|The Hill Folk", "Klee, Hügel, zweideutige Gaben|Clover, hills, ambiguous gifts",
        0xFF60A850.toInt(), 0xFFC0F0A0.toInt(), "Kleeblätter|Clover", FactionSystem.MOOD, "Glück|Luck", "Knotenkunst|Knotwork",
    ),
    LOVECRAFT(
        "Lovecraft|Lovecraft", "Tiefe, Sterne, zu viele Augen|Depths, stars, too many eyes",
        0xFF6A7A90.toInt(), 0xFFB0C8E0.toInt(), "Tiefenpilze|Abyssal fungus", FactionSystem.SILENCE, "Sternenstille|Star Silence", "R'lyeh-Schrift|R'lyeh Script",
        HandStyle.GRIP, "#cool",
    ),
    GNOME(
        "Gnome|Gnomes", "Zahnräder, Neugier, kleine Knallkörper|Gears, curiosity, small explosions",
        0xFFC0A060.toInt(), 0xFFFFE0A0.toInt(), "Wurzelgemüse|Root vegetables", FactionSystem.MOOD, "Neugier|Curiosity", "Zahnradkunde|Gearlore",
    ),
    ZWERGE(
        "Zwerge|Dwarves", "Stein, Bier, Zunftstolz|Stone, ale, guild pride",
        0xFFB08050.toInt(), 0xFFFFD090.toInt(), "Zwieback|Hardtack", FactionSystem.MOOD, "Zunftstolz|Guild Pride", "Schmiedekunst|Smithcraft",
    ),
    DRACHEN(
        "Drachen|Dragons", "Schuppen, Hort, brennender Atem|Scales, hoards, burning breath",
        0xFFE07030.toInt(), 0xFFFFC060.toInt(), "Drachenfrüchte|Dragonfruit", FactionSystem.EMBER, "Drachenglut|Dragonfire", "Schuppenkunde|Scalelore",
        HandStyle.BRAND, "#hot",
    ),
    TIERMENSCHEN(
        "Tiermenschen|Beastfolk", "Rudel, Instinkt, schnelle Beine|Packs, instinct, quick legs",
        0xFFA08060.toInt(), 0xFFE0C090.toInt(), "Beeren|Berries", FactionSystem.MOOD, "Rudelgeist|Pack Spirit", "Wildnislauf|Wild Run",
    ),
    GREMLINS(
        "Gremlins|Gremlins", "Schrott, Funken, schlechte Witze|Scrap, sparks, bad jokes",
        0xFF90C040.toInt(), 0xFFE0FF80.toInt(), "Fungus-Fritten|Fungus fries", FactionSystem.EMBER, "Funkenflug|Sparkflight", "Schrauberei|Tinkering",
        HandStyle.BRAND, "#hot",
    ),
    GARGOYLE(
        "Gargoyle|Gargoyles", "Stein, Regen, ewiges Warten|Stone, rain, endless waiting",
        0xFF8A8A90.toInt(), 0xFFD0D0D8.toInt(), "Steinmoos|Stone moss", FactionSystem.SILENCE, "Steinstille|Stone Silence", "Steinmetzzeichen|Mason Marks",
        HandStyle.GRIP, "#cool",
    ),
    GOLEMS(
        "Golems|Golems", "Lehm, Runen, ein einzelner Befehl|Clay, runes, a single command",
        0xFFA08070.toInt(), 0xFFE0C0A0.toInt(), "Erzfladen|Ore cakes", FactionSystem.SILENCE, "Runenruhe|Rune Rest", "Formkunst|Form Craft",
        HandStyle.GRIP, "#cool",
    ),
    HUEHNER(
        "Hühner|Chickens", "Körner, Hackordnung, kein Respekt|Grain, pecking order, no respect",
        0xFFE0C060.toInt(), 0xFFFFF0A0.toInt(), "Körner|Grain", FactionSystem.MOOD, "Hackordnung|Pecking Order", "Kratzkunst|Scratch Craft",
        HandStyle.CARRY, "#hot",
    ),
    TAUBEN(
        "Tauben|Pigeons", "Krümel, Schwarm, ewige Stadt|Crumbs, flocks, the eternal city",
        0xFF9AA0B0.toInt(), 0xFFD0D8E8.toInt(), "Brotkrumen|Breadcrumbs", FactionSystem.MOOD, "Schwarmgeist|Flock Spirit", "Orientierung|Homing",
        HandStyle.CARRY, "#cool",
    ),
    LIEBESWESEN(
        "Der Rosenhof|The Rose Court", "Bachantinnen, Succubi, Sirenen|Bacchantes, succubi, sirens",
        0xFFD06090.toInt(), 0xFFFFB0D0.toInt(), "Nektar|Nectar", FactionSystem.EMBER, "Verlangen|Desire", "Sphärenklang|Spheresong",
        HandStyle.BRAND, "#purple",
    ),
    LATEINAMERIKA(
        "Die Jaguarsonne|The Jaguar Sun", "Jade, Jaguare, Blutzehnt|Jade, jaguars, blood tribute",
        0xFF2FA082.toInt(), 0xFF9FE8D0.toInt(), "Mais|Maize", FactionSystem.MOOD, "Blutzoll|Blood Tribute", "Kalenderkunde|Calendar Lore",
        HandStyle.GRIP, "#cool",
    ),
    BAYERN(
        "Der Alpenstammtisch|The Alpine Regulars", "Brezn, Grant, Wolpertinger|Pretzels, grumpiness, wolpertingers",
        0xFF5A8AD0.toInt(), 0xFFE6F0FF.toInt(), "Brezn|Pretzels", FactionSystem.MOOD, "Grant|Grumpiness", "Bierbraukunst|Brewing Lore",
        HandStyle.CARRY, "#cool",
    ),
    /** Verkehrte Welt: Hier halten die Tiere sich Menschen. */
    PFOTENREICH(
        "Das Pfotenreich|The Paw Realm", "Frauchen und Herrchen an der Leine|Owners on the leash",
        0xFFE0708A.toInt(), 0xFFFFD9A0.toInt(), "Leckerli|Treats", FactionSystem.MOOD, "Kuschelfaktor|Cuddle Factor", "Menschenschule|Human Obedience School",
    ),
    /** Ägypten als Behörde: Wer hier stirbt, bekommt erst einmal ein Formular. */
    AEGYPTEN(
        "Die Dynastie des Skarabäus|The Scarab Dynasty", "Sand, Stempel, sehr alte Akten|Sand, stamps, very old files",
        0xFFD8B050.toInt(), 0xFF5FD0D8.toInt(), "Datteln|Dates", FactionSystem.SILENCE, "Grabesruhe|Tomb Rest", "Hieroglyphen|Hieroglyphs",
        HandStyle.GRIP,
    ),
    /** Klein, nass, große Augen: Die Pfützlinge meinen es ernst, und genau das ist das Problem. */
    PFUETZLINGE(
        "Die Pfützlinge|The Puddlings", "Große Augen, kleine Speere, nasse Füße|Big eyes, tiny spears, wet feet",
        0xFF5FC8C0.toInt(), 0xFFFF9AA8.toInt(), "Wasserlinsen|Duckweed", FactionSystem.MOOD, "Geblubber|Burble", "Blubberkunde|Bubble Lore",
    );

    val label: String get() = bi(labelRaw)
    val motto: String get() = bi(mottoRaw)
    val food: String get() = bi(foodRaw)
    val system: String get() = bi(systemRaw)
    val techStrand: String get() = bi(techRaw)

    val hand: String get() = when (handStyle) {
        HandStyle.CARRY -> tr("Hand: tragen und antreiben", "Hand: carry and spur on")
        HandStyle.BRAND -> tr("Brandhand: entzündet Helden in der Nähe", "Brand hand: sets nearby heroes alight")
        HandStyle.GRIP -> tr("Grabriff: lässt Helden erstarren", "Grave grip: freezes heroes in place")
    }

    val systemInfo: String get() = when (systemKind) {
        FactionSystem.MOOD ->
            tr("Hingabe und Furcht tragen die Stimmung. Über 70 werden die Anhänger fanatisch, unter 30 unruhig.",
                "Devotion and fear make the mood. Above 70 the followers turn fanatical, below 30 restless.")
        FactionSystem.EMBER ->
            tr("Jeder gefallene Held schürt die Glut. Sie steigert den Schaden aller Kreaturen, verklingt aber langsam.",
                "Every fallen hero stokes the embers. They raise the damage of all creatures, but slowly fade.")
        FactionSystem.SILENCE ->
            tr("In Wellen wächst die Stille. Sie dämpft jede Heilung der Helden, auch die der Priesterin und Aldrics.",
                "The Silence grows during waves. It dampens every healing of the heroes, including the priestess and Aldric.")
    }
}

/** Die Nahrung wächst im eigenen Raum jeder Fraktion. */
fun foodRoomOf(f: Faction): RoomType = RoomType.entries.firstOrNull { it.faction == f } ?: RoomType.FARM

/** Die eigene Falle einer Fraktion (die vier Grundfallen bleiben für alle da). */
fun factionTrapOf(f: Faction): TrapType = TrapType.entries.firstOrNull { it.faction == f } ?: TrapType.SPIESS

/** Alle Fraktionen außer der eigenen: ihre Zahlen lassen sich über die Gesandtschaft kaufen. */
fun rivalFactions(f: Faction): List<Faction> = Faction.entries.filter { it != f }

/** Alle Einheiten, die zu einer Fraktion gehören (ohne Sonderfiguren wie den Überläufer). */
fun rosterOf(f: Faction): List<Body> = Body.entries.filter { it.roster && it.faction == f }

/** Werte-Schablone für die vielen Fraktions-Einheiten: Rolle und Stufe bestimmen die Zahlen. */
fun factionStats(role: Role, tier: Int, damage: DamageType, power: Float = 1f): UnitStats = when (role) {
    Role.FRONT -> UnitStats(
        hp = (55f + 28f * tier) * power, speed = 1.05f - 0.08f * tier, attack = (7f + 2.4f * tier) * power,
        damageType = damage, range = 1.1f, armor = if (tier >= 2) ArmorClass.SCHWER else ArmorClass.LEICHT, role = Role.FRONT,
    )
    Role.FERN -> UnitStats(
        hp = (34f + 8f * tier) * power, speed = 1.15f, attack = (6f + 2f * tier) * power, damageType = damage,
        range = 3.2f + 0.4f * tier, armor = ArmorClass.LEICHT, role = Role.FERN, cooldown = 1.4f,
    )
    Role.STUETZE -> UnitStats(
        hp = (46f + 8f * tier) * power, speed = 0.95f, attack = 4f + tier, damageType = damage,
        range = 2.5f, armor = ArmorClass.GEIST, role = Role.STUETZE, cooldown = 1.5f,
    )
    Role.BELAGERER -> UnitStats(
        hp = 68f * power, speed = 0.55f, attack = (14f + 2f * tier) * power, damageType = damage,
        range = 4.8f, armor = ArmorClass.SCHWER, role = Role.BELAGERER, cooldown = 2.5f,
    )
}

/** Kurztext einer Einheit nach ihrer Rolle (für die vielen Fraktions-Einheiten). */
fun unitInfo(role: Role): String = when (role) {
    Role.FRONT -> "Frontkämpfer|Frontliner"
    Role.FERN -> "Fernkämpfer|Ranged"
    Role.STUETZE -> "Unterstützer, heilt|Support, heals"
    Role.BELAGERER -> "Belagerer, Flächenschaden|Besieger, area damage"
}

// =====================================================================
// Verbesserungen: drei Stufen je Einheit
// =====================================================================

/**
 * Eine Stufe einer Einheit-Verbesserung. Sie gilt für alle Kreaturen dieses Körpers –
 * auch für die, die erst später schlüpfen.
 */
class UnitUpgrade(
    val body: Body, val stage: Int, private val labelRaw: String,
    val basalt: Int = 0, val gold: Int = 0, val essence: Int = 0,
    val hp: Float = 0f, val damage: Float = 0f, val speed: Float = 0f, val rangeAdd: Float = 0f,
) {
    /** „{}“ im Namen wird durch den Einheitennamen ersetzt. */
    val label: String get() = bi(labelRaw).replace("{}", body.label)
    val id: String get() = "${body.name}:$stage"

    val info: String get() = buildList {
        if (hp > 0f) add(tr("+${(hp * 100).toInt()} % Leben", "+${(hp * 100).toInt()} % health"))
        if (damage > 0f) add(tr("+${(damage * 100).toInt()} % Schaden", "+${(damage * 100).toInt()} % damage"))
        if (speed > 0f) add(tr("+${(speed * 100).toInt()} % Tempo", "+${(speed * 100).toInt()} % speed"))
        if (rangeAdd > 0f) add(tr("+${rangeAdd} Reichweite", "+${rangeAdd} range"))
    }.joinToString(tr(" und ", " and ")) + tr(" für alle ${body.label}", " for every ${body.label}")
}

object UnitUpgrades {
    /** Eigene Namen für die ersten Fraktionen; alle anderen nutzen die drei Stufen mit ihrem Einheitennamen. */
    private val names: Map<Body, Triple<String, String, String>> = mapOf(
        Body.ROTZAHN to Triple("Zuchtgrube|Breeding Pit", "Eisenkiefer|Iron Jaw", "Blutnarben|Blood Scars"),
        Body.MOOSSPAEHER to Triple("Schnelle Beine|Quick Legs", "Giftpfeile|Poison Arrows", "Schattenblick|Shadow Sight"),
        Body.SCHLACKENHAND to Triple("Dicke Haut|Thick Hide", "Heilende Hände|Healing Hands", "Dreifachsalbe|Triple Salve"),
        Body.GRUBENHUND to Triple("Wolfszucht|Wolf Breeding", "Reißzähne|Fangs", "Rudellauf|Pack Run"),
        Body.NEBELWERFER to Triple("Nebelsäcke|Mist Sacks", "Giftnebel|Poison Mist", "Weitwurf|Long Throw"),
        Body.KETTENBRECHER to Triple("Brecherrücken|Breaker Back", "Kettenschwung|Chain Swing", "Wandsturm|Wall Storm"),
        Body.SCHLEUDER to Triple("Starke Sehne|Strong Sinew", "Schwere Steine|Heavy Stones", "Weitschuss|Long Shot"),
        Body.GLUTLING to Triple("Glutkern|Ember Core", "Zunderhaut|Tinder Hide", "Funkenschritt|Spark Step"),
        Body.ASCHEWERFER to Triple("Aschensäcke|Ash Sacks", "Brandpfeile|Burning Arrows", "Feuersturm|Firestorm"),
        Body.FUNKENPRIESTER to Triple("Ritualnarben|Ritual Scars", "Funkensegen|Spark Blessing", "Glutkreis|Ember Circle"),
        Body.SCHLACKENKOLOSS to Triple("Schlackenpanzer|Slag Armour", "Schmelzfaust|Molten Fist", "Vulkanherz|Volcano Heart"),
        Body.RAUCHWIND to Triple("Windschritt|Wind Step", "Rauchklingen|Smoke Blades", "Irrlicht|Will-o'-Wisp"),
        Body.BRANDSTIFTER to Triple("Brandsalbe|Burn Salve", "Zündfunken|Kindling", "Feuersbrunst|Conflagration"),
        Body.GLUTMOERSER to Triple("Dickes Rohr|Thick Barrel", "Glutbomben|Ember Bombs", "Breite Streuung|Wide Spread"),
        Body.GRABSPINNE to Triple("Spinnenpanzer|Spider Armour", "Giftbiss|Venom Bite", "Netzläufer|Web Runner"),
        Body.SCHATTENRUFER to Triple("Schattenmantel|Shadow Cloak", "Flüsterpfeile|Whisper Arrows", "Nachtruf|Night Call"),
        Body.KNOCHENBOGEN to Triple("Seidensehne|Silk Sinew", "Gebeinte Pfeile|Bone Arrows", "Seelenblick|Soul Sight"),
        Body.SEELENHUETER to Triple("Geweihte Knochen|Blessed Bones", "Seelentrost|Soul Comfort", "Grabesruhe|Grave Calm"),
        Body.LEICHENHUENE to Triple("Massenbett|Mass Grave", "Grabhügel|Burial Mound", "Leichensturm|Corpse Storm"),
        Body.KATAKOMBENSCHLEUDER to Triple("Starke Spindel|Strong Spindle", "Knochensplitter|Bone Shards", "Weite Gruft|Far Crypt"),
        Body.GRUFTWaechter to Triple("Gruftplatten|Crypt Plates", "Knochenfaust|Bone Fist", "Totenwache|Death Watch"),
        Body.LAT_NAHUAL to Triple("Jaguarfell|Jaguar Pelt", "Klauenkult|Claw Cult", "Nachtsprung|Night Leap"),
        Body.LAT_CHUPACABRA to Triple("Dornenrücken|Thorn Back", "Blutzunge|Blood Tongue", "Durstschrei|Thirst Cry"),
        Body.LAT_CURANDERA to Triple("Kräuterbeutel|Herb Pouch", "Reinigung|Cleansing", "Mondsegen|Moon Blessing"),
        Body.LAT_SIHUANABA to Triple("Langes Haar|Long Hair", "Lockruf|Luring Call", "Nachtwanderung|Night Walk"),
        Body.LAT_ALEBRIJE to Triple("Bunte Schuppen|Painted Scales", "Hörnertanz|Horn Dance", "Traumtrab|Dream Trot"),
        Body.LAT_CIPACTLI to Triple("Urschuppen|Primordial Scales", "Allesmaul|All-Devouring Maw", "Flutatem|Flood Breath"),
        Body.LAT_CAMAZOTZ to Triple("Höhlenflügel|Cave Wings", "Blutschrei|Blood Shriek", "Finsternissturz|Eclipse Dive"),
        Body.BAY_WOLPERTINGER to Triple("Geweihtrieb|Antler Drive", "Hasenzähne|Hare Teeth", "Rammstoß|Ram Charge"),
        Body.BAY_ALP to Triple("Schlafdruck|Sleep Pressure", "Nachtmahr|Nightmare", "Bettzipfel|Blanket Edge"),
        Body.BAY_MOOSMANDL to Triple("Moosbart|Moss Beard", "Wurzeltrunk|Root Drink", "Almpflaster|Alp Plaster"),
        Body.BAY_TATZELWURM to Triple("Fellschuppen|Fur Scales", "Krallenlauf|Claw Run", "Bergrutsch|Mountain Slide"),
        Body.BAY_HABERGEISS to Triple("Ziegenblick|Goat Gaze", "Hexenschuss|Hex Shot", "Bocksprung|Buck Leap"),
        Body.BAY_PERCHT to Triple("Rauhnacht|Rough Night", "Krampuskette|Krampus Chain", "Wintersturm|Winter Storm"),
        Body.BAY_WASSERMANN to Triple("Tiefenwasser|Deep Water", "Schluckstrudel|Swallow Whirl", "Flutsturz|Flood Fall"),
        Body.PFOT_DACKEL to Triple("Kurze Beine|Short Legs", "Langer Atem|Long Wind", "Postbotenjagd|Postman Hunt"),
        Body.PFOT_KATZE to Triple("Fensterbrett|Windowsill", "Vasensammlung|Vase Collection", "Um vier Uhr früh|Four in the Morning"),
        Body.PFOT_MOPS to Triple("Halskrause|Cone of Shame", "Bitteres Pulver|Bitter Powder", "Ganz tapfer gewesen|Such a Brave Boy"),
        Body.PFOT_MENSCH to Triple("Sitz|Sit", "Platz|Down", "Fass|Fetch"),
        Body.PFOT_HAMSTER to Triple("Volle Backen|Full Cheeks", "Laufrad|Running Wheel", "Nachtaktiv|Nocturnal"),
        Body.PFOT_DOGGE to Triple("Schleifchen|Little Bow", "Sofarecht|Sofa Rights", "Lobkrause der Macht|Collar of Power"),
        Body.PFOT_STOECKCHEN to Triple("Größerer Stock|Bigger Stick", "Noch größerer Stock|Even Bigger Stick", "Das ist ein Baum|That Is a Tree"),
        Body.AEGY_MUMIE to Triple("Frische Binden|Fresh Wraps", "Doppelter Knoten|Double Knot", "Erbkrankheit Rache|Hereditary Vengeance"),
        Body.AEGY_SKARABAEUS to Triple("Größere Kugel|Bigger Ball", "Glänzende Panzer|Shiny Shells", "Sie wissen den Weg|They Know the Way"),
        Body.AEGY_SCHREIBER to Triple("Spitze Feder|Sharp Quill", "Dreifache Ausfertigung|In Triplicate", "Abgelehnt|Denied"),
        Body.AEGY_ANUBIS to Triple("Kaltes Näschen|Cold Nose", "Herz gegen Feder|Heart Versus Feather", "Zu schwer befunden|Found Too Heavy"),
        Body.AEGY_BASTET to Triple("Samtpfoten|Velvet Paws", "Sieben Leben|Seven Lives", "Vom Tisch gestoßen|Pushed off the Table"),
        Body.AEGY_SPHINX to Triple("Schwere Fragen|Hard Questions", "Neue Nase|New Nose", "Falsche Antwort|Wrong Answer"),
        Body.AEGY_OBELISK to Triple("Spitzer Stein|Pointier Stone", "Längere Inschrift|Longer Inscription", "Zustellung mit Nachdruck|Forceful Delivery"),
        Body.PFUE_KAULQUAPPE to Triple("Mutiger Topf|Braver Pot", "Zwei Beinchen|Two Little Legs", "Fast ein Frosch|Almost a Frog"),
        Body.PFUE_SPUCKLING to Triple("Tief Luft holen|Deep Breath", "Dicke Backen|Fat Cheeks", "Direkt ins Auge|Right in the Eye"),
        Body.PFUE_AXOLOTL to Triple("Pusten hilft|Blow on It", "Buntes Pflaster|Colourful Plaster", "Wächst wieder nach|It Grows Back"),
        Body.PFUE_MANTEL to Triple("Tiefe Stimme|Deep Voice", "Angeklebter Bart|Glued-on Beard", "Ganz normaler Erwachsener|Perfectly Normal Adult"),
        Body.PFUE_SEIFE to Triple("Mehr Schaum|More Foam", "Platzt laut|Pops Loudly", "Kernseife|Curd Soap"),
        Body.PFUE_MUTTER to Triple("Wer war das?|Who Did This?", "Hausschuh|Slipper", "Ich zähle bis drei|I'm Counting to Three"),
        Body.PFUE_EIMER to Triple("Voller Eimer|Full Bucket", "Eiswasser|Ice Water", "Der Eimer selbst|The Bucket Itself"),
    )

    private val generic = Triple("Zucht: {}|Breeding: {}", "Waffen: {}|Weapons: {}", "Elite: {}|Elite: {}")

    private val cache = HashMap<Body, List<UnitUpgrade>>()

    fun of(body: Body): List<UnitUpgrade> = cache.getOrPut(body) {
        val (a, b, c) = names[body] ?: generic
        listOf(
            UnitUpgrade(body, 1, a, basalt = 40, gold = 40, hp = 0.15f),
            UnitUpgrade(body, 2, b, basalt = 60, gold = 80, damage = 0.20f),
            UnitUpgrade(body, 3, c, gold = 120, essence = 30, speed = 0.10f, rangeAdd = 0.5f),
        )
    }

    fun all(): List<UnitUpgrade> = Body.entries.filter { it.roster }.flatMap { of(it) }

    fun byId(id: String): UnitUpgrade? {
        val body = runCatching { Body.valueOf(id.substringBefore(':')) }.getOrNull() ?: return null
        val stage = id.substringAfter(':', "").toIntOrNull() ?: return null
        return of(body).firstOrNull { it.stage == stage }
    }

    /** Höchste gekaufte Stufe einer Einheit (0 = keine). */
    fun level(owned: Set<String>, body: Body): Int = of(body).count { it.id in owned }
}

// =====================================================================
// Diplomatie: Zahlen fremder Fraktionen
// =====================================================================

private fun pct(v: Float) = (if (v > 0f) "+" else "") + (v * 100).toInt() + " %"

/** Beschreibt einen Modifikator in Worten (für die Diplomatie-Karten). */
fun describeMods(m: Mods): String = buildList {
    if (m.food != 0f) add(tr("Nahrung ${pct(m.food)}", "food ${pct(m.food)}"))
    if (m.gold != 0f) add(tr("Gold ${pct(m.gold)}", "gold ${pct(m.gold)}"))
    if (m.essence != 0f) add(tr("Essenz ${pct(m.essence)}", "essence ${pct(m.essence)}"))
    if (m.dig != 0f) add(tr("Graben ${pct(m.dig)}", "digging ${pct(m.dig)}"))
    if (m.work != 0f) add(tr("Arbeit ${pct(m.work)}", "work ${pct(m.work)}"))
    if (m.creatureDamage != 0f) add(tr("Kreaturenschaden ${pct(m.creatureDamage)}", "creature damage ${pct(m.creatureDamage)}"))
    if (m.research != 0f) add(tr("Forschung ${pct(m.research)}", "research ${pct(m.research)}"))
    if (m.heroHeal != 0f) add(tr("Heldenheilung ${pct(m.heroHeal)}", "hero healing ${pct(m.heroHeal)}"))
    if (m.fear != 0f) add(tr("Furcht ${pct(m.fear)}", "fear ${pct(m.fear)}"))
    if (m.expedition != 0f) add(tr("Expeditionen ${pct(m.expedition)}", "expeditions ${pct(m.expedition)}"))
    if (m.binding != 0) add(tr("Bindung +${m.binding}", "binding +${m.binding}"))
    if (m.followerCap != 0) add(tr("Anhängerplätze ${m.followerCap}", "follower slots ${m.followerCap}"))
}.ifEmpty { listOf(tr("kleine Vorteile", "small benefits")) }.joinToString(", ")

/** Ein Technologie-Angebot einer fremden Fraktion. Es kostet Gold und Essenz und wirkt dauerhaft. */
class ForeignPact(
    val key: String, val faction: Faction, private val labelRaw: String,
    val gold: Int, val essence: Int, val mods: Mods,
) {
    val label: String get() = bi(labelRaw).replace("{}", faction.label)
    val info: String get() = describeMods(mods)
}

object Diplomacy {
    private val trio = setOf(Faction.BUND, Faction.ASCHE, Faction.GRAB)

    val offers: List<ForeignPact> = listOf(
        ForeignPact("bund_korn", Faction.BUND, "Pilzzucht abkaufen|Buy mushroom cultivation", 120, 10, Mods(food = 0.15f)),
        ForeignPact("bund_hacke", Faction.BUND, "Grabtechnik abkaufen|Buy digging technique", 140, 10, Mods(dig = 0.15f)),
        ForeignPact("asche_glut", Faction.ASCHE, "Glutformel abkaufen|Buy the ember formula", 160, 20, Mods(creatureDamage = 0.12f)),
        ForeignPact("asche_essenz", Faction.ASCHE, "Essenzbrenner abkaufen|Buy an essence burner", 140, 0, Mods(essence = 0.2f)),
        ForeignPact("grab_stille", Faction.GRAB, "Gesang der Stille abkaufen|Buy the song of silence", 150, 20, Mods(heroHeal = -0.2f)),
        ForeignPact("grab_schrift", Faction.GRAB, "Grabschriften abkaufen|Buy grave inscriptions", 130, 15, Mods(research = 0.25f)),
    )

    /** Je eine Handelsware für die vielen kleineren Fraktionen (Reihenfolge wechselt die Vorteile). */
    private val bonusCycle = listOf(
        Mods(food = 0.15f), Mods(gold = 0.15f), Mods(dig = 0.15f), Mods(creatureDamage = 0.12f),
        Mods(research = 0.25f), Mods(essence = 0.2f), Mods(work = 0.1f), Mods(heroHeal = -0.15f),
        Mods(expedition = 0.12f), Mods(fear = 0.08f), Mods(binding = 1), Mods(followerCap = 3),
    )

    private val generated: List<ForeignPact> by lazy {
        Faction.entries.filter { it !in trio }.mapIndexed { i, f ->
            val mods = bonusCycle[i % bonusCycle.size]
            ForeignPact("auto_${f.name}", f, "Fremde Technologie: {}|Foreign technology: {}", 120 + (i % 4) * 20, 10 + (i % 3) * 5, mods)
        }
    }

    fun offersFor(f: Faction): List<ForeignPact> = (offers + generated).filter { it.faction != f }
    fun byKey(key: String): ForeignPact? = (offers + generated).firstOrNull { it.key == key }
}
