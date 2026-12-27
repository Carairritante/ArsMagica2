package am2.cinematics.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class WardStressTest {
    @Test public void rehearsalHasTwoCracksOneRecoveryAndFourBeats() {
        ShieldReview review = new ShieldReview();
        int[] cues = new int[ShieldReview.END + 1];
        for (int tick : new int[] {30, 74, 118, 162}) cues[tick] = WardStress.HIT;
        cues[100] = cues[110] = WardStress.SNAP;
        cues[121] = WardStress.SURGE;
        for (int t = ShieldReview.END; t >= 0; t--) {
            WardStress s = review.view(t).stress;
            assertEquals("tick " + t, cues[t], s.sound(t, true));
            assertEquals(cues[t] == WardStress.HIT ? 0 : cues[t], s.sound(t, false));
            if (t >= 121 && t <= 135) assertEquals(t - 121, s.recovery, 1e-8);
        }
        assertEquals(0, review.view(95).stress.fracture, 0);
        assertTrue(review.view(115).stress.fracture > .85);
        assertTrue(review.view(180).stress.fracture < .001);
        assertEquals(14, review.view(120.9).stress.recovery, 1e-8);
        assertEquals(.5, review.view(121.5).stress.recovery, 1e-8);
    }

    @Test public void ringsTravelOutwardOnlyDuringSoloImpacts() {
        for (int t : new int[] {30, 74, 118, 162}) {
            assertEquals(-1, WardStress.front(t - .01, true), 0);
            assertEquals(0, WardStress.front(t, true), 0);
            assertEquals(.5, WardStress.front(t + 7, true), 0);
            assertEquals(-1, WardStress.front(t + 14, true), 0);
            assertEquals(-1, WardStress.front(t, false), 0);
        }
    }
}
