package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.nests
import de.taymaerz.abyssal.core.troopCap
import de.taymaerz.abyssal.core.troopCount
import de.taymaerz.abyssal.core.applySkills
import de.taymaerz.abyssal.core.setHeroAuto
import de.taymaerz.abyssal.core.useHeroSkill
import de.taymaerz.abyssal.core.carryOver
import de.taymaerz.abyssal.core.tr
import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import de.taymaerz.abyssal.core.Aspect
import de.taymaerz.abyssal.core.Card
import de.taymaerz.abyssal.core.CardKind
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.GameLength
import de.taymaerz.abyssal.core.WinRule
import de.taymaerz.abyssal.core.Difficulty
import de.taymaerz.abyssal.core.adoptHero
import de.taymaerz.abyssal.core.bringLabCreatures
import de.taymaerz.abyssal.core.Hint
import de.taymaerz.abyssal.core.Lore
import de.taymaerz.abyssal.core.MIN_ROOM_TILES
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.SaveGame
import de.taymaerz.abyssal.core.Spell
import de.taymaerz.abyssal.core.spellBlock
import de.taymaerz.abyssal.core.spellInfo
import de.taymaerz.abyssal.core.Tech

class MainActivity : Activity(), GameView.Host, UiOverlay.Host, TitleView.Listener {

    override lateinit var game: Game
    lateinit var gameView: GameView
    lateinit var overlay: UiOverlay
    lateinit var titleView: TitleView
    lateinit var root: FrameLayout
    lateinit var screens: Screens
    private lateinit var feedbackButton: FeedbackButton

    /** Die Karte zu Spielbeginn: daran erkennt das Tutorial neu gegrabene Felder. */
    var startTemplate = Game(0)

    var insetTop = 0
    var insetBottom = 0

    // ---------- Zustand der Oberfläche ----------
    override var userPaused = false
    private var speedIndex = 0
    private val speeds = floatArrayOf(1f, 2f, 3f)
    override val speed: Float get() = speeds[speedIndex]
    override val mode: Mode get() = gameView.mode
    var sheet: Sheet? = null
    var sheetDock: Dock? = null
    var inGame = false
        internal set
    private var storyOpen = false
    private var endShown = false
    private var appPaused = false
    private var pausedAt = 0L

    /**
     * In [game] liegt gerade nicht der eigene Bund, sondern der Berg eines Koop-Gastgebers oder ein PvP-Spiel.
     * Solange das gilt, rührt niemand den eigenen Spielstand an. Gelöscht wird das Zeichen erst, wenn der eigene
     * Stand wieder geladen ist ([restoreOwnGame]) – nicht schon, wenn die Verbindung endet.
     */
    private var foreignGame = false

    private val advisorQueue = ArrayDeque<AdvisorMsg>()
    override val advisor: AdvisorMsg? get() = if (inGame && sheet == null) advisorQueue.firstOrNull() else null
    private var lastObjective = -1
    private var tipTimer = 0f
    private var autosaveTimer = 0f

    val prefs by lazy { getSharedPreferences("abyssal", MODE_PRIVATE) }
    private val tipsSeen: MutableSet<String> by lazy { prefs.getStringSet("tips", emptySet())!!.toMutableSet() }

    // =====================================================================
    // Lebenszyklus
    // =====================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(android.R.style.Theme_Material_NoActionBar)
        super.onCreate(savedInstanceState)
        Pal.init(this)
        Px.init(this)
        Settings.load(prefs)
        Sfx.init()
        Music.init()
        setupWindow()
        Profiles.load(prefs)
        // Baut Android nur das Fenster neu auf, läuft die Verbindung noch, das Spiel dazu ist aber weg.
        if (Pvp.inMatch) Pvp.forget()
        if (Coop.active) Coop.leave()
        game = loadGame() ?: Game()
        startTemplate = templateOf(game)
        screens = Screens(this)

