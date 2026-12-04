package com.taynotfound.abyssal

import com.taynotfound.abyssal.Chip.HARM
import com.taynotfound.abyssal.Chip.LEAD

/**
 * Die Musik des Bundes, komplett als Chip-Noten. Leitmotiv (d-Moll): D–A–D–F, das in Titel,
 * Belagerung und Sieg wiederkehrt.
 */
object Songs {
    /** Takte, deren Notenlänge nicht stimmt (nur für Tests). */
    val problems = ArrayList<String>()

    private fun SongBuilder.m(ch: Int, bar: Int, bars: Int, text: String, vol: Float, duty: Float = 0.25f, tag: String = "") {
        val len = mel(ch, bar, text, vol, duty)
        if (len != bars * barSteps) problems += "$tag Takt $bar: $len statt ${bars * barSteps}"
    }

    // ------------------------------------------------------------------ Titel: „Der Bund der Tiefe“

    val title: Chip.Song by lazy {
        SongBuilder("title", 92f).apply {
            // Vorspiel: dunkle Begleitung, Trommelwirbel in den Einsatz
            arp(0, "Dm Bb Gm A", "alberti", 0.22f, 0.5f, oct = 3)
            bass(0, "Dm Bb Gm A", "whole", 0.7f)
            drums(0, "................ ................ ................ ........t.t.tttt", 0.7f)
            // A: das Leitmotiv
            val a = """
                D5:6 A4:2 D5:4 F5:4 | F5:6 D5:2 Bb4:4 D5:4 | C5:6 F5:2 A5:4 G5:2 F5:2 | E5:8 C5:4 G4:4 |
                D5:6 Bb4:2 G4:4 D5:4 | F5:6 G5:2 F5:4 D5:4 | E5:8 C#5:4 E5:4 | A5:8 G5:2 F5:2 E5:2 C#5:2
            """
            m(LEAD, 4, 8, a, 0.5f, 0.25f, "title A")
            arp(4, "Dm Bb F C Gm Bb A A", "alberti", 0.2f, 0.5f)
            bass(4, "Dm Bb F C Gm Bb A A", "pulse", 0.8f)
            drums(4, "X.......s....... k.......s....... k.......s....... k.......s...k... " +
                "k.......s....... k.......s....... k.......s....... k...s...t.t.tttS", 0.7f)
            // B: höher, aufsteigend
            val b = """
                F5:4 Bb5:8 A5:2 G5:2 | A5:4 G5:4 E5:4 C5:4 | F5:6 E5:2 D5:4 A5:4 | D6:8 C6:4 A5:4 |
                Bb5:6 A5:2 G5:4 F5:4 | G5:6 F5:2 E5:4 C5:4 | E5:4 F5:4 G5:4 E5:4 | C#5:4 E5:4 A5:8
            """
            m(LEAD, 12, 8, b, 0.52f, 0.125f, "title B")
            arp(12, "Bb C Dm Dm Bb C A7 A", "up16", 0.18f, 0.25f)
            bass(12, "Bb C Dm Dm Bb C A A", "octave", 0.8f)
            drums(12, "X.h.s.h.k.h.s.h. k.h.s.h.k.kks.h. k.h.s.h.k.h.s.h. k.h.s.h.k.kks.ss " +
                "k.h.s.h.k.h.s.h. k.h.s.h.k.kks.h. k.h.s.h.k.h.s.h. k.s.s.s.t.t.tSSS", 0.7f)
        }.build(20, loopBar = 4)
    }

    // ------------------------------------------------------------------ Geschichte: „Erwachen“

