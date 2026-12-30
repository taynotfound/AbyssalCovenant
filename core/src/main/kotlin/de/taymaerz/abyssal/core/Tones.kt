package de.taymaerz.abyssal.core

import kotlin.math.max

/**
 * Die Tonlage eines Volks: was Angreifer bei seinem Anblick fühlen. Jede folgt einer Regel aus docs/stil.md und
 * wirkt je Angreifer nur einmal, kurz und nie auf Bosse, Belagerungsgerät oder die Truppen anderer Spieler.
 */
enum class Tone(private val labelRaw: String, private val infoRaw: String, internal val emote: Emote, internal val lines: List<String>) {
    /** Große Augen, runder Kopf, tollpatschig: Beschützen wollen – und zerquetschen wollen. */
    NIEDLICH("Niedlich|Cute", "Angreifer vergessen beim ersten Anblick 1,5 Sekunden lang, warum sie hier sind.|At first sight attackers forget for 1.5 seconds why they came.", Emote.LIEBE, listOf(
        "Ohhh, es hat ja HÄNDCHEN!|Awww, it has little HANDS!", "Ich muss es zerquetschen. Vor Liebe.|I must squash it. With love.",
        "Darf ich das behalten?|Can I keep it?", "Es hat geniest! Habt ihr das gesehen?|It sneezed! Did you see that?",
        "Keiner tut dem was! … Aua!|Nobody hurts it! … Ouch!", "Wer hat dir denn den Speer gegeben?|Now who gave you that spear?")),
    /** Absicht und Wehrlosigkeit: Grausam ist, wer sich Zeit lässt. Gezeigt wird es an den Zeugen. */
    GRAUSAM("Grausam|Cruel", "Fällt ein Angreifer, werden Zeugen in der Nähe 2 Sekunden langsamer.|When an attacker falls, witnesses nearby are slowed for 2 seconds.", Emote.ANGST, listOf(
        "Die haben dabei GELACHT.|They were LAUGHING.", "Er hat doch schon aufgegeben!|But they had already given up!",
        "Warum so langsam? WARUM SO LANGSAM?|Why so slowly? WHY SO SLOWLY?", "Das Ohr hat er aufgehoben. Für später.|It kept the ear. For later.",
        "Sagt daheim, es ging schnell. Lügt.|Tell the family it was quick. Lie.", "Sie zählen laut mit.|They are counting out loud.")),
    /** Lovecraft: Das Unbekannte wird nie beschrieben, nur das Versagen der Worte. */
    KOSMISCH("Kosmisch|Cosmic", "Angreifer verlieren beim ersten Anblick 1,5 Sekunden lang die Richtung.|At first sight attackers lose their bearings for 1.5 seconds.", Emote.ANGST, listOf(
        "Die Ecke hat zu viele Innenseiten.|That corner has too many insides.", "Es sieht uns nicht an. Wir sind ihm egal.|It isn't looking at us. We don't matter.",
        "Der Gang war vorhin kürzer. Und oben.|The corridor was shorter before. And above us.", "Fragt mich nicht, welche Farbe das war.|Don't ask me what colour that was.",
        "Mein Schatten ist schon weitergegangen.|My shadow has already gone ahead.", "Ich habe es verstanden. Ganz kurz. Bitte nicht noch mal.|I understood it. Briefly. Please, never again.")),
    /** King: Das Grauen wohnt im Vertrauten und wartet, bis einer allein ist. */
    VERTRAUT("Unheimlich vertraut|Uncannily Familiar", "Wer ohne Kameraden in der Nähe ist, geht 3 Sekunden langsamer.|Anyone without a comrade nearby walks slower for 3 seconds.", Emote.ANGST, listOf(
        "Hier riecht's nach Omas Küche. Oma ist tot.|It smells of Grandma's kitchen. Grandma is dead.", "Jemand hat unten meinen Namen gerufen. Mit Mamas Stimme.|Someone called my name down there. In Mum's voice.",
        "Das ist meine alte Schaukel. Sie schwingt.|That's my old swing. It's swinging.", "Leute? … Leute?|Guys? … Guys?",
        "Der Schrank war eben noch zu.|That cupboard was closed a moment ago.", "Der Tisch ist gedeckt. Für mich.|The table is set. For me.")),
    /** Ungewissheit, Blick, Selbstsicherheit, Witz: Anziehend ist, wer etwas offen lässt. */
    ANZIEHEND("Betörend|Alluring", "Jeder zweite Angreifer grübelt beim ersten Anblick 2 Sekunden lang, ob er gemeint war.|At first sight every other attacker wonders for 2 seconds whether that look was meant for them.", Emote.LIEBE, listOf(
        "Hat die mich angelächelt? Oder den Kerl hinter mir?|Was that smile for me? Or the one behind me?", "Sitzt mein Helm gerade?|Is my helmet on straight?",
        "Ich, äh. Schwert. Hallo.|I, uh. Sword. Hello.", "Noch ein Blick, und ich kündige.|One more look and I quit.",
        "Sie hat gezwinkert. Oder Staub im Auge.|That was a wink. Or dust.", "Ich komme nur wegen des Herzsteins. Wirklich.|I'm only here for the Heartstone. Really."));

