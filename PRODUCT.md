# Product

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

## Users

Zuschauer des öffentlichen Sportprogramms von Edels Sport (edels-stube.eu/sport.html). Sie wollen sehen, was gerade läuft und was als Nächstes kommt, und die Sendung dann sofort starten.

- **Fernseher (Google TV / Android TV):** das Hauptgerät, bedient mit der Fernbedienung.
- **Mac, Handy, Tablet und Browser:** auch hier wird auf dem Gerät selbst geschaut, der Chat läuft nebenher. Das Programm ist der Weg zum Player. (Bestätigt am 8.12.2026.)

## Product Purpose

Die App macht aus dem öffentlichen Edels-Sport-Plan eine Live-TV-Mediathek:
- „Läuft gerade“, „Demnächst“ und „Alle Sender“;
- Sportfilter und der vollständige Sendeplan;
- Start des Originalplayers der jeweiligen Sendung;
- der Sport-Chat der Edels Stube.

Erfolg heißt: Man öffnet die App, erkennt in Sekunden, was läuft, und schaut mit einem Klick oder Tipp.

## Positioning

Das Programm stammt ausschließlich aus der tatsächlich gerenderten öffentlichen CryptPad-Tabelle von Edels Sport. Die Senderliste kommt aus den Player-Links darunter. Die App erfindet keine Inhalte, hat kein eigenes Backend und keinen Account. Sie zeigt den Plan der Stube, nichts sonst.

## Operating Context

- **Fernseher:** 10-Fuß-Abstand, D-Pad, Fokus statt Zeiger.
- **Mac:** Fenster mit Maus, Trackpad und Tastatur. Direkte HLS-Routen spielt AVPlayer ab, veröffentlichte Player und der Chat laufen in WebKit. Für den Planabruf muss lokal Chrome, Brave oder Chromium installiert sein.
- **iPhone, Android-Handys, iPad und Tablets:** Touch, Hoch- und Querformat.
- **Browser am Desktop und am Handy:**
  - PWA, nach dem ersten Onlinebesuch offline lesbar.
  - Optional liest sie eine gleichursprüngliche `schedule.json`.
- **Wann:** Sportabende und Wochenenden. Mehrere Live-Sendungen laufen parallel, Termine reichen über mehrere Tage.

## Capabilities and Constraints

- **Programm:** Es wird im Vordergrund etwa alle fünf Minuten aktualisiert, mit Wiederholungen bei Fehlern. Fällt der Abruf aus, bleibt der letzte erfolgreiche Stand sichtbar, samt Anzeige „Stand …“ bzw. „Aktualisiert vor …“.
- **Karten zeigen:**
  - Wettbewerb, Begegnung (zwei Wappen) oder Einzeltitel samt Untertitel;
  - Startzeit oder „seit … · bis …“;
  - den Sender;
  - den Live-Status.
- **Keine Spielstände** und keine Zwischenstände (Entscheidung vom 7.12.2026).
- **Mannschaftsnamen:** der volle Name, wenn er passt, sonst die Kurzform aus dem Katalog; niemals mit Auslassungspunkten.
- **Senderliste:** Sie ist nach der Häufigkeit im Plan der letzten 28 Tage sortiert. Zeilen im Sendeplan starten ihren Sender.
- **Wiedergabe:** HLS nativ, veröffentlichte Playerseiten in einer gefilterten WebView mit Werbefiltern. Im Browser verhindern Origin-Regeln manche Player, dann öffnet sich die Originalseite.
- **Chat:** der öffentliche Raum des Sport-Chats der Edels Stube.
- **Offen:** Ob Mac und Tablet Player und Chat nebeneinander zeigen, ist eine Designfrage dieser Iteration.

## Brand Commitments

- **Name:** „Edels Gute App“, die Vorschau-Builds heißen „Edels Gute App Vorschau“.
- **Symbol:** Edelweiß und „E“ (`edels_mark.xml`).
- **Nähe zur Edels Gute Stube:** Das Design soll sich der Website edels-stube.eu annähern.
  - Der blaue Akzent stammt von der Stube.
  - Die alte Stube-Wortmarke mit Edelweiß ist als späterer Nostalgie-Entwurf vorgemerkt.
- **Design-Quelle:** Verbindlich ist das FigCraft-Dokument „Edels Sport – Product Design“. Im Code gelten dessen Maße.

## Evidence on Hand

- **Plan:** der echte Live-Plan (CryptPad-Tabelle mit Player-Links).
- **Grafiken:** Wappen- und Logokatalog mit Lizenzhinweisen, generierte Sportmotive ohne Schrift und Logos.
- **Design:** das FigCraft-Dokument mit TV-Startseite, Designsystem und Zuständen.
- **Was fehlt:** Es gibt keine Nutzerzahlen, keine Bewertungen und keine Partnerschaften. Nichts davon darf erfunden werden.

## Product Principles

1. **Plan vor Meinung:** Die App zeigt nur, was der Plan der Stube hergibt.
2. **Ein Klick zum Bild:** Der schnellste Weg führt vom Programm zum laufenden Player.
3. **Ehrliche Zustände:** veraltet, nicht verfügbar, leer. Jeder Zustand wird benannt, nie versteckt.
4. **Ein Produkt, jedes Gerät:** Der Edels-Look bleibt gleich, die Bedienung folgt dem jeweiligen System.
