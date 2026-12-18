package seamain.org.typhoonEye.domain.model

/**
 * Which list a selected track point belongs to.
 *
 * Observed (实况) and forecast (预报) are different lists. The same timestamp can
 * appear on both, so a selection is never identified by time alone.
 */
enum class TrackPointKind {
    /** An observation that was reported. Playback only walks this list. */
    Observed,

    /** A forecast point. Never drawn or replayed as if it had been observed. */
    Forecast
}

/**
 * One existing point on a typhoon, by list and index into that list.
 * Indices are not timestamps and are not interpolated.
 */
data class TrackSelection(
    val kind: TrackPointKind,
    val index: Int
)

/** The point this selection names, or null when the index is outside that list. */
fun TrackSelection.pointIn(
    observed: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>
): TyphoonPoint? = when (kind) {
    TrackPointKind.Observed -> observed.getOrNull(index)
    TrackPointKind.Forecast -> forecast.getOrNull(index)
}
