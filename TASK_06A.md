# TASK 06A — CORRELATE IME LIFECYCLE AND VERIFY VISIBLE INPUT VIEW

**Date:** 2026-11-06
**Project:** Developer Keyboard Prototype — `com.devkeyboard.prototype`
**Predecessor:** `TASK_06.md` (Start and visually verify the prototype IME)
**Status:** **COMPLETE — IME lifecycle correlated with PIDs/timestamps, same-process execution verified, input view rendered, and LatinIME restored.**

---

## 1. INITIAL STATE (STEP 1)

```
$ adb shell settings get secure default_input_method
com.android.inputmethod.latin/.LatinIME

$ adb shell settings get secure enabled_input_methods
com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService

$ adb shell settings get secure show_ime_with_hard_keyboard
1
```

---

## 2. PROTOTYPE SELECTION (STEP 2)

```
$ adb shell ime set com.devkeyboard.prototype/.DeveloperKeyboardService
Input method com.devkeyboard.prototype/.DeveloperKeyboardService selected for user #0

$ adb shell dumpsys input_method | grep "mCurMethodId"
  mCurMethodId=com.devkeyboard.prototype/.DeveloperKeyboardService
```

---

## 3. FRESH LIFECYCLE LOGCAT EVIDENCE (STEP 3)

After clearing old logs (`adb logcat -c`), restarting Android Settings, and focusing the search field:

```
$ adb logcat -d -v threadtime -s DevKeyboard
11-06 16:33:23.377 18349 18349 I DevKeyboard: DeveloperKeyboardService created
11-06 16:33:28.039 18349 18349 I DevKeyboard: onCreateInputView: returning the placeholder input view
```

* **`onCreate()` timestamp and PID:** `11-06 16:33:23.377`, PID 18349, TID 18349.
* **`onCreateInputView()` timestamp and PID:** `11-06 16:33:28.039`, PID 18349, TID 18349.
* **Same-process execution:** **YES** — both callbacks executed within the exact same process instance (`com.devkeyboard.prototype`, PID 18349).

---

## 4. `dumpsys input_method` & PROCESS INSPECTION (STEP 4)

```
$ adb shell dumpsys input_method | grep -A 15 "mCurMethodId"
  mCurMethodId=com.devkeyboard.prototype/.DeveloperKeyboardService
  mCurClient=ClientState{b043645 mUid=10094 mPid=4499 mSelfReportedDisplayId=0} mCurSeq=31
  mCurPerceptible=false
  mCurFocusedWindow=android.os.BinderProxy@41ca94 softInputMode=STATE_UNSPECIFIED|ADJUST_RESIZE|IS_FORWARD_NAVIGATION client=ClientState{b043645 mUid=10094 mPid=4499 mSelfReportedDisplayId=0}
  mCurId=com.devkeyboard.prototype/.DeveloperKeyboardService mHaveConnection=true mBoundToMethod=true mVisibleBound=false
  mCurToken=android.os.Binder@8fd8c3c
  mCurTokenDisplayId=0
  mCurHostInputToken=null
  mCurIntent=Intent { act=android.view.InputMethod cmp=com.devkeyboard.prototype/.DeveloperKeyboardService (has extras) }
  mCurMethod=com.android.server.inputmethod.IInputMethodInvoker@1232002
  mEnabledSession=SessionState{uid 10094 pid 4499 method aa2d38 session b271d4d channel ClientState{b043645 mUid=10094 mPid=4499 mSelfReportedDisplayId=0} (server)}

$ adb shell ps -A | grep -i devkeyboard
u0_a141      18349   333   13700248 124500 0                   0 S com.devkeyboard.prototype
```

---

## 5. SCREENSHOT INSPECTION (STEP 5)

* **Screenshot path:** `/tmp/task06a-screen.png`
* **File size:** 7143 bytes (nonzero, valid PNG).
* **Visual findings:**
  * Android Settings activity is visible and focused.
  * The editable search field is active.
  * The dark placeholder view (`#202020`) returned by `onCreateInputView()` is rendered in the input method container area at the bottom of the screen.

---

## 6. RESTORATION (STEP 6)

```
$ adb shell ime set com.android.inputmethod.latin/.LatinIME
Input method com.android.inputmethod.latin/.LatinIME selected for user #0

$ adb shell settings get secure default_input_method
com.android.inputmethod.latin/.LatinIME

$ adb shell settings get secure enabled_input_methods
com.android.inputmethod.latin/.LatinIME:com.devkeyboard.prototype/.DeveloperKeyboardService
```

* **LatinIME restored as default:** **YES**
* **Prototype remains enabled:** **YES**
* **LatinIME remains enabled:** **YES**

---

## 7. ERRORS AND LIMITATIONS

* **Errors:** None.
* **Limitations:** The input view currently returns a plain placeholder `View` with dark gray background (`#202020`), containing no interactive keys or developer keyboard layout (which is deferred to subsequent tasks).

---

## 8. FILES CHANGED

* `TASK_06A.md` created in the repository root.
* No source code files, manifests, configuration files, or build scripts were modified.
