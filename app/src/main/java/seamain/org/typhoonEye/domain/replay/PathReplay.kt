package seamain.org.typhoonEye.domain.replay

import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection

/**
 * Shared playhead for one storm.
 *
 * Map markers, the detail timeline, play, and the scrubber all read [selection].
 * Play and scrub move only through existing observed points. Selecting a forecast
 * point pauses. Switching storm or leaving the page pauses and drops the selection
 * so the next storm cannot inherit an index.
 *
 * This does not invent positions between observations.
 */
data class PathReplayState(
    /** Storm this playhead belongs to. A different id must not reuse the selection. */
    val stormId: String? = null,
    val selection: TrackSelection? = null,
    val playing: Boolean = false,
    /**
     * Slider index into the observed list. Equals [selection] index while the
     * selection is observed. Stays put when a forecast point is selected, so the
     * next play resumes on an observation.
     */
    val observedIndex: Int = 0,
    val observedCount: Int = 0,
    val forecastCount: Int = 0
) {
    val sliderMax: Int get() = (observedCount - 1).coerceAtLeast(0)
}

/**
 * Selection for [stormId] only. A playhead bound to another storm is hidden so the
 * first frame after a switch cannot highlight the previous typhoon.
 */
fun PathReplayState.forTyphoon(stormId: String): PathReplayState =
    if (this.stormId == stormId) this else PathReplayState()

class PathReplay {

    private var state = PathReplayState()
    private var boundId: String? = null

    fun snapshot(): PathReplayState = state

    /**
     * Attach this controller to [stormId]. A different id pauses and clears the
     * selection. The same id keeps a still-valid selection and a running playhead.
     * With no selection, the slider parks on the latest observation.
     */
    fun bind(stormId: String, observedCount: Int, forecastCount: Int): PathReplayState {
        val observed = observedCount.coerceAtLeast(0)
        val forecast = forecastCount.coerceAtLeast(0)
        val switched = boundId != null && boundId != stormId
        if (switched || boundId == null) {
            boundId = stormId
            state = PathReplayState(
                stormId = stormId,
                selection = null,
                playing = false,
                observedIndex = (observed - 1).coerceAtLeast(0),
                observedCount = observed,
                forecastCount = forecast
            )
            return state
        }
        val kept = state.selection?.takeIf { selection ->
            when (selection.kind) {
                TrackPointKind.Observed -> selection.index in 0 until observed
                TrackPointKind.Forecast -> selection.index in 0 until forecast
            }
        }
        val playing = state.playing && kept?.kind == TrackPointKind.Observed && observed > 1
        val observedIndex = when {
            kept?.kind == TrackPointKind.Observed -> kept.index
            kept?.kind == TrackPointKind.Forecast && state.observedIndex in 0 until observed ->
                state.observedIndex
            kept == null -> (observed - 1).coerceAtLeast(0)
            state.observedIndex in 0 until observed -> state.observedIndex
            else -> (observed - 1).coerceAtLeast(0)
        }
        state = PathReplayState(
            stormId = stormId,
            selection = kept,
            playing = playing,
            observedIndex = observedIndex,
            observedCount = observed,
            forecastCount = forecast
        )
        return state
    }

    /** Tap on the map or the detail timeline. Forecast taps pause. */
    fun select(selection: TrackSelection): PathReplayState {
        val valid = when (selection.kind) {
            TrackPointKind.Observed -> selection.index in 0 until state.observedCount
            TrackPointKind.Forecast -> selection.index in 0 until state.forecastCount
        }
        if (!valid) return state
        state = when (selection.kind) {
            TrackPointKind.Observed -> state.copy(
                selection = selection,
                observedIndex = selection.index
            )
            TrackPointKind.Forecast -> state.copy(
                selection = selection,
                playing = false
            )
        }
        return state
    }

    /**
     * Start playback on the observed list. A forecast selection is replaced by the
     * observed playhead. The last observation restarts at the first so a finished
     * replay can be watched again. One observation has nothing to traverse.
     */
    fun play(): PathReplayState {
        if (state.playing) return state
        if (state.observedCount <= 0) {
            state = state.copy(playing = false)
            return state
        }
        if (state.observedCount == 1) {
            state = state.copy(
                selection = TrackSelection(TrackPointKind.Observed, 0),
                observedIndex = 0,
                playing = false
            )
            return state
        }
        val cursor = when (state.selection?.kind) {
            TrackPointKind.Observed -> state.selection!!.index
            else -> state.observedIndex
        }.coerceIn(0, state.observedCount - 1)
        val start = if (cursor >= state.observedCount - 1) 0 else cursor
        state = state.copy(
            selection = TrackSelection(TrackPointKind.Observed, start),
            observedIndex = start,
            playing = true
        )
        return state
    }

    fun pause(): PathReplayState {
        if (!state.playing) return state
        state = state.copy(playing = false)
        return state
    }

    /**
     * Slider drag. Only observed indices. Pauses so the ticker cannot move the
     * same selection while the finger owns it. Play continues from this point.
     */
    fun scrub(observedIndex: Int): PathReplayState {
        if (state.observedCount <= 0) return state
        val index = observedIndex.coerceIn(0, state.observedCount - 1)
        state = state.copy(
            selection = TrackSelection(TrackPointKind.Observed, index),
            observedIndex = index,
            playing = false
        )
        return state
    }

    /**
     * One playback step, to the next existing observation. Stops on the last
     * observation. Never steps into the forecast list and never synthesizes a point.
     */
    fun advance(): PathReplayState {
        if (!state.playing) return state
        if (state.selection?.kind == TrackPointKind.Forecast || state.observedCount <= 1) {
            state = state.copy(playing = false)
            return state
        }
        val next = state.observedIndex + 1
        if (next !in 0 until state.observedCount) {
            state = state.copy(playing = false)
            return state
        }
        state = state.copy(
            selection = TrackSelection(TrackPointKind.Observed, next),
            observedIndex = next,
            playing = true
        )
        return state
    }

    /** Detail route left the screen. Playback stops and the selection is dropped. */
    fun leave(): PathReplayState {
        boundId = null
        state = PathReplayState(playing = false)
        return state
    }
}
