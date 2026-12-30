package de.taymaerz.abyssal.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Nachtragende Helden: Wer in einer Welle eigentlich fällt, entkommt manchmal mit letzter Kraft. Er kommt
 * [Grudges.PAUSE] Wellen später zurück, stärker, mit Spitznamen und Groll. Gegen die Schadensart, die ihn fast
 * erledigt hat, hat er vorgesorgt; dafür fürchtet er eine andere.
 */
class Grudge(val type: HeroType, val first: String, val nick: String, var hardened: DamageType, var fears: DamageType, var rank: Int, var returns: Int, var victim: String? = null) {
    /** In dieser Welle angekündigt, aber noch nicht im Berg. */
    internal var coming = false
    val name: String get() = tr("$first „${bi(nick)}“", "$first “${bi(nick)}”")
    val bounty: Float get() = 30f + 30f * rank
}

object Grudges {
    const val MAX = 2
    const val PAUSE = 2
    /** So oft kann jemand entkommen; danach ist Schluss. */
    const val MAX_RANK = 3
    const val HARD = 0.6f
    const val FEAR = 1.6f
    fun hp(rank: Int) = 1f + 0.45f * rank
    fun attack(rank: Int) = 1f + 0.2f * rank

    internal val FIRST = listOf("Odo", "Hartmut", "Gisela", "Wolfram", "Edeltraud", "Kunibert", "Roswitha", "Ansgar", "Walburga", "Eberhard", "Kriemhild", "Dietmar", "Irmgard", "Gunther", "Notburga", "Volker")

    internal fun nicks(t: DamageType): List<String> = when (t) {
        DamageType.HIEB -> listOf("Halbohr|Half-Ear", "Zwölf Stiche|Twelve Stitches")
        DamageType.FEUER -> listOf("Brandblase|Blister", "Ohne Brauen|No-Brows")
        DamageType.DUNKEL -> listOf("Nachtlicht|Night-Light", "Nasses Laken|Wet Sheets")
        DamageType.STICH -> listOf("Nudelsieb|Colander", "Nadelkissen|Pincushion")
        DamageType.WUCHT -> listOf("Beule|Lump", "Flachgesicht|Flatface")
        DamageType.FROST -> listOf("Blauzeh|Bluetoe", "Rotzzapfen|Snoticle")
        DamageType.GIFT -> listOf("Grüngesicht|Greenface", "Der Eimer|The Bucket")
        DamageType.BLITZ -> listOf("Dauerwelle|The Perm", "Zuckauge|Twitch")
        DamageType.HEILIG -> listOf("Sonnenbrand|Sunburn", "Blinzler|Squint")
        DamageType.SCHALL -> listOf("Wie Bitte|Come Again", "Ohrpfeifen|Tinnitus")
    }

    internal val AWAY = listOf(
        "Ich lasse meinen Fuß hier. Den hole ich noch!|I'm leaving my foot here. I'll be back for it!",
        "Das ist kein Rückzug! Das ist Anlauf!|This is no retreat! This is a run-up!",
        "Merkt euch mein Gesicht! Den Rest davon!|Remember my face! What's left of it!",
        "Ich blute nicht. Ich markiere den Weg!|I'm not bleeding. I'm marking the way!",
        "Meine Mutter wird davon hören!|My mother will hear about this!",
    )
    internal val BACK = listOf(
        "Erinnert ihr euch? Nein? ICH SCHON!|Remember me? No? I DO!",
        "Ich habe eine Liste. Ihr steht alle drauf.|I have a list. You are all on it.",
        "Mein Fuß! Wo ist mein Fuß?|My foot! Where is my foot?",
        "Der Heiler sagt: nicht aufregen. ZU SPÄT!|The healer said: stay calm. TOO LATE!",
        "Ich habe drei Wochen durch ein Rohr gegessen!|I ate through a reed for three weeks!",
    )
}

/** Vor dem tödlichen Treffer gefragt: Entkommt [h]? Dann ist er weg, und der Bund hat jemanden, der nachtragend ist. */
internal fun Game.escapes(h: Hero, type: DamageType): Boolean {
    if (!waveActive || versus || inAfterlife || waveIndex < 1 || waveIndex + Grudges.PAUSE >= waveCount) return false
    if (h.npc || h.echo || h.boss || h.look != null || h.gear != null || h.band >= 0) return false
    val old = h.grudge
    if (old == null && grudges.size >= Grudges.MAX || old != null && old.rank >= Grudges.MAX_RANK) return false
    if (grudgeRng.nextFloat() >= (if (old != null) 0.4f else if (h.felled != null) 0.35f else 0.05f)) return false
    val fears = DamageType.entries.filter { it != type }.let { it[grudgeRng.nextInt(it.size)] }
    val g = old ?: Grudge(h.type, Grudges.FIRST.filter { n -> grudges.none { it.first == n } }.let { it[grudgeRng.nextInt(it.size)] },
        Grudges.nicks(type).let { it[grudgeRng.nextInt(it.size)] }, type, fears, 0, 0).also { grudges += it }
    g.rank++; g.hardened = type; g.fears = fears; g.returns = waveIndex + Grudges.PAUSE; g.coming = false
    h.felled?.let { g.victim = it }
    heroes.remove(h)
    lichtwacht.recordProgress(h.type, 1f)
    gold += 5f
    effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFFB8B0A8.toInt(), 0.8f, 1.2f)
    effects += Effect(EffectKind.TEXT, h.x, h.y - 1f, 0f, 0f, 0xFFFFB0A0.toInt(), 2.4f, 0f, tr("Entkommen!", "Escaped!"))
    val word = Grudges.AWAY.let { bi(it[grudgeRng.nextInt(it.size)]) }
    log(tr("${g.name} entkommt mit letzter Kraft.", "${g.name} escapes, barely."))
    cards.addLast(Card(tr("Entkommen: ${g.name}", "Escaped: ${g.name}"),
        tr("„$word“\n\n${h.type.label}, Groll-Stufe ${g.rank}. Kommt in Welle ${g.returns + 1} wieder: ${pct(Grudges.hp(g.rank))} mehr Leben, ${pct(Grudges.attack(g.rank))} mehr Schaden, gepanzert gegen ${g.hardened.label}. Schwäche: ${g.fears.label}. Kopfgeld: ${g.bounty.toInt()} Gold.",
            "“$word”\n\n${h.type.label}, grudge level ${g.rank}. Returns in wave ${g.returns + 1}: ${pct(Grudges.hp(g.rank))} more health, ${pct(Grudges.attack(g.rank))} more damage, armoured against ${g.hardened.label}. Weakness: ${g.fears.label}. Bounty: ${g.bounty.toInt()} gold."),
        CardKind.BAD, "💀"))
    return true
}