    val story: Chip.Song by lazy {
        SongBuilder("story", 76f).apply {
            val mel = """
                E5:8 A4:4 B4:4 | C5:8 A4:8 | G4:8 E5:4 D5:4 | D5:12 B4:4 |
                C5:8 B4:4 A4:4 | A4:8 C5:4 F5:4 | E5:8 G#4:4 B4:4 | E5:16
            """
            m(LEAD, 0, 8, mel, 0.36f, 0.5f, "story")
            arp(0, "Am F C G Am F E E", "up16", 0.14f, 0.125f)
            bass(0, "Am F C G Am F E E", "whole", 0.6f)
            drums(0, "k............... ........k....... k............... ........k.......", 0.45f)
            // zweite Runde: eigene, höher gesetzte Gegenmelodie
            m(LEAD, 8, 8, """
                A5:8 E5:4 F5:4 | E5:8 C5:8 | E5:8 G5:4 F5:4 | G5:12 D5:4 |
                E5:8 D5:4 C5:4 | C5:8 F5:4 A5:4 | G#5:8 B5:4 G#5:4 | B5:16
            """, 0.3f, 0.125f, "story B")
            arp(8, "Am F C G Am F E E", "updown16", 0.16f, 0.25f)
            bass(8, "Am F C G Am F E E", "half", 0.6f)
            drums(8, "k.......h....... k.......h....... k.......h....... k.......h...h.h.", 0.45f)
        }.build(16)
    }

    // ------------------------------------------------------------------ Tag: „Grabende Hände“

    val day: Chip.Song by lazy {
        SongBuilder("day", 116f).apply {
            val a = """
                E5:2 r:2 G5:2 B5:2 A5:2 G5:2 F#5:2 G5:2 | E5:4 C5:2 E5:2 G5:4 E5:4 |
                F#5:2 r:2 A5:2 D6:2 C6:2 A5:2 F#5:2 A5:2 | B5:6 A5:2 F#5:4 D5:4 |
                E5:2 r:2 G5:2 B5:2 A5:2 G5:2 F#5:2 G5:2 | E5:4 G5:4 C6:4 B5:2 A5:2 |
                A5:4 G5:2 F#5:2 E5:4 C5:4 | D#5:4 F#5:4 B5:8
            """
            m(LEAD, 0, 8, a, 0.42f, 0.25f, "day A")
            arp(0, "Em C D Bm Em C Am B", "alberti", 0.18f, 0.5f)
            bass(0, "Em C D Bm Em C Am B", "octave", 0.75f)
            drums(0, "k.h.s.hhk.h.s.h. k.h.s.hhk.h.s.h. k.h.s.hhk.h.s.h. k.h.s.hhk.h.s.ss " +
                "k.h.s.hhk.h.s.h. k.h.s.hhk.h.s.h. k.h.s.hhk.h.s.h. k.h.s.s.k.s.s.ss", 0.55f)
            val b = """
                G5:8 E5:4 C5:4 | F#5:8 A5:4 D5:4 | G5:6 F#5:2 E5:4 B4:4 | E5:12 r:4 |
                C6:6 B5:2 A5:4 G5:4 | A5:6 G5:2 F#5:4 D5:4 | D#5:4 F#5:4 A5:4 F#5:4 | B5:12 r:4
            """
            m(LEAD, 8, 8, b, 0.4f, 0.5f, "day B")
            arp(8, "C D Em Em C D B7 B", "up16", 0.13f, 0.25f)
            bass(8, "C D Em Em C D B B", "pulse", 0.75f)
            drums(8, "k...h...s...h... k...h...s...h... k...h...s...h... k...h...s...h.h. " +
                "k...h...s...h... k...h...s...h... k...h...s...h... k...s...s.s.sss.", 0.55f)
        }.build(16)
    }

    // ------------------------------------------------------------------ Nacht: „Mitternacht im Stollen“

