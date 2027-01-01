package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DirectorCaptureToolsTest {
    @Rule
    public final TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void parsesCaptureOptionsAndValidatesBounds() {
        String[] args = {
            "gravar", "chegada", "--fps", "60", "--res", "1921x1081", "--warmup", "40",
            "--de", "20", "--ate", "400", "--limpo", "--sem-texto", "--lossless", "--cells", "16", "--no-mux"
        };
        CaptureOptions opt = CaptureOptions.parse(args, 1, false);
        assertEquals("chegada", opt.sceneName);
        assertEquals(60, opt.fps);
        assertEquals(40, opt.warmupTicks);
        assertEquals(20, opt.fromTick);
        assertEquals(400, opt.toTick);
        assertTrue(opt.cleanPass);
        assertTrue(opt.noText);
        assertTrue(opt.lossless);
        assertTrue(opt.contactSheet);
        assertFalse(opt.muxAudio);
        assertEquals(16, opt.maxSheetCells);
        int[] cap = opt.resolveCaptureSize(1280, 720);
        assertEquals(1920, cap[0]);
        assertEquals(1080, cap[1]);

        CaptureOptions ss = CaptureOptions.parse(new String[] { "gravar", "planeta", "--scale", "2" }, 1, false);
        assertEquals(2560, ss.resolveCaptureSize(1280, 720)[0]);
        assertEquals(1440, ss.resolveCaptureSize(1280, 720)[1]);
        assertEquals(1280, ss.resolveOutputSize(1280, 720)[0]);
        assertEquals(720, ss.resolveOutputSize(1280, 720)[1]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnknownCaptureFlag() {
        CaptureOptions.parse(new String[] { "gravar", "chegada", "--invalida" }, 1, false);
    }

    @Test
    public void buildsExpectedFfmpegCommandsForStandardLosslessAndSupersampling() {
        CaptureOptions opt = new CaptureOptions("orathion_chegada");
        opt.fps = 60;
        File out = new File("out.mp4");
        List<String> std = VideoPipe.buildFfmpegCommand(opt, 1280, 720, 1280, 720, out);
        assertTrue(std.contains("rgb24"));
        assertTrue(std.contains("1280x720"));
        assertTrue(std.contains("-an"));
        assertTrue(std.contains("vflip"));
        assertTrue(std.contains("libx264"));
        assertTrue(std.contains("yuv420p"));

        opt.lossless = true;
        List<String> ll = VideoPipe.buildFfmpegCommand(opt, 2560, 1440, 1280, 720, out);
        assertTrue(ll.contains("libx264rgb"));
        assertTrue(ll.contains("0"));
        assertTrue(ll.contains("vflip,scale=1280:720:flags=lanczos"));
    }

    @Test
    public void contactSheetPlansOrathionCutsAndFlipsRgb24Properly() throws Exception {
        String json = new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_planeta.json")), StandardCharsets.UTF_8);
        Scene scene = Scene.parse(json);

        ContactSheet sheet = new ContactSheet(scene, 0, scene.duration, 60, 16);
        List<ContactSheet.Slot> slots = sheet.slots();
        assertTrue("expected multiple keyframe slots", slots.size() >= 8 && slots.size() <= 16);
        assertEquals(0, slots.get(0).tick);
        for (int i = 1; i < slots.size(); i++) {
            assertTrue("slots must be chronologically ordered", slots.get(i).tick > slots.get(i - 1).tick);
        }

        // Cria quadro 16x8 bottom-up: metade inferior azul, metade superior vermelha.
        int w = 16, h = 8;
        byte[] rgb = new byte[w * h * 3];
        for (int y = 0; y < h; y++) {
            boolean topInOpenGl = y >= h / 2;
            for (int x = 0; x < w; x++) {
                int off = (y * w + x) * 3;
                rgb[off] = (byte) (topInOpenGl ? 240 : 10);
                rgb[off + 1] = (byte) 20;
                rgb[off + 2] = (byte) (topInOpenGl ? 10 : 240);
            }
        }
        sheet.acceptRgb24(0, rgb, w, h);
        BufferedImage thumb = slots.get(0).thumb;
        assertNotNull(thumb);
        int topRgb = thumb.getRGB(thumb.getWidth() / 2, 2);
        int botRgb = thumb.getRGB(thumb.getWidth() / 2, thumb.getHeight() - 3);
        assertTrue("top of flipped thumb should be red", ((topRgb >> 16) & 0xFF) > 200);
        assertTrue("bottom of flipped thumb should be blue", (botRgb & 0xFF) > 200);

        File png = new File(tmp.getRoot(), "contact_sheet.png");
        sheet.writePng(png, "orathion_planeta", 1280, 720, 60);
        assertTrue(png.isFile());
        BufferedImage readBack = ImageIO.read(png);
        assertNotNull(readBack);
        assertTrue(readBack.getWidth() > 1000);
    }

    @Test
    public void audioManifestParsesRepoSoundsJsonAndBuildsMuxFilterComplex() throws Exception {
        String soundsJson = new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/arsmagica2/sounds.json")), StandardCharsets.UTF_8);
        Map<String, List<String>> table = AudioManifest.parseSoundsJson(soundsJson);
        assertTrue(table.containsKey("orathion.scene.assemble"));
        assertTrue(table.containsKey("orathion.score.arrival"));
        assertEquals(3, table.get("orathion.arm").size());

        AudioManifest manifest = new AudioManifest("orathion_chegada", 60, 0, 583, "pt");
        manifest.recordSound(262, "arsmagica2:orathion.scene.assemble", 0.9, 1.0);
        manifest.recordSound(366, "arsmagica2:orathion.scene.formed", 1.0, 1.15);
        Scene.Cue cue = new Scene.Cue();
        cue.t = 0;
        cue.name = "score.arrival";
        cue.volume = 0.75;
        cue.loop = false;
        for (int t = 0; t < 583; t++) manifest.tickScore(t, cue);
        for (int t = 0; t < 35; t++) manifest.tickLoop(t, "rift", 0.6, 1.0);
        manifest.finish();

        String dumped = manifest.toJson();
        assertTrue(dumped.contains("orathion.scene.assemble"));
        assertTrue(dumped.contains("score.arrival"));
        assertTrue(dumped.contains("orathion.rift"));

        File raw = new File(tmp.getRoot(), "raw.mp4");
        File fin = new File(tmp.getRoot(), "final.mp4");
        List<AudioManifest.MixTrack> tracks = Arrays.asList(
                new AudioManifest.MixTrack(new File("a.ogg"), 13.1, 0, 0.9, 1.0, false, 0, 0),
                new AudioManifest.MixTrack(new File("b.ogg"), 18.3, 0, 1.0, 1.15, false, 0, 0),
                new AudioManifest.MixTrack(new File("score.ogg"), 0.0, 29.15, 0.75, 1.0, true, 0, 1.5));
        List<String> cmd = AudioManifest.buildMuxCommand("ffmpeg", raw, fin, tracks, 29.15);
        int fcIdx = cmd.indexOf("-filter_complex");
        assertTrue(fcIdx > 0);
        String fc = cmd.get(fcIdx + 1);
        assertTrue(fc.contains("adelay=13100|13100"));
        assertTrue(fc.contains("asetrate="));
        assertTrue(fc.contains("afade=t=out:"));
        assertTrue(fc.contains("amix=inputs=3:duration=longest:dropout_transition=0:normalize=0"));
        assertTrue(cmd.contains("-stream_loop"));
        assertTrue(cmd.contains("copy"));
    }
}