private fun pct(f: Float) = "${Math.round((f - 1f) * 100)} %"

/** Zu Beginn einer Welle: Wer ist wieder gesund genug, um wütend zu sein? */
internal fun Game.grudgesDue(): List<HeroType> = grudges.filter { it.returns <= waveIndex }.onEach { it.coming = true }.map { it.type }

/** Ein Wellenheld betritt den Berg: Ist er einer, der noch eine Rechnung offen hat? */
internal fun Game.settleGrudge(h: Hero) {
    val g = grudges.firstOrNull { it.coming && it.type == h.type } ?: return
    g.coming = false; h.grudge = g
    h.maxHp *= Grudges.hp(g.rank); h.hp = h.maxHp; h.atk *= Grudges.attack(g.rank)
    val word = g.victim?.takeIf { grudgeRng.nextBoolean() }?.let { tr("$it war nur der Anfang!", "$it was only the beginning!") } ?: Grudges.BACK.let { bi(it[grudgeRng.nextInt(it.size)]) }
    h.mind.say = word; h.mind.sayLeft = 5f
    log(tr("${g.name} ist zurück.", "${g.name} is back."))
    cards.addLast(Card(tr("${g.name} ist zurück!", "${g.name} is back!"),
        tr("„$word“\n\nGepanzert gegen ${g.hardened.label}, Schwäche: ${g.fears.label}. Kopfgeld: ${g.bounty.toInt()} Gold.", "“$word”\n\nArmoured against ${g.hardened.label}, weakness: ${g.fears.label}. Bounty: ${g.bounty.toInt()} gold."), CardKind.BAD, "⚔"))
}

/** Was der Groll aus einem Treffer macht. */
internal fun grudgeFactor(h: Hero, type: DamageType): Float = h.grudge?.let { if (type == it.hardened) Grudges.HARD else if (type == it.fears) Grudges.FEAR else 1f } ?: 1f

/** Endgültig: Die Rechnung ist beglichen. */
internal fun Game.grudgeEnds(h: Hero, source: Creature?) {
    val g = h.grudge ?: return
    grudges.remove(g); grudgesSettled++
    gold += g.bounty; essence += 5f * g.rank
    for (c in creatures) if (c.fighting) c.mind.cheer = (c.mind.cheer + 6f).coerceAtMost(100f)
    source?.let { gainXp(it, 30f * g.rank) }
    effects += Effect(EffectKind.TEXT, h.x, h.y - 1.6f, 0f, 0f, 0xFFFFD040.toInt(), 2.4f, 0f, tr("Rechnung beglichen!", "Debt settled!"))
    log(tr("${g.name} trägt niemandem mehr etwas nach.", "${g.name} no longer holds a grudge."))
    cards.addLast(Card(tr("Beglichen: ${g.name}", "Settled: ${g.name}"),
        tr("${source?.let { "${it.name} macht den Sack zu. " } ?: ""}+${g.bounty.toInt()} Gold, +${5 * g.rank} Essenz, und alle Kämpfer sind besser gelaunt. Den Fuß behalten wir.",
            "${source?.let { "${it.name} finishes the job. " } ?: ""}+${g.bounty.toInt()} gold, +${5 * g.rank} essence, and every fighter is in a better mood. We are keeping the foot."), CardKind.GOOD, "⚔"))
}

internal fun Game.grudgeJson() = JSONObject().put("done", grudgesSettled).put("list", JSONArray(grudges.map {
    JSONObject().put("t", it.type.name).put("n", it.first).put("k", it.nick).put("h", it.hardened.name).put("f", it.fears.name).put("r", it.rank).put("w", it.returns).put("v", it.victim ?: "")
}))

internal fun Game.readGrudges(o: JSONObject?) {
    grudges.clear(); if (o == null) return
    grudgesSettled = o.optInt("done").coerceAtLeast(0)
    val a = o.optJSONArray("list") ?: return
    for (i in 0 until minOf(a.length(), Grudges.MAX)) {
        val e = a.optJSONObject(i) ?: continue
        val t = HeroType.entries.firstOrNull { it.name == e.optString("t") } ?: continue
        val h = DamageType.entries.firstOrNull { it.name == e.optString("h") } ?: continue; val f = DamageType.entries.firstOrNull { it.name == e.optString("f") } ?: continue
        grudges += Grudge(t, e.optString("n").take(20), e.optString("k").take(60), h, f, e.optInt("r").coerceIn(1, Grudges.MAX_RANK), e.optInt("w"), e.optString("v").take(40).ifEmpty { null })
    }
}
