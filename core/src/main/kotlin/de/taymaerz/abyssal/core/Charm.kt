package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

/**
 * Was die Sterndeuter ausrufen. Eine Woche im Berg hat [DAYS] Tage. [luck] und [morale] verschieben die Chancen aus
 * [Charm], [own] und [foe] den Schaden beider Seiten, der Rest kommt jeden Morgen; [eggs] schlüpfen am ersten Tag.
 */
enum class Week(
    private val labelRaw: String, private val textRaw: String,
    val luck: Float = 0f, val morale: Float = 0f, val own: Float = 1f, val foe: Float = 1f,
    val gold: Float = 0f, val food: Float = 0f, val essence: Float = 0f, val basalt: Float = 0f, val eggs: Int = 0,
) {
    FURUNKEL("des vierblättrigen Furunkels|of the Four-Leafed Boil", "Wer ihn drückt, hat Glück. Wer danebensteht, nicht.|Whoever squeezes it gets lucky. Whoever stands next to it does not.", luck = 0.1f),
    KATER("der dreizehn Kater|of the Thirteen Hangovers", "Alle zielen auf den mittleren von drei Gegnern.|Everyone aims at the middle one of three enemies.", luck = -0.09f, foe = 0.9f),
    FASS("des vollen Fasses|of the Full Barrel", "Die Moral ist hoch. Die Hosen sind tief.|Morale is up. Trousers are down.", morale = 0.1f, food = -8f),
    LATRINE("der verstopften Latrine|of the Blocked Latrine", "Niemand spricht darüber. Alle riechen es.|No one talks about it. Everyone smells it.", morale = -0.07f, basalt = 14f),
    BLAEHUNG("der Blähung|of the Bloating", "Bohnensuppe für alle. Kein Held will mehr in den Nahkampf.|Bean soup for everyone. No hero wants to fight up close.", foe = 0.82f),
    SCHLACHTER("des Schlachters|of the Butcher", "Heute im Angebot: Rippe, Rücken, Ritter.|Today's special: rib, rump, knight.", own = 1.15f, foe = 1.12f),
    ZAHNARZT("des reisenden Zahnarztes|of the Travelling Dentist", "Er zieht alles. Auch, was gesund war.|He pulls everything. Even the healthy ones.", own = 1.1f, morale = -0.03f),
    TANTE("der reichen Tante|of the Rich Aunt", "Sie ist die Treppe hinuntergefallen. Dreimal.|She fell down the stairs. Three times.", gold = 18f),
    SCHIMMEL("des guten Schimmels|of the Good Mould", "Die Pilze wachsen überall. Bitte duschen.|The mushrooms are growing everywhere. Please shower.", food = 25f),
    RITUAL("des peinlichen Rituals|of the Awkward Ritual", "Alle nackt um den Altar. Grubba hatte den Tag falsch verstanden.|Everyone naked around the altar. Grubba had misread the day.", essence = 10f),
    EIER("der zu warmen Eier|of the Overly Warm Eggs", "Jemand hat draufgesessen. Danke, wer auch immer.|Someone sat on them. Thank you, whoever it was.", eggs = 2),
    SCHWIEGER("der Schwiegermutter|of the Mother-in-Law", "Sie bleibt nur kurz. Sie hat Koffer dabei.|She is only staying briefly. She has brought trunks.", foe = 1.12f, luck = 0.04f, gold = 12f),
    PAPIER("des fehlenden Papiers|of the Missing Paper", "Bitte benutzt nicht die Karten. Bitte nicht die Flagge.|Please do not use the maps. Please not the flag.", morale = -0.04f, essence = 8f),
    WOLKEN("der Wolken|of the Clouds", "Die Sterndeuter haben nichts gesehen und wollen trotzdem bezahlt werden.|The stargazers saw nothing and want to be paid anyway.");

    val label: String get() = tr("Woche ", "Week ") + bi(labelRaw)
    val text: String get() = bi(textRaw)

    /** Die Wirkung in Worten. */
    fun effects(): String {
        val l = ArrayList<String>()
        fun pct(v: Float, de: String, en: String) { if (kotlin.math.abs(v) > 0.001f) l += "${if (v > 0) "+" else "−"}${Math.round(kotlin.math.abs(v) * 100)} % ${tr(de, en)}" }
        fun day(v: Float, de: String, en: String) { if (v != 0f) l += "${if (v > 0) "+" else "−"}${kotlin.math.abs(v).toInt()} ${tr(de, en)}" }
        pct(luck, "Glück", "luck"); pct(morale, "Moral", "morale"); pct(own - 1f, "eigener Schaden", "damage dealt"); pct(foe - 1f, "Schaden der Angreifer", "attacker damage")
        day(gold, "Gold am Tag", "gold a day"); day(food, "Nahrung am Tag", "food a day"); day(essence, "Essenz am Tag", "essence a day"); day(basalt, "Basalt am Tag", "basalt a day")
        if (eggs > 0) l += tr("$eggs Einheiten schlüpfen sofort", "$eggs units hatch at once")
        return if (l.isEmpty()) tr("Keine Wirkung.", "No effect.") else l.joinToString(" · ")
    }

    companion object { const val DAYS = 3 }
}

