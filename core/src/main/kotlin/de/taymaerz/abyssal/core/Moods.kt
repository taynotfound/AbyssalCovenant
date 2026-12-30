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
        "Was ist das Rote an der Decke?|What's that red stuff on the ceiling?#Der Knappe von gestern. Er war sehr begeistert.|Yesterday's squire. Very enthusiastic.",
        "Wie war dein erstes Mal?|How was your first time?#Kurz. Er hatte keinen Helm auf.|Short. They weren't wearing a helmet.",
        "Ich hab was Hartes in der Hose.|There's something hard in my trousers.#Gib den Oberschenkelknochen zurück.|Give the thigh bone back.",
        "Schatz, der Ritter ist schon wieder an der Tür.|Darling, the knight's at the door again.#Nagel ihn fester an.|Nail him on tighter.",
        "Wo tut's denn weh?|Where does it hurt?#Zeig ich dir. Es liegt da drüben.|I'll show you. It's lying over there.",
        "Man kann einen Menschen dreimal falten.|You can fold a human three times.#Viermal, wenn er nicht hinsieht.|Four times if they aren't looking.",
        "Hast du den Heiler gesehen?|Have you seen the healer?#Teilweise.|Parts of him.",
        "Warum läufst du so breitbeinig?|Why are you walking bow-legged?#Der Paladin hatte Stacheln. Unten.|The paladin had spikes. Low ones.",
        "Mein Arzt sagt, ich soll weniger Rot essen.|My doctor says less red meat.#Dann iss die Blauen. Die sind nur erfroren.|Eat the blue ones, then. They're just frozen.",
        "Ist das Tee?|Is this tea?#Es war mal ein Barde.|It used to be a bard.",
        "Er hat um Gnade gefleht.|He begged for mercy.#Und wer ist Gnade?|And who is Mercy?",
        "Dein Atem riecht nach Friedhof.|Your breath smells of graveyard.#Das ist mein Mittagessen. Mit Frau und Kindern.|That's lunch. He had a big family.",
        "Was hängt da an deinem Gürtel?|What's that hanging from your belt?#Mein Ex. In Auszügen.|My ex. Excerpts.",
        "Ich kann mit der Zunge meine Nase berühren.|I can touch my nose with my tongue.#Mach sie erst wieder an.|Put it back on first.",
        "Er sagte, ich soll ihm ein Ohr leihen.|He told me to lend him an ear.#Du solltest eins von deinen nehmen!|You were meant to use one of yours!",
        "Meinst du, er spürt noch was?|Think he can still feel anything?#Frag ihn. Der Kopf ist im Eimer.|Ask him. The head's in the bucket.",
        "Ich hatte gestern drei in meinem Bett.|I had three in my bed last night.#Wanzen zählen nicht.|Bedbugs don't count.",
        "Der Paladin hat seine Hose verloren.|The paladin lost his trousers.#Kein Wunder. Er hat ja auch keine Beine mehr.|No wonder. He lost the legs too.",
        "Warum ist die Suppe so knusprig?|Why is the soup crunchy?#Kettenhemd. Lutschen, nicht kauen.|Chainmail. Suck, don't chew.",
        "Wer hat in den Burggraben gepinkelt?|Who peed in the moat?#Woher, glaubst du, kommt der Burggraben?|Where do you think the moat came from?",
        "Ich bin eigentlich ganz romantisch.|I'm quite romantic, really.#Du hast ihr eine Leber geschenkt.|You gave her a liver.",
        "Man soll mit Essen nicht spielen.|You shouldn't play with your food.#Dann soll es aufhören wegzulaufen.|Then it should stop running away.",
    )
    /** Eigene Töne einzelner Völker. */
    internal val FOLK = mapOf(
        Faction.BUND to l("Der Priester sagt, wir kommen in die Tiefe.|The priest says we'll go below.#Wir WOHNEN in der Tiefe.|We LIVE below."),
        Faction.ASCHE to l("Hast du Feuer?|Got a light?#Ich BIN Feuer. Halt still.|I AM a light. Hold still."),
        Faction.GRAB to l("Du warst auch mal hübscher.|You used to be prettier.#Da hatte ich noch Lippen.|I still had lips then."),
        Faction.MENSCHEN to l("Warum kämpfen wir gegen Menschen?|Why are we fighting humans?#Weil wir sie kennen.|Because we've met them."),
        Faction.NORDEN to l("In Walhall gibt's Met und Schlägereien.|Valhalla has mead and brawls.#Also wie Dienstag.|So, like Tuesday."),
        Faction.INDIEN to l("Der Tiger sieht dich hungrig an.|The tiger's looking at you hungrily.#Er sieht mich seit dem Frühstück an. Mein Arm IST das Frühstück.|Since breakfast. My arm WAS breakfast."),
        Faction.VIETNAM to l("Leise. Der Drache schläft.|Quiet. The dragon's asleep.#Dann nimm den Fuß aus seiner Nase.|Then take your foot out of its nose."),
        Faction.SLAWEN to l("Die Hütte hat Hühnerbeine.|The hut has chicken legs.#Iss nicht dein Haus.|Don't eat your house."),
        Faction.JAPAN to l("Der Regenschirm hat gezwinkert.|The umbrella winked.#Er mag dich. Lauf.|It likes you. Run."),
        Faction.MAERCHEN to l("Und wenn sie nicht gestorben sind?|And if they haven't died?#Dann hau noch mal drauf.|Then hit them again."),
        Faction.IRLAND to l("Am Ende des Regenbogens liegt Gold.|There's gold at the end of the rainbow.#Und drei, die es gesucht haben.|And three who went looking."),
        Faction.GNOME to l("Ist der Druck im Kessel normal?|Is that boiler pressure normal?#Welcher Kessel?|What boiler?"),
        Faction.DRACHEN to l("Ich hab einen Ritter zwischen den Zähnen.|I've got a knight between my teeth.#Nimm seine Lanze.|Use his lance."),
        Faction.TIERMENSCHEN to l("Riechst du an meinem Hintern?|Are you sniffing my bottom?#Ich wollte nur höflich sein.|I was just being polite."),
        Faction.GREMLINS to l("Eine Schraube ist übrig.|There's a screw left over.#Dann ist es fertig. LAUF!|Then it's finished. RUN!"),
        Faction.GARGOYLE to l("Eine Taube hat mich getroffen.|A pigeon got me.#Steht dir. Betont die Augen.|Suits you. Brings out your eyes."),
        Faction.GOLEMS to l("Ich. Habe. Gefühle.|I. Have. Feelings.#Das. Ist. Moos.|That. Is. Moss."),
        Faction.LIEBESWESEN to l("Er hat mir sein Herz geschenkt.|He gave me his heart.#Es tropft auf den Teppich.|It's dripping on the carpet."),
        Faction.LATEINAMERIKA to l("Dein Schädel ist wunderschön bemalt.|Your skull is beautifully painted.#Danke. Der alte war noch bewohnt.|Thanks. The old one was still occupied."),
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
    /** Letzte Worte eines Angreifers. */
    internal val LAST_WORDS = l(
        "Sagt meiner Frau … und meiner anderen Frau …|Tell my wife … and my other wife …", "Der Schatz liegt unter der … urgs.|The treasure is under the … urgh.", "War das mein Kopf?|Was that my head?", "Ich hatte Resturlaub!|I had holiday left!",
        "Oh. Innen bin ich ja hübsch.|Oh. I'm pretty on the inside.", "Hab ich gewonnen?|Did I win?", "Nicht … plündern … nicht die Unterhose!|Don't … loot … not the underpants!", "Es ist nur ein Kratz– ach so, alles.|Just a scratch– oh, all of it.",
        "Kann mich mal jemand zudecken?|Could someone cover me up?", "Ich seh ein Licht! Nein, Fackel. Im Auge.|I see a light! No, a torch. In my eye.", "Mein Bein ist schon mal vorgegangen.|My leg has gone on ahead.", "Mama hatte recht …|Mum was right …",
        "Ich hab doch bezahlt!|But I paid!", "Pfui. Ich schmecke nach Eisen.|Ugh. I taste of iron.",
    )
    /** Nachruf im Protokoll, hinter dem Namen des Gefallenen. */
    internal val OBITS = l(
        "acht Jahre Ausbildung, ein Arbeitstag.|eight years of training, one day at work.", "ruht hier. Und dort. Und ein bisschen an der Decke.|rests here. And there. And a little on the ceiling.",
        "wird vermisst, vor allem vom eigenen Unterleib.|is missed, chiefly by the lower half.", "hinterlässt zwei Stiefel, einer davon bewohnt.|leaves two boots, one of them occupied.",
        "starb, wie er lebte: zu laut.|died as they lived: too loudly.", "wollte sowieso abnehmen.|wanted to lose weight anyway.", "spendet Organe. Unfreiwillig, aber großzügig.|is an organ donor. Unwilling, but generous.",
        "Die Wichtel bitten darum, nächstes Mal am Stück zu sterben.|the imps ask that you die in one piece next time.", "schmeckt laut Grubba nach Huhn.|tastes of chicken, says Grubba.", "war zwei Tage vor der Pension.|was two days from retirement.",
    )
    /** Gebrüll der eigenen Leute im Kampf. */
    internal val CURSES = l(
        "Friss Stein, du Kerzenlutscher!|Eat stone, you candle licker!", "Deine Mutter putzt Rüstungen mit der Zunge!|Your mother cleans armour with her tongue!",
        "Ich trag dich als Hose!|I'll wear you as trousers!", "Verdammte Blechbüchse!|Damn tin can!", "Verreck leiser!|Die quieter!", "Scheiße, der blutet auf meine Stiefel!|Damn, he's bleeding on my boots!",
        "Halt still, du Arschgeige!|Hold still, you arse fiddle!", "Deine Knochen werden Löffel!|Your bones will be spoons!", "Komm her, Weihrauchfurz!|Come here, incense fart!", "Ich hab Schlimmeres im Bart!|I've had worse in my beard!",
        "Dich nehm ich zum Nachtisch!|You're dessert!", "Leck mich am Amboss!|Kiss my anvil!", "Einmal Held, gut durch!|One hero, well done!", "Du kämpfst wie ein Klosterfrühstück!|You fight like a monastery breakfast!", "Zieh den Bauch ein, ich ziele!|Suck it in, I'm aiming!",
        "Ich zieh dir die Haut ab und schick sie deiner Mutter!|I'll skin you and post it to your mother!",
        "Bück dich, die Axt ist schwer!|Bend down, this axe is heavy!",
        "Dein Darm hat die perfekte Länge für Weihnachten!|Your guts are just the right length for bunting!",
        "Ich scheiß auf deinen Schild! Moment. Jetzt!|I'll shit on your shield! Wait. Now!",
        "Ich brech dir Knochen, von denen du nichts weißt!|I'll break bones you've never heard of!",
        "Dein Gesicht passt auf meinen Türklopfer!|Your face would suit my door knocker!",
        "Heul lauter, ich hab Publikum!|Cry louder, I've got an audience!",
        "Aus dir mach ich zwei Knappen!|I'll make two squires out of you!",
        "Zieh die Rüstung aus, ich ess kein Blech!|Take the armour off, I don't eat tin!",
        "Halt das mal! War deine Hand!|Hold this! It was your hand!",
        "Du Beichtstuhlfurzer!|You confessional farter!",
        "Ich trink aus deinem Schädel! Mit Strohhalm!|I'll drink from your skull! With a straw!",
        "Friss meinen Hintern, Heiliger!|Kiss my arse, holy boy!",
    )
    /** Was die Lichtwacht zurückbrüllt. */
    internal val RETORTS = l(
        "Stirb, Höhlenschimmel!|Die, cave mould!", "Im Namen des Lichts: igitt!|In the name of the Light: ew!", "Wasch dich, Unhold!|Wash yourself, fiend!", "Dafür krieg ich zu wenig Sold!|They don't pay me enough!",
        "Das war mein guter Arm!|That was my good arm!", "Hier stinkt's nach Sünde und Socken!|It reeks of sin and socks!", "Ihr Mistviecher!|You filthy beasts!", "Mama!|Mummy!", "Verdammt, wo ist der Ausgang?|Damn, where's the exit?", "Ich sag das alles dem Bruder Aldric!|I'm telling Brother Aldric!",
        "Der hat mir in den Schritt gebissen!|It bit me in the crotch!",
        "Ist das MEIN Darm?|Is that MY intestine?",
        "Drei Jahre Akademie. Für DAS.|Three years at the academy. For THIS.",
        "Nicht ins Gesicht! Ich heirate Samstag!|Not the face! I'm getting married on Saturday!",
        "Verpiss dich, du Warze!|Piss off, you wart!",
        "Wer hat mich von unten angefasst?|Who touched me from below?",
        "Ich hab mir in die Beinschienen gemacht!|I've soiled my greaves!",
        "Gott, bist du hässlich! Und Gott weiß es!|God, you're ugly! And God knows it!",
        "Das da ist noch gut! Näht das wieder an!|That's still good! Sew it back on!",
        "Im Prospekt stand „leichte Höhlenwanderung“!|The leaflet said “gentle cave walk”!",
    )
    internal val DRUNK_TALK = l("Isch liebe eusch alle, hicks!|I love you all, hic!", "Warum gibt's zwei von dir?|Why are there two of you?", "Der Boden hat angefangen!|The floor started it!", "Halt die Wand, sie fällt!|Hold the wall, it's falling!",
        "Noch eins. Für den Eimer.|One more. For the bucket.", "Isch bin nüschtern. Gans doll.|I'm sober. Very mush.", "Wer hat meine Beine?|Who has my legs?")
    internal val JOY = l("Juhuu!|Woohoo!", "Meins! Meins!|Mine! Mine!", "Schaut mal, schaut mal!|Look, look!", "Beste Schicht seit Wochen!|Best shift in weeks!", "Ich könnt heulen vor Glück!|I could cry with joy!",
        "Er hat gequiekt! Habt ihr das gehört?|They squeaked! Did you hear that?",
        "Ich hab einen Kopf gewonnen!|I won a head!",
    )
    internal val GRIEF = l("Nein … nicht er.|No … not them.", "Wer kriegt jetzt sein Bett?|Who gets the bunk now?", "Er schuldet mir noch Gold!|They still owe me gold!", "Ich hasse Mittwoche.|I hate Wednesdays.",
        "Er hatte noch meinen Löffel. Im Bauch.|They still had my spoon. In their belly.",
        "Wenigstens riecht's jetzt besser.|At least it smells better now.",
        "Darf ich seine Zähne haben?|Can I have the teeth?",
    )
    internal val FEAR = l("Ich will zu Mama!|I want my mum!", "Das ist nicht mein Blut! Doch. Doch.|That's not my blood! Oh. It is.", "Rückzug! Nur ich!|Retreat! Just me!")
    internal val SWEET = l("Du riechst heute besonders modrig.|You smell extra musty today.", "Ich hab dir ein Ohr mitgebracht.|I brought you an ear.", "Psst. Nicht vor den Wichteln.|Shh. Not in front of the imps.", "Heute Nacht hinter der Pilzfarm?|Tonight, behind the mushroom farm?",
        "Dein Buckel glänzt so schön.|Your hump shines so nicely.",
        "Zieh den Helm aus. Langsam.|Take your helmet off. Slowly.",
        "Ich würde für dich töten. Hab ich schon. Dienstag.|I'd kill for you. I have. Tuesday.",
        "Bei dir wird mir warm. Oder du brennst.|You make me feel warm. Or you're on fire.",
    )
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
