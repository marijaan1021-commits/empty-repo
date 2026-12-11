package com.devkeyboard.prototype

import android.view.KeyEvent

/**
 * Modifier state for the developer keyboard (Task 15).
 * Tracks independent sticky and held states for modifiers.
 *
 * TASK 18: this now also knows how to express itself as an Android
 * `metaState` mask, because that is the only way a browser learns that
 * Ctrl/Shift/Alt are down. The mask is computed per key event, so
 * Ctrl+Shift+P simply ORs both modifier pairs together.
 */
data class ModifierState(
    var stickyCtrl: Boolean = false, var heldCtrl: Boolean = false,
    var stickyShift: Boolean = false, var heldShift: Boolean = false,
    var stickyAlt: Boolean = false, var heldAlt: Boolean = false
) {
    val effectiveCtrl: Boolean get() = stickyCtrl || heldCtrl
    val effectiveShift: Boolean get() = stickyShift || heldShift
    val effectiveAlt: Boolean get() = stickyAlt || heldAlt

    /**
     * The Android `metaState` mask describing the currently active modifiers.
     *
     * Both the "on" bit and the "left" bit are set, exactly like the
     * physical keyboard: `META_CTRL_ON | META_CTRL_LEFT_ON`.
     *
     * An empty state is 0 - which is also what a plain letter key needs.
     */
    fun metaState(): Int {
        var m = 0
        if (effectiveCtrl) m = m or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (effectiveShift) m = m or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        if (effectiveAlt) m = m or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        return m
    }

    /** True when at least one modifier is active. */
    val anyActive: Boolean get() = effectiveCtrl || effectiveShift || effectiveAlt

    /**
     * Clears the STICKY modifiers only, leaving held ones alone.
     *
     * TASK 18 semantics: a sticky modifier is consumed by the next
     * character key. A HELD modifier stays active for as long as the key
     * is physically down, so it must not be cleared here.
     */
    fun consumeSticky() {
        stickyCtrl = false
        stickyShift = false
        stickyAlt = false
    }
}
