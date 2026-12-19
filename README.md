# Apple TV-style Keyboard — Android TV (Jetpack Compose)

**Run:** open this folder in Android Studio (JDK 17) → Sync → run on an Android TV device or emulator (minSdk 21, targetSdk 34).
CLI: `./gradlew assembleDebug` (the Gradle 8.9 wrapper is bundled).

**GitHub Actions:** `.github/workflows/android.yml` builds the debug + release APKs on every push / PR (or run it by hand from the Actions tab) and attaches them to the run as downloadable artifacts.

**Layout:** the bottom letter row is `[123] z x c v b n m [Return]` (the `123` key flips to `abc` on the numbers/symbols page); below it `[Delete] [Clear]  [ Space ]  [← Left] [Right →]`. No outline around the panel.

**Remote:** D-pad moves · OK presses (hold OK on Delete repeats) · Return submits the search · Left / Right keys move the keyboard (also MENU / PLAY-PAUSE / YELLOW) · BACK closes.

**Code map** (`app/src/main/java/com/example/tvkeyboard/`)
- `AppleTvKeyboard.kt` — state holder (`KbState`), focus pill, keys, left/right slide
- `Keywords.kt` — 243-word sorted dictionary + binary-search prefix matcher
- `Typography.kt` — Inter loading (assets/fonts) and all text styles
- `SearchDemoScreen.kt`, `MainActivity.kt`, `TvKeyboardApp.kt` — demo wiring

**Fonts:** Inter Regular/SemiBold (SIL OFL) are bundled in `app/src/main/assets/fonts/`.
**ARM32-only box?** Add `ndk { abiFilters += "armeabi-v7a" }` under `defaultConfig` to shrink the APK. Test with the release build (R8 on) — debug builds are much slower.
