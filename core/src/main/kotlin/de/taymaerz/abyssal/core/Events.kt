package de.taymaerz.abyssal.core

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
        if (g.gold < gold) return tr("Zu wenig Gold ($gold nötig).", "Not enough gold ($gold needed).")
        if (g.basalt < basalt) return tr("Zu wenig Basalt ($basalt nötig).", "Not enough basalt ($basalt needed).")
        if (g.essence < essence) return tr("Zu wenig Essenz ($essence nötig).", "Not enough essence ($essence needed).")
        if (g.food < food) return tr("Zu wenig Nahrung ($food nötig).", "Not enough food ($food needed).")
        g.gold -= gold; g.basalt -= basalt; g.essence -= essence; g.food -= food
        return null
    }

    val list: List<GameEvent> = listOf(
        GameEvent("ueberlaeufer", { it.waveIndex >= 2 }) { _ ->
            Choice(
                "ueberlaeufer", tr("Der Überläufer", "The Deserter"), tr("Tomas, Knappe der Lichtwacht", "Tomas, squire of the Lightwatch"), "knappe",
                tr("Zwischen den Gefallenen der letzten Welle regt sich einer. Ein junger Knappe, das Schwert weggeworfen.\n\n" +
                    "„Aldric hat uns gesagt, hier unten wohnen Ungeheuer. Ihr habt mich nicht getötet. Lasst mich bleiben – ich kämpfe für euch.“",
                    "Among the fallen of the last wave, one stirs. A young squire, sword thrown aside.\n\n" +
                    "“Aldric told us monsters live down here. You didn't kill me. Let me stay – I'll fight for you.”"),
                listOf(
                    ChoiceOption(tr("Aufnehmen", "Take him in"), tr("Tomas kämpft als Überläufer (schwere Rüstung).", "Tomas fights as a deserter (heavy armour)."),
                        tr("Tomas zieht einen violetten Wappenrock über. Grubba beäugt ihn misstrauisch.", "Tomas pulls on a violet tabard. Grubba eyes him suspiciously.")) { g ->
                        val c = g.spawnCreature(Body.UEBERLAEUFER); c.xp = 60f; c.hp = c.maxHp; null
                    },
                    ChoiceOption(tr("Dem Schläfer opfern", "Sacrifice him to the Sleeper"), tr("+40 Essenz, +10 Furcht, −4 Hingabe", "+40 essence, +10 fear, −4 devotion"),
                        tr("Der Altar trinkt. Die Anhänger sehen weg.", "The altar drinks. The followers look away.")) { g ->
                        g.essence += 40f; g.fear += 10f; g.devotion -= 4f; null
                    },
                    ChoiceOption(tr("Freilassen", "Let him go"), tr("+10 Hingabe – aber er wird reden: nächste Welle +1 Held", "+10 devotion – but he will talk: next wave +1 hero"),
                        tr("Tomas rennt zum Tor. Er wird erzählen, was er gesehen hat.", "Tomas runs for the gate. He will tell what he has seen.")) { g ->
                        g.devotion += 10f; g.extraHeroes += 1; null
                    },
                ),
            )
        },
        GameEvent("spitzel", { it.day >= 3 && it.waveIndex >= 1 }) { _ ->
            Choice(
                "spitzel", tr("Ein Spitzel im Bund", "A Spy in the Covenant"), "Grubba Rotzahn", "grubba",
                tr("„Chef! Chef! Einer von uns schreibt Briefe nach oben! Mit Bildchen von unseren Gängen!“\n\nDer Verräter zittert vor dem Herzstein.",
                    "“Boss! Boss! One of us is writing letters to the surface! With little drawings of our tunnels!”\n\nThe traitor trembles before the Heartstone."),
                listOf(
                    ChoiceOption(tr("Öffentlich bestrafen", "Punish him publicly"), tr("+12 Furcht, −6 Hingabe, −1 Anhänger", "+12 fear, −6 devotion, −1 follower"),
                        tr("Niemand schreibt mehr Briefe. Niemand lacht mehr beim Essen.", "Nobody writes letters any more. Nobody laughs at dinner any more.")) { g ->
                        g.fear += 12f; g.devotion -= 6f; g.followers = maxOf(1, g.followers - 1); null
                    },
                    ChoiceOption(tr("Umdrehen (40 Gold)", "Turn him (40 gold)"), tr("Er schickt falsche Karten: Die Lichtwacht vergisst, was sie gelernt hat.", "He sends false maps: the Lightwatch forgets what it has learned."),
                        tr("Die nächsten Briefe zeigen Gänge, die es nicht gibt.", "The next letters show tunnels that don't exist.")) { g ->
                        pay(g, gold = 40) ?: run { g.lichtwacht.danger.fill(0f); null }
                    },
                    ChoiceOption(tr("Gewähren lassen", "Let it be"), tr("Nichts passiert – vorerst. Nächste Welle +2 Knappen.", "Nothing happens – for now. Next wave +2 squires."),
                        tr("Grubba schüttelt den Kopf. „Wie du meinst, Chef.“", "Grubba shakes his head. “If you say so, boss.”")) { g ->
                        g.extraHeroes += 2; null
                    },
                ),
            )
        },
        GameEvent("haendler", { it.day >= 2 && it.day % 2 == 0 && "haendler_${it.day}" !in it.eventsSeen }) { _ ->
            Choice(
                "haendler", tr("Ein fahrender Krämer", "A Travelling Trader"), tr("Mortimer Krähenfuß, Händler", "Mortimer Crowfoot, trader"), "haendler",
                tr("Ein hagerer Mann mit einem Karren voller Krempel steht im Gang. Wie er durch das Tor kam, sagt er nicht.\n\n" +
                    "„Ah, Kundschaft! Ich handle mit allen. Licht, Schatten – Gold ist Gold.“",
                    "A gaunt man with a cart full of junk stands in the corridor. How he got through the gate, he won't say.\n\n" +
                    "“Ah, customers! I trade with everyone. Light, shadow – gold is gold.”"),
                listOf(
                    ChoiceOption(tr("Relikt kaufen", "Buy a relic"), tr("120 Gold → 1 Relikt", "120 gold → 1 relic"),
                        tr("Mortimer wickelt einen Knochen in Samt. „Echt. Ziemlich echt.“", "Mortimer wraps a bone in velvet. “Genuine. Fairly genuine.”")) { pay(it, gold = 120) ?: run { it.relics++; null } },
                    ChoiceOption(tr("Ein vernarbtes Ei", "A scarred egg"), tr("80 Gold, 20 Nahrung → ein Goblin, der schon Veteran ist", "80 gold, 20 food → a goblin that's already a veteran"),
                        tr("Das Ei bricht auf. Darin: ein Goblin mit Narben und schlechter Laune.", "The egg cracks open. Inside: a goblin with scars and a bad temper.")) { gg ->
                        pay(gg, gold = 80, food = 20) ?: run {
                            val bodies = Body.entries.filter { it.hatchable }
                            val c = gg.spawnCreature(bodies[gg.rng.nextInt(bodies.size)]); c.xp = 60f; c.hp = c.maxHp; null
                        }
                    },
                    ChoiceOption(tr("Basalt gegen Essenz", "Basalt for essence"), tr("60 Basalt → 30 Essenz", "60 basalt → 30 essence"),
                        tr("„Steine! Wunderbar. Oben zahlen sie dafür ein Vermögen.“", "“Stones! Marvellous. Up top they pay a fortune for these.”")) { pay(it, basalt = 60) ?: run { it.essence += 30f; null } },
                    ChoiceOption(tr("Weiterziehen lassen", "Send him on his way"), tr("Er kommt in zwei Tagen wieder.", "He'll be back in two days."),
                        tr("Mortimer tippt an seinen Hut und verschwindet im Dunkel.", "Mortimer tips his hat and vanishes into the dark.")) { null },
                ),
            )
        },
        GameEvent("pilgerin", { it.day >= 3 && it.mood >= 50f }) { _ ->
            Choice(
                "pilgerin", tr("Die Pilgerin", "The Pilgrim"), tr("Hanne aus Hellbach", "Hanne of Hellbach"), "pilgerin",
                tr("Eine Frau aus dem Dorf Hellbach kniet am Tor. Sie hat Träume, sagt sie. Von einem, der unter dem Berg schläft.\n\n„Ich bin nicht allein. Wir sind viele.“",
                    "A woman from the village of Hellbach kneels at the gate. She has dreams, she says. Of someone who sleeps beneath the mountain.\n\n“I am not alone. We are many.”"),
                listOf(
                    ChoiceOption(tr("Willkommen heißen", "Welcome her"), tr("+3 Anhänger, −20 Nahrung", "+3 followers, −20 food"),
                        tr("Hanne bringt zwei Freunde mit. Und ihren Hund.", "Hanne brings two friends. And her dog.")) { pay(it, food = 20) ?: run { it.followers += 3; null } },
                    ChoiceOption(tr("Als Zunge zurückschicken", "Send her back as an informant"), tr("Sie verrät die Vorratshäuser: Hellbach sofort wieder voll", "She gives away the storehouses: Hellbach fully stocked again"),
                        tr("Hanne lächelt und geht zurück ins Dorf.", "Hanne smiles and walks back to the village.")) { g ->
                        g.lastRaidMs[ExpeditionTarget.HELLBACH.ordinal] = 0L; g.devotion += 3f; null
                    },
                    ChoiceOption(tr("Fortjagen", "Chase her off"), tr("+5 Furcht", "+5 fear"),
                        tr("Der Schläfer braucht keine Träumer. Nur Diener.", "The Sleeper needs no dreamers. Only servants.")) { it.fear += 5f; null },
                ),
            )
        },
        GameEvent("beben", { it.day >= 4 }) { _ ->
            Choice(
                "beben", tr("Der Schläfer wälzt sich", "The Sleeper Stirs"), tr("Der Berg", "The Mountain"), "beben",
                tr("Ein Beben geht durch Karrak Ul. Staub rieselt, Fackeln fallen um. Wo die Wände reißen, glitzert es.",
                    "A quake runs through Karrak Ul. Dust trickles, torches topple. Where the walls crack, something glitters."),
                listOf(
                    ChoiceOption(tr("Festhalten!", "Hold on!"), tr("Neue Adern im Fels, eine Falle wird verschüttet", "New veins in the rock, one trap gets buried"),
                        tr("Als der Staub sich legt, schimmern neue Adern im Gestein.", "As the dust settles, new veins shimmer in the stone.")) { g -> g.quake(offering = false); null },
                    ChoiceOption(tr("Opfergabe darbringen", "Make an offering"), tr("20 Essenz: neue Adern, nichts geht kaputt, Traum +20", "20 essence: new veins, nothing breaks, dream +20"),
                        tr("Der Schläfer seufzt zufrieden und dreht sich wieder um.", "The Sleeper sighs contentedly and turns over again.")) { g ->
                        pay(g, essence = 20) ?: run { g.quake(offering = true); g.addDream(20f); null }
                    },
                ),
            )
        },
        GameEvent("erdbeben", { it.day >= 2 && "erdbeben" !in it.eventsSeen }) { _ ->
            Choice(
                "erdbeben", tr("Ein Beben erschüttert den Berg", "A Quake Shakes the Mountain"), tr("Der Berg", "The Mountain"), "beben",
                tr("Steine fallen von der Decke. Ein Stollen knirscht, der Herzstein zittert. Es bleibt keine Zeit für zwei Opfergaben.",
                    "Stones fall from the ceiling. A tunnel groans, the Heartstone shudders. There is no time for two offerings."),
                listOf(
                    ChoiceOption(tr("Festhalten!", "Hold on!"), tr("−40 Basalt, Herzstein −30, aber neue Adern im Fels", "−40 basalt, Heartstone −30, but new veins in the rock"),
                        tr("Als der Staub sich legt, glitzert es in den Rissen.", "As the dust settles, something glitters in the cracks.")) { g ->
                        g.basalt = (g.basalt - 40f).coerceAtLeast(0f)
                        g.heartHp = maxOf(1f, g.heartHp - 30f)
                        g.quake(offering = true)
                        null
                    },
                    ChoiceOption(tr("Dem Schläfer opfern (30 Essenz)", "Sacrifice to the Sleeper (30 essence)"), tr("Neue Adern, kein Schaden am Herzstein", "New veins, no damage to the Heartstone"),
                        tr("Der Berg atmet aus. Die Decke hält.", "The mountain breathes out. The ceiling holds.")) { g ->
                        pay(g, essence = 30) ?: run { g.quake(offering = true); null }
                    },
                ),
            )
        },
        GameEvent("soeldner", { it.day >= 3 && it.gold >= 120f && "soeldner" !in it.eventsSeen }) { g ->
            val f = rivalFactions(g.faction).first()
            Choice(
                "soeldner", tr("Söldner am Tor", "Mercenaries at the Gate"), tr("Eine Stimme hinter dem Tor", "A voice behind the gate"), "haendler",
                tr("Drei Gestalten warten am Oberwelttor. Sie tragen die Farben des ${f.label} und wollen nur Gold – keine Fragen.",
                    "Three figures wait at the surface gate. They wear the colours of the ${f.label} and want only gold – no questions."),
                listOf(
                    ChoiceOption(tr("Anheuern (120 Gold)", "Hire them (120 gold)"), tr("Zwei Einheiten der ${f.label} kämpfen für dich", "Two units of the ${f.label} fight for you"),
                        tr("Die Söldner zählen ihr Gold und stellen sich neben den Herzstein.", "The mercenaries count their gold and take their place beside the Heartstone.")) { g ->
                        pay(g, gold = 120) ?: run {
                            val body = rosterOf(f).firstOrNull { it.tier == 1 } ?: rosterOf(f).first()
                            repeat(2) { g.spawnCreature(body) }
                            null
                        }
                    },
                    ChoiceOption(tr("Wegschicken", "Send them away"), tr("+6 Furcht", "+6 fear"),
                        tr("Sie gehen. Einer spuckt aus, bevor das Tor zufällt.", "They leave. One spits before the gate closes.")) { g ->
                        g.fear += 6f; null
                    },
                ),
            )
        },
        GameEvent("siegel", { it.waveIndex >= 4 }) { _ ->
            Choice(
                "siegel", tr("Das zweite Siegel", "The Second Seal"), tr("Vessa, die Gebundene", "Vessa the Bound"), "vessa",
                tr("Vessa steht vor dem Siegelstein, die Hand schon daran. „Ich kann ihn brechen. Der Schläfer bekäme einen Atemzug Macht zurück – und wir mit ihm.\n\n" +
                    "Aber Aldric wird es spüren. Er kommt dann nicht als Mensch. Er kommt als Strafe.“",
                    "Vessa stands before the sealstone, her hand already on it. “I can break it. The Sleeper would regain a breath of power – and we with him.\n\n" +
                    "But Aldric will feel it. Then he won't come as a man. He will come as punishment.”"),
                listOf(
                    ChoiceOption(tr("Brich das Siegel", "Break the seal"), tr("Sofort ein Traum des Schläfers, +80 Essenz, +15 Furcht – Aldric kommt 30 % stärker", "An instant dream of the Sleeper, +80 essence, +15 fear – Aldric comes 30 % stronger"),
                        tr("Ein Knacken, das man in den Zähnen spürt. Der Berg atmet ein.", "A crack you feel in your teeth. The mountain breathes in.")) { g ->
                        g.sealBroken = true; g.essence += 80f; g.fear += 15f; g.addDream(Balance.DREAM_MAX); null
                    },
                    ChoiceOption(tr("Lass es ruhen", "Leave it be"), tr("+10 Hingabe", "+10 devotion"),
                        tr("„Klug“, sagt Vessa. „Oder feige. Das wird sich zeigen.“", "“Wise,” says Vessa. “Or cowardly. We shall see.”")) { it.devotion += 10f; null },
                ),
            )
        },
    )

    fun byKey(key: String) = list.firstOrNull { it.key == key } ?: Animal.events.firstOrNull { it.key == key }
}