/** Wie gut eine Welle aussah, von F bis SSS. */
enum class ShowRank(val label: String, val from: Int, private val raw: String) {
    F("F", 0, "Die Helden haben Mitleid gehabt.|The heroes took pity on you."),
    E("E", 20, "Das zählt als Unfall, nicht als Sieg.|That counts as an accident, not a victory."),
    D("D", 32, "Gewonnen. Bitte erzählt niemandem, wie.|You won. Please tell no one how."),
    C("C", 44, "Ordentliches Handwerk. Etwas viel Handwerk an der Wand.|Decent handiwork. Rather a lot of it on the wall."),
    B("B", 56, "Die Wichtel haben kurz vom Wischen aufgesehen.|The imps briefly looked up from mopping."),
    A("A", 67, "Drei Zuschauer mussten sich setzen. Einer auf einen Helden.|Three spectators had to sit down. One of them on a hero."),
    S("S", 77, "Der Schläfer hat im Schlaf applaudiert. Es gab Verletzte.|The Sleeper applauded in its sleep. People were hurt."),
    SS("SS", 87, "Man wird Lieder singen. Mit sehr wenigen Reimen auf „Gedärm“.|Songs will be sung. Few things rhyme with “entrails”."),
    SSS("SSS", 95, "Das war Kunst. Bitte nichts anfassen, es ist noch warm.|That was art. Please don't touch, it is still warm.");
    val line: String get() = bi(raw)
    companion object { fun of(score: Int): ShowRank = entries.last { score >= it.from } }
}

/** Was unter einer verdeckten Karte liegt; [NIETE] ist immer ein Witz und nie etwas wert. */
enum class PrizeKind(private val raw: String) {
    GOLD("Gold|Gold"), BASALT("Basalt|Basalt"), ESSENZ("Essenz|Essence"), NAHRUNG("Nahrung|Food"),
    ERFAHRUNG("Erfahrung für alle|Experience for all"), EINHEIT("Ein Freiwilliger|A Volunteer"), RELIKT("Relikt|Relic"), NIETE("Niete|Dud");
    val label: String get() = bi(raw)
}

class Prize(val kind: PrizeKind, val amount: Int) {
    val label: String get() = when (kind) {
        PrizeKind.NIETE -> bi(Charm.DUDS[amount.mod(Charm.DUDS.size)])
        PrizeKind.EINHEIT, PrizeKind.RELIKT -> kind.label
        else -> "+$amount ${kind.label}"
    }
}

