package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Die komplette Simulation. Kennt keine Grafik: Die Darstellung schickt Befehle
 * (dig, paintRoom, castSpell, ...) und liest den Zustand.
 */
class Game(seed: Long = System.nanoTime(), pvpPlayers: Int = 0, pvpSeat: Int = 0, pvpAi: Int = 0, soloNpcs: Int = 0, floors: Int = 1, foeBehind: Boolean = false) {
    companion object {
        /** Breite des eigenen Gebiets (im normalen Spiel die ganze Karte). */
        const val TW = 26
        /** Höhe des eigenen Gebiets (im normalen Spiel die ganze Karte). */
        const val TH = 38
        /** Mitte oben – nur noch Rückfall für alte Spielstände; das Tor jeder Partie liegt bei [gateX]. */
        const val GATE_X = 13
        const val HEART_X = 13
        const val HEART_Y = 35
        /** Treppe im PvP: rechts neben dem Herzstein. */
        const val STAIR_X = HEART_X + 2
        const val STAIR_Y = HEART_Y
        const val STEP = 0.1f
        /** Besitzer eines Felds, das keinem Spieler gehört (siehe [ownerAt]). */
        const val OWNER_NONE = -1
        const val OWNER_NEUTRUM = PvpLayout.NEUTRUM_ID
        /** Anteil der Welle, der aus der Treppe jedes angebauten Neutrums zusätzlich kommt. */
        const val STAIR_SHARE = 0.25f
    }

    /** Aufteilung der Karte in Zonen: im „Multiplayer PvP“ und im Einzelspiel mit NPCs; sonst null. */
    val pvp: PvpLayout? = when {
        pvpPlayers >= 1 -> PvpLayout(pvpPlayers, pvpSeat, seed)
        soloNpcs >= 1 -> PvpLayout(1, 0, seed, soloNpcs.coerceAtMost(PvpLayout.MAX_SOLO), behind = foeBehind)
        else -> null
    }
    /** Einzelspiel mit angebauten Neutren. */
    val solo: Boolean get() = pvp?.solo == true
    /** Partie gegen Mitspieler oder KI-Dörfer (nicht das Einzelspiel mit NPCs). */
    val versus: Boolean get() = pvp != null && !solo
    /** Breite und Höhe der ganzen Karte: das eigene Gebiet, im PvP das Quadrat mit allen Zonen. */
    val W: Int = pvp?.size ?: TW
    /** Zahl der Etagen (siehe [Floors]); in Partien gegen andere immer eine. */
    val floors: Int = if (versus) 1 else floors.coerceIn(1, Floors.MAX)
    /** Höhe der obersten Etage; darunter liegen die weiteren. */
    val baseH: Int = pvp?.height ?: TH
    val H: Int = baseH + (this.floors - 1) * (Floors.GAP + TH)
    /** Treppen zwischen den Etagen, in beide Richtungen, Löcher je Etage und ungeöffnete Truhen. */
    val shafts = HashMap<Int, Int>()
    val holes = IntArray(Floors.MAX) { -1 }
    val chests = mutableListOf<Chest>()
    /** Linke obere Ecke des eigenen Gebiets (im normalen Spiel 0, 0). */
    val ox: Int = pvp?.own?.x0 ?: 0
    val oy: Int = pvp?.own?.y0 ?: 0
    /** Herzstein und Treppe in Kartenkoordinaten. */
    val heartX = ox + HEART_X
    val heartY = oy + HEART_Y
    val stairX = ox + STAIR_X
    val stairY = oy + STAIR_Y
    /** Obere Reihe des eigenen Gebiets: dort liegt das Tor. */
    val gateY: Int get() = oy
    /** Tor des Gegners hinter dem Neutrum (-1: es gibt keinen). Seine Reihe ist die unterste seines Gebiets. */
    var foeGateX = -1; private set
    val foeGateY: Int get() = pvp?.foe?.let { it.y1 - 1 } ?: -1
    /** Der Gegner hinter dem Neutrum. */
    val neighbour: Npc? get() = if (solo) villages.firstOrNull() else null

    var rng = Random(seed)
    /** Eigener Zufall für Artefakte und Flecken, damit sie den Lauf der übrigen Partie nicht verschieben. */
    internal val looseRng = Random(seed * 31 + 7)

    /** Leichen und Flecken: reine Zierde, nicht im Spielstand. */
    val corpses = mutableListOf<Corpse>()
    val stains = mutableListOf<Stain>()
    /** Fällige Abschluss-Sequenzen; die Ansicht holt sie ab. */
    val finishes = ArrayDeque<Finish>()
    /** Wer an einem Tod gerade schuld ist, wenn es nicht nur die Schadensart ist. */
    internal var blame: Fatality? = null

    /** Artefakte am Boden und das Angebot des fahrenden Händlers (leer: er ist nicht da). */
    val drops = mutableListOf<TrinketDrop>()
    val trinketOffers = mutableListOf<Trinket>()
    /** Der Rätselstein des Tages, wie viele schon da waren und gelöst sind, und was der letzte dazu sagte. */
    var puzzle: Puzzle? = null
    /** Neutrale Gebäude auf Zeit (siehe [WonderKind]). */
    val wonders = mutableListOf<Wonder>()
    var wondersSeen = 0
    internal var lastWonder = -1
    /** Zwischenfälle (siehe [Mishap]): die Figur auf der Karte, Rest des Wichtelstreiks, noch nicht gemeldete Ereignisse. */
    var caper: Caper? = null
    var strike = 0f
    val mishapNews = ArrayDeque<Mishap>()
    var mishapsSeen = 0
    /** So oft ist der Frosch schon auf deinem Bildschirm gelandet. */
    var frogOnScreen = 0
    internal var mishapTimer = Mishap.FIRST
    internal var lastMishap = -1
    var puzzlesSeen = 0
        internal set
    var puzzlesSolved = 0
        internal set
    var puzzleNote = ""
        internal set
    /** Spiellänge und Schwierigkeit (bestimmen die Wellen; im Spielstand gesichert). */
    var length: GameLength = GameLength.KLASSISCH
        set(v) { field = v; wavesCache = null }
    var difficulty: Difficulty = Difficulty.NORMAL
        set(v) { field = v; wavesCache = null }
    private var wavesCache: List<List<HeroType>>? = null
    private var wavesSeed = 0L
    /** Die Wellen dieser Partie (aus dem Kartenstartwert, damit sie nach dem Laden gleich bleiben). */
    val waves: List<List<HeroType>> get() {
        if (wavesCache == null || wavesSeed != layoutSeed) { wavesSeed = layoutSeed; wavesCache = Waves.build(length, difficulty, layoutSeed).mapIndexed { i, w -> twistAt(i)?.compose(w) ?: w } }
        return wavesCache!!
    }
    val waveCount: Int get() = waves.size
    /** Zähigkeit der Helden in Welle [i]: Schwierigkeit und in langen Partien langsames Wachstum. */
    fun waveHpMult(i: Int = waveIndex): Float = difficulty.hp * (1f + max(0, i - 7) * 0.025f * difficulty.growth)
    private val veinSeed = seed xor 0x5EED
    private val startSeed = seed
    /** Startwert, aus dem Tor und Wege dieser Partie entstanden sind (für Vorlage und Spielstand). */
    var layoutSeed: Long = seed
        internal set
    /** Wo das Tor dieser Partie liegt: wechselt von Partie zu Partie, nicht von Runde zu Runde. */
    var gateX: Int = ox + GATE_X
        internal set

    // ---------- Raster ----------
    val tiles = Array(W * H) { Tile.ROCK }
    val room = IntArray(W * H) { -1 }
    val building = IntArray(W * H) { -1 }
    /** Ausbaustufe eines Wehrbaus (0–3, siehe Defenses). */
    val engineLevel = IntArray(W * H)
    /** Anbau je Mauerfeld (0: keiner, sonst [WallPart] + 1) und seine Ladezeit. */
    val wallParts = IntArray(W * H)
    internal val wallCd = FloatArray(W * H)
    /** Stehende Sturmleitern: Mauerfeld → Sekunden, bis sie umfällt. */
    val ladders = HashMap<Int, Float>()
    internal var garrisonTimer = 0f
    /** Mauern besetzen sich von selbst. */
    var autoMan = true
    internal val siegeQueue = mutableListOf<SiegeGear>()
    @Transient internal val engineCd = FloatArray(W * H)
    @Transient internal var engineTick = 0f
    val trap = IntArray(W * H) { -1 }
    /** Straßen: eigene Einheiten laufen schneller und stehen fester. */
    val road = BooleanArray(W * H)
    val trapUses = IntArray(W * H)
    val digMark = BooleanArray(W * H)
    /** Markierte Felder, die nur zu einem Drittel ausgehöhlt werden (immer zusammen mit [digMark]). */
    val nicheMark = BooleanArray(W * H)
    /** Laufende Großfallen, wie weit Heilerinnen beim Entschärfen sind, und ob sie von selbst auslösen. */
    val grandRuns = ArrayList<GrandRun>()
    internal val grandSniff = HashMap<Int, Float>()
    internal var grandTimer = 0f
    var grandAuto = true
    /** Grabenfelder, die der eigene Schütttrupp auffüllen soll, und wer gerade schaufelt. */
    val fillMark = BooleanArray(W * H)
    internal val fillCrew = HashMap<Int, Int>()
    internal var crewTimer = 0f
    internal val ferryWater = BooleanArray(W * H)
    internal var ferryVersion = -1
    /** Räume und Bauten der Mitspieler (nur PvP, nur zum Anzeigen – sie zählen nicht fürs eigene Spiel). */
    val rivalRoom = IntArray(W * H) { -1 }
    val rivalBuilding = IntArray(W * H) { -1 }
    /** Felder, die der feindliche Kult gegraben hat (PvP) – Abgleiche mit Mitspielern schütten sie nicht zu. */
    val npcDug = BooleanArray(W * H)
    /** Biom jedes Felds ([Biome.ordinal]). */
    val biome = ByteArray(W * H)
    fun biomeAt(i: Int): Biome = Biome.entries[biome[i].toInt()]
    fun biomeAt(x: Float, y: Float): Biome {
        val tx = x.toInt().coerceIn(0, W - 1); val ty = y.toInt().coerceIn(0, H - 1)
        return Biome.entries[biome[ty * W + tx].toInt()]
    }
    /** Ertrag aller Felder eines Raumtyps, gewichtet nach Biom. */
    fun roomYield(type: RoomType): Float {
        var sum = 0f
        for (i in room.indices) if (room[i] == type.ordinal) sum += biomeAt(i).roomYield(type)
        return sum
    }
    /** Niemandsland (PvP): mythische Wesen, Fundorte und deren Folgen. */
    val beasts = mutableListOf<Beast>()
    val sites = mutableListOf<Site>()
    val noMans = NoMansState()
    /** Die NPC-Kulte: einer in jedem Neutrum, auf allen Geräten in derselben Reihenfolge. */
    val npcs = mutableListOf<Npc>()
    /** Der erste Kult (null ohne Neutren) – Vorgabe, wo kein bestimmter gemeint ist. */
    val npc: Npc? get() = npcs.firstOrNull()
    /** KI-Dörfer auf den freien Sitzen (die letzten [pvpAi] Sitze): verhalten sich wie Mitspieler. */
    val villages = mutableListOf<Npc>()
    private val aiSeatCount = pvpAi
    /** Alle feindlichen Kulte und Dörfer, die gerade angreifbar sind. */
    val foes: List<Npc> get() = npcs.filter { it.hostile } + villages.filter { it.hostile }
    // ---------- Oberwelt entdecken (siehe Surface) ----------
    var surfaceStarted = false
    /** Fortschritt in Prozent (0…100). */
    var surfaceProgress = 0f
    /** Wie viele Wellen schon nach oben gegangen sind. */
    var surfaceWaves = 0
    val surfaceParties = mutableListOf<SurfaceParty>()

    /** Mehrspieler: Sitze, deren Heer gerade in deinem Dorf kämpft. */
    val invadersFrom = mutableSetOf<Int>()
    /** Mehrspieler: Sitz des Siegers der Partie, sobald sie entschieden ist (-1: offen). */
    var matchWinner = -1
    /** Mehrspieler: Sitz des Dorfs, das du eingenommen hast (-1: keins). */
    var conquered = -1
    /** Mehrspieler: Sitz dessen, der dein Dorf eingenommen hat (-1: niemand). */
    var fallenTo = -1
    /** Feldzug eigener Kreaturen gegen den Kult (siehe [Warfront]); null, wenn keiner unterwegs ist. */
    var sortie: Raid? = null

    /** Neutren, die dir nach dem Sieg über ihren Kult gehören (übernommen oder vernichtet). */
    val annexed = mutableListOf<PvpLayout.Rect>()

    // ---------- Ressourcen ----------
    var gold = 150f
    var basalt = 80f
    var food = 60f
    var essence = 30f
    var relics = 0
    var research = 12f
    val techs = mutableSetOf<Tech>()

    // ---------- Kult ----------
    var devotion = 60f
    var fear = 30f
    var followers = 20
    var ration = Ration.NORMAL
    var tithe = Tithe.NORMAL
    /** Ausschank der Schenken, Schlucke aus Fässern vor der Treppe und die Uhren der Gefühle (siehe Moods.kt). */
    var pour = Pour.NORMAL
    var kegSips = 0
    /** Siegbedingung im Einzelspiel und ob Verbündete dabei verschont werden dürfen ([Alliance]). */
    var winRule = WinRule.KLASSISCH
    var alliedVictory = true
    /** Mehrspieler: wem du ein Bündnis anbietest, wer es dir anbietet und an welchem Tag eines zerbrach. */
    val allySeats = mutableSetOf<Int>()
    val alliedBy = mutableSetOf<Int>()
    val allyBroken = HashMap<Int, Int>()
    /** Zauberbuch: Beute zerstörter Herzsteine, Leiste, Würfe je Zauber und wie viele Herzsteine du zerschlagen hast. */
    val spellSpoils = LinkedHashSet<Faction>()
    val quickSpells = mutableListOf<Spell>()
    val spellCasts = HashMap<Spell, Int>()
    var heartsBroken = 0
    /** Waffenschmiede, Ankleidekammer und Munition. */
    val armory = Armory()
    internal val moodRng = Random(seed * 17 + 3)
    /** Helden, die entkommen sind und wiederkommen (siehe [Grudge]). */
    val grudges = mutableListOf<Grudge>()
    var grudgesSettled = 0; internal set
    internal val grudgeRng = Random(seed * 97 + 41)
    internal val charmRng = Random(seed * 71 + 13)
    /** Woche der Sterndeuter, Treffer am Stück und die Bewertung der letzten Welle, siehe [Charm]. */
    var week: Week? = null; internal set
    var combo = 0; internal set
    var comboLeft = 0f; internal set
    var bestCombo = 0; internal set
    var show: Show? = null; internal set
    internal var waveCombo = 0
    internal val waveKinds = HashSet<DamageType>()
    internal var waveLosses = 0
    internal var waveHeart = 0f
    internal var waveSlain = 0
    internal val mishapRng = Random(seed * 43 + 11)
    internal val wonderRng = Random(seed * 53 + 29)
    internal var moodTimer = 0f
    internal var chatTimer = 10f
    internal var loveTimer = 0f
    internal var desertPause = 0f
    internal var chatReply: Pair<Int, String>? = null
    internal var chatReplyIn = 0f
    var unrestTimer = 0f
    var followerTimer = 0f
    /** Beliebtheit 0–100 (siehe Popularity.kt). */
    var popularity = Popularity.START
    var relicBinding = 0
    val commandments = mutableListOf<Commandment>()
    var commandmentDay = 0
    var renown = 0

    // ---------- Ziele und Zähler ----------
    var objectiveIndex = 0
    var tilesDug = 0
    var handUses = 0
    var expeditionsSent = 0

    /** Steigt bei jeder Änderung am Raster, damit die Darstellung ihren Zwischenspeicher erneuert. */
    var mapVersion = 0

    // ---------- Einheiten ----------
    val imps = mutableListOf<Imp>()
    val creatures = mutableListOf<Creature>()
    val heroes = mutableListOf<Hero>()
    val effects = mutableListOf<Effect>()
    val expeditions = mutableListOf<Expedition>()
    val lastRaidMs = LongArray(ExpeditionTarget.entries.size)
    var nextCreatureId = 1
    var broodBody = Body.ROTZAHN

    // ---------- Vorbote ----------
    /** Stufen, Erfahrung und Gefolge des Vorboten. */
    val herald = Herald()
    var championId = -1

    // ---------- Fraktion, Einheiten-Verbesserungen, Diplomatie ----------
    var faction = Faction.BUND
    var factionChosen = false
    /** Glut (Asche) oder Stille (Grab): 0…100. */
    var factionMeter = 0f
    val unitUpgrades = mutableSetOf<String>()
    val pacts = mutableSetOf<String>()
    /** Gelege in der Brutkammer, Vorgemerktes und ob Nachschub von selbst kommt (siehe Clutch.kt). */
    val clutches = mutableListOf<Clutch>()
    val trainQueue = ArrayDeque<Body>()
    var autoTrain = true
    var clutchesLost = 0
    internal var nextClutchId = 1
    /** Grundgarnison: so viele Wachen je Eingang (siehe Garrison.kt). */
    var sentriesPerGate = Garrison.DEFAULT
    internal var entranceVersion = -1
    internal var entranceCache: List<Entrance> = emptyList()
    var encourageTimer = 0f
    var encourageCooldown = 0f

    // ---------- Zeit und Wellen ----------
    var day = 1
    var dayTime = 0f
    var waveIndex = 0              // Anzahl abgeschlossener Wellen
    var waveActive = false
    /** Sammelpunkt der Truppe als Feld, -1 = keiner. [holdLine]: Sie wartet dort, statt dem Feind entgegenzulaufen. */
    var rally = -1
        internal set
    var holdLine = false
    internal val patience = Patience()
    val tally = Tally()
    /** Schläge gegen Bauten: Wer noch an der Mauer hämmert, steht nicht herum. */
    internal var blows = 0
    /** Abbild einer fremden Koop-Partie: rechnet Bewegung und Kampf weiter, aber Wellen, Sieg und Niederlage kommen nur vom Gastgeber. */
    var mirror = false
    internal var nextHeroUid = 1
    /** Für diese Welle hat jemand in der Taverne genau nachgezählt, sonst -1. */
    var scoutedWave = -1; internal set
    var waveQueue = mutableListOf<HeroType>()
    /** Trupps der Welle, die noch aus den Treppen der Neutren steigen: Nummer des Kults und Heldentyp. */
    /** Nachleben: das Gegenüber, seine wartenden Kopien und die eigenen Gefallenen seit der letzten Runde. */
    var widerpart: Widerpart? = null; internal set
    val echoes = mutableListOf<Echo>()
    val shades = mutableListOf<Body>()
    internal val afterRng = kotlin.random.Random(seed xor 0xAF7EL)
    val stairQueue = mutableListOf<Pair<Int, HeroType>>()
    internal var stairTimer = 0f

    /** Die Kulte, aus deren Treppe eine Welle gegen dich zieht: alle Neutren, die an dein Gebiet angebaut sind. */
    fun stairNpcs(): List<Npc> {
        val l = pvp ?: return emptyList()
        val near = l.attached(l.seat).map { it.id }
        return npcs.filter { it.home.id in near && it.state != Npc.State.ALLY && npcLinked(it) }
    }
    var spawnTimer = 0f
    var waveDoneToday = false
    var waveDelay = 0f
    var tradeUsedToday = false
    var heartHp = Balance.HEART_HP

    // ---------- Angreifbare Basis ----------
    /** Leben je Bauwerk oder Raumfeld (0 = unbeschädigt). */
    val structureHp = FloatArray(W * H)
    /** Feld, dessen Bau oder Raum zerstört wurde: nur hier bringt Wiederaufbau Integrität zurück. */
    val structureLost = BooleanArray(W * H)
    /** Was an einer zerstörten Stelle stand (Bauwerk bzw. Raum, sonst -1): für die Ruine im Bild. */
    val lostBuilding = IntArray(W * H) { -1 }
    val lostRoom = IntArray(W * H) { -1 }
    /** Wie viel die Basis noch aushält; fällt sie auf 0, geht ein Aufbau verloren. */
    var baseIntegrity = Balance.BASE_INTEGRITY
    /** Verbleibende Aufbauten. Bei 0 ist der Berg verloren. */
    var baseLives = Balance.BASE_LIVES

    var gameOver = false
    var victory = false
    /** Auf welchem Weg gewonnen wurde (null, solange das Spiel läuft). */
    var winKind: WinKind? = null
    var testExpeditions = false
    var totalTime = 0f
    var lastNowMs = 0L

    // Träume des Schläfers, Blutmond, Gemetzel
    var dream = 0f
    val boons = mutableSetOf<Boon>()
    var dreamChoices: List<Boon> = emptyList()
    var bloodMoon = false
    var streak = 0
    var streakTimer = 0f
    var bestStreak = 0
    var heroesSlain = 0
    /** Zähler dieser Partie, Skills des Spielers und Belohnungen der Wellen (siehe Profile.kt). */
    val stats = MatchStats()
    val skills = mutableMapOf<PlayerSkill, Int>()
    val rewards = linkedSetOf<WaveReward>()
    var rewardChoices: List<WaveReward> = emptyList()
    internal var rewardsOwed = 0
    internal var skillMods = Mods()
    /** Zähler, an denen die Darstellung Ereignisse hörbar macht. */
    var streakEvents = 0
    var levelEvents = 0
    var veinEvents = 0
    var pulseEvents = 0
    // Weitere Ereigniszähler, damit die App jedes Geräusch einmal auslösen kann.
    var buildEvents = 0
    var roomEvents = 0
    var trapEvents = 0
    var hatchEvents = 0
    var fuseEvents = 0
    var forgeEvents = 0
    var equipEvents = 0
    var heraldEvents = 0
    /** Bataillone: ab 4 gleichen Einheiten, voll mit 8 (siehe [Battalion]). */
    val battalions = mutableListOf<Battalion>()
    /** Alle Reittiere, im Hort und unter Reitern. */
    val mounts = mutableListOf<Mount>()
    internal var mountTimer = 0f
    internal val battalionIndex = HashMap<Int, Battalion>()
    var battalionEvents = 0
    internal var battalionRegroup = 0f
    /** Bewohner der Biome, die gerade im Berg leben (siehe [Dwellers]). */
    val wilds = mutableListOf<Wild>()
    /** Alle Bewohner, die je aufgetaucht sind (für das Bestiarium). */
    val dwellersMet = linkedSetOf<String>()
    var dwellerEvents = 0
    /** Gezähmte Tiere aus den Tier-Ereignissen. */
    val pets = linkedSetOf<Animal>()
    /** Etappe 4: Schiffe, Brutplatz, Nebel des Krieges, Söldnergilde (siehe Works.kt, Guild.kt). */
    val ships = mutableMapOf<ShipType, Int>()
    /** Die Entwürfe aus dem Kreaturenlabor, die in dieser Partie ausgebrütet werden können (höchstens drei). */
    val designs = mutableListOf<CreatureDesign>()
    /** PvP: was die Mitspieler über sich sagen, unsere Taten gegen sie und welche ihrer Taten wir schon kennen. */
    val peers = mutableMapOf<Int, PeerInfo>()
    val pvpOutbox = mutableListOf<PvpAct>()
    internal var nextActId = 1
    val pvpSeen = mutableSetOf<String>()
    /** Im Niemandsland selbst gegrabene Felder (die Mitspieler übernehmen sie). */
    val nmlDug = BooleanArray(W * H)
    internal var worksTimer = 0f
    internal var waterHatchTimer = 0f
    var revealRect: PvpLayout.Rect? = null
    var revealLeft = 0f
    internal val sight = BooleanArray(W * H)
    internal var sightVersion = -1
    val guild = Guild()
    /** Der Vorbote ist aufgestiegen und hat Punkte zu vergeben (für einen Hinweis in der Oberfläche). */
    var heraldPointsHint = false
    var baseHitEvents = 0
    var baseDownEvents = 0
    var repairEvents = 0
    var dayEvents = 0
    var waveCallEvents = 0
    var legendEvents = 0
    var convertEvents = 0
    var spyEvents = 0
    var spyCaughtEvents = 0
    var spiesSent = 0
    /** Spielsekunden, bis der nächste Spion aufbrechen kann. */
    var spyCooldown = 0f

    // Ereignisse mit Wahl (siehe Events)
    val eventsSeen = mutableSetOf<String>()
    var pendingEvent: String? = null
    var eventTimer = 0f
    var extraHeroes = 0
    var sealBroken = false

    // ---------- Markthalle ----------
    /** Gesammelte Artefakte. Ihre Vorteile wirken dauerhaft, solange sie im Berg liegen. */
    val artifacts = mutableSetOf<Artifact>()
    /** Tagespreis-Index der Markthalle (0,88 … 1,14). */
    var marketMood = 1f
    var marketDay = 0
    val marketListings = mutableListOf<MarketListing>()
    val marketOffers = mutableListOf<MarketOffer>()
    val marketOrders = mutableListOf<MarketOrder>()
    var artifactsBought = 0
    var artifactsSold = 0
    var mercenariesBought = 0

    // ---------- Hand des Bundes ----------
    var heldCreature: Creature? = null
    var heldImp: Imp? = null
    private var heldFromX = 0f
    private var heldFromY = 0f

    val cards = ArrayDeque<Card>()
    val log = ArrayDeque<String>()

    private var accumulator = 0f
    private var secondTimer = 0f
    val lichtwacht = Lichtwacht(W, H)
    val rival = Rival(seed xor 0x52495641L)
    private var fieldTimer = 0f

    init { newMap() }

    // =====================================================================
    // Aufbau
    // =====================================================================

    fun idx(x: Int, y: Int) = y * W + x
    fun inside(x: Int, y: Int) = x in 0 until W && y in 0 until H

    /** Ob ein Feld zum eigenen Gebiet gehört (im normalen Spiel: die ganze Karte). */
    fun own(x: Int, y: Int): Boolean {
        if (!inside(x, y)) return false
        val l = pvp ?: return true
        return onDeepFloor(x, y) || l.zone(x, y) == PvpLayout.Zone.OWN || annexed.any { l.owns(it, x, y) }
    }

    /** Niemandsland (nur PvP): darf gegraben werden – zehnmal so langsam –, aber nicht bebaut. */
    fun noMansLand(x: Int, y: Int): Boolean = pvp?.zone(x, y) == PvpLayout.Zone.NIEMANDSLAND
    fun noMansLand(i: Int): Boolean = noMansLand(i % W, i / W)

