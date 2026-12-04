package com.taynotfound.abyssal.core

/**
 * Ereignisse mit Wahl: Figuren tauchen auf, Wendungen passieren, und der Spieler entscheidet.
 * Eine Option liefert einen Fehlertext (z. B. zu wenig Gold) oder null, wenn sie gewählt wurde.
 */
class ChoiceOption(val label: String, val detail: String, val outcome: String, val apply: (Game) -> String?)

class Choice(
    val key: String, val title: String, val speaker: String, val portrait: String,
    val text: String, val options: List<ChoiceOption>,
)

class GameEvent(val key: String, val canFire: (Game) -> Boolean, val build: (Game) -> Choice)

object Events {
    private fun pay(g: Game, gold: Int = 0, basalt: Int = 0, essence: Int = 0, food: Int = 0): String? {
        if (g.gold < gold) return "Zu wenig Gold ($gold nötig)."
        if (g.basalt < basalt) return "Zu wenig Basalt ($basalt nötig)."
        if (g.essence < essence) return "Zu wenig Essenz ($essence nötig)."
        if (g.food < food) return "Zu wenig Nahrung ($food nötig)."
        g.gold -= gold; g.basalt -= basalt; g.essence -= essence; g.food -= food
        return null
    }

    val list: List<GameEvent> = listOf(
        GameEvent("ueberlaeufer", { it.waveIndex >= 2 }) { _ ->
            Choice(
                "ueberlaeufer", "Der Überläufer", "Tomas, Knappe der Lichtwacht", "knappe",
                "Zwischen den Gefallenen der letzten Welle regt sich einer. Ein junger Knappe, das Schwert weggeworfen.\n\n" +
                    "„Aldric hat uns gesagt, hier unten wohnen Ungeheuer. Ihr habt mich nicht getötet. Lasst mich bleiben – ich kämpfe für euch.“",
                listOf(
                    ChoiceOption("Aufnehmen", "Tomas kämpft als Überläufer (schwere Rüstung).", "Tomas zieht einen violetten Wappenrock über. Grubba beäugt ihn misstrauisch.") { g ->
                        val c = g.spawnCreature(Body.UEBERLAEUFER); c.xp = 60f; c.hp = c.maxHp; null
                    },
                    ChoiceOption("Dem Schläfer opfern", "+40 Essenz, +10 Furcht, −4 Hingabe", "Der Altar trinkt. Die Anhänger sehen weg.") { g ->
                        g.essence += 40f; g.fear += 10f; g.devotion -= 4f; null
                    },
                    ChoiceOption("Freilassen", "+10 Hingabe – aber er wird reden: nächste Welle +1 Held", "Tomas rennt zum Tor. Er wird erzählen, was er gesehen hat.") { g ->
                        g.devotion += 10f; g.extraHeroes += 1; null
                    },
                ),
            )
        },
        GameEvent("spitzel", { it.day >= 3 && it.waveIndex >= 1 }) { _ ->
            Choice(
                "spitzel", "Ein Spitzel im Bund", "Grubba Rotzahn", "grubba",
                "„Chef! Chef! Einer von uns schreibt Briefe nach oben! Mit Bildchen von unseren Gängen!“\n\nDer Verräter zittert vor dem Herzstein.",
                listOf(
                    ChoiceOption("Öffentlich bestrafen", "+12 Furcht, −6 Hingabe, −1 Anhänger", "Niemand schreibt mehr Briefe. Niemand lacht mehr beim Essen.") { g ->
                        g.fear += 12f; g.devotion -= 6f; g.followers = maxOf(1, g.followers - 1); null
                    },
                    ChoiceOption("Umdrehen (40 Gold)", "Er schickt falsche Karten: Die Lichtwacht vergisst, was sie gelernt hat.", "Die nächsten Briefe zeigen Gänge, die es nicht gibt.") { g ->
                        pay(g, gold = 40) ?: run { g.lichtwacht.danger.fill(0f); null }
                    },
                    ChoiceOption("Gewähren lassen", "Nichts passiert – vorerst. Nächste Welle +2 Knappen.", "Grubba schüttelt den Kopf. „Wie du meinst, Chef.“") { g ->
                        g.extraHeroes += 2; null
                    },
                ),
            )
        },
        GameEvent("haendler", { it.day >= 2 && it.day % 2 == 0 && "haendler_${it.day}" !in it.eventsSeen }) { _ ->
            Choice(
                "haendler", "Ein fahrender Krämer", "Mortimer Krähenfuß, Händler", "haendler",
                "Ein hagerer Mann mit einem Karren voller Krempel steht im Gang. Wie er durch das Tor kam, sagt er nicht.\n\n" +
                    "„Ah, Kundschaft! Ich handle mit allen. Licht, Schatten – Gold ist Gold.“",
                listOf(
                    ChoiceOption("Relikt kaufen", "120 Gold → 1 Relikt", "Mortimer wickelt einen Knochen in Samt. „Echt. Ziemlich echt.“") { pay(it, gold = 120) ?: run { it.relics++; null } },
                    ChoiceOption("Ein vernarbtes Ei", "80 Gold, 20 Nahrung → ein Goblin, der schon Veteran ist", "Das Ei bricht auf. Darin: ein Goblin mit Narben und schlechter Laune.") { gg ->
                        pay(gg, gold = 80, food = 20) ?: run {
                            val bodies = Body.entries.filter { it.hatchable }
                            val c = gg.spawnCreature(bodies[gg.rng.nextInt(bodies.size)]); c.xp = 60f; c.hp = c.maxHp; null
                        }
                    },
                    ChoiceOption("Basalt gegen Essenz", "60 Basalt → 30 Essenz", "„Steine! Wunderbar. Oben zahlen sie dafür ein Vermögen.“") { pay(it, basalt = 60) ?: run { it.essence += 30f; null } },
                    ChoiceOption("Weiterziehen lassen", "Er kommt in zwei Tagen wieder.", "Mortimer tippt an seinen Hut und verschwindet im Dunkel.") { null },
                ),
            )
        },
        GameEvent("pilgerin", { it.day >= 3 && it.mood >= 50f }) { _ ->
            Choice(
                "pilgerin", "Die Pilgerin", "Hanne aus Hellbach", "pilgerin",
                "Eine Frau aus dem Dorf Hellbach kniet am Tor. Sie hat Träume, sagt sie. Von einem, der unter dem Berg schläft.\n\n„Ich bin nicht allein. Wir sind viele.“",
                listOf(
                    ChoiceOption("Willkommen heißen", "+3 Anhänger, −20 Nahrung", "Hanne bringt zwei Freunde mit. Und ihren Hund.") { pay(it, food = 20) ?: run { it.followers += 3; null } },
                    ChoiceOption("Als Zunge zurückschicken", "Sie verrät die Vorratshäuser: Hellbach sofort wieder voll", "Hanne lächelt und geht zurück ins Dorf.") { g ->
                        g.lastRaidMs[ExpeditionTarget.HELLBACH.ordinal] = 0L; g.devotion += 3f; null
                    },
                    ChoiceOption("Fortjagen", "+5 Furcht", "Der Schläfer braucht keine Träumer. Nur Diener.") { it.fear += 5f; null },
                ),
            )
        },
        GameEvent("beben", { it.day >= 4 }) { _ ->
            Choice(
                "beben", "Der Schläfer wälzt sich", "Der Berg", "beben",
                "Ein Beben geht durch Karrak Ul. Staub rieselt, Fackeln fallen um. Wo die Wände reißen, glitzert es.",
                listOf(
                    ChoiceOption("Festhalten!", "Neue Adern im Fels, eine Falle wird verschüttet", "Als der Staub sich legt, schimmern neue Adern im Gestein.") { g -> g.quake(offering = false); null },
                    ChoiceOption("Opfergabe darbringen", "20 Essenz: neue Adern, nichts geht kaputt, Traum +20", "Der Schläfer seufzt zufrieden und dreht sich wieder um.") { g ->
                        pay(g, essence = 20) ?: run { g.quake(offering = true); g.addDream(20f); null }
                    },
                ),
            )
        },
        GameEvent("siegel", { it.waveIndex >= 4 }) { _ ->
            Choice(
                "siegel", "Das zweite Siegel", "Vessa, die Gebundene", "vessa",
                "Vessa steht vor dem Siegelstein, die Hand schon daran. „Ich kann ihn brechen. Der Schläfer bekäme einen Atemzug Macht zurück – und wir mit ihm.\n\n" +
                    "Aber Aldric wird es spüren. Er kommt dann nicht als Mensch. Er kommt als Strafe.“",
                listOf(
                    ChoiceOption("Brich das Siegel", "Sofort ein Traum des Schläfers, +80 Essenz, +15 Furcht – Aldric kommt 30 % stärker", "Ein Knacken, das man in den Zähnen spürt. Der Berg atmet ein.") { g ->
                        g.sealBroken = true; g.essence += 80f; g.fear += 15f; g.addDream(Balance.DREAM_MAX); null
                    },
                    ChoiceOption("Lass es ruhen", "+10 Hingabe", "„Klug“, sagt Vessa. „Oder feige. Das wird sich zeigen.“") { it.devotion += 10f; null },
                ),
            )
        },
    )

    fun byKey(key: String) = list.firstOrNull { it.key == key }
}
