package com.taynotfound.abyssal.core

/**
 * Alle Spielwerte an einer Stelle ("Daten statt Code").
 * Die Zahlen sind Startwerte aus dem Konzept und werden beim Testen angepasst.
 */

enum class DamageType(val label: String) { HIEB("Hieb"), FEUER("Feuer"), DUNKEL("Dunkel") }
enum class ArmorClass(val label: String) { LEICHT("Leicht"), SCHWER("Schwer"), GEIST("Geist") }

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
    val label: String, val era: String, val branch: String, val requires: Tech?, val cost: Int, val effect: String,
) {
    SPITZHACKE("Spitzhackenschliff", "Erwachen", "Grabung", null, 20, "Graben 25 % schneller"),
    KERZENWACHS("Kerzenwachs", "Erwachen", "Kult", null, 20, "Tempel liefert mehr Essenz"),
    ERSTE_BINDUNG("Erste Bindung", "Erwachen", "Fusion", null, 20, "Aspekte Klauen und Hornschädel"),
    FALLENBAU("Fallenbau", "Erwachen", "Krieg", null, 20, "Spießgrube, Funkenfeld"),
    STOLLENBAU("Stollenbau", "Ausbau", "Grabung", SPITZHACKE, 40, "Siedlungsstufe Halle (Tempel, Fusionsaltar)"),
    GESANGSKUNST("Gesangskunst", "Ausbau", "Kult", KERZENWACHS, 40, "Gesangshalle, Zehnt +10 %"),
    ZWEITE_BINDUNG("Zweite Bindung", "Ausbau", "Fusion", ERSTE_BINDUNG, 40, "Bindung +2, Flammenmaul, Kettenfäuste"),
    NEBELKUNDE("Nebelkunde", "Ausbau", "Krieg", FALLENBAU, 40, "Nebelkammer, Zauber Schattenschleier"),
    TIEFENADER("Tiefenader", "Erhebung", "Grabung", STOLLENBAU, 80, "Basalt +25 %"),
    MAHNMALE("Mahnmale", "Erhebung", "Kult", GESANGSKUNST, 80, "Abschreckungsbauten Stufe 2 (+50 %)"),
    DRITTE_BINDUNG("Dritte Bindung", "Erhebung", "Fusion", ZWEITE_BINDUNG, 80, "Dritter Aspekt-Slot, Aschenschwingen, Glutpanzer"),
    WURZELBUND("Wurzelbund", "Erhebung", "Krieg", NEBELKUNDE, 80, "Zauber Wurzelsegen, Siedlungsstufe Zitadelle"),
}

enum class RoomType(
    val label: String, val color: Int, val icon: String,
    val basaltPerTile: Int, val goldPerTile: Int, val needsHall: Boolean, val info: String,
) {
    BRUT("Brutkammer", 0xFF6FA83A.toInt(), "🥚", 5, 0, false, "Goblins schlüpfen (10 Nahrung je Goblin)"),
    FARM("Pilzfarm", 0xFF3FBF6F.toInt(), "🍄", 3, 0, false, "Erzeugt Nahrung"),
    SCHATZ("Schatzkammer", 0xFFE0B030.toInt(), "💰", 4, 5, false, "Mehr Lagerplatz"),
    WERKSTATT("Werkstatt", 0xFF9A8070.toInt(), "⚒", 6, 0, false, "Fallen bauen und reparieren"),
    TEMPEL("Tempel", 0xFFE8D040.toInt(), "🕯", 6, 10, true, "Essenz, Forschung, Hingabe"),
    ALTAR("Fusionsaltar", 0xFFE0602A.toInt(), "⛧", 8, 10, true, "Kreaturen-Fusion"),
}

/** Raum wirkt erst ab 9 Feldern (entspricht 3 × 3). */
const val MIN_ROOM_TILES = 9

