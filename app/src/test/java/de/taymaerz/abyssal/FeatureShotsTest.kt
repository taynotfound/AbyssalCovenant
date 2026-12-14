package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.CreatureDesign
import de.taymaerz.abyssal.core.Crafted
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Imp
import de.taymaerz.abyssal.core.Item
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.PartSlot
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.ShipType
import de.taymaerz.abyssal.core.Species
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.equip
import de.taymaerz.abyssal.core.regroupBattalions
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

/**
 * Bilder der neueren Systeme, mit dem echten Renderer und den echten Menüs:
 * Bauten am Wasser mit Schiffen, Bataillon, gebastelte Kreatur, Labor, Inventar, Werks-Menüs –
 * und Einzelbilder aller Leerlauf-Gags (daraus werden die GIFs im README).
 *
 * Aufruf: `./gradlew :app:testDebugUnitTest --tests '*FeatureShots*'`
 * Ausgabe: PNGs in `docs/screenshots/features` und Einzelbilder in `app/build/gag-frames`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureShotsTest {

    private class ShotHost(override val game: Game, private val height: Int) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = height.toFloat()
        override fun highlightTiles(): List<Int> = emptyList()
    }

    private val out = File("../docs/screenshots/features").apply { mkdirs() }
    private val problems = mutableListOf<String>()

    private fun attempt(name: String, block: () -> Unit) {
        try { block() } catch (t: Throwable) { problems += "$name: ${t::class.simpleName}: ${t.message}"; t.printStackTrace() }
    }

    private fun save(bmp: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Eine Bildtafel: je Zelle ein Feld (96 px), darunter der Name. */
    private fun gallery(file: File, items: List<Pair<String, (Canvas) -> Unit>>, cols: Int) {
        val cell = 96f; val gap = 36f; val pad = 12f
        val rows = (items.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap((cols * (cell + pad * 2)).toInt(), (rows * (cell + gap + pad)).toInt() + 8, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF2A211D.toInt())
        val tile = android.graphics.Paint().apply { color = 0xFF3A2F29.toInt() }
        val text = android.graphics.Paint().apply { color = 0xFFE8DCC2.toInt(); textSize = 15f; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }
        for ((n, it) in items.withIndex()) {
            val x = (n % cols) * (cell + pad * 2) + pad; val y = (n / cols) * (cell + gap + pad) + pad
            c.drawRect(x, y, x + cell, y + cell, tile)
            c.save(); c.translate(x, y); c.scale(cell, cell); it.second(c); c.restore()
            val label = it.first.let { l -> if (text.measureText(l) > cell + pad * 2 - 4) l.take(14) + "…" else l }
            c.drawText(label, x + cell / 2, y + cell + 20f, text)
        }
        save(bmp, file); bmp.recycle()
    }

    private fun view(ctx: Context, g: Game, w: Int, h: Int): GameView {
        val v = GameView(ctx, ShotHost(g, h))
        v.paused = true
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        return v
    }

    private fun shoot(v: GameView, file: File, fx: Float, fy: Float, time: Float = 1f) {
        v.fixedTime = time
        v.focus(fx, fy)
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        save(bmp, file)
        bmp.recycle()
    }

    /** Eine Basis am Wasser (Startwert 7: Herz bei 13,35, See links bei x 1–4). */
    private fun waterBase(): Game {
        val g = Game(7)
        g.chooseFaction(Faction.BUND)
        g.basalt = 4000f; g.gold = 4000f; g.food = 500f; g.essence = 200f
        g.techs += Tech.SPITZHACKE; g.techs += Tech.STOLLENBAU
        g.biome.fill(0)
        for (y in 24..34) for (x in 5..23) { val i = g.idx(x, y); if (g.tiles[i] == Tile.ROCK || g.tiles[i] == Tile.GOLD) g.tiles[i] = Tile.FLOOR }
        g.mapVersion++
        return g
    }

    @Test
    fun renderFeatures() {
        val ctx = RuntimeEnvironment.getApplication()
        Settings.load(ctx.getSharedPreferences("abyssal-features", Context.MODE_PRIVATE))
        Music.enabled = false; Sfx.enabled = false; Lang.english = false
        Pal.init(ctx)
        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels; val h = (dm.heightPixels * 0.72f).toInt()

        // 1. Bauten am Wasser, Schiffe, Straße, Bataillon, gebastelte Kreatur
        attempt("works") {
            val g = waterBase()
            val errs = listOf(
                "Werft" to g.placeBuilding(5, 30, BuildingType.WERFT),
                "Wasserbrut" to g.placeBuilding(5, 32, BuildingType.WASSERBRUT),
                "Markt" to g.placeBuilding(8, 26, BuildingType.MARKT),
                "Taverne" to g.placeBuilding(11, 26, BuildingType.TAVERNE),
                "Gilde" to g.placeBuilding(17, 26, BuildingType.SOELDNERGILDE),
            ) + (9..14).map { "Straße" to g.placeBuilding(it, 30, BuildingType.STRASSE) } + listOf(
                // Brücke: das nächste tiefe Wasserfeld neben festem Boden
                "Brücke" to (0 until g.tiles.size).filter { i -> g.tiles[i] == Tile.WASSER && listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).any { (dx, dy) -> val nx = i % g.W + dx; val ny = i / g.W + dy; g.inside(nx, ny) && g.walkable(g.idx(nx, ny)) } }
                    .minByOrNull { i -> val dx = i % g.W - 4; val dy = i / g.W - 29; dx * dx + dy * dy }
                    ?.let { i -> g.placeBuilding(i % g.W, i / g.W, BuildingType.BRUECKE) },
            ).filter { it.second != null }
            errs.forEach { println("Bau: ${it.first}: ${it.second}") }
            g.structureHp.fill(999f)
            g.ships[ShipType.FISCHERBOOT] = 1; g.ships[ShipType.HANDELSSCHIFF] = 1; g.ships[ShipType.GALEERE] = 1
            g.creatures.clear()
            repeat(9) { val c = g.spawnCreature(Body.ROTZAHN); c.x = 16.5f + it % 3; c.y = 29.6f + it / 3 }
            g.regroupBattalions()
            val d = CreatureDesign("t", "Hydrakrake", Faction.BUND, Species.HYDRA, Species.KRAKE, setOf(PartSlot.ARME, PartSlot.BEINE))
            g.spawnCreature(d.look).apply {
                craft = Crafted(d); hp = maxHp; x = 21.5f; y = 30.6f
                craft!!.inv.bag[0] = Item.EISENHELM; g.equip(this, 0)
                craft!!.inv.bag[0] = Item.EISENSCHWERT; g.equip(this, 0)
                craft!!.inv.bag[0] = Item.DRACHENCAPE; g.equip(this, 0)
            }
            g.spawnCreature(Body.UNTOT_SKELETT).apply { x = 13.5f; y = 31.6f }
            g.mapVersion++
            val v = view(ctx, g, w, h)
            shoot(v, File(out, "works.png"), 7f, 29.5f)
            shoot(v, File(out, "battalion.png"), 18f, 30.5f, 2.3f)
        }

        // 2. Einzelbilder der Gags: je Reihe sechs Figuren, jede mit erzwungenem Gag
        attempt("gags") {
            val rows = linkedMapOf(
                "skelett" to listOf("KOPFWURF", "KOPFLOS", "DRIBBELN", "JUBEL", "ZITTERN", "KRUEMEL"),
                "kreaturen" to listOf("PIROUETTE", "HINFALLEN", "TANZ", "EINSCHLAFEN", "NIESEN", "FURZ"),
                "lage" to listOf("JUBEL", "ZITTERN", "MAGEN", "SCHMOLLEN", "HEULEN", "SCHWITZEN"),
                "wichtel" to listOf("JONGLIEREN", "SELBSTTREFFER", "NICKERCHEN", "VERSTECKEN", "NAGEN", "JUBEL"),
                "helden" to listOf("KAEMMEN", "POSE", "STOLPERN", "SCHLOTTERN", "NASE", "NASE"),
            )
            val looks = mapOf("skelett" to Body.UNTOT_SKELETT, "kreaturen" to Body.ROTZAHN, "lage" to Body.MOOSSPAEHER)
            for ((row, gags) in rows) {
                val g = waterBase()
                g.creatures.clear(); g.imps.clear(); g.heroes.clear()
                val v = view(ctx, g, w, (h * 0.4f).toInt())
                val y = 29.6f
                gags.forEachIndexed { i, gag ->
                    val x = 8.5f + i * 1.5f
                    when (row) {
                        "wichtel" -> { val imp = Imp(x, y); g.imps += imp; v.renderer.forceGags[System.identityHashCode(imp)] = gag }
                        "helden" -> {
                            val hero = Hero(listOf(HeroType.KNAPPE, HeroType.BOGEN, HeroType.SCHILDRITTER, HeroType.PRIESTERIN, HeroType.KNAPPE, HeroType.PALADIN)[i], x, y)
                            if (gag == "SCHLOTTERN") hero.hp = hero.maxHp * 0.3f
                            g.heroes += hero; v.renderer.forceGags[System.identityHashCode(hero)] = gag
                        }
                        else -> { val c = g.spawnCreature(looks.getValue(row)); c.x = x; c.y = y; v.renderer.forceGags[c.id] = gag }
                    }
                }
                // Neben dem zweiten Naserümpfer lässt ein Goblin eine fahren
                if (row == "helden") { val c = g.spawnCreature(Body.ROTZAHN); c.x = 8.5f + 5 * 1.5f - 0.9f; c.y = y; v.renderer.forceGags[c.id] = "FURZ" }
                g.mapVersion++
                val frames = 48
                for (f in 0 until frames) shoot(v, File("build/gag-frames/$row/%02d.png".format(f)), 12.25f, y - 0.3f, f / 12f)
            }
        }

        // 2b. Bestiarium: die Körperformen der Fraktionen, stehend und laufend
        attempt("bestiary") {
            val bodies = listOf(
                Body.ROTZAHN, Body.GRUBENHUND, Body.GRABSPINNE, Body.LOVE_SHOGGOTH, Body.HUHN_KAMPF, Body.INDIEN_NAGA, Body.DAEMON_HETZER, Body.GOLEM_LEHM,
                Body.DRACH_BRUT, Body.IRL_BANSHEE, Body.ELF_STERNENSAENGER, Body.MENSCH_RITTER, Body.ELF_MONDBOGEN, Body.GARG_WAECHTER, Body.UNTOT_SKELETT, Body.ORK_KATAPULT,
                Body.JAPAN_SAMURAI_ONI, Body.TAUBE_STRASSE, Body.NORD_FENRISWOLF, Body.ZWERG_KRIEGER, Body.LIEBE_LAMIA, Body.GNOM_ALCHEMIST, Body.LEG_EINHORN, Body.LEG_PHOENIX,
            )
            val g = waterBase()
            g.creatures.clear(); g.imps.clear(); g.heroes.clear()
            bodies.forEachIndexed { i, b ->
                val c = g.spawnCreature(b); c.x = 8.3f + (i % 8) * 1.15f; c.y = 26.7f + (i / 8) * 1.3f
                c.facing = 1f
                if (i / 8 == 1) c.path = listOf(g.idx(20, 28))
            }
            g.mapVersion++
            val v = view(ctx, g, w, (h * 0.6f).toInt())
            for (f in 0 until 24) shoot(v, File("build/gag-frames/bestiarium/%02d.png".format(f)), 12.3f, 28f, f / 12f)
            shoot(v, File(out, "bestiary.png"), 12.3f, 28f, 0.5f)
        }

        // 2c. Fraktionsaufstellungen: alle sieben Einheiten je Volk nebeneinander, Stufe 1 bis 3
        val lineups = listOf(
            "voelker-a" to listOf(Faction.GNOME, Faction.ZWERGE, Faction.MENSCHEN, Faction.GOLEMS),
            "voelker-b" to listOf(Faction.DRACHEN, Faction.HUEHNER, Faction.GARGOYLE, Faction.TAUBEN),
            "voelker-c" to listOf(Faction.ORKS, Faction.ELFEN, Faction.BUND, Faction.GREMLINS),
        )
        for ((shot, factions) in lineups) attempt(shot) {
            val g = waterBase()
            g.creatures.clear(); g.imps.clear(); g.heroes.clear()
            factions.forEachIndexed { r, f ->
                Body.entries.filter { it.faction == f && it.tier in 1..3 }.sortedWith(compareBy({ it.tier }, { it.ordinal })).take(8).forEachIndexed { i, b ->
                    val c = g.spawnCreature(b); c.x = 8.3f + i * 1.15f; c.y = 27.9f + r * 1.25f; c.facing = 1f
                }
            }
            g.mapVersion++
            val v = view(ctx, g, w, (h * 0.6f).toInt())
            shoot(v, File(out, "$shot.png"), 12.3f, 29.6f, 0.5f)
        }

        // 2e. Bewohner der Biome (je eigenes Bild) und Herzstein, Wichtel und Tor in Volksfarben
        attempt("bewohner") {
            val r = Renderer()
            val all = de.taymaerz.abyssal.core.Dwellers.all
            for ((n, part) in all.chunked(80).withIndex()) gallery(File(out, "bewohner-${n + 1}.png"), part.map { k ->
                val cr = de.taymaerz.abyssal.core.Creature(0, k.look).also { r.spriteOverride[it] = dwellerSpriteName(k); it.facing = 1f }
                k.label to { c: Canvas -> r.drawCreature(c, cr, 0.5f, 0.6f, dwellerScale(k) * 1.3f, 0.4f) }
            }, 10)
            val bp = android.graphics.Paint()
            fun spr(c: Canvas, name: String, l: Float, t: Float, size: Float, wide: Float = 1f) =
                c.drawBitmap(Sprites.get(name), null, android.graphics.RectF(l, t, l + size * wide, t + size), bp)
            gallery(File(out, "volksfarben.png"), Faction.entries.map { f -> f.label to { c: Canvas ->
                spr(c, "gate" + factionRecolor('w', f), 0.0f, 0.0f, 0.42f)
                spr(c, "heart" + factionRecolor('h', f), 0.18f, 0.12f, 0.64f, 2f / 2f)
                spr(c, "imp" + factionRecolor('i', f), 0.58f, 0.58f, 0.42f)
            } }, 7)
        }

        // 2f. Sagenhafte Wesen, Mythische Wesen, Vorbote und Überläufer; Gegenstände; die Hände der Völker
        attempt("sagenwesen") {
            val r = Renderer()
            val g = waterBase()
            val bodies = listOf(Body.LEG_EINHORN, Body.LEG_DSCHINN, Body.LEG_PHOENIX, Body.LEG_LEVIATHAN, Body.VORBOTE, Body.UEBERLAEUFER)
                .map { b -> b.label to g.spawnCreature(b).apply { facing = 1f } }
            val bp = android.graphics.Paint()
            val myth = de.taymaerz.abyssal.core.Mythic.entries.map { m -> m.label to { c: Canvas ->
                c.drawBitmap(Sprites.get(mythicSpriteName(m)), null, android.graphics.RectF(0.08f, 0.08f, 0.92f, 0.92f), bp) } }
            gallery(File(out, "sagenwesen.png"), bodies.map { (n, cr) -> n to { c: Canvas -> r.drawCreature(c, cr, 0.5f, 0.6f, 1f, 0.4f) } } + myth, 8)
            gallery(File(out, "gegenstaende.png"), Item.entries.map { it.label to { c: Canvas ->
                val n = "i_" + it.name.lowercase()
                if (Sprites.has(n)) c.drawBitmap(Sprites.get(n), null, android.graphics.RectF(0.12f, 0.12f, 0.88f, 0.88f), bp) } }, 9)
            gallery(File(out, "haende.png"), listOf("hand", "hand_slap", "hand_brand", "hand_brand_slap", "hand_grip", "hand_grip_slap").filter { Sprites.has(it) }.map { n -> n to { c: Canvas ->
                val b = Sprites.get(n); val k = 0.8f / maxOf(b.width, b.height)
                c.drawBitmap(b, null, android.graphics.RectF(0.5f - b.width * k / 2, 0.5f - b.height * k / 2, 0.5f + b.width * k / 2, 0.5f + b.height * k / 2), bp) } }, 6)
        }

        // 2h. Tiere, Markt-Artefakte und Söldnerhelden mit eigenen Bildern
        attempt("tiere-artefakte") {
            val bp = android.graphics.Paint()
            fun pic(n: String?) = { c: Canvas -> if (n != null && Sprites.has(n)) c.drawBitmap(Sprites.get(n), null, android.graphics.RectF(0.08f, 0.08f, 0.92f, 0.92f), bp) }
            gallery(File(out, "tiere.png"), de.taymaerz.abyssal.core.Animal.entries.map { it.label to pic(animalSpriteName(it)) }, 6)
            gallery(File(out, "artefakte.png"), de.taymaerz.abyssal.core.Artifact.entries.map { it.label to pic(artifactSpriteName(it)) }, 7)
            gallery(File(out, "soeldner.png"), de.taymaerz.abyssal.core.Guild.HERO_NAMES.map { n -> de.taymaerz.abyssal.core.bi(n) to pic(mercSpriteName(de.taymaerz.abyssal.core.bi(n))) }, 6)
        }

        // 2g. Schmuck der sechs Grundräume je Volk, je Bild sieben Völker (Zeile = Volk)
        attempt("grundraeume") {
            val bp = android.graphics.Paint()
            val rooms = listOf(RoomType.BRUT, RoomType.FARM, RoomType.SCHATZ, RoomType.WERKSTATT, RoomType.TEMPEL, RoomType.ALTAR)
            for ((n, part) in Faction.entries.chunked(7).withIndex()) gallery(File(out, "grundraeume-${n + 1}.png"), part.flatMap { f ->
                rooms.map { rt -> (if (rt == RoomType.BRUT) f.label else rt.label) to { c: Canvas ->
                    val tint = android.graphics.Paint().apply { color = Renderer.withAlpha(rt.color, 70) }
                    c.drawRect(0.04f, 0.04f, 0.96f, 0.96f, tint)
                    c.drawBitmap(Sprites.get(baseProp(f, rt)), null, android.graphics.RectF(0f, 0f, 1f, 1f), bp)
                } }
            }, 6)
        }

        // 2d. Eigene Bilder der Völker: Verteidigungsbauten, Fallen (ruhend und ausgelöst), Raumschmuck, Hydra
        attempt("voelker-art") {
            val r = Renderer()
            val defs = BuildingType.entries.filter { it.defense != null }
            val general = BuildingType.entries.filter { it.defense == null && Sprites.has("b_" + it.name.lowercase()) }
            gallery(File(out, "bauten-allgemein.png"), general.map { b -> b.label to { c: Canvas -> r.drawBuilding(c, 0.5f, 0.5f, b, 0.2f) } }, 7)
            for ((n, t) in listOf(0.2f, 1.1f).withIndex()) gallery(File(out, "voelker-bauten${if (n == 0) "" else "2"}.png"), defs.map { b -> b.label to { c: Canvas -> r.drawBuilding(c, 0.5f, 0.5f, b, t) } }, 7)
            val traps = TrapType.entries.filter { it.faction != null }
            for ((n, t) in listOf(0.05f, 2.2f).withIndex()) gallery(File(out, "voelker-fallen${if (n == 0) "" else "2"}.png"), traps.map { tt -> tt.label to { c: Canvas -> r.drawTrapPreview(c, tt, t) } }, 7)
            val rooms = RoomType.entries.filter { it.faction != null && Sprites.has("r_" + it.name.lowercase()) }
            // Mehrköpfige Bastelkreaturen: Häupter auf geschuppten Hälsen
            val hg = waterBase()
            val hydras = listOf(
                CreatureDesign("h1", "Hydra", Faction.BUND, Species.HYDRA, Species.KRAKE, setOf(PartSlot.ARME)),
                CreatureDesign("h2", "Hydrakrake", Faction.BUND, Species.HYDRA, Species.KRAKE, setOf(PartSlot.ARME, PartSlot.BEINE)),
                CreatureDesign("h3", "Hydrawolf", Faction.BUND, Species.WOLF, Species.HYDRA, setOf(PartSlot.KOPF)),
                CreatureDesign("h4", "Hydragolem", Faction.BUND, Species.GOLEM, Species.HYDRA, setOf(PartSlot.KOPF)),
                CreatureDesign("h5", "Höllenhund", Faction.BUND, Species.HOELLENHUND, Species.WOLF, setOf(PartSlot.BEINE)),
                CreatureDesign("h6", "Hydragreif", Faction.BUND, Species.GREIF, Species.HYDRA, setOf(PartSlot.KOPF)),
            ).map { d -> hg.spawnCreature(d.look).apply { craft = Crafted(d); hp = maxHp; facing = 1f } }
            for ((n, t) in listOf(0.3f, 1.4f).withIndex()) gallery(File(out, "hydra${if (n == 0) "" else "2"}.png"), hydras.map { cr -> cr.craft!!.design.name to { c: Canvas -> r.drawCreature(c, cr, 0.5f, 0.55f, 1f, t) } }, 6)
            gallery(File(out, "voelker-raeume.png"), rooms.map { rt -> rt.label to { c: Canvas ->
                val f = android.graphics.Paint().apply { color = Renderer.withAlpha(rt.color, 90) }
                c.drawRect(0.06f, 0.06f, 0.94f, 0.94f, f)
                c.drawBitmap(Sprites.get("r_" + rt.name.lowercase()), null, android.graphics.RectF(0f, 0f, 1f, 1f), android.graphics.Paint())
            } }, 7)
        }

        // 2e. Ein Volk zu Hause: Nahrungsraum, Verteidigungsbau, Fallen im Gang und die Einheiten
        for (f in listOf(Faction.BAYERN, Faction.JAPAN, Faction.LOVECRAFT, Faction.ZWERGE)) attempt("heim-${f.name.lowercase()}") {
            val g = waterBase()
            g.creatures.clear(); g.imps.clear(); g.heroes.clear()
            val food = RoomType.entries.first { it.faction == f }
            for (y in 27..29) for (x in 8..11) g.room[g.idx(x, y)] = food.ordinal
            val def = BuildingType.entries.first { it.faction == f && it.defense != null }
            for (x in listOf(13, 15)) g.building[g.idx(x, 28)] = def.ordinal
            val trap = TrapType.entries.first { it.faction == f }
            for (x in 9..15) { val i = g.idx(x, 30); g.trap[i] = trap.ordinal; g.trapUses[i] = trap.uses }
            g.structureHp.fill(999f)
            Body.entries.filter { it.faction == f && it.tier in 1..3 }.sortedWith(compareBy({ it.tier }, { it.ordinal })).forEachIndexed { i, b ->
                val c = g.spawnCreature(b); c.x = 8.4f + i * 1.1f; c.y = 31.9f; c.facing = 1f
            }
            g.mapVersion++
            val v = view(ctx, g, w, (h * 0.62f).toInt())
            shoot(v, File(out, "heim-${f.name.lowercase()}.png"), 11.5f, 29.4f, 1.3f)
        }

        // 2f. Die Böden der Nahrungsräume, je neun Räume von 3 × 3 Feldern im echten Spielbild
        val foods = RoomType.entries.filter { it.faction != null && it != RoomType.FARM }
        for ((n, part) in foods.chunked(9).withIndex()) attempt("boeden-$n") {
            val g = waterBase()
            g.creatures.clear(); g.imps.clear(); g.heroes.clear()
            part.forEachIndexed { k, t -> for (dy in 0..2) for (dx in 0..2) g.room[g.idx(8 + (k % 3) * 3 + dx, 25 + (k / 3) * 3 + dy)] = t.ordinal }
            g.mapVersion++
            val v = view(ctx, g, w, (h * 0.66f).toInt())
            shoot(v, File(out, "boeden-${n + 1}.png"), 12.5f, 29.3f, 0.7f)
        }

        // 2g. Ruinen: zerstörte Bauwerke behalten den Fuß ihres Bildes, verkohlt und rauchend
        attempt("ruinen") {
            val g = waterBase()
            g.creatures.clear(); g.imps.clear(); g.heroes.clear()
            val lost = listOf(BuildingType.MAIBAUM, BuildingType.SCHREIN_DER_STILLE, BuildingType.WAHNSINNSTURM, BuildingType.STEINWALL, BuildingType.ZAHNRADTURM, BuildingType.MUSTERUNG, BuildingType.GLUTWALL)
            lost.forEachIndexed { k, b -> val i = g.idx(9 + k, 27); g.structureLost[i] = true; g.lostBuilding[i] = b.ordinal }
            lost.forEachIndexed { k, b -> g.building[g.idx(9 + k, 29)] = b.ordinal }
            g.structureHp.fill(999f)
            for (y in 31..32) for (x in 9..15) { val i = g.idx(x, y); g.structureLost[i] = true; g.lostRoom[i] = (if (x < 12) RoomType.BREZNSTUBE else RoomType.KORNFELD).ordinal }
            g.mapVersion++
            val v = view(ctx, g, w, (h * 0.62f).toInt())
            shoot(v, File(out, "ruinen.png"), 12.3f, 29.6f, 1.7f)
        }

        // 3. Menüs über die echte Activity
        attempt("menus") {
            val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
            Lang.english = false
            fun snap(name: String) {
                ShadowLooper.idleMainLooper()
                val root = a.root
                root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY))
                root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(bmp))
                save(bmp, File(out, "$name.png"))
                bmp.recycle()
            }
            fun step(name: String, block: () -> Unit) = attempt(name) { block(); snap(name) }

            step("title") { a.showTitle() }
            step("lab") { a.screens.creatureLab() }
            val d = CreatureDesign("t", "Hydrakrake", Faction.BUND, Species.HYDRA, Species.KRAKE, setOf(PartSlot.ARME, PartSlot.BEINE))
            step("lab-parts") { a.screens.creatureEditor(d, 0) }
            step("lab-gifts") { a.screens.creatureEditor(d, 1) }
            step("lab-done") { a.screens.creatureEditor(d, 2) }

            val g = waterBase()
            g.placeBuilding(5, 30, BuildingType.WERFT); g.placeBuilding(5, 32, BuildingType.WASSERBRUT)
            g.placeBuilding(8, 26, BuildingType.MARKT); g.placeBuilding(11, 26, BuildingType.TAVERNE); g.placeBuilding(17, 26, BuildingType.SOELDNERGILDE)
            g.structureHp.fill(999f)
            g.guild.tier = 2
            for (y in 27..29) for (x in 18..20) g.paintRoom(x, y, RoomType.ALTAR)
            g.designs += d
            repeat(9) { val c = g.spawnCreature(Body.ROTZAHN); c.x = 16.5f + it % 3; c.y = 30.6f + it / 3 }
            g.regroupBattalions()
            val crafted = g.spawnCreature(d.look).apply { craft = Crafted(d); hp = maxHp; x = 21.5f; y = 30.6f }
            crafted.craft!!.inv.bag[0] = Item.EISENHELM; g.equip(crafted, 0)
            crafted.craft!!.inv.bag[0] = Item.EISENSCHWERT; g.equip(crafted, 0)
            crafted.craft!!.inv.bag[3] = Item.DRACHENCAPE; crafted.craft!!.inv.bag[5] = Item.KRIEGSAXT
            g.cards.clear()
            a.game = g
            a.enterGame()
            ShadowLooper.idleMainLooper()
            step("ingame") { }
            step("creatures") { a.screens.creatures() }
            step("fusion") { a.screens.openFusion() }
            step("fusion-lab") { a.screens.creatureLab() }
            step("inventory") { a.screens.inventory(crafted) }
            for (b in listOf(BuildingType.WERFT, BuildingType.WASSERBRUT, BuildingType.MARKT, BuildingType.TAVERNE, BuildingType.SOELDNERGILDE))
                step("works-${b.name.lowercase()}") { a.screens.works(b) }
            step("build") { a.screens.build() }
            step("handbook") { a.screens.handbook() }
        }

        println("Probleme: " + problems.ifEmpty { listOf("keine") }.joinToString("\n  "))
        assertTrue("Fehler beim Rendern:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
