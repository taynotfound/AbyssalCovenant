package com.taynotfound.abyssal

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** Alle Klänge werden synthetisch erzeugt – hier wird geprüft, dass keiner stumm bleibt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SfxTest {

    @Test
    fun everySoundIsGeneratedAndAudible() {
        Sfx.init()
        for (s in Sfx.S.entries) {
            val clip = Sfx.clip(s)
            assertNotNull("Klang $s wurde nicht erzeugt", clip)
            assertTrue("Klang $s ist zu kurz", clip!!.size > 100)
            val peak = clip.maxOf { abs(it) }
            assertTrue("Klang $s ist stumm (Spitze $peak)", peak > 0.01f)
        }
    }

    @Test
    fun theAmbienceSoundsAreQuieterThanTheHeartHit() {
        Sfx.init()
        fun peak(s: Sfx.S) = Sfx.clip(s)!!.maxOf { abs(it) }
        assertTrue("Tropfen sollte leiser als der Herztreffer sein", peak(Sfx.S.DRIP) < peak(Sfx.S.HEART))
        assertTrue("Wind sollte leiser als der Herztreffer sein", peak(Sfx.S.WIND) < peak(Sfx.S.HEART))
    }
}
