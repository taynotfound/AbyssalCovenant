package com.taynotfound.abyssal.core

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Die Markthalle: ein Marktplatz anderer Kulte und Sammler, wie die große Handelshalle
 * anderer Spiele. Hier werden **Artefakte** gehandelt, die man über viele Tage sammelt,
 * und **Söldner** fremder Fraktionen angeboten.
 *
 * Alles läuft ohne Netzwerk: Die Angebote stammen aus einem festen Vorrat an Namen und
 * werden täglich neu ausgewürfelt. Wer etwas sucht, stellt ein **Gesuch** mit eigenem
 * Preis; wer etwas loswerden will, nimmt ein **Angebot aus der Post** an.
 */
enum class Rarity(private val labelRaw: String, val color: Int) {
    GEWOEHNLICH("Gewöhnlich|Common", 0xFFBFB0A0.toInt()),
    SELTEN("Selten|Rare", 0xFF6FA0D8.toInt()),
    KOSTBAR("Kostbar|Precious", 0xFFA986D8.toInt()),
    MYTHISCH("Mythisch|Mythic", 0xFFE8B04A.toInt());

    val label: String get() = bi(labelRaw)
}

/**
 * Ein sammelbares Artefakt. Solange es in der Schatzkammer liegt, wirkt sein Vorteil
 * dauerhaft (siehe [Game.mods]); verkauft man es, ist der Vorteil wieder fort.
 */
