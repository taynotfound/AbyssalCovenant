package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/** Gefühle, die man einer Figur ansieht. */
enum class Emote { FREUDE, WUT, TRAUER, LIEBE, ANGST, RAUSCH }

/** Was im Kopf einer Figur vorgeht: Worte in der Sprechblase, Gefühl, Rausch, Zufriedenheit, heimliche Liebe. */
class Mind {
    var say: String? = null
    var sayLeft = 0f
    var emote: Emote? = null
    var emoteLeft = 0f
    /** Betrunken: so lange noch, Tempo und Schlagfolge auf [Moods.DRUNK]. */
    var drunk = 0f
    /** Zufriedenheit 0–100; unter [Moods.UNHAPPY] wächst [unrest], dann geht die Einheit. */
    var cheer = 60f
    var unrest = 0f
    /** Kennung der heimlichen Liebe, sonst −1. */
    var beloved = -1
    /** Blutrage nach dem Fall der heimlichen Liebe. */
    var rage = 0f
    /** Ein Held hat schon aus deinem Fass getrunken oder es verschmäht. */
    internal var tasted = false
    /** Umgerannt, geniest oder blind: Eine Einheit tut so lange nichts. */
    var dizzy = 0f
    /** Unterwegs, ein neutrales Gebäude zu besetzen: dessen Feld, sonst −1. */
    internal var claim = -1
    /** Ein Frosch sitzt im Gesicht. */
    var frog = 0f
    /** Ein Held hat den Eindruck deines Volks ([Tone]) schon hinter sich. */
    internal var moved = false
    val haste: Float get() = (if (drunk > 0f) Moods.DRUNK else 1f) * (if (rage > 0f) 1.3f else 1f)
}

/** Wie großzügig die Schenken ausschenken: Zufriedenheit rauf, aber je Sekunde [tipsy] Wahrscheinlichkeit für einen Rausch. */
enum class Pour(private val raw: String, val popularity: Float, val cheer: Float, val tipsy: Float, val food: Float) {
    TROCKEN("Trocken|Dry", 0f, 0f, 0f, 0f), SPARSAM("Sparsam|Sparing", 0.5f, 5f, 0.0005f, 0.5f),
    NORMAL("Normal|Normal", 1f, 11f, 0.0015f, 1f), STROEME("In Strömen|Flowing", 1.5f, 22f, 0.008f, 2f);
    val label: String get() = bi(raw)
}

object Moods {
    /** Tempo und Schlagfolge Betrunkener. */
    const val DRUNK = 0.3f
    const val UNHAPPY = 15f
    const val PATIENCE = 45f
    const val MAX_KEGS = 3
    const val KEG_GOLD = 40f
    const val KEG_FOOD = 50f
    /** So viele Gegner trinken höchstens aus einem Fass. */
    const val PER_KEG = 6

    private fun l(vararg s: String) = s.toList()

