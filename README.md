# Fugenlos

8×8-Block-Puzzle für Android in Kotlin, Jetpack Compose und Material 3 Expressive.
Komplett offline: keine Werbung, kein Tracking, keine Internet-Berechtigung.

## Module

- `core`: Spiellogik als reines Kotlin ohne Android. Das Feld ist ein 64-Bit-Long, die Farben liegen in drei parallelen Bit-Ebenen.
- `app`: Oberfläche, Animationen, Sound, Haptik und Speicherung.

## Regeln

- Drei Teile zur Auswahl, neue erst, wenn alle gelegt sind. Drehen geht nicht.
- Volle Reihen und Spalten verschwinden gleichzeitig.
- 1 Punkt pro gelegtem Feld, dazu 100 × Linien² × Combo.
- Die Combo steigt mit jeder Auflösung und endet mit dem dritten Zug ohne Auflösung.
- Alle 5.000 bis 8.000 Punkte wechselt das Farbschema.

## Bauen und testen

```
./gradlew :core:test
```
