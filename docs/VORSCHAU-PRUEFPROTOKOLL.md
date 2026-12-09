# Edels Gute App · Plattformübergreifende Vorschauen

Stand 7. Dezember 2026. Android 0.2.5-preview, macOS 1.0.4 und die ersten iOS- und Web-Hosts laufen in separaten Vorschau-Builds. Der Ausgangsstand `v0.2.3` ist weiterhin der Vergleichspunkt für Google TV. [Architekturplan](ARCHITEKTUR.md) · [P1-Prüfprotokoll](P1-PRUEFPROTOKOLL.md)

## Build und Funktion

| Prüfung | Beobachtung |
| --- | --- |
| Referenz 0.2.3 | APK, Git-Bundle und Commit-Datei stimmen mit den archivierten SHA-256-Werten überein. Das Bestandsmodul und seine Builddateien entsprechen dem Tag. |
| Android-Release | Signiertes, minifiziertes Testpaket mit separater Paket-ID, `minSdk 28`, beiden Launchern und nativen Bibliotheken für arm64, ARMv7, x86 und x86_64. Gradle-Unittests und Lint durchgelaufen. Lint meldet 0 Fehler, 23 Warnungen und einen Hinweis. |
| Google-TV-Emulator | Android 14. Live-Quelle lieferte fünf Sendungen. Planansicht, D-Pad und das erste ARD-Bild über Media3 bestätigt. |
| Android Mobile | Pixel-6-Emulator mit Android 14. Touch-Raster, Planansicht und Hoch-/Querformat mit einer Cache-Fixture geprüft. ARD lieferte ein natives Bild. System-Zurück führte zum Raster. Der unabhängige Live-Abruf war auf diesem Emulator instabil. |
| Fire TV | Amazon-Modell `AFTMA08C15`, Android 11/API 30, ARMv7, Amazon WebView 152. App-Start, D-Pad, echter Abruf von fünf Sendungen, Planansicht und erstes natives ARD-Bild bestätigt. Der veröffentlichte Fetz-2-WebView-Pfad öffnete sich und Zurück führte zur Startseite. |
| macOS | Apple-Silicon-DMG mit Mindestziel macOS 13 erzeugt. Der lokale Chromium-Reader lieferte sieben Tabellenzeilen und das Senderverzeichnis 21 Einträge. Das gebündelte AVPlayer-Fenster zeigte ein ARD-Videobild. Der Hilfsprozess endete beim Schließen. Der Ersatz des Chromium-Readers durch WKWebView scheiterte im Gegenversuch an ausbleibenden Planzeilen. |
| iOS / iPadOS | Xcode hat eine arm64-Simulator-App und einen arm64-Gerätebuild mit Swift-Host, Shared-Framework, Compose-Ressourcen und Einbettungsskripten gelinkt. Mindestziel iOS 16. Kein installierter Simulator-Runtime und kein verbundenes iPhone oder iPad. CryptPad, Audio und Wiedergabe sind dort als Laufzeitpfade offen. |
| Web / PWA | Smoketests in Chromium und Playwright-WebKit mit einem kontrollierten Snapshot. Cache-Aufbau, nativer HTML-Playerdialog mit Senderlink, Schließen, Beibehaltung der Daten bei einer unbekannten Snapshot-Version und Offline-Neuladen sind geprüft. Skiko und App-Wasm umfassen zusammen rund 10,6 MiB vor Transportkompression. Ein Kaltstart-Budget für schwächere Browser bleibt zu messen. |

Die 22 automatisierten Tests decken unter anderem Berliner Zeitregeln, Teamaliasse, Legacy-Cache, Abbruch, Wappenkatalog, Player-Routing und das versionierte Snapshot-Format ab. Die gemeinsame Oberfläche entfernt Zwischen- und Halbzeitstände nach Ablauf des Frischefensters auch dann, wenn der Datenabruf zwischenzeitlich fehlschlägt. Bestätigte Endstände bleiben erhalten. OpenLigaDB liefert weiterhin keine verlässliche laufende Spieluhr.

## Vergleichbare Release-Messungen

Der Chromecast war unter seiner bekannten ADB-Adresse nicht erreichbar. Eine erneute Freigabemessung auf diesem Gerät bleibt offen. Die frühere Chromecast-Reihe mit einem Release- und einem Debug-Build ist als historischer Befund dokumentiert. [Chromecast-Reihe](P1-CHROMECAST-LEISTUNG.md)