    /** Unterhaltungen: Frage und Antwort. */
    internal val TALKS = l(
        "Hast du auch das Gefühl, wir werden beobachtet?|Do you ever feel watched?#Ja. Von oben. Mit einem dicken Daumen.|Yes. From above. By a big thumb.",
        "Was gibt's heute zu essen?|What's for dinner?#Pilze. Und wer zu langsam ist.|Mushrooms. And whoever is slow.",
        "Ich hab einen Zahn gefunden!|I found a tooth!#Den hatte ich vermisst. Gib her.|I've been missing that. Give it.",
        "Der letzte Held hat gebettelt.|The last hero begged.#Und? Hast du ihn ausreden lassen?|And? Did you let them finish?",
        "Riechst du das?|Do you smell that?#Das ist kein Geruch, das ist Verwandtschaft.|That's not a smell, that's family.",
        "Mein Schwert ist länger als deins.|My sword is longer than yours.#Dafür triffst du damit nie das Loch in der Rüstung.|Shame you never find the gap in the armour.",
        "Warum hat der Eimer einen Deckel?|Why does the bucket have a lid?#Weil der Inhalt noch zuckt.|Because the contents still twitch.",
        "Ich glaube, der Schläfer mag mich.|I think the Sleeper likes me.#Er hat im Schlaf deinen Namen gewürgt.|It gagged on your name in its sleep.",
        "Meine Mutter hat mich gewarnt.|My mother warned me.#Vor dem Berg?|About the mountain?",
        "Weißt du, was unter einer Plattenrüstung steckt?|Know what's under plate armour?#Dosenfleisch.|Canned meat.",
        "Kommst du oft hierher?|Do you come here often?#Ich wohne hier. Du auch. Seit Jahren.|I live here. So do you. For years.",
        "Ich hab mich gewaschen.|I had a wash.#Wozu? Wer ist gestorben?|Why? Who died?",
        "Zählt ein halber Held als ganzer?|Does half a hero count as one?#Kommt drauf an, welche Hälfte noch flucht.|Depends which half is still swearing.",
        "Mein Rücken bringt mich um.|My back is killing me.#Stell dich hinten an.|Get in line.",
        "Was machst du nach dem Krieg?|What will you do after the war?#Den nächsten.|The next one.",
        "Ich hab von einer Wiese geträumt.|I dreamed of a meadow.#Igitt. Tageslicht. Sag's keinem.|Ew. Daylight. Tell no one.",
        "Der Wichtel hat mir in den Helm gemacht.|The imp did his business in my helmet.#Sei froh, dass du ihn nicht aufhattest.|Be glad you weren't wearing it.",
        "Ist das dein Blut?|Is that your blood?#Jetzt schon.|It is now.",
        "Man sagt, Größe sei nicht alles.|They say size isn't everything.#Das sagen nur Leute mit Dolchen.|Only people with daggers say that.",
        "Ich hab dem Priester die Beichte abgenommen.|I took the priest's confession.#Und den Rest?|And the rest?",
    )
    /** Eigene Töne einzelner Völker. */
    internal val FOLK = mapOf(
        Faction.HUEHNER to l("Wer war zuerst da?|Who came first?#ICH! Und jetzt PICK ICH DICH!|ME! And now I'll PECK YOU!", "Bruder Broiler ist fort.|Brother Broiler is gone.#Er riecht wunderbar.|He smells wonderful."),
        Faction.PFOTENREICH to l("Mein Mensch hat aufs Sofa gemacht.|My human went on the sofa.#Nase reinstupsen. Nur so lernen sie's.|Rub their nose in it. Only way they learn.", "Wer ist ein braver Mensch?|Who's a good human?#Er weiß es nicht. Sie wissen es nie.|He doesn't know. They never do."),
        Faction.BAYERN to l("Host du no Durscht?|Are you still thirsty?#Durscht is schlimmer wia Hoamweh.|Thirst is worse than homesickness."),
        Faction.AEGYPTEN to l("Ich bin seit viertausend Jahren tot.|I have been dead for four thousand years.#Haben Sie das schriftlich?|Do you have that in writing?", "Wo sind deine Organe?|Where are your organs?#Im Krug. Links die Leber, rechts die Oliven.|In the jar. Liver on the left, olives on the right."),
        Faction.PFUETZLINGE to l("Bin ich gefährlich?|Am I dangerous?#Ganz doll.|Very much so.", "Ich hab einen Ritter gebissen!|I bit a knight!#Und er hat dich gestreichelt.|And he petted you.", "Wir sind ein ganz normaler Erwachsener.|We are a perfectly normal adult.#Der Bauch hat geredet!|The belly talked!"),
        Faction.UNTOTE to l("Mir fehlt etwas.|Something's missing.#Dein Kiefer. Liegt da hinten.|Your jaw. It's over there."),
        Faction.ORKS to l("Du haun zuerst.|You smash first.#Nein, DU haun zuerst! Is höflich.|No, YOU smash first! Is polite."),
        Faction.ELFEN to l("Dein Haar sitzt heute anders.|Your hair is different today.#Es ist Blut. Danke, dass du's bemerkst.|It's blood. Thank you for noticing."),
        Faction.ZWERGE to l("Gold gefunden?|Found gold?#Hab ich gesagt, dass ich nichts gefunden habe?|Did I say I found nothing?"),
        Faction.TAUBEN to l("Gurr.|Coo.#Sprich nicht so über meine Schwester.|Don't talk about my sister like that."),
        Faction.LOVECRAFT to l("Hörst du das Pochen in der Wand?|Do you hear the knocking in the wall?#Es ist keine Wand.|That is no wall."),
        Faction.DAEMONEN to l("Heiß heute.|Hot today.#Das sagst du seit neuntausend Jahren.|You've said that for nine thousand years."),
    )
    /** Gebrüll der eigenen Leute im Kampf. */
    internal val CURSES = l(
        "Friss Stein, du Kerzenlutscher!|Eat stone, you candle licker!", "Deine Mutter putzt Rüstungen mit der Zunge!|Your mother cleans armour with her tongue!",
        "Ich trag dich als Hose!|I'll wear you as trousers!", "Verdammte Blechbüchse!|Damn tin can!", "Verreck leiser!|Die quieter!", "Scheiße, der blutet auf meine Stiefel!|Damn, he's bleeding on my boots!",
        "Halt still, du Arschgeige!|Hold still, you arse fiddle!", "Deine Knochen werden Löffel!|Your bones will be spoons!", "Komm her, Weihrauchfurz!|Come here, incense fart!", "Ich hab Schlimmeres im Bart!|I've had worse in my beard!",
        "Dich nehm ich zum Nachtisch!|You're dessert!", "Leck mich am Amboss!|Kiss my anvil!", "Einmal Held, gut durch!|One hero, well done!", "Du kämpfst wie ein Klosterfrühstück!|You fight like a monastery breakfast!", "Zieh den Bauch ein, ich ziele!|Suck it in, I'm aiming!",
    )
    /** Was die Lichtwacht zurückbrüllt. */
    internal val RETORTS = l(
        "Stirb, Höhlenschimmel!|Die, cave mould!", "Im Namen des Lichts: igitt!|In the name of the Light: ew!", "Wasch dich, Unhold!|Wash yourself, fiend!", "Dafür krieg ich zu wenig Sold!|They don't pay me enough!",
        "Das war mein guter Arm!|That was my good arm!", "Hier stinkt's nach Sünde und Socken!|It reeks of sin and socks!", "Ihr Mistviecher!|You filthy beasts!", "Mama!|Mummy!", "Verdammt, wo ist der Ausgang?|Damn, where's the exit?", "Ich sag das alles dem Bruder Aldric!|I'm telling Brother Aldric!",
    )
    internal val DRUNK_TALK = l("Isch liebe eusch alle, hicks!|I love you all, hic!", "Warum gibt's zwei von dir?|Why are there two of you?", "Der Boden hat angefangen!|The floor started it!", "Halt die Wand, sie fällt!|Hold the wall, it's falling!",
        "Noch eins. Für den Eimer.|One more. For the bucket.", "Isch bin nüschtern. Gans doll.|I'm sober. Very mush.", "Wer hat meine Beine?|Who has my legs?")
    internal val JOY = l("Juhuu!|Woohoo!", "Meins! Meins!|Mine! Mine!", "Schaut mal, schaut mal!|Look, look!", "Beste Schicht seit Wochen!|Best shift in weeks!", "Ich könnt heulen vor Glück!|I could cry with joy!")
    internal val GRIEF = l("Nein … nicht er.|No … not them.", "Wer kriegt jetzt sein Bett?|Who gets the bunk now?", "Er schuldet mir noch Gold!|They still owe me gold!", "Ich hasse Mittwoche.|I hate Wednesdays.")
    internal val FEAR = l("Ich will zu Mama!|I want my mum!", "Das ist nicht mein Blut! Doch. Doch.|That's not my blood! Oh. It is.", "Rückzug! Nur ich!|Retreat! Just me!")
    internal val SWEET = l("Du riechst heute besonders modrig.|You smell extra musty today.", "Ich hab dir ein Ohr mitgebracht.|I brought you an ear.", "Psst. Nicht vor den Wichteln.|Shh. Not in front of the imps.", "Heute Nacht hinter der Pilzfarm?|Tonight, behind the mushroom farm?")
    internal val RAGE = l("MEIN HERZ! ICH REISS EUCH ALLE AUF!|MY HEART! I'LL TEAR YOU ALL OPEN!", "DAFÜR FRESSE ICH EURE SEELEN!|I'LL EAT YOUR SOULS FOR THIS!", "WER WAR DAS?! WER?!|WHO DID THAT?! WHO?!")
    internal val SOUR = l("Mir reicht's hier.|I've had it here.", "Die Gegner haben Pausen. PAUSEN!|The enemy gets breaks. BREAKS!", "Seit Tagen nur Pilzsuppe.|Nothing but mushroom soup.", "Ich kündige. Mit der Axt.|I quit. With the axe.")
}

