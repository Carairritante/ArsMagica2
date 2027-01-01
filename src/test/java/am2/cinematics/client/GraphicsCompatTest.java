package am2.cinematics.client;

import am2.cinematics.client.GraphicsCompat.PostPolicy;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GraphicsCompatTest {

    @Test
    public void postPolicyRespectsShaderPackAndOverrides() {
        assertEquals(PostPolicy.FULL, GraphicsCompat.decidePostPolicy(null, false, false, false));
        assertEquals(PostPolicy.FULL, GraphicsCompat.decidePostPolicy("auto", false, true, false));
        assertEquals(PostPolicy.IMPACT_ONLY, GraphicsCompat.decidePostPolicy(null, true, false, false));
        assertEquals(PostPolicy.IMPACT_ONLY, GraphicsCompat.decidePostPolicy("auto", true, false, false));
        assertEquals(PostPolicy.IMPACT_ONLY, GraphicsCompat.decidePostPolicy("safe", false, false, false));
        assertEquals(PostPolicy.IMPACT_ONLY, GraphicsCompat.decidePostPolicy("impact", false, false, false));
        assertEquals(PostPolicy.FULL, GraphicsCompat.decidePostPolicy("full", true, false, false));
        assertEquals(PostPolicy.FULL, GraphicsCompat.decidePostPolicy("force", true, false, false));
        assertEquals(PostPolicy.OFF, GraphicsCompat.decidePostPolicy("off", false, false, false));
        assertEquals(PostPolicy.OFF, GraphicsCompat.decidePostPolicy("none", true, false, false));
        // NoGFX sempre desliga o pós-processamento, mesmo com override full.
        assertEquals(PostPolicy.OFF, GraphicsCompat.decidePostPolicy("full", false, false, true));
    }

    @Test
    public void cinematicLookShaderAvoidsScreenSpaceDerivativesAndDeclaresTexelUniform() throws Exception {
        File frag = new File("src/main/resources/assets/arsmagica2/shaders/cinematic_look.frag");
        assertTrue("cinematic_look.frag deve existir", frag.isFile());
        String src = new String(Files.readAllBytes(frag.toPath()), StandardCharsets.UTF_8);
        assertTrue("cinematic_look.frag deve declarar uniform vec2 uTexel", src.contains("uniform vec2 uTexel"));
        assertFalse("cinematic_look.frag não deve chamar dFdx(", src.contains("dFdx("));
        assertFalse("cinematic_look.frag não deve chamar dFdy(", src.contains("dFdy("));
    }

    @Test
    public void allReferencedShaderPairsExistAndAvoidLegacyClipVertex() throws Exception {
        String[] shaders = {
                "cinematic_look",
                "orathion_blocks",
                "orathion_body",
                "orathion_core",
                "orathion_planet",
                "orathion_screen",
                "slash_air"
        };
        File dir = new File("src/main/resources/assets/arsmagica2/shaders");
        for (String name : shaders) {
            File vert = new File(dir, name + ".vert");
            File frag = new File(dir, name + ".frag");
            assertTrue(name + ".vert deve existir", vert.isFile());
            assertTrue(name + ".frag deve existir", frag.isFile());
            String vertSrc = new String(Files.readAllBytes(vert.toPath()), StandardCharsets.UTF_8);
            assertFalse(name + ".vert não deve usar gl_ClipVertex (falha no Core Profile da Angelica)",
                    vertSrc.contains("gl_ClipVertex"));
        }
        String bodyFrag = new String(Files.readAllBytes(new File(dir, "orathion_body.frag").toPath()), StandardCharsets.UTF_8);
        assertTrue("orathion_body.frag deve declarar uniform vec4 uClipPlane", bodyFrag.contains("uniform vec4 uClipPlane"));
    }

    @Test
    public void clipPlaneEyeTransformMatchesAffineModelView() {
        // Translação (10, -4, 3) + identidade: plano x >= 2 (1,0,0,-2) em obj vira x_eye >= 12 -> (1,0,0,-12).
        float[] mv = {
                1, 0, 0, 0,
                0, 1, 0, 0,
                0, 0, 1, 0,
                10, -4, 3, 1
        };
        float[] eye = new float[4];
        GraphicsCompat.transformPlaneToEye(mv, 1, 0, 0, -2, eye);
        assertEquals(1f, eye[0], 1e-5f);
        assertEquals(0f, eye[1], 1e-5f);
        assertEquals(0f, eye[2], 1e-5f);
        assertEquals(-12f, eye[3], 1e-5f);
    }
}