enum class BuildingType(
    val label: String, val icon: String, val basalt: Int, val gold: Int,
    val devotion: Float, val fear: Float, val requires: Tech?, val info: String,
) {
    SCHENKE("Pilzschenke", "🍺", 30, 40, 0.06f, 0f, null, "+Hingabe, verbraucht Nahrung"),
    GESANG("Gesangshalle", "🎶", 50, 0, 0.08f, 0f, Tech.GESANGSKUNST, "+Hingabe"),
    MAHNMAL("Mahnmal des Schläfers", "🗿", 40, 0, 0f, 0.06f, null, "+Furcht"),
    WACHTURM("Schwarzer Wachturm", "🗼", 40, 30, 0f, 0.04f, null, "+Furcht, beschießt Helden"),
    BRUNNEN("Blutbrunnen", "⛲", 40, 40, 0.02f, 0.02f, Tech.KERZENWACHS, "+Essenz, heilt Kreaturen in der Nähe"),
    GLOCKE("Sturmglocke", "🔔", 45, 25, 0f, 0.03f, Tech.FALLENBAU, "Läutet bei jeder Welle: Kreaturen im Blutrausch"),
}

enum class TrapType(val label: String, val icon: String, val basalt: Int, val uses: Int, val requires: Tech, val info: String) {
    SPIESS("Spießgrube", "▲", 20, 3, Tech.FALLENBAU, "30 Schaden"),
    FUNKEN("Funkenfeld", "✦", 25, 5, Tech.FALLENBAU, "Verlangsamt, 8 Feuerschaden"),
    NEBEL("Nebelkammer", "☁", 30, 3, Tech.NEBELKUNDE, "Helden irren 4 s umher"),
    KETTEN("Kettenschlinge", "⛓", 25, 4, Tech.NEBELKUNDE, "Fesselt Helden 2,5 s, 6 Schaden"),
}

enum class Spell(val label: String, val school: String, val essence: Int, val radius: Float, val requires: Tech?, val info: String) {
    FUNKENSTURM("Funkensturm", "Glut", 20, 2f, null, "35 Feuerschaden im Bereich"),
    SCHATTENSCHLEIER("Schattenschleier", "Schatten", 15, 2.5f, Tech.NEBELKUNDE, "Helden verlieren 4 s die Sicht"),
    WURZELSEGEN("Wurzelsegen", "Wurzel", 20, 3f, Tech.WURZELBUND, "Heilt Kreaturen um 40"),
}

enum class Role(val label: String) { FRONT("Frontkämpfer"), FERN("Fernkämpfer"), STUETZE("Unterstützer"), BELAGERER("Belagerer") }

/** Einheiten-Schablone: gilt für Kreaturen und Helden gleichermaßen. */
data class UnitStats(
    val hp: Float, val speed: Float, val attack: Float, val damageType: DamageType,
    val range: Float, val armor: ArmorClass, val role: Role, val cooldown: Float = 1.2f,
)

enum class Body(val label: String, val stats: UnitStats, val color: Int, val info: String) {
    ROTZAHN("Rotzahn", UnitStats(70f, 1.0f, 8f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT), 0xFF7BC043.toInt(), "Hält die Linie, provoziert"),
    MOOSSPAEHER("Moosspäher", UnitStats(40f, 1.6f, 6f, DamageType.HIEB, 3.5f, ArmorClass.LEICHT, Role.FERN), 0xFF4FB08A.toInt(), "Fernkämpfer, schnell"),
    SCHLACKENHAND("Schlackenhand", UnitStats(55f, 0.8f, 4f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.STUETZE), 0xFF8A9A50.toInt(), "Heilt Verbündete, isst weniger"),
    /** Kein Brutkörper: ein Knappe, der die Seiten gewechselt hat (siehe Ereignis „Der Überläufer“). */
    UEBERLAEUFER("Überläufer", UnitStats(85f, 0.9f, 9f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT), 0xFF8A6AC0.toInt(), "Ehemaliger Knappe, schwere Rüstung"),
}

/** Körper, die in der Brutkammer schlüpfen können. */
val Body.hatchable: Boolean get() = this != Body.UEBERLAEUFER

enum class Slot(val label: String) { KOPF("Kopf"), ARME("Arme"), RUECKEN("Rücken") }

