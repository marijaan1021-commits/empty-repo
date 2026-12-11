# PLAN — the remaining work on the Developer Keyboard Prototype

**Date:** 2026-12-11
**Scope:** everything that is not yet done on the keyboard IME (`app/`, `com.devkeyboard.prototype`),
starting from the state left by TASK 18.
**Status:** plan only — no code changed yet.

---

## 0. Where the project stands

| Area | State |
|---|---|
| IME lifecycle, discovery, enable/select (TASK 01–06) | ✅ done |
| Keyboard UI, 7 production rows (TASK 07) | ✅ done |
| Character / space / backspace / delete / enter / tab / esc / arrows / home / end / pgup / pgdn (TASK 08–14) | ✅ done |
| Ctrl / Shift / Alt sticky + held state (TASK 15) | ✅ done |
| Browser `KeyboardEvent` feasibility proof (TASK 17) | ✅ done |
| **Production integration** — real keys on the hardware path, real modifiers (TASK 18) | ✅ done, verified in Firefox 161.0.1 **and** Chromium WebView 113 |
| Release APK, signing, packaging | ✅ done (`devkeyboard-release.apk`, 645 KB, RSA-4096, no permissions) |
| Git | ❌ **23 untracked entries, 3 modified files, nothing committed** |

### Defects found in the current code (2026-12-11 audit)

| # | Defect | Where | Impact |
|---|---|---|---|
| **D1** | `F1`–`F12` fall into the `else` branch → `performCharacterKey` → `sendCharacter` | `DeveloperKeyboardService.kt:125` | They work, but they **consume a sticky modifier** and are treated as characters. `Ctrl`+`F1` eats the Ctrl. |
| **D2** | `Esc`, `Tab`, `◄ ► ▲ ▼`, `Home`, `End`, `PgUp`, `PgDn` are sent with **hardcoded `metaState = 0`** | `performKeyEvent`, `performTab`, `performEscape` | `Ctrl`+`ArrowLeft` (word jump), `Ctrl`+`ArrowUp` (caret to start), `Ctrl`+`Tab`, `Shift`+`Tab` **do not work** — the modifier is silently dropped. |
| **D3** | **No punctuation row.** No `` ` `` `-` `=` `[` `]` `\` `;` `'` `,` `.` `/` | `KeyboardLayoutView.kt` | **Cannot type a URL, a path, or a normal sentence.** Biggest functional gap. |
| **D4** | `⌫` / `Del` use `deleteSurroundingText` / `commitText("")` — never a key event | `performBackspace`, `performDelete` | A page that listens for `keydown` with `code='Backspace'` never sees it. |
| **D5** | No **Caps Lock** | — | |
| **D6** | A **held** modifier never sends its own key event | `updateModifierState` | A web app tracking `keydown` for `code='ControlLeft'` sees nothing. |
| **D7** | No **symbol layer** (`123` / `#+=` toggle) | — | |
| **D8** | Nothing committed to git | — | The whole keyboard project is one `rm` away from being lost. |
| **D9** | **No unit tests** — only shell harnesses that need a live browser + emulator | — | Every change is a regression risk. |
| **D10** | `TASK_16.md` missing — numbering gap | — | |

### Correctness notes that the plan must respect

* `scanCode` is the **only** source of the DOM `KeyboardEvent.code` → every new key needs a real PC set-1 scan code.
* `metaState` is the **only** source of `ctrlKey` / `shiftKey` / `altKey` → every key path must pass the live mask.
* The 10-argument `KeyEvent` constructor order is `(downTime, eventTime, action, code, repeat, metaState, deviceId, scancode, flags, source)`. Java constructors expose no parameter names, so named arguments are impossible — `HardwareKeySender.newKeyEvent()` asserts the result so a swap fails loudly.
* A **browser** derives the text from the key event; a **plain Android field** needs `commitText()`. Sending both in a browser inserts the character twice (measured `"ww"`). The target decides.
* A **modifier tap sends nothing** (waits for a character); a sticky modifier is consumed by the character it modifies; a held modifier applies to every character until release. Modifiers never outlive their input session.
* The scan codes are **QWERTY-ordered, not alphabetical** (`A`=30 but `B`=48, `C`=46, `D`=32 …).

---

## 1. The plan

**6 phases. One TASK report and one git commit per phase.** Each phase ends with the
release APK rebuilt, the emulator test suite green, and the emulator's IME restored to
`com.android.inputmethod.latin/.LatinIME`.

