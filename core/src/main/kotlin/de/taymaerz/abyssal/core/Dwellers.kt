package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Was ein Bewohner bringt. */
enum class Yield(private val labelRaw: String) {
    GOLD("Gold|gold"), FOOD("Nahrung|food"), ESSENCE("Essenz|essence"), BASALT("Basalt|basalt"),
    RESEARCH("Forschung|research"), DEVOTION("Hingabe|devotion");
    val label: String get() = bi(labelRaw)
}

/** Das Wesen eines Bewohners: was man mit ihm tun kann. */
enum class Nature(private val labelRaw: String, private val infoRaw: String) {
    SAMMLER("Nutzwesen|Forager", "Lebt friedlich in deinem Berg und bringt jeden Morgen etwas ein.|Lives peacefully in your mountain and brings something in every morning."),
    SCHEU("Scheu|Shy", "Lässt sich einmal studieren, dann verschwindet es.|Can be studied once, then it vanishes."),
    ZAHM("Zähmbar|Tameable", "Für Nahrung zähmbar: bringt dann doppelt ein und beißt Helden in seiner Nähe.|Tameable for food: then brings in twice as much and bites heroes nearby."),
    FEIND("Feindselig|Hostile", "Beißt Kreaturen und stört Wichtel. Deine Kreaturen jagen es; erlegt gibt es Beute.|Bites creatures and disturbs imps. Your creatures hunt it; slain, it leaves spoils.");
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
}

/** Ein Bewohner eines Bioms (je Biom 20). [amount]: Ertrag je Tag, Studienertrag oder Beute. */
class Dweller(val biome: Biome, private val labelRaw: String, private val infoRaw: String, val nature: Nature, val yield: Yield, val amount: Int, val look: Body) {
    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val key: String get() = biome.name + ":" + labelRaw.substringBefore('|')
    val hp: Float get() = 60f + amount * 2f
}

/** Ein Bewohner, der gerade im Berg lebt. */
class Wild(val kind: Dweller, var x: Float, var y: Float) {
    var hp = kind.hp
    var tame = false
    var timer = 0f
    var path: List<Int> = emptyList()
    val alive: Boolean get() = hp > 0f
}

/** Die Bewohner der acht besonderen Biome. Fels hat keine eigenen. */
object Dwellers {
    const val MAX_ALIVE = 12
    const val DIG_CHANCE = 0.05f
    const val TAME_FOOD = 25f
    const val GUARD_DPS = 6f
    const val BITE = 6f

    private fun l(b: Biome, looks: List<Body>, vararg e: Triple<String, String, Pair<String, Pair<Yield, Int>>>) =
        e.mapIndexed { i, (label, info, rest) ->
            val nature = when (rest.first) { "S" -> Nature.SAMMLER; "C" -> Nature.SCHEU; "Z" -> Nature.ZAHM; else -> Nature.FEIND }
            Dweller(b, label, info, nature, rest.second.first, rest.second.second, looks[i % looks.size])
        }

    private fun d(label: String, info: String, nature: String, y: Yield, n: Int) = Triple(label, info, nature to (y to n))