    val label: String get() = bi(labelRaw)
    val info: String get() = bi(infoRaw)

    companion object {
        const val SIGHT = 2.5f
        const val WITNESS = 4f
        const val ALONE = 5f
    }
}

/** Jedes Volk hat genau eine Tonlage. */
val Faction.tone: Tone get() = when (this) {
    Faction.PFUETZLINGE, Faction.HUEHNER, Faction.TAUBEN, Faction.PFOTENREICH, Faction.GNOME, Faction.IRLAND -> Tone.NIEDLICH
    Faction.BUND, Faction.ASCHE, Faction.DAEMONEN, Faction.ORKS, Faction.NORDEN, Faction.ZWERGE, Faction.DRACHEN, Faction.TIERMENSCHEN, Faction.GREMLINS -> Tone.GRAUSAM
    Faction.LOVECRAFT, Faction.GRAB, Faction.GOLEMS, Faction.AEGYPTEN, Faction.LATEINAMERIKA -> Tone.KOSMISCH
    Faction.UNTOTE, Faction.MENSCHEN, Faction.SLAWEN, Faction.JAPAN, Faction.MAERCHEN, Faction.GARGOYLE, Faction.BAYERN -> Tone.VERTRAUT
    Faction.LIEBESWESEN, Faction.ELFEN, Faction.INDIEN, Faction.VIETNAM -> Tone.ANZIEHEND
}

/** Bosse, Geräte und die Truppen von Mitspielern und Nachbarn lassen sich nicht beeindrucken. */
private fun Hero.impressed(): Boolean = !boss && gear == null && look == null && !npc && !mind.moved

/** Der erste Anblick: höchstens ein Angreifer je Aufruf, jeder nur einmal. */
internal fun Game.updateTone() {
    if (faction.tone == Tone.GRAUSAM) return
    for (h in heroes) {
        if (!h.impressed()) continue
        if (creatures.none { it.fighting && !it.allied && dist(it.x, it.y, h.x, h.y) <= Tone.SIGHT }) continue
        if (faction.tone == Tone.VERTRAUT && heroes.any { it !== h && dist(it.x, it.y, h.x, h.y) <= Tone.ALONE }) continue
        h.mind.moved = true
        when (faction.tone) {
            Tone.NIEDLICH -> h.stun = max(h.stun, 1.5f)
            Tone.KOSMISCH -> { h.confused = max(h.confused, 1.5f); h.wanderTarget = -1 }
            Tone.VERTRAUT -> h.slow = max(h.slow, 3f)
            Tone.ANZIEHEND -> if (moodRng.nextBoolean()) h.stun = max(h.stun, 2f) else continue
            Tone.GRAUSAM -> {}
        }
        h.mind.feel(faction.tone.emote, faction.tone.lines.random(moodRng), 3f)
        return
    }
}

/** Grausame Völker: Wer den Tod eines Kameraden mit ansieht, dem werden die Beine schwer. Einer spricht es aus. */
internal fun Game.witnessDeath(fallen: Hero) {
    if (faction.tone != Tone.GRAUSAM) return
    val seen = heroes.filter { it !== fallen && it.impressed() && dist(it.x, it.y, fallen.x, fallen.y) <= Tone.WITNESS }
    for (h in seen) { h.mind.moved = true; h.slow = max(h.slow, 2f); h.mind.feel(Tone.GRAUSAM.emote) }
    seen.firstOrNull()?.mind?.feel(Tone.GRAUSAM.emote, Tone.GRAUSAM.lines.random(moodRng), 3f)
}
