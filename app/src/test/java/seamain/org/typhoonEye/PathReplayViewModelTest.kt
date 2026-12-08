package seamain.org.typhoonEye

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import seamain.org.typhoonEye.domain.model.TrackPointKind
import seamain.org.typhoonEye.domain.model.TrackSelection
import seamain.org.typhoonEye.ui.PathReplayViewModel

/**
 * The detail ViewModel is the playback clock. Leaving, switching storm, or
 * selecting a forecast point stops it, so a later tick cannot walk the playhead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PathReplayViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun playAdvancesOnlyObservedPoints() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        val token = vm.bind("NP_2609", observedCount = 4, forecastCount = 2)
        vm.play()
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), vm.state.value.selection)
        assertTrue(vm.state.value.playing)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(TrackSelection(TrackPointKind.Observed, 1), vm.state.value.selection)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(TrackSelection(TrackPointKind.Observed, 2), vm.state.value.selection)
        assertEquals(TrackPointKind.Observed, vm.state.value.selection?.kind)
        vm.leave(token)
    }

    @Test
    fun scrubSharesObservedSelectionAndPauses() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        vm.bind("NP_2609", observedCount = 4, forecastCount = 2)
        vm.play()
        vm.scrub(2)
        assertFalse(vm.state.value.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 2), vm.state.value.selection)

        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(TrackSelection(TrackPointKind.Observed, 2), vm.state.value.selection)
        assertFalse(vm.state.value.playing)
    }

    @Test
    fun selectingForecastPausesTheClock() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        val token = vm.bind("NP_2609", observedCount = 4, forecastCount = 2)
        vm.play()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(1, vm.state.value.observedIndex)

        vm.select(TrackSelection(TrackPointKind.Forecast, 0))
        assertFalse(vm.state.value.playing)
        assertEquals(TrackSelection(TrackPointKind.Forecast, 0), vm.state.value.selection)

        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(TrackSelection(TrackPointKind.Forecast, 0), vm.state.value.selection)
        assertEquals(1, vm.state.value.observedIndex)
        vm.leave(token)
    }

    @Test
    fun switchingTyphoonPauses() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        vm.bind("NP_2609", observedCount = 4, forecastCount = 1)
        vm.play()
        assertTrue(vm.state.value.playing)

        vm.bind("NP_2610", observedCount = 3, forecastCount = 0)
        assertFalse(vm.state.value.playing)
        assertNull(vm.state.value.selection)

        advanceTimeBy(5_000)
        runCurrent()
        assertFalse(vm.state.value.playing)
        assertNull(vm.state.value.selection)
        assertEquals(3, vm.state.value.observedCount)
    }

    @Test
    fun leavingPagePauses() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        val token = vm.bind("NP_2609", observedCount = 4, forecastCount = 1)
        vm.play()
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(1, vm.state.value.observedIndex)

        vm.leave(token)
        assertFalse(vm.state.value.playing)
        assertNull(vm.state.value.selection)

        advanceTimeBy(5_000)
        runCurrent()
        assertNull(vm.state.value.selection)
        assertFalse(vm.state.value.playing)
        assertEquals(0, vm.state.value.observedCount)
    }

    @Test
    fun shorterReloadCancelsTheTicker() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        vm.bind("NP_2609", observedCount = 4, forecastCount = 1)
        vm.play()
        val job = vm.playJob
        assertNotNull(job)
        assertTrue(job!!.isActive)

        repeat(3) {
            advanceTimeBy(1_000)
            runCurrent()
        }
        assertEquals(3, vm.state.value.observedIndex)
        assertTrue(vm.state.value.playing)

        vm.bind("NP_2609", observedCount = 2, forecastCount = 0)
        assertFalse(vm.state.value.playing)
        assertNull(vm.state.value.selection)
        assertEquals(1, vm.state.value.observedIndex)
        assertTrue(job.isCancelled)
        assertNull(vm.playJob)

        advanceTimeBy(5_000)
        runCurrent()
        assertNull(vm.state.value.selection)
        assertEquals(1, vm.state.value.observedIndex)
    }

    @Test
    fun pauseForBackgroundCancelsTheTicker() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        vm.bind("NP_2609", observedCount = 4, forecastCount = 1)
        vm.play()
        val job = vm.playJob
        assertNotNull(job)
        assertTrue(job!!.isActive)
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), vm.state.value.selection)

        // BindPathReplay calls pause() on lifecycle ON_STOP. The selection stays.
        vm.pause()
        assertFalse(vm.state.value.playing)
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), vm.state.value.selection)
        assertTrue(job.isCancelled)
        assertNull(vm.playJob)

        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), vm.state.value.selection)
        assertFalse(vm.state.value.playing)
    }

    @Test
    fun staleLeaveAfterANewerTyphoonBindsIsANoOp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel()
        val first = vm.bind("NP_2609", observedCount = 4, forecastCount = 1)
        vm.play()
        val second = vm.bind("NP_2610", observedCount = 3, forecastCount = 0)
        assertNotEquals(first, second)
        vm.play()
        val job = vm.playJob
        assertNotNull(job)
        assertTrue(job!!.isActive)
        assertEquals("NP_2610", vm.state.value.stormId)
        assertTrue(vm.state.value.playing)

        vm.leave(first)
        assertEquals("NP_2610", vm.state.value.stormId)
        assertTrue(vm.state.value.playing)
        assertEquals(3, vm.state.value.observedCount)
        assertFalse(job.isCancelled)
        assertEquals(TrackSelection(TrackPointKind.Observed, 0), vm.state.value.selection)

        vm.leave(second)
        assertNull(vm.state.value.stormId)
        assertFalse(vm.state.value.playing)
        assertNull(vm.state.value.selection)
        assertEquals(0, vm.state.value.observedCount)
        assertTrue(job.isCancelled)
    }

    private fun viewModel(): PathReplayViewModel = PathReplayViewModel().apply { stepMs = 1_000 }
}