    val all: List<Dweller> by lazy {
        l(Biome.SANDSTEIN, listOf(Body.GREM_SCHRAUBER, Body.TIER_SCHLANGENMENSCH, Body.GNOM_BLASROHR, Body.HUHN_FEDERFLITZER),
            d("Sandwühler|Sand Burrower", "Gräbt eigene Gänge und lässt Basaltgrus zurück.|Digs its own tunnels and leaves basalt grit behind.", "S", Yield.BASALT, 4),
            d("Glasskarabäus|Glass Scarab", "Rollt Goldstaub zu glänzenden Kugeln.|Rolls gold dust into shining balls.", "S", Yield.GOLD, 3),
            d("Staubmotte|Dust Moth", "Ihre Flügel tragen Muster uralter Karten.|Its wings carry patterns of ancient maps.", "C", Yield.RESEARCH, 15),
            d("Ockerechse|Ochre Lizard", "Wärmt sich an den Feuern und frisst Ungeziefer.|Warms itself at the fires and eats vermin.", "Z", Yield.FOOD, 3),
            d("Rieselschlange|Trickle Snake", "Gleitet lautlos durch Sand und beißt zu.|Glides silently through sand and bites.", "F", Yield.GOLD, 25),
            d("Sandkriecher|Sand Crawler", "Sammelt essbare Flechten aus den Fugen.|Gathers edible lichen from the joints.", "S", Yield.FOOD, 2),
            d("Wüstenassel|Desert Woodlouse", "Nagt den Stein zu feinem Grus.|Gnaws stone into fine grit.", "S", Yield.BASALT, 3),
            d("Krustenläufer|Crust Runner", "Flieht vor jedem Schatten, hinterlässt aber Spuren voller Wissen.|Flees every shadow but leaves tracks full of knowledge.", "C", Yield.RESEARCH, 12),
            d("Sandkobold|Sand Goblin", "Ein kleiner Händler, der für Brot alles verkauft.|A little trader who sells anything for bread.", "Z", Yield.GOLD, 3),
            d("Schmirgelwurm|Emery Worm", "Schleift alles ab, was sich bewegt.|Grinds down everything that moves.", "F", Yield.ESSENCE, 15),
            d("Bernsteinkäfer|Amber Beetle", "In seinem Panzer schimmern gefangene Seelen.|Captured souls shimmer in its shell.", "S", Yield.ESSENCE, 2),
            d("Dünenmaus|Dune Mouse", "Hortet Körner in kleinen Höhlen.|Hoards grain in little hollows.", "S", Yield.FOOD, 2),
            d("Felszeichner|Rock Painter", "Ein scheues Wesen, das die Wände bemalt.|A shy being that paints the walls.", "C", Yield.DEVOTION, 3),
            d("Rostskorpion|Rust Scorpion", "Sein Stachel frisst Rüstungen.|Its sting eats armour.", "F", Yield.GOLD, 20),
            d("Sandsteinschnecke|Sandstone Snail", "Ihr Haus ist aus reinem Basalt.|Its shell is pure basalt.", "S", Yield.BASALT, 2),
            d("Glutsandviper|Ember Sand Viper", "Ihr Gift brennt wie Kohle.|Its venom burns like coal.", "F", Yield.ESSENCE, 20),
            d("Spurenleser|Tracker", "Ein Einsiedler, der jede Spur im Sand liest.|A hermit who reads every track in the sand.", "Z", Yield.RESEARCH, 3),
            d("Kieselgecko|Pebble Gecko", "Klebt an der Decke und fängt Fliegen.|Sticks to the ceiling and catches flies.", "Z", Yield.FOOD, 2),
            d("Zeitsandgeist|Hourglass Spirit", "Ein Hauch aus vergangenen Zeiten.|A breath from bygone times.", "C", Yield.ESSENCE, 20),
            d("Grabräuberbande|Tomb Robber Gang", "Kleine Diebe mit großen Säcken.|Little thieves with big sacks.", "F", Yield.GOLD, 40),
        ) +
        l(Biome.HOELLE, listOf(Body.DAEMON_HETZER, Body.DAEMON_FEUERFLUEGEL, Body.GREM_FUNKENSCHLOSSER, Body.DRACH_BRUT),
            d("Glutimp|Ember Imp", "Ein kleiner Teufel, der Feuer liebt.|A little devil that loves fire.", "Z", Yield.ESSENCE, 3),
            d("Schwefelkröte|Sulphur Toad", "Atmet Schwefel und schwitzt Essenz.|Breathes sulphur and sweats essence.", "S", Yield.ESSENCE, 3),
            d("Aschenwurm|Ash Worm", "Frisst Asche und scheidet Basalt aus.|Eats ash and excretes basalt.", "S", Yield.BASALT, 3),
            d("Höllenhundwelpe|Hellhound Pup", "Noch klein, schon gefräßig.|Still small, already ravenous.", "Z", Yield.GOLD, 2),
            d("Lavamotte|Lava Moth", "Fliegt durch Flammen, ohne zu verbrennen.|Flies through flames without burning.", "C", Yield.RESEARCH, 15),
            d("Flammenzunge|Flametongue", "Ein Feuerwesen voller Hass.|A fire being full of hatred.", "F", Yield.ESSENCE, 25),
            d("Kohlenkriecher|Coal Crawler", "Schleppt verkohlten Stein herbei.|Drags charred stone along.", "S", Yield.BASALT, 4),
            d("Rauchschleicher|Smoke Lurker", "Wird man nie ganz gewahr.|Never quite perceived.", "C", Yield.RESEARCH, 12),
            d("Brandteufelchen|Firebrand Devil", "Zündet alles an, was es findet.|Sets fire to everything it finds.", "F", Yield.GOLD, 20),
            d("Magmaegel|Magma Leech", "Saugt Hitze aus allem Lebendigen.|Sucks the heat out of everything alive.", "F", Yield.ESSENCE, 20),
            d("Funkenfalter|Spark Butterfly", "Hinterlässt glühenden Staub.|Leaves glowing dust behind.", "S", Yield.ESSENCE, 2),
            d("Schlackenkrebs|Slag Crab", "Knackt Erz mit seinen Scheren.|Cracks ore with its claws.", "S", Yield.GOLD, 3),
            d("Qualgeist|Torment Wisp", "Ein Echo von Schmerz, reich an Essenz.|An echo of pain, rich in essence.", "C", Yield.ESSENCE, 25),
            d("Glutsalamander|Ember Salamander", "Badet in Lava und lässt sich gern streicheln.|Bathes in lava and likes to be stroked.", "Z", Yield.ESSENCE, 2),
            d("Pechspinne|Pitch Spider", "Webt Netze aus brennendem Teer.|Weaves webs of burning tar.", "F", Yield.GOLD, 25),
            d("Höllenratte|Hell Rat", "Ernährt sich von Kohle – und schmeckt danach.|Feeds on coal – and tastes like it.", "S", Yield.FOOD, 1),
            d("Ascheneremit|Ash Hermit", "Ein Büßer, der für die Gemeinde betet.|A penitent who prays for the flock.", "Z", Yield.DEVOTION, 1),
            d("Schwelbock|Smoulder Ram", "Ein Bock mit glühenden Hörnern, gut im Futter.|A ram with glowing horns, well fed.", "Z", Yield.FOOD, 3),
            d("Brutdämon|Brood Demon", "Ein ausgewachsener Dämon auf der Jagd.|A full-grown demon on the hunt.", "F", Yield.ESSENCE, 40),
            d("Seelenflämmchen|Soul Flicker", "Ein Lichtlein aus einer verlorenen Seele.|A little light from a lost soul.", "C", Yield.ESSENCE, 15),
        ) +
        l(Biome.KERN, listOf(Body.GOLEM_KRISTALL, Body.GOLEM_LEHM, Body.ZWERG_EISEN, Body.GARG_WAECHTER),
            d("Kristallegel|Crystal Leech", "Saugt Essenz aus den Adern.|Sucks essence from the veins.", "S", Yield.ESSENCE, 3),
            d("Erzfresser|Ore Eater", "Frisst Erz und hustet Gold.|Eats ore and coughs up gold.", "S", Yield.GOLD, 4),
            d("Drucksplitter|Pressure Shard", "Ein Golemsplitter, vom Druck in den Wahn getrieben.|A golem shard driven mad by the pressure.", "F", Yield.BASALT, 30),
            d("Tiefenauge|Deep Eye", "Ein Auge im Stein, das alles gesehen hat.|An eye in the stone that has seen everything.", "C", Yield.RESEARCH, 20),
            d("Eisenmilbe|Iron Mite", "Zerlegt Gestein in handliche Stücke.|Breaks rock into handy pieces.", "S", Yield.BASALT, 3),
            d("Magnetkäfer|Magnet Beetle", "Zieht Goldkörner an.|Attracts grains of gold.", "S", Yield.GOLD, 3),
            d("Schwerkriecher|Heavy Crawler", "Langsam, stark und gutmütig.|Slow, strong and good-natured.", "Z", Yield.BASALT, 3),
            d("Herzsteinschimmer|Heartstone Glimmer", "Ein Funke des Herzsteins, der sich verirrt hat.|A spark of the Heartstone that has lost its way.", "C", Yield.ESSENCE, 25),
            d("Diamantwurm|Diamond Worm", "Sein Leib ist ein Schatz – und eine Waffe.|Its body is a treasure – and a weapon.", "F", Yield.GOLD, 40),
            d("Kernmotte|Core Moth", "Glüht im Takt des Erdherzens.|Glows to the beat of the earth's heart.", "S", Yield.ESSENCE, 2),
            d("Urgesteinsechse|Primordial Lizard", "So alt wie der Fels selbst.|As old as the rock itself.", "Z", Yield.GOLD, 2),
            d("Bebenbringer|Quakebringer", "Wo er stampft, bricht der Fels.|Where it stamps, the rock breaks.", "F", Yield.BASALT, 25),
            d("Metallschnecke|Metal Snail", "Hinterlässt eine Spur aus Goldstaub.|Leaves a trail of gold dust.", "S", Yield.GOLD, 2),
            d("Kernflüsterer|Core Whisperer", "Flüstert Gebete in die Tiefe.|Whispers prayers into the deep.", "C", Yield.DEVOTION, 3),
            d("Mantelschlange|Mantle Serpent", "Schwimmt durch flüssiges Gestein.|Swims through molten rock.", "F", Yield.ESSENCE, 25),
            d("Schwerkraftspinne|Gravity Spider", "Zieht Beute mit unsichtbaren Fäden.|Pulls prey with invisible threads.", "F", Yield.GOLD, 30),
            d("Erzwichtel|Ore Sprite", "Ein Bergwichtel, der für Brot schürft.|A mountain sprite who mines for bread.", "Z", Yield.GOLD, 3),
            d("Tiefenmaulwurf|Deep Mole", "Gräbt schneller als jeder Wichtel.|Digs faster than any imp.", "Z", Yield.BASALT, 4),
            d("Kristallsänger|Crystal Singer", "Sein Lied lässt die Kristalle klingen.|Its song makes the crystals ring.", "C", Yield.RESEARCH, 18),
            d("Steinsäuger|Stone Suckler", "Lebt von Mineralien – und ist überraschend nahrhaft.|Lives on minerals – and is surprisingly nourishing.", "S", Yield.FOOD, 2),
        ) +
        l(Biome.TROPFSTEIN, listOf(Body.GARG_FLEDERMAUS, Body.GARG_WASSERSPEIER, Body.GNOM_KAMPFGNOM, Body.TAUBE_STRASSE),
            d("Tropfsteinfledermaus|Dripstone Bat", "Hängt zu Hunderten an der Decke.|Hangs from the ceiling by the hundreds.", "S", Yield.FOOD, 2),
            d("Kalkspinne|Lime Spider", "Webt Netze, die zu Stein werden.|Weaves webs that turn to stone.", "F", Yield.GOLD, 15),
            d("Stalaktitenkrabbe|Stalactite Crab", "Bricht Tropfstein ab und sammelt ihn.|Breaks off dripstone and collects it.", "S", Yield.BASALT, 3),
            d("Echoeule|Echo Owl", "Ihr Ruf zeichnet die Höhle nach.|Its call traces the cave.", "C", Yield.RESEARCH, 15),
            d("Tropfwurm|Drip Worm", "Fett und langsam, ein beliebtes Essen.|Fat and slow, a popular meal.", "S", Yield.FOOD, 2),
            d("Grottenolm|Cave Olm", "Ein blasser Molch mit Augen aus Essenz.|A pale newt with eyes of essence.", "Z", Yield.ESSENCE, 2),
            d("Sinterschnecke|Sinter Snail", "Baut ihr Haus aus Kalk.|Builds its shell from lime.", "S", Yield.BASALT, 2),
            d("Glühwürmchenschwarm|Glowworm Swarm", "Ein Sternenhimmel unter der Erde.|A starry sky underground.", "S", Yield.ESSENCE, 2),
            d("Säulenkriecher|Column Creeper", "Sieht aus wie ein Stalagmit, bis er zubeißt.|Looks like a stalagmite until it bites.", "F", Yield.BASALT, 20),
            d("Klangfledermaus|Sonar Bat", "Kartiert die Gänge für dich.|Maps the tunnels for you.", "Z", Yield.RESEARCH, 2),
            d("Kalkgnom|Lime Gnome", "Ein kleiner Steinmetz, gern gesehen.|A little stonemason, welcome everywhere.", "Z", Yield.BASALT, 3),
            d("Tropfgeist|Drip Spirit", "Jeder Tropfen ein Wort aus alter Zeit.|Every drop a word from olden times.", "C", Yield.ESSENCE, 15),
            d("Schattenluchs|Shadow Lynx", "Jagt lautlos zwischen den Säulen.|Hunts silently between the columns.", "F", Yield.FOOD, 20),
            d("Höhlenperlauster|Cave Pearl Oyster", "In den Becken wachsen Perlen.|Pearls grow in the basins.", "S", Yield.GOLD, 3),
            d("Tropfmolch|Drip Newt", "Klein, flink, essbar.|Small, quick, edible.", "S", Yield.FOOD, 1),
            d("Grottenschrat|Grotto Brute", "Ein haariger Riese, der seine Höhle verteidigt.|A hairy giant who defends his cave.", "F", Yield.GOLD, 30),
            d("Höhlenmaler|Cave Painter", "Malt die Taten deines Bundes an die Wände.|Paints your Covenant's deeds on the walls.", "C", Yield.DEVOTION, 3),
            d("Moosbart|Mossbeard", "Ein Einsiedler mit endlosem Wissen.|A hermit of endless knowledge.", "Z", Yield.RESEARCH, 3),
            d("Stalagmitenwächter|Stalagmite Warden", "Uralter Hüter, der niemanden durchlässt.|Ancient keeper who lets no one pass.", "F", Yield.ESSENCE, 25),
            d("Kristallgrille|Crystal Cricket", "Zirpt in reinen Tönen.|Chirps in pure tones.", "C", Yield.RESEARCH, 10),
        ) +
        l(Biome.SEE, listOf(Body.LOVE_TIEFENWESEN, Body.INDIEN_MAKARA, Body.SLAW_RUSALKA, Body.VIET_RONG),
            d("Blindfisch|Blind Fish", "Schwärmt in Mengen im dunklen Wasser.|Swarms in numbers in the dark water.", "S", Yield.FOOD, 3),
            d("Seeolm|Lake Olm", "Lebt seit Jahrhunderten im selben Becken.|Has lived in the same basin for centuries.", "S", Yield.FOOD, 2),
            d("Seeaal|Lake Eel", "Lässt sich mit Brocken anlocken.|Can be lured with scraps.", "Z", Yield.FOOD, 3),
            d("Seekrake|Lake Kraken", "Packt alles, was dem Ufer zu nahe kommt.|Seizes everything that comes too close to the shore.", "F", Yield.GOLD, 30),
            d("Leuchtqualle|Glow Jelly", "Pulsiert im Takt des Schläfers.|Pulses to the Sleeper's rhythm.", "S", Yield.ESSENCE, 2),
            d("Höhlenkrebs|Cave Crayfish", "Ein Leckerbissen in jeder Pfanne.|A treat in any pan.", "S", Yield.FOOD, 2),
            d("Seeschlange|Lake Serpent", "Ein langer Leib, ein großer Hunger.|A long body, a great hunger.", "F", Yield.FOOD, 25),
            d("Nebelreiher|Mist Heron", "Steht still im Dunst und beobachtet.|Stands still in the haze and watches.", "C", Yield.RESEARCH, 12),
            d("Wasserwicht|Water Sprite", "Ein freundlicher Geist der Wellen.|A friendly spirit of the waves.", "Z", Yield.ESSENCE, 2),
            d("Perlmuschel|Pearl Mussel", "Ihre Perlen sind viel wert.|Its pearls are worth a lot.", "S", Yield.GOLD, 3),
            d("Uferschnecke|Shore Snail", "Kriecht über nasse Steine.|Crawls over wet stones.", "S", Yield.FOOD, 1),
            d("Spiegelkarpfen|Mirror Carp", "Seine Schuppen glänzen wie Münzen.|Its scales shine like coins.", "Z", Yield.GOLD, 2),
            d("Seegeist|Lake Spirit", "Ein Ertrunkener, der nicht ruhen kann.|A drowned one who cannot rest.", "C", Yield.ESSENCE, 20),
            d("Schlickwurm|Silt Worm", "Wühlt Grund auf, aus dem du Steine siebst.|Stirs up silt from which you sieve stones.", "S", Yield.BASALT, 2),
            d("Panzerwels|Armoured Catfish", "Ein Ungetüm mit Schnurrbart.|A monster with whiskers.", "F", Yield.GOLD, 20),
            d("Höhlennixe|Cave Nixie", "Singt den Anhängern Lieder vor.|Sings songs to the followers.", "Z", Yield.DEVOTION, 1),
            d("Schwarzwasserotter|Blackwater Otter", "Fängt Fische für dich, wenn man ihn lässt.|Catches fish for you if you let it.", "Z", Yield.FOOD, 3),
            d("Fährmannskröte|Ferryman's Toad", "Sie soll Seelen über den See tragen.|They say it carries souls across the lake.", "C", Yield.DEVOTION, 3),
            d("Hydrabrut|Hydra Spawn", "Schneid einen Kopf ab, und zwei wachsen nach.|Cut off one head and two grow back.", "F", Yield.ESSENCE, 30),
            d("Tiefenbarsch|Deep Perch", "Fett und arglos.|Fat and unsuspecting.", "S", Yield.FOOD, 2),
        ) +
        l(Biome.TUEMPEL, listOf(Body.HUHN_GLUCKE, Body.LOVE_KULTIST, Body.MAER_PFEFFERKUCHEN, Body.IRL_LEPRECHAUN),
            d("Tümpelfrosch|Pool Frog", "Quakt die ganze Nacht.|Croaks all night.", "S", Yield.FOOD, 2),
            d("Kaulquappenschwarm|Tadpole Swarm", "Ein wimmelnder Vorrat.|A teeming larder.", "S", Yield.FOOD, 1),
            d("Sumpfegel|Swamp Leech", "Saugt Blut und Kraft.|Sucks blood and strength.", "F", Yield.ESSENCE, 10),
            d("Schlammspringer|Mudskipper", "Hüpft dir hinterher, wenn du Futter hast.|Hops after you if you have food.", "Z", Yield.FOOD, 2),
            d("Pfützenmolch|Puddle Newt", "Klein und überall.|Small and everywhere.", "S", Yield.FOOD, 1),
            d("Mückenwolke|Midge Cloud", "Sticht, juckt und vertreibt jeden.|Stings, itches and drives everyone away.", "F", Yield.FOOD, 10),
            d("Pilzkröte|Mushroom Toad", "Auf ihrem Rücken wachsen leuchtende Pilze.|Glowing mushrooms grow on its back.", "S", Yield.ESSENCE, 2),
            d("Rinnsalschnecke|Rill Snail", "Lagert Kalk an den Rändern ab.|Deposits lime along the edges.", "S", Yield.BASALT, 1),
            d("Brackwasserkrebs|Brackish Crab", "Zahm genug, um ihn zu füttern.|Tame enough to be fed.", "Z", Yield.FOOD, 2),
            d("Gifttaucher|Poison Diver", "Taucht auf, beißt und verschwindet.|Surfaces, bites and vanishes.", "F", Yield.ESSENCE, 15),
            d("Tümpelhexe|Pool Witch", "Eine Alte, die in den Pfützen liest.|An old woman who reads in the puddles.", "C", Yield.RESEARCH, 20),
            d("Wasserläufer|Pond Skater", "Läuft übers Wasser, als wäre es Stein.|Walks on water as if it were stone.", "C", Yield.RESEARCH, 8),
            d("Moorlicht|Will-o'-the-Wisp", "Lockt Unvorsichtige in die Tiefe.|Lures the unwary into the deep.", "C", Yield.ESSENCE, 12),
            d("Schlickratte|Silt Rat", "Lebt im Schlamm und lebt gut.|Lives in the mud and lives well.", "S", Yield.FOOD, 1),
            d("Sumpfschildkröte|Swamp Turtle", "Trägt Münzen im Panzer, wer weiß woher.|Carries coins in its shell, who knows from where.", "Z", Yield.GOLD, 2),
            d("Morastwurm|Mire Worm", "Zieht alles in den Schlamm.|Pulls everything into the mud.", "F", Yield.BASALT, 15),
            d("Seerosenfee|Lily Fairy", "Bringt den Anhängern Freude.|Brings joy to the followers.", "Z", Yield.DEVOTION, 1),
            d("Blubberkrake|Bubble Squid", "Klein, aber bösartig.|Small but vicious.", "F", Yield.GOLD, 20),
            d("Schilfmaus|Reed Mouse", "Sammelt Samen am Ufer.|Gathers seeds on the shore.", "S", Yield.FOOD, 1),
            d("Krötenkönig|Toad King", "Trägt eine Krone aus Gold – und gibt sie nicht her.|Wears a crown of gold – and won't give it up.", "C", Yield.GOLD, 30),
        ) +
        l(Biome.MOOS, listOf(Body.MOOSSPAEHER, Body.ELF_WALDLAEUFER, Body.TIER_BAERENSCHAMANE, Body.IRL_DRUIDE),
            d("Moosschnecke|Moss Snail", "Frisst Moos und wird dabei fett.|Eats moss and grows fat on it.", "S", Yield.FOOD, 2),
            d("Pilzling|Shroomling", "Ein wandelnder Pilz – und eine Mahlzeit.|A walking mushroom – and a meal.", "S", Yield.FOOD, 3),
            d("Sporenwichtel|Spore Sprite", "Sät Pilze, wo es geht.|Sows mushrooms wherever it goes.", "Z", Yield.FOOD, 2),
            d("Moosbär|Moss Bear", "Ein Bär, auf dem ein Wald wächst.|A bear with a forest growing on it.", "F", Yield.FOOD, 30),
            d("Leuchtpilzkolonie|Glowcap Colony", "Leuchtet und gibt Essenz ab.|Glows and gives off essence.", "S", Yield.ESSENCE, 2),
            d("Flechtenkäfer|Lichen Beetle", "Weidet die Wände ab.|Grazes the walls.", "S", Yield.FOOD, 1),
            d("Mooshirschkitz|Moss Fawn", "Folgt dir, wenn du es fütterst.|Follows you if you feed it.", "Z", Yield.FOOD, 2),
            d("Rankenschlange|Vine Serpent", "Sieht aus wie eine Ranke, bis sie würgt.|Looks like a vine until it strangles.", "F", Yield.FOOD, 15),
            d("Moosgnom|Moss Gnome", "Kennt jedes Kraut.|Knows every herb.", "Z", Yield.RESEARCH, 2),
            d("Sporenmotte|Spore Moth", "Trägt Sporen voller Erinnerungen.|Carries spores full of memories.", "C", Yield.RESEARCH, 10),
            d("Kriechwurzel|Creeping Root", "Eine Wurzel, die Fels sprengt – und Füße fängt.|A root that splits rock – and catches feet.", "F", Yield.BASALT, 15),
            d("Torfmaus|Peat Mouse", "Gräbt Vorräte ein.|Buries supplies.", "S", Yield.FOOD, 1),
            d("Mooskobold|Moss Kobold", "Sammelt verlorene Münzen.|Collects lost coins.", "Z", Yield.GOLD, 2),
            d("Pilzhüter|Mushroom Keeper", "Ein stiller Priester der Pilze.|A silent priest of the mushrooms.", "C", Yield.DEVOTION, 3),
            d("Moosfink|Moss Finch", "Ein kleiner Vogel, der unter der Erde singt.|A little bird that sings underground.", "S", Yield.FOOD, 1),
            d("Schimmelspinne|Mould Spider", "Ihr Biss lässt Fleisch faulen.|Its bite makes flesh rot.", "F", Yield.ESSENCE, 15),
            d("Waldgeist|Forest Spirit", "Erinnert sich an den Wald, der einmal oben stand.|Remembers the forest that once stood above.", "C", Yield.ESSENCE, 20),
            d("Myzelwurm|Mycelium Worm", "Verbindet alle Pilze im Berg.|Connects all mushrooms in the mountain.", "S", Yield.ESSENCE, 2),
            d("Farnkriecher|Fern Crawler", "Ein Echslein zwischen Farnen.|A little lizard among the ferns.", "S", Yield.FOOD, 2),
            d("Moosdryade|Moss Dryad", "Segnet deine Gemeinde mit grüner Ruhe.|Blesses your flock with green calm.", "Z", Yield.DEVOTION, 2),
        ) +
        l(Biome.EIS, listOf(Body.NORD_FENRISWOLF, Body.NORD_EISRIESE, Body.TAUBE_STURM, Body.GOLEM_KRISTALL),
            d("Eismotte|Ice Moth", "Ihre Flügel tragen Frostmuster voller Rätsel.|Its wings bear frost patterns full of riddles.", "C", Yield.RESEARCH, 10),
            d("Frostkäfer|Frost Beetle", "Spaltet Eis und Stein.|Splits ice and stone.", "S", Yield.BASALT, 2),
            d("Schneehase|Snow Hare", "Weiß, schnell und schmackhaft.|White, quick and tasty.", "S", Yield.FOOD, 2),
            d("Eisfuchs|Ice Fox", "Neugierig und bestechlich.|Curious and bribable.", "Z", Yield.FOOD, 2),
            d("Frostwurm|Frost Worm", "Sein Atem lässt alles erstarren.|Its breath freezes everything.", "F", Yield.ESSENCE, 20),
            d("Reifspinne|Rime Spider", "Webt Netze aus Eiskristallen.|Weaves webs of ice crystals.", "F", Yield.GOLD, 15),
            d("Eisgeist|Ice Spirit", "Ein Erfrorener, der Geschichten erzählt.|A frozen one who tells stories.", "C", Yield.ESSENCE, 20),
            d("Gletscherschnecke|Glacier Snail", "Trägt Steine im Eis mit sich.|Carries stones in the ice with it.", "S", Yield.BASALT, 2),
            d("Polarkauz|Polar Owlet", "Weise Augen in der Kälte.|Wise eyes in the cold.", "Z", Yield.RESEARCH, 2),
            d("Kristallyakkalb|Crystal Yak Calf", "Gibt Milch, die nie gefriert.|Gives milk that never freezes.", "Z", Yield.FOOD, 3),
            d("Höhleneisbär|Cave Ice Bear", "Ein weißer Riese, der seine Höhle verteidigt.|A white giant who defends its cave.", "F", Yield.FOOD, 35),
            d("Frostkobold|Frost Kobold", "Hortet gefrorene Münzen.|Hoards frozen coins.", "Z", Yield.GOLD, 2),
            d("Raureiflinge|Hoarfrost Sprites", "Winzige Lichter aus Frost und Essenz.|Tiny lights of frost and essence.", "S", Yield.ESSENCE, 1),
            d("Firnratte|Firn Rat", "Gräbt Gänge durch den Schnee.|Digs tunnels through the snow.", "S", Yield.FOOD, 1),
            d("Eiszapfenfledermaus|Icicle Bat", "Hängt zwischen den Eiszapfen.|Hangs among the icicles.", "S", Yield.FOOD, 1),
            d("Schneewicht|Snow Wight", "Ein stilles Wesen, das Andacht lehrt.|A silent being that teaches devotion.", "C", Yield.DEVOTION, 2),
            d("Eisassel|Ice Woodlouse", "Rollt sich zu einer Steinkugel zusammen.|Rolls up into a stone ball.", "S", Yield.BASALT, 1),
            d("Frostwolf|Frost Wolf", "Jagt im Rudel durch die Eisgänge.|Hunts in packs through the ice tunnels.", "F", Yield.FOOD, 25),
            d("Gletscherauge|Glacier Eye", "Ein Auge im Eis, seit der Eiszeit wach.|An eye in the ice, awake since the ice age.", "C", Yield.RESEARCH, 18),
            d("Eiskristallwesen|Ice Crystal Being", "Ein lebender Kristall, der Essenz bündelt.|A living crystal that focuses essence.", "Z", Yield.ESSENCE, 2),
        )
    }

