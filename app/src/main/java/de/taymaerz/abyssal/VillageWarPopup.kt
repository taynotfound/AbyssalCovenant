package de.taymaerz.abyssal

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.FactionSystem
import de.taymaerz.abyssal.core.VillageWar
import de.taymaerz.abyssal.core.VillageWarAi
import de.taymaerz.abyssal.core.tr

/**
 * Oberfläche für „Krieg der Dörfer“:
 *
 * - **Lokal:** 2–12 Spieler geben ein Gerät reihum weiter; jeder Sitz kann auch die KI sein.
 * - **Online:** Raum erstellen (Code teilen), beitreten, offene Räume durchsuchen oder zuschauen.
 *   KI-Züge darf jeder Mitspieler schicken; läuft die Zugzeit ab, zieht die KI für den Säumigen.
 * - **Regeln:** KI-Stufe, Fraktionskräfte, Bündnisse und Verrat, Ring-Karte.
 *
 * Online schickt jedes Gerät nur Züge; alle Geräte spielen die Zugliste des Raums auf demselben Seed
 * nach (siehe `core/VillageWar.kt` und `server/index.js`).
 */
class VillageWarPopup(private val act: Context, private val onClose: () -> Unit) : FrameLayout(act) {

    private enum class Phase { SETUP, JOIN, BROWSE, RANKS, LOBBY, GAME }

    internal var war = VillageWar()
    private var phase = Phase.SETUP
    private var players = 4
    /** Welche Sitze die KI spielt (Index = Sitz). */
    private val aiSeats = BooleanArray(VillageWar.MAX_PLAYERS)
    private var level = VillageWar.AiLevel.NORMAL
    private var powers = true
    private var pacts = true
    private var ring = false
    private var turnSeconds = 0
    private var publicRoom = false
    private val picked = mutableListOf<Body>()
    private var lastRaid: VillageWar.Raid? = null
    /** Bild der letzten Razzia: Körper und ob sie danach noch stehen, plus Palisade. */
    private var raidScene: Triple<List<Pair<Body, Boolean>>, List<Pair<Body, Boolean>>, Float>? = null
    private var raidFresh = false
    private var lastNote: String? = null

    // ------------------------------------------------------------------ Online-Zustand
    private val prefs = act.getSharedPreferences("abyssal", Context.MODE_PRIVATE)
    private var server = prefs.getString("mpServer", null) ?: Online.DEFAULT_SERVER
    private var playerName = prefs.getString("mpName", null) ?: ""
    private var joinCode = ""
    private var chatDraft = ""
    private var online = false
    private var code = ""
    private var token = ""
    /** Eigener Sitz; -1 = Zuschauer. */
    private var mySeat = -1
    private var topic: String? = null
    private var ntfyBase: String? = null
    private var room: Online.Room? = null
    /** So viele Züge des Raums sind in [war] schon nachgespielt. */
    private var applied = 0
    private val chat = mutableListOf<Online.ChatLine>()
    private var busy = false
    private var polling = false
    private var reported = false
    private var ranks: List<Online.Rank> = emptyList()
    private var listings: List<Online.Listing> = emptyList()
    /** Restzeit vom Server und wann sie kam (für die laufende Uhr). */
    private var timeLeft: Int? = null
    private var timeLeftAt = 0L
    private var roomStamp = ""
    private var scroll: ScrollView? = null
    private var lastPhaseKey = ""

    private val handler = Handler(Looper.getMainLooper())
    private val pollTask = object : Runnable {
        override fun run() {
            if (!online || !isAttachedToWindow) { polling = false; return }
            poll()
            val fast = room?.started == true && (room?.turnSeconds ?: 0) < 3600
            handler.postDelayed(this, if (fast) 1200L else 2500L)
        }
    }
    private val aiTask = Runnable { aiTurn() }
    private val clockTask = object : Runnable {
        override fun run() {
            clockView?.text = clockText()
            if (isAttachedToWindow && timeLeft != null) handler.postDelayed(this, 1000L)
        }
    }
    private var clockView: android.widget.TextView? = null

    init {
        setBackgroundColor(Color.argb(240, 6, 4, 2))
        isClickable = true
        rebuild()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (online) startPolling()
        scheduleAi()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        polling = false
        super.onDetachedFromWindow()
    }

    // ------------------------------------------------------------------ Testzugänge

    /** Nur für Tests: Spielstand vorbereiten und neu zeichnen. */
    internal fun prepareForTest(count: Int, withUnits: Boolean = false, ai: Int = 0, rules: VillageWar.Rules = VillageWar.Rules()) {
        war = VillageWar(1, rules)
        war.start(count)
        war.villages.forEachIndexed { i, v -> v.ai = i >= count - ai; v.owner = if (v.ai) tr("KI", "AI") else tr("Spieler ${i + 1}", "Player ${i + 1}") }
        if (withUnits) repeat(count) {
            war.chooseUnits(Body.entries.filter { it.roster && it.faction == war.current.faction }.take(3))
        }
        phase = Phase.GAME
        rebuild()
    }

    /** Nur für Tests: einen Zug ausführen (zeigt danach die Razzia). */
    internal fun playForTest(move: VillageWar.Move) {
        val o = war.play(war.turn, move)
        o.raid?.let { showRaid(it, fresh = false) }
        rebuild()
    }

    /** Nur für Tests: die Lobby eines Online-Raums zeigen. */
    internal fun prepareLobbyForTest(r: Online.Room, seat: Int) {
        online = true; room = r; code = r.code; mySeat = seat
        phase = Phase.LOBBY
        rebuild()
    }

    /** Nur für Tests: Raumliste und Rangliste zeigen. */
    internal fun prepareBrowseForTest(list: List<Online.Listing>) { listings = list; phase = Phase.BROWSE; rebuild() }
    internal fun prepareRanksForTest(list: List<Online.Rank>) { ranks = list; phase = Phase.RANKS; rebuild() }

    /** Nur für Tests: Online-Spiel mit Chat zeigen (ohne Netz). */
    internal fun prepareOnlineGameForTest(count: Int, seat: Int, lines: List<Online.ChatLine>, secondsLeft: Int?) {
        prepareForTest(count, withUnits = true)
        online = true; code = "K7QMX"; mySeat = seat
        war.villages.forEachIndexed { i, v -> v.ai = false; v.owner = if (i == seat) tr("du", "you") else "Spieler${i + 1}" }
        chat.clear(); chat += lines
        room = Online.Room("K7QMX", 1L, true, emptyList(), 0, 0, emptyList(), turnSeconds = 300, timeLeft = secondsLeft)
        timeLeft = secondsLeft; timeLeftAt = SystemClock.uptimeMillis()
        rebuild()
    }

    // ------------------------------------------------------------------ Einstiege von außen

    /** Deep Link herzstein://room/CODE: zurück in den gemerkten Sitz oder zum Beitreten. */
    fun openRoom(c: String) {
        val wanted = c.trim().uppercase()
        val saved = savedRoom()
        if (saved != null && saved.first == wanted) { rejoin(); return }
        joinCode = wanted
        phase = Phase.JOIN
        lastNote = null
        rebuild()
    }

    // ------------------------------------------------------------------ Aufbau des Bildschirms

