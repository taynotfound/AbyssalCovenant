package com.taynotfound.abyssal

import com.taynotfound.abyssal.core.Balance
import com.taynotfound.abyssal.core.Game
import com.taynotfound.abyssal.core.Hint
import com.taynotfound.abyssal.core.RoomType
import com.taynotfound.abyssal.core.Tile

/** Eine Sprechblase von Grubba Rotzahn, dem Berater. */
class AdvisorMsg(val id: String, val text: String, val hint: Hint = Hint.NONE, val action: String? = null)

/**
 * Führung durch das Spiel: Zu jedem Ziel erklärt Grubba, worum es geht und warum.
 * Dazu kommen einmalige Tipps, sobald eine Mechanik zum ersten Mal wichtig wird.
 */
object Tutorial {

    /** Ausführliche Erklärung zum Ziel mit diesem Index. */
    val objectiveTalk: List<String> = listOf(
        // 0 Tiefer!
        "Tiefer! Und weiter! Ich bin Grubba, dein Berater.\n\nUnser Bund lebt im Fels. Tippe unten auf Bauen und wähle Graben. Dann wische über die leuchtenden Felder links neben dem Herzstein. Die Wichtel schlagen sie frei, und jedes Feld bringt Basalt.",
        // 1 Pilzfarm
        "Gut gegraben! Jetzt brauchen wir Essen.\n\nBauen → Pilzfarm, dann über freien Boden wischen. Ein Raum arbeitet erst ab 9 Feldern. Größer ist besser! Die Pilzfarm erzeugt Nahrung für Anhänger und Kreaturen.",
        // 2 Hand
        "Du hast eine Hand, Hohepriester. Benutze sie!\n\nTippe einen Wichtel oder Goblin an: Ein Klaps treibt ihn an. Das kostet aber etwas Hingabe. Halte und ziehe eine Kreatur, um sie woanders abzusetzen. Wenn du sie neben Helden fallen lässt, taumeln die kurz.",
        // 3 Forschung
        "Der Bund lernt mit der Zeit. Forschungspunkte sammeln sich von selbst, mehr Wichtel bringen mehr Punkte.\n\nÖffne Forschung und wähle eine Technologie. Spitzhackenschliff macht das Graben schneller und führt zum Stollenbau. Wartest du? Oben rechts stellst du das Tempo auf 2× oder 3×.",
        // 4 Gebot
        "Ein Kult braucht Regeln! Im Kult-Menü kannst du Gebote verkünden.\n\nJedes Gebot hat einen Vorteil und einen Preis. Als Anwärter hast du einen Platz. Mit jedem Rang kommt ein weiterer dazu, bis zu fünf. Ränge bekommst du für erfüllte Ziele, Forschung und abgewehrte Wellen.",
        // 5 Brutkammer
        "Wir brauchen mehr Kämpfer! In einer Brutkammer (9 Felder) schlüpfen Goblins. Jeder kostet 10 Nahrung.\n\nIm Kreaturen-Menü legst du unter Brut fest, welcher Körper schlüpft: Rotzahn hält die Linie, Moosspäher schießt, Schlackenhand heilt.",
        // 6 erste Welle
        "Die Lichtwacht hat uns bemerkt! In weniger als einer Minute kommt sie durch das Tor oben. Oben siehst du die Zeit bis zur Welle.\n\nDeine Kreaturen kämpfen von selbst. Du hilfst mit Zaubern: Tippe in der Zauberleiste auf Funkensturm und dann auf die Helden. Fällt der Herzstein, ist alles verloren!",
        // 7 Gebäude
        "Die Stimmung der Anhänger ist unsere Wirtschaft. Sie setzt sich aus Hingabe und Furcht zusammen.\n\nSchenke und Gesangshalle heben die Hingabe, Mahnmal und Wachturm die Furcht. Der Wachturm schießt sogar auf Helden. Bauen → Bauten, dann ein Gangfeld antippen.",
        // 8 Stollenbau
        "Mit Stollenbau wird unser Lager zur Halle. Dann können wir Tempel und Fusionsaltar errichten.\n\nTipp: Wer 27 Felder Pilzfarm hat, erforscht Stollenbau für den halben Preis.",
        // 9 Fusion
        "Jetzt wird es spannend! Baue einen Fusionsaltar (9 Felder) und erforsche Erste Bindung.\n\nIm Kreaturen-Menü wählst du einen Goblin und gibst ihm Dämonen-Aspekte: Kopf, Arme, Rücken. Jeder Aspekt bringt Instabilität. Liegt sie über der Bindung des Kults, droht Chaos: ein zufälliger Vorteil – oder ein Makel.",
        // 10 Expedition
        "Unsere Zellen können die Oberwelt plündern, auch wenn du nicht da bist.\n\nIm Zellen-Menü wählst du ein Ziel, eine Haltung und bis zu drei Kreaturen. Sie kommen nach einigen Stunden mit Beute zurück. Plündern bringt mehr, ist aber gefährlicher.",
        // 11 Fallen
        "Fallen lenken und schwächen die Helden. Du brauchst eine Werkstatt (9 Felder) und die Forschung Fallenbau.\n\nStelle Fallen in den Gang, durch den die Helden kommen. Aber Vorsicht: Die Lichtwacht merkt sich, wo sie verletzt wurde, und sucht sich neue Wege!",
        // 12 Sieg
        "Halte durch bis zur fünften Welle! Dann kommt Bruder Aldric selbst mit seinem Paladin.\n\nVerschmelze starke Kreaturen, baue Fallen auf mehreren Wegen und spare Essenz für Zauber. Tiefer! Und weiter!",
    )

