package com.devkeyboard.prototype

/**
 * Pure Kotlin helper for mapping keyboard key labels to committed text strings (Task 08/09).
 * Contains no Android framework dependencies, making it fully unit-testable.
 */
object KeyMapper {
    fun getMappedText(label: String): String {
        return when (label) {
            "Space" -> " "
            in "A".."Z" -> label.lowercase()
            in "0".."9" -> label
            else -> "" // Inactive or special keys (handled in service)
        }
    }
}
