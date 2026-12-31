package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min

/** Was ein Zauber tut. HURT…TIPSY treffen Helden im Umkreis, HEAL…WARD eigene Kreaturen, der Rest wirkt auf Bauten, Vorrat und Truppe. */
enum class SpellAct(internal val textRaw: String) {
    HURT("§ §t-Schaden|§ §t damage"), EXECUTE("tötet, wer unter § % Leben hat|kills anyone below § % health"), DRAIN("raubt § Leben und heilt damit deine Kreaturen|steals § health and heals your creatures with it"),
    BURN("verbrennt § s|burns for § s"), POISON("vergiftet § s|poisons for § s"), SLOW("bremst § s|slows for § s"), STUN("betäubt § s|stuns for § s"),
    CONFUSE("verwirrt § s|confuses for § s"), BLIND("blendet § s|blinds for § s"), NOHEAL("sperrt Heilung § s|blocks healing for § s"),
    HEX("verwandelt § s lang in Hühner|turns into chickens for § s"), TIPSY("macht § s betrunken|makes drunk for § s"),
    HEAL("heilt Kreaturen um §|heals creatures by §"), FRENZY("Blutrausch für Kreaturen, § s|creatures go berserk for § s"), WARD("Kreaturen nehmen § s lang 40 % weniger Schaden|creatures take 40 % less damage for § s"),
    REPAIR("bessert Bauten um § aus|repairs structures by §"), GOLD("+§ Gold je getroffenem Helden|+§ gold per hero hit"),
    SUMMON("ruft § Kämpfer bis zum Ende der Welle|summons § fighters until the wave ends");
    val onHeroes: Boolean get() = this <= TIPSY || this == GOLD
    val onCreatures: Boolean get() = this in HEAL..WARD
}

class SpellPart(val act: SpellAct, val n: Float, val type: DamageType? = null)

private fun hurt(n: Int, t: DamageType) = SpellPart(SpellAct.HURT, n.toFloat(), t)
private fun does(a: SpellAct, n: Number) = SpellPart(a, n.toFloat())
private const val W1 = 18; private const val W2 = 28; private const val W3 = 42

/**
 * Das Zauberbuch: zwölf Zauber für alle und drei für jedes Volk. [circle] 1 ist sofort da, 2 braucht Nebelkunde, 3 den Wurzelbund.
 * Wer einen fremden Herzstein zerstört, bekommt die drei Zauber seines Volks sofort (siehe [Game.spellSpoils]).
 */
