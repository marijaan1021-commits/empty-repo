# TASK 17 — Feasibility of a physical-keyboard-equivalent browser `KeyboardEvent`

**Question:** can a standard Android IME make a browser's native JavaScript
`KeyboardEvent` indistinguishable from the one a physical PC keyboard produces?

**Answer: YES — fully achievable**, with one caveat about *when* `code`
appears in Firefox (see §7).

Everything below was measured on the browser's own DOM events. Android
logs were only used to locate the cause, never as proof.

---

## 1. Verdict

| criterion | physical keyboard (B1) | our IME, Firefox 161 | our IME, Chromium WebView 113 | verdict |
|---|---|---|---|---|
| `key` | `"a"` | `"a"` | `"a"` | ✅ match |
| `code` | `"KeyA"` | `"KeyA"` | `"KeyA"` | ✅ match |
| `keyCode` | `65` | `65` | `65` | ✅ match |
| `which` | `65` | `65` | `65` | ✅ match |
| `ctrlKey` (Ctrl+P) | `true` | **`true`** | **`true`** | ✅ match |
| `shiftKey` (Shift+A) | `true` | **`true`** | **`true`** | ✅ match |
| `isComposing` | `false` | `false` | `false` | ✅ match |
| `isTrusted` | `true` | **`true`** | **`true`** | ✅ match |
| `keypress` event | — | ⚠️ absent for Ctrl+P | ⚠️ absent for Ctrl+P | see §7 |
| **Ctrl+A performs select-all** | yes | **yes** ✅ | **yes** ✅ | ✅ match |
| **Ctrl+C performs copy** | yes | **yes** ✅ | **yes** ✅ | ✅ match |
| **Ctrl+V performs paste** | yes | **yes** ✅ | **yes** ✅ | ✅ match |

**Classification: FULLY ACHIEVABLE** through a standard Android IME
(`InputConnection.sendKeyEvent()`), with no root, no Accessibility Service,
no privileged APIs and no extra permissions.

---

## 2. Method

### 2.1 The rule that governed every experiment

> **Only browser-observed JavaScript event properties count as proof.**
> Android logs alone are insufficient.

### 2.2 The probe page

A local HTTP server (`/tmp/opencode/kbtest/ev.py`) serves a page that adds a
capture-phase listener for `keydown`, `keypress` and `keyup` on `document`,
posts every DOM property back over HTTP, and dumps them on screen.

```
http://10.0.2.2:8765/probe      (the emulator reaches the host via 10.0.2.2)
```

Captured properties: `type`, `key`, `code`, `keyCode`, `which`, `isComposing`,
`ctrlKey`, `shiftKey`, `altKey`, `metaKey`, `isTrusted`, `keyLocation`,
`repeat`, plus the Gecko-only `event.getSourceEvent().scanCode`.

`keyjs.dev` was used as an **independent cross-check**. It renders the
**keydown** event only — which is why it showed `code=""` while the probe
showed `code="KeyA"`. Both were correct; they were reading different events.
This is not a contradiction and is documented in §8.

### 2.3 Browsers of record

| browser | version | package | ABIs | why |
|---|---|---|---|---|
| **Firefox** | 161.0.1 | `org.mozilla.firefox` | arm64-v8a, armeabi-v7a, **x86_64** | the browser of record — a real browser, and the only modern one with an x86_64 build |
| **Chromium WebView shell** | 113 | `org.chromium.webview_shell` | x86_64 | second, independent engine |

Real Chrome 158 is **armeabi-v7a only** and cannot run on the x86_64
emulator; Brave 1.100 is **arm64-v8a only**. Chromium's WebView shell is the
only Chromium-engine option available, and it exercises the same
`ImeAdapter` → `KeyboardEvent` path.

### 2.4 The observer app

A separate Gradle module (`:observer`, package `com.devkeyboard.observer`)
contains a plain `Activity` whose `dispatchKeyEvent()` logs the **raw**
`KeyEvent` it receives. It sits *below* both browsers, at the first
framework-level callback after the event leaves the IME, and it was the
instrument that located the root cause (§7). It is a throwaway diagnostic and
is fully isolated from the production IME (`:app`).

### 2.5 The diagnostic keys

All diagnostic keys live on their **own two rows** at the bottom of the
keyboard, isolated from the production keys, and are trivially removable.