/** Die Bewertung einer Welle und ihre vier verdeckten Karten. */
class Show(val wave: Int, val score: Int, val combo: Int, val kinds: Int, val losses: Int, val heartLost: Int, val cards: List<Prize>) {
    val rank: ShowRank get() = ShowRank.of(score)
    /** Die aufgedeckte Karte, sonst −1. */
    var picked = -1; internal set
}

object Charm {
    /** So lange nach dem letzten Treffer lebt eine Kombo noch. */
    const val COMBO_SECONDS = 3f
    const val LUCK = 0.04f
    const val CARDS = 4

    internal val DUDS = listOf(
        "Ein Zahn. Nicht deiner.|A tooth. Not yours.", "Eine Socke. Sie bewegt sich.|A sock. It is moving.", "Ein halber Knappe. Die falsche Hälfte.|Half a squire. The wrong half.",
        "Ein Gutschein fürs Badehaus. Ein Hinweis.|A bathhouse voucher. A hint.", "Der Mittelfinger eines Bischofs.|A bishop's middle finger.", "Ein Liebesbrief. An Grubba. Von Grubba.|A love letter. To Grubba. From Grubba.",
        "Noch warme Unterhosen.|Underpants, still warm.", "Ein Ohr. Es hört dir zu.|An ear. It is listening.",
    )
    /** Zwischenrufe ab so vielen Treffern am Stück. */
    private val SHOUTS = listOf(
        10 to "Unhöflich!|Rude!", 25 to "Brutal!|Brutal!", 50 to "Ekelhaft!|Disgusting!", 80 to "Denkt an die Wichtel!|Think of the imps!",
        120 to "Das kriegt man nie wieder raus!|That will never wash out!", 180 to "Pietätlos!|No respect for the dead!", 260 to "Sind das ALLE Organe?!|Is that ALL the organs?!", 400 to "Mutter wäre stolz!|Mother would be proud!",
    )
    fun shout(hits: Int): String = SHOUTS.lastOrNull { hits >= it.first }?.let { bi(it.second) } ?: ""

    internal val LUCKY = listOf("Volltreffer!|Bullseye!", "Mitten ins Gemächt!|Right in the family jewels!", "Zwei zum Preis von einem!|Two for the price of one!", "Hoppla. Kopf ab.|Oops. Off it goes.")
    internal val CLUMSY = listOf("Daneben!|Missed!", "Mit der flachen Seite!|Flat side first!", "Eigener Fuß!|Own foot!")
    internal val EAGER = listOf("NOCHMAL!|AGAIN!", "Ich bin gerade so drin!|I'm in the zone!", "Der zuckt noch!|It's still twitching!")
    internal val SULK = listOf("Keine Lust.|Don't feel like it.", "Ich hab Pause.|I'm on a break.", "Muss mal.|Need a wee.", "Fürs Protokoll: Nein.|For the record: no.")
}

/** Gegen andere Spieler gelten weder Wochen noch Glück: Dort soll niemand am Würfel verlieren. */
private val Game.charmed: Boolean get() = !versus

/** Läuft gerade eine Woche, wirkt sie; sonst null. */
val Game.weekNow: Week? get() = if (charmed) week else null
/** Verbleibende Tage der laufenden Woche, der heutige zählt mit. */
val Game.weekLeft: Int get() = Week.DAYS - (day - 1) % Week.DAYS

/** Aussicht auf doppelten Schaden; unter null auf halben. */
fun Game.luckOf(c: Creature): Float = if (!charmed) 0f else Charm.LUCK + (weekNow?.luck ?: 0f) + (if (c.body.faction == Faction.IRLAND) 0.04f else 0f)

/** Aussicht auf einen zweiten Schlag; unter null darauf, dass die Einheit keine Lust hat. */
fun Game.moraleOf(c: Creature): Float = if (!charmed || c.isHerald || c.craft != null || c.allied) 0f
    else (when { c.mind.cheer >= 75f -> 0.08f; c.mind.cheer < 30f -> -0.08f; else -> 0f }) + (weekNow?.morale ?: 0f)

