package de.taymaerz.abyssal.core

/** Wer in der nächsten (oder laufenden) Welle steht. [exact]: Die Zahl stimmt, sonst ist sie nur grob bekannt. */
class Expected(val type: HeroType, val count: Int, val exact: Boolean) {
    /** Die Zahl für die Anzeige: genau, wenn sie bezahlt oder zu sehen ist, sonst ungefähr. */
    val amount: String get() = when {
        exact -> "$count ×"
        count <= 2 -> tr("wenige", "few")
        count <= 5 -> tr("einige", "some")
        else -> tr("viele", "many")
    }
}

/**
 * Was die Späher sehen: wer kommt, sehen sie immer; wie viele, erst wenn das Gerücht aus der Taverne bezahlt ist.
 * In der laufenden Welle zählt, wer noch lebt oder noch vor dem Tor steht. Aldrics Verstärkung kennt niemand vorher.
 */
fun Game.expected(): List<Expected> {
    if (waveIndex >= waveCount || inAfterlife) return emptyList()
    val who = if (waveActive) heroes.filter { !it.npc && it.look == null && it.gear == null }.map { it.type } + waveQueue + stairQueue.map { it.second }
        else swell(waves[waveIndex]) + grudges.filter { it.returns <= waveIndex }.map { it.type }
    val exact = waveActive || scoutedWave == waveIndex
    return who.groupingBy { it }.eachCount().map { (t, n) -> Expected(t, n, exact || t == HeroType.ALDRIC) }.sortedWith(compareByDescending<Expected> { it.type == HeroType.ALDRIC }.thenByDescending { it.count }.thenBy { it.type.ordinal })
}

/** Die Schadensarten, die an dieser Rüstung am meisten ausrichten, beste zuerst. */
fun ArmorClass.weakTo(): List<DamageType> = DamageType.entries.filter { DamageTable.factor(it, this) >= 1.1f }.sortedByDescending { DamageTable.factor(it, this) }

/** Eigene Kämpfer, deren Waffen zu dieser Rüstung passen: Art und Zahl, die häufigsten zuerst. */
fun Game.answersTo(t: HeroType): List<Pair<Body, Int>> = creatures.filter { it.fighting && DamageTable.factor(it.damageType, t.stats.armor) >= 1.1f }
    .groupingBy { it.body }.eachCount().toList().sortedByDescending { it.second }

/** In einem Satz: was er kann und was dagegen hilft. */
val HeroType.tactic: String get() = when (this) {
    HeroType.KNAPPE -> tr("Fußvolk. Einzeln harmlos, in Scharen lästig.", "Foot soldiers. Harmless alone, a nuisance in droves.")
    HeroType.BOGEN -> tr("Schießt von weitem und weicht aus. Schnelle Leute oder eigene Schützen heranbringen.", "Shoots from afar and dodges. Bring fast fighters or archers of your own.")
    HeroType.SCHILDRITTER -> tr("Zäh und langsam. Fallen auf langen Wegen lohnen sich.", "Tough and slow. Traps along a long path pay off.")
    HeroType.PRIESTERIN -> tr("Heilt alle um sich und entschärft Großfallen. Zuerst ausschalten.", "Heals everyone around her and disarms grand traps. Take her out first.")
    HeroType.PALADIN -> tr("Sehr zäh, schlägt hart und heilt ein wenig.", "Very tough, hits hard and heals a little.")
    HeroType.ALDRIC -> tr("Der Anführer. Er heilt seine Leute und wird unter halbem Leben wütend.", "The leader. He heals his people and turns furious below half health.")
    HeroType.SPRENGMEISTER -> tr("Entschärft Fallen und bricht Mauern. Feuer oder Blitz zünden sein Fass.", "Disarms traps and breaks walls. Fire or lightning sets off his keg.")
    HeroType.BANNER -> tr("Macht alle um sich stärker. Fällt sie, ist der Trupp kurz gelähmt.", "Makes everyone around her stronger. When she falls the squad freezes briefly.")
}
