package de.taymaerz.abyssal.core

import kotlin.math.min
import kotlin.random.Random

/**
 * Krieg der Dörfer: ein kleiner Hot-Seat-Mehrspielermodus für 2 bis 12 Spieler auf einem Gerät.
 *
 * Jeder Spieler führt ein Dorf seiner Fraktion, wählt zu Beginn **drei Einheiten** aus seiner Schar und
 * ist dann reihum am Zug: entweder ein anderes Dorf angreifen, mustern (heilen, Palisade flicken) oder
 * einen gefallenen Krieger zurückholen. Ein Dorf fällt, wenn die Palisade gebrochen **und** kein Krieger
 * mehr steht; wer zuletzt steht, gewinnt.
 *
 * Die Simulation ist rein und deterministisch ([seed]) – kein Netzwerk, kein Server, keine Android-Teile.
 */
class VillageWar(var seed: Long = System.currentTimeMillis(), val rules: Rules = Rules()) {

    /** Wie schwer die KI spielt. Gehört zu den Regeln, weil online jedes Gerät KI-Züge rechnen darf. */
    enum class AiLevel { EASY, NORMAL, HARD }

    /**
     * Spielregeln, die alle Geräte kennen müssen. Online liegen sie als Text ([encode]) im Raum.
     *
     * - [powers]: Fraktionskräfte – Stimmung (Zehnt, bessere Musterung), Glut (Siege stacken Schaden), Stille (Krieger nehmen weniger Schaden).
     * - [pacts]: Bündnisse schließen und brechen (Verrat).
     * - [ring]: Die Dörfer stehen im Kreis; angreifen darf man nur die nächsten lebenden Nachbarn.
     * - [ai]: Stärke der KI.
     */
    data class Rules(
        val powers: Boolean = true,
        val pacts: Boolean = true,
        val ring: Boolean = false,
        val ai: AiLevel = AiLevel.NORMAL,
    ) {
        fun encode(): String = "powers=${b(powers)},pacts=${b(pacts)},ring=${b(ring)},ai=${ai.ordinal}"

        companion object {
            private fun b(v: Boolean) = if (v) 1 else 0
            /** Liest [encode]; Unbekanntes fällt auf die Vorgabe zurück. */
            fun decode(s: String?): Rules {
                if (s.isNullOrBlank()) return Rules()
                val m = s.split(',').mapNotNull { kv -> kv.split('=').takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
                val d = Rules()
                return Rules(
                    powers = m["powers"]?.let { it == "1" } ?: d.powers,
                    pacts = m["pacts"]?.let { it == "1" } ?: d.pacts,
                    ring = m["ring"]?.let { it == "1" } ?: d.ring,
                    ai = m["ai"]?.toIntOrNull()?.let { AiLevel.entries.getOrNull(it) } ?: d.ai,
                )
            }
        }
    }

    companion object {
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 12
        const val START_GOLD = 40
        const val MAX_WALLS = 60f
        const val WALL_REPAIR = 15f
        const val MUSTER_COST = 15
        const val MUSTER_HEAL = 0.35f
        const val RECRUIT_COST = 25
        const val RECRUIT_HP = 0.5f
        /** Höchstens so viele Schlagwechsel, dann ziehen sich die Angreifer zurück. */
        const val MAX_TICKS = 24
        const val PICK = 3

        // Gnade einer Razzia: Ein frisches Dorf darf nicht in einem Zug ausgelöscht werden.
        /** Nur Krieger, die angeschlagen in die Razzia gingen, können darin fallen. */
        const val RAID_KILL_BELOW = 0.5f
        /** Höchstens so viele Krieger fallen je Seite in einer Razzia. */
        const val RAID_MAX_KILLS = 2
        /** Wer die Razzia überlebt, behält mindestens diesen Anteil seines Lebens. */
        const val RAID_MIN_HP = 0.15f
        /** Palisade, die ein Dorf zu Beginn seines eigenen Zuges wieder flickt. */
        const val WALL_MENDING = 4f

        // Fraktionskräfte
        /** Stimmung: Zehnt zu Beginn des eigenen Zuges. */
        const val MOOD_TITHE = 4
        /** Stimmung: Musterung heilt mehr. */
        const val MOOD_MUSTER_HEAL = 0.5f
        /** Glut: Schaden je Stapel. */
        const val EMBER_PER_STACK = 0.1f
        const val EMBER_MAX = 5
        /** Stille: Anteil des Schadens, den Krieger tatsächlich nehmen. */
        const val SILENCE_TAKEN = 0.85f
        /** Verrat: Wer einen Verbündeten angreift, schlägt in dieser Razzia stärker zu. */
        const val BETRAYAL_BONUS = 0.25f
    }

    /** Ein Krieger: Körper plus aktuelles Leben. Gefallene bleiben in der Liste (hp = 0). */
    class Warrior(val body: Body) {
        var hp = body.stats.hp
        val maxHp: Float get() = body.stats.hp
        val alive: Boolean get() = hp > 0.01f
    }

    /** Ein Dorf mit Palisade, Kriegern und Gold. */
    class Village(val player: Int, val name: String, val faction: Faction) {
        /** Wer das Dorf führt: Spielername, „KI“ o. Ä. – nur für die Anzeige. */
        var owner: String = ""
        /** Dieses Dorf zieht der Computer ([VillageWarAi]). */
        var ai = false
        val warriors = mutableListOf<Warrior>()
        var walls = MAX_WALLS
        var gold = START_GOLD
        var raids = 0
        var plundered = 0f
        /** Glut-Stapel (nur Glut-Fraktionen mit Fraktionskräften). */
        var ember = 0
        /** Wie oft dieses Dorf einen Verbündeten verraten hat. */
        var betrayals = 0
        /** Indizes der Dörfer, mit denen ein Bündnis besteht. */
        val allies = mutableSetOf<Int>()
        /** Indizes der Dörfer, denen dieses Dorf ein Bündnis angeboten hat. */
        val offers = mutableSetOf<Int>()

        val aliveWarriors: List<Warrior> get() = warriors.filter { it.alive }
        /** Gefallen: Palisade gebrochen und niemand mehr, der sie hält. */
        val fallen: Boolean get() = walls <= 0f && aliveWarriors.isEmpty()
        val might: Float
            get() = aliveWarriors.sumOf { it.body.stats.attack.toDouble() }.toFloat() + walls * 0.1f
        val power: Float
            get() = aliveWarriors.sumOf { it.body.stats.attack.toDouble() }.toFloat()
        val system: FactionSystem get() = faction.systemKind
    }

    /** Ergebnis eines Angriffs, direkt für Log und Oberfläche. */
    data class Raid(
        val attacker: String,
        val defender: String,
        val conquered: Boolean,
        val loot: Int,
        val attackerLosses: Int,
        val defenderLosses: Int,
        val ticks: Int,
        val lines: List<String>,
        val betrayal: Boolean = false,
        val attackerIndex: Int = -1,
        val defenderIndex: Int = -1,
    )

    val villages = mutableListOf<Village>()
    val log = mutableListOf<String>()
    var round = 1
    var turn = 0
        private set
    private var rng = Random(seed)
    private var started = false
    /** Züge seit dem Aufstellen; solange 0 ist, zählt der Umlauf noch nicht als Runde. */
    private var actions = 0

    val current: Village get() = villages[turn]
    val living: List<Village> get() = villages.filter { !it.fallen }
    val over: Boolean get() = started && living.size <= 1
    val winner: Village? get() = if (over) living.firstOrNull() else null
    /** Der aktuelle Spieler muss noch seine drei Einheiten wählen. */
    val waitingForUnits: Boolean get() = started && !over && current.warriors.isEmpty()

    /** Index eines Dorfes in [villages]. */
    fun indexOf(v: Village): Int = villages.indexOf(v)

    /** Schlagkraft mit Glut-Stapeln. */
    fun strike(v: Village): Float = v.power * (1f + if (rules.powers && v.system == FactionSystem.EMBER) v.ember * EMBER_PER_STACK else 0f)

    /** Lebende Nachbarn im Kreis (ohne Ring: alle anderen lebenden Dörfer). */
    fun neighbours(v: Village): List<Village> {
        val others = villages.filter { it !== v && !it.fallen }
        if (!rules.ring || others.size <= 2) return others
        val n = villages.size
        val i = indexOf(v)
        var right: Village? = null
        var left: Village? = null
        for (k in 1 until n) { val c = villages[(i + k) % n]; if (c !== v && !c.fallen) { right = c; break } }
        for (k in 1 until n) { val c = villages[(i - k + n) % n]; if (c !== v && !c.fallen) { left = c; break } }
        return listOfNotNull(right, left).distinct()
    }

    /** Darf [a] gerade [t] angreifen? */
    fun canAttack(a: Village, t: Village): Boolean = t !== a && !t.fallen && t in neighbours(a)

    fun allied(a: Village, b: Village): Boolean = indexOf(b) in a.allies

    /** Startet ein Spiel mit [count] Dörfern; jede Fraktion kommt höchstens einmal vor. */
    fun start(count: Int): String? {
        if (started) return tr("Das Spiel läuft schon.", "The game is already running.")
        if (count !in MIN_PLAYERS..MAX_PLAYERS) return tr("Zwischen $MIN_PLAYERS und $MAX_PLAYERS Spieler.", "Between $MIN_PLAYERS and $MAX_PLAYERS players.")
        val factions = Faction.entries.shuffled(rng).take(count)
        for (i in 0 until count) {
            val f = factions[i]
            villages += Village(i + 1, tr("Dorf ${i + 1}", "Village ${i + 1}"), f)
        }
        started = true
        log += tr("Der Krieg der Dörfer beginnt: $count Fraktionen, ein Berg.", "The war of villages begins: $count factions, one mountain.")
        return null
    }

    /** Der aktuelle Spieler wählt seine drei Einheiten aus der eigenen Schar. */
    fun chooseUnits(bodies: List<Body>): String? {
        if (!started) return tr("Noch kein Krieg gestartet.", "No war started yet.")
        val v = current
        if (v.fallen) return tr("Dieses Dorf ist gefallen.", "This village has fallen.")
        if (bodies.size != PICK) return tr("Wähle genau $PICK Einheiten.", "Pick exactly $PICK units.")
        if (bodies.toSet().size != bodies.size) return tr("Jede Einheit nur einmal.", "Each unit only once.")
        for (b in bodies) {
            if (!b.roster || b.faction != v.faction) return tr("${b.label} gehört nicht zum ${v.faction.label}.", "${b.label} does not belong to the ${v.faction.label}.")
        }
        v.warriors.clear()
        bodies.forEach { v.warriors += Warrior(it) }
        val picked = bodies.joinToString(" / ") { it.label }
        log += tr("${v.name} mustert: $picked.", "${v.name} musters: $picked.")
        advance()
        return null
    }

    /** Greift ein anderes Dorf an, trägt den Kampf aus und gibt den Zug weiter. */
    fun attack(target: Village): Raid? {
        if (!started || over || waitingForUnits) return null
        val a = current
        if (!canAttack(a, target)) return null
        a.raids++
        // Verrat: Ein Bündnis zerbricht, der Verräter schlägt dafür einmal härter zu.
        val betrayal = allied(a, target)
        if (betrayal) {
            breakPact(a, target)
            a.betrayals++
            log += tr("Verrat! ${a.name} bricht das Bündnis mit ${target.name}.", "Treachery! ${a.name} breaks the pact with ${target.name}.")
        }
        val treachery = if (betrayal) 1f + BETRAYAL_BONUS else 1f
        val aArmor = a.aliveWarriors.firstOrNull()?.body?.stats?.armor ?: ArmorClass.LEICHT
        val dArmor = target.aliveWarriors.firstOrNull()?.body?.stats?.armor ?: ArmorClass.LEICHT
        actions++
        val aDeadBefore = a.warriors.count { !it.alive }
        val dDeadBefore = target.warriors.count { !it.alive }
        val aBefore = a.warriors.associateWith { it.hp }
        val dBefore = target.warriors.associateWith { it.hp }

        var ticks = 0
        while (ticks < MAX_TICKS) {
            if (a.aliveWarriors.isEmpty() || target.fallen) break
            ticks++
            // Angreifer schlagen auf Palisade und Verteidiger.
            damage(target, strike(a) * treachery * DamageTable.factor(DamageType.HIEB, dArmor) * roll())
            if (target.fallen) break
            // Verteidiger schlagen zurück – die Angreifer stehen im Freien, ohne Palisade.
            damage(a, strike(target) * DamageTable.factor(DamageType.HIEB, aArmor) * roll(), wallsFirst = false)
        }
        // Gnade: Eine Razzia schwächt, sie löscht kein gesundes Dorf aus.
        mercy(target, dBefore)
        mercy(a, aBefore)
        val aLosses = a.warriors.count { !it.alive } - aDeadBefore
        val dLosses = target.warriors.count { !it.alive } - dDeadBefore
        if (rules.powers) {
            // Glut: jeder gefallene Gegner und jede Eroberung nährt die Glut.
            if (a.system == FactionSystem.EMBER) a.ember = min(EMBER_MAX, a.ember + dLosses + if (target.fallen) 1 else 0)
            if (target.system == FactionSystem.EMBER) target.ember = min(EMBER_MAX, target.ember + aLosses)
        }
        if (target.fallen) {
            villages.forEach { breakPact(it, target) }
            // Zu zweit gibt es keine Bündnisse mehr: Am Ende steht nur einer.
            if (living.size == 2 && living.any { it.allies.isNotEmpty() || it.offers.isNotEmpty() }) {
                living.forEach { it.allies.clear(); it.offers.clear() }
                log += tr("Nur noch zwei Dörfer stehen – jedes Bündnis endet.", "Only two villages remain – every pact ends.")
            }
        }
        var loot = 0
        val lines = mutableListOf<String>()
        if (target.fallen) {
            loot = target.gold
            a.gold += loot
            a.plundered += loot
            target.gold = 0
            lines += tr("${a.name} brennt ${target.name} nieder und erbeutet $loot Gold.", "${a.name} burns ${target.name} down and takes $loot gold.")
            log += lines.last()
        } else {
            lines += tr("${a.name} zieht sich zurück: ${target.name} hält mit ${target.walls.toInt()} Palisade.", "${a.name} withdraws: ${target.name} holds with ${target.walls.toInt()} palisade.")
            log += tr("${a.name} greift ${target.name} an – abgewehrt ($dLosses Verluste dort, $aLosses hier).", "${a.name} attacks ${target.name} – repelled ($dLosses losses there, $aLosses here).")
        }
        if (betrayal) lines.add(0, tr("Verrat! Das Bündnis mit ${target.name} ist gebrochen.", "Treachery! The pact with ${target.name} is broken."))
        val raid = Raid(a.name, target.name, target.fallen, loot, aLosses, dLosses, ticks, lines.toList(), betrayal, indexOf(a), indexOf(target))
        advance()
        return raid
    }

    /** Muster: heilt alle Krieger und flickt die Palisade. Kostet Gold und den Zug. */
    fun muster(): String? {
        if (!started || over || waitingForUnits) return tr("Gerade nicht möglich.", "Not possible right now.")
        val v = current
        if (v.gold < MUSTER_COST) return tr("Braucht $MUSTER_COST Gold.", "Needs $MUSTER_COST gold.")
        v.gold -= MUSTER_COST
        actions++
        val heal = if (rules.powers && v.system == FactionSystem.MOOD) MOOD_MUSTER_HEAL else MUSTER_HEAL
        v.aliveWarriors.forEach { it.hp = min(it.maxHp, it.hp + it.maxHp * heal) }
        v.walls = min(MAX_WALLS, v.walls + WALL_REPAIR)
        log += tr("${v.name} mustert: Palisade ${v.walls.toInt()}, Krieger geheilt.", "${v.name} musters: palisade ${v.walls.toInt()}, warriors healed.")
        advance()
        return null
    }

    /** Holt einen gefallenen Krieger mit halbem Leben zurück. Kostet Gold und den Zug. */
    fun recruit(): String? {
        if (!started || over || waitingForUnits) return tr("Gerade nicht möglich.", "Not possible right now.")
        val v = current
        val fallen = v.warriors.firstOrNull { !it.alive } ?: return tr("Kein gefallener Krieger.", "No fallen warrior.")
        if (v.gold < RECRUIT_COST) return tr("Braucht $RECRUIT_COST Gold.", "Needs $RECRUIT_COST gold.")
        v.gold -= RECRUIT_COST
        actions++
        fallen.hp = fallen.maxHp * RECRUIT_HP
        log += tr("${v.name} holt ${fallen.body.label} zurück.", "${v.name} brings ${fallen.body.label} back.")
        advance()
        return null
    }

    // ------------------------------------------------------------------ Züge als Daten

    /**
     * Ein Spielzug als reine Daten. So lassen sich Züge übers Netz schicken: Jedes Gerät spielt
     * dieselbe Liste von Zügen auf demselben [seed] nach und kommt zum selben Spielstand.
     */
    sealed class Move {
        data class Pick(val bodies: List<Body>) : Move()
        data class Attack(val target: Int) : Move()
        data object Muster : Move()
        data object Recruit : Move()
        /** Bündnis anbieten (oder ein Angebot annehmen). */
        data class Pact(val target: Int) : Move()

        /** Kurze Textform, z. B. „pick:A,B,C“, „attack:3“, „muster“, „recruit“. */
        fun encode(): String = when (this) {
            is Pick -> "pick:" + bodies.joinToString(",") { it.name }
            is Attack -> "attack:$target"
            is Pact -> "pact:$target"
            Muster -> "muster"
            Recruit -> "recruit"
        }

        companion object {
            fun decode(s: String): Move? {
                val kind = s.substringBefore(':')
                val arg = s.substringAfter(':', "")
                return when (kind) {
                    "pick" -> {
                        val bodies = arg.split(',').map { n -> Body.entries.firstOrNull { it.name == n } ?: return null }
                        Pick(bodies)
                    }
                    "attack" -> arg.toIntOrNull()?.let { Attack(it) }
                    "pact" -> arg.toIntOrNull()?.let { Pact(it) }
                    "muster" -> Muster
                    "recruit" -> Recruit
                    else -> null
                }
            }
        }
    }

    /** Ergebnis von [play]: Fehlertext (oder null) und bei einem Angriff die Razzia. */
    data class Outcome(val error: String?, val raid: Raid? = null)

    /**
     * Führt [move] für das Dorf mit Index [seat] aus. Ist [seat] nicht am Zug, passiert nichts.
     * Ungültige Züge ändern den Stand nicht – auf allen Geräten gleich, deshalb bleibt alles synchron.
     */
    fun play(seat: Int, move: Move): Outcome {
        if (!started || over) return Outcome(tr("Gerade nicht möglich.", "Not possible right now."))
        if (seat != turn) return Outcome(tr("Nicht am Zug.", "Not your turn."))
        return when (move) {
            is Move.Pick -> Outcome(if (waitingForUnits) chooseUnits(move.bodies) else tr("Schon gewählt.", "Already picked."))
            is Move.Attack -> {
                if (waitingForUnits) return Outcome(tr("Erst Einheiten wählen.", "Pick units first."))
                val t = villages.getOrNull(move.target) ?: return Outcome(tr("Kein solches Dorf.", "No such village."))
                val raid = attack(t) ?: return Outcome(tr("Dieses Dorf lässt sich nicht angreifen.", "That village cannot be attacked."))
                Outcome(null, raid)
            }
            Move.Muster -> Outcome(muster())
            Move.Recruit -> Outcome(recruit())
            is Move.Pact -> Outcome(pact(move.target))
        }
    }

    /** Bündnis anbieten; hat das Ziel schon angeboten, gilt es sofort. Kostet den Zug. */
    fun pact(target: Int): String? {
        check(turn, Move.Pact(target))?.let { return it }
        val a = current
        val t = villages[target]
        actions++
        if (turn in t.offers) {
            t.offers -= turn
            a.allies += target
            t.allies += turn
            log += tr("${a.name} und ${t.name} schließen ein Bündnis.", "${a.name} and ${t.name} forge a pact.")
        } else {
            a.offers += target
            log += tr("${a.name} bietet ${t.name} ein Bündnis an.", "${a.name} offers ${t.name} a pact.")
        }
        advance()
        return null
    }

    private fun breakPact(a: Village, b: Village) {
        val ia = indexOf(a); val ib = indexOf(b)
        a.allies -= ib; b.allies -= ia
        a.offers -= ib; b.offers -= ia
    }

    /** Prüft [move] für [seat], ohne etwas zu ändern: Fehlertext oder null, wenn der Zug ginge. */
    fun check(seat: Int, move: Move): String? {
        if (!started || over) return tr("Gerade nicht möglich.", "Not possible right now.")
        if (seat != turn) return tr("Nicht am Zug.", "Not your turn.")
        val v = current
        return when (move) {
            is Move.Pick -> when {
                !waitingForUnits -> tr("Schon gewählt.", "Already picked.")
                move.bodies.size != PICK -> tr("Wähle genau $PICK Einheiten.", "Pick exactly $PICK units.")
                move.bodies.toSet().size != PICK -> tr("Jede Einheit nur einmal.", "Each unit only once.")
                move.bodies.any { !it.roster || it.faction != v.faction } -> tr("Nur Einheiten der eigenen Fraktion.", "Only units of your own faction.")
                else -> null
            }
            else -> if (waitingForUnits) tr("Erst Einheiten wählen.", "Pick units first.") else when (move) {
                is Move.Attack -> {
                    val t = villages.getOrNull(move.target)
                    when {
                        t == null || t === v || t.fallen -> tr("Dieses Dorf lässt sich nicht angreifen.", "That village cannot be attacked.")
                        !canAttack(v, t) -> tr("Nur Nachbardörfer lassen sich angreifen.", "You can only attack neighbouring villages.")
                        else -> null
                    }
                }
                is Move.Pact -> {
                    val t = villages.getOrNull(move.target)
                    when {
                        !rules.pacts -> tr("Bündnisse sind in diesem Krieg aus.", "Pacts are off in this war.")
                        t == null || t === v || t.fallen -> tr("Mit diesem Dorf geht kein Bündnis.", "No pact possible with that village.")
                        allied(v, t) -> tr("Ihr seid schon verbündet.", "You are already allied.")
                        move.target in v.offers -> tr("Angebot steht schon.", "Offer already made.")
                        else -> null
                    }
                }
                Move.Muster -> if (v.gold < MUSTER_COST) tr("Braucht $MUSTER_COST Gold.", "Needs $MUSTER_COST gold.") else null
                Move.Recruit -> when {
                    v.warriors.none { !it.alive } -> tr("Kein gefallener Krieger.", "No fallen warrior.")
                    v.gold < RECRUIT_COST -> tr("Braucht $RECRUIT_COST Gold.", "Needs $RECRUIT_COST gold.")
                    else -> null
                }
                else -> null
            }
        }
    }

    /** Nächster Spieler; gefallene Dörfer werden übersprungen. */
    private fun advance() {
        if (over) return
        var guard = 0
        do {
            turn = (turn + 1) % villages.size
            // Das Aufstellen der drei Einheiten ist noch keine Runde.
            if (turn == 0 && actions > 0) round++
            guard++
        } while (villages[turn].fallen && guard <= villages.size * 2)
        // Ein Dorf flickt zu Beginn seines eigenen Zuges ein Stück Palisade.
        val now = villages[turn]
        if (!now.fallen) {
            now.walls = min(MAX_WALLS, now.walls + WALL_MENDING)
            if (rules.powers && now.warriors.isNotEmpty()) when (now.system) {
                FactionSystem.MOOD -> now.gold += MOOD_TITHE
                FactionSystem.EMBER -> if (now.ember > 0) now.ember--
                FactionSystem.SILENCE -> {}
            }
        }
    }

    /** Endstand für die Siegerehrung: die stärksten Dörfer zuerst. */
    fun standings(): List<Village> = villages.sortedWith(
        compareByDescending<Village> { !it.fallen }.thenByDescending { it.plundered }.thenByDescending { it.might },
    )

    /**
     * Begnadigt die Toten einer Razzia: Wer gesund hineinging, wird nur niedergehalten (auf
     * [RAID_MIN_HP] Leben gesetzt) statt zu fallen, und je Seite fallen höchstens
     * [RAID_MAX_KILLS] angeschlagene Krieger. Dadurch braucht eine Eroberung mehrere Züge.
     */
    private fun mercy(v: Village, before: Map<Warrior, Float>) {
        var allowed = RAID_MAX_KILLS
        for (w in v.warriors) {
            if (w.alive) continue
            val start = before[w] ?: 0f
            if (start <= 0.01f) continue
            val weak = start <= w.maxHp * RAID_KILL_BELOW
            if (weak && allowed > 0) { allowed--; continue }
            w.hp = w.maxHp * RAID_MIN_HP
        }
    }

    private fun roll(): Float = 0.9f + rng.nextFloat() * 0.2f

    /** Verteilt Schaden: erst die Palisade (wenn gewünscht), dann die Krieger der Reihe nach. */
    private fun damage(v: Village, amountIn: Float, wallsFirst: Boolean = true) {
        var amount = amountIn
        if (wallsFirst && v.walls > 0f) {
            val absorbed = min(v.walls, amount)
            v.walls -= absorbed
            amount -= absorbed
        }
        // Stille: Krieger nehmen weniger Schaden (die Palisade nicht).
        val taken = if (rules.powers && v.system == FactionSystem.SILENCE) SILENCE_TAKEN else 1f
        for (w in v.warriors) {
            if (amount <= 0f) break
            if (!w.alive) continue
            val hit = min(w.hp, amount * taken)
            w.hp -= hit
            amount -= hit / taken
        }
    }
}