    val night: Chip.Song by lazy {
        SongBuilder("night", 84f).apply {
            val a = """
                C5:6 Eb5:2 G5:8 | Ab5:6 G5:2 Eb5:8 | F5:4 Ab5:4 C6:4 Ab5:4 | B5:8 G5:4 D5:4 |
                C6:6 Bb5:2 G5:8 | Ab5:6 G5:2 F5:4 Eb5:4 | Db5:4 F5:4 Ab5:4 F5:4 | G5:4 F5:2 Eb5:2 D5:4 B4:4
            """
            m(LEAD, 0, 8, a, 0.34f, 0.125f, "night")
            arp(0, "Cm Ab Fm G Cm Ab Db G", "updown16", 0.13f, 0.25f, oct = 4)
            bass(0, "Cm Ab Fm G Cm Ab Db G", "half", 0.7f)
            // Herzschlag
            drums(0, "k..k............ k..k......h..... k..k............ k..k......h..h.. " +
                "k..k............ k..k......h..... k..k............ k..k....t...t.t.", 0.5f)
            // zweite Runde: Melodie schweigt halb, Begleitung tiefer – Spannung
            val b = """
                G5:16 | Ab5:16 | C6:8 Ab5:8 | B5:16 |
                Eb6:8 D6:4 C6:4 | C6:8 Ab5:8 | F5:8 Ab5:8 | G5:12 r:4
            """
            m(LEAD, 8, 8, b, 0.3f, 0.5f, "night B")
            arp(8, "Cm Ab Fm G Cm Ab Db G", "alberti", 0.17f, 0.125f, oct = 3)
            bass(8, "Cm Ab Fm G Cm Ab Db G", "pulse", 0.7f)
            drums(8, "k..k....s....... k..k....s....... k..k....s....... k..k....s...h.h. " +
                "k..k....s....... k..k....s....... k..k....s....... k..k..t.t.t.tttt", 0.5f)
        }.build(16)
    }

    // ------------------------------------------------------------------ Welle: „Die Lichtwacht greift an“

    val wave: Chip.Song by lazy {
        SongBuilder("wave", 148f).apply {
            val a = """
                A4:2 A4:2 C5:2 E5:4 A5:6 | G5:2 F5:2 E5:2 F5:4 C5:6 | D5:2 D5:2 G5:2 B5:4 G5:2 A5:2 B5:2 | G5:4 E5:4 B4:8 |
                A4:2 A4:2 C5:2 E5:4 A5:6 | C6:4 A5:2 F5:2 C6:4 A5:4 | B5:4 G5:2 D5:2 B5:4 D6:4 | E6:8 D6:2 C6:2 B5:2 G#5:2
            """
            m(LEAD, 0, 8, a, 0.48f, 0.25f, "wave A")
            arp(0, "Am F G Em Am F G E", "up16", 0.17f, 0.125f)
            bass(0, "Am F G Em Am F G E", "gallop", 0.85f)
            drums(0, "X.hks.h.k.hks.hk k.hks.h.k.hks.hk k.hks.h.k.hks.hk k.hks.h.k.hks.ss " +
                "k.hks.h.k.hks.hk k.hks.h.k.hks.hk k.hks.h.k.hks.hk k.s.s.sSt.t.tSSS", 0.7f)
            val b = """
                F5:6 E5:2 D5:4 A5:4 | E5:6 D5:2 C5:4 E5:4 | G#5:6 F#5:2 E5:4 B5:4 | A5:12 E5:4 |
                D6:6 C6:2 A5:4 F5:4 | E6:6 D6:2 C6:4 A5:4 | F5:4 A5:4 C6:4 F6:4 | E6:8 B5:4 G#5:4
            """
            m(LEAD, 8, 8, b, 0.48f, 0.5f, "wave B")
            arp(8, "Dm Am E Am Dm Am F E", "updown16", 0.17f, 0.25f)
            bass(8, "Dm Am E Am Dm Am F E", "octave", 0.85f)
            drums(8, "X.k.s.k.k.k.s.k. k.k.s.k.k.k.s.k. k.k.s.k.k.k.s.k. k.k.s.k.k.k.sss " +
                "k.k.s.k.k.k.s.k. k.k.s.k.k.k.s.k. k.k.s.k.k.k.s.k. k.s.s.s.S.S.SSSS", 0.7f)
            val c = """
                C6:8 A5:8 | B5:8 D6:8 | C6:12 B5:2 A5:2 | A5:16 |
                A5:8 C6:8 | D6:8 B5:4 G5:4 | G#5:8 B5:8 | E6:12 r:4
            """
            m(LEAD, 16, 8, c, 0.5f, 0.125f, "wave C")
            arp(16, "F G Am Am F G E E", "alberti", 0.2f, 0.5f)
            bass(16, "F G Am Am F G E E", "drive", 0.85f)
            drums(16, "X.......s....... k.......s....... k.......s....... k.......s...k.k. " +
                "k.......s....... k.......s....... k...s...k...s... k...s...tttts.SS", 0.7f)
        }.build(24)
    }

