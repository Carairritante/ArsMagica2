package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CameraBlendTest {

    @Test
    public void blendWrapsYawShortestWayAndSettlesOnPlayer() {
        CameraBlend.Sample out = new CameraBlend.Sample();
        CameraBlend.sample(0, CameraBlend.DURATION_TICKS,
                10, 20, -30, 175F, -20F, 8F, 0.8F, 0.12,
                0, 1.62, -28, -175F, -10F, out);
        assertEquals(10, out.x, 1e-6);
        assertEquals(175F, out.yaw, 1e-4F);
        assertEquals(8F, out.roll, 1e-4F);
        assertEquals(0.8F, out.fovScale, 1e-4F);
        assertEquals(0.12, out.letterbox, 1e-6);
        assertEquals(1F, out.postFade, 1e-5F);

        // No meio: yaw deve cruzar +180 (entre 175 e 185), nunca voltar por 0.
        CameraBlend.sample(CameraBlend.DURATION_TICKS * 0.5, CameraBlend.DURATION_TICKS,
                10, 20, -30, 175F, -20F, 8F, 0.8F, 0.12,
                0, 1.62, -28, -175F, -10F, out);
        assertTrue("yaw deve cruzar +180: " + out.yaw, out.yaw > 175F && out.yaw < 185F);
        assertTrue(out.roll > 0F && out.roll < 8F);
        assertTrue(out.fovScale > 0.8F && out.fovScale < 1.0F);
        assertTrue(out.letterbox >= 0 && out.letterbox < 0.05);
        assertEquals(0.5F, out.postFade, 1e-4F);

        // No fim: exatamente na pose do jogador, roll 0, FOV 1, sem barras e sem pós-processamento.
        CameraBlend.sample(CameraBlend.DURATION_TICKS, CameraBlend.DURATION_TICKS,
                10, 20, -30, 175F, -20F, 8F, 0.8F, 0.12,
                0, 1.62, -28, -175F, -10F, out);
        assertEquals(0, out.x, 1e-6);
        assertEquals(1.62, out.y, 1e-6);
        assertEquals(-28, out.z, 1e-6);
        assertEquals(0F, CameraBlend.wrapDelta(out.yaw, -175F), 1e-4F);
        assertEquals(-10F, out.pitch, 1e-4F);
        assertEquals(0F, out.roll, 1e-6F);
        assertEquals(1F, out.fovScale, 1e-6F);
        assertEquals(0, out.letterbox, 1e-6);
        assertEquals(0F, out.postFade, 1e-6F);
    }

    @Test
    public void groupArrivalWidensPostLandingHeroShotsForParties() throws Exception {
        Scene s = Scene.parse(new String(Files.readAllBytes(
                Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_chegada.json")), Scene.UTF8));
        for (double t : new double[] { 230, 440, 565 }) {
            Scene.Sample solo = new Scene.Sample();
            Scene.Sample partyWide = new Scene.Sample();
            Scene.Sample partyNarrow = new Scene.Sample();
            s.sample(t, solo);
            s.sample(t, partyWide);
            s.sample(t, partyNarrow);
            GroupArrival.frame(solo, t, 0, 16.0 / 9.0);
            GroupArrival.frame(partyWide, t, 6, 16.0 / 9.0);
            GroupArrival.frame(partyNarrow, t, 6, 4.0 / 3.0);
            assertTrue("Grupo deve recuar câmera em t=" + t, partyWide.pos[2] < solo.pos[2] - 1.5);
            assertTrue("4:3 deve recuar mais que 16:9 em t=" + t, partyNarrow.pos[2] < partyWide.pos[2]);
            assertTrue("Grupo abre FOV com moderação em t=" + t, partyWide.fov > solo.fov && partyWide.fov <= 88.0);
        }
    }

    @Test
    public void arrivalHasPreRevealHoldAndControlledSilhouetteLook() throws Exception {
        Scene s = Scene.parse(new String(Files.readAllBytes(
                Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_chegada.json")), Scene.UTF8));
        Scene.Sample a = new Scene.Sample(), b = new Scene.Sample();
        s.sample(362, a);
        s.sample(365, b);
        assertEquals("Hold antes do impacto deve manter câmera firme", a.pos[0], b.pos[0], 1e-6);
        assertEquals(a.pos[1], b.pos[1], 1e-6);
        assertEquals(a.pos[2], b.pos[2], 1e-6);
        ScreenLook.Key look = new ScreenLook.Key();
        for (int t = 360; t <= 583; t++) {
            assertTrue(ScreenLook.sample(s.look, t, look));
            assertTrue("bloom contido na silhueta t=" + t + ": " + look.bloom, look.bloom <= 0.85);
            assertTrue("air contido na silhueta t=" + t + ": " + look.air, look.air <= 1.85);
        }
    }

    @Test
    public void captureOptionsParsesGroupFlag() {
        CaptureOptions opt = CaptureOptions.parse(new String[] { "chegada", "--grupo", "8", "--fps", "60" }, 0, false);
        assertEquals(8, opt.groupCount);
        assertEquals(60, opt.fps);
    }
}
