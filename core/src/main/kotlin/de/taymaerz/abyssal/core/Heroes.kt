package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject

/** Die Disziplinen eines Helden: Sie werden vergeben (Stufenpunkte) und trainiert (Gold und Zeit). */
enum class Discipline(private val labelRaw: String, private val shortRaw: String, private val infoRaw: String) {
    MENTAL("Mentale Stärke|Mental Strength", "MEN|MEN",
        "Steht nach einem Sturz schneller auf (−4 % je Punkt), Zellen wagen mehr (+1 % Expeditionserfolg).|Gets up faster after a fall (−4 % per point), cells dare more (+1 % expedition success)."),
    INTELLIGENZ("Intelligenz|Intelligence", "INT|INT",
        "+3 % Forschung je Punkt.|+3 % research per point."),
    BILDUNG("Bildung|Education", "BIL|EDU",
        "+6 % Erfahrung je Punkt, Training 5 % schneller, +1 % Forschung.|+6 % experience per point, training 5 % faster, +1 % research."),
    IMAGINATION("Imaginationskraft|Imagination", "IMA|IMA",
        "+3 % Essenz je Punkt.|+3 % essence per point."),
    RAUM("Räumliches Vorstellungsvermögen|Spatial Sense", "RAU|SPA",
        "+3 % Grabtempo je Punkt, Räume und Bauten 1,5 % billiger.|+3 % digging speed per point, rooms and buildings 1.5 % cheaper."),
    KUNST("Künstlerische Kreativität|Artistic Creativity", "KUN|ART",
        "Die Gemeinde wird hingebungsvoller; macht beliebt.|The flock grows more devoted; makes popular."),
    KRAFT("Körperliche Stärke|Physical Strength", "KRA|STR",
        "+6 % Schaden je Punkt.|+6 % damage per point."),
    VITALITAET("Vitalität|Vitality", "VIT|VIT",
        "+7 % Leben je Punkt.|+7 % health per point."),
    GESCHICK("Geschick|Dexterity", "GES|DEX",
        "+4 % Angriffstempo und +2 % Lauftempo je Punkt.|+4 % attack speed and +2 % walking speed per point."),
    WAHRNEHMUNG("Wahrnehmung|Perception", "WAH|PER",
        "+1,5 % Expeditionserfolg, bessere Chancen gegen mythische Wesen.|+1.5 % expedition success, better odds against mythic beasts."),
    CHARISMA("Charisma|Charisma", "CHA|CHA",
        "Ein Platz im Gefolge je 3 Punkte, ein Anhängerplatz je 2 Punkte; macht beliebt.|One retinue slot per 3 points, one follower slot per 2 points; makes popular."),
    FEILSCHEN("Feilschen|Haggling", "FEI|HAG",
        "+2 % Gold je Punkt, Händler verlangen 3 % weniger.|+2 % gold per point, traders charge 3 % less.");

    val label: String get() = bi(labelRaw)
    val short: String get() = bi(shortRaw)
    val info: String get() = bi(infoRaw)
}

/**
 * Eigenschaften verschieben die Disziplinen. **Wesenszüge** ([born]) wählt man in der Heldenschmiede,
 * die übrigen entstehen im Spielverlauf ([earned]).
 */
