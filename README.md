# Blocktide

8×8-Block-Puzzle für Android in Kotlin, Jetpack Compose und Material 3 Expressive.
Komplett offline: keine Werbung, kein Tracking, keine Internet-Berechtigung.

## Module

- `core`: Spiellogik als reines Kotlin ohne Android. Das Feld ist ein 64-Bit-Long, die Farben liegen in drei parallelen Bit-Ebenen.
- `app`: Oberfläche, Animationen, Sound, Haptik und Speicherung.

## Regeln

- Drei Teile zur Auswahl, neue erst, wenn alle gelegt sind. Drehen geht nicht.
- Formen: Linien, Quadrate, Rechtecke, L, J, T, S, Z, Ecken und Diagonalen mit zwei oder drei Feldern.
- Volle Reihen und Spalten verschwinden gleichzeitig.
- 1 Punkt pro gelegtem Feld. 1 bis 6 Linien auf einmal geben 10, 20, 60, 120, 200 oder 300 Punkte, mal Combo.
- Ein komplett leeres Feld gibt ab dem sechsten Set 300 Bonuspunkte.
- Die Combo steigt mit jeder Auflösung und endet mit dem dritten Zug ohne Auflösung.
- Ein Teil springt beim Antippen über den Finger und folgt ihm dann genau. Es zählen die Felder direkt unter dem Teil; ist dort besetzt, gilt die letzte gültige Position noch rund eine Zelle weiter.
- Schlaue Teile (abschaltbar): Jedes Set ist garantiert legbar und folgt einem Rhythmus: aufbauen, großer Abräumer, aufbauen, Herausforderung. Bei vollem Feld kommt öfter Hilfe, im Laufe des Spiels kommen mehr Herausforderungen und ab 2.000 Punkten kaum noch Mini-Teile. Der Highscore spielt dabei keine Rolle.
- Alle 5.000 bis 8.000 Punkte wechselt das Farbschema.

## Bauen und testen

Voraussetzungen: JDK 17 oder neuer und das Android SDK mit Plattform 37.2.

```
./gradlew :core:test                 # Spiellogik und Simulation von 1.000 Spielen
./gradlew :app:testDebugUnitTest     # Animationen, Farben, Layouts und Gesten
./gradlew :app:lintDebug
./gradlew :app:assembleDebug         # Debug-APK
./gradlew :app:assemblePreview       # optimiert wie Release, mit Debug-Schlüssel: für Tests der Bildrate
```

`-Pscreenshots=<Ordner>` speichert bei den App-Tests Bilder aller Bildschirme und Farbschemata.

Für einen signierten Release-Build `keystore.properties` mit `storeFile`, `storePassword`, `keyAlias` und
`keyPassword` anlegen und `./gradlew :app:bundleRelease` ausführen. Die Datei ist von Git ausgeschlossen.

## Umbenennen

Der App-Name steht nur in `app/src/main/res/values/strings.xml` (`app_name`), die ID in `app/build.gradle.kts`
(`applicationId`). Nach der ersten Veröffentlichung darf sich die ID nicht mehr ändern.

## Sounds

`python3 tools/synth_sounds.py` erzeugt alle Sounds neu (braucht numpy, scipy und ffmpeg).

## Fremde Bestandteile

- Schrift: Google Sans Flex, SIL Open Font License (Text in `app/src/main/assets/licenses`), auf lateinische Zeichen reduziert.
- Symbole: Material Symbols, Apache License 2.0.
