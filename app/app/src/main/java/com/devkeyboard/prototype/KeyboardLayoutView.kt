package com.devkeyboard.prototype

import android.content.Context
import android.graphics.Color
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Developer Keyboard UI (Task 15).
 * 
 * Supports modifier keys (Ctrl, Shift, Alt) with sticky and hold modes.
 */
class KeyboardLayoutView(
    context: Context,
    private val onKeyClick: (String) -> Unit,
    private val onModifierInteraction: (String, Boolean, Boolean, Boolean) -> Unit // label, isHeld, isTap, cancelled
) : LinearLayout(context) {

    private companion object {
        const val TAG = "DevKeyboard"
        const val TAP_TIMEOUT = 200 // ms
    }

    init {
        val screenWidth = context.resources.displayMetrics.widthPixels
        Log.i(TAG, "Screen width: $screenWidth")
        layoutParams = LayoutParams(screenWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#121212"))
        setPadding(4, 4, 4, 4)

        // Helper to create buttons
        fun addKey(parent: LinearLayout, label: String, fixedWidthDp: Int, heightDp: Int, weight: Float = 0f, isModifier: Boolean = false, isActionable: Boolean = false) {
            parent.addView(createKeyButton(context, label, fixedWidthDp, heightDp, weight, isModifier, isActionable))
        }

        // Layout rows
        val fRow1 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 2) } }
        listOf("Esc", "F1", "F2", "F3", "F4", "F5", "F6").forEach { addKey(fRow1, it, 0, 32, 1f) }
        addView(fRow1)
        
        val fRow2 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 4) } }
        listOf("F7", "F8", "F9", "F10", "F11", "F12").forEach { addKey(fRow2, it, 0, 32, 1f) }
        addView(fRow2)

        val numRow = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 4) } }
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { addKey(numRow, it, 0, 38, 1f, isActionable = true) }
        addKey(numRow, "⌫", 0, 38, 1.2f, isActionable = true)
        addView(numRow)

        val r1 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 4) } }
        addKey(r1, "Tab", 0, 38, 1.2f, isActionable = true)
        listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P").forEach { addKey(r1, it, 0, 38, 1f, isActionable = true) }
        addKey(r1, "Del", 0, 38, 1.2f, isActionable = true)
        addView(r1)

        val r2 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 4) } }
        addKey(r2, "Ctrl", 0, 38, 1.3f, isModifier = true, isActionable = true)
        listOf("A", "S", "D", "F", "G", "H", "J", "K", "L").forEach { addKey(r2, it, 0, 38, 1f, isActionable = true) }
        addKey(r2, "Enter", 0, 38, 1.5f, isActionable = true)
        addView(r2)

        val r3 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 4) } }
        addKey(r3, "Shift", 0, 38, 1.4f, isModifier = true, isActionable = true)
        listOf("Z", "X", "C", "V", "B", "N", "M").forEach { addKey(r3, it, 0, 38, 1f, isActionable = true) }
        addKey(r3, "Alt", 0, 38, 1.3f, isModifier = true, isActionable = true)
        addKey(r3, "▲", 0, 38, 1f, isActionable = true)
        addView(r3)

        val r4 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        listOf("DiagA", "Home", "PgUp", "Space", "PgDn", "End", "◄", "▼", "►").forEach { addKey(r4, it, 0, 38, if(it == "Space") 3.5f else 1f, isActionable = true) }
        addView(r4)

        // TASK 17 diagnostic row - isolated from the production keys.
        // Two lines so all 13 diagnostic variants stay legible and
        // individually tappable (a single line of 13 squeezed keys
        // cannot be hit reliably on a 320 px wide screen).
        val diagRow = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        listOf("DiagA", "DiagB", "DiagC", "DiagD", "DiagE", "DiagF", "DiagG").forEach { addKey(diagRow, it, 0, 26, 1f, isActionable = true) }
        addView(diagRow)

        val diagRow2 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        listOf("DiagH", "DiagI", "DiagJ", "DiagK", "DiagL", "DiagM").forEach { addKey(diagRow2, it, 0, 26, 1f, isActionable = true) }
        addView(diagRow2)

        val diagRow3 = LinearLayout(context).apply { orientation = HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        listOf("DiagN", "DiagO", "DiagP", "DiagQ").forEach { addKey(diagRow3, it, 0, 26, 1f, isActionable = true) }
        addView(diagRow3)
    }

    private fun createKeyButton(context: Context, label: String, fixedWidthDp: Int, heightDp: Int, weight: Float = 0f, isModifier: Boolean = false, isActionable: Boolean = false): TextView {
        val density = context.resources.displayMetrics.density
        val widthPx = if (fixedWidthDp > 0) (fixedWidthDp * density).toInt() else 0
        val heightPx = (heightDp * density).toInt()

        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11f
            gravity = Gravity.CENTER
            setBackgroundColor(if (isModifier) Color.parseColor("#3a3a3a") else Color.parseColor("#2a2a2a"))
            setTag(label)

            if (isActionable) {
                if (isModifier) {
                    var lastDownTime = 0L
                    setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                lastDownTime = System.currentTimeMillis()
                                onModifierInteraction(label, true, false, false)
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                                val isTap = (System.currentTimeMillis() - lastDownTime) < TAP_TIMEOUT
                                onModifierInteraction(label, false, isTap, false)
                                true
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                // TASK 18: a CANCEL does not necessarily
                                // mean the user let go of the modifier - it
                                // is also what the system sends when
                                // ANOTHER pointer is pressed elsewhere
                                // (e.g. the user taps a character key while
                                // still holding Ctrl).
                                //
                                // Clearing the held state here would make
                                // the very next character lose the
                                // modifier, which is exactly the behaviour
                                // a physical keyboard does NOT have.
                                // The modifier therefore stays held until
                                // an explicit UP arrives.
                                onModifierInteraction(label, false, false, true)
                                true
                            }
                            else -> false
                        }
                    }
                } else {
                    setOnClickListener {
                        Log.i(TAG, "Key clicked: $label")
                        onKeyClick(label)
                    }
                }
            }
            layoutParams = if (weight > 0f) LinearLayout.LayoutParams(0, heightPx, weight).apply { setMargins(1, 1, 1, 1) } 
                           else LinearLayout.LayoutParams(widthPx, heightPx).apply { setMargins(1, 1, 1, 1) }
        }
    }

    fun updateKeyVisual(label: String, isActive: Boolean) {
        val button = findViewWithTag<TextView>(label)
        button?.setBackgroundColor(if (isActive) Color.parseColor("#505050") else Color.parseColor("#3a3a3a"))
    }

    /**
     * TASK 18: report the SCREEN position of every key.
     *
     * The keyboard's rows move up and down depending on the height of the
     * page above them, so a test harness cannot use hard-coded
     * coordinates. This dumps the real position of every key, which the
     * harness reads with `adb shell dumpsys`/logcat to tap the right one.
     *
     * Format: KEYPOS <label> <centreX> <centreY>
     */
    fun dumpKeyPositions() {
        val loc = IntArray(2)
        val out = StringBuilder()
        for (i in 0 until childCount) {
            val row = getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until row.childCount) {
                val key = row.getChildAt(j) as? TextView ?: continue
                val label = key.text?.toString() ?: continue
                // getLocationOnScreen() gives the position in the SCREEN's
                // coordinate space, which is what a test harness needs.
                key.getLocationOnScreen(loc)
                val x = loc[0] + key.width / 2
                val y = loc[1] + key.height / 2
                out.append("KEYPOS ").append(label).append(' ')
                    .append(x).append(' ').append(y).append('\n')
            }
        }
        Log.i(TAG, "KEYPOSITIONS\n$out")
    }

    private val windowScreenLoc = IntArray(2)

    /**
     * TASK 18: report the key positions again whenever the layout
     * changes. The keyboard's rows move up and down depending on the
     * height of the page above them, so a one-off dump goes stale.
     */
    fun installPositionReporter() {
        addOnLayoutChangeListener { _, left, top, right, bottom,
                                   oldLeft, oldTop, oldRight, oldBottom ->
            if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                dumpKeyPositions()
            }
        }
    }
}
