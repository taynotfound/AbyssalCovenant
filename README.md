# Velthar: Battle of the Dungeons – Android Alpha 0.3

*(früher „Abyssal Covenant“; Paket-ID und Repository heißen weiter so, damit Updates über die alte App gehen)*

Dungeon-Management mit schwarzem Humor und kosmischem Grusel: Du führst einen Kult unter dem eingestürzten Berg Karrak Ul,
gräbst Hallen, verschmilzt Goblins mit Dämonen-Aspekten und hältst acht Wellen der Lichtwacht vom Herzstein fern.
Umgesetzt nach dem Game-Konzept-Dokument, inzwischen als spielbare Alpha zum Weitergeben.

Neu: zehn Schadensarten mit Nebenwirkungen, getragene **Artefakte** mit absurden Fähigkeiten samt fahrendem Händler
(fallen beim Tod zu Boden, die nächste Einheit hebt sie auf), eine eigene **Finisher-Sequenz** für jede Todesart, Blut und Leichen (abschaltbar).

## Screenshots

Echte Renderings der Spielansicht, ohne Gerät erzeugt vom Robolectric-Test
(`app/src/test/java/de/taymaerz/abyssal/ScreenshotTest.kt`):

| Basis mit Herzstein | Heldenwelle im Gang | Sagenhafte Wesen | Update-Pop-up |
|---|---|---|---|
| <img src="docs/screenshots/base.png" width="200"> | <img src="docs/screenshots/wave.png" width="200"> | <img src="docs/screenshots/legends.png" width="200"> | <img src="docs/screenshots/update.png" width="200"> |

Dazu der Mehrspielermodus (lokal, gegen die KI oder online):

| Aufbau | Razzia und Bündnisse | Online-Zug | Online-Raum |
|---|---|---|---|
| <img src="docs/screenshots/villagewar.png" width="200"> | <img src="docs/screenshots/villagewar-raid.png" width="200"> | <img src="docs/screenshots/villagewar-chat.png" width="200"> | <img src="docs/screenshots/villagewar-online.png" width="200"> |

| Einheitenwahl | Offene Räume | Rangliste | Englisch, kleines Handy |
|---|---|---|---|
| <img src="docs/screenshots/villagewar-choose.png" width="200"> | <img src="docs/screenshots/villagewar-browse.png" width="200"> | <img src="docs/screenshots/villagewar-ranks.png" width="200"> | <img src="docs/screenshots/villagewar-small-en.png" width="200"> |

Neu erzeugen (die PNGs landen in `docs/screenshots/`):

```
./gradlew :app:testDebugUnitTest --tests '*Screenshot*'
```

Der Test baut eine Szene (Räume, Bauten, Fallen, Vorbote mit Gefolge, Heldenwelle), misst `GameView` auf
1233 × 1924 px und zeichnet sie mit nativer Grafik in ein Bitmap. Er schlägt fehl, wenn ein Bild fast einfarbig ist –
so fällt ein kaputter Renderer sofort auf.

## APK holen

Jeder Push auf `main` baut per GitHub Actions eine APK:

- **Releases → „latest“** – `abyssal-covenant-poc.apk` direkt auf dem Handy laden und installieren
  (Installation aus unbekannten Quellen erlauben). Android 8 oder neuer.
- oder unter **Actions → Android APK → Artifacts**.
- **Neue Version veröffentlichen**: `RELEASE_NOTES.md` ändern und nach `main` pushen – der Workflow legt das Release mit
  Versionsnummer, APK und diesen Notizen selbst an.

Lokal (mit Android SDK): `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/`.

**Update-Pop-up:** Die App fragt beim Start (höchstens alle 6 Stunden, still im Hintergrund) und auf Wunsch im Menü
unter „Nach Update suchen“ die GitHub-Releases ab. Liegt ein neuerer Build vor, erscheint ein Pop-up mit Version,
Neuerungen und einem **Herunterladen**-Knopf, der die APK im Browser öffnet. Erkannt wird der neue Build an der Zeile
`versionCode: …`, die der Workflow in den Release-Text schreibt – Releases ohne diese Zeile werden ignoriert.

**Updates ohne Neuinstallation:** Alle Builds sind mit demselben Alpha-Schlüssel signiert (`app/signing/`), und die
Versionsnummer steigt mit jedem CI-Lauf (`versionCode = 100 + Laufnummer`, `versionName = 0.3.0-alpha.<Lauf>`).
Neue APKs installieren sich also einfach über die alte, der Spielstand bleibt. Nur einmal, beim Wechsel von einer
älteren Alpha, muss die alte App deinstalliert werden. (Für eine Store-Veröffentlichung später einen geheimen
Schlüssel verwenden.)

## Deutsch · English

Das ganze Spiel gibt es auf Deutsch und Englisch: Geschichte, Grubba, Handbuch, Menüs und Ereignisse. Beim ersten Start richtet sich die Sprache nach dem Gerät, umstellen lässt sie sich jederzeit unter Optionen → Sprache · Language.

The whole game is available in German and English. On first launch it follows the device language; switch any time under Options → Sprache · Language.

## Klang

Alles klingt: Bauwerke, Raumfelder, Fallen, schlüpfende Eier, Verschmelzungen, jeder Vorboten-Aufstieg, splitternde
Mauern, der Einsturz der Basis, Reparaturen, jeder neue Tag und jeder Wellenbeginn haben einen eigenen, synthetisch
erzeugten Klang (keine Audiodateien). Dazu läuft eine **Ambiente-Ebene**: Wassertropfen, Höhlenwind, knarrende Balken,
fernes Grollen und Fledermäuse – im Kampf dichter, im Menü leise. Abschaltbar unter Einstellungen → **Höhlenambiente**.

## Siege: drei Wege zum Sieg

Die Kampagne hat jetzt **acht Wellen** statt fünf – Bruder Aldric kommt erst in der letzten. Und der Lauf lässt sich auf drei
Wegen gewinnen; der erste Weg, der sein Ziel erreicht, beendet ihn (auch mitten in einer Welle):

| Weg | Ziel | Fortschritt |
|---|---|---|
| **Überleben** | alle 8 Wellen abwehren, die letzte mit Bruder Aldric | Welle x/8 |
| **Technologie** | alle 12 Technologien erforschen | Technologien x/12 |
| **Wirtschaft** | 2000 Gold gleichzeitig im Lager haben | Gold x/2000 |

Menü → **Siege** zeigt alle drei Fortschritte. Für den Wirtschaftssieg zählt nur, was gleichzeitig im
Lager liegt – Ausgeben wirft dich zurück, und ohne Schatzkammern fehlt der Platz. Wer vor dem Ziel fällt, verliert trotzdem.

## Biome

Jede Karte ist in Biome aufgeteilt, zufällig je Partie. An den Grenzen mischen sich die Biome feldweise und die
Farben verlaufen weich ineinander. Rund um jeden Herzstein bleibt gewöhnlicher Fels, damit jeder Start fair ist.
Tippe auf ein Feld, um sein Biom zu sehen.

| Biom | Gehen | Graben | Bauen | Kampf | Ertrag |
|---|---|---|---|---|---|
| Sandstein | −10 % | 40 % schneller | 20 % billiger, hält 20 % weniger | – | – |
| Höllengehöhl | – | 30 % langsamer | – | Feuer +35 % | Nahrung −20 %, Glutgarten/Schwefelbeet ×1,5 |
| Erdmittelpunktgestein | – | 2,5× so lang | 30 % teurer, hält 50 % mehr | 15 % weniger Schaden | reiche Gold- und Kristalladern |
| Tropfsteinhöhle | −15 % | 20 % langsamer | – | Deckung: 10 % weniger Schaden | Tempel +20 % Essenz |
| Höhlensee | −5 % | 10 % schneller | – | Feuer −30 % | Nahrung +25 %, Reis ×1,5; tiefes Wasser ist unpassierbar |
| Höhlentümpel | −40 % (Waten) | 20 % schneller | – | Feuer −20 % | Nahrung +15 %, Reis ×1,5 |
| Höhlenmoos | – | 20 % schneller | – | Feuer +25 % (Moos brennt) | Nahrung +40 %, Pilzfarm/Gruftmoos/Waldbeet ×1,5 |
| Höhleneis | +20 % (Rutschen) | 40 % langsamer | hält 20 % mehr | Hiebe −10 %, Feuer +15 % | Nahrung −30 %, Frostbeet ×1,5 |

## Oberwelt entdecken

Die Forschung nach allen Forschungen (Forschungsmenü, ganz unten). Freigeschaltet, sobald **Kult** (Kerzenwachs,
Gesangskunst, Mahnmale), **Magie** (die drei Bindungen der Fusion) und **Diplomatie** (alle Pakte der
Gesandtschaft) komplett sind. Der Start kostet absurd viel: **1500 Gold, 3000 Basalt, 1000 Essenz, 10 Relikte**
(dafür braucht es große Schatzkammern und Tempel). Danach steigt der Fortschritt um **1 % je 1,9 Sekunden**.
Alle **8 %** hält er an, bis du eine Welle von 1–5 Kreaturen nach oben schickst; sie kehrt nach 180 s mit Gold,
Essenz und einem Bericht von oben zurück. Wie die Oberwelt aussieht, steht noch nicht fest – bei 100 % ist sie
„entdeckt“.

## Multiplayer PvP

Titelbild → **Mehrspieler** (oder Menü → Mehrspieler). **Ziel: ein Dorf einnehmen.** Wer zuerst den Herzstein eines
anderen Dorfes zerschlägt, gewinnt die Partie; alle anderen verlieren. **Spiel suchen** stellt dich in die Schlange
(Spiellänge und Spielerzahl wählbar); Gegner auf deiner Stufe (Elo) kommen zusammen, nach 30 s füllen **KI-Dörfer** die
freien Plätze auf. KI-Dörfer verhalten sich wie Spieler: Sie graben doppelt so schnell, wachsen jeden Tag, stellen
Wachen in ihre Halle und schicken Trupps durch die Stollen. Wer lieber mit Freunden spielt, öffnet einen **eigenen
Raum** und stellt dort 0–3 KI-Gegner ein.

**Die Front:** Von der Halle jedes Kults im Neutrum führen zwei Felder breite **Stollen** zu jedem Dorf. Im Zellen-Menü
unter **Front – Dorf einnehmen** schickst du bis zu 9 Kreaturen als Feldzug los: gegen ein KI-Dorf (sie kämpfen sich
durch seine Wachen und schlagen auf den Herzstein) oder gegen einen Mitspieler (dein Heer erscheint auf seinem Gerät an
der Kultstiege und stürmt sein Dorf – er sieht deine eigenen Kreaturen, keine Helden). Gefallene kommen verwundet heim.
Auch der feindliche Kult schickt Trupps durch die Stollen, und die Söldnergilde zieht ab Stufe 1 alle zwei Tage los.

**Vorher (und darunter):** Jeder Spieler führt seinen eigenen Bund in seinem
Gebiet – nur auf einer gemeinsamen Karte. Einer öffnet einen Raum, bis zu drei weitere treten per Code bei, der
Gastgeber startet. Jedes Gerät rechnet sein eigenes Spiel und lädt alle 2 s sein Gebiet (Felder, Räume, Bauten, dazu
Tag, Welle, Herzstein, Ruhm) auf den Raumserver; die Gebiete der anderen erscheinen auf der eigenen Karte. Der eigene
normale Spielstand ruht so lange.

**KI-Sitze, Spiellänge, Spielersuche:** Der Gastgeber kann im Warteraum 0–3 KI-Sitze festlegen
(`POST /pvp/:code/ai {token, ai}`; Menschen + KI höchstens 4) und dann auch allein gegen die KI starten. Die Menschen
sitzen auf 0…h−1, die KI auf den Sitzen danach (`aiSeats` in der Raumansicht). Beim Öffnen wählt er die Spiellänge
(`short`, `normal`, `long`, `epic`). **Spielersuche:** `POST /match {name, length, size}` stellt in die Schlange,
`GET /match/:ticket` fragt nach (alle paar Sekunden), `POST /match/:ticket/cancel` bricht ab. Zusammen kommen nur
Spieler mit derselben Spiellänge, deren Elo-Werte (dieselbe Rangliste wie beim Krieg der Dörfer) im Suchfenster des
jeweils anderen liegen: ±100, alle 5 s um 50 breiter. Nach 30 s Wartezeit geht es mit den passenden Wartenden los, die
freien Plätze übernimmt die KI. Der Raum ist dann schon gestartet. Wer 60 s nicht nachfragt, fällt aus der Schlange. Das
Ergebnis (`POST /pvp/:code/result {token, order}`, Sitze vom Sieger abwärts, KI eingeschlossen) geht in die Rangliste.

**Karte:** Alle Spieler sehen dieselbe quadratische Karte. Jedes Gebiet hat so viele Felder wie die normale Karte
(26 × 38 = 988), jedes **Neutrum** 20 × 20 = 400. Die Umrisse sind **frei geformt**: Buchten nach außen und innen, die
Felderzahl bleibt gleich. Pro Spieler kommen ein Gebiet und ein Neutrum dazu; ab zwei Spielern wird die Zahl der
Neutren mal 1,5 genommen und abgerundet: 2 Spieler → 3 Neutren, 3 → 4, 4 → 6. Die
Neutren sind **direkt an die Gebiete angebaut**, auf Höhe des Herzsteins. Tor und Gang haben in allen Gebieten einer Partie denselben Grundriss.

**Seen:** Seen sind häufiger und größer: Die Karte strebt etwa 12 % Wasser an, angelehnt an die Seenkarten aus Age of
Empires 2. Wege zu Tor, Herzstein und Treppen bleiben frei.

**Niemandsland:** Zwischen je zwei Zonen, die nicht aneinander gebaut sind, liegt mindestens 5 Felder breites Niemandsland. Ein Ring daraus umschließt die
ganze Karte, und alles Freie darin wird ebenfalls Niemandsland.

- Graben ist erlaubt, dauert aber **10-mal** so lang. Bauen geht nicht.
- Mitten hindurch zieht sich zufällig gelegtes **Grenzgestein**, das sich weder graben noch überwinden lässt. Es hat
  zufällige Lücken, und es sind immer genug Lücken, dass jedes Gebiet jedes andere erreicht.
- Es gibt **5-mal so viele Gold- und Kristalladern** wie in einem Gebiet.
- **Mythische Wesen** hausen in Horten: Lindwurm, Basilisk, Steinriese, Mantikor, Hydra, Behemoth, Salamanderkönig,
  Frostwyrm, Greif und Chimäre. Sie beißen, was zu nah kommt. Einmal am Tag kann eine Zelle (1–5 Kreaturen) einen Hort
  angreifen, und gewinnt sie, gibt es reiche Beute.
- **Fundorte** liegen verborgen im Fels. Gräbst du einen frei, löst er ein Ereignis mit massiven Folgen aus, und im
  Zellen-Menü unter „Niemandsland“ wählst du zwischen einer kühnen und einer vorsichtigen Antwort:

| Fundort | Kühn | Vorsichtig |
|---|---|---|
| Höllenportal | offen lassen: täglich +150 Essenz, +10 Furcht, jeden 2. Tag Dämonen | versiegeln (300 Essenz): +15 Hingabe, 1 Relikt |
| Tor zum Hades | dem Fährmann eine Kreatur opfern → ein sagenhaftes Wesen | Seelen ernten: +500 Essenz, −25 Hingabe |
| Bodenloses Loch | mit einer Zelle hinabsteigen (3 min): Schätze, Verlust oder etwas folgt ihnen | lassen |
| Treppe zur Zwischenebene | hinabsteigen: dauerhaft +25 % Forschung, 2 Relikte | zuschütten |
| Yeti / Mammut / Dinosaurier im Eis | auftauen: 70 % mächtiger Verbündeter, sonst ein rasendes Ungeheuer | im Eis lassen |
| Zombie-Virus | erforschen: +200 Forschung, 40 % drei Tage Seuche | vernichten (100 Essenz) |
| Uralter Kampfstoff | bergen: drei Wellen siechen im Gift, 30 % Leck | zumauern |
| Wurzel des Yggdrasil | Pakt: 60 Gold/Tag, zwei Riesen kämpfen in jeder Welle mit | ablehnen: drei Riesen greifen an, 3 Relikte |

**Treppe:** Neben jedem Herzstein liegt im PvP eine Treppe. Aus ihr steigen die Wellen der Lichtwacht, nicht mehr
durchs Tor.

**Neutren und NPCs:** In **jedem** Neutrum herrscht ein NPC mit eigenem Herzstein, zufälliger Fraktion und kleinem
Feld, allen Spielern feindlich. Er baut nur sein eigenes Gebiet ab und aus, **1,3-mal so schnell** wie ein Wichtel: erst
eine Halle um seinen Herzstein (mit Treppe daneben), dann Ring um Ring sein ganzes Neutrum. Ist die Halle fertig, kommen
regelmäßig Trupps zu dir; sie werden mit jedem Tag stärker.

**Einzelspiel:** Beim neuen Spiel wählst du **0 bis 4 Neutren**. Sie liegen vor deinem Tor, dem ursprünglichen
Welleneingang, jedes mit einem eigenen Kult. **Dahinter wartet ein Gegner, dessen Reich so groß ist wie deines**, mit
eigenem Tor und Herzstein (600 Leben). Alles, was dich angreift, kommt durch dein Tor. Seine Trupps marschieren ab der
zweiten Welle. Fällt sein Herzstein, hast du gewonnen; bei „Alle Gegner vernichten“ wird sein Land deins. Mit 0 ist es
die klassische Karte. Ältere Spielstände behalten ihre Karte.