    fun of(b: Biome): List<Dweller> = all.filter { it.biome == b }
    fun byKey(k: String): Dweller? = all.firstOrNull { it.key == k }
}

// =====================================================================
// Bewohner im Spiel
// =====================================================================

private fun Game.give(y: Yield, n: Float) {
    when (y) {
        Yield.GOLD -> gold += n
        Yield.FOOD -> food += n
        Yield.ESSENCE -> essence = min(essenceCap, essence + n)
        Yield.BASALT -> basalt += n
        Yield.RESEARCH -> research += n
        Yield.DEVOTION -> devotion = min(100f, devotion + n)
    }
}

/** Ein frisch gegrabenes Feld: Mit etwas Glück zieht dort ein Bewohner des Bioms ein. */
internal fun Game.dwellerOnDig(t: Int, r: Random) {
    val b = biomeAt(t)
    if (b == Biome.FELS || wilds.count { it.alive } >= Dwellers.MAX_ALIVE) return
    if (r.nextFloat() >= Dwellers.DIG_CHANCE) return
    val pool = Dwellers.of(b)
    if (pool.isEmpty()) return
    spawnWild(pool[r.nextInt(pool.size)], t % W + 0.5f, t / W + 0.5f)
}

fun Game.spawnWild(kind: Dweller, x: Float, y: Float): Wild {
    val w = Wild(kind, x, y)
    wilds += w
    dwellersMet += kind.key
    dwellerEvents++
    log(tr("${kind.biome.label}: ${kind.label} taucht auf (${kind.nature.label}).", "${kind.biome.label}: ${kind.label} appears (${kind.nature.label})."))
    return w
}