    // ------------------------------------------------------------------ Lange Welle: „Belagerung des Herzens“

    val siege: Chip.Song by lazy {
        SongBuilder("siege", 166f).apply {
            val a = """
                D5:3 A4:1 D5:2 F5:2 A5:4 F5:4 | Bb5:4 A5:2 G5:2 F5:4 D5:4 | G5:3 D5:1 G5:2 Bb5:2 D6:4 Bb5:4 | C#6:4 Bb5:2 A5:2 G5:2 F5:2 E5:4 |
                D5:3 A4:1 D5:2 F5:2 A5:4 D6:4 | F6:4 D6:2 Bb5:2 F5:4 D6:4 | E6:4 D6:2 B5:2 G#5:4 E5:4 | A5:4 C#6:4 E6:8
            """
            m(LEAD, 0, 8, a, 0.5f, 0.25f, "siege A")
            arp(0, "Dm Bb Gm A Dm Bb E A", "up16", 0.17f, 0.125f)
            bass(0, "Dm Bb Gm A Dm Bb E A", "gallop", 0.9f)
            drums(0, "X.hkS.hkk.hkS.hk k.hkS.hkk.hkS.hk k.hkS.hkk.hkS.hk k.hkS.hkk.hkS.ss " +
                "k.hkS.hkk.hkS.hk k.hkS.hkk.hkS.hk k.hkS.hkk.hkS.hk k.S.S.S.t.t.tSSS", 0.72f)
            val b = """
                G5:2 G5:2 Bb5:2 G5:2 D6:2 Bb5:2 G5:2 Bb5:2 | A5:2 A5:2 F5:2 A5:2 D6:2 A5:2 F5:2 A5:2 |
                C#6:2 A5:2 E5:2 A5:2 C#6:2 E6:2 C#6:2 A5:2 | D6:8 A5:4 F5:4 |
                Bb5:2 G5:2 D5:2 G5:2 Bb5:2 D6:2 G6:4 | F6:4 E6:2 D6:2 A5:4 F5:4 | D6:4 C6:2 Bb5:2 F5:4 Bb5:4 | A5:4 E5:4 C#6:4 E6:4
            """
            m(LEAD, 8, 8, b, 0.46f, 0.5f, "siege B")
            arp(8, "Gm Dm A Dm Gm Dm Bb A", "updown16", 0.17f, 0.25f)
            bass(8, "Gm Dm A Dm Gm Dm Bb A", "drive16", 0.85f)
            drums(8, "X.s.k.s.k.s.kss. k.s.k.s.k.s.kss. k.s.k.s.k.s.kss. k.s.k.s.k.s.ssss " +
                "k.s.k.s.k.s.kss. k.s.k.s.k.s.kss. k.s.k.s.k.s.kss. tttttttSSSSSSSSS", 0.72f)
        }.build(16)
    }

    // ================================================================== Geschichte & Welten

    /** „Der Riss“: Glut und Dämonen drängen aus dem gebrochenen Siegel. E-Phrygisch, schwer. */
    val rift: Chip.Song by lazy {
        SongBuilder("rift", 70f).apply {
            m(LEAD, 0, 8, """
                E4:8 F4:4 E4:4 | A4:8 G4:4 F4:4 | G4:8 B4:4 E5:4 | F5:12 E5:4 |
                E5:6 D5:2 B4:8 | C5:6 B4:2 G4:4 E4:4 | D#5:8 F#5:4 A5:4 | B4:16
            """, 0.4f, 0.125f, "rift")
            arp(0, "Em F Em F Em C B7 B", "slow", 0.2f, 0.5f, oct = 3)
            bass(0, "Em F Em F Em C B B", "half", 0.85f, oct = 1)
            drums(0, "X...........k... k.......k....... k...........k... k.......k...t.t. " +
                "X...........k... k.......k....... k.......k...k... t.....t...t.tttt", 0.75f)
        }.build(8)
    }