/** Zeigt ein Gefühl und lässt die Figur, wenn [line] gesetzt ist, in einer Sprechblase reden. */
internal fun Mind.feel(e: Emote?, line: String? = null, seconds: Float = 3f) {
    if (e != null) { emote = e; emoteLeft = if (e == Emote.FREUDE) 1.6f else 2.6f }
    if (line != null) { say = bi(line); sayLeft = seconds }
}

/** Eine Einheit freut sich: Sie hüpft, strahlt und ruft etwas. */
internal fun Game.rejoice(c: Creature, line: String = Moods.JOY.random(moodRng)) {
    c.mind.cheer = min(100f, c.mind.cheer + 12f)
    c.mind.feel(Emote.FREUDE, line)
}

private fun Creature.hasFeelings(): Boolean = !isHerald && !allied && craft == null

/** Anteil der Einheiten, die etwas ausgeschenkt bekommen. */
fun Game.pourShare(): Float = if (followers <= 0) 0f else min(1f, drinkCovered().toFloat() / followers)

/** Wohin die Zufriedenheit einer Einheit strebt. */
fun Game.cheerGoal(c: Creature): Float {
    var v = 30f + popularity * 0.6f + pour.cheer * pourShare()
    if (food <= 0f) v -= 25f
    if (c.trinket != null) v += 8f
    if (c.mind.beloved >= 0) v += 10f
    return v.coerceIn(0f, 100f)
}

