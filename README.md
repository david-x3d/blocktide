# Blocktide

An 8×8 block puzzle for Android, built with Kotlin, Jetpack Compose and Material 3 Expressive.
Completely offline: no ads, no tracking, no internet permission.

<p>
  <img src="docs/home.png" width="23%" alt="Home screen with highscore and continue button">
  <img src="docs/preview.png" width="23%" alt="A row lights up before the piece is dropped">
  <img src="docs/combo.png" width="23%" alt="Blocks fly away during a combo">
  <img src="docs/palettes.png" width="23%" alt="The color palette changes in a wave">
</p>

## Features

- Drag and drop with a live preview; lines that are about to clear light up first
- 24 color palettes that change as you score, plus Dynamic Color, light, dark and AMOLED black
- Five block styles: 3D, flat, glass, pixel and round
- Pieces that currently fit nowhere turn grey
- Undo for the last move, once per game, even if that move ended it
- Zen mode: a separate, endless game that makes room instead of ending
- Twelve achievements, each with its own badge
- Statistics with a chart of your latest scores
- Blocks that fly off one by one with particles, and support for the system's reduced motion setting
- Synthesized sounds and matching haptics
- Running games, highscore, statistics, achievements and settings are saved on the device
- English and German; the app follows the device language and falls back to English

Requires Android 8.0 (API 26) or newer.

## Rules

- You get three pieces at a time, and new ones once all three are placed. Pieces cannot be rotated.
- Shapes: lines, squares, rectangles, L, J, T, S, Z, corners, and diagonals of two or three cells.
- Full rows and columns clear at the same time.
- Each placed cell is worth 1 point. Clearing lines adds 100 × lines² × combo.
- The combo goes up with every clear and ends on the third move in a row without one.
- The game is over when none of the remaining pieces fits.
- The color palette changes every 5,000 to 8,000 points.

### Undo

Each game lets you take back one move. Board, pieces, score, combo, colors and, if that move raised it,
the highscore return to what they were. Achievements stay unlocked.

### Zen mode

When nothing fits any more, zen mode clears at least three neighboring rows or columns, enough for each
remaining piece, and the game goes on. Clearing space earns no points and keeps the combo. The zen game is
saved next to the normal one, so you can switch between them. It counts for neither the highscore nor the
statistics, and only for its own achievement.

### Statistics

Every finished normal game counts, including one you give up for a new game. The chart shows the last 50 scores.

### Smart pieces

With this setting on, every set of three can be placed in at least one order. Sets follow a rhythm:
build up, big clear, build up, challenge. Help comes more often on a crowded board, and challenges
become more frequent as the game goes on. The highscore has no influence on the pieces you get.
With the setting off, pieces are purely random.

## Project structure

- `core`: the game logic in pure Kotlin, without Android. The board is a single 64-bit `Long`.
- `app`: UI, animations, sound, haptics and storage.
- `tools/synth_sounds.py`: generates all sounds (needs numpy, scipy and ffmpeg).

## Build and test

You need JDK 17 or newer and the Android SDK with platform 37.2.

```
./gradlew :core:test                 # game logic, including 1,000 simulated games with smart pieces
./gradlew :app:testDebugUnitTest     # animations, colors, layouts, gestures and languages
./gradlew :app:lintDebug
./gradlew :app:assembleDebug         # debug APK
./gradlew :app:assemblePreview       # optimized like a release, signed with the debug key
```

Add `-Pscreenshots=<dir>` to the app tests to save images of all screens and palettes.

For a signed release, create `keystore.properties` with `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`, then run `./gradlew :app:bundleRelease`. Git ignores that file.

## Third-party assets

- Font: Google Sans Flex, SIL Open Font License, reduced to Latin characters. The license text is in
  [`app/src/main/assets/licenses`](app/src/main/assets/licenses).
- Icons: Material Symbols, Apache License 2.0. The icons for achievements, undo, zen mode and statistics
  were drawn for this app.