**Eine Farbe je Feld:** Jedes Feld trägt die Farbe seines Besitzers: Spieler 1 blau, 2 rot, 3 grün, 4 gelb, Neutrum
violett. Fremde Felder kann niemand verändern. Pfeile am Bildschirmrand zeigen Richtung und Entfernung zu jedem
Neutrum; antippen springt hin.

**Treppen:** Jede Treppe schickt bei jeder Welle Helden. Aus der Treppe eines angebauten Neutrums kommt ein Trupp mit
einem Viertel der Welle dazu. Treppen sind **immer unzerstörbar**.

**Den Kult besiegen** (Zellen-Menü → Kult im Neutrum): Einmal am Tag steigt eine Zelle über die Treppe in seine
Halle und schlägt auf seinen Herzstein (300 Leben, heilt täglich etwas nach). Führt ein Stollen hin, ziehst du
stattdessen als Feldzug hindurch. Fällt er, öffnet sich die Wahl:

| Wahl | Folge |
|---|---|
| **Übernahme** | Sein Gebiet wird deins, von den Völkern darf dort aber nur seines bauen; seine Einheiten werden deine Kreaturen, seine Forschungen gehören dir, und seine Fraktion kommt dazu: ihre Räume, Bauten und Fallen erscheinen im Baumenü als eigener Abschnitt. Sein Volk gräbt dort, was du markierst (1,3×). |
| **Marionettenstaat** | Kostet einen Söldnerhelden oder Veteranen: Er verlässt dich und wird Marionettenkönig (dein Vorbote bleibt immer bei dir). Er ist mit dir verbündet, zahlt täglich Steuern nach eigenem Ermessen, schickt zu jeder Welle Verbündete und baut bis zu zehn Speerschleudern um die Treppe und zu deinen Feinden hin. Steuern kannst du ihn nicht. Seine Rolle bestimmt den Spielstil – Heerschar, Bollwerk, Furcht, Heiler oder Händler. |
| **Vernichtung** | Alles wird platt gemacht, das Land ist sofort deins und normal bebaubar. Jede seiner Einheiten wechselt mit 20 % die Seite, der Rest ist vernichtet. Du bekommst das 0,4-fache von allem Zerstörten. Solange du dort nichts gebaut hast, kannst du das Land zurückgeben und einen neuen Herzstein zulassen. |

**Leerer Herzstein besetzen:** Ein freier Herzstein lockt Helden an. Wer ihn besetzt, gründet eine neue Fraktion
mit den Boni des Helden. Die Startloyalität dir gegenüber ist ein Abzug je nach Herkunft plus deine aktuelle
Beliebtheit (Hingabe):

| Held | Ergebnis | Startloyalität |
|---|---|---|
| Dein Söldnerheld oder Veteran (Zellen-Menü, jederzeit) | Marionettenstaat für dich | −30 % + Beliebtheit |
| Ein überlebender Krieger des Kults | neutrale Freistatt | −20 % + Beliebtheit |
| Ein Held der Lichtwacht | neutrale Freistatt | −50 % + Beliebtheit |

Fremde Helden kommen mit 35 % pro Tag, Kultkrieger vor Lichtwacht-Helden. Die Boni hängen am Heldentyp
(Knappe → Heerschar, Schildritter/Paladin → Bollwerk, Bogenschütze → Furcht, Priesterin → Heiler).

**Loyalität:** Sie folgt täglich deiner Hingabe (über 50 steigt sie, darunter sinkt sie, höchstens ±3 % pro Tag).
Ein Geschenk (100 Gold, einmal pro Tag) gibt +10 %. Tribut und Verbündete eines Marionettenstaats hängen an der
Loyalität. Fällt sie unter 0, sagt er sich los und wird neutral. Erreicht eine neutrale Freistatt 75 %, schließt sie
sich dir als Marionettenstaat an.

**Ein Kult für alle:** Jedes Gerät lässt den Kult selbst graben und Trupps schicken, aber was mit ihm geschieht, gilt
für alle Spieler:
- **Schaden** am Herzstein zählt für alle. Wer einen Angriff gewinnt, schwächt ihn auch auf den anderen Geräten. Das
  tägliche Nachheilen bleibt dabei erhalten.
- **Sieg und Ausgang** reisen mit. Fällt der Herzstein bei einem Spieler, sehen die anderen, wer gewonnen hat und was er
  daraus macht (übernehmen, Marionettenstaat, Vernichtung). Angreifen können sie ihn dann nicht mehr.
- **Gleichzeitige Siege:** Schlagen zwei Spieler fast zeitgleich den letzten Schlag, gewinnt der kleinere Sitz. Der
  andere erfährt „… war schneller“.
- **Marionette eines Mitspielers:** Sie ist allen anderen feindlich und schickt ihre Trupps aus deren Treppe, nur
  1,5-mal seltener als der freie Kult. Sagt sie sich los, wird sie für alle neutral und kann umworben werden.
- **Leerer Herzstein:** Lässt der Sieger einen neuen Herzstein zu, sieht ihn jeder. Jeder kann ihn mit seinem Vorboten
  besetzen, und wer zuerst kommt, macht daraus seinen Marionettenstaat. Fremde Helden aus den Wellen würfelt nur das
  Gerät des Siegers aus, damit überall derselbe Held einzieht. Ihre Freistatt ist für alle dieselbe, nur die Loyalität
  rechnet jeder Spieler für sich.

Mythische Wesen und Fundorte gleichen sich über das Niemandsland ab (siehe „PvP-Abgleich“ unten).

## Spiellänge und Schwierigkeit

**Neues Spiel** fragt nach Länge und Schwierigkeit. Längen: **Klassisch** (8 Wellen mit Geschichte), **Kurz** (25),
**Mittel** (50), **Lang** (100), **Episch** (150). Schwierigkeit **Leicht**, **Normal**, **Schwer**, **Alptraum**: mehr Helden
je Welle, mehr Leben, schnelleres Wachstum. Lange Partien würfeln ihre Wellen aus dem Startwert; alle 25 Wellen und am
Ende kommt eine Bosswelle mit Bruder Aldric. Die Geschichte erscheint an denselben Meilensteinen, auf die Länge
verteilt. Jede Karte ist zufälliger: Seitengänge, Nischen und versteckte Höhlen, im Mehrspieler je Gebiet anders.
Kreaturen aus dem **Kreaturenlabor** kommen in jedes neue Spiel und jede Mehrspieler-Partie mit.

## Forschungsbaum

Sieben Äste über sechs Ären – wie ein Fortschrittsbaum, der erst mit dem Vordringen aufgeht:

| Ast | Wofür |
|---|---|
| Grabung | schneller graben, mehr Gold, zuletzt heilt der Herzstein selbst |
| Kult | Essenz, Forschung, Hingabe |
| Fusion | Bindung, billigere Fusion, zähere Kreaturen |
| Krieg | Kreaturenschaden, Feldzüge schlagen härter |
| **Wehr** | Mauern, Tore, Geschütze, Graben, Pech (siehe unten) |
| **Volk** | Beliebtheit, Rationen „üppig“, Zehnt „grausam“, mehr Anhänger |
| **Strang** | der eigene Ast der Fraktion: Stimmung, Glut oder Stille, mit dem Namen des Fraktionsstrangs |

Die Ären I–III stehen sofort offen. **Siegel der Tiefe:** Ära IV öffnet nach einem Viertel der Wellen, V nach der
Hälfte, VI nach drei Vierteln (bei Klassisch: 2, 4, 6 Wellen). Manche Forschungen brauchen zwei Wege (Querverbindungen
zwischen Ästen). Der Technologiesieg zählt alle Forschungen des eigenen Baums; Spione bringen auch den Strang fremder
Fraktionen heim.

## Wehr: Mauern, Tore und Geschütze

Inspiriert von klassischen Burgen-Aufbauspielen, mit eigenen Namen und Bildern. Neuer Reiter **Wehr** im Baumenü:

- **Pfahlwerk** und **Quadermauer**: Helden müssen sie erst einreißen. Man zieht sie als **Linie** (Anfang und Ende antippen).
- **Fallgattertor**: sehr zäh, aus den Schießscharten fliegen Pfeile.
- **Speerschleuder**: schießt weit (6,5 Felder) und hart auf den stärksten Helden, der Bolzen fährt durch.
- **Steinwerfer**: sehr weit (bis 8,5 Felder, nicht zu nah), trifft Gruppen und betäubt kurz.
- **Wassergraben**: Helden waten langsam hindurch und können dabei nicht schlagen; einreißen können sie ihn nicht.
- **Pechkessel**: gießt siedendes Pech auf Helden davor. Steht ein **Feuerbecken** oder **Feuerkorb** in 4 Feldern, brennt es
  (doppelter Schaden, Brand); das Feuerbecken entzündet auch Bolzen und Torpfeile.
- **Wehrgang**: Kreaturen direkt an Mauer oder Tor kämpfen von oben: +1,5 Reichweite, nur 60 % Schaden.
- **Ausbau**: Antippen eines Wehrbaus baut ihn bis Stufe 4 aus (+35 % Schaden, +25 % Leben je Stufe).
- Falle **Pfahlgrube** für alle Fraktionen.

## Beliebtheit

Neben Hingabe und Furcht gibt es die **Beliebtheit** (0–100). Jede Sekunde wirkt die Summe ihrer Faktoren:
Rationen (keine −8 … üppig +8), Vielfalt der Speisen (bis +3), Zehnt (Geschenke +7 … grausam −8), Schank aus Schenken und
Tavernen (bis +4), Glaube (bis +4), Furcht (bis −4, treibt aber die Arbeit an), Enge, Unruhe und Forschung. Über 50
kommen Anwärter – je beliebter, desto schneller –, unter 25 laufen Anhänger davon. Die Aufschlüsselung steht im Menü
der Gemeinde über Ration und Zehnt.

## Koop-Kampagne

Bis zu vier Spieler verteidigen denselben Herzstein (Menü → **Koop-Kampagne**). Der Gastgeber teilt seinen Bund per Code; sein Gerät rechnet und lädt alle 1,5 s einen gepackten Spielstand (gzip, wenige KB) auf den Raumserver. Mitwächter sehen den Berg live und helfen auf der Karte: graben, Räume malen, bauen, Fallen, Zauber, Hand (antreiben, tragen). Ihre Befehle gehen an den Gastgeber, der sie ausführt. Forschung, Kult, Zellen, Kreaturen und das Tempo bleiben beim Gastgeber. Der eigene Spielstand eines Mitwächters ruht unangetastet und ist nach dem Verlassen wieder da.

| Koop-Blatt |
|---|
| <img src="docs/screenshots/coop.png" width="280"> |

## Gegenkult

Ab Tag 3 gräbt ein zweiter, KI-gesteuerter Kult im Berg (immer eine andere Fraktion als deine) und wetteifert mit dir um Ruhm. Er wächst täglich und handelt nach Temperament: **Glut** überfällt deine Vorräte, **Stille** sabotiert die Gemeinde, **Stimmung** plündert deine Expeditionsziele vorher leer. Kampfbereite Kreaturen, Fallen und der Herold zählen als Abwehr.

Im Zellen-Menü überfällst du ihn einmal am Tag mit bis zu drei Kreaturen oder kaufst dir mit Tribut drei Tage Ruhe. Jede Niederlage bremst sein Wachstum; mit fünf Siegen Vorsprung oder unter Stärke 6 ist er zerschlagen (+1 Relikt, +5 Ruhm).

| Gegenkult im Zellen-Menü |
|---|
| <img src="docs/screenshots/rival.png" width="280"> |

## Krieg der Dörfer (2–12 Spieler: lokal, gegen KI, online)

Titelbild → **Krieg der Dörfer**. Gespielt wird auf einem Gerät, gegen die KI oder online – in jeder Mischung.

**Sitze:** Jeder Sitz ist per Tipp **Mensch** oder **KI** („Ich gegen KI“ setzt alle anderen auf KI).

**Regeln** (vor dem Start wählbar, online Teil des Raums):

| Regel | Wirkung |
|---|---|
| **KI-Stärke** | Leicht (halb zufällige Ziele, holt keine Gefallenen zurück) · Normal · Schwer (schätzt jede Razzia vorher durch, verrät Verbündete, wenn sich die Eroberung lohnt). In Tests gewinnt eine schwere KI gegen drei leichte gut 40 % der Kriege statt fairer 25 %. |
| **KI-Wesen** | Nach Fraktionssystem: Glut greift an, Stille verschanzt sich und mustert früh, Stimmung sucht Bündnisse und fällt über die Schwächsten her. |
| **Fraktionskräfte** | Stimmung: +4 Gold je eigenem Zug, Mustern heilt 50 % statt 35 %. Glut: jeder gefallene Gegner und jede Eroberung gibt einen Stapel (+10 % Schaden, höchstens 5), jeder eigene Zug kühlt einen ab. Stille: Krieger nehmen 15 % weniger Schaden. |
| **Bündnisse und Verrat** | Ein Bündnis anzubieten kostet den Zug; bietet der andere auch an, gilt es. Wer einen Verbündeten angreift, begeht **Verrat**: Das Bündnis bricht, der Verräter schlägt in dieser Razzia 25 % härter zu und bleibt als Verräter markiert (die KI verbündet sich nicht mehr mit ihm). Stehen nur noch zwei Dörfer, endet jedes Bündnis. |
| **Ring-Karte** | Die Dörfer stehen im Kreis; angreifen darf man nur die beiden nächsten lebenden Nachbarn. |

**Razzien sieht man:** Eine kleine Pixelszene zeigt Angreifer und Verteidiger, jeden Schlagwechsel und wer fällt.

### Online

- **Raum erstellen** gibt einen fünfstelligen Code. **Code teilen** schickt ihn samt Link `herzstein://room/CODE` über das Android-Teilen-Menü; wer den Link antippt, landet direkt beim Beitreten.
- **Beitreten** mit Code, **Offene Räume** zeigt öffentliche Räume (zum Beitreten) und laufende öffentliche Kriege (zum **Zuschauen**). Zuschauen geht auch mit jedem Code.
- **Zugzeit:** aus, 1 Min., 5 Min., 1 Std. oder 1 Tag. Läuft sie ab, zieht die KI für den Säumigen – jeder Mitspieler darf diesen Zug auslösen. Mit 1 Std. oder 1 Tag ist es eine **Fernpartie**: Der Raum hält zwei Wochen.
- **KI-Sitze** zieht jedes verbundene Gerät, nicht nur der Gastgeber – verlässt der Gastgeber das Spiel, läuft der Krieg weiter.
- **Lagerfeuer:** Chat mit Schnellrufen („Gnade!“, „Rache!“, „Gut gespielt“, „Verräter!“).
- **Du bist am Zug:** eine Android-Benachrichtigung, solange die App im Hintergrund läuft; auf Wunsch zusätzlich ein eigenes **ntfy**-Thema für Push-Nachrichten bei geschlossener App.
- **Rangliste:** Online-Kriege werden mit Elo gewertet (jeder Platz gegen jeden, die KI ist ein Gegner wie jeder andere). Gewertet wird, wenn alle Menschen am Tisch oder eine Mehrheit von mindestens zweien dasselbe Ergebnis melden.
- **Zurück in Raum …** holt einen nach einem Neustart der App wieder in den eigenen Sitz.

**So funktioniert online:** Der Server rechnet nichts vom Spiel. Er hält je Raum nur Seed, Regeln, Sitze, Chat und die
Zugliste (`pick:…`, `attack:3`, `pact:2`, `muster`, `recruit`). Jedes Gerät spielt die Liste auf demselben Seed nach – die
Simulation ist deterministisch, und die KI würfelt nie mit dem Würfel des Krieges, also sehen alle denselben Krieg. Ein Zug
wird nur angenommen, wenn er genau an die nächste Stelle passt und vom eigenen Sitz kommt (oder für einen KI-Sitz, oder nach
abgelaufener Zugzeit). Ein Test spielt einen ganzen Krieg mit zwei „Geräten“ gegen den echten Server durch.

### Raumserver betreiben

`server/index.js`, Node ≥ 18, keine Abhängigkeiten. Port aus `SERVER_PORT` (Pelican/Pterodactyl) oder `PORT`, sonst 2530.
Räume und Rangliste liegen in `server/data/` (bzw. `DATA_DIR`) und überstehen Neustarts; Räume verschwinden nach drei
Stunden ohne Bewegung, Fernpartien nach zwei Wochen, nie gestartete Räume nach 30 Minuten ohne jemanden in der Lobby. Eine
Anfragebremse je Adresse schützt vor Fluten und dem Raten von Codes; `TRUST_PROXY=1` nur hinter einem eigenen Reverse-Proxy
setzen (dann zählt die letzte Adresse aus `X-Forwarded-For`). Für Zug-Nachrichten `NTFY_URL` (und bei geschütztem ntfy `NTFY_TOKEN`) setzen.
Für die Feedback-Box `FEEDBACK_WEBHOOK` auf eine Discord-Webhook-Adresse setzen (oder `"feedbackWebhook"` in
`server/config.json`). Die Adresse ist geheim und gehört weder ins Repo noch in die App.

