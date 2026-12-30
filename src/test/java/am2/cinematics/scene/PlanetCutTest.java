package am2.cinematics.scene;

import am2.cinematics.ritual.FriendRole;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlanetCutTest {
    private static final double EPS = 1e-8;

    private static Scene read(String name) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json"));
        assertTrue(bytes.length <= Scene.MAX_BYTES);
        return Scene.parse(new String(bytes, Scene.UTF8));
    }

    private static RigSample rig(List<Pose.Key> track, double tick) {
        Pose.Key k = new Pose.Key();
        assertTrue(Pose.sample(track, tick, k));
        RigSample r = new RigSample();
        r.sample(k);
        assertArrayEquals(k.rightFoot.target, r.points[RigSample.FOOT], EPS);
        assertArrayEquals(k.leftFoot.target, r.points[RigSample.FOOT + RigSample.LEFT], EPS);
        return r;
    }

    // Projeção lateral em 4:3. As duas marcas devem ficar em lados opostos da transferência.
    private static double lateral(Scene.Sample c, double x, double z) {
        x -= c.pos[0];
        z -= c.pos[2];
        double fx = c.look[0] - c.pos[0], fz = c.look[2] - c.pos[2];
        double depth = x * fx + z * fz;
        assertTrue(depth > 0);
        return .5 + .375 * (x * fz - z * fx) / (depth * Math.tan(Math.toRadians(c.fov / 2)));
    }

    @Test public void manaShotSeparatesBothCastersAtEveryMark() throws Exception {
        Scene mana = read("ajuda_mana");
        double[] stand = read("planeta").stand;
        Scene.Sample c = new Scene.Sample();
        for (int t = 37; t <= 68; t++) {
            mana.sample(t, c);
            double donor = lateral(c, 0, 0);
            assertTrue(donor > .05 && donor < .4);
            for (double[] mark : FriendRole.MARKS) {
                double mage = lateral(c, (stand[0] - mark[0]) * Math.signum(mark[0]), stand[2] - mark[1]);
                assertTrue(mage > .6 && mage < .95);
            }
        }
    }

    private static Scene.Actor slash(Scene s, int meta) {
        for (Scene.Actor a : s.actors) if (a.type == Scene.ActorType.SLASH && a.meta == meta) return a;
        throw new AssertionError("corte " + meta);
    }

    @Test public void veteranKeepsTheHandsBehindTheBackUntilTheGather() throws Exception {
        Scene cut = read("corte");
        assertEquals(512, cut.duration);
        for (FriendRole role : FriendRole.values()) {
            Scene act = read("ajuda_" + role.title);
            assertEquals(FriendRole.ACT_TICKS, act.duration);
            assertEquals(role != FriendRole.VETERAN, role.helps());
            if (role.helps()) continue;
            // Da disputa para o corte a pose é a mesma.
            RigSample before = rig(act.pose, act.duration), after = rig(cut.second, 0);
            for (int n = 0; n < before.points.length; n++) assertArrayEquals(before.points[n], after.points[n], EPS);
            for (double t = 0; t <= act.duration; t += .5) behind(rig(act.pose, t));
        }
        for (double t = 0; t <= 176; t += .5) behind(rig(cut.second, t));
        for (int i = 0; i <= 4 * cut.duration; i++) {
            rig(cut.pose, i / 4.);
            rig(cut.second, i / 4.);
        }
    }

    /** O mago olha para +z: as duas mãos ficam atrás do quadril. */
    private static void behind(RigSample r) {
        for (int side : new int[] { 0, RigSample.LEFT }) assertTrue(java.util.Arrays.toString(r.points[RigSample.HAND + side]) + java.util.Arrays.toString(r.points[RigSample.HIP]), r.points[RigSample.HAND + side][2] < r.points[RigSample.HIP][2] - .05);
    }

    @Test public void theManaGathersFirstAndTheHandReleasesTheFirstCut() throws Exception {
        Scene cut = read("corte");
        Scene.Actor slash = slash(cut, 1);
        int release = PlanetCut.release(slash);
        assertEquals(257, release);
        int land = new PlanetCuts(cut).all.get(0).land;
        assertEquals(268, land);
        Scene.ActorKey k = new Scene.ActorKey();
        double before = 0;
        for (double t = 190; t <= release; t += .5) {
            assertTrue(slash.sample(t, k));
            assertEquals(0, k.open, 0);
            assertTrue(k.get(Scene.Channel.BEAM) >= before);
            before = k.get(Scene.Channel.BEAM);
        }
        assertEquals(1, before, EPS);
        assertTrue(slash.sample(land, k) && k.open == 1);
        boolean shake = false, sound = false, rift = false, stop = false;
        for (Scene.Event e : cut.events) {
            shake |= e.t == release && e.type == Scene.Type.SHAKE;
            sound |= e.t == release && e.sound.endsWith("orathion.scene.fling");
            rift |= e.t == land && e.sound.endsWith("slash.golden.world");
            stop |= e.t == land && e.type == Scene.Type.IMPACT;
        }
        assertTrue(shake && sound && rift && stop);
        for (double aspect : new double[] {4./3, 16./9, 21./9}) {
            double[] line = PlanetCut.stroke(cut, release, aspect);
            assertNotNull(line);
            for (double v : line) assertTrue(v > .02 && v < .98);
        }
        double[] origin = new double[3], hand = rig(cut.second, release).points[RigSample.HAND];
        PlanetCut.origin(cut.second, release, origin);
        hand[0] += FriendRole.MARKS[0][0];
        hand[2] += FriendRole.MARKS[0][1];
        assertArrayEquals(hand, origin, EPS);
    }

    @Test public void waveLeavesTheHandAndClosesInItsOwnPlane() {
        double[] start = { 8, 1.4, -23 }, centre = { 0, 335, -80 };
        double radius = 320, tilt = Math.toRadians(PlanetCut.TILT);
        double[][] hand = PlanetCut.wave(start, centre, radius, 0);
        assertArrayEquals(start, hand[hand.length / 2], EPS);
        double[][] flight = PlanetCut.wave(start, centre, radius, PlanetCut.CONTACT), impact = PlanetCut.wave(start, centre, radius, PlanetCut.CONTACT + 1e-10);
        assertArrayEquals(flight[0], impact[0], 1e-5);
        assertArrayEquals(flight[flight.length / 2], impact[impact.length / 2], 1e-5);
        double[][] circle = PlanetCut.wave(start, centre, radius, 1);
        assertArrayEquals(circle[0], circle[circle.length - 1], EPS);
        for (double[] point : circle) {
            double x = point[0] - centre[0], y = point[1] - centre[1];
            assertEquals(0, x * Math.cos(tilt) - y * Math.sin(tilt), EPS);
            assertEquals(radius * 1.012, Math.hypot(Math.hypot(x, y), point[2] - centre[2]), EPS);
        }
    }
}
