# TV Keyboard: an Apple TV-style keyboard for Android TV

A real Android keyboard (input method) built with Jetpack Compose and made for a D-pad remote.
Turn it on once and it replaces the stock keyboard in every app (search boxes, sign-in screens, browsers, ...).

## Set it up

1. Install the APK and open **TV Keyboard** from the apps row.
2. Press **1  Turn the keyboard on** and switch on *TV Keyboard*
   (Settings ▸ Device Preferences ▸ Keyboard ▸ Manage keyboards; menu names vary by TV).
3. Press **2  Switch to TV Keyboard** and pick it as the current keyboard.
4. Select the test box, press OK, and type.

No keyboard settings on your TV? Use adb from a computer (or Termux on a phone) on the same network:

```
adb shell ime enable com.example.tvkeyboard/.TvImeService
adb shell ime set com.example.tvkeyboard/.TvImeService
```

Go back to the stock keyboard any time with `adb shell ime reset`, or pick another keyboard in Settings.

## Keys

```
suggestions   up to 5 words as you type
q w e r t y u i o p
 a s d f g h j k l
[Caps] z x c v b n m [Return]
[Delete] [Shift] [123] [      Space      ] [←] [→]
```

- **Caps** locks capitals on. **Shift** capitalises the next letter only (with Caps on, Shift types one lower-case letter).
- **123** switches to numbers and symbols and back (**abc**). On the symbol pages the Caps key becomes **#+=** / **123** and flips to the second page of symbols.
- **← →** move the text caret one character, so you can jump back to the middle or start of what you typed and fix it. Hold OK to keep moving.
- **Delete** removes the character before the caret (or the selection). Hold OK to repeat.
- **Return** runs the field's action: it is labelled *Search*, *Go*, *Send*, *Next* or *Done* when the app asks for one, and inserts a new line in multi-line fields.
- Number and phone fields open on the numbers page. Password, e-mail and URL fields hide word suggestions.

## Remote

D-pad moves the highlight · OK presses · hold OK on Delete, ← or → repeats · BACK hides the keyboard ·
UP from the top row hands focus back to the app.

## Build

`./gradlew assembleDebug` (JDK 17, the Gradle 8.9 wrapper is bundled), or push to GitHub: `.github/workflows/android.yml` builds the debug and release APKs and attaches them to the run as downloadable artifacts.
The release APK is signed with the debug key, so it installs without a keystore (fine for sideloading, not for the Play Store).

## Code map (`app/src/main/java/com/example/tvkeyboard/`)

- `TvImeService.kt`: the keyboard service; remote keys in, text edits out
- `KbState.kt`: all key logic (focus, Shift / Caps / pages, suggestions); no Android code
- `KeyboardLayout.kt`: geometry and key labels
- `AppleTvKeyboard.kt`: the Compose UI (panel, focus pill, keys)
- `ImeLifecycleHost.java`: gives Compose the lifecycle owners an input method lacks
- `Keywords.kt`: 243-word sorted dictionary and binary-search prefix matcher
- `Typography.kt`: Inter loading and text styles
- `MainActivity.kt`: setup screen

**Fonts:** Inter Regular/SemiBold (SIL OFL) are bundled in `app/src/main/assets/fonts/`.
