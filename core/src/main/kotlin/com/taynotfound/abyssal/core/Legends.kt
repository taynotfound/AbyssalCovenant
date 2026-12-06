package com.taynotfound.abyssal.core

/**
 * Sagenhafte Wesen. Sie schlüpfen nicht in der Brutkammer: Am Fusionsaltar wird eine verschmolzene
 * Einheit geopfert, und wenn der Vorbote weit genug aufgestiegen ist, erwacht dafür eines dieser
 * uralten Geschöpfe. Jedes wirkt anders – heilend, schenkend, wiederauferstehend oder zermalmend.
 */
enum class Legend(
    val body: Body,
    private val nameRaw: String,
    private val infoRaw: String,
    /** Kosten des Rituals. */
    val essence: Float,
    val gold: Float,
    /** So hoch muss der Vorbote stehen. */
    val heraldLevel: Int,
    val icon: String,
) {
    EINHORN(
        Body.LEG_EINHORN, "Einhorn|Unicorn",
        "Ein weißes Wesen mit goldenem Horn. Solange es steht, schließt es die Wunden der Brut in seiner Nähe.",
        120f, 250f, 2, "🦄",
    ),
    DSCHINN(
        Body.LEG_DSCHINN, "Dschinn|Genie",
        "Ein Wesen aus Rauch und Wunschkraft. Es schenkt der Höhle laufend Essenz und schleudert Feuer aus der Ferne.",
        140f, 300f, 3, "🪔",
    ),
    PHOENIX(
        Body.LEG_PHOENIX, "Phönix|Phoenix",
        "Fällt es, verbrennt es – und steht einmal mit sechzig Prozent seines Lebens wieder auf.",
        160f, 350f, 4, "🔥",
    ),
    LEVIATHAN(
        Body.LEG_LEVIATHAN, "Leviathan|Leviathan",
        "Uralt, gepanzert und träge. Jeder Schlag trifft eine ganze Reihe von Helden.",
        200f, 400f, 5, "🌊",
    );

    val label: String get() = bi(nameRaw)
    val info: String get() = bi(infoRaw)
}
