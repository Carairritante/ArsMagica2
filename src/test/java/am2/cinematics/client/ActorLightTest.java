package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ActorLightTest {
    @Test
    public void theRimComesFromBehindAndFromTheOtherSideOfTheKey() {
        Scene.Sample camera = new Scene.Sample();
        double[] key = new double[3], rim = new double[3];
        for (int turn = 0; turn < 360; turn += 15) {
            double a = Math.toRadians(turn);
            camera.pos[0] = 4 * Math.sin(a);
            camera.pos[2] = 4 * Math.cos(a);
            for (int side = -1; side <= 1; side += 2) {
                double[] sun = { side * 30 * Math.cos(a), 20, -side * 30 * Math.sin(a) };
                ActorLight.aim(sun, new double[3], camera, key, rim);
                assertEquals(1, Math.sqrt(key[0] * key[0] + key[1] * key[1] + key[2] * key[2]), 1e-9);
                assertEquals(1, Math.sqrt(rim[0] * rim[0] + rim[1] * rim[1] + rim[2] * rim[2]), 1e-9);
                assertTrue(rim[0] * camera.pos[0] + rim[2] * camera.pos[2] < 0);
                assertTrue(rim[0] * key[0] + rim[2] * key[2] < 0);
            }
        }
        // Luz no próprio lugar ou câmera a pino: sem divisão por zero.
        camera.pos[0] = camera.pos[2] = 0;
        ActorLight.aim(new double[] { 0, 1.2, 0 }, new double[3], camera, key, rim);
        for (int i = 0; i < 3; i++) assertTrue(key[i] == key[i] && rim[i] == rim[i]);
    }

    @Test
    public void theReprojectionGoesBackToTheSamePoint() {
        double[] lens = { 1.2, 0, 0, 0, 0, 1.7, 0, 0, 0, 0, -1.0002, -1, 0, 0, -.1, 0 };
        double c = Math.cos(.7), s = Math.sin(.7);
        double[] all = ScreenPass.times(lens, new double[] { c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, .4, -2, 1, 1 });
        double[] one = ScreenPass.times(all, ScreenPass.inverse(all));
        for (int i = 0; i < 16; i++) assertEquals(i % 5 == 0 ? 1 : 0, one[i], 1e-9);
        assertNull(ScreenPass.inverse(new double[16]));
    }

    @Test
    public void onlyACloseSubjectInTheFrameThrowsTheBackgroundOutOfFocus() {
        ScreenLook.Key look = new ScreenLook.Key();
        look.blur = 1;
        Scene.Sample camera = new Scene.Sample();
        camera.look[2] = 1;
        camera.fov = 50;
        double close = ScreenLook.lens(look, camera, new double[] { 0, 0, 2.5 }, 1.8)[0];
        double wide = ScreenLook.lens(look, camera, new double[] { 0, 0, 300 }, 1.8)[0];
        assertTrue(close > .01 && close <= .022 && wide < .0005);
        assertEquals(0, ScreenLook.lens(look, camera, new double[] { 0, 0, -3 }, 1.8)[0], 0);
        assertEquals(0, ScreenLook.lens(look, camera, new double[] { 40, 0, 3 }, 1.8)[0], 0);
        look.focused = true;
        look.focus[2] = 4;
        assertEquals(4, ScreenLook.lens(look, camera, new double[] { 0, 0, -3 }, 1.8)[1], 1e-9);
    }
}