Auf dem Fire TV `AFTMA08C15` liefen je drei Messungen mit zwei minifizierten Release-Artefakten. Die Referenz 0.2.3 hatte nur für die parallele Installation eine eigene Paket-ID. Beide Builds verwendeten denselben ARD-HLS-Endpunkt, dasselbe Gerät und dieselbe Strecke mit 16 D-Pad-Schritten von Hasenfunk bis ARD.

| Median | Referenz 0.2.3 | KMP-Vorschau 0.2.5 |
| --- | ---: | ---: |
| Activity-Kaltstart | 0,94 s | 1,96 s |
| OK bis erstes ARD-Bild | 2,52 s | 2,20 s |
| UI-Frame-Zeit P95 im Senderstreifen | 26 ms | 27 ms |
| App-PSS auf der Startseite | 133 MiB | 88 MiB |
| App-PSS acht Sekunden nach dem ersten Bild | 190 MiB | 163 MiB |
| App-PSS zwei Sekunden nach Zurück | 181 MiB | 127 MiB |

Der Fokus kehrte in allen sechs Läufen zu ARD zurück. Der Prozesstest behielt die bestehenden App- und Betriebssystem-Caches bei. Die PSS umfasst den jeweiligen App-Prozess. Die Messstichprobe deckt weder mehrfache Quellenwechsel noch Gesamtspeicher, Netzlast oder Rebuffering ab. [Einzelmessungen](../dist/p1/fire-tv-release/messwerte.csv)

Gemessene APK-SHA-256: Referenz `c3132f4ad96ec3c99f972f598aba7145179f0cf18cdd177c24e1f732078f0678`, Vorschau `e2ad5c9dbc25b08b271bd35e6d167ea17ca0cef96c17d53f7ac67a5964349a68`. Die später paketierte Vorschau enthält zusätzlich die geprüfte Korrektur des gemeinsamen Bildladers.

## Web-Publikation

Cloudflare Pages kann das statische Buildverzeichnis direkt ausliefern. `schedule.json` liegt neben `index.html`. Eine lokale Vorschau kann dieselbe Datei aus einem freigegebenen Snapshot erhalten. Der Service Worker lädt die versionierten Builddateien beim ersten Onlinebesuch in den Offline-Cache. Der Sendeplan verwendet einen getrennten letzten gültigen Snapshot im lokalen Browser-Speicher.

Ein Snapshot der Version 1 trägt `version`, `savedAt`, `observedAt`, `rows`, `senders` und `sendersCheckedAt`. Optional kommt `seen` dazu: die Sendungen der letzten 28 Tage als `[id, Sender, Beginn]`, aus denen die Senderreihenfolge entsteht. Ältere Leser ignorieren das Feld. Zeitstempel sind Unix-Epoch-Millisekunden. `savedAt` ist der letzte erfolgreiche Abruf des Plans. `observedAt` ist der Zeitpunkt, zu dem die jeweiligen Zeilen erstmals beobachtet wurden. Der Wert verankert undatierte Tagesabschnitte. Jede Zeile enthält Uhrzeit oder Tagesmarker, Sender, Veranstaltung und Zusatzinfo in dieser Reihenfolge. Die Senderliste hat ihren eigenen Abrufzeitpunkt. Ein Stand ohne gültige Planzeilen kann ein aktualisiertes Senderverzeichnis liefern. Ein älterer Stand überschreibt keine neueren Nutzdaten.