enum class Artifact(
    private val nameRaw: String,
    val rarity: Rarity,
    /** Grundwert in Gold; der Tagespreis schwankt darum. */
    val value: Int,
    val mods: Mods,
    private val infoRaw: String,
) {
    // ---------- Gewöhnlich ----------
    SCHERBE(
        "Scherbe des Risses|Shard of the Rift", Rarity.GEWOEHNLICH, 180, Mods(creatureDamage = 0.04f),
        "Ein glassplitterndes Stück des gebrochenen Siegels. Es summt, wenn Helden nahen.|A glassy splinter of the broken seal. It hums when heroes approach.",
    ),
    KRONJUWEL(
        "Goblin-Kronjuwel|Goblin Crown Jewel", Rarity.GEWOEHNLICH, 180, Mods(gold = 0.05f),
        "Aus der Krone eines Goblin-Königs, der genau einen Tag regierte.|From the crown of a goblin king who reigned for exactly one day.",
    ),
    PILZIDOL(
        "Pilzstein-Idol|Mushroom Stone Idol", Rarity.GEWOEHNLICH, 180, Mods(food = 0.06f),
        "Ein speckiger Stein in Pilzform. Die Anhänger beten ihn an, die Pilze wachsen trotzdem.|A greasy stone shaped like a mushroom. The followers pray to it; the mushrooms grow anyway.",
    ),
    KNOCHENFLOETE(
        "Knochenflöte|Bone Flute", Rarity.GEWOEHNLICH, 190, Mods(devotion = 0.05f),
        "Wer darauf spielt, glaubt für einen Moment an etwas. Genau das ist der Zweck.|Whoever plays it believes in something for a moment. That is precisely the point.",
    ),
    ZAHNRAD(
        "Zahnrad aus Schrott|Gear from Scrap", Rarity.GEWOEHNLICH, 190, Mods(dig = 0.08f),
        "Ein Gremlin hat es verloren, ein Wichtel hat es gefunden. Jetzt gräbt es mit.|A gremlin lost it, an imp found it. Now it digs along.",
    ),
    SEELEKRISTALL(
        "Kleiner Seelenkristall|Small Soul Crystal", Rarity.GEWOEHNLICH, 200, Mods(essence = 0.06f),
        "Ein abgebrochener Splitter aus einer Ader. Er flüstert Zahlen.|A fractured splinter from a vein. It whispers numbers.",
    ),
    LATERNE(
        "Messinglaterne|Brass Lantern", Rarity.GEWOEHNLICH, 200, Mods(research = 0.08f),
        "Brennt ohne Öl und ohne Flamme. Die Gelehrten streiten, die Wichtel arbeiten.|Burns without oil and without a flame. The scholars argue, the imps work.",
    ),
    WETZSTEIN(
        "Wetzstein der Wache|Watchstone", Rarity.GEWOEHNLICH, 210, Mods(creatureDamage = 0.03f, fear = 0.03f),
        "Die erste Wache hat ihre Klinge daran geschärft, die zweite ihre Zähne.|The first watch sharpened its blade on it, the second its teeth.",
    ),

    // ---------- Selten ----------
    TIEFENAUGE(
        "Auge aus Tiefenglas|Deep-Glass Eye", Rarity.SELTEN, 450, Mods(essence = 0.12f),
        "Man soll darin die eigene Zukunft sehen. Meistens sieht man nur sich selbst blinzeln.|They say you can see your own future in it. Mostly you see yourself blink.",
    ),
    RUNENSTEIN(
        "Runenstein des Schläfers|Sleeper's Runestone", Rarity.SELTEN, 450, Mods(binding = 1),
        "Ein Stein mit einer Kerbe zu viel. Der Altar arbeitet besser, wenn er daneben liegt.|A stone with one notch too many. The altar works better with it lying nearby.",
    ),
    KETTE(
        "Kette der Gefallenen|Chain of the Fallen", Rarity.SELTEN, 470, Mods(expedition = 0.10f),
        "Jedes Glied trägt einen Namen. Die Zellen kommen damit besser zurück.|Every link bears a name. The cells come back better with it.",
    ),
    GRABKRONE(
        "Grabkrone|Grave Crown", Rarity.SELTEN, 480, Mods(followerCap = 3),
        "Wer sie trägt, wird nicht geliebt – aber niemand geht ihm aus dem Weg.|Whoever wears it is not loved – but nobody gets in their way.",
    ),
    GLUTKERN(
        "Glutkern|Ember Core", Rarity.SELTEN, 490, Mods(creatureDamage = 0.08f),
        "Er ist warm, wenn die Höhle kalt ist, und kalt, wenn sie brennt.|It is warm when the cave is cold and cold when it burns.",
    ),
    STERNENKARTE(
        "Sternenkarte|Star Chart", Rarity.SELTEN, 500, Mods(research = 0.15f),
        "Eine Karte des Himmels über dem Berg – mit einem Loch genau dort, wo die Sterne fehlen.|A chart of the sky above the mountain – with a hole exactly where the stars are missing.",
    ),

    // ---------- Kostbar ----------
    HERZSPLITTER(
        "Herzstein-Splitter|Heartstone Splinter", Rarity.KOSTBAR, 950, Mods(creatureDamage = 0.10f, fear = 0.04f),
        "Ein Stück vom Herzen des Berges. Es schlägt weiter, egal was man ihm antut.|A piece of the mountain's heart. It keeps beating, whatever is done to it.",
    ),
    SIEGELRING(
        "Siegelring der Lichtwacht|Lightwatch Signet", Rarity.KOSTBAR, 980, Mods(gold = 0.15f, research = 0.10f),
        "Bruder Aldric hätte ihn nicht verlieren sollen. Jetzt bezahlt ihn jemand anderes.|Brother Aldric should not have lost it. Now someone else pays for it.",
    ),
    MASKE(
        "Flüsternde Maske|Whispering Mask", Rarity.KOSTBAR, 1000, Mods(heroHeal = -0.15f, devotion = 0.06f),
        "Sie flüstert Unfreundliches über Priesterinnen. Die eigenen Anhänger stimmen zu.|It whispers unfriendly things about priestesses. Your own followers agree.",
    ),
    TIEFENPERLE(
        "Tiefenperle|Abyssal Pearl", Rarity.KOSTBAR, 1050, Mods(essence = 0.25f),
        "Gewachsen um den Schlaf eines Dings, das nie ganz wach werden wollte.|Grown around the sleep of something that never quite wanted to wake.",
    ),

    // ---------- Mythisch ----------
    ACHTES_SIEGEL(
        "Das Achte Siegel|The Eighth Seal", Rarity.MYTHISCH, 2100, Mods(work = 0.15f, creatureDamage = 0.10f),
        "Die Lichtwacht kennt sieben Siegel. Auf diesem steht eine Acht, und niemand weiß, was sie hält.|The Lightwatch knows seven seals. This one has an eight, and nobody knows what it holds.",
    ),
    SCHLAEFERKRONE(
        "Krone des Schläfers|Crown of the Sleeper", Rarity.MYTHISCH, 2300, Mods(gold = 0.20f, followerCap = 5),
        "Zu groß für jeden Kopf in der Halle, und doch passt sie genau.|Too large for any head in the hall, and yet it fits exactly.",
    ),
    TRAUM(
        "Ysh'goraths Traum|Ysh'gorath's Dream", Rarity.MYTHISCH, 2500, Mods(creatureDamage = 0.20f, fear = 0.08f),
        "Kein Gegenstand, sondern ein Gedanke, der sich in die Hand legt und dort bleibt.|Not an object, but a thought that lays itself in your hand and stays there.",
    );

    val label: String get() = bi(nameRaw)
    val info: String get() = bi(infoRaw)
    /** Vorteil in Worten (für die Sammlung). */
    val effect: String get() = describeMods(mods)
}