/** Jede Spielsekunde: Bewohner streifen umher, Feinde beißen, Kreaturen jagen sie, Gezähmte wachen. */
internal fun Game.updateDwellers(dt: Float) {
    for (w in wilds) {
        if (!w.alive) continue
        w.timer -= dt
        if (w.timer <= 0f) {
            w.timer = 1f
            when {
                w.kind.nature == Nature.FEIND -> {
                    creatures.filter { it.fighting && dist(it.x, it.y, w.x, w.y) < 1.3f }.minByOrNull { it.hp }?.let { damageCreature(it, Dwellers.BITE, DamageType.HIEB, null) }
                    imps.filter { dist(it.x, it.y, w.x, w.y) < 1.5f }.forEach { it.work = 0f }
                    val hunters = creatures.filter { it.fighting && dist(it.x, it.y, w.x, w.y) < max(1.4f, it.range) }
                    if (hunters.isNotEmpty()) {
                        w.hp -= hunters.sumOf { it.attack.toDouble() }.toFloat()
                        effects += Effect(EffectKind.HIT, hunters[0].x, hunters[0].y, w.x, w.y, 0xFFFFFFFF.toInt(), 0.2f)
                        if (!w.alive) {
                            give(w.kind.yield, w.kind.amount.toFloat())
                            hunters.forEach { gainXp(it, 15f) }
                            dwellerEvents++
                            effects += Effect(EffectKind.DEATH, w.x, w.y, 0f, 0f, 0xFFE0D0A0.toInt(), 0.6f, 0.6f)
                            effects += Effect(EffectKind.TEXT, w.x, w.y - 0.8f, 0f, 0f, 0xFFFFD040.toInt(), 1.2f, 0f, "+${w.kind.amount} ${w.kind.yield.label}")
                            log(tr("${w.kind.label} erlegt: +${w.kind.amount} ${w.kind.yield.label}.", "${w.kind.label} slain: +${w.kind.amount} ${w.kind.yield.label}."))
                            mapVersion++
                        }
                    }
                }
                w.tame -> heroes.filter { dist(it.x, it.y, w.x, w.y) < 1.5f }.minByOrNull { it.hp }?.let { strikeHero(it, Dwellers.GUARD_DPS, DamageType.HIEB, null) }
            }
            // gemächlich umherstreifen, bevorzugt im eigenen Biom
            if (w.path.isEmpty() && rng.nextFloat() < 0.4f) {
                val cx = w.x.toInt(); val cy = w.y.toInt()
                val opts = neighbors(cx, cy).filter { (nx, ny) -> walkable(nx, ny) }
                val same = opts.filter { (nx, ny) -> biomeAt(idx(nx, ny)) == w.kind.biome }
                (same.ifEmpty { opts }).randomOrNull(rng)?.let { (nx, ny) -> w.path = listOf(idx(nx, ny)) }
            }
        }
        w.path.firstOrNull()?.let { t ->
            if (moveAlong(t, 0.6f, dt, w.x, w.y) { x, y -> w.x = x; w.y = y }) w.path = w.path.drop(1)
        }
    }
    if (wilds.any { !it.alive }) wilds.removeAll { !it.alive }
}

