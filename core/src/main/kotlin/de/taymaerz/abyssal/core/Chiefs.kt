package de.taymaerz.abyssal.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Hauptleute der Lichtwacht: In längeren Partien führen sie die Bosswellen unterwegs an, jeder mit eigener Gemeinheit.
 * Bruder Aldric selbst kommt erst zum Schluss. Technisch sind sie Helden vom Typ [HeroType.ALDRIC] mit [Hero.chief].
 */
enum class Chief(
    private val labelRaw: String, private val entryRaw: String, private val hintRaw: String, private val oathRaw: String, private val epitaphRaw: String,
    val sprite: String, val color: Int, val hp: Float, val speed: Float, val attack: Float, /** Sekunden zwischen zwei Gemeinheiten. */ val every: Float,
) {
    OBERIN("Mutter Oberin Walburga|Mother Superior Walburga", "„Wer hat hier KEINE Hausschuhe an?“|“Who is NOT wearing slippers in here?”",
        "Ruft Priesterinnen herbei und heilt sie. Fäll sie zuerst.|Calls priestesses and heals them. Take her down first.",
        "Jetzt gibt es Nachsitzen!|Detention for everyone!", "Das Lineal war hart. Der Boden war härter.|The ruler was hard. The floor was harder.", "chief_oberin", 0xFFE8DCC2.toInt(), 0.85f, 1f, 0.8f, 9f),
    KANONIKUS("Kanonikus Bumm|Canon Boom", "„Der Herr sprach: Es werde laut.“|“And the Lord said: let there be noise.”",
        "Wirft Pulverfässer dorthin, wo ihr am dichtesten steht. Verteilt euch.|Hurls powder kegs where you stand thickest. Spread out.",
        "Ich nehme das GROSSE Fass!|I'm taking the BIG keg!", "Er hat das letzte Fass nicht rechtzeitig losgelassen. Er ist jetzt überall.|He let go of the last keg too late. He is everywhere now.", "chief_kanonikus", 0xFFFF9A40.toInt(), 0.95f, 0.9f, 0.9f, 6f),
    HENKER("Der Henker von nebenan|The Hangman Next Door", "„Bitte nicht drängeln. Jeder kommt dran.“|“No pushing, please. Everyone gets a turn.”",
        "Köpft den Schwächsten in seiner Nähe. Verwundete gehören nach hinten.|Beheads the weakest nearby. Keep the wounded at the back.",
        "Heute mache ich Überstunden!|I'm working overtime today!", "Sein Kopf rollte bis zur Treppe. Elf Punkte von zehn.|His head rolled all the way to the stairs. Eleven out of ten.", "chief_henker", 0xFFD04040.toInt(), 1.05f, 0.95f, 1.2f, 7f),
    GLOECKNER("Der Glöckner|The Bell-Ringer", "„WAS? ICH HÖRE NICHTS!“|“WHAT? I CAN'T HEAR YOU!”",
        "Sein Glockenschlag betäubt alle im Umkreis. Fernkämpfer stehen weit genug weg.|His bell stuns everyone around him. Ranged fighters stand far enough away.",
        "VIERTEL NACH ZWÖLF!|QUARTER PAST TWELVE!", "Die Glocke fiel auf ihn. Sie klang sehr sauber.|The bell fell on him. It rang beautifully.", "chief_gloeckner", 0xFFE8B04A.toInt(), 1f, 0.8f, 1f, 8f),
    MINNESAENGER("Minnesänger Konstantin|Konstantin the Minstrel", "„Dieses Lied hat vierzig Strophen. Und es geht um MICH.“|“This song has forty verses. And it is about ME.”",
        "Sein Lied verzaubert euren stärksten Kämpfer: Er lauscht, statt zu kämpfen. Mehrere mittlere helfen mehr als ein starker.|His song enchants your strongest fighter, who listens instead of fighting. Several decent ones beat a single strong one.",
        "ZUGABE!|ENCORE!", "Er starb mitten im Refrain. Alle waren sehr dankbar.|He died mid-chorus. Everyone was very grateful.", "chief_minne", 0xFFC080E0.toInt(), 0.75f, 1.25f, 0.8f, 7f);

    val label: String get() = bi(labelRaw)
    val entry: String get() = bi(entryRaw)
    val hint: String get() = bi(hintRaw)
    val oath: String get() = bi(oathRaw)
    val epitaph: String get() = bi(epitaphRaw)

    companion object {
        /** Wer die Bosswelle [i] von [n] anführt; null heißt Bruder Aldric selbst (die letzte Welle). */
        fun at(i: Int, n: Int, seed: Long): Chief? {
            if (!Waves.isBossWave(i, n) || i == n - 1) return null
            val k = (0 until i).count { Waves.isBossWave(it, n) }
            return entries.shuffled(Random(seed xor (k / entries.size * 15485863L + 0xC41EFL)))[k % entries.size]
        }
    }
}