private fun Game.shoutAt(x: Float, y: Float, color: Int, line: String) { effects += Effect(EffectKind.TEXT, x, y - 1.2f, 0f, 0f, color, 1.3f, 0f, bi(line)) }

/** Faktor auf einen eigenen Angriff. */
internal fun Game.rollLuck(c: Creature): Float {
    val l = luckOf(c); val base = weekNow?.own ?: 1f
    if (l == 0f || charmRng.nextFloat() >= kotlin.math.abs(l)) return base
    if (l > 0f) { shoutAt(c.x, c.y, 0xFFFFE070.toInt(), Charm.LUCKY.random(charmRng)); effects += Effect(EffectKind.SPELL, c.x, c.y, 0f, 0f, 0xFFFFE070.toInt(), 0.4f, 0.8f); return base * 2f }
    shoutAt(c.x, c.y, 0xFF9A9080.toInt(), Charm.CLUMSY.random(charmRng)); return base * 0.5f
}

/** 1: gleich noch ein Schlag, −1: Die Einheit setzt aus, 0: nichts Besonderes. */
internal fun Game.rollMorale(c: Creature): Int {
    val m = moraleOf(c)
    if (m == 0f || charmRng.nextFloat() >= kotlin.math.abs(m)) return 0
    if (m > 0f) shoutAt(c.x, c.y, 0xFF9CE07A.toInt(), Charm.EAGER.random(charmRng)) else c.mind.feel(Emote.TRAUER, Charm.SULK.random(charmRng), 1.8f)
    return if (m > 0f) 1 else -1
}

internal fun Game.charmNewDay() {
    if (!charmed) return
    if ((day - 1) % Week.DAYS == 0) {
        val w = Week.entries.filter { it != week }.random(charmRng); week = w
        cards.addLast(Card(w.label, tr("Die Sterndeuter verkünden: ", "The stargazers proclaim: ") + w.text + "\n\n" + w.effects() + tr("\nDie Woche hat im Berg drei Tage. Mehr hält hier keiner aus.", "\nA week in the mountain has three days. No one here could take more."), CardKind.INFO, "🔮"))
        log(w.label); repeat(w.eggs) { spawnCreature(broodBody) }
    }
    week?.let { w -> gold = max(0f, gold + w.gold); food = max(0f, food + w.food); essence = max(0f, essence + w.essence); basalt = max(0f, basalt + w.basalt) }
}

// ---------- Kombo und Auftritt ----------

/** Ein Treffer auf einen Angreifer. Brennen und Gift ([amount] klein, ohne Quelle) halten keine Kombo am Leben. */
internal fun Game.countHit(amount: Float, type: DamageType, source: Creature?) {
    if (source == null && amount < 6f) return
    combo++; comboLeft = Charm.COMBO_SECONDS; waveKinds += type
    waveCombo = max(waveCombo, combo); bestCombo = max(bestCombo, combo)
}

internal fun Game.updateCombo(dt: Float) { if (comboLeft > 0f) { comboLeft -= dt; if (comboLeft <= 0f) combo = 0 } }

internal fun Game.beginShow() { waveCombo = 0; waveKinds.clear(); waveLosses = stats.lossEvents; waveHeart = heartHp; waveSlain = heroesSlain }

