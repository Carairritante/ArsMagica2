package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.spell.arsenal.ArsenalRules;
import org.junit.Test;

import static org.junit.Assert.*;

public class GoldenPoseTest {
    private final Pose.Key k = new Pose.Key();
    private final Pose.Key other = new Pose.Key();

    @Test public void gatesWaitWithoutFreezingAndOrderReachesForward() {
        int ready = ArsenalRules.CHANNEL_TICKS;
        GoldenPose.arsenal(k, ready, -1, false);
        GoldenPose.arsenal(other, ready + 15, -1, false);
        assertTrue(Math.abs(k.waist - other.waist) > .5);
        assertTrue(k.right[2] > 90 && k.left[2] < -55);
        GoldenPose.arsenal(k, ready + 207, 7, true);
        double[] hand = new double[3];
        Pose.hand(k, true, hand);
        assertTrue(hand[2] > .5 && Math.abs(k.right[Pose.ELBOW]) < 10);
        GoldenPose.arsenal(k, ready + 221, 21, true);
        assertEquals(0, k.weight, 0);
    }

    @Test public void earlyCancelAndReleaseStartExactlyAtInterruptedPose() {
        for (int t : new int[]{2, 18, 73, 160, 512}) {
            GoldenPose.arsenal(k, t, -1, false);
            for (boolean fired : new boolean[]{false, true}) {
                GoldenPose.arsenal(other, t, 0, fired);
                samePose();
            }
            GoldenPose.arsenal(other, t + 8, 8, false);
            assertEquals(0, other.weight, 0);
            GoldenPose.colossus(k, t, -1, .8, -20, 0);
            for (int action = 0; action <= 2; action++) {
                GoldenPose.colossus(other, t, 0, .8, -20, action);
                samePose();
                GoldenPose.colossus(other, t + 16, 16, .8, -20, action);
                assertEquals(0, other.weight, 0);
            }
        }
    }

    private void samePose() {
        assertArrayEquals(k.left, other.left, 1e-8);
        assertArrayEquals(k.right, other.right, 1e-8);
        assertEquals(k.weight, other.weight, 1e-8);
        assertEquals(k.waist, other.waist, 1e-8);
        assertEquals(k.chestYaw, other.chestYaw, 1e-8);
        assertEquals(k.chestRoll, other.chestRoll, 1e-8);
    }

    @Test public void massAndReleaseChangeSupportAndFollowThrough() {
        GoldenPose.colossus(k, 20, -1, 0, 0, 0);
        GoldenPose.colossus(other, 20, -1, 1, 0, 0);
        assertTrue(k.waist > other.waist + 5 && k.left[0] > other.left[0] + 25);
        GoldenPose.colossus(k, 24, 4, 1, 0, 1);
        GoldenPose.colossus(other, 24, 4, 1, 0, 2);
        assertTrue(k.right[3] > -10 && other.right[3] < -60);
    }

    @Test public void cutFollowsSlopeAcrossConfirmedContact() {
        GoldenPose.slash(k, -4, 1);
        GoldenPose.slash(other, -4, -1);
        assertTrue(k.right[0] < other.right[0] && k.chestYaw < 0);
        GoldenPose.slash(k, 0, 1);
        GoldenPose.slash(other, 0, -1);
        assertTrue(k.right[0] > other.right[0] && k.chestYaw > 0);
        GoldenPose.slash(k, 14, 0);
        assertEquals(0, k.weight, 0);
    }

    @Test public void aBackhandTurnsTheOtherWayAndDrawingFlowsIntoTheStroke() {
        GoldenPose.slash(k, 0, .7, .7);
        GoldenPose.slash(other, 0, .7, -.7);
        assertTrue(k.chestYaw > 15 && other.chestYaw < -15);
        GoldenPose.aim(k, 30, .5, .5, true);
        Pose.Key first = new Pose.Key();
        GoldenPose.slash(first, -16, 1, 1);
        GoldenPose.from(k, first, 0);
        assertArrayEquals(k.right, first.right, 1e-8);
        assertEquals(1, first.weight, 1e-8);
    }

    @Test public void repeatedDebrisDoesNotRestartAndPlayersStayIndependent() {
        GoldenTimeline timeline = new GoldenTimeline();
        for (int id = 1; id <= 15; id++) timeline.tornado(id, 100 + id, id);
        for (int t = 0; t < 38; t++) {
            for (int id = 1; id <= 15; id++) {
                if (t == 4) timeline.tornado(id, 100 + id, 0);
                boolean active = timeline.sample(id, .25f, k);
                GoldenPose.tornado(other, t + id + .25);
                assertTrue(active == (other.weight > .001));
                if (active) samePose();
            }
            timeline.tick();
        }
        timeline.passage(2);
        timeline.tick();
        timeline.tornado(2, 102, 14);
        assertTrue(timeline.sample(2, .5f, k));
        GoldenPose.passage(other, 1.5);
        samePose();
        for (int i = 1; i < 19; i++) timeline.tick();
        assertFalse(timeline.sample(2, 0, k));
        timeline.tornado(3, 103, 9);
        timeline.clear();
        assertFalse(timeline.sample(3, 0, k));
    }

    @Test public void upperBodyTracksKeepFeetPlantedAndHandsFinite() {
        RigSample rig = new RigSample(), rest = new RigSample();
        rest.sample(new Pose.Key());
        for (int i = 0; i <= 800; i++) {
            double t = i * .25;
            for (int track = 0; track < 5; track++) {
                switch (track) {
                    case 0: GoldenPose.arsenal(k, t, t < 160 ? -1 : t - 160, true); break;
                    case 1: GoldenPose.colossus(k, t, t < 40 ? -1 : t - 40, 1, -90, 2); break;
                    case 2: GoldenPose.slash(k, t - 16, -1); break;
                    case 3: GoldenPose.tornado(k, t); break;
                    default: GoldenPose.passage(k, t);
                }
                rig.sample(k);
                assertTrue(k.weight >= 0 && k.weight <= 1);
                for (int side = 0; side <= RigSample.LEFT; side += RigSample.LEFT) {
                    int foot = RigSample.FOOT + side;
                    assertArrayEquals(rest.points[foot], rig.points[foot], 1e-8);
                    for (double v : rig.points[RigSample.HAND + side]) assertTrue(Math.abs(v) < 3);
                }
            }
        }
    }
}