enum class Aspect(val label: String, val slot: Slot, val instability: Int, val requires: Tech, val info: String) {
    HORNSCHAEDEL("Hornschädel", Slot.KOPF, 1, Tech.ERSTE_BINDUNG, "Schwere Rüstung, +25 Leben"),
    FLAMMENMAUL("Flammenmaul", Slot.KOPF, 2, Tech.ZWEITE_BINDUNG, "Feuerodem, Reichweite 3"),
    KLAUEN("Klauen", Slot.ARME, 1, Tech.ERSTE_BINDUNG, "+6 Nahkampfschaden"),
    KETTENFAEUSTE("Kettenfäuste", Slot.ARME, 2, Tech.ZWEITE_BINDUNG, "Dunkelschaden, Reichweite 2"),
    ASCHENSCHWINGEN("Aschenschwingen", Slot.RUECKEN, 2, Tech.DRITTE_BINDUNG, "+0,6 Tempo, 20 % Ausweichen"),
    GLUTPANZER("Glutpanzer", Slot.RUECKEN, 2, Tech.DRITTE_BINDUNG, "Wirft 30 % Nahkampfschaden zurück"),
}

enum class Trait(val label: String, val good: Boolean) {
    WAHNSINNSBLICK("Wahnsinns-Blick (+25 % Schaden)", true),
    DOPPELSCHLAG("Doppelschlag", true),
    SCHUECHTERN("Schüchtern (−30 % Schaden)", false),
    HUNGRIG("Hungrig (doppelter Unterhalt)", false),
}

enum class HeroType(val label: String, val stats: UnitStats, val healPerSec: Float = 0f) {
    KNAPPE("Knappe", UnitStats(40f, 0.9f, 6f, DamageType.HIEB, 1.1f, ArmorClass.LEICHT, Role.FRONT)),
    BOGEN("Bogenschütze", UnitStats(30f, 0.9f, 5f, DamageType.HIEB, 4f, ArmorClass.LEICHT, Role.FERN, 1.5f)),
    SCHILDRITTER("Schildritter", UnitStats(95f, 0.6f, 7f, DamageType.HIEB, 1.1f, ArmorClass.SCHWER, Role.FRONT)),
    PRIESTERIN("Priesterin", UnitStats(45f, 0.8f, 4f, DamageType.FEUER, 3f, ArmorClass.GEIST, Role.STUETZE, 1.5f), 5f),
    PALADIN("Paladin", UnitStats(280f, 0.6f, 14f, DamageType.HIEB, 1.2f, ArmorClass.SCHWER, Role.FRONT, 1.4f), 2f),
    /** Der Anführer der Lichtwacht: Lichtstoß heilt seine Leute, unter halbem Leben schwört er Rache. */
    ALDRIC("Bruder Aldric", UnitStats(560f, 0.55f, 18f, DamageType.HIEB, 1.3f, ArmorClass.SCHWER, Role.FRONT, 1.3f)),
}

object Waves {
    val list: List<List<HeroType>> = listOf(
        List(3) { HeroType.KNAPPE },
        List(4) { HeroType.KNAPPE } + HeroType.BOGEN,
        List(2) { HeroType.SCHILDRITTER } + List(3) { HeroType.KNAPPE },
        listOf(HeroType.PRIESTERIN) + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN },
        listOf(HeroType.PALADIN, HeroType.PRIESTERIN, HeroType.SCHILDRITTER, HeroType.SCHILDRITTER, HeroType.KNAPPE, HeroType.KNAPPE, HeroType.BOGEN, HeroType.ALDRIC),
    )
    val lessons = listOf(
        "Grundlagen, Fallen", "Fernkämpfer erkennen", "Schwere Rüstung braucht Feuer oder Dunkel",
        "Heiler zuerst ausschalten", "Bruder Aldric selbst führt den Paladin",
    )
}

enum class Ration(val label: String, val foodPerFollower: Float, val devotion: Float) {
    MAGER("mager", 0.004f, -0.06f), NORMAL("normal", 0.008f, 0f), REICHLICH("reichlich", 0.015f, 0.06f)
}

enum class Tithe(val label: String, val goldPerFollower: Float, val devotion: Float) {
    NIEDRIG("niedrig", 0.012f, 0.04f), NORMAL("normal", 0.022f, 0f), HOCH("hoch", 0.038f, -0.07f)
}

enum class Stance(val label: String, val chance: Float, val loot: Float, val info: String) {
    VORSICHTIG("Vorsichtig", 0.15f, 0.7f, "Kreaturen kehren sicher zurück"),
    AUSGEWOGEN("Ausgewogen", 0f, 1f, "Leichte Verletzungen"),
    PLUENDERND("Plündernd", -0.15f, 1.4f, "Kreaturen können länger ausfallen"),
}