    internal fun rebuild() {
        // Scrollposition behalten, solange derselbe Bildschirm neu gezeichnet wird.
        val key = "$phase/${war.turn}/${war.waitingForUnits}/${war.over}/${myTurn()}"
        val keepScroll = if (key == lastPhaseKey) scroll?.scrollY ?: 0 else 0
        lastPhaseKey = key
        removeAllViews()
        clockView = null
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.panelBg(act, 14f, Pal.PANEL, Pal.PANEL2, Pal.GOLD, 1.6f)
            setPadding(act.dp(14f), act.dp(12f), act.dp(14f), act.dp(12f))
            isClickable = true
        }
        val head = Ui.column(act)
        head.addView(Ui.text(act, tr("Krieg der Dörfer", "War of Villages"), 20f, Pal.GOLD, bold = true, serif = true))
        head.addView(Ui.text(act, subtitle(), 12f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, 0) })
        card.addView(head)

        val scroll = ScrollView(act).apply { isVerticalScrollBarEnabled = false }
        this.scroll = scroll
        val col = Ui.column(act)
        scroll.addView(col)
        if (keepScroll > 0) scroll.post { scroll.scrollTo(0, keepScroll) }
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = act.dp(8f) })

        when (phase) {
            Phase.SETUP -> setup(col)
            Phase.JOIN -> joinScreen(col)
            Phase.BROWSE -> browse(col)
            Phase.RANKS -> rankScreen(col)
            Phase.LOBBY -> lobby(col)
            Phase.GAME -> when {
                war.over -> finish(col)
                war.waitingForUnits -> if (myTurn()) choose(col) else waiting(col)
                else -> if (myTurn()) play(col) else waiting(col)
            }
        }

        val back = when {
            online && mySeat < 0 -> tr("Zuschauen beenden", "Stop watching")
            online -> tr("Raum verlassen", "Leave room")
            phase == Phase.JOIN || phase == Phase.BROWSE || phase == Phase.RANKS -> tr("Zurück", "Back")
            phase == Phase.GAME && !war.over -> tr("Krieg abbrechen", "Abandon war")
            else -> tr("Zurück zum Titel", "Back to title")
        }
        card.addView(Ui.button(act, back, primary = false) { leave() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })
        addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            setMargins(act.dp(10f), act.dp(10f), act.dp(10f), act.dp(10f))
        })
        if (timeLeft != null && phase == Phase.GAME && !war.over) { handler.removeCallbacks(clockTask); handler.postDelayed(clockTask, 1000L) }
    }

    private fun subtitle(): String = when (phase) {
        Phase.SETUP -> tr("2–12 Spieler · auf einem Gerät, gegen die KI oder online.", "2–12 players · on one device, against the AI or online.")
        Phase.JOIN -> tr("Einem Online-Raum beitreten.", "Join an online room.")
        Phase.BROWSE -> tr("Offene Räume und laufende Kriege.", "Open rooms and running wars.")
        Phase.RANKS -> tr("Rangliste der Online-Kriege.", "Leaderboard of online wars.")
        Phase.LOBBY -> tr("Raum $code · warten auf Mitspieler.", "Room $code · waiting for players.")
        Phase.GAME -> when {
            war.over -> tr("Der Krieg ist entschieden.", "The war is decided.")
            war.waitingForUnits -> tr("${who(war.current)} wählt drei Einheiten.", "${who(war.current)} picks three units.")
            else -> tr("Runde ${war.round} · ${who(war.current)} ist am Zug.", "Round ${war.round} · ${who(war.current)} is up.") +
                if (online) " · " + tr("Raum $code", "room $code") else ""
        }
    }

    /** „Dorf 3 (Mia)“ oder „Dorf 3 (KI)“. */
    private fun who(v: VillageWar.Village): String = if (v.owner.isBlank()) v.name else "${v.name} (${v.owner})"

    /** Darf dieses Gerät gerade ziehen? */
    private fun myTurn(): Boolean {
        if (war.villages.isEmpty() || war.over) return false
        val v = war.current
        return if (online) war.turn == mySeat && !v.ai else !v.ai
    }

    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun full(top: Float) = full().apply { topMargin = act.dp(top) }
    private fun half() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

    // ------------------------------------------------------------------ Aufbau

    private fun setup(col: LinearLayout) {
        col.addView(Ui.text(act, tr(
            "Jeder führt ein Dorf seiner Fraktion, wählt drei Einheiten und greift reihum die anderen Dörfer an. Ein Dorf fällt, wenn die Palisade bricht und kein Krieger mehr steht. Wer zuletzt steht, gewinnt.",
            "Everyone runs a village of their faction, picks three units and attacks the other villages in turn. A village falls when its palisade breaks and no warrior is left standing. The last one standing wins.",
        ), 13f, Pal.TEXT))

        val row = Ui.row(act, spacingDp = 8f)
        row.addView(Ui.button(act, "–", primary = false) { players = (players - 1).coerceAtLeast(VillageWar.MIN_PLAYERS); rebuild() })
        row.addView(Ui.text(act, tr("$players Dörfer", "$players villages"), 16f, Pal.GOLD, bold = true).apply { gravity = Gravity.CENTER }, half())
        row.addView(Ui.button(act, "+", primary = false) { players = (players + 1).coerceAtMost(VillageWar.MAX_PLAYERS); rebuild() })
        col.addView(row, full(12f))

        col.addView(sectionTitle(tr("Wer spielt?", "Who plays?")))
        col.addView(Ui.text(act, tr("Tippe einen Sitz an: Mensch oder KI. Online ist Sitz 1 dein Platz; freie Menschen-Sitze übernimmt beim Start die KI.",
            "Tap a seat: human or AI. Online, seat 1 is yours; open human seats go to the AI at the start."), 12f, Pal.MUTED))
        // Zwei Sitze je Zeile, damit es auch auf kleinen Geräten passt.
        for (i in 0 until players step 2) {
            val line = Ui.row(act, spacingDp = 6f)
            for (k in i until minOf(i + 2, players)) line.addView(seatButton(k), half())
            if (i + 1 >= players) line.addView(View(act), half())
            col.addView(line, full(4f))
        }
        val quick = Ui.row(act, spacingDp = 8f)
        quick.addView(Ui.button(act, tr("Alle Mensch", "All human"), primary = false) { aiSeats.fill(false); rebuild() }, half())
        quick.addView(Ui.button(act, tr("Ich gegen KI", "Me vs. AI"), primary = false) { aiSeats.fill(true); aiSeats[0] = false; rebuild() }, half())
        col.addView(quick, full(6f))

        col.addView(sectionTitle(tr("Regeln", "Rules")))
        col.addView(Ui.text(act, tr("KI-Stärke", "AI strength"), 12f, Pal.DIM))
        col.addView(Ui.segmented(act, listOf(tr("Leicht", "Easy"), tr("Normal", "Normal"), tr("Schwer", "Hard")), level.ordinal) {
            level = VillageWar.AiLevel.entries[it]; rebuild()
        }, full(4f))
        col.addView(toggle(tr("Fraktionskräfte", "Faction powers"), tr("Stimmung: Zehnt und bessere Musterung · Glut: Siege stärken · Stille: Krieger nehmen weniger Schaden",
            "Mood: tithe and better mustering · Embers: victories empower · Silence: warriors take less damage"), powers) { powers = !powers; rebuild() }, full(6f))
        col.addView(toggle(tr("Bündnisse und Verrat", "Pacts and treachery"), tr("Bündnis anbieten, annehmen – und brechen: Verrat schlägt einmal härter zu.",
            "Offer and accept pacts – and break them: treachery strikes harder once."), pacts) { pacts = !pacts; rebuild() }, full(4f))
        col.addView(toggle(tr("Ring-Karte", "Ring map"), tr("Die Dörfer stehen im Kreis; angreifen darf man nur die beiden Nachbarn.",
            "The villages stand in a circle; you may only attack your two neighbours."), ring) { ring = !ring; rebuild() }, full(4f))

        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(8f), 0, 0) }) }

        col.addView(sectionTitle(tr("Auf diesem Gerät", "On this device")))
        col.addView(Ui.button(act, tr("Krieg beginnen", "Begin the war")) { startLocal() }, full())

        col.addView(sectionTitle(tr("Online", "Online")))
        col.addView(Ui.text(act, tr("Dein Name (auch für die Rangliste)", "Your name (also for the leaderboard)"), 12f, Pal.DIM))
        col.addView(input(playerName, tr("z. B. Tay", "e.g. Tay"), 20) { playerName = it })
        col.addView(Ui.text(act, tr("Zugzeit", "Turn time"), 12f, Pal.DIM).apply { setPadding(0, act.dp(8f), 0, 0) })
        col.addView(Ui.segmented(act, listOf(tr("aus", "off"), "1 min", "5 min", "1 h", tr("1 Tag", "1 day")), Online.TURN_CHOICES.indexOf(turnSeconds).coerceAtLeast(0)) {
            turnSeconds = Online.TURN_CHOICES[it]; rebuild()
        }, full(4f))
        col.addView(Ui.text(act, when {
            turnSeconds >= 3600 -> tr("Fernpartie: Der Raum hält zwei Wochen; du bekommst eine Nachricht, wenn du dran bist. Läuft die Zeit ab, zieht die KI.",
                "Correspondence game: the room lasts two weeks; you get a message when it is your turn. If time runs out, the AI moves.")
            turnSeconds > 0 -> tr("Läuft die Zeit ab, zieht die KI für den Säumigen.", "If time runs out, the AI moves for whoever is late.")
            else -> tr("Ohne Limit: Der Gastgeber kann Hängende der KI übergeben.", "No limit: the host can hand stuck players to the AI.")
        }, 11.5f, Pal.MUTED).apply { setPadding(0, act.dp(4f), 0, 0) })
        col.addView(toggle(tr("Öffentlich", "Public"), tr("In der Liste offener Räume zeigen – jeder kann beitreten oder zuschauen.",
            "Show in the list of open rooms – anyone can join or watch."), publicRoom) { publicRoom = !publicRoom; rebuild() }, full(6f))
        val on = Ui.row(act, spacingDp = 8f)
        on.addView(Ui.button(act, tr("Raum erstellen", "Create room"), enabled = !busy) { createRoom() }, half())
        on.addView(Ui.button(act, tr("Beitreten", "Join"), primary = false) { phase = Phase.JOIN; lastNote = null; rebuild() }, half())
        col.addView(on, full(8f))
        val more = Ui.row(act, spacingDp = 8f)
        more.addView(Ui.button(act, tr("Offene Räume", "Open rooms"), primary = false) { openBrowse() }, half())
        more.addView(Ui.button(act, tr("Rangliste", "Leaderboard"), primary = false) { openRanks() }, half())
        col.addView(more, full(8f))

        savedRoom()?.let { (c, _, _) ->
            col.addView(Ui.button(act, tr("Zurück in Raum $c", "Back into room $c"), primary = false, enabled = !busy) { rejoin() }, full(8f))
        }

        col.addView(Ui.text(act, tr("Server", "Server"), 12f, Pal.DIM).apply { setPadding(0, act.dp(12f), 0, 0) })
        col.addView(input(server, Online.DEFAULT_SERVER, 120, InputType.TYPE_TEXT_VARIATION_URI) { server = it })
    }

    private fun seatButton(i: Int): View {
        val ai = aiSeats[i]
        return Ui.text(act, "${i + 1} · ${if (ai) tr("KI", "AI") else tr("Mensch", "Human")}", 13.5f, if (ai) Pal.EMBER else Pal.TEXT, bold = true).apply {
            gravity = Gravity.CENTER
            background = Ui.panelBg(act, 10f, if (ai) Color.parseColor("#3A2418") else Color.parseColor("#2C251F"),
                Color.parseColor("#221C17"), if (ai) Pal.EMBER else Pal.BORDER, 1.1f)
            setPadding(act.dp(6f), act.dp(11f), act.dp(6f), act.dp(11f))
            Ui.pressFeedback(this)
            setOnClickListener { Sfx.ui(Sfx.S.SELECT); aiSeats[i] = !aiSeats[i]; rebuild() }
        }
    }

    private fun toggle(title: String, desc: String, on: Boolean, flip: () -> Unit) = Ui.card(
        act, null, title, desc,
        state = Ui.chip(act, if (on) tr("an", "on") else tr("aus", "off"), if (on) Pal.GOLD else Pal.MUTED, fill = on),
        highlighted = on,
    ) { flip() }

    private fun rules() = VillageWar.Rules(powers = powers, pacts = pacts, ring = ring, ai = level)

    private fun rulesLabel(r: VillageWar.Rules): String = listOfNotNull(
        tr("KI ${listOf("leicht", "normal", "schwer")[r.ai.ordinal]}", "AI ${listOf("easy", "normal", "hard")[r.ai.ordinal]}"),
        if (r.powers) tr("Kräfte", "powers") else null,
        if (r.pacts) tr("Bündnisse", "pacts") else null,
        if (r.ring) tr("Ring", "ring") else null,
    ).joinToString(" · ")

    private fun startLocal() {
        Sfx.play(Sfx.S.HORN)
        war = VillageWar(System.currentTimeMillis(), rules())
        lastNote = war.start(players)
        if (lastNote != null) return rebuild()
        var humans = 0
        war.villages.forEachIndexed { i, v ->
            v.ai = aiSeats[i]
            v.owner = if (v.ai) tr("KI", "AI") else tr("Spieler ${++humans}", "Player ${++humans}")
        }
        online = false
        clearRaid()
        phase = Phase.GAME
        rebuild()
        scheduleAi()
    }

    private fun joinScreen(col: LinearLayout) {
        col.addView(Ui.text(act, tr("Raumcode (5 Zeichen)", "Room code (5 characters)"), 12f, Pal.DIM))
        col.addView(input(joinCode, "ABCDE", 5, InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS) { joinCode = it.uppercase() })
        col.addView(Ui.text(act, tr("Dein Name", "Your name"), 12f, Pal.DIM).apply { setPadding(0, act.dp(8f), 0, 0) })
        col.addView(input(playerName, tr("z. B. Mia", "e.g. Mia"), 20) { playerName = it })
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(8f), 0, 0) }) }
        col.addView(Ui.button(act, if (busy) tr("Verbinde …", "Connecting …") else tr("Beitreten", "Join"), enabled = !busy) { joinRoom() }, full(12f))
        col.addView(Ui.button(act, tr("Nur zuschauen", "Just watch"), primary = false, enabled = !busy) { watch(joinCode) }, full(8f))
    }

    // ------------------------------------------------------------------ Raumliste und Rangliste

    private fun openBrowse() {
        rememberInputs()
        phase = Phase.BROWSE; lastNote = tr("Lade Räume …", "Loading rooms …"); rebuild()
        Online.lobby(server) { list, err ->
            listings = list ?: emptyList()
            lastNote = if (list == null) Online.describe(err) else null
            if (phase == Phase.BROWSE) rebuild()
        }
    }

    private fun browse(col: LinearLayout) {
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER)) }
        if (listings.isEmpty() && lastNote == null) {
            col.addView(Ui.text(act, tr("Gerade ist kein öffentlicher Raum offen. Erstelle selbst einen und stelle „Öffentlich“ an.",
                "No public room is open right now. Create one yourself and switch on “Public”."), 13f, Pal.MUTED))
        }
        for (l in listings) {
            val rules = rulesLabel(VillageWar.Rules.decode(l.rules))
            val desc = if (l.started) tr("läuft · ${l.humans} Menschen · Zugzeit ${Online.turnLabel(l.turnSeconds)}\n$rules", "running · ${l.humans} humans · turn time ${Online.turnLabel(l.turnSeconds)}\n$rules")
            else tr("${l.free} von ${l.seats} Sitzen frei · Zugzeit ${Online.turnLabel(l.turnSeconds)}\n$rules", "${l.free} of ${l.seats} seats open · turn time ${Online.turnLabel(l.turnSeconds)}\n$rules")
            val canJoin = !l.started && l.free > 0
            col.addView(Ui.card(act, null, "${l.title} · ${l.code}", desc,
                state = Ui.chip(act, if (canJoin) tr("beitreten", "join") else tr("zuschauen", "watch"), if (canJoin) Pal.GOLD else Pal.DIM, fill = canJoin),
                enabled = !busy,
            ) { if (canJoin) { joinCode = l.code; joinRoom() } else watch(l.code) }, full(6f))
        }
        col.addView(Ui.button(act, tr("Aktualisieren", "Refresh"), primary = false) { openBrowse() }, full(10f))
    }

    private fun openRanks() {
        rememberInputs()
        phase = Phase.RANKS; lastNote = tr("Lade Rangliste …", "Loading leaderboard …"); rebuild()
        Online.leaderboard(server) { list, err ->
            ranks = list ?: emptyList()
            lastNote = if (list == null) Online.describe(err) else null
            if (phase == Phase.RANKS) rebuild()
        }
    }

    private fun rankScreen(col: LinearLayout) {
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER)) }
        rankList(col, ranks)
        col.addView(Ui.text(act, tr("Gewertet werden Online-Kriege mit Elo: Jeder Platz zählt gegen jeden anderen, die KI ist ein Gegner wie jeder andere.",
            "Online wars count, rated with Elo: every place counts against every other; the AI is an opponent like any other."), 11.5f, Pal.MUTED).apply { setPadding(0, act.dp(10f), 0, 0) })
    }

    private fun rankList(col: LinearLayout, list: List<Online.Rank>) {
        if (list.isEmpty() && lastNote == null) col.addView(Ui.text(act, tr("Noch keine gewerteten Kriege.", "No rated wars yet."), 13f, Pal.MUTED))
        val me = playerName.trim()
        for ((i, r) in list.withIndex()) {
            val mine = r.name == me && me.isNotEmpty()
            col.addView(Ui.text(act, "${i + 1}. ${r.name} · ${r.rating} · ${tr("${r.wins} Siege / ${r.games} Kriege", "${r.wins} wins / ${r.games} wars")}", 13f,
                when { mine -> Pal.GOLD; i < 3 -> Pal.TEXT; else -> Pal.DIM }, bold = mine || i < 3).apply { setPadding(0, act.dp(3f), 0, 0) })
        }
    }

    // ------------------------------------------------------------------ Online: Raum

    private fun rememberInputs() {
        prefs.edit().putString("mpServer", server.trim()).putString("mpName", playerName.trim()).apply()
    }

    private fun createRoom() {
        if (busy) return
        rememberInputs()
        busy = true; lastNote = tr("Raum wird eröffnet …", "Opening room …"); rebuild()
        val setup = Online.Setup(name(), (0 until players).map { it != 0 && aiSeats[it] }, rules().encode(),
            tr("${name()}s Krieg", "${name()}'s war"), publicRoom, turnSeconds)
        Online.create(server, setup) { t, err ->
            busy = false
            if (t == null) { lastNote = Online.describe(err); rebuild(); return@create }
            enterRoom(t)
        }
    }

    private fun joinRoom() {
        if (busy) return
        if (joinCode.trim().length != 5) { lastNote = tr("Der Code hat fünf Zeichen.", "The code has five characters."); phase = Phase.JOIN; return rebuild() }
        rememberInputs()
        busy = true; lastNote = null; rebuild()
        Online.join(server, joinCode, name()) { t, err ->
            busy = false
            if (t == null) { lastNote = Online.describe(err); phase = Phase.JOIN; rebuild(); return@join }
            enterRoom(t)
        }
    }

    /** Ohne Sitz mitlesen. */
    private fun watch(c: String) {
        val wanted = c.trim().uppercase()
        if (wanted.length != 5) { lastNote = tr("Der Code hat fünf Zeichen.", "The code has five characters."); return rebuild() }
        rememberInputs()
        busy = true; rebuild()
        Online.poll(server, wanted, 0, 0) { r, err ->
            busy = false
            if (r == null) { lastNote = Online.describe(err); rebuild(); return@poll }
            enterRoom(Online.Ticket("", -1, r))
        }
    }

    private fun name(): String = playerName.trim().ifBlank { tr("Kultist", "Cultist") }

    private fun enterRoom(t: Online.Ticket) {
        Sfx.play(Sfx.S.HORN)
        online = true
        code = t.room.code; token = t.token; mySeat = t.seat
        topic = t.topic; ntfyBase = t.ntfy
        if (mySeat >= 0) prefs.edit().putString("mpRoom", "$code|$token|$mySeat").apply()
        room = null
        roomStamp = ""
        applied = 0
        chat.clear()
        reported = false
        clearRaid()
        war = VillageWar(t.room.seed, VillageWar.Rules.decode(t.room.rules))
        phase = Phase.LOBBY
        lastNote = null
        if (mySeat >= 0) (act as? Activity)?.let { TurnAlerts.requestPermission(it) }
        onRoom(t.room)
        startPolling()
    }

    private fun savedRoom(): Triple<String, String, Int>? {
        val parts = prefs.getString("mpRoom", null)?.split('|') ?: return null
        if (parts.size != 3) return null
        return Triple(parts[0], parts[1], parts[2].toIntOrNull() ?: return null)
    }

    private fun rejoin() {
        val (c, t, _) = savedRoom() ?: return
        busy = true; lastNote = null; rebuild()
        Online.me(server, c, t) { ticket, err ->
            busy = false
            if (ticket == null) {
                if (err == "no_room" || err == "not_in_room") prefs.edit().remove("mpRoom").apply()
                lastNote = Online.describe(err); phase = Phase.SETUP; rebuild(); return@me
            }
            enterRoom(ticket)
        }
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        handler.post(pollTask)
    }

    private fun poll() {
        if (!online || busy) return
        Online.poll(server, code, applied, chat.size) { r, err ->
            if (!online) return@poll
            if (r == null) {
                // Netzaussetzer: still weiterversuchen, nur einen Hinweis zeigen.
                val note = Online.describe(err)
                if (lastNote != note) { lastNote = note; rebuild() }
                if (err == "no_room") { online = false; prefs.edit().remove("mpRoom").apply() }
                return@poll
            }
            var changed = false
            if (lastNote == Online.describe("network")) { lastNote = null; changed = true }
            if (changed || stamp(r) != roomStamp || r.moves.isNotEmpty() || r.chat.isNotEmpty()) onRoom(r)
            else noteTime(r)
        }
    }

    private fun stamp(r: Online.Room) = "${r.started}|${r.total}|${r.chatTotal}|" + r.seats.joinToString(",") { "${it.ai}${it.taken}${it.name}" }

    private fun noteTime(r: Online.Room) {
        timeLeft = r.timeLeft; timeLeftAt = SystemClock.uptimeMillis()
        if (r.timeLeft == 0) timeoutMove()
    }

    /** Neuer Stand vom Server: Sitze übernehmen, Spiel starten, fehlende Züge und Chat nachholen. */
    private fun onRoom(r: Online.Room) {
        val wasStarted = room?.started == true && war.villages.isNotEmpty()
        val wasMine = myTurn()
        room = r
        roomStamp = stamp(r)
        noteTime(r)
        if (r.chatSince == chat.size) {
            chat += r.chat
            if (r.chat.any { it.seat != mySeat }) Sfx.ui(Sfx.S.CLICK)
        }
        if (!r.started) {
            phase = Phase.LOBBY
            rebuild()
            return
        }
        if (!wasStarted || war.villages.isEmpty()) {
            war = VillageWar(r.seed, VillageWar.Rules.decode(r.rules))
            war.start(r.seats.size)
            applied = 0
            phase = Phase.GAME
            Sfx.play(Sfx.S.HORN)
        }
        syncSeats(r)
        if (r.since == applied) {
            for (m in r.moves) {
                // Für KI-Sitze und Säumige rechnet jedes Gerät den Zug selbst (gleiche Lage, gleicher Zug) und glaubt
                // nicht dem Absender. Vor dem Log-Eintrag unten, denn die KI würfelt auch nach der Länge des Logs.
                val move = if (m.ai || m.timeout) VillageWarAi.decide(war) else VillageWar.Move.decode(m.move)
                if (move != null) {
                    if (m.timeout) war.log += tr("Zeit abgelaufen – die KI zieht für ${war.villages.getOrNull(m.seat)?.name ?: "?"}.", "Time ran out – the AI moves for ${war.villages.getOrNull(m.seat)?.name ?: "?"}.")
                    val outcome = war.play(m.seat, move)
                    outcome.raid?.let { raid -> showRaid(raid, fresh = true); Sfx.play(if (raid.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.7f) }
                    if (move is VillageWar.Move.Pick && m.seat == mySeat) picked.clear()
                }
                applied++
            }
        }
        if (!wasMine && myTurn()) {
            Sfx.play(Sfx.S.HORN)
            TurnAlerts.yourTurn(act, code, tr("Krieg „${r.title}“, Raum $code", "War “${r.title}”, room $code"))
        }
        if (war.over) reportResult()
        rebuild()
        scheduleAi()
    }

    private fun syncSeats(r: Online.Room) {
        for (s in r.seats) {
            val v = war.villages.getOrNull(s.seat) ?: continue
            v.ai = s.ai
            v.owner = when {
                s.ai -> tr("KI", "AI")
                s.seat == mySeat -> tr("du", "you")
                else -> s.name
            }
        }
    }

    private fun reportResult() {
        if (reported || mySeat < 0 || !online) return
        reported = true
        Online.result(server, code, token, war.standings().map { war.indexOf(it) }) { list, _ ->
            if (list != null) { ranks = list; if (phase == Phase.GAME) rebuild() }
        }
    }

    private fun lobby(col: LinearLayout) {
        val r = room ?: return
        col.addView(Ui.text(act, tr("Raumcode", "Room code"), 12f, Pal.DIM))
        col.addView(Ui.text(act, r.code, 34f, Pal.GOLD, bold = true).apply { letterSpacing = 0.25f; setTextIsSelectable(true) })
        col.addView(Ui.text(act, tr("Gib diesen Code deinen Mitspielern. Sie tippen auf „Beitreten“ und geben ihn ein – oder öffnen den geteilten Link.",
            "Give this code to the other players. They tap “Join” and enter it – or open the shared link."), 12.5f, Pal.TEXT))
        col.addView(Ui.button(act, tr("Code teilen", "Share code"), primary = false) { TurnAlerts.share(act, r.code, r.title) }, full(8f))
        col.addView(Ui.text(act, "${rulesLabel(VillageWar.Rules.decode(r.rules))} · ${tr("Zugzeit", "turn time")} ${Online.turnLabel(r.turnSeconds)}${if (r.public) tr(" · öffentlich", " · public") else ""}",
            12f, Pal.DIM).apply { setPadding(0, act.dp(8f), 0, 0) })

        col.addView(sectionTitle(tr("Sitze", "Seats")))
        for (s in r.seats) {
            val label = when {
                s.seat == mySeat -> tr("${s.name} (du)", "${s.name} (you)")
                s.ai -> tr("KI", "AI")
                s.taken -> s.name
                else -> tr("frei – wartet …", "open – waiting …")
            }
            val color = when { s.ai -> Pal.EMBER; s.taken -> Pal.GOLD; else -> Pal.MUTED }
            col.addView(Ui.text(act, "${s.seat + 1}. $label${if (s.seat == 0) tr(" · Gastgeber", " · host") else ""}", 13.5f, color, bold = s.taken)
                .apply { setPadding(0, act.dp(4f), 0, 0) })
        }
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(8f), 0, 0) }) }
        notifyButton(col)

        when {
            mySeat == 0 -> {
                val open = r.seats.count { !it.ai && !it.taken }
                val label = when (open) {
                    0 -> tr("Krieg beginnen", "Begin the war")
                    1 -> tr("Starten (1 freier Sitz → KI)", "Start (1 open seat → AI)")
                    else -> tr("Starten ($open freie Sitze → KI)", "Start ($open open seats → AI)")
                }
                col.addView(Ui.button(act, label, enabled = !busy) {
                    busy = true; rebuild()
                    Online.start(server, code, token) { nr, err ->
                        busy = false
                        if (nr == null) { lastNote = Online.describe(err); rebuild() } else onRoom(nr)
                    }
                }, full(14f))
            }
            mySeat < 0 -> col.addView(Ui.text(act, tr("Du schaust zu. Der Krieg beginnt, sobald der Gastgeber startet.", "You are watching. The war begins once the host starts."), 13f, Pal.DIM)
                .apply { setPadding(0, act.dp(14f), 0, 0) })
            else -> col.addView(Ui.text(act, tr("Warte, bis der Gastgeber den Krieg beginnt …", "Waiting for the host to begin the war …"), 13f, Pal.DIM)
                .apply { setPadding(0, act.dp(14f), 0, 0) })
        }
        chatBox(col)
    }

    private fun notifyButton(col: LinearLayout) {
        val base = ntfyBase; val t = topic
        if (base == null || t == null || mySeat < 0) return
        col.addView(Ui.button(act, tr("Zug-Nachrichten in der ntfy-App", "Turn messages in the ntfy app"), primary = false) { TurnAlerts.subscribe(act, base, t) }, full(8f))
    }

    // ------------------------------------------------------------------ Chat

    private val reactions get() = listOf(tr("Gnade!", "Mercy!"), tr("Rache!", "Revenge!"), tr("Gut gespielt", "Well played"), tr("Verräter!", "Traitor!"))

    private fun chatBox(col: LinearLayout) {
        if (!online) return
        col.addView(sectionTitle(tr("Lagerfeuer", "Campfire")))
        val lines = chat.takeLast(6)
        if (lines.isEmpty()) col.addView(Ui.text(act, tr("Noch still am Feuer.", "Quiet by the fire."), 12f, Pal.MUTED))
        for (l in lines) {
            col.addView(Ui.text(act, "${l.name}: ${l.text}", 12.5f, if (l.seat == mySeat) Pal.GOLD else Pal.TEXT).apply { setPadding(0, act.dp(2f), 0, 0) })
        }
        if (mySeat < 0) return
        val quick = Ui.row(act, spacingDp = 6f)
        for (r in reactions.take(2)) quick.addView(Ui.button(act, r, primary = false) { say(r) }, half())
        col.addView(quick, full(6f))
        val quick2 = Ui.row(act, spacingDp = 6f)
        for (r in reactions.drop(2)) quick2.addView(Ui.button(act, r, primary = false) { say(r) }, half())
        col.addView(quick2, full(6f))
        val line = Ui.row(act, spacingDp = 6f)
        line.addView(input(chatDraft, tr("Nachricht …", "Message …"), 140, InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { chatDraft = it }, half())
        line.addView(Ui.button(act, tr("Senden", "Send"), primary = false) { val t = chatDraft.trim(); if (t.isNotEmpty()) { chatDraft = ""; say(t) } })
        col.addView(line, full(6f))
    }

    private fun say(text: String) {
        Online.chat(server, code, token, text) { _, err ->
            if (err != null) { lastNote = Online.describe(err); rebuild() } else poll()
        }
    }

    // ------------------------------------------------------------------ Züge

    /** Führt einen eigenen Zug aus – lokal sofort, online über den Server. */
    private fun submit(move: VillageWar.Move, onLocal: (VillageWar.Outcome) -> Unit = {}) {
        if (!online) {
            val outcome = war.play(war.turn, move)
            outcome.raid?.let { showRaid(it, fresh = true) }
            onLocal(outcome)
            rebuild()
            scheduleAi()
            return
        }
        send(war.turn, move)
    }

    /** Wer nach dem aktuellen Dorf dran ist (für die Benachrichtigung). */
    private fun nextSeat(): Int {
        val n = war.villages.size
        for (k in 1..n) { val i = (war.turn + k) % n; if (!war.villages[i].fallen) return i }
        return -1
    }

    private fun send(seat: Int, move: VillageWar.Move) {
        if (busy || mySeat < 0) return
        // Vorab prüfen, damit nur gültige Züge auf den Server kommen.
        war.check(seat, move)?.let { lastNote = it; Sfx.play(Sfx.S.DENY); rebuild(); return }
        busy = true
        lastNote = null
        rebuild()
        Online.move(server, code, token, seat, applied, move.encode(), nextSeat()) { _, err ->
            busy = false
            if (err != null && err != "out_of_order") lastNote = Online.describe(err)
            if (err == null && move is VillageWar.Move.Pick) Sfx.play(Sfx.S.BUILT)
            poll()
        }
    }

    /** KI-Zug: lokal immer, online von jedem Mitspieler (gestaffelt, damit nicht alle gleichzeitig schicken). */
    private fun scheduleAi() {
        handler.removeCallbacks(aiTask)
        if (phase != Phase.GAME || war.villages.isEmpty() || war.over) return
        if (!war.current.ai) return
        if (online && mySeat < 0) return
        handler.postDelayed(aiTask, if (online) 600L + mySeat * 400L else 900L)
    }

    private fun aiTurn() {
        if (phase != Phase.GAME || war.over || !war.current.ai) return
        if (online && (mySeat < 0 || busy)) { scheduleAi(); return }
        val move = VillageWarAi.decide(war) ?: return
        if (online) { send(war.turn, move); return }
        val outcome = war.play(war.turn, move)
        outcome.raid?.let { showRaid(it, fresh = true); Sfx.play(if (it.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.7f) }
        rebuild()
        scheduleAi()
    }

    /** Zugzeit abgelaufen: Ein Mitspieler lässt die KI für den Säumigen ziehen. */
    private fun timeoutMove() {
        if (!online || mySeat < 0 || busy || war.over || war.villages.isEmpty()) return
        if (war.current.ai) return
        handler.postDelayed({
            if (timeLeft == 0 && !busy && !war.over) VillageWarAi.decide(war)?.let { send(war.turn, it) }
        }, 300L + mySeat * 400L)
    }

    private fun clockText(): String {
        val left = timeLeft ?: return ""
        val secs = (left - ((SystemClock.uptimeMillis() - timeLeftAt) / 1000).toInt()).coerceAtLeast(0)
        val s = when {
            secs >= 86400 -> "${secs / 86400} d ${(secs % 86400) / 3600} h"
            secs >= 3600 -> "${secs / 3600} h ${(secs % 3600) / 60} min"
            else -> "%d:%02d".format(secs / 60, secs % 60)
        }
        return tr("Zugzeit: $s", "Turn time: $s") + if (secs == 0) tr(" – die KI übernimmt", " – the AI takes over") else ""
    }

    private fun clock(col: LinearLayout) {
        if (!online || timeLeft == null) return
        val v = Ui.text(act, clockText(), 12.5f, Pal.EMBER, bold = true).apply { setPadding(0, act.dp(4f), 0, 0) }
        clockView = v
        col.addView(v)
    }

    private fun waiting(col: LinearLayout) {
        val v = war.current
        val text = when {
            v.ai -> tr("Die KI von ${v.name} überlegt …", "${v.name}'s AI is thinking …")
            online -> tr("Warte auf ${v.owner} (${v.name}) …", "Waiting for ${v.owner} (${v.name}) …")
            else -> tr("Warte …", "Waiting …")
        }
        if (online && mySeat < 0) col.addView(Ui.text(act, tr("Du schaust zu.", "You are watching."), 12.5f, Pal.DIM))
        col.addView(Ui.text(act, text, 15f, Pal.GOLD, bold = true))
        clock(col)
        if (online && mySeat == 0 && !v.ai && war.turn != 0) {
            col.addView(Ui.text(act, tr("Hängt jemand fest? Du kannst sein Dorf der KI übergeben.", "Someone stuck? You can hand their village to the AI."), 12f, Pal.MUTED)
                .apply { setPadding(0, act.dp(6f), 0, 0) })
            col.addView(Ui.button(act, tr("${v.name} an KI übergeben", "Hand ${v.name} to the AI"), primary = false, enabled = !busy) {
                busy = true; rebuild()
                Online.handToAi(server, code, token, war.turn) { r, err ->
                    busy = false
                    if (r == null) { lastNote = Online.describe(err); rebuild() } else { syncSeats(r); rebuild(); scheduleAi() }
                }
            }, full(6f))
        }
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(6f), 0, 0) }) }
        raidBox(col)
        if (war.villages.any { it.warriors.isNotEmpty() }) {
            if (online && mySeat in war.villages.indices && war.villages[mySeat].warriors.isNotEmpty()) ownVillage(col, war.villages[mySeat])
            chatBox(col)
            chronicle(col)
            villageList(col)
        } else chatBox(col)
    }

    private fun choose(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, if (online) tr("Wähle deine Einheiten", "Pick your units") else tr("Gerät an ${v.owner} geben", "Pass the device to ${v.owner}"), 15f, Pal.GOLD, bold = true))
        clock(col)
        col.addView(Ui.text(act, tr("Dein Dorf: ${v.faction.label} · ${v.faction.techStrand}", "Your village: ${v.faction.label} · ${v.faction.techStrand}"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, act.dp(2f)) })
        powerLine(col, v)
        col.addView(Ui.text(act, tr(
            "Wähle genau ${VillageWar.PICK} Einheiten aus den sieben deiner Fraktion. Danach ist der Nächste dran.",
            "Pick exactly ${VillageWar.PICK} of your faction's seven units. Then it is the next player's turn.",
        ), 12.5f, Pal.TEXT).apply { setPadding(0, act.dp(4f), 0, 0) })
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(4f), 0, 0) }) }

        for (b in Body.entries.filter { it.roster && it.faction == v.faction }) {
            val on = b in picked
            val st = b.stats
            col.addView(Ui.card(
                act, null, b.label,
                tr("${b.info}\nLeben ${st.hp.toInt()} · Angriff ${st.attack.toInt()} · Stufe ${b.tier}",
                    "${b.info}\nHealth ${st.hp.toInt()} · attack ${st.attack.toInt()} · tier ${b.tier}"),
                state = if (on) Ui.chip(act, "${picked.indexOf(b) + 1}", Pal.GOLD, fill = true) else null,
                highlighted = on,
            ) { toggle(b) }, full(6f))
        }

        col.addView(Ui.button(act, tr("Bestätigen (${picked.size}/${VillageWar.PICK})", "Confirm (${picked.size}/${VillageWar.PICK})"), enabled = picked.size == VillageWar.PICK && !busy) {
            submit(VillageWar.Move.Pick(picked.toList())) { outcome ->
                if (outcome.error == null) {
                    Sfx.play(Sfx.S.BUILT)
                    picked.clear()
                    lastNote = null
                } else lastNote = outcome.error
            }
        }, full(10f))
        chatBox(col)
    }

    // ------------------------------------------------------------------ Spielzug

    private fun play(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, if (online) tr("Du bist am Zug · ${v.name} (${v.faction.label})", "Your turn · ${v.name} (${v.faction.label})")
            else tr("${v.owner} · ${v.name} (${v.faction.label}) ist am Zug.", "${v.owner} · ${v.name} (${v.faction.label}) is up."), 14.5f, Pal.GOLD, bold = true))
        clock(col)
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(2f), 0, 0) }) }
        raidBox(col)

        ownVillage(col, v)
        powerLine(col, v)

        val acts = Ui.row(act, spacingDp = 8f)
        acts.addView(Ui.button(act, tr("Mustern (${VillageWar.MUSTER_COST})", "Muster (${VillageWar.MUSTER_COST})"), primary = false, enabled = !busy) {
            submit(VillageWar.Move.Muster) { o ->
                if (o.error == null) Sfx.play(Sfx.S.BUILT) else Sfx.play(Sfx.S.DENY)
                lastNote = o.error; clearRaid()
            }
        }, half())
        acts.addView(Ui.button(act, tr("Zurückholen (${VillageWar.RECRUIT_COST})", "Revive (${VillageWar.RECRUIT_COST})"), primary = false, enabled = !busy) {
            submit(VillageWar.Move.Recruit) { o ->
                if (o.error == null) Sfx.play(Sfx.S.HATCH) else Sfx.play(Sfx.S.DENY)
                lastNote = o.error; clearRaid()
            }
        }, half())
        col.addView(acts, full(8f))

        col.addView(sectionTitle(tr("Angreifen", "Attack")))
        if (war.rules.ring) col.addView(Ui.text(act, tr("Ring-Karte: nur deine Nachbarn sind in Reichweite.", "Ring map: only your neighbours are in reach."), 11.5f, Pal.MUTED))
        for (t in war.neighbours(v)) {
            val i = war.indexOf(t)
            val ally = war.allied(v, t)
            col.addView(Ui.card(
                act, null, "${who(t)} · ${t.faction.label}",
                villageDesc(t) + if (ally) tr("\nVerbündet – ein Angriff ist Verrat.", "\nAllied – an attack is treachery.") else "",
                state = Ui.chip(act, if (ally) tr("Verrat", "betray") else tr("angreifen", "attack"), if (ally) Pal.DANGER else Pal.EMBER),
                enabled = !busy,
            ) { if (!busy) raid(i) }, full(6f))
        }

        if (war.rules.pacts) pactSection(col, v)

        chatBox(col)
        chronicle(col)
        villageList(col)
    }

    private fun pactSection(col: LinearLayout, v: VillageWar.Village) {
        val me = war.indexOf(v)
        val others = war.living.filter { it !== v && !war.allied(v, it) }
        if (others.isEmpty()) return
        col.addView(sectionTitle(tr("Bündnisse", "Pacts")))
        col.addView(Ui.text(act, tr("Ein Angebot kostet den Zug. Bietet der andere auch an, gilt das Bündnis. Wer einen Verbündeten angreift, begeht Verrat.",
            "An offer costs your turn. If the other side offers too, the pact stands. Attacking an ally is treachery."), 11.5f, Pal.MUTED))
        for (t in others) {
            val i = war.indexOf(t)
            val theyOffered = me in t.offers
            val iOffered = i in v.offers
            col.addView(Ui.card(
                act, null, who(t),
                when {
                    theyOffered -> tr("bietet dir ein Bündnis an", "offers you a pact")
                    iOffered -> tr("Angebot gemacht – wartet auf Antwort", "offer made – awaiting an answer")
                    t.betrayals > 0 -> tr("hat schon ${t.betrayals}× verraten", "has betrayed ${t.betrayals}× already")
                    else -> tr("kein Bündnis", "no pact")
                },
                state = Ui.chip(act, if (theyOffered) tr("annehmen", "accept") else if (iOffered) tr("angeboten", "offered") else tr("anbieten", "offer"),
                    if (theyOffered) Pal.GOOD else Pal.DIM, fill = theyOffered),
                enabled = !busy && !iOffered,
            ) {
                if (!busy && !iOffered) submit(VillageWar.Move.Pact(i)) { o -> lastNote = o.error; clearRaid(); if (o.error == null) Sfx.play(Sfx.S.BUILT) else Sfx.play(Sfx.S.DENY) }
            }, full(6f))
        }
    }

    private fun villageDesc(t: VillageWar.Village): String =
        tr("Palisade ${t.walls.toInt()} · Krieger ${t.aliveWarriors.size} · Macht ${t.might.toInt()} · ${t.gold} Gold",
            "Palisade ${t.walls.toInt()} · warriors ${t.aliveWarriors.size} · might ${t.might.toInt()} · ${t.gold} gold") +
            if (war.rules.powers && t.ember > 0) tr(" · Glut ${t.ember}", " · embers ${t.ember}") else ""

    private fun powerLine(col: LinearLayout, v: VillageWar.Village) {
        if (!war.rules.powers) return
        val text = when (v.system) {
            FactionSystem.MOOD -> tr("Stimmung: +${VillageWar.MOOD_TITHE} Gold je Zug, Mustern heilt ${(VillageWar.MOOD_MUSTER_HEAL * 100).toInt()} %.",
                "Mood: +${VillageWar.MOOD_TITHE} gold per turn, mustering heals ${(VillageWar.MOOD_MUSTER_HEAL * 100).toInt()} %.")
            FactionSystem.EMBER -> tr("Glut ${v.ember}/${VillageWar.EMBER_MAX}: +${(v.ember * VillageWar.EMBER_PER_STACK * 100).toInt()} % Schaden. Siege nähren sie, jeder Zug kühlt ab.",
                "Embers ${v.ember}/${VillageWar.EMBER_MAX}: +${(v.ember * VillageWar.EMBER_PER_STACK * 100).toInt()} % damage. Victories feed them, every turn cools.")
            FactionSystem.SILENCE -> tr("Stille: Deine Krieger nehmen ${100 - (VillageWar.SILENCE_TAKEN * 100).toInt()} % weniger Schaden.",
                "Silence: your warriors take ${100 - (VillageWar.SILENCE_TAKEN * 100).toInt()} % less damage.")
        }
        col.addView(Ui.text(act, text, 12f, Pal.DIM).apply { setPadding(0, act.dp(4f), 0, 0) })
    }

    private fun ownVillage(col: LinearLayout, v: VillageWar.Village) {
        col.addView(Ui.text(act, tr("${v.name}: Palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} Gold", "${v.name}: palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} gold"),
            13f, Pal.TEXT, bold = true).apply { setPadding(0, act.dp(8f), 0, act.dp(2f)) })
        for (w in v.warriors) {
            col.addView(Ui.text(act, "· ${w.body.label}: ${w.hp.toInt()} / ${w.maxHp.toInt()}", 12f, if (w.alive) Pal.DIM else Pal.DANGER))
        }
    }

    private fun showRaid(r: VillageWar.Raid, fresh: Boolean) {
        lastRaid = r
        raidFresh = fresh
        val a = war.villages.getOrNull(r.attackerIndex)
        val d = war.villages.getOrNull(r.defenderIndex)
        raidScene = if (a != null && d != null) Triple(
            a.warriors.map { it.body to it.alive },
            d.warriors.map { it.body to it.alive },
            d.walls,
        ) else null
    }

    private fun clearRaid() { lastRaid = null; raidScene = null }

    private fun raidBox(col: LinearLayout) {
        val r = lastRaid ?: return
        raidScene?.let { (att, def, walls) ->
            col.addView(RaidView(act, r, att, def, walls, still = !raidFresh), full(6f))
            raidFresh = false
        }
        val text = buildString {
            appendLine(r.lines.joinToString("\n"))
            append(tr("Verluste: ${r.attackerLosses} beim Angreifer, ${r.defenderLosses} beim Verteidiger · ${r.ticks} Schlagwechsel", "Losses: ${r.attackerLosses} attacker, ${r.defenderLosses} defender · ${r.ticks} exchanges"))
            if (r.conquered) append(tr("\nBeute: ${r.loot} Gold.", "\nLoot: ${r.loot} gold."))
        }
        col.addView(Ui.text(act, text, 12.5f, if (r.conquered) Pal.GOOD else if (r.betrayal) Pal.DANGER else Pal.TEXT).apply {
            setPadding(act.dp(8f), act.dp(6f), act.dp(8f), act.dp(6f))
            background = Ui.panelBg(act, 10f)
        }, full(6f))
    }

    private fun chronicle(col: LinearLayout) {
        col.addView(sectionTitle(tr("Chronik", "Chronicle")))
        val lines = war.log.takeLast(6).reversed()
        if (lines.isEmpty()) col.addView(Ui.text(act, tr("Noch nichts geschehen.", "Nothing has happened yet."), 12f, Pal.MUTED))
        for (line in lines) col.addView(Ui.text(act, "· $line", 12f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, 0) })
    }

    private fun villageList(col: LinearLayout) {
        col.addView(sectionTitle(tr("Dörfer", "Villages")))
        val viewer = when {
            online && mySeat >= 0 -> war.villages.getOrNull(mySeat)
            !online -> war.current
            else -> null
        }
        for (t in war.villages) {
            val marks = mutableListOf<String>()
            marks += when {
                t.fallen -> tr("gefallen", "fallen")
                t === war.current -> tr("am Zug", "up")
                else -> tr("steht", "standing")
            }
            if (viewer != null && t !== viewer && war.allied(viewer, t)) marks += tr("verbündet", "allied")
            if (t.betrayals > 0) marks += tr("Verräter", "traitor")
            if (war.rules.powers && t.ember > 0) marks += tr("Glut ${t.ember}", "embers ${t.ember}")
            col.addView(Ui.text(act, "${who(t)} · ${t.faction.label} · ${marks.joinToString(" · ")}", 12f,
                when {
                    t.fallen -> Pal.DANGER
                    t === viewer || t === war.current -> Pal.GOLD
                    else -> Pal.DIM
                }))
        }
    }

    private fun raid(target: Int) {
        submit(VillageWar.Move.Attack(target)) { o ->
            lastNote = o.error
            o.raid?.let { Sfx.play(if (it.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.9f) }
        }
    }

    // ------------------------------------------------------------------ Ende

    private fun finish(col: LinearLayout) {
        val w = war.winner
        col.addView(Ui.text(act, if (w != null) tr("${who(w)} – ${w.faction.label} – steht allein.", "${who(w)} – ${w.faction.label} – stands alone.") else tr("Niemand steht mehr.", "Nobody is left standing."), 15f, Pal.GOLD, bold = true))
        raidBox(col)
        col.addView(Ui.text(act, tr("Endstand nach Runde ${war.round}:", "Final standings after round ${war.round}:"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(8f), 0, act.dp(6f)) })
        for ((i, v) in war.standings().withIndex()) {
            col.addView(Ui.text(act, "${i + 1}. ${who(v)} · ${v.faction.label} · ${v.gold} ${tr("Gold", "gold")}${if (v.fallen) tr(" · gefallen", " · fallen") else ""}", 13f,
                if (i == 0) Pal.GOLD else Pal.DIM).apply { setPadding(0, act.dp(3f), 0, 0) })
        }
        col.addView(Ui.text(act, tr("Erbeutet: ${war.standings().sumOf { it.plundered.toInt() }} Gold · ${war.log.size} Einträge", "Plundered: ${war.standings().sumOf { it.plundered.toInt() }} gold · ${war.log.size} entries"), 12f, Pal.MUTED).apply { setPadding(0, act.dp(8f), 0, 0) })
        if (online && ranks.isNotEmpty()) {
            col.addView(sectionTitle(tr("Rangliste", "Leaderboard")))
            rankList(col, ranks.take(10))
        }
        col.addView(Ui.button(act, tr("Neuer Krieg", "New war")) { reset() }, full(12f))
        chatBox(col)
    }

    private fun reset() {
        if (online) prefs.edit().remove("mpRoom").apply()
        handler.removeCallbacksAndMessages(null)
        polling = false
        online = false; room = null; code = ""; token = ""; mySeat = -1; applied = 0; timeLeft = null
        chat.clear()
        war = VillageWar()
        picked.clear(); clearRaid(); lastNote = null
        phase = Phase.SETUP
        rebuild()
    }

    private fun leave() {
        when {
            phase == Phase.JOIN || phase == Phase.BROWSE || phase == Phase.RANKS -> { phase = Phase.SETUP; lastNote = null; rebuild() }
            online || (phase == Phase.GAME && !war.over) -> {
                // Online bleibt der Raum gemerkt: „Zurück in Raum …“ holt einen wieder hinein.
                handler.removeCallbacksAndMessages(null)
                polling = false
                online = false; room = null; applied = 0; timeLeft = null
                chat.clear()
                war = VillageWar(); picked.clear(); clearRaid(); lastNote = null
                phase = Phase.SETUP
                rebuild()
            }
            else -> onClose()
        }
    }

    private fun sectionTitle(text: String) = Ui.text(act, text, 15f, Pal.GOLD, bold = true, serif = true)
        .apply { setPadding(0, act.dp(14f), 0, act.dp(4f)) }

    private fun input(value: String, hint: String, max: Int, type: Int = InputType.TYPE_TEXT_FLAG_CAP_WORDS, onChange: (String) -> Unit) = EditText(act).apply {
        setText(value)
        this.hint = hint
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT or type
        filters = arrayOf(InputFilter.LengthFilter(max))
        setTextColor(Pal.TEXT)
        setHintTextColor(Pal.MUTED)
        typeface = Pal.SANS_BOLD
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * Pal.textScale)
        background = Ui.panelBg(act, 10f, Color.parseColor("#1F1A16"), Color.parseColor("#181410"), Pal.BORDER, 1f)
        setPadding(act.dp(12f), act.dp(10f), act.dp(12f), act.dp(10f))
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { onChange(s?.toString() ?: "") }
        })
    }

    private fun toggle(b: Body) {
        when {
            b in picked -> picked.remove(b)
            picked.size >= VillageWar.PICK -> {
                lastNote = tr("Höchstens ${VillageWar.PICK} Einheiten.", "At most ${VillageWar.PICK} units.")
                Sfx.play(Sfx.S.DENY)
            }
            else -> picked += b
        }
        rebuild()
    }
}