/** Ein Angebot auf dem Marktbrett: ein Artefakt oder ein Söldner fremder Fraktion. */
class MarketListing(
    val artifact: Artifact?,
    val body: Body?,
    val seller: String,
    val price: Float,
    val day: Int,
) {
    /** Voller Name des Angebots. */
    val label: String get() = artifact?.label ?: body?.label ?: "?"
}

/** Eine Nachricht in der Post: ein Angebot an dich (Kauf oder Verkauf). */
class MarketOffer(
    val artifact: Artifact?,
    val body: Body?,
    val who: String,
    val price: Float,
    /** true = jemand will dein Artefakt kaufen (bietet Gold); false = man bietet dir etwas an. */
    val bid: Boolean,
    val day: Int,
)

/** Ein eigenes Gesuch: ein Artefakt zu einem selbst gewählten Preis, bezahlt im Voraus. */
class MarketOrder(val artifact: Artifact, val price: Float, var daysLeft: Int)

object Market {
    /** Die Markthalle öffnet nach der ersten abgewehrten Welle. */
    const val UNLOCK_WAVE = 1
    const val BOARD_ARTIFACTS = 4
    const val BOARD_HEROES = 2
    const val MAX_ORDERS = 3
    const val MAX_MAIL = 4
    const val OFFER_DAYS = 3
    const val ORDER_DAYS = 3
    /** Anteil des Marktwerts, den ein Sofortverkauf bringt. */
    const val INSTANT_SELL = 0.8f

    private val sellers = listOf(
        "Grimm der Sammler", "Nyx aus der Tiefe", "Händlerin Velka", "Bruder Ostwald",
        "Mott der Krumme", "Zaster & Söhne", "die Krähenwitwe", "Pell aus Eisenmund",
        "Sammlerin Iva", "der Stille Makler", "Hortra der Geizige", "Fenja Schnellhand",
        "ein vermummter Elf", "Quast aus dem Schrottviertel", "die Pilgerin Hanne", "Meister Toth",
    )

    fun seller(rng: Random): String = sellers[rng.nextInt(sellers.size)]

    /** Rundet auf 5 Gold, mindestens 5. */
    internal fun round5(v: Float): Float = ((v / 5f).roundToInt() * 5).coerceAtLeast(5).toFloat()

    /** Tagespreis eines Artefakts. */
    fun value(a: Artifact, mood: Float): Float = round5(a.value * mood)

    /** Preis eines Söldners: Leben, Schaden und Stufe bestimmen ihn. */
    fun heroValue(b: Body, mood: Float): Float =
        round5((b.stats.hp * 0.9f + b.stats.attack * 6f + b.tier * 70f) * mood)

    /** Preis mit dem Aufschlag des Verkäufers. */
    private fun ask(base: Float, spread: Float, rng: Random): Float =
        round5(base * (1f + rng.nextFloat() * spread))

    /** Kaufpreis auf dem Marktbrett (etwas über Wert, je nach Verkäufer). */
    fun asking(a: Artifact, mood: Float, rng: Random): Float = ask(value(a, mood), 0.25f, rng)

    fun askingHero(b: Body, mood: Float, rng: Random): Float = ask(heroValue(b, mood), 0.2f, rng)
}
