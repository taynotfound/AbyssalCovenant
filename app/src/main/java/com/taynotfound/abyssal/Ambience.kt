package com.taynotfound.abyssal

import kotlin.random.Random

/**
 * Ambiente-Ebene: Tropfen, Wind, Knarren, fernes Grollen und Fledermäuse halten die Höhle lebendig,
 * damit auch ohne Kampf ständig etwas zu hören ist. Die Auswahl ist zufällig, aber nie zweimal
 * dasselbe Geräusch hintereinander, und im Menü wird es leiser und seltener.
 */
object Ambience {
    private var timer = 3f
    private var last: Sfx.S? = null

    /** Ruhe: Tropfen und Wind, gelegentlich brummelt ein Goblin vor sich hin. */
    private val quiet = arrayOf(
        Sfx.S.DRIP, Sfx.S.DRIP, Sfx.S.WIND, Sfx.S.CREAK, Sfx.S.RUMBLE, Sfx.S.GOB2,
    )

    /** Welle: mehr Bewegung, Fledermäuse, Knarren, Grollen. */
    private val battle = arrayOf(Sfx.S.BATS, Sfx.S.CREAK, Sfx.S.RUMBLE, Sfx.S.WIND, Sfx.S.DRIP)

    fun tick(dt: Float, waveActive: Boolean, paused: Boolean) {
        if (!Settings.ambience || !Sfx.enabled) return
        timer -= dt
        if (timer > 0f) return
        val pool = if (waveActive) battle else quiet
        var pick = pool[Random.nextInt(pool.size)]
        if (pick == last) pick = pool[(pool.indexOf(pick) + 1) % pool.size]
        last = pick
        Sfx.play(pick, minGapMs = 0, gain = if (paused) 0.25f else 0.5f)
        timer = if (waveActive) 3.5f + Random.nextFloat() * 4f else 6f + Random.nextFloat() * 8f
    }
}
