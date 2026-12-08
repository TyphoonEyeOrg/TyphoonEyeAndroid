package seamain.org.typhoonEye.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.domain.replay.PathReplay
import seamain.org.typhoonEye.domain.replay.PathReplayState

/** Delay between observed points while path playback is running. */
internal const val PATH_REPLAY_STEP_MS = 800L

/** Token that matches no visit. A dispose before [PathReplayViewModel.bind] uses it. */
internal const val PATH_REPLAY_UNBOUND_TOKEN = 0

/**
 * Owns [PathReplay] for the detail page. The map and the existing timeline read
 * [state]; they do not keep a second playhead.
 */
@HiltViewModel
class PathReplayViewModel @Inject constructor() : ViewModel() {

    private val replay = PathReplay()
    private val _state = MutableStateFlow(PathReplayState())
    val state: StateFlow<PathReplayState> = _state.asStateFlow()

    /** Visible for tests that advance virtual time. */
    internal var stepMs: Long = PATH_REPLAY_STEP_MS

    /** Playback coroutine. Tests assert it is cancelled when play must stop. */
    internal var playJob: Job? = null
        private set

    /**
     * Identifies the current visit. [leave] ignores any other token, so a detail
     * page that disposes after a newer storm has bound cannot wipe that storm.
     */
    private var generation = PATH_REPLAY_UNBOUND_TOKEN

    /**
     * Bind [stormId] and return the token [leave] must present. A new storm, or a
     * bind after [leave], issues a new token. A reload of the same storm keeps it.
     */
    fun bind(stormId: String, observedCount: Int, forecastCount: Int): Int {
        val previousStorm = replay.snapshot().stormId
        val next = replay.bind(stormId, observedCount, forecastCount)
        if (previousStorm != next.stormId) generation += 1
        publish(next)
        return generation
    }

    fun select(selection: TrackSelection) {
        publish(replay.select(selection))
    }

    fun play() {
        val next = replay.play()
        _state.value = next
        if (next.playing) startTicker() else stopTicker()
    }

    fun pause() {
        publish(replay.pause())
    }

    fun scrub(observedIndex: Int) {
        publish(replay.scrub(observedIndex))
    }

    /**
     * Leave the visit that received [token] from [bind]. A stale token, including
     * one from a detail page a deep link already replaced, does nothing.
     */
    fun leave(token: Int) {
        if (token != generation) return
        publish(replay.leave())
    }

    private fun publish(next: PathReplayState) {
        _state.value = next
        if (!next.playing) stopTicker()
    }

    private fun startTicker() {
        playJob?.cancel()
        playJob = viewModelScope.launch {
            while (isActive) {
                delay(stepMs)
                if (!replay.snapshot().playing) break
                val next = replay.advance()
                _state.value = next
                if (!next.playing) break
            }
        }
    }

    private fun stopTicker() {
        playJob?.cancel()
        playJob = null
    }
}