Die PWA öffnet HLS im HTML-Player, falls der Browser das Format direkt unterstützt. Für andere Browser oder Player-Pfade stehen Links zum offiziellen Sender oder zur Originalseite zur Verfügung. Die App bettet den CryptPad-Reader aus Android und macOS nicht im Web ein. Für einen laufend aktualisierten Web-Sendeplan fehlt eine freigegebene Snapshot-Publikation. [Cloudflare Pages](https://developers.cloudflare.com/pages/framework-guides/deploy-anything/) · [Browser-Origin-Regeln](https://developer.mozilla.org/en-US/docs/Web/Security/Defenses/Same-origin_policy)

## Ausgelieferte lokale Vorschauen

| Artefakt | SHA-256 |
| --- | --- |
| [Android TV 0.2.3](../dist/Edels-Gute-App-0.2.3.apk) | `344f81c44ba245f82a0a6da5c6aa9dcb241e9af84300ae0a5e3c01596984646c` |
| [Android 0.2.8-preview](../dist/Edels-Gute-App-Vorschau-0.2.8.apk) | `2d10881f54c1aab226498c0d89484732fa09e250f92d2a3b420ae7637aab54f6` |
| [macOS 1.0.9](../dist/Edels-Gute-App-Mac-1.0.9.dmg) | `3dec1d17fb887771b47b9f41101934af255f8f68e1856c35750bfdcd7e017642` |
| [Web 0.2.0-preview](../dist/Edels-Gute-App-Web-Vorschau-0.2.0.zip) | `add0489fd0ca3f50bffadce19011d03015dbb5dda4f17984bd91be5493e77419` |

## Reproduzierbare Buildprüfungen

```sh
./gradlew -p preview :shared:jvmTest :androidApp:testDebugUnitTest :androidApp:lintDebug :androidApp:assembleRelease
./gradlew -p preview :desktopApp:packageDmg :webApp:wasmJsBrowserDistribution
xcodebuild -project preview/iosApp/EdelsSportPreview.xcodeproj -target EdelsSportPreview \
  -configuration Debug -sdk iphonesimulator ARCHS=arm64 ONLY_ACTIVE_ARCH=YES CODE_SIGNING_ALLOWED=NO build
xcodebuild -project preview/iosApp/EdelsSportPreview.xcodeproj -target EdelsSportPreview \
  -configuration Release -sdk iphoneos ARCHS=arm64 ONLY_ACTIVE_ARCH=YES CODE_SIGNING_ALLOWED=NO build
```

## Priorisierungsrunde 7. Dezember 2026 (macOS und Android TV)

Geprüft auf dem Google-TV-Emulator (Android 14), dem Fire TV `AFTMA08C15` und dem nativen Mac-Host. Debug-Builds, mehrere Sitzungen am selben Abend. Die Sender hinter den Embed-Seiten sind Dritt-Streams, deren Freigabe nicht belegt ist. Getestet wurde daher das Verhalten der App (Laden, Bedienung, Zurück, Freigabe), nicht die Dauerhaftigkeit der Quellen.

| Nr. | Befund | Behebung | Nachprüfung |
| --- | --- | --- | --- |
| 1 | Der Browserpfad hatte keinen Fehler- und Wiederholungsweg. Eine hängende Seite blieb für immer „Ready“ oder leer. | Neuer `BrowserPlayer` mit denselben Zuständen wie Media3, 25 s Zeitlimit, Fehlerabbildung und Button „Erneut versuchen“. Für Media3 zusätzlich 30 s Stau-Wächter. | ZDF (HTTP 403) zeigt Fehler, Wiederholen und Zurück funktionieren. Fokus kehrt auf die Kachel zurück. |
| 2 | Fire TV: Der erste Start eines Browserplayers dauerte rund 12 s, weil die Filterlisten erst beim Öffnen gebaut wurden. | Aufbau beim App-Start im Hintergrund. | Fire TV: Player erscheint 0,15 s nach der Auswahl, Seite bereit nach 1 s. |
| 3 | Der Browserplayer reagierte nicht auf die Mitteltaste. Wiedergabe ließ sich nicht starten oder pausieren. | Mitteltaste und Play/Pause lösen einen Tap in der Playermitte aus. Zurück verlässt erst den Seitenvollbild. | Fire TV: Wiedergabe wechselt zwischen Pause und Lauf. |
| 4 | Keine Zustände für leere Bereiche, Filter ohne Treffer, Ladevorgang und veralteten Plan. | Skeleton, Platzhalterzeilen, Leerzustand mit Aktion, Altersangabe im Hinweis. Hover, Pressed, Disabled ergänzt. | Emulator und Fire TV: „Gerade läuft keine Veranstaltung.“ erscheint, Fokus bleibt stabil. Jvm-Tests decken die Zustände ab. |
| 5 | macOS: Das Wiedergabefenster hatte weder Ladeanzeige noch Fehler-/Wiederholungsansicht, kein Esc, keine Kürzel und keinen Werbeblocker. | Neuer Swift-Host (siehe Architekturplan). | ARD startet im AVPlayer (Sendezeit-Sperrbild des Senders). Esc schließt das Fenster und beendet den Prozess. |
| 6 | macOS: Mit einem Plan vom Vortag zeigte die Startseite „Keine Veranstaltungen“ ohne Begründung. | Hinweis nennt das Datum des veröffentlichten Plans. | Kompiliert, Laufzeitprüfung steht aus. |

Offen: Das macOS-Fenster mit Browserplayer (Hasenfunk/Fetz) und die WebKit-Content-Rules wurden nur gebaut, nicht mit einem Stream abgespielt. Die Compose-Maus-/Tastaturabläufe der Mac-Übersicht (Hover, ⌘R, Esc im Sendeplan) sind nicht per UI-Test geprüft. Die DMG wurde nicht neu paketiert. Auf dem Entwicklungs-Mac meldete macOS während der Läufe Speicherknappheit (Emulator mit 14 GB), was die Messung der Mac-Startzeiten unzuverlässig macht. FigCraft ist noch nicht um die neuen Zustände ergänzt.

Nachtrag 7. Dezember, spät: (7) Der Browserpfad hatte einen Hardware-Layer, der auf dem Fire TV das Videobild verdecken kann. Er ist entfernt. (8) Der Mac-Player öffnet kein eigenes Fenster mehr, sondern legt sich randlos über den Inhaltsbereich des App-Fensters und folgt Verschieben und Größenänderung. Er startet mit eingeschaltetem Ton, die Overlays „Spieler wechseln“ und „Aktiv“ sind ausgeblendet (gleiches Skript auf Android). Mit Fetz 1 sichtbar bestätigt, der Ton wurde nicht gemessen. (9) Pläne ohne Datum, die spät abends nach ihrem letzten Termin zum ersten Mal gesehen werden, gelten für den Folgetag. Das behebt „Keine Veranstaltungen“ am Mac. (10) Auf dem Mac umbrechen die Kartenreihen und die Seite scrollt senkrecht, nicht sichtbar geprüft.

Nachtrag Wappen (7. Dezember 2026): Der Katalog umfasst zusätzlich 153 Vereine: 58 aus den Top-Ligen von Deutschland, England, Spanien und Italien, 21 aus der deutschen 3. Liga und 74 internationale Clubs (Europapokal und weitere Ligen) (Quelle und Rechtehinweis in `assets/licenses/KMP-WAPPEN-KATALOG.txt`). Ergänzt, aber noch nicht gebaut: Auf dem Entwicklungs-Mac fehlt ein JDK, daher liefen weder `:shared:jvmTest` noch ein Android-Build. Zu prüfen bleiben Lesbarkeit dunkler Wappen auf dem TV-Hintergrund und die Rechte für eine öffentliche Auslieferung.

## Design- und Live-Runde 8. Dezember 2026 (Google TV)

Grundlage: FigCraft-Frame 10070 und die DS-Seiten, Critique mit `/impeccable`, danach Abgleich mit dem echten Sendeplan (51 Sendungen, Di. bis Sa.) auf dem Google-TV-Emulator (Android 14, 1920 × 1080). Einzelheiten zum Design stehen im [FigCraft-Abgleich](FIGCRAFT-ABGLEICH.md).

| Nr. | Befund | Behebung | Nachprüfung |
| --- | --- | --- | --- |
| 1 | Schrift, Kachelkopf, Fokusbreiten, Radien, Wappen-Ersatz, Plaketten, Motive und Zustandskarten wichen von FigCraft ab. | Arimo eingebettet, Maße aus der Vorlage übernommen, fehlende Motive und Symbole aus FigCraft exportiert. | `compare_design` gegen Frame 10070: 9,3 % → 4,8 %, Rest ist Text-Kantenglättung. |
| 2 | Android zeigte keine Wettbewerbs- und Senderlogos, nur sieben Vereinswappen. | Android nutzt den gemeinsamen Katalog. Die kopierten 0.2.3-Grafiken entfallen aus dem Build. | Emulator: Champions-League-Plaketten, Sport1-Logo, Wappen von Bayern, Slavia Prag, Villarreal und Sabah sichtbar. |
| 3 | „Alle Sender“ folgte der Reihenfolge des Verzeichnisses (Hasenfunk zuerst), egal was gesendet wird. | Reihenfolge nach Häufigkeit im Plan der letzten 28 Tage, lokal gespeichert, Gleichstand nach Verzeichnis. | Emulator mit Live-Plan: Fetz 1, Fetz 3, Fetz 2, Sport 1, DDR 3, Hasenfunk … 34 Sendungen mit Sender gespeichert. |
| 4 | Sendeplan war nur lesbar. | Zeilen mit Player starten ihren Sender (OK/Klick). Zurück führt auf dieselbe Zeile, ein zweites Zurück zur Startseite. Zeilen ohne Sender tun nichts. | Emulator: 16:00 Fetz 2 öffnete den Originalplayer („Ready“ nach 1,7 s). Zurück landete auf der Zeile, OK auf „21:00 CL Konfi“ ohne Sender blieb ohne Wirkung. |
| 5 | Live-Plan: „Tennis Next Gen ATP“ landete im undesignten Chip „Sport“. | Tennis, Basketball und Radsport mit den DS-Symbolen. | Emulator: Chip „Tennis“ zeigt drei Sendungen. |
| 6 | Live-Verzeichnis „Sport 1“ bekam das Kürzel S1 statt des Logos. | Logos über denselben Namensschlüssel wie die Reihenfolge. | Emulator: Sport1-Logo sichtbar. |
| 7 | Rechts am Ende einer kurzen Chipreihe sprang der Fokus auf „Sendeplan“. | Reihen behalten Links/Rechts (FigCraft-Regel 2587). | Emulator: achtmal Rechts bleibt auf „Tennis“, Runter springt zur nächstgelegenen Kachel. |
| 8 | Lint brach mit drei RestrictedApi-Fehlern an `dispatchKeyEvent` ab (Esc/B/Backspace als Zurück). | Fehlalarm, gezielt an dieser Methode unterdrückt und begründet. | Lint: 0 Fehler. |
| 9 | `:desktopApp:designSnapshot` schrieb beide Bilder, beendete die JVM aber nicht (übrig gebliebene Hintergrund-Threads). Der Gesamtlauf wartete über sieben Stunden. | Ausdrückliches Prozessende nach dem letzten Bild, zusätzlich 5 Minuten Zeitlimit für den Task. | Snapshot läuft in 9 s durch. |
| 10 | Die leere Reihe „Gerade läuft keine Veranstaltung.“ hatte kein Design und war ein eigenmächtiger Kasten. | In FigCraft entworfen (Komponente „Leere Reihe“ 11515, Frame „Startseite TV · Nichts live“ 11519) und danach gebaut: gestrichelter Platzhalter bis zum rechten Sicherheitsrand, TV-Symbol, nicht fokussierbar. | `compare_design` gegen 11519: 3,6 %. Emulator mit Live-Plan um 10:03: Reihe erscheint, Fokus startet auf der ersten Kachel von „Demnächst“, Hoch springt über die leere Reihe zu den Chips. |
| 11 | Tennis, Basketball und Radsport hatten keine Kachelmotive. | Drei Motive generiert (Codex-Bildgenerierung, Stil der vorhandenen Motive, ohne Schrift und Logos), als 640 × 360 JPG eingebunden und in FigCraft als Beispielkacheln gesetzt. | Emulator, Chip „Tennis“ mit Live-Plan: drei Kacheln „Tennis Next Gen ATP“ zeigen das Motiv. Tests 45/45, Lint 0 Fehler, Web, iOS und Desktop kompilieren. |
| 12 | Der Sendeplan wurde auf dem Emulator stundenlang nicht aktualisiert. Ursache: Die Namensauflösung des Emulators hing, der Verzeichnisabruf (`HttpURLConnection`, deren Zeitlimits die Namensauflösung nicht abdecken) kehrte nie zurück. Damit blieb der Abruf als laufend markiert und es startete kein neuer Versuch. Ein von Chat oder Player abgebrochener Abruf wartete außerdem volle 5 Minuten. | Gemeinsame Regel `PlanRefresh`: Ein Versuch endet spätestens nach 60 s (Android über einen Wächter, macOS nach 90 s über eine Unterbrechung). Nach einem Fehlschlag folgen Wiederholungen nach 30 s, 1 min und 2 min, danach alle 5 min. Der Abruf läuft in eigenen Threads, damit ein hängender Aufruf weder Sportdaten noch den nächsten Versuch blockiert. Ein unterbrochener Abruf wird beim Zurückkehren sofort nachgeholt. Kommt das Netz nach Fehlschlägen zurück oder wird es wieder freigegeben, startet sofort ein Versuch. Die Logs nennen die Ursache und den nächsten Versuch. | Emulator ohne Namensauflösung: Zeitlimit nach genau 60 s, dann Versuche nach 30 s und 60 s. Die Kopfzeile zeigt „Gespeicherter Sendeplan · Stand 08.12., 02:25 · Aktualisierung fehlgeschlagen“, die App bleibt bedienbar. Chat während des Abrufs geöffnet: Abruf abgebrochen, nach dem Schließen neuer Versuch nach 4 s. Emulator mit Namensauflösung: 51 Sendungen nach 5,1 s, „Aktualisiert gerade eben“. Tests 52/52, Lint 0 Fehler, Web, iOS und Desktop kompilieren. |
| 13 | Die Vorschau trug noch „Edels Sport“ als Namen, ein gelbes „E“ als Android-Symbol und auf dem Mac das Java-Standardsymbol; iOS hatte kein Symbol. Paket-IDs, Git-Autor und lokale Pfade verwiesen auf eine Person. | Produktname „Edels Gute App“ in App-Listen, Kopfzeile, Fenster, Web-Manifest und FigCraft (39 Kopfzeilen, Komponente „Marke“). Edelweiß-Symbol aus dem Vektor `edels_mark.xml`: Android-Launcher, TV-Banner 320 × 180 (Arimo Bold), macOS-`.icns` im Apple-Raster, iOS-AppIcon 1024 px. Paket-IDs `app.edelssport…`, neutraler Git-Autor, keine lokalen Pfade in Doku und Web-Bundle (Webpack-Plugin und Build-Prüfung). | Builds in `dist/` neu erzeugt und vollständig durchsucht (auch Inhalte von APK, JAR und Mac-App): keine Treffer außer Werbefilterregeln Dritter. Mac-App heißt „Edels Gute App“ mit eigenem Symbol. Tests 52/52, Lint 0 Fehler. |
| 14 | Der gelbe Fokusrahmen (#FFDB58) passte nicht zur Edels Stube. | Fokus #1F9DE4: die Akzentfarbe der Website edels-stube.eu (Links beim Überfahren) und zugleich das mittlere Blau im Logo-Schriftzug. Geändert in FigCraft (Variable `color/focus`, Modus B, samt Farbwert und Fokusregel im Designsystem), Tokens exportiert, `DesignTokens.kt` neu erzeugt; Links im Web-Player-Dialog folgen. Kontrast 6,6 : 1 auf #090909, 5,9 : 1 auf Kacheln. | Emulator: Kachel, Sender und aktiver Chip zeigen den blauen Rahmen; FigCraft-Startseite und Fokus-Seite ebenso. |

Automatisierte Tests: 48 gemeinsame JVM-Tests (neu: Senderreihenfolge, `seen` im Snapshot, Planzeile → Sendung, Kürzel, neue Sportarten, Wiederholungsregel des Planabrufs) und 4 Android-Unittests.

Nicht geprüft: Fire TV und Chromecast mit diesem Stand, macOS- und Web-Host nur kompiliert (dort startet ein Sendeplan-Eintrag den Sender über dasselbe Routing wie eine Kachel). Während des Laufs legte sich der Einrichtungsdialog des Emulators über die App. Er wurde ohne Konto geschlossen, der dabei abgebrochene Planabruf lief danach normal durch. Der Sofortversuch bei zurückkehrendem Netz ist nur kompiliert: Das Emulator-Abbild trennt sein Ethernet weder im Flugmodus noch ohne Root-Zugriff.


## Web-Wiedergabe auf Cloudflare Pages

Am 8. Dezember 2026 lieferte die [Wiedergabe-Vorschau](https://51a4fe16.edels-gute-app-schedule-preview.pages.dev/) den echten Sendeplan mit 57 Zeilen und 21 Sendern. In Chrome und Playwright-WebKit dekodierte der integrierte Player über HLS.js bei ARD und ZDF Livebilder in 640 × 360. Auch die Auswahl eines ARD-Eintrags im Live-Sendeplan startete das Video im Player. Die Tests verzeichneten keine Pop-ups oder Wechsel der App-Adresse. Der eingebettete Chat war beim Wiedergabestart geschlossen.

Ein lokaler Chrome-Test simulierte HTTP 403 für das ARD-Manifest. Die App zeigte einen Fehler im Player, startete nach „Erneut versuchen“ den echten Stream und gab beim Zurückgehen die Videoquelle frei. Für Fetz 2 zeigte die App den Hinweis zur fehlenden Web-Quelle. Dabei wurde weder ein Drittanbieter-Player geladen noch ein Fenster geöffnet.

Für die veröffentlichten Drittanbieter-Player ist noch kein gleichwertiger Web-Wiedergabeweg mit kontrollierbarer Werbung und Navigation belegt. Eine Browserseite kann die fremden Frames und deren Unteranfragen nicht wie die native WebView filtern. Die Produktionsadresse `edelsguteapp.pages.dev` ist reserviert. Ausgeliefert wurde nur der separate Wiedergabe-Testbranch.

### Filter für eingebettete Player

Ein isolierter Chromium-Test bestätigte den Ansatz mit einer Manifest-V3-Erweiterung. Zwei `declarativeNetRequest`-Sitzungsregeln, beschränkt auf den App-Tab, blockierten ein simuliertes Werbeskript und einen simulierten Tracker aus einem Iframe anderer Herkunft. Das Video im selben Iframe dekodierte Bilder. Die Iframe-Sandbox blockierte Popup und Navigation des App-Tabs. Im zweiten, ungefilterten Tab kamen die beiden Anfragen am Testserver an. Die Test-Erweiterung lief in einem temporären Browserprofil.

Für eine Umsetzung kann eine Erweiterung beim Öffnen eines App-Players die passenden EasyList-, EasyPrivacy- und lokalen Netzwerkregeln für den App-Tab aktivieren. Anbieterbezogene Styles können bei erteilter Berechtigung Elemente im jeweiligen Player-Frame ausblenden. Jede veröffentlichte Einbettung braucht einen Test des Video-Starts, der tatsächlich blockierten Anfragen und der erforderlichen Anfragen. Bei Werbung als Teil des Videos ist eine werbefreie Quelle die Voraussetzung. Als installierbare Lösung mit vorinstalliertem Filter kommt der vorhandene native WebView-Ansatz infrage.

Eine ergänzende Live-Stichprobe verwendete je einen veröffentlichten Player von ep10, ssh101, movie-paradise, finalspot und Popler. Popler dekodierte im Sandbox-Iframe Bilder. Für die anderen vier Player wurde im kurzen Testfenster kein Videobild nachgewiesen. Keiner der fünf Versuche öffnete ein Popup oder navigierte im App-Tab. In dieser Stichprobe wurde keine Anfrage von den sieben aktiven Werbe- und Tracking-Domainregeln getroffen. Der Blockiernachweis stammt daher aus dem kontrollierten Test, die Popler-Wiedergabe aus der Live-Stichprobe.

### Fetz-Abnahme mit der Erweiterung

Die [Wiedergabe-Vorschau](https://playback-test.edels-gute-app-schedule-preview.pages.dev/) bestätigte Fetz 1, Fetz 2 und Fetz 3 in Chrome for Testing 149 mit der entpackten Erweiterung. Die von Edels Stube veröffentlichten Movie-Paradise-Seiten luden den eigentlichen Player in einem verschachtelten Frame. Alle drei Sender dekodierten Livebilder in 854 × 480. Über zwölf Sekunden stieg die Zahl dekodierter Bilder je Sender um rund 360. Die Tests verzeichneten keine neuen Fenster oder Navigation des App-Tabs.

Die Erweiterung blockierte bei jedem der drei Sender Anfragen an acht Hostnamen. Darunter waren CDN4Ads, Histats und Adsco. Ein kontrollierter Test prüfte zusätzlich die lokale TV-Regel gegen den Pop-under-Host. In Chrome ohne Erweiterung blieb der Fremdplayer geschlossen und die App fragte das Playerverzeichnis nicht ab.

Weitere Stichproben blieben offen. Hasenfunk und Edel meldeten einen geschützten Kanal. Hasenfunk 2 verlangte eine Altersbestätigung. Bei Edels Movies blockierte die Vorschau den zusätzlichen Einbettungshost. Diese Sender sind von der Produktionsfreigabe ausgenommen. Die Produktionsliste erlaubt nur die drei bestätigten Fetz-Sender mit dem getesteten Einstiegshost.

### Medienherkunft von Fetz 2 und Fetz 3

Am 8. Dezember 2026 wurde die aktive Wiedergabe beider Sender in der veröffentlichten Web-App mit dem Playerfilter beobachtet. Die öffentliche Edels-Stube-Verlinkung führt über `movie-paradise.tv` zum eingebetteten Player auf `ep10.top`. In beiden Läufen beantwortete `bat.ssi.lat` HLS-Playlist- und Mediensegmentanfragen mit HTTP 200. Die beobachteten Medienantworten setzten `Access-Control-Allow-Origin: https://ep10.top`. Die Diagnose speicherte nur Hosts, Medientypen, Status und CORS-Header, keine Stream-URLs oder Parameter.

In einem normalen Iframe gehen die Unteranfragen vom Browser unmittelbar an den Anbieter. Ein Pages Worker sitzt dabei nicht im Anfragepfad. Browser Run kann Anfragen in seinem eigenen Browser filtern. Für ein öffentliches Web-Angebot mit einer sauberen Playeroberfläche wird weiterhin ein vom Anbieter freigegebener Feed für die App-Domain, ein freigegebener sauberer Embed oder ein autorisierter Server-Feed zur Weiterverteilung benötigt. Für Fetz 2 und 3 wurde in diesem Schritt kein Relay eingerichtet.

### Alternative zur Erweiterung im eigenen Netzwerk

Ein lokaler Chromium-Test simulierte DNS-Sperren für die acht beim Fetz-Test beobachteten Werbe- und Trackinghosts. Beide veröffentlichten Player liefen in einem `credentialless`-Sandbox-Iframe ohne Erweiterung. Fetz 2 dekodierte 330 und Fetz 3 dekodierte 333 Bilder. Alle acht bekannten Hosts wurden in beiden Läufen blockiert. App-Adresse und Fensterzahl blieben unverändert. Der Test änderte weder Router- noch Produktionskonfiguration.

Ein eingebauter Browserschutz allein erreichte dieses Ergebnis im Test nicht. Brave lud in beiden isolierten Testprofilen auch im Modus „Aggressiv“ Anfragen an bekannte Werbe- oder Trackinghosts. Ein erzwungenes Iframe-CSP verhinderte in Chrome die Einbettung beider Player, da der Anbieter dieser Richtlinie nicht zustimmte.

### Serverseitiger Filtertest mit Cloudflare Browser Run

Am 8. Dezember 2026 öffnete ein lokaler Wrangler-Entwicklungsworker mit einer Remote-Browser-Bindung beide veröffentlichten Fetz-Player in Cloudflares Chromium. Der Browser blockierte per Anfrageinterzeption acht Hosts bei Fetz 2 und sieben bei Fetz 3. Fetz 2 dekodierte 93 Bilder, Fetz 3 dekodierte 106 Bilder, jeweils mit einer Videobreite von 854 Pixeln. Der App-Tab blieb in beiden Fällen auf seiner ursprünglichen Adresse.

Der Probe-Worker gab nur Messdaten zurück. Es wurden kein Audio oder Video an Besucher ausgespielt und keine Produktionsressourcen bereitgestellt. Die Messung belegt die Filterung im Cloud-Browser. Ein separater, autorisierter Auslieferungsweg wäre erforderlich, um dessen Wiedergabe in der öffentlichen Web-App zu zeigen.

### Direkte Einbettung ohne Browser-Erweiterung

Der Testbuild vom 8. Dezember 2026 entfernt die Erweiterungsprüfung. Ein Sandbox-Iframe lädt den veröffentlichten Originalplayer im Playerbereich. Chromium isoliert mit `credentialless` den Speicher des Fremdplayers. Die Sandbox verhindert Pop-ups und Navigation des App-Tabs.

Auf der Wiedergabe-Vorschau lief Fetz 2 ohne Erweiterung in Desktop-Chromium. Fetz 3 lief ohne Erweiterung in Desktop-Chromium sowie nach Auswahl im Sendeplan bei Smartphone-Viewport und Touch-Emulation. Im WebKit-Test meldete der Anbieter bei beiden Sendern „Canal protegido“. Die Einbettung setzt weiterhin die Kompatibilität der Anbieterplayer voraus. Separate Anzeigen und Trackinganfragen kann der Originalplayer weiterhin laden.