/** Morgens: Nutzwesen und Gezähmte bringen ihren Ertrag. */
internal fun Game.dwellersNewDay() {
    val got = HashMap<Yield, Float>()
    for (w in wilds) {
        if (!w.alive) continue
        val n = when {
            w.tame -> w.kind.amount * 2f
            w.kind.nature == Nature.SAMMLER -> w.kind.amount.toFloat()
            else -> 0f
        }
        if (n > 0f) { give(w.kind.yield, n); got[w.kind.yield] = (got[w.kind.yield] ?: 0f) + n }
    }
    if (got.isNotEmpty()) log(tr("Die Bewohner bringen: ", "The dwellers bring: ") + got.entries.joinToString(", ") { "+${it.value.toInt()} ${it.key.label}" })
    // Ab und zu zieht von selbst ein Bewohner zu.
    if (wilds.size < Dwellers.MAX_ALIVE && rng.nextFloat() < 0.3f) {
        val floors = openedFloors()
        val open = (0 until W * H).filter { walkable(it) && floors[floorOf(it / W)] && own(it % W, it / W) && biomeAt(it) != Biome.FELS }
        open.randomOrNull(rng)?.let { t -> Dwellers.of(biomeAt(t)).randomOrNull(rng)?.let { spawnWild(it, t % W + 0.5f, t / W + 0.5f) } }
    }
}

