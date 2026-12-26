package am2.cinematics.scene;

import am2.cinematics.ritual.FriendRole;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlanetPressureTest {
    private static final double EPS = 1e-8;

    private static Scene planet() throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_planeta.json")), Scene.UTF8));
    }

    private static Pose.Key at(Scene scene, double time) {
        Pose.Key k = new Pose.Key();
        assertTrue(Pose.sample(scene.pose, time, k));
        return k;
    }

    private static void planted(Pose.Key k, RigSample rig) {
        assertTrue(PlanetPressure.planted(k));
        rig.sample(k);
        assertArrayEquals(k.rightFoot.target, rig.points[RigSample.FOOT], EPS);
        assertArrayEquals(k.leftFoot.target, rig.points[RigSample.FOOT + RigSample.LEFT], EPS);
        assertTrue(rig.points[RigSample.KNEE][1] > 0);
        assertTrue(rig.points[RigSample.KNEE + RigSample.LEFT][1] > 0);
    }

    @Test public void impactAndPushHoldTheWholePoseForThreeTicks() throws Exception {
        Scene s = planet();
        assertEquals(442, s.duration);
        assertEquals(338, s.sustain);
        assertTrue(at(s, 332).rootDrop > at(s, 329).rootDrop + 3);
        assertTrue(at(s, 369).rootDrop < at(s, 364).rootDrop - 3);
        RigSample start = new RigSample(), next = new RigSample();
        for (int t : new int[] {332, 369}) {
            start.sample(at(s, t));
            for (int i = 1; i <= 12; i++) {
                Pose.Key k = at(s, t + i / 4.);
                assertEquals(0, k.tremor, EPS);
                next.sample(k);
                for (int n = 0; n < start.points.length; n++) assertArrayEquals(start.points[n], next.points[n], EPS);
            }
        }
        for (Scene.Event event : s.events) {
            if (event.type == Scene.Type.FADE || event.type == Scene.Type.PARTICLES || event.type == Scene.Type.SHAKE)
                assertFalse(event.t <= s.sustain && s.sustain < event.t + event.duration);
        }
    }

    @Test public void feetStayPlantedAndColumnFollowsBothHands() throws Exception {
        Scene s = planet();
        RigSample rig = new RigSample();
        double[] center = new double[3];
        for (int i = 268 * 10; i <= s.duration * 10; i++) {
            Pose.Key k = at(s, i / 10.);
            planted(k, rig);
            PlanetPressure.center(k, center);
            double[] right = rig.points[RigSample.HAND], left = rig.points[RigSample.HAND + RigSample.LEFT];
            for (int n = 0; n < 3; n++) assertEquals((right[n] + left[n]) / 2, center[n], EPS);
            if (i >= 2750 && i <= 3720) assertTrue(right[0] - left[0] > .55);
        }
    }

    @Test public void dangerAndSupportChangeBalanceWithoutMovingTheFeet() throws Exception {
        Scene s = planet();
        RigSample rig = new RigSample();
        for (int i = 1; i < 800; i++) {
            Pose.Key low = at(s, s.sustain), high = at(s, s.sustain);
            PlanetPressure.apply(low, i / 4., 0, 1, .35, 0, 0, 0);
            PlanetPressure.apply(high, i / 4., 0, 0, 1, 1, 1, 1);
            planted(low, rig);
            planted(high, rig);
            assertTrue(low.rootDrop > high.rootDrop && low.waist > high.waist);
            assertTrue(low.right[Pose.ELBOW] < high.right[Pose.ELBOW]);
        }
        Pose.Key a = at(s, 338), b = at(s, 338);
        PlanetPressure.apply(a, 38, 0, .5, 1, .5, 0, 0);
        PlanetPressure.apply(b, 38, 0, .5, 1, .5, 1, 1);
        assertTrue(a.rootDrop - b.rootDrop > 1);
        for (int release : new int[] {0, 9}) {
            Pose.Key k = at(s, 338 + release);
            rig.sample(k);
            PlanetPressure.apply(k, release == 0 ? 0 : 160, release, 1, .35, 1, 1, 1);
            RigSample other = new RigSample();
            other.sample(k);
            for (int n = 0; n < rig.points.length; n++) assertArrayEquals(rig.points[n], other.points[n], EPS);
        }
    }

    // Projeção vertical sem tremor. O texto de sustentação ocupa a partir de 79% da tela.
    private static void inFrame(Scene.Sample c, double[] base, double[] p, double bottom) {
        double x = c.look[0] - c.pos[0], y = c.look[1] - c.pos[1], z = c.look[2] - c.pos[2];
        double d = Math.hypot(x, z), h = base[1] + p[1] - c.pos[1];
        double f = ((base[0] + p[0] - c.pos[0]) * x + (base[2] + p[2] - c.pos[2]) * z) / d;
        double depth = f * d + y * h;
        double screen = .5 - .5 * (h * d - y * f) / depth / Math.tan(Math.toRadians(c.fov / 2));
        assertTrue(depth > 0 && screen > .12 && screen < bottom);
    }

    @Test public void cameraLeavesRoomForLetterboxAndShieldHud() throws Exception {
        Scene s = planet();
        Scene.Sample c = new Scene.Sample();
        RigSample rig = new RigSample();
        for (int i = 268 * 4; i < 373 * 4; i++) {
            double t = i / 4.;
            if (t >= 293 && t < 319) continue;
            s.sample(t, c);
            rig.sample(at(s, t));
            for (double[] p : rig.points) inFrame(c, s.stand, p, t == s.sustain ? .79 : .88);
        }
        rig.sample(at(s, s.sustain));
        for (double[] mark : FriendRole.MARKS) {
            PlanetPressure.reaction(c, s.stand, mark);
            for (double[] p : rig.points) inFrame(c, s.stand, p, .79);
            inFrame(c, new double[] {mark[0], 0, mark[1]}, new double[] {0, 1, 0}, .79);
        }
    }
}