enum class Spell(
    private val labelRaw: String, val faction: Faction?, val circle: Int, val radius: Float, private val sayingRaw: String, vararg val parts: SpellPart,
) {
    FUNKENSTURM("Funkensturm|Spark Storm", null, 1, 2f, "Riecht nach verbranntem Bart.|Smells of burnt beard.", hurt(35, DamageType.FEUER)),
    SCHATTENSCHLEIER("Schattenschleier|Shadow Veil", null, 2, 2.5f, "Wer hat das Licht ausgemacht?|Who turned off the light?", does(SpellAct.BLIND, 4)),
    WURZELSEGEN("Wurzelsegen|Root Blessing", null, 3, 3f, "Mutter Wurzel küsst jedes Wehwehchen.|Mother Root kisses every booboo.", does(SpellAct.HEAL, 40)),
    EISHAUCH("Eishauch|Ice Breath", null, 1, 2.2f, "Bitte Schal mitbringen.|Please bring a scarf.", hurt(18, DamageType.FROST), does(SpellAct.SLOW, 5)),
    MAGIERFAUST("Magierfaust|Mage's Fist", null, 1, 1.2f, "Studiert, promoviert, zugeschlagen.|Studied, graduated, punched.", hurt(48, DamageType.WUCHT)),
    BLITZGEWITTER("Blitzgewitter|Thunderstorm", null, 2, 2.4f, "Unterirdisch! Niemand weiß, wie.|Underground! Nobody knows how.", hurt(45, DamageType.BLITZ)),
    STEINHAGEL("Steinhagel|Hail of Stones", null, 2, 2.6f, "Die Decke war ohnehin fällig.|The ceiling was due anyway.", hurt(38, DamageType.WUCHT), does(SpellAct.STUN, 1)),
    PESTWOLKE("Pestwolke|Plague Cloud", null, 2, 2.8f, "Grünlich. Warm. Anhänglich.|Greenish. Warm. Clingy.", hurt(20, DamageType.GIFT), does(SpellAct.POISON, 8), does(SpellAct.NOHEAL, 6)),
    HEXENBANN("Hexenbann|Witch's Hex", null, 3, 1.8f, "Gack.|Cluck.", does(SpellAct.HEX, 5)),
    RUNENSCHILD("Runenschild|Rune Shield", null, 2, 2.8f, "Hält besser als jedes Versprechen.|Holds better than any promise.", does(SpellAct.WARD, 10)),
    FLICKWERK("Flickwerk|Patchwork", null, 2, 3f, "Mit Spucke und Zuversicht.|With spit and confidence.", does(SpellAct.REPAIR, 120)),
    WELTENBRAND("Weltenbrand|World Fire", null, 3, 3.4f, "Danach muss gelüftet werden.|You will need to air the place after.", hurt(65, DamageType.FEUER), does(SpellAct.BURN, 6)),

    SPORENRAUSCH("Sporenrausch|Spore Rush", Faction.BUND, 1, 2.4f, "Tief einatmen. Tiefer.|Breathe in deep. Deeper.", hurt(12, DamageType.GIFT), does(SpellAct.CONFUSE, 4)),
    GOBLINFLUT("Goblinflut|Goblin Flood", Faction.BUND, 2, 1.8f, "Einer gerufen, alle da.|Called one, got the lot.", does(SpellAct.SUMMON, 3)),
    PILZREIGEN("Pilzreigen|Mushroom Ring", Faction.BUND, 3, 3.2f, "Tanzt, ihr Schwammerl!|Dance, you fungi!", does(SpellAct.HEAL, 45), does(SpellAct.FRENZY, 8)),
    ASCHEREGEN("Ascheregen|Ash Rain", Faction.ASCHE, 1, 2.6f, "Kein Schnee. Nicht essen.|Not snow. Do not eat.", hurt(16, DamageType.FEUER), does(SpellAct.BLIND, 2.5)),
    FEUERSAEULE("Feuersäule|Pillar of Fire", Faction.ASCHE, 2, 1.3f, "Gut durch, bitte.|Well done, please.", hurt(75, DamageType.FEUER)),
    PHOENIXBRUT("Phönixbrut|Phoenix Brood", Faction.ASCHE, 3, 3f, "Stirb. Steh auf. Brenne.|Die. Rise. Burn.", hurt(45, DamageType.FEUER), does(SpellAct.BURN, 5), does(SpellAct.HEAL, 35)),
    TOTENSTILLE("Totenstille|Dead Silence", Faction.GRAB, 1, 2.4f, "Pssst.|Shhh.", does(SpellAct.NOHEAL, 8), does(SpellAct.SLOW, 5)),
    KNOCHENDORNEN("Knochendornen|Bone Thorns", Faction.GRAB, 2, 2f, "Der Boden hat Zähne bekommen.|The floor grew teeth.", hurt(55, DamageType.STICH)),
    LETZTERATEM("Letzter Atem|Last Breath", Faction.GRAB, 3, 2.6f, "Er war sowieso schon ausgeliehen.|It was only borrowed anyway.", hurt(40, DamageType.DUNKEL), does(SpellAct.EXECUTE, 30)),
    KNOCHENPFEIL("Knochenpfeil|Bone Arrow", Faction.UNTOTE, 1, 1.2f, "Handgeschnitzt. Aus einer Hand.|Hand-carved. From a hand.", hurt(50, DamageType.STICH)),
    TOTENERWECKUNG("Totenerweckung|Raise the Dead", Faction.UNTOTE, 2, 1.8f, "Aufstehen! Die Ewigkeit kann warten.|Get up! Eternity can wait.", does(SpellAct.SUMMON, 3)),
    SEELENERNTE("Seelenernte|Soul Harvest", Faction.UNTOTE, 3, 3f, "Reif sind sie, wenn sie schreien.|They are ripe when they scream.", does(SpellAct.DRAIN, 55)),
    SCHWEFELKUSS("Schwefelkuss|Sulfur Kiss", Faction.DAEMONEN, 1, 1.8f, "Mit Zunge. Mit gespaltener.|With tongue. A forked one.", hurt(25, DamageType.FEUER), does(SpellAct.BURN, 4)),
    HOELLENPAKT("Höllenpakt|Infernal Pact", Faction.DAEMONEN, 2, 2.6f, "Das Kleingedruckte schreit.|The small print is screaming.", does(SpellAct.FRENZY, 12)),
    HARMAGEDDON("Harmageddon|Armageddon", Faction.DAEMONEN, 3, 3.6f, "Ups.|Oops.", hurt(80, DamageType.FEUER), does(SpellAct.STUN, 1)),
    WAAAGH("Waaagh!|Waaagh!", Faction.ORKS, 1, 3f, "WAAAGH! (Übersetzung: Guten Morgen.)|WAAAGH! (Translation: good morning.)", does(SpellAct.FRENZY, 7)),
    BLUTGIER("Blutgier|Bloodlust", Faction.ORKS, 2, 2.6f, "Erst hauen, dann weiterhauen.|First hit, then keep hitting.", does(SpellAct.DRAIN, 30), does(SpellAct.FRENZY, 5)),
    ERDSPALTER("Erdspalter|Earth Splitter", Faction.ORKS, 3, 2.8f, "Der Schamane hat zu fest aufgestampft.|The shaman stomped too hard.", hurt(70, DamageType.WUCHT), does(SpellAct.STUN, 1.5)),
    SEGNUNG("Segnung|Blessing", Faction.MENSCHEN, 1, 2.6f, "Bitte knien. Bitte spenden.|Please kneel. Please donate.", does(SpellAct.HEAL, 25), does(SpellAct.WARD, 4)),
    GOETTLICHERZORN("Göttlicher Zorn|Divine Wrath", Faction.MENSCHEN, 2, 1.6f, "Er sieht alles. Vor allem dich.|He sees everything. Mostly you.", hurt(68, DamageType.HEILIG)),
    KREUZZUG("Kreuzzug|Crusade", Faction.MENSCHEN, 3, 2.8f, "Falsche Richtung, richtiger Eifer.|Wrong way, right zeal.", does(SpellAct.SUMMON, 3), does(SpellAct.WARD, 8)),
    STERNENREGEN("Sternenregen|Star Rain", Faction.ELFEN, 1, 2.4f, "Wünsch dir was. Zu spät.|Make a wish. Too late.", hurt(30, DamageType.HEILIG)),
    DORNENRANKEN("Dornenranken|Thorn Vines", Faction.ELFEN, 2, 2.4f, "Die Rosen haben Hunger.|The roses are hungry.", hurt(28, DamageType.STICH), does(SpellAct.STUN, 2)),
    WEISEDERAHNEN("Weise der Ahnen|Song of the Ancestors", Faction.ELFEN, 3, 3.4f, "Neunzig Strophen. Keine Pause.|Ninety verses. No break.", does(SpellAct.HEAL, 60), does(SpellAct.WARD, 6)),
    FROSTBISS("Frostbiss|Frostbite", Faction.NORDEN, 1, 2f, "Zehen zählen: neun. Acht.|Count your toes: nine. Eight.", hurt(28, DamageType.FROST), does(SpellAct.SLOW, 4)),
    THORSHAMMER("Donnerhammer|Thunder Hammer", Faction.NORDEN, 2, 1.8f, "Kommt zurück. Meistens.|Comes back. Mostly.", hurt(58, DamageType.BLITZ), does(SpellAct.STUN, 1)),
    FIMBULWINTER("Fimbulwinter|Fimbulwinter", Faction.NORDEN, 3, 3.6f, "Drei Jahre Winter in drei Sekunden.|Three years of winter in three seconds.", hurt(50, DamageType.FROST), does(SpellAct.SLOW, 8), does(SpellAct.STUN, 1)),
    KOBRAKUSS("Kobrakuss|Cobra Kiss", Faction.INDIEN, 1, 1.8f, "Sie meint es nur zärtlich.|She only means it tenderly.", hurt(18, DamageType.GIFT), does(SpellAct.POISON, 7)),
    LOTUSBLUETE("Lotusblüte|Lotus Bloom", Faction.INDIEN, 2, 3f, "Einatmen. Ausatmen. Zuschlagen.|Inhale. Exhale. Strike.", does(SpellAct.HEAL, 45)),
    TANZDERZERSTOERUNG("Tanz der Zerstörung|Dance of Destruction", Faction.INDIEN, 3, 3f, "Vier Arme, kein Takt, viel Wirkung.|Four arms, no rhythm, much effect.", hurt(72, DamageType.HIEB), does(SpellAct.CONFUSE, 3)),
    MONDLICHT("Mondlicht|Moonlight", Faction.VIETNAM, 1, 2.6f, "Der Hase im Mond schaut zu.|The rabbit in the moon is watching.", does(SpellAct.HEAL, 18), does(SpellAct.BLIND, 2)),
    MONSUN("Monsun|Monsoon", Faction.VIETNAM, 2, 3.2f, "Schuhe aus, Schirm auf.|Shoes off, umbrella up.", hurt(30, DamageType.BLITZ), does(SpellAct.SLOW, 7)),
    DRACHENPERLE("Drachenperle|Dragon Pearl", Faction.VIETNAM, 3, 2.6f, "Bitte nicht verschlucken.|Please do not swallow.", hurt(62, DamageType.FEUER), does(SpellAct.HEAL, 45)),
    IRRWALD("Irrwald|Maze Wood", Faction.SLAWEN, 1, 2.6f, "Der dritte Baum links ist derselbe.|The third tree on the left is the same one.", does(SpellAct.CONFUSE, 6)),
    BABAJAGASFLUCH("Fluch der Waldhexe|Curse of the Wood Witch", Faction.SLAWEN, 2, 1.8f, "Ihr Haus hat Beine, du bald Federn.|Her house has legs, you soon feathers.", does(SpellAct.HEX, 4), does(SpellAct.NOHEAL, 4)),
    SUMPFGRAB("Sumpfgrab|Bog Grave", Faction.SLAWEN, 3, 2.8f, "Blubb.|Glub.", hurt(45, DamageType.DUNKEL), does(SpellAct.SLOW, 8), does(SpellAct.EXECUTE, 25)),
    KIRSCHKLINGEN("Kirschklingen|Blossom Blades", Faction.JAPAN, 1, 2f, "Schön. Scharf. Siebzehn Silben.|Fair. Sharp. Seventeen syllables.", hurt(34, DamageType.HIEB)),
    NEBELSCHRITT("Nebelschritt|Mist Step", Faction.JAPAN, 2, 2.8f, "Hier. Da. Hinter dir.|Here. There. Behind you.", does(SpellAct.BLIND, 4), does(SpellAct.WARD, 7)),
    TAUSENDSCHNITTE("Tausend Schnitte|Thousand Cuts", Faction.JAPAN, 3, 1.8f, "Er merkt es erst beim Verbeugen.|They only notice when they bow.", hurt(95, DamageType.HIEB)),
    FROSCHKUSS("Hühnerkuss|Hen's Kiss", Faction.MAERCHEN, 1, 1.4f, "Falsches Märchen, gleiche Wirkung.|Wrong tale, same effect.", does(SpellAct.HEX, 4)),
    DORNROESCHEN("Dornröschenschlaf|Briar Sleep", Faction.MAERCHEN, 2, 2.6f, "Nur noch hundert Jahre.|Just a hundred more years.", does(SpellAct.STUN, 4)),
    ZUCKERGUSS("Zuckerguss|Icing Flood", Faction.MAERCHEN, 3, 3.2f, "Karies ist auch eine Waffe.|Tooth decay is a weapon too.", hurt(40, DamageType.GIFT), does(SpellAct.SLOW, 8), does(SpellAct.HEAL, 40)),
    KOBOLDGOLD("Koboldgold|Leprechaun Gold", Faction.IRLAND, 1, 2.2f, "Morgen ist es Laub. Heute nicht.|Tomorrow it is leaves. Not today.", hurt(20, DamageType.HIEB), does(SpellAct.GOLD, 4)),
    BANSHEESCHREI("Bansheeschrei|Banshee Scream", Faction.IRLAND, 2, 2.6f, "Hohes C. Sehr hohes C.|High C. Very high C.", hurt(42, DamageType.SCHALL), does(SpellAct.CONFUSE, 2)),
    REGENBOGENENDE("Regenbogenende|Rainbow's End", Faction.IRLAND, 3, 3f, "Der Topf war schwerer als gedacht.|The pot was heavier than expected.", hurt(60, DamageType.HEILIG), does(SpellAct.GOLD, 8)),
    FLUESTERN("Flüstern|Whispers", Faction.LOVECRAFT, 1, 2.4f, "Es kennt deinen Namen. Und deine Schuhgröße.|It knows your name. And your shoe size.", hurt(15, DamageType.DUNKEL), does(SpellAct.CONFUSE, 4)),
    TENTAKELGRIFF("Tentakelgriff|Tentacle Grip", Faction.LOVECRAFT, 2, 2f, "Zu viele Arme für eine Umarmung.|Too many arms for one hug.", hurt(38, DamageType.WUCHT), does(SpellAct.STUN, 2.5)),
    STERNEKALTWERDEN("Die Sterne stehen falsch|The Stars Are Wrong", Faction.LOVECRAFT, 3, 3.6f, "Nicht hinsehen. Du hast hingesehen.|Do not look. You looked.", hurt(55, DamageType.DUNKEL), does(SpellAct.CONFUSE, 5), does(SpellAct.NOHEAL, 8)),
    KNALLFROSCH("Knallfrosch|Firecracker", Faction.GNOME, 1, 1.6f, "Zündschnur: optional.|Fuse: optional.", hurt(40, DamageType.WUCHT)),
    REPARATURKIT("Reparaturkasten|Repair Kit", Faction.GNOME, 2, 3.2f, "Drei Schrauben übrig. Passt.|Three screws left over. Fine.", does(SpellAct.REPAIR, 160), does(SpellAct.WARD, 6)),
    ZEITBOMBE("Zeitbombe|Time Bomb", Faction.GNOME, 3, 2.8f, "Sie geht vor.|It runs fast.", hurt(85, DamageType.WUCHT)),
    STEINHERZ("Steinhaut|Stoneskin", Faction.ZWERGE, 1, 2.4f, "Der Bart bleibt weich.|The beard stays soft.", does(SpellAct.WARD, 8)),
    ZUNFTSTOLZ("Zunftstolz|Guild Pride", Faction.ZWERGE, 2, 3f, "Pfusch wird persönlich genommen.|Shoddy work is taken personally.", does(SpellAct.REPAIR, 140), does(SpellAct.FRENZY, 6)),
    BERGSTURZ("Bergsturz|Landslide", Faction.ZWERGE, 3, 3.2f, "Stützbalken? Welche Stützbalken?|Support beams? What support beams?", hurt(75, DamageType.WUCHT), does(SpellAct.SLOW, 4)),
    FEUERATEM("Feueratem|Fire Breath", Faction.DRACHEN, 1, 2f, "Zu viel Chili im Ritter.|Too much chilli in the knight.", hurt(30, DamageType.FEUER), does(SpellAct.BURN, 3)),
    HORTGIER("Hortgier|Hoard Greed", Faction.DRACHEN, 2, 2.4f, "Meins. Deins auch.|Mine. Yours too.", hurt(38, DamageType.FEUER), does(SpellAct.GOLD, 6)),
    DRACHENSTURM("Drachensturm|Dragonstorm", Faction.DRACHEN, 3, 3.6f, "Schatten von oben, Ende unten.|Shadow above, ending below.", hurt(75, DamageType.FEUER), does(SpellAct.BLIND, 2)),
    RUDELJAGD("Rudeljagd|Pack Hunt", Faction.TIERMENSCHEN, 1, 2.8f, "Wer läuft, ist Beute.|Whoever runs is prey.", does(SpellAct.FRENZY, 6), does(SpellAct.SLOW, 2)),
    HEULEN("Mondgeheul|Moon Howl", Faction.TIERMENSCHEN, 2, 1.8f, "Einer fängt an, alle müssen.|One starts, all must.", does(SpellAct.SUMMON, 3)),
    WILDEJAGD("Wilde Jagd|Wild Hunt", Faction.TIERMENSCHEN, 3, 3f, "Lauf. Bitte. Es macht mehr Spaß.|Run. Please. It is more fun.", hurt(55, DamageType.HIEB), does(SpellAct.FRENZY, 9)),
    KURZSCHLUSS("Kurzschluss|Short Circuit", Faction.GREMLINS, 1, 2f, "Das rote Kabel. Nein, das andere.|The red wire. No, the other one.", hurt(32, DamageType.BLITZ)),
    SABOTAGE("Sabotage|Sabotage", Faction.GREMLINS, 2, 2.6f, "Wer hat die Schrauben gelockert? Hihi.|Who loosened the screws? Hehe.", hurt(25, DamageType.WUCHT), does(SpellAct.STUN, 2)),
    ALLESAUSSCHALTER("Alles-aus-Schalter|Everything-Off Switch", Faction.GREMLINS, 3, 3.4f, "Nicht drücken. Nicht dr—|Do not press. Do not pr—", hurt(50, DamageType.BLITZ), does(SpellAct.STUN, 2.5)),
    REGENWACHT("Regenwacht|Rain Watch", Faction.GARGOYLE, 1, 2.6f, "Seit 1412 auf demselben Sims.|On the same ledge since 1412.", does(SpellAct.WARD, 6), does(SpellAct.HEAL, 12)),
    VERSTEINERN("Versteinern|Petrify", Faction.GARGOYLE, 2, 2f, "Endlich Gesellschaft.|Company at last.", does(SpellAct.STUN, 4.5)),
    SPRENGENDERSTEIN("Berstender Stein|Bursting Stone", Faction.GARGOYLE, 3, 2.8f, "Statuen altern schlecht.|Statues age badly.", hurt(60, DamageType.WUCHT), does(SpellAct.STUN, 1), does(SpellAct.REPAIR, 80)),
    LEHMFLUT("Lehmflut|Clay Flood", Faction.GOLEMS, 1, 2.6f, "Die Stiefel bleiben hier.|The boots stay here.", hurt(12, DamageType.WUCHT), does(SpellAct.SLOW, 7)),
    WORTDESLEBENS("Wort des Lebens|Word of Life", Faction.GOLEMS, 2, 1.8f, "Ein Wort, drei Golems, kein Danke.|One word, three golems, no thanks.", does(SpellAct.SUMMON, 3)),
    UNZERBRECHLICH("Unzerbrechlich|Unbreakable", Faction.GOLEMS, 3, 3.4f, "Der Befehl lautet: nein.|The order is: no.", does(SpellAct.WARD, 14), does(SpellAct.REPAIR, 160)),
    EIERHAGEL("Eierhagel|Egg Hail", Faction.HUEHNER, 1, 2.4f, "Roh. Mit Schwung.|Raw. With momentum.", hurt(24, DamageType.WUCHT), does(SpellAct.BLIND, 1.5)),
    HACKORDNUNG("Hackordnung|Pecking Order", Faction.HUEHNER, 2, 2.4f, "Oben: wir. Unten: ihr.|Top: us. Bottom: you.", hurt(44, DamageType.STICH), does(SpellAct.CONFUSE, 2)),
    GROSSESGACKERN("Das große Gackern|The Great Clucking", Faction.HUEHNER, 3, 3f, "Willkommen in der Familie.|Welcome to the family.", does(SpellAct.HEX, 6), does(SpellAct.FRENZY, 6)),
    KLECKSEREI("Kleckserei|Splattering", Faction.TAUBEN, 1, 2.8f, "Das bringt Glück. Uns.|That brings luck. To us.", hurt(10, DamageType.GIFT), does(SpellAct.BLIND, 3.5)),
    KRUEMELSPUR("Krümelspur|Crumb Trail", Faction.TAUBEN, 2, 1.8f, "Ein Krümel. Tausend Tauben.|One crumb. A thousand pigeons.", does(SpellAct.SUMMON, 3), does(SpellAct.HEAL, 15)),
    SCHWARMSTURM("Schwarmsturm|Swarm Storm", Faction.TAUBEN, 3, 3.6f, "Gurr. GURR. GURRRR.|Coo. COO. COOOO.", hurt(58, DamageType.STICH), does(SpellAct.BLIND, 4)),
    SIRENENLIED("Sirenenlied|Siren Song", Faction.LIEBESWESEN, 1, 2.6f, "Komm näher. Nein, ohne Schild.|Come closer. No, without the shield.", does(SpellAct.CONFUSE, 5)),
    WEINRAUSCH("Weinrausch|Wine Frenzy", Faction.LIEBESWESEN, 2, 2.8f, "Der Jahrgang ist schuld.|Blame the vintage.", does(SpellAct.TIPSY, 14)),
    HERZENSBRECHER("Herzensbrecher|Heartbreaker", Faction.LIEBESWESEN, 3, 2.4f, "Es liegt nicht an dir. Doch.|It's not you. It is.", does(SpellAct.DRAIN, 60), does(SpellAct.NOHEAL, 6)),
    JAGUARSPRUNG("Jaguarsprung|Jaguar Leap", Faction.LATEINAMERIKA, 1, 1.4f, "Die Katze war schon im Baum.|The cat was already in the tree.", hurt(46, DamageType.HIEB)),
    BLUTZEHNT("Blutzehnt|Blood Tribute", Faction.LATEINAMERIKA, 2, 2.4f, "Zehn Prozent. Von allem.|Ten percent. Of everything.", does(SpellAct.DRAIN, 42)),
    SONNENOPFER("Sonnenopfer|Sun Sacrifice", Faction.LATEINAMERIKA, 3, 3f, "Sie geht wieder auf. Bitte sehr.|It rises again. You're welcome.", hurt(70, DamageType.HEILIG), does(SpellAct.FRENZY, 6)),
    FREIBIER("Freibier|Free Beer", Faction.BAYERN, 1, 2.6f, "Zwei Wörter, drei Heere am Boden.|Two words, three armies on the floor.", does(SpellAct.TIPSY, 9)),
    WATSCHN("Watschn|Big Slap", Faction.BAYERN, 2, 1.5f, "Klatscht wie beim Schuhplattler.|Smacks like a thigh-slapping dance.", hurt(62, DamageType.WUCHT), does(SpellAct.STUN, 1.5)),
    BLASKAPELLE("Blaskapelle|Brass Band", Faction.BAYERN, 3, 3.2f, "Sechs Tuben, null Gnade.|Six tubas, zero mercy.", hurt(48, DamageType.SCHALL), does(SpellAct.FRENZY, 9)),
    STOECKCHEN("Stöckchen!|Fetch!", Faction.PFOTENREICH, 1, 2.6f, "Und hol's! Braver Paladin.|Go get it! Good paladin.", does(SpellAct.CONFUSE, 3), does(SpellAct.SLOW, 3)),
    KATZENWAESCHE("Katzenwäsche|Cat Lick", Faction.PFOTENREICH, 2, 2.8f, "Rau, nass, wirksam.|Rough, wet, effective.", does(SpellAct.HEAL, 40), does(SpellAct.WARD, 4)),
    ALLESTREICHELN("Bauch kraulen|Belly Rub", Faction.PFOTENREICH, 3, 2.6f, "Eine Falle. Es ist immer eine Falle.|A trap. It is always a trap.", does(SpellAct.STUN, 2), hurt(70, DamageType.HIEB)),
    HEUSCHRECKEN("Heuschreckenplage|Locust Plague", Faction.AEGYPTEN, 1, 2.6f, "Nummer acht von zehn. Bitte warten.|Number eight of ten. Please hold.", hurt(24, DamageType.STICH), does(SpellAct.POISON, 5)),
    EINBALSAMIEREN("Einbalsamieren|Embalming", Faction.AEGYPTEN, 2, 2.8f, "Hält frisch. Seit viertausend Jahren.|Keeps fresh. For four thousand years.", does(SpellAct.HEAL, 40), does(SpellAct.WARD, 4)),
    FORMULAR("Formular 27 B|Form 27 B", Faction.AEGYPTEN, 3, 2.8f, "Ihr Tod wird bearbeitet.|Your death is being processed.", does(SpellAct.STUN, 2.5), hurt(60, DamageType.DUNKEL)),
    GROSSE_AUGEN("Große Augen|Big Eyes", Faction.PFUETZLINGE, 1, 2.6f, "Wer könnte da zuschlagen? Eben.|Who could strike that? Exactly.", does(SpellAct.CONFUSE, 3), does(SpellAct.SLOW, 3)),
    ARSCHBOMBE("Arschbombe|Cannonball", Faction.PFUETZLINGE, 2, 2.6f, "Vom Beckenrand springen verboten.|No jumping from the poolside.", hurt(56, DamageType.FROST), does(SpellAct.SLOW, 4)),
    MAMA("MAMA!|MUM!", Faction.PFUETZLINGE, 3, 3f, "Der Boden bebt. Sie trägt den Hausschuh.|The ground shakes. She has the slipper.", hurt(76, DamageType.WUCHT), does(SpellAct.FRENZY, 8));

    val label: String get() = bi(labelRaw)
    /** Der Spruch dazu – reine Zierde. */
    val saying: String get() = bi(sayingRaw)
    val school: String get() = faction?.label ?: tr("Für alle", "For everyone")
    val essence: Int get() = when (this) { FUNKENSTURM, WURZELSEGEN -> 20; SCHATTENSCHLEIER -> 15; else -> when (circle) { 1 -> W1; 2 -> W2; else -> W3 } }
    val requires: Tech? get() = when (circle) { 1 -> null; 2 -> Tech.NEBELKUNDE; else -> Tech.WURZELBUND }
    val calls: Boolean get() = parts.any { it.act == SpellAct.SUMMON }

    /** Wirkung in Worten, mit der Wucht [might] (Meisterschaft) und dem Wachstum [growth] (Wellen). */
    fun info(might: Float, growth: Float = 1f): String = parts.joinToString(" · ") { p ->
        val n = p.power(might, growth)
        val s = if (n % 1f == 0f) n.toInt().toString() else "%.1f".format(n).let { if (Lang.english) it.replace(',', '.') else it.replace('.', ',') }
        bi(p.act.textRaw).replace("§t", p.type?.label ?: "").replace("§", s)
    }.replaceFirstChar { it.uppercase() }
    val info: String get() = info(1f)

    /** Leitbild des Zaubers: die erste Wirkung, bei Schaden nach Schadensart. Bilder heißen „s_<Leitbild>“. */
    val motif: String get() = parts[0].let { if (it.act == SpellAct.HURT) it.type!!.name else it.act.name }.lowercase()
    val color: Int get() = parts[0].type?.color?.takeIf { it != 0xFFFFFFFF.toInt() } ?: when (parts[0].act) {
        SpellAct.HEAL, SpellAct.POISON -> 0xFF60D060; SpellAct.DRAIN, SpellAct.EXECUTE, SpellAct.FRENZY -> 0xFFE04030; SpellAct.WARD, SpellAct.REPAIR -> 0xFF70A8E8
        SpellAct.SUMMON, SpellAct.BLIND, SpellAct.NOHEAL -> 0xFF9A5AD0; SpellAct.HEX, SpellAct.TIPSY, SpellAct.GOLD -> 0xFFFFC040
        else -> 0xFFD8C4FF
    }.toInt()

    companion object {
        /** So viele Plätze hat die Zauberleiste. */
        const val SLOTS = 5
        /** Meisterschaft: ab so vielen Würfen Stufe 2 und 3, je Stufe +20 %. */
        val MASTERY = intArrayOf(5, 15)
        const val MASTERY_STEP = 0.2f
        /** So viele herbeigezauberte Kämpfer stehen höchstens gleichzeitig. */
        const val CALLED_MAX = 9
        fun of(f: Faction?): List<Spell> = entries.filter { it.faction == f }
        fun byName(n: String): Spell? = entries.firstOrNull { it.name == n }
    }
}