| Phase | TASK | Title | Risk |
|---|---|---|---|
| 0 | `TASK_19` | **Land what exists** — git hygiene, unit-test harness, fix D1/D2 | low |
| 1 | `TASK_20` | **The punctuation row** — D3, D5, Shift mapping for symbols | medium |
| 2 | `TASK_21` | **The symbol layer** — D7, `#+=` toggle, more scan codes | medium |
| 3 | `TASK_22` | **Caps Lock** — D5, with the real LED-style behaviour | medium |
| 4 | `TASK_23` | **Hardware path for the remaining keys** — D4, D6, Backspace/Delete/modifier key events | medium |
| 5 | `TASK_24` | **Robust target detection** — wider browser list, heuristics | low |
| 6 | `TASK_25` | **Polish & release** — hide the Diag rows behind a flag, final report, final APK | low |

### Phase 0 — `TASK_19` — Land what exists

* **Commit everything.** One commit for the whole keyboard project: `app/`, `tools/`,
  `TASK_*.md`, `scripts/package-keyboard.sh`, `README-keyboard.txt`, and the modified
  `.gitignore` / `README.md` / `AGENTS.md`. Verify the secrets are **not** committed
  (`app/key.properties`, `key.properties`, `*.jks`, `*.apk`, `*.zip`).
* **Add a JVM unit-test module** (`app/app/src/test/`) with the JVM-only logic
  extracted into testable units:
  * `ScanCodes` — every label has a scan code; every scan code maps to the right key code; the shifted text of every symbol.
  * `ModifierState` — `metaState()` values; `consumeSticky()`; `anyActive`.
  * A new `KeyMap` — the single source of truth for *label → (keyCode, scanCode, unshifted text, shifted text)*, which removes the three parallel `when` blocks that currently exist in `ScanCodes.kt`.
* **Fix D1** — `F1`–`F12` get their own branch that calls `sender.sendKey(...)`, so they do **not** consume a sticky modifier.
* **Fix D2** — `performTab`, `performEscape`, `performKeyEvent` pass the live `modifierState.metaState()`. `Ctrl`+`ArrowLeft`, `Ctrl`+`ArrowUp` and `Shift`+`Tab` must then work.
* **Verify:** unit tests green; the existing 11-test browser matrix still green in both engines; `bash tools/task18-test.sh` and `bash tools/task18-test-chromium.sh` unchanged and passing.

### Phase 1 — `TASK_20` — The punctuation row (D3)

The biggest win: the keyboard can finally type real text.

* **New row** between the number row and `Tab`:
  `` ` `` `~` `!` `@` `#` `$` `%` `^` `&` `*` `(` `)` `-` `_` `=` `+` `[` `]` `\` `;` `'` `,` `.` `/`
  — laid out as a real US layout: the shifted symbols sit on the same physical key.
