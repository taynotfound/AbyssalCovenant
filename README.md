# Abyssal Covenant – Android Alpha 0.3

Dungeon-Management mit schwarzem Humor und kosmischem Grusel: Du führst einen Kult unter dem eingestürzten Berg Karrak Ul,
gräbst Hallen, verschmilzt Goblins mit Dämonen-Aspekten und hältst fünf Wellen der Lichtwacht vom Herzstein fern.
Umgesetzt nach dem Game-Konzept-Dokument, inzwischen als spielbare Alpha zum Weitergeben.

## APK holen

Jeder Push auf `main` baut per GitHub Actions eine APK:

- **Releases → „latest“** – `abyssal-covenant-poc.apk` direkt auf dem Handy laden und installieren
  (Installation aus unbekannten Quellen erlauben). Android 8 oder neuer.
- oder unter **Actions → Android APK → Artifacts**.

Lokal (mit Android SDK): `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/`.

**Updates ohne Neuinstallation:** Alle Builds sind mit demselben Alpha-Schlüssel signiert (`app/signing/`), und die
Versionsnummer steigt mit jedem CI-Lauf (`versionCode = 100 + Laufnummer`, `versionName = 0.3.0-alpha.<Lauf>`).
Neue APKs installieren sich also einfach über die alte, der Spielstand bleibt. Nur einmal, beim Wechsel von einer
älteren Alpha, muss die alte App deinstalliert werden. (Für eine Store-Veröffentlichung später einen geheimen
Schlüssel verwenden.)

## Deutsch · English

Das ganze Spiel gibt es auf Deutsch und Englisch: Geschichte, Grubba, Handbuch, Menüs und Ereignisse. Beim ersten Start richtet sich die Sprache nach dem Gerät, umstellen lässt sie sich jederzeit unter Optionen → Sprache · Language.

The whole game is available in German and English. On first launch it follows the device language; switch any time under Options → Sprache · Language.

## Neu: Mechaniken, Figuren, Wendungen

- **Adern im Fels:** Goldadern (+30 Gold) und Seelenkristalle (+20 Essenz, nähren den Traum) liegen verstreut im Berg.
- **Veteranen:** Kreaturen sammeln Erfahrung und steigen auf: Frischling → Veteran → Elite → Champion → Legende, je Stufe +12 % Leben und Schaden, goldene Sterne über dem Kopf.
- **Gemetzel:** Drei oder mehr Helden kurz hintereinander gefällt bringen Bonusgold.
- **Träume des Schläfers:** Ein violetter Balken füllt sich durch Kämpfe, Wellen und Kristalle. Ist er voll, wählst du einen von zwei dauerhaften Segen (10 Segen insgesamt).
- **Bruder Aldric** führt die letzte Welle selbst an: eigene Lebensleiste, ein Lichtstoß, der Helden heilt und Kreaturen versengt, und ein Racheschwur unter halbem Leben. Dazu läuft seine eigene Musik.
- **Blutmond-Omen:** zähere Helden, doppelte Beute, rotes Licht.
- **Neue Bauten:** Blutbrunnen (Essenz, heilt Kreaturen in der Nähe) und Sturmglocke (Blutrausch zu Beginn jeder Welle). **Neue Falle:** Kettenschlinge (fesselt Helden).
- **Besucher und Wendungen mit Wahl:**
  - Tomas der Überläufer, der als Kreatur mitkämpfen kann
  - ein Spitzel im Bund (umgedreht, vergisst die Lichtwacht alles Gelernte)
  - Mortimer Krähenfuß, der fahrende Krämer
  - Hanne, die Pilgerin aus Hellbach
  - das Beben des Schläfers
  - Vessa, die anbietet, ein Siegel zu brechen

## Neu in Alpha 0.3

- **8-Bit-Soundtrack**, komplett im Code erzeugt (zwei Pulskanäle, 4-Bit-Dreieck, Rauschen, Dreieck-Kick, Echo):
  „Der Bund der Tiefe“ (Titel, mit Leitmotiv), „Erwachen“ (Geschichte), „Grabende Hände“ (Tag),
  „Mitternacht im Stollen“ (Nacht), „Die Lichtwacht greift an“ (Welle) und „Belagerung des Herzens“
  (lange Welle, wankendes Herz, letzte Welle). Übergänge werden überblendet; Fanfaren für Wellenbeginn, abgewehrte
  Welle, Ziel/Rang, Sieg und Niederlage legen sich darüber.
