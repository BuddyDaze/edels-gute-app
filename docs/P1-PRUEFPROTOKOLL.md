# Edels Gute App · P1 in der KMP-Vorschau

Stand 6. Dezember 2026. **KMP-Vorschau 0.2.0** läuft als `app.edelssport.preview` parallel zur Referenz `app.edelssport` (0.2.3). Android-Build und Freigabe der Vorschau sind vom Bestandsmodul getrennt.

## Programm, Cache und Ergebnisdaten

- `Programme` und `SportEvent` liegen im gemeinsamen Kotlin-Modul. Die Charakterisierungstests sichern relative Tagesblöcke und Wochentage, die Berliner Sommerzeit, ungefähre Starts, Sender-/Ersatzgruppen, Duplikate und Teamaliasse.
- Der Android-Adapter liest das äußere Verzeichnis mit jsoup. Der CryptPad-Reader nutzt den bestehenden Tabellenextraktor und akzeptiert die Plan-Nachricht nur vom jeweils erwarteten Frame-Ursprung. Senderliste und Plan können unabhängig aktualisiert werden. Die Vorschau hat einen echten Abruf mit 33 gültigen Programmsendungen verarbeitet.
- Der Vorschau-Cache liest `schedule` mit `rows`, `savedAt`, `observedAt` und `senders` im bisherigen Format. Der Legacy-Test verwendet eine synthetische 0.2.3-Preferences-Datei. Bei einem simulierten CryptPad-Verbindungsfehler zeigte die Vorschau „Gespeicherter Sendeplan“ und der Cache blieb bytegleich. Die getrennten Android-Sandboxes behalten getrennte Daten. Eine tatsächliche Datenübernahme aus dem installierten Bestand würde einen späteren Updatepfad im selben Paket oder einen ausdrücklich autorisierten Export voraussetzen.
- OpenLigaDB übernimmt die Paarungs- und Spieltagsregeln von 0.2.3. Bestätigte Endstände erscheinen separat. Frische Zwischen- und Halbzeitstände werden nur bei verwertbaren Quellwerten angezeigt. Für eine laufende Spielminute fehlt beim verwendeten Adapter ein verlässlicher Anker.

## Wiedergabe

| Fall | Beobachtung im Google-TV-Emulator (Android 14) |
| --- | --- |
| ARD, reguläre Senderkachel | Media3 erreichte im Stichprobenlauf nach rund 1,86 s das erste Bild. „Zurück“ stellte den Fokus auf ARD wieder her. |
| ZDF, reguläre Senderkachel | Der vorhandene Endpunkt wies den Zugriff ab. Die Vorschau zeigte den Zugriffsfehler und kehrte per „Zurück“ zur ZDF-Kachel zurück. |
| Kontrolliertes HLS | Der Debug-Test las eine lokale Playlist und ein eigenes H.264-Testsegment. Buffering, erstes Bild und Wiedergabe wurden beobachtet. |
| Kontrollierter HTTP 403 | Der Debug-Test injizierte den Rückgabecode an der Media3-Datenquelle. Der Zustand endete in `Forbidden` ohne gerendertes Bild. |
| Freigegebener Browserpfad | Der Debug-Test lud eine eigene HTML-Seite aus lokalen Assets. Die WebView meldete `Ready` nach dem Laden. |
| Schließen | Die drei kontrollierten Tests protokollierten höchstens ein eingesetztes Player-/Browser-View, `Idle` nach „Zurück“ und null verbleibende Views. |

In der Vorschau sind ARD und ZDF die angelegten nativen Routen. Für kommerzielle oder fremde Browser-Player braucht es je Quelle eine dokumentierte Freigabe. Die Debug-Route dient dem technischen Nachweis für den ausdrücklich registrierten Browserpfad. Die HLS-Datenquelle prüft HTTPS für angeforderte Ressourcen und unterbindet Protokollwechsel. Eine quellenspezifische Freigabe aller CDN- und Redirect-Ziele steht aus.

Der Debug-Test verwendet einen lokal erzeugten H.264-Transportstream ohne fremdes Bildmaterial. Zum Wiederholen den jeweiligen Wert `hls`, `403` oder `browser` verwenden. „Zurück“ beendet die Session.

```sh
adb -s TV_SERIAL shell am start -n app.edelssport.preview/.playback.PlaybackVerificationActivity --es scenario hls
adb -s TV_SERIAL logcat -d -s PlaybackVerification:I
```

