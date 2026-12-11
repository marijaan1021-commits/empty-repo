package com.devkeyboard.prototype

import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

/**
 * Minimal skeleton of the "Developer Keyboard Prototype" IME.
 */
class DeveloperKeyboardService : InputMethodService() {

    private companion object {
        const val TAG = "DevKeyboard"

        /**
         * TASK 18: how long a modifier may stay held without producing a
         * character before it is released automatically. A physical
         * keyboard cannot get stuck in that state.
         */
        const val HELD_TIMEOUT_MS = 5_000L
    }

    private val modifierState = ModifierState()
    private var keyboardView: KeyboardLayoutView? = null

    /**
     * TASK 18: the production key path. All character keys go through
     * this sender, which sends real hardware-style KeyEvents with a PC
     * scan code and the correct metaState.
     */
    private val sender = HardwareKeySender(TAG)

    /** The package that owned the focused field in the last session. */
    private var lastTargetPackage: String? = null

    /** The field id of the last session - a reload creates a new one. */
    private var lastFieldId: Int? = null

    /**
     * TASK 18: whether the field we are typing into belongs to a browser.
     *
     * A browser derives the TEXT from the key event it receives, so the
     * key event alone is enough - and adding commitText() on top would
     * insert the character TWICE (measured: "ww" instead of "w").
     *
     * A plain Android text field does NOT derive text from a key event;
     * it needs commitText(). Otherwise the character never appears.
     *
     * So the two cases need different handling, and the only way to tell
     * them apart is the package that owns the focused field.
     */
    private fun isBrowserTarget(): Boolean {
        val pkg = currentInputEditorInfo?.packageName ?: return false
        val known = setOf(
            "org.mozilla.firefox",
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.microsoft.emmx",
            "org.chromium.webview_shell",
            "com.google.android.webview",
            "com.opera.browser",
            "com.brave.browser",
            "org.torproject.torbrowser",
            "com.duckduckgo.mobile.android",
            "com.sec.android.app.sbrowser"
        )
        if (pkg in known) return true
        // Anything whose package name mentions a browser.
        val p = pkg.lowercase()
        return p.contains("browser") || p.contains("chrome") || p.contains("firefox") ||
               p.contains("webview")
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "DeveloperKeyboardService created")
    }

    override fun onCreateInputView(): View {
        Log.i(TAG, "onCreateInputView: returning the developer keyboard layout view")
        val view = KeyboardLayoutView(this,
            onKeyClick = { label ->
                Log.i(TAG, "Input callback for label: '$label'")
                val ic = currentInputConnection
                if (ic == null) {
                    Log.w(TAG, "InputConnection is null, ignoring action: $label")
                } else {
                    when (label) {
                        "⌫" -> performBackspace(ic)
                        "Del" -> performDelete(ic)
                        "Enter" -> performEnter(ic)
                        "Tab" -> performTab(ic)
                        "Esc" -> performEscape(ic)
                        "◄" -> performKeyEvent(ic, KeyEvent.KEYCODE_DPAD_LEFT)
                        "►" -> performKeyEvent(ic, KeyEvent.KEYCODE_DPAD_RIGHT)
                        "▲" -> performKeyEvent(ic, KeyEvent.KEYCODE_DPAD_UP)
                        "▼" -> performKeyEvent(ic, KeyEvent.KEYCODE_DPAD_DOWN)
                        "Home" -> performKeyEvent(ic, KeyEvent.KEYCODE_MOVE_HOME)
                        "End" -> performKeyEvent(ic, KeyEvent.KEYCODE_MOVE_END)
                        "PgUp" -> performKeyEvent(ic, KeyEvent.KEYCODE_PAGE_UP)
                        "PgDn" -> performKeyEvent(ic, KeyEvent.KEYCODE_PAGE_DOWN)
                        "DiagA" -> performDiagnosticA(ic)
                        "DiagB" -> performDiagnosticVariant(ic, "B")
                        "DiagC" -> performDiagnosticVariant(ic, "C")
                        "DiagD" -> performDiagnosticVariant(ic, "D")
                        "DiagE" -> performDiagnosticVariant(ic, "E")
                        "DiagF" -> performDiagnosticVariant(ic, "F")
                        "DiagG" -> performDiagnosticVariant(ic, "G")
                        "DiagH" -> performDiagnosticCtrlP(ic)
                        "DiagI" -> performDiagnosticCtrlPWithRealCtrl(ic)
                        "DiagJ" -> performDiagnosticDownOnly(ic)
                        "DiagK" -> performDiagnosticCtrlPWithRealCtrlDelayed(ic)
                        "DiagL" -> performDiagnosticShiftA(ic)
                        "DiagM" -> performDiagnosticCtrlF1(ic)
                        "DiagN" -> performDiagnosticCtrlShortcut(ic, KeyEvent.KEYCODE_A, 30)
                        "DiagO" -> performDiagnosticCtrlShortcut(ic, KeyEvent.KEYCODE_C, 46)
                        "DiagP" -> performDiagnosticCtrlShortcut(ic, KeyEvent.KEYCODE_V, 47)
                        "DiagQ" -> performDiagnosticCtrlShortcutNoRealCtrl(ic, KeyEvent.KEYCODE_A, 30)
                        else -> {
                            // TASK 18: the PRODUCTION character path.
                            //
                            // This is the same mechanism the DiagA key proved
                            // in TASK 17, now applied to every real letter
                            // and digit:
                            //
                            //   - a real KeyEvent with the PC scan code
                            //     -> the browser reports code="KeyA" etc.
                            //   - the current modifier mask in metaState
                            //     -> the browser reports ctrlKey/shiftKey/
                            //        altKey and RUNS the shortcut
                            //   - a down/up pair
                            //     -> the browser acts on the key-down,
                            //        exactly like a physical keyboard
                            //
                            // commitText() is NOT used here: it can never
                            // produce a keyboard event.
                            performCharacterKey(ic, label)
                        }
                    }
                }
            },
            onModifierInteraction = { label, isHeld, isTap, cancelled ->
                updateModifierState(label, isHeld, isTap, cancelled)
            }
        )
        keyboardView = view
        return view
    }

    /**
     * TASK 18: the keyboard's rows move up and down depending on the page
     * above them, so the key positions are re-reported every time the
     * IME becomes visible. The test harness reads them from the log.
     */
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val view = keyboardView ?: return
        // TASK 18: the input view is being shown again. If the session
        // was restarted, any modifier that was still down belongs to the
        // old session - a physical keyboard cannot keep Ctrl down across
        // a page reload, so neither can this keyboard.
        if (restarting) {
            clearModifiers()
            Log.i(TAG, "Input view restarted - modifiers cleared")
        }
        // The keyboard's rows move up and down depending on the height of
        // the page above them, so the positions are re-reported whenever
        // the layout changes - not just once.
        view.installPositionReporter()
        view.post { view.dumpKeyPositions() }
    }

    /**
     * TASK 18: clear the modifier state when a NEW input session starts.
     *
     * A sticky modifier that survives into the next field (or the next
     * app) would silently turn every ordinary character into a shortcut.
     * A physical keyboard cannot be in that state, because the modifier
     * is physically released.
     */
    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting)
        // TASK 18: a sticky modifier must NOT survive into the next field
        // or the next app. Otherwise every ordinary character after a
        // Ctrl tap would silently become a shortcut - which is what
        // happened before this reset was added.
        //
        // The rule: the modifiers are cleared when the input session
        // restarts (a new field / a new app / a page reload) or when the
        // target package changes. A physical keyboard cannot be in that
        // state, because the modifier key is physically released.
        val newTarget = lastTargetPackage != info?.packageName
        val newField = lastFieldId != info?.fieldId
        lastTargetPackage = info?.packageName
        lastFieldId = info?.fieldId
        if (!restarting || newTarget || newField) {
            clearModifiers()
            Log.i(
                TAG,
                "Input session (newTarget=$newTarget newField=$newField restarting=$restarting) - modifiers cleared"
            )
        }
    }

    /**
     * TASK 18: the session ENDED - the user left the field, switched app
     * or the page reloaded. Any sticky modifier is dropped here.
     *
     * This is the reliable signal: a page reload in the browser finishes
     * the old input session and starts a new one, even when the package
     * and the field id are unchanged.
     */
    override fun onFinishInput() {
        super.onFinishInput()
        if (modifierState.anyActive) {
            Log.i(TAG, "Input session finished - modifiers cleared")
        }
        clearModifiers()
    }

    private fun clearModifiers() {
        modifierState.stickyCtrl = false
        modifierState.stickyShift = false
        modifierState.stickyAlt = false
        modifierState.heldCtrl = false
        modifierState.heldShift = false
        modifierState.heldAlt = false
        keyboardView?.let { view ->
            view.updateKeyVisual("Ctrl", false)
            view.updateKeyVisual("Shift", false)
            view.updateKeyVisual("Alt", false)
        }
    }

    /**
     * TASK 18: a HELD modifier that never receives its UP event (the
     * gesture was interrupted, the app was killed, ...) would silently
     * turn every following character into a shortcut.
     *
     * A physical keyboard cannot get into that state, because the key is
     * physically released. So the held state is given a time limit: if
     * the modifier has been down for longer than [HELD_TIMEOUT_MS] and
     * no character has arrived, it is released.
     */
    private fun releaseExpiredHeldModifiers() {
        if (!modifierState.heldCtrl && !modifierState.heldShift && !modifierState.heldAlt) return
        val now = SystemClock.uptimeMillis()
        if (heldSince == 0L) { heldSince = now; return }
        if (now - heldSince < HELD_TIMEOUT_MS) return
        Log.i(TAG, "Held modifier timed out after ${now - heldSince} ms - released")
        modifierState.heldCtrl = false
        modifierState.heldShift = false
        modifierState.heldAlt = false
        heldSince = 0L
        keyboardView?.let { view ->
            view.updateKeyVisual("Ctrl", modifierState.effectiveCtrl)
            view.updateKeyVisual("Shift", modifierState.effectiveShift)
            view.updateKeyVisual("Alt", modifierState.effectiveAlt)
        }
    }

    /** When the current modifier press started, for the timeout above. */
    private var heldSince: Long = 0L

    private fun updateModifierState(label: String, isHeld: Boolean, isTap: Boolean, cancelled: Boolean = false) {
        val view = keyboardView ?: return
        // TASK 18: a CANCEL means the touch gesture was interrupted, not
        // that the user let go. The held state is kept, so a character
        // tapped while the modifier is still down keeps the modifier -
        // exactly like a physical keyboard.
        if (cancelled) {
            Log.i(TAG, "Modifier $label: gesture cancelled, held state kept (meta=${modifierState.metaState()})")
            return
        }
        when (label) {
            "Ctrl" -> {
                modifierState.heldCtrl = isHeld
                if (isHeld) heldSince = SystemClock.uptimeMillis() else heldSince = 0L
                if (isTap) modifierState.stickyCtrl = !modifierState.stickyCtrl
                view.updateKeyVisual("Ctrl", modifierState.effectiveCtrl)
                Log.i(TAG, "Modifier Ctrl: held=$isHeld tap=$isTap sticky=${modifierState.stickyCtrl} meta=${modifierState.metaState()}")
            }
            "Shift" -> {
                modifierState.heldShift = isHeld
                if (isHeld) heldSince = SystemClock.uptimeMillis() else heldSince = 0L
                if (isTap) modifierState.stickyShift = !modifierState.stickyShift
                view.updateKeyVisual("Shift", modifierState.effectiveShift)
                Log.i(TAG, "Modifier Shift: held=$isHeld tap=$isTap sticky=${modifierState.stickyShift} meta=${modifierState.metaState()}")
            }
            "Alt" -> {
                modifierState.heldAlt = isHeld
                if (isHeld) heldSince = SystemClock.uptimeMillis() else heldSince = 0L
                if (isTap) modifierState.stickyAlt = !modifierState.stickyAlt
                view.updateKeyVisual("Alt", modifierState.effectiveAlt)
                Log.i(TAG, "Modifier Alt: held=$isHeld tap=$isTap sticky=${modifierState.stickyAlt} meta=${modifierState.metaState()}")
            }
        }
    }

    /**
     * TASK 18: sends a real character key, carrying whatever modifiers
     * are active, and then consumes the sticky ones.
     *
     * This is the "full integration" the user asked for:
     *
     *   - Tap Ctrl, then A  -> one key event with `metaState` = Ctrl.
     *                          The browser sees ctrlKey=true and performs
     *                          Ctrl+A. The Ctrl is then consumed.
     *   - Tap Ctrl, Shift, A -> one key event with `metaState` = Ctrl|Shift.
     *                          The browser sees ctrlKey=true AND
     *                          shiftKey=true.
     *   - Hold Ctrl, tap A  -> the same, but the Ctrl stays active for
     *                          every following character until the key is
     *                          released.
     *
     * Note that a modifier tap by itself sends NOTHING to the app. That
     * is the "wait for a character" behaviour - exactly like a physical
     * keyboard, where pressing Ctrl alone changes the modifier state but
     * produces no key event.
     */
    private fun performCharacterKey(ic: InputConnection, label: String) {
        // A modifier that has been held for too long without producing a
        // character is released first (see releaseExpiredHeldModifiers).
        releaseExpiredHeldModifiers()

        val meta = modifierState.metaState()
        val ok = sender.sendCharacter(ic, label, meta)

        // TASK 18, measured:
        //
        //   BROWSER target - the browser inserts the character ITSELF
        //   from the key event it receives. Adding commitText() on top
        //   inserts the character TWICE ("ww" instead of "w"). So for a
        //   browser the key event alone is correct and complete.
        //
        //   PLAIN ANDROID FIELD - the field does not derive text from a
        //   key event, so the character would never appear. There,
        //   commitText() is required.
        //
        // The two cannot both be satisfied at the same time, so the
        // target decides. The browser is this prototype's target, so it
        // wins where it matters and the field still works elsewhere.
        if (meta == 0 && !isBrowserTarget()) {
            val text = ScanCodes.textFor(label, modifierState.effectiveShift)
            if (text.isNotEmpty()) {
                ic.commitText(text, 1)
                Log.i(TAG, "Committed text '$text' for '$label' (non-browser target)")
            }
        }

        // The character has been delivered, so a STICKY modifier is used
        // up. A HELD modifier stays active (the finger is still down).
        if (modifierState.anyActive) {
            modifierState.consumeSticky()
            keyboardView?.let { view ->
                view.updateKeyVisual("Ctrl", modifierState.effectiveCtrl)
                view.updateKeyVisual("Shift", modifierState.effectiveShift)
                view.updateKeyVisual("Alt", modifierState.effectiveAlt)
            }
        }

        Log.i(TAG, "Character key '$label' sent (meta=$meta ok=$ok)")
    }

    private fun performDiagnosticA(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        // Experiment: Try to construct a 'physical' KeyEvent with scanCode=30 and deviceId=1
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = 30)
        val up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = 30)
        val successDown = ic.sendKeyEvent(down)
        val successUp = ic.sendKeyEvent(up)
        Log.i(TAG, "DiagnosticA performed: DOWN=$successDown, UP=$successUp")
    }

    /**
     * Builds a KeyEvent for a hardware-like key press.
     *
     * TASK 17 finding: the 10-argument overload of KeyEvent is
     *
     *   KeyEvent(downTime, eventTime, action, code, repeat, metaState,
     *            deviceId, scancode, flags, source)
     *
     * and every earlier diagnostic put the modifier mask into the
     * `flags` slot instead of the `metaState` slot, because those two
     * positional arguments were swapped. The event therefore reached the
     * application with metaState=0 and flags=12288, which is why
     * `ctrlKey` was always false in the browser.
     *
     * Java constructors do not expose their parameter names to Kotlin, so
     * named arguments are impossible here. The call below therefore uses
     * positional arguments in the CORRECT order and asserts the result,
     * so that a future swap fails loudly instead of silently.
     */
    private fun newKeyEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        keyCode: Int,
        scanCode: Int = 0,
        deviceId: Int = 1,
        metaState: Int = 0,
        flags: Int = 0,
        source: Int = InputDevice.SOURCE_KEYBOARD
    ): KeyEvent {
        // downTime, eventTime, action, code, repeat, metaState, deviceId,
        // scancode, flags, source
        val e = KeyEvent(
            downTime, eventTime, action, keyCode, 0,
            metaState, deviceId, scanCode, flags, source
        )
        check(e.metaState == metaState) {
            "KeyEvent metaState was not applied: expected=$metaState actual=${e.metaState}"
        }
        check(e.flags == flags) {
            "KeyEvent flags were not applied: expected=$flags actual=${e.flags}"
        }
        check(e.scanCode == scanCode) {
            "KeyEvent scanCode was not applied: expected=$scanCode actual=${e.scanCode}"
        }
        return e
    }

    /**
     * TASK 17 isolation experiments (Experiments B-E).
     *
     * Each variant changes exactly ONE field relative to the proven-good
     * "DiagA" baseline (deviceId=1, scanCode=30, source=SOURCE_KEYBOARD),
     * so the browser-side DOM KeyboardEvent tells us which field is decisive.
     */
    private fun performDiagnosticVariant(ic: InputConnection, variant: String) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()

        // Scan code for KEYCODE_A on a standard PC keyboard = 30 (0x1E).
        val scanCodeA = 30

        val down: KeyEvent
        val up: KeyEvent
        when (variant) {
            // B: same as A but scanCode = 0 (no hardware scan code).
            "B" -> {
                down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = 0)
                up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = 0)
            }
            // C: same as A but deviceId = 0 (virtual / no physical device).
            "C" -> {
                down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = scanCodeA, deviceId = 0)
                up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = scanCodeA, deviceId = 0)
            }
            // D: same as A but source = SOURCE_UNKNOWN (no SOURCE_KEYBOARD bit).
            "D" -> {
                down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = scanCodeA, source = InputDevice.SOURCE_UNKNOWN)
                up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = scanCodeA, source = InputDevice.SOURCE_UNKNOWN)
            }
            // E: 2-arg constructor (scanCode=0, deviceId=0, source=0) - the
            //    "naive" way. This is what the production Tab/Escape keys do.
            "E" -> {
                down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A)
                up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A)
            }
            // F: like A but the key-up is delayed by 300 ms - tests whether
            //    Firefox resolves the DOM `code` only when the key is released.
            "F" -> {
                down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = scanCodeA)
                up = newKeyEvent(downTime, eventTime + 300, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = scanCodeA)
            }
            // G: like A but the key-up is sent BEFORE the key-down is processed
            //    by the app (i.e. we send UP first) - sanity check on ordering.
            "G" -> {
                down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = scanCodeA)
                up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = scanCodeA)
            }
            else -> return
        }
        val successDown = ic.sendKeyEvent(down)
        val successUp = ic.sendKeyEvent(up)
        Log.i(TAG, "Diagnostic$variant performed: DOWN=$successDown, UP=$successUp " +
                "scan=${down.scanCode} dev=${down.deviceId} src=${down.source} flags=${down.flags} meta=${down.metaState}")
    }

    /**
     * TASK 17 Experiment H - the Ctrl+P success criterion.
     *
     * Sends KEYCODE_P with:
     *   - scanCode 25 (0x19) = the PC scan code for the P key
     *   - metaState = META_CTRL_ON | META_CTRL_LEFT_ON
     *   - source = SOURCE_KEYBOARD
     */
    private fun performDiagnosticCtrlP(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_P, scanCode = 25, metaState = meta)
        val up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_P, scanCode = 25, metaState = meta)
        val successDown = ic.sendKeyEvent(down)
        val successUp = ic.sendKeyEvent(up)
        Log.i(TAG, "DiagnosticH (Ctrl+P) performed: DOWN=$successDown, UP=$successUp meta=$meta")
    }

    /**
     * TASK 17 Experiment I - Ctrl+P the way a real keyboard does it:
     * send a real CTRL key-down event first, then P, then release P and CTRL.
     *
     * Scan codes (PC set 1):
     *   CTRL_LEFT = 29 (0x1D)
     *   P         = 25 (0x19)
     */
    private fun performDiagnosticCtrlPWithRealCtrl(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

        val ctrlDown = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = ctrlMeta)
        val ctrlUp = newKeyEvent(downTime, eventTime + 120, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = 0)

        val pDown = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_P, scanCode = 25, metaState = ctrlMeta)
        val pUp = newKeyEvent(downTime, eventTime + 20, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_P, scanCode = 25, metaState = ctrlMeta)

        val r1 = ic.sendKeyEvent(ctrlDown)
        val r2 = ic.sendKeyEvent(pDown)
        val r3 = ic.sendKeyEvent(pUp)
        val r4 = ic.sendKeyEvent(ctrlUp)
        Log.i(TAG, "DiagnosticI (real Ctrl+P) performed: ctrlDown=$r1 pDown=$r2 pUp=$r3 ctrlUp=$r4")
    }

    /**
     * TASK 17 Experiment J - send ONLY the key-down (no key-up).
     *
     * Tests whether Firefox resolves the DOM `code` on key release.
     * If the keydown alone already carries `code="KeyA"`, then Firefox's
     * behaviour is a key-release-resolution quirk rather than a missing
     * scan code.
     */
    private fun performDiagnosticDownOnly(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = 30)
        val r = ic.sendKeyEvent(down)
        Log.i(TAG, "DiagnosticJ (down only) performed: $r")
    }

    /**
     * TASK 17 Experiment K - like I, but with a real delay between the CTRL
     * key-down and the P key-down.
     *
     * GeckoView may need a turn of its event loop to record "Ctrl is down"
     * before the next key event is dispatched. Sending both events in the
     * same millisecond (experiment I) may race that state update.
     */
    private fun performDiagnosticCtrlPWithRealCtrlDelayed(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

        val ctrlDown = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = ctrlMeta)
        ic.sendKeyEvent(ctrlDown)

        // Give the app a chance to process the CTRL press first.
        try { Thread.sleep(120) } catch (e: InterruptedException) { }

        val pDown = newKeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_P, scanCode = 25, metaState = ctrlMeta)
        val pUp = newKeyEvent(downTime, SystemClock.uptimeMillis() + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_P, scanCode = 25, metaState = ctrlMeta)
        ic.sendKeyEvent(pDown)
        ic.sendKeyEvent(pUp)

        val ctrlUp = newKeyEvent(downTime, SystemClock.uptimeMillis() + 20, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = 0)
        ic.sendKeyEvent(ctrlUp)
        Log.i(TAG, "DiagnosticK (delayed Ctrl+P) performed")
    }

    /**
     * TASK 17 Experiment L - SHIFT+A.
     *
     * If `shiftKey` also comes through as false, Firefox ignores `metaState`
     * on IME-sourced events entirely. If it comes through as true, then
     * `metaState` IS honoured and the Ctrl problem is specific to how Ctrl
     * is tracked.
     */
    private fun performDiagnosticShiftA(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val meta = KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, scanCode = 30, metaState = meta)
        val up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, scanCode = 30, metaState = 0)
        ic.sendKeyEvent(down)
        ic.sendKeyEvent(up)
        Log.i(TAG, "DiagnosticL (Shift+A) performed meta=$meta")
    }

    /**
     * TASK 17 Experiment M - CTRL+F1.
     *
     * F1 is NOT handled by Android's TextKeyListener (it has no text
     * meaning), whereas A is. If `ctrlKey` comes through as true here but
     * false for Ctrl+A, then TextKeyListener.onKeyDown() is stripping the
     * metaState of printable keys.
     *
     * Scan code for F1 on a PC keyboard = 59 (0x3B).
     */
    private fun performDiagnosticCtrlF1(ic: InputConnection) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_F1, scanCode = 59, metaState = meta)
        val up = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_F1, scanCode = 59, metaState = meta)
        ic.sendKeyEvent(down)
        ic.sendKeyEvent(up)
        Log.i(TAG, "DiagnosticM (Ctrl+F1) performed meta=$meta")
    }

    /**
     * TASK 17 Experiment N/O/P - a FULL Ctrl+<key> shortcut, the way a
     * physical keyboard produces it:
     *
     *   1. CTRL key-down        (the browser sees Ctrl is now held)
     *   2. <key> key-down       (the browser runs the shortcut here)
     *   3. <key> key-up
     *   4. CTRL key-up
     *
     * This is deliberately different from DiagH, which only sets the
     * metaState on the <key> event and never sends a CTRL key event.
     * The question this answers is whether the browser PERFORMS the
     * shortcut (select-all / copy / paste) or merely reports the
     * modifier flag on the DOM event.
     *
     * PC scan codes: A=30 (0x1E), C=46 (0x2E), V=47 (0x2F).
     */
    private fun performDiagnosticCtrlShortcut(ic: InputConnection, keyCode: Int, scanCode: Int) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

        val ctrlDown = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = ctrlMeta)
        val keyDown = newKeyEvent(downTime, eventTime + 5, KeyEvent.ACTION_DOWN, keyCode, scanCode = scanCode, metaState = ctrlMeta)
        val keyUp = newKeyEvent(downTime, eventTime + 15, KeyEvent.ACTION_UP, keyCode, scanCode = scanCode, metaState = ctrlMeta)
        val ctrlUp = newKeyEvent(downTime, eventTime + 25, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, scanCode = 29, metaState = 0)

        ic.sendKeyEvent(ctrlDown)
        ic.sendKeyEvent(keyDown)
        ic.sendKeyEvent(keyUp)
        ic.sendKeyEvent(ctrlUp)
        Log.i(TAG, "Diagnostic Ctrl+<keyCode=$keyCode scan=$scanCode> performed")
    }

    /**
     * TASK 17 Experiment Q - Ctrl+<key> WITHOUT a separate CTRL key event.
     *
     * The modifier is only carried in the metaState of the <key> event.
     * This is the DiagH pattern applied to Ctrl+A. It is the cheaper
     * implementation, so the question is whether it is sufficient for
     * the browser to actually perform select-all.
     */
    private fun performDiagnosticCtrlShortcutNoRealCtrl(ic: InputConnection, keyCode: Int, scanCode: Int) {
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()
        val ctrlMeta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

        val keyDown = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, scanCode = scanCode, metaState = ctrlMeta)
        val keyUp = newKeyEvent(downTime, eventTime + 10, KeyEvent.ACTION_UP, keyCode, scanCode = scanCode, metaState = ctrlMeta)

        ic.sendKeyEvent(keyDown)
        ic.sendKeyEvent(keyUp)
        Log.i(TAG, "Diagnostic Ctrl+<keyCode=$keyCode scan=$scanCode> (no real CTRL event) performed")
    }

    private fun performTab(ic: InputConnection) {
        sender.sendKey(ic, "Tab")
    }

    private fun performEscape(ic: InputConnection) {
        sender.sendKey(ic, "Esc")
    }

    private fun performKeyEvent(ic: InputConnection, keyCode: Int) {
        // TASK 18: route the arrow / Home / End / PgUp / PgDn keys through
        // the hardware path too, so they carry a real PC scan code and the
        // browser reports a proper DOM `code` instead of "".
        val label = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> "◄"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "►"
            KeyEvent.KEYCODE_DPAD_UP -> "▲"
            KeyEvent.KEYCODE_DPAD_DOWN -> "▼"
            KeyEvent.KEYCODE_MOVE_HOME -> "Home"
            KeyEvent.KEYCODE_MOVE_END -> "End"
            KeyEvent.KEYCODE_PAGE_UP -> "PgUp"
            KeyEvent.KEYCODE_PAGE_DOWN -> "PgDn"
            else -> ""
        }
        if (label.isNotEmpty()) {
            sender.sendKey(ic, label)
        } else {
            val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            val successDown = ic.sendKeyEvent(down)
            val successUp = ic.sendKeyEvent(up)
            Log.i(TAG, "Key $keyCode performed: DOWN=$successDown, UP=$successUp")
        }
    }

    private fun performEnter(ic: InputConnection) {
        val editorInfo = currentInputEditorInfo
        val action = editorInfo.imeOptions and EditorInfo.IME_MASK_ACTION

        if (action != EditorInfo.IME_ACTION_UNSPECIFIED && action != EditorInfo.IME_ACTION_NONE) {
            val success = ic.performEditorAction(action)
            Log.i(TAG, "Editor action $action performed: $success")
        } else {
            // TASK 18: use the hardware path so the browser reports
            // code="Enter" instead of "".
            sender.sendKey(ic, "Enter")
        }
    }

    private fun performBackspace(ic: InputConnection) {
        val selected = ic.getSelectedText(0)
        if (selected != null && selected.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            val before = ic.getTextBeforeCursor(2, 0)
            if (before != null && before.isNotEmpty()) {
                if (before.length >= 2 && Character.isSurrogatePair(before[before.length - 2], before[before.length - 1])) {
                    ic.deleteSurroundingText(2, 0)
                } else {
                    ic.deleteSurroundingText(1, 0)
                }
            }
        }
    }

    private fun performDelete(ic: InputConnection) {
        val selected = ic.getSelectedText(0)
        if (selected != null && selected.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            val after = ic.getTextAfterCursor(2, 0)
            if (after != null && after.isNotEmpty()) {
                if (after.length >= 2 && Character.isSurrogatePair(after[0], after[1])) {
                    ic.deleteSurroundingText(0, 2)
                } else {
                    ic.deleteSurroundingText(0, 1)
                }
            }
        }
    }
}
