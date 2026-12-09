# Technische Dokumentation

Native Live-TV-Mediathek für Android TV und Google TV ab Android 9. Das Programm stammt ausschließlich aus der tatsächlich gerenderten öffentlichen CryptPad-Tabelle von Edels Sport. Die Senderliste wird aus den Player-Links unterhalb der Tabelle gelesen.

## Installation und Bedienung

Die signierte APK liegt unter [dist/Edels-Gute-App-0.2.3.apk](../dist/Edels-Gute-App-0.2.3.apk). Bei einem bereits per ADB verbundenen Fernseher zeigt `adb devices` die Seriennummer für `TV_SERIAL`.

```sh
adb -s TV_SERIAL install -r dist/Edels-Gute-App-0.2.3.apk
```

Danach **Edels Gute App** in der App-Liste öffnen. ↑/↓ wechselt zwischen den Reihen, ←/→ wählt eine Kachel. **OK** auf einer Veranstaltung öffnet den zugeordneten Originalplayer. Im nativen Senderplayer pausiert **OK** oder spielt weiter. Neben **Sendeplan** öffnet **Chat** den öffentlichen Sportchat in einer eigenen TV-Ansicht. **Zurück** beendet die Wiedergabe und setzt den Fokus auf die zuletzt ausgewählte Kachel.

## Oberfläche und Originalplayer

