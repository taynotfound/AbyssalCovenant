package de.taymaerz.abyssal.core

/**
 * Dreißig Tiere, die als Ereignisse auftauchen. Jedes lässt sich zähmen (es bleibt als Gefährte und bringt einen
 * dauerhaften Vorteil), jagen (sofortige Beute) oder ziehen lassen (ein wenig Hingabe).
 * [biome] null: das Tier kommt überall vor; sonst nur, wenn das eigene Gebiet dieses Biom hat.
 */
enum class Animal(
    private val labelRaw: String,
    private val storyRaw: String,
    val biome: Biome?,
    val look: Body,
    val tameFood: Int,
    val tameEssence: Int,
    val mods: Mods,
    private val perkRaw: String,
    val hunt: Yield,
    val huntAmount: Int,
) {
    HOEHLENBAER("Höhlenbär|Cave Bear", "Ein Bär, so groß wie ein Fass, schnüffelt an den Vorräten.|A bear as big as a barrel sniffs at the stores.",
        Biome.MOOS, Body.TIER_BAERENSCHAMANE, 40, 0, Mods(creatureDamage = 0.05f), "Kreaturen +5 % Schaden|Creatures +5 % damage", Yield.FOOD, 60),
    RIESENFLEDERMAUS("Riesenfledermaus|Giant Bat", "Flügel wie Segel verdunkeln den Gang.|Wings like sails darken the tunnel.",
        Biome.TROPFSTEIN, Body.GARG_FLEDERMAUS, 25, 0, Mods(expedition = 0.05f), "Expeditionen +5 %|Expeditions +5 %", Yield.FOOD, 25),
    BLINDSALAMANDER("Blindsalamander|Blind Salamander", "Ein weißer Salamander, lang wie ein Mann, liegt am Ufer.|A white salamander, long as a man, lies on the shore.",
        Biome.SEE, Body.LOVE_TIEFENWESEN, 20, 10, Mods(essence = 0.05f), "Essenz +5 %|Essence +5 %", Yield.ESSENCE, 30),
    GROTTENWOLF("Grottenwolf|Grotto Wolf", "Ein Rudel heult im Eis. Der Leitwolf kommt näher.|A pack howls in the ice. The alpha comes closer.",
        Biome.EIS, Body.NORD_FENRISWOLF, 35, 0, Mods(creatureDamage = 0.05f), "Kreaturen +5 % Schaden|Creatures +5 % damage", Yield.FOOD, 40),
    SANDWURM("Sandwurm|Sandworm", "Der Boden bebt. Ein Wurm, dick wie ein Stollen, bricht durch.|The ground shakes. A worm as thick as a gallery breaks through.",
        Biome.SANDSTEIN, Body.DRACH_LINDWURM, 50, 0, Mods(dig = 0.1f), "Graben +10 %|Digging +10 %", Yield.BASALT, 60),
    GLUTECHSE("Glutechse|Ember Lizard", "Eine Echse mit glühenden Schuppen wärmt sich am Herzstein.|A lizard with glowing scales warms itself at the Heartstone.",
        Biome.HOELLE, Body.DRACH_BRUT, 20, 15, Mods(essence = 0.06f), "Essenz +6 %|Essence +6 %", Yield.ESSENCE, 35),
    KRISTALLHIRSCH("Kristallhirsch|Crystal Stag", "Ein Hirsch mit einem Geweih aus Kristall steht reglos im Gang.|A stag with antlers of crystal stands still in the tunnel.",
        Biome.KERN, Body.LEG_EINHORN, 30, 20, Mods(research = 0.06f), "Forschung +6 %|Research +6 %", Yield.GOLD, 50),
    RIESENSPINNE("Riesenspinne|Giant Spider", "Netze so dick wie Seile spannen sich über die Decke.|Webs as thick as ropes span the ceiling.",
        Biome.TROPFSTEIN, Body.GRABSPINNE, 30, 0, Mods(creatureDamage = 0.04f, fear = 0.01f), "Kreaturen +4 % Schaden, +Furcht|Creatures +4 % damage, +fear", Yield.ESSENCE, 25),
    HOEHLENLUCHS("Höhlenluchs|Cave Lynx", "Zwei gelbe Augen beobachten deine Wichtel.|Two yellow eyes watch your imps.",
        Biome.MOOS, Body.TIER_LOEWENMENSCH, 25, 0, Mods(expedition = 0.06f), "Expeditionen +6 %|Expeditions +6 %", Yield.FOOD, 20),
    PANZERKROETE("Panzerkröte|Armoured Toad", "Eine Kröte, groß wie ein Schild, sitzt im Tümpel.|A toad as big as a shield sits in the pool.",
        Biome.TUEMPEL, Body.HUHN_RIESENKAPAUN, 20, 0, Mods(food = 0.06f), "Nahrung +6 %|Food +6 %", Yield.FOOD, 30),
    MAMMUTKALB("Mammutkalb|Mammoth Calf", "Ein zotteliges Kalb hat sich ins Eis verirrt und friert.|A shaggy calf has strayed into the ice and is freezing.",
        Biome.EIS, Body.INDIEN_ELEFANT, 40, 0, Mods(work = 0.05f), "Arbeit +5 %|Work +5 %", Yield.FOOD, 70),
    FEUERKAEFER("Feuerkäferschwarm|Fire Beetle Swarm", "Tausende glühende Käfer krabbeln über die Wände.|Thousands of glowing beetles crawl over the walls.",
        Biome.HOELLE, Body.GREM_FUNKENSCHLOSSER, 15, 10, Mods(fear = 0.02f, essence = 0.03f), "+Furcht, Essenz +3 %|+fear, essence +3 %", Yield.ESSENCE, 20),
    HOEHLENADLER("Höhlenadler|Cave Eagle", "Ein Adler kreist unter der Höhlendecke – wie kam er herein?|An eagle circles beneath the cave roof – how did it get in?",
        null, Body.INDIEN_GARUDA, 30, 0, Mods(expedition = 0.05f), "Expeditionen +5 %|Expeditions +5 %", Yield.FOOD, 20),
    SCHATTENPANTHER("Schattenpanther|Shadow Panther", "Etwas Schwarzes gleitet von Schatten zu Schatten.|Something black glides from shadow to shadow.",
        Biome.KERN, Body.TIER_WOLFSMENSCH, 40, 10, Mods(creatureDamage = 0.06f), "Kreaturen +6 % Schaden|Creatures +6 % damage", Yield.GOLD, 40),
    RIESENSCHILDKROETE("Riesenschildkröte|Giant Tortoise", "Ein Panzer wie ein Felsen treibt am Ufer.|A shell like a boulder drifts at the shore.",
        Biome.SEE, Body.GOLEM_LEHM, 35, 0, Mods(followerCap = 2), "+2 Anhängerplätze|+2 follower slots", Yield.FOOD, 50),
    GRUBENPONY("Grubenpony|Pit Pony", "Ein kleines Pferd, blind und geduldig, zieht einen leeren Karren.|A small horse, blind and patient, pulls an empty cart.",
        Biome.SANDSTEIN, Body.MAER_KATER, 25, 0, Mods(work = 0.06f), "Arbeit +6 %|Work +6 %", Yield.FOOD, 35),
    TIEFSEEOTTER("Tiefseeotter|Deep Otter", "Ein Otter spielt mit einem Goldstück im Wasser.|An otter plays with a gold coin in the water.",
        Biome.SEE, Body.SLAW_DOMOWOI, 20, 0, Mods(food = 0.04f, devotion = 0.005f), "Nahrung +4 %, +Hingabe|Food +4 %, +devotion", Yield.GOLD, 15),
    MOOSZIEGE("Moosziege|Moss Goat", "Eine Ziege mit Moosfell meckert vor dem Lager.|A goat with mossy fur bleats in front of the store.",
        Biome.MOOS, Body.TIER_STIERMENSCH, 15, 0, Mods(food = 0.05f), "Nahrung +5 %|Food +5 %", Yield.FOOD, 30),
    SUMPFKROKODIL("Sumpfkrokodil|Swamp Crocodile", "Nur zwei Augen ragen aus dem Schlamm.|Only two eyes rise from the mud.",
        Biome.TUEMPEL, Body.INDIEN_MAKARA, 40, 0, Mods(creatureDamage = 0.05f), "Kreaturen +5 % Schaden|Creatures +5 % damage", Yield.FOOD, 45),
    GLUEHWURMKOENIGIN("Glühwurmkönigin|Glowworm Queen", "Eine Königin, deren Licht alle Gänge erhellt.|A queen whose light brightens every tunnel.",
        Biome.TROPFSTEIN, Body.LIEBE_NYMPHE, 10, 20, Mods(devotion = 0.01f), "+Hingabe|+devotion", Yield.ESSENCE, 25),
    STEINBOCK("Steinbock|Ibex", "Ein Steinbock klettert senkrecht die Wand hinauf.|An ibex climbs straight up the wall.",
        Biome.KERN, Body.TIER_STIERMENSCH, 25, 0, Mods(dig = 0.08f), "Graben +8 %|Digging +8 %", Yield.FOOD, 35),
    FROSTFUCHS("Frostfuchs|Frost Fox", "Ein weißer Fuchs stiehlt glitzernde Dinge.|A white fox steals glittering things.",
        Biome.EIS, Body.JAPAN_KITSUNE, 20, 0, Mods(gold = 0.05f), "Gold +5 %|Gold +5 %", Yield.GOLD, 20),
    HOELLENRABE("Höllenrabe|Hell Raven", "Ein Rabe mit glühenden Augen spricht ein Wort.|A raven with glowing eyes speaks a word.",
        Biome.HOELLE, Body.TAUBE_PRIESTER, 15, 10, Mods(research = 0.05f), "Forschung +5 %|Research +5 %", Yield.ESSENCE, 15),
    WUEHLMAUSKOLONIE("Wühlmauskolonie|Vole Colony", "Hunderte Wühlmäuse graben Gänge neben deinen.|Hundreds of voles dig tunnels beside yours.",
        Biome.SANDSTEIN, Body.GREM_SCHRAUBER, 20, 0, Mods(dig = 0.06f), "Graben +6 %|Digging +6 %", Yield.FOOD, 20),
    HOEHLENKATZE("Höhlenkatze|Cave Cat", "Eine Katze sitzt auf dem Goldhaufen, als gehöre er ihr.|A cat sits on the gold pile as if it owned it.",
        null, Body.MAER_KATER, 10, 0, Mods(gold = 0.04f), "Gold +4 %|Gold +4 %", Yield.FOOD, 5),
    NEBELREH("Nebelreh|Mist Deer", "Ein Reh aus Nebel, halb da, halb nicht.|A deer of mist, half here, half not.",
        Biome.MOOS, Body.ELF_STERNENSAENGER, 15, 10, Mods(devotion = 0.01f), "+Hingabe|+devotion", Yield.ESSENCE, 20),
    RIESENAAL("Riesenaal|Giant Eel", "Ein Aal, länger als drei Wichtel, windet sich im See.|An eel longer than three imps writhes in the lake.",
        Biome.SEE, Body.SLAW_ZMEY, 25, 0, Mods(essence = 0.04f), "Essenz +4 %|Essence +4 %", Yield.FOOD, 45),
    SCHLAMMSAU("Schlammsau|Mud Sow", "Eine Sau wälzt sich grunzend im Tümpel.|A sow wallows grunting in the pool.",
        Biome.TUEMPEL, Body.ORK_WILDORK, 20, 0, Mods(food = 0.08f), "Nahrung +8 %|Food +8 %", Yield.FOOD, 50),
    KRISTALLSKORPION("Kristallskorpion|Crystal Scorpion", "Sein Stachel ist ein Seelenkristall.|Its sting is a soul crystal.",
        Biome.KERN, Body.GNOM_AUTOMATON, 20, 25, Mods(fusionCost = -0.1f), "Fusion 10 % billiger|Fusion 10 % cheaper", Yield.ESSENCE, 40),
    TIEFENEULE("Eule der Tiefe|Owl of the Deep", "Eine alte Eule landet auf dem Herzstein und sieht dich an.|An old owl lands on the Heartstone and looks at you.",
        null, Body.TAUBE_BRIEF, 15, 10, Mods(research = 0.06f), "Forschung +6 %|Research +6 %", Yield.ESSENCE, 10);

    val label: String get() = bi(labelRaw)
    val story: String get() = bi(storyRaw)
    val perk: String get() = bi(perkRaw)
    val key: String get() = "tier_" + name.lowercase()

    companion object {
        fun byKey(k: String) = entries.firstOrNull { it.key == k }

        private fun give(g: Game, y: Yield, n: Int) {
            when (y) {
                Yield.GOLD -> g.gold += n
                Yield.FOOD -> g.food += n
                Yield.ESSENCE -> g.essence += n
                Yield.BASALT -> g.basalt += n
                Yield.RESEARCH -> g.research += n
                Yield.DEVOTION -> g.devotion += n
            }
        }

        /** Die dreißig Tier-Ereignisse. */
        val events: List<GameEvent> by lazy {
            entries.map { a ->
                GameEvent(a.key, { g -> g.day >= 2 && (a.biome == null || g.hasBiome(a.biome)) }) { _ ->
                    val cost = listOfNotNull(
                        a.tameFood.takeIf { it > 0 }?.let { tr("$it Nahrung", "$it food") },
                        a.tameEssence.takeIf { it > 0 }?.let { tr("$it Essenz", "$it essence") },
                    ).joinToString(", ")
                    Choice(
                        a.key, a.label, (a.biome?.label ?: tr("Aus der Tiefe", "From the deep")), "animal:" + a.name,
                        a.story,
                        listOf(
                            ChoiceOption(tr("Zähmen ($cost)", "Tame it ($cost)"), tr("Bleibt als Gefährte: ${a.perk}", "Stays as a companion: ${a.perk}"),
                                tr("${a.label} bleibt. Die Wichtel geben ihm einen Namen.", "${a.label} stays. The imps give it a name.")) { g ->
                                when {
                                    g.food < a.tameFood -> tr("Zu wenig Nahrung (${a.tameFood} nötig).", "Not enough food (${a.tameFood} needed).")
                                    g.essence < a.tameEssence -> tr("Zu wenig Essenz (${a.tameEssence} nötig).", "Not enough essence (${a.tameEssence} needed).")
                                    else -> { g.food -= a.tameFood; g.essence -= a.tameEssence; g.pets += a; null }
                                }
                            },
                            ChoiceOption(tr("Jagen", "Hunt it"), tr("+${a.huntAmount} ${a.hunt.label}", "+${a.huntAmount} ${a.hunt.label}"),
                                tr("Die Jagd ist kurz. Heute gibt es reichlich.", "The hunt is short. Today there is plenty.")) { g ->
                                give(g, a.hunt, a.huntAmount); null
                            },
                            ChoiceOption(tr("Ziehen lassen", "Let it go"), tr("+3 Hingabe", "+3 devotion"),
                                tr("Das Tier verschwindet in der Tiefe. Die Anhänger sehen ihm lange nach.", "The animal vanishes into the deep. The followers watch it for a long time.")) { g ->
                                g.devotion += 3f; null
                            },
                        ),
                    )
                }
            }
        }
    }
}

/** Hat das eigene Gebiet ein bestimmtes Biom? */
fun Game.hasBiome(b: Biome): Boolean {
    val open = openedFloors()
    for (i in 0 until W * H) if (biome[i].toInt() == b.ordinal && own(i % W, i / W) && open[floorOf(i / W)]) return true
    return false
}