    /**
     * Wem ein Feld gehört – jedes Feld hat genau eine Farbe: Sitz 0… für Spieler, [OWNER_NEUTRUM] für einen Kult im
     * Neutrum, [OWNER_NONE] für Niemandsland. Ein besiegtes Neutrum trägt die Farbe seines neuen Herrn.
     */
    fun ownerAt(x: Int, y: Int): Int {
        val l = pvp ?: return OWNER_NONE
        if (onDeepFloor(x, y)) return l.seat
        val id = l.zoneId(x, y)
        if (id < 0) return OWNER_NONE
        if (id < PvpLayout.NEUTRUM_ID) return id
        val n = npcAt(x, y) ?: return OWNER_NEUTRUM
        return when {
            n.yours -> l.seat
            n.state == Npc.State.FOREIGN && (n.foreignKind == Npc.State.ANNEXED || n.foreignKind == Npc.State.RUINS || n.foreignKind == Npc.State.YOURS) -> n.foreignOwner
            else -> OWNER_NEUTRUM
        }
    }

    /** Der Kult, in dessen Neutrum ein Feld liegt. */
    fun npcAt(x: Int, y: Int): Npc? = pvp?.zoneId(x, y)?.let { id -> npcs.firstOrNull { it.home.id == id } }

    /** Übernommenes Land nimmt nur Räume, Bauten und Fallen des Volks an, das dort lebte (und die allen gemeinsamen). */
    private fun foreignSoil(x: Int, y: Int, f: Faction?, label: String): String? {
        if (f == null) return null
        val n = npcAt(x, y)?.takeIf { it.state == Npc.State.ANNEXED && it.faction != f } ?: return null
        return tr("$label geht hier nicht: Auf diesem Land baut nur der ${n.faction.label}.", "$label does not work here: only the ${n.faction.label} builds on this land.")
    }

    /** Warum sich ein Feld nicht abbauen oder bebauen lässt (Neutrum, fremdes Gebiet), sonst null. */
    fun locked(x: Int, y: Int): String? {
        if (own(x, y) || !inside(x, y)) return null
        return when (pvp?.zone(x, y)) {
            PvpLayout.Zone.NEUTRUM -> tr("Neutrum: Hier herrscht ein NPC, abbauen und bauen kannst du nicht.", "Neutrum: an NPC rules here, you cannot dig or build.")
            PvpLayout.Zone.RIVAL -> neighbour?.let { tr("Hier herrscht der Feind: ${it.name}.", "Here the enemy rules: ${it.name}.") } ?: tr("Das Gebiet eines Mitspielers.", "Another player's territory.")
            PvpLayout.Zone.NIEMANDSLAND -> tr("Niemandsland: graben ja (zehnmal so langsam), bauen nein.", "No man's land: you can dig (ten times slower) but not build.")
            else -> tr("Außerhalb deines Gebiets.", "Outside your territory.")
        }
    }

    private fun newMap() {
        for (y in 0 until H) for (x in 0 until W) tiles[idx(x, y)] = Tile.HARD
        val l = pvp
        if (l == null) territory(0, 0, border = true)
        else if (l.solo) {
            val t = l.own
            territory(t.x0, t.y0, border = true)
            for (z in l.neutra) {
                for (i in PvpLayout.cells(l, z)) tiles[i] = Tile.NEUTRUM
                if (l.behind) continue
                // Wo das Neutrum anliegt, ist der Rand deines Gebiets nur Fels: Beide Länder hängen direkt zusammen.
                val x = if (z.x1 == t.x0) t.x0 else t.x1 - 1
                for (y in max(z.y0, t.y0 + 1) until min(z.y1, t.y1 - 1)) if (tiles[idx(x, y)] == Tile.HARD) tiles[idx(x, y)] = Tile.ROCK
            }
            if (l.behind) {
                // Vor deinem Tor und hinter den Neutren liegt ein Vorhof aus Fels; nur die Tore führen hinein.
                for (y in 1 until baseH - 1) for (x in 1 until W - 1) if (l.forecourt(x, y)) tiles[idx(x, y)] = Tile.ROCK
                l.foe!!.let { territory(it.x0, it.y0, border = true, flip = true) }
            }
            foundCults(l)
            l.foe?.let { villages += Npc(it, startSeed, it.id, mirrored = true).also { n -> n.setUp(this) } }
        } else {
            // Alles im Quadrat ist erst Niemandsland-Fels, nur der äußerste Rand ist hart.
            for (y in 1 until H - 1) for (x in 1 until W - 1) tiles[idx(x, y)] = Tile.ROCK
            for (t in l.territories) {
                territory(t.x0, t.y0, border = false)
                // Weggefallene Randfelder des Rechtecks gehören dem Niemandsland: dort bleibt bloßer Fels.
                for (y in t.y0 until t.y1) for (x in t.x0 until t.x1) if (!l.owns(t, x, y)) tiles[idx(x, y)] = Tile.ROCK
                // Im PvP steigen die Wellen aus einer Treppe neben dem Herzstein.
                tiles[idx(t.x0 + STAIR_X, t.y0 + STAIR_Y)] = Tile.TREPPE
            }
            for (z in l.neutra) for (i in PvpLayout.cells(l, z)) tiles[i] = Tile.NEUTRUM
            foundCults(l)
            for (st in (l.players - aiSeatCount).coerceAtLeast(0) until l.players) {
                if (st == l.seat) continue
                villages += Npc(l.territories[st], startSeed, st).also { it.setUp(this) }
            }
        }
        for (f in 1 until floors) carveFloor(f)
        layBiomes()
        layLakes()
        if (l == null) placeVeins(Random(veinSeed), 0, 0, TW, TH) { _, _ -> true }
        else {
            val r = Random(veinSeed)
            for (t in l.territories) placeVeins(r, t.x0, t.y0, TW, TH) { x, y -> l.owns(t, x, y) }
            if (!l.solo) NoMansLand.lay(this, l, Random(layoutSeed xor 0x4E4D4CL))
            for (n in npcs) Warfront.carveTunnels(this, n)
        }
        for (f in 1 until floors) placeVeins(floorRandom(f), ox, floorTop(f), TW, TH, gold = 12 + 5 * f, crystal = if (f == 2) 16 else 8) { x, y -> onDeepFloor(x, y) }
        repeat(4) { imps += Imp(heartX + 0.5f + (it - 1.5f), heartY - 1.5f) }
        repeat(2) { spawnCreature(Body.ROTZAHN) }
        spawnChampion()
    }

    /** In jedes Neutrum zieht ein NPC mit zufälliger Fraktion, eigenem Herzstein und eigener Treppe. */
    private fun foundCults(l: PvpLayout) {
        val first = Npc.homeOf(l, startSeed)
        for (home in listOf(first) + l.neutra.filter { it != first }) npcs += Npc(home, startSeed, index = npcs.size).also { it.setUp(this) }
    }

    /** Ein Gebiet wie im normalen Spiel ab der Ecke (x0, y0): Fels, Tor oben, gewundener Riss, Herzstein unten. */
    private fun territory(x0: Int, y0: Int, border: Boolean, flip: Boolean = false) {
        for (y in 0 until TH) for (x in 0 until TW) {
            tiles[idx(x0 + x, y0 + y)] = if (border && (x == 0 || y == 0 || x == TW - 1 || y == TH - 1)) Tile.HARD else Tile.ROCK
        }
        // Tor und Riss werden je Partie zufällig gelegt, damit es keine Einheitsstrategie gibt.
        // Alle Gebiete einer Partie haben denselben Grundriss – kein Spieler ist bevorzugt.
        // Im PvP hat jedes Gebiet seinen eigenen Grundriss (aus Startwert und Lage – auf allen Geräten gleich).
        val r = Random(layoutSeed xor 0x9A7E5EEDL xor (if (pvp != null) x0 * 7919L + y0 * 104729L else 0L))
        val gx = 3 + r.nextInt(TW - 6)
        if (x0 == ox && y0 == oy) gateX = x0 + gx
        tiles[idx(x0 + gx, y0)] = Tile.GATE
        fun carve(ax: Int, ay: Int, bx: Int, by: Int) {
            for (y in min(ay, by)..max(ay, by)) for (x in min(ax, bx)..max(ax, bx)) tiles[idx(x0 + x, y0 + y)] = Tile.FLOOR
        }
        // Wegpunkte von oben nach unten, abwechselnd links und rechts – so windet sich der Gang immer anders.
        val points = mutableListOf(gx to 1)
        val stops = 4 + r.nextInt(3)
        var left = gx >= TW / 2
        for (k in 1..stops) {
            val y = min(28, max(points.last().second + 2, 2 + k * (27 - 2) / stops + r.nextInt(3) - 1))
            val x = if (left) 2 + r.nextInt(8) else TW - 3 - r.nextInt(8)
            points += x to y
            left = !left
        }
        points += HEART_X to 31
        for (k in 1 until points.size) {
            val (ax, ay) = points[k - 1]; val (bx, by) = points[k]
            // Mal erst quer, mal erst hinunter.
            // Das letzte Stück läuft immer erst quer, damit der Herzbereich unten frei bleibt.
            if (k == points.size - 1 || r.nextBoolean()) { carve(ax, ay, bx, ay); carve(bx, ay, bx, by) } else { carve(ax, ay, ax, by); carve(ax, by, bx, by) }
        }
        carve(10, 31, 16, TH - 2)
        roughen(x0, y0, r)
        for (y in HEART_Y - 1..HEART_Y + 1) for (x in HEART_X - 1..HEART_X + 1) tiles[idx(x0 + x, y0 + y)] = Tile.HEART
        // Gespiegelt: Herzstein oben, Tor unten – so schaut das Gebiet hinter dem Neutrum zu dir herüber.
        if (flip) for (y in 0 until TH / 2) for (x in 0 until TW) {
            val a = idx(x0 + x, y0 + y); val b = idx(x0 + x, y0 + TH - 1 - y)
            tiles[a] = tiles[b].also { tiles[b] = tiles[a] }
        }
        if (flip) foeGateX = x0 + gx
    }

    /**
     * Mehr Zufall im Grundriss: tote Seitengänge vom Hauptgang, Nischen an seinen Rändern und abgeschlossene Höhlen,
     * die man erst beim Graben findet. Der Bereich um den Herzstein bleibt frei.
     */
    private fun roughen(x0: Int, y0: Int, r: Random) {
        fun open(x: Int, y: Int) = tiles[idx(x0 + x, y0 + y)] == Tile.FLOOR
        fun dig(x: Int, y: Int) { if (x in 1..TW - 2 && y in 2..28) tiles[idx(x0 + x, y0 + y)] = Tile.FLOOR }
        val corridor = (2..28).flatMap { y -> (1..TW - 2).filter { x -> open(x, y) }.map { x -> x to y } }
        if (corridor.isEmpty()) return
        // Seitengänge: 1–4 tote Enden, quer oder schräg, 3–8 Felder lang.
        repeat(1 + r.nextInt(4)) {
            var (x, y) = corridor[r.nextInt(corridor.size)]
            val dx = if (r.nextBoolean()) 1 else -1
            val dy = r.nextInt(3) - 1
            repeat(3 + r.nextInt(6)) { x += dx; if (r.nextInt(3) == 0) y += dy; dig(x, y) }
        }
        // Nischen: ausgebrochene Kanten entlang des Gangs.
        repeat(2 + r.nextInt(5)) {
            val (x, y) = corridor[r.nextInt(corridor.size)]
            dig(x + r.nextInt(3) - 1, y + r.nextInt(3) - 1)
        }
        // Verborgene Höhlen: 0–3 Hohlräume ohne Verbindung, mindestens drei Felder vom Gang entfernt.
        var caves = r.nextInt(4); var tries = 0
        while (caves > 0 && tries++ < 60) {
            val cx = 3 + r.nextInt(TW - 6); val cy = 4 + r.nextInt(22)
            if ((cx - 3..cx + 3).any { x -> (cy - 3..cy + 3).any { y -> x in 0 until TW && y in 0 until TH && open(x, y) } }) continue
            caves--
            val rad = 1 + r.nextInt(2)
            for (y in cy - rad..cy + rad) for (x in cx - rad..cx + rad) if (r.nextInt(4) != 0 || (x == cx && y == cy)) dig(x, y)
        }
    }

    /** Biome über die ganze Karte; Fels um jeden Herzstein. Tiefe Seen werden zu Wasser. */
    private fun layBiomes() {
        val homes = mutableListOf(heartX to heartY)
        pvp?.let { l ->
            for (t in l.territories) homes += l.heartOf(t)
            for (n in npcs) homes += n.heartX to n.heartY
        }
        Biome.generate(W, baseH, layoutSeed, homes).copyInto(biome)
        for (f in 1 until floors) floorBiomes(f)
        for (y in 1 until baseH - 1) for (x in 1 until W - 1) {
            val i = idx(x, y)
            if (tiles[i] == Tile.ROCK && Biome.deepLake(biome, W, baseH, x, y)) tiles[i] = Tile.WASSER
        }
    }

    /**
     * Höhlenseen: Jedes Gebiet und das Niemandsland bekommen so lange Seen, bis [Biome.LAKE_SHARE] der Fläche tiefes
     * Wasser ist. Seen entstehen nur im vollen Fels – nie an Gängen, am Herzstein oder in einem Neutrum.
     */
    private fun layLakes() {
        val l = pvp
        val r = Random(layoutSeed xor 0x1A6E5L)
        fun lakes(cells: List<Int>, hx: Int, hy: Int) {
            val zone = cells.toHashSet()
            var water = cells.count { tiles[it] == Tile.WASSER }
            val target = (cells.size * Biome.LAKE_SHARE).roundToInt()
            fun ok(i: Int): Boolean {
                val x = i % W; val y = i / W
                if (i !in zone || tiles[i] != Tile.ROCK || hypot((x - hx).toFloat(), (y - hy).toFloat()) < 6f) return false
                return (-1..1).all { dy -> (-1..1).all { dx -> !inside(x + dx, y + dy) || tiles[idx(x + dx, y + dy)].let { t -> t == Tile.ROCK || t == Tile.HARD || t == Tile.WASSER || t == Tile.NEUTRUM } } }
            }
            var tries = 0
            while (water < target && tries++ < 400) {
                val start = cells[r.nextInt(cells.size)]
                if (!ok(start)) continue
                val want = min(target - water + 2, Biome.LAKE_MIN + r.nextInt(Biome.LAKE_MAX - Biome.LAKE_MIN + 1))
                val lake = linkedSetOf(start)
                while (lake.size < want) {
                    // Bevorzugt Felder mit vielen Seenachbarn: So wird es ein runder See statt eines Rinnsals.
                    val edge = lake.flatMap { listOf(it + 1, it - 1, it + W, it - W) }.filter { it in tiles.indices && it !in lake && ok(it) }
                    if (edge.isEmpty()) break
                    lake += (0 until 3).map { edge[r.nextInt(edge.size)] }.maxByOrNull { e -> edge.count { it == e } }!!
                }
                if (lake.size < Biome.LAKE_MIN / 2) continue
                for (i in lake) {
                    tiles[i] = Tile.WASSER
                    // Ufer: Auch der Fels ringsum gehört zum Biom Höhlensee.
                    for (dy in -1..1) for (dx in -1..1) (i + dy * W + dx).let { if (it in zone) biome[it] = Biome.SEE.ordinal.toByte() }
                }
                water += lake.size
            }
        }
        if (l == null) lakes((0 until W * baseH).toList(), heartX, heartY)
        else {
            for (t in l.territories) l.heartOf(t).let { (hx, hy) -> lakes(PvpLayout.cells(l, t), hx, hy) }
            if (!l.solo) lakes(tiles.indices.filter { noMansLand(it) }, -99, -99)
        }
        for (f in 1 until floors) lakes((floorTop(f) until floorTop(f) + TH).flatMap { y -> (ox until ox + TW).map { idx(it, y) } }, -99, -99)
    }

    /** Ob im Umkreis 2 schon etwas offen ist (Gang, Raum, Tor …) – dort entstehen keine Adern. */
    internal fun nearOpen(x: Int, y: Int) = (-2..2).any { dy -> (-2..2).any { dx ->
        inside(x + dx, y + dy) && tiles[idx(x + dx, y + dy)].let { it != Tile.ROCK && it != Tile.HARD && it != Tile.WASSER && it != Tile.GRENZE && it != Tile.GOLD && it != Tile.CRYSTAL }
    } }

    /** Gold- und Seelenkristall-Adern im Fels eines Gebiets ab (x0, y0), nicht direkt am Startgang. */
    private fun placeVeins(r: Random, x0: Int, y0: Int, w: Int, h: Int, gold: Int = 12, crystal: Int = 7, inZone: (Int, Int) -> Boolean) {
        fun vein(kind: Tile, clusters: Int, size: Int) {
            var placed = 0; var tries = 0
            while (placed < clusters && tries++ < 400 + clusters * 20) {
                var x = x0 + 2 + r.nextInt(w - 4); var y = y0 + 2 + r.nextInt(h - 4)
                if (!inside(x, y) || tiles[idx(x, y)] != Tile.ROCK || !inZone(x, y) || nearOpen(x, y)) continue
                placed++
                repeat(size) {
                    if (x in x0 + 1 until x0 + w - 1 && inside(x, y) && inZone(x, y) && tiles[idx(x, y)] == Tile.ROCK && !nearOpen(x, y)) tiles[idx(x, y)] = kind
                    when (r.nextInt(4)) { 0 -> x++; 1 -> x--; 2 -> y++; else -> y-- }
                }
            }
        }
        vein(Tile.GOLD, gold, 4)
        vein(Tile.CRYSTAL, crystal, 2)
        mapVersion++
        // Erdmittelpunktgestein ist reich: zusätzliche Adern.
        for (y in y0 + 2 until y0 + h - 2) for (x in x0 + 2 until x0 + w - 2) {
            if (!inside(x, y) || !inZone(x, y)) continue
            val k = idx(x, y)
            if (tiles[k] == Tile.ROCK && biomeAt(k) == Biome.KERN && !nearOpen(x, y)) {
                val roll = r.nextFloat()
                if (roll < 0.04f) tiles[k] = Tile.GOLD else if (roll < 0.055f) tiles[k] = Tile.CRYSTAL
            }
        }
    }

    /** Adern im Niemandsland: fünfmal so dicht wie in einem Gebiet. */
    internal fun placeNoMansVeins(r: Random) {
        val l = pvp ?: return
        var area = 0
        for (y in 0 until H) for (x in 0 until W) if (l.zone(x, y) == PvpLayout.Zone.NIEMANDSLAND) area++
        val per = area.toFloat() / (TW * TH) * NoMansLand.RESOURCES
        placeVeins(r, 0, 0, W, H, (12 * per).toInt(), (7 * per).toInt()) { x, y -> l.zone(x, y) == PvpLayout.Zone.NIEMANDSLAND }
    }

    fun spawnCreature(body: Body): Creature {
        val c = Creature(nextCreatureId++, body)
        c.x = heartX + 0.5f + rng.nextFloat() * 4f - 2f
        c.y = heartY - 1.5f
        creatures += c
        applyUnitUpgrades()
        applyBoonStats()
        c.hp = c.maxHp
        hatchEvents++
        return c
    }

    // ---------- Der Vorbote ----------

    val champion: Creature? get() = creatures.firstOrNull { it.id == championId && it.isHerald }

    /** Wie viele Einheiten gerade seinem Gefolge folgen. */
    fun warbandSize(): Int = creatures.count { it.herald }

    /** Setzt den Vorboten in die Halle (einmal je Spielstand). */
    fun spawnChampion(): Creature {
        val c = Creature(nextCreatureId++, Body.VORBOTE)
        championId = c.id
        c.x = heartX + 2.5f; c.y = heartY - 2.5f
        creatures += c
        applyChampionStats()
        c.hp = c.maxHp
        return c
    }

    /** Stufe und Fähigkeiten auf den Vorboten legen (nach Verbesserungen und Segen). */
    fun applyChampionStats() {
        val c = champion ?: return
        val frac = if (c.maxHp > 0f) (c.hp / c.maxHp).coerceIn(0f, 1f) else 1f
        c.upHp = herald.hpMult
        c.upDamage = herald.damageMult
        c.upSpeed = herald.speedMult
        c.hp = frac * c.maxHp
    }

    /**
     * Der Vorbote: heilt sich, verlangsamt Helden und wirbt alle [Herald.SPAWN_SECONDS] Sekunden
     * eine Einheit der eigenen Fraktion an, bis das Gefolge voll ist.
     */
    private fun updateHerald(dt: Float) {
        val c = champion ?: return
        if (c.state != CreatureState.AKTIV) return
        if (herald.has(HeraldAbility.REGEN) && c.hp < c.maxHp) c.hp = min(c.maxHp, c.hp + 3f * dt)
        if (herald.has(HeraldAbility.FELDSCHER)) {
            for (o in creatures) if (o !== c && o.state == CreatureState.AKTIV && o.hp < o.maxHp && dist(o.x, o.y, c.x, c.y) < 4f) o.hp = min(o.maxHp, o.hp + 2f * dt)
        }
        if (herald.has(HeraldAbility.SCHRECKEN)) {
            for (h in heroes) if (dist(h.x, h.y, c.x, c.y) < 5f) h.slow = max(h.slow, 0.6f)
        }
        herald.spawnTimer += dt
        if (herald.spawnTimer < Herald.SPAWN_SECONDS) return
        herald.spawnTimer = 0f
        if (warbandSize() >= herald.warbandCap) return
        val pool = roster().filter { it.tier == 1 }
        if (pool.isEmpty()) return
        val body = pool[rng.nextInt(pool.size)]
        val w = Creature(nextCreatureId++, body)
        w.herald = true
        // Er tritt auf dem Feld an, auf dem der Vorbote steht – dort ist der Boden begehbar.
        w.x = c.x; w.y = c.y + 0.4f
        creatures += w
        applyUnitUpgrades()
        w.hp = w.maxHp
        log(tr("${body.label} schließt sich dem Vorboten an.", "${body.label} joins the herald."))
    }

    /** Stratege: Kreaturen nahe dem Vorboten nehmen weniger Schaden. */
    private fun strategistShield(c: Creature): Float {
        if (c.isHerald || !herald.has(HeraldAbility.STRATEGE)) return 1f
        val champ = champion ?: return 1f
        if (champ.state != CreatureState.AKTIV) return 1f
        return if (dist(c.x, c.y, champ.x, champ.y) < 6f) 0.9f else 1f
    }

    /** Rudelruf: Kreaturen nahe dem Vorboten schlagen härter. */
    private fun packBonus(c: Creature): Float {
        if (c.isHerald || !herald.has(HeraldAbility.RUDELRUF)) return 1f
        val champ = champion ?: return 1f
        if (champ.state != CreatureState.AKTIV) return 1f
        return if (dist(c.x, c.y, champ.x, champ.y) < 6f) 1.1f else 1f
    }

    // =====================================================================
    // Abgeleitete Werte
    // =====================================================================

    fun walkable(i: Int): Boolean = tiles[i] == Tile.FLOOR || tiles[i] == Tile.GATE || tiles[i] == Tile.TREPPE || tiles[i] == Tile.BRUECKE
    fun walkable(x: Int, y: Int) = inside(x, y) && walkable(idx(x, y))

    fun roomTiles(type: RoomType): Int = room.count { it == type.ordinal }
    fun roomWorks(type: RoomType) = roomTiles(type) >= MIN_ROOM_TILES
    fun buildingCount(type: BuildingType) = building.count { it == type.ordinal }
    fun has(t: Tech) = t in techs

    // ---------- Fraktion ----------

    /** Die sieben Einheiten der eigenen Fraktion. */
    fun roster(): List<Body> = rosterOf(faction)

    /** Einheit freigeschaltet? Forschung und Gebäude müssen beide stimmen. */
    fun unitUnlocked(b: Body): Boolean = b.roster && b.faction == faction &&
        (b.requires == null || has(b.requires)) && (b.needsBuilding == null || buildingCount(b.needsBuilding) > 0)

    fun tierName(tier: Int): String = when (tier) {
        1 -> tr("Stufe 1 · von Anfang an", "Tier 1 · from the start")
        2 -> tr("Stufe 2 · Musterhalle", "Tier 2 · mustering hall")
        else -> tr("Stufe 3 · Belagerungswerk", "Tier 3 · siege works")
    }

    /**
     * Wählt die Fraktion für diesen Spielstand. Die Startkreaturen werden durch zwei Einheiten
     * der neuen Fraktion ersetzt; alles andere bleibt, wie es ist.
     */
    fun chooseFaction(f: Faction): String? {
        if (factionChosen) return tr("Die Fraktion steht bereits fest.", "The faction is already set.")
        faction = f
        factionChosen = true
        factionMeter = 0f
        val first = rosterOf(f).firstOrNull { it.tier == 1 } ?: rosterOf(f).first()
        broodBody = first
        creatures.clear()
        repeat(2) { spawnCreature(first) }
        // Der Vorbote überlebt die Fraktionswahl und steht danach wieder an der Halle.
        spawnChampion()
        applyBoonStats()
        log(tr("Die Fraktion steht: ${f.label}.", "The faction is chosen: ${f.label}."))
        cards.addLast(
            Card(
                tr("Fraktion gewählt: ${f.label}", "Faction chosen: ${f.label}"),
                f.motto + "\n\n" + f.systemInfo + "\n\n" +
                    (if (f == Faction.PFOTENREICH) tr("Etwa jeder zehnte besiegte Mensch wird adoptiert und kämpft an der Leine für dich.\n\n", "About every tenth defeated human is adopted and fights for you on a leash.\n\n") else "") +
                    (if (f == Faction.AEGYPTEN) tr("Bearbeitungsgebühr: Jeder besiegte Held bringt ${DEATH_FEE.toInt()} Gold extra.\n\n", "Processing fee: every defeated hero yields ${DEATH_FEE.toInt()} extra gold.\n\n") else "") +
                    (if (f == Faction.PFUETZLINGE) tr("Fällt ein Pfützling, geraten die anderen in der Nähe 6 s lang in Wut.\n\n", "When a Puddling falls, the others nearby fly into a rage for 6 s.\n\n") else "") +
                    tr("Nahrung: ${f.food} · Falle: ${factionTrapOf(f).label} · ${f.hand}", "Food: ${f.food} · trap: ${factionTrapOf(f).label} · ${f.hand}"),
                CardKind.GOOD, "⚑",
            ),
        )
        return null
    }

    /** Höchste gekaufte Verbesserungsstufe einer Einheit (0…3). */
    fun upgradeLevel(b: Body): Int = UnitUpgrades.level(unitUpgrades, b)