/** Zähler wie „ruft 3 Kämpfer“ und Schwellen wachsen nicht mit der Meisterschaft. */
private fun SpellPart.power(might: Float, growth: Float): Float = when (act) {
    SpellAct.SUMMON, SpellAct.EXECUTE -> n
    // Wie Fallen und Türme: Helden und Einheiten haben von Welle zu Welle mehr Leben, Dauern bleiben gleich.
    SpellAct.HURT, SpellAct.DRAIN, SpellAct.HEAL, SpellAct.REPAIR -> Math.round(n * might * growth * 10f) / 10f
    else -> Math.round(n * might * 10f) / 10f
}
/** Wirkung in Worten, wie sie jetzt gerade wäre: mit Meisterschaft und Wellen. */
fun Game.spellInfo(s: Spell): String = s.info(spellMight(s), craftGrowth)

/** Zauber, die im Buch stehen: für alle, das eigene Volk, übernommene Völker und die Beute zerstörter Herzsteine. */
fun Game.spellbook(): List<Spell> = Spell.entries.filter { it.faction == null || it.faction in ownedFactions() || it.faction in spellSpoils }

/** Warum ein Zauber gerade nicht geht; null = bereit. Beutezauber brauchen keine Forschung. */
fun Game.spellBlock(s: Spell): String? = when {
    s !in spellbook() -> tr("Diesen Zauber kennt dein Bund nicht.", "Your covenant does not know this spell.")
    s.requires != null && !has(s.requires!!) && (s.faction == null || s.faction !in spellSpoils) -> tr("Braucht Forschung: ${s.requires!!.label}.", "Needs research: ${s.requires!!.label}.")
    else -> null
}