enum class ExpeditionTarget(
    val label: String, val hours: Int, val danger: String, val baseChance: Float,
    val gold: Int, val basalt: Int, val food: Int, val essence: Int, val relics: Int,
) {
    HELLBACH("Dorf Hellbach (Vorratshäuser)", 2, "niedrig", 0.8f, 120, 0, 90, 0, 0),
    LUCAN("Kloster Sankt Lucan (Krypta)", 4, "mittel", 0.62f, 30, 0, 0, 45, 1),
    EISENMUND("Eisenmund-Stollen", 8, "hoch", 0.45f, 110, 220, 0, 10, 1),
}

data class Omen(val title: String, val text: String, val apply: (Game) -> Unit)

object Omens {
    val list = listOf(
        Omen("Ein schwarzer Käfer im Brot", "Die Anhänger deuten es als gutes Zeichen. +8 Hingabe.") { it.devotion += 8f },
        Omen("Pilzfäule", "Ein Teil der Vorräte ist verdorben. −25 Nahrung.") { it.food = (it.food - 25f).coerceAtLeast(0f) },
        Omen("Eine Glühspalte öffnet sich", "Rohe Essenz sickert in den Tempel. +15 Essenz.") { it.essence += 15f },
        Omen("Der Schläfer dreht sich um", "Der Berg zittert. Alle haben ein bisschen Angst. +10 Furcht.") { it.fear += 10f },
        Omen("Ein Wichtel findet eine Münze", "Und dann noch eine. Und noch eine. +40 Gold.") { it.gold += 40f },
        Omen("Ein Idol im Geröll", "Ein geschnitztes Idol bündelt die Hingabe. +5 Hingabe, +10 Essenz.") { it.devotion += 5f; it.essence += 10f },
        Omen("Verdächtiges Schweigen", "Niemand sagt „Tiefer!“. Niemand sagt „Und weiter!“. −6 Hingabe.") { it.devotion -= 6f },
        Omen("Gerölllawine", "Ein Stollen stürzt ein, doch das Geröll ist brauchbar. +40 Basalt.") { it.basalt += 40f },
        Omen("Blutmond", "Der Mond über Karrak Ul färbt sich rot. Die Helden heute sind zäher (+25 % Leben), doch jeder Gefallene bringt doppelte Beute und nährt den Traum des Schläfers doppelt.") { it.bloodMoon = true },
    )
}

// =====================================================================
// Träume des Schläfers: Wahl aus zwei dauerhaften Segen.
// =====================================================================

enum class Boon(val label: String, val text: String) {
    BLUTDURST("Blutdurst", "Kreaturen richten 15 % mehr Schaden an."),
    STEINHERZ("Steinherz", "Der Herzstein hält 150 Schläge mehr aus."),
    GOLDREGEN("Goldregen", "Der Zehnt bringt 20 % mehr Gold."),
    WUEHLER("Wühlende Träume", "Wichtel graben 30 % schneller."),
    DORNEN("Dornenträume", "Fallen richten 50 % mehr Schaden an."),
    SEELENZUG("Seelenzug", "Jeder gefallene Held gibt 4 Essenz."),
    WACHE("Wache Augen", "Wachtürme schießen doppelt so oft."),
    PILZTRAUM("Pilztraum", "Pilzfarmen wachsen 25 % schneller."),
    ZAEHE("Zähe Brut", "Kreaturen haben 20 % mehr Leben."),
    FLINK("Flinke Klauen", "Kreaturen laufen 15 % schneller."),
}

/** Erfahrungsstufen der Kreaturen: Schwelle (Erfahrung) und Name. */
object Veterancy {
    val thresholds = intArrayOf(0, 60, 160, 320, 560)
    val names = listOf("Frischling", "Veteran", "Elite", "Champion", "Legende")
    fun level(xp: Float): Int = thresholds.indexOfLast { xp >= it }.coerceAtLeast(0)
}

