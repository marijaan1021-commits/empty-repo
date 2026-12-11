package com.devkeyboard.observer

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * TASK 17 diagnostic observer.
 *
 * A plain Activity whose only job is to report, to logcat, the raw
 * [KeyEvent] objects that the focused window actually receives.
 *
 * The browser experiments could not localise where the `metaState` of an
 * IME-injected key event is lost, because both GeckoView and Chromium
 * rewrite the event before it reaches the DOM. This Activity sits below
 * both: it logs the event in `dispatchKeyEvent`, which is the very first
 * framework-level callback after the event leaves the IME.
 *
 * Nothing here is part of the production keyboard. It is a separate
 * package (`com.devkeyboard.observer`) in a separate Gradle module
 * (`:observer`), so it cannot affect `:app` in any way.
 */
class ObserverActivity : Activity() {

    private companion object {
        const val TAG = "KeyObserver"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        val header = TextView(this).apply {
            text = "TASK 17 observer\n(tap the field, then use the IME)"
            textSize = 14f
        }
        root.addView(header)

        val field = EditText(this).apply {
            setSingleLine(false)
            hint = "focus me"
            // Give it focus so the IME attaches and the window receives keys.
            requestFocus()
        }
        root.addView(field)

        setContentView(root)
        field.requestFocus()

        Log.i(TAG, "ObserverActivity created")
    }

    /**
     * Logs every key event that reaches the window, before any widget
     * consumes it. This is the first framework-level callback on the
     * app side of the IME -> app boundary.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        Log.i(
            TAG,
            "dispatch action=${event.action} " +
                "keyCode=${event.keyCode} " +
                "metaState=${event.metaState} " +
                "scanCode=${event.scanCode} " +
                "source=${event.source} " +
                "deviceId=${event.deviceId} " +
                "flags=${event.flags} " +
                "repeat=${event.repeatCount} " +
                "ctrlOn=${event.isCtrlPressed} " +
                "shiftOn=${event.isShiftPressed} " +
                "altOn=${event.isAltPressed} " +
                "unicode=${event.unicodeChar}"
        )
        return super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        Log.i(TAG, "windowFocus=$hasFocus")
    }
}
