# Senden an Apple TV und Chromecast

Stand 8. Dezember 2026. Welche Sendungen sich per AirPlay (Apple TV) oder Google Cast (Chromecast, Google TV) vom Telefon, Tablet, Mac oder Browser auf den Fernseher schicken lassen, was dafür gebaut ist und was offen bleibt. [Architekturplan](ARCHITEKTUR.md) · [Vorschau-Prüfprotokoll](VORSCHAU-PRUEFPROTOKOLL.md)

## Kurzfassung

- Senden lässt sich nur ein direkter HLS-Stream, also heute **ARD (Das Erste)** und **ZDF**. AirPlay und Cast übergeben dem Empfänger nur die Stream-Adresse, und der Fernseher lädt den Stream dann selbst.
- Die **Originalplayer der Edels Stube** (alle übrigen Sender) lassen sich nicht senden. Keine der fünf Player-Seiten nennt eine Stream-Adresse, und `ep10.top` verschlüsselt sie absichtlich. Das ist nicht umgangen worden.
- Für die Originalplayer bleibt die Bildschirmsynchronisierung des Systems: Synchronisieren im Kontrollzentrum auf iPhone und iPad, Bildschirm synchronisieren oder erweitern auf dem Mac, „Bildschirm übertragen“ unter Android und „Tab streamen“ in Chrome. Die App braucht dafür nichts.
- Der Sende-Knopf erscheint auf der Wiedergabe-Seite nur bei ARD und ZDF. Bei Cast kommt hinzu, dass ein Empfänger im Netz erreichbar ist.

## Was geht wohin

| Route | Sender | iPhone / iPad | Mac | Web · Safari | Android-Telefon / -Tablet | Web · Chrome |
| --- | --- | --- | --- | --- | --- | --- |
| Direkter HLS-Stream (`PlaybackRoute.NativeHls`) | ARD, ZDF | AirPlay, Knopf | AirPlay, Knopf | AirPlay, Knopf | Cast, Knopf | Cast, Knopf |
| Originalplayer (`PublishedPlayer`, `Browser`) | alle übrigen | kein Knopf | kein Knopf | kein Knopf | kein Knopf | kein Knopf |

- **Android TV, Google TV, Fire TV:** Diese Geräte sind selbst der Bildschirm und bekommen keinen Sende-Knopf. Der Chromecast mit Google TV führt die App direkt aus.
- **Android an Apple TV:** Android hat kein AirPlay. Siehe den Abschnitt „Android an Apple TV“ unten.
- **Apple an Chromecast:** Das wäre auf iPhone und iPad mit Googles Cast-SDK für iOS möglich, ist aber nicht gebaut. Für macOS gibt es kein Cast-SDK. Im Mac-Browser geht Chrome.

## Prüfung der Streams

Messung vom 8. Dezember 2026 von einem Rechner außerhalb Deutschlands.

- **ZDF** (`zdf-hls-15.akamaized.net`): Master-Playlist, Varianten-Playlist und `.ts`-Segmente antworten mit `Access-Control-Allow-Origin: https://www.gstatic.com`. Das ist der Ursprung von Googles Default Media Receiver. Der Stream kommt ohne Token und ohne Referer-Prüfung aus. Die Segmente sind MPEG-TS.
- **ARD** (`daserste-live.ard-mcdn.de`): Die Adresse `…/de/master.m3u8` leitet außerhalb Deutschlands auf `…/int/…` um. Dort antwortet der Server von hier aus mit „Access denied for this country“. Die Playlist sendet `Access-Control-Allow-Origin: *`, die Segmente sind MPEG-TS, und es gibt keinen Token. Die Geosperre richtet sich nach der Adresse des Empfängers. Daheim in Deutschland ist das dieselbe wie die des Telefons.
- **AirPlay** braucht keine CORS-Kopfzeilen, denn das Apple TV lädt den Stream wie ein eigener Player.

## Warum die Originalplayer nicht gesendet werden

| Player-Host | Sender auf der Sportseite | Befund |
| --- | --- | --- |
| `ep10.top` | Hasenfunk 3, DDR 3, Edel, die ARD- und ZDF-Spiegel | hls.js 1.5.17. Die Stream-Adresse steht XOR-verschlüsselt in der Seite, und der Seitencode schreibt dazu sinngemäß, die echte Adresse werde nie offengelegt. Ohne Browser-Kennung antwortet der Host mit 406. |
| `movie-paradise.tv` | Fetz 1–3, Fetz Mix, Sport 1, SportNews | bettet `ep10.top` als Frame ein |
| `new.finalspot.top` | Hasenfunk, DDR 2, Edel 2 | keine Adresse in der Seite, verschleiertes Skript |
| `ssh101.com` | Hasenfunk 2 | Flowplayer mit „securelive“, keine Adresse in der Seite |
| `www.popler.tv` | Edels Movies, Edels Mix, FrankyStream | leitet auf den eigenen Player `player.popler.tv` um |

