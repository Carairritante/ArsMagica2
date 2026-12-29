package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class CapturePoseTest {
    @Test public void waistStaysPutForBothRolesEvenWhenSeekingBackwards() {
        Pose.Key key = new Pose.Key();
        RigSample rig = new RigSample();
        for (int i = 280; i >= 0; i--) {
            for (boolean veteran : new boolean[]{false, true}) {
                CapturePose.sample(veteran, i * .25, key);
                rig.sample(key);
                assertTrue(Pose.bends(key) && !key.hidden);
                assertArrayEquals(new double[]{0, .71, 0}, rig.points[RigSample.HIP], 1e-7);
                for (double[] point : rig.points) for (double coord : point) assertTrue(Math.abs(coord) < 2.5);
            }
        }
    }

    @Test public void veteranBracesOnAlternateSidesAndNoviceRecoils() {
        Pose.Key key = new Pose.Key();
        CapturePose.sample(true, 0, key);
        assertTrue(key.waist > 20 && key.right[3] < -70);
        CapturePose.sample(false, 0, key);
        assertTrue(key.lean < -15 && key.right[2] > 60);
        CapturePose.sample(true, 23, key);
        assertTrue(key.right[0] < -100 && key.left[0] > -60);
        CapturePose.sample(true, 49, key);
        assertTrue(key.left[0] < -100 && key.right[0] > -60);
        CapturePose.sample(false, 9, key);
        assertTrue(key.leftLeg[0] < -70 && key.rightLeg[0] > 0);
        CapturePose.sample(false, 15, key);
        assertTrue(key.rightLeg[0] < -70 && key.leftLeg[0] > 0);
    }

    @Test public void bothOpeningsRecoilOnContactAndKeepTheCastingHandUp() throws Exception {
        for (String name : new String[]{"chamado", "voz"}) {
            String path = "src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json";
            Scene scene = Scene.parse(new String(Files.readAllBytes(Paths.get(path)), Scene.UTF8));
            Pose.Key key = new Pose.Key();
            RigSample rig = new RigSample();
            for (int tick : new int[]{311, 355}) {
                Pose.sample(scene.pose, tick, key);
                assertTrue(key.lean < -15 && key.right[2] > 60 && key.left[2] < -60);
            }
            Pose.sample(scene.pose, 361, key);
            assertTrue(key.waist > 30 && key.rightLeg[2] > 80);
            for (double t = 384; t <= 396; t += .25) {
                Pose.sample(scene.pose, t, key);
                rig.sample(key);
                assertTrue(rig.points[RigSample.HAND][1] > rig.points[RigSample.NECK][1] + .22);
            }
            Pose.sample(scene.pose, 427, key);
            assertTrue(key.lean > 55 && key.left[0] > 0);
        }
    }
}
