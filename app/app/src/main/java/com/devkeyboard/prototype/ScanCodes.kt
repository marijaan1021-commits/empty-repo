package com.devkeyboard.prototype

import android.view.KeyEvent

/**
 * PC (set 1) scan codes and the Android key codes they pair with.
 *
 * TASK 18: the production keyboard now sends real hardware-style key
 * events, so every key needs a PC scan code. The scan code is the single
 * decisive field for a browser's DOM `KeyboardEvent.code`:
 *
 *   - with a correct scan code -> code="KeyA", "KeyP", "Digit1", ...
 *   - with scan code 0        -> code=""   (the DiagB negative control)
 *
 * The values below are the IBM PC/AT set-1 make/break codes, which is what
 * a physical PC keyboard sends and what Chromium/Firefox translate into
 * DOM `code` values.
 *
 * Pure Kotlin + android.view.KeyEvent only, so it stays unit-testable.
 */
object ScanCodes {

    // --- Letters -----------------------------------------------------------
    // A = 0x1E = 30 ... Z = 0x2C = 44, but the letters are NOT contiguous
    // in scan-code space: the keyboard layout is QWERTY, not alphabetical.
    // The table below is the real QWERTY scan-code order.
    private const val A = 30   // 0x1E
    private const val B = 48   // 0x30
    private const val C = 46   // 0x2E
    private const val D = 32   // 0x20
    private const val E = 18   // 0x12
    private const val F = 33   // 0x21
    private const val G = 34   // 0x22
    private const val H = 35   // 0x23
    private const val I = 23   // 0x17
    private const val J = 36   // 0x24
    private const val K = 37   // 0x25
    private const val L = 38   // 0x26
    private const val M = 50   // 0x32
    private const val N = 49   // 0x31
    private const val O = 24   // 0x18
    private const val P = 25   // 0x19
    private const val Q = 16   // 0x10
    private const val R = 19   // 0x13
    private const val S = 31   // 0x1F
    private const val T = 20   // 0x14
    private const val U = 22   // 0x16
    private const val V = 47   // 0x2F
    private const val W = 17   // 0x11
    private const val X = 45   // 0x2D
    private const val Y = 21   // 0x15
    private const val Z = 44   // 0x2C

    // --- Digits (top row) --------------------------------------------------
    private const val D1 = 2    // 0x02  "1"
    private const val D2 = 3    // 0x03  "2"
    private const val D3 = 4    // 0x04  "3"
    private const val D4 = 5    // 0x05  "4"
    private const val D5 = 6    // 0x06  "5"
    private const val D6 = 7    // 0x07  "6"
    private const val D7 = 8    // 0x08  "7"
    private const val D8 = 9    // 0x09  "8"
    private const val D9 = 10   // 0x0A  "9"
    private const val D0 = 11   // 0x0B  "0"

    // --- Function keys -----------------------------------------------------
    private const val F1 = 59   // 0x3B
    private const val F2 = 60   // 0x3C
    private const val F3 = 61   // 0x3D
    private const val F4 = 62   // 0x3E
    private const val F5 = 63   // 0x3F
    private const val F6 = 64   // 0x40
    private const val F7 = 65   // 0x41
    private const val F8 = 66   // 0x42
    private const val F9 = 67   // 0x43
    private const val F10 = 68  // 0x44
    private const val F11 = 87  // 0x57
    private const val F12 = 88  // 0x58

    // --- Modifiers and specials -------------------------------------------
    private const val LSHIFT = 42   // 0x2A
    private const val LCTRL = 29    // 0x1D
    private const val LALT = 56     // 0x38
    private const val SPACE = 57    // 0x39
    private const val ENTER = 28    // 0x1C
    private const val TAB = 15      // 0x0F
    private const val ESC = 1       // 0x01
    private const val BKSP = 14     // 0x0E
    private const val DEL = 83      // 0x53
    private const val HOME = 74     // 0x4A
    private const val END = 77      // 0x4D
    private const val PGUP = 73     // 0x49
    private const val PGDN = 81     // 0x51
    private const val LEFT = 75     // 0x4B
    private const val UP = 72       // 0x48
    private const val RIGHT = 77    // 0x4D - note: same as END in set 1
    private const val DOWN = 80     // 0x50

    /**
     * The PC scan code for a keyboard label, or 0 when the label has no
     * PC scan code (in which case the caller must not pretend otherwise).
     */
    fun forLabel(label: String): Int = when (label) {
        "A" -> A;  "B" -> B;  "C" -> C;  "D" -> D;  "E" -> E
        "F" -> F;  "G" -> G;  "H" -> H;  "I" -> I;  "J" -> J
        "K" -> K;  "L" -> L;  "M" -> M;  "N" -> N;  "O" -> O
        "P" -> P;  "Q" -> Q;  "R" -> R;  "S" -> S;  "T" -> T
        "U" -> U;  "V" -> V;  "W" -> W;  "X" -> X;  "Y" -> Y
        "Z" -> Z
        "0" -> D0; "1" -> D1; "2" -> D2; "3" -> D3; "4" -> D4
        "5" -> D5; "6" -> D6; "7" -> D7; "8" -> D8; "9" -> D9
        "F1" -> F1; "F2" -> F2; "F3" -> F3; "F4" -> F4
        "F5" -> F5; "F6" -> F6; "F7" -> F7; "F8" -> F8
        "F9" -> F9; "F10" -> F10; "F11" -> F11; "F12" -> F12
        "Shift" -> LSHIFT
        "Ctrl" -> LCTRL
        "Alt" -> LALT
        "Space" -> SPACE
        "Enter" -> ENTER
        "Tab" -> TAB
        "Esc" -> ESC
        "⌫" -> BKSP
        "Del" -> DEL
        "Home" -> HOME
        "End" -> END
        "PgUp" -> PGUP
        "PgDn" -> PGDN
        "◄" -> LEFT
        "►" -> RIGHT
        "▲" -> UP
        "▼" -> DOWN
        else -> 0
    }

