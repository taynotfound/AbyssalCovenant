package de.taymaerz.abyssal

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.VillageWar
import de.taymaerz.abyssal.core.VillageWarAi
import de.taymaerz.abyssal.core.tr

/**
 * Oberfläche für „Krieg der Dörfer“ in drei Spielarten:
 *
 * - **Lokal:** 2–12 Spieler geben ein Gerät reihum weiter; jeder Sitz kann auch die KI sein.
 * - **Online erstellen:** Dieses Gerät eröffnet einen Raum auf dem Server und bekommt einen Code.
 *   Freie Sitze übernimmt beim Start die KI; ihre Züge rechnet der Gastgeber.
 * - **Online beitreten:** Mit dem Code in einen offenen Raum.
 *
 * Online schickt jedes Gerät nur seine eigenen Züge; alle Geräte spielen die Zugliste des Raums auf
 * demselben Seed nach (siehe `core/VillageWar.kt` und `server/index.js`).
 */
class VillageWarPopup(private val act: Context, private val onClose: () -> Unit) : FrameLayout(act) {

    private enum class Phase { SETUP, JOIN, LOBBY, GAME }

    internal var war = VillageWar()
    private var phase = Phase.SETUP
    private var players = 4
    /** Welche Sitze die KI spielt (Index = Sitz). */
    private val aiSeats = BooleanArray(VillageWar.MAX_PLAYERS)
    private val picked = mutableListOf<Body>()
    private var lastRaid: VillageWar.Raid? = null
    private var lastNote: String? = null

    // ------------------------------------------------------------------ Online-Zustand
    private val prefs = act.getSharedPreferences("abyssal", Context.MODE_PRIVATE)
    private var server = prefs.getString("mpServer", null) ?: Online.DEFAULT_SERVER
    private var playerName = prefs.getString("mpName", null) ?: ""
    private var joinCode = ""
    private var online = false
    private var code = ""
    private var token = ""
    private var mySeat = -1
    private var room: Online.Room? = null
    /** So viele Züge des Raums sind in [war] schon nachgespielt. */
    private var applied = 0
    private var busy = false
    private var polling = false
    /** Fingerabdruck der zuletzt gezeigten Raumlage – nur bei Änderungen neu zeichnen. */
    private var roomStamp = ""
    private var scroll: ScrollView? = null
    private var keepScroll = 0
    private var lastPhaseKey = ""

    private val handler = Handler(Looper.getMainLooper())
    private val pollTask = object : Runnable {
        override fun run() {
            if (!online || !isAttachedToWindow) { polling = false; return }
            poll()
            handler.postDelayed(this, if (room?.started == true) 1200L else 2000L)
        }
    }
    private val aiTask = Runnable { aiTurn() }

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

    /** Nur für Tests: Spielstand vorbereiten und neu zeichnen. */
    internal fun prepareForTest(count: Int, withUnits: Boolean = false, ai: Int = 0) {
        war = VillageWar(1)
        war.start(count)
        war.villages.forEachIndexed { i, v -> v.ai = i >= count - ai; v.owner = if (v.ai) tr("KI", "AI") else tr("Spieler ${i + 1}", "Player ${i + 1}") }
        if (withUnits) repeat(count) {
            war.chooseUnits(Body.entries.filter { it.roster && it.faction == war.current.faction }.take(3))
        }
        phase = Phase.GAME
        rebuild()
    }

    /** Nur für Tests: die Lobby eines Online-Raums zeigen. */
    internal fun prepareLobbyForTest(r: Online.Room, seat: Int) {
        online = true; room = r; code = r.code; mySeat = seat
        phase = Phase.LOBBY
        rebuild()
    }

