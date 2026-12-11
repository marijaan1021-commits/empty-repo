# TASK 18 — Full production integration of the physical-keyboard path

> **FULLY ACHIEVABLE and ACHIEVED.**
>
> The mechanism TASK 17 proved on diagnostic keys has been moved onto the
> **real** production keys: every letter and digit now goes out as a
> hardware-style `KeyEvent` with a PC scan code, and the real `Ctrl`,
> `Shift` and `Alt` keys are true modifiers that **wait for a character**
> and then apply themselves to it.
>
> Verified in **two independent browser engines** (Firefox 161.0.1 and
> Chromium WebView 113), reading the browser's DOM `KeyboardEvent`
> properties — never Android logs alone.

---

## 1. What was asked

> "use this button as real A button instead of DiagA button, and like also
> with ctrl I want it same like ctrl should be that way and not only that
> when I click it, it should wait for char, but if I put shift then it will
> be ctrl + shift then also it should wait for char, basically now full
> fledge integration, as already we have establish the method?"

Two parts:

1. The **real `A` key** must use the proven hardware-style path.
2. The **real `Ctrl`/`Shift`/`Alt`** must be modifiers: pressing one
   **waits for a character**; Ctrl+Shift waits and applies **both**.

## 2. The decision that shaped everything

There is exactly **one** mechanism, and it is the one TASK 17 proved:

```
InputConnection.sendKeyEvent(KeyEvent(downTime, eventTime, action, keyCode,
                                      0, metaState, deviceId, scanCode,
                                      flags, SOURCE_KEYBOARD))
```

* `scanCode` → the browser's DOM `KeyboardEvent.code`
* `metaState` → the browser's DOM `ctrlKey` / `shiftKey` / `altKey`
* a **down/up pair** → the browser acts on the key-**down**, like a
  physical keyboard

Nothing else was needed. `commitText()` cannot produce a keyboard event
at all, so it is **not** used for character keys in a browser.

### 2.1 The one trade-off, and how it was resolved

`commitText()` and a key event both insert a character **in a plain
Android text field** — but only the key event inserts one **in a
browser** (the browser derives the text from the key event itself).

Measured on the emulator, TASK 17's `DiagA` key plus `commitText`:

```
field value after ONE tap on A:  "ww"      <-- inserted TWICE
```

So sending both is wrong for a browser. The resolution:

| Target | Mechanism | Why |
|---|---|---|
| **Browser** | key event only | the browser inserts the character itself; `commitText` would double it |
| **Plain Android field** | key event **+** `commitText` | the field does not derive text from a key event, so without `commitText` nothing appears |

The target is detected from `EditorInfo.packageName` (a list of known
browser packages plus a `browser`/`chrome`/`firefox`/`webview` name
test). Verified both ways:

* Firefox / Chromium WebView → field shows `'aAaselectme'`, one
  character per key press.
* The observer app (`com.devkeyboard.observer`, a plain `EditText`) →
  the service logs `Committed text 'q' for 'Q' (non-browser target)` and
  the field shows `qq` — again one character per key press.

**Classification: FULLY ACHIEVABLE.** Both targets work; nothing is
left out.

## 3. The modifier model

```
tap Ctrl        -> sticky Ctrl ON, NOTHING is sent to the app
                   (the keyboard WAITS for a character)
tap A           -> one key-down/key-up pair with metaState = CTRL
                   the browser sees ctrlKey=true and RUNS Ctrl+A
                   the sticky modifier is consumed
tap A again     -> metaState = 0, ctrlKey=false

tap Ctrl, Shift -> both sticky
tap A           -> metaState = CTRL|SHIFT
                   the browser sees ctrlKey=true AND shiftKey=true
```

### 3.1 The metaState values used

| Modifier | `metaState` | Value |
|---|---|---|
| none | `0` | 0 |
| Ctrl | `META_CTRL_ON \| META_CTRL_LEFT_ON` | 12288 |
| Shift | `META_SHIFT_ON \| META_SHIFT_LEFT_ON` | 65 |
| Alt | `META_ALT_ON \| META_ALT_LEFT_ON` | 18 |
| Ctrl+Shift | the two OR-ed | 12353 |
| Ctrl+Shift+Alt | all three OR-ed | 12371 |

### 3.2 Held vs. sticky

| | Held (finger down) | Sticky (tapped) |
|---|---|---|
| active until | the key is released | the next character is typed |
| applies to | every character | exactly one character |
| consumed by | the UP event | the character key |