    /**
     * The Android key code for a keyboard label, or 0 when unknown.
     */
    fun keyCodeFor(label: String): Int = when (label) {
        "A" -> KeyEvent.KEYCODE_A;   "B" -> KeyEvent.KEYCODE_B
        "C" -> KeyEvent.KEYCODE_C;   "D" -> KeyEvent.KEYCODE_D
        "E" -> KeyEvent.KEYCODE_E;   "F" -> KeyEvent.KEYCODE_F
        "G" -> KeyEvent.KEYCODE_G;   "H" -> KeyEvent.KEYCODE_H
        "I" -> KeyEvent.KEYCODE_I;   "J" -> KeyEvent.KEYCODE_J
        "K" -> KeyEvent.KEYCODE_K;   "L" -> KeyEvent.KEYCODE_L
        "M" -> KeyEvent.KEYCODE_M;   "N" -> KeyEvent.KEYCODE_N
        "O" -> KeyEvent.KEYCODE_O;   "P" -> KeyEvent.KEYCODE_P
        "Q" -> KeyEvent.KEYCODE_Q;   "R" -> KeyEvent.KEYCODE_R
        "S" -> KeyEvent.KEYCODE_S;   "T" -> KeyEvent.KEYCODE_T
        "U" -> KeyEvent.KEYCODE_U;   "V" -> KeyEvent.KEYCODE_V
        "W" -> KeyEvent.KEYCODE_W;   "X" -> KeyEvent.KEYCODE_X
        "Y" -> KeyEvent.KEYCODE_Y;   "Z" -> KeyEvent.KEYCODE_Z
        "0" -> KeyEvent.KEYCODE_0;   "1" -> KeyEvent.KEYCODE_1
        "2" -> KeyEvent.KEYCODE_2;   "3" -> KeyEvent.KEYCODE_3
        "4" -> KeyEvent.KEYCODE_4;   "5" -> KeyEvent.KEYCODE_5
        "6" -> KeyEvent.KEYCODE_6;   "7" -> KeyEvent.KEYCODE_7
        "8" -> KeyEvent.KEYCODE_8;   "9" -> KeyEvent.KEYCODE_9
        "F1" -> KeyEvent.KEYCODE_F1; "F2" -> KeyEvent.KEYCODE_F2
        "F3" -> KeyEvent.KEYCODE_F3; "F4" -> KeyEvent.KEYCODE_F4
        "F5" -> KeyEvent.KEYCODE_F5; "F6" -> KeyEvent.KEYCODE_F6
        "F7" -> KeyEvent.KEYCODE_F7; "F8" -> KeyEvent.KEYCODE_F8
        "F9" -> KeyEvent.KEYCODE_F9; "F10" -> KeyEvent.KEYCODE_F10
        "F11" -> KeyEvent.KEYCODE_F11; "F12" -> KeyEvent.KEYCODE_F12
        "Shift" -> KeyEvent.KEYCODE_SHIFT_LEFT
        "Ctrl" -> KeyEvent.KEYCODE_CTRL_LEFT
        "Alt" -> KeyEvent.KEYCODE_ALT_LEFT
        "Space" -> KeyEvent.KEYCODE_SPACE
        "Enter" -> KeyEvent.KEYCODE_ENTER
        "Tab" -> KeyEvent.KEYCODE_TAB
        "Esc" -> KeyEvent.KEYCODE_ESCAPE
        "⌫" -> KeyEvent.KEYCODE_DEL
        "Del" -> KeyEvent.KEYCODE_FORWARD_DEL
        "Home" -> KeyEvent.KEYCODE_MOVE_HOME
        "End" -> KeyEvent.KEYCODE_MOVE_END
        "PgUp" -> KeyEvent.KEYCODE_PAGE_UP
        "PgDn" -> KeyEvent.KEYCODE_PAGE_DOWN
        "◄" -> KeyEvent.KEYCODE_DPAD_LEFT
        "►" -> KeyEvent.KEYCODE_DPAD_RIGHT
        "▲" -> KeyEvent.KEYCODE_DPAD_UP
        "▼" -> KeyEvent.KEYCODE_DPAD_DOWN
        else -> 0
    }

    /**
     * The text a key inserts when no modifier is active. Shift is applied
     * by the caller (see [TextFor]).
     */
    fun textFor(label: String): String = when (label) {
        "Space" -> " "
        in "A".."Z" -> label.lowercase()
        in "0".."9" -> label
        else -> ""
    }

    /**
     * The text a key inserts with the given modifiers active.
     *
     * Shift turns a letter into its upper-case form and moves the digit
     * row onto the US symbols row - exactly like a US PC keyboard:
     *
     *   1 -> !   2 -> @   3 -> #   4 -> $   5 -> %   6 -> ^   7 -> &
     *   8 -> *   9 -> (   0 -> )
     */
    fun textFor(label: String, shift: Boolean): String {
        if (!shift) return textFor(label)
        return when (label) {
            in "A".."Z" -> label
            "1" -> "!"; "2" -> "@"; "3" -> "#"; "4" -> "$"; "5" -> "%"
            "6" -> "^"; "7" -> "&"; "8" -> "*"; "9" -> "("; "0" -> ")"
            else -> textFor(label)
        }
    }
}
