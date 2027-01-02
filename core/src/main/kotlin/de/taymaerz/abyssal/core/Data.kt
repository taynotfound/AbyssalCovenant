package de.taymaerz.abyssal.core

/**
 * Alle Spielwerte an einer Stelle ("Daten statt Code").
 * Die Zahlen sind Startwerte aus dem Konzept und werden beim Testen angepasst.
 */

/**
 * Zehn Schadensarten. Jede trifft Leicht, Schwer und Geist verschieden hart ([DamageTable]) und die neuen haben
 * eine eigene Nebenwirkung, wenn eine Kreatur damit zuschlägt (siehe [Game.sideEffect]).
 */
enum class DamageType(private val labelRaw: String, val color: Int, private val infoRaw: String) {
    HIEB("Hieb|Slash", 0xFFFFFFFF.toInt(), "Gut gegen leichte Rüstung.|Good against light armour."),
    FEUER("Feuer|Fire", 0xFFFF8030.toInt(), "Bricht schwere Rüstung.|Breaks heavy armour."),
    DUNKEL("Dunkel|Dark", 0xFFB060FF.toInt(), "Trifft Geister.|Strikes spirits."),
    STICH("Stich|Pierce", 0xFFE0D8B0.toInt(), "Findet Lücken: ein Teil geht durch jede Rüstung.|Finds the gaps: some of it gets through any armour."),
    WUCHT("Wucht|Blunt", 0xFFD0A070.toInt(), "Zerbeult Schwere; jeder achte Schlag betäubt kurz.|Dents the heavy; every eighth blow stuns briefly."),
    FROST("Frost|Frost", 0xFF80D8FF.toInt(), "Bremst das Ziel.|Slows the target."),
    GIFT("Gift|Poison", 0xFF80E040.toInt(), "Wirkt vier Sekunden nach.|Keeps working for four seconds."),
    BLITZ("Blitz|Lightning", 0xFFFFF060.toInt(), "Springt auf einen Nachbarn über.|Leaps to one neighbour."),
    HEILIG("Heilig|Holy", 0xFFFFE8A0.toInt(), "Brennt Untote, Dämonen und Geister.|Burns undead, demons and spirits."),
    SCHALL("Schall|Sonic", 0xFFFF90D0.toInt(), "Ignoriert Rüstung und verwirrt manchmal.|Ignores armour and sometimes confuses.");

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}
enum class ArmorClass(private val labelRaw: String) { LEICHT("Leicht|Light"), SCHWER("Schwer|Heavy"), GEIST("Geist|Spirit");
    val label: String get() = bi(labelRaw)
}

object DamageTable {
    private val table = mapOf(
        DamageType.HIEB to floatArrayOf(1.25f, 0.75f, 0.5f),
        DamageType.FEUER to floatArrayOf(1.0f, 1.25f, 0.75f),
        DamageType.DUNKEL to floatArrayOf(0.75f, 1.0f, 1.5f),
        DamageType.STICH to floatArrayOf(1.05f, 0.9f, 0.7f),
        DamageType.WUCHT to floatArrayOf(0.8f, 1.15f, 0.5f),
        DamageType.FROST to floatArrayOf(1.05f, 0.85f, 0.95f),
        DamageType.GIFT to floatArrayOf(1.1f, 0.7f, 0.4f),
        DamageType.BLITZ to floatArrayOf(0.85f, 1.05f, 0.8f),
        DamageType.HEILIG to floatArrayOf(0.9f, 0.85f, 1.4f),
        DamageType.SCHALL to floatArrayOf(0.9f, 0.9f, 0.9f),
    )
    fun factor(type: DamageType, armor: ArmorClass): Float = table.getValue(type)[armor.ordinal]
}

/** GOLD und CRYSTAL sind Adern im Fels: langsamer zu graben, dafür mit Beute. */
/**
 * NEUTRUM: neutraler Grund im Modus „Multiplayer PvP“ – weder abbaubar noch bebaubar.
 * TREPPE: im PvP neben jedem Herzstein; aus ihr steigen die Wellen (bei Spielern) bzw. die Trupps (beim NPC).
 */
enum class Tile { HARD, ROCK, FLOOR, GATE, HEART, GOLD, CRYSTAL, NEUTRUM, TREPPE,
    /** Tiefes Wasser eines Höhlensees: weder begehbar noch grabbar. */
    WASSER,
    /** Grenzgestein im Niemandsland: weder zu graben noch zu durchschreiten. */
    GRENZE,
    /** Eine Brücke über tiefes Wasser: begehbar, Straßen dürfen darauf. */
    BRUECKE,
    /** Zu einem Drittel ausgehöhlter Fels: nicht begehbar, trägt aber eine Wandfalle (siehe [Terrain]). */
    NISCHE }

/** Was ein Wehrbau tut: Mauer, Torhaus, Speerschleuder, Steinwerfer, Graben, Pechkessel, Feuerbecken. */
enum class Engine { WALL, GATEHOUSE, BALLISTA, CATAPULT, MOAT, PITCH, BRAZIER }

/** Fels, den Wichtel graben können (auch Adern). */
val Tile.diggable: Boolean get() = this == Tile.ROCK || this == Tile.GOLD || this == Tile.CRYSTAL || this == Tile.NISCHE

/**
 * Der Forschungsbaum: sieben Äste über sechs Ären. Die ersten drei Ären stehen sofort offen,
 * die tieferen erst, wenn genug Wellen geschlagen sind (Siegel der Tiefe). Der Ast „Strang“
 * gehört zum System der eigenen Fraktion (Stimmung, Glut oder Stille).
 */
enum class Tech(
    private val labelRaw: String, private val eraRaw: String, private val branchRaw: String, val requires: Tech?, val cost: Int, private val effectRaw: String,
    /** Zweite Voraussetzung (Querverbindung zwischen Ästen). */
    val requires2: Tech? = null,
    /** Nur für Fraktionen mit diesem System (null = alle). */
    val system: FactionSystem? = null,
    /** Dauerhafte Wirkung, sobald erforscht. */
    val mods: Mods = Mods(),
) {
    // ---------- Grabung ----------
    SPITZHACKE("Spitzhackenschliff|Honed Picks", E1, DIG, null, 20, "Graben 25 % schneller|Digging 25 % faster"),
    KERZENWACHS("Kerzenwachs|Candle Wax", E1, CULT, null, 20, "Tempel liefert mehr Essenz|Temples yield more essence"),
    ERSTE_BINDUNG("Erste Bindung|First Binding", E1, FUSE, null, 20, "Aspekte Klauen und Hornschädel|Aspects Claws and Horn Skull"),
    FALLENBAU("Fallenbau|Trapcraft", E1, WAR, null, 20, "Spießgrube, Funkenfeld|Spike Pit, Spark Field"),
    STOLLENBAU("Stollenbau|Tunnelling", E2, DIG, SPITZHACKE, 40, "Siedlungsstufe Halle (Tempel, Fusionsaltar)|Settlement tier Hall (Temple, Fusion Altar)"),
    GESANGSKUNST("Gesangskunst|Chanting", E2, CULT, KERZENWACHS, 40, "Gesangshalle, Zehnt +10 %|Chant Hall, tithe +10 %"),
    ZWEITE_BINDUNG("Zweite Bindung|Second Binding", E2, FUSE, ERSTE_BINDUNG, 40, "Bindung +2, Flammenmaul, Kettenfäuste|Binding +2, Flame Maw, Chain Fists"),
    NEBELKUNDE("Nebelkunde|Mistlore", E2, WAR, FALLENBAU, 40, "Nebelkammer, Zauber Schattenschleier|Mist Chamber, spell Shadow Veil"),
    TIEFENADER("Tiefenader|Deep Vein", E3, DIG, STOLLENBAU, 80, "Basalt +25 %"),
    MAHNMALE("Mahnmale|Monuments", E3, CULT, GESANGSKUNST, 80, "Abschreckungsbauten Stufe 2 (+50 %)|Fear buildings tier 2 (+50 %)"),
    DRITTE_BINDUNG("Dritte Bindung|Third Binding", E3, FUSE, ZWEITE_BINDUNG, 80, "Dritter Aspekt-Slot, Aschenschwingen, Glutpanzer|Third aspect slot, Ash Wings, Ember Plate"),
    WURZELBUND("Wurzelbund|Root Pact", E3, WAR, NEBELKUNDE, 80, "Zauber Wurzelsegen, Siedlungsstufe Zitadelle|Spell Root Blessing, settlement tier Citadel"),

    // ---------- Grabung, tiefer ----------
    KRISTALLSICHT("Kristallsicht|Crystal Sight", E2, DIG, SPITZHACKE, 40, "Gold +10 %|Gold +10 %", mods = Mods(gold = 0.1f)),
    STUETZBALKEN("Stützbalken|Shoring", E3, DIG, STOLLENBAU, 80, "Graben weitere 25 % schneller|Digging another 25 % faster", mods = Mods(dig = 0.25f)),
    ERZSCHMELZE("Erzschmelze|Ore Smelter", E4, DIG, TIEFENADER, 140, "Arbeit +10 %, Gold +10 %|Work +10 %, gold +10 %", mods = Mods(work = 0.1f, gold = 0.1f)),
    TIEFENBOHRER("Tiefenbohrer|Deep Borer", E5, DIG, STUETZBALKEN, 220, "Graben +50 %|Digging +50 %", requires2 = ERZSCHMELZE, mods = Mods(dig = 0.5f)),
    HERZ_DES_BERGES("Herz des Berges|Heart of the Mountain", E6, DIG, TIEFENBOHRER, 340, "Herzstein heilt 1,5/s außerhalb der Wellen, Mauern +25 %|Heartstone heals 1.5/s outside waves, walls +25 %", mods = Mods(heartRegen = 1.5f, wall = 0.25f)),

    // ---------- Kult, tiefer ----------
    OPFERGABE("Opfergabe|Offering", E2, CULT, KERZENWACHS, 40, "Essenz +20 %|Essence +20 %", mods = Mods(essence = 0.2f)),
    HEILIGE_SCHRIFT("Heilige Schrift|Holy Writ", E3, CULT, GESANGSKUNST, 80, "Forschung +15 %|Research +15 %", mods = Mods(research = 0.15f)),
    PROZESSION("Prozession|Procession", E4, CULT, MAHNMALE, 140, "Hingabe wächst schneller, Beliebtheit +2|Devotion grows faster, popularity +2", mods = Mods(devotion = 0.03f, popularity = 2f)),
    STIMME_DES_SCHLAEFERS("Stimme des Schläfers|Voice of the Sleeper", E5, CULT, HEILIGE_SCHRIFT, 220, "Essenz +30 %, Forschung +20 %|Essence +30 %, research +20 %", requires2 = PROZESSION, mods = Mods(essence = 0.3f, research = 0.2f)),
    ERWECKUNG("Erweckung|Rite of Waking", E6, CULT, STIMME_DES_SCHLAEFERS, 340, "Kreaturen +20 % Schaden, viel Hingabe|Creatures +20 % damage, much devotion", mods = Mods(creatureDamage = 0.2f, devotion = 0.05f)),

    // ---------- Fusion, tiefer ----------
    FLEISCHFORMEN("Fleischformen|Fleshshaping", E2, FUSE, ERSTE_BINDUNG, 40, "Fusion 15 % billiger|Fusion 15 % cheaper", mods = Mods(fusionCost = -0.15f)),
    LEBENSFUNKE("Lebensfunke|Spark of Life", E3, FUSE, FLEISCHFORMEN, 80, "Bindung +1, Fusion weitere 15 % billiger|Binding +1, fusion another 15 % cheaper", mods = Mods(binding = 1, fusionCost = -0.15f)),
    CHIMAERENKUNDE("Chimärenkunde|Chimerology", E4, FUSE, DRITTE_BINDUNG, 140, "Bindung +2, Kreaturen nehmen 10 % weniger Schaden|Binding +2, creatures take 10 % less damage", requires2 = LEBENSFUNKE, mods = Mods(binding = 2, creatureArmor = 0.1f)),
    UNGEBORENE("Die Ungeborenen|The Unborn", E5, FUSE, CHIMAERENKUNDE, 220, "Bindung +3, Kreaturen +15 % Schaden|Binding +3, creatures +15 % damage", mods = Mods(binding = 3, creatureDamage = 0.15f)),
    VOLLKOMMENE_FORM("Vollkommene Form|Perfect Form", E6, FUSE, UNGEBORENE, 340, "Kreaturen nehmen 20 % weniger Schaden und machen 15 % mehr|Creatures take 20 % less damage and deal 15 % more", mods = Mods(creatureArmor = 0.2f, creatureDamage = 0.15f)),

    // ---------- Krieg, tiefer ----------
    KLINGENDRILL("Klingendrill|Blade Drill", E2, WAR, FALLENBAU, 40, "Kreaturen +10 % Schaden|Creatures +10 % damage", mods = Mods(creatureDamage = 0.1f)),
    FELDZUGLEHRE("Feldzuglehre|Art of Campaigns", E3, WAR, KLINGENDRILL, 80, "Expeditionen +20 %, Feldzüge schlagen 20 % härter|Expeditions +20 %, campaigns strike 20 % harder", mods = Mods(expedition = 0.2f, raid = 0.2f)),
    KRIEGSTROMMELN("Kriegstrommeln|War Drums", E4, WAR, WURZELBUND, 140, "Kreaturen +15 % Schaden, Feldzüge +20 %|Creatures +15 % damage, campaigns +20 %", requires2 = FELDZUGLEHRE, mods = Mods(creatureDamage = 0.15f, raid = 0.2f)),
    SCHRECKENSHEER("Schreckensheer|Host of Dread", E5, WAR, KRIEGSTROMMELN, 220, "Furcht wächst, Kreaturen nehmen 10 % weniger Schaden|Fear grows, creatures take 10 % less damage", mods = Mods(fear = 0.04f, creatureArmor = 0.1f)),
    LETZTER_FELDZUG("Der letzte Feldzug|The Last Campaign", E6, WAR, SCHRECKENSHEER, 340, "Feldzüge +40 %, Kreaturen +20 % Schaden|Campaigns +40 %, creatures +20 % damage", mods = Mods(raid = 0.4f, creatureDamage = 0.2f)),

    // ---------- Wehr: Mauern, Tore, Geschütze ----------
    PFAHLBAU("Pfahlbau|Stakecraft", E1, WALL, null, 20, "Pfahlwerk (Wall), Pfahlgrube (Falle)|Stake Fence (wall), Stake Pit (trap)"),
    MAUERWERK("Mauerwerk|Masonry", E2, WALL, PFAHLBAU, 40, "Quadermauer, alle Mauern +15 %|Ashlar Wall, all walls +15 %", mods = Mods(wall = 0.15f)),
    GESCHUETZBAU("Geschützbau|Engines of War", E2, WALL, PFAHLBAU, 40, "Speerschleuder: weit, hart, ein Ziel|Bolt Thrower: long range, hard, one target"),
    TORBAU("Torbau|Gatecraft", E3, WALL, MAUERWERK, 80, "Fallgattertor: sehr zäh, Schießscharten|Portcullis Gate: very tough, arrow slits"),
    PECHSIEDEREI("Pechsiederei|Pitch Boiling", E3, WALL, GESCHUETZBAU, 80, "Pechkessel und Feuerbecken – das Becken entzündet Pech und Bolzen|Pitch Cauldron and Fire Basket – the basket ignites pitch and bolts"),
    WURFMASCHINEN("Wurfmaschinen|Throwing Engines", E4, WALL, GESCHUETZBAU, 140, "Steinwerfer: sehr weit, trifft Gruppen|Rock Hurler: very long range, hits groups", requires2 = MAUERWERK),
    GRABENBAU("Grabenbau|Moatworks", E4, WALL, TORBAU, 140, "Wassergraben: Helden waten und können dabei nicht schlagen|Moat: heroes wade and cannot strike while wading"),
    BOLLWERKSKUNST("Bollwerkskunst|Bastion Lore", E5, WALL, TORBAU, 220, "Mauern +40 %, Geschütze +20 %|Walls +40 %, engines +20 %", requires2 = WURFMASCHINEN, mods = Mods(wall = 0.4f, tower = 0.2f)),
    UNEINNEHMBAR("Uneinnehmbar|Impregnable", E6, WALL, BOLLWERKSKUNST, 340, "Geschütze +30 %, Fallen +30 %, Mauern +30 %|Engines +30 %, traps +30 %, walls +30 %", mods = Mods(tower = 0.3f, trap = 0.3f, wall = 0.3f)),

    // ---------- Volk: Beliebtheit ----------
    SPEISEKAMMER("Speisekammer|Larder", E1, FOLK, null, 20, "Nahrung +10 %, Ration „üppig“|Food +10 %, ration “lavish”", mods = Mods(food = 0.1f)),
    BRAUKUNST("Braukunst|Brewing", E2, FOLK, SPEISEKAMMER, 40, "Schenken versorgen doppelt so viele, Beliebtheit +1|Taverns serve twice as many, popularity +1", mods = Mods(popularity = 1f)),
    ZEHNTBUCH("Zehntbuch|Tithe Ledger", E2, FOLK, SPEISEKAMMER, 40, "Gold +10 %, Zehnt „grausam“|Gold +10 %, tithe “cruel”", mods = Mods(gold = 0.1f)),
    FESTTAGE("Festtage|Feast Days", E3, FOLK, BRAUKUNST, 80, "Beliebtheit +2, Anhänger +4|Popularity +2, followers +4", mods = Mods(popularity = 2f, followerCap = 4)),
    MARKTRECHT("Marktrecht|Market Charter", E4, FOLK, ZEHNTBUCH, 140, "Gold +15 %, Anhänger +6|Gold +15 %, followers +6", requires2 = FESTTAGE, mods = Mods(gold = 0.15f, followerCap = 6)),
    VOLKSHELDEN("Volkshelden|Folk Heroes", E5, FOLK, MARKTRECHT, 220, "Beliebtheit +3, Arbeit +10 %|Popularity +3, work +10 %", mods = Mods(popularity = 3f, work = 0.1f)),
    GOLDENES_ZEITALTER("Goldenes Zeitalter|Golden Age", E6, FOLK, VOLKSHELDEN, 340, "Beliebtheit +4, Gold +25 %, Anhänger +10|Popularity +4, gold +25 %, followers +10", mods = Mods(popularity = 4f, gold = 0.25f, followerCap = 10)),

    // ---------- Strang der eigenen Fraktion: Stimmung ----------
    GEMEINSCHAFTSMAHL("Gemeinschaftsmahl|Communal Feast", E2, STRAND, null, 40, "Nahrung +15 %, Beliebtheit +1|Food +15 %, popularity +1", system = FactionSystem.MOOD, mods = Mods(food = 0.15f, popularity = 1f)),
    PILZPREDIGT("Pilzpredigt|Mushroom Sermon", E3, STRAND, GEMEINSCHAFTSMAHL, 80, "Hingabe wächst schneller|Devotion grows faster", system = FactionSystem.MOOD, mods = Mods(devotion = 0.03f)),
    GROSSER_REIGEN("Großer Reigen|Great Round Dance", E4, STRAND, PILZPREDIGT, 140, "Arbeit +15 %|Work +15 %", system = FactionSystem.MOOD, mods = Mods(work = 0.15f)),
    HERZ_DER_GEMEINDE("Herz der Gemeinde|Heart of the Flock", E5, STRAND, GROSSER_REIGEN, 220, "Herzstein heilt 1/s, Kreaturen nehmen 10 % weniger Schaden|Heartstone heals 1/s, creatures take 10 % less damage", system = FactionSystem.MOOD, mods = Mods(heartRegen = 1f, creatureArmor = 0.1f)),
    // ---------- Strang: Glut ----------
    GLUTSCHUEREN("Glutschüren|Stoking", E2, STRAND, null, 40, "Kreaturen +10 % Schaden|Creatures +10 % damage", system = FactionSystem.EMBER, mods = Mods(creatureDamage = 0.1f)),
    BRANDSCHATZUNG("Brandschatzung|Fire Levy", E3, STRAND, GLUTSCHUEREN, 80, "Expeditionen +20 %, Feldzüge +15 %|Expeditions +20 %, campaigns +15 %", system = FactionSystem.EMBER, mods = Mods(expedition = 0.2f, raid = 0.15f)),
    FEUERTAUFE("Feuertaufe|Baptism of Fire", E4, STRAND, BRANDSCHATZUNG, 140, "Geschütze +25 %, Fallen +15 %|Engines +25 %, traps +15 %", system = FactionSystem.EMBER, mods = Mods(tower = 0.25f, trap = 0.15f)),
    WELTENBRAND("Weltenbrand|World Fire", E5, STRAND, FEUERTAUFE, 220, "Kreaturen +20 % Schaden, Feldzüge +20 %|Creatures +20 % damage, campaigns +20 %", system = FactionSystem.EMBER, mods = Mods(creatureDamage = 0.2f, raid = 0.2f)),
    // ---------- Strang: Stille ----------
    GRABESRUHE("Grabesruhe|Grave Rest", E2, STRAND, null, 40, "Furcht wächst schneller|Fear grows faster", system = FactionSystem.SILENCE, mods = Mods(fear = 0.03f)),
    KNOCHENWERK("Knochenwerk|Bonework", E3, STRAND, GRABESRUHE, 80, "Mauern +40 %|Walls +40 %", system = FactionSystem.SILENCE, mods = Mods(wall = 0.4f)),
    TOTENWACHE("Totenwache|Death Watch", E4, STRAND, KNOCHENWERK, 140, "Kreaturen nehmen 15 % weniger Schaden|Creatures take 15 % less damage", system = FactionSystem.SILENCE, mods = Mods(creatureArmor = 0.15f)),
    EWIGE_STILLE("Ewige Stille|Eternal Silence", E5, STRAND, TOTENWACHE, 220, "Helden heilen 30 % weniger, Fallen +20 %|Heroes heal 30 % less, traps +20 %", system = FactionSystem.SILENCE, mods = Mods(heroHeal = -0.3f, trap = 0.2f));

    val label: String get() = bi(labelRaw)
    val era: String get() = bi(eraRaw)
    val branch: String get() = bi(branchRaw)
    val effect: String get() = bi(effectRaw)
    /** 1–6: die Ära. Ab Ära 4 braucht es ein Siegel (geschlagene Wellen). */
    val tier: Int get() = ERAS.indexOf(eraRaw) + 1
    val branchIndex: Int get() = BRANCHES.indexOf(branchRaw)

    companion object {
        val ERAS = listOf(E1, E2, E3, E4, E5, E6)
        val BRANCHES = listOf(DIG, CULT, FUSE, WAR, WALL, FOLK, STRAND)
        val eraNames: List<String> get() = ERAS.map { bi(it) }
        val branchNames: List<String> get() = BRANCHES.map { bi(it) }
        /** Anteil der Wellen, die geschlagen sein müssen, damit eine Ära aufgeht. */
        fun sealShare(tier: Int): Float = when (tier) { 4 -> 0.25f; 5 -> 0.5f; 6 -> 0.75f; else -> 0f }
    }
}

private const val E1 = "Erwachen|Awakening"
private const val E2 = "Ausbau|Expansion"
private const val E3 = "Erhebung|Ascension"
private const val E4 = "Vertiefung|Deepening"
private const val E5 = "Herrschaft|Dominion"
private const val E6 = "Abgrund|Abyss"
private const val DIG = "Grabung|Digging"
private const val CULT = "Kult|Cult"
private const val FUSE = "Fusion|Fusion"
private const val WAR = "Krieg|War"
private const val WALL = "Wehr|Defence"
private const val FOLK = "Volk|People"
private const val STRAND = "Strang|Strand"

