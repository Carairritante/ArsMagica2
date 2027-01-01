package am2.cinematics.client;

import am2.bosses.orathion.client.OrathionLines;
import am2.cinematics.scene.Scene;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class NarrativeUiTest {

    @Test
    public void letterboxSafeAreaNeverOverlapsBarsAcrossResolutions() {
        int[] heights = { 200, 240, 360, 480, 540, 720 };
        float[] boxHeights = { 28F, 44F, 64F };
        double[] yFractions = { 0.10, 0.50, 0.745, 0.775, 0.90 };
        for (int h : heights) {
            int bar = NarrativeLayout.letterboxBar(h, 0.12, 50, 500, true);
            assertTrue(bar > 0);
            for (float boxH : boxHeights) {
                for (double yf : yFractions) {
                    float top = NarrativeLayout.clampTop((float) (h * yf) - boxH * 0.5F, boxH, h, bar);
                    assertTrue("top inside top letterbox for h=" + h, top >= bar + NarrativeLayout.SAFE_MARGIN - 0.01F);
                    assertTrue("bottom inside bottom letterbox for h=" + h,
                            top + boxH <= h - bar - NarrativeLayout.SAFE_MARGIN + 0.01F);
                }
                float effortY = NarrativeLayout.effortTop(boxH, h, bar);
                assertTrue("effort overlaps bottom bar for h=" + h,
                        effortY + boxH <= h - bar - NarrativeLayout.SAFE_MARGIN + 0.01F);
            }
        }
        assertEquals(0, NarrativeLayout.letterboxBar(480, 0.12, 50, 500, false));
    }

    @Test
    public void tickEnvelopeAnimatesInHoldsAndAnimatesOutDeterministically() {
        assertEquals(0F, NarrativeLayout.envelope(-1, 60, 8, 10), 1e-6F);
        assertEquals(0F, NarrativeLayout.envelope(0, 60, 8, 10), 1e-6F);
        assertTrue(NarrativeLayout.envelope(4, 60, 8, 10) > 0.7F);
        assertEquals(1F, NarrativeLayout.envelope(25, 60, 8, 10), 1e-6F);
        assertTrue(NarrativeLayout.envelope(56, 60, 8, 10) < 0.85F);
        assertEquals(0F, NarrativeLayout.envelope(60, 60, 8, 10), 1e-6F);
    }

    @Test
    public void allOrathionCutsceneTitlesAreLocalizedInPtAndEn() throws Exception {
        File dir = new File("src/main/resources/assets/amcinematics/scenes");
        File[] files = dir.listFiles();
        assertNotNull(files);
        int checked = 0;
        for (File f : files) {
            if (!f.getName().startsWith("orathion_") || !f.getName().endsWith(".json")) continue;
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
            Scene scene = Scene.parse(raw);
            for (Scene.Event e : scene.events) {
                if (e.type != Scene.Type.TITLE || e.voice == Scene.Voice.NARRATOR) continue;
                boolean other = e.voice == Scene.Voice.UNKNOWN;
                OrathionLines line = OrathionLines.find(e.text, e.subtitle, other);
                assertNotNull("Missing OrathionLines localization for " + f.getName() + ": " + e.text, line);
                String[] pt = line.rows("pt_BR");
                String[] en = line.rows("en_US");
                assertEquals(pt.length, en.length);
                assertNotEquals("English row should differ from Portuguese for " + e.text, pt[0], en[0]);
                checked++;
            }
        }
        assertTrue("Expected at least 10 localized Orathion titles, checked " + checked, checked >= 10);
    }
}