/** Name eines Helden, wie ihn Karten und Leisten nennen. */
val Hero.title: String get() = chief?.label ?: type.label

fun Game.chiefAt(i: Int = waveIndex): Chief? = if (inAfterlife || versus) null else Chief.at(i, waveCount, layoutSeed)

/** Ein Anführer betritt den Berg: Hauptmann oder Bruder Aldric. */
internal fun Game.bossEnters(h: Hero) {
    val b = chiefAt()
    if (b == null) {
        cards.addLast(Card(tr("Bruder Aldric betritt den Berg", "Brother Aldric Enters the Mountain"), tr("Der Anführer der Lichtwacht selbst. Sein Lichtstoß heilt die Helden um ihn und versengt deine Kreaturen. Fällt er unter die Hälfte, schwört er Rache.", "The leader of the Lightwatch himself. His holy pulse heals the heroes around him and scorches your creatures. Below half health he swears vengeance."), CardKind.BAD, "👑"))
        return
    }
    h.chief = b
    // Unterwegs noch nicht so zäh wie der Endgegner
    h.maxHp *= b.hp * (0.6f + 0.4f * waveIndex / waveCount); h.hp = h.maxHp; h.atk *= b.attack; h.pulseTimer = 4f
    h.mind.say = b.entry.trim('„', '“', '”'); h.mind.sayLeft = 5f
    log(tr("${b.label} betritt den Berg.", "${b.label} enters the mountain."))
    cards.addLast(Card(tr("${b.label} betritt den Berg", "${b.label} Enters the Mountain"), "${b.entry}\n\n${b.hint}" + tr("\n\nUnter der Hälfte des Lebens wird es schlimmer.", "\n\nBelow half health it gets worse."), CardKind.BAD, "👑"))
}