enum class HeroTrait(
    private val labelRaw: String,
    private val infoRaw: String,
    val shifts: List<Pair<Discipline, Int>>,
    val born: Boolean = false,
    private val howRaw: String = "",
    val earned: (Herald, Game) -> Boolean = { _, _ -> false },
) {
    // ---- Wesenszüge (Heldenschmiede) ----
    HUENE("Hünenhaft|Towering", "Groß und schwer.|Big and heavy.", listOf(Discipline.KRAFT to 2, Discipline.GESCHICK to -1), born = true),
    ZAEH("Zäh|Tough", "Nicht totzukriegen.|Hard to kill.", listOf(Discipline.VITALITAET to 2, Discipline.KUNST to -1), born = true),
    FLINK("Flink|Nimble", "Schnell auf den Beinen.|Quick on the feet.", listOf(Discipline.GESCHICK to 2, Discipline.VITALITAET to -1), born = true),
    STOISCH("Stoisch|Stoic", "Nichts erschüttert ihn.|Nothing shakes him.", listOf(Discipline.MENTAL to 2, Discipline.IMAGINATION to -1), born = true),
    GRUEBLER("Grübler|Brooder", "Denkt viel, redet wenig.|Thinks much, speaks little.", listOf(Discipline.INTELLIGENZ to 2, Discipline.CHARISMA to -1), born = true),
    BELESEN("Belesen|Well-read", "Hat jede Schrift der Tiefe gelesen.|Has read every scroll of the deep.", listOf(Discipline.BILDUNG to 2, Discipline.KRAFT to -1), born = true),
    VISIONAER("Visionär|Visionary", "Sieht, was noch nicht ist.|Sees what is not yet.", listOf(Discipline.IMAGINATION to 2, Discipline.RAUM to -1), born = true),
    LOTGEBOREN("Lotgeboren|Plumb-born", "Spürt jeden Winkel im Fels.|Feels every angle in the rock.", listOf(Discipline.RAUM to 2, Discipline.CHARISMA to -1), born = true),
    SCHOENGEIST("Schöngeist|Aesthete", "Lebt für das Schöne.|Lives for beauty.", listOf(Discipline.KUNST to 2, Discipline.KRAFT to -1), born = true),
    ADLERAUGE("Adlerauge|Eagle-eyed", "Ihm entgeht nichts.|Nothing escapes him.", listOf(Discipline.WAHRNEHMUNG to 2, Discipline.BILDUNG to -1), born = true),
    SILBERZUNGE("Silberzunge|Silver Tongue", "Redet jeden um den Finger.|Talks anyone round.", listOf(Discipline.CHARISMA to 2, Discipline.MENTAL to -1), born = true),
    KRAEMERBLUT("Krämerblut|Trader's Blood", "Feilscht um jede Münze.|Haggles over every coin.", listOf(Discipline.FEILSCHEN to 2, Discipline.WAHRNEHMUNG to -1), born = true),

    // ---- Aus dem Spielverlauf ----
    VETERAN("Veteran|Veteran", "Hat viele Wellen überstanden.|Has weathered many waves.",
        listOf(Discipline.VITALITAET to 1, Discipline.MENTAL to 1), howRaw = "15 Wellen überstehen|Survive 15 waves",
        earned = { h, _ -> h.waves >= 15 }),
    BLUTRAUSCH("Blutrausch|Bloodlust", "Er tötet gern – zu gern.|He likes to kill – too much.",
        listOf(Discipline.KRAFT to 2, Discipline.CHARISMA to -1), howRaw = "50 Helden eigenhändig erschlagen|Slay 50 heroes by his own hand",
        earned = { h, _ -> h.kills >= 50 }),
    NARBEN("Narbenträger|Scarred", "Jede Narbe hat ihn härter gemacht.|Every scar made him harder.",
        listOf(Discipline.VITALITAET to 2, Discipline.GESCHICK to -1), howRaw = "5-mal fallen|Fall 5 times",
        earned = { h, _ -> h.falls >= 5 }),
    UNBEUGSAM("Unbeugsam|Unbowed", "Er steht immer wieder auf.|He always gets back up.",
        listOf(Discipline.MENTAL to 3), howRaw = "12-mal fallen|Fall 12 times",
        earned = { h, _ -> h.falls >= 12 }),
    GOLDGIER("Goldgier|Gold Lust", "Der Schatz ist ihm wichtiger als die Schönheit.|The hoard means more to him than beauty.",
        listOf(Discipline.FEILSCHEN to 2, Discipline.KUNST to -1), howRaw = "An 5 Morgen 1000 Gold horten|Hoard 1000 gold on 5 mornings",
        earned = { h, _ -> h.richDays >= 5 }),
    ENTDECKER("Entdecker|Explorer", "Kein Fundort ist vor ihm sicher.|No site is safe from him.",
        listOf(Discipline.WAHRNEHMUNG to 2), howRaw = "3 Fundorte im Niemandsland lösen|Resolve 3 sites in the no man's land",
        earned = { h, _ -> h.sites >= 3 }),
    BESTIENJAEGER("Bestienjäger|Beast Hunter", "Er kennt die Schwächen der alten Wesen.|He knows the weaknesses of the old beasts.",
        listOf(Discipline.KRAFT to 1, Discipline.WAHRNEHMUNG to 1), howRaw = "2 mythische Wesen erschlagen|Slay 2 mythic beasts",
        earned = { h, _ -> h.beasts >= 2 }),
    TYRANN("Tyrann|Tyrant", "Herrscht durch Furcht.|Rules through fear.",
        listOf(Discipline.MENTAL to 1, Discipline.KRAFT to 1, Discipline.CHARISMA to -2), howRaw = "An 5 Morgen 75 Furcht|75 fear on 5 mornings",
        earned = { h, _ -> h.fearDays >= 5 }),
    GELIEBT("Geliebt|Beloved", "Die Gemeinde verehrt ihn.|The flock adores him.",
        listOf(Discipline.CHARISMA to 2, Discipline.KUNST to 1), howRaw = "An 5 Morgen 80 Hingabe|80 devotion on 5 mornings",
        earned = { h, _ -> h.loveDays >= 5 }),
    BUECHERWURM("Bücherwurm|Bookworm", "Jede Entdeckung macht ihn klüger.|Every discovery makes him wiser.",
        listOf(Discipline.BILDUNG to 2, Discipline.INTELLIGENZ to 1), howRaw = "15 Technologien erforschen|Research 15 technologies",
        earned = { _, g -> g.techs.size >= 15 }),
    BAUHERR("Bauherr|Builder Lord", "Er hat die Halle selbst entworfen.|He designed the hall himself.",
        listOf(Discipline.RAUM to 2), howRaw = "250 Raumfelder anlegen|Lay out 250 room tiles",
        earned = { _, g -> RoomType.entries.sumOf { g.roomTiles(it) } >= 250 });

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    val how: String get() = if (born) tr("Wesenszug", "Disposition") else bi(howRaw)
    fun shift(d: Discipline): Int = shifts.firstOrNull { it.first == d }?.second ?: 0
    val shiftText: String
        get() = shifts.joinToString(", ") { (d, n) -> (if (n > 0) "+$n " else "−${-n} ") + d.label }
}

