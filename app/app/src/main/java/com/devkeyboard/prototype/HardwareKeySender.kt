package com.devkeyboard.prototype

import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.inputmethod.InputConnection

/**
 * TASK 18: the production key path.
 *
 * Everything the browser sees comes from here. The rules, established by
 * TASK 17:
 *
 *   1. A browser's DOM `KeyboardEvent.code` is derived from the PC scan
 *      code of the `KeyEvent`. Without a scan code the DOM event carries
 *      `code=""` (the DiagB negative control).
 *
 *   2. A browser's DOM `KeyboardEvent.ctrlKey` / `shiftKey` / `altKey`
 *      come from the `metaState` of the `KeyEvent`, and only from there.
 *
 *   3. The browser ACTS on key-**down** (that is where Ctrl+A selects and
 *      Ctrl+C copies). A real keyboard therefore sends a down/up pair,
 *      and so does this class.
 *
 *   4. `commitText()` can never produce a keyboard event at all - it only
 *      inserts text. It is therefore NOT used for character keys. It is
 *      still used for Backspace/Delete, which are text operations, not key
 *      events.
 *
 * The modifier handling follows the physical keyboard model:
 *
 *   - The user taps Ctrl. Nothing is sent yet - the keyboard WAITS for a
 *     character (this is the requested "Ctrl should wait for a char"
 *     behaviour).
 *   - The user taps A. A single key-down/key-up pair is sent whose
 *     `metaState` carries Ctrl, so the browser sees `ctrlKey=true` and
 *     runs Ctrl+A.
 *   - The sticky modifier is then consumed (cleared), so the next
 *     character is plain.
 *   - If the user taps Shift as well, the mask carries Ctrl AND Shift,
 *     so the browser sees both.
 *   - If the user HOLDS Ctrl (finger down) instead of tapping it, the
 *     modifier stays active for every character until the finger is
 *     lifted.
 */
class HardwareKeySender(private val tag: String) {

    private companion object {
        /** Gap between the key-down and the key-up of one key press. */
        const val PRESS_MS = 10L
    }

    /**
     * Sends one character key as a hardware-style down/up pair.
     *
     * @param metaState the modifier mask that must be visible to the app
     * @return true when both events were accepted
     */
    fun sendCharacter(
        ic: InputConnection,
        label: String,
        metaState: Int
    ): Boolean {
        val keyCode = ScanCodes.keyCodeFor(label)
        val scanCode = ScanCodes.forLabel(label)
        if (keyCode == 0 || scanCode == 0) {
            Log.w(tag, "sendCharacter: no scan code for '$label' (keyCode=$keyCode scan=$scanCode)")
            return false
        }
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()

        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, scanCode, metaState)
        val up = newKeyEvent(downTime, eventTime + PRESS_MS, KeyEvent.ACTION_UP, keyCode, scanCode, metaState)

        val r1 = ic.sendKeyEvent(down)
        val r2 = ic.sendKeyEvent(up)
        Log.i(
            tag,
            "sendCharacter '$label': keyCode=$keyCode scan=$scanCode meta=$metaState DOWN=$r1 UP=$r2"
        )
        return r1 && r2
    }

    /**
     * Sends a non-character key (Tab, Escape, arrows, F-keys, Enter...).
     *
     * These have no text meaning, so the metaState still matters for the
     * browser's modifier flags, but they never consume a sticky modifier.
     */
    fun sendKey(
        ic: InputConnection,
        label: String,
        metaState: Int = 0
    ): Boolean {
        val keyCode = ScanCodes.keyCodeFor(label)
        val scanCode = ScanCodes.forLabel(label)
        if (keyCode == 0) {
            Log.w(tag, "sendKey: unknown key '$label'")
            return false
        }
        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis()

        // A key with no PC scan code still gets a usable event; the DOM
        // `code` will then be empty, which is exactly what a physical
        // keyboard without that key would report.
        val down = newKeyEvent(downTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, scanCode, metaState)
        val up = newKeyEvent(downTime, eventTime + PRESS_MS, KeyEvent.ACTION_UP, keyCode, scanCode, metaState)

        val r1 = ic.sendKeyEvent(down)
        val r2 = ic.sendKeyEvent(up)
        Log.i(tag, "sendKey '$label': keyCode=$keyCode scan=$scanCode meta=$metaState DOWN=$r1 UP=$r2")
        return r1 && r2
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
        metaState: Int = 0,
        deviceId: Int = 1,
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
}