        root = FrameLayout(this).apply { setBackgroundColor(Pal.BG0) }
        gameView = GameView(this, this)
        gameView.renderer.onEffect = { kind ->
            when (kind) {
                de.taymaerz.abyssal.core.EffectKind.DIG -> Sfx.play(Sfx.S.DIG, 90)
                de.taymaerz.abyssal.core.EffectKind.SLAP -> Sfx.play(Sfx.S.SLAP)
                de.taymaerz.abyssal.core.EffectKind.IMPACT -> Sfx.play(Sfx.S.THUD)
                de.taymaerz.abyssal.core.EffectKind.SPELL -> Sfx.play(Sfx.S.SPELL)
                de.taymaerz.abyssal.core.EffectKind.HIT -> Sfx.play(Sfx.S.HIT, 110)
                de.taymaerz.abyssal.core.EffectKind.DEATH -> Sfx.play(Sfx.S.DEATH)
                else -> {}
            }
        }
        gameView.renderer.onSound = { what ->
            when (what) {
                "hero" -> Sfx.play(Sfx.S.STEP_IN, 250)
                "spawn" -> Sfx.play(Sfx.S.SPAWN, 200)
                "soul" -> Sfx.play(Sfx.S.SOUL, 200)
                "built" -> Sfx.play(Sfx.S.BUILT, 300)
                "trap" -> Sfx.play(Sfx.S.TRAPPED, 200)
            }
        }
        overlay = UiOverlay(this, this)
        titleView = TitleView(this, this)
        val full = { FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) }
        root.addView(gameView, full())
        root.addView(overlay, full())
        root.addView(titleView, full())
        feedbackButton = FeedbackButton(this, prefs) { showFeedback() }
        root.addView(feedbackButton, FrameLayout.LayoutParams(dp(44f), dp(48f), android.view.Gravity.TOP or android.view.Gravity.END))
        titleView.scene = TitleView.Scene.Title(prefs.contains("save"))
        root.setOnApplyWindowInsetsListener { _, ins ->
            if (Build.VERSION.SDK_INT >= 30) {
                val i = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                insetTop = i.top; insetBottom = i.bottom
            } else {
                @Suppress("DEPRECATION")
                insetTop = ins.systemWindowInsetTop
                @Suppress("DEPRECATION")
                insetBottom = ins.systemWindowInsetBottom
            }
            overlay.insetTop = insetTop; overlay.insetBottom = insetBottom
            titleView.insetTop = insetTop; titleView.insetBottom = insetBottom
            feedbackButton.insetTop = insetTop; feedbackButton.insetBottom = insetBottom; feedbackButton.place()
            overlay.invalidate(); titleView.invalidate()
            ins
        }
        setContentView(root)
        refreshPause()
        root.post { handleLink(intent) }
        root.post { tellSaveTrouble(); offerMatch() }
        // Nach dem Start einmal still nach einem neueren Build fragen.
        root.postDelayed({ checkForUpdates(silent = true) }, 1500L)
        // Feedback, das beim letzten Mal kein Netz hatte
        Feedback.flush(prefs)
    }

    private fun setupWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    /** Hinweis nach dem Start, wenn der letzte Spielstand nicht lesbar war. */
    private var saveTrouble: String? = null

    private fun tellSaveTrouble() { val why = saveTrouble ?: return; saveTrouble = null; screens.notice(tr("Dein Spielstand", "Your Save"), why) }

    /**
     * Stürzt das Spiel nach dem Laden mitten in einer Schlacht ab, wäre der Stand sonst für immer verloren. Darum gilt der
     * Kampf als Versuch, bis wieder gesichert wird; ist beim nächsten Laden noch einer offen, beginnt die Welle von vorn.
     */
    internal fun safeFight(json: String): String {
        val calm = de.taymaerz.abyssal.core.withoutFight(json) ?: return json
        if (prefs.getBoolean("fightTry", false)) { fightTried(); return calm }
        prefs.edit().putBoolean("fightTry", true).commit()
        return json
    }

    private fun fightTried() { if (prefs.contains("fightTry")) prefs.edit().remove("fightTry").apply() }

    private fun readSave(json: String): Game? = try {
        val (g, savedAt) = SaveGame.load(safeFight(json))
        g.applyOffline(savedAt, System.currentTimeMillis())?.let { g.cards.addLast(it) }
        // Die Entwürfe des Labors gelten immer in ihrer neuesten Fassung.
        de.taymaerz.abyssal.core.CreatureDesign.listFromJson(prefs.getString("creatureDesigns", null)).takeIf { it.isNotEmpty() }?.let { g.designs.clear(); g.designs += it }
        g
    } catch (e: Exception) { null }

    /**
     * Lädt den laufenden Bund. Ist er nicht lesbar, springt die Sicherung vom Tagesbeginn ein. Der unlesbare Stand wandert
     * nach „saveBroken“, statt überschrieben zu werden, und wird bei jedem Start ohne laufenden Bund erneut versucht,
     * falls ein Update ihn wieder lesen kann.
     */
    private fun loadGame(): Game? {
        readChronicle()
        val json = prefs.getString("save", null)
        if (json == null) {
            val broken = prefs.getString("saveBroken", null) ?: return null
            val g = readSave(broken) ?: return null
            prefs.edit().putString("save", broken).remove("saveBroken").apply()
            saveTrouble = tr("Dein früherer Bund war nicht lesbar. Diese Version kann ihn wieder öffnen.", "Your earlier Covenant could not be read. This version can open it again.")
            return g
        }
        readSave(json)?.let { return it }
        val backup = prefs.getString("saveDay", null); val g = backup?.let { readSave(it) }
        prefs.edit().putString("saveBroken", json).apply { if (g != null) putString("save", backup) else remove("save") }.apply()
        saveTrouble = if (g != null) tr("Dein letzter Spielstand war beschädigt. Es geht mit der Sicherung vom Beginn von Tag ${g.day} weiter.", "Your last save was damaged. You continue from the backup made at the start of day ${g.day}.")
            else tr("Dein letzter Spielstand ist nicht lesbar. Er bleibt aufgehoben, und nach dem nächsten Update versucht das Spiel ihn erneut zu öffnen.", "Your last save cannot be read. It is kept, and the game will try to open it again after the next update.")
        return g
    }

    fun save() {
        // Als Mitwächter gehört der Stand dem Gastgeber, im PvP dem Match – der eigene Spielstand bleibt unberührt.
        fightTried()
        if (foreignGame) { keepMatch(); return }
        if (!inGame || game.gameOver || game.victory) return
        val json = SaveGame.save(game, System.currentTimeMillis())
        val e = prefs.edit().putString("save", json).putString("chronicle", chronicleJson())
        // Einmal je Spieltag eine Sicherung, falls der laufende Stand einmal nicht mehr lesbar ist.
        if (prefs.getInt("saveDayNo", -1) != game.day || !prefs.contains("saveDay")) e.putString("saveDay", json).putInt("saveDayNo", game.day)
        e.apply()
    }

    /** PvP: Stand und Zugang aufheben, damit das Spiel einen Neustart der App übersteht. */
    private fun keepMatch(wait: Boolean = false) {
        if (game.pvp == null || !game.versus) return
        val s = Pvp.session()
        if (s == null || game.gameOver || game.victory) { MatchFile.clear(filesDir); return }
        MatchFile.write(filesDir, s, SaveGame.save(game, System.currentTimeMillis()), System.currentTimeMillis(), wait)
    }

    /** Nach dem Start: Liegt noch ein laufendes PvP-Spiel hier, zurück hinein? */
    private fun offerMatch() {
        if (Pvp.active || sheet != null || MatchFile.read(filesDir, System.currentTimeMillis()) == null) return
        screens.resumeMatch()
    }

    fun keptMatch(): MatchFile.Kept? = if (Pvp.active) null else MatchFile.read(filesDir, System.currentTimeMillis())
    fun dropMatch() {
        val k = keptMatch() ?: return
        Pvp.resume(k.session) { err, _ -> if (err == null) Pvp.leave() }
        MatchFile.clear(filesDir)
    }

    /** Zurück ins PvP-Spiel, das beim letzten Mal unterbrochen wurde. */
    fun resumeMatch(done: (String?) -> Unit) {
        val k = keptMatch() ?: return done(tr("Dieses PvP-Spiel ist beendet.", "This PvP game has ended."))
        // Zuerst den eigenen Bund sichern: Danach gilt der Kampf im PvP-Stand als Versuch.
        if (!foreignGame) save()
        val g = runCatching { SaveGame.load(safeFight(k.save)).first }.getOrNull()?.takeIf { it.versus } ?: run { MatchFile.clear(filesDir); return done(tr("Der Stand des PvP-Spiels ist nicht lesbar.", "The PvP game's save cannot be read.")) }
        Pvp.resume(k.session) { err, gone ->
            if (err != null) { if (gone) MatchFile.clear(filesDir); done(err); return@resume }
            if (Coop.active) leaveCoop()
            enterPvp(g)
            startTemplate = Game(g.layoutSeed, g.pvp!!.players, g.pvp!!.seat, g.villages.size)
            toast(tr("Willkommen zurück im PvP-Spiel.", "Welcome back to the PvP game."))
            done(null)
        }
    }

    override fun onPause() {
        super.onPause()
        TurnAlerts.foreground = false
        fightTried()
        if (foreignGame) keepMatch(wait = true) else save()
        pausedAt = System.currentTimeMillis()
        appPaused = true
        Music.pause()
        refreshPause()
    }

    override fun onResume() {
        super.onResume()
        // Nur nach echter Abwesenheit (nicht beim ersten Start) offline weiterrechnen.
        if (pausedAt > 0 && inGame && System.currentTimeMillis() - pausedAt > 60_000) {
            game.applyOffline(pausedAt, System.currentTimeMillis())?.let { game.cards.addLast(it) }
        }
        appPaused = false
        TurnAlerts.foreground = true
        TurnAlerts.clear(this)
        Music.resume()
        refreshPause()
    }

    fun refreshPause() {
        if (::feedbackButton.isInitialized) feedbackButton.tucked = sheet != null || updatePopup != null
        gameView.blocked = appPaused || sheet != null || !inGame || storyOpen
        gameView.paused = userPaused || appPaused || sheet != null || !inGame || storyOpen || updatePopup != null || villageWar != null || feedbackPopup != null
    }

    // =====================================================================
    // Krieg der Dörfer: lokaler Mehrspielermodus für 2–12 Spieler
    // =====================================================================

    private var villageWar: VillageWarPopup? = null

    fun showVillageWar(room: String? = null) {
        val popup = villageWar ?: VillageWarPopup(this) { dismissVillageWar() }.also {
            villageWar = it
            root.addView(it, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        room?.let { popup.openRoom(it) }
        refreshPause()
    }

    /** herzstein://room/CODE – aus einem geteilten Link oder einer Zug-Benachrichtigung. */
    private fun handleLink(intent: android.content.Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "herzstein" || uri.host != "room") return
        val code = uri.lastPathSegment?.trim()?.uppercase()?.takeIf { it.matches(Regex("[A-Z2-9]{5}")) } ?: return
        showVillageWar(code)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLink(intent)
    }

    fun dismissVillageWar() {
        villageWar?.let { root.removeView(it) }
        villageWar = null
        refreshPause()
    }

    // =====================================================================
    // Updates: GitHub fragen, Pop-up zeigen, im Browser herunterladen
    // =====================================================================

    private var updatePopup: View? = null

    /** Sucht nach einem neueren Build. [silent] unterdrückt Fehlermeldungen und prüft höchstens alle 6 Stunden. */
    fun checkForUpdates(silent: Boolean) {
        val now = System.currentTimeMillis()
        if (silent && now - prefs.getLong("lastUpdateCheck", 0L) < 6L * 60L * 60L * 1000L) return
        prefs.edit().putLong("lastUpdateCheck", now).apply()
        if (!silent) toast(tr("Suche nach Updates …", "Looking for updates …"))
        Updater.check { release, error ->
            when {
                release != null -> showUpdate(release)
                !silent -> toast(
                    if (error != null) tr("Update-Prüfung fehlgeschlagen.", "Update check failed.")
                    else tr("Du hast schon den neuesten Build.", "You already have the newest build."),
                )
            }
        }
    }

    /** Zeigt das Update-Pop-up (nichts, wenn schon eines offen ist). */
    fun showUpdate(release: Updater.Release) {
        if (updatePopup != null || isFinishing) return
        val popup = UpdatePopup(
            this, release, Updater.installed,
            onDownload = { dismissUpdate(); openUrl(release.apkUrl) },
            onLater = { dismissUpdate() },
        )
        updatePopup = popup
        root.addView(popup, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        refreshPause()
    }

    fun dismissUpdate() {
        updatePopup?.let { root.removeView(it) }
        updatePopup = null
        refreshPause()
    }

    // =====================================================================
    // Feedback-Box
    // =====================================================================

    private var feedbackPopup: FeedbackPopup? = null

    fun showFeedback() {
        if (feedbackPopup != null) return
        val popup = FeedbackPopup(this, prefs.getString("mpName", null) ?: "", feedbackInfo(), onSend = { kind, text, name, info ->
            if (!Feedback.enqueue(prefs, Feedback.entry(kind, text, name, info))) {
                toast(tr("Es wartet schon zu viel Feedback auf Internet.", "Too much feedback is already waiting for a connection."))
            } else {
                dismissFeedback()
                Feedback.flush(prefs) { sent ->
                    toast(
                        if (sent) tr("Danke! Dein Feedback ist angekommen.", "Thank you! Your feedback has arrived.")
                        else tr("Gespeichert – wird später gesendet.", "Saved – will be sent later."),
                    )
                }
            }
        }, onClose = { dismissFeedback() })
        feedbackPopup = popup
        root.addView(popup, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        refreshPause()
    }

    private fun dismissFeedback() {
        feedbackPopup?.let { root.removeView(it) }
        feedbackPopup = null
        refreshPause()
    }

    /** Was mitgeschickt wird, wenn der Spieler es erlaubt – im Formular genau so zu lesen. */
    private fun feedbackInfo(): String {
        val where = when {
            villageWar != null -> tr("Krieg der Dörfer", "War of the villages")
            inGame -> "${game.faction.label} · " + tr("Tag ${game.day}", "Day ${game.day}")
            else -> tr("Titelbild", "Title screen")
        }
        return "${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · $where"
    }

    private fun openUrl(url: String) {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        try {
            startActivity(intent)
        } catch (e: Exception) {
            toast(tr("Kein Browser gefunden.", "No browser found."))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            feedbackPopup != null -> feedbackPopup?.close()
            villageWar != null -> dismissVillageWar()
            updatePopup != null -> dismissUpdate()
            sheet != null -> sheet?.close()
            storyOpen -> onStoryDone()
            !inGame && titleView.scene !is TitleView.Scene.Title -> showTitle()
            inGame && gameView.mode != Mode.Hand -> setMode(Mode.Hand)
            inGame && overlay.spellBarOpen -> overlay.spellBarOpen = false
            inGame -> showTitle()
            else -> moveTaskToBack(true)
        }
    }

    // =====================================================================
    // Titel, Geschichte, Spielstart
    // =====================================================================

    fun showTitle() {
        if (Coop.guest) leaveCoop()
        if (Pvp.active) leavePvp()
        save()
        inGame = false
        storyOpen = false
        titleView.visibility = View.VISIBLE
        titleView.scene = TitleView.Scene.Title(prefs.contains("save"))
        Sfx.play(Sfx.S.WHOOSH)
        refreshPause()
    }

    override fun onTitleButton(id: String) {
        when (id) {
            "continue" -> enterGame()
            // Nach einem PvP-Spiel ruht der eigene Bund noch – auch vom Endbild aus nicht ungefragt löschen.
            "new" -> if (prefs.contains("save") && (titleView.scene is TitleView.Scene.Title || foreignGame)) {
                screens.confirm(tr("Neues Spiel beginnen?", "Start a new game?"), tr("Dein bisheriger Bund geht dabei verloren.", "Your current Covenant will be lost."), tr("Neu beginnen", "Start over")) { screens.newGameSetup(::startNewGame) }
            } else screens.newGameSetup(::startNewGame)
            "handbook" -> screens.handbook()
            "settings" -> screens.settings()
            "profile" -> screens.profile()
            "result" -> screens.profile(if (Profiles.active.points > 0) 1 else 0)
            "heroes" -> screens.heroForge()
            "lab" -> screens.creatureLab()
            "multiplayer" -> screens.pvp()
            "villagewar" -> showVillageWar()
            "look" -> { titleView.visibility = View.GONE; inGame = true; refreshPause() }
        }
    }

    /** Die Entwürfe aus dem Kreaturenlabor gelten im laufenden Spiel. */
    fun syncDesigns() {
        if (!::game.isInitialized) return
        game.designs.clear()
        game.designs += screens.labDesigns()
    }

    /** Die unberührte Karte eines Spiels, zum Vergleich für Grubbas Hinweise. */
    private fun templateOf(g: Game) = Game(g.layoutSeed, soloNpcs = g.pvp?.takeIf { g.solo }?.soloNpcs ?: 0, floors = g.floors, foeBehind = g.pvp?.behind == true)

    fun startNewGame(length: GameLength = GameLength.KURZ, difficulty: Difficulty = Difficulty.NORMAL, npcs: Int = 0, rule: WinRule = WinRule.KLASSISCH, alliedVictory: Boolean = true, floors: Int = 1) {
        if (Coop.active) leaveCoop()
        if (Pvp.active) leavePvp()
        foreignGame = false
        chronicle.clear(); calmSeen = null
        game = Game(soloNpcs = npcs, floors = floors, foeBehind = npcs > 0).also { it.length = length; it.difficulty = difficulty; it.winRule = rule; it.alliedVictory = alliedVictory }
        screens.chosenHero()?.let { game.adoptHero(it) }
        game.applySkills(Profiles.active)
        syncDesigns()
        game.bringLabCreatures()
        startTemplate = templateOf(game)
        gameView.focus(game.heartX - 0.5f, game.heartY - 3.5f)
        advisorQueue.clear()
        lastObjective = -1
        endShown = false
        userPaused = false
        speedIndex = 0
        gameView.speed = speed
        gameView.mode = Mode.Hand
        gameView.showDanger = false
        overlay.spellBarOpen = false
        prefs.edit().remove("save").remove("saveDay").remove("chronicle").apply()
        inGame = false
        storyOpen = true
        titleView.visibility = View.VISIBLE
        titleView.scene = TitleView.Scene.Story(Lore.intro)
        Sfx.play(Sfx.S.WHOOSH)
        refreshPause()
    }

    override fun onStoryDone() {
        storyOpen = false
        // Nach der Geschichte wird zuerst die Fraktion gewählt – sie gilt für den ganzen Spielstand.
        if (!inGame && !game.factionChosen) { refreshPause(); screens.factionChoice(); return }
        if (!inGame) enterGame() else { titleView.visibility = View.GONE; refreshPause() }
    }

    fun enterGame() {
        Sfx.play(Sfx.S.PORTAL)
        inGame = true
        storyOpen = false
        titleView.visibility = View.GONE
        gameView.focus(game.heartX + 0.5f, game.heartY - 3f)
        save()
        refreshPause()
    }

    // =====================================================================
    // Pro Bild
    // =====================================================================

    override fun onFrame(dt: Float) {
        overlay.postInvalidateOnAnimation()
        musicTick(dt)
        if (!inGame) return
        val g = game
        // Treffer am Herzstein hörbar machen
        if (g.heartHp < lastHeartHp - 0.5f) Sfx.play(Sfx.S.HEART, 380)
        lastHeartHp = g.heartHp
        // Die Uhr tickt in den letzten zehn Sekunden vor einer Welle, die letzten drei schlagen tiefer
        if (!g.waveActive && g.secondsToWave in 0f..10f) {
            val sec = kotlin.math.ceil(g.secondsToWave).toInt()
            if (sec != lastTickSec && sec > 0) { lastTickSec = sec; Sfx.play(if (sec <= 3) Sfx.S.TOCK else Sfx.S.TICK, 0) }
        } else lastTickSec = -1
        // Koop: Stand hochladen bzw. holen. Mitwächter sehen keine Karten ihrer lokalen Zwischenrechnung.
        Coop.tick(dt, { game }, ::replaceCoopGame, ::toast, ::sessionEnded)
        Pvp.tick(dt, { game }, ::beginPvp, ::toast, ::sessionEnded)
        if (Pvp.inMatch && (game.victory || game.matchWinner >= 0)) Pvp.report(game)
        if (Coop.guest) g.cards.clear()
        // Karten der Simulation verteilen
        while (g.cards.isNotEmpty() && !storyOpen && inGame && !gameView.finishing) {
            val card = g.cards.removeFirst()
            if (card.kind != CardKind.MAJOR) note(g.day, card)
            when {
                card.kind == CardKind.MAJOR -> showEnd(card)
                card.kind == CardKind.STORY && !Settings.calm -> showStory(card)
                // Ruhig: Was nicht drängt, steht nur in der Chronik.
                Settings.calm && !urgent(card) -> Unit
                else -> {
                    overlay.pushBanner(card)
                    val m = Music.enabled
                    when (card.icon) {
                        "⚔" -> {
                            if (m) Music.jingle(Music.Jingle.HORN) else Sfx.play(Sfx.S.HORN)
                            if (g.buildingCount(de.taymaerz.abyssal.core.BuildingType.GLOCKE) > 0) Sfx.play(Sfx.S.BELL)
                        }
                        "🛡" -> if (m) Music.jingle(Music.Jingle.WAVE_WON) else Sfx.play(Sfx.S.FANFARE)
                        "⭐" -> if (m) Music.jingle(Music.Jingle.TUSCH) else Sfx.play(Sfx.S.FANFARE)
                        "✔" -> { Sfx.play(Sfx.S.COIN); if (m) Music.jingle(Music.Jingle.TUSCH) }
                        "🏛", "🏰" -> if (m) Music.jingle(Music.Jingle.TUSCH) else Sfx.play(Sfx.S.FANFARE)
                        "👑" -> { Sfx.play(Sfx.S.BOSS); if (m) Music.jingle(Music.Jingle.HORN) }
                        "🎖" -> Sfx.play(Sfx.S.LEVEL)
                        "💤" -> Sfx.play(Sfx.S.DREAM)
                        "📜" -> Sfx.play(Sfx.S.PAGE)
                        else -> if (card.kind == CardKind.BAD) Sfx.play(Sfx.S.HORN) else Sfx.play(Sfx.S.POP)
                    }
                }
            }
        }
        if (!inGame) return
        // Ereignisse hörbar machen
        if (g.streakEvents != lastStreakEv) { lastStreakEv = g.streakEvents; Sfx.play(Sfx.S.STREAK, 150) }
        if (g.levelEvents != lastLevelEv) { lastLevelEv = g.levelEvents; Sfx.play(Sfx.S.LEVEL, 200) }
        if (g.veinEvents != lastVeinEv) { lastVeinEv = g.veinEvents; Sfx.play(Sfx.S.COIN, 120) }
        if (g.pulseEvents != lastPulseEv) { lastPulseEv = g.pulseEvents; Sfx.play(Sfx.S.BOSS, 300) }
        // Alles, was die Simulation tut, bekommt seinen eigenen Klang.
        if (g.buildEvents != lastBuildEv) { lastBuildEv = g.buildEvents; Sfx.play(Sfx.S.BUILT, 120) }
        if (g.roomEvents != lastRoomEv) { lastRoomEv = g.roomEvents; Sfx.play(Sfx.S.ROOM, 70) }
        if (g.trapEvents != lastTrapEv) { lastTrapEv = g.trapEvents; Sfx.play(Sfx.S.TRAPPED, 120) }
        if (g.hatchEvents != lastHatchEv) { lastHatchEv = g.hatchEvents; Sfx.play(Sfx.S.HATCH, 150) }
        if (g.forgeEvents != lastForgeEv) { lastForgeEv = g.forgeEvents; Sfx.play(Sfx.S.BUILT, 200) }
        if (g.equipEvents != lastEquipEv) { lastEquipEv = g.equipEvents; Sfx.play(Sfx.S.LEVEL, 400) }
        if (g.fuseEvents != lastFuseEv) { lastFuseEv = g.fuseEvents; Sfx.play(Sfx.S.FUSE, 250) }
        if (inGame && !storyOpen) g.mishapNews.removeFirstOrNull()?.let {
            val card = Card(it.label, it.info, CardKind.INFO, "")
            note(g.day, card); overlay.showMishap(it)
            if (Settings.calm && Settings.mishapInfo && it.name !in Settings.mishapMuted) overlay.pushBanner(card)
        }
        if (g.frogOnScreen != lastFrog) { lastFrog = g.frogOnScreen; if (inGame) overlay.showFrog() }
        if (g.heraldEvents != lastHeraldEv) { lastHeraldEv = g.heraldEvents; Sfx.play(Sfx.S.HERALD, 300) }
        if (g.battalionEvents != lastBattalionEv) { lastBattalionEv = g.battalionEvents; Sfx.play(Sfx.S.HORN, 300) }
        if (g.dwellerEvents != lastDwellerEv) { lastDwellerEv = g.dwellerEvents; Sfx.play(Sfx.S.POP, 300) }
        if (g.baseHitEvents != lastBaseHitEv) { lastBaseHitEv = g.baseHitEvents; Sfx.play(Sfx.S.BASE_HIT, 130) }
        if (g.baseDownEvents != lastBaseDownEv) { lastBaseDownEv = g.baseDownEvents; Sfx.play(Sfx.S.BASE_DOWN, 900) }
        if (g.repairEvents != lastRepairEv) { lastRepairEv = g.repairEvents; Sfx.play(Sfx.S.REPAIR, 140) }
        if (g.dayEvents != lastDayEv) { lastDayEv = g.dayEvents; Sfx.play(Sfx.S.DAWN, 800) }
        if (g.waveCallEvents != lastWaveCallEv) { lastWaveCallEv = g.waveCallEvents; Sfx.play(Sfx.S.WAVE_CALL, 400) }
        if (g.legendEvents != lastLegendEv) { lastLegendEv = g.legendEvents; Sfx.play(Sfx.S.FANFARE, 500); Sfx.play(Sfx.S.HERALD, 500) }
        if (g.convertEvents != lastConvertEv) { lastConvertEv = g.convertEvents; Sfx.play(Sfx.S.SOUL, 250) }
        if (g.spyEvents != lastSpyEv) { lastSpyEv = g.spyEvents; Sfx.play(Sfx.S.PICK, 300); Sfx.play(Sfx.S.COIN, 300) }
        if (g.spyCaughtEvents != lastSpyCaughtEv) { lastSpyCaughtEv = g.spyCaughtEvents; Sfx.play(Sfx.S.DENY, 400) }
        Ambience.tick(dt, g.waveActive, sheet != null)
        // Träume und Ereignisse mit Wahl
        val due = g.show?.takeIf { it.picked < 0 && it !== showSeen && Coop.role != Coop.Role.GUEST }
        if (due != null && Settings.calm) { showSeen = due; calmSeen = due; Sfx.play(Sfx.S.STREAK) }
        else if (due != null && sheet == null && !storyOpen) {
            showSeen = due
            Sfx.play(if (due.rank >= de.taymaerz.abyssal.core.ShowRank.S) Sfx.S.FANFARE else Sfx.S.STREAK)
            screens.show(due)
        }
        val ch = g.currentChoice()
        if (ch == null) choiceKey = null
        else if (Settings.calm) { if (ch.key != choiceKey) { choiceKey = ch.key; Sfx.play(if (ch.key == "traum") Sfx.S.DREAM else Sfx.S.PORTAL) } }
        else if (sheet == null && !storyOpen && System.currentTimeMillis() >= choiceSnoozeUntil) {
            choiceSnoozeUntil = System.currentTimeMillis() + 25_000L
            Sfx.play(if (ch.key == "traum") Sfx.S.DREAM else Sfx.S.PORTAL)
            screens.choice(ch)
        }
        // Ziele und Tipps
        if (g.objectiveIndex != lastObjective) {
            lastObjective = g.objectiveIndex
            advisorQueue.removeAll { it.id.startsWith("obj") }
            // Ruhig: Nur das erste Ziel erklärt Grubba von selbst, danach genügt die Zeile – ein Tipp darauf erklärt mehr.
            if (!Settings.calm || g.objectiveIndex == 0) objectiveMessage()?.let { advisorQueue.addFirst(it) }
        }
        tipTimer -= dt; tipRest -= dt
        if (tipTimer <= 0f) {
            tipTimer = 1f
            if (Settings.tips && (tipRest <= 0f || !Settings.calm) && advisorQueue.none { !it.id.startsWith("obj") }) {
                Tutorial.tips.firstOrNull { it.id !in tipsSeen && it.check(g) }?.let { tip ->
                    tipsSeen += tip.id; tipRest = 120f
                    prefs.edit().putStringSet("tips", tipsSeen.toSet()).apply()
                    advisorQueue.addFirst(AdvisorMsg("tip_${tip.id}", tip.text, tip.hint, if (tip.hint != Hint.NONE) tr("Zeig's mir", "Show me") else null))
                }
            }
            if (g.waveActive && g.heroes.isNotEmpty() && !overlay.spellBarOpen && mode == Mode.Hand && !spellBarAutoOpened) {
                overlay.spellBarOpen = true; spellBarAutoOpened = true
            }
            if (!g.waveActive && spellBarAutoOpened) {
                spellBarAutoOpened = false
                if (mode == Mode.Hand) overlay.spellBarOpen = false
                if (mode is Mode.Cast) setMode(Mode.Hand)
            }
            // Tipps, deren Anlass vorbei ist, verschwinden wieder
            advisorQueue.removeAll { m -> m.id.startsWith("tip_") && Tutorial.tips.firstOrNull { "tip_" + it.id == m.id }?.check(g) == false }
        }
        autosaveTimer += dt
        if (autosaveTimer > 30f) { autosaveTimer = 0f; save() }
        if (sheet != null) screens.tick(dt)
    }

    private var spellBarAutoOpened = false
    private var tipRest = 0f
    private var choiceKey: String? = null

    /** Alles, was geschah, zum Nachlesen: Tag und Meldung. */
    val chronicle = ArrayList<Pair<Int, Card>>()
    private fun note(day: Int, c: Card) { chronicle += day to c; while (chronicle.size > 60) chronicle.removeAt(0) }
    private fun chronicleJson() = org.json.JSONArray().also { a -> for ((d, c) in chronicle) a.put(org.json.JSONArray().put(d).put(c.title).put(c.text).put(c.kind.name).put(c.icon)) }.toString()
    private fun readChronicle() {
        chronicle.clear()
        runCatching {
            val a = org.json.JSONArray(prefs.getString("chronicle", null) ?: return)
            for (i in 0 until a.length()) a.getJSONArray(i).let { chronicle += it.getInt(0) to Card(it.getString(1), it.getString(2), CardKind.valueOf(it.getString(3)), it.getString(4)) }
        }
    }

    /** Was sofort wichtig ist: Wellen, Ziele, Gefahr, Geschichte. */
    private fun urgent(c: Card) = c.kind == CardKind.BAD || c.kind == CardKind.STORY || c.icon in setOf("⚔", "🛡", "✔", "👑", "🏛", "🏰")

    private var calmSeen: de.taymaerz.abyssal.core.Show? = null
    /** Was auf dich wartet, als kleine Zeichen am Rand: Nichts springt auf, du öffnest es, wann du willst. */
    override fun pending(): List<UiOverlay.Pending> {
        if (!Settings.calm || Coop.role == Coop.Role.GUEST) return emptyList()
        val g = game
        return buildList {
            g.currentChoice()?.let { ch -> add(UiOverlay.Pending(if (ch.key == "traum") Icon.EYE else if (ch.key == "beute") Icon.GOLD else Icon.BOOK,
                if (ch.key == "traum") tr("Traum", "Dream") else if (ch.key == "beute") tr("Beute", "Loot") else tr("Besuch", "Visitor")) { g.currentChoice()?.let { screens.choice(it) } }) }
            g.show?.takeIf { it.picked < 0 && it === calmSeen }?.let { w -> add(UiOverlay.Pending(Icon.STAR, tr("Rang ", "Rank ") + w.rank.label) { screens.show(w) }) }
        }
    }
    /** Eine offene Wahl (Traum, Ereignis) öffnet sich erst wieder nach dieser Zeit, wenn man sie weggeklickt hat. */
    var choiceSnoozeUntil = 0L
    /** Zählerstände eines frisch geladenen Spiels sind keine neuen Ereignisse. */
    private fun syncEvents(g: Game) {
        lastStreakEv = g.streakEvents
        lastLevelEv = g.levelEvents
        lastVeinEv = g.veinEvents
        lastPulseEv = g.pulseEvents
        lastBuildEv = g.buildEvents
        lastRoomEv = g.roomEvents
        lastTrapEv = g.trapEvents
        lastHatchEv = g.hatchEvents
        lastForgeEv = g.forgeEvents
        lastEquipEv = g.equipEvents
        lastFuseEv = g.fuseEvents
        lastFrog = g.frogOnScreen
        lastHeraldEv = g.heraldEvents
        lastBattalionEv = g.battalionEvents
        lastDwellerEv = g.dwellerEvents
        lastBaseHitEv = g.baseHitEvents
        lastBaseDownEv = g.baseDownEvents
        lastRepairEv = g.repairEvents
        lastDayEv = g.dayEvents
        lastWaveCallEv = g.waveCallEvents
        lastLegendEv = g.legendEvents
        lastConvertEv = g.convertEvents
        lastSpyEv = g.spyEvents
        lastSpyCaughtEv = g.spyCaughtEvents
    }
    private var lastStreakEv = 0; private var lastLevelEv = 0; private var lastVeinEv = 0; private var lastPulseEv = 0
    private var lastBuildEv = 0; private var lastRoomEv = 0; private var lastTrapEv = 0; private var lastHatchEv = 0
    private var lastForgeEv = 0; private var lastEquipEv = 0
    private var lastFuseEv = 0; private var lastHeraldEv = 0; private var lastFrog = 0; private var lastBattalionEv = 0; private var lastDwellerEv = 0; private var lastBaseHitEv = 0; private var lastBaseDownEv = 0
    private var lastRepairEv = 0; private var lastDayEv = 0; private var lastWaveCallEv = 0; private var lastLegendEv = 0
    private var lastConvertEv = 0; private var lastSpyEv = 0; private var lastSpyCaughtEv = 0
    private var lastHeartHp = Float.MAX_VALUE
    private var lastTickSec = -1
    private var waveClock = 0f

    /**
     * Wählt die Musik nach Lage: Titel, Geschichte, Tag, Nacht, Welle –
     * und „Belagerung“, wenn eine Welle lange dauert, das Herz wankt oder die letzte Welle anrückt.
     */
    private fun musicTick(dt: Float) {
        val g = game
        if (g.waveActive) waveClock += dt else waveClock = 0f
        val t = when {
            titleView.visibility == View.VISIBLE -> when (val sc = titleView.scene) {
                is TitleView.Scene.Title -> Music.Track.TITLE
                is TitleView.Scene.Story -> Music.forStory(titleView.pageTitle)
                is TitleView.Scene.End -> if (sc.victory) Music.Track.SLEEPER else Music.Track.RIFT
            }
            sheet != null && !g.waveActive && screens.musicHint != null -> screens.musicHint!!
            g.waveActive && g.heroes.any { it.boss } -> Music.Track.ALDRIC
            g.waveActive -> if (waveClock > 70f || g.heartHp < g.heartMax * 0.4f ||
                g.waveIndex >= g.waveCount - 1) Music.Track.SIEGE else Music.Track.WAVE
            g.isNight -> Music.Track.NIGHT
            else -> Music.Track.DAY
        }
        Music.play(t)
    }

    /** Nach dem Sprachwechsel: Texte, die schon im Speicher liegen, neu aufbauen. */
    fun languageChanged() {
        feedbackButton.languageChanged()
        val pending = advisorQueue.map { it.id }.toSet()
        advisorQueue.removeAll { it.id.startsWith("obj") || it.id == "mood" }
        advisorQueue.removeAll { m -> m.id.startsWith("tip_") }
        Tutorial.tips.filter { "tip_" + it.id in pending }.forEach { tip ->
            advisorQueue.addLast(AdvisorMsg("tip_${tip.id}", tip.text, tip.hint, if (tip.hint != Hint.NONE) tr("Zeig's mir", "Show me") else null))
        }
        lastObjective = -1
        if (titleView.scene is TitleView.Scene.Title) titleView.scene = TitleView.Scene.Title(prefs.contains("save"))
        titleView.invalidate()
        overlay.invalidate()
    }

    fun resetTips() {
        tipsSeen.clear()
        prefs.edit().remove("tips").apply()
        lastObjective = -1
    }

    private fun objectiveMessage(): AdvisorMsg? {
        val o = game.objective ?: return null
        val text = Tutorial.objectiveTalk.getOrNull(game.objectiveIndex) ?: o.text
        return AdvisorMsg("obj${game.objectiveIndex}", text, o.hint, if (o.hint != Hint.NONE) tr("Zeig's mir", "Show me") else null)
    }

    private fun showStory(card: Card) {
        storyOpen = true
        titleView.visibility = View.VISIBLE
        titleView.scene = TitleView.Scene.Story(listOf(card.title to card.text), tr("Weiter", "Continue"))
        Sfx.play(Sfx.S.WHOOSH)
        refreshPause()
    }

    private fun showEnd(card: Card) {
        if (endShown) return
        endShown = true
        sheet?.close()
        inGame = false
        titleView.visibility = View.VISIBLE
        val stats = tr("\n\nTag ${game.day} · ${game.waveIndex} von ${game.waveCount} Wellen · Rang ${game.rank.label}", "\n\nDay ${game.day} · ${game.waveIndex} of ${game.waveCount} waves · Rank ${game.rank.label}")
        val fresh = Profiles.record(game)
        val p = Profiles.active
        val gain = (if (game.victory) tr("\n★ Ein Skillpunkt für ${p.name} – drei Skills stehen zur Wahl.", "\n★ A skill point for ${p.name} – three skills to choose from.") else "") +
            fresh.joinToString("") { tr("\nMeilenstein: ${it.label}", "\nMilestone: ${it.label}") }
        titleView.scene = TitleView.Scene.End(game.victory, card.title, card.text + stats + gain)
        Music.jingle(if (game.victory) Music.Jingle.VICTORY else Music.Jingle.DEFEAT)
        if (foreignGame && game.versus) MatchFile.clear(filesDir)
        // Endet ein PvP-Spiel, bleibt der eigene Bund davon unberührt.
        if (!foreignGame) prefs.edit().remove("save").remove("saveDay").apply()
        refreshPause()
    }

    // =====================================================================
    // GameView.Host
    // =====================================================================

    override fun toast(msg: String) = overlay.toast(msg)
    override fun openBuilding(b: de.taymaerz.abyssal.core.BuildingType): Boolean {
        if (!screens.hasWorksMenu(b)) return false
        screens.works(b)
        return true
    }
    override fun openTrinkets() = screens.openTrinkets()
    override fun openPuzzle() { if (Coop.guest) toast(tr("Der Stein redet nur mit dem Gastgeber.", "The stone only talks to the host.")) else screens.puzzle() }
    override fun openWonder(w: de.taymaerz.abyssal.core.Wonder) { if (Coop.guest) toast("${w.kind.label}: ${w.kind.info}") else screens.wonder(w) }
    override fun openEngine(i: Int): Boolean { screens.engine(i); return true }
    override fun openRoom(r: de.taymaerz.abyssal.core.RoomType): Boolean {
        if (r == de.taymaerz.abyssal.core.RoomType.REITTIERHORT) { screens.openMounts(); return true }
        if (r != de.taymaerz.abyssal.core.RoomType.ALTAR) return false
        screens.openFusion()
        return true
    }
    override fun viewportTop(): Float = if (overlay.hudBottom > 0) overlay.hudBottom else insetTop + dpf(150f)
    override fun viewportBottom(): Float = if (overlay.dockTop > 0) overlay.dockTop else gameView.height - insetBottom - dpf(70f)
    override fun highlightTiles(): List<Int> {
        if (!inGame) return emptyList()
        val objShown = advisorQueue.firstOrNull()?.id?.startsWith("obj") == true
        return if (objShown || mode != Mode.Hand) Tutorial.highlightTiles(game, startTemplate) else emptyList()
    }

    // =====================================================================
    // UiOverlay.Host
    // =====================================================================

    override val activeDock: Dock get() = sheetDock ?: when (gameView.mode) {
        Mode.Hand -> if (overlay.spellBarOpen) Dock.SPELLS else Dock.HAND
        is Mode.Cast -> Dock.SPELLS
        else -> Dock.BUILD
    }

    fun setMode(m: Mode) {
        gameView.mode = m
        if (m !is Mode.Cast && m != Mode.Hand) overlay.spellBarOpen = false
    }

    override fun onDock(d: Dock) {
        if (Coop.guest && d in listOf(Dock.CREATURES, Dock.RESEARCH, Dock.CULT, Dock.CELLS)) {
            toast(tr("Als Mitwächter hilfst du auf der Karte – verwalten tut ${Coop.hostName}.", "As a watcher you help on the map – ${Coop.hostName} does the managing."))
            return
        }
        when (d) {
            Dock.HAND -> { setMode(Mode.Hand); overlay.spellBarOpen = false; toast(tr("Hand: Antippen treibt an, Halten und Ziehen trägt.", "Hand: tap to spur on, hold and drag to carry.")) }
            Dock.BUILD -> screens.build()
            Dock.SPELLS -> { overlay.spellBarOpen = !overlay.spellBarOpen; if (!overlay.spellBarOpen && mode is Mode.Cast) setMode(Mode.Hand) }
            Dock.CREATURES -> screens.creatures()
            Dock.RESEARCH -> screens.research()
            Dock.CULT -> screens.cult()
            Dock.CELLS -> screens.cells()
        }
    }

    override fun onSpeed() {
        if (Coop.guest) { toast(tr("Das Tempo bestimmt ${Coop.hostName}.", "${Coop.hostName} sets the speed.")); return }
        if (userPaused) { userPaused = false; speedIndex = 0 }
        else if (speedIndex == speeds.size - 1) userPaused = true
        else speedIndex++
        gameView.speed = speed
        toast(if (userPaused) tr("Pausiert", "Paused") else tr("Tempo ${speed.toInt()}×", "Speed ${speed.toInt()}×"))
        refreshPause()
    }

    override fun onMenu() = screens.menu()
    override fun onWave() = screens.scouting()

    // =====================================================================
    // Koop-Kampagne
    // =====================================================================

    /** Ein neuer Stand vom Gastgeber. Während man etwas trägt, wird nicht getauscht. */
    private fun replaceCoopGame(g: Game) {
        if (gameView.holding) return
        val wasOver = game.gameOver || game.victory
        g.cards.clear()
        val old = game.takeIf { foreignGame && it.mirror }
        foreignGame = true
        gameView.renderer.carry(if (old != null) g.carryOver(old) else de.taymaerz.abyssal.core.Carried(emptyList(), emptyList()), g)
        game = g
        syncEvents(g)
        if (g.waveActive && old?.waveActive == false) { Sfx.play(Sfx.S.WAVE_CALL, 400); toast(tr("Welle ${g.waveIndex + 1}: Die Lichtwacht greift an!", "Wave ${g.waveIndex + 1}: the Lightwatch attacks!")) }
        if (!wasOver && (g.gameOver || g.victory)) toast(if (g.victory) tr("Sieg! Der Herzstein steht.", "Victory! The Heartstone stands.") else tr("Der Herzstein ist gefallen.", "The Heartstone has fallen."))
    }

    /** Als Mitwächter beitreten: eigener Stand wird gesichert und danach wiederhergestellt. */
    fun joinCoop(server: String, code: String, name: String, done: (String?) -> Unit) {
        save()
        Coop.join(server, code, name) { err ->
            if (err == null) {
                save()
                foreignGame = true
                userPaused = false; speedIndex = 0; gameView.speed = speed
                if (!inGame) { titleView.visibility = View.GONE; inGame = true }
                refreshPause()
            }
            done(err)
        }
    }

    fun leaveCoop() {
        val wasGuest = Coop.guest
        Coop.leave()
        if (wasGuest) restoreOwnGame()
    }

    /** Der Gastgeber oder der Server hat die Partie beendet: zurück zum eigenen Bund wie beim Verlassen. */
    private fun sessionEnded() {
        if (!foreignGame) return
        if (game.versus) MatchFile.clear(filesDir)
        sheet?.close()
        restoreOwnGame()
    }

    /** Holt den eigenen Spielstand zurück, nachdem ein fremdes Spiel zu Ende ist. */
    private fun restoreOwnGame() {
        if (!foreignGame) return
        val pvp = game.pvp != null
        val own = loadGame()
        game = own ?: Game()
        // Ein unlesbarer Stand liegt schon sicher in „saveBroken“ (siehe loadGame).
        foreignGame = false
        root.post { tellSaveTrouble() }
        startTemplate = templateOf(game)
        endShown = false
        gameView.mode = Mode.Hand
        if (pvp || game.pvp != null) gameView.focus(game.heartX + 0.5f, game.heartY - 3f)
        // Kein eigener Bund da: zum Titel, ohne das leere Spiel zu speichern
        if (!game.factionChosen) { inGame = false; showTitle() }
    }

    // =====================================================================
    // Multiplayer PvP
    // =====================================================================

    /** Vor dem Betreten der PvP-Lobby: Koop beenden, eigenen Stand sichern. */
    fun prepareForPvp() {
        if (Coop.active) leaveCoop()
        save()
    }

    /** Der Gastgeber hat gestartet: ein frisches Spiel wie das normale, auf der gemeinsamen PvP-Karte. */
    private fun beginPvp(start: Pvp.Start) {
        val seed = start.seed; val players = start.seats; val seat = start.seat
        save()
        val faction = game.faction.takeIf { game.factionChosen }
        val g = Game(seed, players, seat, start.ai)
        g.length = when (start.length) { "short" -> GameLength.KURZ; "long" -> GameLength.LANG; "epic" -> GameLength.EPISCH; else -> GameLength.MITTEL }
        faction?.let { g.chooseFaction(it) }
        screens.chosenHero()?.let { g.adoptHero(it) }
        foreignGame = true
        game = g
        syncDesigns()
        g.bringLabCreatures()
        startTemplate = Game(seed, players, seat, start.ai)
        enterPvp(g)
        toast(tr("PvP beginnt! Violett sind die Neutren der NPCs, die Pfeile am Rand führen hin.", "PvP begins! Purple marks the NPCs' Neutrums, the arrows at the edge lead there."))
        if (faction == null) screens.factionChoice()
    }

    /** Die Oberfläche auf ein PvP-Spiel umstellen, ob neu oder wieder aufgenommen. */
    private fun enterPvp(g: Game) {
        foreignGame = true
        game = g
        syncEvents(g)
        advisorQueue.clear()
        lastObjective = -1
        endShown = false
        userPaused = false; speedIndex = 0; gameView.speed = speed
        gameView.mode = Mode.Hand
        if (!inGame) { titleView.visibility = View.GONE; inGame = true }
        gameView.focus(game.heartX + 0.5f, game.heartY - 3f)
        sheet?.close()
        refreshPause()
    }

    /** PvP verlassen: der eigene normale Spielstand kommt zurück. */
    fun leavePvp() {
        val wasMatch = Pvp.inMatch
        Pvp.leave()
        if (wasMatch) MatchFile.clear(filesDir)
        if (wasMatch) restoreOwnGame()
    }

    override fun onSpell(s: Spell) {
        game.spellBlock(s)?.let { toast("${s.label}: $it"); return }
        setMode(if ((mode as? Mode.Cast)?.spell == s) Mode.Hand else Mode.Cast(s))
    }

    override fun onSpellBook() = screens.spells()

    override fun onModeDone() = setMode(Mode.Hand)

    override fun onHeroFocus() {
        val c = game.champion ?: return
        if (kotlin.math.abs(gameView.centerX() - c.x) < 1.5f && kotlin.math.abs(gameView.centerY() - c.y) < 1.5f) screens.herald()
        else gameView.focus(c.x, c.y)
    }

    override fun onHeroToggle() {
        game.setHeroAuto(!game.herald.auto)
        Sfx.play(if (game.herald.auto) Sfx.S.TOGGLE_OFF else Sfx.S.TOGGLE_ON)
        if (!game.herald.auto) { setMode(Mode.Hand); game.champion?.let { gameView.focus(it.x, it.y) } }
        toast(if (game.herald.auto) tr("${game.herald.name} kämpft selbstständig.", "${game.herald.name} fights on his own.")
            else tr("Du steuerst ${game.herald.name}: Boden antippen zum Laufen, Feind antippen zum Angreifen.", "You control ${game.herald.name}: tap the ground to walk, tap an enemy to attack."))
    }

    override fun onHeroSkill(slot: Int) {
        val s = game.herald.slots[slot]
        val err = game.useHeroSkill(s)
        if (err != null) { toast(err); Sfx.play(Sfx.S.DENY) } else heroSkillSound(s)
    }

    override fun onHeroSlots() = screens.herald()

    private fun heroSkillSound(s: de.taymaerz.abyssal.core.HeroSkill) = Sfx.play(when (s) {
        de.taymaerz.abyssal.core.HeroSkill.SPALTHIEB -> Sfx.S.SLAP
        de.taymaerz.abyssal.core.HeroSkill.KRIEGSRUF, de.taymaerz.abyssal.core.HeroSkill.HEERBANN -> Sfx.S.HORN
        de.taymaerz.abyssal.core.HeroSkill.STURMSPRUNG, de.taymaerz.abyssal.core.HeroSkill.HIMMELSSTEIN -> Sfx.S.THUD
        de.taymaerz.abyssal.core.HeroSkill.SEELENRUF -> Sfx.S.SOUL
        else -> Sfx.S.SPELL
    })

    override fun onAdvisorAction() {
        val msg = advisorQueue.removeFirstOrNull() ?: return
        showMe(msg.hint)
    }

    fun showMe(hint: Hint) {
        when (hint) {
            Hint.DIG -> {
                setMode(Mode.Dig)
                Tutorial.highlightTiles(game, startTemplate).firstOrNull()?.let { gameView.focus(it % game.W + 0.5f, it / game.W + 0.5f) }
                toast(tr("Wische über die leuchtenden Felsfelder.", "Swipe over the glowing rock tiles."))
            }
            Hint.ROOMS -> screens.build(1)
            Hint.BUILDINGS -> screens.build(2)
            Hint.TRAPS -> screens.build(4)
            Hint.RESEARCH -> screens.research()
            Hint.CULT -> screens.cult()
            Hint.CREATURES -> screens.creatures()
            Hint.FUSION -> screens.openFusion()
            Hint.EXPEDITIONS -> screens.cells()
            Hint.HAND -> {
                setMode(Mode.Hand)
                game.imps.firstOrNull()?.let { gameView.focus(it.x, it.y) }
                toast(tr("Tippe einen Wichtel an – oder halte und ziehe ihn.", "Tap an imp – or hold and drag it."))
            }
            Hint.NONE -> {}
        }
    }

    override fun onAdvisorDismiss() { advisorQueue.removeFirstOrNull() }

    override fun onBanner(card: Card) = screens.cardDetail(card)

    override fun onObjective() {
        advisorQueue.removeAll { it.id.startsWith("obj") }
        objectiveMessage()?.let { advisorQueue.addFirst(it) }
    }

    override fun onMood() {
        val g = game
        val state = when {
            g.mood < 30f -> tr("Unruhe! Anhänger stehlen und gehen. Hebe die Hingabe.", "Unrest! Followers steal and leave. Raise devotion.")
            g.mood > 70f -> tr("Fanatisch: mehr Gold, stärkere Kreaturen – aber Wahnsinn droht.", "Fanatical: more gold, stronger creatures – but madness looms.")
            else -> tr("Ruhig. Alles läuft normal.", "Calm. Everything runs normally.")
        }
        advisorQueue.removeAll { it.id == "mood" }
        advisorQueue.addFirst(
            AdvisorMsg(
                "mood",
                tr("Hingabe ${g.devotion.toInt()} und Furcht ${g.fear.toInt()} ergeben die Stimmung ${g.mood.toInt()}. $state ", "Devotion ${g.devotion.toInt()} and fear ${g.fear.toInt()} make a mood of ${g.mood.toInt()}. $state ") +
                    tr("Die Stimmung wirkt auf Zehnt und Arbeit (×${String.format("%.2f", g.workMultiplier)}).", "Mood affects tithe and work (×${String.format("%.2f", g.workMultiplier)})."),
                Hint.CULT, tr("Zum Kult", "To the Cult"),
            ),
        )
    }

    override fun viewRect() = gameView.viewRect()
    override val viewFloor: Int get() = gameView.floor
    override fun onMapJump(wx: Float, wy: Float) = gameView.focus(wx, wy)

    /** Diese Bewertung lag schon einmal offen; ungezogen zieht Grubba nach der nächsten Welle. */
    private var showSeen: de.taymaerz.abyssal.core.Show? = null

    override fun modeInfo(): String {
        val g = game
        return when (val m = mode) {
            Mode.Dig -> tr("${g.digMark.count { it }} Felder markiert · ${g.imps.size} Wichtel graben", "${g.digMark.count { it }} tiles marked · ${g.imps.size} imps digging")
            Mode.Rally -> if (g.rally < 0) tr("Hier sammelt sich deine Truppe zwischen den Wellen.", "Your troops gather here between waves.") else tr("Nochmal auf die Fahne tippen nimmt sie weg.", "Tap the flag again to remove it.")
            Mode.Stairs -> (de.taymaerz.abyssal.core.Floors).let { fl -> val f = gameView.floor + 1; if (f >= g.floors) tr("Tiefer geht es nicht.", "There is nothing below.") else tr("Etage ${f + 1}: ${fl.gold(f).toInt()} Gold, ${fl.basalt(f).toInt()} Basalt", "Floor ${f + 1}: ${fl.gold(f).toInt()} gold, ${fl.basalt(f).toInt()} basalt") }
            Mode.Niche -> tr("${g.nicheMark.count { it }} Nischen in Arbeit · danach mit der Hand antippen und bestücken", "${g.nicheMark.count { it }} niches in progress · then tap them with the hand to fit them out")
            is Mode.Room -> m.type?.let { t ->
                val n = g.roomTiles(t)
                "${t.basaltPerTile} Basalt" + (if (t.goldPerTile > 0) " + ${t.goldPerTile} Gold" else "") + tr(" je Feld · $n/$MIN_ROOM_TILES Felder", " per tile · $n/$MIN_ROOM_TILES tiles") + if (n >= MIN_ROOM_TILES) " ✓" else ""
            } ?: tr("Entfernt Raumfelder, ohne Erstattung", "Removes room tiles, no refund")
            is Mode.Build -> "${m.type.basalt} Basalt" + (if (m.type.gold > 0) " · ${m.type.gold} Gold" else "") + " · ${m.type.info}"
            is Mode.Trap -> "${m.type.basalt} Basalt · ${m.type.uses} " + (if (m.type.uses == 1) tr("Ladung", "charge") else tr("Ladungen", "charges")) + " · ${m.type.info}"
            is Mode.Cast -> tr("${m.spell.essence} Essenz · ${game.spellInfo(m.spell)}", "${m.spell.essence} essence · ${game.spellInfo(m.spell)}")
            Mode.Demolish -> tr("Entfernt Bauten und Fallen", "Removes buildings and traps")
            Mode.Hand -> ""
        }
    }

    override fun dockBadge(d: Dock): Boolean {
        val g = game
        return when (d) {
            Dock.RESEARCH -> Tech.entries.any { g.canResearch(it) && g.research >= g.researchCost(it) }
            Dock.CULT -> g.commandments.size < g.commandmentSlots && g.essence >= 10f && (g.commandments.isEmpty() || g.commandmentDay != g.day)
            Dock.CREATURES -> !g.autoTrain && g.nests() > g.clutches.size && g.troopCount() < g.troopCap() || g.roomWorks(RoomType.ALTAR) && g.essence >= g.fusionEssence(1) && !g.waveActive &&
                g.creatures.any { it.available && it.aspects.size < g.maxAspects } &&
                Aspect.entries.any { g.has(it.requires) }
            Dock.CELLS -> g.objectiveIndex >= 10 && g.expeditions.isEmpty() && g.creatures.any { it.available }
            else -> false
        }
    }

    fun dpf(v: Float) = v * resources.displayMetrics.density
}