/** Die Gemeinheit eines Hauptmanns; unter halbem Leben öfter. */
internal fun Game.updateChief(h: Hero, b: Chief, dt: Float) {
    if (!h.enraged && h.hp < h.maxHp * 0.5f) {
        h.enraged = true; h.pulseTimer = min(h.pulseTimer, 1f)
        effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, b.color, 0.9f, 2.5f)
        effects += Effect(EffectKind.TEXT, h.x, h.y - 1.2f, 0f, 0f, b.color, 1.8f, 0f, b.oath)
    }
    if (h.stun > 0f || h.hexed > 0f) return
    h.pulseTimer -= dt
    if (h.pulseTimer > 0f) return
    val near = creatures.filter { it.fighting && !sheltered(it) && floorOf(it.y.toInt()) == floorOf(h.y.toInt()) }
    fun within(r: Float) = near.filter { dist(it.x, it.y, h.x, h.y) < r }
    // Ohne Publikum keine Vorstellung: in einer halben Sekunde noch einmal nachsehen.
    val done = when (b) {
        Chief.OBERIN -> {
            val flock = heroes.filter { it !== h && it.healBlock <= 0f && dist(it.x, it.y, h.x, h.y) < 3.5f }
            for (o in flock) o.hp = min(o.maxHp, o.hp + 20f * heroHealFactor)
            if (within(9f).isNotEmpty() && heroes.count { it.type == HeroType.PRIESTERIN } < 6) {
                val n = Hero(HeroType.PRIESTERIN, h.x, h.y); n.maxHp *= waveHpMult(); n.hp = n.maxHp; n.mind.say = tr("Komme schon, Mutter!", "Coming, Mother!"); n.mind.sayLeft = 2.5f
                heroes += n; lichtwacht.recordSpawn(n.type); true
            } else flock.isNotEmpty()
        }
        Chief.KANONIKUS -> within(5f).maxByOrNull { c -> near.count { dist(it.x, it.y, c.x, c.y) < 1.4f } }?.let { t ->
            effects += Effect(EffectKind.HIT, h.x, h.y, t.x, t.y, b.color, 0.3f)
            effects += Effect(EffectKind.IMPACT, t.x, t.y, 0f, 0f, 0xFFFFB050.toInt(), 0.7f, 1.4f)
            for (c in near) if (dist(c.x, c.y, t.x, t.y) < 1.4f) damageCreature(c, if (h.enraged) 18f else 13f, DamageType.FEUER, h)
        } != null
        Chief.HENKER -> within(2.2f).minByOrNull { it.hp / it.maxHp }?.let { t ->
            effects += Effect(EffectKind.HIT, h.x, h.y, t.x, t.y, b.color, 0.3f)
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.3f, 0f, 0f, b.color, 1.4f, 0f, tr("Der Nächste, bitte!", "Next, please!"))
            damageCreature(t, if (t.hp < t.maxHp * 0.35f && !t.isHerald) t.hp + 1f else 26f, DamageType.HIEB, h)
        } != null
        Chief.GLOECKNER -> within(3f).takeIf { it.isNotEmpty() }?.let { l ->
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.3f, 0f, 0f, b.color, 1.4f, 0f, tr("DONG!", "DONG!"))
            effects += Effect(EffectKind.SPELL, h.x, h.y, 0f, 0f, b.color, 0.7f, 3f)
            for (c in l) { c.cooldown = max(c.cooldown, 1.6f); damageCreature(c, 5f, DamageType.SCHALL, h) }
        } != null
        Chief.MINNESAENGER -> within(4.5f).filter { !it.isHerald && it.cooldown < 2f }.maxByOrNull { it.power }?.let { t ->
            t.cooldown = max(t.cooldown, 4f); t.mind.cheer = max(0f, t.mind.cheer - 6f)
            t.mind.feel(Emote.LIEBE, Chiefs.SWOON.random(moodRng))
            effects += Effect(EffectKind.TEXT, h.x, h.y - 1.3f, 0f, 0f, b.color, 1.4f, 0f, tr("La-la-LAAA!", "La-la-LAAA!"))
        } != null
    }
    if (done) pulseEvents++
    h.pulseTimer = if (!done) 0.5f else if (h.enraged) b.every * 0.65f else b.every
}

/** Ein Hauptmann ist gefallen. */
internal fun Game.chiefFalls(h: Hero) {
    val b = h.chief ?: return
    relics++; essence += 15f
    log(tr("${b.label} ist gefallen.", "${b.label} has fallen."))
    cards.addLast(Card(tr("${b.label} ist gefallen", "${b.label} Has Fallen"), b.epitaph + tr("\n\n+1 Relikt, +15 Essenz.", "\n\n+1 relic, +15 essence."), CardKind.GOOD, "👑"))
}

internal object Chiefs {
    val SWOON = listOf("Hach …|Sigh …", "Er hat so weiche Augen.|He has such soft eyes.", "Pscht! Der Refrain!|Shh! The chorus!", "Er singt über MICH.|He is singing about ME.", "Schatz, ich kämpfe später.|Darling, I'll fight later.")
}
