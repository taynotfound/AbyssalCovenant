package de.taymaerz.abyssal

/**
 * Eigene Bilder der Völker: Verteidigungsbauwerke (`b_…`, zweites Bild `b_…2`), Raumschmuck der Nahrungsräume
 * (`r_…`, `r_…2`) und Fallen (`t_…` ruhend, `t_…_a` ausgelöst). Der Renderer greift automatisch darauf zu,
 * sobald es für ein Bauwerk, einen Raum oder eine Falle ein eigenes Bild gibt.
 */
object FactionArt {
    val SRC: Map<String, String> = BUILDINGS + ROOMS + TRAPS + BEASTS + ITEMS + BASEROOMS + ANIMALS + ARTMERC + DEFENCES + CASTLE + MOUNTS + TRINKETS + UNITS1 + UNITS2 + PAWS + FORGE + SPELLART + TERRAINART + GRANDART + PUZZLEART + NEWFOLK + MISHAPART + WONDERART + CHIEFART + TROPHYART
}