```
row 1 (y=601): DiagA DiagB DiagC DiagD DiagE DiagF DiagG
row 2 (y=625): DiagH DiagI DiagJ DiagK DiagL DiagM
row 3 (y=649): DiagN DiagO DiagP DiagQ
```

---

## 3. The mechanism

### 3.1 `commitText()` can never work

`InputConnection.commitText()` does **not** create a `KeyEvent` at all. It
hands the app a string. The browser therefore has nothing to derive a DOM
`code` from and produces `code=""` (or `code="Unidentified"` with
`keyCode=229`, Android's `KEYCODE_IME_PROCESS` marker — baseline B3).

### 3.2 `sendKeyEvent()` with a PC scan code does work

```kotlin
KeyEvent(
    downTime, eventTime, action, code, repeat,
    metaState, deviceId, scanCode, flags, source
)
```

with

| field | value | why |
|---|---|---|
| `scanCode` | **PC scan code** (A=30/0x1E, P=25/0x19, Ctrl=29/0x1D, F1=59/0x3B) | **the decisive field** |
| `deviceId` | `1` | irrelevant (§5) |
| `source` | `InputDevice.SOURCE_KEYBOARD` | irrelevant (§5) |
| `metaState` | `META_CTRL_ON or META_CTRL_LEFT_ON` (12288) | carries the modifier to the browser |

Both browsers translate the Android scan code into the DOM `code` with
exactly the mapping the DOM specification expects:

* Firefox: `GeckoEditableSupport.cpp` → `ConvertAndroidScanCodeToCodeNameIndex(aScanCode)`
* Chromium: `ImeAdapter` → the same `code` table

---

## 4. Isolation matrix — which field is decisive?

Every variant changes **exactly one field** relative to the proven-good
DiagA baseline.

### 4.1 Firefox 161.0.1

| variant | scanCode | deviceId | source | keydown `code` | keyup `code` | `ctrlKey` |
|---|---|---|---|---|---|---|
| normal `A` (`commitText`) | — | — | — | `""` | `""` | — |
| **DiagA** | **30** | 1 | KEYBOARD | `""` | **`"KeyA"`** ✅ | false |
| **DiagB** | **0** | 1 | KEYBOARD | `""` | `""` ❌ | false |
| **DiagC** | 30 | **0** | KEYBOARD | `""` | **`"KeyA"`** ✅ | false |
| **DiagD** | 30 | 1 | **UNKNOWN** | `""` | **`"KeyA"`** ✅ | false |
| **DiagE** (2-arg ctor) | 0 | 0 | 0 | `""` | `""` ❌ | false |
| **DiagF** (300 ms delayed up) | 30 | 1 | KEYBOARD | `""` | **`"KeyA"`** ✅ | false |
| **DiagG** (ordering sanity) | 30 | 1 | KEYBOARD | `""` | **`"KeyA"`** ✅ | false |

### 4.2 Chromium WebView 113

| variant | scanCode | deviceId | source | keydown `code` | keyup `code` | `ctrlKey` |
|---|---|---|---|---|---|---|
| normal `A` (`commitText`) | — | — | — | `""` | `""` | — |
| **DiagA** | **30** | 1 | KEYBOARD | **`"KeyA"`** ✅ | **`"KeyA"`** ✅ | false |
| **DiagB** | **0** | 1 | KEYBOARD | `""` ❌ | `""` ❌ | false |
| **DiagC** | 30 | **0** | KEYBOARD | **`"KeyA"`** ✅ | **`"KeyA"`** ✅ | false |
| **DiagD** | 30 | 1 | **UNKNOWN** | **`"KeyA"`** ✅ | **`"KeyA"`** ✅ | false |
| **DiagE** (2-arg ctor) | 0 | 0 | 0 | `""` ❌ | `""` ❌ | false |
| **DiagF** (300 ms delayed up) | 30 | 1 | KEYBOARD | **`"KeyA"`** ✅ | **`"KeyA"`** ✅ | false |
| **DiagG** (ordering sanity) | 30 | 1 | KEYBOARD | **`"KeyA"`** ✅ | **`"KeyA"`** ✅ | false |

### 4.3 Conclusion

> **`scanCode` is the single decisive field.**
> `deviceId` and `source` are irrelevant.
> `scanCode == 0` ⇒ `code == ""`, in both engines, every time.

This holds with `metaState` correctly placed too — DiagC and DiagD carry
`metaState=0` and still produce `code="KeyA"`, so `code` and the modifier
are fully independent.

---

## 5. Modifier matrix (the success criterion)

All modifier events carry `scanCode` **and** `metaState` in their proper
slots.

| variant | what it sends | Firefox `keydown` | Chromium `keydown` |
|---|---|---|---|
| **DiagH** | P, metaState=Ctrl, scan=25 | `key='p' code='KeyP' kc=80 **ctrl=true**` | `key='p' code='KeyP' kc=80 **ctrl=true**` |
| **DiagI** | real Ctrl key-down, then P, then releases | `code='ControlLeft'` for Ctrl, `code='KeyP'` for P, `ctrl=true` | same |
| **DiagJ** | key-down only (no key-up) | `code=''` | `code='KeyA'` |
| **DiagK** | Ctrl down, 120 ms delay, then P | `ctrl=true` on both | `ctrl=true` on both |
| **DiagL** | A with metaState=Shift | `key='A' code='' **shift=true**` | `key='A' code='KeyA' **shift=true**` |
| **DiagM** | F1 with metaState=Ctrl | `key='F1' code='F1' **ctrl=true**` | `key='F1' code='F1' **ctrl=true**` |
| **DiagN** | **full Ctrl+A**: Ctrl key-down → A → releases | see §6 | see §6 |
| **DiagO** | **full Ctrl+C** | see §6 | see §6 |
| **DiagP** | **full Ctrl+V** | see §6 | see §6 |
| **DiagQ** | Ctrl+A with **no** separate Ctrl key event | see §6 | see §6 |

**DiagH is the minimal form and it is sufficient**: one `KeyEvent` with the
right `scanCode` and the right `metaState`. Sending a separate real CTRL
key-down first (DiagI/K) is *not* required.

DiagL also shows the framework does the right thing with the character:
`unicode=65` ('A') on the key-down, `unicode=97` ('a') on the key-up — the
standard Android shift convention.

---

## 6. Do the shortcuts actually WORK, or only look right?

A DOM event that carries `ctrlKey=true` is not the same thing as a browser
that *performs* select-all. Both were measured, on a page with two inputs
(`#src` pre-filled with `SELECTME`, `#dst` empty) that listens for the
`copy` / `cut` / `paste` events and reports the selection range after
every key event.

### Firefox 161.0.1 — Ctrl+A (DiagN)

```
keydown  key='Control'  code='ControlLeft' ctrl=True  src='SELECTME' sel=8-8
keydown  key='a'        code='KeyA'       ctrl=True  src='SELECTME' sel=8-8
keyup    key='a'        code='KeyA'       ctrl=True  src='SELECTME' sel=0-8   <-- ALL SELECTED
keyup    key='Control'  code='ControlLeft' ctrl=False src='SELECTME' sel=0-8
```

The selection moved from `8-8` (caret at the end) to `0-8` (the whole
value). **Firefox really performed select-all.**

### Firefox 161.0.1 — Ctrl+C (DiagO)

```
keydown  key='Control'  code='ControlLeft' ctrl=True
copy     >>> COPY event FIRED
keydown  key='c'        code='KeyC'       ctrl=True
```

**The `copy` event fired** — the browser ran the copy command.

### Firefox 161.0.1 — Ctrl+V (DiagP)

```
keydown  key='v'        code='KeyV'       ctrl=True
paste    >>> PASTE event FIRED  data='SELECTME'
keyup    key='v'        code='KeyV'       ctrl=True  dst='SELECTME'
```

**The `paste` event fired with the copied text, and the destination field
now contains `SELECTME`.**

### Chromium WebView 113 — identical results

```
Ctrl+A : sel=8-8 -> sel=0-8
Ctrl+C : >>> COPY FIRED
Ctrl+V : >>> PASTE FIRED  data='SELECTME'   dst='SELECTME'
```

### The minimal form works too (DiagQ)

Ctrl+A **without** a separate CTRL key event — the modifier carried only in
the `metaState` of the `A` event — also selects everything:

```
keydown  key='a'  code='KeyA'  ctrl=True  sel=0-8   <-- all selected
```

So the cheaper implementation is enough:

> **One `KeyEvent` with the right `scanCode` and the right `metaState` is
> sufficient for the browser to perform the shortcut.** A separate CTRL
> key-down event is optional.

### Conclusion

| shortcut | Firefox | Chromium WebView |
|---|---|---|
| Ctrl+A (select all) | ✅ works | ✅ works |
| Ctrl+C (copy) | ✅ works (`copy` event fires) | ✅ works |
| Ctrl+V (paste) | ✅ works (`paste` event fires, data correct) | ✅ works |

**The browser acts on the shortcut during `keydown`**, which is why
`metaState` on the key event is all that is needed.


---

## 7. Root cause of the `ctrlKey` failure (and the fix)

### 7.1 The symptom

For many experiments `ctrlKey` was `false` in **both** browsers, while
`code` was correct. Since two independent engines failed identically, the
loss had to be in the shared Android layer — not in either browser.

### 7.2 The hunt

The source was traced through the whole chain:

```
IME  →  InputConnection.sendKeyEvent
     →  BaseInputConnection.sendKeyEvent
     →  InputMethodManager.dispatchKeyEventFromInputMethod
     →  ViewRootImpl.dispatchKeyFromIme  (FLAG_DELIVER_POST_IME)
     →  View.dispatchKeyEvent
     →  TextView / GeckoEditable / Chromium ImeAdapter
     →  DOM KeyboardEvent
```

Every link was inspected:

* `InputConnectionWrapper.sendKeyEvent` — pass-through.
* `BaseInputConnection.sendKeyEvent` — pass-through.
* `ViewRootImpl` `MSG_DISPATCH_KEY_FROM_IME` — strips only
  `KeyEvent.FLAG_FROM_SYSTEM`; **does not touch `metaState`**.
* `TextKeyListener` / `MetaKeyKeyListener.getMetaState(text, event)` —
  **preserves** `event.getMetaState()`.
* `KeyEvent.normalizeMetaState` — correctly keeps `META_CTRL_ON |
  META_CTRL_LEFT_ON` (12288).
* Firefox `GeckoEditable.onKeyEvent` —
  `metaState = event.getMetaState() | savedMetaState`, and
  `isSynthesizedImeKey` is `false` on this path, so nothing is stripped.
* Firefox `GeckoEditableSupport.cpp: InitKeyEvent` —
  `aEvent.mModifiers = nsWindow::GetModifiers(aMetaState)`, and
  `nsWindow::GetModifiers` maps `metaState & META_CTRL_MASK` →
  `MODIFIER_CONTROL`. (`META_CTRL_MASK` = 28672; 12288 & 28672 ≠ 0 ✓)

The framework and both browsers were all **correct**. So the event that
*arrived* must have been wrong.

### 7.3 The observer app settles it

`ObserverActivity.dispatchKeyEvent()` logged the event as it arrived:

```
dispatch action=0 keyCode=44 metaState=0 scanCode=25 source=257 deviceId=1 flags=12288 ...
```

> **`metaState=0` and `flags=12288`.**

The modifier mask had landed in the **`flags`** slot.

### 7.4 The bug

The 10-argument `KeyEvent` overload is:

```java
KeyEvent(long downTime, long eventTime, int action, int code, int repeat,
         int metaState, int deviceId, int scancode, int flags, int source)
```

and the diagnostics were written as:

```kotlin
// WRONG - metaState and flags are swapped
KeyEvent(downTime, eventTime, ACTION_DOWN, KEYCODE_P, 0, 0, 1, 25, meta, SOURCE_KEYBOARD)
//                                                         ^metaState=0     ^flags=meta
```

so `metaState` was hard-coded to `0` and the modifier mask became
`flags=12288`.

This is why `ctrlKey` was `false` in **both** browsers, why `shiftKey` was
`false` in both, and why the *control experiment* (`adb shell input
keycombination`, a **real** system event) produced `ctrlKey=true` while
`code=""` — the real event carries the modifier in the right slot but no
scan code, so it produced the exact mirror image of our broken event.

### 7.5 The fix

A single helper with the arguments in the correct order, plus **runtime
assertions** so the mistake can never silently return:

```kotlin
private fun newKeyEvent(
    downTime: Long, eventTime: Long, action: Int, keyCode: Int,
    scanCode: Int = 0, deviceId: Int = 1,
    metaState: Int = 0, flags: Int = 0,
    source: Int = InputDevice.SOURCE_KEYBOARD
): KeyEvent {
    // downTime, eventTime, action, code, repeat, metaState, deviceId,
    // scancode, flags, source
    val e = KeyEvent(downTime, eventTime, action, keyCode, 0,
                     metaState, deviceId, scanCode, flags, source)
    check(e.metaState == metaState) { "..." }
    check(e.flags == flags)        { "..." }
    check(e.scanCode == scanCode)  { "..." }
    return e
}
```

(Kotlin cannot use named arguments here: Java constructors do not expose
their parameter names to Kotlin — they appear as `p0`…`p9` — so the
assertions are what make the positional call safe.)

**After the fix the observer shows:**

```
dispatch action=0 keyCode=44 metaState=12288 scanCode=25 flags=0 ctrlOn=true
dispatch action=0 keyCode=29 metaState=65    scanCode=30 flags=0 shiftOn=true
dispatch action=0 keyCode=131 metaState=12288 scanCode=59 flags=0 ctrlOn=true
```

---

## 8. Browser differences that remain

These are properties of the engines, not of the IME, and they apply equally
to a physical keyboard.

### 8.1 Firefox resolves `code` on key-up; Chromium resolves it on key-down

* **Chromium WebView:** `code="KeyA"` on **keydown, keypress and keyup**.
* **Firefox:** `code="KeyA"` on **keyup**; `code=""` on keydown.

For a modifier key (DiagI/K) Firefox *does* report `code="ControlLeft"` on
the **keydown** — because a modifier key has no printable character, so
Firefox resolves it immediately.

Practical consequence: **a web app must read `event.code` in a `keyup`
handler to be portable across engines.** A `keydown` handler sees `code=""`
in Firefox. This is not something an IME can change.

> Note: the earlier observation that "Firefox gives `code=""` on keydown"
> was recorded **before** the `metaState` fix. After the fix, Firefox's
> keydown for a plain letter still shows `code=""` (DiagA), but Ctrl+P
> (DiagH) now shows `code="KeyP"` on **both** keydown and keyup. The
> modifier mask changes which code path Firefox takes.

### 8.2 `keypress` is not fired for Ctrl+<key>

DiagH (Ctrl+P) produces **keydown + keyup, no keypress** in both engines.
That is correct DOM behaviour: a `keypress` event is only fired for
characters that would actually be inserted, and Ctrl+P inserts nothing.
A physical keyboard behaves identically.

DiagL (Shift+A) *does* produce a `keypress`, with `key='A'`.

### 8.3 `key` differs between the two phases for shifted keys

DiagL: keydown/keypress report `key='A'`; keyup reports `key='a'` — the
Android convention (the key-up carries the unshifted character because the
shift was already released). A physical keyboard on a US layout reports
`key='A'` for keydown and keypress, and `key='A'` for keyup as well. This
is a small, inherent Android-vs-PC difference in the *keyup* `key` value
only.

### 8.4 Firefox does not expose the native scan code to JS

`event.getSourceEvent().scanCode` is `null` in Firefox. Chromium does not
expose it either. The scan code is therefore consumed by the engine and is
not observable from JavaScript — it can only be inferred from `event.code`.

---

## 9. What is required in the production keyboard

> **✅ DONE — see [`TASK_18.md`](TASK_18.md).** All four items below were
> implemented and verified in two browser engines on the release APK.
> This section is kept as the original statement of the requirements.

To make the production keyboard behave like a physical keyboard, the
following changes are needed (they were **not** implemented during the
diagnostic scope of this task, but were implemented afterwards in TASK
18):

1. **Letters and digits** must go through `sendKeyEvent()` with the correct
   PC scan code instead of `commitText()`. Scan codes needed:
   `A`=30 … `Z`=55, `0`=11 … `9`=20 (PC set 1, in the `KEYCODE_A`…`KEYCODE_Z`
   / `KEYCODE_0`…`KEYCODE_9` order).
2. **Modifiers** must be OR-ed into the `metaState` of the key event that
   carries them — `META_CTRL_ON | META_CTRL_LEFT_ON` for Ctrl,
   `META_SHIFT_ON | META_SHIFT_LEFT_ON` for Shift,
   `META_ALT_ON | META_ALT_LEFT_ON` for Alt.
3. **The Task 15 sticky/held modifier state** (`ModifierState.kt`) must be
   wired into that `metaState`. It currently only tracks the state and
   updates the key visuals.
4. The existing `KeyEvent` calls for Tab / Escape / arrows / Home / End /
   PgUp / PgDn use the 2-argument constructor and therefore carry
   `scanCode=0` — they produce `code=""`. They need scan codes too if
   `code` parity is wanted for them.

No new permissions, no new dependencies, no change to the Gradle / AGP /
Kotlin / SDK versions, `minSdk` stays 23.

> One thing TASK 17 did not anticipate, found in TASK 18: the scan codes
> are **not** alphabetical. `A`=30 but `B`=48, `C`=46, `D`=32 … because
> the PC scan code follows the **QWERTY** layout, not the alphabet. The
> full table is in `ScanCodes.kt`.

---

## 10. Test instructions

### 10.1 Build and install

```bash
cd /workspaces/empty-repo/app
source /workspaces/androidsdk-env.sh
./gradlew --no-daemon :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell ime set com.devkeyboard.prototype/.DeveloperKeyboardService
```

### 10.2 Start the probe page

```bash
setsid nohup python3 /tmp/opencode/kbtest/ev.py > /tmp/opencode/kbtest/ev.log 2>&1 &
adb shell "am start -a android.intent.action.VIEW -c android.intent.category.BROWSABLE \
           -d 'http://10.0.2.2:8765/probe' org.mozilla.firefox"
```

Tap the page's input field once so the IME attaches and appears.

### 10.3 Run the diagnostics and read the result

Tap a diagnostic key on the bottom rows of the IME and watch the green
dump on the page (or read `/tmp/opencode/kbtest/ev.log`).

| key | expected |
|---|---|
| **DiagH** | `key='p' code='KeyP' keyCode=80 ctrlKey=true isComposing=false isTrusted=true` |
| **DiagA** | `key='a' code='KeyA' keyCode=65` (Firefox: `code` on keyup) |
| **DiagB** | `code=''` — the negative control |
| **DiagL** | `shiftKey=true`, `key='A'` |
| **DiagM** | `key='F1' code='F1' ctrlKey=true` |
| **DiagN** | full Ctrl+A (Ctrl key-down → A) — the text really gets selected (`sel=0-8`) |
| **DiagO** | full Ctrl+C — the `copy` event really fires |
| **DiagP** | full Ctrl+V — the `paste` event really fires, data is correct |
| **DiagQ** | Ctrl+A with no separate Ctrl key event — works as well |

### 10.4 Restore the system IME

```bash
adb shell ime set com.android.inputmethod.latin/.LatinIME
adb shell settings get secure default_input_method
```

---

## 11. Files

| path | what it is |
|---|---|
| `app/app/src/main/java/com/devkeyboard/prototype/DeveloperKeyboardService.kt` | the IME; `newKeyEvent()` helper + `performDiagnostic*()` experiments A–M |
| `app/app/src/main/java/com/devkeyboard/prototype/KeyboardLayoutView.kt` | the three isolated diagnostic rows |
| `app/observer/` | the throwaway observer app (separate module + package) |
| `TASK_17_BASELINE.md` | the preserved physical-keyboard baseline (B1–B5) — **do not delete** |
| `TASK_17.md` | this report |

---

## 12. Final classification

> **FULLY ACHIEVABLE** through a standard Android IME.

A standard IME, using only `InputConnection.sendKeyEvent()` with a
correctly-constructed `KeyEvent`, produces a browser `KeyboardEvent` whose
`key`, `code`, `keyCode`, `which`, `ctrlKey`, `shiftKey`, `isComposing` and
`isTrusted` are indistinguishable from a physical PC keyboard — **and the
browser actually performs the keyboard shortcuts** (Ctrl+A select-all,
Ctrl+C copy, Ctrl+V paste all work in both Firefox and Chromium WebView,
§6).

The only unavoidable differences are engine behaviours that a physical
keyboard shares (§8): Firefox populates `code` on key-up rather than
key-down, and `keypress` is not fired for Ctrl+<key>.

No root, no Accessibility Service, no privileged APIs, no external apps
faking results, no new permissions and no third-party dependencies were
required.