    /** „Tiefer! Und weiter!“: die Goblins. Hüpfender Umpa-Marsch. */
    val goblins: Chip.Song by lazy {
        SongBuilder("goblins", 132f).apply {
            m(LEAD, 0, 8, """
                G4:2 r:2 B4:2 D5:2 G5:4 D5:4 | E5:2 D5:2 C5:2 B4:2 A4:4 G4:4 |
                F#4:2 r:2 A4:2 D5:2 F#5:4 D5:4 | E5:2 F#5:2 E5:2 D5:2 C5:4 A4:4 |
                G4:2 r:2 B4:2 D5:2 G5:4 B5:4 | C6:4 B5:2 A5:2 G5:4 E5:4 |
                F#5:2 G5:2 A5:2 F#5:2 D5:4 C5:4 | B4:4 G4:4 G5:4 r:4
            """, 0.46f, 0.25f, "goblins A")
            arp(0, "G G D D G C D G", "stab", 0.24f, 0.5f)
            bass(0, "G G D D G C D G", "pulse", 0.85f)
            drums(0, "k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.s. " +
                "k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.s. S...S...S.......", 0.6f)
            // „Tie-fer!“ – „Und wei-ter!“
            m(LEAD, 8, 8, """
                E5:4 E5:4 r:2 B4:2 E5:4 | G5:4 E5:4 r:2 C5:2 E5:4 | F#5:4 A5:4 r:2 F#5:2 D5:4 | G5:4 D5:4 B4:8 |
                E5:2 F#5:2 G5:4 B5:4 G5:4 | C6:2 B5:2 A5:4 G5:4 E5:4 | D5:4 F#5:4 A5:4 C6:4 | B5:4 G5:4 D5:4 G4:4
            """, 0.46f, 0.5f, "goblins B")
            arp(8, "Em C D G Em C D7 G", "stab", 0.24f, 0.25f)
            bass(8, "Em C D G Em C D G", "octave", 0.85f)
            drums(8, "k.k.s...k.k.s... k.k.s...k.k.s... k.k.s...k.k.s... k.k.s...S.S.S... " +
                "k.k.s...k.k.s... k.k.s...k.k.s... k.k.s.s.k.k.s.ss S...S...S...ssss", 0.6f)
        }.build(16)
    }

    /** „Die Lichtwacht“: Bruder Aldrics edler, unerbittlicher Marsch. C-Mixolydisch. */
    val aldric: Chip.Song by lazy {
        SongBuilder("aldric", 104f).apply {
            m(LEAD, 0, 8, """
                C5:3 C5:1 E5:4 G5:8 | A5:4 G5:2 F5:2 C5:8 | E5:3 F5:1 G5:4 C6:4 G5:4 | D6:8 B5:4 G5:4 |
                C6:3 B5:1 A5:2 G5:2 E5:4 C5:4 | D5:4 F5:4 Bb5:8 | A5:3 G5:1 F5:4 C6:4 A5:4 | G5:4 D5:4 B4:4 G4:4
            """, 0.48f, 0.25f, "aldric")
            arp(0, "C F C G C Bb F G", "alberti", 0.2f, 0.5f)
            bass(0, "C F C G C Bb F G", "pulse", 0.85f)
            drums(0, "X...s.s.k...s.ss k...s.s.k...s.ss k...s.s.k...s.ss k...s.s.s.s.ssss " +
                "X...s.s.k...s.ss k...s.s.k...s.ss k...s.s.k...s.ss k.s.s.s.S.S.SSSS", 0.65f)
        }.build(8)
    }

    /** „Der Brief“: der verschwundene Gelehrte. Spieluhr in f-Moll, keine Trommeln. */
    val letter: Chip.Song by lazy {
        SongBuilder("letter", 66f).apply {
            m(LEAD, 0, 8, """
                C5:8 Ab4:4 F4:4 | F4:4 Ab4:4 Db5:8 | C5:6 Bb4:2 Ab4:8 | G4:8 Bb4:4 Eb5:4 |
                F5:8 Eb5:4 C5:4 | Db5:8 C5:4 Bb4:4 | E4:8 G4:4 C5:4 | C5:16
            """, 0.48f, 0.5f, "letter")
            arp(0, "Fm Db Ab Eb Fm Bbm C C", "up16", 0.15f, 0.125f, oct = 5)
            bass(0, "Fm Db Ab Eb Fm Bbm C C", "whole", 0.55f)
        }.build(8)
    }

