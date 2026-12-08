# FigCraft-Abgleich: Startseite TV

Vergleich des FigCraft-Frames „Startseite TV · 1920 × 1080“ (figcraft://node/10070) mit `preview/shared/.../ui/TvHome.kt`.
Grundlage ist die gespeicherte Datei `Edels Sport – Product Design.figcraft` (Stand 7.12.2026, 22:26) und der Code-Snapshot
`./gradlew -p preview :desktopApp:designSnapshot`. Maße: Design-px ÷ 2 = dp.

## Stimmt überein

| Element | Design (px) | Code (dp) |
|---|---|---|
| Ränder | oben 54, links 96 | 27, 48 |
| Abstand zwischen Blöcken | 16 | 8 |
| Kopfzeile | Höhe 62, Bildmarke 52, Wortmarke Bold 40, Abstand 15 | 31, 26, 20, 7,5 |
| Datum und Uhrzeit | Medium 32, #C9C9CB, darunter Stand Medium 24 im Abstand 8 | 16, 12, 4 |
| Sendeplan/Chat | Höhe 52, Abstand 14, Fläche #171718, Rand #343437 | 26, 7 |
| Filter-Chips | Höhe 52, Abstand 12, Polster 12/16, Symbol 28, Text Bold 24; aktiv #F4F4F5 mit Text #141416 | 26, 6, 6/8, 14, 12 |
| Reihenköpfe | Bold 36, Höhe 42, Abstand zur Reihe 12 | 18, 21, 6 |
| Kachel | 504 × 283,5, Abstand 24, Polster 16/20/12/20, Fläche #181819 | 252 × 141,75, 12, 8/10/6/10 |
| Kachelkopf | Wettbewerbslogo auf #EEEFF2 (Höhe 29), Wettbewerb Bold 24, Live-Chip #29292F mit Punkt #FF5B63 | 14,5, 12 |
| Begegnung | Wappen 80, Name Bold 27, Abstand 8 | 40, 13,5, 4 |
| Kachelfuß | Zeit und Sender Medium 24, #C9C9CB | 12 |
| Fortschritt | 4 hoch, Spur Weiß 18 %, Balken #FF5B63 | 2 |
| Fokusrahmen | 4 innen, #1F9DE4 | 2 |
| Sender | 250 × 60, Abstand 24, Logofläche 57 × 40, Name Medium 24 | 125 × 30, 12, 28,5 × 20, 12 |
| Stand-Zeile | Frame 10070 zeigt „Aktualisiert vor 4 min“ unter Datum und Uhrzeit | gleich |

## Abweichungen und was damit passiert

| # | Element | Design | Code vorher | Entscheidung |
|---|---|---|---|---|
| 1 | Gespeicherter Sendeplan | Regel im DS (Knoten 10811): „Kopfzeile: Datum und Uhrzeit groß (TV/Uhr), darunter dezent der Stand der Senderliste (TV/Stand)“, Musterstil „Stand 05.12., 20:37“. Eine eigene Zeile unter den Chips gibt es im V2-Design nicht. | eigene Zeile „Gespeicherter Sendeplan · Stand …“ unter den Chips | Der Hinweis ersetzt auf dem TV die Stand-Zeile der Kopfzeile; die Zeile unter den Chips entfällt. |
| 2 | Chip-Reihe | Frame „Sportfilter“ läuft bis zum rechten Bildrand (kein Polster rechts) | am rechten Sicherheitsrand abgeschnitten („American Football“ ohne rechten Rand) | Reihe läuft wie die Kachelreihen bis zum Bildrand. |
| 3 | Kachelbreite | fest 504 px; die vierte Kachel ragt knapp zur Hälfte ins Bild | aus der Breite gerechnet (3,3 Kacheln zwischen beiden Rändern), 250,9 dp | fest `DesignTokens.Size.RailCardTv` (252 dp). |
| 4 | Kopfzeile, Ausrichtung | oben bündig (Marke und Knöpfe an der Oberkante) | mittig, 2,5 dp tiefer | oben bündig. |
| 5 | Senderlogos | Das Erste, ZDF und Sport1 mit Logo auf heller Fläche #EEEFF2 | Kürzel „ARD“, „S1“, ZDF ganz ohne Fläche | Logos aus der Designdatei übernommen (`station_*.png`). |
| 7 | Kopfzeilenhöhe | 62 px; Chips beginnen bei y = 132 | Datumsblock durch Schrift-Oberlängen 6 dp zu hoch; alles darunter 12 px tiefer (gefunden mit `compare_design`) | Datums- und Stand-Zeile in die Designboxen 15 dp und 12 dp gesetzt; Chips jetzt bei 132, erste Kachelreihe bei 254 wie im Design. |
| 8 | Symbole | Symbol-Komponenten (Alle, Fußball … American Football, Sendeplan, Chat) | von Hand nachgezeichnet, teils grob (Eishockey, Kampfsport) | als Vector-XML aus FigCraft exportiert (`ic_sport_*.xml`, `ic_schedule.xml`, `ic_chat.xml`) und eingefärbt verwendet. |
| 6 | Schrift | Helvetica Neue | Plattformschrift (auf Android Roboto, schmaler und mit anderer Ziffernform) | Arimo (SIL OFL 1.1, metrisch kompatibel zu Helvetica/Arial) in Regular, Medium und Bold eingebettet, auf Latein reduziert (je rund 70 KB, `composeResources/font/`). Lizenz unter `assets/licenses/ARIMO-OFL.txt`. Gilt auch für den Sendeplan. |
| 9 | Kachelkopf ohne Live-Chip | Kopfzeile 29 px hoch, Begegnung beginnt bei y = 45 | Kopfzeile immer 22 dp (Live-Chip-Höhe), Teams 8 px zu tief (gefunden mit `compare_design`) | Kopfhöhe 14,5 dp ohne, 22 dp mit Live-Chip. |
| 10 | Fokusrahmen Chips und Knöpfe | 3 px #1F9DE4; aktiver Chip mit Fokus: Ring außen um die helle Fläche (Chip-Set 9967) | 2 dp für alles, Ring auf der Fläche | Chips, Knöpfe und Sender 1,5 dp, Kacheln 2 dp; aktiver Chip mit Fokus bekommt den Ring außen. Hover 0,5 dp #9A9A9E. |
| 11 | Senderkachel | Eckenradius 9 px | Radius der Spielkacheln (6 dp) | 4,5 dp. |
| 12 | Live-Chip | Radius 19 px (Pille) | 4 dp | 9,5 dp. |
| 13 | Wappen ohne Bild | Scheibe 72 px #2A2A2E mit Kürzel Bold 24 #8E8E93 | Initialen auf Kachelgrau | Scheibe 36 dp in `Badge`, Kürzel 12 sp in `Pending`. Nationen bekommen den FIFA-Code (GER, SRB …), Vereine die Anfangsbuchstaben ohne FC/SV/VfB. |
| 14 | Wettbewerbsplakette | Logobox 22–29 × 23 px (meist 28), Bild darin eingepasst, Polster 4/3 px | Breite folgte dem Bild, Hochformat-Logos (Admiral) wurden 12 statt 18,5 dp breit | feste Logobox 14 × 11,5 dp, Plakette 18 × 14,5 dp. Rest: La Liga 3 dp breiter als im Design, NHL 2 dp. |
| 15 | Kampfsport-Motiv | Handschuh-Nahaufnahme (Knoten 10254) | anderes Stockfoto | aus FigCraft exportiert (`combat.jpg`, 640 × 360). |
| 15a | Fußballmotive | drei Motive: Tornetz, Flutlicht mit Ball, Spieler im Regen (La Liga, Knoten 10323) | zwei Motive im Wechsel | drittes Motiv exportiert (`pitch_rain.jpg`), Fußball wechselt über drei Motive. |
| 16 | Wettbewerbs- und Senderlogos auf Android | Logos wie auf allen Plattformen | Android kannte nur sieben Vereinswappen und drei Ligen (`crestResource`), alle übrigen Plaketten und Senderlogos blieben leer | Android nutzt jetzt den gemeinsamen Katalog (`BundledImage`) wie Desktop, Web und iOS. |
| 17 | Zustände „Nicht verfügbar“, „Keine Treffer“, Laden | Zustandskarte 790 px breit mit Symbol (Uhr oder Bildschirm), Titel Bold 34, Text Medium 23, Knopf 276 × 53; Skeleton mit drei Balken je Kachel | Text und Knopf frei auf der Fläche, Skeleton als leere Kacheln | nach FigCraft gebaut (`EmptyState`, `SkeletonRow`), Texte aus der Vorlage: „Sendeplan derzeit nicht verfügbar“, „Keine Veranstaltungen gefunden“, „Erneut versuchen“, „Filter zurücksetzen“. |
| 18 | Leere Reihe | Neu entworfen am 8. Dezember: Komponente „Leere Reihe“ (DS · Komponenten, Knoten 11515), im Zusammenhang im Frame „Startseite TV · Nichts live“ (Knoten 11519). Gestrichelter Platzhalter im Kachelradius bis zum rechten Sicherheitsrand, 1728 × 72 px, Rand 2 px #343437 in Strichen 10/8, TV-Symbol 28 px und Text TV/Meta in #C9C9CB, Polster 20, Abstand 12. Nicht fokussierbar. | Kasten 31 dp mit durchgezogenem Rand #2A2A2C, Text ohne Symbol | nach FigCraft gebaut (`EmptyLane`): 864 × 36 dp, Rand 1 dp in Strichen 5/4 dp, Symbol 14 dp. `compare_design` gegen Knoten 11519: 3,6 %, Rest wie in Frame 10070 Text-Kantenglättung; die Striche beginnen an anderer Stelle des Umfangs. |
| 19 | Motive Tennis, Basketball, Radsport | Gab es nicht. Am 8. Dezember generiert (Codex-Bildgenerierung, im Stil der vorhandenen Motive: Nacht, Flutlicht, ohne Schrift, Logos und erkennbare Personen) und in FigCraft unter „Kachel · Motive“ (DS · Komponenten, Knoten 12014, 12038, 12062) als Einzelkacheln gesetzt | schlichte Kachel ohne Bild | `tennis.jpg`, `basketball.jpg`, `cycling.jpg` (640 × 360) in `composeResources/drawable`, zugeordnet in `Sport.actionArtworkKey`. |

## Ergänzungen über die Vorlage hinaus

- **Tennis, Basketball, Radsport:** Das DS hat dafür Symbole (Knoten 9954, 9952, 9956), der Code kannte die Sportarten nicht. Der Live-Plan vom 8. Dezember führt „Tennis Next Gen ATP“ täglich; es landete im undesignten Chip „Sport“ mit Punkt. Jetzt eigene Chips mit den exportierten Symbolen und eigene Kachelmotive (Zeile 19).
- **Senderlogos nach Verzeichnisnamen:** Das Live-Verzeichnis schreibt „Sport 1“, die Logos waren nur unter „Sport1“ hinterlegt. Logos und Kürzel werden jetzt über denselben Schlüssel gefunden wie die Senderreihenfolge.
- **Fernbedienung in kurzen Reihen:** Regel 2587 „Links/rechts folgt der Reihe“. Mit sechs Chips (Live-Plan) sprang Rechts am Reihenende auf „Sendeplan“. Chip-, Kachel- und Senderreihen lassen Links/Rechts jetzt nicht mehr hinaus, nur Hoch/Runter.

- **Senderreihenfolge:** „Alle Sender“ stellt die Sender nach vorn, die der veröffentlichte Plan in den letzten 28 Tagen am häufigsten genannt hat. Jede Sendung zählt einmal, auch wenn der Plan alle fünf Minuten neu gelesen wird. Gleichstand behält die Reihenfolge des Senderverzeichnisses. Plan-Schreibweisen werden auf das Verzeichnis abgebildet („ARD“ → „Das Erste“), Fetz-HP-Zeilen zählen für ihre Spur („Fetz 3“). Gespeichert wird lokal (Android: Einstellungen `schedule/seen`, macOS: `schedule.json`, Web: Snapshot-Feld `seen`).
- **Sendeplan startet Sender:** Eine Zeile, deren Sender einen Player hat, startet ihn mit OK oder Klick; der Sender ist dann hell und fett gesetzt. Zurück aus dem Player führt in den Sendeplan auf dieselbe Zeile, ein zweites Zurück zur Startseite. Zeilen ohne Player bleiben lesbar und fokussierbar, tun aber nichts.

## Pixelvergleich

`compare_design` gegen Frame 10070 mit `tv-home-10070.png` (8. Dezember): Abweichung von 9,3 % auf 4,8 % gesenkt. Was bleibt, ist Text-Kantenglättung und Laufweite (Arimo statt Helvetica Neue, Versätze 1–3 px), ein halber Pixel beim Fortschrittsbalken (Design liegt auf y = 533,5) und die Plakettenbreiten aus Zeile 14.

## Noch nicht abgeglichen

- Hover-Zustände sind nach Chip-Set 9967 gebaut, aber nur am Mac sichtbar und dort nicht per UI-Test geprüft.