/** Zufriedene schlagen etwas härter zu, Unzufriedene halten sich zurück; Blutrage übertrifft beides. */
internal fun Game.moodMight(c: Creature): Float = when {
    c.mind.rage > 0f -> 1.6f
    !c.hasFeelings() -> 1f
    c.mind.cheer >= 80f -> 1.05f
    c.mind.cheer < 30f -> 0.9f
    else -> 1f
}

/** Eine Einheit geht zu Boden: Kameraden trauern, die heimliche Liebe gerät in Blutrage. */
internal fun Game.mournFallen(c: Creature) {
    if (faction == Faction.PFUETZLINGE && c.body.faction == Faction.PFUETZLINGE) {
        val angry = creatures.filter { it !== c && it.fighting && !it.allied && it.body.faction == Faction.PFUETZLINGE && dist(it.x, it.y, c.x, c.y) <= 5f }
        for (p in angry) p.mind.rage = max(p.mind.rage, 6f)
        angry.firstOrNull()?.mind?.feel(Emote.WUT, tr("Er hat ihn GESCHUBST!", "They PUSHED him!"), 3f)
    }
    val lover = creatures.firstOrNull { it.id == c.mind.beloved && it.state == CreatureState.AKTIV }
    if (lover != null) {
        lover.mind.rage = 25f; lover.mind.drunk = 0f
        lover.mind.cheer = max(0f, lover.mind.cheer - 15f)
        lover.mind.feel(Emote.WUT, Moods.RAGE.random(moodRng), 4f)
        effects += Effect(EffectKind.SPELL, lover.x, lover.y, 0f, 0f, 0xFFFF3030.toInt(), 0.8f, 1.6f)
        log(tr("${lover.name} und ${c.name} waren ein Paar. Jetzt weiß es jeder: Blutrage!", "${lover.name} and ${c.name} were lovers. Now everyone knows: blood rage!"))
    }
    val near = creatures.filter { it !== c && it !== lover && it.fighting && it.hasFeelings() && dist(it.x, it.y, c.x, c.y) < 4f }
    for (o in near) o.mind.cheer = max(0f, o.mind.cheer - 4f)
    near.randomOrNull(moodRng)?.mind?.feel(Emote.TRAUER, Moods.GRIEF.random(moodRng))
}

/** Rollt ein Fass vor die Treppe: Die nächsten Gegner greifen zu, etwa zwei von dreien sind danach voll. */
fun Game.sendKeg(): String? {
    if (buildingCount(BuildingType.SCHENKE) + buildingCount(BuildingType.TAVERNE) == 0) return tr("Dafür brauchst du eine Pilzschenke oder Taverne.", "You need a mushroom tavern or a tavern.")
    if (kegSips >= (Moods.MAX_KEGS - 1) * Moods.PER_KEG + 1) return tr("Drei Fässer stehen schon bereit.", "Three kegs are already waiting.")
    if (gold < Moods.KEG_GOLD) return tr("Nicht genug Gold.", "Not enough gold.")
    if (food < Moods.KEG_FOOD) return tr("Nicht genug Nahrung zum Brauen.", "Not enough food to brew.")
    gold -= Moods.KEG_GOLD; food -= Moods.KEG_FOOD
    kegSips += Moods.PER_KEG
    // Wer schon da ist, bekommt noch einmal Durst
    for (h in heroes) if (h.mind.drunk <= 0f) h.mind.tasted = false
    log(tr("Ein Fass rollt zum Feind. „Mit besten Grüßen, trinkt schnell!“", "A keg rolls towards the enemy. “With our compliments, drink up!”"))
    return null
}