object Lore {
    val intro = listOf(
        "Erwachen" to "Unter dem eingestürzten Gipfel von Karrak Ul liegt ein Höhlensystem, das die Oberwelt vergessen will. Darin schläft etwas: der Tiefschläfer Ysh’gorath.",
        "Der Riss" to "Vor tausend Jahren versiegelte die Lichtwacht den Schläfer mit sieben Siegelsteinen. Einer ist beim Einsturz gebrochen. Aus dem Riss drängen Glut und Dämonen in den Berg.",
        "Der Bund" to "Ein paar Goblins haben die Schriften des alten Kults gefunden. Dich, einen gestrandeten Gelehrten der Lichtwacht, haben sie zum Hohepriester ausgerufen. Weil du lesen kannst.\n\n„Tiefer!“ – „Und weiter!“",
        "Der erste Angriff" to "Die Lichtwacht hat den Riss bemerkt. Bruder Aldric schickt Knappen durch das Oberwelttor. Grabe, baue, verschmelze – und schütze den Herzstein.",
    )
    val afterWave = listOf(
        "Grubba Rotzahn" to "„Drei Knappen! Drei! Die Oberwelt nimmt uns nicht ernst.“ Grubba grinst. Dann schaut er zu den Dämonen hinüber und hört auf zu grinsen.",
        "Ein Brief" to "Bei einem gefallenen Bogenschützen findet ihr einen Brief. Bruder Aldric fragt nach einem Gelehrten, der vor Jahren im Berg verschwand.",
        "Die Eisenzunft" to "Zwerge aus Eisenmund klopfen an. Sie wollen Basalt und bieten Gold. Oder etwas Zeit, bevor die Lichtwacht wiederkommt. (Handel im Kult-Menü freigeschaltet.)",
        "Vessa" to "Vessa, die Gebundene, betrachtet die Siegelsteine länger als nötig. „Sie halten ihn nicht fest“, sagt sie. „Sie trinken von ihm.“ Dann schweigt sie wieder.",
        "Das Ende der Welle" to "Bruder Aldric fällt. Die Lichtwacht zieht sich zurück. Unter euch dreht sich der Schläfer im Schlaf – und schläft tiefer.\n\nDer Proof of Concept ist gewonnen.",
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

enum class Commandment(val label: String, val pro: String, val con: String, val mods: Mods) {
    GESANG("Niemand verlässt die Halle vor dem Gesang", "+Hingabe", "−15 % Arbeit", Mods(devotion = 0.07f, work = -0.15f)),
    TIEFER("Tiefer, immer tiefer", "Graben +50 %", "−Hingabe", Mods(dig = 0.5f, devotion = -0.03f)),
    ZEHNT("Der Zehnt ist heilig", "Gold +25 %", "−Hingabe", Mods(gold = 0.25f, devotion = -0.04f)),
    PILZE("Jeder Pilz ist ein Gebet", "Nahrung +30 %", "Essenz −25 %", Mods(food = 0.3f, essence = -0.25f)),
    STILLE("Die Nacht der Stille", "Essenz +40 %, +Hingabe", "Graben −30 %", Mods(essence = 0.4f, devotion = 0.02f, dig = -0.3f)),
    FURCHT("Fürchte den Schläfer", "+Furcht", "Gold −10 %", Mods(fear = 0.06f, gold = -0.1f)),
    FLEISCH("Das Fleisch ist formbar", "Bindung +2", "Fusion kostet 50 % mehr", Mods(binding = 2, fusionCost = 0.5f)),
    KEIN_HELD("Kein Held kehrt heim", "Kreaturen +20 % Schaden, +Furcht", "−Hingabe", Mods(creatureDamage = 0.2f, fear = 0.02f, devotion = -0.04f)),
    TEILEN("Wer hat, der teilt", "Keine Diebstähle, +Hingabe", "Gold −10 %", Mods(noTheft = true, gold = -0.1f, devotion = 0.02f)),
    SCHWEIGEN("Die Zellen schweigen", "Expeditionen +15 % Erfolg", "−4 Anhängerplätze", Mods(expedition = 0.15f, followerCap = -4)),
    GNADE("Die Hand ist gnädig", "Antreiben kostet keine Stimmung", "−5 % Arbeit", Mods(freeHand = true, work = -0.05f)),
}

/** Kultränge: Jeder Rang öffnet einen weiteren Platz für ein Gebot. */
enum class Rank(val label: String, val renown: Int) {
    ANWAERTER("Anwärter", 0), JUENGER("Jünger", 3), FACKELTRAEGER("Fackelträger", 7),
    FLUESTERER("Flüsterer", 12), HOHEPRIESTER("Hohepriester", 18),
}

// =====================================================================
// Ziele: führen durch die ersten Minuten und geben kleine Belohnungen.
// =====================================================================

enum class Hint { DIG, ROOMS, BUILDINGS, TRAPS, RESEARCH, CULT, CREATURES, EXPEDITIONS, HAND, NONE }

class Objective(
    val title: String, val text: String, val hint: Hint, val reward: String,
    val done: (Game) -> Boolean, val grant: (Game) -> Unit,
)

object Objectives {
    val list = listOf(
        Objective("Tiefer!", "Tippe ⛏ Bauen → Graben und wische über 6 Felsfelder. Deine Wichtel schlagen sie frei.", Hint.DIG, "+30 Basalt",
            { it.tilesDug >= 6 }, { it.basalt += 30f }),
        Objective("Nahrung für den Bund", "Lege eine Pilzfarm mit mindestens 9 Feldern auf freiem Boden an.", Hint.ROOMS, "+40 Gold",
            { it.roomWorks(RoomType.FARM) }, { it.gold += 40f }),
        Objective("Die Hand des Bundes", "Tippe einen Wichtel an, um ihn anzutreiben – oder ziehe eine Kreatur an einen anderen Ort.", Hint.HAND, "+20 Gold",
            { it.handUses >= 1 }, { it.gold += 20f }),
        Objective("Wissen ist Macht", "Erforsche eine Technologie. Forschungspunkte sammeln sich von selbst.", Hint.RESEARCH, "+20 Essenz",
            { it.techs.isNotEmpty() }, { it.essence += 20f }),
        Objective("Das erste Gebot", "Verkünde im Kult-Menü ein Gebot. Jedes hat einen Vorteil und einen Preis.", Hint.CULT, "+10 Essenz",
            { it.commandments.isNotEmpty() }, { it.essence += 10f }),
        Objective("Neues Leben", "Baue eine Brutkammer (9 Felder). Dort schlüpfen neue Goblins.", Hint.ROOMS, "+30 Nahrung",
            { it.roomWorks(RoomType.BRUT) }, { it.food += 30f }),
        Objective("Die Lichtwacht kommt", "Überstehe die erste Welle. Wirke Funkensturm auf die Helden, wenn es eng wird.", Hint.NONE, "+50 Gold",
            { it.waveIndex >= 1 }, { it.gold += 50f }),
        Objective("Furcht und Hingabe", "Errichte ein Gebäude für Unterhaltung oder Abschreckung.", Hint.BUILDINGS, "+20 Essenz",
            { g -> g.building.any { it >= 0 } }, { it.essence += 20f }),
        Objective("Die Halle", "Erforsche Stollenbau. Damit wird der Bund zur Halle und kann Tempel und Fusionsaltar bauen.", Hint.RESEARCH, "+40 Basalt",
            { it.has(Tech.STOLLENBAU) }, { it.basalt += 40f }),
        Objective("Feuer im Fleisch", "Baue einen Fusionsaltar, erforsche Erste Bindung und verschmelze einen Goblin.", Hint.CREATURES, "+25 Essenz",
            { g -> g.creatures.any { it.aspects.isNotEmpty() } }, { it.essence += 25f }),
        Objective("Eine Zelle zieht aus", "Schicke bis zu drei Kreaturen auf Expedition. Sie kommen zurück, auch wenn die App zu ist.", Hint.EXPEDITIONS, "+30 Gold",
            { it.expeditionsSent >= 1 }, { it.gold += 30f }),
        Objective("Spieß und Funken", "Baue eine Werkstatt, erforsche Fallenbau und stelle eine Falle in den Gang.", Hint.TRAPS, "+30 Basalt",
            { g -> g.trap.any { it >= 0 } }, { it.basalt += 30f }),
        Objective("Der Schläfer träumt weiter", "Überstehe alle fünf Wellen der Lichtwacht.", Hint.NONE, "Sieg",
            { it.waveIndex >= Waves.list.size }, { }),
    )
}
