package am2.cinematics.client;

import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class SoloEffortTest {
    private static final double EPS = 1e-7;

    private static Scene planet() throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_planeta.json")), Scene.UTF8));
    }

    private static void soles(Pose.Key k, RigSample r) {
        r.sample(k);
        assertArrayEquals(k.rightFoot.target, r.points[RigSample.FOOT], EPS);
        assertArrayEquals(k.leftFoot.target, r.points[RigSample.FOOT + RigSample.LEFT], EPS);
        assertTrue(r.points[RigSample.KNEE][1] > 0);
        assertTrue(r.points[RigSample.KNEE + RigSample.LEFT][1] > 0);
    }

    @Test public void supportAndScrubbingDoNotAccumulateMotion() throws Exception {
        Scene s = planet();
        ShieldReview review = new ShieldReview();
        Pose.Key k = new Pose.Key();
        RigSample r = new RigSample();
        review.pose(s, 103.5, k);
        r.sample(k);
        double[] palm = r.points[RigSample.HAND + RigSample.LEFT].clone();
        for (int i = 720; i >= 0; i--) {
            assertTrue(review.pose(s, i / 4., k));
            soles(k, r);
            if (i == 414) assertArrayEquals(palm, r.points[RigSample.HAND + RigSample.LEFT], EPS);
        }
        Effort.View v = new Effort.View();
        v.grip = .35;
        v.danger = 1;
        for (int i = 0; i <= 720; i++) {
            v.body(s, s.sustain, s.sustain + i / 4., k);
            soles(k, r);
        }
        double drop = k.rootDrop;
        v.danger = 0;
        v.grip = 1;
        v.body(s, s.sustain, s.sustain + 180, k);
        assertTrue(drop > k.rootDrop + 2);
    }

    private static void visible(Scene.Sample c, double[] mark, double[] p, double above) {
        double x = c.look[0] - c.pos[0], y = c.look[1] - c.pos[1], z = c.look[2] - c.pos[2];
        double a = mark[0] + p[0] - c.pos[0], h = mark[1] + p[1] + above - c.pos[1], b = mark[2] + p[2] - c.pos[2];
        double d = Math.hypot(x, z), f = (a * x + b * z) / d, depth = f * d + h * y;
        double half = depth * Math.tan(Math.toRadians(c.fov * .5));
        double screen = .5 - .5 * (h * d - f * y) / half;
        assertTrue(depth > 0 && screen > .12 && screen < .79);
        assertTrue(Math.abs(a * z - b * x) * Math.hypot(d, y) < d * half);
    }

    @Test public void closeUpFollowsNeckWithoutCroppingHands() throws Exception {
        Scene s = planet();
        Scene.Sample c = new Scene.Sample();
        RigSample r = new RigSample();
        Effort.View v = new Effort.View();
        Pose.Key k = new Pose.Key();
        for (double danger : new double[]{0, .5, 1}) for (double grip : new double[]{1, .35}) {
            v.danger = danger;
            v.grip = grip;
            for (double t = SoloEffort.FACE; t < SoloEffort.FACE_END; t += .25) {
                v.body(s, s.sustain, s.sustain + t, k);
                r.sample(k);
                SoloEffort.closeUp(c, t, s.stand, r.points[RigSample.NECK], danger);
                visible(c, s.stand, r.points[RigSample.NECK], .53);
                visible(c, s.stand, r.points[RigSample.HAND], 0);
                visible(c, s.stand, r.points[RigSample.HAND + RigSample.LEFT], 0);
            }
        }
    }

    @Test public void launchReturnsToScriptBeforeHitStopAndSkipsAllies() throws Exception {
        Scene s = planet();
        assertTrue(SoloEffort.launchScene(s));
        Effort.View v = new Effort.View();
        RigSample r = new RigSample();
        Pose.Key k = new Pose.Key(), base = new Pose.Key();
        for (double t = 680; t <= 696; t += .25) {
            Pose.sample(s.pose, t, base);
            v.body(s, t, t + 160, k);
            soles(k, r);
            if (t == 688) assertTrue(k.rootDrop > base.rootDrop + .6);
            if (t == 691) assertTrue(k.left[Pose.ELBOW] < base.left[Pose.ELBOW] - 8);
            if (t >= 693) {
                assertArrayEquals(base.left, k.left, EPS);
                assertEquals(base.waist, k.waist, EPS);
                assertEquals(base.rootDrop, k.rootDrop, EPS);
            }
        }
        v.friends = java.util.Collections.singletonList(new Friends.Friend());
        v.body(s, 688, 848, k);
        Pose.sample(s.pose, 688, base);
        assertEquals(base.rootDrop, k.rootDrop, EPS);
        assertArrayEquals(base.right, k.right, EPS);
    }

    @Test public void onlySoloDipsBeforeImpactAndEnergySettlesAtTheCut() {
        for (int t = PlanetPressure.FIRST; t <= 162; t += PlanetPressure.PERIOD) {
            assertEquals(.16, SoloEffort.holdGain(t - 5, true), EPS);
            assertEquals(0, SoloEffort.holdGain(t - 1, true), EPS);
            assertEquals(.16, SoloEffort.holdGain(t + 5, true), EPS);
            assertEquals(.16, SoloEffort.holdGain(t - 1, false), EPS);
        }
        assertEquals(0, SoloEffort.energy(0, 0, 0, 1, 0), EPS);
        assertEquals(1, SoloEffort.energy(160, 31, 0, 1, 0), EPS);
        assertEquals(0, SoloEffort.energy(160, 35, 0, 1, 0), EPS);
    }
}