```
cd server && npm test && node index.js
```

Die App nutzt standardmäßig die Adresse aus `Online.DEFAULT_SERVER`; im Spiel lässt sie sich unter **Krieg der Dörfer → Server** ändern.

### Feedback-Box

Der halb durchsichtige Knopf am rechten Rand ist immer da: Tippen öffnet das Formular (Idee, Fehler, Balance, Lob),
senkrecht ziehen schiebt ihn aus dem Weg. Version, Android, Volk und Tag gehen nur mit, wenn der Schalter an ist.
Die App schickt an `POST /feedback` des Raumservers, der reicht es an Discord weiter. Ohne Netz wartet der Eintrag auf dem
Gerät, bei einem Ausfall von Discord auf dem Server.

![Feedback-Box](docs/screenshots/feedback.png)

### Grundregeln

1. Jeder bekommt eine eigene Fraktion (jede kommt nur einmal vor, die Reihenfolge wird ausgelost).
2. Zu Beginn wählt jeder **drei Einheiten** aus den sieben seiner Fraktion – das ist die Aufstellung seines Dorfes.
3. Reihum ist ein Dorf am Zug: **angreifen**, **mustern** (15 Gold: heilen, Palisade +15), einen **gefallenen Krieger zurückholen** (25 Gold, halbes Leben) oder ein **Bündnis** anbieten.
4. Ein Dorf fällt, wenn die Palisade gebrochen **und** kein Krieger mehr steht. Es wird ausgeplündert, sein Gold geht an den Angreifer. Wer zuletzt steht, gewinnt.

Eine Razzia schwächt, sie löscht nicht.** Damit nicht die Zugreihenfolge allein siegt, gilt Gnade: In einer Razzia fällt nur,
wer schon angeschlagen hineinging (unter 50 % Leben) – und höchstens zwei Krieger je Seite; wer überlebt, behält mindestens
15 % Leben. Jedes Dorf flickt zu Beginn seines eigenen Zuges 4 Palisade nach. Ein volles, gesundes Dorf übersteht den ersten
Angriff, eine Eroberung braucht rund drei Razzien (Palisade brechen → zwei Krieger → den letzten).

Kampf: Palisade schluckt zuerst, dann treffen die Krieger; Schadenstypen und Rüstungsklassen kommen aus dem Hauptspiel
(`DamageTable`), damit Dschungel-Pfeile anders wirken als Steine. Alles ist deterministisch über einen Seed und ohne
Netzwerk im Kern – die Logik liegt in `core/.../VillageWar.kt`, die Oberfläche in `VillageWarPopup.kt`, der Netzwerkteil in `Online.kt`.

## Markthalle

Nach der ersten geschlagenen Welle öffnet im Menü die **Markthalle** – ein Marktplatz anderer Kulte und Sammler,
ohne Netzwerk, dafür jeden Tag neu ausgewürfelt:

- **Brett:** vier Artefakte und zwei Söldner fremder Fraktionen pro Tag, mit schwankendem Tagespreis und wechselnden Verkäufern.
- **Gesuche:** ein fehlendes Artefakt zum eigenen Preis suchen (80 %, Marktwert, +10 %, +25 %). Das Gold liegt im Voraus bereit;
gute Preise werden in bis zu drei Tagen erfüllt, sonst kommt es zurück. Höchstens drei Gesuche gleichzeitig.
- **Sammlung:** 21 Artefakte von gewöhnlich bis mythisch. Jedes wirkt dauerhaft, solange es im Berg liegt – Gold,
Kreaturenschaden, Forschung, Essenz, Bindung, Anhängerplätze. Ein Verkauf bringt 80 % des Marktwerts und kostet den Vorteil.
- **Post:** Sammler bieten Gold für deine Artefakte, fremde Kulte bieten Söldner an. Die Post füllt sich jeden Tag neu
(höchstens vier Angebote), Angebote verfallen nach drei Tagen.

Söldner sind echte Einheiten fremder Fraktionen und kämpfen wie eigene – samt Unterhalt. Die Logik liegt in
`core/.../Market.kt`, die Oberfläche in `Screens.kt` (Menü → Markthalle).

## Bekehrung und Spionage

Zwei Wege, die Lichtwacht ohne offenen Kampf zu schwächen:

- **Bekehrer:** Die **Bekehrungskanzel** (70 Basalt, 90 Gold, Forschung Gesangskunst) wirbt bis zu **3 Bekehrer** an
  (60 Essenz, 80 Gold). Ein Bekehrer überredet Helden unter **28 % Leben** in seiner Nähe: Sie verlassen die Lichtwacht
  und kämpfen als Einheit deiner Fraktion mit halbem Leben weiter. Kein Gold, keine Beute – aber ein Verräter mehr.
- **Spione:** Mit einer **Gesandtschaft** schickst du Spione in fremde Fraktionen (90 Gold, 30 Essenz). Sie stehlen eine
  Technologie, die du noch nicht erforscht hast – ohne Forschungspunkte. Chance 60 %, jede Bekehrungskanzel tarnt besser
  (bis 90 %). Wird der Spion gefasst, ist das Gold fort und die Höhle um 4 Furcht unruhiger; danach 45 s Pause.

Bedienung: Bekehrer unter **Kreaturen → Bekehrung**, Spione unter **Kult → Gesandtschaft → Spione**.

## Sagenhafte Wesen

Am Fusionsaltar lassen sich vier uralte Geschöpfe wecken. Jedes verlangt eine **geopferte, verschmolzene Einheit**,
Essenz und Gold und einen **Vorboten auf einer Mindeststufe**; von jedem weilt nur eines in der Halle. Sie schlüpfen
nie in der Brutkammer und lassen sich nicht erneut verschmelzen.

| Wesen | Stufe | Ritual | Wirkung |
|---|---|---|---|
| **Einhorn** | 2 | 120 Essenz, 250 Gold | Heilt die Brut im Umkreis von 3,5 Feldern, solange es steht |
| **Dschinn** | 3 | 140 Essenz, 300 Gold | Schenkt laufend Essenz, schleudert Feuer auf 4,6 Felder |
| **Phönix** | 4 | 160 Essenz, 350 Gold | Steht einmal mit 60 % Leben aus der eigenen Asche wieder auf |
| **Leviathan** | 5 | 200 Essenz, 400 Gold | 700 Leben, schwer gepanzert, Flächenschlag auf ganze Reihen |

Sie tragen einen pulsierenden Schein, kreisende Funken und einen Edelstein über dem Kopf. Zu finden bei
**Kreaturen → Ritual der Legenden**; das Handbuch erklärt sie ebenfalls.

## Neu: Fraktionen

Vor dem ersten Ziel wählst du eine von 31 Fraktionen. Die Wahl gilt für den ganzen Spielstand (ältere Spielstände laufen als Bund weiter).

| Fraktion | Nahrung | Falle | Hand | System |
|---|---|---|---|---|
| **Der Bund der Tiefe** | Pilze (Pilzfarm) | Spießgrube | tragen und antreiben | Stimmung aus Hingabe und Furcht |
| **Aschenzirkel** | Glutkristalle (Glutgarten) | Brandfeld | Brandhand entzündet Helden in der Nähe | **Glut**: jeder gefallene Held steigert den Schaden aller Kreaturen, verklingt aber |
| **Die Stille** | Gruftmoos (Gruftmoos) | Seelennetz | Grabriff lässt Helden erstarren | **Stille**: wächst in Wellen und dämpft jede Heldenheilung |

Die weiteren 26 Fraktionen spielen dieselben drei Systeme unter eigenem Namen – Stimmung, Glut oder Stille –, haben aber eigene Einheiten, eigene Nahrung und eine eigene Falle:

| Fraktion | Nahrung (Raum) | Falle | System |
|---|---|---|---|
| **Die Untoten** | Grabfrüchte (Grabgarten) | Grabeshand | Stille |
| **Die Dämonen** | Schwefelkristalle (Schwefelbeet) | Schwefelgrube | Glut |
| **Die Orks** | Wurzelbrei (Wurzelgrube) | Knochenspieß | Stimmung |
| **Die Menschen** | Getreide (Kornfeld) | Armbrustfalle | Stimmung |
| **Die Elfen** | Sternenfrüchte (Sternenhain) | Rankennetz | Stimmung |
| **Midgards Erben** | Frostbeeren (Frostbeet) | Eisgrube | Stimmung |
| **Hof der Naga** | Soma (Somahain) | Schlangengrube | Stimmung |
| **Der Lotusthron** | Wasserreis (Reisterrasse) | Bambusspieße | Stille |
| **Baba Jagas Gefolge** | Waldpilze (Waldbeet) | Sumpfnetz | Stille |
| **Die Jaguarsonne** | Mais (Maisfeld) | Jaguarfalle | Stimmung |
| **Der Alpenstammtisch** | Brezn (Breznstube) | Bierfalle | Stimmung |
| **Die Nachtparade** | Reiskuchen (Reisfeld) | Kettenklinge | Stimmung |
| **Märchen** | Pfefferkuchen (Pfefferkuchenhaus) | Lebkuchenfalle | Stimmung |
| **Das Hügelvolk** | Kleeblätter (Kleeanger) | Kleeknoten | Stimmung |
| **Lovecraft** | Tiefenpilze (Tiefenbeet) | Wahnsinnsnetz | Stille |
| **Gnome** | Wurzelgemüse (Wurzelgarten) | Zahnradfalle | Stimmung |
| **Zwerge** | Zwieback (Pilzkeller) | Steinlawine | Stimmung |
| **Drachen** | Drachenfrüchte (Glutnest) | Flammenfall | Glut |
| **Tiermenschen** | Beeren (Beerengehege) | Wolfsgrube | Stimmung |
| **Gremlins** | Fungus-Fritten (Schrottbeet) | Kurzschlussfeld | Glut |
| **Gargoyle** | Steinmoos (Steinmoosbank) | Steinwurf | Stille |
| **Golems** | Erzfladen (Lehmgrube) | Lehmgriff | Stille |
| **Hühner** | Körner (Kornstreu) | Eierfalle | Stimmung |
| **Tauben** | Brotkrumen (Krümelplatz) | Kotfeld | Stimmung |
| **Der Rosenhof** | Nektar (Nektargarten) | Sehnsuchtsnetz | Glut |
| **Die Dynastie des Skarabäus** | Datteln (Dattelhain) | Treibsand | Stille |
| **Die Pfützlinge** | Wasserlinsen (Linsenteich) | Nasser Fleck | Stimmung |

