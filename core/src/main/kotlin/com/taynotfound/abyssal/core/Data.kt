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

enum class Tile { HARD, ROCK, FLOOR, GATE, HEART }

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
}

enum class TrapType(val label: String, val icon: String, val basalt: Int, val uses: Int, val requires: Tech, val info: String) {
    SPIESS("Spießgrube", "▲", 20, 3, Tech.FALLENBAU, "30 Schaden"),
    FUNKEN("Funkenfeld", "✦", 25, 5, Tech.FALLENBAU, "Verlangsamt, 8 Feuerschaden"),
    NEBEL("Nebelkammer", "☁", 30, 3, Tech.NEBELKUNDE, "Helden irren 4 s umher"),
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
}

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
}

object Waves {
    val list: List<List<HeroType>> = listOf(
        List(3) { HeroType.KNAPPE },
        List(4) { HeroType.KNAPPE } + HeroType.BOGEN,
        List(2) { HeroType.SCHILDRITTER } + List(3) { HeroType.KNAPPE },
        listOf(HeroType.PRIESTERIN) + List(3) { HeroType.SCHILDRITTER } + List(2) { HeroType.BOGEN },
        listOf(HeroType.PALADIN, HeroType.PRIESTERIN, HeroType.SCHILDRITTER, HeroType.SCHILDRITTER, HeroType.KNAPPE, HeroType.KNAPPE, HeroType.BOGEN),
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
    )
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
    const val DAY_SECONDS = 360f
    const val WAVE_AT = 0.6f
    const val DIG_SECONDS = 2.5f
    const val BASALT_PER_DIG = 6f
    const val IMP_SPEED = 2.2f
    const val IMP_COST_GOLD = 60f
    const val MAX_IMPS = 12
    const val HEART_HP = 400f
    const val WOUNDED_SECONDS = 30f
    const val FUSION_SECONDS_PER_ASPECT = 45f
    const val ESSENCE_PER_ASPECT = 15f
    const val HATCH_SECONDS = 25f
    const val HATCH_FOOD = 10f
    const val BASE_STORAGE = 300f
    const val STORAGE_PER_TREASURY_TILE = 60f
    const val OFFLINE_RATE = 0.5f
    const val OFFLINE_MAX_MS = 8L * 3600 * 1000
    const val REFILL_MS = 8L * 3600 * 1000
}
