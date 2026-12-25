package org.ocsigram.lite.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HideOnScrollTrackerTest {
    @Test
    fun hidesAfterForwardDistanceAndShowsAfterReverseDistance() {
        val tracker = HideOnScrollTracker(hideDistancePx = 16f, showDistancePx = 48f)
        assertEquals(null, tracker.onScrolled(10f, atBottom = false))
        assertEquals(true, tracker.onScrolled(6f, atBottom = false))
        assertEquals(false, tracker.onScrolled(-48f, atBottom = false))
    }

    @Test
    fun atBottomAlwaysShows() {
        val tracker = HideOnScrollTracker(hideDistancePx = 16f, showDistancePx = 48f)
        assertEquals(false, tracker.onScrolled(100f, atBottom = true))
    }
}
