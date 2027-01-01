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
    public void allReferencedShaderPairsExist() {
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
            assertTrue(name + ".vert deve existir", new File(dir, name + ".vert").isFile());
            assertTrue(name + ".frag deve existir", new File(dir, name + ".frag").isFile());
        }
    }
}
