package pro.dockhand.mobile.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePolicyTest {

    @Test
    fun dynamicColorRequiresOptInAndAndroidTwelve() {
        assertTrue(DockhandThemePolicy.useDynamicColor(true, 31))
        assertTrue(DockhandThemePolicy.useDynamicColor(true, 36))
        assertFalse(DockhandThemePolicy.useDynamicColor(false, 36))
        assertFalse(DockhandThemePolicy.useDynamicColor(true, 30))
    }
}
