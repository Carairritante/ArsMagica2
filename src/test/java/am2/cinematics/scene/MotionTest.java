package am2.cinematics.scene;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class MotionTest {
    private static final double EPS = 1e-8;

    private static Scene demo() throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/impulso.json")), Scene.UTF8));
    }

    private static Scene scene(String pose) {
        return Scene.parse(("{'duration':40,'camera':[{'t':0,'pos':[0,1,4],'look':[0,1,0]}],"
                + "'pose':[" + pose + "]}").replace('\'', '"'));
    }

    private static Pose.Key at(Scene scene, double t) {
        Pose.Key k = new Pose.Key();
        assertTrue(Pose.sample(scene.pose, t, k));
        return k;
    }

    @Test public void impulsePlantsBothFeetAndKeepsGlowOnPalm() throws Exception {
        Scene clip = demo();
        RigSample rig = new RigSample();
        Scene.ActorKey glow = new Scene.ActorKey();
        Pose.Key key = new Pose.Key();
        double[] hit = new double[3];
        Pose.hand(at(clip, 14), true, hit);
        assertTrue(hit[2] > .95 && Math.abs(hit[0]) < .1);
        for (int i = clip.duration * 20; i >= 0; i--) {
            double t = i / 20.0;
            assertTrue(Pose.sample(clip.pose, t, key));
            rig.sample(key);
            assertArrayEquals(new double[] {.23, 0, -.12}, rig.points[RigSample.FOOT], EPS);
            assertArrayEquals(new double[] {-.20, 0, .18}, rig.points[RigSample.FOOT + RigSample.LEFT], EPS);
            if (t >= 14 && t <= 17) assertArrayEquals(hit, rig.points[RigSample.HAND], EPS);
            if (t <= 24) {
                assertTrue(clip.actors.get(0).sample(t, glow));
                assertArrayEquals(rig.points[RigSample.HAND], glow.pos, EPS);
                assertTrue(glow.alpha >= 0 && glow.alpha <= 1);
            }
        }
        assertEquals(36, clip.duration);
        assertEquals(-1, clip.sustain);
        assertTrue(clip.ritualGates().isEmpty());
    }

    @Test public void legsUseInverseWholeBodyTransformAndBlendWhenReleased() {
        Scene s = scene("{'t':0,'w':1,'rightFoot':[0.18,0,-0.08],'turn':12,'roll':-6,'lean':7,"
                + "'hipYaw':-15,'rootDrop':4,'lift':0.03,'move':[0.04,0,-0.03]},"
                + "{'t':10,'rightFoot':null,'ease':'inOut'}");
        RigSample rig = new RigSample();
        Pose.Key k = at(s, 0);
        rig.sample(k);
        assertArrayEquals(k.rightFoot.target, rig.points[RigSample.FOOT], EPS);
        assertEquals(.5, at(s, 5).rightFoot.plant, EPS);
        assertEquals(0, at(s, 10).rightFoot.plant, EPS);
        LegPose leg = new LegPose();
        k.rightFoot.target[0] = 40;
        leg.solve(k, true);
        assertEquals(0, leg.knee, EPS);
        assertTrue(Double.isFinite(leg.spread));
    }

    @Test public void chestTwistsWithoutMovingThePelvisAndCopiesAreIndependent() {
        Scene s = scene("{'t':0,'w':1,'rightFoot':[0.2,0,0],'rootDrop':2},"
                + "{'t':8,'chestYaw':45,'chestRoll':-12,'headYaw':-45}");
        RigSample a = new RigSample(), b = new RigSample();
        Pose.Key start = at(s, 0), end = at(s, 8);
        a.sample(start);
        b.sample(end);
        assertArrayEquals(a.points[RigSample.HIP], b.points[RigSample.HIP], EPS);
        assertArrayEquals(a.points[RigSample.FOOT], b.points[RigSample.FOOT], EPS);
        assertTrue(Math.abs(a.points[RigSample.HAND][2] - b.points[RigSample.HAND][2]) > .1);
        Pose.Key copy = new Pose.Key();
        copy.copy(end);
        copy.rightFoot.target[0] = -1;
        assertEquals(.2, end.rightFoot.target[0], EPS);
        assertEquals(-45, copy.headYaw, EPS);
    }

    @Test public void delayAndInertiaAreIndependentOfPlaybackOrder() {
        Scene s = scene("{'t':0,'w':1},"
                + "{'t':8,'hipYaw':20,'chestYaw':30,'delay':0.5,'inertia':1,'right':[-90,0,0,-30]},"
                + "{'t':24}");
        Pose.Key k = at(s, 3);
        assertTrue(k.hipYaw > 0 && k.chestYaw > 0);
        assertEquals(0, k.right[0], EPS);
        assertEquals(-90, at(s, 8).right[0], EPS);
        double overshoot = at(s, 10).right[0];
        assertTrue(overshoot < -90);
        Pose.sample(s.pose, 19, k);
        assertEquals(-90, k.right[0], EPS);
        Pose.sample(s.pose, 10, k);
        assertEquals(overshoot, k.right[0], EPS);
        assertEquals(-90, at(s, 16).right[0], EPS);
    }

    @Test public void curvesAreFiniteAndLegacyKeysKeepTheirTiming() {
        double[] control = {.25, .25, .75, .75};
        for (Scene.Ease e : Scene.Ease.values()) {
            assertEquals(0, e.at(0, control), 0);
            assertEquals(1, e.at(1, control), 0);
            for (int i = 1; i < 100; i++) assertTrue(Double.isFinite(e.at(i / 100.0, control)));
        }
        assertEquals(.4, Scene.Ease.BEZIER.at(.4, control), 1e-6);
        assertTrue(Scene.Ease.OUT_BACK.at(.6, null) > 1);
        assertTrue(Scene.Ease.SPRING.at(.25, null) > 1);
        for (String ease : new String[] {"in", "out", "inOut", "linear"}) {
            Scene s = scene("{'t':0,'w':1},{'t':8,'head':64,'ease':'" + ease + "'}");
            assertEquals("linear".equals(ease) ? 16 : 10, at(s, 2).head, EPS);
        }
    }

    @Test public void rejectInvalidChannels() {
        for (String bad : new String[] {"'rightFoot':[1,2]", "'rootDrop':11", "'chestYaw':91",
                "'delay':1", "'inertia':-1", "'ease':'bezier'", "'ease':'bezier','bezier':[1.1,0,0,1]"}) {
            try {
                scene("{'t':0," + bad + "}");
                fail("aceitou " + bad);
            } catch (IllegalArgumentException expected) {
                assertNotNull(expected.getMessage());
            }
        }
    }
}
