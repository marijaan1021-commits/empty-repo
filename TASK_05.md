# TASK 05 — ENABLE AND VERIFY PICKER AVAILABILITY

**Date:** 2026-11-05
**Project:** Developer Keyboard Prototype — `com.devkeyboard.prototype`
**Predecessor:** `TASK_04.md` (IME discovery)
**Status:** **COMPLETE — the prototype is enabled as an input method, LatinIME remains the default, and both keyboards appear in the system settings.**

---

## 1. INITIAL STATE INSPECTION (PHASE 5.1)

```
$ adb shell getprop sys.boot_completed
1

$ adb shell settings get secure default_input_method
com.android.inputmethod.latin/.LatinIME

$ adb shell settings get secure enabled_input_methods
com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService
```

* **LatinIME** is installed and is the current default input method.
* **The prototype** (`com.devkeyboard.prototype/.DeveloperKeyboardService`) is installed and—as discovered during the inspection—was automatically enabled by the system upon installation (`enabled_input_methods` already contained it).

---

## 2. THE ENABLE COMMAND (PHASE 5.2)

```
$ adb shell ime enable com.devkeyboard.prototype/.DeveloperKeyboardService
Input method com.devkeyboard.prototype/.DeveloperKeyboardService: already enabled for user #0
exit=0
```

To confirm the command genuinely controls the setting, a reversible disable/re-enable probe was run:
1. `adb shell ime disable com.devkeyboard.prototype/.DeveloperKeyboardService` → `enabled_input_methods` dropped to LatinIME only.
2. `adb shell ime enable com.devkeyboard.prototype/.DeveloperKeyboardService` → restored the prototype to the enabled list.
3. End state matched the initial state perfectly.

---

## 3. VERIFICATION OF THE ENABLED STATE (PHASE 5.3)

```
$ adb shell settings get secure enabled_input_methods
com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService

$ adb shell settings get secure default_input_method
com.android.inputmethod.latin/.LatinIME

$ adb shell ime list -s -a
com.android.inputmethod.latin/.LatinIME
com.devkeyboard.prototype/.DeveloperKeyboardService
```

| Check | Expected | Actual | Status |
|---|---|---|---|
| Prototype appears in enabled methods | yes | present in `enabled_input_methods` | **VERIFIED** |
| LatinIME remains enabled | yes | present in `enabled_input_methods` | **VERIFIED** |
| LatinIME remains default | yes | `default_input_method = com.android.inputmethod.latin/.LatinIME` | **VERIFIED** |
| Prototype is NOT the selected/default keyboard | yes | `default_input_method` does not contain `devkeyboard` | **VERIFIED** |
| Service and permission recognized | yes | Service Resolver Table carries `android.permission.BIND_INPUT_METHOD` | **VERIFIED** |

---

## 4. PICKER AVAILABILITY EVIDENCE (PHASE 5.4)

The AOSP "Languages & input" settings screen (`android.settings.INPUT_METHOD_SETTINGS`) was opened programmatically (`am start -a android.settings.INPUT_METHOD_SETTINGS`), and the UI hierarchy was dumped via `uiautomator`.

Extracted UI elements from the settings screen:
```
text="Android Keyboard (AOSP)"   resource-id="android:id/title"   bounds="[72,261][215,337]"
text="Developer Keyboard Prototype" resource-id="android:id/title" bounds="[72,388][215,464]"
```

Both LatinIME ("Android Keyboard (AOSP)") and the prototype ("Developer Keyboard Prototype") are rendered side by side in the system's keyboard management UI as available, enabled options with interactive switches. No selection or default-changing tap was performed.

---

## 5. FINAL STATE VERIFICATION (PHASE 5.5)

```
$ adb shell settings get secure default_input_method
com.android.inputmethod.latin/.LatinIME

$ adb shell settings get secure enabled_input_methods
com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService

$ adb shell dumpsys input_method | grep -E "mCurMethodId|mCurId|mEnabledInputMethodsStrCache"
  mCurMethodId=com.android.inputmethod.latin/.LatinIME
  mCurId=com.android.inputmethod.latin/.LatinIME ...
    mEnabledInputMethodsStrCache=com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService
```

* **LatinIME is the default.**
* **The prototype is enabled** (present in `enabled_input_methods` and `mEnabledInputMethodsStrCache`).
* **The prototype is NOT selected** (`mCurMethodId` is still LatinIME).

---

## 6. ERRORS, RESOLUTIONS AND FILES CHANGED

* **Errors:** None encountered during Task 05.
* **Files changed in this task:** `TASK_05.md` (this report) created. No source code file, manifest, script, or configuration file was touched.
* **Explicit statement:** The prototype was **not** selected as the default IME, and no keyboard behavior (text insertion, key handling, or view creation) was tested in this task.
