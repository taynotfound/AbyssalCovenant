package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.random.Random

/** Zwei Leute der Lichtwacht mit eigenem Handwerk: der Sprengmeister und die Bannerträgerin. */
object Specialists {
    /** So viel schneller bricht der Sprengmeister Mauern und Räume auf. */
    const val BLAST_SIEGE = 2f
    const val BLAST_RADIUS = 1.8f
    /** Schaden des Fasses an Helden (wächst mit den Wellen) und an deinen Truppen. */
    const val BLAST_FOE = 45f
    const val BLAST_OWN = 18f

    const val BANNER_RADIUS = 3f
    const val BANNER_MIGHT = 1.25f
    const val BANNER_PACE = 1.1f
    /** So lange stockt der Trupp, wenn das Banner fällt. */
    const val BANNER_SHOCK = 1.5f
}

/** Tauscht in einer gewürfelten Welle einzelne Leute gegen Fachleute; die Kopfzahl bleibt. */
internal fun enlist(wave: MutableList<HeroType>, progress: Float, r: Random) {
    fun swap(to: HeroType, chance: Float, vararg from: HeroType) {
        if (r.nextFloat() >= chance) return
        repeat(1 + wave.size / 14) { val i = wave.indexOfFirst { it in from }; if (i >= 0 && wave.size >= 4) wave[i] = to }
    }
    if (progress >= 0.12f) swap(HeroType.SPRENGMEISTER, 0.4f, HeroType.KNAPPE, HeroType.SCHILDRITTER)
    if (progress >= 0.25f) swap(HeroType.BANNER, 0.45f, HeroType.KNAPPE, HeroType.BOGEN, HeroType.SCHILDRITTER)
}

/** Steht [h] im Umkreis eines Banners? Die Trägerin selbst zählt nicht, betäubt oder verwirrt wirkt es nicht. */
internal fun Game.underBanner(h: Hero, banners: List<Hero> = heroes.filter { it.type == HeroType.BANNER }): Boolean =
    banners.any { it !== h && it.npc == h.npc && it.hp > 0f && it.stun <= 0f && it.confused <= 0f && dist(it.x, it.y, h.x, h.y) <= Specialists.BANNER_RADIUS }

/** Der Sprengmeister nimmt eine Ladung aus der Falle, ohne dass sie ihm etwas tut. */
internal fun Game.disarm(h: Hero, i: Int) {
    trapUses[i]--
    if (trapUses[i] <= 0) mapVersion++
    effects += Effect(EffectKind.TEXT, h.x, h.y - 0.9f, 0f, 0f, 0xFFFFC070.toInt(), 1.2f, 0f, tr("Entschärft!", "Disarmed!"))
}

/** Was beim Fall eines Fachmanns geschieht. [type]: woran er starb. */
internal fun Game.specialistFalls(h: Hero, type: DamageType) {
    when (h.type) {
        HeroType.SPRENGMEISTER -> {
            if (type != DamageType.FEUER && type != DamageType.BLITZ && h.burn <= 0f) return
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, 0xFFFF8030.toInt(), 0.9f, Specialists.BLAST_RADIUS)
            effects += Effect(EffectKind.IMPACT, h.x, h.y, 0f, 0f, 0xFFFFD060.toInt(), 0.7f, Specialists.BLAST_RADIUS)
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.2f, 0f, 0f, 0xFFFFB347.toInt(), 1.6f, 0f, tr("Das Fass!", "The keg!"))
            // Er selbst ist schon aus der Liste: Zwei Fässer nebeneinander zünden sich gegenseitig, aber jedes nur einmal.
            for (o in heroes.toList()) if (o in heroes && dist(o.x, o.y, h.x, h.y) <= Specialists.BLAST_RADIUS) hurtHero(o, Specialists.BLAST_FOE * craftGrowth, DamageType.FEUER)
            for (c in creatures.toList()) if (c.available && dist(c.x, c.y, h.x, h.y) <= Specialists.BLAST_RADIUS) damageCreature(c, Specialists.BLAST_OWN, DamageType.FEUER, null)
        }
        HeroType.BANNER -> {
            var shaken = 0
            for (o in heroes) if (!o.boss && o.npc == h.npc && dist(o.x, o.y, h.x, h.y) <= Specialists.BANNER_RADIUS) { o.stun = max(o.stun, Specialists.BANNER_SHOCK); shaken++ }
            if (shaken > 0) effects += Effect(EffectKind.TEXT, h.x, h.y - 1.2f, 0f, 0f, 0xFFFFE080.toInt(), 1.6f, 0f, tr("Das Banner ist gefallen!", "The banner has fallen!"))
        }
        else -> {}
    }
}

/** Kommt ein Fachmann in dieser Partie zum ersten Mal, stellt ihn eine Karte vor. */
internal fun Game.introduceSpecialists() {
    val today = waves.getOrNull(waveIndex) ?: return
    fun fresh(t: HeroType) = t in today && waves.take(waveIndex).none { t in it }
    if (fresh(HeroType.SPRENGMEISTER)) cards.addLast(Card(tr("Neu am Tor: der Sprengmeister", "New at the gate: the sapper"),
        tr("Er trägt ein Pulverfass und keine Augenbrauen. **Deine Fallen entschärft er**, Mauern bricht er doppelt so schnell.\n\nStirbt er durch **Feuer oder Blitz**, geht das Fass hoch, mitten unter seinen Freunden. Deine Leute sollten dann woanders stehen.",
            "He carries a powder keg and no eyebrows. **He disarms your traps** and breaks walls twice as fast.\n\nIf **fire or lightning** kills him, the keg goes up right among his friends. Your troops should be standing elsewhere."), CardKind.INFO, "💣"))
    if (fresh(HeroType.BANNER)) cards.addLast(Card(tr("Neu am Tor: die Bannerträgerin", "New at the gate: the banner bearer"),
        tr("Wer in ihrer Nähe kämpft, schlägt **ein Viertel härter** zu und läuft schneller. Sie selbst haut kaum, sie singt.\n\nFällt sie, steht ihr Trupp kurz ratlos da: **Schalte sie zuerst aus.**",
            "Everyone fighting near her hits **a quarter harder** and walks faster. She herself barely hits, she sings.\n\nWhen she falls her squad stands there at a loss for a moment: **take her out first.**"), CardKind.INFO, "🚩"))
}
