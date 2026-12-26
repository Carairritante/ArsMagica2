package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;

/** Usa o parser e as poses reais do mod sem abrir janela nem carregar o mundo. */
public class DirectorSceneTest {
    @Test public void shippedPosesCanBeInspectedBackwards() throws Exception {
        File root = new File("src/main/resources/assets/amcinematics/scenes");
        File[] files = root.listFiles();
        assertNotNull(files);
        int checked = 0;
        Pose.Key key = new Pose.Key();
        RigSample rig = new RigSample();
        for (File file : files) {
            if (!file.getName().startsWith("orathion_") || !file.getName().endsWith(".json")) continue;
            Scene scene = Scene.parse(new String(Files.readAllBytes(file.toPath()), Scene.UTF8));
            if (scene.pose.isEmpty()) continue;
            for (double t = scene.duration; t >= 0; t -= 0.25) {
                assertTrue(Pose.sample(scene.pose, t, key));
                rig.sample(key);
                for (double[] point : rig.points) {
                    for (double value : point) assertTrue(file.getName(), Double.isFinite(value));
                }
            }
            checked++;
        }
        assertTrue("Cenas do Orathion ausentes", checked > 0);
    }
}
