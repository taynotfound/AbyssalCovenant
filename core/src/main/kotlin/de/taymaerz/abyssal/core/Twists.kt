package de.taymaerz.abyssal.core

import kotlin.random.Random

/**
 * Besondere Wellen: In längeren Partien hat etwa jede vierte Welle einen eigenen Charakter. Welche, steht durch den
 * Startwert fest, wird am Morgen angekündigt und verlangt eine andere Antwort als „noch mehr Frontkämpfer“.
 */
enum class WaveTwist(
    private val labelRaw: String, private val storyRaw: String, private val hintRaw: String, val color: Int,
    val hp: Float = 1f, val speed: Float = 1f, val attack: Float = 1f, val bounty: Float = 1f,
    /** Dagegen haben sie vorgesorgt (halber Schaden), das andere trifft sie um die Hälfte härter. */
    val hard: DamageType? = null, val fear: DamageType? = null,
) {
    PROZESSION("Schildprozession|Shield Procession", "Sie singen. Alle neunzehn Strophen.|They are singing. All nineteen verses.",
        "Fast nur Schildritter, dafür langsam. Feuer und Dunkel brechen Rüstung.|Almost all shield knights, but slow. Fire and dark break armour.", 0xFFF0E0A0.toInt(), speed = 0.75f),
    EILMARSCH("Eilmarsch|Forced March", "Der Hauptmann hat den Herd angelassen.|The captain left the stove on.",
        "Sehr schnell, wenig Leben. Fallen und Netze halten sie auf.|Very fast, little health. Traps and snares hold them up.", 0xFFFFB050.toInt(), hp = 0.75f, speed = 1.4f),
    SCHUETZENFEST("Schützenfest|Archery Fair", "Wer trifft, bekommt eine Wurst. Du bist die Scheibe.|Whoever hits wins a sausage. You are the target.",
        "Fast nur Bogenschützen. Schnelle Nahkämpfer müssen an sie heran.|Almost all archers. Fast melee fighters must close in.", 0xFF70C060.toInt(), hp = 0.9f),
    PILGERZUG("Pilgerzug|Pilgrimage", "Man hat ihnen gesagt, hier gäbe es Heilwasser. Es sind viele.|They were told there is healing water here. There are many.",
        "Doppelt so viele, halb so zäh. Flächenschaden lohnt sich.|Twice as many, half as tough. Area damage pays off.", 0xFFD8B070.toInt(), hp = 0.5f, bounty = 0.6f),
    FACKELZUG("Fackelzug|Torchlight March", "Einer hat schon Ohrenbrand. Er lächelt.|One already has a burning ear. He is smiling.",
        "Feuer macht ihnen wenig, Frost viel aus.|Fire hardly bothers them, frost hurts them badly.", 0xFFFF7A30.toInt(), attack = 1.1f, hard = DamageType.FEUER, fear = DamageType.FROST),
    EISHEILIGE("Die Eisheiligen|The Ice Saints", "Sie baden im Januar. Freiwillig. Mit Gesang.|They bathe in January. By choice. With singing.",
        "Frost macht ihnen wenig, Feuer viel aus.|Frost hardly bothers them, fire hurts them badly.", 0xFF90D0F0.toInt(), attack = 1.1f, hard = DamageType.FROST, fear = DamageType.FEUER),
    AUSFLUG("Betriebsausflug|Office Outing", "Der Bus stand in der Sonne, das Fass im Bus.|The cart stood in the sun, the keg in the cart.",
        "Betrunken: Sie torkeln und schlagen daneben, aber hart. Doppelte Beute.|Drunk: they stagger and miss, but hit hard. Double loot.", 0xFFF080B0.toInt(), attack = 1.25f, bounty = 2f),
    GOLDTRANSPORT("Goldtransport|Gold Convoy", "Falsch abgebogen. Der Kutscher weint.|Wrong turn. The coachman is crying.",
        "Paladine als Geleitschutz, zäh. Jeder trägt dreifaches Kopfgeld.|Paladins as escort, tough. Everyone carries triple bounty.", 0xFFFFD040.toInt(), hp = 1.2f, bounty = 3f),
    BLUTSCHWUR("Blutschwur|Blood Oath", "Einer für alle. Der eine war Horst. Horst ist tot.|One for all. The one was Horst. Horst is dead.",
        "Mit jedem Gefallenen schlagen die übrigen 6 % härter zu. Heb dir die Paladine nicht bis zuletzt auf.|With each fallen the rest hit 6 % harder. Don't save the paladins for last.", 0xFFE04040.toInt(), hp = 0.95f),
    SIECHENZUG("Siechenzug|Plague Procession", "Einer niest. Alle schauen dich an.|One sneezes. Everyone looks at you.",
        "Schwach, aber wer fällt, platzt giftig: Halte Abstand, nimm Fernkämpfer. Gift schadet ihnen kaum.|Weak, but the fallen burst with poison: keep your distance, use ranged fighters. Poison hardly hurts them.", 0xFF9AC040.toInt(), hp = 0.75f, hard = DamageType.GIFT, fear = DamageType.HEILIG);

    val label: String get() = bi(labelRaw)
    val story: String get() = bi(storyRaw)
    val hint: String get() = bi(hintRaw)

    /** Wer in dieser Welle mitläuft. Bruder Aldric bleibt immer er selbst. */
    internal fun compose(wave: List<HeroType>): List<HeroType> = when (this) {
        PROZESSION -> wave.map { if (it == HeroType.KNAPPE || it == HeroType.BOGEN) HeroType.SCHILDRITTER else it }.let { w -> w.take((w.size * 0.85f).toInt().coerceAtLeast(2)) }
        SCHUETZENFEST -> wave.map { if (it == HeroType.KNAPPE || it == HeroType.SCHILDRITTER) HeroType.BOGEN else it }
        PILGERZUG -> wave + wave.map { if (it == HeroType.PALADIN) HeroType.SCHILDRITTER else it }
        GOLDTRANSPORT -> listOf(HeroType.PALADIN) + wave
        else -> wave
    }

    companion object {
        /** Zuschlag auf die Beute einer besonderen Welle. */
        const val PRIZE = 40f

        /** Die besondere Welle Nummer [i] (ab 0), sonst null. Die ersten drei, die Bosswellen und die klassische Partie bleiben, wie sie sind. */
        fun at(i: Int, length: GameLength, seed: Long): WaveTwist? {
            if (length == GameLength.KLASSISCH || i < 3 || i >= length.waves - 1 || Waves.isBossWave(i, length.waves)) return null
            val block = (i - 3) / 4
            if ((i - 3) % 4 != Random(seed xor (block * 7919L + 0x7015L)).nextInt(3)) return null
            // Erst kommt jede Sorte einmal dran, dann von vorn in neuer Reihenfolge.
            return entries.shuffled(Random(seed xor (block / entries.size * 104729L + 0x5EEDL)))[block % entries.size]
        }
    }
}

