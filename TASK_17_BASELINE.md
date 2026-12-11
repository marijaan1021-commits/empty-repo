# TASK 17 — Baseline (preserved verbatim)

This file preserves the reference measurements that were reported by the user.
They are the yardstick every experiment is compared against. **Do not delete.**

## B1 — Physical hardware keyboard (user's OnePlus 11R, real Chrome)

Source: user report, Task 16 brief. This is the *target* behaviour.

| property | value |
|---|---|
| `key` | `"a"` |
| `code` | `"KeyA"` |
| `keyCode` | `65` |
| `which` | `65` |
| `ctrlKey` | `false` |

## B2 — Our software keyboard, current production path (`commitText`)

Source: user report, Task 16 brief.

| property | value |
|---|---|
| `key` | `"a"` |
| `code` | `""` (empty string) |
| `keyCode` | `65` |
| `ctrlKey` | `false` |

## B3 — Our software keyboard, latest Chrome dump (Task 16 brief)

| property | value |
|---|---|
| `keyCode` | `229` |
| `which` | `229` |
| `code` | `"Unidentified"` |
| `isComposing` | `false` |
| `ctrlKey` | `false` |
| `shiftKey` | `false` |
| `altKey` | `false` |

229 = `KeyEvent.KEYCODE_IME_PROCESS` — Android's marker for "this text came from
the IME process", which Chromium turns into an unidentified key press.

## B4 — Emulator, Chromium WebView shell 113 (`org.chromium.webview_shell`)

Measured in-session with a local probe page (see TASK_17.md §Method).

| path | keydown `code` | keyup `code` | keyCode | which | isComposing | isTrusted |
|---|---|---|---|---|---|---|
| normal `A` (`commitText`) | `""` | `""` | 65 | 65 | false | true |
| `DiagA` (`sendKeyEvent`, scanCode=30, deviceId=1, source=SOURCE_KEYBOARD) | `"KeyA"` | `"KeyA"` | 65 | 65 | false | true |

## B5 — Emulator, real Firefox 161.0.1 (`org.mozilla.firefox`, x86_64)

Measured in-session with the same probe page AND with keyjs.dev.

| path | key | keydown `code` | keyup `code` | keyCode | which | isComposing | isTrusted |
|---|---|---|---|---|---|---|---|
| normal `A` (`commitText`) | `"q"` (misfired tap) | `""` | `""` | 81 | 81 | false | true |
| `DiagA` (`sendKeyEvent`) | `"a"` | `""` | **`"KeyA"`** | 65 | 65 | false | true |

keyjs.dev in real Firefox, `DiagA` tap (independent confirmation):
`e.key="a"`, `e.which=65`, `e.keyCode=65`, `e.code=""` (empty in the *cards*
view, which renders the last-seen `keydown`), `e.ctrlKey=false`,
`e.altKey=false`, `e.metaKey=false`, `e.charCode=0` (keydown) / `97` (keypress).

## Summary of the gap

The **only** field that differs between the working path and the broken path is
`KeyEvent.scanCode` (+ `deviceId` + `source`). `commitText()` never produces a
`KeyEvent` at all, so it can never carry one.

Target success criteria (Task 16 brief):
- A key: `key=a`, `code=KeyA`, `which=65`, `keyCode=65` — **achieved on keyup in Firefox, on keydown+keyup in Chromium**
- Ctrl+P: `key=p`, `code=KeyP`, `ctrlKey=true` — **not yet tested**
- `isComposing=false` — **achieved**
- `isTrusted` — **measured: `true`**
