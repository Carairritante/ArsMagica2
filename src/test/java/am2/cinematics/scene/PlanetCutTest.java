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

    @Test public void veteranKeepsHisMarkAcrossScenesAndThroughTheSnap() throws Exception {
        Scene cut = read("corte");
        assertEquals(300, cut.duration);
        for (FriendRole role : FriendRole.values()) {
            Scene act = read("ajuda_" + role.title);
            assertEquals(FriendRole.ACT_TICKS, act.duration);
            if (role != FriendRole.VETERAN) continue;
            RigSample before = rig(act.pose, act.duration), after = rig(cut.second, 0);
            for (int n = 0; n < before.points.length; n++) assertArrayEquals(before.points[n], after.points[n], EPS);
        }
        for (int i = 0; i <= 4 * cut.duration; i++) {
            rig(cut.pose, i / 4.);
            rig(cut.second, i / 4.);
        }
        RigSample wind = rig(cut.second, 165), release = rig(cut.second, 168);
        assertTrue(release.points[RigSample.HIP][1] - wind.points[RigSample.HIP][1] > .12);
        assertTrue(release.points[RigSample.HAND][1] - wind.points[RigSample.HAND][1] > .65);
        for (int i = 1; i <= 12; i++) {
            RigSample hold = rig(cut.second, 168 + i / 4.);
            for (int n = 0; n < release.points.length; n++) assertArrayEquals(release.points[n], hold.points[n], EPS);
        }
    }

    @Test public void emptyHandLaunchAndScreenStrokeShareOneCue() throws Exception {
        Scene cut = read("corte");
        Scene.Actor slash = null;
        for (Scene.Actor actor : cut.actors) if (actor.type == Scene.ActorType.SLASH) slash = actor;
        assertNotNull(slash);
        assertEquals(1, slash.meta);
        int release = slash.keys.get(0).t;
        assertEquals(168, release);
        boolean shake = false, particles = false, sound = false;
        for (Scene.Event e : cut.events) {
            assertFalse(e.sound.endsWith("slash.draw"));
            if (e.t != release) continue;
            shake |= e.type == Scene.Type.SHAKE;
            sound |= e.sound.endsWith("slash.world");
            particles |= e.type == Scene.Type.PARTICLES;
            assertNotEquals(Scene.Type.FADE, e.type);
        }
        assertTrue(shake && particles && sound);
        Scene.ActorKey k = new Scene.ActorKey();
        assertFalse(slash.sample(release - .01, k));
        assertTrue(slash.sample(release, k));
        double[] origin = new double[3];
        PlanetCut.origin(cut.second, release, origin);
        double[] hand = rig(cut.second, release).points[RigSample.HAND];
        hand[0] += FriendRole.MARKS[0][0];
        hand[2] += FriendRole.MARKS[0][1];
        assertArrayEquals(hand, origin, EPS);
        double[][] wave = PlanetCut.wave(origin, k.pos, k.scale, k.open);
        assertArrayEquals(hand, wave[wave.length / 2], EPS);
        for (double aspect : new double[] {4./3, 16./9, 21./9}) {
            double[] line = PlanetCut.stroke(cut, release, aspect);
            assertNotNull(line);
            for (double v : line) assertTrue(v > .12 && v < .88);
            assertTrue(line[3] < line[1] && line[2] > line[0]);
        }
    }

    @Test public void arcJoinsPlanetAndClosesInThePlaneOfTheSplit() throws Exception {
        Scene s = read("corte");
        Scene.ActorKey k = new Scene.ActorKey();
        double[] start = new double[3];
        PlanetCut.origin(s.second, 168, start);
        for (Scene.Actor a : s.actors) {
            if (a.type == Scene.ActorType.PLANET) {
                assertTrue(a.sample(185, k));
                assertEquals(0, k.get(Scene.Channel.SPLIT), EPS);
                assertTrue(a.sample(199, k));
                assertEquals(10, k.get(Scene.Channel.SPLIT), EPS);
                assertTrue(a.sample(202, k));
                assertEquals(10, k.get(Scene.Channel.SPLIT), EPS);
            }
            if (a.type != Scene.ActorType.SLASH) continue;
            assertTrue(a.sample(185, k));
            assertEquals(PlanetCut.CONTACT, k.open, EPS);
            double[][] flight = PlanetCut.wave(start, k.pos, k.scale, k.open);
            double[][] impact = PlanetCut.wave(start, k.pos, k.scale, k.open + 1e-10);
            assertArrayEquals(flight[0], impact[0], 1e-5);
            assertArrayEquals(flight[flight.length / 2], impact[impact.length / 2], 1e-5);
            assertTrue(a.sample(197, k));
            assertEquals(1, k.open, EPS);
            double[][] circle = PlanetCut.wave(start, k.pos, k.scale, k.open);
            assertArrayEquals(circle[0], circle[circle.length - 1], EPS);
            double tilt = Math.toRadians(PlanetCut.TILT);
            for (double[] point : circle) {
                double x = point[0] - k.pos[0], y = point[1] - k.pos[1];
                assertEquals(0, x * Math.cos(tilt) - y * Math.sin(tilt), EPS);
                assertEquals(k.scale * 1.012, Math.hypot(Math.hypot(x, y), point[2] - k.pos[2]), EPS);
            }
        }
    }
}