- **Sieben Einheiten je Fraktion, drei Verbesserungen je Einheit.** Stufe 1 gibt es von Anfang an, Stufe 2 schaltet die Forschung (Fallenbau) plus die **Musterhalle** frei, Stufe 3 (mit den Belagerern) der **Wurzelbund** plus das **Belagerungswerk**. Verbesserungen gelten für alle Kreaturen dieser Art – auch für später geschlüpfte.
- **Gebäude schalten Einheiten frei:** Forschung → Gebäude → Einheit. Die Musterhalle öffnet die zweite, das Belagerungswerk die dritte Stufe.
- **Einheiten verschmelzen:** Am Fusionsaltar lassen sich zwei bereite Einheiten zu **einer** verbinden (z. B. Rotzahn + Grabwächter = „Rotzahn Grabwächter"). Sie bekommt 60 % der gemeinsamen Leben, 125 % des höheren Angriffs und beide Namen; die zweite Einheit verschwindet. Kostet 25 Essenz, nicht während eines Angriffs, nicht mit dem Vorboten und nicht mit einer bereits verschmolzenen Einheit (die Namen bleiben im Spielstand, Version 5).
- **Angreifbare Basis:** Bauten (120 Leben) und Raumfelder (60 Leben) sind für Helden angreifbar – wer in Reichweite steht und keine Kreatur erreicht, zerschlägt erst das Bauwerk, dann den Raum. Jeder zerstörte Bau kostet 14 % Basis-Integrität, jedes Raumfeld 3 %. Fällt die Integrität auf 0, ist **eine Belagerung verloren**: die Helden ziehen ab, Fallen brechen, Vorräte werden geplündert (30 % Gold/Basalt/Nahrung, 40 % Essenz, 4 Anhänger), danach baust du neu auf. Das geht **dreimal** – beim vierten Fall ist der Berg verloren. Die drei Schilde in der oberen Leiste zeigen die übrigen Aufbauten.
- **Basis wieder aufbauen:** Zerstörte Stellen lassen sich ausbessern – wer genau auf dem zerstörten Feld ein Bauwerk neu setzt, bekommt **+14 Integrität**, ein neu gemaltes Raumfeld **+3**. Zusätzlich reparieren die Anhänger jede Nacht **+8 Integrität** von selbst. So ist die Integrität kein Todesurteil: mit Bauen und Durchhalten geht es wieder auf 100 % (und nie darüber). Die Integrität steht im Menü-Kopf und im Herzstein-Toast.
- **Belagerung, die man sieht:** Helden zerschlagen Bauten jetzt in wenigen Treffern statt in Prozentpunkten – ein Treffer bricht **18 %** heraus, pro Welle 3 % mehr (gedeckelt bei 45 %), stärkere Helden mehr. Beschädigte Bauten zeigen Risse, zerstörte Stellen bleiben als **Trümmer** liegen, bis neu gebaut wird. Das macht die Feuerpause nach jeder Welle zur Reparaturpause.
- **Bauten reparieren:** Beschädigte Bauten und Räume bessern Wichtel in der Werkstatt für **10 Basalt** wieder auf volle Leben aus; kaputte Fallen reparieren sie wie bisher. Zerstörte Stellen müssen neu gebaut werden – das ist der Weg, der Integrität zurückbringt.
- **Eigene Verteidigung je Fraktion:** Jede Fraktion baut genau ein eigenes Bauwerk (Sporenhalle, Schlackenwall, Knochenschrein, Bollwerk, Pechgrube, Zahnradturm, Lehmwall, Federngatter …), 55 Basalt und 35 Gold, ohne Forschungsschloss – aber nur die eigene Fraktion darf es errichten. Sechs Wirkungen: **Dornen** (Schaden an Helden im Umkreis), **Pech** (verlangsamt Helden), **Segen** (heilt Kreaturen), **Schutzwall** (−30 % Schaden für Kreaturen im Umkreis), **Geschosse** (beschießt den nächsten Helden), **Schrecken** (verwirrt Helden). Mehrere Bauten derselben Art stapeln sich.
- **Diplomatie:** Die **Gesandtschaft** (Forschung Gesangskunst) forscht mit und kauft dauerhafte Zahlen fremder Fraktionen – etwa Pilzzucht (+15 % Nahrung), Glutformel (+12 % Schaden), Gesang der Stille (Helden heilen 20 % weniger) oder Grabschriften (+25 % Forschung).
- **Wirtschaft beschleunigen:** Die **Schreibstube** (Kerzenwachs) bringt Forschung und Gold; die Gesandtschaft bringt Forschung.
- **Belagerer:** Einheiten mit der Rolle Belagerer treffen auf große Distanz und treffen zusätzlich alles im Umkreis des Ziels.
- **„Katze“ – unter Dach:** Kreaturen, die auf einem Raumfeld stehen, sind für Helden unerreichbar. Wer Schutz braucht, stellt sich in einen Raum.
- **Spielerfarben:** Jede Fraktion färbt ihre Einheiten über ihre eigene Palette (natürlich, hell, dunkel, violett) und markiert sie mit einem farbigen Ring.
- **Sechs Fallenwirkungen, 32 Fallen:** Spieße, Funken, Nebel, Ketten, Brand und Netz – jede Fraktion gibt ihrer Falle nur einen eigenen Namen.
- **Neue Zufallsereignisse:** ein Beben (Naturkatastrophe mit Wahl) und Söldner am Tor, die für Gold in den Farben einer fremden Fraktion mitkämpfen.

### Startgeschichten und Auswahlbilder

Jedes Volk hat eine eigene Startgeschichte (`FactionStories.kt`). Sie erscheint nach dem Antippen in der Auswahl, erst
der Knopf darunter legt die Wahl fest; später steht sie im Menü bei der eigenen Fraktion. Das Auswahlbild zeigt drei
typische Figuren des Volks (`factionFaces`).

### Das Pfotenreich

Verkehrte Welt: Die Tiere halten sich Menschen. Dackel, Katze, Mops, Hamster und Dogge ziehen mit dem „Menschen an der
Leine“ und dem Stöckchenkatapult in den Kampf. Etwa jeder zehnte besiegte menschliche Held wird adoptiert, bekommt einen
neuen Namen und kämpft mit (höchstens zwölf Menschen zugleich).

### Eigene Einheitenbilder

183 Einheiten haben ein eigenes Bild (`FactionArtUnits1.kt`, `FactionArtUnits2.kt`, Name `u_…`); die übrigen nutzen
weiter die Körperformen ihres Volks.

### Kunststücke

Wer nichts zu tun hat, jongliert mit Bällen oder Fackeln, spuckt Feuer, spielt Karten, trinkt Whisky, springt Seil,
spielt Jo-Jo oder Flöte, macht Seifenblasen oder zaubert ein Kaninchen aus dem Hut (`Tricks.kt`).

### Kräfte aus der Mythologie

Jede der 196 Volkskreaturen hat eigene Werte und **ein oder zwei Kräfte, die zu ihrer Sage passen** (44 Kräfte
insgesamt, `core/.../Mythos.kt`). Name und Regel stehen im Spiel unter Kreaturen → Ausbilden und im Handbuch. Die Kräfte
zählen in die Balancepunkte und damit in den Preis.

### Ausbilden und Gelege

Unter Kreaturen → **Ausbilden** zahlst du Nahrung und Gold nach Balancepunkten. Dann liegt in der Brutkammer ein
**Gelege**, je nach Volk ein Ei, Baby, Grab, Kokon, Laich, Setzling, Rohling, Gerät, Glutnest, eine Urne oder ein
Rekrutenzelt. Ist der Balken voll, kommt die Kreatur heraus. **Helden zertreten Gelege**; der Preis ist dann verloren.
Ein Nest je 9 Felder, bis zu fünf Vormerkungen, auf Wunsch automatischer Nachschub.

### Grundgarnison

An jedem Eingang (Tor und Löcher) stehen von selbst Wachen, am Anfang zwei, einstellbar von 0 bis 5. Sie bleiben, auch
wenn du angreifst, und stecken an ihrem Posten 15 % weniger ein. Ein Feldzug bricht erst auf, wenn genug daheim bleiben.

## Bewohner und Tiere

**Bewohner:** Jedes der acht besonderen Biome hat 20 eigene Bewohner, zusammen 160. Wird ein Feld in einem Biom
frei gegraben, zieht mit 5 % Wahrscheinlichkeit ein Bewohner dieses Bioms ein. Außerdem kommt an manchen Morgen
einer von selbst. Es leben höchstens 12 zugleich im Berg. Was man mit ihnen tun kann, hängt von ihrem Wesen ab:

- **Nutzwesen** leben friedlich mit und bringen jeden Morgen ihren Ertrag.
- **Zähmbare** kosten 25 Nahrung. Danach bringen sie doppelt so viel ein und beißen Helden in ihrer Nähe.
- **Scheue** lassen sich einmal studieren, das bringt ihren Ertrag sofort. Dann verschwinden sie.
- **Feindselige** beißen Kreaturen und stören die Wichtel bei der Arbeit. Untätige Kreaturen jagen sie, und erlegt
  lassen sie Beute zurück.

Tippe einen Bewohner an, um mehr zu erfahren. Zähmen und Studieren geht im Menü Kreaturen → Schar, dort steht
auch das Bestiarium (wie viele der 160 du schon gesehen hast). Die Zahl in Klammern ist der Ertrag je Tag, der
Studienertrag oder die Beute.

| Biom | Nutzwesen | Zähmbar | Scheu | Feindselig |
|---|---|---|---|---|
| Sandstein | Sandwühler (4 Basalt); Glasskarabäus (3 Gold); Sandkriecher (2 Nahrung); Wüstenassel (3 Basalt); Bernsteinkäfer (2 Essenz); Dünenmaus (2 Nahrung); Sandsteinschnecke (2 Basalt) | Ockerechse (3 Nahrung); Sandkobold (3 Gold); Spurenleser (3 Forschung); Kieselgecko (2 Nahrung) | Staubmotte (15 Forschung); Krustenläufer (12 Forschung); Felszeichner (3 Hingabe); Zeitsandgeist (20 Essenz) | Rieselschlange (25 Gold); Schmirgelwurm (15 Essenz); Rostskorpion (20 Gold); Glutsandviper (20 Essenz); Grabräuberbande (40 Gold) |
| Höllengehöhl | Schwefelkröte (3 Essenz); Aschenwurm (3 Basalt); Kohlenkriecher (4 Basalt); Funkenfalter (2 Essenz); Schlackenkrebs (3 Gold); Höllenratte (1 Nahrung) | Glutimp (3 Essenz); Höllenhundwelpe (2 Gold); Glutsalamander (2 Essenz); Ascheneremit (1 Hingabe); Schwelbock (3 Nahrung) | Lavamotte (15 Forschung); Rauchschleicher (12 Forschung); Qualgeist (25 Essenz); Seelenflämmchen (15 Essenz) | Flammenzunge (25 Essenz); Brandteufelchen (20 Gold); Magmaegel (20 Essenz); Pechspinne (25 Gold); Brutdämon (40 Essenz) |
| Erdmittelpunktgestein | Kristallegel (3 Essenz); Erzfresser (4 Gold); Eisenmilbe (3 Basalt); Magnetkäfer (3 Gold); Kernmotte (2 Essenz); Metallschnecke (2 Gold); Steinsäuger (2 Nahrung) | Schwerkriecher (3 Basalt); Urgesteinsechse (2 Gold); Erzwichtel (3 Gold); Tiefenmaulwurf (4 Basalt) | Tiefenauge (20 Forschung); Herzsteinschimmer (25 Essenz); Kernflüsterer (3 Hingabe); Kristallsänger (18 Forschung) | Drucksplitter (30 Basalt); Diamantwurm (40 Gold); Bebenbringer (25 Basalt); Mantelschlange (25 Essenz); Schwerkraftspinne (30 Gold) |
| Tropfsteinhöhle | Tropfsteinfledermaus (2 Nahrung); Stalaktitenkrabbe (3 Basalt); Tropfwurm (2 Nahrung); Sinterschnecke (2 Basalt); Glühwürmchenschwarm (2 Essenz); Höhlenperlauster (3 Gold); Tropfmolch (1 Nahrung) | Grottenolm (2 Essenz); Klangfledermaus (2 Forschung); Kalkgnom (3 Basalt); Moosbart (3 Forschung) | Echoeule (15 Forschung); Tropfgeist (15 Essenz); Höhlenmaler (3 Hingabe); Kristallgrille (10 Forschung) | Kalkspinne (15 Gold); Säulenkriecher (20 Basalt); Schattenluchs (20 Nahrung); Grottenschrat (30 Gold); Stalagmitenwächter (25 Essenz) |
| Höhlensee | Blindfisch (3 Nahrung); Seeolm (2 Nahrung); Leuchtqualle (2 Essenz); Höhlenkrebs (2 Nahrung); Perlmuschel (3 Gold); Uferschnecke (1 Nahrung); Schlickwurm (2 Basalt); Tiefenbarsch (2 Nahrung) | Seeaal (3 Nahrung); Wasserwicht (2 Essenz); Spiegelkarpfen (2 Gold); Höhlennixe (1 Hingabe); Schwarzwasserotter (3 Nahrung) | Nebelreiher (12 Forschung); Seegeist (20 Essenz); Fährmannskröte (3 Hingabe) | Seekrake (30 Gold); Seeschlange (25 Nahrung); Panzerwels (20 Gold); Hydrabrut (30 Essenz) |
| Höhlentümpel | Tümpelfrosch (2 Nahrung); Kaulquappenschwarm (1 Nahrung); Pfützenmolch (1 Nahrung); Pilzkröte (2 Essenz); Rinnsalschnecke (1 Basalt); Schlickratte (1 Nahrung); Schilfmaus (1 Nahrung) | Schlammspringer (2 Nahrung); Brackwasserkrebs (2 Nahrung); Sumpfschildkröte (2 Gold); Seerosenfee (1 Hingabe) | Tümpelhexe (20 Forschung); Wasserläufer (8 Forschung); Moorlicht (12 Essenz); Krötenkönig (30 Gold) | Sumpfegel (10 Essenz); Mückenwolke (10 Nahrung); Gifttaucher (15 Essenz); Morastwurm (15 Basalt); Blubberkrake (20 Gold) |
| Höhlenmoos | Moosschnecke (2 Nahrung); Pilzling (3 Nahrung); Leuchtpilzkolonie (2 Essenz); Flechtenkäfer (1 Nahrung); Torfmaus (1 Nahrung); Moosfink (1 Nahrung); Myzelwurm (2 Essenz); Farnkriecher (2 Nahrung) | Sporenwichtel (2 Nahrung); Mooshirschkitz (2 Nahrung); Moosgnom (2 Forschung); Mooskobold (2 Gold); Moosdryade (2 Hingabe) | Sporenmotte (10 Forschung); Pilzhüter (3 Hingabe); Waldgeist (20 Essenz) | Moosbär (30 Nahrung); Rankenschlange (15 Nahrung); Kriechwurzel (15 Basalt); Schimmelspinne (15 Essenz) |
| Höhleneis | Frostkäfer (2 Basalt); Schneehase (2 Nahrung); Gletscherschnecke (2 Basalt); Raureiflinge (1 Essenz); Firnratte (1 Nahrung); Eiszapfenfledermaus (1 Nahrung); Eisassel (1 Basalt) | Eisfuchs (2 Nahrung); Polarkauz (2 Forschung); Kristallyakkalb (3 Nahrung); Frostkobold (2 Gold); Eiskristallwesen (2 Essenz) | Eismotte (10 Forschung); Eisgeist (20 Essenz); Schneewicht (2 Hingabe); Gletscherauge (18 Forschung) | Frostwurm (20 Essenz); Reifspinne (15 Gold); Höhleneisbär (35 Nahrung); Frostwolf (25 Nahrung) |

**Tiere:** 30 Tiere tauchen als Ereignisse auf, jedes nur einmal und nur, wenn dein Gebiet ihr Biom hat.
Zwischen den Geschichten erscheinen sie zufällig. Du kannst jedes Tier **zähmen**, dann bleibt es als Gefährte mit
einem dauerhaften Vorteil. Du kannst es auch **jagen** (sofortige Beute) oder **ziehen lassen** (+3 Hingabe).

| Tier | Biom | Zähmen kostet | Als Gefährte | Jagdbeute |
|---|---|---|---|---|
| Höhlenbär | Höhlenmoos | 40 Nahrung | Kreaturen +5 % Schaden | 60 Nahrung |
| Riesenfledermaus | Tropfsteinhöhle | 25 Nahrung | Expeditionen +5 % | 25 Nahrung |
| Blindsalamander | Höhlensee | 20 Nahrung, 10 Essenz | Essenz +5 % | 30 Essenz |
| Grottenwolf | Höhleneis | 35 Nahrung | Kreaturen +5 % Schaden | 40 Nahrung |
| Sandwurm | Sandstein | 50 Nahrung | Graben +10 % | 60 Basalt |
| Glutechse | Höllengehöhl | 20 Nahrung, 15 Essenz | Essenz +6 % | 35 Essenz |
| Kristallhirsch | Erdmittelpunktgestein | 30 Nahrung, 20 Essenz | Forschung +6 % | 50 Gold |
| Riesenspinne | Tropfsteinhöhle | 30 Nahrung | Kreaturen +4 % Schaden, +Furcht | 25 Essenz |
| Höhlenluchs | Höhlenmoos | 25 Nahrung | Expeditionen +6 % | 20 Nahrung |
| Panzerkröte | Höhlentümpel | 20 Nahrung | Nahrung +6 % | 30 Nahrung |
| Mammutkalb | Höhleneis | 40 Nahrung | Arbeit +5 % | 70 Nahrung |
| Feuerkäferschwarm | Höllengehöhl | 15 Nahrung, 10 Essenz | +Furcht, Essenz +3 % | 20 Essenz |
| Höhlenadler | überall | 30 Nahrung | Expeditionen +5 % | 20 Nahrung |
| Schattenpanther | Erdmittelpunktgestein | 40 Nahrung, 10 Essenz | Kreaturen +6 % Schaden | 40 Gold |
| Riesenschildkröte | Höhlensee | 35 Nahrung | +2 Anhängerplätze | 50 Nahrung |
| Grubenpony | Sandstein | 25 Nahrung | Arbeit +6 % | 35 Nahrung |
| Tiefseeotter | Höhlensee | 20 Nahrung | Nahrung +4 %, +Hingabe | 15 Gold |
| Moosziege | Höhlenmoos | 15 Nahrung | Nahrung +5 % | 30 Nahrung |
| Sumpfkrokodil | Höhlentümpel | 40 Nahrung | Kreaturen +5 % Schaden | 45 Nahrung |
| Glühwurmkönigin | Tropfsteinhöhle | 10 Nahrung, 20 Essenz | +Hingabe | 25 Essenz |
| Steinbock | Erdmittelpunktgestein | 25 Nahrung | Graben +8 % | 35 Nahrung |
| Frostfuchs | Höhleneis | 20 Nahrung | Gold +5 % | 20 Gold |
| Höllenrabe | Höllengehöhl | 15 Nahrung, 10 Essenz | Forschung +5 % | 15 Essenz |
| Wühlmauskolonie | Sandstein | 20 Nahrung | Graben +6 % | 20 Nahrung |
| Höhlenkatze | überall | 10 Nahrung | Gold +4 % | 5 Nahrung |
| Nebelreh | Höhlenmoos | 15 Nahrung, 10 Essenz | +Hingabe | 20 Essenz |
| Riesenaal | Höhlensee | 25 Nahrung | Essenz +4 % | 45 Nahrung |
| Schlammsau | Höhlentümpel | 20 Nahrung | Nahrung +8 % | 50 Nahrung |
| Kristallskorpion | Erdmittelpunktgestein | 20 Nahrung, 25 Essenz | Fusion 10 % billiger | 40 Essenz |
| Eule der Tiefe | überall | 15 Nahrung, 10 Essenz | Forschung +6 % | 10 Essenz |

## Reittiere und Aufträge

- **Reittierhort** (ab 9 Feldern, 5 Basalt und 4 Gold je Feld): brütet alle 25 s zufällig eines von fünf Tieren des eigenen
  Volks (20 Nahrung, 8 Gold). Je drei Felder ein Platz; warten schon zwei Tiere ohne Reiter, ruht die Brut.
- **140 Arten**, fünf je Fraktion, in 16 Tierformen: vom Stollenwarg des Bundes bis zum Wirtshausdackel der Bayern.

  | Wesen | Wirkung |
  |---|---|
  | flink | +45 % Tempo, +5 % Leben |
  | stürmisch | +30 % Tempo, +12 % Schaden, +5 % Leben |
  | zäh | +15 % Tempo, +30 % Leben |
  | wild | +20 % Tempo, +18 % Schaden |

- **Aufsitzen geschieht von selbst**, in dieser Reihenfolge: Hauptheld, Söldnerhelden, Angriffs-Bataillone,
  Verteidigungs-Bataillone, alle übrigen. Braucht ein Höherer ein Tier, gibt der Niedrigste seines ab (nicht im Kampf).
  Fällt der Reiter, geht das Tier an den Nächsten. Belagerungsgerät, Sagenwesen und Einheiten auf vier Beinen reiten nicht.
- **Auftrag je Bataillon** (Umschalter im Kreaturen-Menü): **Angriffs-Bataillon** (+10 % Schaden, geht dem Feind entgegen)
  oder **Verteidigungs-Bataillon** (bleibt im Umkreis von 12 Feldern um den Herzstein, besetzt zuerst Mauern, dort −10 %
  Schaden). Bei den Zellen wählt ein Knopf die Angriffs-Bataillone für einen Feldzug aus.

## Bataillone

Ab **3 Einheiten des gleichen Typs** schließen sie sich zu einem **Bataillon** zusammen, mit **9** ist es voll (ein 3×3-Block,
der genau in einen 3 Felder breiten Weg passt). Kommen mehr dazu, füllen sie zuerst bestehende Bataillone; ab 3 freien entsteht
ein weiteres. Fällt ein Bataillon unter 3, löst es sich auf. Der Vorbote, sein Gefolge, Leihgaben und verschmolzene Einheiten bleiben außen vor.

- **Formation:** Stehen zwei Kameraden in der Nähe, nimmt jede Einheit 2 % weniger Schaden und teilt 1,5 % mehr aus,
  jeweils je Einheit im Bataillon (voll: −18 % / +13,5 %).
- **Banner:** Außerhalb der Kämpfe sammeln sich alle um den Bannerträger. Im Kampf nehmen sie sein Ziel, wenn es in
  Reichweite ist. Über ihm weht eine Fahne mit einem Punkt je Einheit, die bei vollem Bataillon golden sind.
- **Ehrentitel:** Nach 20, 50 und 100 erschlagenen Helden heißt es „die Bewährten“, „die Eisernen“ und
  „die Unsterblichen“; Wucht und Formation wachsen mit.
- **Fähigkeiten** hängen von Rolle und Stärke ab. Im Menü Kreaturen → Schar kannst du sie auslösen. Auf „Auto“
  setzt das Bataillon sie selbst ein, sobald Helden nahe sind.

| Fähigkeit | Rolle | ab | Wirkung | Abklingzeit |
|---|---|---|---|---|
| Schildwall | Front | 3 | 10 s −40 % Schaden, 40 % langsamer | 40 s |
| Sturmangriff | Front | 6 | 6 s +60 % Tempo, +30 % Schaden | 45 s |
| Salve | Fern | 3 | sofort ein Schuss jeder Einheit mit 150 % | 30 s |
| Schnellfeuer | Fern | 6 | 10 s ein Drittel schneller | 50 s |
| Sammeln | Unterstützer | 3 | Bataillon und Nachbarn heilen 25 % | 45 s |
| Kriegstrommel | Unterstützer | 6 | 10 s alle Kreaturen in der Nähe +15 % Schaden | 50 s |
| Bombardement | Belagerer | 3 | jede Einheit beschießt einen Helden samt Umgebung | 40 s |
| Stellung beziehen | Belagerer | 6 | 12 s unbeweglich, +40 % Schaden | 50 s |
| Unerschütterlich | alle | 9 | 8 s fällt keine Einheit | 75 s |

### Formationen, Wurfspeere, Kriegselefanten

| Formation | Wer | Wirkung |
|---|---|---|
| Schildwall | Front | von vorn −30 % Schaden, hinteres Glied weitere −25 %, 25 % langsamer |
| Phalanx | Front | +20 % Wucht, lange Spieße, von vorn −25 %, von der Seite +25 % Schaden, 40 % langsamer |
| Schildkröte | Front | Geschosse nur 35 % Schaden, −35 % Wucht, 55 % langsamer |
| Keil | Front | +25 % Wucht, +15 % Tempo, +10 % erlittener Schaden |
| Igel | alle | −15 % Schaden von überall, 40 % langsamer |
| Plänklerkette | Fern | Geschosse −33 %, +10 % Tempo |
| Staffelfeuer | Fern, Belagerer | +15 % Schaden, +15 % erlittener Schaden |

Jedes Volk hat eine Paradeformation (`Formation.signature`). Auf „Auto“ wählt der Bannerträger nach Lage. Fünf Fernkämpfer
haben nur 5 bis 8 Speere je Welle und wechseln dann in den Nahkampf; acht Frontkämpfer werfen im Anlauf ein bis zwei.
Belagerungselefant und Elefantenreiter trampeln Helden nieder und laufen unter 25 % Leben fünf Sekunden Amok.

## Bündnisse und Siegbedingung

`Alliance.kt`: Kulte im Einzelspiel haben `Npc.regard` (−100 … 100), einen Erzfeind (`grudgeOf`) und die Zustände `TRUCE` und `ALLY`.
`setStance` ändert die Haltung, `payTribute` hebt das Ansehen, `allianceDay` läuft täglich. Zwischen Mitspielern gilt ein Bündnis, sobald
beide es wollen (`allySeats`/`alliedBy`, reist als `ally` in der Info mit); Tribute sind Taten der Art `tribute`. **Der Server muss dafür
auf demselben Stand sein**, ältere Fassungen verwerfen beides. `WinRule.VERNICHTUNG` schaltet die anderen Siegwege ab.

## Zauberbuch

`Spells.kt`: 99 Zauber als Datenliste – zwölf für alle, drei je Volk (Kreis 1–3). Jeder besteht aus Wirkungen (`SpellAct`), daraus
entsteht auch der Beschreibungstext. `Game.castSpell` wirkt sie, `spellLevel` steigt mit den Würfen. `shatterHeart` läuft, sobald ein
Kult fällt: Dessen Zauber landen in `spellSpoils`, und `swell` verdreifacht ab dann jede Welle (Bruder Aldric bleibt einzeln).
Leitbilder heißen `s_<motif>` (`FactionArtSpells.kt`). Ein neues Volk braucht drei Einträge, sonst schlägt `SpellTest` an.

## Waffenschmiede, Ankleidekammer, Munition

`Armory.kt`: 25 Stücke (`Gear`), Plan je Einheitenart (`Loadout`, Reiter „Kleider“ unter Kreaturen), Lager und Aufträge.
`missingGear` sagt, was fehlt; mit `auto` schmiedet die Schmiede es selbst (lässt je 40 Basalt und Gold übrig). In Friedenszeiten
läuft `gearErrand`: Die Einheit geht zur Schmiede, legt das Stück an und freut sich (`rejoice`). Gezeichnet wird es als `g_<name>`
(`FactionArtForge.kt`) in `drawGear`. Pfeilmacherei und Kugelgießerei füllen das Munitionslager (`Ammo`); `loadAmmo` nimmt je Schuss
ein Stück. Haupthelden, Verbündete und Laborgeschöpfe tragen nichts aus der Schmiede.

## Laune, Liebe, Bier

`core/Moods.kt`: Jede Einheit hat Zufriedenheit (0–100), Gefühle und Sprechblasen. Unter 15 für 45 Sekunden flieht sie oder
läuft als Gegner über (höchstens eine je Minute). Der Ausschank (`Pour`) hebt die Laune und macht im gleichen Maß betrunken
(Tempo und Schlagfolge ×0,3). Fässer machen Angreifer betrunken. Heimliche Paare: Fällt einer, gerät der andere in Blutrage.

## Tonlagen

`core/Tones.kt`, Regeln und Quellen in [docs/stil.md](docs/stil.md): Jedes Volk ist niedlich, grausam, kosmisch, unheimlich vertraut
oder betörend. Davon hängen ab: eine kurze, einmalige Wirkung je Angreifer, dessen Sprüche und die Augen, die nachts aus dem Fels blinzeln
(`Renderer.drawWatchers`).

## Wochen, Glück und Auftritt

`core/Charm.kt`: Alle drei Tage eine von 14 Wochen (`Week`), Glück und Moral je Angriff, Kombozähler und nach jeder Welle ein Rang F–SSS mit
vier verdeckten Karten (`Show`). Eigener Zufall (`charmRng`), in Partien gegen andere aus. Letzte Worte und Nachrufe stehen in `Moods.kt`.

## Besondere Wellen

`core/Twists.kt`: Ab Spiellänge Kurz ist etwa jede vierte Welle eine von zehn besonderen (Schildprozession, Eilmarsch, Schützenfest, Pilgerzug,
Fackelzug, Eisheilige, Betriebsausflug, Goldtransport, Blutschwur, Siechenzug), aus dem Startwert bestimmt. Ankündigung am Morgen und unter
Menü → Siege. Nicht in den ersten drei Wellen, nicht in Bosswellen, nicht klassisch, im PvP oder im Nachleben.

## Hauptleute der Lichtwacht

`core/Chiefs.kt`: Ab 25 Wellen führen Hauptleute die Wellen 13, 25, 38, 50 … an (Mutter Oberin, Kanonikus Bumm, Henker, Glöckner, Minnesänger),
jeder mit eigener Fähigkeit und einem Ausbruch unter halbem Leben. Die letzte Welle gehört immer Bruder Aldric. Reihenfolge aus dem Startwert.

## Koop-Abgleich

`core/Live.kt`: Der gewöhnliche Spielstand kennt keine laufende Welle. Der Gastgeber schickt sie deshalb zusätzlich mit (`saveLive`), Mitwächter laden ein
Abbild (`Game.mirror`), das zwischen zwei Ständen weiterrechnet, aber weder Wellen startet noch Sieg oder Niederlage feststellt. `carryOver` übernimmt Figuren vom vorigen Stand.

## Einmarsch und Heimweg

`core/Homeward.kt`: Helden treten in Trupps ein (`nextEntry`), Einheiten gehen nach der Welle an ihren Platz zurück (`homePath`). Ohne das lagern sie am Tor und erschlagen jeden beim Eintreten.
Dazu der Sammelpunkt (`setRally`) und „Stellung halten“ (`holdLine`, wirkt in `holdPost`).

## Kettenreaktionen

`core/Reactions.kt`: Gift + Feuer verpufft, Frost + Wucht zersplittert, Feuer + Nässe oder Eis dampft, Nässe + Blitz schließt kurz, Betrunkene brennen.
Ausgelöst wird in `Game.damageHero`, also von jeder Schadensquelle. Der Zustand jedes Helden ist an der Figur zu sehen (`Renderer.drawAilments`).

## Geschosse und Einschläge

`app/Missiles.kt` zeichnet zu jeder Schadensart ein eigenes Geschoss und einen eigenen Einschlag. Treffer tragen dafür ihre Schadensart (`Effect.type`);
Speere, Steine und Wasser sagen es über `Effect.missile`. Treffer ohne beides werden nach ihrer Farbe eingeordnet.

## Laufende Schlachten im Spielstand

`core/Live.kt` legt eine laufende Welle unter „fight“ in den Spielstand (`fightJson`/`readFight`): Helden, Warteschlangen, Wunden, Schäden an Bauten, Wertung.
Nach dem Laden geht der Kampf dort weiter. Stürzt die App dabei ab, beginnt die Welle beim nächsten Start von vorn (`MainActivity.safeFight`). Runden im Nachleben, Feldzüge, Raubzüge samt Ziel und die Wachen der Kulte gehören dazu.

## PvP nach einem Neustart fortsetzen

`core/MatchSave.kt` ergänzt den Spielstand um alles, was ein PvP-Spiel braucht (Kulte, KI-Dörfer, fremde Gebiete, Taten); `app/MatchFile.kt` hebt ihn samt
Zugang in `pvp-match.gz` auf (alle 30 s und beim Verlassen der App). Beim nächsten Start bietet die App den Wiedereinstieg an, solange der Server das Spiel hält (zwei Stunden).

## Trophäenkammer

`core/Trophies.kt`: Jede abgewehrte Boss- oder besondere Welle hinterlässt eins von 16 Andenken, gezählt je Partie (`MatchStats.trophies`) und je
Profil. Zu sehen im Spielerprofil unter Ziele, die Köpfe der laufenden Partie auch auf Pfählen am Herzstein. Rein zur Zierde, keine Boni.

## Nachtragende Helden

`core/Grudges.kt`: Ab der zweiten Welle entkommt ein tödlich getroffener Wellenheld mit 5 % (35 %, wenn er vorher jemanden niedergeschlagen hat)
und kommt zwei Wellen später zurück: Spitzname nach der Schadensart, +45 % Leben und +20 % Schaden je Stufe, −40 % gegen diese Schadensart,
+60 % gegen eine andere. Höchstens zwei gleichzeitig, höchstens drei Stufen, nicht im PvP und nicht im Nachleben. Steckbriefe: Menü → Siege.

## Etagen

`core/Floors.kt`: Ein bis vier Etagen im Einzelspiel (`Game(floors = …)`). Alle liegen im selben Feldraster, getrennt durch 14 Reihen harten
Fels, damit keine Reichweite durch die Decke geht; graben, bauen, kämpfen und speichern gehen deshalb unten wie oben. `Game.shafts` verbindet
Treppenfelder, `neighbors` und das Wegfeld der Helden folgen ihnen. Jede tiefere Etage hat alte Gänge, Truhen und ein Loch (`holes`), aus dem
Trupps steigen, sobald es angeschlossen ist. `FloorMaps.kt` zeichnet die Minimap je Etage. `Renderer.depthTile` gibt jeder Tiefe ihr
Gestein (Moos, Pfützen und Zapfen, Glutrisse), dazu steigen Sporen, fallen Tropfen oder treibt Glut.

## Nachleben

`core/Afterlife.kt`, Siegbedingung `WinRule.NACHLEBEN`: Statt der Lichtwacht gibt es ein Gegenüber (`Widerpart`). Jede Runde fallen Kopien
aller Kämpfer beim anderen ein (`startExchange`), erst mit 35 % Kraft, dann mit mehr. Seine Seite wird berechnet (`echoHurt`), seine Kopien
kommen wirklich durchs Tor. Grundgedanke nach dem Add-on [„Afterlife“ für Battle for Wesnoth](https://forums.wesnoth.org/viewtopic.php?p=627603)
von Vasya N.; Code und Karten sind nicht übernommen. Eigene Zutat: Gefallene gehen als Schatten mit.

## Neutrale Gebäude

`core/Wonders.kt`: Acht Bauten, die ab Tag 2 über Nacht auftauchen und zwei Tage bleiben. Wer zuletzt allein davorstand (`contest`), dem
dienen sie; jeder hat eine Wirkung für dich und eine für die Angreifer. `claimWonder` schickt drei Leute hin. Bilder: `FactionArtWonder.kt` (24×24).

## Zwischenfälle

`core/Mishaps.kt`: Nach vier Minuten und dann alle vier bis acht passiert eine von acht Albernheiten (Ziege, Frosch, Elster, Käse, Sau, Pfeffer, Plumpsklo,
Wichtelstreik), nie in Partien gegen andere. `Caper` ist die Figur auf der Karte, `mishapNews` meldet der App, was sie mit Geräusch und
Fenster erklärt (`UiOverlay.showMishap`). Abbestellte Fenster stehen in `Settings.mishapMuted`.

## Spielerprofil

`core/Profile.kt`, gespeichert über `app/Profiles.kt`. Jeder Sieg bringt einen Punkt, drei von 30 Skills stehen zur Wahl
(sechs Äste, je fünf, bis Stufe 5; ein Skill braucht den darunter). Spielerlevel = 1 + verteilte Punkte. Skills gelten ab der
nächsten Partie und nie gegen andere Menschen. Dazu Statistik je Partie (die letzten 30) und gesamt, 24 Meilensteine und
bis zu sechs Profile je Gerät. Nach jeder Welle gibt es eine von drei Belohnungen (`WaveReward`), nur für diese Partie.

## Kreaturenlabor

**Wo?** Im Spiel unter **Kreaturen → Fusion**. Dort liegt alles, was verschmilzt: das Labor (zwei Urwesen zu einer
neuen Kreatur), Einheiten verschmelzen, Dämonen-Aspekte und das Ritual der Legenden. Ein Tipp auf den Fusionsaltar auf
der Karte öffnet denselben Reiter, und auch im Hauptmenü gibt es „Kreaturenlabor (Fusion)“. Entwerfen geht sofort,
ausbrüten erst mit einem Fusionsaltar. Fehlt der Altar noch, sagt der Reiter, was zu tun ist.

<img src="docs/screenshots/features/fusion.png" width="260">

Im **Kreaturenlabor** bastelst du bis zu **drei eigene Kreaturen**. Dafür wählst du zwei Urwesen und
bestimmst für jedes Körperteil (Kopf, Rumpf, Arme, Beine, Schwanz, Flügel), von welchem es stammt. Die Teile setzen
die Werte zusammen:
- Leben vor allem aus dem Rumpf.
- Angriff aus Armen und Kopf.
- Tempo aus den Beinen, Flügel geben +15 %.
- Reichweite aus Kopf oder Armen.
- Rüstungsklasse aus dem Rumpf.

Außerdem legen die Teile fest, wie viele **Köpfe** und **greifende Hände** die Kreatur hat. Danach wählst du bis zu
**drei Gaben**, entweder aus den Gaben der gewählten Körperteile oder die Gabe deiner Fraktion (jede der 28
Fraktionen hat eine). Im Spiel brütest du die Entwürfe unter Kreaturen → Fusion am Fusionsaltar aus (Essenz nach
Stärke, 30 Nahrung, höchstens 6 zugleich). Unikate bilden keine Bataillone.

| Urwesen | Leben | Angriff | Tempo | Köpfe | Hände | Kopf | Rumpf | Arme | Beine | Schwanz | Flügel |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Höhlenwolf | 60 | 9 | 1.4 | 1 | 0 | Reißzähne | Rudelfell | Pfotenhieb | Hetzläufe | Buschiger Schwanz | – |
| Grottenbär | 120 | 11 | 0.8 | 1 | 2 | Brüllen | Dickes Fell | Prankenschlag | Bärenstand | – | – |
| Grabspinne | 50 | 7 | 1.3 | 1 | 2 | Giftbiss | Spinndrüsen | Fangbeine | Achtbeinig | – | – |
| Aschenskorpion | 70 | 9 | 1.0 | 1 | 2 | Facettenblick | Chitinpanzer | Scheren | Wüstenläufer | Giftstachel | – |
| Riesenfledermaus | 35 | 6 | 1.6 | 1 | 0 | Echoortung | Leichtbau | Daumenkrallen | Kopfüber | – | Ledrige Schwingen |
| Tiefenkrake | 80 | 8 | 0.8 | 1 | 4 | Tintenwolke | Schleimhaut | Saugnäpfe | Kriechen | – | – |
| Glutechse | 65 | 8 | 1.1 | 1 | 2 | Glutzunge | Schuppen | Klauen | Echsenspurt | Nachwachsender Schwanz | – |
| Höhlenaffe | 90 | 10 | 1.1 | 1 | 2 | Grimasse | Muskelberg | Werferarme | Kletterer | Greifschwanz | – |
| Sichelmantis | 45 | 12 | 1.3 | 1 | 2 | Lauerblick | Grüner Leib | Sichelarme | Sprungbeine | – | Hautflügel |
| Höhlengreif | 70 | 9 | 1.4 | 1 | 0 | Adlerauge | Federkleid | Fänge | Löwenpranken | Löwenschweif | Greifenschwingen |
| Felsenpython | 55 | 8 | 1.2 | 1 | 0 | Giftzähne | Würgeleib | Umschlingen | Schlängeln | Rassel | – |
| Schlundkröte | 60 | 6 | 0.9 | 1 | 0 | Klebzunge | Krötenhaut | Patschhände | Froschsprung | – | – |
| Panzerkäfer | 90 | 8 | 0.8 | 1 | 2 | Geweihzangen | Panzerdecken | Grabbeine | Sechsbeinig | – | Deckflügel |
| Höllenhund | 75 | 10 | 1.3 | 2 | 0 | Zwei Mäuler | Schwefelfell | Krallen | Höllenhatz | Flammenschweif | – |
| Höhlenhydra | 110 | 9 | 0.8 | 3 | 0 | Drei Häupter | Schlangenleib | Stummel | Kriechen | Peitschenschwanz | – |
| Steingolem | 150 | 10 | 0.6 | 1 | 2 | Runenauge | Steinleib | Felsfäuste | Säulenbeine | – | – |

**Inventar nach RuneScape:** Jede gebastelte Kreatur hat eine Ausrüstung und eine Tasche mit 28 Plätzen (4 × 7).
Welche Plätze die Ausrüstung hat, hängt vom Körper ab:
- ein Helm je Kopf (die Hydra trägt drei);
- eine Waffe oder ein Schild je greifender Hand (der Krake hat vier, Pfoten greifen nicht);
- Beinschutz und Stiefel nur mit Beinen, Handschuhe nur mit Händen, eine Schwanzzier nur mit Schwanz;
- dazu Amulett, Umhang, Rüstung und Ring.

In der Tasche wählst du wie im Rechtsklickmenü **Anlegen**, **Verkaufen** oder **Wegwerfen**. Tippst du einen getragenen
Gegenstand an, legst du ihn ab. Gegenstände kaufst du beim Händler, sobald ein Markt steht. Erschlagene Helden lassen mit
8 % Chance etwas in die Tasche ihres Bezwingers fallen. 36 Gegenstände in Bronze-, Eisen-, Gold- und Runenfarben geben
Angriff, Abwehr, Leben, Tempo, Reichweite oder eine Gabe (Gift, Betäubung, Lebensraub …). Helm, Waffen, Schilde,
Rüstung und Umhang sieht man an der Kreatur, ebenso Flügel, Schwanz und weitere Köpfe.

## Wege, Wasser und Handel

**Wege sind drei Felder breit.** Jede Grabmarkierung erfasst das Feld und seine acht Nachbarn, also ergibt eine
gezogene Linie einen Gang von drei Feldern Breite. Brücken und Straßen werden ebenso breit gelegt. So passt ein volles
Bataillon (3×3) hindurch.

| Bau | Kosten | Wirkung |
|---|---|---|
| Werft | 60 Basalt, 60 Gold | direkt am Wasser; Hafen für 3 Schiffe je Werft |
| Wasserbrutplatz | 50 Basalt, 40 Gold | direkt am Wasser; alle 90 s schlüpft ein Wassergeschöpf (15 Nahrung), höchstens 2 je Brutplatz. Wassergeschöpfe kämpfen am Ufer mit +30 % Wucht |
| Brücke | 30 Basalt, 10 Gold | auf tiefem Wasser neben festem Boden: macht es begehbar |
| Straße | 4 Basalt | auf Gang oder Brücke: eigene Einheiten +20 % Tempo, +5 % Verteidigung |
| Markt | 50 Basalt, 60 Gold | kauft und verkauft Basalt, Nahrung, Essenz, Forschung und Relikte (Aufschlag 25 %, Abschlag 20 %, Feilschen hilft) |
| Taverne | 45 Basalt, 50 Gold | Gerüchte: ein Fundort im Niemandsland, 10 s freie Sicht auf ein Feindesgebiet, oder wer in der nächsten Welle kommt |
| Söldnergilde | 90 Basalt, 150 Gold | nur eine; siehe unten |

**Schiffe:** Fischerboot (+1 Nahrung je 3 Wasserfelder am Morgen, höchstens 25), Handelsschiff (+30 Gold am Morgen),
Galeere (beschießt Helden bis 3 Felder vom Ufer).

**PvP-Abgleich:** Mitspieler sehen voneinander Gänge, Räume, Bauten, Brücken und Straßen. Was jemand im Niemandsland
gräbt, ist für alle offen; ein gelöster Fundort und eine erschlagene Bestie sind für alle weg. Die Raubzüge der
Prunkvollen und Großen Gilde gehen im PvP bevorzugt gegen einen Mitspieler: Bei Erfolg brennt bei ihm ein Bauwerk
nieder oder bis zu fünf seiner Kreaturen werden niedergestreckt. Die Söldnerhelden der Mitspieler stehen in der Gilde
zum Abwerben – nur wenn dein Vorbote beliebter ist; dann wechselt der Held beim nächsten Abgleich wirklich die Seite.

**Nebel des Krieges (PvP):** Sichtbar ist nur das eigene Gebiet, der Umkreis eigener Gänge und was du im Niemandsland
gegraben hast. Gerüchte aus der Taverne lüften ihn kurz.

### Söldnergilde

- **Söldnergilde:** jeden Tag 3 zufällige Einheiten zu horrenden Preisen (Wert ×5).
- **Prunkvolle Söldnergilde** (Ausbau 1000 Gold, die Gildenkasse zahlt mit): 13 zur Wahl, dazu jeden Tag ein
  Raubzug. Die Söldner sind **echte Truppen auf der Karte** (mit goldener Münze über dem Kopf). Sie marschieren von der
  Gilde zum Tor und bekämpfen unterwegs jeden Helden in der Nähe. Jenseits des Tors kämpfen sie im Feindesland, dann
  rennen sie zurück zur Gilde. Sie kämpfen, bis ein feindliches Bauwerk fällt oder fünf feindliche Einheiten tot sind;
  wer unterwegs fällt, ist fort. Die Beute wird erst bei der Heimkehr verteilt: 60 % des **Marktwerts** alles
  Erschlagenen und Zerstörten. Ein Bauwerk zählt samt geplünderten Vorräten vierfach (Gold plus Basalt zum Marktpreis).
  Die Hälfte davon geht an dich, die andere Hälfte in die Gildenkasse.
- **Tresor:** Jede Gildenstufe erweitert das Lager um 1500, damit ihre Preise überhaupt bezahlbar sind.
- **Große Söldnergilde** (nach 5 erfolgreichen Raubzügen): doppelte Truppen auf zufälligen Stufen, mindestens zwei
  Helden je Raubzug, dauerhaft Training von 3 zufälligen Stufe-3-Kreaturen (Wert ×10) und jede Woche ein Held zu
  absurden Preisen.
- **Ruf** (Ansehen, Pakte, Beliebtheit des Vorboten) macht Söldner billiger.
- **Helden abwerben** kostet 1500 Gold und braucht hohen Ruf (ab 50) und eine mindestens gleich große Gilde. Außerdem
  muss dein Vorbote **beliebter** sein als der Zielfeind. Feinde mit großer Gilde können deine Söldnerhelden auf
  dieselbe Weise abwerben.

## Blödsinn im Leerlauf

Untätige Figuren stehen nicht steif herum. Etwa alle 15–20 Sekunden macht jede Figur Unsinn, jede zu ihrem eigenen
Zeitpunkt. Bei einer großen Schar ist also fast immer irgendwo etwas los. Die GIFs sind echte Bilder aus dem Spiel:
`FeatureShotsTest` zeichnet die Karte mit dem echten Renderer (Robolectric), `docs/gags/frames_to_gif.py` macht daraus
die Animationen. Nur „Atmen vorher und nachher“ ist nachgebaut (`docs/gags/make_gags.py`), weil es den alten Stand zeigt.

**Atmen mit Nachschwingen.** Vorher sank der ganze Oberkörper samt Kopf starr ab. Jetzt hebt sich erst der Rumpf, und
der Kopf folgt einen Takt später.

![Atmen vorher und nachher](docs/gags/atmen.gif)

**Skelettkrieger** und andere Knochige (Untote, Grabwächter):
- werfen den Schädel hoch (der Kiefer bleibt auf dem Hals);
- verlieren den Kopf, suchen ihn und setzen ihn wieder auf;
- prellen den Schädel wie einen Ball.

Beim Jubeln fliegt der Kopf mit, vor der Welle klappern die Zähne, und bei Hunger fallen die Krümel durch die Rippen.

![Skelett-Gags](docs/gags/skelett.gif)

**Alle Kreaturen:** Pirouette, Hinfallen mit Sternchen, Tanz, Einschlafen (mit Schnarchen und Hochschrecken),
Niesen und eine grüne Wolke.

![Kreaturen-Gags](docs/gags/kreaturen.gif)

**Je nach Lage:**

| Lage | Was passiert |
|---|---|
| Welle abgewehrt | 6 Sekunden Jubel mit Konfetti für alle, Wichtel springen mit |
| Held in der Nähe erschlagen | die Kreaturen daneben jubeln kurz |
| Welle in weniger als 10 s | Zittern und Schweißtropfen, Wichtel ducken sich hinter ihre Hacke |
| keine Nahrung mehr | Magenknurren und Denkblase mit Hähnchenkeule; Skelette verlieren Krümel; Wichtel knabbern an der Hacke |
| Stimmung unter 30 | Schmollen: Rücken zudrehen, Steinchen wegkicken, Regenwolke über dem Kopf |
| Blutmond | Heulen mit erhobenem Kopf |
| Höhleneis | häufiger Ausrutschen und Hinfallen |
| Höllengehöhl | Schwitzen, Dampf und Luftfächeln |
| Höhlenmoos | häufiger Niesen (Sporen) |
| Held hat unter 35 % Leben | Schlottern |
| Kreatur lässt neben einem Helden eine fahren | der Held hält sich die Nase zu und weicht zurück |

![Lage-Gags](docs/gags/lage.gif)

**Wichtel** ohne Arbeit jonglieren mit der Spitzhacke, hauen sie sich selbst auf den Kopf oder halten ein Nickerchen.

![Wichtel-Gags](docs/gags/wichtel.gif)

**Helden**, die gerade stehen (nie der Boss), kämmen sich die Haare, posieren mit Glitzern oder stolpern in einer
Staubwolke und schauen sich um, ob es jemand gesehen hat.

![Helden-Gags](docs/gags/helden.gif)

Der Skelettkrieger hat dafür einen eigenen Körper mit Lauf- und Angriffsbildern. Gebastelte Kreaturen aus dem Labor
lassen die Kopf-Gags aus, sonst bliebe der Helm in der Luft hängen.

## Körperformen der Völker

Früher teilten sich alle 200 Einheiten drei Goblin-Bilder und unterschieden sich nur in der Farbe. Jetzt gibt es dreizehn
weitere Körperformen:
- Tier
- Spinne
- Schleim
- Vogel
- Schlange
- Teufel
- Hüne
- Geschütz
- Drache
- Geist
- Robe
- Krieger und Schütze

Jede Einheit bekommt ihre Form nach ihrem Wesen. Tauben sind Vögel, Riesen Hünen, Dämonen Teufel, und jedes Belagerungsgerät ist ein Geschütz. Die Grundfarbe richtet sich nach dem Volk: Menschen
blau, Dämonen rot, Zwerge braun, die Stille steingrau. Lauf- und Angriffsbilder entstehen aus den Formen selbst (die
Füße gehen im Schritt auseinander, beim Zuschlagen rückt der Oberkörper nach vorn). Die mittlere Reihe läuft:

![Körperformen der Völker](docs/gags/bestiarium.gif)

### Jede Einheit sieht anders aus

Dazu kommen zwanzig Körper für einzelne Völker:
- Menschen: Landsknecht mit Barett und Hellebarde, Armbrustschütze mit Eisenhut, Feldpriester mit Tonsur
- Elfen mit silbernem Langhaar und spitzen Ohren: Klingentänzer, Waldläufer mit Kapuze, Sternensänger
- Nordleute mit rotem Bart und Fell: Berserker mit Rundschild und Axt, Bogenschütze, Runenskalde, Walküre
  mit Flügelhelm
- Gnome mit Zipfelmütze und Rauschebart: Schraubenschlüssel, Blasrohr oder Trank
- Zwerge mit Helm und Bart: Axt, Armbrust oder Runenhammer
- Golem (mit Leuchtkern)
- Huhn mit Kamm
- Gargoyle
- Drachling
- Lindwurm

Teilen sich zwei Einheiten eines Volkes dieselbe Form, bekommen sie Ausrüstung aufgestempelt:
- Hörner
- Helm
- Schild
- Rückenstacheln
- Federbusch
- Krone
- hellere oder dunklere Farbe

Die Ausrüstung richtet sich nach der Stufe:
- **Stufe 1** bleibt schlicht.
- **Stufe 2** trägt Schild, Helm oder Hörner und zwei silberne Rangpunkte unter den Füßen.
- **Stufe 3** trägt eine Krone oder einen Helmbusch und drei goldene Rangpunkte. Sie steht außerdem ein Stück größer da.

Golems unterscheiden sich im Stoff: Lehm, Kristall, Runenstein, Obsidian, Eisen und Gold. Auch einige Völker haben ein
eigenes Zeichen:
- Orks tragen Eisenhelme.
- Gremlins haben Stachelrücken.

Ein Test (`LooksTest`) prüft, dass innerhalb eines Volkes keine zwei Einheiten gleich aussehen.

| Gnome, Zwerge, Menschen, Golems | Drachen, Hühner, Gargoyles, Tauben | Orks, Elfen, Bund, Gremlins |
|---|---|---|
| <img src="docs/screenshots/features/voelker-a.png" width="260"> | <img src="docs/screenshots/features/voelker-b.png" width="260"> | <img src="docs/screenshots/features/voelker-c.png" width="260"> |

### Bauten, Fallen und Räume der Völker

Alle 31 Völker haben eigene Bilder für ihre Bauten, Fallen und Nahrungsräume. Früher waren das umgefärbte
Standardbilder.

- **Verteidigungsbauten:** Jedes Volk hat sein eigenes Bauwerk, zum Beispiel:
  - die Pilzkuppel des Bundes
  - das Torii Japans
  - das Steintor der Zwerge mit Bartgesicht
  - der Tentakelturm mit Auge der Lovecraft-Wesen
  - der Hühnerstall mit krähendem Hahn
  - der weiß-blaue Maibaum Bayerns

  Ein zweites Bild läuft als kleine Schleife: Fahne weht, Runen leuchten auf, Auge öffnet sich, Zeiger tickt,
  Bänder flattern.
- **Fallen:** Jede Falle hat ein ruhendes, getarntes Bild und ein ausgelöstes, das die Wirkung zeigt:
  - Knochenhand greift aus dem Grab
  - Kobras schießen aus dem Korb
  - Wolfseisen schnappt zu
  - Blitze springen aus dem Kabelsalat
  - Bierfass schwappt über

  Im Baumenü zeigt jede Falle ihr echtes Bild statt eines Symbols.
- **Nahrungsräume:** Auf jedem zweiten Feld steht Schmuck, der sich ab und zu regt:
  - Ähren wiegen sich
  - ein Funke springt vom Zahnrad
  - ein Kirschblütenblatt fällt
  - im Maßkrug steigen Bläschen

| Verteidigungsbauten | Fallen (ausgelöst) | Nahrungsräume |
|---|---|---|
| <img src="docs/screenshots/features/voelker-bauten.png" width="260"> | <img src="docs/screenshots/features/voelker-fallen2.png" width="260"> | <img src="docs/screenshots/features/voelker-raeume.png" width="260"> |

Auch die allgemeinen Bauten haben eigene Bilder: Musterhalle mit Waffenständer und Banner, Belagerungswerk mit Kran
und Esse, Gesandtschaft mit gekreuzten Flaggen, Schreibstube mit Kerzenlicht, Bekehrungskanzel mit glühendem Auge.
Brücke und Straße zeigen im Baumenü ein eigenes Bild.

<img src="docs/screenshots/features/bauten-allgemein.png" width="520">

So sieht ein Volk zu Hause aus: Nahrungsraum, zwei Verteidigungsbauten, eine Reihe Fallen im Gang und alle sieben
Einheiten. Oben links Bayern (Breznstube, Maibaum, Bierfallen), oben rechts Japan (Reisfeld, Torii, Kettenklingen),
unten links Lovecraft (Tiefenbeet, Wahnsinnsturm, Glyphennetz), unten rechts Zwerge (Pilzkeller, Steintor,
Steinlawine).

<img src="docs/screenshots/features/heim.png" width="620">

Mehrköpfige Bastelkreaturen tragen ihre weiteren Häupter auf geschuppten Hälsen. Die Häupter sind heller als der
Körper und haben Horn, Auge, Zähne und eine Zunge, die ab und zu herausschnellt.

<img src="docs/screenshots/features/hydra.png" width="520">

### Böden und Ruinen

Jeder Nahrungsraum eines Volks hat seinen eigenen Boden. Es gibt 18 Muster: Dielen, Ackerfurchen, Tatami, Mosaik,
Lava mit glühenden Rissen, Schwefel, Eis mit Sprüngen, Moos, Gras, Stroh, Kopfstein, Eisenplatten, rissiger
Schlamm, Wasser, Teppich, Grabplatten, Lebkuchen und leuchtende Pilzerde. Der Raum färbt sie in seiner Farbe ein,
und die Raumdeko steht obendrauf.

<img src="docs/screenshots/features/boeden.png" width="720">

Zerstörte Bauten bleiben als Ruine stehen, bis du sie neu baust. Die Ruine ist der untere Teil des eigenen Bildes
mit einer gezackten Bruchkante. Sie ist verkohlt und von Steinhaufen umgeben, zwei Rauchfäden steigen auf und Glut
glimmt nach. In zerstörten Räumen liegt die Deko umgestürzt im Schutt. Ruinen werden im Spielstand gespeichert und
entstehen auch durch PvP-Überfälle. Oben im Bild die Ruinen, darunter die Bauten unversehrt, unten zerstörte Räume.

<img src="docs/screenshots/features/ruinen.png" width="420">

### Bewohner, Volksfarben, Sagenwesen und Gegenstände

**Bewohner:** Die 160 Bewohner der Biome sehen nicht mehr aus wie die Truppen einer Fraktion. Jeder trägt die
Hautfarben seines Bioms (drei je Biom, etwa Gelb, Sand und Orange im Sandstein, Weiß, Blau und Grau im Eis), dazu
eine eigene Abstufung (hell, normal, dunkel) und eine eigene Größe. Innerhalb eines Bioms gleicht keiner dem
anderen; ein Test prüft das.

<img src="docs/screenshots/features/bewohner-1.png" width="720">

**Volksfarben:** Herzstein, Wichtel und Tor tragen die Farben des eigenen Volks. Der Kristall leuchtet in der
Volksfarbe, die Wichtel haben die Volkshaut (der Bund behält seine braunen Wichtel), und das Torholz ist getönt.
Die Hand hat drei Stile: die tragende Hand, eine glühende Kohlehand (Brandmal: Asche, Dämonen, Drachen, Gremlins, Liebeswesen) und eine knöcherne Klaue (Griff: Grab, Untote, Vietnam, Slawen, Lovecraft, Gargoyles, Golems, Lateinamerika).

<img src="docs/screenshots/features/volksfarben.png" width="620">

**Sagenwesen:** Einhorn, Dschinn, Phönix und Leviathan, die zehn Mythischen Wesen im Niemandsland, der Vorbote und
der Überläufer haben eigene Bilder statt umgefärbter Einheiten.

<img src="docs/screenshots/features/sagenwesen.png" width="720">

**Grundräume:** Jedes Volk schmückt die sechs Grundräume (Brutkammer, Pilzfarm, Schatzkammer, Werkstatt, Tempel
und Fusionsaltar) auf seine Art, zusammen 162 Bilder. Ein paar Beispiele:
- Bei den Dämonen brütet ein Lavaei in Ketten, bei den Bayern eine Wiege mit Rautenkissen und bei den Gnomen ein Bettchen.
- Die Japaner bewahren ihr Gold bei einer Winkekatze auf, die Iren unter einem Koboldhut.
- Zur Andacht stehen bei den Hühnern ein Hahn auf der Stange, bei den Elfen ein Sternkelch und in Lateinamerika ein
  Zuckerschädel.

Der Bund behält Ei, Pilz, Gold, Amboss, Kerzen und Siegel. Ein Test prüft, dass jedes andere Volk alle sechs
eigenen Bilder hat.

<img src="docs/screenshots/features/grundraeume-2.png" width="620">

**Gegenstände:** Alle 36 Gegenstände im Inventar haben ein eigenes Pixelbild statt eines Zeichens je Platz.

<img src="docs/screenshots/features/gegenstaende.png" width="720">

**Tiere, Artefakte, Söldner:** Die 30 Tiere haben eigene Bilder statt eines geliehenen Einheitenkörpers: im Ereignis-Porträt und
als Gefährte. Die 21 Markt-Artefakte zeigen ihr eigenes Bild im Schein ihrer Seltenheit statt des Relikt-Zeichens. Jeder der
12 Söldnerhelden der Gilde (Ardo Schwarzhand … Lyss Funkenhand) hat ein festes Bild: im Angebot und im Kampf, gleich in welcher
Sprache der Name gespeichert ist. Ein Test prüft, dass keines fehlt.

<img src="docs/screenshots/features/tiere.png" width="620">
<img src="docs/screenshots/features/artefakte.png" width="620">
<img src="docs/screenshots/features/soeldner.png" width="620">

Gebastelte Kreaturen tragen den Körper ihres Rumpf-Urwesens. Der Helm sitzt über den Augen. Weitere Köpfe wachsen
auf eigenen Hälsen und nicken jeder im eigenen Takt, und der Umhang weht hinter dem Rücken.

| Bauten am Wasser | Bataillon und Bastelkreatur | Kreaturen | Inventar |
|---|---|---|---|
| <img src="docs/screenshots/features/works.png" width="200"> | <img src="docs/screenshots/features/battalion.png" width="200"> | <img src="docs/screenshots/features/creatures.png" width="200"> | <img src="docs/screenshots/features/inventory.png" width="200"> |
| **Werft** | **Markt** | **Söldnergilde** | **Handbuch** |
| <img src="docs/screenshots/features/works-werft.png" width="200"> | <img src="docs/screenshots/features/works-markt.png" width="200"> | <img src="docs/screenshots/features/works-soeldnergilde.png" width="200"> | <img src="docs/screenshots/features/handbook.png" width="200"> |

## Balance-Messung

`BALANCE=1 ./gradlew :core:test --tests '*BalanceSimTest*'` spielt eine typische Basis ohne Zauber durch (Farm,
Schatzkammer, Tempel, Brutkammer) und gibt Tageswerte aus. Eine Partie hat 8 Wellen, also etwa 8 Tage. Messwerte
(Stand jetzt):

| Größe | Wert | Einordnung |
|---|---|---|
| Gold je Tag | 200–400 | eine Schatzkammer mit 9 Feldern (Lager 840) ist am 3. Tag voll |
| Essenz je Tag | 18 ohne Tempel, 51 mit Tempel (9 Felder) | ein Labor-Entwurf kostet 43–126 Essenz, im Mittel 83, also etwa 1,6 Tage |
| Handelsschiff | 80 Gold + 50 Basalt für +30 Gold je Tag | rechnet sich nach 3–4 Tagen |
| Gegenstände | 20–420 Gold, im Mittel 120 | ein mittleres Teil kostet etwa einen halben Tag Gold |
| Bataillon | 9 Rotzähne gegen Welle 4: mit Bataillon 6 Helden erschlagen, 1,5 verwundet; ohne 1 erschlagen, alle verwundet | das gemeinsame Ziel und der geschlossene Vormarsch machen den Unterschied, auch ohne Fähigkeiten (6 erschlagen, 3,8 verwundet) |

**Angepasst nach der Messung:** Die Söldnergilde war für eine Partie von 8 Tagen zu träge. Die Große Gilde hätte
30 Tage gebraucht, und ein Raubzug brachte 7 Gold.

| | vorher | jetzt |
|---|---|---|
| Raubzug | alle 2 Tage | jeden Tag |
| Große Gilde | nach 15 Raubzügen | nach 5 |
| Ausbau zur Prunkvollen Gilde | 1500 Gold | 1000 Gold |
| Beute | 25 % des Marktwerts, 30/70 | 60 %, halbe-halbe, ein Bauwerk samt Vorräten ×4 |
| ein typischer Raubzug bringt dir | 7 Gold | 106 Gold (und 105 in die Gildenkasse) |
| Held anheuern / abwerben | 4000 / 2000 Gold | 1800 / 1500 Gold |

### Balancepunkte (BP)

Jede Einheit bekommt eine Zahl für ihre Kampfkraft, die **Balancepunkte**. Daraus folgen ihre Brutkosten und ihre
Brutzeit: Wer stärker ist, kostet mehr und braucht länger. Die Rechnung steht in `core/.../BalancePoints.kt`.

**1. Kern aus den Werten**

    Kern-BP = K · √(wirksamer Schaden je s · wirksames Leben) · Reichweitenfaktor · Tempofaktor

- **Wirksamer Schaden je s** = Angriff ÷ Schlagpause × Schadensfaktor. Der Schadensfaktor ist der Mittelwert der
  Schadenstabelle über alle Helden aller Wellen, gewichtet nach ihrem Leben: Hieb 0,80, Feuer 1,18, Dunkel 1,00.
- **Wirksames Leben** = Leben ÷ Rüstungsfaktor. Der Rüstungsfaktor ist der Mittelwert des Heldenschadens gegen diese
  Rüstung, gewichtet nach ihrem Schaden je Sekunde: Leicht 1,23, Schwer 0,79, Geist 0,52.
- **Reichweite:** +8 % je Feld über Nahkampf (1,1), höchstens +35 %.
- **Tempo:** 0,8 + 0,2 × Tempo, also Tempo 0,5 → 0,9 und Tempo 1,6 → 1,12.
- Die Wurzel kommt aus dem Lanchester-Gesetz. Doppelt so viel Leben **oder** doppelt so viel Schaden ist √2-mal so
  viel wert, beides zusammen doppelt so viel.
- **K** ist so gewählt, dass ein nackter Rotzahn genau **20 BP** hat.

**2. Fähigkeiten in BP.** Jede Fähigkeit, die im Spiel wirklich wirkt, wird in dieselbe Währung umgerechnet.
Heilung zählt als zusätzliches Leben für einen Verbündeten in einem Gefecht von 20 s. Schadens- und Schutzwirkungen
zählen über den Kern. Der Wert in der Tabelle gilt für eine typische Trägerin der Fähigkeit.

| Fähigkeit | Wer | Regel | BP |
|---|---|---|---|
| Heilen | alle Unterstützer | 4 Leben/s an den schwächsten Verbündeten im Umkreis 2,5 | 11,4 |
| Flächenschaden | alle Belagerer | halber Schaden an alles im Umkreis 1,2 (im Schnitt 0,8 weitere Helden) | 5,2 (Steinschleuder) |
| Abstand halten | Fernkämpfer ab Reichweite 3 | weichen Nahkämpfern aus, etwa ein Viertel weniger Treffer | 2,1 (Moosspäher) |
| Genügsam | Schlackenhand | halber Nahrungsunterhalt, spart 4,5 Nahrung am Tag | 3 |
| Bekehren | Bekehrer | dreht geschwächte Helden auf die eigene Seite | 15 |
| Heilende Aura | Einhorn | 9 Leben/s an alle Verletzten im Umkreis 3,5 | 76,9 |
| Essenzquell | Dschinn | 0,35 Essenz/s | 30 |
| Auferstehung | Phönix | steht einmal mit 60 % Leben wieder auf | 60,5 |

Zusätze, auf einen Rotzahn gerechnet:

| Aspekt | BP | Eigenschaft | BP | Bataillonsfähigkeit (je Einheit) | BP |
|---|---|---|---|---|---|
| Hornschädel | 9,1 | Wahnsinns-Blick | 2,4 | Schildwall | 1,2 |
| Flammenmaul | 14,1 | Doppelschlag | 8,3 | Sturmangriff | 0,6 |
| Klauen | 6,5 | Schüchtern | −3,3 | Salve | 0,6 |
| Kettenfäuste | 8,1 | Hungrig | −3 | Schnellfeuer | 0,7 |
| Aschenschwingen | 4,8 | | | Sammeln | 2,2 |
| Glutpanzer | 3,4 | | | Kriegstrommel | 0,6 |
| | | | | Bombardement | 0,4 |
| | | | | Stellung beziehen | 0,9 |
| | | | | Unerschütterlich | 1,0 |

Bataillonsfähigkeiten sind je Einheit wenig wert, weil sie selten wirken (Dauer ÷ Abklingzeit). In einem vollen
Bataillon mit 9 Einheiten sind es 9-mal so viel.

**3. Kosten aus BP**

| | Formel | Rotzahn (20 BP) | Bund-Unterstützer (26 BP) | Stufe 3 vorne (~55 BP) |
|---|---|---|---|---|
| Nahrung | 0,5 je BP | 10 | 13 | 27 |
| Gold | 1,5 je BP über 25, auf 5 gerundet | 0 | 0 | 45 |
| Brutzeit | 0,75 s je BP | 15 s | 20 s | 41 s |

Der Rotzahn kostet so viel wie vorher (10 Nahrung, 15 s). Das Brutmenü zeigt bei jeder Einheit BP, Nahrung, Gold
und Brutzeit. `BALANCE=1 ./gradlew :core:test --tests '*BalancePointsTest*'` schreibt die Tabelle aller
Einheiten nach `core/build/balance-points.md`.

## Gelände: Nischen, Gräben, Wasser und Heilkräuter

- **Nischen:** Bauen → Graben → „Nische aushöhlen“ schlägt einen Felsblock nur zu einem Drittel aus (ein Drittel der Zeit,
  ein Drittel des Basalts). Er bleibt undurchlässig, trägt aber Stacheln, Pechnase, Fallbeil oder Pfeilschlitz – ohne
  Besatzung. Fallbeil und Pfeilschlitz passen auch an Mauern.
- **Gräben:** Wassergraben und Burggraben tragen Pflöcke (7 Schaden je Sekunde) oder ein Krokodil (26 Schaden alle 6 s).
  Watende Angreifer schütten sie nach und nach zu, Belagerer doppelt so schnell; eigene Kreaturen tun es auf Befehl.
- **Wasserfallen:** Krakenarm, Zitteraalbecken und Sirenenstrudel liegen im tiefen Wasser, wirken 1,7 Felder weit und
  sind jeden Morgen wieder scharf.
- **Fährkähne:** Ein Schiffsplatz der Werft für vier Kähne mit je einer Einheit. Kreaturen und Hauptheld nutzen sie auf
  allen Seen mit eigener Werft von selbst; Angreifer nicht.
- **Heilkräutergarten:** Raum ab 9 Feldern, heilt im Umkreis von 3 Feldern 2 + 0,15 je Feld (höchstens 8) Leben je
  Sekunde; Verwundete genesen bis zu doppelt so schnell (27 Felder).

## Zwei neue Völker

- **Die Dynastie des Skarabäus** verwaltet den Tod. Jeder besiegte Held zahlt 6 Gold Bearbeitungsgebühr.
- **Die Pfützlinge** sind klein, nass und sehr entschlossen. Fällt einer, geraten alle im Umkreis von 5 Feldern 6 s in Wut.
  Fast alle können schwimmen.

Die Völker, die „… Fabelwesen“ oder „Liebeswesen“ hießen, tragen jetzt eigene Namen. Spielstände bleiben gültig.

## Rätselstein

Ab Tag 3 wächst an zwei von drei Tagen (nie, wenn der Artefaktehändler da ist) ein Rätselstein nahe dem Herzstein.
Sechs Arten, alle aus einem Startwert erzeugt und immer lösbar: Neun Runen, Drei Kisten, Die Waage, Merk dir das,
Die Frage, Grubba zählt. Preise: Gold (80 + 12 je Tag, höchstens 260), 40 Essenz, 30 Forschung, ein Artefakt oder ein
Relikt. Verpatzt: −10 Nahrung, bis zu zwei Umstehende sind 12 s betrunken. Im Koop rät der Gastgeber.

## Großfallen

Jede Fraktion hat eine eigene Großfalle (55 Basalt, Nebelkunde, Werkstatt, höchstens 4). Wichtel bauen sie in drei
Schritten auf, auch nach jedem Auslösen. Sie löst ab drei Helden in Reichweite aus, unter einem Anführer, wenn alle
verbliebenen Helden darin stehen, oder auf Tipp. Eine Priesterin im Umkreis von 2,5 Feldern entschärft sie in 4 s.

| Fraktion | Großfalle | Art | Schaden |
|---|---|---|---|
| Der Bund der Tiefe | Riesenbovist | Walze | Gift |
| Aschenzirkel | Schlackenschlund | Ausbruch | Feuer |
| Die Stille | Flüsternder Sarg | Köder | Dunkel |
| Die Untoten | Schädelwalze | Walze | Wucht |
| Die Dämonen | Das Kleingedruckte | Köder | Feuer |
| Die Orks | Dicker Brocken | Sturz | Wucht |
| Die Menschen | Geweihte Glocke | Sturz | Heilig |
| Die Elfen | Peitschenweide | Pendel | Hieb |
| Midgards Erben | Thorsteins Schneeball | Walze | Frost |
| Hof der Naga | Korb voller Kobras | Meute | Gift |
| Der Lotusthron | Bambusschwinge | Pendel | Stich |
| Baba Jagas Gefolge | Hüttentritt | Sturz | Wucht |
| Die Nachtparade | Darumawalze | Walze | Wucht |
| Märchen | Offener Backofen | Köder | Feuer |
| Das Hügelvolk | Topf voller Gold | Köder | Blitz |
| Lovecraft | Der Untermieter | Ausbruch | Dunkel |
| Gnome | Riesenmausefalle | Köder | Wucht |
| Zwerge | Herrenlose Lore | Walze | Wucht |
| Drachen | Schlafender Nestling | Ausbruch | Feuer |
| Tiermenschen | Durchgehende Herde | Meute | Wucht |
| Gremlins | Wird schon halten | Ausbruch | Blitz |
| Gargoyle | Lockerer Dachschmuck | Sturz | Stich |
| Golems | Faust von unten | Wucht | Wucht |
| Hühner | Das Riesenei | Walze | Wucht |
| Tauben | Großer Abwurf | Ausbruch | Gift |
| Der Rosenhof | Brief vom Ex | Köder | Schall |
| Die Jaguarsonne | Rollender Sonnenstein | Walze | Heilig |
| Der Alpenstammtisch | O’zapft is | Wucht | Wucht |
| Das Pfotenreich | Hol das Stöckchen! | Meute | Hieb |
| Die Dynastie des Skarabäus | Heilige Mistkugel | Walze | Gift |
| Die Pfützlinge | Verlorenes Quäppchen | Köder | Wucht |

Walze: rollt bis 8 Felder zum größten Pulk. Pendel: vier Schwünge. Sturz: Betäubung, in der Mitte voller Schaden.
Ausbruch: 3 s Schaden am Boden. Meute: hetzt 5 s bis zu vier Helden. Wucht: schleudert fort. Köder: lockt 2 s, schnappt zu.

## Mauern, Anbauten und Belagerungsgerät

- **Mauern besetzen sich selbst:** Ist ein Feind näher als 12 Felder, steigen Fernkämpfer und ein Drittel der Nahkämpfer
  auf die nächsten Mauern (abschaltbar im Mauer-Menü). Nahkämpfer unten erreichen sie nicht; bricht die Mauer, fallen sie.
- **Anbauten** (Mauer antippen, einzeln oder für die ganze Mauer):

  | Anbau | Wirkung | Braucht Besatzung |
  |---|---|---|
  | Hurde | wer oben steht, nimmt weitere 40 % weniger Schaden | nein |
  | Mauerstacheln | verletzen Feinde am Mauerfuß, werfen Leitern um | nein |
  | Banner | Besatzung im Umkreis +15 % Schaden, erholt sich | nein |
  | Pechnase | alle 12 s siedendes Pech | ja |
  | Ballistenturm | schwere Bolzen, 7,5 Felder | ja |
  | Katapultturm | Gruppentreffer bis 9,5 Felder | ja |

- **Baustile:** Holz (Anbauten 30 % billiger), Stein (+25 % Haltbarkeit), Knochen (Turmtreffer sperren Heilung), Glut
  (setzt in Brand), Lebend (Mauern wachsen nach), Mechanik (Turmgeschütze 25 % schneller).
- **Angreifer** bringen ab 4 Mauerfeldern Sturmleitern, Rammböcke und Belagerungstürme mit; starke Kulte im Stil ihrer
  Fraktion. Jede Fraktion hat ihren eigenen Belagerungsturm, den du auch auf Feldzüge mitnehmen kannst (80 Basalt, 40 Gold).

## Der Vorbote und die Heldenschmiede

Ein Held des Bundes kämpft von Anfang an mit: der **Vorbote**. Wer er ist, bestimmst du in der **Heldenschmiede**
im Hauptmenü. Der gewählte Held führt jedes neue Spiel an, auch im PvP.

**Helden der Tiefe:** Acht vorgefertigte Helden mit eigener Gestalt, Geschichte und Gabe stehen zur Wahl, dazu der
klassische Vorbote:

| Held | Herkunft | Wesenszüge | Gabe |
|---|---|---|---|
| Morgrah, die Aschenmutter | Schamane | Visionär | Schrecken |
| Brannoc Eisenkiefer | Kriegsherr | Hünenhaft, Zäh | Wucht |
| Ysolde die Stille | Gelehrter | Grübler | Gelehrsamkeit |
| Kesk Silberfinger | Händlerfürst | Krämerblut | Krämerseele |
| Grumbart Tiefenmaß | Baumeister | Lotgeboren | Baumeister |
| Vaela Rauchzunge | Volksredner | Schöngeist, Silberzunge | Kriegsgesang |
| Nyx Neunschatten | Schattenläufer | Flink, Adlerauge | Wirbelhieb |
| Der Graue Pilger | Vorbote | Stoisch, Belesen | Feldscher |

**Eigene Helden:** Du gibst Name, Titel und eine kurze Geschichte ein und wählst eine von 22 Gestalten und eine von
8 Herkünften. Jede Herkunft verteilt 9 Punkte auf die Disziplinen. Dazu kommen **8 Schmiedepunkte**:

- Ein Disziplinpunkt kostet 1 Schmiedepunkt, höchstens 3 je Disziplin.
- Ein Wesenszug kostet 1 Schmiedepunkt, höchstens 2. Jeder gibt +2 auf eine Disziplin und −1 auf eine andere.
- Eine Gabe kostet 3 Schmiedepunkte: eine Fähigkeit von Anfang an.

Die vorgefertigten Helden folgen derselben Rechnung. Du kannst bis zu 12 eigene Helden speichern.

**Der Heldenbogen** (im Spiel: Menü → Held) hat drei Teile:

- **Disziplinen** werden vergeben und trainiert. Jede Stufe (bis 10) bringt 2 Punkte. Ein Training kostet
  40 + 30 × Wert Gold, dauert etwa 2 Minuten (mit Bildung kürzer) und bringt einen weiteren Punkt. Der Höchstwert ist
  10; Eigenschaften können darüber hinaus wirken.

  | Disziplin | Wirkung je Punkt |
  |---|---|
  | Mentale Stärke | −4 % Ausfallzeit nach einem Sturz, +1 % Expeditionserfolg |
  | Intelligenz | +3 % Forschung |
  | Bildung | +6 % Erfahrung, Training 5 % schneller, +1 % Forschung |
  | Imaginationskraft | +3 % Essenz |
  | Räumliches Vorstellungsvermögen | +3 % Grabtempo, Räume und Bauten 1,5 % billiger |
  | Künstlerische Kreativität | mehr Hingabe, mehr Beliebtheit |
  | Körperliche Stärke | +6 % Schaden |
  | Vitalität | +7 % Leben |
  | Geschick | +4 % Angriffstempo, +2 % Lauftempo |
  | Wahrnehmung | +1,5 % Expeditionserfolg, +2 % gegen mythische Wesen |
  | Charisma | +1 Gefolge je 3 Punkte, +1 Anhängerplatz je 2 Punkte, viel Beliebtheit |
  | Feilschen | +2 % Gold, Händler verlangen 3 % weniger |

- **Fähigkeiten** werden von Disziplinen freigeschaltet. Einige gibt es nur als **Tat**, also durch Ereignisse oder
  den Spielverlauf:

  | Fähigkeit | Braucht | Wirkung |
  |---|---|---|
  | Wucht | Stärke 4 | +25 % Schaden |
  | Gefolge | Charisma 4 | +2 Plätze im Gefolge |
  | Rudelruf | Charisma 5, Mentale Stärke 3 | Kreaturen in seiner Nähe +10 % Schaden |
  | Hornhaut | Vitalität 4 | +30 % Leben |
  | Schrecken | Mentale Stärke 5, Imagination 3 | Helden in seiner Nähe werden langsamer |
  | Regeneration | Vitalität 6, Mentale Stärke 2 | heilt sich ständig |
  | Wirbelhieb | Geschick 5, Stärke 3 | trifft zwei weitere Helden mit halber Wucht |
  | Feldscher | Bildung 4, Vitalität 3 | Kreaturen in seiner Nähe heilen 2 Leben/s |
  | Stratege | Intelligenz 5, Räumlich 3 | Kreaturen in seiner Nähe nehmen 10 % weniger Schaden |
  | Baumeister | Räumlich 6 | Räume und Bauten 15 % billiger |
  | Schatzspürer | Wahrnehmung 5 | +10 % Gold, im PvP jeden Morgen ein verborgener Fundort |
  | Krämerseele | Feilschen 5, Charisma 2 | Händler −15 %, +10 % Gold |
  | Kriegsgesang | Kunst 5, Charisma 3 | mehr Hingabe, alle Kreaturen +5 % Schaden |
  | Gelehrsamkeit | Intelligenz 6, Bildung 4 | +15 % Forschung |
  | Traumweber | Imagination 6, Kunst 2 | +15 % Essenz |
  | Eiserner Wille | Mentale Stärke 7 | halb so lange am Boden |
  | *Bestienbann* | Tat: ein mythisches Wesen erschlagen | Wesen beißen nicht mehr, Angriffe +10 % |
  | *Fährmannsgruß* | Tat: das Tor zum Hades geöffnet | höchstens 10 s am Boden |
  | *Heldentöter* | Tat: 40 Helden eigenhändig erschlagen | +20 % Schaden |
  | *Riesenfreund* | Tat: Pakt mit den Riesen | ein Riese mehr je Welle |

- **Eigenschaften** entstehen aus dem Spielverlauf und verschieben die Disziplinen:

  | Eigenschaft | Entsteht durch | Wirkung |
  |---|---|---|
  | Veteran | 15 Wellen überstehen | +1 Vitalität, +1 Mentale Stärke |
  | Blutrausch | 50 Helden eigenhändig | +2 Stärke, −1 Charisma |
  | Narbenträger | 5-mal fallen | +2 Vitalität, −1 Geschick |
  | Unbeugsam | 12-mal fallen | +3 Mentale Stärke |
  | Goldgier | an 5 Morgen 1000 Gold | +2 Feilschen, −1 Kunst |
  | Entdecker | 3 Fundorte lösen | +2 Wahrnehmung |
  | Bestienjäger | 2 mythische Wesen | +1 Stärke, +1 Wahrnehmung |
  | Tyrann | an 5 Morgen 75 Furcht | +1 Mentale Stärke, +1 Stärke, −2 Charisma |
  | Geliebt | an 5 Morgen 80 Hingabe | +2 Charisma, +1 Kunst |
  | Bücherwurm | 15 Technologien | +2 Bildung, +1 Intelligenz |
  | Bauherr | 250 Raumfelder | +2 Räumlich |

- **Beliebtheit** ergibt sich aus Charisma, Kunst, Stufe und Taten. Sie zählt später für das Abwerben von Helden.
- **Gefolge:** Alle 25 s wirbt er eine Einheit der eigenen Fraktion (Stufe 1) an, kostenlos, bis das Gefolge voll ist.
- **Fällt er, ist die Partie zu Ende.** *Eiserner Wille* rettet ihn einmal je Welle, *Fährmannsgruß* einmal je Partie.
- **Selbst oder Du:** Der Umschalter in der Heldenleiste entscheidet, ob er selbstständig kämpft (mit eigenen
  Fähigkeiten; schwer verwundet zieht er sich zum Herzstein zurück) oder deinen Tipps folgt: Boden antippen zum Laufen,
  Feind antippen zum Angreifen. Unter deiner Hand läuft er 40 % schneller.
- **Schnellleiste:** Vier große Felder über dem Dock. Ein Tipp genügt, Ziele sucht die Fähigkeit selbst; langes Drücken
  öffnet die Belegung. Fähigkeiten kosten Kraft und laden nach:

  | Fähigkeit | Stufe | Kraft | Lädt | Wirkung |
  |---|---|---|---|---|
  | Spalthieb | 1 | 20 | 6 s | trifft alle Feinde um ihn |
  | Kriegsruf | 1 | 30 | 22 s | nahe Kreaturen 10 s: +30 % Schaden, +20 % Tempo |
  | Sturmsprung | 2 | 25 | 14 s | Sprung in die größte Gruppe, betäubt |
  | Lebensquell | 3 | 40 | 25 s | heilt ihn und nahe Kreaturen um 25 % |
  | Kettenblitz | 3 | 30 | 10 s | springt auf bis zu 5 Feinde über |
  | Steinhaut | 4 | 30 | 28 s | 8 s lang 60 % weniger Schaden |
  | Frostring | 5 | 40 | 24 s | friert Feinde in 4 Feldern Umkreis ein |
  | Seelenruf | 6 | 60 | 60 s | drei Krieger bis zum Ende der Welle |
  | Himmelsstein | 7 | 60 | 35 s | Einschlag in die größte Gruppe |
  | Heerbann | 9 | 90 | 90 s | heilt und berauscht alle Kreaturen im Berg |
- Er zählt nicht als Brutplatz-Kreatur, lässt sich nicht fusionieren und nicht auf Expedition schicken.
- Der ganze Heldenbogen steht im Spielstand. Ältere Spielstände behalten den klassischen Vorboten und bekommen
  die Punkte ihrer Stufen zum Vergeben.

Noch nicht umgesetzt (Ideen für später): automatisches Matchmaking (Mitspieler treten bisher per Raumcode bei, freie Sitze übernimmt die KI) und Echtgeld gegen Technologiestrang.

## Neu: Burganlagen und sagenhafte Verteidigung

Im Baumenü stehen zwei neue Abschnitte, die **jede Fraktion** bauen darf – klassische Burgverteidigung nach dem Vorbild
der Burgenbauspiele, dazu Sagenbauten mit Magie, Drachen, Frost, Fluch und Blut. Viele Anlagen brauchen Forschung
(Fallenbau, Stollenbau, Nebelkunde, Gesangskunst, Mahnmale, Wurzelbund). Alle haben eigene Pixelbilder, die meisten
mit zweitem Bild (Flammen, Wasser, Eis und Zauber flackern).

**Burganlagen (19):**

| Bau | Wirkung |
|---|---|
| Holzpalisade · Zinnenmauer | Kreaturen dahinter nehmen 18 % bzw. 30 % weniger Schaden (der stärkste Wall zählt) |
| Torhaus · Zugbrücke · Fallgitter | halten Helden am Bau alle 3 s fest (1 s · 1,2 s · 1,5 s); die Zugbrücke steht am Wasser |
| Burggraben | Helden waten langsam hindurch (weiter Umkreis) |
| Ausguck · Mauerturm · Wehrturm · Viereckturm · Rundturm | Pfeile auf den nächsten Helden, je größer der Turm, desto stärker und weiter |
| Steinschleuder · Tribok | alle 3 s ein Stein mit Flächenschaden auf Heldengruppen, trifft nicht im Nahbereich |
| Balliste · Feuerballiste | schwerer Bolzen alle 2 s in großer Reichweite; die Feuerballiste setzt in Brand |
| Ölkessel | siedendes Öl verbrüht alle Helden dicht am Bau und setzt sie in Brand |
| Feuerkorb | entzündet verlangsamte Helden – zusammen mit Pechgraben, Pechkessel, Burggraben oder Pechgrube |
| Hundezwinger | Kampfhunde beißen bis zu zwei Helden und bremsen sie |
| Mörderlöcher | Speere und Steine von oben auf Helden direkt am Bau |

**Sagenhafte Verteidigung (10):** Zauberturm (Kettenblitz auf bis zu drei Helden), Heiliger Steinkreis (starke
Heilung), Drachenhorst (Feueratem auf eine ganze Gruppe), Frostturm (Kälte bremst und verletzt), Eiswall (40 % weniger
Schaden), Wolfsbau (Werwolfrudel), Hexenkessel (Fluch: keine Heilung, Siechtum), Blutturm (saugt Helden aus und heilt
damit Kreaturen), Pfahlwald (schwere Dornen, viel Furcht), Spukturm (Gespenster verwirren im weiten Umkreis).

**Neue Fallen (9):** Fallgrube (36 Schaden), **Pechgraben** (bremst 5 s – steht ein Feuerkorb oder Feuerbecken in 5 Feldern, geht das
Pech in Flammen auf und steckt Nachbarn an), Rollende Stämme (42 Schaden), Bärenfalle, Brandfass, Frostrune (friert
ein), Fluchrune, Feuerrune und Irrlicht.

Im Online-Spiel überträgt jedes Gebiet jetzt bis zu 88 Bau- und Raumarten (vorher 62); ältere Fassungen sehen die neuen
Bauten einfach als leeres Feld.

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

## Kurze Menüs, ruhige Meldungen

- Lange Blätter zeigen ihre Abschnitte **zugeklappt**, lange Kartentexte erst zwei Zeilen („mehr …“).
- Was noch gesperrt ist, zählt das Menü nur als **Geheimnis**; ein Tipp verrät, was es freilegt.
- **Ruhige Meldungen** (Einstellungen → Gefühl, an): Nur Wichtiges erscheint als schmale Zeile. Besuche, Träume, Beute
  und Bewertungen warten als Zeichen am rechten Rand. Alles steht in der **Chronik** (Menü).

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
| Dungeon | 26 × 38 Raster (ältere Spielstände ziehen beim Laden auf die größere Karte um), Graben per Wischen, Wichtel mit Arbeits-KI (graben, Fallen reparieren), zufälliger Startgang vom Oberwelttor zum Herzstein: Tor und Wegverlauf wechseln von Partie zu Partie (nicht von Welle zu Welle), damit es keine Einheitsstrategie gibt |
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

Zufallstests: `MonkeyTest` (Kern) und `ScreenMonkeyTest` (Menüs und Karte, ohne Netz) spielen mit zufälligen Eingaben. Normal läuft eine
kurze feste Auswahl; `MONKEY_SECONDS=60 MONKEY_SEED=5000` sucht länger in neuen Partien.
`LanguageTest` geht alle Menüs auf einem kleinen Handy mit größerer Schrift durch: keine falsche Sprache, kein abgeschnittener Text
(`LANG_FONT=1.3 LANG_SECONDS=60` sucht länger mit großer Schrift).
`DrawnTextTest` liest mit, was direkt auf die Leinwand gezeichnet wird (Leisten, Meldungen, Titelbild): Sprache, Überlappung, Bildschirmrand.

Kotlin, natives Android ohne Fremdbibliotheken, Darstellung über einen eigenen Canvas-View.

- `core/` – reine Kotlin-Simulation, kennt keine Grafik (Konzept: „Simulation und Darstellung getrennt“).
  Alle Werte stehen gesammelt in `Data.kt`. Tests: `./gradlew :core:test` (läuft ohne Android SDK).
- `core/Lichtwacht.kt` – lernende Gegner-KI (Gefahrengedächtnis, Gewichte, Wegekosten).
- `app/` – Android-App: `Renderer` (Karte, Figuren, Licht), `GameView` (Kamera, Gesten, Hand), `UiOverlay` (HUD, Leiste,
  Berater, Banner), `Screens` (Menüblätter), `TitleView` (Titel, Erzählung, Ende), `Tutorial` (Ziele, Tipps, Handbuch).

Keine Bilddateien: Die Sprites stehen als Zeichenraster in `Sprites.kt` (ein Zeichen = ein Pixel) und werden beim
Start in Bitmaps verwandelt. Die Welt wird in Kunstpixeln (16 je Feld) gezeichnet und ohne Filter um einen ganzen Faktor
vergrößert. Töne entstehen in `Sfx.kt` aus Rechteck-, Sinus- und Rauschwellen.