/** Die Herkunft legt die Grundverteilung der Disziplinen fest (immer 9 Punkte) und die übliche Gestalt. */
enum class Origin(private val labelRaw: String, private val infoRaw: String, val look: Body, val start: List<Pair<Discipline, Int>>) {
    VORBOTE("Vorbote|Herald", "Aus der Schlacke des Herzsteins geformt. Von allem etwas.|Formed from the slag of the Heartstone. A bit of everything.",
        Body.VORBOTE, listOf(Discipline.KRAFT to 2, Discipline.VITALITAET to 2, Discipline.MENTAL to 2, Discipline.CHARISMA to 2, Discipline.GESCHICK to 1)),
    KRIEGSHERR("Kriegsherr|Warlord", "Führt von vorn, mit Faust und Stimme.|Leads from the front, with fist and voice.",
        Body.ORK_KRIEGSHAEUPTLING, listOf(Discipline.KRAFT to 3, Discipline.VITALITAET to 3, Discipline.MENTAL to 2, Discipline.CHARISMA to 1)),
    GELEHRTER("Gelehrter|Scholar", "Liest die Tiefe wie ein Buch.|Reads the deep like a book.",
        Body.ELF_RUNENMEISTER, listOf(Discipline.INTELLIGENZ to 3, Discipline.BILDUNG to 3, Discipline.IMAGINATION to 2, Discipline.WAHRNEHMUNG to 1)),
    SCHAMANE("Schamane|Shaman", "Spricht mit dem, was im Stein schläft.|Speaks with what sleeps in the stone.",
        Body.TIER_BAERENSCHAMANE, listOf(Discipline.IMAGINATION to 3, Discipline.MENTAL to 3, Discipline.KUNST to 2, Discipline.VITALITAET to 1)),
    BAUMEISTER("Baumeister|Architect", "Sieht Hallen, wo andere Fels sehen.|Sees halls where others see rock.",
        Body.ZWERG_RUNENSCHMIED, listOf(Discipline.RAUM to 3, Discipline.INTELLIGENZ to 2, Discipline.KRAFT to 2, Discipline.BILDUNG to 2)),
    SCHATTENLAEUFER("Schattenläufer|Shadowrunner", "Schnell, still und wachsam.|Fast, silent and watchful.",
        Body.UNTOT_SCHATTENSCHUETZE, listOf(Discipline.GESCHICK to 3, Discipline.WAHRNEHMUNG to 3, Discipline.MENTAL to 2, Discipline.FEILSCHEN to 1)),
    VOLKSREDNER("Volksredner|Firebrand", "Seine Worte entzünden die Gemeinde.|His words set the flock alight.",
        Body.LOVE_KULTIST, listOf(Discipline.CHARISMA to 3, Discipline.KUNST to 3, Discipline.FEILSCHEN to 2, Discipline.MENTAL to 1)),
    HAENDLERFUERST("Händlerfürst|Merchant Prince", "Alles hat einen Preis – er kennt ihn.|Everything has a price – he knows it.",
        Body.GNOM_ALCHEMIST, listOf(Discipline.FEILSCHEN to 3, Discipline.CHARISMA to 2, Discipline.BILDUNG to 2, Discipline.WAHRNEHMUNG to 2));

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)
    fun start(d: Discipline): Int = start.firstOrNull { it.first == d }?.second ?: 0
}

