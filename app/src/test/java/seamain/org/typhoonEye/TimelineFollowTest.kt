package seamain.org.typhoonEye

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.domain.replay.timelineFollowIndex

/**
 * The timeline follows the shared selection whether or not playback is running.
 * A finger drag on the list is the only reason to skip that scroll.
 */
class TimelineFollowTest {

    @Test
    fun pausedSelectionChange_followsWhenTheFingerIsNotDragging() {
        val scrubbed = TrackSelection(TrackPointKind.Observed, 1)
        assertEquals(
            2,
            timelineFollowIndex(
                selection = scrubbed,
                listKind = TrackPointKind.Observed,
                pointCount = 4,
                userDragInProgress = false
            )
        )
        val tappedForecast = TrackSelection(TrackPointKind.Forecast, 0)
        assertEquals(
            0,
            timelineFollowIndex(
                selection = tappedForecast,
                listKind = TrackPointKind.Forecast,
                pointCount = 3,
                userDragInProgress = false
            )
        )
    }

    @Test
    fun userDrag_skipsFollow() {
        assertNull(
            timelineFollowIndex(
                selection = TrackSelection(TrackPointKind.Observed, 0),
                listKind = TrackPointKind.Observed,
                pointCount = 4,
                userDragInProgress = true
            )
        )
    }

    @Test
    fun otherListOrMissingPoint_doesNotFollow() {
        assertNull(
            timelineFollowIndex(
                selection = TrackSelection(TrackPointKind.Forecast, 0),
                listKind = TrackPointKind.Observed,
                pointCount = 4,
                userDragInProgress = false
            )
        )
        assertNull(
            timelineFollowIndex(
                selection = TrackSelection(TrackPointKind.Observed, 5),
                listKind = TrackPointKind.Observed,
                pointCount = 4,
                userDragInProgress = false
            )
        )
        assertNull(
            timelineFollowIndex(
                selection = null,
                listKind = TrackPointKind.Observed,
                pointCount = 4,
                userDragInProgress = false
            )
        )
    }
}