enum class RoomType(
    private val labelRaw: String, val color: Int, val icon: String,
    val basaltPerTile: Int, val goldPerTile: Int, val needsHall: Boolean, private val infoRaw: String,
    /** Nur diese Fraktion darf den Raum bauen (null = allen erlaubt). */
    val faction: Faction? = null,
) {
    BRUT("Brutkammer|Brood Chamber", 0xFF6FA83A.toInt(), "🥚", 5, 0, false, "Hier wächst dein Nachwuchs heran|Your offspring grows up here"),
    FARM("Pilzfarm|Mushroom Farm", 0xFF3FBF6F.toInt(), "🍄", 3, 0, false, "Erzeugt Nahrung|Produces food", Faction.BUND),
    SCHATZ("Schatzkammer|Treasury", 0xFFE0B030.toInt(), "💰", 4, 5, false, "Mehr Lagerplatz|More storage"),
    WERKSTATT("Werkstatt|Workshop", 0xFF9A8070.toInt(), "⚒", 6, 0, false, "Fallen bauen und reparieren|Build and repair traps"),
    TEMPEL("Tempel|Temple", 0xFFE8D040.toInt(), "🕯", 6, 10, true, "Essenz, Forschung, Hingabe|Essence, research, devotion"),
    ALTAR("Fusionsaltar|Fusion Altar", 0xFFE0602A.toInt(), "⛧", 8, 10, true, "Kreaturen-Fusion|Creature fusion"),
    /** Eigene Nahrung je Fraktion. */
    GLUTGARTEN("Glutgarten|Ember Garden", 0xFFE0701E.toInt(), "🔥", 3, 0, false, "Erzeugt Glutkristalle (Nahrung)|Produces ember crystals (food)", Faction.ASCHE),
    GRUFTMOOS("Gruftmoos|Crypt Moss", 0xFF6A8A6A.toInt(), "🍂", 3, 0, false, "Erzeugt Gruftmoos (Nahrung)|Produces crypt moss (food)", Faction.GRAB),
    GRABGARTEN("Grabgarten|Grave Garden", 0xFF7A8A7A.toInt(), "🍂", 3, 0, false, "Erzeugt Grabfrüchte (Nahrung)|Produces grave fruit (food)", Faction.UNTOTE),
    SCHWEFELBEET("Schwefelbeet|Sulfur Bed", 0xFFB04A20.toInt(), "🔥", 3, 0, false, "Erzeugt Schwefelkristalle (Nahrung)|Produces sulfur crystals (food)", Faction.DAEMONEN),
    WURZELGRUBE("Wurzelgrube|Root Pit", 0xFF8A9A3A.toInt(), "🌿", 3, 0, false, "Erzeugt Wurzelbrei (Nahrung)|Produces root mash (food)", Faction.ORKS),
    KORNFELD("Kornfeld|Wheat Field", 0xFFC8A060.toInt(), "🌾", 3, 0, false, "Erzeugt Getreide (Nahrung)|Produces grain (food)", Faction.MENSCHEN),
    STERNENHAIN("Sternenhain|Star Grove", 0xFF9AD8C0.toInt(), "✨", 3, 0, false, "Erzeugt Sternenfrüchte (Nahrung)|Produces starfruit (food)", Faction.ELFEN),
    FROSTBEET("Frostbeet|Frost Bed", 0xFF7AA0C0.toInt(), "❄", 3, 0, false, "Erzeugt Frostbeeren (Nahrung)|Produces frostberries (food)", Faction.NORDEN),
    SOMAHAIN("Somahain|Soma Grove", 0xFFE0A040.toInt(), "🪷", 3, 0, false, "Erzeugt Soma (Nahrung)|Produces soma (food)", Faction.INDIEN),
    REISTERRASSE("Reisterrasse|Rice Terrace", 0xFF50B080.toInt(), "🌾", 3, 0, false, "Erzeugt Wasserreis (Nahrung)|Produces water rice (food)", Faction.VIETNAM),
    WALDBEET("Waldbeet|Forest Bed", 0xFF7A6A50.toInt(), "🍄", 3, 0, false, "Erzeugt Waldpilze (Nahrung)|Produces forest mushrooms (food)", Faction.SLAWEN),
    REISFELD("Reisfeld|Rice Paddy", 0xFFD06A80.toInt(), "🍚", 3, 0, false, "Erzeugt Reiskuchen (Nahrung)|Produces rice cakes (food)", Faction.JAPAN),
    PFEFFERKUCHENHAUS("Pfefferkuchenhaus|Gingerbread House", 0xFFE8A0C0.toInt(), "🍪", 3, 0, false, "Erzeugt Pfefferkuchen (Nahrung)|Produces gingerbread (food)", Faction.MAERCHEN),
    KLEEANGER("Kleeanger|Clover Field", 0xFF60A850.toInt(), "☘", 3, 0, false, "Erzeugt Kleeblätter (Nahrung)|Produces clover (food)", Faction.IRLAND),
    TIEFENBEET("Tiefenbeet|Abyss Bed", 0xFF6A7A90.toInt(), "🐙", 3, 0, false, "Erzeugt Tiefenpilze (Nahrung)|Produces abyssal fungus (food)", Faction.LOVECRAFT),
    WURZELGARTEN("Wurzelgarten|Root Garden", 0xFFC0A060.toInt(), "🥕", 3, 0, false, "Erzeugt Wurzelgemüse (Nahrung)|Produces root vegetables (food)", Faction.GNOME),
    PILZKELLER("Pilzkeller|Mushroom Cellar", 0xFFB08050.toInt(), "🍺", 3, 0, false, "Erzeugt Zwieback (Nahrung)|Produces hardtack (food)", Faction.ZWERGE),
    GLUTNEST("Glutnest|Ember Nest", 0xFFE07030.toInt(), "🔥", 3, 0, false, "Erzeugt Drachenfrüchte (Nahrung)|Produces dragonfruit (food)", Faction.DRACHEN),
    BEERENGEHEGE("Beerengehege|Berry Pen", 0xFFA08060.toInt(), "🫐", 3, 0, false, "Erzeugt Beeren (Nahrung)|Produces berries (food)", Faction.TIERMENSCHEN),
    SCHROTTBEET("Schrottbeet|Scrap Bed", 0xFF90C040.toInt(), "⚙", 3, 0, false, "Erzeugt Fungus-Fritten (Nahrung)|Produces fungus fries (food)", Faction.GREMLINS),
    STEINMOOSBANK("Steinmoosbank|Stone Moss Bank", 0xFF8A8A90.toInt(), "🪨", 3, 0, false, "Erzeugt Steinmoos (Nahrung)|Produces stone moss (food)", Faction.GARGOYLE),
    LEHMGRUBE("Lehmgrube|Clay Pit", 0xFFA08070.toInt(), "🧱", 3, 0, false, "Erzeugt Erzfladen (Nahrung)|Produces ore cakes (food)", Faction.GOLEMS),
    KORNSTREU("Kornstreu|Grain Scatter", 0xFFE0C060.toInt(), "🌾", 3, 0, false, "Erzeugt Körner (Nahrung)|Produces grain (food)", Faction.HUEHNER),
    KRUEMELPLATZ("Krümelplatz|Crumb Square", 0xFF9AA0B0.toInt(), "🍞", 3, 0, false, "Erzeugt Brotkrumen (Nahrung)|Produces breadcrumbs (food)", Faction.TAUBEN),
    NEKTARGARTEN("Nektargarten|Nectar Garden", 0xFFD06090.toInt(), "🌸", 3, 0, false, "Erzeugt Nektar (Nahrung)|Produces nectar (food)", Faction.LIEBESWESEN),
    MAISFELD("Maisfeld|Maize Field", 0xFF2FA082.toInt(), "🌽", 3, 0, false, "Erzeugt Mais (Nahrung)|Produces maize (food)", Faction.LATEINAMERIKA),
    BREZNSTUBE("Breznstube|Pretzel Parlour", 0xFFC8A050.toInt(), "🥨", 3, 0, false, "Erzeugt Brezn (Nahrung)|Produces pretzels (food)", Faction.BAYERN),
    /** Brütet Reittiere des eigenen Volks (siehe [Mounts]). Am Ende, weil Spielstände die Reihenfolge speichern. */
    REITTIERHORT("Reittierhort|Mount Brood", 0xFFB8864A.toInt(), "🐎", 5, 4, false, "Brütet Reittiere, auf die Einheiten von selbst steigen|Breeds mounts that units ride by themselves"),
    LECKERLIKUECHE("Leckerliküche|Treat Kitchen", 0xFFE0A070.toInt(), "🦴", 3, 0, false, "Erzeugt Leckerli (Nahrung)|Produces treats (food)", Faction.PFOTENREICH),
    HEILGARTEN("Heilkräutergarten|Healing Herb Garden", 0xFF58B878.toInt(), "🌿", 4, 2, false, "Heilt Kreaturen im Umkreis von 3 Feldern, auch mitten im Kampf; Verwundete genesen bis zu doppelt so schnell|Heals creatures within 3 tiles, even mid-fight; the wounded recover up to twice as fast"),
    DATTELHAIN("Dattelhain|Date Grove", 0xFFD8B050.toInt(), "🌴", 3, 0, false, "Erzeugt Datteln (Nahrung)|Produces dates (food)", Faction.AEGYPTEN),
    LINSENTEICH("Linsenteich|Duckweed Pond", 0xFF5FC8C0.toInt(), "🐸", 3, 0, false, "Erzeugt Wasserlinsen (Nahrung)|Produces duckweed (food)", Faction.PFUETZLINGE);
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Raum wirkt erst ab 9 Feldern (entspricht 3 × 3). */
const val MIN_ROOM_TILES = 9

/**
 * Die Wirkung eines Verteidigungsbauwerks. Die ersten sechs nutzen die Bauten der Völker;
 * die übrigen gehören zu den Burganlagen (Mauern, Türme, Belagerungsgerät, Pech und Öl)
 * und zu den sagenhaften Verteidigungen (Zauberturm, Drachenhorst, Frost, Fluch, Blut).
 */
enum class DefenseKind {
    THORNS, TAR, HEAL, SHIELD, VOLLEY, DREAD,
    /** Siedendes Öl: verbrüht alle Helden dicht am Bau und setzt sie in Brand. */
    OIL,
    /** Steinschleuder, Tribok: wirft alle 3 s einen Stein mit Flächenschaden, trifft nicht im Nahbereich. */
    SIEGE,
    /** Balliste: schwerer Bolzen auf den nächsten Helden in großer Reichweite. */
    BOLT,
    /** Feuerballiste: brennender Bolzen. */
    FIREBOLT,
    /** Kampfhunde: beißen bis zu zwei Helden in der Nähe und bremsen sie. */
    HOUNDS,
    /** Torhaus, Fallgitter, Zugbrücke: hält Helden am Bau kurz fest. */
    GATE,
    /** Feuerkorb: entzündet verlangsamte Helden (in Pech, Graben, Schlamm) im Umkreis. */
    BRAZIER,
    /** Zauberturm: Blitz springt auf bis zu drei Helden über. */
    LIGHTNING,
    /** Frostturm: Kälte bremst und verletzt Helden im Umkreis. */
    FROST,
    /** Drachenhorst: Feueratem auf eine Heldengruppe. */
    BREATH,
    /** Hexenkessel: Fluch sperrt Heilung und zehrt an Helden im Umkreis. */
    CURSE,
    /** Blutturm: saugt dem nächsten Helden Leben aus und heilt damit Kreaturen. */
    DRAIN,
}

enum class BuildingType(
    private val labelRaw: String, val icon: String, val basalt: Int, val gold: Int,
    val devotion: Float, val fear: Float, val requires: Tech?, private val infoRaw: String,
    /** Nur diese Fraktion darf das Bauwerk errichten (null = für alle). */
    val faction: Faction? = null,
    /** Wirkung eines Verteidigungsbauwerks. */
    val defense: DefenseKind? = null,
    /** Stärke der Wirkung (1 = wie die Bauten der Völker). */
    val power: Float = 1f,
    /** Mauern, Tore und Geschütze (Wehr). */
    val engine: Engine? = null,
    /** Lebenspunkte des Bauwerks (Mauern halten viel aus). */
    val hp: Float = Balance.STRUCTURE_HP_BUILDING,
) {
    SCHENKE("Pilzschenke|Mushroom Tavern", "🍺", 30, 40, 0.06f, 0f, null, "+Hingabe, verbraucht Nahrung|+Devotion, uses food"),
    GESANG("Gesangshalle|Chant Hall", "🎶", 50, 0, 0.08f, 0f, Tech.GESANGSKUNST, "+Hingabe|+Devotion"),
    MAHNMAL("Mahnmal des Schläfers|Sleeper's Monument", "🗿", 40, 0, 0f, 0.06f, null, "+Furcht|+Fear"),
    WACHTURM("Schwarzer Wachturm|Black Watchtower", "🗼", 40, 30, 0f, 0.04f, null, "+Furcht, beschießt Helden|+Fear, shoots heroes"),
    BRUNNEN("Blutbrunnen|Blood Well", "⛲", 40, 40, 0.02f, 0.02f, Tech.KERZENWACHS, "+Essenz, heilt Kreaturen in der Nähe|+Essence, heals nearby creatures"),
    GLOCKE("Sturmglocke|Storm Bell", "🔔", 45, 25, 0f, 0.03f, Tech.FALLENBAU, "Läutet bei jeder Welle: Kreaturen im Blutrausch|Rings at every wave: creatures go berserk"),
    /** Gebäude schalten Einheiten frei: erst die Musterhalle, dann das Belagerungswerk. */
    MUSTERUNG("Musterhalle|Mustering Hall", "🛡", 60, 60, 0f, 0.02f, Tech.FALLENBAU, "Schaltet Einheiten der 2. Stufe frei|Unlocks tier-2 units"),
    BELAGERUNGSWERK("Belagerungswerk|Siege Works", "🏹", 80, 80, 0f, 0.03f, Tech.WURZELBUND, "Schaltet Belagerer der 3. Stufe frei|Unlocks tier-3 besiegers"),
    GESANDTSCHAFT("Gesandtschaft|Embassy", "🤝", 60, 90, 0.02f, 0f, Tech.GESANGSKUNST, "+Forschung, kauft Technologie fremder Fraktionen|+research, buys other factions' technology"),
    SCHREIBSTUBE("Schreibstube|Counting House", "📜", 45, 70, 0.01f, 0f, Tech.KERZENWACHS, "+Forschung und Gold: Wirtschaft beschleunigen|+research and gold: speeds up the economy"),
    KANZEL("Bekehrungskanzel|Conversion Pulpit", "🕯", 70, 90, 0.01f, 0.02f, Tech.GESANGSKUNST, "Wirbt Bekehrer an: Sie bekehren geschwächte Helden|Recruits converters: they turn weakened heroes",),

    // ---------- Eigene Verteidigung jeder Fraktion ----------
    SPORENHALLE("Sporenhalle|Spore Hall", "🌿", 55, 35, 0f, 0.02f, null, "Heilt Kreaturen im Umkreis|Heals creatures nearby", Faction.BUND, DefenseKind.HEAL),
    SCHLACKENWALL("Schlackenwall|Slag Wall", "🔥", 55, 35, 0f, 0.02f, null, "Verbrennt Helden, die zu nah kommen|Burns heroes that come too close", Faction.ASCHE, DefenseKind.THORNS),
    KNOCHENSCHREIN("Knochenschrein|Bone Shrine", "🦴", 55, 35, 0f, 0.02f, null, "Helden in der Nähe verlieren die Orientierung|Heroes nearby lose their bearings", Faction.GRAB, DefenseKind.DREAD),
    GRABWALL("Grabwall|Grave Wall", "⚰", 55, 35, 0f, 0.02f, null, "Knochensporne verletzen Helden im Umkreis|Bone spurs hurt heroes nearby", Faction.UNTOTE, DefenseKind.THORNS),
    PECHGRUBE("Pechgrube|Tar Pit", "🕳", 55, 35, 0f, 0.02f, null, "Zähes Pech bremst Helden aus|Thick tar slows heroes down", Faction.DAEMONEN, DefenseKind.TAR),
    BLUTPALISADE("Blutpalisade|Blood Palisade", "🪵", 55, 35, 0f, 0.02f, null, "Angespitzte Pfähle verletzen Helden|Sharpened stakes hurt heroes", Faction.ORKS, DefenseKind.THORNS),
    BOLLWERK("Bollwerk|Bulwark", "🛡", 55, 35, 0f, 0.02f, null, "Kreaturen im Umkreis nehmen 30 % weniger Schaden|Nearby creatures take 30 % less damage", Faction.MENSCHEN, DefenseKind.SHIELD),
    STERNENWALL("Sternenwall|Star Wall", "✨", 55, 35, 0f, 0.02f, null, "Sternenpfeile treffen den nächsten Helden|Star arrows strike the nearest hero", Faction.ELFEN, DefenseKind.VOLLEY),
    RUNENWALL("Runenwall|Rune Wall", "ᚱ", 55, 35, 0f, 0.02f, null, "Runen schirmen Kreaturen im Umkreis ab|Runes shield creatures nearby", Faction.NORDEN, DefenseKind.SHIELD),
    NAGASCHREIN("Naga-Schrein|Naga Shrine", "🐍", 55, 35, 0f, 0.02f, null, "Schlangensegen heilt Kreaturen|Serpent blessing heals creatures", Faction.INDIEN, DefenseKind.HEAL),
    BAMBUSWALL("Bambuswall|Bamboo Wall", "🎋", 55, 35, 0f, 0.02f, null, "Bambusspitzen verletzen Helden|Bamboo tips hurt heroes", Faction.VIETNAM, DefenseKind.THORNS),
    SUMPFWALL("Sumpfwall|Swamp Wall", "🌾", 55, 35, 0f, 0.02f, null, "Sumpf bremst Helden aus|Swamp slows heroes down", Faction.SLAWEN, DefenseKind.TAR),
    SCHREIN_DER_STILLE("Schrein der Stille|Shrine of Silence", "⛩", 55, 35, 0f, 0.02f, null, "Stille heilt Kreaturen im Umkreis|Silence heals creatures nearby", Faction.JAPAN, DefenseKind.HEAL),
    ZAUBERSPIEGEL("Zauberspiegel|Magic Mirror", "🪞", 55, 35, 0f, 0.02f, null, "Der Spiegel verwirrt Helden|The mirror confuses heroes", Faction.MAERCHEN, DefenseKind.DREAD),
    KLEEWALL("Kleewall|Clover Wall", "☘", 55, 35, 0f, 0.02f, null, "Kleeglück heilt Kreaturen|Clover luck heals creatures", Faction.IRLAND, DefenseKind.HEAL),
    WAHNSINNSTURM("Wahnsinnsturm|Tower of Madness", "🐙", 55, 35, 0f, 0.02f, null, "Der Turm raubt Helden den Verstand|The tower unhinges heroes", Faction.LOVECRAFT, DefenseKind.DREAD),
    ZAHNRADTURM("Zahnradturm|Cog Tower", "⚙", 55, 35, 0f, 0.02f, null, "Schleudert Zahnräder auf Helden|Hurls gears at heroes", Faction.GNOME, DefenseKind.VOLLEY),
    STEINWALL("Steinwall|Stone Wall", "🪨", 55, 35, 0f, 0.02f, null, "Mauerwerk schirmt Kreaturen ab|Masonry shields creatures", Faction.ZWERGE, DefenseKind.SHIELD),
    GLUTWALL("Glutwall|Ember Wall", "🔥", 55, 35, 0f, 0.02f, null, "Glut versengt Helden im Umkreis|Embers scorch heroes nearby", Faction.DRACHEN, DefenseKind.THORNS),
    SCHLAMMGRUBE("Schlammgrube|Mud Pit", "🫧", 55, 35, 0f, 0.02f, null, "Schlamm bremst Helden aus|Mud slows heroes down", Faction.TIERMENSCHEN, DefenseKind.TAR),
    BLITZABLEITER("Blitzableiter|Lightning Rod", "⚡", 55, 35, 0f, 0.02f, null, "Entlädt Funken auf den nächsten Helden|Discharges sparks at the nearest hero", Faction.GREMLINS, DefenseKind.VOLLEY),
    STEINWAECHTER("Steinwächter|Stone Sentinel", "🗿", 55, 35, 0f, 0.02f, null, "Der Wächter schirmt Kreaturen ab|The sentinel shields creatures", Faction.GARGOYLE, DefenseKind.SHIELD),
    LEHMWALL("Lehmwall|Clay Wall", "🧱", 55, 35, 0f, 0.02f, null, "Lehm schirmt Kreaturen ab|Clay shields creatures", Faction.GOLEMS, DefenseKind.SHIELD),
    FEDERNGATTER("Federngatter|Feather Gate", "🐓", 55, 35, 0f, 0.02f, null, "Gekrähe verwirrt Helden|Crowing confuses heroes", Faction.HUEHNER, DefenseKind.DREAD),
    SCHWARMTURM("Schwarmturm|Flock Tower", "🕊", 55, 35, 0f, 0.02f, null, "Flügelrauschen verwirrt Helden|Wingbeats confuse heroes", Faction.TAUBEN, DefenseKind.DREAD),
    SEHNSUCHTSTURM("Sehnsuchtsturm|Tower of Longing", "💗", 55, 35, 0f, 0.02f, null, "Sehnsucht verwirrt Helden|Longing confuses heroes", Faction.LIEBESWESEN, DefenseKind.DREAD),
    OBSIDIANSCHREIN("Obsidianschrein|Obsidian Shrine", "🗡", 55, 35, 0f, 0.02f, null, "Obsidiansplitter beschießen Helden|Obsidian shards shoot heroes", Faction.LATEINAMERIKA, DefenseKind.VOLLEY),
    MAIBAUM("Maibaum|Maypole", "🎋", 55, 35, 0f, 0.02f, null, "Der Maibaum dreht Helden den Kopf|The maypole turns heroes' heads", Faction.BAYERN, DefenseKind.DREAD),

    // ---------- Bauten für alle Fraktionen (Etappe 4) ----------
    WERFT("Werft|Shipyard", "⚓", 60, 60, 0f, 0f, null, "Am Wasser: baut Fischerboote, Handelsschiffe und Galeeren|By the water: builds fishing boats, merchant ships and galleys"),
    WASSERBRUT("Wasserbrutplatz|Water Hatchery", "🐟", 50, 40, 0f, 0f, null, "Am Wasser: hier schlüpfen Wassergeschöpfe|By the water: water creatures hatch here"),
    BRUECKE("Brücke|Bridge", "🌉", 30, 10, 0f, 0f, null, "Auf tiefem Wasser: macht es begehbar|On deep water: makes it walkable"),
    STRASSE("Straße|Road", "▦", 4, 0, 0f, 0f, null, "Auf Gang oder Brücke: eigene Einheiten +20 % Tempo, +5 % Verteidigung|On corridor or bridge: own units +20 % speed, +5 % defence"),
    MARKT("Markt|Market", "⚖", 50, 60, 0.01f, 0f, null, "Kauft und verkauft alle Rohstoffe|Buys and sells all resources"),
    TAVERNE("Taverne|Tavern", "🍻", 45, 50, 0.03f, 0f, null, "Verkauft Gerüchte: Fundorte, Feindesland, kommende Wellen|Sells rumours: sites, enemy land, coming waves"),
    SOELDNERGILDE("Söldnergilde|Mercenary Guild", "💰", 90, 150, 0f, 0.02f, null, "Söldner, Raubzüge, Helden zum Anheuern und Abwerben|Mercenaries, raids, heroes to hire and poach"),

    // ---------- Wehr: Mauern, Tore und Geschütze (für alle) ----------
    PFAHLWERK("Pfahlwerk|Stake Fence", "🪵", 12, 0, 0f, 0f, Tech.PFAHLBAU, "Billige Wand: Helden müssen sie erst einreißen|Cheap wall: heroes must tear it down first", engine = Engine.WALL, hp = 260f),
    QUADERMAUER("Quadermauer|Ashlar Wall", "🧱", 30, 10, 0f, 0.01f, Tech.MAUERWERK, "Schwere Steinmauer, hält lange stand|Heavy stone wall, holds for a long time", engine = Engine.WALL, hp = 650f),
    FALLGATTERTOR("Fallgattertor|Portcullis Gate", "🏯", 70, 40, 0f, 0.02f, Tech.TORBAU, "Sehr zäh; aus den Schießscharten fliegen Pfeile|Very tough; arrows fly from its slits", engine = Engine.GATEHOUSE, hp = 1000f),
    SPEERSCHLEUDER("Speerschleuder|Bolt Thrower", "🏹", 50, 40, 0f, 0.02f, Tech.GESCHUETZBAU, "Schießt weit und hart auf den stärksten Helden|Shoots far and hard at the strongest hero", engine = Engine.BALLISTA, hp = 160f),
    STEINWERFER("Steinwerfer|Rock Hurler", "🪨", 80, 60, 0f, 0.03f, Tech.WURFMASCHINEN, "Schleudert Felsen in Heldengruppen, betäubt kurz|Hurls rocks into groups of heroes, stuns briefly", engine = Engine.CATAPULT, hp = 160f),
    WASSERGRABEN("Wassergraben|Moat", "🌊", 15, 0, 0f, 0f, Tech.GRABENBAU, "Helden waten langsam hindurch und können dabei nicht schlagen|Heroes wade slowly through and cannot strike meanwhile", engine = Engine.MOAT, hp = 80f),
    PECHKESSEL("Pechkessel|Pitch Cauldron", "🫕", 40, 30, 0f, 0.02f, Tech.PECHSIEDEREI, "Gießt siedendes Pech auf Helden davor; mit Feuerbecken oder Feuerkorb brennt es|Pours boiling pitch on heroes in front; with a fire basket or brazier it burns", engine = Engine.PITCH, hp = 140f),
    FEUERBECKEN("Feuerbecken|Fire Basket", "🔥", 20, 10, 0.01f, 0f, Tech.PECHSIEDEREI, "Entzündet Pech, Bolzen und Pfeile in der Nähe|Ignites pitch, bolts and arrows nearby", engine = Engine.BRAZIER, hp = 100f),

    // ---------- Burganlagen: Mauern, Tore, Türme, Belagerungsgerät, Pech und Öl (für alle) ----------
    HOLZPALISADE("Holzpalisade|Wooden Palisade", "🪵", 20, 0, 0f, 0.01f, null, "Billiger Schutz: Kreaturen im Umkreis nehmen 18 % weniger Schaden|Cheap cover: nearby creatures take 18 % less damage", null, DefenseKind.SHIELD, 0.6f),
    ZINNENMAUER("Zinnenmauer|Crenellated Wall", "🧱", 45, 10, 0f, 0.02f, Tech.STOLLENBAU, "Kreaturen hinter den Zinnen nehmen 30 % weniger Schaden|Creatures behind the battlements take 30 % less damage", null, DefenseKind.SHIELD),
    TORHAUS("Torhaus|Gatehouse", "🏰", 60, 30, 0f, 0.03f, Tech.FALLENBAU, "Hält Helden am Tor alle 3 s kurz fest|Holds heroes at the gate briefly every 3 s", null, DefenseKind.GATE),
    FALLGITTER("Fallgitter|Portcullis", "🔒", 70, 40, 0f, 0.03f, Tech.NEBELKUNDE, "Rasselt herab: hält Helden länger fest|Slams down: holds heroes longer", null, DefenseKind.GATE, 1.5f),
    ZUGBRUECKE("Zugbrücke|Drawbridge", "🌉", 55, 30, 0f, 0.02f, Tech.FALLENBAU, "Am Wasser: wird hochgezogen und hält Helden fest|By the water: is raised and holds heroes", null, DefenseKind.GATE, 1.2f),
    BURGGRABEN("Burggraben|Castle Moat", "🌊", 30, 0, 0f, 0.01f, null, "Helden waten langsam durch den Graben|Heroes wade slowly through the moat", null, DefenseKind.TAR, 1.3f),
    AUSGUCK("Ausguck|Lookout Tower", "🔭", 30, 10, 0f, 0.02f, null, "Ein Schütze auf hohem Posten: schwache Pfeile|An archer on a high post: weak arrows", null, DefenseKind.VOLLEY, 0.8f),
    MAUERTURM("Mauerturm|Perimeter Tower", "🗼", 50, 25, 0f, 0.03f, Tech.STOLLENBAU, "Pfeile auf den nächsten Helden, etwas weiter|Arrows at the nearest hero, a little further", null, DefenseKind.VOLLEY, 1.2f),
    WEHRTURM("Wehrturm|Defence Turret", "🏯", 65, 35, 0f, 0.03f, Tech.FALLENBAU, "Mehr Schützen, mehr Pfeile|More archers, more arrows", null, DefenseKind.VOLLEY, 1.5f),
    VIERECKTURM("Viereckturm|Square Tower", "🏛", 90, 50, 0f, 0.04f, Tech.NEBELKUNDE, "Starker Turm mit großer Reichweite|Strong tower with long reach", null, DefenseKind.VOLLEY, 2f),
    RUNDTURM("Rundturm|Round Tower", "⛫", 120, 70, 0f, 0.05f, Tech.WURZELBUND, "Der stärkste Turm: Pfeilhagel weit ins Land|The strongest tower: hail of arrows far afield", null, DefenseKind.VOLLEY, 2.5f),
    STEINSCHLEUDER("Steinschleuder|Mangonel", "🪨", 70, 40, 0f, 0.03f, Tech.FALLENBAU, "Wirft alle 3 s Steine auf Heldengruppen (nicht im Nahbereich)|Hurls stones at hero groups every 3 s (not up close)", null, DefenseKind.SIEGE),
    TRIBOK("Tribok|Trebuchet", "⚖", 130, 80, 0f, 0.05f, Tech.WURZELBUND, "Riesige Steine, riesige Reichweite|Huge stones, huge reach", null, DefenseKind.SIEGE, 1.8f),
    BALLISTE("Balliste|Ballista", "🏹", 60, 40, 0f, 0.03f, Tech.FALLENBAU, "Schwerer Bolzen alle 2 s auf den nächsten Helden|Heavy bolt every 2 s at the nearest hero", null, DefenseKind.BOLT),
    FEUERBALLISTE("Feuerballiste|Fire Ballista", "☄", 80, 55, 0f, 0.04f, Tech.NEBELKUNDE, "Brennende Bolzen setzen Helden in Brand|Burning bolts set heroes alight", null, DefenseKind.FIREBOLT),
    OELKESSEL("Ölkessel|Boiling Oil", "🫕", 55, 40, 0f, 0.03f, Tech.FALLENBAU, "Siedendes Öl verbrüht alle Helden dicht am Bau|Boiling oil scalds every hero close by", null, DefenseKind.OIL),
    FEUERKORB("Feuerkorb|Brazier", "🔥", 15, 5, 0f, 0.01f, null, "Entzündet verlangsamte Helden: zusammen mit Pechgraben, Pechkessel und Burggraben|Ignites slowed heroes: pair it with pitch ditches, pitch cauldrons and moats", null, DefenseKind.BRAZIER),
    HUNDEZWINGER("Hundezwinger|War Dog Kennel", "🐕", 45, 30, 0f, 0.03f, null, "Kampfhunde beißen Helden in der Nähe und bremsen sie|War dogs bite nearby heroes and slow them", null, DefenseKind.HOUNDS),
    MOERDERLOECHER("Mörderlöcher|Murder Holes", "🕳", 60, 30, 0f, 0.03f, Tech.NEBELKUNDE, "Speere und Steine von oben auf Helden direkt am Bau|Spears and stones from above on heroes right at it", null, DefenseKind.THORNS, 1.8f),

    // ---------- Sagenhafte Verteidigung: Zauber, Drachen, Frost, Fluch und Blut (für alle) ----------
    ZAUBERTURM("Zauberturm|Wizard Tower", "🔮", 90, 80, 0.01f, 0.03f, Tech.NEBELKUNDE, "Ein Blitz springt auf bis zu drei Helden über|Lightning leaps between up to three heroes", null, DefenseKind.LIGHTNING),
    STEINKREIS("Heiliger Steinkreis|Sacred Stone Circle", "🪬", 60, 40, 0.03f, 0f, Tech.GESANGSKUNST, "Alte Steine heilen Kreaturen kräftig|Ancient stones heal creatures strongly", null, DefenseKind.HEAL, 1.6f),
    DRACHENHORST("Drachenhorst|Dragon Roost", "🐉", 150, 120, 0f, 0.06f, Tech.WURZELBUND, "Feueratem auf eine ganze Heldengruppe, alle 3 s|Fire breath on a whole hero group every 3 s", null, DefenseKind.BREATH),
    FROSTTURM("Frostturm|Frost Tower", "❄", 70, 50, 0f, 0.03f, Tech.NEBELKUNDE, "Eisige Luft bremst und verletzt Helden im Umkreis|Icy air slows and hurts heroes nearby", null, DefenseKind.FROST),
    EISWALL("Eiswall|Ice Wall", "🧊", 60, 30, 0f, 0.03f, Tech.NEBELKUNDE, "Dickes Eis: Kreaturen nehmen 40 % weniger Schaden|Thick ice: creatures take 40 % less damage", null, DefenseKind.SHIELD, 1.35f),
    WOLFSBAU("Wolfsbau|Wolf Den", "🐺", 70, 45, 0f, 0.04f, Tech.NEBELKUNDE, "Ein Rudel Werwölfe fällt über Helden her|A pack of werewolves falls on heroes", null, DefenseKind.HOUNDS, 1.8f),
    HEXENKESSEL("Hexenkessel|Witch's Cauldron", "🧪", 60, 50, 0f, 0.04f, Tech.NEBELKUNDE, "Fluch: Helden im Umkreis heilen nicht und siechen dahin|Curse: heroes nearby cannot heal and waste away", null, DefenseKind.CURSE),
    BLUTTURM("Blutturm|Blood Tower", "🩸", 80, 60, 0f, 0.04f, Tech.KERZENWACHS, "Saugt dem nächsten Helden Blut aus und heilt damit Kreaturen|Drains the nearest hero's blood and heals creatures with it", null, DefenseKind.DRAIN),
    PFAHLWALD("Pfahlwald|Forest of Stakes", "🪓", 70, 20, 0f, 0.07f, Tech.MAHNMALE, "Ein Wald aus Pfählen: Helden verletzen sich schwer, Feinde fürchten ihn|A forest of stakes: heroes are badly hurt, enemies dread it", null, DefenseKind.THORNS, 2.2f),
    SPUKTURM("Spukturm|Haunted Tower", "👻", 65, 40, 0f, 0.05f, Tech.NEBELKUNDE, "Gespenster treiben Helden in weitem Umkreis in die Irre|Ghosts lead heroes astray over a wide area", null, DefenseKind.DREAD, 1.4f),

    // Später dazugekommene Völker stehen hinten, weil Spielstände die Reihenfolge speichern
    KRATZBAUM("Kratzbaum|Scratching Post", "🐾", 55, 35, 0f, 0.02f, null, "Von oben starrt eine Katze. Helden vergessen, was sie wollten|A cat stares from above. Heroes forget what they came for", Faction.PFOTENREICH, DefenseKind.DREAD),
    WAFFENSCHMIEDE("Waffenschmiede|Weapon Smithy", "⚒", 70, 60, 0f, 0.01f, null, "Schmiedet 25 Waffen und Rüstungen. Was die Ankleidekammer vorsieht, holen sich deine Einheiten hier selbst ab|Forges 25 weapons and armours. Your units fetch whatever the wardrobe orders on their own"),
    PFEILMACHEREI("Pfeilmacherei|Fletcher's Workshop", "🏹", 45, 25, 0f, 0f, null, "Macht Pfeile für alle Fernkämpfer und füllt Werfern mitten in der Welle die Speere auf|Makes arrows for all ranged units and refills throwers' spears in the middle of a wave"),
    KUGELGIESSEREI("Kugelgießerei|Shot Foundry", "💣", 65, 45, 0f, 0.01f, null, "Gießt Kugeln für Belagerer, Schleudern, Ballisten und Turmgeschütze|Casts shot for besiegers, catapults, ballistas and tower guns"),
    SONNENOBELISK("Sonnenobelisk|Sun Obelisk", "🔆", 55, 35, 0f, 0.02f, null, "Bündelt Sonnenlicht, das es hier unten gar nicht gibt, auf den nächsten Helden|Focuses sunlight, of which there is none down here, on the nearest hero", Faction.AEGYPTEN, DefenseKind.VOLLEY),
    PLANSCHBECKEN("Planschbecken|Paddling Pool", "🦆", 55, 35, 0f, 0.02f, null, "Einmal planschen heilt Kreaturen im Umkreis. Die Ente ist im Dienst|A quick splash heals creatures nearby. The duck is on duty", Faction.PFUETZLINGE, DefenseKind.HEAL);
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    /** Helden schlagen nicht darauf ein (sie waten hindurch). */
    val trampled: Boolean get() = engine == Engine.MOAT || this == BURGGRABEN
    /** Wird nicht als Bauwerk auf ein Feld gesetzt, sondern verändert das Feld (Brücke) oder legt sich darüber (Straße). */
    val overlay: Boolean get() = this == BRUECKE || this == STRASSE
    /**
     * Was die Basis verliert, wenn der Bau fällt. Mauern und Tore sind zum Einreißen da und kosten nichts:
     * Vorher brachten acht zerschlagene Mauerstücke die ganze Basis zu Fall, und wer Mauern baute, verlor schneller.
     */
    val baseWorth: Float get() = when {
        engine == Engine.WALL || engine == Engine.GATEHOUSE || engine == Engine.MOAT || defense == DefenseKind.GATE -> 0f
        engine != null || defense != null -> Balance.BASE_DAMAGE_DEFENSE
        else -> Balance.BASE_DAMAGE_BUILDING
    }
    /** Teilt selbst Schaden aus und wird darum mit jeder Welle besser. */
    val armed: Boolean get() = this == WACHTURM || engine != null && engine != Engine.WALL && engine != Engine.MOAT && engine != Engine.BRAZIER ||
        defense != null && defense !in listOf(DefenseKind.TAR, DefenseKind.HEAL, DefenseKind.DREAD, DefenseKind.SHIELD, DefenseKind.GATE, DefenseKind.BRAZIER)
    /** Offenes Feuer, das Pech entzündet: Feuerbecken (Wehr) und Feuerkorb (Burganlagen). */
    val lightsPitch: Boolean get() = engine == Engine.BRAZIER || defense == DefenseKind.BRAZIER
    /** Muss an tiefem Wasser stehen. */
    val needsWater: Boolean get() = this == WERFT || this == WASSERBRUT || this == ZUGBRUECKE
    /** Burganlage oder sagenhafte Verteidigung: ein Verteidigungsbau, den jede Fraktion errichten darf. */
    val castle: Boolean get() = faction == null && defense != null
    /** Sagenhafte Verteidigung (Zauber, Drachen, Frost, Fluch, Blut) – ein Teil der Burganlagen. */
    val legend: Boolean get() = castle && ordinal >= ZAUBERTURM.ordinal
}

/** Der Gegenwert einer Einheit in Gold (für Söldnerpreise und Beute). */
val Body.goldValue: Int get() = when (tier) { 1 -> 40; 2 -> 100; 3 -> 220; else -> 600 }

/**
 * Die Wirkung einer Falle. Alle Fraktions-Fallen nutzen eine der ersten sechs Wirkungen;
 * PITCH (Pechgraben: brennt neben Feuerkorb oder Feuerbecken) und FROST gehören zu den Burg- und Sagenfallen.
 */
enum class TrapEffect { SPIKES, SPARK, MIST, CHAIN, BURN, SNARE, PITCH, FROST,
    /** Großfalle: eigener Ablauf, löst nicht beim Betreten aus. */
    GRAND }

enum class TrapType(
    private val labelRaw: String, val icon: String, val basalt: Int, val uses: Int, val requires: Tech,
    private val infoRaw: String, val effect: TrapEffect, val faction: Faction? = null,
    /** Schadensfaktor (1 = wie die Grundfallen). */
    val power: Float = 1f,
) {
    SPIESS("Spießgrube|Spike Pit", "▲", 20, 3, Tech.FALLENBAU, "30 Schaden|30 damage", TrapEffect.SPIKES, Faction.BUND),
    FUNKEN("Funkenfeld|Spark Field", "✦", 25, 5, Tech.FALLENBAU, "Verlangsamt, 8 Feuerschaden|Slows, 8 fire damage", TrapEffect.SPARK),
    NEBEL("Nebelkammer|Mist Chamber", "☁", 30, 3, Tech.NEBELKUNDE, "Helden irren 4 s umher|Heroes wander lost for 4 s", TrapEffect.MIST),
    KETTEN("Kettenschlinge|Chain Snare", "⛓", 25, 4, Tech.NEBELKUNDE, "Fesselt Helden 2,5 s, 6 Schaden|Binds heroes for 2.5 s, 6 damage", TrapEffect.CHAIN),
    BRANDFELD("Brandfeld|Fire Field", "🔥", 30, 4, Tech.FALLENBAU, "Setzt Helden in Brand: 10 Feuerschaden über 3 s|Sets heroes alight: 10 fire damage over 3 s", TrapEffect.BURN, Faction.ASCHE),
    SEELENNETZ("Seelennetz|Soul Snare", "🕸", 28, 4, Tech.NEBELKUNDE, "Lähmt Helden 2 s und stoppt ihre Heilung|Stuns heroes for 2 s and stops their healing", TrapEffect.SNARE, Faction.GRAB),
    GRABESHAND("Grabeshand|Grave Hand", "🖐", 28, 4, Tech.NEBELKUNDE, "Zieht Helden in die Tiefe: 2 s Stun, 4 Schaden|Drags heroes down: 2 s stun, 4 damage", TrapEffect.SNARE, Faction.UNTOTE),
    SCHWEFELGRUBE("Schwefelgrube|Sulfur Pit", "🔥", 30, 4, Tech.FALLENBAU, "Brennender Schwefel: 10 Feuerschaden über 3 s|Burning sulfur: 10 fire damage over 3 s", TrapEffect.BURN, Faction.DAEMONEN),
    KNOCHENSPIESS("Knochenspieß|Bone Spikes", "▲", 22, 3, Tech.FALLENBAU, "34 Schaden|34 damage", TrapEffect.SPIKES, Faction.ORKS),
    ARMBRUSTFALLE("Armbrustfalle|Crossbow Trap", "✦", 26, 5, Tech.FALLENBAU, "Verlangsamt, 9 Schaden|Slows, 9 damage", TrapEffect.SPARK, Faction.MENSCHEN),
    RANKENNETZ("Rankennetz|Vine Snare", "☁", 30, 3, Tech.NEBELKUNDE, "Helden irren 4 s umher|Heroes wander lost for 4 s", TrapEffect.MIST, Faction.ELFEN),
    EISGRUBE("Eisgrube|Ice Pit", "❄", 26, 5, Tech.FALLENBAU, "Eisiger Boden: verlangsamt, 8 Schaden|Icy ground: slows, 8 damage", TrapEffect.SPARK, Faction.NORDEN),
    SCHLANGENGRUBE("Schlangengrube|Snake Pit", "🐍", 24, 3, Tech.FALLENBAU, "Giftzähne: 30 Schaden|Venom fangs: 30 damage", TrapEffect.SPIKES, Faction.INDIEN),
    BAMBUSSPIESSE("Bambusspieße|Bamboo Spikes", "▲", 21, 3, Tech.FALLENBAU, "Angespitzter Bambus: 28 Schaden|Sharpened bamboo: 28 damage", TrapEffect.SPIKES, Faction.VIETNAM),
    SUMPFNETZ("Sumpfnetz|Swamp Snare", "🕸", 27, 4, Tech.NEBELKUNDE, "Zieht Helden in den Sumpf: 2 s Stun|Drags heroes into the swamp: 2 s stun", TrapEffect.SNARE, Faction.SLAWEN),
    KETTENKLINGE("Kettenklinge|Chain Blade", "⛓", 27, 4, Tech.NEBELKUNDE, "Fesselt Helden 2,5 s, 6 Schaden|Binds heroes 2.5 s, 6 damage", TrapEffect.CHAIN, Faction.JAPAN),
    LEBKUCHENFALLE("Lebkuchenfalle|Gingerbread Trap", "🍪", 29, 3, Tech.NEBELKUNDE, "Süßer Duft: Helden irren 4 s|Sweet scent: heroes wander 4 s", TrapEffect.MIST, Faction.MAERCHEN),
    KLEEKNOTEN("Kleeknoten|Clover Knot", "☘", 27, 4, Tech.NEBELKUNDE, "Fesselt Helden 2 s|Binds heroes 2 s", TrapEffect.SNARE, Faction.IRLAND),
    WAHNSINNSNETZ("Wahnsinnsnetz|Madness Web", "🐙", 30, 3, Tech.NEBELKUNDE, "Helden verlieren 4 s die Sicht|Heroes are blinded 4 s", TrapEffect.MIST, Faction.LOVECRAFT),
    ZAHNRADFALLE("Zahnradfalle|Gear Trap", "⚙", 25, 5, Tech.FALLENBAU, "Zahnräder beißen: verlangsamt, 9 Schaden|Gears bite: slows, 9 damage", TrapEffect.SPARK, Faction.GNOME),
    STEINLAWINE("Steinlawine|Rockfall", "🪨", 25, 3, Tech.FALLENBAU, "Steinschlag: 32 Schaden|Rockfall: 32 damage", TrapEffect.SPIKES, Faction.ZWERGE),
    FLAMMENFALL("Flammenfall|Flame Fall", "🔥", 32, 4, Tech.FALLENBAU, "Drachenodem: 12 Feuerschaden über 3 s|Dragon breath: 12 fire damage over 3 s", TrapEffect.BURN, Faction.DRACHEN),
    WOLFSGRUBE("Wolfsgrube|Wolf Pit", "▲", 22, 3, Tech.FALLENBAU, "Zahnreihen: 30 Schaden|Rows of teeth: 30 damage", TrapEffect.SPIKES, Faction.TIERMENSCHEN),
    KURZSCHLUSSFELD("Kurzschlussfeld|Short Circuit", "⚡", 26, 5, Tech.FALLENBAU, "Stromschlag: verlangsamt, 10 Schaden|Shock: slows, 10 damage", TrapEffect.SPARK, Faction.GREMLINS),
    STEINWURF("Steinwurf|Stone Throw", "🪨", 26, 3, Tech.FALLENBAU, "Herabfallende Steine: 30 Schaden|Falling stones: 30 damage", TrapEffect.SPIKES, Faction.GARGOYLE),
    LEHMGRIFF("Lehmgriff|Clay Grip", "🧱", 28, 4, Tech.NEBELKUNDE, "Lehm packt Helden: 2 s Stun|Clay grabs heroes: 2 s stun", TrapEffect.SNARE, Faction.GOLEMS),
    EIERFALLE("Eierfalle|Egg Trap", "🥚", 24, 4, Tech.NEBELKUNDE, "Rutschige Eier: Helden irren 4 s|Slippery eggs: heroes wander 4 s", TrapEffect.MIST, Faction.HUEHNER),
    KOTFELD("Kotfeld|Guano Field", "☁", 25, 3, Tech.NEBELKUNDE, "Helden verlieren 4 s die Sicht|Heroes are blinded 4 s", TrapEffect.MIST, Faction.TAUBEN),
    SEHNSUCHTSNETZ("Sehnsuchtsnetz|Longing Snare", "💗", 28, 4, Tech.NEBELKUNDE, "Fesselt und raubt Heilung: 2 s Stun|Binds and steals healing: 2 s stun", TrapEffect.SNARE, Faction.LIEBESWESEN),
    JAGUARFALLE("Jaguarfalle|Jaguar Trap", "🐆", 28, 4, Tech.NEBELKUNDE, "Der Jaguargeist hält Helden fest und raubt Heilung|The jaguar spirit holds heroes and steals healing", TrapEffect.SNARE, Faction.LATEINAMERIKA),
    BIERFALLE("Bierfalle|Beer Trap", "🍺", 29, 3, Tech.NEBELKUNDE, "Bierdunst: Helden irren 4 s|Beer fumes: heroes wander 4 s", TrapEffect.MIST, Faction.BAYERN),
    PFAHLGRUBE("Pfahlgrube|Stake Pit", "⬇", 18, 4, Tech.PFAHLBAU, "Verdeckte Grube mit Pfählen: 30 Schaden|Covered pit with stakes: 30 damage", TrapEffect.SPIKES),

    // ---------- Burgfallen (für alle) ----------
    FALLGRUBE("Fallgrube|Killing Pit", "▼", 18, 2, Tech.FALLENBAU, "Verdeckte Grube: 36 Schaden|Hidden pit: 36 damage", TrapEffect.SPIKES, null, 1.2f),
    PECHGRABEN("Pechgraben|Pitch Ditch", "🛢", 22, 4, Tech.FALLENBAU, "Pech bremst 5 s; mit Feuerkorb oder Feuerbecken in der Nähe brennt es lichterloh|Pitch slows 5 s; with a brazier or fire basket nearby it bursts into flame", TrapEffect.PITCH),
    ROLLSTAEMME("Rollende Stämme|Rolling Logs", "🪵", 28, 2, Tech.FALLENBAU, "Brennende Stämme rollen heran: 42 Schaden|Logs roll down: 42 damage", TrapEffect.SPIKES, null, 1.4f),
    BAERENFALLE("Bärenfalle|Bear Trap", "⛓", 20, 3, Tech.FALLENBAU, "Eisenzähne halten Helden 2,5 s fest|Iron jaws hold heroes 2.5 s", TrapEffect.CHAIN, null, 1.3f),
    BRANDFASS("Brandfass|Fire Barrel", "🛢", 30, 2, Tech.NEBELKUNDE, "Explodiert: Helden brennen 3 s, 8 Feuerschaden sofort|Explodes: heroes burn 3 s, 8 fire damage at once", TrapEffect.BURN, null, 1.4f),

    // ---------- Sagenfallen (für alle) ----------
    FROSTRUNE("Frostrune|Frost Rune", "❄", 26, 4, Tech.NEBELKUNDE, "Friert Helden 1 s ein und bremst sie 4 s|Freezes heroes 1 s and slows them 4 s", TrapEffect.FROST),
    FLUCHRUNE("Fluchrune|Curse Rune", "☠", 28, 4, Tech.NEBELKUNDE, "Lähmt 2 s, sperrt Heilung|Stuns 2 s, blocks healing", TrapEffect.SNARE, null, 1.3f),
    FEUERRUNE("Feuerrune|Fire Rune", "🔥", 34, 3, Tech.WURZELBUND, "Runenfeuer: Helden brennen 3 s, starker Schaden|Rune fire: heroes burn 3 s, heavy damage", TrapEffect.BURN, null, 1.8f),
    IRRLICHT("Irrlicht|Will-o'-the-Wisp", "✧", 26, 4, Tech.NEBELKUNDE, "Ein Licht lockt Helden 4 s in die Irre|A light lures heroes astray for 4 s", TrapEffect.MIST),
    LEINENGEWIRR("Leinengewirr|Leash Tangle", "🐕", 28, 4, Tech.NEBELKUNDE, "Fünf Dackel, eine Leine: 2 s Stun, keine Heilung|Five dachshunds, one leash: 2 s stun, no healing", TrapEffect.SNARE, Faction.PFOTENREICH),
    KRAKENARM("Krakenarm|Kraken Arm", "🐙", 32, 4, Tech.NEBELKUNDE, "Packt Helden am Ufer und hält sie 2 s fest, 5 Schaden, keine Heilung|Grabs heroes on the shore and holds them 2 s, 5 damage, no healing", TrapEffect.SNARE, null, 1.25f),
    ZITTERAAL("Zitteraalbecken|Electric Eel Pool", "⚡", 28, 5, Tech.FALLENBAU, "Schlägt ans Ufer über: 12 Schaden, verlangsamt|Arcs to the shore: 12 damage, slows", TrapEffect.SPARK, null, 1.5f),
    STRUDEL("Sirenenstrudel|Siren Whirlpool", "🌀", 34, 3, Tech.NEBELKUNDE, "Gesang aus der Tiefe: Helden irren 4 s umher|Song from the deep: heroes wander lost for 4 s", TrapEffect.MIST),

    // ---------- Großfallen: je Fraktion eine (siehe [GrandTraps]) ----------
    RIESENBOVIST("Riesenbovist|Giant Puffball", "🍄", 55, 1, Tech.NEBELKUNDE, "Rollt los, platzt und stinkt|Rolls off, bursts and stinks", TrapEffect.GRAND, Faction.BUND),
    SCHLACKENSCHLUND("Schlackenschlund|Slag Maw", "🌋", 55, 1, Tech.NEBELKUNDE, "Der Boden rülpst flüssige Schlacke|The floor belches molten slag", TrapEffect.GRAND, Faction.ASCHE),
    FLUESTERSARG("Flüsternder Sarg|Whispering Coffin", "⚰", 55, 1, Tech.NEBELKUNDE, "Er kennt deinen Namen. Und er hat noch Platz|It knows your name. And it has room", TrapEffect.GRAND, Faction.GRAB),
    SCHAEDELWALZE("Schädelwalze|Skull Roller", "💀", 55, 1, Tech.NEBELKUNDE, "Ein Riese verlor den Kopf, ihr verliert die Form|A giant lost its head, you lose your shape", TrapEffect.GRAND, Faction.UNTOTE),
    KLEINGEDRUCKTES("Das Kleingedruckte|The Fine Print", "📜", 55, 1, Tech.NEBELKUNDE, "Wer liest, hat schon unterschrieben|Whoever reads it has already signed", TrapEffect.GRAND, Faction.DAEMONEN),
    DICKER_BROCKEN("Dicker Brocken|Big Lump", "🪨", 55, 1, Tech.NEBELKUNDE, "Oben Stein, unten Held, dann nur noch Stein|Rock above, hero below, then just rock", TrapEffect.GRAND, Faction.ORKS),
    GEWEIHTE_GLOCKE("Geweihte Glocke|Hallowed Bell", "🔔", 55, 1, Tech.NEBELKUNDE, "Wem die Stunde schlägt, dem schlägt sie auf den Kopf|For whom the bell falls", TrapEffect.GRAND, Faction.MENSCHEN),
    PEITSCHENWEIDE("Peitschenweide|Whipping Willow", "🌳", 55, 1, Tech.NEBELKUNDE, "Sehr alter Baum, sehr kurze Geduld|Very old tree, very short patience", TrapEffect.GRAND, Faction.ELFEN),
    SCHNEEBALL("Thorsteins Schneeball|Thorstein's Snowball", "⛄", 55, 1, Tech.NEBELKUNDE, "Fing klein an. Alle lachten. Niemand lacht mehr|Started small. Everyone laughed. Nobody laughs now", TrapEffect.GRAND, Faction.NORDEN),
    TEMPELKOBRAS("Korb voller Kobras|Basket of Cobras", "🐍", 55, 1, Tech.NEBELKUNDE, "Der Flötist hat heute frei|The flute player has the day off", TrapEffect.GRAND, Faction.INDIEN),
    BAMBUSSCHWINGE("Bambusschwinge|Bamboo Swing", "🎋", 55, 1, Tech.NEBELKUNDE, "Gespannter Bambus mit angespitzter Meinung|Bent bamboo with a pointed opinion", TrapEffect.GRAND, Faction.VIETNAM),
    HUETTENTRITT("Hüttentritt|Hut Stomp", "🛖", 55, 1, Tech.NEBELKUNDE, "Die Hütte auf Hühnerbeinen setzt sich kurz hin|The hut on chicken legs sits down for a moment", TrapEffect.GRAND, Faction.SLAWEN),
    DARUMAWALZE("Darumawalze|Daruma Roller", "🎎", 55, 1, Tech.NEBELKUNDE, "Siebenmal fallen, achtmal aufstehen – ihr nicht|Falls seven times, rises eight – you do not", TrapEffect.GRAND, Faction.JAPAN),
    OFFENER_OFEN("Offener Backofen|Open Oven", "🔥", 55, 1, Tech.NEBELKUNDE, "Es riecht nach Lebkuchen. Gleich nach Held|Smells of gingerbread. Soon of hero", TrapEffect.GRAND, Faction.MAERCHEN),
    GOLDTOPF("Topf voller Gold|Pot of Gold", "🍀", 55, 1, Tech.NEBELKUNDE, "Am Ende des Regenbogens steht das Kleeblatt mit dem Knüppel|At the end of the rainbow waits a grudge", TrapEffect.GRAND, Faction.IRLAND),
    UNTERMIETER("Der Untermieter|The Subtenant", "🐙", 55, 1, Tech.NEBELKUNDE, "Er wohnte vor dem Stein hier und zahlt nie|It lived here before the stone and never pays", TrapEffect.GRAND, Faction.LOVECRAFT),
    RIESENMAUSEFALLE("Riesenmausefalle|Giant Mousetrap", "🧀", 55, 1, Tech.NEBELKUNDE, "Der Käse ist echt. Das Holzbrett auch|The cheese is real. So is the board", TrapEffect.GRAND, Faction.GNOME),
    HERRENLOSE_LORE("Herrenlose Lore|Runaway Minecart", "⛏", 55, 1, Tech.NEBELKUNDE, "Bremse bestellt, Lieferung nächste Woche|Brakes ordered, delivery next week", TrapEffect.GRAND, Faction.ZWERGE),
    NESTLING("Schlafender Nestling|Sleeping Hatchling", "🐉", 55, 1, Tech.NEBELKUNDE, "Bitte nicht wecken. Zu spät|Please do not wake. Too late", TrapEffect.GRAND, Faction.DRACHEN),
    STAMPEDE("Durchgehende Herde|Stampede", "🐗", 55, 1, Tech.NEBELKUNDE, "Die Verwandtschaft kommt zu Besuch, und zwar rennend|The relatives are visiting, at a run", TrapEffect.GRAND, Faction.TIERMENSCHEN),
    WIRD_SCHON_HALTEN("Wird schon halten|It'll Hold", "⚡", 55, 1, Tech.NEBELKUNDE, "Hielt genau bis jetzt|Held exactly until now", TrapEffect.GRAND, Faction.GREMLINS),
    DACHSCHMUCK("Lockerer Dachschmuck|Loose Roof Ornament", "🗿", 55, 1, Tech.NEBELKUNDE, "Er saß dort vierhundert Jahre. Jetzt sitzt er auf dir|Sat up there four hundred years. Now it sits on you", TrapEffect.GRAND, Faction.GARGOYLE),
    FAUST_VON_UNTEN("Faust von unten|Fist from Below", "✊", 55, 1, Tech.NEBELKUNDE, "Der Boden grüßt per Handschlag|The floor says hello", TrapEffect.GRAND, Faction.GOLEMS),
    RIESENEI("Das Riesenei|The Giant Egg", "🥚", 55, 1, Tech.NEBELKUNDE, "Mutter war nicht froh darüber|Mother was not happy about it", TrapEffect.GRAND, Faction.HUEHNER),
    GROSSER_ABWURF("Großer Abwurf|The Great Drop", "🐦", 55, 1, Tech.NEBELKUNDE, "Dreihundert Tauben, ein gemeinsames Mittagessen|Three hundred pigeons, one shared lunch", TrapEffect.GRAND, Faction.TAUBEN),
    BRIEF_VOM_EX("Brief vom Ex|Letter from the Ex", "💌", 55, 1, Tech.NEBELKUNDE, "Man weiß es besser und öffnet ihn trotzdem|You know better and open it anyway", TrapEffect.GRAND, Faction.LIEBESWESEN),
    SONNENSTEIN("Rollender Sonnenstein|Rolling Sun Stone", "🌞", 55, 1, Tech.NEBELKUNDE, "Der Kalender sagt: Heute ist es so weit|The calendar says: today is the day", TrapEffect.GRAND, Faction.LATEINAMERIKA),
    ANSTICH("O’zapft is|The Tapping", "🍺", 55, 1, Tech.NEBELKUNDE, "Zweitausend Liter, ein Schlag, keine Haltung mehr|Two thousand litres, one blow, no dignity left", TrapEffect.GRAND, Faction.BAYERN),
    HOL_DAS_STOECKCHEN("Hol das Stöckchen!|Fetch!", "🦴", 55, 1, Tech.NEBELKUNDE, "Vierzig Hunde. Du hältst das Stöckchen|Forty dogs. You are holding the stick", TrapEffect.GRAND, Faction.PFOTENREICH),
    TREIBSAND("Treibsand|Quicksand", "⏳", 28, 4, Tech.NEBELKUNDE, "Hält Helden 2 s fest, keine Heilung. Strampeln macht es schlimmer|Holds heroes for 2 s, no healing. Struggling makes it worse", TrapEffect.SNARE, Faction.AEGYPTEN),
    NASSER_FLECK("Nasser Fleck|Wet Spot", "🍌", 28, 4, Tech.NEBELKUNDE, "Jemand hat gewischt und kein Schild aufgestellt: Held rutscht aus und liegt|Someone mopped and put up no sign: the hero slips and goes down", TrapEffect.CHAIN, Faction.PFUETZLINGE),
    HEILIGE_MISTKUGEL("Heilige Mistkugel|Holy Dung Ball", "🪲", 55, 1, Tech.NEBELKUNDE, "Der Käfer rollt sie seit dreitausend Jahren. Heute geht es bergab|The beetle has rolled it for three thousand years. Today it goes downhill", TrapEffect.GRAND, Faction.AEGYPTEN),
    VERLORENES_QUAEPPCHEN("Verlorenes Quäppchen|Lost Little Tadpole", "🚨", 55, 1, Tech.NEBELKUNDE, "Es weint. Die Helden wollen helfen. Seine Mutter hat das gesehen|It cries. The heroes want to help. Its mother saw that", TrapEffect.GRAND, Faction.PFUETZLINGE);
    /** Burgfalle oder Sagenfalle (für alle Fraktionen). */
    val castle: Boolean get() = faction == null && !water && ordinal >= FALLGRUBE.ordinal
    /** Liegt im tiefen Wasser und greift nach Helden am Ufer; füllt sich jeden Morgen von selbst. */
    val water: Boolean get() = this == KRAKENARM || this == ZITTERAAL || this == STRUDEL
    val legend: Boolean get() = castle && ordinal >= FROSTRUNE.ordinal
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

enum class Role(private val labelRaw: String) { FRONT("Frontkämpfer|Frontliner"), FERN("Fernkämpfer|Ranged"), STUETZE("Unterstützer|Support"), BELAGERER("Belagerer|Besieger");
    val label: String get() = bi(labelRaw)
}

/** Einheiten-Schablone: gilt für Kreaturen und Helden gleichermaßen. */
data class UnitStats(
    val hp: Float, val speed: Float, val attack: Float, val damageType: DamageType,
    val range: Float, val armor: ArmorClass, val role: Role, val cooldown: Float = 1.2f,
)

enum class Body(
    private val labelRaw: String, val stats: UnitStats, val color: Int, private val infoRaw: String,
    /** Zu welcher Fraktion die Einheit gehört. */
    val faction: Faction = Faction.BUND,
    /** 1 = von Anfang an, 2 = Musterhalle, 3 = Belagerungswerk. */
    val tier: Int = 1,
    val requires: Tech? = null,
    val needsBuilding: BuildingType? = null,
    /** Gehört zur Sieben-Einheiten-Schar einer Fraktion (der Überläufer nicht). */
    val roster: Boolean = true,
    /** Was diese Kreatur kann: aus ihrer Sage, nicht aus ihrer Rolle (siehe [Power]). */
    val powers: List<Power> = emptyList(),
) {
    ROTZAHN("Rotzahn|Redtooth", UnitStats(82f, 1.0f, 9f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT), 0xFF7BC043.toInt(), "Hält die Linie, provoziert|Holds the line, taunts", powers = listOf(Power.SPOTT)),
    MOOSSPAEHER("Moosspäher|Moss Scout", UnitStats(42f, 1.6f, 8f, DamageType.STICH, 3.5f, ArmorClass.LEICHT, Role.FERN), 0xFF4FB08A.toInt(), "Fernkämpfer, schnell|Ranged, fast", powers = listOf(Power.SCHARFSCHUETZE, Power.ABSTAND)),
    SCHLACKENHAND("Schlackenhand|Slaghand", UnitStats(55f, 0.8f, 4f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.STUETZE), 0xFF8A9A50.toInt(), "Heilt Verbündete, isst weniger|Heals allies, eats less", powers = listOf(Power.HEILEN, Power.GENUEGSAM)),
    GRUBENHUND("Grubenhund|Pit Hound", UnitStats(90f, 1.3f, 10f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT), 0xFFA8B050.toInt(), "Schneller Hetzer, hält Helden auf|Fast harrier, pins heroes down", Faction.BUND, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUDEL, Power.BETAEUBEN)),
    NEBELWERFER("Nebelwerfer|Mist Thrower", UnitStats(50f, 1.0f, 10f, DamageType.GIFT, 3.6f, ArmorClass.LEICHT, Role.FERN), 0xFF6A8AA0.toInt(), "Wirft Dunkelnebel auf Distanz|Hurls dark mist at range", Faction.BUND, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BLENDEN)),
    KETTENBRECHER("Kettenbrecher|Chainbreaker", UnitStats(145f, 0.75f, 14f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT), 0xFF9A7A50.toInt(), "Schwere Rüstung, bricht Schildreihen|Heavy armour, breaks shield lines", Faction.BUND, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.RIESENTOETER, Power.RUECKSTOSS)),
    SCHLEUDER("Steinschleuder|Stone Sling", UnitStats(70f, 0.6f, 14f, DamageType.WUCHT, 4.5f, ArmorClass.SCHWER, Role.BELAGERER, 2.2f), 0xFF8A8A70.toInt(), "Belagerer: Flächenschaden auf Distanz|Besieger: area damage at range", Faction.BUND, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    GLUTLING("Glutling|Emberling", UnitStats(55f, 1.1f, 9f, DamageType.FEUER, 1.1f, ArmorClass.LEICHT, Role.FRONT), 0xFFE0701E.toInt(), "Brennende Klinge, schnell|Burning blade, fast", Faction.ASCHE, powers = listOf(Power.BRAND)),
    ASCHEWERFER("Aschewerfer|Ash Thrower", UnitStats(40f, 1.0f, 8f, DamageType.FEUER, 3.5f, ArmorClass.LEICHT, Role.FERN), 0xFFC05A20.toInt(), "Wirft glühende Asche|Throws glowing ash", Faction.ASCHE, powers = listOf(Power.BLENDEN)),
    FUNKENPRIESTER("Funkenpriester|Spark Priest", UnitStats(45f, 0.9f, 5f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE), 0xFFFFC040.toInt(), "Heilt die Brut mit Glut|Heals the brood with embers", Faction.ASCHE, powers = listOf(Power.HEILEN, Power.BRAND)),
    SCHLACKENKOLOSS("Schlackenkoloss|Slag Colossus", UnitStats(140f, 0.6f, 13f, DamageType.FEUER, 1.2f, ArmorClass.SCHWER, Role.FRONT), 0xFFB04A10.toInt(), "Wandelnder Schmelzofen|A walking furnace", Faction.ASCHE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.DORNEN, Power.STEINHAUT)),
    RAUCHWIND("Rauchwind|Smokewind", UnitStats(50f, 1.5f, 9f, DamageType.FEUER, 3.0f, ArmorClass.LEICHT, Role.FERN), 0xFFD08A40.toInt(), "Schneller Schütze im Rauch|Fast shooter in the smoke", Faction.ASCHE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.ABSTAND, Power.GESPENST)),
    BRANDSTIFTER("Brandstifter|Firestarter", UnitStats(70f, 1.0f, 10f, DamageType.FEUER, 2.0f, ArmorClass.LEICHT, Role.FERN), 0xFFFF8A30.toInt(), "Zündet alles an, was stehen bleibt|Sets alight whatever stands still", Faction.ASCHE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.BRAND, Power.SPALTHIEB)),
    GLUTMOERSER("Glutmörser|Ember Mortar", UnitStats(65f, 0.5f, 18f, DamageType.FEUER, 5.0f, ArmorClass.SCHWER, Role.BELAGERER, 2.6f), 0xFFA03A10.toInt(), "Belagerer: wirft Glutbomben|Besieger: lobs ember bombs", Faction.ASCHE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BRAND)),

    GRUFTWaechter("Gruftwächter|Crypt Warden", UnitStats(90f, 0.8f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT), 0xFF7A8AA0.toInt(), "Steht wie eine Grabplatte|Stands like a tomb slab", Faction.GRAB, powers = listOf(Power.STEINHAUT)),
    KNOCHENBOGEN("Knochenbogen|Bone Archer", UnitStats(35f, 1.0f, 7f, DamageType.STICH, 4.0f, ArmorClass.LEICHT, Role.FERN), 0xFFA0A8B8.toInt(), "Schießt durch die Dunkelheit|Shoots through the dark", Faction.GRAB, powers = listOf(Power.VOLLSTRECKER)),
    SEELENHUETER("Seelenhüter|Soul Keeper", UnitStats(50f, 0.9f, 4f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE), 0xFFC0C8E0.toInt(), "Hält die Seelen der Brut zusammen|Holds the brood's souls together", Faction.GRAB, powers = listOf(Power.HEILEN, Power.GESPENST)),
    GRABSPINNE("Grabspinne|Grave Spider", UnitStats(55f, 1.5f, 10f, DamageType.GIFT, 1.2f, ArmorClass.LEICHT, Role.FRONT), 0xFF6A5A7A.toInt(), "Schnell, giftig, schwer zu treffen|Fast, venomous, hard to hit", Faction.GRAB, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.AUSWEICHEN)),
    SCHATTENRUFER("Schattenrufer|Shadow Caller", UnitStats(45f, 1.1f, 11f, DamageType.DUNKEL, 3.5f, ArmorClass.LEICHT, Role.FERN), 0xFF5A5A80.toInt(), "Ruft Pfeile aus dem Dunkel|Calls arrows out of the dark", Faction.GRAB, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FLUCH, Power.ABSTAND)),
    LEICHENHUENE("Leichenhüne|Corpse Hulk", UnitStats(160f, 0.55f, 14f, DamageType.WUCHT, 1.2f, ArmorClass.SCHWER, Role.FRONT), 0xFF8A9A6A.toInt(), "Ein Hügel aus Grabung und Gram|A mound of grave soil and grief", Faction.GRAB, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.REGENERATION, Power.FURCHTAURA)),
    KATAKOMBENSCHLEUDER("Katakombenschleuder|Catacomb Sling", UnitStats(75f, 0.55f, 16f, DamageType.DUNKEL, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.4f), 0xFF9A9AB0.toInt(), "Belagerer: schleudert Knochensplitter|Besieger: flings bone shards", Faction.GRAB, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.SEUCHE)),

    // ---------- Die Untoten ----------
    UNTOT_SKELETT("Skelettkrieger|Skeleton Warrior", UnitStats(50f, 1.07f, 6.5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.1f), Faction.UNTOTE.color, "Zerfällt klappernd und setzt sich einmal je Welle wieder zusammen|Falls apart with a clatter and pulls itself together once per wave", Faction.UNTOTE, 1, powers = listOf(Power.WIEDERKEHR)),
    UNTOT_KNOCHENSCHUETZE("Knochenschütze|Bone Archer", UnitStats(34f, 1.15f, 8.5f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.2f), Faction.UNTOTE.color, "Zielt auf die, die schon halb bei ihm sind|Aims at those who are already halfway to joining him", Faction.UNTOTE, 1, powers = listOf(Power.VOLLSTRECKER)),
    UNTOT_SEELENWAECHTER("Seelenwächter|Soul Warden", UnitStats(53f, 0.95f, 5f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.UNTOTE.color, "Hält die Seelen im Umkreis in ihren Körpern fest|Keeps the souls around it firmly inside their bodies", Faction.UNTOTE, 1, powers = listOf(Power.HEILAURA)),
    UNTOT_GRUFTKOLOSS("Gruftkoloss|Crypt Colossus", UnitStats(150f, 0.71f, 12f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.UNTOTE.color, "Aus Grabplatten gefügt, stößt beiseite, was im Weg steht|Pieced together from tomb slabs, shoves aside whatever is in the way", Faction.UNTOTE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.STEINHAUT, Power.RUECKSTOSS)),
    UNTOT_SCHATTENSCHUETZE("Schattenschütze|Shadow Archer", UnitStats(42f, 1.32f, 11f, DamageType.DUNKEL, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.UNTOTE.color, "Halb Schatten: Klingen gehen hindurch, seine Pfeile nehmen das Licht|Half shadow: blades pass through, its arrows take the light", Faction.UNTOTE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GESPENST, Power.BLENDEN)),
    UNTOT_LEICHENKOENIG("Leichenkönig|Corpse King", UnitStats(169f, 0.73f, 16f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.UNTOTE.color, "Wer vor ihm fällt, nährt ihn. Wer vor ihm steht, zittert|Whoever falls before him feeds him. Whoever stands before him trembles", Faction.UNTOTE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FURCHTAURA, Power.SEELENFRESSER)),
    UNTOT_KNOCHENKATAPULT("Knochenkatapult|Bone Catapult", UnitStats(74f, 0.55f, 22f, DamageType.DUNKEL, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.UNTOTE.color, "Wirft, was die letzte Pest übrig ließ|Throws whatever the last plague left over", Faction.UNTOTE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.SEUCHE)),

    // ---------- Dämonen ----------
    DAEMON_HETZER("Höllenläufer|Hell Runner", UnitStats(53f, 1.41f, 7.5f, DamageType.FEUER, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1f), Faction.DAEMONEN.color, "Rennt durch Feuer, weil es ihm gehört|Runs through fire because it owns it", Faction.DAEMONEN, 1, powers = listOf(Power.BRAND)),
    DAEMON_SCHWEFELWERFER("Schwefelwerfer|Sulfur Thrower", UnitStats(45f, 1.09f, 9.5f, DamageType.FEUER, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.5f), Faction.DAEMONEN.color, "Schwefeldampf: In dieser Luft schließt sich keine Wunde|Sulfur fumes: no wound closes in this air", Faction.DAEMONEN, 1, powers = listOf(Power.SEUCHE)),
    DAEMON_QUALPRIESTER("Qualpriester|Torment Priest", UnitStats(59f, 0.95f, 7.5f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.DAEMONEN.color, "Seine Litanei aus Schreien treibt die Brut an|Its litany of screams drives the brood on", Faction.DAEMONEN, 1, powers = listOf(Power.KRIEGSGESANG)),
    DAEMON_KETTENTEUFEL("Kettenteufel|Chain Devil", UnitStats(102f, 0.89f, 10f, DamageType.FEUER, 1.6f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.DAEMONEN.color, "Wickelt Helden in Ketten und trägt selbst Haken|Wraps heroes in chains and wears hooks itself", Faction.DAEMONEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BETAEUBEN, Power.DORNEN)),
    DAEMON_FEUERFLUEGEL("Feuerflügel|Firewing", UnitStats(36f, 1.55f, 10f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.DAEMONEN.color, "Kreist über dem Feld und lässt Glut regnen|Circles above the field and rains embers", Faction.DAEMONEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.ABSTAND, Power.BRAND)),
    DAEMON_BLUTBARON("Blutbaron|Blood Baron", UnitStats(156f, 0.81f, 13.5f, DamageType.FEUER, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.DAEMONEN.color, "Trinkt beim Kämpfen und wird dabei nicht nüchterner|Drinks while fighting and does not get any more sober", Faction.DAEMONEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.LEBENSRAUB, Power.BLUTRAUSCH)),
    DAEMON_HOELLENMOERSER("Höllenmörser|Hell Mortar", UnitStats(72f, 0.55f, 23.5f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.8f), Faction.DAEMONEN.color, "Ein Stück Hölle, in hohem Bogen|A piece of hell, in a high arc", Faction.DAEMONEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BRAND)),

    // ---------- Orks ----------
    ORK_KRIEGER("Orkkrieger|Orc Warrior", UnitStats(85f, 0.97f, 8f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.ORKS.color, "Je mehr es wehtut, desto besser wird er|The more it hurts, the better he gets", Faction.ORKS, 1, powers = listOf(Power.BLUTRAUSCH)),
    ORK_PLAENKLER("Ork-Plänkler|Orc Skirmisher", UnitStats(35f, 1.44f, 6f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.2f), Faction.ORKS.color, "Wirft, lacht, läuft und wirft wieder|Throws, laughs, runs and throws again", Faction.ORKS, 1, powers = listOf(Power.ABSTAND)),
    ORK_BLUTSCHAMANE("Blutschamane|Blood Shaman", UnitStats(59f, 0.95f, 8f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.ORKS.color, "Seine Trommel schlägt im Takt des nächsten Hiebs|His drum beats in time with the next blow", Faction.ORKS, 1, powers = listOf(Power.KRIEGSGESANG)),
    ORK_WILDORK("Wildork|Wild Orc", UnitStats(117f, 0.98f, 11.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.ORKS.color, "Rennt an und bremst am Gegner|Charges and uses the enemy as a brake", Faction.ORKS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUECKSTOSS, Power.BLUTRAUSCH)),
    ORK_SPEERORK("Speerork|Spear Orc", UnitStats(59f, 1.15f, 9.5f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.ORKS.color, "Jagt am liebsten, was größer ist als er|Prefers hunting whatever is bigger than him", Faction.ORKS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RIESENTOETER)),
    ORK_KRIEGSHAEUPTLING("Kriegshäuptling|Warchief", UnitStats(157f, 0.81f, 15.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.ORKS.color, "Brüllt die Horde nach vorn und macht den Abschluss selbst|Roars the horde forward and finishes the job himself", Faction.ORKS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.KRIEGSGESANG, Power.VOLLSTRECKER)),
    ORK_KATAPULT("Ork-Katapult|Orc Catapult", UnitStats(73f, 0.55f, 23f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.7f), Faction.ORKS.color, "Trifft meistens den Feind|Mostly hits the enemy", Faction.ORKS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Menschen ----------
    MENSCH_LANDSKNECHT("Landsknecht|Landsknecht", UnitStats(78f, 0.97f, 8f, DamageType.STICH, 1.7f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.MENSCHEN.color, "Die lange Pike hält Ritter auf Abstand|The long pike keeps knights at bay", Faction.MENSCHEN, 1, powers = listOf(Power.RIESENTOETER)),
    MENSCH_ARMBRUST("Armbrustschütze|Crossbowman", UnitStats(47f, 1.09f, 11.5f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.9f), Faction.MENSCHEN.color, "Lädt lange, geht dafür durch jeden Harnisch|Takes ages to load, but goes through any plate", Faction.MENSCHEN, 1, powers = listOf(Power.RIESENTOETER)),
    MENSCH_FELDPRIESTER("Feldpriester|Field Priest", UnitStats(54f, 0.95f, 5f, DamageType.HEILIG, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.MENSCHEN.color, "Verbindet, segnet und schreibt den Brief nach Hause|Bandages, blesses and writes the letter home", Faction.MENSCHEN, 1, powers = listOf(Power.HEILEN)),
    MENSCH_RITTER("Ritter|Knight", UnitStats(126f, 0.93f, 11f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.MENSCHEN.color, "Voller Harnisch, volle Überzeugung|Full plate, full conviction", Faction.MENSCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.STEINHAUT)),
    MENSCH_LANGBOGEN("Langbogenschütze|Longbowman", UnitStats(51f, 1.15f, 7.5f, DamageType.STICH, 4.8f, ArmorClass.LEICHT, Role.FERN, 1.1f), Faction.MENSCHEN.color, "Zieht den Bogen seit dem siebten Lebensjahr|Has been drawing the bow since the age of seven", Faction.MENSCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.SCHARFSCHUETZE)),
    MENSCH_PALADIN("Paladinveteran|Veteran Paladin", UnitStats(157f, 0.81f, 14.5f, DamageType.HEILIG, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.MENSCHEN.color, "Sein Schwur deckt alle, die neben ihm stehen|His oath covers everyone standing beside him", Faction.MENSCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.SCHUTZAURA, Power.RIESENTOETER)),
    MENSCH_BOMBARDE("Bombarde|Bombard", UnitStats(72f, 0.55f, 25.5f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 3f), Faction.MENSCHEN.color, "Hat schon Stadtmauern überredet|Has talked city walls round before", Faction.MENSCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.MAUERBRECHER)),

    // ---------- Elfen ----------
    ELF_KLINGENTAENZER("Klingentänzer|Blade Dancer", UnitStats(60f, 1.31f, 6.5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.8f), Faction.ELFEN.color, "Steht nie da, wo die Klinge hingeht|Is never where the blade is going", Faction.ELFEN, 1, powers = listOf(Power.AUSWEICHEN)),
    ELF_WALDLAEUFER("Waldläufer|Ranger", UnitStats(43f, 1.49f, 7f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.ELFEN.color, "Kennt jeden Baum und jeden Rückzug|Knows every tree and every way out", Faction.ELFEN, 1, powers = listOf(Power.ABSTAND)),
    ELF_STERNENSAENGER("Sternensänger|Star Singer", UnitStats(51f, 0.95f, 5f, DamageType.HEILIG, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.ELFEN.color, "Ein Lied für alle Verwundeten zugleich|One song for all the wounded at once", Faction.ELFEN, 1, powers = listOf(Power.HEILAURA)),
    ELF_SILBERWAECHTER("Silberwächter|Silver Guardian", UnitStats(104f, 0.89f, 8.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.ELFEN.color, "Mondsilber wirft fremde Hiebe zurück ins Dunkel|Moon silver throws strange blows back into the dark", Faction.ELFEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.SCHUTZAURA)),
    ELF_MONDBOGEN("Mondbogenschütze|Moon Archer", UnitStats(48f, 1.15f, 9f, DamageType.DUNKEL, 4.4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.ELFEN.color, "Ihre Pfeile tragen Mondlicht ins Auge|Her arrows carry moonlight into the eye", Faction.ELFEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BLENDEN, Power.ABSTAND)),
    ELF_RUNENMEISTER("Runenmeister|Runemaster", UnitStats(133f, 0.81f, 13.5f, DamageType.BLITZ, 1.9f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.ELFEN.color, "Liest Blitze vom Blatt|Reads lightning off the page", Faction.ELFEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.KETTENBLITZ, Power.SCHUTZAURA)),
    ELF_STERNENSCHLEUDER("Sternenschleuder|Star Sling", UnitStats(72f, 0.55f, 20f, DamageType.FEUER, 5.2f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.ELFEN.color, "Wirft, was nachts herunterfällt, wieder zurück|Throws back whatever falls down at night", Faction.ELFEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BLENDEN)),

    // ---------- Nordische Fabelwesen ----------
    NORD_BERSERKER("Berserker|Berserker", UnitStats(78f, 1.07f, 6f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.95f), Faction.NORDEN.color, "Beißt in den Schildrand und spürt danach nichts mehr|Bites the rim of his shield and feels nothing after that", Faction.NORDEN, 1, powers = listOf(Power.BLUTRAUSCH)),
    NORD_ULMENBOGEN("Ulmenbogenschütze|Yew Archer", UnitStats(46f, 1.15f, 10f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.7f), Faction.NORDEN.color, "Ulls Holz: langsam gespannt, endgültig gelöst|Ull's wood: slow to draw, final to release", Faction.NORDEN, 1, powers = listOf(Power.SCHARFSCHUETZE)),
    NORD_RUNENSKALDE("Runenskalde|Rune Skald", UnitStats(59f, 0.95f, 6.5f, DamageType.FROST, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.NORDEN.color, "Dichtet über Taten, die gleich geschehen|Composes verses about deeds that are about to happen", Faction.NORDEN, 1, powers = listOf(Power.KRIEGSGESANG)),
    NORD_EISRIESE("Eisriese|Frost Giant", UnitStats(145f, 0.67f, 13f, DamageType.FROST, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.7f), Faction.NORDEN.color, "Ymirs Enkel: Um ihn herum gefriert der Mut|Ymir's grandson: around him courage freezes", Faction.NORDEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FROSTAURA)),
    NORD_WALKYRIE("Walküre|Valkyrie", UnitStats(50f, 1.49f, 7f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.NORDEN.color, "Wählt die Gefallenen und hilft beim Auswählen nach|Chooses the fallen, and helps the choice along", Faction.NORDEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.SEELENFRESSER, Power.AUSWEICHEN)),
    NORD_FENRISWOLF("Fenriswolf|Fenrir Wolf", UnitStats(159f, 1.09f, 11f, DamageType.FROST, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1f), Faction.NORDEN.color, "Hat einem Gott die Hand abgebissen und Hunger behalten|Bit off a god's hand and is still hungry", Faction.NORDEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.VOLLSTRECKER, Power.LEBENSRAUB)),
    NORD_RAMMBOCK("Rammbock|Battering Ram", UnitStats(97f, 0.55f, 27.5f, DamageType.WUCHT, 2f, ArmorClass.SCHWER, Role.BELAGERER, 2.6f), Faction.NORDEN.color, "Klopft genau einmal an|Knocks exactly once", Faction.NORDEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.MAUERBRECHER, Power.RUECKSTOSS)),

    // ---------- Indische Fabelwesen ----------
    INDIEN_GARUDA("Garuda-Krieger|Garuda Warrior", UnitStats(68f, 1.26f, 7.5f, DamageType.STICH, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.1f), Faction.INDIEN.color, "Der Schlangenfeind stößt aus der Höhe herab|The foe of serpents strikes from above", Faction.INDIEN, 1, powers = listOf(Power.HINTERHALT)),
    INDIEN_NAGA("Naga-Bogenschütze|Naga Archer", UnitStats(42f, 1.15f, 8f, DamageType.GIFT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.INDIEN.color, "Ihre Pfeile hat vorher jemand geküsst: sie selbst|Somebody kissed her arrows first: she did", Faction.INDIEN, 1, powers = listOf(Power.GIFTZAHN)),
    INDIEN_RISHI("Rishi|Rishi", UnitStats(59f, 0.81f, 8f, DamageType.HEILIG, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.INDIEN.color, "Tausend Jahre Askese, und kein Hieb stört ihn|A thousand years of asceticism, and no blow disturbs him", Faction.INDIEN, 1, powers = listOf(Power.SCHUTZAURA)),
    INDIEN_RAKSHASA("Rakshasa|Rakshasa", UnitStats(97f, 0.89f, 9.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.INDIEN.color, "Trägt jede Gestalt, nur nie die eigene|Wears every shape but its own", Faction.INDIEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.VERWIRREN, Power.LEBENSRAUB)),
    INDIEN_VIDYADHARA("Vidyadhara|Vidyadhara", UnitStats(45f, 1.44f, 10f, DamageType.BLITZ, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.INDIEN.color, "Hüter des Wissens, auch über Blitze|Keeper of knowledge, lightning included", Faction.INDIEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.KETTENBLITZ)),
    INDIEN_MAKARA("Makara|Makara", UnitStats(176f, 0.81f, 14.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.4f), Faction.INDIEN.color, "Halb Krokodil, halb Elefant, ganz Strömung|Half crocodile, half elephant, all current", Faction.INDIEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.STEINHAUT, Power.RUECKSTOSS)),
    INDIEN_ELEFANT("Belagerungselefant|Siege Elephant", UnitStats(107f, 0.61f, 16.5f, DamageType.WUCHT, 3.6f, ArmorClass.SCHWER, Role.BELAGERER, 2.6f), Faction.INDIEN.color, "Wo er hintritt, war vorher eine Meinung|Where it steps there used to be an opinion", Faction.INDIEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.FURCHTAURA)),

    // ---------- Vietnamesische Fabelwesen ----------
    VIET_RONG("Rong-Wächter|Rong Warden", UnitStats(64f, 0.97f, 7f, DamageType.FEUER, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.VIETNAM.color, "Der Drache bringt Regen und Schutz|The dragon brings rain and protection", Faction.VIETNAM, 1, powers = listOf(Power.SCHUTZAURA)),
    VIET_LAC_SCHUETZE("Lạc-Schütze|Lac Archer", UnitStats(38f, 1.15f, 6.5f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1f), Faction.VIETNAM.color, "Die Zauberarmbrust von Cổ Loa löst mehrere Bolzen zugleich|The magic crossbow of Co Loa looses several bolts at once", Faction.VIETNAM, 1, powers = listOf(Power.MEHRFACH)),
    VIET_THAN_GEIST("Thần-Geist|Than Spirit", UnitStats(50f, 0.95f, 4.5f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.VIETNAM.color, "Ahnengeist: hilft, tadelt, geht durch Wände|Ancestral spirit: helps, scolds, walks through walls", Faction.VIETNAM, 1, powers = listOf(Power.HEILEN, Power.GESPENST)),
    VIET_NGHE("Nghê-Löwe|Nghe Lion", UnitStats(126f, 0.89f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.VIETNAM.color, "Der Steinlöwe am Tempeltor lässt niemanden vorbei|The stone lion at the temple gate lets nobody past", Faction.VIETNAM, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.SPOTT, Power.DORNEN)),
    VIET_PHUONG("Phượng-Wächter|Phoenix Warden", UnitStats(44f, 1.44f, 9f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.VIETNAM.color, "Jede verbrannte Feder wächst nach|Every burnt feather grows back", Faction.VIETNAM, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BRAND, Power.REGENERATION)),
    VIET_SON_TINH("Sơn-Tinh|Son Tinh", UnitStats(191f, 0.65f, 15.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.VIETNAM.color, "Der Berggott hob die Hügel höher als jede Flut|The mountain god raised the hills above every flood", Faction.VIETNAM, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.STEINHAUT, Power.BETAEUBEN)),
    VIET_BALLISTE("Balliste der Lạc|Ballista of the Lac", UnitStats(75f, 0.55f, 17.5f, DamageType.STICH, 5.6f, ArmorClass.SCHWER, Role.BELAGERER, 2.2f), Faction.VIETNAM.color, "Die Schildkrötenkralle im Abzug fehlt nie|The turtle claw in the trigger never misses", Faction.VIETNAM, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.MEHRFACH, Power.MAUERBRECHER)),

    // ---------- Slavische Fabelwesen ----------
    SLAW_BOGATYR("Bogatyr|Bogatyr", UnitStats(104f, 0.97f, 8f, DamageType.WUCHT, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.SLAWEN.color, "Ein Recke lädt den Feind höflich zum Kampf ein|A true hero politely invites the enemy to fight", Faction.SLAWEN, 1, powers = listOf(Power.SPOTT)),
    SLAW_RUSALKA("Rusalka|Rusalka", UnitStats(41f, 1.15f, 9f, DamageType.FROST, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.SLAWEN.color, "Singt am Ufer, und das Wasser greift zu|Sings by the shore, and the water grabs hold", Faction.SLAWEN, 1, powers = listOf(Power.VEREISEN)),
    SLAW_DOMOWOI("Domowoi|Domovoi", UnitStats(42f, 1.04f, 4f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.SLAWEN.color, "Der Hausgeist flickt alles und nimmt dafür Brei|The house spirit mends everything and takes porridge for it", Faction.SLAWEN, 1, powers = listOf(Power.HEILEN, Power.GENUEGSAM)),
    SLAW_TSCHORT("Tschort|Chort", UnitStats(89f, 1.07f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1f), Faction.SLAWEN.color, "Steht an der Kreuzung und zeigt den falschen Weg|Stands at the crossroads and points the wrong way", Faction.SLAWEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.VERWIRREN, Power.HINTERHALT)),
    SLAW_ALKONOST("Alkonost|Alkonost", UnitStats(42f, 1.38f, 9.5f, DamageType.SCHALL, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.SLAWEN.color, "Wer ihren Gesang hört, vergisst, wozu er kam|Whoever hears her song forgets why they came", Faction.SLAWEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.VERWIRREN, Power.ABSTAND)),
    SLAW_ZMEY("Zmey Gorynytsch|Zmey Gorynych", UnitStats(175f, 0.81f, 16f, DamageType.FEUER, 1.5f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.SLAWEN.color, "Drei Köpfe, drei Flammen. Abgeschlagene wachsen nach|Three heads, three flames. Lost ones grow back", Faction.SLAWEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.MEHRFACH, Power.REGENERATION)),
    SLAW_GESTELL("Belagerungsgestell|Siege Frame", UnitStats(87f, 0.55f, 17f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.4f), Faction.SLAWEN.color, "Balken, Seil, Stein und ein Gebet|Beam, rope, rock and a prayer", Faction.SLAWEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Japanische Fabelwesen ----------
    JAPAN_SAMURAI_ONI("Samurai-Oni|Samurai Oni", UnitStats(76f, 0.97f, 9.5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.3f), Faction.JAPAN.color, "Ein einziger Zug aus der Scheide|A single draw from the scabbard", Faction.JAPAN, 1, powers = listOf(Power.HINTERHALT)),
    JAPAN_YUMI("Yumi-Schütze|Yumi Archer", UnitStats(43f, 1.15f, 8.5f, DamageType.STICH, 4.2f, ArmorClass.LEICHT, Role.FERN, 1.6f), Faction.JAPAN.color, "Erst Atem, dann Pfeil, dann Stille|First breath, then arrow, then silence", Faction.JAPAN, 1, powers = listOf(Power.VOLLSTRECKER)),
    JAPAN_KITSUNE("Kitsune-Priesterin|Kitsune Priestess", UnitStats(49f, 1.14f, 4.5f, DamageType.HEILIG, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.JAPAN.color, "Neun Schwänze, mindestens zehn Geschichten|Nine tails, at least ten stories", Faction.JAPAN, 1, powers = listOf(Power.HEILEN, Power.VERWIRREN)),
    JAPAN_TENGU("Tengu|Tengu", UnitStats(83f, 1.25f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1f), Faction.JAPAN.color, "Sein Federfächer ruft den Bergwind|His feather fan calls the mountain wind", Faction.JAPAN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.AUSWEICHEN, Power.RUECKSTOSS)),
    JAPAN_ONMYOJI("Onmyoji|Onmyoji", UnitStats(46f, 1.15f, 11.5f, DamageType.BLITZ, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.JAPAN.color, "Klebt Papiersiegel auf die Schwertarme der Helden|Sticks paper seals on the heroes' sword arms", Faction.JAPAN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FLUCH)),
    JAPAN_SHUTEN("Shuten-Dōji|Shuten-doji", UnitStats(182f, 0.81f, 15f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.4f), Faction.JAPAN.color, "König der Oni, selten nüchtern, immer durstig|King of the oni, rarely sober, always thirsty", Faction.JAPAN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.LEBENSRAUB, Power.FURCHTAURA)),
    JAPAN_KANONE("Ōkuchi-Kanone|Great Cannon", UnitStats(73f, 0.55f, 27.5f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 3.2f), Faction.JAPAN.color, "Ihr Knall kommt vor der Kugel an|Her bang arrives before the ball does", Faction.JAPAN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BETAEUBEN)),

    // ---------- Märchen ----------
    MAER_KATER("Gestiefelter Kater|Puss in Boots", UnitStats(59f, 1.36f, 7f, DamageType.STICH, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.9f), Faction.MAERCHEN.color, "Im Stiefel steckt ein Fuß, in der Ausrede ein Graf|In the boot there is a foot, in the excuse there is a count", Faction.MAERCHEN, 1, powers = listOf(Power.AUSWEICHEN)),
    MAER_HEXENSCHUETZIN("Hexenschützin|Witch Archer", UnitStats(43f, 1.15f, 8f, DamageType.GIFT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.MAERCHEN.color, "Ein böser Blick und ein guter Schuss|An evil eye and a good shot", Faction.MAERCHEN, 1, powers = listOf(Power.FLUCH)),
    MAER_RUMPELSTILZCHEN("Rumpelstilzchen|Rumpelstiltskin", UnitStats(42f, 1.04f, 4f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.MAERCHEN.color, "Spinnt Stroh zu Gold, solange niemand fragt|Spins straw into gold as long as nobody asks", Faction.MAERCHEN, 1, powers = listOf(Power.SCHATZSUCHER, Power.HEILEN)),
    MAER_RIESE("Riese|Giant", UnitStats(168f, 0.67f, 14f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.7f), Faction.MAERCHEN.color, "Hat eine Bohnenstange und eine sehr kurze Geduld|Owns a beanstalk and very little patience", Faction.MAERCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUECKSTOSS)),
    MAER_PFEFFERKUCHEN("Pfefferkuchen-Schleuderer|Gingerbread Slinger", UnitStats(38f, 1.15f, 3.5f, DamageType.HIEB, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.MAERCHEN.color, "Wirft Lebkuchen: Freunde essen, Feinde bluten|Throws gingerbread: friends eat, foes bleed", Faction.MAERCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.HEILAURA)),
    MAER_DRACHE("Märchendrache|Fairy Tale Dragon", UnitStats(162f, 0.81f, 14.5f, DamageType.FEUER, 1.6f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.MAERCHEN.color, "Wohnt in jeder Gutenachtgeschichte ganz hinten|Lives at the very back of every bedtime story", Faction.MAERCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.FURCHTAURA)),
    MAER_OFENKATAPULT("Ofenkatapult|Stove Catapult", UnitStats(68f, 0.55f, 20f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.MAERCHEN.color, "Die Hexe ist raus, der Ofen ist noch heiß|The witch is out, the oven is still hot", Faction.MAERCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BRAND)),

    // ---------- Irische Fabelwesen ----------
    IRL_LEPRECHAUN("Leprechaun-Krieger|Leprechaun Warrior", UnitStats(55f, 1.31f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1f), Faction.IRLAND.color, "Zieht gefallenen Helden zuerst die Stiefel und dann das Gold aus|Takes the fallen heroes' boots first and then their gold", Faction.IRLAND, 1, powers = listOf(Power.GOLDGIER)),
    IRL_BANSHEE("Banshee|Banshee", UnitStats(44f, 1.15f, 8.5f, DamageType.SCHALL, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.IRLAND.color, "Ihr Schrei kündigt einen Tod an. Meistens deinen|Her wail announces a death. Usually yours", Faction.IRLAND, 1, powers = listOf(Power.VERWIRREN)),
    IRL_DRUIDE("Druide|Druid", UnitStats(50f, 0.95f, 4.5f, DamageType.BLITZ, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.IRLAND.color, "Mistel, Sichel und gute Beziehungen zum Gewitter|Mistletoe, sickle and good relations with thunderstorms", Faction.IRLAND, 1, powers = listOf(Power.HEILEN, Power.KETTENBLITZ)),
    IRL_FOMORI("Fomori|Fomori", UnitStats(136f, 0.8f, 12f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.IRLAND.color, "Aus der See, mit einem Arm, einem Bein und viel Wucht|From the sea, with one arm, one leg and plenty of force", Faction.IRLAND, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BETAEUBEN)),
    IRL_SIDHE("Sidhe-Bogenschütze|Sidhe Archer", UnitStats(40f, 1.49f, 6f, DamageType.DUNKEL, 4f, ArmorClass.GEIST, Role.FERN, 1.4f), Faction.IRLAND.color, "Ein Fuß im Hügel, einer im Nebel|One foot in the hill, one in the mist", Faction.IRLAND, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GESPENST, Power.ABSTAND)),
    IRL_BALOR("Balor|Balor", UnitStats(172f, 0.69f, 20f, DamageType.FEUER, 2.4f, ArmorClass.SCHWER, Role.FRONT, 1.9f), Faction.IRLAND.color, "Vier Mann heben sein Lid, danach steht niemand mehr|Four men lift his eyelid, and then nobody is left standing", Faction.IRLAND, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FURCHTAURA, Power.VOLLSTRECKER)),
    IRL_FIRBOLG_SCHLEUDER("Steinschleuder der Firbolg|Firbolg Sling", UnitStats(87f, 0.55f, 15.5f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.2f), Faction.IRLAND.color, "Hat Irland umgegraben und die Steine behalten|Dug up all of Ireland and kept the stones", Faction.IRLAND, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Lovecraft ----------
    LOVE_TIEFENWESEN("Tiefenwesen|Deep One", UnitStats(83f, 0.97f, 8f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.LOVECRAFT.color, "Altert nicht, trocknet nur|Does not age, only dries out", Faction.LOVECRAFT, 1, powers = listOf(Power.REGENERATION)),
    LOVE_STERNENSCHRECK("Sternenschreck|Star Spawn", UnitStats(43f, 1.15f, 8f, DamageType.DUNKEL, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LOVECRAFT.color, "Hat zu viele Winkel, um hinzusehen|Has too many angles to look at", Faction.LOVECRAFT, 1, powers = listOf(Power.VERWIRREN)),
    LOVE_KULTIST("Kultist|Cultist", UnitStats(59f, 0.95f, 6f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.LOVECRAFT.color, "Sein Gesang hat keine Vokale|His chant has no vowels", Faction.LOVECRAFT, 1, powers = listOf(Power.KRIEGSGESANG)),
    LOVE_SHOGGOTH("Shoggoth|Shoggoth", UnitStats(143f, 0.76f, 12f, DamageType.GIFT, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.4f), Faction.LOVECRAFT.color, "Eine Masse aus Augen, die sich wieder schließt|A mass of eyes that closes up again", Faction.LOVECRAFT, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.REGENERATION, Power.GIFTZAHN)),
    LOVE_MIGO("Mi-Go-Schütze|Mi-Go Shooter", UnitStats(42f, 1.38f, 9.5f, DamageType.BLITZ, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LOVECRAFT.color, "Sammelt Gehirne, am liebsten unbenutzte|Collects brains, unused ones for preference", Faction.LOVECRAFT, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BETAEUBEN, Power.ABSTAND)),
    LOVE_BYAKHEE("Byakhee|Byakhee", UnitStats(140f, 1.09f, 12f, DamageType.DUNKEL, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1f), Faction.LOVECRAFT.color, "Kommt zwischen den Sternen hervor, wenn man falsch pfeift|Comes out from between the stars if you whistle wrong", Faction.LOVECRAFT, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.HINTERHALT, Power.SEELENFRESSER)),
    LOVE_KATAPULT("Katapult der Älteren|Catapult of the Elder", UnitStats(73f, 0.55f, 21.5f, DamageType.DUNKEL, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.LOVECRAFT.color, "Was es wirft, war schon vor der Welt da|What it throws was there before the world", Faction.LOVECRAFT, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.VERWIRREN)),

    // ---------- Gnome ----------
    GNOM_INGENIEUR("Gnom-Ingenieur|Gnome Engineer", UnitStats(59f, 0.97f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1f), Faction.GNOME.color, "Findet an jedem Bauwerk die eine falsche Schraube|Finds the one wrong screw in every structure", Faction.GNOME, 1, powers = listOf(Power.MAUERBRECHER, Power.GENUEGSAM)),
    GNOM_ZAHRADSCHUETZE("Zahnradschütze|Cog Shooter", UnitStats(43f, 1.15f, 5f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 0.9f), Faction.GNOME.color, "Zahnräder fliegen selten allein|Cogs rarely fly alone", Faction.GNOME, 1, powers = listOf(Power.MEHRFACH)),
    GNOM_ALCHEMIST("Alchemist|Alchemist", UnitStats(52f, 0.95f, 5f, DamageType.GIFT, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.GNOME.color, "Der Trank hilft allen, der Geruch auch|The potion helps everyone, and so does the smell", Faction.GNOME, 1, powers = listOf(Power.HEILAURA)),
    GNOM_KAMPFGNOM("Kampfgnom|Battle Gnome", UnitStats(80f, 1.11f, 8f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 0.9f), Faction.GNOME.color, "Klein genug, um unter dem Schild anzufangen|Small enough to start below the shield", Faction.GNOME, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.AUSWEICHEN, Power.VOLLSTRECKER)),
    GNOM_BLASROHR("Blasrohrschütze|Blowpipe Gnome", UnitStats(40f, 1.38f, 8.5f, DamageType.GIFT, 4f, ArmorClass.LEICHT, Role.FERN, 1.2f), Faction.GNOME.color, "Ein leises Pfft und ein sehr langer Abend|A soft pfft and a very long evening", Faction.GNOME, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.ABSTAND)),
    GNOM_AUTOMATON("Automaton-Gnom|Automaton Gnome", UnitStats(186f, 0.69f, 16f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.4f), Faction.GNOME.color, "Läuft bis zum Ende und geht dann laut|Runs until the end, then goes out loudly", Faction.GNOME, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.STEINHAUT, Power.TODESKNALL)),
    GNOM_MOERSER("Gnom-Mörser|Gnome Mortar", UnitStats(71f, 0.55f, 24.5f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.9f), Faction.GNOME.color, "Berechnet jede Flugbahn bis auf die letzte Katastrophe|Calculates every trajectory down to the last disaster", Faction.GNOME, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BETAEUBEN)),

    // ---------- Zwerge ----------
    ZWERG_KRIEGER("Zwergenkrieger|Dwarf Warrior", UnitStats(89f, 0.87f, 8f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.ZWERGE.color, "Ein Fass mit Axt und Ehrgefühl|A barrel with an axe and a sense of honour", Faction.ZWERGE, 1, powers = listOf(Power.STEINHAUT)),
    ZWERG_ARMBRUST("Armbrustzwerg|Dwarf Crossbow", UnitStats(48f, 0.98f, 10f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.7f), Faction.ZWERGE.color, "Schießt Trollen seit Generationen ins Knie|Has been shooting trolls in the knee for generations", Faction.ZWERGE, 1, powers = listOf(Power.RIESENTOETER)),
    ZWERG_RUNENSCHMIED("Runenschmied|Rune Smith", UnitStats(59f, 0.95f, 7.5f, DamageType.BLITZ, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.ZWERGE.color, "Seine Runen machen aus Hemden Harnische|His runes turn shirts into plate", Faction.ZWERGE, 1, powers = listOf(Power.SCHUTZAURA)),
    ZWERG_EISEN("Eisenzwerg|Iron Dwarf", UnitStats(133f, 0.71f, 10f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.ZWERGE.color, "Hat einen Bart aus Draht und weicht nicht|Has a beard of wire and does not budge", Faction.ZWERGE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.STEINHAUT, Power.SPOTT)),
    ZWERG_FELSSCHUETZE("Felsschütze|Stone Shot", UnitStats(51f, 1.03f, 13f, DamageType.WUCHT, 4f, ArmorClass.LEICHT, Role.FERN, 1.7f), Faction.ZWERGE.color, "Kennt den Stein und weiß, wo er hingehört|Knows the stone and knows where it belongs", Faction.ZWERGE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BETAEUBEN)),
    ZWERG_ZWEIKLINGE("Zweiklingen-Zwerg|Twinblade Dwarf", UnitStats(137f, 0.81f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 0.7f), Faction.ZWERGE.color, "Zwei Äxte, weil eine beleidigt wäre|Two axes, because one would feel insulted", Faction.ZWERGE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.SPALTHIEB, Power.BLUTRAUSCH)),
    ZWERG_BALLISTE("Zwergenballiste|Dwarf Ballista", UnitStats(75f, 0.55f, 21.5f, DamageType.STICH, 5.4f, ArmorClass.SCHWER, Role.BELAGERER, 2.4f), Faction.ZWERGE.color, "Gebaut, um Drachen vom Himmel zu bitten|Built to ask dragons down from the sky", Faction.ZWERGE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.RIESENTOETER, Power.MAUERBRECHER)),

    // ---------- Drachen ----------
    DRACH_BRUT("Drachenbrut|Dragon Spawn", UnitStats(64f, 0.97f, 9f, DamageType.FEUER, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.DRACHEN.color, "Hat noch keine Flügel, aber schon Husten|Has no wings yet but already a cough", Faction.DRACHEN, 1, powers = listOf(Power.BRAND)),
    DRACH_FLAMMENFLUEGEL("Flammenflügel|Flamewing", UnitStats(38f, 1.49f, 8f, DamageType.FEUER, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.DRACHEN.color, "Zündet im Vorbeiflug|Sets things alight in passing", Faction.DRACHEN, 1, powers = listOf(Power.ABSTAND)),
    DRACH_SCHUPPENHUETER("Schuppenhüter|Scale Warden", UnitStats(59f, 0.95f, 6.5f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.DRACHEN.color, "Verteilt alte Schuppen als Schilde|Hands out old scales as shields", Faction.DRACHEN, 1, powers = listOf(Power.SCHUTZAURA)),
    DRACH_LINDWURM("Lindwurm|Lindworm", UnitStats(120f, 0.89f, 9.5f, DamageType.FEUER, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.DRACHEN.color, "Flügellos, schlecht gelaunt, giftig|Wingless, ill-tempered, venomous", Faction.DRACHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.STEINHAUT, Power.GIFTZAHN)),
    DRACH_WYVERN("Wyvern|Wyvern", UnitStats(43f, 1.49f, 8.5f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.DRACHEN.color, "Der Stachel am Schwanz ist die höfliche Seite|The sting on the tail is the polite end", Faction.DRACHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.AUSWEICHEN)),
    DRACH_URDRACHE("Urdrache|Elder Dragon", UnitStats(186f, 0.77f, 17f, DamageType.FEUER, 1.8f, ArmorClass.SCHWER, Role.FRONT, 1.7f), Faction.DRACHEN.color, "Schläft auf Gold und wacht nur für mehr Gold auf|Sleeps on gold and only wakes up for more gold", Faction.DRACHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.GOLDGIER)),
    DRACH_MOERSER("Drachenmörser|Dragon Mortar", UnitStats(65f, 0.55f, 19f, DamageType.FEUER, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.DRACHEN.color, "Gefüllt mit dem, was Drachen nachts hochhusten|Filled with what dragons cough up at night", Faction.DRACHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BRAND)),

    // ---------- Tiermenschen ----------
    TIER_WOLFSMENSCH("Wolfsmensch|Werewolf", UnitStats(70f, 1.26f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.95f), Faction.TIERMENSCHEN.color, "Allein ein Wolf, im Rudel ein Problem|Alone a wolf, in a pack a problem", Faction.TIERMENSCHEN, 1, powers = listOf(Power.RUDEL)),
    TIER_FALKENMENSCH("Falkenmensch|Falconer", UnitStats(36f, 1.49f, 8f, DamageType.STICH, 4.1f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.TIERMENSCHEN.color, "Sieht die Maus, den Helden und die Lücke im Panzer|Sees the mouse, the hero and the gap in the armour", Faction.TIERMENSCHEN, 1, powers = listOf(Power.SCHARFSCHUETZE)),
    TIER_BAERENSCHAMANE("Bärenschamane|Bear Shaman", UnitStats(76f, 0.95f, 4f, DamageType.FEUER, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.TIERMENSCHEN.color, "Honig auf die Wunde, Pranke auf den Feind|Honey on the wound, paw on the foe", Faction.TIERMENSCHEN, 1, powers = listOf(Power.HEILEN)),
    TIER_STIERMENSCH("Stiermensch|Minotaur", UnitStats(121f, 0.93f, 11f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.4f), Faction.TIERMENSCHEN.color, "Kennt jeden Gang und nimmt den geraden|Knows every corridor and takes the straight one", Faction.TIERMENSCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUECKSTOSS, Power.BETAEUBEN)),
    TIER_SCHLANGENMENSCH("Schlangenmensch|Serpentfolk", UnitStats(46f, 1.15f, 9.5f, DamageType.GIFT, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.TIERMENSCHEN.color, "Ihr Blick lähmt, ihr Pfeil erledigt den Rest|Her gaze paralyses, her arrow does the rest", Faction.TIERMENSCHEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.VEREISEN)),
    TIER_LOEWENMENSCH("Löwenmensch|Lionfolk", UnitStats(139f, 0.97f, 12.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.TIERMENSCHEN.color, "Brüllt einmal, und die erste Reihe wird zur zweiten|Roars once, and the front rank becomes the second", Faction.TIERMENSCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FURCHTAURA, Power.SPALTHIEB)),
    TIER_ELEFANTENWERFER("Elefantenwerfer|Elephant Sling", UnitStats(97f, 0.55f, 17.5f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.6f), Faction.TIERMENSCHEN.color, "Wirft mit dem Rüssel und vergisst kein Ziel|Throws with its trunk and never forgets a target", Faction.TIERMENSCHEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Gremlins ----------
    GREM_SCHRAUBER("Gremlin-Schrauber|Gremlin Tinkerer", UnitStats(53f, 1.26f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.9f), Faction.GREMLINS.color, "Baut alles auseinander, am liebsten fremde Geräte|Takes everything apart, other people's devices for preference", Faction.GREMLINS, 1, powers = listOf(Power.MAUERBRECHER)),
    GREM_SCHRAUBENSCHUETZE("Schraubenschütze|Bolt Slinger", UnitStats(42f, 1.15f, 5f, DamageType.STICH, 3.6f, ArmorClass.LEICHT, Role.FERN, 0.9f), Faction.GREMLINS.color, "Schießt, was beim Basteln übrig blieb|Shoots whatever was left over from tinkering", Faction.GREMLINS, 1, powers = listOf(Power.MEHRFACH)),
    GREM_FUNKENSCHLOSSER("Funkenschlosser|Spark Tinker", UnitStats(52f, 0.95f, 5f, DamageType.BLITZ, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.GREMLINS.color, "Repariert Freunde mit Strom|Repairs friends with electricity", Faction.GREMLINS, 1, powers = listOf(Power.KETTENBLITZ, Power.HEILEN)),
    GREM_KETTENGREMLIN("Kettengremlin|Chain Gremlin", UnitStats(101f, 1.02f, 11.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.GREMLINS.color, "Hat sich selbst verheddert und macht das Beste daraus|Got himself tangled up and makes the best of it", Faction.GREMLINS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.BETAEUBEN, Power.DORNEN)),
    GREM_RAKETENWERFER("Raketenwerfer|Rocket Slinger", UnitStats(50f, 1.15f, 13.5f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.9f), Faction.GREMLINS.color, "Zielt ungefähr, trifft reichlich|Aims roughly, hits plenty", Faction.GREMLINS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FLAECHE)),
    GREM_MASCHINENGREMLIN("Maschinengremlin|Machine Gremlin", UnitStats(182f, 0.81f, 15.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.GREMLINS.color, "Der rote Knopf ist immer der richtige|The red button is always the right one", Faction.GREMLINS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.TODESKNALL, Power.KETTENBLITZ)),
    GREM_SCHROTTKATAPULT("Schrottkatapult|Scrap Catapult", UnitStats(68f, 0.55f, 17f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.1f), Faction.GREMLINS.color, "Alles ist Munition, wenn man es loslässt|Everything is ammunition if you let go of it", Faction.GREMLINS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.GENUEGSAM)),

    // ---------- Gargoyle ----------
    GARG_WAECHTER("Gargoyle-Wächter|Gargoyle Warden", UnitStats(79f, 0.87f, 8.5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.2f), Faction.GARGOYLE.color, "Steht so lange still, bis jemand zu nahe kommt|Stands perfectly still until somebody comes too close", Faction.GARGOYLE, 1, powers = listOf(Power.STEINHAUT)),
    GARG_STEINWERFER("Steinwerfer|Stone Thrower", UnitStats(48f, 1.15f, 9.5f, DamageType.WUCHT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.8f), Faction.GARGOYLE.color, "Wirft Teile des eigenen Dachs|Throws pieces of its own roof", Faction.GARGOYLE, 1, powers = listOf(Power.BETAEUBEN)),
    GARG_WASSERSPEIER("Wasserspeier|Gargoyle", UnitStats(40f, 0.95f, 3.5f, DamageType.FROST, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.GARGOYLE.color, "Kaltes Wasser für die Feinde, warmes für die Brut|Cold water for the foes, warm for the brood", Faction.GARGOYLE, 1, powers = listOf(Power.FROSTAURA, Power.HEILEN)),
    GARG_KIRCHENSCHRECK("Kirchenschreck|Cathedral Horror", UnitStats(95f, 0.89f, 11f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.GARGOYLE.color, "Lässt sich vom Turm fallen, wenn die Glocke schlägt|Drops from the tower when the bell strikes", Faction.GARGOYLE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FURCHTAURA, Power.HINTERHALT)),
    GARG_FLEDERMAUS("Fledermausschütze|Bat Archer", UnitStats(37f, 1.61f, 8.5f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1.2f), Faction.GARGOYLE.color, "Flattert, trifft, trinkt|Flutters, hits, drinks", Faction.GARGOYLE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.AUSWEICHEN, Power.LEBENSRAUB)),
    GARG_STEINRIESE("Steinriese|Stone Titan", UnitStats(226f, 0.57f, 17f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.7f), Faction.GARGOYLE.color, "Ein Strebepfeiler mit Ansichten|A buttress with opinions", Faction.GARGOYLE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.STEINHAUT, Power.RUECKSTOSS)),
    GARG_SCHLEUDER("Steinschleuder|Sling", UnitStats(72f, 0.55f, 19.5f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.3f), Faction.GARGOYLE.color, "Kirchenfenster inbegriffen|Church windows included", Faction.GARGOYLE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Golems ----------
    GOLEM_LEHM("Lehmgolem|Clay Golem", UnitStats(81f, 0.78f, 7f, DamageType.WUCHT, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.5f), Faction.GOLEMS.color, "Der Zettel im Mund befiehlt: Beschützen|The slip in its mouth commands: protect", Faction.GOLEMS, 1, powers = listOf(Power.SCHUTZAURA)),
    GOLEM_KRISTALL("Kristallgolem|Crystal Golem", UnitStats(42f, 1.03f, 8.5f, DamageType.FROST, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.GOLEMS.color, "Kalt gewachsen, kalt geblieben|Grown cold, stayed cold", Faction.GOLEMS, 1, powers = listOf(Power.VEREISEN)),
    GOLEM_RUNEN("Runengolem|Rune Golem", UnitStats(59f, 0.81f, 8f, DamageType.BLITZ, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.GOLEMS.color, "Auf seiner Stirn steht Wahrheit, und die hält|Truth is written on its forehead, and it holds", Faction.GOLEMS, 1, powers = listOf(Power.SCHUTZAURA)),
    GOLEM_EISEN("Eisengolem|Iron Golem", UnitStats(146f, 0.67f, 11.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.GOLEMS.color, "Rostet langsamer, als Helden altern|Rusts more slowly than heroes age", Faction.GOLEMS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.STEINHAUT)),
    GOLEM_OBSIDIAN("Obsidiangolem|Obsidian Golem", UnitStats(47f, 1.03f, 12f, DamageType.DUNKEL, 4f, ArmorClass.LEICHT, Role.FERN, 1.7f), Faction.GOLEMS.color, "Jeder Splitter ist ein neues Messer|Every splinter is a new knife", Faction.GOLEMS, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.SPALTHIEB, Power.DORNEN)),
    GOLEM_TITAN("Titanengolem|Titan Golem", UnitStats(239f, 0.53f, 19.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.9f), Faction.GOLEMS.color, "Der letzte Befehl war: weitergehen|The last order was: keep walking", Faction.GOLEMS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.STEINHAUT, Power.RIESENTOETER)),
    GOLEM_BELAGERUNG("Belagerungsgolem|Siege Golem", UnitStats(99f, 0.55f, 16f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.7f), Faction.GOLEMS.color, "Trägt das Katapult nicht, er ist es|Does not carry the catapult, it is the catapult", Faction.GOLEMS, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.MAUERBRECHER, Power.FLAECHE)),

    // ---------- Hühner ----------
    HUHN_KAMPF("Kampfhuhn|Battle Chicken", UnitStats(49f, 1.31f, 5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.7f), Faction.HUEHNER.color, "Ein Huhn ist lustig. Neun Hühner sind ein Urteil|One chicken is funny. Nine chickens are a verdict", Faction.HUEHNER, 1, powers = listOf(Power.RUDEL)),
    HUHN_EIWERFER("Eiwerfer|Egg Thrower", UnitStats(40f, 1.15f, 7.5f, DamageType.HIEB, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.1f), Faction.HUEHNER.color, "Eigelb im Visier|Egg yolk in the visor", Faction.HUEHNER, 1, powers = listOf(Power.BLENDEN)),
    HUHN_GLUCKE("Glucke|Broody Hen", UnitStats(68f, 0.95f, 5f, DamageType.SCHALL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.HUEHNER.color, "Setzt sich auf alles, was warm werden soll|Sits down on anything that needs warming", Faction.HUEHNER, 1, powers = listOf(Power.HEILAURA)),
    HUHN_HAHN("Hahn des Zorns|Rooster of Wrath", UnitStats(92f, 1.02f, 8f, DamageType.SCHALL, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1f), Faction.HUEHNER.color, "Kräht um vier Uhr früh, aus Prinzip|Crows at four in the morning, on principle", Faction.HUEHNER, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.KRIEGSGESANG, Power.BLUTRAUSCH)),
    HUHN_FEDERFLITZER("Federflitzer|Feather Dasher", UnitStats(36f, 1.84f, 6.5f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1f), Faction.HUEHNER.color, "Ist schon auf der anderen Straßenseite|Is already on the other side of the road", Faction.HUEHNER, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.ABSTAND, Power.AUSWEICHEN)),
    HUHN_RIESENKAPAUN("Riesenkapaun|Giant Capon", UnitStats(234f, 0.69f, 17.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.HUEHNER.color, "Zu groß für jeden Ofen, aber nicht feuerfest|Too big for any oven, but not fireproof", Faction.HUEHNER, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.SPOTT, Power.TODESKNALL)),
    HUHN_EIERKATAPULT("Eierkatapult|Egg Catapult", UnitStats(71f, 0.55f, 17.5f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.1f), Faction.HUEHNER.color, "Großpackung|Value pack", Faction.HUEHNER, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.BLENDEN)),

    // ---------- Tauben ----------
    TAUBE_STRASSE("Straßentaube|Street Pigeon", UnitStats(47f, 1.36f, 3.5f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.8f), Faction.TAUBEN.color, "Lebt von Krümeln und schlechter Laune|Lives on crumbs and bad temper", Faction.TAUBEN, 1, powers = listOf(Power.GENUEGSAM, Power.RUDEL)),
    TAUBE_BRIEF("Brieftaube|Carrier Pigeon", UnitStats(36f, 1.61f, 8f, DamageType.SCHALL, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.TAUBEN.color, "Überbringt schlechte Nachrichten persönlich|Delivers bad news in person", Faction.TAUBEN, 1, powers = listOf(Power.ABSTAND)),
    TAUBE_PRIESTER("Taubenpriester|Pigeon Priest", UnitStats(56f, 0.95f, 5f, DamageType.HEILIG, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.TAUBEN.color, "Gurrt, und die Wunden schämen sich|Coos, and the wounds feel ashamed", Faction.TAUBEN, 1, powers = listOf(Power.HEILAURA)),
    TAUBE_KAMPF("Kampftaube|Battle Pigeon", UnitStats(92f, 1.2f, 8f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 0.9f), Faction.TAUBEN.color, "Kommt von oben und hat kein Interesse an Brot|Comes from above and has no interest in bread", Faction.TAUBEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.HINTERHALT, Power.AUSWEICHEN)),
    TAUBE_STURM("Sturmlaube|Storm Dove", UnitStats(48f, 1.49f, 10.5f, DamageType.BLITZ, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.TAUBEN.color, "Saß zu lange auf der Oberleitung|Sat on the overhead line for too long", Faction.TAUBEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.KETTENBLITZ)),
    TAUBE_RIESE("Riesentaube|Giant Pigeon", UnitStats(198f, 0.81f, 15f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.4f), Faction.TAUBEN.color, "Das Denkmal hat Angst vor ihr|The statue is afraid of her", Faction.TAUBEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FURCHTAURA, Power.RUECKSTOSS)),
    TAUBE_KATAPULT("Taubenkatapult|Pigeon Catapult", UnitStats(69f, 0.55f, 20.5f, DamageType.GIFT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.TAUBEN.color, "Was es wirft, kennt jede Windschutzscheibe|Every windscreen knows what it throws", Faction.TAUBEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.GIFTZAHN)),

    // ---------- Liebeswesen ----------
    LIEBE_BACHANTIN("Bachantin|Bacchante", UnitStats(77f, 1.16f, 6.5f, DamageType.SCHALL, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.95f), Faction.LIEBESWESEN.color, "Tanzt, bis etwas reißt. Selten das Kleid|Dances until something tears. Rarely the dress", Faction.LIEBESWESEN, 1, powers = listOf(Power.BLUTRAUSCH)),
    LIEBE_SIRENE("Sirene|Siren", UnitStats(44f, 1.15f, 8f, DamageType.SCHALL, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LIEBESWESEN.color, "Ruft Seeleute beim Namen|Calls sailors by their names", Faction.LIEBESWESEN, 1, powers = listOf(Power.VERWIRREN)),
    LIEBE_SUCCUBUS("Succubus|Succubus", UnitStats(59f, 1.09f, 8f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.LIEBESWESEN.color, "Nimmt Kraft und hinterlässt Müdigkeit|Takes strength and leaves weariness behind", Faction.LIEBESWESEN, 1, powers = listOf(Power.LEBENSRAUB, Power.FLUCH)),
    LIEBE_LAMIA("Lamia|Lamia", UnitStats(107f, 0.89f, 8.5f, DamageType.GIFT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.LIEBESWESEN.color, "Oben Lächeln, unten Schlange|A smile on top, a serpent below", Faction.LIEBESWESEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.LEBENSRAUB)),
    LIEBE_NYMPHE("Nymphe|Nymph", UnitStats(46f, 1.38f, 9.5f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LIEBESWESEN.color, "Solange ihre Quelle fließt, heilt sie|As long as her spring flows, she heals", Faction.LIEBESWESEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.REGENERATION, Power.BLENDEN)),
    LIEBE_ERINYE("Erinye|Erinys", UnitStats(156f, 1.01f, 13.5f, DamageType.STICH, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.1f), Faction.LIEBESWESEN.color, "Die Rache vergisst nicht und verzeiht keine Wunde|Vengeance does not forget and forgives no wound", Faction.LIEBESWESEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.VOLLSTRECKER, Power.SEUCHE)),
    LIEBE_KATAPULT("Sehnsuchtskatapult|Longing Catapult", UnitStats(70f, 0.55f, 20.5f, DamageType.DUNKEL, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.LIEBESWESEN.color, "Trifft mitten ins Herz, der Rest nebenan|Hits right in the heart, the rest next door", Faction.LIEBESWESEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.FLUCH)),

    // Lateinamerikanische Fabelwesen: Jade, Jaguare und der Blutzehnt
    LAT_NAHUAL("Nahual|Nahual", UnitStats(69f, 1.26f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1f), Faction.LATEINAMERIKA.color, "Mensch bei Tag, Jaguar im richtigen Moment|Human by day, jaguar at the right moment", Faction.LATEINAMERIKA, 1, powers = listOf(Power.HINTERHALT)),
    LAT_CHUPACABRA("Chupacabra|Chupacabra", UnitStats(37f, 1.44f, 8.5f, DamageType.GIFT, 2.8f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LATEINAMERIKA.color, "Heute ohne Ziege|No goat today", Faction.LATEINAMERIKA, 1, powers = listOf(Power.LEBENSRAUB)),
    LAT_CURANDERA("Curandera|Curandera", UnitStats(44f, 0.95f, 4f, DamageType.GIFT, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.LATEINAMERIKA.color, "Kräuter, Rauch und ein Ei gegen den bösen Blick|Herbs, smoke and an egg against the evil eye", Faction.LATEINAMERIKA, 1, powers = listOf(Power.HEILEN, Power.GENUEGSAM)),
    LAT_SIHUANABA("Sihuanaba|Sihuanaba", UnitStats(40f, 1.32f, 7.5f, DamageType.SCHALL, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.LATEINAMERIKA.color, "Von hinten schön. Dann dreht sie sich um|Lovely from behind. Then she turns around", Faction.LATEINAMERIKA, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FURCHTAURA, Power.VERWIRREN)),
    LAT_ALEBRIJE("Alebrije|Alebrije", UnitStats(104f, 1.02f, 9.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.LATEINAMERIKA.color, "Ein Fiebertraum in allen Farben|A fever dream in every colour", Faction.LATEINAMERIKA, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.AUSWEICHEN, Power.BLENDEN)),
    LAT_CIPACTLI("Cipactli|Cipactli", UnitStats(210f, 0.73f, 16.5f, DamageType.FEUER, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.LATEINAMERIKA.color, "An jedem Gelenk ein Maul, und alle haben Hunger|A mouth at every joint, and all of them are hungry", Faction.LATEINAMERIKA, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.DORNEN, Power.SEELENFRESSER)),
    LAT_CAMAZOTZ("Camazotz|Camazotz", UnitStats(66f, 0.77f, 20.5f, DamageType.DUNKEL, 4.2f, ArmorClass.SCHWER, Role.BELAGERER, 2.2f), Faction.LATEINAMERIKA.color, "Die Todesfledermaus nimmt den Kopf zuerst|The death bat takes the head first", Faction.LATEINAMERIKA, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.LEBENSRAUB)),

    // Bayerische Fabelwesen: Brezn, Grant und Wolpertinger
    BAY_WOLPERTINGER("Wolpertinger|Wolpertinger", UnitStats(61f, 1.36f, 7f, DamageType.STICH, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1f), Faction.BAYERN.color, "Hase, Reh, Ente und keiner hat ihn je erwischt|Hare, deer, duck, and nobody ever caught one", Faction.BAYERN, 1, powers = listOf(Power.AUSWEICHEN)),
    BAY_ALP("Alp|Alp", UnitStats(44f, 1.15f, 8.5f, DamageType.DUNKEL, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.BAYERN.color, "Setzt sich nachts auf die Brust|Sits down on your chest at night", Faction.BAYERN, 1, powers = listOf(Power.FLUCH)),
    BAY_MOOSMANDL("Moosmandl|Moss Man", UnitStats(40f, 0.85f, 4f, DamageType.GIFT, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.BAYERN.color, "Braucht nur Regen und seine Ruhe|Needs only rain and some peace and quiet", Faction.BAYERN, 1, powers = listOf(Power.HEILEN, Power.GENUEGSAM)),
    BAY_TATZELWURM("Tatzelwurm|Tatzelwurm", UnitStats(122f, 0.89f, 10f, DamageType.GIFT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.BAYERN.color, "Vorn Katze, hinten Schlange, überall schlecht drauf|Cat in front, snake behind, grumpy all over", Faction.BAYERN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.GIFTZAHN, Power.DORNEN)),
    BAY_HABERGEISS("Habergeiß|Habergeiss", UnitStats(39f, 1.15f, 8.5f, DamageType.SCHALL, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.BAYERN.color, "Dreibeinig, und man hört jedes Bein einzeln|Three-legged, and you hear every leg separately", Faction.BAYERN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FURCHTAURA, Power.BETAEUBEN)),
    BAY_PERCHT("Percht|Percht", UnitStats(155f, 0.81f, 14f, DamageType.FROST, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.BAYERN.color, "Treibt den Winter aus und die Helden gleich mit|Drives out winter and the heroes along with it", Faction.BAYERN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FROSTAURA, Power.FURCHTAURA)),
    BAY_WASSERMANN("Wassermann|Water Man", UnitStats(71f, 0.55f, 20.5f, DamageType.FROST, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.5f), Faction.BAYERN.color, "Zieht dich am Hemd in den Weiher|Pulls you into the pond by your shirt", Faction.BAYERN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.VEREISEN)),

    // ---------- Pfotenreich: Tiere, die sich Menschen halten ----------
    PFOT_DACKEL("Dackelkavallerist|Dachshund Trooper", UnitStats(71f, 1.07f, 7f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.9f), Faction.PFOTENREICH.color, "Hält sich für einen sehr großen Hund|Thinks he is a very large dog", Faction.PFOTENREICH, 1, powers = listOf(Power.SPOTT)),
    PFOT_KATZE("Vasenkatze|Vase Cat", UnitStats(40f, 1.32f, 8f, DamageType.WUCHT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.6f), Faction.PFOTENREICH.color, "Schiebt die Vase vom Tisch. Mit Absicht|Pushes the vase off the table. On purpose", Faction.PFOTENREICH, 1, powers = listOf(Power.BETAEUBEN, Power.ABSTAND)),
    PFOT_MOPS("Doktor Mops|Doctor Pug", UnitStats(57f, 0.85f, 5.5f, DamageType.GIFT, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.PFOTENREICH.color, "Schnauft, schleckt und rechnet privat ab|Wheezes, licks and bills privately", Faction.PFOTENREICH, 1, powers = listOf(Power.HEILEN)),
    PFOT_MENSCH("Mensch an der Leine|Human on a Leash", UnitStats(128f, 0.89f, 9.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.PFOTENREICH.color, "Folgt aufs Wort, in der Gruppe sogar gern|Obeys on command, in a group even gladly", Faction.PFOTENREICH, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUDEL)),
    PFOT_HAMSTER("Hamstergrenadier|Hamster Grenadier", UnitStats(35f, 1.38f, 11f, DamageType.FEUER, 4f, ArmorClass.LEICHT, Role.FERN, 1.7f), Faction.PFOTENREICH.color, "In der linken Backe Granaten, in der rechten Gold|Grenades in the left cheek, gold in the right", Faction.PFOTENREICH, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.FLAECHE, Power.SCHATZSUCHER)),
    PFOT_DOGGE("Gräfin Dogge|Countess Great Dane", UnitStats(176f, 0.85f, 13.5f, DamageType.SCHALL, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.3f), Faction.PFOTENREICH.color, "Adel verpflichtet, vor allem die anderen|Nobility obliges, everyone else above all", Faction.PFOTENREICH, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FURCHTAURA, Power.SCHUTZAURA)),
    PFOT_STOECKCHEN("Stöckchenkatapult|Stick Catapult", UnitStats(73f, 0.55f, 18f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.1f), Faction.PFOTENREICH.color, "Und hol!|And fetch!", Faction.PFOTENREICH, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    // ---------- Dynastie des Skarabäus ----------
    AEGY_MUMIE("Wickelwächter|Wrapped Guard", UnitStats(88f, 0.78f, 8.5f, DamageType.WUCHT, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.4f), Faction.AEGYPTEN.color, "Für die Ewigkeit gewickelt|Wrapped for eternity", Faction.AEGYPTEN, 1, powers = listOf(Power.WIEDERKEHR)),
    AEGY_SKARABAEUS("Skarabäenhirte|Scarab Herder", UnitStats(42f, 1.15f, 8f, DamageType.GIFT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.AEGYPTEN.color, "Seine Herde passt in einen Ärmel|His herd fits into one sleeve", Faction.AEGYPTEN, 1, powers = listOf(Power.GIFTZAHN)),
    AEGY_SCHREIBER("Totenschreiber|Scribe of the Dead", UnitStats(49f, 0.95f, 4.5f, DamageType.DUNKEL, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.AEGYPTEN.color, "Schreibt Namen auf und streicht andere durch|Writes some names down and crosses others out", Faction.AEGYPTEN, 1, powers = listOf(Power.FLUCH, Power.HEILEN)),
    AEGY_ANUBIS("Anubiswache|Anubis Guard", UnitStats(112f, 0.89f, 10.5f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.2f), Faction.AEGYPTEN.color, "Wiegt dein Herz, und es ist zu schwer|Weighs your heart, and it is too heavy", Faction.AEGYPTEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.VOLLSTRECKER, Power.SEUCHE)),
    AEGY_BASTET("Bastetjägerin|Bastet Huntress", UnitStats(39f, 1.67f, 7f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1.1f), Faction.AEGYPTEN.color, "Landet immer auf den Füßen und im Ziel|Always lands on her feet and on target", Faction.AEGYPTEN, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.AUSWEICHEN, Power.SCHARFSCHUETZE)),
    AEGY_SPHINX("Schlecht gelaunte Sphinx|Grumpy Sphinx", UnitStats(196f, 0.69f, 15.5f, DamageType.HEILIG, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.AEGYPTEN.color, "Stellt ein Rätsel und ist mit keiner Antwort zufrieden|Asks a riddle and is happy with no answer", Faction.AEGYPTEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.VERWIRREN, Power.STEINHAUT)),
    AEGY_OBELISK("Obeliskschleuder|Obelisk Thrower", UnitStats(86f, 0.55f, 21.5f, DamageType.WUCHT, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 3.1f), Faction.AEGYPTEN.color, "Steht für die Götter und fällt auf die Feinde|Stands for the gods and falls on the foes", Faction.AEGYPTEN, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE, Power.MAUERBRECHER)),

    // ---------- Pfützlinge ----------
    PFUE_KAULQUAPPE("Quappe mit Topfhelm|Tadpole in a Pot Helmet", UnitStats(50f, 1.12f, 6.5f, DamageType.STICH, 1.1f, ArmorClass.LEICHT, Role.FRONT, 0.95f), Faction.PFUETZLINGE.color, "Der Topf ist zu groß, der Mut auch|The pot is too big, and so is the courage", Faction.PFUETZLINGE, 1, powers = listOf(Power.RUDEL)),
    PFUE_SPUCKLING("Spuckling|Spitling", UnitStats(45f, 1.15f, 8.5f, DamageType.GIFT, 3.6f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.PFUETZLINGE.color, "Spuckt auf Wunden. Es hilft nicht|Spits on wounds. It does not help", Faction.PFUETZLINGE, 1, powers = listOf(Power.SEUCHE)),
    PFUE_AXOLOTL("Schwester Axolotl|Nurse Axolotl", UnitStats(54f, 0.95f, 5f, DamageType.FROST, 2.5f, ArmorClass.GEIST, Role.STUETZE, 1.5f), Faction.PFUETZLINGE.color, "Verliert ein Bein und wächst zwei Argumente nach|Loses a leg and grows back two arguments", Faction.PFUETZLINGE, 1, powers = listOf(Power.HEILEN, Power.REGENERATION)),
    PFUE_MANTEL("Drei in einem Mantel|Three in a Coat", UnitStats(120f, 0.89f, 7f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 0.8f), Faction.PFUETZLINGE.color, "Drei Gegner, ein Mantel, sechs Fäuste|Three opponents, one coat, six fists", Faction.PFUETZLINGE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.MEHRFACH)),
    PFUE_SEIFE("Seifenbläserin|Bubble Blower", UnitStats(52f, 1.32f, 9.5f, DamageType.SCHALL, 4f, ArmorClass.LEICHT, Role.FERN, 1.4f), Faction.PFUETZLINGE.color, "Blasen in den Augen, Seife unter den Stiefeln|Bubbles in the eyes, soap under the boots", Faction.PFUETZLINGE, 2, Tech.FALLENBAU, BuildingType.MUSTERUNG, powers = listOf(Power.RUECKSTOSS, Power.BLENDEN)),
    PFUE_MUTTER("Mama Unke|Mama Toad", UnitStats(205f, 0.65f, 15.5f, DamageType.WUCHT, 1.1f, ArmorClass.SCHWER, Role.FRONT, 1.5f), Faction.PFUETZLINGE.color, "Niemand fasst ihre Kinder an|Nobody touches her children", Faction.PFUETZLINGE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.HEILAURA, Power.SPOTT)),
    PFUE_EIMER("Eimerschleuder|Bucket Catapult", UnitStats(75f, 0.55f, 19.5f, DamageType.FROST, 4.8f, ArmorClass.SCHWER, Role.BELAGERER, 2.2f), Faction.PFUETZLINGE.color, "Ein Eimer Teich, kostenlos|A bucket of pond, free of charge", Faction.PFUETZLINGE, 3, Tech.WURZELBUND, BuildingType.BELAGERUNGSWERK, powers = listOf(Power.FLAECHE)),

    /** Kein Brutkörper: ein Knappe, der die Seiten gewechselt hat (siehe Ereignis „Der Überläufer“). */
    /** Der Vorbote: kein Brutkörper, sondern der Held des Bundes (siehe [Herald]). */
    VORBOTE("Vorbote|Herald", UnitStats(260f, 1.15f, 20f, DamageType.HIEB, 1.4f, ArmorClass.SCHWER, Role.FRONT, 1.0f), 0xFFFFD040.toInt(), "Kämpft mit, steigt auf, sammelt Gefolge|Fights, levels up, gathers a retinue", roster = false),
    UEBERLAEUFER("Überläufer|Deserter", UnitStats(85f, 0.9f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT), 0xFF8A6AC0.toInt(), "Ehemaliger Knappe, schwere Rüstung|Former squire, heavy armour", roster = false, powers = listOf(Power.RIESENTOETER)),

    // ---------- Sagenhafte Wesen: nur über das Ritual am Fusionsaltar, nie in der Brutkammer ----------
    LEG_EINHORN("Einhorn|Unicorn", UnitStats(400f, 1.2f, 30f, DamageType.HEILIG, 1.3f, ArmorClass.GEIST, Role.FRONT, 1.0f), 0xFFFFF0B0.toInt(), "Heilt die Brut um sich herum|Heals the brood around it", Faction.ELFEN, 4, roster = false, powers = listOf(Power.LICHTHEILUNG)),
    LEG_DSCHINN("Dschinn|Genie", UnitStats(320f, 1.35f, 40f, DamageType.BLITZ, 4.6f, ArmorClass.GEIST, Role.FERN, 1.4f), 0xFF6AD0FF.toInt(), "Erfüllt Wünsche und schenkt laufend Essenz|Grants wishes and keeps giving essence", Faction.INDIEN, 4, roster = false, powers = listOf(Power.WUNSCH, Power.ABSTAND)),
    LEG_PHOENIX("Phönix|Phoenix", UnitStats(360f, 1.25f, 36f, DamageType.FEUER, 3.8f, ArmorClass.GEIST, Role.FERN, 1.2f), 0xFFFF7A30.toInt(), "Steht einmal aus der eigenen Asche wieder auf|Rises from its own ashes once", Faction.VIETNAM, 4, roster = false, powers = listOf(Power.AUFERSTEHUNG, Power.ABSTAND)),
    LEG_LEVIATHAN("Leviathan|Leviathan", UnitStats(700f, 0.7f, 34f, DamageType.WUCHT, 1.6f, ArmorClass.SCHWER, Role.BELAGERER, 2.6f), 0xFF3A8AA8.toInt(), "Walzt ganze Reihen platt, Flächenschaden|Flattens whole ranks, area damage", Faction.LOVECRAFT, 4, roster = false, powers = listOf(Power.FLAECHE, Power.FURCHTAURA)),

    /** Kein Brutkörper: wird an der Bekehrungskanzel angeworben (siehe [Conversion]). */
    BEKEHRER("Bekehrer|Converter", UnitStats(140f, 1.05f, 9f, DamageType.DUNKEL, 2.6f, ArmorClass.GEIST, Role.STUETZE, 1.6f), 0xFFE8D060.toInt(), "Bekehrt geschwächte Helden, sie laufen über|Converts weakened heroes into defectors", Faction.BUND, 3, Tech.GESANGSKUNST, roster = false, powers = listOf(Power.BEKEHREN, Power.HEILEN));
    val label: String get() = bi(labelRaw)
    /** Ein Satz aus der Sage. */
    val info: String get() = bi(infoRaw)
    internal val powerBits: Long = powers.fold(0L) { m, p -> m or p.bit }
}

/** Körper, die in der Brutkammer schlüpfen können. */
val Body.hatchable: Boolean get() = roster

enum class Slot(private val labelRaw: String) { KOPF("Kopf|Head"), ARME("Arme|Arms"), RUECKEN("Rücken|Back");
    val label: String get() = bi(labelRaw)
}

enum class Aspect(private val labelRaw: String, val slot: Slot, val instability: Int, val requires: Tech, private val infoRaw: String) {
    HORNSCHAEDEL("Hornschädel|Horn Skull", Slot.KOPF, 1, Tech.ERSTE_BINDUNG, "Schwere Rüstung, +25 Leben|Heavy armour, +25 health"),
    FLAMMENMAUL("Flammenmaul|Flame Maw", Slot.KOPF, 2, Tech.ZWEITE_BINDUNG, "Feuerodem, Reichweite 3|Fire breath, range 3"),
    KLAUEN("Klauen|Claws", Slot.ARME, 1, Tech.ERSTE_BINDUNG, "+6 Nahkampfschaden|+6 melee damage"),
    KETTENFAEUSTE("Kettenfäuste|Chain Fists", Slot.ARME, 2, Tech.ZWEITE_BINDUNG, "Dunkelschaden, Reichweite 2|Dark damage, range 2"),
    ASCHENSCHWINGEN("Aschenschwingen|Ash Wings", Slot.RUECKEN, 2, Tech.DRITTE_BINDUNG, "+0,6 Tempo, 20 % Ausweichen|+0.6 speed, 20 % dodge"),
    GLUTPANZER("Glutpanzer|Ember Plate", Slot.RUECKEN, 2, Tech.DRITTE_BINDUNG, "Wirft 30 % Nahkampfschaden zurück|Reflects 30 % of melee damage");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

enum class Trait(private val labelRaw: String, val good: Boolean) {
    WAHNSINNSBLICK("Wahnsinns-Blick (+25 % Schaden)|Mad Gaze (+25 % damage)", true),
    DOPPELSCHLAG("Doppelschlag|Double Strike", true),
    SCHUECHTERN("Schüchtern (−30 % Schaden)|Timid (−30 % damage)", false),
    HUNGRIG("Hungrig (doppelter Unterhalt)|Hungry (double upkeep)", false);
    val label: String get() = bi(labelRaw)
}

enum class HeroType(private val labelRaw: String, val stats: UnitStats, val healPerSec: Float = 0f) {
    KNAPPE("Knappe|Squire", UnitStats(40f, 0.9f, 6f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT)),
    BOGEN("Bogenschütze|Archer", UnitStats(30f, 0.9f, 5f, DamageType.STICH, 4f, ArmorClass.LEICHT, Role.FERN, 1.5f)),
    SCHILDRITTER("Schildritter|Shield Knight", UnitStats(95f, 0.6f, 7f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT)),
    PRIESTERIN("Priesterin|Priestess", UnitStats(45f, 0.8f, 4f, DamageType.HEILIG, 3f, ArmorClass.GEIST, Role.STUETZE, 1.5f), 5f),
    PALADIN("Paladin|Paladin", UnitStats(280f, 0.6f, 14f, DamageType.WUCHT, 1.2f, ArmorClass.SCHWER, Role.FRONT, 1.4f), 2f),
    /** Der Anführer der Lichtwacht: Lichtstoß heilt seine Leute, unter halbem Leben schwört er Rache. */
    ALDRIC("Bruder Aldric|Brother Aldric", UnitStats(560f, 0.55f, 18f, DamageType.HEILIG, 1.3f, ArmorClass.SCHWER, Role.FRONT, 1.3f)),
    /** Entschärft Fallen und sprengt Bauten; Feuer oder Blitz zünden sein Fass. Siehe Specialists.kt. */
    SPRENGMEISTER("Sprengmeister|Sapper", UnitStats(60f, 0.8f, 8f, DamageType.WUCHT, 1.1f, ArmorClass.LEICHT, Role.FRONT, 1.4f)),
    /** Wer um sie herum kämpft, kämpft besser; fällt das Banner, stockt der Trupp. Siehe Specialists.kt. */
    BANNER("Bannerträgerin|Banner Bearer", UnitStats(70f, 0.75f, 4f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.STUETZE, 1.4f));
    val label: String get() = bi(labelRaw)
}

object Waves {
    val list: List<List<HeroType>> = listOf(
        List(3) { HeroType.KNAPPE },
        List(4) { HeroType.KNAPPE } + HeroType.BOGEN,
        List(2) { HeroType.SCHILDRITTER } + List(3) { HeroType.KNAPPE },
        listOf(HeroType.PRIESTERIN) + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN },
        listOf(HeroType.PALADIN, HeroType.PRIESTERIN, HeroType.SCHILDRITTER, HeroType.SCHILDRITTER, HeroType.KNAPPE, HeroType.SPRENGMEISTER, HeroType.BOGEN),
        List(2) { HeroType.PALADIN } + List(2) { HeroType.PRIESTERIN } + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN } + HeroType.KNAPPE,
        List(3) { HeroType.PALADIN } + List(3) { HeroType.PRIESTERIN } + HeroType.BANNER + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN },
        List(2) { HeroType.PALADIN } + List(3) { HeroType.PRIESTERIN } + HeroType.BANNER + HeroType.SPRENGMEISTER + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN } + HeroType.ALDRIC,
    )
    val lessons: List<String> get() = listOf(
        tr("Grundlagen, Fallen", "Basics, traps"), tr("Fernkämpfer erkennen", "Spot the ranged fighters"),
        tr("Schwere Rüstung braucht Feuer oder Dunkel", "Heavy armour needs fire or dark"),
        tr("Heiler zuerst ausschalten", "Take out healers first"), tr("Zwei Paladine halten viel aus – Feuer bricht sie", "Two paladins endure much – fire breaks them"),
        tr("Priesterinnen heilen alles – Dunkel trifft sie", "Priestesses heal everything – dark strikes them"),
        tr("Aldrics Leibwache hält die Mitte", "Aldric's bodyguard holds the middle"),
        tr("Der letzte Sturm: Aldric und die ganze Lichtwacht", "The final storm: Aldric and the whole Lightwatch"),
    )

    /** Lehre zur Welle [i] von [n]: die acht Lehren über die ganze Partie verteilt. */
    fun lesson(i: Int, n: Int): String = lessons[(i * lessons.size / n.coerceAtLeast(1)).coerceIn(0, lessons.size - 1)]

    /** Kapitel der Geschichte nach Welle [i] von [n] (nur an den acht Meilensteinen), sonst null. */
    fun storyAfter(i: Int, n: Int): Int? {
        if (n == list.size) return i.takeIf { it in list.indices }
        for (k in list.indices) if (i == ((k + 1) * n / list.size) - 1) return k
        return null
    }

    /** Bosswellen: Bruder Aldric kommt in der letzten Welle, unterwegs führen seine Hauptleute ([Chief]) etwa jede zwölfte an. */
    fun isBossWave(i: Int, n: Int): Boolean = i == n - 1 || (n >= 25 && ((i + 1) % 25 == 0 || (i + 1) % 25 == 13))

    /**
     * Die Wellen einer Partie. Klassisch und Normal: genau die erzählte Kampagne. Sonst werden sie aus dem Startwert
     * gewürfelt: Größe und Mischung wachsen mit dem Fortschritt, Schwierigkeit verschiebt beides.
     */
    fun build(length: GameLength, difficulty: Difficulty, seed: Long): List<List<HeroType>> {
        if (length == GameLength.KLASSISCH && difficulty == Difficulty.NORMAL) return list
        val n = length.waves
        val r = kotlin.random.Random(seed xor 0x57A7E5L)
        val specials = kotlin.random.Random(seed xor 0x5A99E5L)
        return List(n) { i ->
            val p = if (n <= 1) 1f else i / (n - 1f)
            // Grundgröße wie die Kampagne (3 → 12), dazu sanftes Wachstum über lange Partien.
            val base = 3f + 9f * p + i * 0.06f * difficulty.growth
            val size = (base * difficulty.heroes + r.nextFloat() * 1.5f).toInt().coerceIn(2, 40)
            val weights = listOf(
                HeroType.KNAPPE to (1f - p * 0.8f).coerceAtLeast(0.15f),
                HeroType.BOGEN to if (p >= 0.08f) 0.5f else 0f,
                HeroType.SCHILDRITTER to if (p >= 0.18f) 0.6f + p * 0.3f else 0f,
                HeroType.PRIESTERIN to if (p >= 0.35f) 0.35f + p * 0.2f else 0f,
                HeroType.PALADIN to if (p >= 0.5f) 0.2f + p * 0.5f else 0f,
            )
            val total = weights.sumOf { it.second.toDouble() }.toFloat()
            val wave = MutableList(size) {
                var x = r.nextFloat() * total
                weights.first { (_, w) -> x -= w; x <= 0f }.first
            }
            enlist(wave, p, specials)
            if (isBossWave(i, n)) wave += HeroType.ALDRIC
            wave
        }
    }
}

/** Spiellänge: wie viele Wellen die Lichtwacht schickt. Klassisch ist die erzählte Kampagne mit acht Wellen. */
enum class GameLength(private val labelRaw: String, val waves: Int) {
    KLASSISCH("Klassisch|Classic", 8),
    KURZ("Kurz|Short", 25),
    MITTEL("Mittel|Medium", 50),
    LANG("Lang|Long", 100),
    EPISCH("Episch|Epic", 150);
    val label: String get() = bi(labelRaw)
}

/** Schwierigkeit: Zahl, Zähigkeit und Wachstum der Wellen. */
enum class Difficulty(private val labelRaw: String, val heroes: Float, val hp: Float, val growth: Float) {
    LEICHT("Leicht|Easy", 0.75f, 0.85f, 0.6f),
    NORMAL("Normal|Normal", 1f, 1f, 1f),
    SCHWER("Schwer|Hard", 1.3f, 1.15f, 1.4f),
    ALPTRAUM("Albtraum|Nightmare", 1.6f, 1.3f, 1.9f);
    val label: String get() = bi(labelRaw)
}

/** Die Wege, das Spiel zu gewinnen. */
enum class WinKind(private val labelRaw: String, private val infoRaw: String) {
    SURVIVE("Überleben|Survival", "Wehre alle Wellen der Lichtwacht ab.|Repel every wave of the Lightwatch."),
    TECHNOLOGY("Technologie|Technology", "Erforsche alle Technologien.|Research every technology."),
    ECONOMY("Wirtschaft|Economy", "Horte Gold im Lager, bis der Berg reicher ist als die Oberwelt.|Hoard gold in your stores until the mountain is richer than the surface."),
    CONQUEST("Eroberung|Conquest", "Nimm im Mehrspieler ein Dorf ein: zerschlage seinen Herzstein.|Capture a village in multiplayer: shatter its Heartstone."),
    ANNIHILATION("Vernichtung|Annihilation", "Zerschlage den Herzstein jedes NPCs.|Shatter the Heartstone of every NPC."),
    AFTERLIFE("Nachleben|Afterlife", "Überlebe länger als dein Gegenüber.|Outlive your counterpart.");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Rationen je Anhänger: mehr Essen kostet Nahrung und macht beliebt (Beliebtheit −8 bis +8). */
enum class Ration(private val labelRaw: String, val foodPerFollower: Float, val devotion: Float, val popularity: Float, val requires: Tech? = null) {
    KEINE("keine|none", 0f, -0.08f, -8f), MAGER("mager|meagre", 0.004f, -0.06f, -4f), NORMAL("normal|normal", 0.008f, 0f, 0f),
    REICHLICH("reichlich|plentiful", 0.015f, 0.06f, 4f), UEPPIG("üppig|lavish", 0.022f, 0.08f, 8f, Tech.SPEISEKAMMER);
    val label: String get() = bi(labelRaw)
}

/** Der Zehnt: Geschenke kosten Gold und machen beliebt, ein grausamer Zehnt füllt die Kasse und vertreibt die Leute. */
enum class Tithe(private val labelRaw: String, val goldPerFollower: Float, val devotion: Float, val popularity: Float, val requires: Tech? = null) {
    GESCHENKE("Geschenke|gifts", -0.012f, 0.06f, 7f), KEINER("keiner|none", 0f, 0.05f, 3f), NIEDRIG("niedrig|low", 0.012f, 0.04f, 1f),
    NORMAL("normal|normal", 0.022f, 0f, 0f), HOCH("hoch|high", 0.038f, -0.07f, -4f), GRAUSAM("grausam|cruel", 0.055f, -0.1f, -8f, Tech.ZEHNTBUCH);
    val label: String get() = bi(labelRaw)
}

enum class Stance(private val labelRaw: String, val chance: Float, val loot: Float, private val infoRaw: String) {
    VORSICHTIG("Vorsichtig|Cautious", 0.15f, 0.7f, "Kreaturen kehren sicher zurück|Creatures return safely"),
    AUSGEWOGEN("Ausgewogen|Balanced", 0f, 1f, "Leichte Verletzungen|Light injuries"),
    PLUENDERND("Plündernd|Plundering", -0.15f, 1.4f, "Kreaturen können länger ausfallen|Creatures may be out longer");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

enum class ExpeditionTarget(
    private val labelRaw: String, val hours: Int, private val dangerRaw: String, val baseChance: Float,
    val gold: Int, val basalt: Int, val food: Int, val essence: Int, val relics: Int,
) {
    HELLBACH("Dorf Hellbach (Vorratshäuser)|Hellbach Village (storehouses)", 2, "niedrig|low", 0.8f, 120, 0, 90, 0, 0),
    LUCAN("Kloster Sankt Lucan (Krypta)|Saint Lucan Abbey (crypt)", 4, "mittel|medium", 0.62f, 30, 0, 0, 45, 1),
    EISENMUND("Eisenmund-Stollen|Ironmouth Mines", 8, "hoch|high", 0.45f, 110, 220, 0, 10, 1);
    val label: String get() = bi(labelRaw)
    val danger: String get() = bi(dangerRaw)
}

class Omen(private val titleRaw: String, private val textRaw: String, val apply: (Game) -> Unit) {
    val title: String get() = bi(titleRaw)
    val text: String get() = bi(textRaw)
}

object Omens {
    val list = listOf(
        Omen("Ein schwarzer Käfer im Brot|A black beetle in the bread", "Die Anhänger deuten es als gutes Zeichen. +8 Hingabe.|The followers take it as a good sign. +8 devotion.") { it.devotion += 8f },
        Omen("Pilzfäule|Mushroom rot", "Ein Teil der Vorräte ist verdorben. −25 Nahrung.|Part of the stores has spoiled. −25 food.") { it.food = (it.food - 25f).coerceAtLeast(0f) },
        Omen("Eine Glühspalte öffnet sich|A glowing rift opens", "Rohe Essenz sickert in den Tempel. +15 Essenz.|Raw essence seeps into the temple. +15 essence.") { it.essence += 15f },
        Omen("Der Schläfer dreht sich um|The Sleeper turns over", "Der Berg zittert. Alle haben ein bisschen Angst. +10 Furcht.|The mountain trembles. Everyone is a little scared. +10 fear.") { it.fear += 10f },
        Omen("Ein Wichtel findet eine Münze|An imp finds a coin", "Und dann noch eine. Und noch eine. +40 Gold.|And then another. And another. +40 gold.") { it.gold += 40f },
        Omen("Ein Idol im Geröll|An idol in the rubble", "Ein geschnitztes Idol bündelt die Hingabe. +5 Hingabe, +10 Essenz.|A carved idol focuses devotion. +5 devotion, +10 essence.") { it.devotion += 5f; it.essence += 10f },
        Omen("Verdächtiges Schweigen|Suspicious silence", "Niemand sagt „Tiefer!“. Niemand sagt „Und weiter!“. −6 Hingabe.|Nobody says “Deeper!”. Nobody says “Onward!”. −6 devotion.") { it.devotion -= 6f },
        Omen("Gerölllawine|Rockslide", "Ein Stollen stürzt ein, doch das Geröll ist brauchbar. +40 Basalt.|A tunnel collapses, but the rubble is useful. +40 basalt.") { it.basalt += 40f },
        Omen("Blutmond|Blood Moon", "Der Mond über Karrak Ul färbt sich rot. Die Helden heute sind zäher (+25 % Leben), doch jeder Gefallene bringt doppelte Beute und nährt den Traum des Schläfers doppelt.|The moon over Karrak Ul turns red. Today's heroes are tougher (+25 % health), but every fallen one brings double loot and feeds the Sleeper's dream twice over.") { it.bloodMoon = true },
    )
}

// =====================================================================
// Träume des Schläfers: Wahl aus zwei dauerhaften Segen.
// =====================================================================

enum class Boon(private val labelRaw: String, private val textRaw: String) {
    BLUTDURST("Blutdurst|Bloodthirst", "Kreaturen richten 15 % mehr Schaden an.|Creatures deal 15 % more damage."),
    STEINHERZ("Steinherz|Stone Heart", "Der Herzstein hält 150 Schläge mehr aus.|The Heartstone withstands 150 more damage."),
    GOLDREGEN("Goldregen|Golden Rain", "Der Zehnt bringt 20 % mehr Gold.|The tithe brings 20 % more gold."),
    WUEHLER("Wühlende Träume|Burrowing Dreams", "Wichtel graben 30 % schneller.|Imps dig 30 % faster."),
    DORNEN("Dornenträume|Thorn Dreams", "Fallen richten 50 % mehr Schaden an.|Traps deal 50 % more damage."),
    SEELENZUG("Seelenzug|Soul Draw", "Jeder gefallene Held gibt 4 Essenz.|Every fallen hero gives 4 essence."),
    WACHE("Wache Augen|Watchful Eyes", "Wachtürme schießen doppelt so oft.|Watchtowers fire twice as often."),
    PILZTRAUM("Pilztraum|Mushroom Dream", "Pilzfarmen wachsen 25 % schneller.|Mushroom farms grow 25 % faster."),
    ZAEHE("Zähe Brut|Tough Brood", "Kreaturen haben 20 % mehr Leben.|Creatures have 20 % more health."),
    FLINK("Flinke Klauen|Swift Claws", "Kreaturen laufen 15 % schneller.|Creatures move 15 % faster.");
    val label: String get() = bi(labelRaw)
    val text: String get() = bi(textRaw)
}

/** Erfahrungsstufen der Kreaturen: Schwelle (Erfahrung) und Name. */
object Veterancy {
    val thresholds = intArrayOf(0, 60, 160, 320, 560)
    val names: List<String> get() = if (Lang.english) listOf("Fledgling", "Veteran", "Elite", "Champion", "Legend")
        else listOf("Frischling", "Veteran", "Elite", "Champion", "Legende")
    fun level(xp: Float): Int = thresholds.indexOfLast { xp >= it }.coerceAtLeast(0)
}

object Lore {
    val intro: List<Pair<String, String>> get() = listOf(
        tr("Erwachen", "Awakening") to tr("Unter dem eingestürzten Gipfel von Karrak Ul liegt ein Höhlensystem, das die Oberwelt vergessen will. Darin schläft etwas: der Tiefschläfer Ysh’gorath.",
            "Beneath the collapsed peak of Karrak Ul lies a cave system the world above wants to forget. Something sleeps within: the Deep Sleeper Ysh’gorath."),
        tr("Der Riss", "The Rift") to tr("Vor tausend Jahren versiegelte die Lichtwacht den Schläfer mit sieben Siegelsteinen. Einer ist beim Einsturz gebrochen. Aus dem Riss drängen Glut und Dämonen in den Berg.",
            "A thousand years ago the Lightwatch sealed the Sleeper with seven sealstones. One cracked when the mountain fell. Embers and demons now push through the rift."),
        tr("Der Bund", "The Covenant") to tr("Ein paar Goblins haben die Schriften des alten Kults gefunden. Dich, einen gestrandeten Gelehrten der Lichtwacht, haben sie zum Hohepriester ausgerufen. Weil du lesen kannst.\n\n„Tiefer!“ – „Und weiter!“",
            "A few goblins found the scriptures of the old cult. They proclaimed you, a stranded scholar of the Lightwatch, their high priest. Because you can read.\n\n“Deeper!” – “Onward!”"),
        tr("Der erste Angriff", "The First Attack") to tr("Die Lichtwacht hat den Riss bemerkt. Bruder Aldric schickt Knappen durch das Oberwelttor. Grabe, baue, verschmelze – und schütze den Herzstein.",
            "The Lightwatch has noticed the rift. Brother Aldric sends squires through the surface gate. Dig, build, fuse – and protect the Heartstone."),
    )
    val afterWave: List<Pair<String, String>> get() = listOf(
        "Grubba Rotzahn" to tr("„Drei Knappen! Drei! Die Oberwelt nimmt uns nicht ernst.“ Grubba grinst. Dann schaut er zu den Dämonen hinüber und hört auf zu grinsen.",
            "“Three squires! Three! The surface doesn't take us seriously.” Grubba grins. Then he looks over at the demons and stops grinning."),
        tr("Ein Brief", "A Letter") to tr("Bei einem gefallenen Bogenschützen findet ihr einen Brief. Bruder Aldric fragt nach einem Gelehrten, der vor Jahren im Berg verschwand.",
            "On a fallen archer you find a letter. Brother Aldric asks about a scholar who vanished in the mountain years ago."),
        tr("Die Eisenzunft", "The Iron Guild") to tr("Zwerge aus Eisenmund klopfen an. Sie wollen Basalt und bieten Gold. Oder etwas Zeit, bevor die Lichtwacht wiederkommt. (Handel im Kult-Menü freigeschaltet.)",
            "Dwarves from Ironmouth come knocking. They want basalt and offer gold. Or some time before the Lightwatch returns. (Trade unlocked in the Cult menu.)"),
        "Vessa" to tr("Vessa, die Gebundene, betrachtet die Siegelsteine länger als nötig. „Sie halten ihn nicht fest“, sagt sie. „Sie trinken von ihm.“ Dann schweigt sie wieder.",
            "Vessa the Bound studies the sealstones longer than she needs to. “They don't hold him,” she says. “They drink from him.” Then she falls silent again."),
        tr("Ein Paladin allein", "A Paladin Alone") to tr("Der Paladin kniet vor dem Herzstein und betet. Dann steht er auf. Die Lichtwacht hat begriffen, dass sie mit Zahlen allein nicht durchkommt.",
            "The paladin kneels before the Heartstone and prays. Then he stands up. The Lightwatch has understood that numbers alone will not get it through."),
        tr("Die Siegel brechen", "The Seals Break") to tr("Vessa legt die Hand auf einen Siegelstein. Er ist warm. „Er träumt jetzt von euch“, sagt sie. In der Tiefe bewegt sich etwas zum ersten Mal seit Jahrhunderten.",
            "Vessa lays her hand on a sealstone. It is warm. “He dreams of you now,” she says. Deep below, something moves for the first time in centuries."),
        tr("Die ganze Lichtwacht", "The Whole Lightwatch") to tr("Kein Vorposten mehr, kein Trupp: Die halbe Oberwelt steht am Tor. Grubba zählt die Fackeln und hört mittendrin auf.",
            "No outpost, no squad: half the surface stands at the gate. Grubba counts the torches and stops halfway."),
        tr("Das Ende der Welle", "The End of the Wave") to tr("Bruder Aldric fällt. Die Lichtwacht zieht sich zurück. Unter euch dreht sich der Schläfer im Schlaf – und schläft tiefer.\n\nAcht Wellen, ein Bund: Der Berg gehört euch.",
            "Brother Aldric falls. The Lightwatch retreats. Beneath you the Sleeper turns in his sleep – and sleeps deeper.\n\nEight waves, one Covenant: the mountain is yours."),
    )
}

object Balance {
    /** Wege (Gänge, Brücken, Straßen) sind drei Felder breit. */
    const val PATH_WIDTH = 3
    const val DAY_SECONDS = 300f
    const val WAVE_AT = 0.6f
    const val DIG_SECONDS = 2.5f
    const val BASALT_PER_DIG = 6f
    const val IMP_SPEED = 2.2f
    const val IMP_COST_GOLD = 60f
    const val MAX_IMPS = 12
    const val HEART_HP = 400f
    const val DREAM_MAX = 100f
    const val STREAK_SECONDS = 5f
    const val VEIN_GOLD = 30f
    const val VEIN_ESSENCE = 20f
    const val WOUNDED_SECONDS = 30f
    const val FUSION_SECONDS_PER_ASPECT = 45f
    const val ESSENCE_PER_ASPECT = 15f
    const val BASE_STORAGE = 300f
    const val STORAGE_PER_TREASURY_TILE = 60f
    const val OFFLINE_RATE = 0.5f
    const val OFFLINE_MAX_MS = 8L * 3600 * 1000
    const val REFILL_MS = 8L * 3600 * 1000

    // Angreifbare Basis: Bauten und Räume haben Leben, die Basis hält drei Belagerungen aus.
    const val STRUCTURE_HP_BUILDING = 120f
    const val STRUCTURE_HP_ROOM = 60f
    const val BASE_INTEGRITY = 100f
    const val BASE_LIVES = 3
    const val BASE_DAMAGE_BUILDING = 14f
    const val BASE_DAMAGE_ROOM = 3f
    /** So viel mehr Schaden machen Fallen, Türme und Geschütze je überstandener Welle. */
    const val CRAFT_PER_WAVE = 0.06f
    /** Türme, Geschütze und andere Wehrbauten stehen draußen, damit sie die Schläge abbekommen. */
    const val BASE_DAMAGE_DEFENSE = 4f
    /** Aufbau pro Tag: Die Basis heilt langsam von selbst. */
    const val BASE_REPAIR_PER_DAY = 8f
    /** Basalt, den ein Wichtel für die Reparatur einer Falle oder eines Bauwerks verbraucht. */
    const val REPAIR_COST = 10f
    /** Wirtschaftssieg: So viel Gold muss der Bund gleichzeitig besitzen. */
    const val ECONOMY_GOAL = 2000f
    /** Belagerung: Anteil eines Bauwerks, den ein Heldentreffer zerschlägt; steigt mit jeder Welle. */
    const val SIEGE_HIT_PERCENT = 0.18f
    const val SIEGE_HIT_PER_WAVE = 0.03f
    const val SIEGE_HIT_MAX = 0.45f

    // Bekehrung: Ein Bekehrer überredet einen fast besiegten Helden, die Seiten zu wechseln.
    /** Ein Held unter diesem Anteil seines Lebens ist bereit, sich bekehren zu lassen. */
    const val CONVERT_PERCENT = 0.28f
    /** Reichweite des Bekehrers in Feldern. */
    const val CONVERT_RANGE = 3.2f
    /** Pause zwischen zwei Bekehrungsversuchen. */
    const val CONVERT_COOLDOWN = 4f
    const val CONVERTER_ESSENCE = 60f
    const val CONVERTER_GOLD = 80f
    const val MAX_CONVERTERS = 3

    // Spionage: Ein Spion stiehlt fremde Technologie – oder wird gefasst.
    const val SPY_GOLD = 90
    const val SPY_ESSENCE = 30
    /** Grundchance; jede Bekehrungskanzel als Tarnung hilft. */
    const val SPY_CHANCE = 0.6f
    /** Pause, bis der nächste Spion aufbrechen kann (Spielsekunden). */
    const val SPY_COOLDOWN = 45f
}

// =====================================================================
// Die fünf Gebote: Regeln wie Politiken, jede mit Vorteil und Preis.
// =====================================================================

/** Summe aller Modifikatoren aus den verkündeten Geboten. */
data class Mods(
    val devotion: Float = 0f, val fear: Float = 0f,
    val work: Float = 0f, val dig: Float = 0f,
    val gold: Float = 0f, val food: Float = 0f, val essence: Float = 0f,
    val creatureDamage: Float = 0f, val binding: Int = 0, val fusionCost: Float = 0f,
    val expedition: Float = 0f, val followerCap: Int = 0, val noTheft: Boolean = false,
    val freeHand: Boolean = false,
    /** Aus der Diplomatie: mehr Forschungspunkte, Helden heilen weniger. */
    val research: Float = 0f, val heroHeal: Float = 0f,
    /** Aus der Forschung: weniger Schaden für Kreaturen, stärkere Fallen, Geschütze und Mauern, Beliebtheit, Feldzüge, Herzheilung. */
    val creatureArmor: Float = 0f, val trap: Float = 0f, val tower: Float = 0f, val wall: Float = 0f,
    val popularity: Float = 0f, val raid: Float = 0f, val heartRegen: Float = 0f,
) {
    operator fun plus(o: Mods) = Mods(
        devotion + o.devotion, fear + o.fear, work + o.work, dig + o.dig, gold + o.gold, food + o.food,
        essence + o.essence, creatureDamage + o.creatureDamage, binding + o.binding, fusionCost + o.fusionCost,
        expedition + o.expedition, followerCap + o.followerCap, noTheft || o.noTheft, freeHand || o.freeHand,
        research + o.research, heroHeal + o.heroHeal,
        creatureArmor + o.creatureArmor, trap + o.trap, tower + o.tower, wall + o.wall,
        popularity + o.popularity, raid + o.raid, heartRegen + o.heartRegen,
    )
}

enum class Commandment(private val labelRaw: String, private val proRaw: String, private val conRaw: String, val mods: Mods) {
    GESANG("Niemand verlässt die Halle vor dem Gesang|None leaves the hall before the chant", "+Hingabe|+Devotion", "−15 % Arbeit|−15 % work", Mods(devotion = 0.07f, work = -0.15f)),
    TIEFER("Tiefer, immer tiefer|Deeper, ever deeper", "Graben +50 %|Digging +50 %", "−Hingabe|−Devotion", Mods(dig = 0.5f, devotion = -0.03f)),
    ZEHNT("Der Zehnt ist heilig|The tithe is sacred", "Gold +25 %", "−Hingabe|−Devotion", Mods(gold = 0.25f, devotion = -0.04f)),
    PILZE("Jeder Pilz ist ein Gebet|Every mushroom is a prayer", "Nahrung +30 %|Food +30 %", "Essenz −25 %|Essence −25 %", Mods(food = 0.3f, essence = -0.25f)),
    STILLE("Die Nacht der Stille|The Night of Silence", "Essenz +40 %, +Hingabe|Essence +40 %, +devotion", "Graben −30 %|Digging −30 %", Mods(essence = 0.4f, devotion = 0.02f, dig = -0.3f)),
    FURCHT("Fürchte den Schläfer|Fear the Sleeper", "+Furcht|+Fear", "Gold −10 %", Mods(fear = 0.06f, gold = -0.1f)),
    FLEISCH("Das Fleisch ist formbar|The flesh is malleable", "Bindung +2|Binding +2", "Fusion kostet 50 % mehr|Fusion costs 50 % more", Mods(binding = 2, fusionCost = 0.5f)),
    KEIN_HELD("Kein Held kehrt heim|No hero returns home", "Kreaturen +20 % Schaden, +Furcht|Creatures +20 % damage, +fear", "−Hingabe|−Devotion", Mods(creatureDamage = 0.2f, fear = 0.02f, devotion = -0.04f)),
    TEILEN("Wer hat, der teilt|Who has, shares", "Keine Diebstähle, +Hingabe|No theft, +devotion", "Gold −10 %", Mods(noTheft = true, gold = -0.1f, devotion = 0.02f)),
    SCHWEIGEN("Die Zellen schweigen|The cells keep silent", "Expeditionen +15 % Erfolg|Expeditions +15 % success", "−4 Anhängerplätze|−4 follower slots", Mods(expedition = 0.15f, followerCap = -4)),
    GNADE("Die Hand ist gnädig|The Hand is merciful", "Antreiben kostet keine Stimmung|Prodding costs no mood", "−5 % Arbeit|−5 % work", Mods(freeHand = true, work = -0.05f));
    val label: String get() = bi(labelRaw)
    val pro: String get() = bi(proRaw)
    val con: String get() = bi(conRaw)
}

/** Kultränge: Jeder Rang öffnet einen weiteren Platz für ein Gebot. */
enum class Rank(private val labelRaw: String, val renown: Int) {
    ANWAERTER("Anwärter|Aspirant", 0), JUENGER("Jünger|Disciple", 3), FACKELTRAEGER("Fackelträger|Torchbearer", 7),
    FLUESTERER("Flüsterer|Whisperer", 12), HOHEPRIESTER("Hohepriester|High Priest", 18);
    val label: String get() = bi(labelRaw)
}

// =====================================================================
// Ziele: führen durch die ersten Minuten und geben kleine Belohnungen.
// =====================================================================

enum class Hint { DIG, ROOMS, BUILDINGS, TRAPS, RESEARCH, CULT, CREATURES, FUSION, EXPEDITIONS, HAND, NONE }

class Objective(
    private val titleRaw: String, private val textRaw: String, val hint: Hint, private val rewardRaw: String,
    val done: (Game) -> Boolean, val grant: (Game) -> Unit,
) {
    val title: String get() = bi(titleRaw)
    val text: String get() = bi(textRaw)
    val reward: String get() = bi(rewardRaw)
}

object Objectives {
    val list = listOf(
        Objective("Tiefer!|Deeper!", "Tippe ⛏ Bauen → Graben und wische über 6 Felsfelder. Deine Wichtel schlagen sie frei.|Tap ⛏ Build → Dig and swipe over 6 rock tiles. Your imps will break them free.", Hint.DIG, "+30 Basalt|+30 basalt",
            { it.tilesDug >= 6 }, { it.basalt += 30f }),
        Objective("Nahrung für den Bund|Food for the Covenant", "Lege die Nahrungsfläche deiner Fraktion (Pilzfarm, Glutgarten oder Gruftmoos) mit mindestens 9 Feldern auf freiem Boden an.|Lay out your faction's food room (mushroom farm, ember garden or crypt moss) with at least 9 tiles on open floor.", Hint.ROOMS, "+40 Gold|+40 gold",
            { it.roomWorks(foodRoomOf(it.faction)) }, { it.gold += 40f }),
        Objective("Die Hand des Bundes|The Hand of the Covenant", "Tippe einen Wichtel an, um ihn anzutreiben – oder ziehe eine Kreatur an einen anderen Ort.|Tap an imp to prod it – or drag a creature somewhere else.", Hint.HAND, "+20 Gold|+20 gold",
            { it.handUses >= 1 }, { it.gold += 20f }),
        Objective("Wissen ist Macht|Knowledge is Power", "Erforsche eine Technologie. Forschungspunkte sammeln sich von selbst.|Research a technology. Research points pile up on their own.", Hint.RESEARCH, "+20 Essenz|+20 essence",
            { it.techs.isNotEmpty() }, { it.essence += 20f }),
        Objective("Das erste Gebot|The First Commandment", "Verkünde im Kult-Menü ein Gebot. Jedes hat einen Vorteil und einen Preis.|Proclaim a commandment in the Cult menu. Each has a benefit and a price.", Hint.CULT, "+10 Essenz|+10 essence",
            { it.commandments.isNotEmpty() }, { it.essence += 10f }),
        Objective("Neues Leben|New Life", "Baue eine Brutkammer (9 Felder). Dort wachsen neue Kreaturen heran.|Build a brood chamber (9 tiles). New creatures grow up there.", Hint.ROOMS, "+30 Nahrung|+30 food",
            { it.roomWorks(RoomType.BRUT) }, { it.food += 30f }),
        Objective("Die Lichtwacht kommt|The Lightwatch Comes", "Überstehe die erste Welle. Wirke Funkensturm auf die Helden, wenn es eng wird.|Survive the first wave. Cast Spark Storm on the heroes if things get tight.", Hint.NONE, "+50 Gold|+50 gold",
            { it.waveIndex >= 1 }, { it.gold += 50f }),
        Objective("Furcht und Hingabe|Fear and Devotion", "Errichte ein Gebäude für Unterhaltung oder Abschreckung.|Erect a building for entertainment or intimidation.", Hint.BUILDINGS, "+20 Essenz|+20 essence",
            { g -> g.building.any { it >= 0 } }, { it.essence += 20f }),
        Objective("Die Halle|The Hall", "Erforsche Stollenbau. Damit wird der Bund zur Halle und kann Tempel und Fusionsaltar bauen.|Research Tunnelling. The Covenant becomes a Hall and can build temples and fusion altars.", Hint.RESEARCH, "+40 Basalt|+40 basalt",
            { it.has(Tech.STOLLENBAU) }, { it.basalt += 40f }),
        Objective("Feuer im Fleisch|Fire in the Flesh", "Baue einen Fusionsaltar, erforsche Erste Bindung und verschmelze einen Goblin (Kreaturen → Fusion).|Build a fusion altar, research First Binding and fuse a goblin (Creatures → Fusion).", Hint.FUSION, "+25 Essenz|+25 essence",
            { g -> g.creatures.any { it.aspects.isNotEmpty() } }, { it.essence += 25f }),
        Objective("Eine Zelle zieht aus|A Cell Sets Out", "Schicke bis zu drei Kreaturen auf Expedition. Sie kommen zurück, auch wenn die App zu ist.|Send up to three creatures on an expedition. They return even while the app is closed.", Hint.EXPEDITIONS, "+30 Gold|+30 gold",
            { it.expeditionsSent >= 1 }, { it.gold += 30f }),
        Objective("Spieß und Funken|Spikes and Sparks", "Baue eine Werkstatt, erforsche Fallenbau und stelle eine Falle in den Gang.|Build a workshop, research Trapcraft and place a trap in the corridor.", Hint.TRAPS, "+30 Basalt|+30 basalt",
            { g -> g.trap.any { it >= 0 } }, { it.basalt += 30f }),
        Objective("Der Schläfer träumt weiter|The Sleeper Dreams On", "Überstehe alle ${Waves.list.size} Wellen der Lichtwacht.|Survive all ${Waves.list.size} waves of the Lightwatch.", Hint.NONE, "Sieg|Victory",
            { it.waveIndex >= Waves.list.size }, { }),
    )
}