/** Bewertet die Welle und legt vier Karten aus. Eine alte, nie aufgedeckte Auslage zieht Grubba selbst. */
internal fun Game.judgeWave() {
    if (!charmed) return
    show?.let { if (it.picked < 0) flipCard(charmRng.nextInt(it.cards.size)) }
    val losses = max(0, stats.lossEvents - waveLosses); val hurt = max(0f, waveHeart - heartHp)
    val slain = max(1, heroesSlain - waveSlain)
    val score = (30f * min(1f, waveCombo / (12f + 5f * slain)) + 25f * min(1f, waveKinds.size / 5f) + max(0f, 25f - 5f * losses) + 20f * (1f - min(1f, 3f * hurt / heartMax))).toInt().coerceIn(0, 100)
    val rank = ShowRank.of(score).ordinal; val worth = 0.6f + 0.25f * rank + 0.04f * min(waveIndex, 25)
    fun prize(k: PrizeKind) = Prize(k, when (k) {
        PrizeKind.GOLD -> (30 * worth).toInt(); PrizeKind.BASALT -> (30 * worth).toInt(); PrizeKind.ESSENZ -> (14 * worth).toInt()
        PrizeKind.NAHRUNG -> (35 * worth).toInt(); PrizeKind.ERFAHRUNG -> (20 * worth).toInt(); PrizeKind.NIETE -> charmRng.nextInt(Charm.DUDS.size); else -> 1
    })
    val good = PrizeKind.entries.filter { it != PrizeKind.NIETE && (it != PrizeKind.EINHEIT || rank >= ShowRank.B.ordinal) && (it != PrizeKind.RELIKT || rank >= ShowRank.S.ordinal) }.shuffled(charmRng)
    // Unter C liegen zwei Nieten aus, bei SSS keine.
    val duds = when { rank < ShowRank.C.ordinal -> 2; rank == ShowRank.SSS.ordinal -> 0; else -> 1 }
    show = Show(waveIndex + 1, score, waveCombo, waveKinds.size, losses, hurt.toInt(), (good.take(Charm.CARDS - duds) + List(duds) { PrizeKind.NIETE }).map(::prize).shuffled(charmRng))
}

/** Deckt eine Karte auf; null heißt geglückt. */
fun Game.flipCard(i: Int): String? {
    val s = show ?: return tr("Hier liegen keine Karten.", "There are no cards here.")
    if (s.picked >= 0) return tr("Eine Karte je Welle. Grubba zählt mit.", "One card per wave. Grubba is counting.")
    val p = s.cards.getOrNull(i) ?: return tr("Diese Karte gibt es nicht.", "That card doesn't exist.")
    s.picked = i
    when (p.kind) {
        PrizeKind.GOLD -> gold += p.amount; PrizeKind.BASALT -> basalt += p.amount; PrizeKind.ESSENZ -> essence += p.amount; PrizeKind.NAHRUNG -> food += p.amount
        PrizeKind.ERFAHRUNG -> for (c in creatures.toList()) if (c.fighting && !c.allied) gainXp(c, p.amount.toFloat())
        PrizeKind.EINHEIT -> spawnCreature(broodBody); PrizeKind.RELIKT -> relics += 1; PrizeKind.NIETE -> {}
    }
    log(tr("Karte aufgedeckt: ", "Card revealed: ") + p.label)
    clampResources()
    return null
}

internal fun Game.charmJson() = JSONObject().put("week", week?.name ?: "").put("best", bestCombo).also { o ->
    show?.takeIf { it.picked < 0 }?.let { s -> o.put("show", JSONObject().put("w", s.wave).put("s", s.score).put("c", s.combo).put("k", s.kinds).put("l", s.losses).put("h", s.heartLost)
        .put("p", JSONArray(s.cards.map { JSONObject().put("k", it.kind.name).put("n", it.amount) }))) }
}

internal fun Game.readCharm(o: JSONObject?) {
    beginShow()
    if (o == null) return
    week = Week.entries.firstOrNull { it.name == o.optString("week") }; bestCombo = max(0, o.optInt("best"))
    val s = o.optJSONObject("show") ?: return; val a = s.optJSONArray("p") ?: return
    val c = (0 until min(a.length(), Charm.CARDS)).mapNotNull { n -> a.optJSONObject(n)?.let { e -> PrizeKind.entries.firstOrNull { it.name == e.optString("k") }?.let { Prize(it, e.optInt("n").coerceIn(0, 1000)) } } }
    if (c.isNotEmpty()) show = Show(s.optInt("w"), s.optInt("s").coerceIn(0, 100), s.optInt("c"), s.optInt("k"), s.optInt("l"), s.optInt("h"), c)
}
