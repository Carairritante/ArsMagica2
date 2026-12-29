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
        assertEquals(766, s.duration);
        assertEquals(662, s.sustain);
        assertTrue(at(s, 656).rootDrop > at(s, 653).rootDrop + 3);
        assertTrue(at(s, 693).rootDrop < at(s, 688).rootDrop - 3);
        RigSample start = new RigSample(), next = new RigSample();
        for (int t : new int[] {656, 693}) {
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
        for (int i = 592 * 10; i <= s.duration * 10; i++) {
            Pose.Key k = at(s, i / 10.);
            planted(k, rig);
            PlanetPressure.center(k, center);
            double[] right = rig.points[RigSample.HAND], left = rig.points[RigSample.HAND + RigSample.LEFT];
            for (int n = 0; n < 3; n++) assertEquals((right[n] + left[n]) / 2, center[n], EPS);
            if (i >= 5990 && i <= 6960) assertTrue(right[0] - left[0] > .55);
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
        Pose.Key a = at(s, 662), b = at(s, 662);
        PlanetPressure.apply(a, 38, 0, .5, 1, .5, 0, 0);
        PlanetPressure.apply(b, 38, 0, .5, 1, .5, 1, 1);
        assertTrue(a.rootDrop - b.rootDrop > 1);
        for (int release : new int[] {0, 9}) {
            Pose.Key k = at(s, 662 + release);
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
        for (int i = 592 * 4; i < 697 * 4; i++) {
            double t = i / 4.;
            if (t >= 617 && t < 643) continue;
            s.sample(t, c);
            rig.sample(at(s, t));
            // Na sustentação o plano é do rosto e das mãos: as pernas podem ficar fora.
            int[] close = { RigSample.NECK, RigSample.HAND, RigSample.HAND + RigSample.LEFT };
            if (t >= s.sustain) for (int n : close) inFrame(c, s.stand, rig.points[n], t == s.sustain ? .79 : .88);
            else for (double[] p : rig.points) inFrame(c, s.stand, p, .88);
        }
        rig.sample(at(s, s.sustain));
        for (double[] mark : FriendRole.MARKS) {
            PlanetPressure.reaction(c, s.stand, mark);
            for (double[] p : rig.points) inFrame(c, s.stand, p, .79);
            inFrame(c, new double[] {mark[0], 0, mark[1]}, new double[] {0, 1, 0}, .79);
        }
    }

    @Test public void rearFootStepsAndTheHipLeadsTheRelease() throws Exception {
        Scene s = planet();
        RigSample rig = new RigSample();
        for (int i = 5830; i <= 5920; ++i) planted(at(s, i / 10.), rig);
        assertTrue(at(s, 589).rightFoot.target[1] > .04);
        assertEquals(0, at(s, 592).rightFoot.target[1], EPS);
        Pose.Key start = at(s, 688), drive = at(s, 690), chest = at(s, 692), snap = at(s, 693);
        assertTrue(start.rootDrop - drive.rootDrop > 2);
        assertTrue(drive.waist > 30 && chest.waist < 8);
        assertTrue(drive.right[Pose.ELBOW] < -76 && chest.right[Pose.ELBOW] < -40);
        assertTrue(snap.right[Pose.ELBOW] > -10);
        assertTrue(chest.rootDrop - snap.rootDrop < .4);
    }

    @Test public void oneHandGivesWayAndPressureDoesNotMoveTheSoles() throws Exception {
        Scene s = planet();
        RigSample rig = new RigSample();
        Pose.Key steady = at(s, 662), loose = at(s, 662);
        PlanetPressure.apply(steady, 47, 0, .2, 1, .26, 0, 0);
        PlanetPressure.apply(loose, 47, 0, .2, .35, .26, 0, 0);
        planted(steady, rig);
        double before = rig.points[RigSample.HAND + RigSample.LEFT][1];
        planted(loose, rig);
        assertTrue(loose.rootDrop - steady.rootDrop > 1);
        assertTrue(before - rig.points[RigSample.HAND + RigSample.LEFT][1] > .18);
        assertTrue(rig.points[RigSample.HAND][1] - rig.points[RigSample.HAND + RigSample.LEFT][1] > .15);
        for (int t = 0; t < 160; ++t) {
            double wave = PlanetPressure.wave(t);
            assertTrue(wave >= 0 && wave <= 1);
            Pose.Key k = at(s, 662);
            PlanetPressure.apply(k, t, 0, 1, .35, 0, 0, 0, wave);
            planted(k, rig);
            if (t >= 92 && t < 132) {
                Scene.Sample c = new Scene.Sample();
                PlanetPressure.brace(c, t);
                for (double[] point : rig.points) inFrame(c, s.stand, point, .79);
            }
        }
        assertEquals(0, PlanetPressure.wave(0), EPS);
        for (int t = 30; t <= 33; t++) assertEquals(1, PlanetPressure.wave(t), EPS);
        assertEquals(0, PlanetPressure.wave(45), EPS);
    }

    @Test public void lastShotShowsKneeAndPalmBeforeFade() throws Exception {
        Scene s = planet();
        RigSample rig = new RigSample();
        Scene.Sample c = new Scene.Sample();
        for (int t = 729; t < 756; t++) {
            s.sample(t, c);
            planted(at(s, t), rig);
            for (double[] point : rig.points) inFrame(c, s.stand, point, .88);
            if (t < 740) continue;
            assertTrue(rig.points[RigSample.KNEE][1] < .08);
            assertTrue(rig.points[RigSample.KNEE + RigSample.LEFT][1] > .2);
            assertTrue(rig.points[RigSample.HAND][1] > 0 && rig.points[RigSample.HAND][1] < .1);
        }
        for (Scene.Event event : s.events) if (event.type == Scene.Type.FADE)
            assertTrue(event.t >= 756 || event.t + event.duration <= 729);
    }
}