Um einen dieser Sender zu schicken, müsste die App die Adresse entschlüsseln oder die Netzwerkanfragen im WebView mitschneiden. Der Fernseher müsste dann dieselben Kopfzeilen (Browser-Kennung, Referer) senden, und das kann der Default Media Receiver nicht. Nötig wären eine eigene Empfänger-App oder ein Proxy, der fremde Streams weiterreicht. Das Erste hebelt einen absichtlichen Schutz der Betreiber aus, das Zweite verteilt deren Streams über eigene Infrastruktur. Beides ist bewusst nicht gebaut.

Auch WebKits eigenes AirPlay für das Video im Originalplayer greift nicht. hls.js ab 1.5 spielt in Safari 17 und iOS 17.1 über `ManagedMediaSource` und setzt dabei `disableRemotePlayback`. Dieser Befund stammt aus dem Quelltext von hls.js und ist nicht auf einem Gerät geprüft.

## Umsetzung

**Gemeinsam.** `PlatformPlaybackPage` hat einen optionalen Platz `send`. Ist er null, zeigt die Seite keinen Knopf. `SendButton` zeichnet das AirPlay- oder das Cast-Symbol auf der Fläche des Ausblenden-Knopfs: 38 dp, Ecken 11, Chip-Füllung und -Linie. Solange auf dem Empfänger gespielt wird, ist das Symbol blau. Der Knopf steht rechts neben der Sendungsinfo, quer gehalten (Telefon) mit 36 dp in der Zeile über dem Bild. Für Hosts, deren eigener Picker das Symbol darüberlegt, gibt es `SendPlate`. **FigCraft hat noch keinen Sende-Knopf.** Die Maße stammen vom Knopf „Ausblenden“, und der Entwurf sollte nachgezogen werden.

**Android-Telefon und -Tablet** (`preview/androidApp/.../cast/CastSender.kt`)
- Bibliotheken: `play-services-cast-framework` 22.3.1, `mediarouter` 1.8.1 und `appcompat` 1.7.1 (für die Gerätedialoge).
- Empfänger ist der Default Media Receiver: Live-HLS mit MPEG-TS-Segmenten. Der Options-Provider ist im Manifest eingetragen und für R8 in `proguard-rules.pro` gehalten.
- Der Knopf erscheint nur, wenn ein Empfänger erreichbar ist (Googles Richtlinie). Er öffnet die Geräteauswahl, verbunden die Lautstärke und „Streaming beenden“.
- Beim Senden gibt das Telefon seinen Player frei und zeigt „Läuft auf ‹Gerät›“. Lehnt der Empfänger den Stream ab, steht dort „Hier abspielen“.
- Mit gesperrtem Bildschirm läuft das Senden weiter, die Seite bleibt offen. Wer die Wiedergabe-Seite verlässt, beendet das Senden, wie auf allen Plattformen.
- Wechselt man unter „Läuft gerade“ zu ARD oder ZDF, geht der Stream weiter an den Fernseher. Bei einem Originalplayer endet das Senden.
- Ohne Google-Play-Dienste (Fire TV, Huawei, Emulatoren ohne Google-APIs) erscheint kein Knopf.

**iPhone und iPad** (`IosPreview.kt`, `iosApp/AppDelegate.swift`, `iosApp/Info.plist`)
- Der Knopf ist der System-Picker `AVRoutePickerView` mit eigener Fläche und bevorzugt Videogeräte. Er ist wie in Apples Apps immer sichtbar.
- Der `AVPlayer` erlaubt externe Wiedergabe und gibt das Bild bei gespiegeltem Bildschirm ganzseitig an den Fernseher.
- `UIBackgroundModes` hat den Eintrag `audio`, damit AirPlay bei gesperrtem iPhone weiterläuft. Das Pausieren beim Verlassen der App überspringt aktives AirPlay.
- Damit der Hintergrundmodus den Originalplayer nicht weiter tönen lässt, pausiert die App dessen Medien beim Wechsel in den Hintergrund. Das entspricht dem Verhalten vorher.

**Mac** (`desktopApp/.../AirPlaySlot.kt`, `AppleHost.kt`, `src/main/swift/main.swift`)
- Compose zeichnet die Fläche. Der native Player-Host legt `AVRoutePickerView` mit seinem `player` in einem rahmenlosen Kindfenster genau darüber. Nur der Prozess, der den Stream spielt, kann ihn an ein Apple TV geben.
- Das Protokoll hat dafür das Feld `picker: [x, y, Breite, Höhe]` in Anfrage und Aktualisierung. Ein leeres Feld nimmt den Knopf weg.