    internal fun rebuild() {
        // Scrollposition behalten, solange derselbe Bildschirm neu gezeichnet wird.
        val key = "$phase/${war.turn}/${war.waitingForUnits}/${war.over}/${myTurn()}"
        keepScroll = if (key == lastPhaseKey) scroll?.scrollY ?: 0 else 0
        lastPhaseKey = key
        removeAllViews()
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
        if (keepScroll > 0) { val y = keepScroll; scroll.post { scroll.scrollTo(0, y) } }
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = act.dp(8f) })

        when (phase) {
            Phase.SETUP -> setup(col)
            Phase.JOIN -> joinScreen(col)
            Phase.LOBBY -> lobby(col)
            Phase.GAME -> when {
                war.over -> finish(col)
                war.waitingForUnits -> if (myTurn()) choose(col) else waiting(col)
                else -> if (myTurn()) play(col) else waiting(col)
            }
        }

        val back = when {
            online -> tr("Raum verlassen", "Leave room")
            phase == Phase.JOIN -> tr("Zurück", "Back")
            phase == Phase.GAME && !war.over -> tr("Krieg abbrechen", "Abandon war")
            else -> tr("Zurück zum Titel", "Back to title")
        }
        card.addView(Ui.button(act, back, primary = false) { leave() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })
        addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            setMargins(act.dp(10f), act.dp(10f), act.dp(10f), act.dp(10f))
        })
    }

    private fun subtitle(): String = when (phase) {
        Phase.SETUP -> tr("2–12 Spieler · auf einem Gerät, gegen die KI oder online.", "2–12 players · on one device, against the AI or online.")
        Phase.JOIN -> tr("Einem Online-Raum beitreten.", "Join an online room.")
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

    // ------------------------------------------------------------------ Aufbau

    private fun setup(col: LinearLayout) {
        col.addView(Ui.text(act, tr(
            "Jeder führt ein Dorf seiner Fraktion, wählt drei Einheiten und greift reihum die anderen Dörfer an. Ein Dorf fällt, wenn die Palisade bricht und kein Krieger mehr steht. Wer zuletzt steht, gewinnt. Eine Razzia löscht kein frisches Dorf aus: Nur angeschlagene Krieger fallen (höchstens ${VillageWar.RAID_MAX_KILLS} je Seite), und im eigenen Zug flickt jedes Dorf ${VillageWar.WALL_MENDING.toInt()} Palisade.",
            "Everyone runs a village of their faction, picks three units and attacks the other villages in turn. A village falls when its palisade breaks and no warrior is left standing. The last one standing wins. A raid never wipes out a fresh village: only wounded warriors fall (at most ${VillageWar.RAID_MAX_KILLS} per side), and every village patches ${VillageWar.WALL_MENDING.toInt()} palisade on its own turn.",
        ), 13f, Pal.TEXT))

        val row = Ui.row(act, spacingDp = 8f)
        row.addView(Ui.button(act, "–", primary = false) { players = (players - 1).coerceAtLeast(VillageWar.MIN_PLAYERS); rebuild() })
        row.addView(Ui.text(act, tr("$players Dörfer", "$players villages"), 16f, Pal.GOLD, bold = true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Ui.button(act, "+", primary = false) { players = (players + 1).coerceAtMost(VillageWar.MAX_PLAYERS); rebuild() })
        col.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(12f) })

        col.addView(sectionTitle(tr("Wer spielt?", "Who plays?")))
        col.addView(Ui.text(act, tr("Tippe einen Sitz an, um zwischen Mensch und KI zu wechseln. Online wird Sitz 1 dein Platz; freie Menschen-Sitze übernimmt beim Start die KI.",
            "Tap a seat to switch between human and AI. Online, seat 1 is yours; free human seats are taken over by the AI at the start."), 12f, Pal.MUTED))
        for (i in 0 until players) {
            val ai = aiSeats[i]
            col.addView(Ui.card(
                act, null, tr("Sitz ${i + 1}", "Seat ${i + 1}"),
                if (ai) tr("Computer – zieht von selbst", "Computer – moves on its own") else tr("Mensch", "Human"),
                state = Ui.chip(act, if (ai) tr("KI", "AI") else tr("Mensch", "Human"), if (ai) Pal.EMBER else Pal.GOLD, fill = !ai),
            ) { aiSeats[i] = !aiSeats[i]; rebuild() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
        }
        val quick = Ui.row(act, spacingDp = 8f)
        quick.addView(Ui.button(act, tr("Alle Mensch", "All human"), primary = false) { aiSeats.fill(false); rebuild() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        quick.addView(Ui.button(act, tr("Ich gegen KI", "Me vs. AI"), primary = false) { aiSeats.fill(true); aiSeats[0] = false; rebuild() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(quick, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })

        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(8f), 0, 0) }) }

        col.addView(sectionTitle(tr("Auf diesem Gerät", "On this device")))
        col.addView(Ui.button(act, tr("Krieg beginnen", "Begin the war")) { startLocal() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        col.addView(sectionTitle(tr("Online", "Online")))
        col.addView(Ui.text(act, tr("Dein Name", "Your name"), 12f, Pal.DIM))
        col.addView(input(playerName, tr("z. B. Tay", "e.g. Tay"), 20) { playerName = it })
        val on = Ui.row(act, spacingDp = 8f)
        on.addView(Ui.button(act, tr("Raum erstellen", "Create room"), enabled = !busy) { createRoom() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        on.addView(Ui.button(act, tr("Beitreten", "Join"), primary = false) { phase = Phase.JOIN; lastNote = null; rebuild() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(on, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(8f) })

        savedRoom()?.let { (c, _, _) ->
            col.addView(Ui.button(act, tr("Zurück in Raum $c", "Back into room $c"), primary = false, enabled = !busy) { rejoin() },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(8f) })
        }

        col.addView(Ui.text(act, tr("Server", "Server"), 12f, Pal.DIM).apply { setPadding(0, act.dp(12f), 0, 0) })
        col.addView(input(server, Online.DEFAULT_SERVER, 120, InputType.TYPE_TEXT_VARIATION_URI) { server = it })
        col.addView(Ui.text(act, tr("Jede Fraktion kommt nur einmal vor; die Reihenfolge wird ausgelost.", "Each faction appears only once; the order is drawn at random."),
            12f, Pal.MUTED).apply { setPadding(0, act.dp(8f), 0, 0) })
    }

    private fun startLocal() {
        Sfx.play(Sfx.S.HORN)
        war = VillageWar()
        lastNote = war.start(players)
        if (lastNote != null) return rebuild()
        var humans = 0
        war.villages.forEachIndexed { i, v ->
            v.ai = aiSeats[i]
            v.owner = if (v.ai) tr("KI", "AI") else tr("Spieler ${++humans}", "Player ${++humans}")
        }
        online = false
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
        col.addView(Ui.button(act, if (busy) tr("Verbinde …", "Connecting …") else tr("Beitreten", "Join"), enabled = !busy) { joinRoom() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(12f) })
        col.addView(Ui.button(act, tr("Zurück", "Back"), primary = false) { phase = Phase.SETUP; lastNote = null; rebuild() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(8f) })
    }

    // ------------------------------------------------------------------ Online: Raum

    private fun rememberInputs() {
        prefs.edit().putString("mpServer", server.trim()).putString("mpName", playerName.trim()).apply()
    }

    private fun createRoom() {
        if (busy) return
        rememberInputs()
        busy = true; lastNote = tr("Raum wird eröffnet …", "Opening room …"); rebuild()
        Online.create(server, name(), (0 until players).map { it != 0 && aiSeats[it] }) { t, err ->
            busy = false
            if (t == null) { lastNote = Online.describe(err); rebuild(); return@create }
            enterRoom(t)
        }
    }

    private fun joinRoom() {
        if (busy) return
        if (joinCode.trim().length != 5) { lastNote = tr("Der Code hat fünf Zeichen.", "The code has five characters."); return rebuild() }
        rememberInputs()
        busy = true; lastNote = null; rebuild()
        Online.join(server, joinCode, name()) { t, err ->
            busy = false
            if (t == null) { lastNote = Online.describe(err); rebuild(); return@join }
            enterRoom(t)
        }
    }

    private fun name(): String = playerName.trim().ifBlank { tr("Kultist", "Cultist") }

    private fun enterRoom(t: Online.Ticket) {
        Sfx.play(Sfx.S.HORN)
        online = true
        code = t.room.code; token = t.token; mySeat = t.seat
        prefs.edit().putString("mpRoom", "$code|$token|$mySeat").apply()
        room = t.room
        applied = 0
        war = VillageWar(t.room.seed)
        phase = Phase.LOBBY
        lastNote = null
        onRoom(t.room)
        startPolling()
    }

    private fun savedRoom(): Triple<String, String, Int>? {
        val parts = prefs.getString("mpRoom", null)?.split('|') ?: return null
        if (parts.size != 3) return null
        return Triple(parts[0], parts[1], parts[2].toIntOrNull() ?: return null)
    }

    private fun rejoin() {
        val (c, t, s) = savedRoom() ?: return
        busy = true; lastNote = null; rebuild()
        Online.poll(server, c, 0) { r, err ->
            busy = false
            if (r == null) {
                if (err == "no_room") prefs.edit().remove("mpRoom").apply()
                lastNote = Online.describe(err); rebuild(); return@poll
            }
            enterRoom(Online.Ticket(t, s, r))
        }
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        handler.post(pollTask)
    }

    private fun poll() {
        if (!online || busy) return
        Online.poll(server, code, applied) { r, err ->
            if (r == null) {
                // Netzaussetzer: still weiterversuchen, nur einen Hinweis zeigen.
                val note = Online.describe(err)
                if (lastNote != note) { lastNote = note; rebuild() }
                if (err == "no_room") { online = false; prefs.edit().remove("mpRoom").apply() }
                return@poll
            }
            var changed = false
            if (lastNote == Online.describe("network")) { lastNote = null; changed = true }
            val stamp = "${r.started}|${r.total}|" + r.seats.joinToString(",") { "${it.ai}${it.taken}${it.name}" }
            if (changed || stamp != roomStamp || r.moves.isNotEmpty()) onRoom(r)
        }
    }

    /** Neuer Stand vom Server: Sitze übernehmen, Spiel starten, fehlende Züge nachspielen. */
    private fun onRoom(r: Online.Room) {
        val wasStarted = room?.started == true && war.villages.isNotEmpty()
        room = r
        roomStamp = "${r.started}|${r.total}|" + r.seats.joinToString(",") { "${it.ai}${it.taken}${it.name}" }
        if (!r.started) {
            phase = Phase.LOBBY
            rebuild()
            return
        }
        if (!wasStarted || war.villages.isEmpty()) {
            war = VillageWar(r.seed)
            war.start(r.seats.size)
            applied = 0
            phase = Phase.GAME
            Sfx.play(Sfx.S.HORN)
        }
        syncSeats(r)
        if (r.since == applied) {
            for (m in r.moves) {
                val move = VillageWar.Move.decode(m.move)
                if (move != null) {
                    val outcome = war.play(m.seat, move)
                    outcome.raid?.let { raid -> lastRaid = raid; Sfx.play(if (raid.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.7f) }
                    if (move is VillageWar.Move.Pick && m.seat == mySeat) picked.clear()
                }
                applied++
            }
        }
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

    private fun lobby(col: LinearLayout) {
        val r = room ?: return
        col.addView(Ui.text(act, tr("Raumcode", "Room code"), 12f, Pal.DIM))
        col.addView(Ui.text(act, r.code, 34f, Pal.GOLD, bold = true).apply { letterSpacing = 0.25f; setTextIsSelectable(true) })
        col.addView(Ui.text(act, tr("Gib diesen Code deinen Mitspielern. Sie tippen auf „Beitreten“ und geben ihn ein.",
            "Give this code to the other players. They tap “Join” and enter it."), 12.5f, Pal.TEXT))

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

        if (mySeat == 0) {
            val open = r.seats.count { !it.ai && !it.taken }
            col.addView(Ui.button(act, if (open == 1) tr("Starten (1 freier Sitz → KI)", "Start (1 open seat → AI)") else if (open > 0) tr("Starten ($open freie Sitze → KI)", "Start ($open open seats → AI)") else tr("Krieg beginnen", "Begin the war"), enabled = !busy) {
                busy = true; rebuild()
                Online.start(server, code, token) { nr, err ->
                    busy = false
                    if (nr == null) { lastNote = Online.describe(err); rebuild() } else onRoom(nr)
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(14f) })
        } else {
            col.addView(Ui.text(act, tr("Warte, bis der Gastgeber den Krieg beginnt …", "Waiting for the host to begin the war …"), 13f, Pal.DIM)
                .apply { setPadding(0, act.dp(14f), 0, 0) })
        }
    }

    // ------------------------------------------------------------------ Züge

    /** Führt einen eigenen Zug aus – lokal sofort, online über den Server. */
    private fun submit(move: VillageWar.Move, onLocal: (VillageWar.Outcome) -> Unit = {}) {
        if (!online) {
            val outcome = war.play(war.turn, move)
            onLocal(outcome)
            rebuild()
            scheduleAi()
            return
        }
        send(mySeat, move)
    }

    private fun send(seat: Int, move: VillageWar.Move) {
        if (busy) return
        // Vorab prüfen, damit nur gültige Züge auf den Server kommen.
        war.check(seat, move)?.let { lastNote = it; Sfx.play(Sfx.S.DENY); rebuild(); return }
        busy = true
        lastNote = null
        rebuild()
        Online.move(server, code, token, seat, applied, move.encode()) { _, err ->
            busy = false
            if (err != null && err != "out_of_order") lastNote = Online.describe(err)
            if (err == null && move is VillageWar.Move.Pick) Sfx.play(Sfx.S.BUILT)
            poll()
        }
    }

    /** KI-Zug: lokal immer, online nur auf dem Gerät des Gastgebers. */
    private fun scheduleAi() {
        handler.removeCallbacks(aiTask)
        if (phase != Phase.GAME || war.villages.isEmpty() || war.over) return
        if (!war.current.ai) return
        if (online && mySeat != 0) return
        handler.postDelayed(aiTask, if (online) 600L else 900L)
    }

    private fun aiTurn() {
        if (phase != Phase.GAME || war.over || !war.current.ai) return
        if (online && (mySeat != 0 || busy)) { scheduleAi(); return }
        val move = VillageWarAi.decide(war) ?: return
        if (online) { send(war.turn, move); return }
        val outcome = war.play(war.turn, move)
        outcome.raid?.let { lastRaid = it; Sfx.play(if (it.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.7f) }
        rebuild()
        scheduleAi()
    }

    private fun waiting(col: LinearLayout) {
        val v = war.current
        val text = when {
            v.ai -> tr("Die KI von ${v.name} überlegt …", "${v.name}'s AI is thinking …")
            online -> tr("Warte auf ${v.owner} (${v.name}) …", "Waiting for ${v.owner} (${v.name}) …")
            else -> tr("Warte …", "Waiting …")
        }
        col.addView(Ui.text(act, text, 15f, Pal.GOLD, bold = true))
        if (online && mySeat == 0 && !v.ai && war.turn != 0) {
            col.addView(Ui.text(act, tr("Hängt jemand fest? Du kannst sein Dorf der KI übergeben.", "Someone stuck? You can hand their village to the AI."), 12f, Pal.MUTED)
                .apply { setPadding(0, act.dp(6f), 0, 0) })
            col.addView(Ui.button(act, tr("${v.name} an KI übergeben", "Hand ${v.name} to the AI"), primary = false, enabled = !busy) {
                busy = true; rebuild()
                Online.handToAi(server, code, token, war.turn) { r, err ->
                    busy = false
                    if (r == null) { lastNote = Online.describe(err); rebuild() } else { syncSeats(r); rebuild(); scheduleAi() }
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(6f), 0, 0) }) }
        lastRaid?.let { raidBox(col, it) }
        if (war.villages.any { it.warriors.isNotEmpty() }) {
            if (online && mySeat in war.villages.indices && war.villages[mySeat].warriors.isNotEmpty()) ownVillage(col, war.villages[mySeat])
            chronicle(col)
            villageList(col, null)
        }
    }

    private fun choose(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, if (online) tr("Wähle deine Einheiten", "Pick your units") else tr("Gerät an ${v.owner} geben", "Pass the device to ${v.owner}"), 15f, Pal.GOLD, bold = true))
        col.addView(Ui.text(act, tr("Dein Dorf: ${v.faction.label} · ${v.faction.techStrand}", "Your village: ${v.faction.label} · ${v.faction.techStrand}"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, act.dp(6f)) })
        col.addView(Ui.text(act, tr(
            "Wähle genau ${VillageWar.PICK} Einheiten aus den sieben deiner Fraktion. Danach ist der Nächste dran.",
            "Pick exactly ${VillageWar.PICK} of your faction's seven units. Then it is the next player's turn.",
        ), 12.5f, Pal.TEXT))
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
            ) { toggle(b) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }

        col.addView(Ui.button(act, tr("Bestätigen (${picked.size}/${VillageWar.PICK})", "Confirm (${picked.size}/${VillageWar.PICK})"), enabled = picked.size == VillageWar.PICK && !busy) {
            submit(VillageWar.Move.Pick(picked.toList())) { outcome ->
                if (outcome.error == null) {
                    Sfx.play(Sfx.S.BUILT)
                    picked.clear()
                    lastNote = null
                } else lastNote = outcome.error
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(10f) })
    }

    // ------------------------------------------------------------------ Spielzug

    private fun play(col: LinearLayout) {
        val v = war.current
        col.addView(Ui.text(act, if (online) tr("Du bist am Zug · ${v.name} (${v.faction.label})", "Your turn · ${v.name} (${v.faction.label})")
            else tr("${v.owner} · ${v.name} (${v.faction.label}) ist am Zug.", "${v.owner} · ${v.name} (${v.faction.label}) is up."), 14.5f, Pal.GOLD, bold = true))
        lastNote?.let { col.addView(Ui.text(act, it, 12.5f, Pal.EMBER).apply { setPadding(0, act.dp(2f), 0, 0) }) }
        lastRaid?.let { raidBox(col, it) }

        ownVillage(col, v)

        val acts = Ui.row(act, spacingDp = 8f)
        acts.addView(Ui.button(act, tr("Muster (${VillageWar.MUSTER_COST} Gold)", "Muster (${VillageWar.MUSTER_COST} gold)"), primary = false, enabled = !busy) {
            submit(VillageWar.Move.Muster) { o ->
                if (o.error == null) Sfx.play(Sfx.S.BUILT) else Sfx.play(Sfx.S.DENY)
                lastNote = o.error; lastRaid = null
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        acts.addView(Ui.button(act, tr("Krieger zurück (${VillageWar.RECRUIT_COST})", "Revive (${VillageWar.RECRUIT_COST})"), primary = false, enabled = !busy) {
            submit(VillageWar.Move.Recruit) { o ->
                if (o.error == null) Sfx.play(Sfx.S.HATCH) else Sfx.play(Sfx.S.DENY)
                lastNote = o.error; lastRaid = null
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(acts, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(8f) })

        col.addView(sectionTitle(tr("Angreifen", "Attack")))
        for ((i, t) in war.villages.withIndex()) {
            if (t === v || t.fallen) continue
            col.addView(Ui.card(
                act, null, "${who(t)} · ${t.faction.label}",
                tr("Palisade ${t.walls.toInt()} · Krieger ${t.aliveWarriors.size} · Macht ${t.might.toInt()} · ${t.gold} Gold",
                    "Palisade ${t.walls.toInt()} · warriors ${t.aliveWarriors.size} · might ${t.might.toInt()} · ${t.gold} gold"),
                state = Ui.chip(act, tr("angreifen", "attack"), Pal.EMBER),
                enabled = !busy,
            ) { if (!busy) raid(i) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
        }

        chronicle(col)
        villageList(col, v)
    }

    private fun ownVillage(col: LinearLayout, v: VillageWar.Village) {
        col.addView(Ui.text(act, tr("${v.name}: Palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} Gold", "${v.name}: palisade ${v.walls.toInt()} / ${VillageWar.MAX_WALLS.toInt()} · ${v.gold} gold"),
            13f, Pal.TEXT, bold = true).apply { setPadding(0, act.dp(8f), 0, act.dp(2f)) })
        for (w in v.warriors) {
            col.addView(Ui.text(act, "· ${w.body.label}: ${w.hp.toInt()} / ${w.maxHp.toInt()}", 12f, if (w.alive) Pal.DIM else Pal.DANGER))
        }
    }

    private fun raidBox(col: LinearLayout, r: VillageWar.Raid) {
        val text = buildString {
            appendLine(r.lines.joinToString("\n"))
            append(tr("Verluste: ${r.attackerLosses} beim Angreifer, ${r.defenderLosses} beim Verteidiger · ${r.ticks} Schlagwechsel", "Losses: ${r.attackerLosses} attacker, ${r.defenderLosses} defender · ${r.ticks} exchanges"))
            if (r.conquered) append(tr("\nBeute: ${r.loot} Gold.", "\nLoot: ${r.loot} gold."))
        }
        col.addView(Ui.text(act, text, 12.5f, if (r.conquered) Pal.GOOD else Pal.TEXT).apply {
            setPadding(act.dp(8f), act.dp(6f), act.dp(8f), act.dp(6f))
            background = Ui.panelBg(act, 10f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(6f) })
    }

    private fun chronicle(col: LinearLayout) {
        col.addView(sectionTitle(tr("Chronik", "Chronicle")))
        val lines = war.log.takeLast(6).reversed()
        if (lines.isEmpty()) col.addView(Ui.text(act, tr("Noch nichts geschehen.", "Nothing has happened yet."), 12f, Pal.MUTED))
        for (line in lines) col.addView(Ui.text(act, "· $line", 12f, Pal.DIM).apply { setPadding(0, act.dp(2f), 0, 0) })
    }

    private fun villageList(col: LinearLayout, current: VillageWar.Village?) {
        col.addView(sectionTitle(tr("Dörfer", "Villages")))
        for (t in war.villages) {
            val mark = when {
                t.fallen -> tr("gefallen", "fallen")
                t === war.current -> tr("am Zug", "up")
                else -> tr("steht", "standing")
            }
            col.addView(Ui.text(act, "${who(t)} · ${t.faction.label} · $mark", 12f,
                when {
                    t.fallen -> Pal.DANGER
                    t === current || t === war.current -> Pal.GOLD
                    else -> Pal.DIM
                }))
        }
    }

    private fun raid(target: Int) {
        submit(VillageWar.Move.Attack(target)) { o ->
            lastNote = o.error
            lastRaid = o.raid
            o.raid?.let { Sfx.play(if (it.conquered) Sfx.S.FANFARE else Sfx.S.THUD, 120, gain = 0.9f) }
        }
    }

    // ------------------------------------------------------------------ Ende

    private fun finish(col: LinearLayout) {
        val w = war.winner
        col.addView(Ui.text(act, if (w != null) tr("${who(w)} – ${w.faction.label} – steht allein.", "${who(w)} – ${w.faction.label} – stands alone.") else tr("Niemand steht mehr.", "Nobody is left standing."), 15f, Pal.GOLD, bold = true))
        col.addView(Ui.text(act, tr("Endstand nach Runde ${war.round}:", "Final standings after round ${war.round}:"), 12.5f, Pal.DIM).apply { setPadding(0, act.dp(4f), 0, act.dp(6f)) })
        for ((i, v) in war.standings().withIndex()) {
            col.addView(Ui.text(act, "${i + 1}. ${who(v)} · ${v.faction.label} · ${v.gold} ${tr("Gold", "gold")}${if (v.fallen) tr(" · gefallen", " · fallen") else ""}", 13f,
                if (i == 0) Pal.GOLD else Pal.DIM).apply { setPadding(0, act.dp(3f), 0, 0) })
        }
        col.addView(Ui.text(act, tr("Erbeutet: ${war.standings().sumOf { it.plundered.toInt() }} Gold · ${war.log.size} Einträge", "Plundered: ${war.standings().sumOf { it.plundered.toInt() }} gold · ${war.log.size} entries"), 12f, Pal.MUTED).apply { setPadding(0, act.dp(8f), 0, 0) })
        col.addView(Ui.button(act, tr("Neuer Krieg", "New war")) { reset() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(12f) })
    }

    private fun reset() {
        if (online) prefs.edit().remove("mpRoom").apply()
        handler.removeCallbacksAndMessages(null)
        polling = false
        online = false; room = null; code = ""; token = ""; mySeat = -1; applied = 0
        war = VillageWar()
        picked.clear(); lastRaid = null; lastNote = null
        phase = Phase.SETUP
        rebuild()
    }

    private fun leave() {
        when {
            phase == Phase.JOIN -> { phase = Phase.SETUP; lastNote = null; rebuild() }
            online || (phase == Phase.GAME && !war.over) -> {
                // Online bleibt der Raum gemerkt: „Zurück in Raum …“ holt einen wieder hinein.
                handler.removeCallbacksAndMessages(null)
                polling = false
                online = false; room = null; applied = 0
                war = VillageWar(); picked.clear(); lastRaid = null; lastNote = null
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