    /** „Eisenmund“: die Zwerge der Eisenzunft. D-Dorisch, Amboss-Schläge. */
    val dwarves: Chip.Song by lazy {
        SongBuilder("dwarves", 100f).apply {
            m(LEAD, 0, 8, """
                D4:4 D4:2 F4:2 A4:4 D5:4 | B4:4 A4:2 G4:2 D5:8 | D5:4 C5:2 A4:2 F4:4 A4:4 | G4:12 r:4 |
                F4:4 A4:2 C5:2 F5:4 C5:4 | E5:4 D5:2 C5:2 G4:8 | A4:4 C5:4 D5:4 F5:4 | D5:12 r:4
            """, 0.46f, 0.5f, "dwarves A")
            arp(0, "Dm G Dm G F C Dm Dm", "slow", 0.2f, 0.25f, oct = 3)
            bass(0, "Dm G Dm G F C Dm Dm", "pulse", 0.9f)
            drums(0, "k...o...k.k.o... k...o...k.k.o... k...o...k.k.o... k...o...k.k.o.t. " +
                "k...o...k.k.o... k...o...k.k.o... k...o...k.k.o... k...o...t.t.ttt.", 0.7f)
            m(LEAD, 8, 8, """
                A5:6 G5:2 F5:4 C5:4 | B5:6 A5:2 G5:4 D5:4 | C6:4 B5:2 A5:2 E5:4 A5:4 | A5:12 r:4 |
                F5:4 A5:4 C6:4 A5:4 | G5:4 B5:4 D6:4 B5:4 | A5:4 F5:4 D5:4 F5:4 | D5:12 r:4
            """, 0.48f, 0.25f, "dwarves B")
            arp(8, "F G Am Am F G Dm Dm", "alberti", 0.2f, 0.5f)
            bass(8, "F G Am Am F G Dm Dm", "drive", 0.9f)
            drums(8, "k.h.o.h.k.kto.h. k.h.o.h.k.kto.h. k.h.o.h.k.kto.h. k.h.o.h.k.kto.ss " +
                "k.h.o.h.k.kto.h. k.h.o.h.k.kto.h. k.h.o.h.k.kto.h. tttt.o.ot.t.oooo", 0.7f)
        }.build(16)
    }

    /** „Vessa“: die Gebundene. Gespenstischer Walzer im Dreiertakt. */
    val vessa: Chip.Song by lazy {
        SongBuilder("vessa", 96f, barSteps = 12).apply {
            m(LEAD, 0, 8, """
                E5:6 A5:4 G#5:2 | F5:6 D5:4 Bb4:2 | C5:4 E5:4 A5:4 | G#5:8 B5:4 |
                A5:6 C6:4 B5:2 | Bb5:6 F5:4 D5:2 | E5:4 F5:4 G#5:4 | E5:12
            """, 0.36f, 0.125f, "vessa")
            arp(0, "Am Bb Am E F Bb E E", "waltz", 0.2f, 0.5f)
            bass(0, "Am Bb Am E F Bb E E", "waltz", 0.8f)
            drums(0, "k...h...h... k...h...h... k...h...h... k...h...h.h. " +
                "k...h...h... k...h...h... k...h...h... k.....c.....", 0.45f)
            // zweite Runde: Melodie eine Oktave tiefer, Begleitung oben – sie flüstert
            m(LEAD, 8, 8, """
                E4:6 A4:4 G#4:2 | F4:6 D4:4 Bb3:2 | C4:4 E4:4 A4:4 | G#4:8 B4:4 |
                A4:6 C5:4 B4:2 | Bb4:6 F4:4 D4:2 | E4:4 F4:4 G#4:4 | E4:12
            """, 0.4f, 0.25f, "vessa B")
            arp(8, "Am Bb Am E F Bb E E", "up16", 0.12f, 0.125f, oct = 5)
            bass(8, "Am Bb Am E F Bb E E", "waltz", 0.8f)
            drums(8, "k...h...h... k...h...h... k...h...h... k...h...h.h. " +
                "k...h...h... k...h...h... k...h...h... k.....c.....", 0.45f)
        }.build(16)
    }

