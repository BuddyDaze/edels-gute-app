<div align="center">

<img src="docs/readme/banner.svg" alt="Edels Gute App: Sehen, was läuft. Mit einem Klick schauen." width="100%">

<br>

**Live-Sport als Fernsehprogramm.**<br>Ein Blick zeigt, was gerade läuft und was als Nächstes kommt. Ein Klick startet das Bild: auf dem Fernseher, dem Handy und dem Mac.

<a href="https://github.com/BuddyDaze/edels-gute-app/releases/latest/download/Edels-Gute-App-TV-und-Handy.apk"><img src="docs/readme/dl-tv.svg" alt="Download für den Fernseher (APK)" height="64"></a>
<a href="https://github.com/BuddyDaze/edels-gute-app/releases/latest/download/Edels-Gute-App-TV-und-Handy.apk"><img src="docs/readme/dl-phone.svg" alt="Download für Handy und Tablet (APK)" height="64"></a>
<a href="https://github.com/BuddyDaze/edels-gute-app/releases/latest/download/Edels-Gute-App-Mac.dmg"><img src="docs/readme/dl-mac.svg" alt="Download für den Mac (DMG)" height="64"></a>

<sub>Ein Klick lädt die neueste Version. Fernseher und Handy nutzen dieselbe APK. Die Installation steht in den <a href="https://github.com/BuddyDaze/edels-gute-app/releases/latest">Release-Notizen</a>.</sub>

