package seamain.org.typhoonEye

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.domain.model.TyphoonPoint
import seamain.org.typhoonEye.domain.replay.PathReplay
import seamain.org.typhoonEye.domain.replay.forTyphoon
import seamain.org.typhoonEye.domain.replay.trackDrawModel

/**
 * TYP-15 playhead. Kind is explicit: the same timestamp on 实况 and 预报 is not
 * the same selection. Play and scrub walk existing observations only.
 */
class PathReplayTest {

    @Test
    fun selectionKind_isNotTimestamp() {
        val sharedTime = "2026-07-10 14:00"
        val observed = point(sharedTime, lat = 10.0)
        val forecast = point(sharedTime, lat = 20.0)
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 1, forecastCount = 1)

        val observedSelection = replay.select(TrackSelection(TrackPointKind.Observed, 0)).selection
        val forecastSelection = replay.select(TrackSelection(TrackPointKind.Forecast, 0)).selection

        assertEquals(sharedTime, observed.time)
        assertEquals(sharedTime, forecast.time)
        assertNotEquals(observedSelection, forecastSelection)
        assertEquals(TrackPointKind.Observed, observedSelection?.kind)
        assertEquals(TrackPointKind.Forecast, forecastSelection?.kind)
        assertEquals(0, observedSelection?.index)
        assertEquals(0, forecastSelection?.index)
    }

    @Test
    fun playAndScrub_traverseObservedPointsOnly() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 3)
        // Slider parks on the latest observation. Play restarts from the first.
        val started = replay.play()
        assertTrue(started.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), started.selection)

        val walked = mutableListOf(started.selection)
        var guard = 0
        while (replay.snapshot().playing && guard++ < 10) {
            walked += replay.advance().selection
        }

        assertEquals(
            listOf(0, 1, 2, 3, 3),
            walked.map { it?.index }
        )
        assertTrue(walked.all { it?.kind == TrackPointKind.Observed })
        assertFalse(replay.snapshot().playing)
        assertEquals(3, replay.snapshot().observedIndex)
        assertEquals(4, replay.snapshot().observedCount)

        val scrubbed = replay.scrub(1)
        assertEquals(TrackSelection(TrackPointKind.Observed, 1), scrubbed.selection)
        assertFalse(scrubbed.playing)

        val clamped = replay.scrub(99)
        assertEquals(TrackSelection(TrackPointKind.Observed, 3), clamped.selection)
        assertEquals(TrackPointKind.Observed, clamped.selection?.kind)
    }

    @Test
    fun selectingObservedWhilePlaying_keepsTheSamePlayheadKind() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 2)
        replay.play()
        val moved = replay.select(TrackSelection(TrackPointKind.Observed, 2))
        assertTrue(moved.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 2), moved.selection)
        val next = replay.advance()
        assertEquals(TrackSelection(TrackPointKind.Observed, 3), next.selection)
    }

    @Test
    fun playResumesFromScrubbedObservedPoint() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 2)
        replay.scrub(1)
        val resumed = replay.play()
        assertEquals(TrackSelection(TrackPointKind.Observed, 1), resumed.selection)
        assertTrue(resumed.playing)
        val next = replay.advance()
        assertEquals(TrackSelection(TrackPointKind.Observed, 2), next.selection)
    }

    @Test
    fun selectingForecast_pausesAndDoesNotAdvanceIntoForecast() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 2)
        replay.scrub(1)
        replay.play()
        assertTrue(replay.snapshot().playing)

        val paused = replay.select(TrackSelection(TrackPointKind.Forecast, 1))
        assertFalse(paused.playing)
        assertEquals(TrackSelection(TrackPointKind.Forecast, 1), paused.selection)
        assertEquals(1, paused.observedIndex)

        val stayed = replay.advance()
        assertEquals(TrackSelection(TrackPointKind.Forecast, 1), stayed.selection)
        assertFalse(stayed.playing)

        val resumed = replay.play()
        assertEquals(TrackPointKind.Observed, resumed.selection?.kind)
        assertEquals(1, resumed.selection?.index)
        assertTrue(resumed.playing)
    }

    @Test
    fun invalidForecastIndex_isIgnored() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 3, forecastCount = 1)
        replay.select(TrackSelection(TrackPointKind.Observed, 1))
        val ignored = replay.select(TrackSelection(TrackPointKind.Forecast, 4))
        assertEquals(TrackSelection(TrackPointKind.Observed, 1), ignored.selection)
    }

    @Test
    fun switchingTyphoon_pausesAndClearsSelection() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 2)
        replay.play()
        assertTrue(replay.snapshot().playing)

        val switched = replay.bind("NP_2610", observedCount = 3, forecastCount = 1)
        assertFalse(switched.playing)
        assertNull(switched.selection)
        assertEquals(2, switched.observedIndex)
        assertEquals(3, switched.observedCount)
        assertEquals(1, switched.forecastCount)
    }

    @Test
    fun sameTyphoonReload_keepsObservedPlayhead() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 1)
        replay.play()
        replay.advance()
        val reloaded = replay.bind("NP_2609", observedCount = 5, forecastCount = 2)
        assertTrue(reloaded.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 1), reloaded.selection)
        assertEquals(5, reloaded.observedCount)
    }

    @Test
    fun sameTyphoonReload_shorterTrackStopsOutOfRangePlayhead() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 1)
        replay.play()
        repeat(3) { replay.advance() }
        assertEquals(3, replay.snapshot().observedIndex)
        assertTrue(replay.snapshot().playing)

        val reloaded = replay.bind("NP_2609", observedCount = 2, forecastCount = 0)
        assertFalse(reloaded.playing)
        assertNull(reloaded.selection)
        assertEquals(1, reloaded.observedIndex)
        assertEquals(2, reloaded.observedCount)
    }

    @Test
    fun forTyphoon_hidesAnotherStormsPlayhead() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 1)
        val playing = replay.play()
        assertEquals("NP_2609", playing.stormId)
        assertEquals(playing, playing.forTyphoon("NP_2609"))

        val hidden = playing.forTyphoon("NP_2610")
        assertNull(hidden.stormId)
        assertNull(hidden.selection)
        assertFalse(hidden.playing)
        assertEquals(0, hidden.observedCount)
    }

    @Test
    fun leavingPage_pausesAndDropsSelection() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 4, forecastCount = 2)
        replay.play()
        val left = replay.leave()
        assertFalse(left.playing)
        assertNull(left.selection)
        assertEquals(0, left.observedCount)

        val next = replay.bind("NP_2610", observedCount = 2, forecastCount = 0)
        assertFalse(next.playing)
        assertNull(next.selection)
    }

    @Test
    fun singleObservation_doesNotInventSteps() {
        val replay = PathReplay()
        replay.bind("NP_2609", observedCount = 1, forecastCount = 4)
        val played = replay.play()
        assertFalse(played.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), played.selection)
        val stayed = replay.advance()
        assertEquals(0, stayed.observedIndex)
        assertEquals(TrackPointKind.Observed, stayed.selection?.kind)
    }

    @Test
    fun drawModel_keepsForecastOffTheObservedLine_andUsesThatPointsWind() {
        val sharedTime = "2026-07-10 14:00"
        val early = point(sharedTime, lat = 10.0, radius7 = "")
        val later = point("2026-07-11 14:00", lat = 12.0, radius7 = "100|90|80|70")
        val forecast = point(sharedTime, lat = 20.0, radius7 = "999|999|999|999")
        val observed = listOf(early, later)

        val atEarly = trackDrawModel(observed, listOf(forecast), TrackSelection(TrackPointKind.Observed, 0))
        assertEquals(observed, atEarly.observedLine)
        assertEquals(listOf(forecast), atEarly.forecastLine)
        assertSame(early, atEarly.focus)
        assertEquals(TrackPointKind.Observed, atEarly.focusKind)
        assertEquals("", atEarly.focus?.radius7)
        assertNotEquals(later.radius7, atEarly.focus?.radius7)

        val atForecast = trackDrawModel(observed, listOf(forecast), TrackSelection(TrackPointKind.Forecast, 0))
        assertEquals(2, atForecast.observedLine.size)
        assertTrue(atForecast.observedLine.none { it.lat == forecast.lat })
        assertEquals(listOf(forecast), atForecast.forecastLine)
        assertSame(forecast, atForecast.focus)
        assertEquals(TrackPointKind.Forecast, atForecast.focusKind)

        val atLatest = trackDrawModel(observed, listOf(forecast), selection = null)
        assertSame(later, atLatest.focus)
        assertEquals(TrackPointKind.Observed, atLatest.focusKind)
        assertEquals(observed, atLatest.observedLine)
    }

    private fun point(time: String, lat: Double, radius7: String = ""): TyphoonPoint =
        TyphoonPoint(
            time = time,
            lat = lat,
            lng = 130.0,
            pressure = 980,
            speed = 30,
            power = "12",
            strong = "台风",
            radius7 = radius7
        )
}
