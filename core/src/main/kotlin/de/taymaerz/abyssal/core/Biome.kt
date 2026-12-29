package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Biome der Tiefe. Jedes Feld der Karte gehört zu einem Biom; es bestimmt, wie schnell man dort geht und gräbt,
 * was das Bauen kostet und hält, und wie gekämpft wird.
 *
 * - [walk]: Lauftempo aller Einheiten (Wichtel, Kreaturen, Helden).
 * - [dig]: Grabzeit (größer = langsamer).
 * - [build]: Basaltkosten für Räume und Bauten, [structure]: deren Haltbarkeit.
 * - [fire]/[dark]/[blow]: Schaden nach Schadensart, [guard]: erlittener Schaden insgesamt (kleiner = besser geschützt).
 * - [food]: Ertrag der Nahrungsräume, [essence]: Ertrag der Tempel.
 * - [crops]: Nahrungsräume, die hier besonders gedeihen (×1,5 obendrauf).
 */
enum class Biome(
    private val labelRaw: String,
    private val infoRaw: String,
    val walk: Float = 1f,
    val dig: Float = 1f,
    val build: Float = 1f,
    val structure: Float = 1f,
    val fire: Float = 1f,
    val dark: Float = 1f,
    val blow: Float = 1f,
    val guard: Float = 1f,
    val food: Float = 1f,
    val essence: Float = 1f,
    val crops: Set<RoomType> = emptySet(),
    /** Farbstich für die Darstellung. */
    val tint: Int,
) {
    FELS("Fels|Bedrock", "Gewöhnlicher Fels – keine Besonderheiten.|Ordinary rock – nothing special.",
        tint = 0x00000000),
    SANDSTEIN("Sandstein|Sandstone",
        "Weich: Graben 40 % schneller, Bauen 20 % billiger, aber Bauten halten 20 % weniger. Sand bremst: Laufen −10 %.|Soft: digging 40 % faster, building 20 % cheaper, but structures 20 % weaker. Sand slows: walking −10 %.",
        walk = 0.9f, dig = 0.6f, build = 0.8f, structure = 0.8f, tint = 0xFFD8A860.toInt()),
    HOELLE("Höllengehöhl|Hellish Hollow",
        "Glut und Schwefel: Feuer trifft 35 % härter, Graben 30 % langsamer. Glutgarten und Schwefelbeet gedeihen.|Embers and brimstone: fire hits 35 % harder, digging 30 % slower. Ember gardens and sulfur beds thrive.",
        dig = 1.3f, fire = 1.35f, food = 0.8f, crops = setOf(RoomType.GLUTGARTEN, RoomType.SCHWEFELBEET), tint = 0xFFE04018.toInt()),
    KERN("Erdmittelpunktgestein|Core Stone",
        "Uralt und dicht: Graben 2,5× so lang, Bauen 30 % teurer, aber Bauten halten 50 % mehr und wer hier steht, nimmt 15 % weniger Schaden. Reiche Adern.|Ancient and dense: digging takes 2.5×, building costs 30 % more, but structures hold 50 % more and units here take 15 % less damage. Rich veins.",
        dig = 2.5f, build = 1.3f, structure = 1.5f, guard = 0.85f, tint = 0xFF8A3A6A.toInt()),
    TROPFSTEIN("Tropfsteinhöhle|Dripstone Cave",
        "Säulen und Zapfen: Laufen −15 %, aber Deckung – 10 % weniger Schaden. Tempel liefern 20 % mehr Essenz.|Pillars and spikes: walking −15 %, but cover – 10 % less damage. Temples yield 20 % more essence.",
        walk = 0.85f, dig = 1.2f, guard = 0.9f, essence = 1.2f, tint = 0xFFB8B0A0.toInt()),
    SEE("Höhlensee|Cave Lake",
        "Tiefes Wasser versperrt den Weg (später: Brücken). Am Ufer: Feuer −30 %, Nahrung +25 %, Reis gedeiht.|Deep water blocks the way (later: bridges). On the shore: fire −30 %, food +25 %, rice thrives.",
        walk = 0.95f, dig = 0.9f, fire = 0.7f, food = 1.25f, crops = setOf(RoomType.REISTERRASSE, RoomType.REISFELD), tint = 0xFF2A6AC0.toInt()),
    TUEMPEL("Höhlentümpel|Cave Pools",
        "Flaches Wasser: Waten kostet 40 % Tempo, Feuer −20 %, Graben 20 % schneller (nasser Fels). Nahrung +15 %.|Shallow water: wading costs 40 % speed, fire −20 %, digging 20 % faster (wet rock). Food +15 %.",
        walk = 0.6f, dig = 0.8f, fire = 0.8f, food = 1.15f, crops = setOf(RoomType.REISTERRASSE, RoomType.REISFELD), tint = 0xFF3A9AA0.toInt()),
    MOOS("Höhlenmoos|Cave Moss",
        "Weicher, nährender Grund: Nahrung +40 %, Graben 20 % schneller – doch Moos brennt: Feuer +25 %.|Soft, nourishing ground: food +40 %, digging 20 % faster – but moss burns: fire +25 %.",
        dig = 0.8f, fire = 1.25f, food = 1.4f, crops = setOf(RoomType.GRUFTMOOS, RoomType.WALDBEET, RoomType.FARM), tint = 0xFF4A9A3A.toInt()),
    EIS("Höhleneis|Cave Ice",
        "Glatt und kalt: Man rutscht 20 % schneller, gräbt 40 % langsamer; Kälte lähmt – Hiebe −10 %, Feuer schmilzt durch (+15 %). Nahrung −30 %, Frostbeet gedeiht, Bauten halten 20 % mehr.|Slick and cold: you slide 20 % faster, dig 40 % slower; cold numbs – blows −10 %, fire melts through (+15 %). Food −30 %, frost beds thrive, structures hold 20 % more.",
        walk = 1.2f, dig = 1.4f, structure = 1.2f, fire = 1.15f, blow = 0.9f, food = 0.7f, crops = setOf(RoomType.FROSTBEET), tint = 0xFFA8E0FF.toInt());

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    fun damage(type: DamageType): Float = guard * when (type) {
        DamageType.FEUER -> fire
        DamageType.DUNKEL -> dark
        DamageType.HIEB, DamageType.STICH, DamageType.WUCHT -> blow
        // Wo Feuer schlecht brennt, beißt der Frost, und Wasser leitet den Blitz.
        DamageType.FROST -> if (this == EIS) 1.2f else (2f - fire).coerceIn(0.75f, 1.25f)
        DamageType.BLITZ -> if (this == SEE || this == TUEMPEL) 1.25f else 1f
        DamageType.HEILIG -> (2f - dark).coerceIn(0.75f, 1.25f)
        DamageType.SCHALL -> if (this == TROPFSTEIN) 1.2f else 1f
        DamageType.GIFT -> 1f
    }

    /** Ertrag eines Raumfelds hier im Vergleich zu Fels. */
    fun roomYield(type: RoomType): Float {
        val crop = if (type in crops) 1.5f else 1f
        return when {
            type == RoomType.TEMPEL -> essence
            type.isFood -> food * crop
            else -> 1f
        }
    }

    companion object {
        /** Felder um den Herzstein bleiben Fels, damit jeder Start fair ist. */
        const val HOME_RADIUS = 5f
        /** Breite des Übergangssaums zwischen zwei Biomen (in Feldern). */
        const val SEAM = 1.6f

        /**
         * Legt die Biome für eine Karte [w] × [h] aus. Voronoi-Zellen mit verbogenen Grenzen; an den Grenzen mischen
         * sich beide Biome feldweise (natürlicher Übergang). [homes] sind Herzsteine, um die Fels bleibt.
         */
        fun generate(w: Int, h: Int, seed: Long, homes: List<Pair<Int, Int>>): ByteArray {
            val r = Random(seed xor 0xB10E5L)
            val cells = (w * h) / 75 + 3
            val sx = FloatArray(cells) { r.nextFloat() * w }
            val sy = FloatArray(cells) { r.nextFloat() * h }
            // Gewöhnlicher Fels und Erdmittelpunktgestein (zäh!) sind seltener als die anderen.
            val weighted = entries.flatMap { b -> List(when (b) { FELS, KERN -> 1; else -> 2 }) { b } }
            val sb = IntArray(cells) { weighted[r.nextInt(weighted.size)].ordinal }
            val seedInt = r.nextInt()
            val out = ByteArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                // Verbogene Koordinaten: Grenzen werden wellig statt gerade.
                val wx = x + (noise(x * 0.18f, y * 0.18f, seedInt) - 0.5f) * 6f
                val wy = y + (noise(x * 0.18f + 31f, y * 0.18f + 17f, seedInt) - 0.5f) * 6f
                var b1 = 0; var d1 = Float.MAX_VALUE; var b2 = 0; var d2 = Float.MAX_VALUE
                for (k in 0 until cells) {
                    val d = hypot(wx - sx[k], wy - sy[k])
                    if (d < d1) { d2 = d1; b2 = b1; d1 = d; b1 = sb[k] } else if (d < d2) { d2 = d; b2 = sb[k] }
                }
                var b = b1
                // Saum: je näher an der Grenze, desto eher das Nachbarbiom.
                val edge = (d2 - d1) / SEAM
                if (b2 != b1 && edge < 1f && hash(x, y, seedInt) < 0.5f * (1f - edge)) b = b2
                // Rund um jeden Herzstein Fels, nach außen auslaufend.
                val home = homes.minOfOrNull { hypot(x - it.first.toFloat(), y - it.second.toFloat()) } ?: 99f
                if (home < HOME_RADIUS || (home < HOME_RADIUS + 2f && hash(x + 91, y + 7, seedInt) < (HOME_RADIUS + 2f - home) / 2f)) b = FELS.ordinal
                out[y * w + x] = b.toByte()
            }
            return out
        }

        private fun hash(x: Int, y: Int, s: Int): Float {
            var v = x * 374761393 + y * 668265263 + s * 982451653
            v = (v xor (v ushr 13)) * 1274126177
            v = v xor (v ushr 16)
            return (v and 0xFFFFFF) / 16777216f
        }

        /** Weiches Wertrauschen 0..1. */
        fun noise(x: Float, y: Float, s: Int): Float {
            val gx = floor(x).toInt(); val gy = floor(y).toInt()
            val fx = x - gx; val fy = y - gy
            val ux = fx * fx * (3 - 2 * fx); val uy = fy * fy * (3 - 2 * fy)
            val a = hash(gx, gy, s) + (hash(gx + 1, gy, s) - hash(gx, gy, s)) * ux
            val b = hash(gx, gy + 1, s) + (hash(gx + 1, gy + 1, s) - hash(gx, gy + 1, s)) * ux
            return a + (b - a) * uy
        }

        /**
         * Anteil tiefen Wassers an jeder Zone. Vorbild sind die Karten von Age of Empires II mit einzelnen Seen im Land:
         * deutlich mehr Wasser als auf reinen Landkarten, aber genug Boden für jede Siedlung.
         */
        const val LAKE_SHARE = 0.12f
        /** Kleinster und größter See (Felder). */
        const val LAKE_MIN = 10
        const val LAKE_MAX = 34

        /** Ob ein Feld tief im See liegt (alle Nachbarn im Umkreis 1 sind ebenfalls See). */
        fun deepLake(biome: ByteArray, w: Int, h: Int, x: Int, y: Int): Boolean {
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx !in 0 until w || ny !in 0 until h) return false
                if (biome[ny * w + nx].toInt() != SEE.ordinal) return false
            }
            return abs(hash(x, y, 77)) < 0.85f
        }
    }
}

/** Nahrungsräume: die Pilzfarm und die eigenen Nahrungsräume aller Fraktionen. */
val RoomType.isFood: Boolean get() = this == RoomType.FARM || faction != null
