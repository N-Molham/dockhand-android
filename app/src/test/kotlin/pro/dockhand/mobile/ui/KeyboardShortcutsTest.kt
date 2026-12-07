package pro.dockhand.mobile.ui

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyboardShortcutsTest {

    @Test
    fun ctrlNumberKeysSwitchTabs() {
        assertEquals(ShortcutAction.DASHBOARD, KeyboardShortcuts.actionFor(Key.One, ctrl = true, esc = false))
        assertEquals(ShortcutAction.CONTAINERS, KeyboardShortcuts.actionFor(Key.Two, ctrl = true, esc = false))
        assertEquals(ShortcutAction.STACKS, KeyboardShortcuts.actionFor(Key.Three, ctrl = true, esc = false))
        assertEquals(ShortcutAction.IMAGES, KeyboardShortcuts.actionFor(Key.Four, ctrl = true, esc = false))
    }

    @Test
    fun ctrlNumberPadKeysSwitchTabs() {
        assertEquals(ShortcutAction.DASHBOARD, KeyboardShortcuts.actionFor(Key.NumPad1, ctrl = true, esc = false))
        assertEquals(ShortcutAction.CONTAINERS, KeyboardShortcuts.actionFor(Key.NumPad2, ctrl = true, esc = false))
        assertEquals(ShortcutAction.STACKS, KeyboardShortcuts.actionFor(Key.NumPad3, ctrl = true, esc = false))
        assertEquals(ShortcutAction.IMAGES, KeyboardShortcuts.actionFor(Key.NumPad4, ctrl = true, esc = false))
    }

    @Test
    fun ctrlRArefreshes() {
        assertEquals(ShortcutAction.REFRESH, KeyboardShortcuts.actionFor(Key.R, ctrl = true, esc = false))
    }

    @Test
    fun ctrlCommaOpensSettings() {
        assertEquals(ShortcutAction.SETTINGS, KeyboardShortcuts.actionFor(Key.Comma, ctrl = true, esc = false))
    }

    @Test
    fun escapeClosesOverlay() {
        assertEquals(ShortcutAction.CLOSE_OVERLAY, KeyboardShortcuts.actionFor(Key.Escape, ctrl = false, esc = true))
        assertEquals(ShortcutAction.CLOSE_OVERLAY, KeyboardShortcuts.actionFor(Key.A, ctrl = true, esc = true))
    }

    @Test
    fun plainTypingIsNeverConsumed() {
        assertNull(KeyboardShortcuts.actionFor(Key.One, ctrl = false, esc = false))
        assertNull(KeyboardShortcuts.actionFor(Key.R, ctrl = false, esc = false))
        assertNull(KeyboardShortcuts.actionFor(Key.Comma, ctrl = false, esc = false))
        assertNull(KeyboardShortcuts.actionFor(Key.Spacebar, ctrl = false, esc = false))
    }

    @Test
    fun unassignedCtrlKeysAreIgnored() {
        assertNull(KeyboardShortcuts.actionFor(Key.Q, ctrl = true, esc = false))
        assertNull(KeyboardShortcuts.actionFor(Key.Five, ctrl = true, esc = false))
    }
}