## Oberfläche und Prüfung

Die Compose-Oberfläche setzt den freigegebenen FigCraft-Frame 4254 als TV-Startseite um. Sie nutzt gleichwertige 16:9-Kacheln, fünf eigene Sportmotive aus dem Design, Sportart-Filter und einen sichtbaren Anschnitt der jeweils nächsten Kachel. Jeder Mannschaftsname steht unter seinem Wappen oder Kürzel. Die Vorschau übernimmt die bereits im Bestand mit Herkunftsnachweis geführten Wappen und Wettbewerbszeichen. Weitere Mannschaften verwenden Kürzel, Sender ihre Textkennung. Die Quell- und Rechtezuordnung des Bestands liegt in den mitgelieferten Lizenzdateien.

Die Emulatorprüfung umfasst D-Pad-Navigation, Fokus-Rückkehr und Programm- und Playerzustände. Bei einem erfolgreichen CryptPad-Abruf blieb der Fokus auf der angewählten Spielkachel. Die 1080p- und 720p-Aufnahmen liegen lokal unter `dist/p1/`. Der separate Android-Build, Lint und 17 Android-/JVM-Tests liefen durch. Lint meldete Warnungen unter anderem zu Android-Backup und neueren Abhängigkeitsversionen. Beide iOS-Frameworks wurden gelinkt und in Swift importiert. Der iOS-Nachweis endet beim Build.

## Freigabepunkte

- Die [Leistungsmessung auf dem Chromecast](P1-CHROMECAST-LEISTUNG.md) erfasst App- und Playerstart, UI-Frames, Präsentationsabstände und PSS. Der gemessene Vorschau-Build liegt bei Startzeiten und Speicher während der Wiedergabe hinter der Referenz. Netzlast bleibt separat zu messen.
- Produktionsfreigaben für zusätzliche Medien- und Bildquellen, belastbare Daten für fehlende Logos und Live-Uhren sowie die konkrete TV-Gerätematrix bleiben offen.
- `app/` und die Android-Builddateien im Projektstamm stimmen mit `v0.2.3` überein. Build und Lint von 0.2.3 liefen im eigenen Build durch. Beide Pakete sind parallel installiert. Nach einem Kaltstart zeigte 0.2.3 die Startseite mit dem Sendeplaneinstieg. APK-Prüfsumme und Installationsdaten von 0.2.3 stimmen mit dem Zustand vor der Preview-Installation überein.

## TV-Startseite in Vorschau 0.2.3

Die Startseite verwendet feste seitliche Bildschirmränder und eine Kartenhöhe, die sich nach dem verfügbaren Platz und der Zahl der Reihen richtet. Weitere Karten einer Reihe bleiben horizontal erreichbar. Bei kleineren Höhen oder dichtem Inhalt kann die Ansicht vertikal scrollen.

Der katalogbasierte Test deckt die 46 benannten Teilnehmer des Programmsnapshots vom 5./6. Dezember ab. Hoffenheim II trägt das Wappen des Stammvereins. Die Handball-Nationalteams verwenden Landesflaggen. Die Vorschau enthält die Quellenzuordnung der neuen Dateien unter `assets/licenses/KMP-WAPPEN-KATALOG.txt`. Bei späteren unbekannten Mannschaftsnamen bleiben die Namen und Kürzel sichtbar.

Vier eigene Actionmotive wurden mit dem integrierten ImageGen erzeugt. Die Vorgabe für alle Motive war ein realistisches 16:9-Sportfoto mit dunkler neutraler Umgebung, gerichteter Beleuchtung, ruhigem Kopf- und Fußbereich für die Metadaten und ohne Sender- oder Sportmarken. Die Sujets sind ein Sprungwurf im Frauenhandball, ein Ballträger im American Football, ein sportlicher Kick im MMA-Käfig und der Abwurf eines Darts auf die Scheibe. Die JPEG-Dateien liegen in den gemeinsamen Compose-Ressourcen.

## Sportmotive in der Mac-Vorschau 1.0.3

Android TV und macOS nutzen dieselbe Zuordnung von Sportarten zu den gebündelten Actionmotiven. Damit erscheinen auch auf dem Mac Handball, American Football, Kampfsport und Darts mit ihren eigenen Bildern. Der Mac nutzt außerdem denselben erweiterten Wappenkatalog wie die TV-Vorschau. Für unbekannte Mannschaften bleibt das Kürzel verfügbar.