* **Scan codes** for every one of them (US set-1: `` ` ``=41, `-`=20, `=`=13, `[`=26, `]`=27, `\`=43, `;`=39, `'`=40, `,`=51, `.`=52, `/`=53, and the shifted digits already map to the digit row).
* **Shift semantics** — `Shift`+`,` must produce `>` (not `<`), `Shift`+`.` → `?`, `Shift`+`/` → `?`… exactly the US mapping. The shifted text lives in the new `KeyMap`.
* **The layer stays on one physical row** — the key shows the unshifted character, and the **Shift key toggles what it produces** (that is how a real keyboard works). A long-press or a second layer is *not* needed for the US punctuation set.
* **Verify in the browser:** type `https://example.com/a?b=1` with the real keys and read the field value back; `Shift`+`,` → `>`; `Shift`+`/` → `?`; `Shift`+`1` → `!`; every symbol reports a correct DOM `code` (`Minus`, `Equal`, `BracketLeft`, `Backslash`, `Semicolon`, `Quote`, `Comma`, `Period`, `Slash`, `Backquote`).

### Phase 2 — `TASK_21` — The symbol layer (D7)

* A `123` / `#+=` **layer toggle** key: `123` → the symbol layer, `#+=` → back to the letters.
* The symbol layer shows the full shifted set: `~` `!` `@` `#` `$` `%` `^` `&` `*` `(` `)` `_` `+` `{` `}` `|` `:` `"` `<` `>` `?` `~`.
* Both layers are driven by the **same `KeyMap`**, so a symbol is one row in the table, not a second hardcoded block.
* **Verify:** the layer toggle switches rows, the symbols insert the right text, and the DOM `code` is still correct (a shifted symbol still reports its **base** key's `code`, e.g. `~` → `code='Backquote'`, exactly like a physical keyboard).

### Phase 3 — `TASK_22` — Caps Lock (D5)

* A `Caps` key with a latched (sticky-lock) state, shown visually like the modifiers.
* `Caps` + `A` → `key='A'`, and the browser sees `shiftKey=true` **and** `code='KeyA'` (that is what a real keyboard reports — Caps Lock is implemented as a latched Shift).
* `Caps` + `1` → `!` (Caps affects the letters, and the shifted symbol row is unaffected).
* `Caps` is cleared with the rest of the modifier state when the input session ends.
* **Verify:** `Caps`, `A` → `A`; `Caps`, `A`, `A` → `A`, `A`; `Caps`, `Caps` → back to lower case.

### Phase 4 — `TASK_23` — Hardware path for the remaining keys (D4, D6)

* **`⌫` / `Del` become real key events** (`code='Backspace'` / `code='Delete'`), sent **in addition to** the text operation, so the character is really deleted *and* the page sees the key. (Unlike the browser/field split, there is no double-insertion problem here: `deleteSurroundingText` + a key event do not conflict — but this must be **measured**, not assumed, on both targets.)
* **A held modifier sends its own key event**: `Ctrl` down → `code='ControlLeft'`, `Ctrl` up → `code='ControlLeft'`. The DOM `ctrlKey` flag comes from `metaState` (already correct) — this adds the *separate* `ControlLeft` key event that a page tracking individual keys expects.
* **Verify:** `⌫` deletes one character and reports `code='Backspace'`; a held Ctrl reports `ControlLeft` down and up.

### Phase 5 — `TASK_24` — Robust target detection

* **Extend the browser package list**: Samsung Internet, Opera GX, Vivaldi, Kiwi, Yandex, Brave beta, DuckDuckGo beta, UC Browser, Firefox Nightly, Edge.
* **Add a heuristic fallback** for unknown WebView-based browsers: `EditorInfo.inputType` + the `EditorInfoCompat` hints, and the "no personalised learning" flag that WebView-based editors set.
* **Keep the split itself** — it is measured and correct. Only the detection gets better.
* **Verify:** the browser matrix still green; the observer app (plain field) still commits the text.

### Phase 6 — `TASK_25` — Polish & release

* **The `DiagA`…`DiagQ` rows go behind a debug flag** (decided 2026-12-11): visible by default in the **debug** build, hidden in the **release** build, and always reachable via a hidden gesture (long-press the `123` key, or a `Settings`-style toggle inside the IME). The **code stays** — it is the reproducible evidence for TASK 17/18.
* **Final report** — `TASK_25.md` covering the whole arc, plus the updated `README.md` and the packaged `README-keyboard.txt`.
* **Final release APK**, re-verified on the emulator in both engines.

---

## 2. Risks and the rules that apply to every phase

1. **The emulator must be running and the IME must be the prototype** for the browser tests.
   A fresh release APK needs `ime enable` **before** `ime set`; installing the release over the debug build fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` → uninstall first.
2. **A large install can reboot the emulator** (`adb devices` shows `offline` for ~200 s) → wait for `sys.boot_completed=1`.
3. **`/tmp` is wiped by the container reset (~30 min)** → the probe log dir must be recreated; the probe server restarted. Nothing that matters may live in `/tmp`.
4. **The build must be detached** — a 3-ABI Gradle build takes ~5–12 min and any foreground tool call kills it.
5. **`bash /workspaces/emu.sh stop` before a big build** — a Gradle build with the emulator running OOM-kills the daemon on this 2-vCPU box.
6. **Restore the emulator's IME to `com.android.inputmethod.latin/.LatinIME` at the end of every phase.**
7. **The proof is always the browser's DOM, never the Android log.** The harness reads the key positions from the app's own log (`KEYPOS <label> <x> <y>`) because the rows move with the page height — hard-coded coordinates do not work.
8. **`input swipe x y x y <ms>` for a held key** — `input motionevent DOWN/UP` starts a new pointer stream and the UP never arrives.
9. **No new permissions, no third-party dependencies, `minSdk` stays 23, no Gradle/AGP/Kotlin/SDK version changes.**
10. **The `Diag*` rows and the diagnostics stay in the source** — only their *visibility* changes.

---

## 3. What is explicitly NOT in this plan

* No root, no Accessibility Service, no privileged APIs.
* No change to the emulator rig (`scripts/`, `extension.js`, `media/`) — that work is finished (`AGENTS.md` §1–§35).
* No new application — the rig stays app-agnostic.
* No cloud/remote anything; everything stays local and offline.
* No attempt to reach 60 fps or a real GPU — that is an environment limit, not a code problem.

---

## 4. Definition of done (per phase)

* [ ] The unit tests are green.
* [ ] `bash tools/task18-test.sh` — 11/11 in Firefox.
* [ ] `bash tools/task18-test-chromium.sh` — 11/11 in Chromium WebView.
* [ ] The release APK is rebuilt, signed and packaged.
* [ ] The emulator's IME is back to `com.android.inputmethod.latin/.LatinIME`.
* [ ] `TASK_xx.md` is written, `AGENTS.md` and `README.md` updated.
* [ ] One git commit, with the secrets still untracked.