Both were verified (T8).

### 3.3 Three rules that a physical keyboard has and this keyboard now has too

These were **not** in the first implementation and were found by the
tests:

1. **A modifier tap sends nothing.** It only changes the keyboard's own
   state. This is the "wait for a character" behaviour the user asked
   for, and it is what a physical keyboard does.
2. **A sticky modifier is consumed by the character it modifies.** The
   next character is plain again.
3. **A modifier never outlives its session.** If the user leaves the
   field, switches app or reloads the page, the modifiers are cleared
   (`onFinishInput` / `onStartInput` / `onStartInputView`). Without this,
   a sticky Ctrl silently turned *every* following character into a
   shortcut — which is exactly what the first run of the test showed.

A fourth one is a safety net: a **held** modifier that never receives
its UP event (interrupted gesture, killed app) is released
automatically after 5 s. A physical keyboard cannot get stuck in that
state.

## 4. The scan-code table

`ScanCodes.kt` — PC set-1 make/break codes, in the **QWERTY** order
(the letters are *not* alphabetical in scan-code space):

```
A=30 B=48 C=46 D=32 E=18 F=33 G=34 H=35 I=23 J=36 K=37 L=38
M=50 N=49 O=24 P=25 Q=16 R=19 S=31 T=20 U=22 V=47 W=17 X=45
Y=21 Z=44
0=11 1=2 2=3 3=4 4=5 5=6 6=7 7=8 8=9 9=10
Ctrl=29 Shift=42 Alt=56 Space=57 Enter=28 Tab=15 Esc=1
F1=59 … F12=88
```

The tab, escape, arrow, Home/End/PgUp/PgDn and Enter keys were also
moved onto the hardware path, so they report a proper DOM `code` too
(`"Tab"`, `"ArrowLeft"`, `"Enter"`, …) instead of `""`.

## 5. The verification

### 5.1 The method (unchanged from TASK 17)

* **Firefox 161.0.1** (x86_64) is the browser of record.
* **Chromium WebView 113** is the independent second engine.
* A probe page (`tools/kbprobe.py`) posts every DOM `KeyboardEvent`
  property back to the harness, plus the **value of the text field**
  after every event — that is what proves the character was inserted,
  and that it was inserted **once**.
* The harness reads the key positions from the app's own log
  (`KEYPOS <label> <x> <y>`), because the keyboard's rows move with the
  height of the page above them.

### 5.2 The matrix — Firefox 161.0.1

| # | Test | Browser-observed result | |
|---|---|---|---|
| T1 | real `A` | `key='a' code='KeyA'`, field gains **one** `a` | ✅ |
| T2 | tap `Ctrl` alone | **no key event at all** (it waits) | ✅ |
| T2 | then `A` | `ctrlKey=true code='KeyA'` | ✅ |
| T3 | `Ctrl`+`Shift`+`A` | `ctrlKey=true shiftKey=true key='A'` | ✅ |
| T4 | `Ctrl`+`A`, then `A` | 2nd `A`: `ctrlKey=false` (sticky consumed) | ✅ |
| T5 | `Shift`+`A` | `shiftKey=true key='A'`, field gains an **upper-case** `A` | ✅ |
| T6 | `Alt`+`A` | `altKey=true` | ✅ |
| T7 | `Ctrl`+`Shift`+`Alt`+`A` | `ctrlKey=true shiftKey=true altKey=true` | ✅ |
| T8 | **held** `Ctrl`, 2 characters | 1st `ctrlKey=true`, 2nd `ctrlKey=true` | ✅ |
| T8 | after release | `ctrlKey=false` | ✅ |
| T9 | `Ctrl`+`A` | selection `0-9` — the text is **really selected** | ✅ |
| T10 | `Ctrl`+`C` | **`copy` event fires** | ✅ |
| T11 | `Ctrl`+`V` | **`paste` event fires** with `data='aselectme'` | ✅ |

`isTrusted=true` and `isComposing=false` throughout.

### 5.3 The same matrix — Chromium WebView 113

Every row passes identically. The one difference is the documented
engine difference TASK 17 found: **Chromium resolves `code` on the
key-**down**, Firefox on the key-**up**.

```
Chromium:  keydown key='a' code='KeyA'     <- code already there
Firefox:   keydown key='a' code=''         <- code only on keyup
```

### 5.4 The service side agrees