/** Zähmen kostet Nahrung. */
fun Game.tameWild(w: Wild): String? {
    if (w !in wilds || !w.alive) return tr("Das Wesen ist fort.", "The creature is gone.")
    if (w.kind.nature != Nature.ZAHM) return tr("${w.kind.label} lässt sich nicht zähmen.", "${w.kind.label} cannot be tamed.")
    if (w.tame) return tr("Schon gezähmt.", "Already tamed.")
    if (food < Dwellers.TAME_FOOD) return tr("Dafür fehlt Nahrung (${Dwellers.TAME_FOOD.toInt()}).", "Not enough food (${Dwellers.TAME_FOOD.toInt()}).")
    food -= Dwellers.TAME_FOOD
    w.tame = true
    dwellerEvents++
    log(tr("${w.kind.label} ist gezähmt.", "${w.kind.label} is tamed."))
    return null
}

/** Studieren gibt einmal den Ertrag, dann zieht das scheue Wesen weiter. */
fun Game.studyWild(w: Wild): String? {
    if (w !in wilds || !w.alive) return tr("Das Wesen ist fort.", "The creature is gone.")
    if (w.kind.nature != Nature.SCHEU) return tr("${w.kind.label} lässt sich nicht studieren.", "${w.kind.label} cannot be studied.")
    give(w.kind.yield, w.kind.amount.toFloat())
    w.hp = 0f
    wilds.remove(w)
    dwellerEvents++
    log(tr("${w.kind.label} studiert: +${w.kind.amount} ${w.kind.yield.label}. Dann ist es verschwunden.", "${w.kind.label} studied: +${w.kind.amount} ${w.kind.yield.label}. Then it is gone."))
    return null
}