internal fun Game.updateMoods(dt: Float) {
    for (m in creatures.map { it.mind } + heroes.map { it.mind }) {
        if (m.sayLeft > 0f) { m.sayLeft -= dt; if (m.sayLeft <= 0f) m.say = null }
        if (m.emoteLeft > 0f) { m.emoteLeft -= dt; if (m.emoteLeft <= 0f) m.emote = null }
        if (m.drunk > 0f) m.drunk -= dt
        if (m.rage > 0f) m.rage -= dt
        if (m.dizzy > 0f) m.dizzy -= dt
        if (m.frog > 0f) m.frog -= dt
    }
    if (kegSips > 0) for (h in heroes) {
        if (h.mind.tasted || h.gear != null || kegSips <= 0) continue
        h.mind.tasted = true; kegSips--
        if (moodRng.nextFloat() < (if (h.boss) 0.25f else 0.67f)) { h.mind.drunk = if (h.boss) 10f else 35f; h.mind.feel(Emote.RAUSCH, Moods.DRUNK_TALK.random(moodRng)) }
        else h.mind.feel(null, "Nicht im Dienst!|Not on duty!")
    }
    updateTone()
    moodTimer += dt
    if (moodTimer < 1f) return
    moodTimer -= 1f
    moodSecond()
}

private fun Game.moodSecond() {
    val r = moodRng
    val folk = creatures.filter { it.fighting && it.hasFeelings() }
    val share = pourShare()
    var leaving: Creature? = null
    for (c in folk) {
        val m = c.mind; val goal = cheerGoal(c)
        m.cheer = if (m.cheer < goal) min(goal, m.cheer + 0.4f) else max(goal, m.cheer - 0.4f)
        // Geschmacklich fragwürdig, statistisch sauber: Rausch im Verhältnis zum Ausschank
        if (m.drunk <= 0f && m.rage <= 0f && r.nextFloat() < pour.tipsy * share) { m.drunk = 20f + r.nextFloat() * 20f; m.feel(Emote.RAUSCH, Moods.DRUNK_TALK.random(r)) }
        else if (m.drunk > 0f && m.say == null && r.nextInt(9) == 0) m.feel(Emote.RAUSCH, Moods.DRUNK_TALK.random(r))
        if (m.cheer < Moods.UNHAPPY) {
            m.unrest += 1f
            if (m.unrest == 10f) { m.feel(Emote.WUT, Moods.SOUR.random(r), 4f); log(tr("${c.name} ist unzufrieden und will den Bund verlassen.", "${c.name} is unhappy and wants to leave the Covenant.")) }
            if (m.unrest >= Moods.PATIENCE) leaving = c
        } else m.unrest = 0f
    }
    if (desertPause > 0f) desertPause -= 1f
    leaving?.takeIf { desertPause <= 0f }?.let { desert(it) }

    loveTimer += 1f
    if (loveTimer >= 30f) { loveTimer = 0f; if (heroes.isEmpty()) kindle(folk) }

    chatTimer -= 1f
    if (chatTimer > 0f) return
    if (heroes.isEmpty()) {
        chatTimer = 7f + r.nextInt(8)
        val calm = folk.filter { it.mind.say == null && it.mind.drunk <= 0f }
        val a = calm.randomOrNull(r) ?: return
        val love = calm.firstOrNull { it.id == a.mind.beloved && dist(it.x, it.y, a.x, a.y) < 3f }
        if (love != null) { a.mind.feel(Emote.LIEBE, Moods.SWEET.random(r)); love.mind.feel(Emote.LIEBE); return }
        val b = calm.filter { it !== a }.minByOrNull { dist(it.x, it.y, a.x, a.y) }?.takeIf { dist(it.x, it.y, a.x, a.y) < 3f } ?: return
        val own = Moods.FOLK[a.body.faction]
        val (q, ans) = (if (own != null && r.nextInt(3) == 0) own else Moods.TALKS).random(r).split("#")
        a.facing = if (b.x >= a.x) 1f else -1f; b.facing = -a.facing
        a.mind.feel(null, q, 3.2f)
        chatReply = b.id to ans; chatReplyIn = 3f
    } else {
        chatTimer = 3f + r.nextInt(3)
        val f = folk.filter { c -> c.mind.say == null && heroes.any { dist(it.x, it.y, c.x, c.y) < 4f } }.randomOrNull(r) ?: return
        val h = heroes.minByOrNull { dist(it.x, it.y, f.x, f.y) } ?: return
        when {
            f.hp < f.maxHp * 0.3f && f.mind.rage <= 0f -> f.mind.feel(Emote.ANGST, Moods.FEAR.random(r))
            r.nextBoolean() -> f.mind.feel(Emote.WUT, Moods.CURSES.random(r), 2.6f)
            h.mind.say == null -> h.mind.feel(Emote.WUT, Moods.RETORTS.random(r), 2.6f)
        }
    }
}