/** Meisterschaft 1–3, nach Würfen. */
fun Game.spellLevel(s: Spell): Int = 1 + Spell.MASTERY.count { (spellCasts[s] ?: 0) >= it }
fun Game.spellMight(s: Spell): Float = 1f + (spellLevel(s) - 1) * Spell.MASTERY_STEP

/** Die fünf Zauber der Leiste. Wer nichts gewählt hat, bekommt die Grundzauber und die des eigenen Volks, Verfügbares zuerst. */
fun Game.spellSlots(): List<Spell> {
    val book = spellbook()
    val std = listOf(Spell.FUNKENSTURM, Spell.SCHATTENSCHLEIER, Spell.WURZELSEGEN) + Spell.of(faction) + book
    return (quickSpells.filter { it in book } + std.sortedBy { spellBlock(it) != null }).distinct().take(Spell.SLOTS)
}

/** Legt [s] auf den vordersten Platz der Leiste. */
fun Game.pinSpell(s: Spell) {
    val now = spellSlots().filter { it != s }
    quickSpells.clear(); quickSpells += (listOf(s) + now).take(Spell.SLOTS)
}

fun Game.castSpell(x: Float, y: Float, spell: Spell): String? = dealing(Dealer.ZAUBER) { castNow(x, y, spell) }