/** Idle-Kreaturen ziehen gegen feindliche Bewohner in der Nähe. Gibt ein Feld zurück oder −1. */
internal fun Game.huntTarget(c: Creature): Int {
    val w = wilds.filter { it.alive && it.kind.nature == Nature.FEIND && dist(it.x, it.y, c.x, c.y) < 7f }.minByOrNull { dist(it.x, it.y, c.x, c.y) } ?: return -1
    if (dist(w.x, w.y, c.x, c.y) < 1.1f) return -1
    return tileOf(w.x, w.y)
}

internal fun Game.wildsJson(): JSONArray = JSONArray(wilds.filter { it.alive }.map { w ->
    JSONObject().apply { put("k", w.kind.key); put("x", w.x.toDouble()); put("y", w.y.toDouble()); put("hp", w.hp.toDouble()); put("tame", w.tame) }
})

internal fun Game.readWilds(a: JSONArray?) {
    wilds.clear()
    if (a == null) return
    for (i in 0 until a.length()) {
        val o = a.getJSONObject(i)
        val k = Dwellers.byKey(o.getString("k")) ?: continue
        val w = Wild(k, o.getDouble("x").toFloat(), o.getDouble("y").toFloat())
        w.hp = o.optDouble("hp", k.hp.toDouble()).toFloat(); w.tame = o.optBoolean("tame")
        wilds += w
    }
}