/** Die Antwort im Gespräch, sobald die Frage verklungen ist. */
internal fun Game.updateReply(dt: Float) {
    val (id, line) = chatReply ?: return
    chatReplyIn -= dt
    if (chatReplyIn > 0f) return
    chatReply = null
    creatures.firstOrNull { it.id == id && it.fighting }?.mind?.feel(null, line, 3.4f)
}

/** Zwei, die oft beieinanderstehen, werden heimlich ein Paar; höchstens ein Drittel der Einheiten ist vergeben. */
private fun Game.kindle(folk: List<Creature>) {
    // Wer ging, hinterlässt ein leeres Herz
    for (c in folk) if (c.mind.beloved >= 0 && creatures.none { it.id == c.mind.beloved }) c.mind.beloved = -1
    if (folk.count { it.mind.beloved >= 0 } * 3 >= folk.size) return
    val single = folk.filter { it.mind.beloved < 0 }
    val a = single.randomOrNull(moodRng) ?: return
    val b = single.filter { it !== a && dist(it.x, it.y, a.x, a.y) < 3f }.randomOrNull(moodRng) ?: return
    if (moodRng.nextInt(3) != 0) return
    a.mind.beloved = b.id; b.mind.beloved = a.id
    a.mind.feel(Emote.LIEBE, Moods.SWEET.random(moodRng)); b.mind.feel(Emote.LIEBE)
}

/** Wer zu lange unzufrieden ist, flieht – oder kämpft ab sofort für die anderen. */
internal fun Game.desert(c: Creature) {
    desertPause = 60f
    val name = c.name
    creatures.firstOrNull { it.id == c.mind.beloved }?.mind?.beloved = -1
    creatures.remove(c); regroupBattalions()
    if (moodRng.nextInt(5) < 3) {
        effects += Effect(EffectKind.TEXT, c.x, c.y - 0.5f, 0f, 0f, 0xFFE8DCC2.toInt(), 2f, 0f, tr("Ich kündige!", "I quit!"))
        log(tr("$name packt sein Bündel und flieht aus dem Berg.", "$name packs up and flees the mountain."))
        cards.addLast(Card(tr("$name ist geflohen", "$name Has Fled"), tr("Zu wenig Essen, zu wenig Freude. Mehr Rationen, weniger Zehnt oder ein voller Krug halten die anderen.", "Too little food, too little joy. More rations, a lower tithe or a full mug will keep the others."), CardKind.BAD, "🏃"))
        return
    }
    val type = if (c.stats.range >= 2.5f) HeroType.BOGEN else HeroType.KNAPPE
    val h = Hero(type, c.x, c.y)
    h.look = c.body; h.maxHp = c.maxHp; h.hp = c.hp
    h.atk = c.attack / type.stats.attack; h.trinket = c.trinket
    h.mind.tasted = true; h.mind.feel(Emote.WUT, "Die zahlen besser!|They pay better!", 4f)
    heroes += h
    log(tr("$name läuft zum Feind über!", "$name defects to the enemy!"))
    cards.addLast(Card(tr("$name läuft über!", "$name Defects!"), tr("Die Lichtwacht hat mehr geboten: drei Mahlzeiten und ein sauberes Bett. $name dreht sich um und zieht blank.", "The Lightwatch offered more: three meals and a clean bed. $name turns around and draws."), CardKind.BAD, "🗡"))
}
