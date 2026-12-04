package com.taynotfound.abyssal.core

/**
 * Alle Spielwerte an einer Stelle ("Daten statt Code").
 * Die Zahlen sind Startwerte aus dem Konzept und werden beim Testen angepasst.
 */

enum class DamageType(private val labelRaw: String) { HIEB("Hieb|Slash"), FEUER("Feuer|Fire"), DUNKEL("Dunkel|Dark");
    val label: String get() = bi(labelRaw)
}
enum class ArmorClass(private val labelRaw: String) { LEICHT("Leicht|Light"), SCHWER("Schwer|Heavy"), GEIST("Geist|Spirit");
    val label: String get() = bi(labelRaw)
}

object DamageTable {
    private val table = mapOf(
        DamageType.HIEB to floatArrayOf(1.25f, 0.75f, 0.5f),
        DamageType.FEUER to floatArrayOf(1.0f, 1.25f, 0.75f),
        DamageType.DUNKEL to floatArrayOf(0.75f, 1.0f, 1.5f),
    )
    fun factor(type: DamageType, armor: ArmorClass): Float = table.getValue(type)[armor.ordinal]
}

/** GOLD und CRYSTAL sind Adern im Fels: langsamer zu graben, dafür mit Beute. */
enum class Tile { HARD, ROCK, FLOOR, GATE, HEART, GOLD, CRYSTAL }

/** Fels, den Wichtel graben können (auch Adern). */
val Tile.diggable: Boolean get() = this == Tile.ROCK || this == Tile.GOLD || this == Tile.CRYSTAL

enum class Tech(
    private val labelRaw: String, private val eraRaw: String, private val branchRaw: String, val requires: Tech?, val cost: Int, private val effectRaw: String,
) {
    SPITZHACKE("Spitzhackenschliff|Honed Picks", "Erwachen|Awakening", "Grabung|Digging", null, 20, "Graben 25 % schneller|Digging 25 % faster"),
    KERZENWACHS("Kerzenwachs|Candle Wax", "Erwachen|Awakening", "Kult|Cult", null, 20, "Tempel liefert mehr Essenz|Temples yield more essence"),
    ERSTE_BINDUNG("Erste Bindung|First Binding", "Erwachen|Awakening", "Fusion|Fusion", null, 20, "Aspekte Klauen und Hornschädel|Aspects Claws and Horn Skull"),
    FALLENBAU("Fallenbau|Trapcraft", "Erwachen|Awakening", "Krieg|War", null, 20, "Spießgrube, Funkenfeld|Spike Pit, Spark Field"),
    STOLLENBAU("Stollenbau|Tunnelling", "Ausbau|Expansion", "Grabung|Digging", SPITZHACKE, 40, "Siedlungsstufe Halle (Tempel, Fusionsaltar)|Settlement tier Hall (Temple, Fusion Altar)"),
    GESANGSKUNST("Gesangskunst|Chanting", "Ausbau|Expansion", "Kult|Cult", KERZENWACHS, 40, "Gesangshalle, Zehnt +10 %|Chant Hall, tithe +10 %"),
    ZWEITE_BINDUNG("Zweite Bindung|Second Binding", "Ausbau|Expansion", "Fusion|Fusion", ERSTE_BINDUNG, 40, "Bindung +2, Flammenmaul, Kettenfäuste|Binding +2, Flame Maw, Chain Fists"),
    NEBELKUNDE("Nebelkunde|Mistlore", "Ausbau|Expansion", "Krieg|War", FALLENBAU, 40, "Nebelkammer, Zauber Schattenschleier|Mist Chamber, spell Shadow Veil"),
    TIEFENADER("Tiefenader|Deep Vein", "Erhebung|Ascension", "Grabung|Digging", STOLLENBAU, 80, "Basalt +25 %"),
    MAHNMALE("Mahnmale|Monuments", "Erhebung|Ascension", "Kult|Cult", GESANGSKUNST, 80, "Abschreckungsbauten Stufe 2 (+50 %)|Fear buildings tier 2 (+50 %)"),
    DRITTE_BINDUNG("Dritte Bindung|Third Binding", "Erhebung|Ascension", "Fusion|Fusion", ZWEITE_BINDUNG, 80, "Dritter Aspekt-Slot, Aschenschwingen, Glutpanzer|Third aspect slot, Ash Wings, Ember Plate"),
    WURZELBUND("Wurzelbund|Root Pact", "Erhebung|Ascension", "Krieg|War", NEBELKUNDE, 80, "Zauber Wurzelsegen, Siedlungsstufe Zitadelle|Spell Root Blessing, settlement tier Citadel");
    val label: String get() = bi(labelRaw)
    val era: String get() = bi(eraRaw)
    val branch: String get() = bi(branchRaw)
    val effect: String get() = bi(effectRaw)
}

