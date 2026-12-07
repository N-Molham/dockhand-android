package pro.dockhand.mobile.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window-size driven shell layout.
 *
 * 600dp mirrors the Material window-size-class breakpoint between compact
 * (phones) and expanded (tablets, foldables unfolded, large freeform windows).
 * Keeping the decision in a pure function makes it testable without a device.
 */
enum class AppLayoutMode {
    COMPACT,
    LARGE;

    companion object {
        val LARGE_WIDTH: Dp = 600.dp

        /** Widest column for primary lists on large screens; keeps lines readable. */
        val CONTENT_MAX_WIDTH: Dp = 900.dp

        fun forWidth(maxWidth: Dp): AppLayoutMode =
            if (maxWidth >= LARGE_WIDTH) LARGE else COMPACT
    }
}

/**
 * Header picker arrangement.
 *
 * Above the threshold both pickers fit on one row and no horizontal scrolling
 * is needed; below it the compact breadcrumb scrolls like the phone layout.
 */
enum class HeaderLayoutMode {
    STACKED,
    INLINE;

    companion object {
        val INLINE_WIDTH: Dp = 420.dp

        fun forWidth(width: Dp): HeaderLayoutMode =
            if (width >= INLINE_WIDTH) INLINE else STACKED
    }
}