/** Die Eigenart der Welle [i] dieser Partie, sonst null. */
fun Game.twistAt(i: Int = waveIndex): WaveTwist? = if (inAfterlife || versus) null else WaveTwist.at(i, length, layoutSeed)

/** Ein Held betritt den Berg und bekommt mit, was heute gespielt wird. */
internal fun Game.applyTwist(h: Hero) {
    val t = twistAt() ?: return
    if (h.boss) return
    h.twist = t; h.maxHp *= t.hp; h.hp = h.maxHp; h.atk *= t.attack
    if (t == WaveTwist.AUSFLUG) h.mind.drunk = 90f
}

internal fun twistFactor(h: Hero, type: DamageType): Float = h.twist?.let { if (type == it.hard) 0.5f else if (type == it.fear) 1.5f else 1f } ?: 1f

/** Was beim Fall eines Helden der besonderen Welle geschieht. */
internal fun Game.twistFall(h: Hero) {
    when (h.twist) {
        WaveTwist.BLUTSCHWUR -> for (o in heroes) if (o !== h && o.twist == h.twist) { o.atk = (o.atk * 1.06f).coerceAtMost(2.5f) }
        WaveTwist.SIECHENZUG -> {
            effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFF9AC040.toInt(), 0.7f, 1.5f)
            for (c in creatures.toList()) if (c.available && dist(c.x, c.y, h.x, h.y) < 1.5f) damageCreature(c, 7f, DamageType.GIFT, null)
        }
        else -> {}
    }
}

/** Am Morgen: Die Späher haben gesehen, wer da kommt. */
internal fun Game.announceTwist() {
    val t = (if (waveIndex < waveCount) twistAt() else null) ?: return
    log(tr("Späher melden für Welle ${waveIndex + 1}: ${t.label}.", "Scouts report for wave ${waveIndex + 1}: ${t.label}."))
    cards.addLast(Card(tr("Heute: ${t.label}", "Today: ${t.label}"), "${t.story}\n\n${t.hint}" + tr("\n\nSieg über Welle ${waveIndex + 1}: +${WaveTwist.PRIZE.toInt()} Gold extra.", "\n\nBeating wave ${waveIndex + 1}: +${WaveTwist.PRIZE.toInt()} gold extra."), CardKind.INFO, "🚩"))
}
