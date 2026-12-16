package seamain.org.typhoonEye.domain.replay

import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.domain.model.TyphoonPoint
import seamain.org.typhoonEye.domain.model.pointIn

/**
 * What the map is allowed to draw for one frame.
 *
 * [observedLine] is the reported observations, unchanged. [forecastLine] stays a
 * separate list. Nothing is inserted between observations, and forecast points are
 * not appended onto the observed line.
 *
 * [focus] is the selected point, or the latest observation when nothing is selected.
 * Wind radii must be read from [focus] only — a missing radius is not copied from
 * another time.
 */
data class TrackDrawModel(
    val observedLine: List<TyphoonPoint>,
    val forecastLine: List<TyphoonPoint>,
    val focus: TyphoonPoint?,
    val focusKind: TrackPointKind?
)

fun trackDrawModel(
    observed: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>,
    selection: TrackSelection?
): TrackDrawModel {
    val selected = selection?.pointIn(observed, forecast)
    val focus = selected ?: observed.lastOrNull()
    val focusKind = when {
        selected != null -> selection.kind
        focus != null -> TrackPointKind.Observed
        else -> null
    }
    return TrackDrawModel(
        observedLine = observed,
        forecastLine = forecast,
        focus = focus,
        focusKind = focusKind
    )
}