Die Programmübersicht zeigt Begegnungen mit zwei Teilnehmerzeilen und Vereinswappen oder Kürzeln. Sportartspezifische Illustrationen unterscheiden etwa Fußball, Motorsport, Handball und Darts. Beim ersten Laden pulsiert ein Platzhalter. Sobald ein Sendeplan im Cache liegt, ist er direkt bedienbar. Das Edelweiß-Zeichen erscheint in der App und im Google-TV-Launcher. [Apple Guidelines für TV-Fokus](https://developer.apple.com/design/human-interface-guidelines/designing-for-tvos/)

Bei kompatiblen Originalplayern startet der Ton aktiv. Im ep10-Embed blendet die App den Player-Wechsler sowie die zusätzliche Stummschalt-Einblendung bei aktivem Ton aus. Reguläre Videosteuerung und Einblendungen im Sendebild sind eigenständig. Der Sportchat nutzt den öffentlichen Chatango-Raum der Originalseite in voller Größe. [Chatango](https://chatango.com/)

## Daten und Wiedergabe

- **Läuft gerade** und **Demnächst** verwenden die Startzeiten und Tagesabschnitte aus CryptPad. Die erste undatierte Gruppe wird am passenden Wochentag zum Abrufdatum verankert. Ein Start des gleichen Kanals gilt am selben Tag als obere Grenze. Die Kacheln kennzeichnen eine Ableitung aus dem Plan oder eine offene Endzeit. Uhrzeiten beziehen sich auf Europe/Berlin.
- **Alle Sender** enthält die Einträge unter dem Plan, ohne den Befehl „Player-Off“. „Fetz HP“ ist eine Sammelseite. Hinweise auf Ausweichkanäle und ergänzende Informationen bleiben in der Tabellenansicht sichtbar. Fehlende Senderzuordnungen bleiben offen.
- **Wiedergabe** öffnet beim Auswählen einer Veranstaltung den gleichnamigen Player-Link aus der Originalseite in ihrem Player-Frame. Für den direkten Einstieg über die Senderkacheln ARD und ZDF stehen weiterhin die offiziellen Feeds im nativen Media3-Player bereit. Zugriffsbeschränkungen der Quellen gelten für beide Wege. [Originalseite](https://edels-stube.eu/sport.html) · [ARD Mediathek](https://www.ardmediathek.de/live) · [ZDF Live](https://www.zdf.de/live-tv)
- **Sendeplan** zeigt die gerenderte Tabelle kompakt an. App und Senderliste aktualisieren sich etwa alle fünf Minuten im Vordergrund. Bei Ausfall bleibt der letzte erfolgreiche Stand verfügbar. [Edels Sport](https://edels-stube.eu/sport.html)
- Die vorhandenen EasyList-, EasyPrivacy- und lokalen Filter greifen in der CryptPad- und Originalplayer-WebView sowie bei den vom HLS-Player angeforderten Medien-URLs. Die WebView blockiert zusätzliche Fenster und Drittanbieter-Cookies. [EasyList](https://easylist.to/pages/licence.html)

## Sportdaten und Logos

- Die App ergänzt CryptPad-Einträge aus OpenLigaDB für Bundesliga, 2. Bundesliga, 3. Liga und Premier League sowie bei eindeutig bezeichneten Einträgen für DFB-Pokal und Champions League. Sie vergleicht Heim- und Auswärtsteam in dieser Reihenfolge, Wettbewerbshinweise, lokalen Spieltag und Anstoßzeit mit maximal 15 Minuten Abweichung. Mehrdeutige Zuordnungen bleiben ohne Zusatzdaten. [OpenLigaDB API](https://api.openligadb.de/index.html) · [Datenlizenz ODbL 1.0](https://openligadb.de/lizenz)
- Die App speichert Saisonabfragen lokal und prüft bei relevanten laufenden Spielen im Vordergrund die Änderungszeit des jeweiligen Spieltags. Erst bei Änderung lädt sie den Spieltag erneut. Ein bestätigter Endstand erscheint als „Beendet“. Gemeldete Zwischen- und Halbzeitstände erscheinen mit entsprechender Kennzeichnung. Die API enthält keine laufende Spieluhr. Die App startet im Player keine Abrufe.
- Ausgewählte Vereins- und Wettbewerbslogos liegen als kleine lokale Dateien vor. Ihre Wikimedia-Dateiseiten kennzeichnen sie als einfache gemeinfreie Logos. Die App nutzt sie zur Identifizierung der Teams und Wettbewerbe. Markenrechte bleiben bei den jeweiligen Inhabern. Die generischen Sportillustrationen werden in der App gezeichnet. Bildquellen stehen in den Drittanbieterhinweisen.
- Der kostenlose Tarif von football-data.org liefert verzögerte Ergebnisse und benötigt einen API-Schlüssel. TheSportsDB erlaubt den öffentlichen Testschlüssel zur Entwicklung und verlangt für App-Store-Veröffentlichungen einen Tarif. Beide Anbieter behandeln Bildrechte separat. [football-data.org](https://www.football-data.org/pricing) · [TheSportsDB](https://www.thesportsdb.com/docs_terms_of_use.php)

Lizenztexte und Quellenzuordnungen sind in [app/src/main/assets/licenses](../app/src/main/assets/licenses) und in der APK enthalten.

## Build

JDK 17 und Android SDK 36 werden benötigt. `ANDROID_HOME` zeigt auf das SDK. Der Gradle Wrapper lädt die gepinnte Gradle-Version.

```sh
./gradlew :app:assembleDebug :app:assembleRelease :app:lintDebug
```

Die Debug-APK ist direkt installierbar. Der Gradle-Release-Build ist unsigniert. Die mitgelieferte APK ist ein Release-Build mit deaktiviertem Debugging und lokalem Android-Testschlüssel.

## Plattformübergreifende Vorschauen

Die Builds unter `preview/` teilen Sendeplanregeln, Kartendarstellung, Design-Tokens und Ressourcen über Kotlin Multiplatform und Compose Multiplatform. Den verifizierten Stand pro Plattform dokumentieren der [Architekturplan](ARCHITEKTUR.md) und das [Prüfprotokoll](VORSCHAU-PRUEFPROTOKOLL.md).

### Google TV, Fire OS und Android Mobile

[Edels Gute App Android 0.2.12](../dist/Edels-Gute-App-Android-0.2.12.apk) installiert sich als **Edels Gute App Vorschau** mit der Paket-ID `app.edelssport.preview`. Fernsehgeräte öffnen das D-Pad-Layout. Android-Handys zeigen Programm, Sendeplan und Chat in der Navigationsleiste unten, Tablets in einer Rail links. Eine Kachel oder Sendeplanzeile öffnet auf Handy und Tablet die Wiedergabeseite: oben das Bild, darunter (Tablet: daneben) der Sportchat oder „Läuft gerade“. ARD und ZDF verwenden Media3. Weitere veröffentlichte Sender verwenden den Originalplayer in der WebView. Der Vorschau-Release ist minifiziert und mit dem lokalen Testschlüssel signiert. Mindestversion ist Android 9.

```sh
./gradlew -p preview :androidApp:assembleRelease :androidApp:lintDebug :androidApp:testDebugUnitTest :shared:jvmTest
adb -s DEVICE_SERIAL install -r preview/androidApp/build/outputs/apk/release/androidApp-release.apk
```

Der lokale Referenzstand ist als Git-Tag `v0.2.3` gesichert, die signierte APK liegt unter [dist/Edels-Gute-App-0.2.3.apk](../dist/Edels-Gute-App-0.2.3.apk).

### macOS

[Edels Gute App Mac 1.0.11](../dist/Edels-Gute-App-Mac-1.0.11.dmg) ist die lokale Vorschau für Apple Silicon ab macOS 13. Sendeplan und Chat liegen in der Titelleiste. Eine Kachel öffnet die Wiedergabeseite im App-Fenster: das Bild mit abgerundeten Ecken, rechts Sportchat oder „Läuft gerade“. ‹ oder Esc führt zurück. Direkte HLS-Routen verwenden AVPlayer, veröffentlichte Player und der Chat verwenden WebKit. Für den laufenden CryptPad-Abruf braucht die App lokal Chrome, Brave oder Chromium. Ein gespeicherter Plan ist auch offline lesbar.

```sh
./gradlew -p preview :desktopApp:run
./gradlew -p preview :desktopApp:packageDmg
```

Die Mac-Paketierung wurde mit Xcode und Temurin JDK 17 geprüft. Das DMG ist ein lokaler Testbuild.

### iOS / iPadOS

Das Projekt [EdelsSportPreview.xcodeproj](../preview/iosApp/EdelsSportPreview.xcodeproj) baut den gemeinsamen Kotlin-Kern über einen Xcode-Buildschritt. Die Vorschau zeigt Programm, Sendeplan und Chat auf dem iPhone in einer schwebenden Tab-Leiste, auf dem iPad in einer Segmentleiste oben. Die Wiedergabeseite bettet AVPlayer beziehungsweise den Originalplayer und den Sportchat (WKWebView mit denselben Werbefilterregeln wie macOS) in die Compose-Oberfläche ein. Das lokale Mindestziel ist iOS/iPadOS 16. [Edels Gute App iOS 0.2.0](../dist/Edels-Gute-App-iOS-Simulator-0.2.0.zip) ist ein Release-Build für den Simulator auf Apple-Silicon-Macs. Für echte Geräte braucht der Build eine passende Entwicklungssignatur.

```sh
xcodebuild -project preview/iosApp/EdelsSportPreview.xcodeproj \
  -target EdelsSportPreview -configuration Debug -sdk iphonesimulator \
  ARCHS=arm64 ONLY_ACTIVE_ARCH=YES CODE_SIGNING_ALLOWED=NO build
unzip dist/Edels-Gute-App-iOS-Simulator-0.2.0.zip -d /tmp/edels-ios
xcrun simctl install booted /tmp/edels-ios/EdelsSportPreview.app
```

### Web / PWA

Die [statische Web-Vorschau 0.3.0](../dist/Edels-Gute-App-Web-Vorschau-0.3.0.zip) ist für Cloudflare Pages vorbereitet. Der Release-Build liefert HTML, Wasm, Ressourcen, Manifest und Service Worker. Die Wiedergabeseite zeigt direkte HLS-Streams von ARD und ZDF im HTML-Player über der Compose-Fläche. Sie verwendet HLS.js bei verfügbarer Media Source API und sonst die native HLS-Unterstützung des Browsers. Bei einem Ladefehler kann der Stream im Player erneut gestartet werden. Fetz 1, Fetz 2 und Fetz 3 laufen auf [edelsguteapp.pages.dev](https://edelsguteapp.pages.dev/) direkt im eingebetteten Originalplayer. Der [Playerfilter für Chromium](../preview/web-extension/README.md) ist optional. Für Sender ohne freigegebenen Web-Wiedergabeweg zeigt die App einen Hinweis. Der Sportchat ist optional. Nach dem ersten erfolgreichen Onlinebesuch lassen sich App und gespeicherter Plan offline öffnen.

```sh
./gradlew -p preview :webApp:wasmJsBrowserDistribution
python3 -m http.server 8080 --bind 127.0.0.1 \
  --directory preview/webApp/build/dist/wasmJs/productionExecutable
```

Für Cloudflare Pages den Inhalt von `preview/webApp/build/dist/wasmJs/productionExecutable` als Build-Ausgabe verwenden. Die PWA liest optional eine gleichursprüngliche `schedule.json` mit `Content-Type: application/json`. Die Browser-Origin-Regeln sperren den DOM-Zugriff auf den fremden CryptPad-Embed. Bis eine freigegebene Publikation verfügbar ist, zeigt ein neuer Web-Cache den Planstatus „Sendeplan derzeit nicht verfügbar“. [Cloudflare Pages](https://developers.cloudflare.com/pages/framework-guides/deploy-anything/) · [Datenvertrag und Prüfungen](VORSCHAU-PRUEFPROTOKOLL.md)

## Für den ursprünglichen Prototyp geprüfte Grundlagen

| Projekt | Technischer Befund und Entscheidung |
| --- | --- |
| [Rhenium](https://github.com/smolcars/rhenium/tree/a9798bb) | Brave/Chromium für TV mit Shields und TV-Zeiger. MPL 2.0 mit Upstream-Lizenzen. Komplette eigene Browser-Engine und großer Linux-Build mit Nix. |
| [WishyBrowser](https://github.com/wishissue/WishyBrowser/tree/5e7671a) | System-WebView, TV-Zeiger, Host-Filter und Dokumentstart-Skripte. GPL v3. Mehr Browser- und Compose-Oberfläche als für eine Einseiten-App nötig. |
| [AxTVBrowser](https://github.com/polite0803/AxTVBrowser/tree/4955fa2) | TV-Bro-Fork mit wahlweise System-WebView oder GeckoView, Werbefilter und Player. Modifizierte Binärdistributionen unterliegen der TV-Bro-Lizenz mit Vorgaben zu Branding und einem sichtbaren Herkunftshinweis. |
| [Orbit](https://github.com/egeeuzun/orbit/tree/af58989) | System-WebView mit Brave `adblock-rust` per JNI und uBlock-Filtern. Die README nennt MPL 2.0 für Orbit und den Motor. Die native Integration bringt ABI-spezifische Bibliotheken und eine zusätzliche Build-Toolchain mit. |
| [Luna Browser](https://github.com/newhalo/luna-browser/tree/3833506) | System-WebView, TV-Zeiger und Filterparser in Kotlin unter MIT. Übernommen sind der Filterparser, der Filterkern und das Prinzip der Zeigerereignisse. |
| [TV Akhi](https://github.com/halgurdh/tv-akhi/tree/fd58b13) | TV-Bro-Fork mit uBlock-kompatiblem Blocking. Der öffentliche Checkout benötigt für den Build ein privates Submodul mit dem Filterkern und weiteren Funktionen. |

