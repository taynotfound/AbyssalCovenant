# Abyssal Covenant – Android Proof of Concept

Dungeon-Management mit schwarzem Humor und kosmischem Grusel: Du führst einen Kult unter dem eingestürzten Berg Karrak Ul,
gräbst Hallen, verschmilzt Goblins mit Dämonen-Aspekten und hältst fünf Wellen der Lichtwacht vom Herzstein fern.
Umgesetzt nach dem Game-Konzept-Dokument (PoC-Umfang).

## APK holen

Jeder Push auf `main` baut per GitHub Actions eine APK:

- **Releases → „latest“** – `abyssal-covenant-poc.apk` direkt auf dem Handy laden und installieren
  (Installation aus unbekannten Quellen erlauben). Android 8 oder neuer.
- oder unter **Actions → Android APK → Artifacts**.

Lokal (mit Android SDK): `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/`.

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

Für schnelles Testen gibt es im Menü ☰ „Test-Expeditionen“ (2 h → 1 min).

## Bedienung

- **⛏ Graben**: über Fels wischen. **🏠 Räume**: Raumart wählen, über Boden wischen.
- **🕯 Bauten / ⚙ Fallen / ✨ Zauber**: wählen, dann Feld antippen.
- **Zwei Finger**: zoomen und verschieben. Im Modus *Ansicht* mit einem Finger verschieben, Kreaturen und Räume antippen.
- Untere Leiste: Fusion, Forschung, Kult, Zellen, Tempo (1×/2×/3×/Pause), Menü.

## Technik

Kotlin, natives Android ohne Fremdbibliotheken, Darstellung über einen eigenen Canvas-View.

- `core/` – reine Kotlin-Simulation, kennt keine Grafik (Konzept: „Simulation und Darstellung getrennt“).
  Alle Werte stehen gesammelt in `Data.kt`. Tests: `./gradlew :core:test` (läuft ohne Android SDK).
- `app/` – Android-App: `GameView` (Zeichnen, Touch) und `MainActivity` (HUD, Menüs, Speichern).

Grafik besteht aus einfachen Formen mit dicken Umrissen in Violett-Schwarz mit Glutorange, Pilzgrün und Gelb.