    fun upgradeUnlocked(u: UnitUpgrade): Boolean = when (u.stage) {
        1 -> unitUnlocked(u.body)
        2 -> unitUnlocked(u.body) && (u.body.requires?.let { has(it) } ?: has(Tech.FALLENBAU))
        else -> unitUnlocked(u.body) && has(Tech.WURZELBUND)
    }

    fun canBuyUpgrade(u: UnitUpgrade): Boolean =
        u.id !in unitUpgrades && upgradeUnlocked(u) && basalt >= u.basalt && gold >= u.gold && essence >= u.essence

    fun buyUpgrade(u: UnitUpgrade): String? {
        if (u.id in unitUpgrades) return tr("Diese Verbesserung gilt bereits.", "This upgrade is already in place.")
        if (!upgradeUnlocked(u)) return tr("Erst die Einheit freischalten (Forschung und Gebäude).", "Unlock the unit first (research and building).")
        if (basalt < u.basalt || gold < u.gold || essence < u.essence) return tr("Nicht genug Rohstoffe.", "Not enough resources.")
        basalt -= u.basalt; gold -= u.gold; essence -= u.essence
        unitUpgrades += u.id
        applyUnitUpgrades()
        log(tr("Verbessert: ${u.body.label} – ${u.label}", "Upgraded: ${u.body.label} – ${u.label}"))
        return null
    }

    /** Legt alle gekauften Verbesserungen auf die Kreaturen (auch nach Laden oder Schlüpfen). */
    fun applyUnitUpgrades() {
        val owned = unitUpgrades.mapNotNull { UnitUpgrades.byId(it) }.groupBy { it.body }
        for (c in creatures) {
            // Der Hauptheld hat eigene Werte; ihn kurz auf Grundwerte zu setzen, würde ihn heilen.
            if (c === champion) continue
            c.upHp = 1f; c.upDamage = 1f; c.upSpeed = 1f; c.upRange = 0f
            for (u in owned[c.body].orEmpty()) {
                c.upHp *= 1f + u.hp
                c.upDamage *= 1f + u.damage
                c.upSpeed *= 1f + u.speed
                c.upRange += u.rangeAdd
            }
            if (c.hp > c.maxHp) c.hp = c.maxHp
        }
        applyChampionStats()
    }

    /** Gesandtschaft steht: fremde Technologie ist kaufbar. */
    fun embassyBuilt() = buildingCount(BuildingType.GESANDTSCHAFT) > 0

    fun buyPact(p: ForeignPact): String? {
        if (!embassyBuilt()) return tr("Braucht eine Gesandtschaft.", "Needs an embassy.")
        if (p.faction == faction) return tr("Das ist deine eigene Technologie.", "That is your own technology.")
        if (p.key in pacts) return tr("Bereits gekauft.", "Already bought.")
        if (gold < p.gold) return tr("Braucht ${p.gold} Gold.", "Needs ${p.gold} gold.")
        if (essence < p.essence) return tr("Braucht ${p.essence} Essenz.", "Needs ${p.essence} essence.")
        gold -= p.gold; essence -= p.essence
        pacts += p.key
        log(tr("Gesandtschaft kauft: ${p.label}", "Embassy buys: ${p.label}"))
        return null
    }

    // ---------- Bekehrung ----------

    fun converterPulpit() = buildingCount(BuildingType.KANZEL) > 0
    fun converters() = creatures.count { it.body == Body.BEKEHRER }

    /** Wirbt an der Bekehrungskanzel einen Bekehrer an. */
    fun recruitConverter(): String? {
        if (!converterPulpit()) return tr("Braucht eine Bekehrungskanzel.", "Needs a conversion pulpit.")
        if (converters() >= Balance.MAX_CONVERTERS) return tr("Mehr als ${Balance.MAX_CONVERTERS} Bekehrer fasst die Kanzel nicht.", "The pulpit holds no more than ${Balance.MAX_CONVERTERS} converters.")
        if (essence < Balance.CONVERTER_ESSENCE) return tr("Braucht ${Balance.CONVERTER_ESSENCE.toInt()} Essenz.", "Needs ${Balance.CONVERTER_ESSENCE.toInt()} essence.")
        if (gold < Balance.CONVERTER_GOLD) return tr("Braucht ${Balance.CONVERTER_GOLD.toInt()} Gold.", "Needs ${Balance.CONVERTER_GOLD.toInt()} gold.")
        essence -= Balance.CONVERTER_ESSENCE
        gold -= Balance.CONVERTER_GOLD
        val c = spawnCreature(Body.BEKEHRER)
        c.x = heartX + 1.5f; c.y = heartY - 2.5f
        log(tr("Ein Bekehrer tritt an die Kanzel.", "A converter steps up to the pulpit."))
        cards.addLast(Card(
            tr("Bekehrer angeworben", "Converter Recruited"),
            tr("Er überredet Helden unter ${(Balance.CONVERT_PERCENT * 100).toInt()} % Leben: Sie wechseln die Seiten und kämpfen ab dann für die Höhle.",
                "He persuades heroes below ${(Balance.CONVERT_PERCENT * 100).toInt()} % health: they switch sides and fight for the cave from then on."),
            CardKind.GOOD, "🕯",
        ))
        return null
    }

    /** Bekehrer überreden geschwächte Helden, statt sie zu erschlagen. */
    internal fun updateConverters(dt: Float) {
        // Erst sammeln, dann bekehren: Das Bekehrungsergebnis ändert die Listen selbst.
        val jobs = mutableListOf<Pair<Creature, Hero>>()
        for (c in creatures.toList()) {
            if (c.body != Body.BEKEHRER || c.state != CreatureState.AKTIV) continue
            if (c.convertTimer > 0f) { c.convertTimer -= dt; continue }
            val target = heroes.filter {
                it.hp <= it.maxHp * Balance.CONVERT_PERCENT && dist(it.x, it.y, c.x, c.y) <= Balance.CONVERT_RANGE
            }.minByOrNull { it.hp } ?: continue
            c.convertTimer = Balance.CONVERT_COOLDOWN
            jobs += c to target
        }
        for ((by, hero) in jobs) if (heroinHeroes(hero)) convertHero(hero, by)
    }

    private fun heroinHeroes(h: Hero) = heroes.any { it === h }