    class Tip(val id: String, val text: String, val hint: Hint = Hint.NONE, val check: (Game) -> Boolean)

    val tips: List<Tip> = listOf(
        Tip("wave_soon", "Achtung, die Welle ist gleich da! Stell deine Kreaturen nah an den Gang – mit der Hand kannst du sie hinziehen. Halte Essenz für Zauber bereit.", Hint.HAND) {
            it.secondsToWave in 0f..40f && it.waveIndex == 0
        },
        Tip("wave_start", "Sie sind da! Unten erscheint die Zauberleiste. Wähle einen Zauber und tippe auf die Helden. Schwere Rüstung (Schildritter) hält Hieb gut aus – Feuer und Dunkel nicht.") { it.heroes.isNotEmpty() },
        Tip("wounded", "Eine Kreatur ist verwundet. Keine Sorge: Nach der Welle ruht sie 30 Sekunden und ist dann wieder dabei.") { g -> g.creatures.any { it.state == com.taynotfound.abyssal.core.CreatureState.VERWUNDET && it.injuredUntilMs == 0L } },
        Tip("mood_low", "Die Stimmung sinkt! Unter 30 stehlen die Anhänger und laufen davon. Hebe die Hingabe mit Schenke, Gesangshalle oder einer reichlichen Ration – oder senke den Zehnt. Im Kult-Menü siehst du alles.", Hint.CULT) { it.mood < 36f },
        Tip("food", "Die Nahrung geht zur Neige! Ohne Essen sinkt die Hingabe schnell. Vergrößere die Pilzfarm oder stelle die Ration auf mager.", Hint.ROOMS) { it.food < 20f && it.foodRate() - it.foodUse() < 0f },
        Tip("storage", "Unser Lager ist voll! Mehr passt erst mit einer Schatzkammer hinein. Jedes Feld bringt 60 Platz.", Hint.ROOMS) { it.gold >= it.storage - 1f },
        Tip("fanatic", "Die Gemeinde ist fanatisch! Mehr Gold, stärkere Kreaturen – aber in der Nacht kann der Wahnsinn zuschlagen.") { it.fanatic },
        Tip("learned", "Die Lichtwacht lernt aus jeder Welle. Sie merkt sich, wo Helden verletzt wurden, und meidet diese Stellen. Im Menü zeigt dir der Späherbericht, was sie gelernt hat. Grabe zweite Wege und verteile Fallen!") { it.lichtwacht.wavesLearned >= 1 },
        Tip("rank", "Neuer Rang! Du hast einen weiteren Platz für ein Gebot. Schau im Kult-Menü vorbei.", Hint.CULT) { it.commandmentSlots >= 2 },
        Tip("altar", "Der Fusionsaltar steht! Im Kreaturen-Menü kannst du jetzt Goblins mit Dämonen-Aspekten verschmelzen.", Hint.CREATURES) { it.roomWorks(RoomType.ALTAR) },
        Tip("trade", "Die Eisenzunft handelt jetzt mit uns: Basalt gegen Gold, oder Gold für Zeit bis zur nächsten Welle. Kult → Handel.", Hint.CULT) { it.waveIndex >= 3 },
    )

