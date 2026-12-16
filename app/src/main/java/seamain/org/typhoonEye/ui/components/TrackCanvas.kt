package seamain.org.typhoonEye.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import seamain.org.typhoonEye.R
import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.domain.model.TyphoonPoint
import seamain.org.typhoonEye.domain.model.UserLocation
import seamain.org.typhoonEye.domain.replay.trackDrawModel
import seamain.org.typhoonEye.ui.util.MapBasemap
import seamain.org.typhoonEye.ui.util.WindRadiiKm
import seamain.org.typhoonEye.ui.util.intensityColor
import seamain.org.typhoonEye.ui.util.resolveIntensity
import seamain.org.typhoonEye.ui.util.unwrapLng
import seamain.org.typhoonEye.ui.util.windCircleRing
import seamain.org.typhoonEye.ui.util.windRadii10
import seamain.org.typhoonEye.ui.util.windRadii12
import seamain.org.typhoonEye.ui.util.windRadii7

private val Wind7Color = Color(0xFFF9A825)
private val Wind10Color = Color(0xFFFF8A65)
private val Wind12Color = Color(0xFFEF5350)

@Composable
fun TrackMapCard(
    history: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>,
    modifier: Modifier = Modifier,
    userLocation: UserLocation? = null,
    mapBasemap: MapBasemap = MapBasemap.Auto,
    selection: TrackSelection? = null,
    onSelectPoint: (TrackSelection) -> Unit = {}
) {
    val historyColor = MaterialTheme.colorScheme.primary
    val forecastColor = MaterialTheme.colorScheme.tertiary
    val youColor = MaterialTheme.colorScheme.secondary
    val current = trackDrawModel(history, forecast, selection).focus
    val hasWind = current?.let {
        it.windRadii7() != null || it.windRadii10() != null || it.windRadii12() != null
    } == true
    val hasYou = userLocation?.isValid == true

    Card(
        modifier = modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(R.string.track_map_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = when {
                    hasYou -> stringResource(R.string.track_map_hint_with_you)
                    hasWind -> stringResource(R.string.track_map_hint_with_wind)
                    else -> stringResource(R.string.track_map_hint_no_wind)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (history.isEmpty() && forecast.isEmpty()) {
                    Text(
                        text = stringResource(R.string.track_no_data),
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    TyphoonTrackMap(
                        history = history,
                        forecast = forecast,
                        historyColor = historyColor,
                        forecastColor = forecastColor,
                        userLocation = userLocation,
                        preferredBasemap = mapBasemap,
                        selection = selection,
                        onSelectPoint = onSelectPoint,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = historyColor, label = stringResource(R.string.legend_history))
                Spacer(modifier = Modifier.width(12.dp))
                LegendDot(color = forecastColor, label = stringResource(R.string.legend_forecast))
                if (hasYou) {
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot(color = youColor, label = stringResource(R.string.legend_you))
                }
                if (hasWind) {
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot(color = Wind7Color, label = stringResource(R.string.wind_radius_7))
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot(color = Wind10Color, label = stringResource(R.string.wind_radius_10))
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot(color = Wind12Color, label = stringResource(R.string.wind_radius_12))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Offline / preview schematic projection — used when MapLibre is unavailable. */
@Composable
fun TrackCanvas(
    history: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>,
    modifier: Modifier = Modifier,
    historyColor: Color = Color(0xFF4FC3F7),
    forecastColor: Color = Color(0xFF00838F),
    selection: TrackSelection? = null,
    onSelectPoint: (TrackSelection) -> Unit = {}
) {
    val all = history + forecast
    if (all.isEmpty()) return
    val draw = trackDrawModel(history, forecast, selection)
    val historyState = rememberUpdatedState(history)
    val forecastState = rememberUpdatedState(forecast)
    val selectionState = rememberUpdatedState(selection)
    val onSelectState = rememberUpdatedState(onSelectPoint)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                val hit = hitTestTrack(
                    tap = offset,
                    canvasSize = Size(size.width.toFloat(), size.height.toFloat()),
                    history = historyState.value,
                    forecast = forecastState.value,
                    selection = selectionState.value
                )
                if (hit != null) onSelectState.value(hit)
            }
        }
    ) {
        val current = draw.focus
        val project = trackProjector(size, history, forecast, current)
        val windRings = buildList {
            current?.let { c ->
                c.windRadii7()?.let { add(Wind7Color to it) }
                c.windRadii10()?.let { add(Wind10Color to it) }
                c.windRadii12()?.let { add(Wind12Color to it) }
            }
        }

        fun drawWind(radii: WindRadiiKm, color: Color) {
            if (current == null) return
            val ring = windCircleRing(current.lat, current.lng, radii)
            if (ring.size < 3) return
            val path = Path()
            val first = project(ring.first().first, ring.first().second)
            path.moveTo(first.x, first.y)
            for (i in 1 until ring.size) {
                val p = project(ring[i].first, ring[i].second)
                path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path = path, color = color.copy(alpha = 0.18f))
            drawPath(
                path = path,
                color = color.copy(alpha = 0.8f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Largest wind circle first.
        windRings.forEach { (color, radii) -> drawWind(radii, color) }

        fun drawPolyline(points: List<TyphoonPoint>, color: Color, dashed: Boolean) {
            if (points.size < 2) return
            val path = Path()
            val first = project(points.first().lat, points.first().lng)
            path.moveTo(first.x, first.y)
            for (i in 1 until points.size) {
                val p = project(points[i].lat, points[i].lng)
                path.lineTo(p.x, p.y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = if (dashed) {
                        PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
                    } else null
                )
            )
        }

        if (history.isNotEmpty() && forecast.isNotEmpty()) {
            val a = project(history.last().lat, history.last().lng)
            val b = project(forecast.first().lat, forecast.first().lng)
            drawLine(
                color = forecastColor.copy(alpha = 0.45f),
                start = a,
                end = b,
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            )
        }

        // Solid line is observations only. Forecast stays dashed and is not appended.
        drawPolyline(draw.observedLine, historyColor, dashed = false)
        drawPolyline(draw.forecastLine, forecastColor, dashed = true)

        val highlightObserved = when (selection?.kind) {
            TrackPointKind.Observed -> selection.index
            TrackPointKind.Forecast -> -1
            null -> history.lastIndex
        }
        val highlightForecast = if (selection?.kind == TrackPointKind.Forecast) selection.index else -1

        history.forEachIndexed { index, point ->
            val o = project(point.lat, point.lng)
            val level = resolveIntensity(point.strong, point.power)
            val c = intensityColor(level)
            val currentPoint = index == highlightObserved
            val radius = if (currentPoint) 10f else 5f
            drawCircle(color = c.copy(alpha = 0.25f), radius = radius + 6f, center = o)
            drawCircle(color = c, radius = radius, center = o)
            if (currentPoint) {
                drawCircle(color = Color.White, radius = 3.5f, center = o)
            }
        }

        forecast.forEachIndexed { index, point ->
            val o = project(point.lat, point.lng)
            val level = resolveIntensity(point.strong, point.power)
            val c = if (level.rank > 0) intensityColor(level) else forecastColor
            val currentPoint = index == highlightForecast
            val radius = if (currentPoint) 10f else 4.5f
            drawCircle(color = c.copy(alpha = 0.9f), radius = radius, center = o)
            drawCircle(
                color = Color.White.copy(alpha = if (currentPoint) 1f else 0.7f),
                radius = if (currentPoint) 3.5f else 1.8f,
                center = o
            )
        }
    }
}

/** Shared projection for drawing and tap hit-testing. Wind bounds follow [focus] only. */
internal fun trackProjector(
    size: Size,
    history: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>,
    focus: TyphoonPoint?
): (Double, Double) -> Offset {
    val all = history + forecast
    val pad = 12f
    val refLng = (history.lastOrNull() ?: forecast.firstOrNull())?.lng
    fun lngOf(lng: Double): Double = refLng?.let { unwrapLng(lng, it) } ?: lng

    var minLat = all.minOf { it.lat }
    var maxLat = all.maxOf { it.lat }
    var minLng = all.minOf { lngOf(it.lng) }
    var maxLng = all.maxOf { lngOf(it.lng) }
    if (focus != null) {
        listOfNotNull(focus.windRadii7(), focus.windRadii10(), focus.windRadii12()).forEach { radii ->
            windCircleRing(focus.lat, focus.lng, radii, stepsPerQuadrant = 8).forEach { (lat, lng) ->
                minLat = minOf(minLat, lat)
                maxLat = maxOf(maxLat, lat)
                minLng = minOf(minLng, lngOf(lng))
                maxLng = maxOf(maxLng, lngOf(lng))
            }
        }
    }
    val latSpan = (maxLat - minLat).coerceAtLeast(0.5)
    val lngSpan = (maxLng - minLng).coerceAtLeast(0.5)
    return { lat, lng ->
        val x = pad + ((lngOf(lng) - minLng) / lngSpan * (size.width - pad * 2)).toFloat()
        val y = pad + ((maxLat - lat) / latSpan * (size.height - pad * 2)).toFloat()
        Offset(x, y)
    }
}

/** Nearest existing point within [slopPx]. Forecast wins an exact tie because it is drawn on top. */
internal fun hitTestTrack(
    tap: Offset,
    canvasSize: Size,
    history: List<TyphoonPoint>,
    forecast: List<TyphoonPoint>,
    selection: TrackSelection?,
    slopPx: Float = 28f
): TrackSelection? {
    if (canvasSize.width <= 0f || canvasSize.height <= 0f) return null
    if (history.isEmpty() && forecast.isEmpty()) return null
    val focus = trackDrawModel(history, forecast, selection).focus
    val project = trackProjector(canvasSize, history, forecast, focus)
    val slopSq = slopPx * slopPx
    var best: TrackSelection? = null
    var bestDist = slopSq
    history.forEachIndexed { index, point ->
        val delta = project(point.lat, point.lng) - tap
        val dist = delta.x * delta.x + delta.y * delta.y
        if (dist < bestDist) {
            bestDist = dist
            best = TrackSelection(TrackPointKind.Observed, index)
        }
    }
    forecast.forEachIndexed { index, point ->
        val delta = project(point.lat, point.lng) - tap
        val dist = delta.x * delta.x + delta.y * delta.y
        if (dist <= bestDist) {
            bestDist = dist
            best = TrackSelection(TrackPointKind.Forecast, index)
        }
    }
    return best
}
