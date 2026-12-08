package seamain.org.typhoonEye.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import seamain.org.typhoonEye.R
import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.replay.PathReplayState

/**
 * Play, pause, and the observed-point scrubber. This is a transport control for
 * the existing map and detail timeline, not a second timeline.
 */
@Composable
fun PathPlaybackBar(
    state: PathReplayState,
    observedTimeLabel: String?,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onScrub: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.observedCount <= 0) return
    val playCd = stringResource(R.string.path_replay_play)
    val pauseCd = stringResource(R.string.path_replay_pause)
    val sliderCd = stringResource(R.string.path_replay_slider)
    val position = stringResource(
        R.string.path_replay_position,
        state.observedIndex + 1,
        state.observedCount
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (state.playing) onPause() else onPlay() }) {
                Icon(
                    imageVector = if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.playing) pauseCd else playCd
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = observedTimeLabel ?: position,
                    style = MaterialTheme.typography.labelLarge
                )
                if (observedTimeLabel != null) {
                    Text(
                        text = position,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.selection?.kind == TrackPointKind.Forecast) {
                    Text(
                        text = stringResource(R.string.path_replay_forecast_selected),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (state.observedCount > 1) {
                    Slider(
                        value = state.observedIndex.coerceIn(0, state.sliderMax).toFloat(),
                        onValueChange = { raw ->
                            val index = raw.roundToInt()
                            if (index != state.observedIndex) onScrub(index)
                        },
                        valueRange = 0f..state.sliderMax.toFloat(),
                        steps = (state.observedCount - 2).coerceAtLeast(0),
                        modifier = Modifier.semantics { contentDescription = sliderCd }
                    )
                }
            }
        }
    }
}
