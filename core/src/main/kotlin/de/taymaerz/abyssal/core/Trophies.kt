package de.taymaerz.abyssal.core

import org.json.JSONObject

/**
 * Andenken an besondere Gegner: Köpfe der Hauptleute und Fundstücke aus besonderen Wellen. Eins gibt es je
 * abgewehrter Welle, gezählt je Partie ([MatchStats.trophies]) und je Profil ([PlayerProfile.trophies]).
 */
enum class Trophy(private val labelRaw: String, private val storyRaw: String, val chief: Chief? = null, val twist: WaveTwist? = null) {
    KOPF_OBERIN("Kopf der Mutter Oberin|Mother Superior's Head", "Schaut immer noch enttäuscht.|Still looks disappointed.", Chief.OBERIN),
    KOPF_KANONIKUS("Kopf des Kanonikus|The Canon's Head", "Riecht nach Pulver. Bitte nicht neben die Fackel.|Smells of powder. Please keep away from the torch.", Chief.KANONIKUS),
    KOPF_HENKER("Kopf des Henkers|The Hangman's Head", "Er hätte die Schnittkante gelobt.|He would have praised the clean cut.", Chief.HENKER),
    KOPF_GLOECKNER("Kopf des Glöckners|The Bell-Ringer's Head", "Wer dagegenklopft, hört ein leises Dong.|Knock on it and you hear a faint dong.", Chief.GLOECKNER),
    KOPF_MINNE("Kopf des Minnesängers|The Minstrel's Head", "Summt nachts. Niemand weiß, wie.|Hums at night. Nobody knows how.", Chief.MINNESAENGER),
    KOPF_ALDRIC("Kopf von Bruder Aldric|Brother Aldric's Head", "Die Krone war geliehen.|The crown was borrowed."),
    SCHILDPOLITUR("Dose Schildpolitur|Tin of Shield Polish", "Halb leer. Jemand hat daran geleckt.|Half empty. Somebody licked it.", twist = WaveTwist.PROZESSION),
    LINKER_STIEFEL("Linker Stiefel|Left Boot", "Der rechte ist weitergerannt.|The right one kept running.", twist = WaveTwist.EILMARSCH),
    ZIELSCHEIBE("Zielscheibe|Target Board", "Alle Löcher sind daneben.|Every hole is beside it.", twist = WaveTwist.SCHUETZENFEST),
    WASSERFLASCHE("Flasche Heilwasser|Bottle of Healing Water", "Es war kein Wasser.|It was not water.", twist = WaveTwist.PILGERZUG),
    ANGEKOKELTES_OHR("Angekokeltes Ohr|Singed Ear", "Knusprig. Grubba hat probiert.|Crispy. Grubba had a taste.", twist = WaveTwist.FACKELZUG),
    BADEHOSE("Gefrorene Badehose|Frozen Bathing Trunks", "Steht von allein.|Stands up by itself.", twist = WaveTwist.EISHEILIGE),
    FASSHAHN("Zapfhahn|Beer Tap", "Tropft noch. Darunter steht eine Schlange.|Still dripping. There is a queue under it.", twist = WaveTwist.AUSFLUG),
    KUTSCHERHUT("Hut des Kutschers|The Coachman's Hat", "Innen ein Zettel: „Zweite links!“|A note inside: “Second left!”", twist = WaveTwist.GOLDTRANSPORT),
    HORST("Horst|Horst", "Einer für alle. Ein Zeh ist von ihm übrig.|One for all. One toe of him is left.", twist = WaveTwist.BLUTSCHWUR),
    TASCHENTUCH("Benutztes Taschentuch|Used Handkerchief", "Bewegt sich.|It moves.", twist = WaveTwist.SIECHENZUG);

    val label: String get() = bi(labelRaw)
    val story: String get() = bi(storyRaw)
    val head: Boolean get() = twist == null
    /** Woher es kommt, für leere Plätze. */
    val source: String get() = twist?.label ?: chief?.label ?: HeroType.ALDRIC.label
}

/** Was die eben abgewehrte Welle [i] hinterlässt. */
internal fun Game.collectTrophy(i: Int = waveIndex) {
    if (inAfterlife || versus) return
    val boss = Waves.isBossWave(i, waveCount); val b = chiefAt(i); val t = twistAt(i)
    val won = Trophy.entries.firstOrNull { if (boss) it.head && it.chief == b else t != null && it.twist == t } ?: return
    stats.trophies[won] = (stats.trophies[won] ?: 0) + 1
    log(tr("Für die Trophäenkammer: ${won.label}.", "For the trophy room: ${won.label}."))
}

internal fun trophyJson(m: Map<Trophy, Int>) = JSONObject().apply { for ((t, n) in m) put(t.name, n) }
internal fun readTrophies(o: JSONObject?, into: MutableMap<Trophy, Int>) {
    into.clear(); o ?: return
    for (t in Trophy.entries) o.optInt(t.name).let { if (it > 0) into[t] = it }
}