[Funktionen](#funktionen) · [So funktioniert’s](#so-funktionierts) · [Selbst bauen](#selbst-bauen) · [Technik im Detail](docs/TECHNIK.md)

<br>

<img src="docs/readme/hero.jpg" alt="Startseite auf dem Fernseher und dem Handy: Läuft gerade, Demnächst und Alle Sender" width="100%">

</div>

<br>

## Die Idee

An einem Sportabend laufen oft fünf Sendungen gleichzeitig. Der Plan dazu ist eine lange Tabelle: gut zum Nachschlagen, schlecht für das Sofa. Die **Edels Gute App** macht daraus ein Programm, wie man es vom Fernseher kennt. Kacheln zeigen, was läuft und was kommt, eine Reihe zeigt alle Sender, und ein Klick führt direkt zum Bild.

Die App zeigt nur, was im Plan steht. Es gibt kein eigenes Backend, kein Konto und kein Tracking.

## Funktionen

<table>
<tr>
<td width="50%" valign="top">

🔴 **Läuft gerade**<br>Alle Live-Sendungen mit Fortschrittsbalken, „seit … · bis …“ und Sender.

⏭️ **Demnächst**<br>Was als Nächstes kommt, auch über mehrere Tage.

📺 **Alle Sender**<br>Sortiert danach, wie oft jeder Sender in den letzten 28 Tagen lief.

🏷️ **Sportfilter**<br>Fußball, Handball, Darts, Eishockey, Wintersport und mehr. Es erscheinen nur die Sportarten, die gerade im Plan stehen.

</td>
<td width="50%" valign="top">

🗓️ **Sendeplan**<br>Kompakte Tagesansicht mit „Jetzt“-Linie. Jede Zeile startet ihren Sender.

▶️ **Wiedergabe**<br>Der native Player, wo es geht, sonst der Originalplayer mit eingebautem Werbefilter.

💬 **Chat und „Läuft gerade“**<br>Neben dem Bild auf Mac und Tablet, darunter auf dem Handy.

🧭 **Ehrliche Zustände**<br>„Aktualisiert vor 4 min“, ein gespeicherter Plan auch offline, leere Reihen bleiben leer. Nichts wird erfunden.

</td>
</tr>
</table>

## Auf jedem Bildschirm

### Fernseher
Bedient wird mit der Fernbedienung: ↑ ↓ wechselt die Reihe, ← → die Kachel, **OK** startet die Sendung. Ein blauer Rahmen zeigt den Fokus, und **Zurück** führt genau zur zuletzt gewählten Kachel.

### Mac
Sendeplan und Chat liegen in der Titelleiste. Eine Kachel öffnet die Wiedergabe im selben Fenster, rechts daneben Chat oder „Läuft gerade“.

<img src="docs/readme/mac.jpg" alt="Mac: Sendeplan im Hintergrund, Wiedergabe mit der Seitenleiste Läuft gerade im Vordergrund" width="100%">

### Handy und Tablet
Programm, Sendeplan und Chat in der Navigationsleiste unten. Die Wiedergabe zeigt oben das Bild und darunter Chat oder „Läuft gerade“. Tablets haben eine Leiste links und die Seitenleiste neben dem Bild.

<img src="docs/readme/phones.jpg" alt="Handy: Sendeplan, Programm und Wiedergabe" width="100%">

<sub>Alle Bilder sind echte Renderings der App mit einem erfundenen Beispielplan.</sub>

## So funktioniert’s

```mermaid
flowchart LR
    P["Öffentlicher Sendeplan<br/>Zeiten · Sender · Player-Links"]
    K["Gemeinsamer Kern<br/>Plan lesen, Zeiten verankern,<br/>Sender ordnen"]
    L["Läuft gerade"]
    N["Demnächst"]
    S["Alle Sender"]
    W["Wiedergabe<br/>nativ oder Originalplayer"]
    C["Chat · Läuft gerade"]
    P -- "etwa alle 5 Minuten" --> K
    K --> L & N & S
    L & N & S -- "ein Klick" --> W
    W --- C
```

1. **Lesen:** Die App liest den öffentlich geteilten Sendeplan, eine Tabelle mit Startzeiten, Sendern und den Player-Links darunter.
2. **Verstehen:** Der gemeinsame Kern verankert die Tagesabschnitte am richtigen Datum (Europe/Berlin), leitet Endzeiten aus dem nächsten Start auf demselben Sender ab und erkennt Sportart und Begegnung.
3. **Zeigen:** Daraus werden „Läuft gerade“, „Demnächst“, „Alle Sender“ und der Sendeplan. Ist der Abruf gestört, bleibt der letzte gute Stand sichtbar, mit Zeitstempel.
4. **Abspielen:** Ein Klick wählt den passenden Weg: direktes HLS im nativen Player oder den Originalplayer des Senders in einer gefilterten Web-Ansicht ohne Pop-ups und Werbung.

## Prinzipien

| Prinzip | Was es heißt |
| --- | --- |
| **Plan vor Meinung** | Die App zeigt nur, was der Plan hergibt. Keine erfundenen Spielstände, keine geschätzten Minuten. |
| **Ein Klick zum Bild** | Der kürzeste Weg führt vom Programm zum laufenden Player. |
| **Ehrliche Zustände** | Veraltet, nicht verfügbar, leer: Jeder Zustand wird benannt, keiner versteckt. |
| **Ein Produkt, jedes Gerät** | Gleicher Look überall, die Bedienung folgt dem jeweiligen System. |

## Download

Die aktuellen Builds liegen im [**neuesten Release**](https://github.com/BuddyDaze/edels-gute-app/releases/latest).

| Gerät | Datei | Voraussetzung |
| --- | --- | --- |
| Fernseher (Android TV, Google TV, Fire TV) | [Edels-Gute-App-TV-und-Handy.apk](https://github.com/BuddyDaze/edels-gute-app/releases/latest/download/Edels-Gute-App-TV-und-Handy.apk) | ab Android 9 |
| Android-Handy und -Tablet | dieselbe APK, die App erkennt das Gerät | ab Android 9 |
| Mac | [Edels-Gute-App-Mac.dmg](https://github.com/BuddyDaze/edels-gute-app/releases/latest/download/Edels-Gute-App-Mac.dmg) | Apple Silicon, ab macOS 13 |

Die Installation auf dem Fernseher per ADB steht in den Release-Notizen.

### Mac: der erste Start

DMG öffnen und die App in „Programme“ ziehen. Die App ist nicht von Apple notarisiert, deshalb blockiert macOS den ersten Start. Das Installationsfenster führt durch die zwei Schritte, nur einmal nötig:

1. Die App öffnen und bei der Warnung **Fertig** klicken.
2. Im Installationsfenster auf **Sicherheit öffnen** doppelklicken. Die Systemeinstellungen öffnen sich bei Datenschutz & Sicherheit. Dort ganz unten **Dennoch öffnen** wählen und bestätigen.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/mac-install-dark.png">
  <img src="docs/readme/mac-install-light.png" alt="Die Warnung „nicht geöffnet“ mit dem Knopf Fertig, daneben in den Einstellungen unter Sicherheit der Knopf Dennoch öffnen" width="100%">
</picture>

## Unter der Haube

- **Ein Kern für alle:** Sendeplan, Zeitlogik, Senderreihenfolge, Kartentexte und Wiedergabewege sind gemeinsamer Code in Kotlin Multiplatform.
- **Eine Oberfläche:** Compose Multiplatform, mit den Maßen 1:1 aus dem Design-Dokument und der Schrift Arimo (SIL OFL).
- **Native Wiedergabe:** Media3 auf Android, AVPlayer und WebKit auf dem Mac. Die Werbefilter beruhen auf offenen Filterlisten.
- **Kein Server:** Die App holt den Plan selbst, speichert ihn lokal und braucht kein Konto.

```text
preview/
├── shared/       gemeinsamer Kern und Oberfläche
├── androidApp/   Fernseher, Handy und Tablet
├── desktopApp/   Mac
├── iosApp/       iPhone und iPad (Vorschau)
└── webApp/       Browser und PWA (Vorschau)
app/              erster TV-Prototyp
docs/             Architektur, Prüfprotokolle, Technik im Detail
```

## Selbst bauen

Gebraucht werden JDK 17 und das Android SDK (`ANDROID_HOME`). Für die Mac-DMG ein JDK mit `jpackage`, z. B. Temurin 17.

```sh
# Android (TV, Handy, Tablet)
./gradlew -p preview :androidApp:assembleRelease

# Mac: DMG mit geführtem Installationsfenster (der Finder muss sich steuern lassen)
./gradlew -p preview :desktopApp:packageGuidedDmg

# Tests des gemeinsamen Kerns
./gradlew -p preview :shared:jvmTest :androidApp:testDebugUnitTest
```

Die Bilder dieser Seite entstehen aus der App selbst:

```sh
./gradlew -p preview :desktopApp:showcaseSnapshot
python3 docs/readme/make_images.py
```

Mehr zu Architektur, Datenvertrag und Prüfungen steht unter [Technik im Detail](docs/TECHNIK.md), [Architektur](docs/ARCHITEKTUR.md) und im [Prüfprotokoll](docs/VORSCHAU-PRUEFPROTOKOLL.md).

<br>

<div align="center">
<sub>Private Vorschau · Edelweiß-Zeichen und Design aus dem eigenen Design-Dokument</sub>
</div>