/**
 * Ein Heldenentwurf aus der Heldenschmiede: Name, Titel, Herkunft, Gestalt, Zusatzpunkte,
 * höchstens zwei Wesenszüge und vielleicht eine Gabe (eine Fähigkeit von Anfang an).
 *
 * Alle Entwürfe folgen derselben Rechnung: [BUDGET] Schmiedepunkte; ein Disziplinpunkt kostet 1,
 * ein Wesenszug 1, eine Gabe [GIFT_COST].
 */
data class HeroDesign(
    val id: String,
    val name: String,
    val title: String,
    val origin: Origin,
    val look: Body,
    val extra: Map<Discipline, Int>,
    val traits: Set<HeroTrait> = emptySet(),
    val gift: HeraldAbility? = null,
    val lore: String = "",
    val preset: Boolean = false,
) {
    fun points(d: Discipline): Int = origin.start(d) + (extra[d] ?: 0)

    /** Wirksamer Startwert mit Wesenszügen (für die Vorschau). */
    fun eff(d: Discipline): Int = maxOf(0, points(d) + traits.sumOf { it.shift(d) })

    val spent: Int get() = extra.values.sum() + traits.size * TRAIT_COST + (if (gift != null) GIFT_COST else 0)
    val left: Int get() = BUDGET - spent

    /** Prüft die Regeln der Schmiede; null heißt: in Ordnung. */
    fun problem(): String? = when {
        name.isBlank() -> tr("Der Held braucht einen Namen.", "The hero needs a name.")
        name.length > 24 -> tr("Der Name ist zu lang (höchstens 24 Zeichen).", "The name is too long (24 characters at most).")
        spent > BUDGET -> tr("Zu viele Schmiedepunkte ausgegeben: $spent von $BUDGET.", "Too many forge points spent: $spent of $BUDGET.")
        extra.values.any { it < 0 || it > MAX_EXTRA } -> tr("Höchstens $MAX_EXTRA Zusatzpunkte in eine Disziplin.", "At most $MAX_EXTRA extra points in one discipline.")
        traits.size > MAX_TRAITS -> tr("Höchstens $MAX_TRAITS Wesenszüge.", "At most $MAX_TRAITS dispositions.")
        traits.any { !it.born } -> tr("Nur Wesenszüge sind wählbar.", "Only dispositions can be chosen.")
        gift?.isDeed == true -> tr("Taten lassen sich nicht schenken.", "Deeds cannot be gifted.")
        look !in LOOKS -> tr("Diese Gestalt gibt es nicht.", "That shape does not exist.")
        else -> null
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("title", title); put("origin", origin.name); put("look", look.name)
        put("extra", JSONObject().apply { extra.filterValues { it > 0 }.forEach { (d, n) -> put(d.name, n) } })
        put("traits", JSONArray(traits.map { it.name }))
        gift?.let { put("gift", it.name) }
        put("lore", lore)
    }

    companion object {
        const val BUDGET = 8
        const val TRAIT_COST = 1
        const val GIFT_COST = 3
        const val MAX_EXTRA = 3
        const val MAX_TRAITS = 2

        /** Die Gestalten, die die Schmiede anbietet. */
        val LOOKS: List<Body> = listOf(
            Body.VORBOTE, Body.ORK_KRIEGSHAEUPTLING, Body.ELF_RUNENMEISTER, Body.TIER_BAERENSCHAMANE, Body.ZWERG_RUNENSCHMIED,
            Body.UNTOT_SCHATTENSCHUETZE, Body.LOVE_KULTIST, Body.GNOM_ALCHEMIST, Body.MENSCH_PALADIN, Body.NORD_WALKYRIE,
            Body.NORD_BERSERKER, Body.UNTOT_LEICHENKOENIG, Body.DAEMON_QUALPRIESTER, Body.DAEMON_BLUTBARON, Body.JAPAN_KITSUNE,
            Body.INDIEN_RISHI, Body.SLAW_BOGATYR, Body.IRL_DRUIDE, Body.ELF_STERNENSAENGER, Body.DRACH_SCHUPPENHUETER,
            Body.LIEBE_SIRENE, Body.GOLEM_RUNEN,
        )

        /** Der klassische Vorbote, wenn keiner gewählt ist. */
        fun classic() = HeroDesign(
            "", tr("Vorbote", "Herald"), "", Origin.VORBOTE, Body.VORBOTE,
            mapOf(Discipline.KRAFT to 1, Discipline.VITALITAET to 1, Discipline.CHARISMA to 1, Discipline.GESCHICK to 1,
                Discipline.WAHRNEHMUNG to 1, Discipline.INTELLIGENZ to 1, Discipline.KUNST to 1, Discipline.BILDUNG to 1),
        )

        /** Die Helden der Tiefe: acht einzeln entworfene Vorboten. */
        val PRESETS: List<HeroDesign> get() = listOf(
            HeroDesign("preset-morgrah", "Morgrah", tr("die Aschenmutter", "the Ash Mother"), Origin.SCHAMANE, Body.DAEMON_QUALPRIESTER,
                mapOf(Discipline.MENTAL to 2, Discipline.IMAGINATION to 1, Discipline.CHARISMA to 1), setOf(HeroTrait.VISIONAER), HeraldAbility.SCHRECKEN,
                tr("Sie hat drei Kulte begraben und aus ihrer Asche gelesen. Wo sie geht, verstummen die Helden.",
                    "She has buried three cults and read their ashes. Where she walks, heroes fall silent."), preset = true),
            HeroDesign("preset-brannoc", "Brannoc", tr("Eisenkiefer", "Ironjaw"), Origin.KRIEGSHERR, Body.NORD_BERSERKER,
                mapOf(Discipline.KRAFT to 1, Discipline.CHARISMA to 1, Discipline.MENTAL to 1), setOf(HeroTrait.HUENE, HeroTrait.ZAEH), HeraldAbility.WUCHT,
                tr("Er biss einem Ritter die Klinge entzwei. Seitdem nennt ihn die Lichtwacht nur noch das Maul.",
                    "He bit a knight's blade in two. Since then the Lightwatch calls him only the Maw."), preset = true),
            HeroDesign("preset-ysolde", "Ysolde", tr("die Stille", "the Silent"), Origin.GELEHRTER, Body.ELF_STERNENSAENGER,
                mapOf(Discipline.INTELLIGENZ to 2, Discipline.BILDUNG to 1, Discipline.WAHRNEHMUNG to 1), setOf(HeroTrait.GRUEBLER), HeraldAbility.GELEHRSAMKEIT,
                tr("Sie hat seit hundert Jahren kein Wort gesprochen, aber jede Rune der Tiefe aufgeschrieben.",
                    "She has not spoken a word in a hundred years, but has written down every rune of the deep."), preset = true),
            HeroDesign("preset-kesk", "Kesk", tr("Silberfinger", "Silverfinger"), Origin.HAENDLERFUERST, Body.GNOM_ALCHEMIST,
                mapOf(Discipline.FEILSCHEN to 1, Discipline.CHARISMA to 2, Discipline.WAHRNEHMUNG to 1), setOf(HeroTrait.KRAEMERBLUT), HeraldAbility.KRAEMERSEELE,
                tr("Er verkaufte der Lichtwacht ihre eigenen Fackeln zurück – zum doppelten Preis.",
                    "He sold the Lightwatch its own torches back – at twice the price."), preset = true),
            HeroDesign("preset-grumbart", "Grumbart", tr("Tiefenmaß", "Deepmeasure"), Origin.BAUMEISTER, Body.ZWERG_RUNENSCHMIED,
                mapOf(Discipline.RAUM to 1, Discipline.KRAFT to 1, Discipline.VITALITAET to 2), setOf(HeroTrait.LOTGEBOREN), HeraldAbility.BAUMEISTER,
                tr("Er misst den Berg mit dem Ohr. Seine Hallen stehen noch, wenn die Lichtwacht längst vergessen ist.",
                    "He measures the mountain by ear. His halls will stand when the Lightwatch is long forgotten."), preset = true),
            HeroDesign("preset-vaela", "Vaela", tr("Rauchzunge", "Smoketongue"), Origin.VOLKSREDNER, Body.LIEBE_SIRENE,
                mapOf(Discipline.CHARISMA to 1, Discipline.KUNST to 1, Discipline.MENTAL to 1), setOf(HeroTrait.SCHOENGEIST, HeroTrait.SILBERZUNGE), HeraldAbility.KRIEGSGESANG,
                tr("Ihre Lieder hallen durch alle Gänge. Wer sie hört, kämpft, bis er umfällt.",
                    "Her songs echo through every tunnel. Whoever hears them fights until they drop."), preset = true),
            HeroDesign("preset-nyx", "Nyx", tr("Neunschatten", "Ninefold Shadow"), Origin.SCHATTENLAEUFER, Body.JAPAN_KITSUNE,
                mapOf(Discipline.KRAFT to 2, Discipline.GESCHICK to 1), setOf(HeroTrait.FLINK, HeroTrait.ADLERAUGE), HeraldAbility.WIRBEL,
                tr("Man sieht nie sie selbst, nur ihre neun Schatten – und dann fallen die Helden.",
                    "You never see her, only her nine shadows – and then the heroes fall."), preset = true),
            HeroDesign("preset-pilger", tr("Der Graue Pilger", "The Grey Pilgrim"), tr("ohne Namen", "without a name"), Origin.VORBOTE, Body.UNTOT_LEICHENKOENIG,
                mapOf(Discipline.VITALITAET to 1, Discipline.BILDUNG to 1, Discipline.MENTAL to 1), setOf(HeroTrait.STOISCH, HeroTrait.BELESEN), HeraldAbility.FELDSCHER,
                tr("Er kam aus der Tiefe, ohne Namen und ohne Herz, und flickt seitdem jede Kreatur, die fällt.",
                    "He came out of the deep without name or heart, and since then he mends every creature that falls."), preset = true),
        )

        fun fromJson(o: JSONObject): HeroDesign? = runCatching {
            val ex = o.optJSONObject("extra")
            val extra = Discipline.entries.associateWith { ex?.optInt(it.name, 0) ?: 0 }.filterValues { it > 0 }
            val tr = o.optJSONArray("traits")
            HeroDesign(
                o.getString("id"), o.getString("name"), o.optString("title", ""),
                Origin.valueOf(o.getString("origin")), Body.valueOf(o.getString("look")), extra,
                (0 until (tr?.length() ?: 0)).mapNotNull { runCatching { HeroTrait.valueOf(tr!!.getString(it)) }.getOrNull() }.toSet(),
                o.optString("gift", "").takeIf { it.isNotEmpty() }?.let { HeraldAbility.valueOf(it) },
                o.optString("lore", ""),
            )
        }.getOrNull()

        fun listToJson(list: List<HeroDesign>): String = JSONArray(list.map { it.toJson() }).toString()
        fun listFromJson(s: String?): List<HeroDesign> = runCatching {
            val a = JSONArray(s ?: "[]")
            (0 until a.length()).mapNotNull { fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}

// =====================================================================
// Der Held im Spiel: Training, Punkte, Eigenschaften und Taten
// =====================================================================

/** Setzt einen Heldenentwurf als Vorboten ein (beim Start eines neuen Spiels). */
fun Game.adoptHero(d: HeroDesign) {
    herald.adopt(d)
    applyChampionStats()
    champion?.let { it.hp = it.maxHp }
}

/** Einen Stufenpunkt vergeben. */
fun Game.assignDiscipline(d: Discipline): String? {
    val had = herald.abilities.toSet()
    herald.assign(d)?.let { return it }
    applyChampionStats()
    announceAbilities(had)
    return null
}

/** Ein Training beginnen: kostet Gold, dauert eine Weile, bringt einen Punkt. */
fun Game.trainDiscipline(d: Discipline): String? {
    val h = herald
    if (h.training != null) return tr("${h.name} trainiert schon ${h.training!!.label}.", "${h.name} is already training ${h.training!!.label}.")
    if (h.base(d) >= Herald.MAX_DISCIPLINE) return tr("${d.label} ist schon auf dem Höchstwert.", "${d.label} is already at its maximum.")
    val cost = h.trainCost(d)
    if (gold < cost) return tr("Dafür fehlt Gold: ${cost.toInt()} Gold.", "Not enough gold: ${cost.toInt()} gold.")
    gold -= cost
    h.training = d
    h.trainLeft = h.trainSeconds
    log(tr("${h.name} beginnt das Training: ${d.label}.", "${h.name} begins training: ${d.label}."))
    return null
}

/** Läuft jede Spielsekunde mit: das Training. */
internal fun Game.updateHeroSheet(dt: Float) {
    val h = herald
    val d = h.training ?: return
    h.trainLeft -= dt
    if (h.trainLeft > 0f) return
    h.training = null
    h.trainLeft = 0f
    val had = h.abilities.toSet()
    if (h.base[d.ordinal] < Herald.MAX_DISCIPLINE) h.base[d.ordinal]++
    applyChampionStats()
    log(tr("Training beendet: ${h.name} hat jetzt ${d.label} ${h.base(d)}.", "Training done: ${h.name} now has ${d.label} ${h.base(d)}."))
    cards.addLast(Card(tr("Training beendet", "Training complete"),
        tr("${h.name} hat jetzt ${d.label} ${h.base(d)}.", "${h.name} now has ${d.label} ${h.base(d)}.") + newAbilitiesText(had),
        CardKind.GOOD, "📜"))
}

/** Morgens: Zähler für Eigenschaften, neue Eigenschaften und Taten, der Schatzspürer. */
internal fun Game.heroNewDay() {
    val h = herald
    if (gold >= 1000f) h.richDays++
    if (fear >= 75f) h.fearDays++
    if (devotion >= 80f) h.loveDays++
    if (h.has(HeraldAbility.SCHATZSPUERER) && pvp != null) {
        sites.firstOrNull { !it.found }?.let { s ->
            s.found = true
            log(tr("${h.name} erspäht einen Fundort im Niemandsland: ${s.kind.label}.", "${h.name} spots a site in the no man's land: ${s.kind.label}."))
        }
    }
    checkHeroGrowth()
}

/** Eine Tat gewähren (aus Ereignissen). */
internal fun Game.grantDeed(a: HeraldAbility) {
    if (a in herald.granted) return
    val had = herald.abilities.toSet()
    herald.granted += a
    applyChampionStats()
    announceAbilities(had)
}

/** Prüft Eigenschaften und Taten, die aus dem Spielverlauf entstehen. */
internal fun Game.checkHeroGrowth() {
    val h = herald
    val had = h.abilities.toSet()
    val fresh = HeroTrait.entries.filter { !it.born && it !in h.traits && it.earned(h, this) }
    if (h.beasts >= 1) h.granted += HeraldAbility.BESTIENBANN
    if (h.kills >= 40) h.granted += HeraldAbility.HELDENTOETER
    if (noMans.giantPact) h.granted += HeraldAbility.RIESENFREUND
    for (t in fresh) {
        h.traits += t
        cards.addLast(Card(tr("Neue Eigenschaft: ${t.label}", "New trait: ${t.label}"),
            "${t.info}\n${t.shiftText}", CardKind.INFO, "✦"))
        log(tr("${h.name} ist jetzt ${t.label}.", "${h.name} is now ${t.label}."))
    }
    if (fresh.isNotEmpty() || h.abilities.toSet() != had) applyChampionStats()
    announceAbilities(had)
}

private fun Game.newAbilitiesText(had: Set<HeraldAbility>): String {
    val fresh = herald.abilities - had
    return if (fresh.isEmpty()) "" else "\n\n" + tr("Neue Fähigkeit: ", "New ability: ") + fresh.joinToString(", ") { it.label }
}

private fun Game.announceAbilities(had: Set<HeraldAbility>) {
    val fresh = herald.abilities - had
    if (fresh.isEmpty()) return
    heraldEvents++
    for (a in fresh) {
        cards.addLast(Card(tr("Neue Fähigkeit: ${a.label}", "New ability: ${a.label}"), a.info, CardKind.GOOD, "★"))
        log(tr("${herald.name} beherrscht jetzt ${a.label}.", "${herald.name} now masters ${a.label}."))
    }
}

/** Ein Preis nach dem Feilschen des Helden. */
fun Game.haggled(price: Float): Float = price * (1f - herald.haggle)