    /** „Der Schläfer“: Finale. Das Leitmotiv in Dur – bis sich der Schläfer im Schlaf umdreht. */
    val sleeper: Chip.Song by lazy {
        SongBuilder("sleeper", 80f).apply {
            m(LEAD, 0, 8, """
                D5:6 A4:2 D5:4 F#5:4 | F#5:6 D5:2 B4:8 | B4:4 D5:4 G5:8 | E5:8 C#5:4 A4:4 |
                D5:6 A4:2 D5:4 F#5:4 | A5:6 F#5:2 D5:8 | Bb4:4 D5:4 G5:4 Bb5:4 | A5:16
            """, 0.46f, 0.25f, "sleeper")
            arp(0, "D Bm G A D Bm Gm A", "up16", 0.12f, 0.125f, oct = 5)
            bass(0, "D Bm G A D Bm Gm A", "whole", 0.75f)
            drums(0, "X.......k....... k.......k....... k.......k....... k.......k...k.k. " +
                "X.......k....... k.......k....... k.......k....... t.......t...tttt", 0.55f)
        }.build(8)
    }

    /** Dorf Hellbach: Vorratshäuser, Felder, ahnungslose Bauern. Fröhlicher Jig in F-Dur. */
    val hellbach: Chip.Song by lazy {
        SongBuilder("hellbach", 120f).apply {
            m(LEAD, 0, 8, """
                C5:2 F5:2 A5:2 G5:2 F5:4 C5:4 | E5:2 G5:2 C6:2 Bb5:2 A5:4 G5:4 | A5:4 F5:2 A5:2 C6:4 A5:4 | Bb5:4 A5:2 G5:2 F5:4 D5:4 |
                C5:2 F5:2 A5:2 G5:2 F5:4 A5:4 | G5:4 E5:2 G5:2 C6:4 G5:4 | D6:4 C6:2 Bb5:2 A5:4 F5:4 | G5:4 E5:4 C5:8
            """, 0.44f, 0.5f, "hellbach")
            arp(0, "F C7 F Bb F C Bb C", "stab", 0.22f, 0.25f)
            bass(0, "F C F Bb F C Bb C", "pulse", 0.8f)
            drums(0, "k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. " +
                "k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.h.s.h. k.h.s.h.k.s.s.s.", 0.45f)
        }.build(8)
    }

    /** Kloster Sankt Lucan: Krypta und Chorgesang. Langsamer Choral über Orgelpunkten. */
    val lucan: Chip.Song by lazy {
        SongBuilder("lucan", 60f).apply {
            m(LEAD, 0, 8, """
                E5:4 E5:4 G5:4 F#5:4 | A5:8 F#5:8 | G5:4 F#5:4 E5:8 | E5:4 D5:4 C5:8 |
                D5:4 G5:4 B5:8 | A5:4 F#5:4 D5:8 | E5:4 F#5:4 G5:4 B5:4 | E5:16
            """, 0.44f, 0.5f, "lucan")
            arp(0, "Em D Em C G D Em Em", "hold", 0.2f, 0.5f, oct = 4)
            bass(0, "Em D Em C G D Em Em", "whole", 0.7f)
            // Glocke alle vier Takte
            drums(0, "c............... ................ ................ ................ " +
                "c............... ................ ................ ........c.......", 0.5f)
        }.build(8)
    }

    /** Tempel des Bundes: Kult, Gebote, Weihen. Rituelle Trommeln in c-Moll. */
    val temple: Chip.Song by lazy {
        SongBuilder("temple", 72f).apply {
            m(LEAD, 0, 8, """
                G4:6 C5:2 Eb5:8 | C5:6 Eb5:2 Ab5:8 | G5:4 F5:4 Eb5:4 D5:4 | B4:12 D5:4 |
                C5:6 Eb5:2 G5:8 | Ab5:6 G5:2 Eb5:8 | F5:4 D5:4 Bb4:4 F5:4 | G5:8 B4:4 D5:4
            """, 0.4f, 0.25f, "temple")
            arp(0, "Cm Ab Cm G Cm Ab Bb G", "slow", 0.17f, 0.5f, oct = 3)
            bass(0, "Cm Ab Cm G Cm Ab Bb G", "half", 0.8f)
            drums(0, "k.....t...t.t... k.....t...t.t... k.....t...t.t... k.....t...tttt.. " +
                "k.....t...t.t... k.....t...t.t... k.....t...t.t... t.t.t.t.tttttttt", 0.65f)
        }.build(8)
    }

