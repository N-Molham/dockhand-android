package pro.dockhand.mobile.ui

import androidx.compose.ui.input.key.Key

enum class ShortcutAction {
    DASHBOARD,
    CONTAINERS,
    STACKS,
    IMAGES,
    REFRESH,
    SETTINGS,
    CLOSE_OVERLAY
}

object KeyboardShortcuts {

    fun actionFor(key: Key, ctrl: Boolean, esc: Boolean): ShortcutAction? {
        if (esc) return ShortcutAction.CLOSE_OVERLAY
        if (!ctrl) return null
        return when (key) {
            Key.One, Key.NumPad1 -> ShortcutAction.DASHBOARD
            Key.Two, Key.NumPad2 -> ShortcutAction.CONTAINERS
            Key.Three, Key.NumPad3 -> ShortcutAction.STACKS
            Key.Four, Key.NumPad4 -> ShortcutAction.IMAGES
            Key.R -> ShortcutAction.REFRESH
            Key.Comma -> ShortcutAction.SETTINGS
            else -> null
        }
    }
}