```
sendCharacter 'A': keyCode=29 scan=30 meta=0     DOWN=true UP=true
sendCharacter 'A': keyCode=29 scan=30 meta=12288 DOWN=true UP=true   <- Ctrl
sendCharacter 'A': keyCode=29 scan=30 meta=12353 DOWN=true UP=true   <- Ctrl+Shift
sendCharacter 'A': keyCode=29 scan=30 meta=12371 DOWN=true UP=true   <- Ctrl+Shift+Alt
```

And at the app boundary, the observer app logs the raw event:

```
KeyObserver: dispatch action=0 keyCode=45 metaState=0 scanCode=16
             source=257 deviceId=1 ctrlOn=false unicode=113
```

`scanCode=16` is the PC code for `Q`; `source=257` is
`SOURCE_KEYBOARD`; `deviceId=1` is a hardware-style device.

## 6. What was NOT changed

* The `DiagA`…`DiagQ` rows are **untouched** and still work — they are
  the reproducible evidence for TASK 17.
* No new permissions, no third-party dependencies, `minSdk` is still 23,
  and the Gradle/AGP/Kotlin/SDK versions are unchanged.
* No root, no Accessibility Service, no privileged API.
* The release signing setup, the packaging script and the keystore are
  unchanged.

## 7. Files

| File | What |
|---|---|
| `app/app/src/main/java/com/devkeyboard/prototype/ScanCodes.kt` | **new** — the PC scan-code table and the label→key-code map |
| `app/app/src/main/java/com/devkeyboard/prototype/HardwareKeySender.kt` | **new** — builds and sends the hardware-style down/up pair |
| `app/app/src/main/java/com/devkeyboard/prototype/ModifierState.kt` | `metaState()`, `consumeSticky()`, `anyActive` |
| `app/app/src/main/java/com/devkeyboard/prototype/DeveloperKeyboardService.kt` | the production path, the browser/non-browser split, the modifier lifecycle |
| `app/app/src/main/java/com/devkeyboard/prototype/KeyboardLayoutView.kt` | the modifier CANCEL handling, `dumpKeyPositions()` for the harness |
| `tools/kbprobe.py` | **new** — the probe page/server (DOM events + field value) |
| `tools/task18-test.sh` | **new** — the Firefox matrix |
| `tools/task18-test-chromium.sh` | **new** — the Chromium matrix |
| `tools/locate-keys.py` | **new** — reads the key positions out of a screenshot |

## 8. How to test it yourself

```bash
# 1. install
adb install -r devkeyboard-release.apk

# 2. ENABLE and SELECT it (both steps - see TASK 17, §2 of the README)
adb shell ime enable com.devkeyboard.prototype/.DeveloperKeyboardService
adb shell ime set   com.devkeyboard.prototype/.DeveloperKeyboardService

# 3. open a page that shows key events, e.g. https://keyjs.dev
#    and tap a text field so the keyboard comes up.

# 4. try:
#    A            -> key="a"  code="KeyA"
#    Ctrl, A      -> key="a"  code="KeyA"  ctrlKey=true   (Ctrl waits)
#    Ctrl, Shift, A  -> ctrlKey=true AND shiftKey=true
#    Ctrl, C      -> the copy event fires
#    Ctrl, V      -> the paste event fires
#    Shift, A     -> key="A"  (upper case)
#    Alt, A       -> altKey=true
```

The automated version of exactly this:

```bash
bash tools/task18-test.sh              # Firefox
bash tools/task18-test-chromium.sh      # Chromium WebView
```

## 9. Final classification

| Requirement | Result |
|---|---|
| The **real `A` key** uses the proven hardware-style path | ✅ `code='KeyA'`, one insertion |
| `Ctrl` **waits for a character** | ✅ no event on the Ctrl tap itself |
| `Ctrl`+`Shift` waits and applies **both** | ✅ `ctrlKey=true shiftKey=true` |
| `Alt` behaves as a modifier | ✅ `altKey=true` |
| Held modifiers apply to every character | ✅ two characters, both `ctrlKey=true` |
| The browser **performs** the shortcuts | ✅ select-all, copy, paste all verified |
| Only browser-observed JS properties count as proof | ✅ every row read from the DOM |
| The diagnostic keys stay isolated and reversible | ✅ untouched |
| The production keyboard is not broken | ✅ plain typing, backspace, delete, enter, tab, arrows all still work |
| No root / no Accessibility Service / no privileged APIs | ✅ |
| No new permissions, no dependencies, minSdk 23, no version changes | ✅ |

**FULLY ACHIEVABLE — and achieved, in two independent browser engines,
on the release APK.**
