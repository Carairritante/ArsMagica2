package am2.cinematics.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReviewClockTest {

    @Test
    public void deterministic60FpsAdvancesOneThirdTickWithoutDrift() {
        ReviewClock clock = new ReviewClock(1200, 0);
        clock.startCapture(0, 1200, 60);
        assertTrue(clock.capturing());
        assertEquals(3600, clock.captureTotalFrames());
        assertEquals(0.0, clock.sample(0.99F), 1e-9);
        assertEquals(1.0 / 60.0, clock.captureDeltaSeconds(), 1e-12);

        int crossedTotal = 0;
        for (int f = 0; f < 3600; f++) {
            double expected = (f * 20.0) / 60.0;
            assertEquals("frame " + f, expected, clock.captureTime(), 1e-9);
            assertEquals("partial ignored in capture", expected, clock.sample(0.75F), 1e-9);
            crossedTotal += clock.stepCaptureFrame();
        }
        assertTrue(clock.captureDone());
        assertEquals(1200, crossedTotal);

        clock.stopCapture();
        assertFalse(clock.capturing());
    }

    @Test
    public void deterministicSubRangeAnd30FpsAreExact() {
        ReviewClock clock = new ReviewClock(500, 0);
        clock.startCapture(100, 160, 30);
        assertEquals(90, clock.captureTotalFrames()); // 60 ticks = 3s @ 30fps = 90 frames
        assertEquals(100.0, clock.captureTime(), 1e-9);
        assertEquals(0, clock.stepCaptureFrame()); // frame 0 -> 1 (100.6667)
        assertEquals(100 + 2.0 / 3.0, clock.captureTime(), 1e-9);
        assertEquals(1, clock.stepCaptureFrame()); // frame 1 -> 2 (101.3333)
        assertEquals(101 + 1.0 / 3.0, clock.captureTime(), 1e-9);
        assertEquals(1, clock.stepCaptureFrame()); // frame 2 -> 3 (102.0)
        assertEquals(102.0, clock.captureTime(), 1e-9);
    }

    @Test
    public void interactiveControlsAreIgnoredWhileCapturing() {
        ReviewClock clock = new ReviewClock(200, 0);
        clock.startCapture(10, 50, 60);
        clock.seek(180);
        clock.togglePlay();
        clock.toggleLoop();
        clock.advance();
        assertEquals(10.0, clock.captureTime(), 1e-9);
        assertFalse(clock.playing());
        assertFalse(clock.looping());
    }

    @Test
    public void fixedTimerScheduleMatches20TpsExactly() {
        FixedTimer.Schedule s60 = new FixedTimer.Schedule(60);
        int ticks = 0;
        for (int f = 0; f < 3600; f++) {
            s60.step();
            ticks += s60.elapsedTicks;
            if (f == 0) {
                assertEquals(0, s60.elapsedTicks);
                assertEquals(0.0F, s60.renderPartialTicks, 1e-6F);
            } else if (f == 1) {
                assertEquals(0, s60.elapsedTicks);
                assertEquals(1.0F / 3.0F, s60.renderPartialTicks, 1e-6F);
            } else if (f == 3) {
                assertEquals(1, s60.elapsedTicks);
                assertEquals(0.0F, s60.renderPartialTicks, 1e-6F);
            }
        }
        // Frame 3599 is tick 1199 + 2/3 -> 1199 whole ticks crossed from frame 0
        assertEquals(1199, ticks);

        FixedTimer.Schedule s30 = new FixedTimer.Schedule(30);
        int ticks30 = 0;
        for (int f = 0; f < 301; f++) {
            s30.step();
            ticks30 += s30.elapsedTicks;
        }
        assertEquals(200, ticks30); // frame 300 = 10.0s = 200 ticks
    }

    @Test
    public void warmupWaitsForChunksAndPendingBlockPlanetWithTimeout() {
        assertFalse(DirectorCapture.warmupReady(10, 30, false));
        assertTrue(DirectorCapture.warmupReady(30, 30, false));
        assertFalse(DirectorCapture.warmupReady(30, 30, true));
        assertFalse(DirectorCapture.warmupReady(149, 30, true));
        assertTrue(DirectorCapture.warmupReady(150, 30, true));
    }
}