**Web** (`webApp/.../platform.js`, `web/Main.kt`)
- **Safari** spielt HLS jetzt selbst statt über hls.js, denn nur dann ist AirPlay möglich. Der Knopf erscheint, sobald Safari mit `webkitplaybacktargetavailabilitychanged` ein Gerät meldet. Er ruft `webkitShowPlaybackTargetPicker()` auf.
- **Chrome** lädt Googles Cast-Sender `cast_sender.js` von `www.gstatic.com`, aber nur in Chrome und erst, wenn ARD oder ZDF geöffnet wird. Das ist eine Anfrage an Google.
- Während Chrome sendet, steht „Läuft auf ‹Gerät›“ über dem Bild, und das eigene Video lädt nichts nach. Verlassen beendet das Senden. Ein Wechsel unter „Läuft gerade“ zu ARD oder ZDF sendet weiter.

## Android an Apple TV

Android hat kein AirPlay, und Apple bietet kein Sende-SDK für fremde Plattformen. Möglich wären nur inoffizielle Nachbauten des AirPlay-Protokolls. Beispiele sind die Open-Source-Bibliothek pyatv (Python, steuert Apple TVs und kann eine URL per AirPlay abspielen) oder kommerzielle Android-Apps wie AllCast, die auch an Apple TVs senden.

Risikobewertung:
- Das Protokoll ist nicht offengelegt. Neuere tvOS-Versionen verlangen eine Kopplung mit PIN und die Authentifizierung von AirPlay 2. Ein tvOS-Update kann den Nachbau jederzeit brechen.
- Es gibt keine Lizenz von Apple (MFi), der Wartungsaufwand ist dauerhaft, und Zusagen zur Stabilität fehlen.
- Gewonnen wäre wenig: Senden ließen sich ohnehin nur ARD und ZDF, und wer ein Apple TV hat, hat meist auch ein iPhone oder einen Mac.

**Nicht eingebaut.** Das bräuchte eine ausdrückliche Entscheidung. Empfehlung: Android sendet per Cast, Apple-Geräte per AirPlay.

## Builds

Stand 8. Dezember 2026, alle Aufrufe als `./gradlew -p preview …` vom Repo-Wurzelverzeichnis aus. Ohne Fehler laufen durch:

- `:androidApp:assembleRelease` (mit R8). Im APK stecken `CastOptionsProvider` in `classes.dex` und der Manifest-Eintrag `OPTIONS_PROVIDER_CLASS_NAME`. Die Keep-Regel steht in `preview/androidApp/proguard-rules.pro`.
- `:desktopApp:buildAppleHost` (Swift-Hilfsprozess mit `AVRoutePickerView`) und `:desktopApp:compileKotlin`
- `:webApp:wasmJsBrowserDistribution`. `platform.js` besteht zusätzlich `node --check`.
- `:shared:linkReleaseFrameworkIosArm64`

Die iOS-App selbst ist nicht gebaut, weil hier keine iOS-Laufzeit installiert ist. `AppDelegate.swift` und `AppleWeb.swift` bestehen `swiftc -typecheck` gegen das iPhone-SDK und das frisch gelinkte Framework.

## Nicht auf Hardware geprüft

Hier gab es weder ein Apple TV noch einen Chromecast, und kein Gerät oder Emulator hat die neuen Pfade ausgeführt. Ungeprüft sind deshalb:

- ob ARD und ZDF auf dem Apple TV und dem Chromecast tatsächlich ein Bild zeigen, einschließlich der Geosperre der ARD im Heimnetz
- die Cast-Dialoge von MediaRouter im AppCompat-Thema über der Material-Activity, die Cast-Mitteilung und das Weitersenden bei gesperrtem Telefon
- auf dem iPhone, ob `AVRoutePickerView` auf seiner eigenen Fläche sauber über der Compose-Seite liegt, und AirPlay bei gesperrtem Gerät
- auf dem Mac, ob der erste Klick in das Kindfenster des Hilfsprozesses den Picker öffnet oder nur den Prozess aktiviert, und ob das Fenster beim Verschieben und Verkleinern des App-Fensters mitläuft
- in Safari, ob die native HLS-Wiedergabe genauso stabil läuft wie vorher hls.js, und die Gerätemeldung
- in Chrome, ob der Cast-Sender mit der Content-Security-Policy der Seite lädt, und der Wechsel zwischen Sendungen während des Sendens