enum class RoomType(
    private val labelRaw: String, val color: Int, val icon: String,
    val basaltPerTile: Int, val goldPerTile: Int, val needsHall: Boolean, private val infoRaw: String,
) {
    BRUT("Brutkammer|Brood Chamber", 0xFF6FA83A.toInt(), "🥚", 5, 0, false, "Goblins schlüpfen (10 Nahrung je Goblin)|Goblins hatch (10 food each)"),
    FARM("Pilzfarm|Mushroom Farm", 0xFF3FBF6F.toInt(), "🍄", 3, 0, false, "Erzeugt Nahrung|Produces food"),
    SCHATZ("Schatzkammer|Treasury", 0xFFE0B030.toInt(), "💰", 4, 5, false, "Mehr Lagerplatz|More storage"),
    WERKSTATT("Werkstatt|Workshop", 0xFF9A8070.toInt(), "⚒", 6, 0, false, "Fallen bauen und reparieren|Build and repair traps"),
    TEMPEL("Tempel|Temple", 0xFFE8D040.toInt(), "🕯", 6, 10, true, "Essenz, Forschung, Hingabe|Essence, research, devotion"),
    ALTAR("Fusionsaltar|Fusion Altar", 0xFFE0602A.toInt(), "⛧", 8, 10, true, "Kreaturen-Fusion|Creature fusion");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Raum wirkt erst ab 9 Feldern (entspricht 3 × 3). */
const val MIN_ROOM_TILES = 9

enum class BuildingType(
    private val labelRaw: String, val icon: String, val basalt: Int, val gold: Int,
    val devotion: Float, val fear: Float, val requires: Tech?, private val infoRaw: String,
) {
    SCHENKE("Pilzschenke|Mushroom Tavern", "🍺", 30, 40, 0.06f, 0f, null, "+Hingabe, verbraucht Nahrung|+Devotion, uses food"),
    GESANG("Gesangshalle|Chant Hall", "🎶", 50, 0, 0.08f, 0f, Tech.GESANGSKUNST, "+Hingabe|+Devotion"),
    MAHNMAL("Mahnmal des Schläfers|Sleeper's Monument", "🗿", 40, 0, 0f, 0.06f, null, "+Furcht|+Fear"),
    WACHTURM("Schwarzer Wachturm|Black Watchtower", "🗼", 40, 30, 0f, 0.04f, null, "+Furcht, beschießt Helden|+Fear, shoots heroes"),
    BRUNNEN("Blutbrunnen|Blood Well", "⛲", 40, 40, 0.02f, 0.02f, Tech.KERZENWACHS, "+Essenz, heilt Kreaturen in der Nähe|+Essence, heals nearby creatures"),
    GLOCKE("Sturmglocke|Storm Bell", "🔔", 45, 25, 0f, 0.03f, Tech.FALLENBAU, "Läutet bei jeder Welle: Kreaturen im Blutrausch|Rings at every wave: creatures go berserk");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

enum class TrapType(private val labelRaw: String, val icon: String, val basalt: Int, val uses: Int, val requires: Tech, private val infoRaw: String) {
    SPIESS("Spießgrube|Spike Pit", "▲", 20, 3, Tech.FALLENBAU, "30 Schaden|30 damage"),
    FUNKEN("Funkenfeld|Spark Field", "✦", 25, 5, Tech.FALLENBAU, "Verlangsamt, 8 Feuerschaden|Slows, 8 fire damage"),
    NEBEL("Nebelkammer|Mist Chamber", "☁", 30, 3, Tech.NEBELKUNDE, "Helden irren 4 s umher|Heroes wander lost for 4 s"),
    KETTEN("Kettenschlinge|Chain Snare", "⛓", 25, 4, Tech.NEBELKUNDE, "Fesselt Helden 2,5 s, 6 Schaden|Binds heroes for 2.5 s, 6 damage");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

enum class Spell(private val labelRaw: String, private val schoolRaw: String, val essence: Int, val radius: Float, val requires: Tech?, private val infoRaw: String) {
    FUNKENSTURM("Funkensturm|Spark Storm", "Glut|Ember", 20, 2f, null, "35 Feuerschaden im Bereich|35 fire damage in an area"),
    SCHATTENSCHLEIER("Schattenschleier|Shadow Veil", "Schatten|Shadow", 15, 2.5f, Tech.NEBELKUNDE, "Helden verlieren 4 s die Sicht|Heroes are blinded for 4 s"),
    WURZELSEGEN("Wurzelsegen|Root Blessing", "Wurzel|Root", 20, 3f, Tech.WURZELBUND, "Heilt Kreaturen um 40|Heals creatures by 40");
    val label: String get() = bi(labelRaw)
    val school: String get() = bi(schoolRaw)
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

enum class Body(private val labelRaw: String, val stats: UnitStats, val color: Int, private val infoRaw: String) {
    ROTZAHN("Rotzahn|Redtooth", UnitStats(70f, 1.0f, 8f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT), 0xFF7BC043.toInt(), "Hält die Linie, provoziert|Holds the line, taunts"),
    MOOSSPAEHER("Moosspäher|Moss Scout", UnitStats(40f, 1.6f, 6f, DamageType.HIEB, 3.5f, ArmorClass.LEICHT, Role.FERN), 0xFF4FB08A.toInt(), "Fernkämpfer, schnell|Ranged, fast"),
    SCHLACKENHAND("Schlackenhand|Slaghand", UnitStats(55f, 0.8f, 4f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.STUETZE), 0xFF8A9A50.toInt(), "Heilt Verbündete, isst weniger|Heals allies, eats less"),
    /** Kein Brutkörper: ein Knappe, der die Seiten gewechselt hat (siehe Ereignis „Der Überläufer“). */
    UEBERLAEUFER("Überläufer|Deserter", UnitStats(85f, 0.9f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT), 0xFF8A6AC0.toInt(), "Ehemaliger Knappe, schwere Rüstung|Former squire, heavy armour");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Körper, die in der Brutkammer schlüpfen können. */
val Body.hatchable: Boolean get() = this != Body.UEBERLAEUFER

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
    BOGEN("Bogenschütze|Archer", UnitStats(30f, 0.9f, 5f, DamageType.HIEB, 4f, ArmorClass.LEICHT, Role.FERN, 1.5f)),
    SCHILDRITTER("Schildritter|Shield Knight", UnitStats(95f, 0.6f, 7f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT)),
    PRIESTERIN("Priesterin|Priestess", UnitStats(45f, 0.8f, 4f, DamageType.FEUER, 3f, ArmorClass.GEIST, Role.STUETZE, 1.5f), 5f),
    PALADIN("Paladin|Paladin", UnitStats(280f, 0.6f, 14f, DamageType.HIEB, 1.2f, ArmorClass.SCHWER, Role.FRONT, 1.4f), 2f),
    /** Der Anführer der Lichtwacht: Lichtstoß heilt seine Leute, unter halbem Leben schwört er Rache. */
    ALDRIC("Bruder Aldric|Brother Aldric", UnitStats(560f, 0.55f, 18f, DamageType.HIEB, 1.3f, ArmorClass.SCHWER, Role.FRONT, 1.3f));
    val label: String get() = bi(labelRaw)
}

object Waves {
    val list: List<List<HeroType>> = listOf(
        List(3) { HeroType.KNAPPE },
        List(4) { HeroType.KNAPPE } + HeroType.BOGEN,
        List(2) { HeroType.SCHILDRITTER } + List(3) { HeroType.KNAPPE },
        listOf(HeroType.PRIESTERIN) + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN },
        listOf(HeroType.PALADIN, HeroType.PRIESTERIN, HeroType.SCHILDRITTER, HeroType.SCHILDRITTER, HeroType.KNAPPE, HeroType.KNAPPE, HeroType.BOGEN, HeroType.ALDRIC),
    )
    val lessons: List<String> get() = listOf(
        tr("Grundlagen, Fallen", "Basics, traps"), tr("Fernkämpfer erkennen", "Spot the ranged fighters"),
        tr("Schwere Rüstung braucht Feuer oder Dunkel", "Heavy armour needs fire or dark"),
        tr("Heiler zuerst ausschalten", "Take out healers first"), tr("Bruder Aldric selbst führt den Paladin", "Brother Aldric himself leads the paladin"),
    )
}

enum class Ration(private val labelRaw: String, val foodPerFollower: Float, val devotion: Float) {
    MAGER("mager|meagre", 0.004f, -0.06f), NORMAL("normal|normal", 0.008f, 0f), REICHLICH("reichlich|plentiful", 0.015f, 0.06f);
    val label: String get() = bi(labelRaw)
}

enum class Tithe(private val labelRaw: String, val goldPerFollower: Float, val devotion: Float) {
    NIEDRIG("niedrig|low", 0.012f, 0.04f), NORMAL("normal|normal", 0.022f, 0f), HOCH("hoch|high", 0.038f, -0.07f);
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
        tr("Das Ende der Welle", "The End of the Wave") to tr("Bruder Aldric fällt. Die Lichtwacht zieht sich zurück. Unter euch dreht sich der Schläfer im Schlaf – und schläft tiefer.\n\nDer Proof of Concept ist gewonnen.",
            "Brother Aldric falls. The Lightwatch retreats. Beneath you the Sleeper turns in his sleep – and sleeps deeper.\n\nThe proof of concept is won."),
    )
}

object Balance {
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
    const val HATCH_SECONDS = 15f
    const val HATCH_FOOD = 10f
    const val BASE_STORAGE = 300f
    const val STORAGE_PER_TREASURY_TILE = 60f
    const val OFFLINE_RATE = 0.5f
    const val OFFLINE_MAX_MS = 8L * 3600 * 1000
    const val REFILL_MS = 8L * 3600 * 1000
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
) {
    operator fun plus(o: Mods) = Mods(
        devotion + o.devotion, fear + o.fear, work + o.work, dig + o.dig, gold + o.gold, food + o.food,
        essence + o.essence, creatureDamage + o.creatureDamage, binding + o.binding, fusionCost + o.fusionCost,
        expedition + o.expedition, followerCap + o.followerCap, noTheft || o.noTheft, freeHand || o.freeHand,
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

enum class Hint { DIG, ROOMS, BUILDINGS, TRAPS, RESEARCH, CULT, CREATURES, EXPEDITIONS, HAND, NONE }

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
        Objective("Nahrung für den Bund|Food for the Covenant", "Lege eine Pilzfarm mit mindestens 9 Feldern auf freiem Boden an.|Lay out a mushroom farm of at least 9 tiles on open floor.", Hint.ROOMS, "+40 Gold|+40 gold",
            { it.roomWorks(RoomType.FARM) }, { it.gold += 40f }),
        Objective("Die Hand des Bundes|The Hand of the Covenant", "Tippe einen Wichtel an, um ihn anzutreiben – oder ziehe eine Kreatur an einen anderen Ort.|Tap an imp to prod it – or drag a creature somewhere else.", Hint.HAND, "+20 Gold|+20 gold",
            { it.handUses >= 1 }, { it.gold += 20f }),
        Objective("Wissen ist Macht|Knowledge is Power", "Erforsche eine Technologie. Forschungspunkte sammeln sich von selbst.|Research a technology. Research points pile up on their own.", Hint.RESEARCH, "+20 Essenz|+20 essence",
            { it.techs.isNotEmpty() }, { it.essence += 20f }),
        Objective("Das erste Gebot|The First Commandment", "Verkünde im Kult-Menü ein Gebot. Jedes hat einen Vorteil und einen Preis.|Proclaim a commandment in the Cult menu. Each has a benefit and a price.", Hint.CULT, "+10 Essenz|+10 essence",
            { it.commandments.isNotEmpty() }, { it.essence += 10f }),
        Objective("Neues Leben|New Life", "Baue eine Brutkammer (9 Felder). Dort schlüpfen neue Goblins.|Build a brood chamber (9 tiles). New goblins hatch there.", Hint.ROOMS, "+30 Nahrung|+30 food",
            { it.roomWorks(RoomType.BRUT) }, { it.food += 30f }),
        Objective("Die Lichtwacht kommt|The Lightwatch Comes", "Überstehe die erste Welle. Wirke Funkensturm auf die Helden, wenn es eng wird.|Survive the first wave. Cast Spark Storm on the heroes if things get tight.", Hint.NONE, "+50 Gold|+50 gold",
            { it.waveIndex >= 1 }, { it.gold += 50f }),
        Objective("Furcht und Hingabe|Fear and Devotion", "Errichte ein Gebäude für Unterhaltung oder Abschreckung.|Erect a building for entertainment or intimidation.", Hint.BUILDINGS, "+20 Essenz|+20 essence",
            { g -> g.building.any { it >= 0 } }, { it.essence += 20f }),
        Objective("Die Halle|The Hall", "Erforsche Stollenbau. Damit wird der Bund zur Halle und kann Tempel und Fusionsaltar bauen.|Research Tunnelling. The Covenant becomes a Hall and can build temples and fusion altars.", Hint.RESEARCH, "+40 Basalt|+40 basalt",
            { it.has(Tech.STOLLENBAU) }, { it.basalt += 40f }),
        Objective("Feuer im Fleisch|Fire in the Flesh", "Baue einen Fusionsaltar, erforsche Erste Bindung und verschmelze einen Goblin.|Build a fusion altar, research First Binding and fuse a goblin.", Hint.CREATURES, "+25 Essenz|+25 essence",
            { g -> g.creatures.any { it.aspects.isNotEmpty() } }, { it.essence += 25f }),
        Objective("Eine Zelle zieht aus|A Cell Sets Out", "Schicke bis zu drei Kreaturen auf Expedition. Sie kommen zurück, auch wenn die App zu ist.|Send up to three creatures on an expedition. They return even while the app is closed.", Hint.EXPEDITIONS, "+30 Gold|+30 gold",
            { it.expeditionsSent >= 1 }, { it.gold += 30f }),
        Objective("Spieß und Funken|Spikes and Sparks", "Baue eine Werkstatt, erforsche Fallenbau und stelle eine Falle in den Gang.|Build a workshop, research Trapcraft and place a trap in the corridor.", Hint.TRAPS, "+30 Basalt|+30 basalt",
            { g -> g.trap.any { it >= 0 } }, { it.basalt += 30f }),
        Objective("Der Schläfer träumt weiter|The Sleeper Dreams On", "Überstehe alle fünf Wellen der Lichtwacht.|Survive all five waves of the Lightwatch.", Hint.NONE, "Sieg|Victory",
            { it.waveIndex >= Waves.list.size }, { }),
    )
}