    /** Felder, die das Spielfeld zum aktuellen Ziel hervorhebt. */
    fun highlightTiles(g: Game, start: Game): List<Int> {
        return when (g.objectiveIndex) {
            0 -> buildList {
                for (y in 19..22) for (x in 5..8) {
                    val i = g.idx(x, y)
                    if (g.tiles[i] == Tile.ROCK && !g.digMark[i]) add(i)
                }
            }
            1, 5 -> freeNewFloor(g, start).take(12)
            9 -> if (!g.roomWorks(RoomType.ALTAR) && g.settlementLevel >= 2) freeNewFloor(g, start).take(9) else emptyList()
            else -> emptyList()
        }
    }

    private fun freeNewFloor(g: Game, start: Game) = (0 until Game.W * Game.H).filter {
        g.tiles[it] == Tile.FLOOR && start.tiles[it] != Tile.FLOOR && g.room[it] < 0 && g.building[it] < 0 && g.trap[it] < 0
    }

    val handbook: List<Pair<String, String>> = listOf(
        "Ziel" to "Du bist die Stimme des Bundes der Tiefe. Baue unter dem Berg Karrak Ul einen Dungeon, halte deine Anhänger bei Laune und wehre fünf Wellen der Lichtwacht ab. Fällt der Herzstein, ist das Spiel verloren.",
        "Steuerung" to "• Hand (Standard): Kreatur oder Wichtel antippen = antreiben. Halten und ziehen = aufheben und woanders absetzen. Auf leerem Feld ziehen = Karte verschieben.\n• Zwei Finger: zoomen und verschieben.\n• Bauen: Werkzeug wählen, dann wischen (Graben, Räume) oder tippen (Bauten, Fallen).\n• Oben rechts: Tempo und Pause.",
        "Graben und Räume" to "Markierte Felsfelder schlagen die Wichtel frei. Jedes Feld bringt Basalt, manchmal auch Essenz. Räume malst du auf freien Boden. Sie arbeiten erst ab 9 Feldern, größere Räume arbeiten besser.\n\n• Pilzfarm: Nahrung\n• Brutkammer: neue Goblins\n• Schatzkammer: mehr Lagerplatz\n• Werkstatt: Fallen, Reparatur\n• Tempel (Halle): Essenz, Forschung, Hingabe\n• Fusionsaltar (Halle): Kreaturen-Fusion",
        "Kult und Stimmung" to "Hingabe (wie sehr sie glauben) und Furcht (wie sehr sie sich nicht trauen zu gehen) ergeben die Stimmung. Sie wirkt als Faktor auf Zehnt und Arbeit.\n\n• Unter 30: Unruhe. Anhänger stehlen und wandern ab.\n• 30 bis 70: Normalbetrieb.\n• Über 70: Fanatiker. Mehr Gold, stärkere Kreaturen, aber Wahnsinn möglich.\n\nHebel: Ration (mehr Essen = mehr Hingabe), Zehnt (mehr Gold = weniger Hingabe), Unterhaltungs- und Abschreckungsbauten.",
        "Die fünf Gebote" to "Gebote sind Regeln wie Politiken. Jedes hat einen Vorteil und einen Preis. Eine Verkündung kostet 10 Essenz, und pro Tag ist nur ein neues Gebot möglich. Ränge (Anwärter bis Hohepriester) öffnen bis zu fünf Plätze. Ansehen bekommst du für Ziele (+1), Forschung (+1) und abgewehrte Wellen (+2).",
        "Adern im Fels" to "Manche Felsfelder glitzern: Goldadern bringen beim Graben ${Balance.VEIN_GOLD.toInt()} Gold, violette Seelenkristalle ${Balance.VEIN_ESSENCE.toInt()} Essenz und nähren den Traum des Schläfers. Adern brauchen etwas länger. Beben legen neue frei.",
        "Veteranen" to "Kreaturen sammeln Erfahrung, wenn sie Helden treffen, töten oder (Schlackenhand) heilen. Stufen: Frischling, Veteran, Elite, Champion, Legende. Jede Stufe gibt +12 % Leben und Schaden, ab Elite zählen sie auf Expeditionen mehr. Goldene Sterne über dem Kopf zeigen die Stufe.",
        "Gemetzel" to "Fallen drei oder mehr Helden kurz hintereinander (je höchstens ${Balance.STREAK_SECONDS.toInt()} Sekunden Abstand), gibt es Bonusgold – je länger die Kette, desto mehr.",
        "Träume des Schläfers" to "Der violette Balken unter der oberen Leiste ist der Traum des Schläfers. Gefallene Helden, abgewehrte Wellen und Seelenkristalle füllen ihn. Ist er voll, wählst du einen von zwei dauerhaften Segen, etwa Blutdurst, Steinherz oder Goldregen.",
        "Besucher und Wendungen" to "Zwischen den Wellen kommen manchmal Besucher: ein Überläufer der Lichtwacht, ein Spitzel im Bund, Mortimer der Krämer, eine Pilgerin aus Hellbach, Vessa mit einem gefährlichen Angebot. Jede Wahl hat Folgen. Schließt du das Fenster, kommt die Frage etwas später wieder.",
        "Blutmond und Bruder Aldric" to "Färbt sich der Mond rot, sind die Helden des Tages zäher, aber jeder bringt doppelte Beute. In der letzten Welle kommt Bruder Aldric selbst: Sein Lichtstoß heilt Helden und versengt Kreaturen, unter halbem Leben schwört er Rache und wird schneller.",
        "Hand des Bundes" to "Ein Klaps treibt an: Wichtel arbeiten 15 Sekunden doppelt so schnell, Kreaturen kämpfen 10 Sekunden wütender. Das kostet 1,5 Hingabe und bringt etwas Furcht. Abgesetzte Kreaturen lassen Helden in der Nähe kurz taumeln.",
        "Kreaturen und Fusion" to "Goblin-Körper:\n• Rotzahn: Frontkämpfer, viel Leben\n• Moosspäher: Fernkämpfer, schnell\n• Schlackenhand: Unterstützer, heilt\n\nAm Fusionsaltar bekommen sie Dämonen-Aspekte, einen pro Slot (Kopf, Arme, Rücken). Jeder Aspekt hat Instabilität. Liegt die Summe über der Bindung des Kults, droht Chaos: Die Kreatur mutiert, zum Guten oder zum Schlechten.",
        "Kampf" to "Kämpfe laufen automatisch. Schadenstypen gegen Rüstung:\n• Hieb: gut gegen Leicht, schwach gegen Schwer und Geist\n• Feuer: gut gegen Schwer\n• Dunkel: gut gegen Geist (Priesterin)\n\nBesiegte Kreaturen sind verwundet und nach der Welle 30 Sekunden später wieder da.",
        "Die Lichtwacht lernt" to "Die Lichtwacht hat ein Gedächtnis. Jeder Treffer und jeder Tod eines Helden zeigt ihr, welche Felder gefährlich sind. Vorsichtige Helden (Bogenschützen, Priesterinnen) meiden diese Wege, mutige (Paladin) kaum.\n\nSie misst auch, welche Heldentypen am besten durchkommen, und schickt davon mehr als Verstärkung. Bogenschützen weichen Nahkämpfern aus, Priesterinnen bleiben hinter der Front, Verwundete ziehen sich zur Heilerin zurück.\n\nDer Späherbericht im Menü zeigt ihre Gefahrenkarte.",
        "Forschung" to "Zwölf Technologien in vier Ästen (Grabung, Kult, Fusion, Krieg) und drei Ären. Forschungspunkte kommen von Wichteln und Tempel. Stollenbau macht den Bund zur Halle, Wurzelbund zur Zitadelle.",
        "Expeditionen" to "Zellen aus bis zu drei Kreaturen plündern Hellbach (2 h), Sankt Lucan (4 h) oder Eisenmund (8 h). Das Ergebnis steht beim Aufbruch fest und lässt sich nicht durch Neustarts ändern. Die Beute eines Ziels wächst in 8 Stunden nach.\n\nWährend die App geschlossen ist, laufen Pilzfarm, Tempel und Zehnt mit halber Kraft weiter, höchstens 8 Stunden lang.",
    )
}
