# Edels Gute App Playerfilter

Die Erweiterung ist für Chromium 145 und neuer. Aktiv ist sie auf der Wiedergabe-Vorschau und auf der reservierten Hauptadresse. Sie benötigt keine Leseberechtigung für die Playerseiten. Die Filterung erfolgt über die Netzwerkanfragen des Edels-Tabs.

## Vorschau testen

1. Im Repository `python3 preview/web-extension/build.py dist/Edels-Gute-App-Playerfilter` ausführen.
2. In Chrome unter `chrome://extensions` den Entwicklermodus einschalten und mit **Entpackte Erweiterung laden** den erzeugten Ordner wählen.
3. Die [Edels Gute App](https://edelsguteapp.pages.dev/) oder die [Wiedergabe-Vorschau](https://playback-test.edels-gute-app-schedule-preview.pages.dev/) neu laden und Fetz 2 oder Fetz 3 wählen.

Die Netzwerkliste übernimmt die lokalen TV-Regeln, deren Kompatibilitätsausnahmen und die unterstützten Domainregeln aus EasyList und EasyPrivacy. Die lokalen Sperren haben Vorrang. Der Generator überspringt komplexe Regeln mit nicht übersetzter Syntax sowie kosmetische Regeln. Regelstand, Herkunft und Lizenz stehen in der erzeugten Erweiterung. Die angepasste `rules.json` steht unter CC BY-SA 3.0 Unported. Der zugehörige Quellstand liegt unter `app/src/main/assets/filters`, der Generator in `build.py`.

Die App lädt nur die auf der Sportseite veröffentlichten Player von freigegebenen Hosts. Sie verwendet einen Sandbox-Iframe. Die Erweiterung ist für den eingebetteten Player optional. Ohne aktive Filterregeln kann der Drittanbieter weiterhin Werbung und Tracking laden. Tests auf der Vorschau sind Voraussetzung für ein Deployment auf `edelsguteapp.pages.dev`.
