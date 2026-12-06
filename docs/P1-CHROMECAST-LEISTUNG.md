# P1-Leistungsmessung auf Chromecast mit Google TV

6. Dezember 2026. Gemessen auf einem Chromecast mit Google TV (`sabrina`), Android 14, ARMv7, rund 2 GB RAM und 1920 × 1080 bei 59,94 Hz. Beide Apps nutzten nacheinander denselben Chromecast und dieselbe native ARD-Senderkachel mit dem öffentlichen HLS-Endpunkt.

Auf dem Gerät ist 0.2.2 installiert. Die 0.2.3-Referenz wurde aus `v0.2.3` (`fce498f`) als minifizierter Release-Build erzeugt. Die einzige Quelländerung in der temporären Kopie war die Paket-ID `app.edelssport.benchmark`. Die Gegenprobe war die bereitgestellte Debug-APK der KMP-Vorschau 0.2.0 mit `app.edelssport.preview`. Die Ergebnisse vergleichen diese konkreten Builds auf diesem Gerät. Buildtyp, Kompilierungszustand und Live-Feed begrenzen die Übertragbarkeit der Ergebnisse.

## Messaufbau

- App-Start ist `TotalTime` aus `adb shell am start -S -W`. Der App-Prozess wird beendet, die Daten und Betriebssystem-Caches bleiben erhalten. Die Zeit bezieht sich auf die erste Anzeige der Activity.
- Die Zeit bis zum ersten Video-Bild wird auf der Geräteuhr gemessen, vom Log-Marker unmittelbar vor der OK-Eingabe bis zum Media3-Callback für den ersten gerenderten Frame. Sie enthält die Eingabeverarbeitung und den Streamstart.
- Für UI-Ruckler zeichnet `dumpsys gfxinfo` ab dem ersten Sender 16 D-Pad-Schritte nach rechts bis ARD auf. Angegeben werden das P95 der UI-Frame-Zeit und die von Android als verspätet gezählten Frames. Die Listen können pro Eingabe unterschiedlich viele Frames erzeugen. [Android-Referenz zu dumpsys](https://developer.android.com/tools/dumpsys)
- Video-Ruckler werden über SurfaceFlinger auf der Video-Surface erfasst. Angegeben werden verworfene Surface-Frames und Abstände über 100 ms zwischen präsentierten Frames. Eine Lücke zeigt eine stockende Bildfolge, ihre Ursache lässt sich daraus allein nicht bestimmen. [SurfaceFlinger und Display-Refresh](https://source.android.com/docs/core/graphics/surfaceflinger-windowmanager)
- Speicher ist die PSS des App-Hauptprozesses aus `dumpsys meminfo`, jeweils auf der Startseite, ungefähr 18 Sekunden nach dem ersten Bild und rund zwei Sekunden nach „Zurück“. Systemprozesse für Video und eigenständige WebView-Renderer sind nicht Teil dieser Summe.

## Ergebnisse

Je drei gültige Messläufe in wechselnder Reihenfolge. Die Wiedergabe wurde nach dem ersten Bild rund 35 Sekunden pro Lauf beobachtet. Die Tabelle zeigt Mediane für Zeiten und Speicher und Summen für Frame-Zählwerte.

| Messwert | 0.2.3 | KMP-Vorschau |
| --- | ---: | ---: |
| Kaltstart der Activity | 1,35 s | 9,13 s |
| OK bis erstes ARD-Bild | 1,97 s | 6,04 s |
| Senderleiste, Median des UI-P95 | 48 ms | 1050 ms |
| Senderleiste, verspätete UI-Frames | 46 / 51 | 77 / 196 |
| Video, längere Abstände über 100 ms | 4 | 7 |
| Video, durch SurfaceFlinger verworfene Frames | 0 | 0 |
| Video, medianes P95 der Präsentationsabstände | 33 ms | 33 ms |
| PSS Startseite | 176 MiB | 192 MiB |
| PSS während ARD | 186 MiB | 225 MiB |
| PSS nach „Zurück“ | 196 MiB | 258 MiB |

[Einzelmessungen als CSV](../dist/p1/chromecast/messwerte.csv) · [Lokale Messartefakte](../dist/p1/chromecast/)

Die KMP-Vorschau erreicht auf dem getesteten Chromecast die P1-Leistungsschwelle von 0.2.3 bei App-Start, Abspielstart, langen UI-Frames und PSS während und nach der Wiedergabe noch nicht. Bei der Senderleiste erzeugte ein Vorschau-Lauf deutlich mehr Frames als die übrigen. Die Summe verspäteter Frames und die Frame-Zeit sind deshalb aussagekräftiger für diesen Vergleich als ein einfacher Prozentvergleich. Die 50-fps-Videofolge am 59,94-Hz-Ausgang erklärt die normalen 16- und 33-ms-Abstände. Die längeren Abstände waren in der Vorschau häufiger, während SurfaceFlinger in beiden Stichproben null verworfene Video-Frames zählte.

## Weitere Sender

- **Fetz 2.** Die Referenz 0.2.3 öffnete den WebView-Originalplayer. Beim Stichprobenbild nach 23 Sekunden war das Playerfenster schwarz, und ein sichtbares Videobild ließ sich nicht bestätigen. „Zurück“ führte zur Fetz-2-Kachel. Die KMP-Vorschau meldete eine fehlende freigegebene Route. Im Hardwaretest sprang ihr Fokus anschließend auf eine Veranstaltungskachel.
- **Sport 1.** Auch hier öffnete 0.2.3 den WebView-Originalplayer und kehrte per „Zurück“ zur Senderkachel zurück. Nach 23 Sekunden ließ sich im Stichprobenbild kein Videobild bestätigen. Die KMP-Vorschau meldete eine fehlende freigegebene Route, und ihr Fokus sprang nach „Zurück“ zurück zu einer Veranstaltung. Der Weg über den Originalplayer belegt den Browserpfad. Das tatsächliche Medienformat hinter den beiden Sendern ließ sich in diesen Tests nicht bestätigen.

## Senderliste und Wappen

Beide FigCraft-Entwürfe V2 und ihre TV-Fokus-Frames zeigen den Stand des dokumentierten Programmsnapshots neben „Alle Sender“. Die Folgeversion der KMP-Vorschau 0.2.1 speichert den erfolgreichen Abruf der Senderliste unabhängig vom Sendeplan. Alte Caches ohne Abrufzeit zeigen „Stand unbekannt“. Neu gebündelte Wappen sind Darmstadt 98, 1. FC Heidenheim, 1. FC Magdeburg und VfL Wolfsburg. Die Quellenhinweise liegen mit in der APK. [Wappenquellen](../preview/androidApp/src/main/assets/licenses/KMP-WAPPEN.txt)

Die Messwerte in diesem Bericht stammen von Vorschau 0.2.0. Vorschau 0.2.1 wurde separat für Senderlisten-Stand und Asset-Bündelung geprüft.

## Folgetest mit KMP-Vorschau 0.2.2

Der optimierte Vorschau-Release nutzt für veröffentlichte Sender ohne direkte native Route den vorhandenen WebView-Originalplayer. Fetz 2 und Sport 1 öffneten ihn im Emulator und auf dem Chromecast. Im Emulator waren bewegte Bilder sichtbar. Auf dem Chromecast quittierte der AVC-Decoder jeweils mehrere Hundert verarbeitete Videobilder. Die ADB-Bildschirmaufnahme des Hardware-WebView-Players blieb schwarz. Nach „Zurück“ wurde in beiden Umgebungen die jeweilige Senderkachel wieder fokussiert.

Die Startseite scrollt beim D-Pad-Wechsel nur so weit, wie der fokussierte Eintrag Platz braucht. Fokuswechsel innerhalb einer Reihe bauen den Zustand der Startseite nicht neu auf. Bei einer erneuten Stichprobe mit 16 D-Pad-Schritten von Hasenfunk zu ARD betrug das UI-P95 61 ms. Der frühere Debug-Build lag in derselben Strecke bei einem Median von 1.050 ms. Der Folgetest ist eine Einzelmessung und ersetzt die frühere P1-Reihe nicht.