private fun Game.castNow(x: Float, y: Float, spell: Spell): String? {
    if (x >= 0f && y >= 0f) locked(x.toInt(), y.toInt())?.let { return it }
    spellBlock(spell)?.let { return it }
    if (spell.calls) {
        if (!waveActive) return tr("Beschwören geht nur während einer Welle.", "Summoning only works during a wave.")
        if (!walkable(x.toInt(), y.toInt())) return tr("Dort ist kein Platz zum Stehen.", "There is no room to stand there.")
        if (creatures.count { it.called } >= Spell.CALLED_MAX) return tr("Mehr Beschworene gehorchen dir nicht.", "No more summoned fighters will obey you.")
    }
    if (essence < spell.essence) return tr("Nicht genug Essenz.", "Not enough essence.")
    essence -= spell.essence
    stats.spellEvents++
    val might = spellMight(spell); val level = spellLevel(spell)
    spellCasts[spell] = (spellCasts[spell] ?: 0) + 1
    effects += Effect(EffectKind.SPELL, x, y, x, y, spell.color, 0.8f, spell.radius)
    effects += Effect(EffectKind.MOTIF, x, y, 0f, 0f, spell.color, 1.1f, spell.radius, spell.motif)
    val foes = heroes.filter { dist(it.x, it.y, x, y) <= spell.radius }
    val own = creatures.filter { it.fighting && dist(it.x, it.y, x, y) <= spell.radius }
    // Schaden zuletzt: Betäubung, Gold und Hühnerfluch sollen auch zählen, wenn der Treffer tötet.
    for (p in spell.parts.sortedBy { it.act == SpellAct.HURT || it.act == SpellAct.DRAIN }.sortedBy { it.act == SpellAct.EXECUTE }) {
        val n = p.power(might, craftGrowth)
        when (p.act) {
            SpellAct.HURT -> for (h in foes) if (h in heroes) hurtHero(h, n, p.type!!)
            SpellAct.EXECUTE -> for (h in foes) if (h in heroes && !h.boss && h.hp < h.maxHp * n / 100f) hurtHero(h, h.maxHp * 9f, DamageType.DUNKEL)
            SpellAct.DRAIN -> {
                var taken = 0f
                for (h in foes) if (h in heroes) { val had = h.hp; hurtHero(h, n, DamageType.DUNKEL); taken += (had - max(0f, h.hp)).coerceAtLeast(0f) }
                val hungry = creatures.filter { it.fighting && it.hp < it.maxHp && dist(it.x, it.y, x, y) <= spell.radius + 2f }
                for (c in hungry) c.hp = min(c.maxHp, c.hp + taken / hungry.size)
            }
            SpellAct.BURN -> for (h in foes) { h.burn = max(h.burn, n); h.burnTick = 0f }
            SpellAct.POISON -> for (h in foes) h.poison = max(h.poison, n)
            SpellAct.SLOW -> for (h in foes) h.slow = max(h.slow, n)
            SpellAct.STUN -> for (h in foes) h.stun = max(h.stun, if (h.boss) n * 0.4f else n)
            SpellAct.CONFUSE -> for (h in foes) if (!h.boss) { h.confused = max(h.confused, n); h.wanderTarget = -1 }
            SpellAct.BLIND -> for (h in foes) h.blind = max(h.blind, if (h.boss) n * 0.4f else n)
            SpellAct.NOHEAL -> for (h in foes) h.healBlock = max(h.healBlock, n)
            SpellAct.HEX -> for (h in foes) if (!h.boss && h.gear == null) { h.hexed = max(h.hexed, n); h.mind.feel(Emote.ANGST, listOf("Gack?!|Cluck?!", "Wo sind meine Hände?!|Where are my hands?!", "Gack … ich meine: Hilfe!|Cluck … I mean: help!").random(moodRng), 2.5f) }
            SpellAct.TIPSY -> for (h in foes) if (!h.boss && h.gear == null) { h.mind.drunk = max(h.mind.drunk, n); h.mind.feel(Emote.RAUSCH, null) }
            SpellAct.HEAL -> for (c in own) c.hp = min(c.maxHp, c.hp + n)
            SpellAct.FRENZY -> for (c in own) c.frenzy = max(c.frenzy, n)
            SpellAct.WARD -> for (c in own) c.ward = max(c.ward, n)
            SpellAct.REPAIR -> for (i in building.indices) if ((building[i] >= 0 || room[i] >= 0) && structureHp[i] > 0f && dist(i % W + 0.5f, i / W + 0.5f, x, y) <= spell.radius)
                structureHp[i] = min(max(structureHp[i], structureMax(i)), structureHp[i] + n)
            SpellAct.GOLD -> gold += n * foes.size
            SpellAct.SUMMON -> {
                val body = rosterOf(spell.faction ?: faction).let { r -> r.firstOrNull { it.tier == 1 } ?: r.first() }
                repeat(min(n.toInt(), Spell.CALLED_MAX - creatures.count { it.called })) { k ->
                    val c = spawnCreature(body)
                    c.allied = true; c.called = true
                    val tx = x + (k - 1) * 0.5f
                    c.x = if (walkable(tx.toInt(), y.toInt())) tx else x; c.y = y; c.path = emptyList()
                }
            }
        }
    }
    if (spellLevel(spell) > level) {
        levelEvents++
        cards.addLast(Card(tr("Meisterschaft: ${spell.label} ${"I".repeat(spellLevel(spell))}", "Mastery: ${spell.label} ${"I".repeat(spellLevel(spell))}"),
            tr("Übung macht den Hexer: ${spellInfo(spell)}.", "Practice makes the warlock: ${spellInfo(spell)}."), CardKind.GOOD, "✦"))
    }
    return null
}