    // ------------------------------------------------------------------ Kurze Stücke (ohne Schleife)

    /** Horn zum Wellenbeginn. */
    val horn: Chip.Song by lazy {
        SongBuilder("horn", 120f).apply {
            mel(LEAD, 0, "E5:2 E5:2 E5:2 r:2 A5:8 | G5:4 F5:4 E5:8", 0.55f, 0.25f)
            mel(HARM, 0, "C5:2 C5:2 C5:2 r:2 E5:8 | D5:4 C5:4 B4:8", 0.3f, 0.5f)
            bass(0, "A:16 F:8 E:8", "whole", 0.85f)
            drums(0, "X...s.s.s.ssssss c...............", 0.75f)
        }.build(2, loop = false)
    }

    /** Welle überstanden. */
    val waveWon: Chip.Song by lazy {
        SongBuilder("won", 132f).apply {
            mel(LEAD, 0, "A4:2 C#5:2 E5:2 A5:6 G#5:2 A5:2 | C#6:12", 0.5f, 0.25f)
            mel(HARM, 0, "E4:2 A4:2 C#5:2 E5:6 E5:2 E5:2 | A5:12", 0.26f, 0.5f)
            bass(0, "A:16 A:12", "whole", 0.8f)
            drums(0, "X...........s.s. c...........", 0.7f)
        }.build(2, loop = false)
    }

    /** Niederlage. */
    val defeat: Chip.Song by lazy {
        SongBuilder("defeat", 62f).apply {
            mel(LEAD, 0, "E5:4 D5:4 C5:4 B4:4 | A4:16", 0.45f, 0.5f)
            mel(HARM, 0, "C5:4 B4:4 A4:4 G#4:4 | E4:16", 0.22f, 0.25f)
            bass(0, "A:8 E:8 A:16", "whole", 0.75f)
            drums(0, "k...........k... c...............", 0.6f)
        }.build(2, loop = false)
    }

    /** Endsieg: das Leitmotiv in Dur. */
    val victory: Chip.Song by lazy {
        SongBuilder("victory", 112f).apply {
            mel(LEAD, 0, "D5:3 A4:1 D5:2 F#5:2 A5:8 | G5:3 F#5:1 E5:2 F#5:2 D5:8 | D5:2 D5:2 D5:2 A5:6 F#5:2 A5:2 | D6:16", 0.52f, 0.25f)
            mel(HARM, 0, "A4:8 F#5:8 | B4:8 A4:8 | F#4:2 F#4:2 F#4:2 F#5:6 D5:2 F#5:2 | A5:16", 0.24f, 0.5f)
            bass(0, "D G:8 A:8 D D", "pulse", 0.8f)
            drums(0, "X.......s....... k.......s...k.k. k.s.s.s.S.S.SSSS X...............", 0.7f)
        }.build(4, loop = false)
    }

    /** Kleiner Tusch: Ziel geschafft, Rangaufstieg, Fusion. */
    val tusch: Chip.Song by lazy {
        SongBuilder("tusch", 150f).apply {
            mel(LEAD, 0, "G5:1 C6:1 E6:2 G6:6 r:6", 0.42f, 0.25f)
            mel(HARM, 0, "E5:1 G5:1 C6:2 E6:6 r:6", 0.2f, 0.5f)
            drums(0, "....c...........", 0.5f)
        }.build(1, loop = false)
    }

    val all: List<Chip.Song> get() = listOf(title, story, day, night, wave, siege, rift, goblins, aldric, letter, dwarves, vessa, sleeper, hellbach, lucan, temple, horn, waveWon, defeat, victory, tusch)
}