    private fun convertHero(h: Hero, by: Creature) {
        heroes.removeAll { it === h }
        grudgeEnds(h, by)
        val body = roster().firstOrNull { it.stats.role == Role.FRONT } ?: Body.ROTZAHN
        val c = spawnCreature(body)
        c.x = h.x; c.y = h.y; c.hp = c.maxHp * 0.5f
        c.defected = true
        convertEvents++
        addDream(5f)
        gainXp(by, 30f)
        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFFF0A0.toInt(), 1.1f, 1.8f)
        effects += Effect(EffectKind.TEXT, h.x, h.y - 1f, 0f, 0f, 0xFFFFF0A0.toInt(), 2f, 0f, tr("Bekehrter ${h.type.label}!", "Converted ${h.type.label}!"))
        log(tr("Ein Bekehrer überredet ${h.type.label} – er dient jetzt der Höhle.", "A converter persuades ${h.type.label} – now serving the cave."))
        cards.addLast(Card(
            tr("Übergetreten: ${h.type.label}", "Defected: ${h.type.label}"),
            tr("Er schließt sich als ${body.label} an, mit halbem Leben. Die Lichtwacht hat keinen Toten zu beklagen – nur einen Verräter mehr.",
                "He joins as ${body.label} at half health. The Lightwatch has no corpse to mourn – only one traitor more."),
            CardKind.GOOD, "🕯",
        ))
    }

    // ---------- Spionage ----------

    /** Chance, dass ein Spion unentdeckt zurückkommt; jede Kanzel dient als Tarnung. */
    fun spyChance(): Float = (Balance.SPY_CHANCE + buildingCount(BuildingType.KANZEL) * 0.08f).coerceAtMost(0.9f)

    /** Was fehlt noch, damit ein Spion aufbrechen kann? null = bereit. */
    fun spyReady(): String? {
        if (!embassyBuilt()) return tr("Braucht eine Gesandtschaft.", "Needs an embassy.")
        if (spyCooldown > 0f) return tr("Der nächste Spion ist in ${spyCooldown.toInt()} s bereit.", "The next spy is ready in ${spyCooldown.toInt()} s.")
        if (gold < Balance.SPY_GOLD) return tr("Braucht ${Balance.SPY_GOLD} Gold.", "Needs ${Balance.SPY_GOLD} gold.")
        if (essence < Balance.SPY_ESSENCE) return tr("Braucht ${Balance.SPY_ESSENCE} Essenz.", "Needs ${Balance.SPY_ESSENCE} essence.")
        if (Tech.entries.all { it in techs || it.system != null && it.system == faction.systemKind }) return tr("Es gibt nichts mehr zu stehlen – du weißt bereits alles.", "There is nothing left to steal – you already know it all.")
        return null
    }

    /** Schickt einen Spion in eine fremde Fraktion; ohne Ziel sucht er sich eine aus. */
    fun sendSpy(target: Faction? = null): String? {
        spyReady()?.let { return it }
        val others = Faction.entries.filter { it != faction }
        val f = target?.takeIf { it != faction } ?: others[rng.nextInt(others.size)]
        gold -= Balance.SPY_GOLD
        essence -= Balance.SPY_ESSENCE
        spyCooldown = Balance.SPY_COOLDOWN
        spiesSent++
        if (rng.nextFloat() < spyChance()) { spySteals(f); return null }
        spyCaught()
        return null
    }

    /** Der Diebstahl selbst: eine noch unbekannte Technologie wandert in die eigene Werkstatt. */
    internal fun spySteals(f: Faction): Tech? {
        // Spione bringen das Wissen der fremden Fraktion heim – auch ihren eigenen Strang.
        val open = Tech.entries.filter { it !in techs && (it.system == null || it.system == f.systemKind) }
        if (open.isEmpty()) return null
        val t = open[rng.nextInt(open.size)]
        techs += t
        spyEvents++
        addRenown(1)
        log(tr("Spion aus ${f.label}: ${t.label} gestohlen.", "Spy from ${f.label}: ${t.label} stolen."))
        cards.addLast(Card(
            tr("Gestohlene Technologie: ${t.label}", "Stolen Technology: ${t.label}"),
            tr("Der Spion hat bei ${f.label} abgeschrieben: ${t.effect}. Es kostete keine Forschungspunkte.",
                "The spy copied from ${f.label}: ${t.effect}. It cost no research points."),
            CardKind.GOOD, "🗝",
        ))
        if (t == Tech.STOLLENBAU) cards.addLast(Card(tr("Siedlungsstufe Halle", "Settlement tier: Hall"), tr("Tempel und Fusionsaltar können jetzt gebaut werden.", "Temples and fusion altars can now be built."), CardKind.GOOD, "🏛"))
        if (t == Tech.WURZELBUND) cards.addLast(Card(tr("Siedlungsstufe Zitadelle", "Settlement tier: Citadel"), tr("Der Bund ist eine Zitadelle unter dem Berg.", "The Covenant is a citadel beneath the mountain."), CardKind.GOOD, "🏰"))
        checkVictory()
        return t
    }

    /** Der Spion wird gefasst: Gold und Essenz sind fort, die Höhle wird unruhiger. */
    internal fun spyCaught() {
        spyCaughtEvents++
        fear = (fear + 4f).coerceIn(0f, 100f)
        log(tr("Der Spion wurde gefasst. Die Gesandtschaft schweigt.", "The spy was caught. The embassy stays silent."))
        cards.addLast(Card(
            tr("Spion gefasst", "Spy Caught"),
            tr("Er kam nicht zurück. Das Gold ist fort, die Essenz auch – und die Höhle ist um vier Furcht unruhiger.",
                "He did not come back. The gold is gone, so is the essence – and the cave is four fear more restless."),
            CardKind.BAD, "🗝",
        ))
    }

    /** Unter Dach: Kreaturen auf Raumfeldern sind für Helden nicht erreichbar („Katze“). */
    fun sheltered(c: Creature): Boolean {
        if (c.state != CreatureState.AKTIV) return false
        return room[idx(c.x.toInt().coerceIn(0, W - 1), c.y.toInt().coerceIn(0, H - 1))] >= 0
    }

    /** Anzeigewert des Fraktionssystems: Stimmung (Bund), Glut (Asche) oder Stille (Grab). */
    val factionPower: Float get() = if (faction.systemKind == FactionSystem.MOOD) mood else factionMeter

    /** Wie viel Heilung Helden noch bekommen (Stille und gekaufte Grabschriften). */
    val heroHealFactor: Float get() =
        ((1f + mods.heroHeal) * (if (faction.systemKind == FactionSystem.SILENCE) 1f - factionMeter * 0.004f else 1f)).coerceAtLeast(0f)

    val settlementLevel: Int get() = when {
        has(Tech.WURZELBUND) -> 3
        has(Tech.STOLLENBAU) -> 2
        else -> 1
    }
    val settlementName: String get() = listOf(tr("Lager", "Camp"), tr("Halle", "Hall"), tr("Zitadelle", "Citadel"))[settlementLevel - 1]

    val storage: Float get() = Balance.BASE_STORAGE + Balance.STORAGE_PER_TREASURY_TILE * roomTiles(RoomType.SCHATZ) + guild.tier * Guild.VAULT_PER_TIER + skillValue(PlayerSkill.TRESOR)
    val essenceCap: Float get() = 200f + 5f * roomTiles(RoomType.TEMPEL)
    val followerCap: Int get() = max(5, 15 + roomTiles(RoomType.TEMPEL) + 3 * building.count { it >= 0 && BuildingType.entries[it].engine == null } + mods.followerCap)
    val maxAspects: Int get() = if (has(Tech.DRITTE_BINDUNG)) 3 else 2
    val binding: Int get() = 2 + (if (has(Tech.ZWEITE_BINDUNG)) 2 else 0) + (if (has(Tech.DRITTE_BINDUNG)) 2 else 0) +
        roomTiles(RoomType.TEMPEL) / 18 + relicBinding + mods.binding

    private var techModsKey = -1
    private var techModsCache = Mods()
    /** Die Summe aller erforschten Wirkungen (zwischengespeichert, bis neue Forschung dazukommt). */
    val techMods: Mods get() {
        if (techModsKey != techs.size) { techModsKey = techs.size; techModsCache = techs.fold(Mods()) { acc, t -> acc + t.mods } }
        return techModsCache
    }

    val mods: Mods get() = techMods + commandments.fold(Mods()) { acc, c -> acc + c.mods } +
        pacts.mapNotNull { Diplomacy.byKey(it) }.fold(Mods()) { acc, p -> acc + p.mods } +
        artifacts.fold(Mods()) { acc, a -> acc + a.mods } + herald.mods() +
        pets.fold(Mods()) { acc, p -> acc + p.mods } + skillMods
    fun hasBoon(b: Boon) = b in boons
    val heartMax: Float get() = Balance.HEART_HP + (if (hasBoon(Boon.STEINHERZ)) 150f else 0f) + skillValue(PlayerSkill.HERZWACHE)

    val rank: Rank get() = Rank.entries.last { renown >= it.renown }
    val nextRank: Rank? get() = Rank.entries.firstOrNull { it.renown > renown }
    val commandmentSlots: Int get() = rank.ordinal + 1
    val objective: Objective? get() = Objectives.list.getOrNull(objectiveIndex)

    val mood: Float get() {
        val m = 0.6f * devotion + 0.4f * fear - max(0f, fear - devotion - 30f) * 0.5f
        return m.coerceIn(0f, 100f)
    }
    val workMultiplier: Float get() = (0.4f + mood / 100f) * (1f + mods.work)
    val fanatic: Boolean get() = mood > 70f
    val moodLabel: String get() = when {
        mood < 30f -> tr("Unruhe", "Unrest")
        mood > 70f -> tr("Fanatisch", "Fanatical")
        else -> tr("Ruhig", "Calm")
    }

    /** Abend oder Nacht (für Licht und Musik, unabhängig von der Sprache). */
    val isNight: Boolean get() { val p = dayTime / Balance.DAY_SECONDS; return !waveActive && p >= Balance.WAVE_AT }
    val phaseName: String get() {
        if (waveActive) return tr("Abend – Angriff!", "Evening – attack!")
        val p = dayTime / Balance.DAY_SECONDS
        return when {
            p < 0.25f -> tr("Morgen", "Morning")
            p < Balance.WAVE_AT -> tr("Mittag", "Noon")
            p < 0.85f -> tr("Abend", "Evening")
            else -> tr("Nacht", "Night")
        }
    }
    private val waveTime: Float get() = Balance.DAY_SECONDS * (if (day == 1) 0.85f else Balance.WAVE_AT) + waveDelay
    val secondsToWave: Float get() =
        if (waveDoneToday || waveIndex >= waveCount) -1f
        else max(0f, waveTime - dayTime)

    // Produktionsraten pro Sekunde (auch für die Offline-Berechnung)
    fun foodRate() = roomYield(foodRoomOf(faction)) * 0.05f * workMultiplier * (1f + mods.food) * (if (hasBoon(Boon.PILZTRAUM)) 1.25f else 1f)
    fun essenceRate() = roomYield(RoomType.TEMPEL) * 0.012f * (if (has(Tech.KERZENWACHS)) 1.5f else 1f) * workMultiplier * (1f + mods.essence)
    fun goldRate() = followers * tithe.goldPerFollower * workMultiplier *
        (if (has(Tech.GESANGSKUNST)) 1.1f else 1f) * (if (fanatic) 1.2f else 1f) * (1f + mods.gold) *
        (if (hasBoon(Boon.GOLDREGEN)) 1.2f else 1f) * (1f + 0.08f * buildingCount(BuildingType.SCHREIBSTUBE))
    fun digSeconds() = Balance.DIG_SECONDS * (if (has(Tech.SPITZHACKE)) 0.75f else 1f) / max(0.2f, 1f + mods.dig) / (if (hasBoon(Boon.WUEHLER)) 1.3f else 1f)
    fun fusionEssence(aspects: Int) = Balance.ESSENCE_PER_ASPECT * aspects * (1f + mods.fusionCost)
    fun researchRate() = (0.1f + imps.size * 0.05f + roomTiles(RoomType.TEMPEL) * 0.02f +
        buildingCount(BuildingType.GESANDTSCHAFT) * 0.02f + buildingCount(BuildingType.SCHREIBSTUBE) * 0.03f) * (1f + mods.research) * (if (noMans.midrealm) 1.25f else 1f)
    fun foodUse() = followers * ration.foodPerFollower +
        creatures.filter { it.state != CreatureState.EXPEDITION }.sumOf { it.upkeepFood.toDouble() }.toFloat() +
        buildingCount(BuildingType.SCHENKE) * 0.05f * pour.food

    fun log(msg: String) {
        log.addFirst(msg)
        while (log.size > 6) log.removeLast()
    }

    // =====================================================================
    // Befehle der Darstellung
    // =====================================================================

    /**
     * Wege sind drei Felder breit: Eine Grabmarkierung erfasst das Feld und seine acht Nachbarn – so passt ein
     * volles Bataillon (3×3) hindurch. Gezogene Linien ergeben Gänge von drei Feldern Breite.
     */
    fun markPath(x: Int, y: Int, mark: Boolean) {
        val r = Balance.PATH_WIDTH / 2
        for (yy in y - r..y + r) for (xx in x - r..x + r) if (inside(xx, yy) && locked(xx, yy).let { it == null || noMansLand(xx, yy) }) setDigMark(xx, yy, mark)
    }

    fun setDigMark(x: Int, y: Int, mark: Boolean) {
        if (!own(x, y) && !noMansLand(x, y)) return
        val i = idx(x, y)
        // Eine bestückte Nische gräbt niemand aus Versehen weg: erst die Falle abreißen.
        if (tiles[i] == Tile.NISCHE && wallParts[i] > 0) return
        if (tiles[i].diggable) { digMark[i] = mark; nicheMark[i] = false }
    }

    /** Belegt ein Feld mit einer Raumart (null = Raum entfernen). Liefert eine Fehlermeldung oder null. */
    fun paintRoom(x: Int, y: Int, type: RoomType?): String? {
        if (!inside(x, y)) return null
        locked(x, y)?.let { return it }
        val i = idx(x, y)
        if (tiles[i] != Tile.FLOOR) return tr("Nur auf freigelegtem Boden.", "Only on cleared floor.")
        if (type == null) {
            if (room[i] >= 0) { room[i] = -1; mapVersion++ }
            return null
        }
        if (room[i] == type.ordinal) return null
        foreignSoil(x, y, type.faction, type.label)?.let { return it }
        if (type.needsHall && settlementLevel < 2) return tr("${type.label} braucht Siedlungsstufe Halle (Stollenbau).", "${type.label} needs settlement tier Hall (Tunnelling).")
        if (type.faction != null && type.faction !in ownedFactions()) return tr("${type.label} gehört zum ${type.faction.label}.", "${type.label} belongs to the ${type.faction.label}.")
        if (building[i] >= 0 || trap[i] >= 0) return tr("Hier steht schon etwas.", "Something is already here.")
        val cost = type.basaltPerTile * biomeAt(i).build * herald.buildMult
        if (basalt < cost || gold < type.goldPerTile) return tr("Nicht genug Basalt oder Gold.", "Not enough basalt or gold.")
        basalt -= cost
        gold -= type.goldPerTile
        room[i] = type.ordinal
        structureHp[i] = Balance.STRUCTURE_HP_ROOM
        roomEvents++
        // Wiederaufbau auf zerstörtem Grund bessert die Basis aus.
        if (structureLost[i]) { structureLost[i] = false; lostBuilding[i] = -1; lostRoom[i] = -1; repairBase(Balance.BASE_DAMAGE_ROOM) }
        mapVersion++
        return null
    }

    fun placeBuilding(x: Int, y: Int, type: BuildingType): String? {
        if (!inside(x, y)) return null
        locked(x, y)?.let { return it }
        type.faction?.let { if (it !in ownedFactions()) return tr("${type.label} gehört zum ${it.label}.", "${type.label} belongs to the ${it.label}.") }
        foreignSoil(x, y, type.faction, type.label)?.let { return it }
        val i = idx(x, y)
        if (type.overlay) return placeOverlay(x, y, type)
        if (type.needsWater && neighbors(x, y).none { (nx, ny) -> tiles[idx(nx, ny)] == Tile.WASSER })
            return tr("${type.label} muss direkt am tiefen Wasser stehen.", "${type.label} must stand right by deep water.")
        if (type == BuildingType.SOELDNERGILDE && buildingCount(type) > 0) return tr("Es gibt nur eine Söldnergilde.", "There is only one mercenary guild.")
        if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) return tr("Braucht ein freies Gangfeld.", "Needs a free corridor tile.")
        type.requires?.let { if (!has(it)) return tr("Braucht Forschung: ${it.label}.", "Needs research: ${it.label}.") }
        val cost = type.basalt * biomeAt(i).build * herald.buildMult
        if (basalt < cost || gold < type.gold) return tr("Nicht genug Basalt oder Gold.", "Not enough basalt or gold.")
        basalt -= cost; gold -= type.gold
        building[i] = type.ordinal
        engineLevel[i] = 0; wallParts[i] = 0
        structureHp[i] = structureMax(i)
        // Wiederaufbau auf zerstörtem Grund bessert die Basis aus.
        if (structureLost[i]) {
            // Zurück kommt höchstens, was hier verloren ging – sonst wäre ein billiger Zaun die beste Reparatur.
            val worth = BuildingType.entries.getOrNull(lostBuilding[i])?.baseWorth ?: Balance.BASE_DAMAGE_ROOM
            structureLost[i] = false; lostBuilding[i] = -1; lostRoom[i] = -1
            if (worth > 0f) {
                repairBase(worth)
                log(tr("${type.label} wieder aufgebaut: Basis +${worth.toInt()} Integrität.", "${type.label} rebuilt: base +${worth.toInt()} integrity."))
            }
        }
        mapVersion++
        buildEvents++
        log(tr("${type.label} errichtet.", "${type.label} built."))
        return null
    }

    /** Brücke (verwandelt Wasser) und Straße (liegt über Gang oder Brücke). */
    /** Brücken und Straßen werden wie alle Wege drei Felder breit gelegt: die Mitte zuerst, dann was ringsum passt. */
    private fun placeOverlay(x: Int, y: Int, type: BuildingType): String? {
        placeOverlayTile(x, y, type)?.let { return it }
        val r = Balance.PATH_WIDTH / 2
        repeat(2) {
            for (yy in y - r..y + r) for (xx in x - r..x + r) if ((xx != x || yy != y) && inside(xx, yy) && own(xx, yy)) placeOverlayTile(xx, yy, type)
        }
        return null
    }

    private fun placeOverlayTile(x: Int, y: Int, type: BuildingType): String? {
        val i = idx(x, y)
        val cost = type.basalt * herald.buildMult
        if (type == BuildingType.BRUECKE) {
            if (tiles[i] != Tile.WASSER) return tr("Eine Brücke gehört auf tiefes Wasser.", "A bridge belongs on deep water.")
            if (trap[i] >= 0) return tr("Hier lauert schon eine Wasserfalle.", "A water trap already lurks here.")
            if (neighbors(x, y).none { (nx, ny) -> walkable(nx, ny) }) return tr("Die Brücke braucht festen Boden oder eine Brücke daneben.", "The bridge needs solid ground or another bridge beside it.")
        } else {
            if (tiles[i] != Tile.FLOOR && tiles[i] != Tile.BRUECKE) return tr("Straßen gehören auf Gänge oder Brücken.", "Roads belong on corridors or bridges.")
            if (road[i]) return tr("Hier liegt schon eine Straße.", "There is already a road here.")
        }
        if (basalt < cost || gold < type.gold) return tr("Nicht genug Basalt oder Gold.", "Not enough basalt or gold.")
        basalt -= cost; gold -= type.gold
        if (type == BuildingType.BRUECKE) tiles[i] = Tile.BRUECKE else road[i] = true
        mapVersion++
        buildEvents++
        return null
    }

    /** Straßen: +20 % Tempo und +5 % Verteidigung für eigene Einheiten. */
    internal fun onRoad(x: Float, y: Float): Boolean = road[tileOf(x, y)]

    fun placeTrap(x: Int, y: Int, type: TrapType): String? {
        if (!inside(x, y)) return null
        locked(x, y)?.let { return it }
        val i = idx(x, y)
        type.faction?.let { if (it !in ownedFactions()) return tr("${type.label} gehört zum ${it.label}.", "${type.label} belongs to the ${it.label}.") }
        foreignSoil(x, y, type.faction, type.label)?.let { return it }
        if (!has(type.requires)) return tr("Braucht Forschung: ${type.requires.label}.", "Needs research: ${type.requires.label}.")
        if (!roomWorks(RoomType.WERKSTATT)) return tr("Braucht eine Werkstatt (mind. $MIN_ROOM_TILES Felder).", "Needs a workshop (at least $MIN_ROOM_TILES tiles).")
        if (type.water) { if (tiles[i] != Tile.WASSER || trap[i] >= 0) return tr("Diese Falle gehört in tiefes Wasser.", "This trap belongs in deep water.") }
        else if (tiles[i] != Tile.FLOOR || room[i] >= 0 || building[i] >= 0 || trap[i] >= 0) return tr("Braucht ein freies Gangfeld.", "Needs a free corridor tile.")
        if (type.grand != null && grandCount() >= GrandTraps.MAX) return tr("Mehr als ${GrandTraps.MAX} Großfallen behalten selbst Wichtel nicht im Blick.", "Not even imps can keep track of more than ${GrandTraps.MAX} grand traps.")
        if (basalt < type.basalt) return tr("Nicht genug Basalt.", "Not enough basalt.")
        basalt -= type.basalt
        trap[i] = type.ordinal
        trapUses[i] = if (type.grand != null) 1 - GrandTraps.STAGES else type.uses
        mapVersion++
        trapEvents++
        return null
    }

    /** Fraktionen, die dir gehören. Später kommen eroberte dazu; jetzt ist es die eigene. */
    fun ownedFactions(): List<Faction> =
        (listOf(faction) + npcs.filter { it.state == Npc.State.ANNEXED }.map { it.faction }).distinct()

    fun demolish(x: Int, y: Int) {
        if (!own(x, y)) return
        val i = idx(x, y)
        if (building[i] >= 0 || trap[i] >= 0 || room[i] >= 0) mapVersion++
        // Erst das Haus, dann die Straße darunter.
        if (building[i] < 0 && trap[i] < 0 && room[i] < 0 && road[i]) { road[i] = false; mapVersion++ }
        if (wallParts[i] > 0) { wallParts[i] = 0; mapVersion++ }
        building[i] = -1; trap[i] = -1; room[i] = -1; fillMark[i] = false
    }

    fun summonImp(): String? {
        if (imps.size >= Balance.MAX_IMPS) return tr("Mehr Wichtel passen nicht in den Berg.", "No more imps fit in the mountain.")
        if (gold < Balance.IMP_COST_GOLD) return tr("Ein Wichtel kostet ${Balance.IMP_COST_GOLD.toInt()} Gold.", "An imp costs ${Balance.IMP_COST_GOLD.toInt()} gold.")
        gold -= Balance.IMP_COST_GOLD
        imps += Imp(heartX + 0.5f, heartY - 1.5f)
        log(tr("Ein Grubenwichtel schließt sich an.", "A pit imp joins up."))
        return null
    }

    fun encourage(): String? {
        if (encourageCooldown > 0) return tr("Die Wichtel brauchen eine Pause (${encourageCooldown.toInt()} s).", "The imps need a break (${encourageCooldown.toInt()} s).")
        encourageTimer = 30f; encourageCooldown = 90f
        devotion = (devotion - 5f).coerceAtLeast(0f)
        log(tr("„Tiefer!“ – „Und weiter!“ Die Wichtel arbeiten schneller.", "“Deeper!” – “Onward!” The imps work faster."))
        return null
    }

    /** Gehört diese Forschung zum Baum dieser Partie (eigener Strang oder der einer übernommenen Fraktion)? */
    fun techAvailable(t: Tech): Boolean = t.system == null || ownedFactions().any { it.systemKind == t.system }

    /** Wie viele Wellen geschlagen sein müssen, damit die Ära [tier] aufgeht (Siegel der Tiefe). */
    fun sealWaves(tier: Int): Int = if (tier <= 3) 0 else kotlin.math.ceil(waveCount * Tech.sealShare(tier)).toInt().coerceAtLeast(tier - 2)
    fun eraOpen(tier: Int): Boolean = waveIndex >= sealWaves(tier)

    /** Warum [t] noch nicht geht – oder null. */
    fun techLock(t: Tech): String? = when {
        t in techs -> null
        !techAvailable(t) -> tr("Gehört zum Strang einer anderen Fraktion.", "Belongs to another faction's strand.")
        !eraOpen(t.tier) -> tr("Siegel der Ära ${t.era}: erst nach ${sealWaves(t.tier)} geschlagenen Wellen (jetzt $waveIndex).", "Seal of the ${t.era} era: only after ${sealWaves(t.tier)} waves beaten (now $waveIndex).")
        t.requires != null && !has(t.requires) -> tr("Braucht zuerst: ${t.requires.label}", "Needs first: ${t.requires.label}")
        t.requires2 != null && !has(t.requires2) -> tr("Braucht auch: ${t.requires2.label}", "Also needs: ${t.requires2.label}")
        else -> null
    }

    fun canResearch(t: Tech) = t !in techs && techLock(t) == null
    fun researchCost(t: Tech): Int =
        if (t == Tech.STOLLENBAU && roomTiles(RoomType.FARM) >= 27) t.cost / 2 else t.cost

    fun learn(t: Tech): String? {
        if (!canResearch(t)) return techLock(t) ?: tr("Voraussetzung fehlt.", "Prerequisite missing.")
        val cost = researchCost(t)
        if (research < cost) return tr("Zu wenig Forschungspunkte.", "Not enough research points.")
        research -= cost
        techs += t
        addRenown(1)
        log(tr("Erforscht: ${t.label}", "Researched: ${t.label}"))
        checkVictory()
        if (t == Tech.STOLLENBAU) cards.addLast(Card(tr("Siedlungsstufe Halle", "Settlement tier: Hall"), tr("Tempel und Fusionsaltar können jetzt gebaut werden.", "Temples and fusion altars can now be built."), CardKind.GOOD, "🏛"))
        if (t == Tech.WURZELBUND) cards.addLast(Card(tr("Siedlungsstufe Zitadelle", "Settlement tier: Citadel"), tr("Der Bund ist eine Zitadelle unter dem Berg.", "The Covenant is a citadel beneath the mountain."), CardKind.GOOD, "🏰"))
        return null
    }

    fun fusionPreview(c: Creature, add: List<Aspect>): Pair<Int, Float> {
        val inst = c.instability + add.sumOf { it.instability }
        val over = inst - binding
        val chance = if (over > 0) min(0.9f, 0.3f * over) else 0f
        return inst to chance
    }

    fun startFusion(c: Creature, add: List<Aspect>): String? {
        if (add.isEmpty()) return tr("Kein Aspekt gewählt.", "No aspect chosen.")
        if (!roomWorks(RoomType.ALTAR)) return tr("Braucht einen Fusionsaltar (mind. $MIN_ROOM_TILES Felder).", "Needs a fusion altar (at least $MIN_ROOM_TILES tiles).")
        if (!c.available) return tr("Die Kreatur ist nicht verfügbar.", "The creature is not available.")
        if (waveActive) return tr("Nicht während eines Angriffs.", "Not during an attack.")
        if (c.aspects.size + add.size > maxAspects) return tr("Höchstens $maxAspects Aspekte.", "At most $maxAspects aspects.")
        val slots = (c.aspects + add).map { it.slot }
        if (slots.size != slots.toSet().size) return tr("Nur ein Aspekt pro Slot.", "Only one aspect per slot.")
        add.forEach { if (!has(it.requires)) return tr("${it.label} braucht ${it.requires.label}.", "${it.label} needs ${it.requires.label}.") }
        if (c.aspects.size + add.size >= 3 && devotion < 50f) return tr("Eine so mächtige Kreatur verlangt mindestens 50 Hingabe.", "Such a mighty creature demands at least 50 devotion.")
        val cost = fusionEssence(add.size)
        if (essence < cost) return tr("Braucht ${cost.toInt()} Essenz.", "Needs ${cost.toInt()} essence.")
        essence -= cost
        val speedUp = (roomTiles(RoomType.ALTAR) / MIN_ROOM_TILES.toFloat()).coerceIn(1f, 2f)
        c.state = CreatureState.FUSION
        c.timer = Balance.FUSION_SECONDS_PER_ASPECT * add.size / speedUp
        c.pendingAspects = add
        log(tr("Fusion begonnen: ${c.body.label}", "Fusion started: ${c.body.label}"))
        return null
    }

    /**
     * Verschmilzt zwei Einheiten zu einer: Der zweite Körper verschwindet, sein Name, sein Leben
     * und sein Schaden gehen an die erste Kreatur über (z. B. Rotzahn + Grabwächter).
     */
    fun combineUnits(a: Creature, b: Creature): String? {
        if (a === b) return tr("Eine Einheit kann sich nicht mit sich selbst verschmelzen.", "A unit cannot fuse with itself.")
        if (!roomWorks(RoomType.ALTAR)) return tr("Braucht einen Fusionsaltar (mind. $MIN_ROOM_TILES Felder).", "Needs a fusion altar (at least $MIN_ROOM_TILES tiles).")
        if (!a.available || !b.available) return tr("Beide Einheiten müssen bereit sein.", "Both units must be ready.")
        if (waveActive) return tr("Nicht während eines Angriffs.", "Not during an attack.")
        if (a.isHerald || b.isHerald) return tr("Der Vorbote verschmilzt nicht.", "The herald does not fuse.")
        if (a.hybrid != null || b.hybrid != null) return tr("Eine Verschmelzung lässt sich nicht erneut verschmelzen.", "A fusion cannot be fused again.")
        val cost = 25f
        if (essence < cost) return tr("Braucht ${cost.toInt()} Essenz.", "Needs ${cost.toInt()} essence.")
        essence -= cost
        val hp = (a.maxHp + b.maxHp) * 0.6f
        val dmg = max(a.attack, b.attack) * 1.25f
        a.hybridHp = hp / a.maxHp
        a.hybridDamage = dmg / a.attack
        a.hybrid = b.body
        a.hp = a.maxHp
        returnGear(b)
        creatures.remove(b)
        fuseEvents++
        log(tr("Verschmolzen: ${a.name}", "Combined: ${a.name}"))
        cards.addLast(Card(
            tr("Verschmelzung gelungen", "Fusion Complete"),
            tr("${b.body.label} und ${a.body.label} sind jetzt ${a.name}: Leben ${a.maxHp.toInt()}, Angriff ${a.attack.toInt()}.",
                "${b.body.label} and ${a.body.label} are now ${a.name}: health ${a.maxHp.toInt()}, attack ${a.attack.toInt()}."),
            CardKind.GOOD, "🧬",
        ))
        return null
    }

    // ---------- Sagenhafte Wesen ----------

    /** Was fehlt noch für das Ritual? null = alles bereit. */
    fun legendReady(l: Legend): String? {
        if (!roomWorks(RoomType.ALTAR)) return tr("Braucht einen Fusionsaltar (mind. $MIN_ROOM_TILES Felder).", "Needs a fusion altar (at least $MIN_ROOM_TILES tiles).")
        if (herald.level < l.heraldLevel) return tr("Der Vorbote muss Stufe ${l.heraldLevel} erreicht haben.", "The herald must reach level ${l.heraldLevel}.")
        if (creatures.any { it.body == l.body && it.state != CreatureState.VERWUNDET }) return tr("${l.label} weilt bereits in der Halle.", "${l.label} already dwells in the hall.")
        if (essence < l.essence) return tr("Braucht ${l.essence.toInt()} Essenz.", "Needs ${l.essence.toInt()} essence.")
        if (gold < l.gold) return tr("Braucht ${l.gold.toInt()} Gold.", "Needs ${l.gold.toInt()} gold.")
        return null
    }

    /**
     * Opfert eine verschmolzene Einheit am Fusionsaltar und weckt dafür ein sagenhaftes Wesen.
     * Es erscheint dort, wo das Opfer stand, und kämpft von da an für die Höhle.
     */
    fun bindLegend(l: Legend, sacrifice: Creature): String? {
        legendReady(l)?.let { return it }
        if (sacrifice.hybrid == null) return tr("Nur eine verschmolzene Einheit kann geopfert werden.", "Only a fused unit can be offered.")
        if (!sacrifice.available || sacrifice.isHerald) return tr("Diese Einheit ist nicht bereit.", "This unit is not ready.")
        essence -= l.essence
        gold -= l.gold
        val offered = sacrifice.displayLabel
        val sx = sacrifice.x; val sy = sacrifice.y
        returnGear(sacrifice)
        creatures.remove(sacrifice)
        val c = spawnCreature(l.body)
        c.x = sx; c.y = sy; c.hp = c.maxHp
        legendEvents++
        effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFFD040.toInt(), 1.4f, 2.2f)
        effects += Effect(EffectKind.TEXT, c.x, c.y - 1.4f, 0f, 0f, 0xFFFFD040.toInt(), 2.4f, 0f, tr("${l.label} erwacht!", "${l.label} awakens!"))
        log(tr("Ein sagenhaftes Wesen erwacht: ${l.label}.", "A legendary being awakens: ${l.label}."))
        cards.addLast(Card(
            tr("${l.label} erwacht", "${l.label} Awakens"),
            tr("$offered wurde am Altar zu Asche, und ${l.label} steht dafür in der Halle. ${l.info}",
                "$offered turned to ash at the altar, and ${l.label} stands in the hall instead. ${l.info}"),
            CardKind.GOOD, l.icon,
        ))
        return null
    }

    fun startExpedition(target: ExpeditionTarget, stance: Stance, team: List<Creature>, nowMs: Long): String? {
        if (team.isEmpty() || team.size > 3) return tr("Eine Zelle besteht aus 1 bis 3 Kreaturen.", "A cell consists of 1 to 3 creatures.")
        if (team.any { !it.available }) return tr("Nicht alle Kreaturen sind verfügbar.", "Not all creatures are available.")
        if (expeditions.any { it.target == target }) return tr("Dort ist schon eine Zelle unterwegs.", "A cell is already on its way there.")
        val hours = target.hours * 3600L * 1000L
        val duration = if (testExpeditions) hours / 120 else hours
        expeditions += Expedition(target, stance, team.map { it.id }, nowMs, duration, rng.nextLong())
        team.forEach { it.state = CreatureState.EXPEDITION }
        expeditionsSent++
        log(tr("Eine Zelle bricht nach ${target.label} auf.", "A cell sets out for ${target.label}."))
        return null
    }

    fun expeditionChance(target: ExpeditionTarget, stance: Stance, power: Int) =
        (target.baseChance + stance.chance + 0.03f * power + mods.expedition).coerceIn(0.05f, 0.95f)

    // ---------- Gebote ----------

    fun proclaim(c: Commandment): String? {
        if (c in commandments) return tr("Dieses Gebot gilt bereits.", "This commandment is already in force.")
        if (commandments.size >= commandmentSlots) return tr("Alle Plätze belegt. Steige im Rang auf oder widerrufe ein Gebot.", "All slots taken. Rise in rank or revoke a commandment.")
        if (commandmentDay == day && commandments.isNotEmpty()) return tr("Die Gemeinde verträgt nur ein neues Gebot pro Tag.", "The flock can only bear one new commandment per day.")
        if (essence < 10f) return tr("Eine Verkündung kostet 10 Essenz.", "A proclamation costs 10 essence.")
        essence -= 10f
        commandments += c
        commandmentDay = day
        log(tr("Neues Gebot: „${c.label}“", "New commandment: “${c.label}”"))
        return null
    }

    fun revoke(c: Commandment) {
        if (commandments.remove(c)) { devotion = (devotion - 3f).coerceAtLeast(0f); log(tr("Gebot widerrufen: „${c.label}“", "Commandment revoked: “${c.label}”")) }
    }

    internal fun gainRenown(n: Int) = addRenown(n)

    private fun addRenown(n: Int) {
        val before = rank
        renown += n
        if (rank != before) cards.addLast(
            Card(tr("Neuer Rang: ${rank.label}", "New rank: ${rank.label}"), tr("Der Bund spricht von dir mit mehr Ehrfurcht. Ein weiterer Platz für ein Gebot ist frei.", "The Covenant speaks of you with more awe. Another commandment slot is free."), CardKind.GOOD, "⭐"),
        )
    }

    // ---------- Hand des Bundes ----------

    /** Nimmt die Kreatur oder den Wichtel unter dem Finger auf. */
    fun pickUp(x: Float, y: Float): Boolean {
        if (heldCreature != null || heldImp != null) return false
        val c = creatures.filter { it.fighting }.minByOrNull { dist(it.x, it.y, x, y) }
        val i = imps.minByOrNull { dist(it.x, it.y, x, y) }
        val dc = c?.let { dist(it.x, it.y, x, y) } ?: 99f
        val di = i?.let { dist(it.x, it.y, x, y) } ?: 99f
        if (dc < 0.8f && dc <= di) {
            c!!.held = true; c.path = emptyList(); heldCreature = c; heldFromX = c.x; heldFromY = c.y
            return true
        }
        if (di < 0.7f) {
            i!!.held = true; i.path = emptyList(); i.task = -1; i.work = 0f; heldImp = i; heldFromX = i.x; heldFromY = i.y
            return true
        }
        return false
    }

    /** Setzt das Gehaltene ab. Auf Fels oder außerhalb kehrt es an seinen Platz zurück. */
    fun drop(x: Float, y: Float): Boolean {
        val tx = x.toInt(); val ty = y.toInt()
        val ok = walkable(tx, ty) && own(tx, ty)
        val px = if (ok) tx + 0.5f else heldFromX
        val py = if (ok) ty + 0.5f else heldFromY
        heldCreature?.let { c ->
            c.x = px; c.y = py; c.held = false; c.repath = 0f
            if (ok) {
                handUses++
                // Aufprall: Helden in der Nähe taumeln kurz
                heroes.filter { dist(it.x, it.y, px, py) < 1.3f }.forEach { it.stun = 1.2f }
                effects += Effect(EffectKind.IMPACT, px, py, 0f, 0f, 0xFFB090FF.toInt(), 0.5f, 1.2f)
            }
        }
        heldImp?.let { i -> i.x = px; i.y = py; i.held = false; if (ok) handUses++ }
        heldCreature = null; heldImp = null
        return ok
    }

    /** Antreiben: Ein Klaps macht Beine – kostet aber Stimmung. */
    fun prod(x: Float, y: Float): String? {
        val c = creatures.filter { it.fighting }.minByOrNull { dist(it.x, it.y, x, y) }?.takeIf { dist(it.x, it.y, x, y) < 0.8f }
        val i = imps.minByOrNull { dist(it.x, it.y, x, y) }?.takeIf { dist(it.x, it.y, x, y) < 0.7f }
        val dc = c?.let { dist(it.x, it.y, x, y) } ?: 99f
        val di = i?.let { dist(it.x, it.y, x, y) } ?: 99f
        val target: Any = (if (dc <= di) c else i) ?: return null
        val cd = if (target is Creature) target.prodCooldown else (target as Imp).prodCooldown
        if (cd > 0f) return tr("Noch nicht wieder – sonst wird die Gemeinde unruhig.", "Not again yet – the flock would grow restless.")
        if (!mods.freeHand) { devotion = (devotion - 1.5f).coerceAtLeast(0f); fear = (fear + 1f).coerceAtMost(100f) }
        val (ex, ey) = if (target is Creature) {
            target.frenzy = 10f; target.prodCooldown = 4f; target.x to target.y
        } else {
            target as Imp; target.boost = 15f; target.prodCooldown = 4f; target.x to target.y
        }
        effects += Effect(EffectKind.SLAP, ex, ey, 0f, 0f, 0xFFFFD040.toInt(), 0.45f, 0.6f)
        // Eigene Hand je Fraktion: Brandhand entzündet, Grabriff lässt erstarren.
        when (faction.handStyle) {
            HandStyle.BRAND -> heroes.filter { dist(it.x, it.y, ex, ey) < 1.9f }.forEach {
                it.burn = max(it.burn, 2.5f); it.burnTick = min(it.burnTick, 0.2f)
                effects += Effect(EffectKind.SPELL, it.x, it.y, 0f, 0f, 0xFFFF7A20.toInt(), 0.4f, 0.6f)
            }
            HandStyle.GRIP -> heroes.filter { dist(it.x, it.y, ex, ey) < 1.9f }.forEach {
                it.stun = max(it.stun, 0.9f)
                effects += Effect(EffectKind.SPELL, it.x, it.y, 0f, 0f, 0xFFB0C0E0.toInt(), 0.4f, 0.6f)
            }
            HandStyle.CARRY -> {}
        }
        handUses++
        return null
    }

    fun tradeBasalt(): String? {
        if (waveIndex < 3) return tr("Die Eisenzunft handelt erst ab Welle 3.", "The Iron Guild only trades from wave 3 on.")
        if (basalt < 100f) return tr("Braucht 100 Basalt.", "Needs 100 basalt.")
        basalt -= 100f; gold = min(storage, gold + 60f)
        log(tr("Die Eisenzunft kauft 100 Basalt für 60 Gold.", "The Iron Guild buys 100 basalt for 60 gold."))
        return null
    }

    fun tradeDelay(): String? {
        if (waveIndex < 3) return tr("Die Eisenzunft handelt erst ab Welle 3.", "The Iron Guild only trades from wave 3 on.")
        if (tradeUsedToday || waveDoneToday) return tr("Heute nicht mehr möglich.", "Not possible again today.")
        if (gold < 150f) return tr("Braucht 150 Gold.", "Needs 150 gold.")
        gold -= 150f; waveDelay += 60f; tradeUsedToday = true
        log(tr("Die Zwerge halten die Lichtwacht eine Minute auf.", "The dwarves hold off the Lightwatch for a minute."))
        return null
    }

    fun consecrateRelic(): String? {
        if (relics <= 0) return tr("Keine Relikte.", "No relics.")
        if (relicBinding >= 3) return tr("Mehr Bindung können Relikte nicht geben.", "Relics can't give more binding.")
        relics--; relicBinding++
        log(tr("Ein Relikt wird geweiht: Bindung +1.", "A relic is consecrated: binding +1."))
        return null
    }

    // =====================================================================
    // Markthalle
    // =====================================================================

    /** Die Markthalle öffnet nach der ersten abgewehrten Welle. */
    val marketOpen: Boolean get() = waveIndex >= Market.UNLOCK_WAVE

    /** Was fehlt, um zu handeln? null = offen. */
    fun marketLockedMessage(): String? = if (marketOpen) null else
        tr("Die Markthalle öffnet, sobald die erste Welle geschlagen ist (${waveIndex}/${Market.UNLOCK_WAVE}).",
            "The trade hall opens once the first wave is beaten (${waveIndex}/${Market.UNLOCK_WAVE}).")

    /**
     * Hängt Brett und Post des Tages aus – auch nach dem Laden eines Spielstands, dessen
     * Markttag hinter dem Spieltag liegt. Laufende Gesuche werden dabei mit verarbeitet.
     */
    fun ensureMarket() {
        if (marketOpen && marketDay < day) marketNewDay()
    }

    private fun rollMarket() {
        marketListings.clear()
        marketMood = (0.88f + rng.nextFloat() * 0.26f)
        marketMood = (marketMood * 100).roundToInt() / 100f
        val missing = Artifact.entries.filter { it !in artifacts }.shuffled(rng)
        for (a in missing.take(Market.BOARD_ARTIFACTS)) {
            marketListings += MarketListing(a, null, Market.seller(rng), Market.asking(a, marketMood, rng), day)
        }
        repeat(Market.BOARD_HEROES) {
            randomBody()?.let { b ->
                marketListings += MarketListing(null, b, Market.seller(rng), Market.askingHero(b, marketMood, rng), day)
            }
        }
    }

    /** Irgendein Kämpfer einer fremden Fraktion – für Brett und Post. */
    private fun randomBody(): Body? {
        val f = Faction.entries[rng.nextInt(Faction.entries.size)]
        val pool = rosterOf(f)
        return if (pool.isEmpty()) null else pool[rng.nextInt(pool.size)]
    }

    private fun rollMail() {
        marketOffers.removeAll { it.day < day }
        var guard = 0
        while (marketOffers.size < Market.MAX_MAIL && guard++ < Market.MAX_MAIL * 3) {
            val owned = artifacts.toList()
            if (owned.isNotEmpty() && rng.nextFloat() < 0.55f) {
                // Ein Sammler bietet Gold für ein Artefakt, das du besitzt.
                val a = owned[rng.nextInt(owned.size)]
                val price = Market.round5(Market.value(a, marketMood) * (0.65f + rng.nextFloat() * 0.5f))
                marketOffers += MarketOffer(a, null, Market.seller(rng), price, true, day + Market.OFFER_DAYS)
            } else {
                // Ein fremder Kult bietet einen Söldner an.
                val b = randomBody() ?: continue
                val price = Market.round5(Market.heroValue(b, marketMood) * (0.9f + rng.nextFloat() * 0.35f))
                marketOffers += MarketOffer(null, b, Market.seller(rng), price, false, day + Market.OFFER_DAYS)
            }
        }
    }

    /** Kauft ein Angebot vom Brett: ein Artefakt oder einen Söldner. */
    fun buyListing(l: MarketListing): String? {
        marketLockedMessage()?.let { return it }
        if (l !in marketListings) return tr("Das Angebot ist nicht mehr da.", "That offer is gone.")
        val price = haggled(l.price)
        if (gold < price) return tr("Dafür fehlt Gold: ${price.toInt()} Gold.", "Not enough gold: ${price.toInt()} gold.")
        gold -= price
        marketListings -= l
        val a = l.artifact
        val b = l.body
        if (a != null) {
            artifacts += a
            artifactsBought++
            log(tr("Kleinod erworben: ${a.label} (${a.effect}).", "Curio acquired: ${a.label} (${a.effect})."))
            cards.addLast(Card(
                tr("Kleinod: ${a.label}", "Curio: ${a.label}"),
                tr("${a.info}\n\nEs wirkt dauerhaft: ${a.effect}.", "${a.info}\n\nIt works permanently: ${a.effect}."),
                CardKind.GOOD, "🏺",
            ))
        } else if (b != null) {
            spawnCreature(b)
            mercenariesBought++
            log(tr("Söldner angeworben: ${b.label} aus ${b.faction.label}.", "Mercenary hired: ${b.label} of ${b.faction.label}."))
            cards.addLast(Card(
                tr("Söldner: ${b.label}", "Mercenary: ${b.label}"),
                tr("${l.seller} hat ihn verkauft. Er dient jetzt dem Bund – und isst wie alle anderen.",
                    "${l.seller} sold him. He serves the Covenant now – and eats like everyone else."),
                CardKind.GOOD, "🛡",
            ))
        }
        return null
    }

    /** Verkauft ein Artefakt sofort zum Marktpreis – der Vorteil ist damit fort. */
    fun sellArtifact(a: Artifact): String? {
        marketLockedMessage()?.let { return it }
        if (a !in artifacts) return tr("Dieses Kleinod liegt nicht im Berg.", "That curio is not in the mountain.")
        val price = Market.round5(Market.value(a, marketMood) * Market.INSTANT_SELL)
        artifacts -= a
        gold += price
        artifactsSold++
        log(tr("${a.label} für ${price.toInt()} Gold verkauft.", "${a.label} sold for ${price.toInt()} gold."))
        return null
    }

    /** Preis eines Gesuchs bei gegebenem Aufschlag (1 = Marktwert). */
    fun orderPrice(a: Artifact, markup: Float): Float = Market.round5(Market.value(a, marketMood) * markup)

    /** Sucht ein Artefakt zu einem eigenen Preis; das Gold wird sofort hinterlegt. */
    fun placeOrder(a: Artifact, markup: Float): String? {
        marketLockedMessage()?.let { return it }
        if (a in artifacts) return tr("Du besitzt ${a.label} schon.", "You already own ${a.label}.")
        if (marketOrders.any { it.artifact == a }) return tr("Für ${a.label} läuft schon ein Gesuch.", "An order for ${a.label} is already running.")
        if (marketOrders.size >= Market.MAX_ORDERS) return tr("Höchstens ${Market.MAX_ORDERS} Gesuche gleichzeitig.", "At most ${Market.MAX_ORDERS} orders at once.")
        val price = orderPrice(a, markup)
        if (gold < price) return tr("Das Gesuch kostet ${price.toInt()} Gold – so viel ist nicht da.", "The order costs ${price.toInt()} gold – not that much in the vault.")
        gold -= price
        marketOrders += MarketOrder(a, price, Market.ORDER_DAYS)
        log(tr("Gesuch aufgegeben: ${a.label} für ${price.toInt()} Gold.", "Order placed: ${a.label} for ${price.toInt()} gold."))
        return null
    }

    fun cancelOrder(o: MarketOrder) {
        if (marketOrders.remove(o)) {
            gold += o.price
            log(tr("Gesuch zurückgezogen: ${o.artifact.label}, ${o.price.toInt()} Gold zurück.", "Order withdrawn: ${o.artifact.label}, ${o.price.toInt()} gold returned."))
        }
    }

    /** Nimmt ein Angebot aus der Post an: Gold gegen Artefakt oder Söldner. */
    fun acceptOffer(o: MarketOffer): String? {
        if (o !in marketOffers) return tr("Das Angebot ist nicht mehr da.", "That offer is gone.")
        if (o.bid) {
            val a = o.artifact ?: return tr("Das Angebot ist ungültig.", "That offer is invalid.")
            if (a !in artifacts) {
                marketOffers -= o
                return tr("${a.label} liegt nicht mehr im Berg.", "${a.label} is no longer in the mountain.")
            }
            artifacts -= a
            gold += o.price
            artifactsSold++
            marketOffers -= o
            log(tr("${o.who} kauft ${a.label} für ${o.price.toInt()} Gold.", "${o.who} buys ${a.label} for ${o.price.toInt()} gold."))
            return null
        }
        if (gold < o.price) return tr("Dafür fehlt Gold: ${o.price.toInt()} Gold.", "Not enough gold: ${o.price.toInt()} gold.")
        gold -= o.price
        marketOffers -= o
        o.body?.let { b ->
            spawnCreature(b)
            mercenariesBought++
            log(tr("${o.who} liefert ${b.label}.", "${o.who} delivers ${b.label}."))
        }
        o.artifact?.let { a ->
            artifacts += a
            artifactsBought++
            log(tr("${o.who} liefert ${a.label}.", "${o.who} delivers ${a.label}."))
        }
        return null
    }

    fun declineOffer(o: MarketOffer) {
        marketOffers -= o
    }

    /** Jeden Tag: Gesuche prüfen, Brett und Post neu füllen. */
    internal fun marketNewDay() {
        if (!marketOpen) return
        marketDay = day
        fillOrders()
        rollMarket()
        rollMail()
    }

    private fun fillOrders() {
        for (o in marketOrders.toList()) {
            if (o.artifact in artifacts) { gold += o.price; marketOrders -= o; continue }
            val value = Market.value(o.artifact, marketMood)
            val ratio = if (value <= 0f) 0f else o.price / value
            val chance = when {
                ratio >= 1.15f -> 0.95f
                ratio >= 1f -> 0.75f
                ratio >= 0.9f -> 0.5f
                ratio >= 0.75f -> 0.25f
                else -> 0.06f
            }
            if (rng.nextFloat() < chance) {
                artifacts += o.artifact
                artifactsBought++
                marketOrders -= o
                log(tr("Gesuch erfüllt: ${o.artifact.label}.", "Order filled: ${o.artifact.label}."))
                cards.addLast(Card(
                    tr("Gesuch erfüllt: ${o.artifact.label}", "Order filled: ${o.artifact.label}"),
                    tr("Ein Sammler hat geliefert. ${o.artifact.info}\n\nEs wirkt jetzt: ${o.artifact.effect}.",
                        "A collector delivered. ${o.artifact.info}\n\nIt now works: ${o.artifact.effect}."),
                    CardKind.GOOD, "🏺",
                ))
            } else {
                o.daysLeft--
                if (o.daysLeft <= 0) {
                    gold += o.price
                    marketOrders -= o
                    cards.addLast(Card(
                        tr("Gesuch abgelaufen: ${o.artifact.label}", "Order expired: ${o.artifact.label}"),
                        tr("Niemand wollte zu diesem Preis verkaufen. Die ${o.price.toInt()} Gold liegen wieder im Lager.",
                            "Nobody wanted to sell at that price. The ${o.price.toInt()} gold is back in the stores."),
                        CardKind.BAD, "🏺",
                    ))
                }
            }
        }
    }

    // =====================================================================
    // Simulation
    // =====================================================================

    /** Treibt die Simulation um [dt] Sekunden voran. [nowMs] ist die Systemzeit für Expeditionen. */
    fun update(dt: Float, nowMs: Long) {
        lastNowMs = nowMs
        if (gameOver || victory) return
        if (!mirror) checkVictory()
        if (victory) return
        accumulator += min(dt, 1f)
        while (accumulator >= STEP) {
            accumulator -= STEP
            step(STEP, nowMs)
            if (mirror) { gameOver = false; victory = false; if (heartHp <= 0f) heartHp = 1f }
            if (gameOver || victory) break
        }
        effects.forEach { it.ttl -= dt }
        effects.removeAll { it.ttl <= 0f }
    }

    private fun step(dt: Float, nowMs: Long) {
        totalTime += dt
        secondTimer += dt
        if (secondTimer >= 1f) {
            secondTimer -= 1f
            economySecond(nowMs)
        }
        if (encourageTimer > 0) encourageTimer -= dt
        if (encourageCooldown > 0) encourageCooldown -= dt
        if (spyCooldown > 0f) spyCooldown = (spyCooldown - dt).coerceAtLeast(0f)
        if (streakTimer > 0f) { streakTimer -= dt; if (streakTimer <= 0f) streak = 0 }
        applyBoonStats()
        updateGore()
        updateTrinkets(dt)
        updateDay(dt)
        for (n in npcs) n.update(this, dt)
        for (v in villages) v.update(this, dt)
        NoMansLand.update(this, dt)
        updateSurface(dt)
        imps.forEach { updateImp(it, dt) }
        updateCreatures(dt)
        updateMoods(dt)
        updateMishaps(dt)
        updateWonders(dt)
        updateFloors()
        updateCombo(dt)
        updateArmory(dt)
        updateReply(dt)
        passivePowers(dt)
        updateConverters(dt)
        updateHerald(dt)
        updateHeroSkills(dt)
        updateHeroSheet(dt)
        updateBattalions(dt)
        updateDwellers(dt)
        updateWorks(dt)
        updateTerrain(dt)
        updateGuild(dt)
        updateSortie(dt)
        updateGuards(dt)
        dealing(Dealer.BAUTEN) { updateDefenses(dt) }
        updateHeroes(dt)
        trampleClutches(dt)
        patience.tick(this, dt)
        updateTowers(dt)
        dealing(Dealer.BAUTEN) { updateEngines(dt) }
        dealing(Dealer.FALLEN) { updateGrandTraps(dt) }
        updateWells(dt)
    }

    /** Nächstes Bauwerk oder Raumfeld in Reichweite (das eigene Feld zählt nicht). */
    internal fun structureTarget(tile: Int, range: Float): Int {
        val hx = tile % W + 0.5f; val hy = tile / W + 0.5f
        var best = -1
        var bestD = range + 0.7f
        val r = (range + 1f).toInt().coerceIn(1, 6)
        for (dy in -r..r) for (dx in -r..r) {
            val x = tile % W + dx; val y = tile / W + dy
            if (!inside(x, y)) continue
            val i = idx(x, y)
            if (i == tile) continue
            if (building[i] < 0 && room[i] < 0) continue
            if (building[i] >= 0 && BuildingType.entries[building[i]].trampled) continue
            if (isWall(i) && bridged(i)) continue
            val d = dist(hx, hy, x + 0.5f, y + 0.5f)
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    /** Anteil eines Bauwerks, den ein Heldentreffer in dieser Welle zerschlägt. */
    internal fun siegeHitFraction(): Float =
        (Balance.SIEGE_HIT_PERCENT + Balance.SIEGE_HIT_PER_WAVE * waveIndex).coerceAtMost(Balance.SIEGE_HIT_MAX)

    /** Belagerungsschaden: prozentualer Anteil, wellenabhängig und nach Stärke des Helden skaliert. */
    internal fun siegeDamage(i: Int, h: Hero): Float {
        val max = if (i in building.indices && building[i] >= 0) Balance.STRUCTURE_HP_BUILDING else Balance.STRUCTURE_HP_ROOM
        val scale = (h.type.stats.attack / 10f).coerceIn(0.6f, 1.8f) * (if (h.type == HeroType.SPRENGMEISTER) Specialists.BLAST_SIEGE else 1f)
        return max * (siegeHitFraction() * scale).coerceAtMost(0.6f)
    }

    /** Ein Held zerschlägt ein Bauwerk oder ein Raumfeld; die Basis nimmt Schaden. */
    internal fun damageStructure(i: Int, amount: Float, h: Hero?) {
        if (i !in structureHp.indices) return
        if (building[i] < 0 && room[i] < 0) return
        if (structureHp[i] <= 0f) structureHp[i] = structureMax(i)
        // Wer auf ein Nest einschlägt, trifft zuerst, was darin liegt.
        clutches.firstOrNull { it.tile == i }?.let { hurtClutch(it, amount) }
        structureHp[i] -= amount / biomeAt(i).structure
        blows++
        effects += Effect(EffectKind.HIT, i % W + 0.5f, i / W + 0.5f, i % W + 0.5f, i / W + 0.5f, 0xFFFFC040.toInt(), 0.25f, type = DamageType.WUCHT)
        if (structureHp[i] > 0f) return
        structureHp[i] = 0f
        val x = i % W + 0.5f; val y = i / W + 0.5f
        if (building[i] >= 0) {
            val b = BuildingType.entries[building[i]]
            lostBuilding[i] = building[i]
            building[i] = -1
            wallFalls(i)
            baseIntegrity = (baseIntegrity - b.baseWorth).coerceAtLeast(0f)
            log(tr("${b.label} zerstört!", "${b.label} destroyed!"))
        } else {
            lostRoom[i] = room[i]
            room[i] = -1
            baseIntegrity = (baseIntegrity - Balance.BASE_DAMAGE_ROOM).coerceAtLeast(0f)
        }
        trap[i] = -1; trapUses[i] = 0
        structureLost[i] = true
        baseHitEvents++
        effects += Effect(EffectKind.DEATH, x, y, 0f, 0f, 0xFFFF8030.toInt(), 0.6f, 0.6f)
        mapVersion++
        if (baseIntegrity <= 0f) baseFalls()
    }

    /** Etwas, das ein Wichtel in der Werkstatt reparieren kann: kaputte Falle oder beschädigtes Bauwerk/Raumfeld. */
    internal fun repairable(i: Int): Boolean {
        if (i !in structureHp.indices) return false
        if (trap[i] >= 0 && trapUses[i] <= 0) return true
        val max = if (building[i] >= 0 || room[i] >= 0) structureMax(i) else 0f
        return max > 0f && structureHp[i] < max
    }

    /** Wichtel bessern eine kaputte Falle oder ein beschädigtes Bauwerk aus. Kostet Basalt, braucht die Werkstatt. */
    internal fun repairAt(i: Int): Boolean {
        if (!repairable(i)) return false
        if (basalt < Balance.REPAIR_COST) return false
        if (!roomWorks(RoomType.WERKSTATT)) return false
        basalt -= Balance.REPAIR_COST
        if (trap[i] >= 0 && trapUses[i] <= 0) TrapType.entries[trap[i]].let { if (it.grand != null) trapUses[i]++ else trapUses[i] = it.uses }
        if (building[i] >= 0) {
            structureHp[i] = structureMax(i)
            log(tr("${BuildingType.entries[building[i]].label} ausgebessert.", "${BuildingType.entries[building[i]].label} repaired."))
        }
        if (room[i] >= 0) structureHp[i] = Balance.STRUCTURE_HP_ROOM
        mapVersion++
        repairEvents++
        return true
    }

    /** Baut die Basis-Integrität wieder auf (höchstens bis zum vollen Wert). */
    private fun repairBase(amount: Float) {
        if (baseIntegrity >= Balance.BASE_INTEGRITY) return
        baseIntegrity = min(Balance.BASE_INTEGRITY, baseIntegrity + amount)
        mapVersion++
    }

    /** Die Basis ist gefallen: eine Belagerung geht verloren, die Helden ziehen ab, du baust neu auf. */
    private fun baseFalls() {
        if (mirror) return
        baseLives--
        baseDownEvents++
        baseIntegrity = Balance.BASE_INTEGRITY
        heroes.clear()
        waveQueue.clear()
        stairQueue.clear()
        if (inAfterlife && waveActive) { echoes.clear(); endExchange() }
        waveActive = false
        waveDoneToday = true
        fields.clear()
        gold *= 0.7f; food *= 0.7f; basalt *= 0.7f; essence *= 0.6f
        followers = max(5, followers - 4)
        for (i in trap.indices) { trap[i] = -1; trapUses[i] = 0 }
        heartHp = max(heartHp, heartMax * 0.5f)
        mapVersion++
        log(tr("Die Basis ist gefallen!", "The base has fallen!"))
        cards.addLast(Card(
            tr("Die Basis ist gefallen", "The Base Has Fallen"),
            tr("Die Lichtwacht brennt den Berg leer und zieht ab. Du baust wieder auf – ${max(0, baseLives)} von ${Balance.BASE_LIVES} Aufbauten bleiben. Fallen sind zerbrochen, Vorräte geplündert.",
                "The Lightwatch burns the mountain and withdraws. You rebuild – ${max(0, baseLives)} of ${Balance.BASE_LIVES} rebuilds left. Traps are broken, stores plundered."),
            CardKind.MAJOR, "🏚",
        ))
        if (baseLives <= 0) {
            gameOver = true
            cards.addLast(Card(
                tr("Kein Aufbau mehr", "No Rebuild Left"),
                tr("Zum dritten Mal ist die Basis gefallen. Was übrig war, gehört jetzt der Lichtwacht.", "For the third time the base has fallen. What was left now belongs to the Lightwatch."),
                CardKind.MAJOR, "💀",
            ))
        }
    }

    /**
     * Verteidigungsbauten: Dornen, Pech, Segen, Geschosse und Schrecken der Völker, dazu die Burganlagen
     * (Tore, Türme, Belagerungsgerät, Öl, Feuerkorb, Hunde) und die sagenhafte Verteidigung.
     * Alle 0,5 s ein Takt; langsame Geräte feuern nur jeden n-ten Takt, je Bau versetzt.
     */
    private var defenseTimer = 0f
    private var defenseTick = 0

    private fun updateDefenses(dt: Float) {
        defenseTimer += dt
        if (defenseTimer < 0.5f) return
        val span = defenseTimer
        defenseTimer = 0f
        defenseTick++
        for (i in building.indices) {
            if (building[i] < 0) continue
            val b = BuildingType.entries[building[i]]
            val kind = b.defense ?: continue
            val p = b.power
            /** Schaden wächst mit, Reichweiten bleiben. */
            val might = p * craftGrowth
            val x = i % W + 0.5f; val y = i / W + 0.5f
            /** Feuert nur jeden [n]-ten Takt; benachbarte Bauten feuern versetzt. */
            fun every(n: Int) = (defenseTick + i) % n == 0
            fun nearest(range: Float, minRange: Float = 0f) = heroes.filter { dist(it.x, it.y, x, y) in minRange..range }.minByOrNull { dist(it.x, it.y, x, y) }
            when (kind) {
                DefenseKind.THORNS -> heroes.filter { dist(it.x, it.y, x, y) < 1.6f }.forEach {
                    effects += Effect(EffectKind.HIT, x, y, it.x, it.y, 0xFFFF8040.toInt(), 0.2f)
                    damageHero(it, 6f * might * span, DamageType.HIEB, null)
                }
                DefenseKind.TAR -> heroes.filter { dist(it.x, it.y, x, y) < 3f * p }.forEach { it.slow = max(it.slow, 1.2f) }
                DefenseKind.HEAL -> creatures.filter { it.fighting && !sheltered(it) && dist(it.x, it.y, x, y) < 2.5f }
                    .forEach { it.hp = min(it.maxHp, it.hp + 5f * p * span) }
                DefenseKind.VOLLEY -> {
                    val h = nearest(4.5f + max(0f, p - 1f) * 1.5f)
                    if (h != null) {
                        effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFFB060FF.toInt(), 0.25f)
                        damageHero(h, 4f * might * span, DamageType.DUNKEL, null)
                    }
                }
                DefenseKind.DREAD -> heroes.filter { dist(it.x, it.y, x, y) < 3.5f * p }.forEach {
                    it.confused = max(it.confused, 1.2f); it.wanderTarget = -1
                }
                // Schutzwall wirkt beim Schaden selbst (siehe [defenseShield]).
                DefenseKind.SHIELD -> {}
                DefenseKind.OIL -> if (every(4)) {
                    val near = heroes.filter { dist(it.x, it.y, x, y) < 2f }
                    if (near.isNotEmpty()) effects += Effect(EffectKind.SPELL, x, y, 0f, 0f, 0xFF3A2418.toInt(), 0.6f, 2f)
                    near.forEach { it.burn = max(it.burn, 3f); it.burnTick = 0f; damageHero(it, 10f * might, DamageType.FEUER, null) }
                }
                DefenseKind.SIEGE -> if (every(6)) {
                    val h = nearest(6.5f + (p - 1f) * 2f, 2f)
                    if (h != null) {
                        effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFFB8B8C4.toInt(), 0.5f, 1.3f)
                        heroes.filter { dist(it.x, it.y, h.x, h.y) < 1.3f }.let { hit -> val load = loadAmmo(true); hit.forEach { damageHero(it, 18f * might * load.might(), DamageType.HIEB, null); load.afterHit(it) } }
                    }
                }
                DefenseKind.BOLT, DefenseKind.FIREBOLT -> if (every(4)) {
                    val h = nearest(7f)
                    if (h != null) {
                        val fire = kind == DefenseKind.FIREBOLT
                        val load = loadAmmo(true); load.afterHit(h)
                        effects += Effect(EffectKind.HIT, x, y, h.x, h.y, if (fire) 0xFFFF8030.toInt() else 0xFFE8DCC2.toInt(), 0.3f)
                        if (fire) { h.burn = max(h.burn, 3f); h.burnTick = 0f; damageHero(h, 10f * might * load.might(), DamageType.FEUER, null) }
                        else damageHero(h, 16f * might * load.might(), DamageType.HIEB, null)
                    }
                }
                DefenseKind.HOUNDS -> heroes.filter { dist(it.x, it.y, x, y) < 2.5f }.sortedBy { dist(it.x, it.y, x, y) }.take(2).forEach {
                    effects += Effect(EffectKind.HIT, x, y, it.x, it.y, 0xFFD8483A.toInt(), 0.2f)
                    it.slow = max(it.slow, 0.6f)
                    damageHero(it, 5f * might * span, DamageType.HIEB, null)
                }
                DefenseKind.GATE -> if (every(6)) heroes.filter { dist(it.x, it.y, x, y) < 1.4f }.forEach {
                    effects += Effect(EffectKind.IMPACT, x, y, 0f, 0f, 0xFF6E6E78.toInt(), 0.4f, 0.8f)
                    it.stun = max(it.stun, 1f * p)
                }
                DefenseKind.BRAZIER -> heroes.filter { it.slow > 0f && it.burn <= 0f && dist(it.x, it.y, x, y) < 4f }.forEach {
                    effects += Effect(EffectKind.HIT, x, y, it.x, it.y, 0xFFFFB347.toInt(), 0.3f)
                    it.burn = 3f; it.burnTick = 0f
                }
                DefenseKind.LIGHTNING -> if (every(4)) {
                    var from = x to y
                    var dmg = 12f * might
                    val hit = mutableSetOf<Hero>()
                    repeat(3) {
                        val h = heroes.filter { it !in hit && dist(it.x, it.y, from.first, from.second) <= (if (hit.isEmpty()) 5f else 3f) }
                            .minByOrNull { dist(it.x, it.y, from.first, from.second) } ?: return@repeat
                        effects += Effect(EffectKind.HIT, from.first, from.second, h.x, h.y, 0xFFD8C4FF.toInt(), 0.3f)
                        damageHero(h, dmg, DamageType.DUNKEL, null)
                        hit += h; from = h.x to h.y; dmg *= 0.7f
                    }
                }
                DefenseKind.FROST -> heroes.filter { dist(it.x, it.y, x, y) < 3f }.forEach {
                    it.slow = max(it.slow, 1.5f)
                    damageHero(it, 2.5f * might * span, DamageType.DUNKEL, null)
                }
                DefenseKind.BREATH -> if (every(6)) {
                    val h = nearest(5f)
                    if (h != null) {
                        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFF8030.toInt(), 0.7f, 1.6f)
                        effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFFFFB347.toInt(), 0.4f)
                        heroes.filter { dist(it.x, it.y, h.x, h.y) < 1.6f }.forEach {
                            it.burn = max(it.burn, 3f); it.burnTick = 0f
                            damageHero(it, 14f * might, DamageType.FEUER, null)
                        }
                    }
                }
                DefenseKind.CURSE -> heroes.filter { dist(it.x, it.y, x, y) < 3.5f }.forEach {
                    it.healBlock = max(it.healBlock, 2f)
                    damageHero(it, 1.5f * might * span, DamageType.DUNKEL, null)
                }
                DefenseKind.DRAIN -> {
                    val h = nearest(4f)
                    if (h != null) {
                        val amount = 5f * might * span
                        effects += Effect(EffectKind.HIT, h.x, h.y, x, y, 0xFF8E2A22.toInt(), 0.25f)
                        damageHero(h, amount, DamageType.DUNKEL, null)
                        creatures.filter { it.fighting && !sheltered(it) && it.hp < it.maxHp && dist(it.x, it.y, x, y) < 2.5f }
                            .forEach { it.hp = min(it.maxHp, it.hp + amount) }
                    }
                }
            }
        }
    }

    /** Schutzwall: Kreaturen im Umkreis eines solchen Baus nehmen weniger Schaden (30 % bei Stärke 1, der stärkste Wall zählt). */
    fun defenseShield(x: Float, y: Float): Float {
        var best = 1f
        for (i in building.indices) {
            if (building[i] < 0) continue
            val b = BuildingType.entries[building[i]]
            if (b.defense != DefenseKind.SHIELD) continue
            if (dist(x, y, i % W + 0.5f, i / W + 0.5f) < 2.6f) best = min(best, 1f - 0.3f * b.power)
        }
        return best
    }

    private fun updateWells(dt: Float) {
        for (i in building.indices) {
            if (building[i] != BuildingType.BRUNNEN.ordinal) continue
            val x = i % W + 0.5f; val y = i / W + 0.5f
            for (c in creatures) if (c.fighting && c.hp < c.maxHp && dist(c.x, c.y, x, y) < 2.5f) c.hp = min(c.maxHp, c.hp + 3f * dt)
        }
    }

    internal fun clampResources() {
        gold = gold.coerceIn(0f, storage)
        basalt = basalt.coerceIn(0f, storage)
        food = food.coerceIn(0f, storage)
        essence = essence.coerceIn(0f, essenceCap)
        devotion = devotion.coerceIn(0f, 100f)
        fear = fear.coerceIn(0f, 100f)
    }

    private fun economySecond(nowMs: Long) {
        food += foodRate() - foodUse()
        essence += essenceRate()
        gold += goldRate()
        research += researchRate()

        var dDev = ration.devotion + tithe.devotion + roomTiles(RoomType.TEMPEL) * 0.003f - 0.02f
        var dFear = -0.025f
        val fearMult = if (has(Tech.MAHNMALE)) 1.5f else 1f
        for (b in BuildingType.entries) {
            val n = buildingCount(b)
            dDev += n * b.devotion
            dFear += n * b.fear * fearMult
        }
        dDev += mods.devotion
        dFear += mods.fear
        if (food <= 0f) dDev -= 0.3f
        devotion += dDev
        fear += dFear

        // Fraktionssystem: Glut verklingt, die Stille wächst in Wellen.
        factionMeter = when (faction.systemKind) {
            FactionSystem.EMBER -> (factionMeter - 0.6f).coerceIn(0f, 100f)
            FactionSystem.SILENCE -> (factionMeter + (if (waveActive) 1.5f else -0.6f)).coerceIn(0f, 100f)
            FactionSystem.MOOD -> factionMeter
        }

        // Unruhe (Stimmung lange unter 30): Diebstahl und Abwanderung
        if (mood < 30f) {
            unrestTimer += 1f
            if (unrestTimer >= 20f) {
                unrestTimer = 0f
                if (mods.noTheft) log(tr("Unruhe: Die Gemeinde murrt.", "Unrest: the flock grumbles."))
                else if (rng.nextBoolean()) { gold *= 0.95f; log(tr("Unruhe: Anhänger stehlen Gold.", "Unrest: followers steal gold.")) }
                else { food *= 0.9f; log(tr("Unruhe: Anhänger plündern die Vorräte.", "Unrest: followers raid the stores.")) }
                if (followers > 5) { followers--; log(tr("Ein Anhänger verlässt den Bund.", "A follower leaves the Covenant.")) }
            }
        } else unrestTimer = 0f

        popularitySecond()
        if (!waveActive && mods.heartRegen > 0f) heartHp = min(heartMax, heartHp + mods.heartRegen)

        clutchSecond()
        postSentries()
        mountSecond()

        // Verletzungen aus Expeditionen und Expeditionsende
        creatures.filter { it.state == CreatureState.VERWUNDET && it.injuredUntilMs > 0 && nowMs >= it.injuredUntilMs }.forEach {
            it.injuredUntilMs = 0; it.state = CreatureState.AKTIV; it.hp = it.maxHp
            it.x = heartX + 0.5f; it.y = heartY - 1.5f
        }
        essence += buildingCount(BuildingType.BRUNNEN) * 0.05f
        stats.tally(this)
        updateEvents()
        resolveExpeditions(nowMs)
        checkObjective()
        clampResources()
    }

    private fun updateEvents() {
        if (pendingEvent != null || dreamChoices.isNotEmpty() || waveActive || waveIndex >= waveCount) return
        eventTimer += 1f
        if (eventTimer < 50f) return
        val story = Events.list.firstOrNull { e -> (e.key == "haendler" || e.key !in eventsSeen) && e.canFire(this) }
        // Tiere tauchen zwischen den Geschichten auf, jedes nur einmal.
        val animal = if (story == null || rng.nextFloat() < 0.3f)
            Animal.events.filter { it.key !in eventsSeen && it.canFire(this) }.randomOrNull(rng) else null
        val ev = animal ?: story
        if (ev == null) { eventTimer = 30f; return }
        pendingEvent = ev.key
        eventsSeen += if (ev.key == "haendler") "haendler_$day" else ev.key
        // Danach ist erst einmal Ruhe: Ereignisse sollen Entdeckungen sein, kein Dauerfeuer.
        eventTimer = -70f
    }

    /** Die offene Wahl: zuerst ein Traum des Schläfers, sonst ein Ereignis. */
    fun currentChoice(): Choice? {
        npcs.firstOrNull { it.state == Npc.State.DEFEATED }?.let { return npcChoice(it) }
        if (rewardChoices.isNotEmpty()) return rewardChoice()
        if (dreamChoices.isNotEmpty()) return Choice(
            "traum", tr("Der Schläfer träumt", "The Sleeper Dreams"), tr("Ysh’gorath, im Schlaf", "Ysh’gorath, asleep"), "dream",
            tr("Tief unter dem Herzstein murmelt der Schläfer. Zwei Träume ringen um Wirklichkeit – einer wird wahr, für immer.", "Deep beneath the Heartstone the Sleeper murmurs. Two dreams wrestle to become real – one will come true, forever."),
            dreamChoices.map { b -> ChoiceOption(b.label, b.text, tr("Der Traum wird wahr: ${b.label}. ${b.text}", "The dream comes true: ${b.label}. ${b.text}")) { g -> g.chooseDream(b) } },
        )
        return pendingEvent?.let { Events.byKey(it)?.build(this) }
    }

    fun choose(index: Int): String? {
        val ch = currentChoice() ?: return tr("Hier gibt es nichts mehr zu wählen.", "There's nothing left to choose here.")
        val opt = ch.options.getOrNull(index) ?: return tr("Diese Wahl gibt es nicht.", "That choice doesn't exist.")
        opt.apply(this)?.let { return it }
        if (ch.key != "traum" && ch.key != "beute" && ch.key != Npc.CHOICE) pendingEvent = null
        // Das Schicksal eines Kults schreibt seine eigene Karte.
        if (ch.key != Npc.CHOICE) cards.addLast(Card(ch.title, opt.outcome, CardKind.INFO, if (ch.key == "traum") "💤" else "📜"))
        clampResources()
        return null
    }

    /** Ein Beben: neue Adern; ohne Opfer wird eine Falle verschüttet. */
    fun quake(offering: Boolean) {
        placeVeins(rng, ox, oy, TW, TH, gold = 3, crystal = 2) { x, y -> own(x, y) }
        if (!offering) {
            val armed = trap.indices.filter { trap[it] >= 0 && trapUses[it] > 0 }
            if (armed.isNotEmpty()) { trapUses[armed[rng.nextInt(armed.size)]] = 0; mapVersion++ }
        }
        heartHp = max(1f, heartHp - 20f)
    }

    private fun checkObjective() {
        val o = objective ?: return
        if (!o.done(this)) return
        o.grant(this)
        objectiveIndex++
        addRenown(1)
        // Tutorial-Takt: Ist der Bund für die erste Welle bereit, lässt die Lichtwacht nicht mehr lange warten.
        if (objectiveIndex == 6 && day == 1 && !waveActive && !waveDoneToday) {
            dayTime = max(dayTime, waveTime - 40f)
        }
        if (objectiveIndex < Objectives.list.size) cards.addLast(Card(tr("Ziel erfüllt: ${o.title}", "Goal complete: ${o.title}"), o.reward, CardKind.GOOD, "✔"))
    }

    private fun updateDay(dt: Float) {
        if (mirror) { if (!waveActive) dayTime = min(dayTime + dt, Balance.DAY_SECONDS); return }
        updateAfterlife(dt)
        if (waveActive) {
            spawnTimer -= dt
            if (echoes.isNotEmpty() && spawnTimer <= 0f) { spawnTimer = 1.4f; releaseEcho() }
            if (waveQueue.isNotEmpty() && spawnTimer <= 0f) {
                spawnTimer = nextEntry(waveQueue.size - 1, 1.6f / waveFactor.coerceAtMost(2))
                // Im PvP kommen die Wellen aus der Treppe am Herzstein, sonst durchs Tor.
                val h = if (pvp != null && tiles[idx(stairX, stairY)] == Tile.TREPPE) Hero(waveQueue.removeAt(0), stairX + 0.5f, stairY + 0.5f) else Hero(waveQueue.removeAt(0), gateX + 0.5f, gateY + 0.5f)
                h.maxHp = h.type.stats.hp * waveHpMult() * (if (bloodMoon) 1.25f else 1f) * (if (h.boss && sealBroken) 1.3f else 1f)
                h.hp = h.maxHp
                applyTwist(h)
                settleGrudge(h)
                if (h.boss) bossEnters(h)
                lichtwacht.recordSpawn(h.type)
                heroes += h
                maybeCarry(h)
                equipSiege(h, siegeQueue, Faction.MENSCHEN, waveHpMult())
            }
            if (stairQueue.isNotEmpty()) {
                stairTimer -= dt
                if (stairTimer <= 0f) {
                    stairTimer = 1.6f / waveFactor.coerceAtMost(2)
                    // Je Treppe steigt einer herauf.
                    for (k in stairQueue.map { it.first }.distinct()) {
                        val q = stairQueue.first { it.first == k }
                        stairQueue.remove(q)
                        val at = if (k >= Floors.HOLE) holes[k - Floors.HOLE] else npcs[k].let { n -> if (npcLinked(n)) idx(n.stairX, n.stairY) else -1 }
                        if (at < 0) continue
                        val h = Hero(q.second, at % W + 0.5f, at / W + 0.5f)
                        h.stair = k
                        h.maxHp = h.type.stats.hp * waveHpMult() * (if (bloodMoon) 1.25f else 1f)
                        h.hp = h.maxHp
                        applyTwist(h)
                        lichtwacht.recordSpawn(h.type)
                        maybeCarry(h)
                        heroes += h
                    }
                }
            }
            if (waveQueue.isEmpty() && stairQueue.isEmpty() && echoes.isEmpty() && heroes.none { !it.npc }) finishWave()
            return
        }
        dayTime += dt
        if (!waveDoneToday && waveIndex < waveCount && dayTime >= waveTime) {
            startWave()
        }
        if (dayTime >= Balance.DAY_SECONDS) newDay()
    }

    fun startWave() {
        if (mirror) return
        if (!waveActive) beginShow()
        if (inAfterlife) { startExchange(); return }
        if (waveActive || waveIndex >= waveCount) return
        waveCallEvents++
        waveActive = true
        tally.begin()
        rememberCamps()
        val extra = lichtwacht.reinforcements(waveIndex, rng) + List(extraHeroes) { HeroType.KNAPPE }
        extraHeroes = 0
        val bells = buildingCount(BuildingType.GLOCKE)
        if (bells > 0) {
            for (c in creatures) if (c.fighting) c.frenzy = max(c.frenzy, 10f + 4f * bells)
            log(tr("Die Sturmglocke läutet: Blutrausch!", "The storm bell rings: berserk!"))
        }
        // Gebündelt: Frontkämpfer zuerst, Fernkämpfer und Heiler dahinter
        waveQueue = (swell(waves[waveIndex] + extra) + grudgesDue()).sortedBy { if (it == HeroType.ALDRIC) 9 else it.stats.role.ordinal }.toMutableList()
        if (extra.isNotEmpty()) log(tr("Verstärkung: ${extra.joinToString { it.label }}", "Reinforcements: ${extra.joinToString { it.label }}"))
        spawnTimer = 0f
        siegeQueue.clear(); siegeQueue += siegeTrain(waveIndex, wallCount())
        introduceSpecialists()
        for (n in npcs) n.sendAllies(this)
        // Aus jeder Treppe steigt eine Welle: Auch aus den Neutren an deinem Gebiet kommt je ein Trupp der Lichtwacht.
        stairQueue.clear()
        for (n in stairNpcs()) for (t in swell(waves[waveIndex].filter { it != HeroType.ALDRIC }.let { w -> w.take(max(1, (w.size * STAIR_SHARE).roundToInt())) })) stairQueue += n.index to t
        queueHoles(waves[waveIndex])
        // Pakt mit den Riesen: zwei kämpfen zu jeder Welle mit (sie ziehen danach wieder ab).
        if (noMans.giantPact) repeat(if (herald.has(HeraldAbility.RIESENFREUND)) 3 else 2) { spawnCreature(Body.MAER_RIESE).allied = true }
        log(tr("Welle ${waveIndex + 1}: Die Lichtwacht steht am Tor!", "Wave ${waveIndex + 1}: the Lightwatch is at the gate!"))
        cards.addLast(Card(tr("Welle ${waveIndex + 1}: Die Lichtwacht greift an!", "Wave ${waveIndex + 1}: the Lightwatch attacks!"), (twistAt()?.let { "**${it.label}**\n${it.hint}" } ?: Waves.lesson(waveIndex, waveCount)) + (if (bloodMoon) tr("\n\nBlutmond: Die Helden sind zäher, ihre Beute doppelt.", "\n\nBlood Moon: the heroes are tougher, their loot doubled.") else "") + (if (waveFactor > 1) tr("\n\nRache für den Herzstein: Es kommen dreimal so viele.", "\n\nRevenge for the Heartstone: three times as many are coming.") else ""), CardKind.BAD, "⚔"))
    }

    internal fun finishWave() {
        if (mirror) return
        waveActive = false
        if (champion != null) herald.waves++
        // Verbündete eines Marionettenstaats ziehen nach der Welle wieder ab.
        creatures.removeAll { it.allied }
        powersRest()
        waveDoneToday = true
        tally.finish(creatures)
        judgeWave()
        collectTrophy()
        val loot = 40f + 30f * waveIndex + (if (twistAt() != null) WaveTwist.PRIZE else 0f)
        gold += loot
        essence += 10f
        fear += 5f
        devotion += 4f
        val report = if (inAfterlife) endExchange() else lichtwacht.endWave()
        fields.clear()
        val story = (if (inAfterlife) null else Waves.storyAfter(waveIndex, waveCount))?.let { Lore.afterWave[it] }
        waveIndex++
        for (c in creatures.filter { it.fighting }) { c.mind.cheer = min(100f, c.mind.cheer + 8f); if (moodRng.nextInt(3) == 0) rejoice(c) }
        addRenown(2)
        cards.addLast(Card(if (inAfterlife) tr("Runde $waveIndex überstanden", "Round $waveIndex survived") else tr("Welle $waveIndex abgewehrt", "Wave $waveIndex repelled"), tr("+${loot.toInt()} Gold, +10 Essenz", "+${loot.toInt()} gold, +10 essence") + tallyLine(), CardKind.GOOD, "🛡"))
        if (waveIndex < waveCount) cards.addLast(if (inAfterlife) Card(tr("Nachricht von drüben", "News From Beyond"), report, CardKind.INFO, "👻") else Card(tr("Die Lichtwacht lernt", "The Lightwatch Learns"), report, CardKind.INFO, "🧠"))
        story?.let { (title, text) -> cards.addLast(Card(title, text, if (waveIndex >= waveCount) CardKind.MAJOR else CardKind.STORY)) }
        heartHp = min(heartMax, heartHp + 150f)
        addDream(30f)
        // Die Kopien können fallen, bevor drüben fertig gekämpft ist.
        if (inAfterlife && widerpart?.heart == 0f) win(WinKind.AFTERLIFE)
        else if (waveIndex >= waveCount) { if (inAfterlife) afterlifeVerdict() else win(WinKind.SURVIVE) }
        if (!victory && !gameOver) offerReward()
        clampResources()
    }

    /** Gold, das gleichzeitig im Lager liegt – Grundlage des Wirtschaftssiegs. Was nicht hineinpasst, zählt nicht. */
    val hoard: Float get() = min(gold, storage)

    /** Prüft die beiden friedlichen Siegwege: alle Technologien oder Reichtum. */
    internal fun checkVictory() {
        if (victory || gameOver) return
        if (inAfterlife) return
        if (winRule == WinRule.VERNICHTUNG && solo) { if (heartsBroken > 0 && foesLeft().isEmpty()) win(WinKind.ANNIHILATION); return }
        if (Tech.entries.all { it in techs || !techAvailable(it) }) win(WinKind.TECHNOLOGY)
        else if (hoard >= Balance.ECONOMY_GOAL) win(WinKind.ECONOMY)
    }

    /** Der Bund hat gewonnen – egal auf welchem der drei Wege. */
    fun win(kind: WinKind) {
        if (mirror) return
        if (victory || gameOver) return
        // Im Mehrspieler entscheidet nur die Eroberung eines Dorfs.
        if (versus && kind != WinKind.CONQUEST) return
        if (inAfterlife && kind != WinKind.AFTERLIFE) return
        if (winRule == WinRule.VERNICHTUNG && solo && kind != WinKind.ANNIHILATION) {
            if (kind == WinKind.SURVIVE) log(tr("Die Lichtwacht gibt auf. Jetzt fehlen nur noch die Herzsteine der anderen.", "The Lightwatch gives up. Only the other Heartstones remain."))
            return
        }
        victory = true
        winKind = kind
        val (title, text, icon) = when (kind) {
            WinKind.SURVIVE -> Triple(
                tr("Der Berg ist unser", "The Mountain Is Ours"),
                tr("Alle ${waveCount} Wellen sind abgewehrt. Die Lichtwacht hat aufgehört zu zählen, Grubba hat aufgehört zu rennen, und der Schläfer dreht sich zufrieden um. Karrak Ul gehört dem Bund der Tiefe.",
                    "All ${waveCount} waves are repelled. The Lightwatch stopped counting, Grubba stopped running, and the Sleeper turns over, content. Karrak Ul belongs to the Covenant of the Deep."),
                "🛡",
            )
            WinKind.TECHNOLOGY -> Triple(
                tr("Alles begriffen", "Everything Understood"),
                tr("Die letzte Technologie ist erforscht: Grabung, Kult, Fusion und Krieg sind eins geworden. Der Bund braucht die Oberwelt nicht mehr zu fürchten – er versteht sie. Die Lichtwacht klopft an und bittet um eine Unterredung.",
                    "The last technology is researched: digging, cult, fusion and war have become one. The Covenant no longer needs to fear the surface – it understands it. The Lightwatch knocks and asks for a parley."),
                "🧠",
            )
            WinKind.CONQUEST -> Triple(
                tr("Das Dorf ist eingenommen", "The Village Is Taken"),
                tr("Der Herzstein des Gegners ist zerschlagen, sein Volk beugt das Knie. Die Partie ist gewonnen – und Grubba hat schon angefangen, die Schatzkammer zu zählen.",
                    "The enemy's Heartstone is shattered and its people bend the knee. The match is won – and Grubba has already started counting the treasury."),
                "👑",
            )
            WinKind.AFTERLIFE -> (widerpart?.let { bi(it.name) } ?: "").let { w -> Triple(
                tr("Du hast länger gelebt", "You Outlived Them"),
                tr("Drüben ist es still geworden. $w ist an deinen eigenen Leuten zerbrochen, und die Kopien stehen jetzt etwas ratlos herum. Grubba hat ihnen Besen gegeben.",
                    "It has gone quiet over there. $w broke on your own people, and the copies are now standing around a little lost. Grubba has given them brooms."),
                "👻",
            ) }
            WinKind.ANNIHILATION -> Triple(
                tr("Niemand mehr übrig", "No One Left"),
                (npcs.filter { it.state == Npc.State.ALLY }.joinToString(" und ") { it.chief }).let { a ->
                    tr("Der letzte feindliche Herzstein ist zersplittert. Im Berg brennt nur noch dein Licht${if (a.isEmpty()) "" else " – und das deiner Verbündeten: $a"}. Grubba fragt, wen man jetzt anschreit.",
                        "The last enemy Heartstone lies in splinters. Only your light still burns in the mountain${if (a.isEmpty()) "" else " – and that of your allies: ${a.replace(" und ", " and ")}"}. Grubba asks whom to shout at now.") },
                "🔥",
            )
            WinKind.ECONOMY -> Triple(
                tr("Reicher als die Oberwelt", "Richer Than the Surface"),
                tr("${Balance.ECONOMY_GOAL.toInt()} Gold liegen auf einem Haufen – Zehnt, Handel, Beute, Adern. Die Lichtwacht kann den Bund nicht aushungern, also kauft sie ihn. Grubba lässt sich das schriftlich geben.",
                    "${Balance.ECONOMY_GOAL.toInt()} gold lie in a single heap – tithe, trade, loot, veins. The Lightwatch cannot starve the Covenant, so it buys it. Grubba gets that in writing."),
                "💰",
            )
        }
        log(title)
        cards.addLast(Card(title, text, CardKind.MAJOR, icon))
        clampResources()
    }

    internal fun newDay() {
        for (n in npcs) n.newDay(this)
        for (v in villages) v.newDay(this)
        NoMansLand.newDay(this)
        heroNewDay()
        dwellersNewDay()
        worksNewDay()
        day++
        trinketNewDay()
        puzzleNewDay()
        wondersNewDay()
        charmNewDay()
        dayEvents++
        dayTime = 0f
        // Langsamer Aufbau: Jeden Tag reparieren die Anhänger ein Stück der Basis.
        val before = baseIntegrity
        repairBase(Balance.BASE_REPAIR_PER_DAY)
        if (baseIntegrity > before) log(tr("Über Nacht ausgebessert: Basis +${(baseIntegrity - before).toInt()} Integrität.", "Repaired overnight: base +${(baseIntegrity - before).toInt()} integrity."))
        waveDoneToday = false
        tradeUsedToday = false
        waveDelay = 0f
        heartHp = heartMax
        bloodMoon = false
        val omen = Omens.list[rng.nextInt(Omens.list.size)]
        omen.apply(this)
        var text = omen.text
        if (fanatic && rng.nextFloat() < 0.35f) {
            essence = max(0f, essence - 15f); fear += 5f
            text += tr("\n\nWahnsinn: Ein Fanatiker hat in der Nacht 15 Essenz „dem Schläfer zurückgegeben“.", "\n\nMadness: in the night a fanatic “gave back” 15 essence to the Sleeper.")
        }
        cards.addLast(Card(tr("Tag $day · ${omen.title}", "Day $day · ${omen.title}"), text, CardKind.INFO, "🔮"))
        announceTwist()
        marketNewDay()
        rivalDay()
        clampResources()
    }

    // ---------- Offline ----------

    /** Rechnet die Zeit seit dem letzten Speichern an (50 %, höchstens 8 Stunden, gedeckelt durch das Lager). */
    fun applyOffline(lastSaveMs: Long, nowMs: Long): Card? {
        val elapsedMs = (nowMs - lastSaveMs).coerceIn(0L, Balance.OFFLINE_MAX_MS)
        lastNowMs = nowMs
        val s = elapsedMs / 1000f
        if (s < 60f) return null
        val f = foodRate() * Balance.OFFLINE_RATE * s
        val e = essenceRate() * Balance.OFFLINE_RATE * s
        val g = goldRate() * Balance.OFFLINE_RATE * s
        val gold0 = gold; val food0 = food; val ess0 = essence
        food += f; essence += e; gold += g
        clampResources()
        val mins = (s / 60f).toInt()
        val card = Card(
            tr("Während du weg warst ($mins min)", "While you were away ($mins min)"),
            tr("Nahrung, Tempel und Zehnt liefen gedrosselt weiter.\n\n", "Food, temple and tithe kept running at a reduced pace.\n\n") +
                tr("+${(gold - gold0).toInt()} Gold\n+${(food - food0).toInt()} Nahrung\n+${(essence - ess0).toInt()} Essenz", "+${(gold - gold0).toInt()} gold\n+${(food - food0).toInt()} food\n+${(essence - ess0).toInt()} essence"),
            CardKind.GOOD, "🌙",
        )
        resolveExpeditions(nowMs)
        return card
    }

    private fun resolveExpeditions(nowMs: Long) {
        val done = expeditions.filter { nowMs >= it.endMs }
        for (ex in done) {
            expeditions.remove(ex)
            val r = Random(ex.seed)
            val team = creatures.filter { it.id in ex.creatureIds }
            val power = team.sumOf { it.power }
            val chance = expeditionChance(ex.target, ex.stance, power)
            val success = r.nextFloat() < chance
            val last = lastRaidMs[ex.target.ordinal]
            val refill = if (last == 0L) 1f else ((ex.startMs - last).toFloat() / Balance.REFILL_MS).coerceIn(0.1f, 1f)
            lastRaidMs[ex.target.ordinal] = ex.startMs
            val m = ex.stance.loot * refill * (if (success) 1f else 1f / 3f)
            val g = ex.target.gold * m; val b = ex.target.basalt * m; val fd = ex.target.food * m; val es = ex.target.essence * m
            var rel = if (success) ex.target.relics else 0
            if (success && ex.target == ExpeditionTarget.EISENMUND && r.nextFloat() < 0.3f) rel++
            gold += g; basalt += b; food += fd; essence += es; relics += rel
            val hurtMinutes = when {
                !success -> if (ex.stance == Stance.PLUENDERND) 60 + r.nextInt(61) else 30 + r.nextInt(31)
                ex.stance == Stance.PLUENDERND && r.nextFloat() < 0.3f -> 30
                else -> 0
            }
            val scale = if (testExpeditions) 120 else 1
            team.forEach {
                it.x = gateX + 0.5f; it.y = gateY + 1.5f
                if (hurtMinutes > 0) {
                    it.state = CreatureState.VERWUNDET
                    it.injuredUntilMs = nowMs + hurtMinutes * 60_000L / scale
                } else {
                    it.state = CreatureState.AKTIV; it.hp = it.maxHp
                }
            }
            val lootText = listOf(
                g.toInt() to "Gold", b.toInt() to "Basalt", fd.toInt() to tr("Nahrung", "food"), es.toInt() to tr("Essenz", "essence"), rel to tr("Relikt(e)", "relic(s)"),
            ).filter { it.first > 0 }.joinToString("\n") { "+${it.first} ${it.second}" }
            cards.addLast(
                Card(
                    tr("Zelle zurück: ${ex.target.label}", "Cell returned: ${ex.target.label}"),
                    (if (success) tr("Erfolg!", "Success!") else tr("Fehlschlag. Nur ein Drittel der Beute.", "Failure. Only a third of the loot.")) +
                        (if (refill < 1f) tr(" (Beute erst zu ${(refill * 100).toInt()} % nachgewachsen)", " (loot only ${(refill * 100).toInt()} % replenished)") else "") +
                        "\n\n$lootText" + (if (hurtMinutes > 0) tr("\n\nDie Zelle ist $hurtMinutes min verletzt.", "\n\nThe cell is injured for $hurtMinutes min.") else ""),
                    if (success) CardKind.GOOD else CardKind.BAD, "🗺",
                ),
            )
        }
        if (done.isNotEmpty()) clampResources()
    }

    // ---------- Wichtel ----------

    private fun digTarget(i: Int) = tiles[i].diggable && digMark[i]

    private fun updateImp(imp: Imp, dt: Float) {
        if (imp.held || strike > 0f) return
        if (imp.boost > 0) imp.boost -= dt
        if (imp.prodCooldown > 0) imp.prodCooldown -= dt
        val speedMul = (if (encourageTimer > 0) 1.5f else 1f) * (if (imp.boost > 0) 2f else 1f)
        val tx = imp.x.toInt(); val ty = imp.y.toInt()
        // Aufgabe abgebrochen?
        if (imp.task >= 0) {
            val valid = if (imp.taskIsRepair) repairable(imp.task) else digTarget(imp.task)
            if (!valid) { imp.task = -1; imp.path = emptyList(); imp.work = 0f }
        }
        if (imp.task < 0) {
            imp.idleTimer -= dt
            if (imp.idleTimer > 0f && imp.path.isEmpty()) return
            imp.idleTimer = 1f
            findImpTask(imp, tx, ty)
            if (imp.task < 0 && imp.path.isEmpty()) {
                // ein wenig umherwuseln
                val nx = tx + rng.nextInt(3) - 1; val ny = ty + rng.nextInt(3) - 1
                if (walkable(nx, ny)) imp.path = listOf(idx(nx, ny))
            }
        }
        if (imp.path.isNotEmpty()) {
            if (moveAlong(imp.path.first(), Balance.IMP_SPEED * speedMul, dt, imp.x, imp.y) { x, y -> if (x != imp.x) imp.facing = if (x > imp.x) 1f else -1f; imp.x = x; imp.y = y }) {
                imp.path = imp.path.drop(1)
            }
            return
        }
        if (imp.task >= 0) {
            val dx = abs(imp.task % W - tx); val dy = abs(imp.task / W - ty)
            if (dx + dy > 1) { imp.task = -1; return }
            imp.work += dt * speedMul
            if (imp.taskIsRepair) {
                if (imp.work >= 3f) {
                    repairAt(imp.task)
                    imp.task = -1; imp.work = 0f
                }
            } else {
                val need = digSeconds() * (if (nicheMark[imp.task]) Terrain.NICHE_SHARE else if (tiles[imp.task] == Tile.NISCHE) 1f - Terrain.NICHE_SHARE else if (tiles[imp.task] != Tile.ROCK) 1.6f else 1f) * biomeAt(imp.task).dig *
                    (if (noMansLand(imp.task)) NoMansLand.DIG else 1f)
                imp.facing = if (imp.task % W + 0.5f > imp.x) 1f else if (imp.task % W + 0.5f < imp.x) -1f else imp.facing
                if (imp.work >= need && nicheMark[imp.task]) { nicheDug(imp.task); imp.task = -1; imp.work = 0f }
                else if (imp.work >= need) {
                    val t = imp.task
                    val was = tiles[t]
                    tiles[t] = Tile.FLOOR
                    if (noMansLand(t)) nmlDug[t] = true
                    digMark[t] = false
                    tilesDug++
                    dwellerOnDig(t, rng)
                    mapVersion++
                    if (was == Tile.NISCHE) wallParts[t] = 0
                    basalt += Balance.BASALT_PER_DIG * (if (was == Tile.NISCHE) 1f - Terrain.NICHE_SHARE else 1f) * (if (has(Tech.TIEFENADER)) 1.25f else 1f)
                    effects += Effect(EffectKind.DIG, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFB090D0.toInt(), 0.4f, 0.6f)
                    if (was == Tile.GOLD) {
                        gold += Balance.VEIN_GOLD; veinEvents++
                        effects += Effect(EffectKind.TEXT, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFFFD040.toInt(), 1.4f, 0f, "+${Balance.VEIN_GOLD.toInt()} Gold")
                    } else if (was == Tile.CRYSTAL) {
                        essence += Balance.VEIN_ESSENCE; veinEvents++
                        addDream(10f)
                        effects += Effect(EffectKind.TEXT, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFE070FF.toInt(), 1.4f, 0f, tr("Seelenkristall!", "Soul crystal!"))
                    } else if (rng.nextFloat() < 0.06f) {
                        essence += 5f
                        effects += Effect(EffectKind.TEXT, t % W + 0.5f, t / W + 0.5f, 0f, 0f, 0xFFE070FF.toInt(), 1.2f, 0f, tr("+5 Essenz", "+5 essence"))
                    }
                    clampResources()
                    imp.task = -1; imp.work = 0f
                }
            }
        }
    }

    private fun findImpTask(imp: Imp, sx: Int, sy: Int) {
        val claimed = imps.filter { it !== imp && it.task >= 0 }.map { it.task }.toSet()
        val start = idx(sx.coerceIn(0, W - 1), sy.coerceIn(0, H - 1))
        val prev = IntArray(W * H) { -2 }
        val queue = ArrayDeque<Int>()
        prev[start] = -1
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val cx = cur % W; val cy = cur / W
            // Falle oder Bauwerk ausbessern?
            if (repairable(cur) && cur !in claimed && roomWorks(RoomType.WERKSTATT) && basalt >= Balance.REPAIR_COST) {
                // Wichtel arbeitet vom Nachbarfeld aus, also Pfad bis zum Vorgänger
                imp.task = cur; imp.taskIsRepair = true; imp.work = 0f
                imp.path = buildPath(prev, prev[cur].takeIf { it >= 0 } ?: cur)
                return
            }
            for ((nx, ny) in neighbors(cx, cy)) {
                val n = idx(nx, ny)
                if (digTarget(n) && n !in claimed) {
                    imp.task = n; imp.taskIsRepair = false; imp.work = 0f
                    imp.path = buildPath(prev, cur)
                    return
                }
            }
            for ((nx, ny) in neighbors(cx, cy)) {
                val n = idx(nx, ny)
                if (prev[n] == -2 && walkable(n)) { prev[n] = cur; queue.add(n) }
            }
        }
    }

    private fun buildPath(prev: IntArray, end: Int): List<Int> {
        val out = ArrayList<Int>()
        var c = end
        while (c >= 0) { out.add(c); c = prev[c] }
        out.reverse()
        return out
    }

    internal fun neighbors(x: Int, y: Int): List<Pair<Int, Int>> =
        listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).filter { inside(it.first, it.second) }.let { l ->
            // Auf einer Treppe ist auch die andere Etage nur einen Schritt weit.
            val s = if (shafts.isEmpty()) null else shafts[idx(x, y)]
            if (s == null) l else l + (s % W to s / W)
        }

    /** Bewegt eine Position auf die Feldmitte von [target] zu. Liefert true, wenn angekommen. */
    internal inline fun moveAlong(target: Int, speed: Float, dt: Float, x: Float, y: Float, set: (Float, Float) -> Unit): Boolean {
        val gx = target % W + 0.5f; val gy = target / W + 0.5f
        if (floors > 1 && floorOf(target / W) != floorOf(y.toInt())) { set(gx, gy); return true }
        val dx = gx - x; val dy = gy - y
        val d = hypot(dx, dy)
        val stepLen = speed * biomeAt(x, y).walk * dt
        return if (d <= stepLen) { set(gx, gy); true } else { set(x + dx / d * stepLen, y + dy / d * stepLen); false }
    }

    /** Kürzester Weg; mit [sail] auch über den See der Werft (siehe [ferryFree]). */
    internal fun bfsPath(from: Int, to: Int, sail: Boolean = false): List<Int> {
        if (from == to) return emptyList()
        val lake = if (sail) ferryLake() else null
        val adrift = sail && tiles[from] == Tile.WASSER
        val prev = IntArray(W * H) { -2 }
        val queue = ArrayDeque<Int>()
        prev[from] = -1; queue.add(from)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == to) break
            for ((nx, ny) in neighbors(cur % W, cur / W)) {
                val n = idx(nx, ny)
                if (prev[n] == -2 && (walkable(n) || n == to || (lake != null && tiles[n] == Tile.WASSER && (adrift || lake[n])))) { prev[n] = cur; queue.add(n) }
            }
        }
        if (prev[to] == -2) return emptyList()
        return buildPath(prev, to).drop(1)
    }

    // ---------- Kreaturen ----------

    private fun updateCreatures(dt: Float) {
        // Kopie: Ein Schlag kann neue Kreaturen bringen, etwa einen adoptierten Menschen im Pfotenreich.
        for (c in creatures.toList()) {
            when (c.state) {
                CreatureState.FUSION -> {
                    c.timer -= dt
                    if (c.timer <= 0f) completeFusion(c)
                }
                CreatureState.VERWUNDET -> {
                    if (c.injuredUntilMs == 0L && !waveActive) {
                        c.timer -= dt
                        if (c.timer <= 0f) {
                            c.state = CreatureState.AKTIV; c.hp = c.maxHp
                            c.x = heartX + 0.5f; c.y = heartY - 1.5f
                        }
                    }
                }
                CreatureState.EXPEDITION -> {}
                CreatureState.AKTIV -> updateActiveCreature(c, dt)
            }
        }
    }

    private fun completeFusion(c: Creature) {
        val add = c.pendingAspects
        val (_, chaos) = fusionPreview(c, add)
        c.aspects += add
        c.pendingAspects = emptyList()
        c.state = CreatureState.AKTIV
        c.hp = c.maxHp
        var text = tr("Neue Kreatur: ${c.name}.", "New creature: ${c.name}.")
        if (chaos > 0f && rng.nextFloat() < chaos) {
            val t = Trait.entries[rng.nextInt(Trait.entries.size)]
            c.trait = t
            text += tr("\n\nChaos! Die Bindung hat nicht gehalten. Die Kreatur mutiert: ${t.label}.", "\n\nChaos! The binding didn't hold. The creature mutates: ${t.label}.")
        }
        cards.addLast(Card(tr("Fusion abgeschlossen", "Fusion Complete"), text, if (c.trait?.good == false) CardKind.BAD else CardKind.GOOD, "🧬"))
    }

    private fun updateActiveCreature(c: Creature, dt: Float) {
        if (c.held || c.mind.dizzy > 0f) return
        craftTick(c, dt)
        c.cooldown -= dt * c.mind.haste
        if (c.frenzy > 0) c.frenzy -= dt
        if (c.ward > 0) c.ward -= dt
        if (c.prodCooldown > 0) c.prodCooldown -= dt
        if (c.attackAnim > 0) c.attackAnim -= dt
        boardOrWait(c)
        if (c.isHerald && followOrders(c, dt)) return
        if (wonderErrand(c, dt)) return
        if (heroes.isEmpty()) { if (fillErrand(c, dt) || gearErrand(c, dt)) return } else c.errand = null
        if (c.post >= 0 && manWall(c, dt)) return
        if (heroes.isNotEmpty()) trample(c, dt)
        if (standGuard(c, dt)) return
        if (holdPost(c, dt)) return
        if (heroes.isEmpty()) {
            c.spears = Spears.of(c.body); c.amok = 0f
            c.hp = min(c.maxHp, c.hp + 5f * dt)
            // Bataillone sammeln sich um ihren Bannerträger, sonst gemütlich umherstreifen
            if (c.path.isEmpty()) dropTarget(c).takeIf { it >= 0 }?.let { c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), it, ferryFree(c)) }
            if (c.path.isEmpty()) huntTarget(c).takeIf { it >= 0 }?.let { c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), it, ferryFree(c)).take(8) }
            if (c.path.isEmpty() && keepRank(c, dt, null)) return
            if (c.path.isEmpty()) battalionRallyPoint(c).takeIf { it >= 0 }?.let { c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), it, ferryFree(c)).take(6) }
            if (c.path.isEmpty()) c.path = homePath(c)
            if (c.path.isEmpty()) {
                c.repath -= dt
                if (c.repath <= 0f) {
                    c.repath = 2f + rng.nextFloat() * 3f
                    val tx = (c.x.toInt() + rng.nextInt(5) - 2).coerceIn(1, W - 2)
                    val ty = (c.y.toInt() + rng.nextInt(5) - 2).coerceIn(1, H - 2)
                    if (walkable(tx, ty)) c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), idx(tx, ty)).take(4)
                }
            } else if (moveAlong(c.path.first(), c.speed * (if (c.camp >= 0) 1f else 0.5f), dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) {
                c.path = c.path.drop(1)
            }
            return
        }
        // Wer heilen kann, kümmert sich um den Schwächsten
        if (c.has(Power.HEILEN)) {
            creatures.filter { it.fighting && it !== c && dist(it.x, it.y, c.x, c.y) < 2.5f }
                .minByOrNull { it.hp / it.maxHp }?.let {
                    val healed = min(it.maxHp, it.hp + 4f * dt) - it.hp
                    it.hp += healed
                    if (healed > 0f) gainXp(c, healed * 0.5f)
                }
        }
        // Zielwahl: Heiler zuerst, dann Fernkämpfer, sonst der Nächste – solange sie erreichbar nah sind
        val near = heroes.filter { dist(it.x, it.y, c.x, c.y) <= c.range + 2.5f }
        val own = (if (c.isHerald) herald.orderTarget else null) ?: near.firstOrNull { it.type == HeroType.PRIESTERIN }
            ?: near.filter { it.type.stats.role == Role.FERN }.minByOrNull { dist(it.x, it.y, c.x, c.y) }
            ?: near.minByOrNull { it.hp }
            ?: heroes.filterNot(::beyondGate).ifEmpty { heroes }.minByOrNull { dist(it.x, it.y, c.x, c.y) } ?: return
        // Bataillone nehmen das Ziel ihres Bannerträgers.
        val target = battalionTarget(c, own)
        val d = dist(target.x, target.y, c.x, c.y)
        // Flinke Füße weichen Nahkämpfern aus
        if (c.has(Power.ABSTAND) || c.range >= 3f && (c.isHerald || c.craft != null)) {
            val threat = heroes.filter { it.type.stats.range < 2f }.minByOrNull { dist(it.x, it.y, c.x, c.y) }
            if (threat != null && dist(threat.x, threat.y, c.x, c.y) < 1.2f) {
                val r = retreatTile(tileOf(c.x, c.y), threat.x, threat.y)
                if (r >= 0) {
                    c.path = emptyList()
                    moveAlong(r, c.speed, dt, c.x, c.y) { x, y -> c.x = x; c.y = y }
                    return
                }
            }
        }
        if (throwSpear(c, target, d)) return
        if (d <= c.range + reach(c)) {
            c.path = emptyList()
            c.facing = if (target.x >= c.x) 1f else -1f
            if (c.cooldown <= 0f) {
                val spirit = rollMorale(c)
                if (spirit < 0) { c.cooldown = c.stats.cooldown; return }
                c.cooldown = (if (spirit > 0) 0.15f else 1f) * c.stats.cooldown * (if (c.frenzy > 0) 0.75f else 1f) * (if (c.isHerald) herald.cooldownMult else 1f) * battalionCooldown(c)
                c.attackAnim = 0.25f
                if (Spears.isThrower(c.body) && !c.onWall && c.spears > 0 && --c.spears == 0 && !resupply(c))
                    effects += Effect(EffectKind.TEXT, c.x, c.y - 1f, 0f, 0f, 0xFFE8DCC2.toInt(), 1.2f, 0f, tr("Klingen raus!", "Blades out!"))
                val load = loadAmmo(c)
                val mult = hitMight(c) * load.might() * rollLuck(c) * powerMight(c, target)
                val hits = if (c.trait == Trait.DOPPELSCHLAG) 2 else 1
                repeat(hits) { damageHero(target, c.attack * mult, c.damageType, c) }
                load.afterHit(target)
                craftOnHit(c, target, c.attack * mult * hits)
                // Wirbelhieb: zwei weitere Helden neben dem Ziel nehmen halben Schaden.
                if (c.isHerald && herald.has(HeraldAbility.WIRBEL)) {
                    heroes.filter { it !== target && dist(it.x, it.y, target.x, target.y) < 1.6f }.take(2)
                        .forEach { damageHero(it, c.attack * mult * 0.5f, c.damageType, c) }
                }
                powerStrike(c, target, c.attack * mult * hits)
            }
        } else {
            if (keepRank(c, dt, target)) return
            c.repath -= dt
            if (c.repath <= 0f || c.path.isEmpty()) {
                c.repath = 0.5f
                c.path = bfsPath(idx(c.x.toInt(), c.y.toInt()), idx(target.x.toInt().coerceIn(0, W - 1), target.y.toInt().coerceIn(0, H - 1)), ferryFree(c))
            }
            val sp = c.speed * (if (c.frenzy > 0) 1.3f else 1f) * battalionSpeed(c) * cryBonus(c, 1.2f) * (if (c.isHerald && !herald.auto) HERO_HASTE else 1f) * (if (onRoad(c.x, c.y)) 1.2f else 1f)
            if (c.path.isNotEmpty() && moveAlong(c.path.first(), sp, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) {
                c.path = c.path.drop(1)
            }
        }
    }

    /** Alles, was den Schlag einer Kreatur gerade verstärkt. */
    internal fun hitMight(c: Creature): Float {
        val ember = if (faction.systemKind == FactionSystem.EMBER) 1f + factionMeter * 0.0025f else 1f
        return (if (fanatic) 1.2f else 1f) * (1f + mods.creatureDamage + (if (hasBoon(Boon.BLUTDURST)) 0.15f else 0f)) *
            (if (c.frenzy > 0) 1.3f else 1f) * ember * packBonus(c) * cryBonus(c, 1.3f) * battalionMight(c) * dutyMight(c) * aquaticMight(c) * moodMight(c) * wonderMight() * chantMight(c)
    }

    /** Kriegsruf des Helden: Faktor [f] für alle Kreaturen in seiner Nähe. */
    private fun cryBonus(c: Creature, f: Float): Float {
        if (herald.cry <= 0f) return 1f
        val champ = champion?.takeIf { it.fighting } ?: return 1f
        return if (dist(c.x, c.y, champ.x, champ.y) <= 6f) f else 1f
    }

    /**
     * Der gesteuerte Held geht, wohin du ihn schickst, und schlägt zu, was in Reichweite steht; von selbst läuft er
     * niemandem nach. Selbstständig weicht er schwer verwundet zum Herzstein zurück. true: Der Zug ist damit erledigt.
     */
    private fun followOrders(c: Creature, dt: Float): Boolean {
        val h = herald
        fun walk() {
            val sp = c.speed * cryBonus(c, 1.2f) * (if (h.auto) 1f else HERO_HASTE) * (if (onRoad(c.x, c.y)) 1.2f else 1f)
            if (c.path.isNotEmpty() && moveAlong(c.path.first(), sp, dt, c.x, c.y) { x, y -> if (x != c.x) c.facing = if (x > c.x) 1f else -1f; c.x = x; c.y = y }) c.path = c.path.drop(1)
        }
        if (h.auto) {
            h.orderTarget = null
            if (!h.fleeing && !holdLine && staysBehind(c)) { c.path = emptyList(); return true }
            if (!h.fleeing || heroes.any { dist(it.x, it.y, c.x, c.y) <= c.range } && dist(c.x, c.y, heartX + 0.5f, heartY - 1f) < 2.5f) return false
            if (dist(c.x, c.y, heartX + 0.5f, heartY - 1.5f) < 1.2f) return heroes.none { dist(it.x, it.y, c.x, c.y) <= c.range }
            c.repath -= dt
            if (c.repath <= 0f || c.path.isEmpty()) { c.repath = 0.5f; c.path = bfsPath(tileOf(c.x, c.y), idx(heartX, heartY - 2), ferryFree(c)) }
            walk()
            return true
        }
        if (h.orderTarget?.let { it !in heroes } == true) h.orderTarget = null
        if (h.order >= 0) {
            if (c.path.isEmpty()) h.order = -1 else { walk(); return true }
        }
        if (h.orderTarget != null) return false
        h.orderTarget = heroes.filter { dist(it.x, it.y, c.x, c.y) <= c.range + 0.6f }.minByOrNull { it.hp }
        if (h.orderTarget != null) return false
        c.path = emptyList()
        c.hp = min(c.maxHp, c.hp + (if (heroes.isEmpty()) 5f else 1f) * dt)
        return true
    }

    /** Für Bataillonsfähigkeiten: ein Treffer wie ein normaler Angriff. */
    internal fun strikeHero(h: Hero, amount: Float, type: DamageType, source: Creature?) = damageHero(h, amount, type, source)

    internal fun hurtHero(h: Hero, amount: Float, type: DamageType) = damageHero(h, amount, type, null)

    private fun damageHero(h: Hero, amount: Float, type: DamageType, source: Creature?) {
        if (source == null) hitHero(h, amount, type, null)
        else dealing(if (source.isHerald) Dealer.HAUPTHELD else Dealer.TRUPPE) { hitHero(h, amount, type, source) }
    }

    private fun hitHero(h: Hero, amount: Float, type: DamageType, source: Creature?) {
        val dmg = amount * DamageTable.factor(type, h.type.stats.armor) * biomeAt(h.x, h.y).damage(type) * trinketStrike(source, h) * grudgeFactor(h, type) * twistFactor(h, type)
        if (dmg <= 0f) return
        tallyHit(h, dmg, source)
        h.hp -= dmg
        countHit(dmg, type, source)
        if (dmg >= 5f && looseRng.nextInt(3) == 0) stain(h.x, h.y, Gore.of(h), 1)
        if (source != null) trinketHit(source, h)
        if (h.hp <= 0f && heroes.contains(h)) trinketSaves(h)
        lichtwacht.recordHit(tileOf(h.x, h.y), dmg)
        val color = type.color
        if (source != null) effects += Effect(EffectKind.HIT, source.x, source.y, h.x, h.y, color, 0.2f, type = type, missile = if (type == DamageType.STICH && (Spears.isThrower(source.body) || Spears.isVolley(source.body))) Missile.SPEER else null)
        effects += Effect(EffectKind.TEXT, h.x + rng.nextFloat() * 0.4f - 0.2f, h.y - 0.4f, 0f, 0f, color, 0.7f, 0f, dmg.toInt().coerceAtLeast(1).toString())
        if (source != null && heroes.contains(h)) gainXp(source, dmg)
        if (source != null && h.hp > 0f) sideEffect(h, dmg, type)
        val reaction = reactionOf(h, type)
        if (type == DamageType.FROST) h.chill = Reaction.CHILL
        if (reaction != null && h in heroes) react(h, reaction, dmg)
        if (h.hp <= 0f && heroes.contains(h) && escapes(h, type)) return
        if (h.hp <= 0f && heroes.contains(h)) {
            lichtwacht.recordDeath(tileOf(h.x, h.y))
            lichtwacht.recordProgress(h.type, progressOf(h))
            heroes.remove(h)
            fallenHero(h, type, source)
            grudgeEnds(h, source)
            twistFall(h)
            specialistFalls(h, type)
            chiefFalls(h)
            witnessDeath(h)
            trinketFall(h, source)
            heroesSlain++
            adopt(h)
            battalionKill(source)
            craftLoot(source)
            if (source?.isHerald == true) { herald.kills++; if (herald.kills == 40 || herald.kills == 50) checkHeroGrowth() }
            val moon = if (bloodMoon) 2f else 1f
            val bounty = (if (h.boss) 150f else 8f) * moon * (h.twist?.bounty ?: 1f)
            gold += bounty
            if (hasBoon(Boon.SEELENZUG)) essence += 4f
            effects += Effect(EffectKind.DEATH, h.x, h.y, 0f, 0f, 0xFFE0E8FF.toInt(), 0.6f, 0.6f)
            effects += Effect(EffectKind.TEXT, h.x, h.y - 0.8f, 0f, 0f, 0xFFFFD040.toInt(), 1.2f, 0f, "+${bounty.toInt()} Gold")
            source?.let { gainXp(it, 25f) }
            // Gemetzel: Helden kurz nacheinander gefällt
            streak = if (streakTimer > 0f) streak + 1 else 1
            streakTimer = Balance.STREAK_SECONDS
            if (streak >= 3) {
                val bonus = 5f * streak
                gold += bonus
                bestStreak = max(bestStreak, streak)
                streakEvents++
                effects += Effect(EffectKind.TEXT, h.x, h.y - 1.4f, 0f, 0f, 0xFFFF5040.toInt(), 1.6f, 0f, tr("Gemetzel ×$streak  +${bonus.toInt()}", "Carnage ×$streak  +${bonus.toInt()}"))
            }
            addDream((if (h.boss) 40f else 6f) * moon)
            if (faction.systemKind == FactionSystem.EMBER) factionMeter = (factionMeter + if (h.boss) 25f else 4f).coerceAtMost(100f)
        }
    }

    /** Pfotenreich: Manch besiegter Mensch bekommt ein Halsband, ein Körbchen und einen neuen Namen. */
    private fun adopt(h: Hero) {
        if (faction == Faction.AEGYPTEN) { gold += DEATH_FEE; return }
        if (faction != Faction.PFOTENREICH || h.boss || h.look != null || h.gear != null) return
        if (creatures.count { it.body == Body.PFOT_MENSCH } >= MAX_PETS || rng.nextInt(ADOPT_ONE_IN) != 0) return
        val name = PET_NAMES[rng.nextInt(PET_NAMES.size)]
        val pet = spawnCreature(Body.PFOT_MENSCH).also { it.x = h.x; it.y = h.y }
        effects += Effect(EffectKind.TEXT, pet.x, pet.y - 1.2f, 0f, 0f, 0xFFFFD9A0.toInt(), 2f, 0f, tr("Adoptiert: ${bi(name)}!", "Adopted: ${bi(name)}!"))
        log(tr("${h.type.label} trägt jetzt Halsband und heißt ${bi(name)}. Braver Mensch!", "The ${h.type.label} now wears a collar and answers to ${bi(name)}. Good human!"))
    }

    /** Nebenwirkung der Schadensart, wenn eine Kreatur zuschlägt. */
    private fun sideEffect(h: Hero, dmg: Float, type: DamageType) {
        when (type) {
            DamageType.FROST -> h.slow = max(h.slow, 1.2f)
            DamageType.GIFT -> h.poison = 4f
            DamageType.WUCHT -> if (!h.boss && rng.nextInt(8) == 0) h.stun = max(h.stun, 0.6f)
            DamageType.SCHALL -> if (!h.boss && rng.nextInt(12) == 0) h.confused = max(h.confused, 1f)
            DamageType.BLITZ -> heroes.filter { it !== h && dist(it.x, it.y, h.x, h.y) < 1.8f }.minByOrNull { dist(it.x, it.y, h.x, h.y) }?.let {
                effects += Effect(EffectKind.HIT, h.x, h.y, it.x, it.y, type.color, 0.25f, type = type)
                damageHero(it, dmg * 0.35f, type, null)
            }
            else -> {}
        }
    }

    /** Heiliges brennt Untote, Dämonen und Geister härter, alle anderen weniger. */
    private fun holyFactor(c: Creature, type: DamageType): Float =
        if (type != DamageType.HEILIG) 1f else if (c.body.faction == Faction.UNTOTE || c.body.faction == Faction.DAEMONEN || c.body.faction == Faction.GRAB) 1.25f else 1f

    internal fun damageCreature(c: Creature, amount: Float, type: DamageType, source: Hero?) {
        if (rng.nextFloat() < c.dodge || slipsThrough(c, type)) return
        val dmg = amount * (if (source != null) weekNow?.foe ?: 1f else 1f) * (1f - (c.craft?.guard ?: 0f)) * (1f - (c.arms?.guard ?: 0f) - (c.mail?.guard ?: 0f)) * (if (c.ward > 0f) 0.6f else 1f) * DamageTable.factor(type, c.armor) * holyFactor(c, type) * defenseShield(c.x, c.y) * biomeAt(c.x, c.y).damage(type) * strategistShield(c) * battalionGuard(c, source) * dutyGuard(c) * sentryGuard(c) * powerGuard(c) * (if (c.isHerald && herald.stone > 0f) 0.4f else 1f) * (if (onRoad(c.x, c.y)) 0.95f else 1f) / (1f + mods.creatureArmor) * (if (c.onWall) Defenses.WALL_COVER else 1f) * (if (c.posted && wallPart(c.post) == WallPart.HURDE) Walls.HURDE_COVER else 1f)
        val force = trinketStrike(source, c)
        if (force <= 0f) return
        c.hp -= dmg * force
        if (dmg >= 5f && looseRng.nextInt(3) == 0) stain(c.x, c.y, Gore.of(c.body), 1)
        if (source != null) trinketHit(source, c)
        if (c.hp <= 0f && battalionUnbreakable(c)) c.hp = 1f
        if (c.hp <= 0f) trinketSaves(c)
        if (c.hp <= 0f) returns(c)
        if (c.hp <= 0f && c.isHerald) {
            val back = when {
                herald.has(HeraldAbility.EISERN) && herald.ironWave != waveIndex -> { herald.ironWave = waveIndex; 0.25f }
                herald.has(HeraldAbility.FAEHRMANN) && !herald.ferryUsed -> { herald.ferryUsed = true; 1f }
                else -> 0f
            }
            if (back > 0f) {
                c.hp = c.maxHp * back
                herald.falls++
                checkHeroGrowth()
                effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFFE060.toInt(), 1f, 2f)
                log(tr("${herald.name} trotzt dem Tod!", "${herald.name} defies death!"))
            }
        }
        if (source != null) lichtwacht.recordDealt(source.type, dmg)
        if (source != null) {
            effects += Effect(EffectKind.HIT, source.x, source.y, c.x, c.y, 0xFFE0E8FF.toInt(), 0.2f, type = source.type.stats.damageType)
            if (c.reflect > 0f && dist(source.x, source.y, c.x, c.y) < 1.6f) dealing(if (c.isHerald) Dealer.HAUPTHELD else Dealer.TRUPPE) { damageHero(source, dmg * c.reflect, DamageType.FEUER, null) }
        }
        effects += Effect(EffectKind.TEXT, c.x + rng.nextFloat() * 0.4f - 0.2f, c.y - 0.4f, 0f, 0f, 0xFFFF6060.toInt(), 0.7f, 0f, dmg.toInt().coerceAtLeast(1).toString())
        if (c.hp <= 0f && c.has(Power.AUFERSTEHUNG) && !c.revived) {
            // Der Phönix steht einmal aus der eigenen Asche wieder auf.
            c.revived = true
            c.hp = c.maxHp * 0.6f
            c.attackAnim = 0f
            effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFF9A40.toInt(), 1.2f, 2f)
            effects += Effect(EffectKind.TEXT, c.x, c.y - 1.2f, 0f, 0f, 0xFFFF9A40.toInt(), 2f, 0f, tr("Auferstehung!", "Reborn!"))
            log(tr("Der Phönix verbrennt und erhebt sich aus seiner Asche.", "The phoenix burns and rises from its ashes."))
            cards.addLast(Card(
                tr("Der Phönix erhebt sich", "The Phoenix Rises"),
                tr("Er steht einmal mit 60 % Leben wieder auf. Ein zweiter Fall bleibt endgültig, bis die Wunde verheilt.", "It rises once at 60 % health. A second fall is final until the wound heals."),
                CardKind.GOOD, "🔥",
            ))
            return
        }
        if (c.hp <= 0f) {
            c.hp = 0f
            effects += Effect(EffectKind.DEATH, c.x, c.y, 0f, 0f, 0xFF60E060.toInt(), 0.6f, 0.6f)
            c.state = CreatureState.VERWUNDET
            c.timer = Balance.WOUNDED_SECONDS
            c.path = emptyList()
            stats.lossEvents++
            source?.felled = c.name
            mournFallen(c)
            fallenCreature(c, type, source)
            lastBang(c)
            trinketFall(c, source)
            if (c.isHerald) {
                herald.falls++
                gameOver = true
                cards.addLast(Card(
                    tr("${herald.name} ist gefallen", "${herald.name} Has Fallen"),
                    tr("Dein Held ist tot, und mit ihm zerbricht der Bund. Die Partie ist zu Ende.", "Your hero is dead, and the Covenant breaks with him. The game is over."),
                    CardKind.MAJOR, "💀",
                ))
            } else log(tr("${c.body.label} ist verwundet.", "${c.body.label} is wounded."))
        }
    }

    // ---------- Helden ----------

    // Kostenfelder je Vorsicht (siehe Lichtwacht). Index 0 = ohne Gefahr, zum Messen des Fortschritts.
    private val fields = HashMap<Float, FloatArray>()
    private fun fieldFor(caution: Float): FloatArray = fields.getOrPut(caution) { FloatArray(W * H) { Float.MAX_VALUE } }
    private var gateDistance = 1f

    private fun computeHeroFields() {
        val cautions = heroes.map { Lichtwacht.caution(it.type) }.toSet() + 0f
        for (c in cautions) lichtwacht.field(this, c, fieldFor(c))
        gateDistance = max(1f, fieldFor(0f)[idx(gateX, gateY)])
    }

    /** 0 = am Tor, 1 = am Herzstein. */
    internal fun progressOf(h: Hero): Float {
        val d = fieldFor(0f).getOrNull(tileOf(h.x, h.y)) ?: return 0f
        return if (d == Float.MAX_VALUE) 0f else (1f - d / gateDistance).coerceIn(0f, 1f)
    }

    internal fun tileOf(x: Float, y: Float) = idx(x.toInt().coerceIn(0, W - 1), y.toInt().coerceIn(0, H - 1))

    /** Das nächste begehbare Feld für jemanden, der im Fels steckt. Sonst käme niemand an ihn heran und die Welle endete nie. */
    internal fun outOfRock(x: Float, y: Float): Int? {
        val cx = x.toInt(); val cy = y.toInt()
        for (r in 1..8) (cy - r..cy + r).flatMap { ny -> (cx - r..cx + r).map { it to ny } }
            .filter { (nx, ny) -> max(abs(nx - cx), abs(ny - cy)) == r && walkable(nx, ny) && floorOf(ny) == floorOf(cy) }
            .minByOrNull { (nx, ny) -> dist(nx + 0.5f, ny + 0.5f, x, y) }?.let { (nx, ny) -> return idx(nx, ny) }
        return null
    }

    private fun stepHero(h: Hero, target: Int, speed: Float, dt: Float) =
        moveAlong(target, speed, dt, h.x, h.y) { x, y -> if (x != h.x) h.facing = if (x > h.x) 1f else -1f; h.x = x; h.y = y }

    /** Rückstoß: [h] landet ein Feld weiter von [c] weg, wenn dort Platz ist. */
    internal fun knockBack(h: Hero, c: Creature) {
        val r = retreatTile(tileOf(h.x, h.y), c.x, c.y)
        h.stun = max(h.stun, 0.4f)
        if (r < 0) return
        h.x = r % W + 0.5f; h.y = r / W + 0.5f; h.wanderTarget = -1
        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFE0D0B0.toInt(), 0.25f, 0.6f)
    }

    /** Nachbarfeld, das am weitesten von [fx],[fy] wegführt (zum Zurückweichen). */
    private fun retreatTile(tile: Int, fx: Float, fy: Float): Int {
        var best = -1; var bestD = dist(tile % W + 0.5f, tile / W + 0.5f, fx, fy)
        for ((nx, ny) in neighbors(tile % W, tile / W)) {
            val n = idx(nx, ny)
            if (!walkable(n)) continue
            val d = dist(nx + 0.5f, ny + 0.5f, fx, fy)
            if (d > bestD + 0.2f) { bestD = d; best = n }
        }
        return best
    }

    private fun updateHeroes(dt: Float) {
        if (heroes.isEmpty()) return
        fieldTimer -= dt
        if (fieldTimer <= 0f || fields.isEmpty()) { fieldTimer = 0.5f; computeHeroFields() }
        // Zusammenhalt: Wer weit vor der Gruppe ist, wartet.
        // Kult-Trupps und Lichtwacht halten je für sich zusammen.
        // Wer aus einer anderen Treppe kommt, gehört zu einem anderen Trupp.
        fun squadOf(h: Hero) = if (h.npc) -2 else h.stair
        val squads = heroes.groupBy(::squadOf).mapValues { (_, hs) -> hs.map { progressOf(it) }.average().toFloat() }
        val healer = heroes.firstOrNull { it.type.healPerSec > 0f && it.type == HeroType.PRIESTERIN }
        // „Katze“: Kreaturen unter Dach (auf Raumfeldern) sind für Helden nicht erreichbar.
        val fighters = creatures.filter { it.fighting && !sheltered(it) }
        val banners = heroes.filter { it.type == HeroType.BANNER }
        val dreadful = fighters.filter { it.has(Power.FURCHTAURA) }
        for (h in heroes.toList()) {
            if (h !in heroes) continue
            h.cooldown -= dt * h.mind.haste
            if (h.slow > 0) h.slow -= dt
            if (h.healBlock > 0) h.healBlock -= dt
            if (h.hexed > 0) h.hexed -= dt
            if (h.chill > 0) h.chill -= dt
            if (h.wet > 0) h.wet -= dt
            if (h.react > 0) h.react -= dt
            if (h.burn > 0f) {
                h.burn -= dt
                h.burnTick -= dt
                if (h.burnTick <= 0f) { h.burnTick = 0.5f; dealing(h.lastDealer) { damageHero(h, 5f * craftGrowth, DamageType.FEUER, null) } }
                if (h !in heroes) continue
            }
            if (h.poison > 0f) {
                h.poison -= dt
                h.poisonTick -= dt
                if (h.poisonTick <= 0f) { h.poisonTick = 1f; dealing(h.lastDealer) { damageHero(h, max(3f * craftGrowth, h.venom), DamageType.GIFT, null) } }
                if (h.poison <= 0f) h.venom = 0f
                if (h !in heroes) continue
            }
            if (h.confused > 0) h.confused -= dt
            if (h.cursed > 0) h.cursed -= dt
            if (h.attackAnim > 0) h.attackAnim -= dt
            if (h.stun > 0) { h.stun -= dt; continue }
            if (h.blind > 0) { h.blind -= dt; continue }
            val stats = h.type.stats
            if (h.boss) { updateAldric(h, dt); if (h !in heroes) continue }
            val inspired = underBanner(h, banners)
            val atk = stats.attack * h.atk * wonderFoeMight() * (if (inspired) Specialists.BANNER_MIGHT else 1f) * (if (h.enraged) 1.5f else 1f) * (if (h.hexed > 0f) 0.1f else 1f) * heroDread(h, dreadful, ::dist)
            val cd = stats.cooldown * (if (h.enraged) 0.7f else 1f)
            if (h.type.healPerSec > 0f && h.healBlock <= 0f) {
                heroes.filter { dist(it.x, it.y, h.x, h.y) < 3f }.minByOrNull { it.hp / it.maxHp }
                    ?.let { it.hp = min(it.maxHp, it.hp + h.type.healPerSec * dt * heroHealFactor) }
            }
            if (!walkable(tileOf(h.x, h.y))) outOfRock(h.x, h.y)?.let { h.x = it % W + 0.5f; h.y = it / W + 0.5f; h.wanderTarget = -1 }
            val tile = tileOf(h.x, h.y)
            if (tile != h.lastTile) { h.lastTile = tile; triggerTrap(h, tile) }
            if (h !in heroes) continue
            val speed = stats.speed * (h.gear?.speed ?: 1f) * (if (h.slow > 0) 0.5f else 1f) * (if (h.enraged) 1.3f else 1f) * (h.twist?.speed ?: h.chief?.speed ?: 1f) * trinketPace(h) * h.mind.haste * (if (inspired) Specialists.BANNER_PACE else 1f)
            if (h.confused > 0f) {
                // Ein Ziel aus einer früheren Verwirrung läge weit weg, und der Weg dorthin führte quer durch den Fels.
                if (h.wanderTarget < 0 || !walkable(h.wanderTarget) || abs(h.wanderTarget % W - tile % W) + abs(h.wanderTarget / W - tile / W) > 1) {
                    val opts = neighbors(tile % W, tile / W).map { idx(it.first, it.second) }.filter { walkable(it) }
                    h.wanderTarget = if (opts.isEmpty()) tile else opts[rng.nextInt(opts.size)]
                }
                if (stepHero(h, h.wanderTarget, speed, dt)) h.wanderTarget = -1
                continue
            }
            // Nahkämpfer kommen an niemanden heran, der oben auf der Mauer steht.
            val fighters = if (stats.range < 2f) fighters.filter { !it.posted } else fighters
            if (h.gear != null && siegeStep(h, dt)) continue
            val engine = h.gear == SiegeGear.TURM || h.gear == SiegeGear.RAMME
            val nearest = fighters.minByOrNull { dist(it.x, it.y, h.x, h.y) }
            val nearestD = nearest?.let { dist(it.x, it.y, h.x, h.y) } ?: 99f

            // Fernkämpfer und Heiler weichen Nahkämpfern aus.
            val fragile = stats.role == Role.FERN || stats.role == Role.STUETZE
            if (fragile && nearest != null && nearestD < 1.3f && nearest.range < 2f) {
                val r = retreatTile(tile, nearest.x, nearest.y)
                if (r >= 0) { stepHero(h, r, speed, dt); continue }
            }
            // Angreifen: Fokus auf das schwächste Ziel in Reichweite.
            val inRange = if (engine) emptyList() else fighters.filter { dist(it.x, it.y, h.x, h.y) <= stats.range }
            // Wer spottet, zieht die Hiebe auf sich.
            val target = (inRange.filter { it.has(Power.SPOTT) }.ifEmpty { inRange }).minByOrNull { it.hp / it.maxHp }
            if (target != null && stats.role != Role.STUETZE) {
                h.facing = if (target.x >= h.x) 1f else -1f
                if (h.cooldown <= 0f) {
                    h.cooldown = cd; h.attackAnim = 0.25f
                    damageCreature(target, atk, stats.damageType, h)
                }
                continue
            }
            if (target != null && h.cooldown <= 0f) {
                // Priesterin: schwacher Feuerstoß, bleibt aber in Bewegung
                h.cooldown = stats.cooldown; h.attackAnim = 0.25f
                damageCreature(target, stats.attack * (if (h.hexed > 0f) 0.1f else 1f), stats.damageType, h)
            }
            // Bauten und Räume sind angreifbar: Steht etwas in Reichweite, wird es zerschlagen.
            val struct = structureTarget(tile, stats.range)
            if (struct >= 0) {
                h.facing = if (struct % W + 0.5f >= h.x) 1f else -1f
                if (h.cooldown <= 0f) {
                    h.cooldown = cd; h.attackAnim = 0.25f
                    // Belagerung: Ein Treffer bricht einen spürbaren Teil heraus, nicht ein paar Prozentpunkte.
                    damageStructure(struct, siegeDamage(struct, h), h)
                }
                continue
            }
            val field = fieldFor(Lichtwacht.caution(h.type))
            if (field[tile] == 0f) {
                if (h.cooldown <= 0f) {
                    h.cooldown = cd
                    h.attackAnim = 0.25f
                    heartHp -= atk
                    lichtwacht.recordDealt(h.type, atk)
                    effects += Effect(EffectKind.HIT, h.x, h.y, heartX + 0.5f, heartY + 0.5f, 0xFFFF4040.toInt(), 0.2f)
                    if (heartHp <= 0f) {
                        gameOver = true
                        // Mehrspieler: Wer den letzten Schlag führt, hat das Dorf eingenommen.
                        if (versus && h.npc && h.band >= 0) { fallenTo = h.band % Warfront.INVADER_BAND; matchWinner = fallenTo }
                        if (fallenTo >= 0) cards.addLast(Card(tr("Dein Dorf ist eingenommen", "Your Village Is Taken"),
                            tr("${peerName(fallenTo)} hat deinen Herzstein zerschlagen. Die Partie ist verloren.", "${peerName(fallenTo)} shattered your Heartstone. The match is lost."), CardKind.MAJOR))
                        else cards.addLast(Card(tr("Der Herzstein ist gefallen", "The Heartstone Has Fallen"), tr("Die Lichtwacht hat den Herzstein zerschlagen. Der Schläfer dreht sich weg – diesmal.", "The Lightwatch has shattered the Heartstone. The Sleeper turns away – this time."), CardKind.MAJOR))
                    }
                }
                continue
            }
            // Heiler bleibt hinter der Front, Verwundete ziehen sich zum Heiler zurück.
            val prog = progressOf(h)
            val groupProgress = squads[squadOf(h)] ?: prog
            // Nur solange noch jemand vorangeht: Sonst stünden die letzten Priesterinnen für immer herum.
            if (h.type == HeroType.PRIESTERIN && heroes.any { it.type != HeroType.PRIESTERIN && squadOf(it) == squadOf(h) } && prog > groupProgress - 0.03f) continue
            if (healer != null && healer !== h && h.hp < stats.hp * 0.3f && dist(healer.x, healer.y, h.x, h.y) > 1.5f) {
                val r = retreatTile(tile, 2 * h.x - healer.x, 2 * h.y - healer.y)
                if (r >= 0) { stepHero(h, r, speed, dt); continue }
            }
            if (prog > groupProgress + 0.18f && nearestD > 3f) continue
            // Dem gelernten Kostenfeld folgen
            var best = -1; var bestD = field[tile]
            for ((nx, ny) in neighbors(tile % W, tile / W)) {
                val n = idx(nx, ny)
                if (field[n] < bestD) { bestD = field[n]; best = n }
            }
            if (best >= 0) stepHero(h, best, speed, dt)
        }
    }

    internal fun triggerTrap(h: Hero, i: Int) {
        if (trap[i] < 0 || trapUses[i] <= 0) return
        val t = TrapType.entries[trap[i]]
        if (t.grand != null) return
        if (h.type == HeroType.SPRENGMEISTER) { disarm(h, i); return }
        trapUses[i]--
        if (trapUses[i] <= 0) mapVersion++
        effects += Effect(EffectKind.SPELL, i % W + 0.5f, i / W + 0.5f, 0f, 0f, 0xFFFFA040.toInt(), 0.4f, 0.7f)
        val m = trapMult * t.power
        dealing(Dealer.FALLEN) { blaming(Fatality.of(t.effect)) { when (t.effect) {
            TrapEffect.SPIKES -> damageHero(h, 30f * m, DamageType.STICH, null)
            TrapEffect.SPARK -> { h.slow = 3f; damageHero(h, 8f * m, DamageType.FEUER, null) }
            TrapEffect.MIST -> { h.confused = 4f; h.wanderTarget = -1 }
            TrapEffect.CHAIN -> { h.stun = max(h.stun, 2.5f); damageHero(h, 6f * m, DamageType.HIEB, null) }
            TrapEffect.BURN -> { h.burn = max(h.burn, 3f); h.burnTick = 0f; damageHero(h, 6f * m, DamageType.FEUER, null) }
            TrapEffect.SNARE -> { h.stun = max(h.stun, 2f); h.healBlock = max(h.healBlock, 5f); damageHero(h, 4f * m, DamageType.DUNKEL, null) }
            TrapEffect.PITCH -> {
                h.slow = max(h.slow, 5f)
                // Ein Feuerkorb oder Feuerbecken in der Nähe entzündet das Pech sofort.
                if (braziers(i % W + 0.5f, i / W + 0.5f, 5f)) {
                    effects += Effect(EffectKind.SPELL, i % W + 0.5f, i / W + 0.5f, 0f, 0f, 0xFFFF8030.toInt(), 0.8f, 1.5f)
                    h.burn = max(h.burn, 4f); h.burnTick = 0f
                    heroes.filter { it !== h && dist(it.x, it.y, h.x, h.y) < 1.2f }.forEach { it.burn = max(it.burn, 4f); it.burnTick = 0f }
                    damageHero(h, 12f * m, DamageType.FEUER, null)
                } else damageHero(h, 2f * m, DamageType.HIEB, null)
            }
            TrapEffect.GRAND -> {}
            TrapEffect.FROST -> { h.stun = max(h.stun, 1f); h.slow = max(h.slow, 4f); damageHero(h, 8f * m, DamageType.FROST, null) }
        } } }
    }

    /** Steht ein Feuerkorb oder Feuerbecken in Reichweite [r] von (x, y)? */
    internal fun braziers(x: Float, y: Float, r: Float): Boolean {
        for (j in building.indices) {
            if (building[j] < 0 || !BuildingType.entries[building[j]].lightsPitch) continue
            if (dist(x, y, j % W + 0.5f, j / W + 0.5f) < r) return true
        }
        return false
    }

    internal val trapMult: Float get() = (if (hasBoon(Boon.DORNEN)) 1.5f else 1f) * (1f + mods.trap) * craftGrowth
    /** Sichtbares Abzeichen an Wehrbauten: eine Stufe je fünf Wellen, höchstens vier. */
    val craftRank: Int get() = (waveIndex / 5).coerceIn(0, 4)
    /** Fallen, Türme, Geschütze und Zauber lernen mit: Helden werden von Welle zu Welle zäher, fester Schaden wäre bald wirkungslos. */
    val craftGrowth: Float get() = 1f + Balance.CRAFT_PER_WAVE * waveIndex

    private var towerTimer = 0f
    private fun updateTowers(dt: Float) {
        if (heroes.isEmpty()) return
        towerTimer -= dt
        if (towerTimer > 0f) return
        towerTimer = if (hasBoon(Boon.WACHE)) 0.75f else 1.5f
        for (i in building.indices) {
            if (building[i] != BuildingType.WACHTURM.ordinal) continue
            val x = i % W + 0.5f; val y = i / W + 0.5f
            val h = heroes.minByOrNull { dist(it.x, it.y, x, y) } ?: return
            if (dist(h.x, h.y, x, y) <= 3.5f) {
                effects += Effect(EffectKind.HIT, x, y, h.x, h.y, 0xFFB060FF.toInt(), 0.25f)
                dealing(Dealer.BAUTEN) { damageHero(h, 6f * craftGrowth, DamageType.DUNKEL, null) }
            }
        }
    }

    // ---------- Bruder Aldric ----------

    private fun updateAldric(h: Hero, dt: Float) {
        h.chief?.let { updateChief(h, it, dt); return }
        if (!h.enraged && h.hp < h.maxHp * 0.5f) {
            h.enraged = true
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFFE080.toInt(), 0.9f, 2.5f)
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.2f, 0f, 0f, 0xFFFFE080.toInt(), 1.8f, 0f, tr("Für die sieben Siegel!", "For the seven seals!"))
            cards.addLast(Card(tr("Aldric schwört beim Licht", "Aldric Swears by the Light"), tr("„Für die sieben Siegel!“ Bruder Aldric schlägt nun schneller und härter zu – und läuft auf den Herzstein zu.", "“For the seven seals!” Brother Aldric now strikes faster and harder – and charges the Heartstone."), CardKind.BAD, "👑"))
        }
        h.pulseTimer -= dt
        if (h.pulseTimer > 0f) return
        h.pulseTimer = if (h.enraged) 5f else 7f
        pulseEvents++
        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFFF0B0.toInt(), 0.7f, 3f)
        for (o in heroes) if (o !== h && o.healBlock <= 0f && dist(o.x, o.y, h.x, h.y) < 3f) o.hp = min(o.maxHp, o.hp + 35f * heroHealFactor)
        for (c in creatures.toList()) if (c.fighting && !sheltered(c) && dist(c.x, c.y, h.x, h.y) < 2.2f) damageCreature(c, 12f, DamageType.FEUER, h)
    }

    // ---------- Erfahrung ----------

    internal fun gainXp(c: Creature, amount: Float) {
        if (c.isHerald) {
            val had = herald.abilities
            val gained = herald.addXp(amount * Herald.XP_PER_DAMAGE * herald.xpMult)
            if (gained <= 0) return
            applyChampionStats()
            c.hp = min(c.maxHp, c.hp + c.maxHp * 0.25f)
            levelEvents++
            heraldEvents++
            effects += Effect(EffectKind.TEXT, c.x, c.y - 1.2f, 0f, 0f, 0xFFFFD040.toInt(), 1.6f, 0f, tr("Vorbote Stufe ${herald.level}!", "Herald level ${herald.level}!"))
            val fresh = herald.abilities - had.toSet()
            heraldPointsHint = true
            cards.addLast(Card(
                tr("Der Vorbote steigt auf: Stufe ${herald.level}", "The herald rises: level ${herald.level}"),
                tr("Er heilt sich um ein Viertel seines Lebens und fasst jetzt ${herald.warbandCap} Einheiten im Gefolge. ${herald.freePoints} Disziplinpunkte sind zu vergeben (Menü → Held).", "He heals a quarter of his health and now holds ${herald.warbandCap} units in his retinue. ${herald.freePoints} discipline points to assign (menu → hero).") +
                    if (fresh.isEmpty()) "" else "\n\n" + tr("Neue Fähigkeit: ", "New ability: ") + fresh.joinToString(", ") { it.label },
                CardKind.GOOD, "🚩",
            ))
            return
        }
        val before = c.level
        val oldMax = c.maxHp
        c.xp += amount
        if (c.level > before) {
            c.hp += c.maxHp - oldMax
            levelEvents++
            rejoice(c, "Beförderung! Mit Helm und allem!|Promotion! Helmet and all!")
            effects += Effect(EffectKind.TEXT, c.x, c.y - 1.2f, 0f, 0f, 0xFFFFD040.toInt(), 1.6f, 0f, "${c.rankName}!")
            cards.addLast(Card(tr("${c.body.label} steigt auf: ${c.rankName}", "${c.body.label} ranks up: ${c.rankName}"),
                tr("Kampferfahrung macht stark: jetzt Stufe ${c.level + 1} von ${Veterancy.names.size}, +${12 * c.level} % Leben und Schaden.", "Battle makes strong: now level ${c.level + 1} of ${Veterancy.names.size}, +${12 * c.level} % health and damage.") +
                    (if (c.level >= 2) tr("\nAuf Expeditionen zählt die Kreatur mehr.", "\nIt now counts for more on expeditions.") else ""), CardKind.GOOD, "🎖"))
        }
    }

    // ---------- Träume ----------

    /** Segen auf die Werte der Kreaturen legen. */
    fun applyBoonStats() {
        val hm = (if (hasBoon(Boon.ZAEHE)) 1.2f else 1f) * (1f + skillValue(PlayerSkill.KRAFTBRUEHE))
        val sm = (if (hasBoon(Boon.FLINK)) 1.15f else 1f) * (1f + skillValue(PlayerSkill.LEICHTFUSS))
        for (c in creatures) {
            if (c.hpMult != hm) { val f = c.hp / c.maxHp; c.hpMult = hm; c.hp = f * c.maxHp }
            c.speedMult = sm
        }
    }

    /** Füllt den Traum des Schläfers; ist er voll, gibt es eine Wahl aus zwei Segen. */
    fun addDream(v: Float) {
        dream = min(Balance.DREAM_MAX, dream + v)
        if (dream < Balance.DREAM_MAX || dreamChoices.isNotEmpty()) return
        val open = Boon.entries.filter { it !in boons }
        dream = 0f
        if (open.isEmpty()) { essence += 30f; log(tr("Der Schläfer träumt von nichts Neuem. +30 Essenz.", "The Sleeper dreams of nothing new. +30 essence.")); return }
        dreamChoices = open.shuffled(rng).take(2)
        cards.addLast(Card(tr("Der Schläfer träumt", "The Sleeper Dreams"), tr("Im Schlaf murmelt Ysh’gorath. Zwei Träume ringen um Wirklichkeit – wähle einen.", "Ysh’gorath murmurs in his sleep. Two dreams wrestle to become real – choose one."), CardKind.GOOD, "💤"))
    }

    fun chooseDream(b: Boon): String? {
        if (b !in dreamChoices) return tr("Dieser Traum ist verflogen.", "That dream has faded.")
        boons += b
        dreamChoices = emptyList()
        if (b == Boon.STEINHERZ) heartHp += 150f
        applyBoonStats()
        log(tr("Traum erfüllt: ${b.label}", "Dream fulfilled: ${b.label}"))
        return null
    }

    fun dist(x1: Float, y1: Float, x2: Float, y2: Float) = hypot(x1 - x2, y1 - y2)
}
