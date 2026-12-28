package am2.cinematics.scene;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ScreenLookTest {
    private static final Scene SCENE = Scene.parse("{\"duration\":60,\"camera\":[{\"t\":0,\"pos\":[0,0,0],\"look\":[0,0,10],\"fov\":90}],"
            + "\"events\":[{\"t\":20,\"type\":\"impact\",\"stop\":3,\"duration\":10,\"pos\":[0,0,5]}],"
            + "\"look\":[{\"t\":10,\"bloom\":0,\"sun\":[0,5,5]},{\"t\":20,\"bloom\":1}]}");

    @Test
    public void theBlowHoldsThePictureAndCatchesUpWithoutGoingBack() {
        double last = -.05;
        for (double t = 0; t <= 60; t += .05) {
            double at = ScreenLook.struck(SCENE, t);
            assertTrue("t=" + t, at > last && at <= t + 1e-9 && at - last < .15);
            last = at;
        }
        assertEquals(20.45, ScreenLook.struck(SCENE, 23), 1e-9);
        assertEquals(29, ScreenLook.struck(SCENE, 29), 1e-9);
        assertEquals(10, ScreenLook.struck(SCENE, 10), 0);
    }

    @Test
    public void keysCarryWhatTheyDoNotSay() {
        ScreenLook.Key key = new ScreenLook.Key();
        assertFalse(ScreenLook.sample(SCENE.look, 9, key));
        assertTrue(ScreenLook.sample(SCENE.look, 15, key));
        assertEquals(.5, key.bloom, 1e-9);
        assertTrue(ScreenLook.sample(SCENE.look, 60, key));
        assertEquals(1, key.bloom, 0);
        assertEquals(5, key.sun[1], 0);
    }

    @Test
    public void projectsLocalPointsOnTheScreen() {
        Scene.Sample camera = new Scene.Sample();
        SCENE.sample(0, camera);
        double[] at = ScreenLook.project(camera, new double[] { 0, 0, 5 }, 2);
        assertEquals(.5, at[0], 1e-9);
        assertEquals(.5, at[1], 1e-9);
        at = ScreenLook.project(camera, new double[] { 5, 5, 5 }, 2);
        assertEquals(.75, at[0], 1e-9);
        assertEquals(1, at[1], 1e-9);
        assertTrue(ScreenLook.project(camera, new double[] { 0, 0, -5 }, 2)[2] < 0);
    }
}