- **Musik für Geschichte und Welten**: jede Erzählseite hat ihr Stück – „Der Riss“ (bedrohlich), „Tiefer! Und weiter!“
  (Goblin-Umpa), „Die Lichtwacht“ (Aldrics Marsch), „Der Brief“ (Spieluhr), „Eisenmund“ (Zwerge mit Amboss),
  „Vessa“ (Geisterwalzer im Dreiertakt), „Der Schläfer“ (Finale: Leitmotiv in Dur, das sich verdunkelt).
  Die Expeditionsziele klingen nach ihrer Welt (Dorf Hellbach, Kloster Sankt Lucan, Eisenmund), der Kult nach dem
  „Tempel des Bundes“. Sieg und Niederlage haben eigene Musik.
- **Stimmen**: Grubba brabbelt beim Sprechen in Goblin-Silben, die Geschichte schreibt sich Buchstabe für Buchstabe
  mit raunendem Erzähler (Tippen zeigt die Seite sofort ganz).
- **Klicks und Ticks**: Druck- und Loslass-Klick auf allen Knöpfen, Ticken beim Markieren von Feldern, Countdown-Uhr in
  den letzten zehn Sekunden vor einer Welle, Hammerschläge wenn ein Bau fertig ist, Federklacken bei Fallen,
  Portal-Sog beim Betreten einer Welt (Spielstart, Kult, Expeditionsziel), Windstoß bei Szenenwechseln.
- **Alles macht Geräusche**: Knöpfe, Karten, Reiter, Blätter auf/zu, Umblättern, Schalter, Hinweise, Aufheben,
  Absetzen, „geht nicht“, Herztreffer, Erscheinen von Kreaturen, Helden, aufsteigende Seelen.
- **Alles bewegt sich**: Pixel-Druck auf Knöpfen, Menüeinträge rutschen nacheinander herein, Titel fällt ein,
  Titelknöpfe gleiten herein und glänzen, Ressourcen hüpfen und blinken bei Gewinn und Verlust.
- **Einstellungen** (Menü oder „Optionen“ auf dem Titel): Musik- und Effektlautstärke, Knopfgeräusche, Vibration,
  Bildschirmwackeln, Höhlenpartikel, Tipps, Stimmen, Textgeschwindigkeit, Späherbericht, schnelle Expeditionen.

## Neu in Alpha 0.2

- **Geführter Einstieg**: Grubba Rotzahn erklärt jede Mechanik in 13 Zielen der Reihe nach (mit Belohnungen), zeigt per
  „Zeig's mir“ direkt das passende Werkzeug, lässt die Felder leuchten, die gemeint sind, und gibt situative Tipps
  (Welle naht, Nahrung knapp, Stimmung kippt …). Dazu ein Handbuch mit allen Regeln.
- **Die fünf Gebote**: 11 Gebote mit Vor- und Nachteil. Ränge von Anwärter bis Hohepriester schalten bis zu fünf Plätze frei,
  Ansehen kommt aus Zielen, Forschung und abgewehrten Wellen.
- **Hand des Bundes**: Wichtel und Kreaturen antippen (antreiben) oder halten und ziehen (aufheben und absetzen).
  Der Aufprall lässt Helden in der Nähe taumeln.
- **Die Lichtwacht lernt**: Die Helden merken sich über die Wellen hinweg, wo sie getroffen werden und sterben
  (Gefahrenkarte, mit Kosten je nach Vorsicht des Heldentyps im Wegenetz), gewichten Verstärkung nach Erfolg der
  Heldentypen und kämpfen taktisch (Bogenschützen weichen aus, Priesterin bleibt hinten, Verwundete ziehen sich zurück,
  Fokusfeuer). Das Gedächtnis wird mitgespeichert. Im Menü zeigt der „Späherbericht“ die gelernte Karte.
- **Echte Pixelgrafik**: handgesetzte 16×16-Sprites (Wichte, Goblins mit Aspekten, Helden, Bauten, Fallen,
  Herzstein), Fels, Mauern und Bodenplatten Pixel für Pixel aus einer festen Palette, ganzzahlige Vergrößerung
  (Zoom in ganzen Stufen), Licht in harten Bändern. Pixelschriften Jersey 10 und Jersey 20, Jacquard 12 nur für den Schriftzug auf dem Titelbild, dazu Atkinson Hyperlegible als leicht lesbare Schrift (Optionen; alle OFL, siehe `licenses/`).
- **Kleine Dinge**: selbst erzeugte Klänge im Stil alter Konsolen (abschaltbar im Menü), Bildschirmwackeln,
  Grubba tippt seine Ratschläge, Ressourcen zeigen beim Antippen Details.
