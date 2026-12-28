# Tiefenlicht

Ein sparsamer Android-Launcher in 3D-Holo-Optik. Reines Java, keine Bibliotheken, kein Internetzugriff, rund 320 KB.

<img src="bilder/home.png" width="230"> <img src="bilder/towers.png" width="230"> <img src="bilder/folder.png" width="230"> <img src="bilder/notizbuch.png" width="230"> <img src="bilder/esperanto.png" width="230">

## Bedienung

| Geste | Wirkung |
| --- | --- |
| Seitlich wischen | Ring drehen |
| App antippen | App öffnen |
| App halten | Menü |
| App halten und auf eine andere ziehen, oder im Menü „Neuer Ordner …“ | Ordner anlegen |
| Taste unten halten | Taste mit einer App oder Funktion belegen |
| App halten und zwischen zwei andere ziehen | Verschieben |
| Stadt oder anderes Motiv antippen | Türme für Lautstärken und Helligkeit, dazu WLAN, Taschenlampe, Bluetooth |
| Temperatur über der Stadt antippen | Wettervorhersage |
| Hochwischen | Alle Apps und Suche |
| Bei der Uhr nach unten ziehen | Benachrichtigungen |
| Freie Fläche halten | Einstellungen, dort auch der Stil (Hologramm, Notizbuch oder Esperanto), Farbe und Motiv der Mitte |

Der Turm in der Mitte der Stadt leuchtet bis zum Akkustand. Unter der Uhr stehen der nächste Termin und der nächste Wecker.

Im Stil „Notizbuch“ liegt statt der Stadt ein offenes Buch in einer Kette, und ein Apfel zeigt den Akku: Je leerer, desto mehr ist abgebissen.

Im Stil „Esperanto“ schwebt ein grüner Stern über einer Weltkarte und zeigt den Akku. Der Launcher spricht dann Esperanto; die Wörter stehen in `Say.java`.

Über der Stadt zeigt sich das Wetter aus [Breezy Weather](https://github.com/breezy-weather/breezy-weather) (ab 6.1). Tiefenlicht liest es von dieser App und geht selbst nicht ins Internet.

## Berechtigungen

* **Kalender lesen:** nur für den nächsten Termin, wird erst beim Antippen erfragt.
* **Systemeinstellungen ändern:** nur für die Helligkeit, ebenfalls erst beim Antippen.
* **Breezy Weather Daten lesen:** nur für das Wetter des ersten Ortes, ebenfalls erst beim Antippen.
* **Wecker stellen:** Uhr-Apps verlangen sie, damit sie die Weckerliste öffnen. Tiefenlicht stellt selbst keine Wecker.

## Bauen

`build.sh` braucht JDK 17+, `aapt2`, `zipalign`, `apksigner` und diese Variablen:

* `ANDROID_JAR`, `ANDROID_RES`: Framework-Klassen und -Ressourcen (`org.robolectric:android-all` 15 und 13 von Maven Central)
* `R8_JAR`: enthält D8
* `KEY`, `PASS`: Signaturschlüssel. **Er gehört nicht in dieses Repository.** Updates lassen sich nur mit demselben Schlüssel installieren.

Die Tests in `test/` laufen mit Robolectric. `werkzeug/apktest.sh` und `one.sh` prüfen dabei den Bytecode aus der fertigen APK statt des Quelltexts. Die Skripte erwarten ihre Hilfsdateien unter `~/tc`.

## Veröffentlichen

Eine neue Version kommt als Pull Request, der die signierte APK, `version.txt` und `notizen.md` in `veroeffentlichung/` austauscht. Nach dem Merge legt GitHub die Veröffentlichung selbst an, vorher werden Signatur und Versionsnummer geprüft.

## Schrift

[Jura](https://github.com/google/fonts/tree/main/ofl/jura), SIL Open Font License, siehe `assets/jura_OFL.txt`. Im Stil „Notizbuch“ [Pirata One](https://github.com/google/fonts/tree/main/ofl/pirataone) und [Reenie Beanie](https://github.com/google/fonts/tree/main/ofl/reeniebeanie), im Stil „Esperanto“ [Josefin Sans](https://github.com/google/fonts/tree/main/ofl/josefinsans), alle unverändert und unter derselben Lizenz.

Die Umrisse der Kontinente stammen vereinfacht aus [Natural Earth](https://www.naturalearthdata.com/) (gemeinfrei).
