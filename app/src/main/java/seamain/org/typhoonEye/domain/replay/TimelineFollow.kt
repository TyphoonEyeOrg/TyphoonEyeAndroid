package seamain.org.typhoonEye.domain.replay

import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection

/**
 * Display index of [selection] in a timeline list, or null when the list should
 * stay put.
 *
 * Playback being paused does not suppress this. The only skip is a finger drag
 * already in progress on the list. History lists are newest-first, so an observed
 * index is mapped from the end. The returned index is the point row, before the
 * section header the timeline places at position 0.
 */
fun timelineFollowIndex(
    selection: TrackSelection?,
    listKind: TrackPointKind,
    pointCount: Int,
    userDragInProgress: Boolean
): Int? {
    if (userDragInProgress) return null
    val selected = selection ?: return null
    if (selected.kind != listKind || pointCount <= 0) return null
    val displayIndex = if (listKind == TrackPointKind.Forecast) {
        selected.index
    } else {
        pointCount - 1 - selected.index
    }
    return displayIndex.takeIf { it in 0 until pointCount }
}