/** Du hast einen Herzstein zerschlagen: Seine Zauber sind dein, und die Lichtwacht schickt fortan die dreifache Welle. */
internal fun Game.shatterHeart(f: Faction) {
    val fresh = f != faction && spellSpoils.add(f)
    val first = heartsBroken++ == 0
    val spells = Spell.of(f).joinToString(", ") { it.label }
    cards.addLast(Card(tr("Der Preis des Herzsteins", "The Price of the Heartstone"),
        (if (fresh) tr("Im Splitter glimmt fremdes Wissen. Drei neue Zauber stehen in deinem Buch: $spells.", "Foreign knowledge glows in the shard. Three new spells are in your book: $spells.")
        else tr("Den Splitter kennst du schon: Seine Zauber stehen längst in deinem Buch.", "You know this shard already: its spells have long been in your book.")) +
            (if (first) tr("\n\nDie Oberwelt hat den Knall gehört. Ab jetzt schickt die Lichtwacht **dreimal so viele Helden** gegen dich.", "\n\nThe surface heard the crack. From now on the Lightwatch sends **three times as many heroes** against you.") else ""), CardKind.MAJOR, "💎"))
}

/** Wie viel mehr Helden jede Welle bringt: dreimal so viele, sobald du einen Herzstein zerstört hast. */
val Game.waveFactor: Int get() = if (heartsBroken > 0) 3 else 1

/** Vervielfacht eine Welle; Bruder Aldric bleibt ein Einzelstück. */
internal fun Game.swell(wave: List<HeroType>): List<HeroType> =
    if (waveFactor == 1) wave else wave.flatMap { t -> List(if (t == HeroType.ALDRIC) 1 else waveFactor) { t } }
