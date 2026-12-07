package pro.dockhand.mobile.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLayoutModeTest {

    @Test
    fun compactBelowLargeBreakpoint() {
        assertEquals(AppLayoutMode.COMPACT, AppLayoutMode.forWidth(599.dp))
        assertEquals(AppLayoutMode.COMPACT, AppLayoutMode.forWidth(320.dp))
        assertEquals(AppLayoutMode.COMPACT, AppLayoutMode.forWidth(0.dp))
    }

    @Test
    fun largeAtAndAboveBreakpoint() {
        assertEquals(AppLayoutMode.LARGE, AppLayoutMode.forWidth(600.dp))
        assertEquals(AppLayoutMode.LARGE, AppLayoutMode.forWidth(1024.dp))
    }

    @Test
    fun headerIsStackedBelowInlineThreshold() {
        assertEquals(HeaderLayoutMode.STACKED, HeaderLayoutMode.forWidth(419.dp))
        assertEquals(HeaderLayoutMode.STACKED, HeaderLayoutMode.forWidth(360.dp))
    }

    @Test
    fun headerIsInlineAtAndAboveThreshold() {
        assertEquals(HeaderLayoutMode.INLINE, HeaderLayoutMode.forWidth(420.dp))
        assertEquals(HeaderLayoutMode.INLINE, HeaderLayoutMode.forWidth(600.dp))
        assertEquals(HeaderLayoutMode.INLINE, HeaderLayoutMode.forWidth(840.dp))
    }

    @Test
    fun inlineHeaderCoversEveryLargeWindow() {
        // Large windows must never fall back to the scrolling breadcrumb.
        assertEquals(
            HeaderLayoutMode.INLINE,
            HeaderLayoutMode.forWidth(AppLayoutMode.LARGE_WIDTH)
        )
    }
}