- **Oberfläche**: Titelbildschirm, Erzählseiten statt Popups, Banner statt Dialogen, Menüs als Blätter mit
  Vorschaubildern, Technologiebaum. Randlos mit Rücksicht auf Statusleiste, Notch und Gestenleiste.

## Was drin ist

| Bereich | Im PoC |
|---|---|
| Dungeon | 24 × 24 Raster, Graben per Wischen, Wichtel mit Arbeits-KI (graben, Fallen reparieren), gewundener Startgang vom Oberwelttor zum Herzstein |
| Räume | Brutkammer, Pilzfarm, Schatzkammer, Werkstatt, Tempel, Fusionsaltar (+ Herzstein-Halle); wirken ab 9 Feldern |
| Kult | Hingabe, Furcht, Stimmung als Multiplikator; Ration und Zehnt; Unruhe mit Diebstahl unter 30, Fanatiker-Bonus und Wahnsinn über 70; Anhänger wandern zu und ab |
| Bauten | Pilzschenke, Gesangshalle (Hingabe), Mahnmal, Schwarzer Wachturm (Furcht, schießt) |
| Fusion | 3 Goblin-Körper, 6 Dämonen-Aspekte in 3 Slots, Instabilität gegen Bindung, verborgenes Chaos-Risiko |
| Kampf | automatische Echtzeit-Kämpfe, Schadensmatrix Hieb/Feuer/Dunkel gegen Leicht/Schwer/Geist, 5 Lichtwacht-Wellen, 3 Fallen, 3 Zauber |
| Forschung | 12 Technologien in 4 Ästen und 3 Ären, Beschleuniger (27 Pilzfarm-Felder → Stollenbau halb so teuer), Siedlungsstufen Lager/Halle/Zitadelle |
| Offline | Zellen-Expeditionen (Hellbach 2 h, Sankt Lucan 4 h, Eisenmund 8 h) mit gespeichertem Seed, Haltungen, 8-h-Nachwachsen; gedrosselte Offline-Produktion (50 %, max. 8 h, negative Zeitsprünge = 0) |
| Sonst | Tageszyklus mit Omen, Eisenzunft-Handel ab Welle 3, Relikte für Bindung, Speichern/Laden, Prolog in vier Karten, Ereigniskarten nach jeder Welle |

Für schnelles Testen gibt es im Menü ☰ „Schnelle Expeditionen“ (2 h → 1 min).

## Bedienung

- **Hand** (Standard): Kreatur oder Wichtel antippen = antreiben, halten und ziehen = tragen, leeres Feld ziehen = Karte verschieben.
- **Zwei Finger**: zoomen und verschieben.
- **Bauen**: Graben, Räume (wischen), Bauten und Fallen (tippen). „Fertig“ beendet das Werkzeug.
- **Zauber**: Zauberleiste öffnen, Zauber wählen, Ziel antippen.
- Untere Leiste: Kreaturen (mit Fusion), Forschung, Kult (Gebote, Gemeinde, Handel), Zellen (Expeditionen).
- Oben: Ressourcen, Tag, nächste Welle, Herzstein, Tempo (1×/2×/3×/Pause), Menü, Stimmung und aktuelles Ziel (antippen erklärt).

## Technik

Kotlin, natives Android ohne Fremdbibliotheken, Darstellung über einen eigenen Canvas-View.

- `core/` – reine Kotlin-Simulation, kennt keine Grafik (Konzept: „Simulation und Darstellung getrennt“).
  Alle Werte stehen gesammelt in `Data.kt`. Tests: `./gradlew :core:test` (läuft ohne Android SDK).
- `core/Lichtwacht.kt` – lernende Gegner-KI (Gefahrengedächtnis, Gewichte, Wegekosten).
- `app/` – Android-App: `Renderer` (Karte, Figuren, Licht), `GameView` (Kamera, Gesten, Hand), `UiOverlay` (HUD, Leiste,
  Berater, Banner), `Screens` (Menüblätter), `TitleView` (Titel, Erzählung, Ende), `Tutorial` (Ziele, Tipps, Handbuch).

Keine Bilddateien: Die Sprites stehen als Zeichenraster in `Sprites.kt` (ein Zeichen = ein Pixel) und werden beim
Start in Bitmaps verwandelt. Die Welt wird in Kunstpixeln (16 je Feld) gezeichnet und ohne Filter um einen ganzen Faktor
vergrößert. Töne entstehen in `Sfx.kt` aus Rechteck-, Sinus- und Rauschwellen.
