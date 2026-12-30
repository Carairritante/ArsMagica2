package am2.cinematics.client;

import am2.bosses.orathion.OrathionFrame;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Os planetas já estão na dimensão; ele se monta da mana deles, no lugar, sem subir de baixo. */
public class OrathionRisingTest {
    private static Scene arrival() throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_chegada.json")), Scene.UTF8));
    }

    private static Scene.Actor actor(Scene scene, Scene.ActorType type) {
        for (Scene.Actor a : scene.actors) if (a.type == type) return a;
        return null;
    }

    @Test public void planetsAreThereFromTheFirstTickAndNeverFade() throws Exception {
        Scene s = arrival();
        Scene.ActorKey k = new Scene.ActorKey();
        for (int t = 0; t <= s.duration; t++) {
            assertTrue("t=" + t, actor(s, Scene.ActorType.COLOSSUS).sample(t, k));
            assertEquals("t=" + t, 1, k.get(Scene.Channel.PLANETS), 0);
            assertEquals("t=" + t, -40, k.pos[1], 0);
            assertEquals("t=" + t, 110, k.pos[2], 0);
        }
    }

    @Test public void heIsUnseenUntilTheManaGathersThenOnlyBecomesMoreWhole() throws Exception {
        Scene s = arrival();
        Scene.ActorKey k = new Scene.ActorKey();
        OrathionFrame f = new OrathionFrame();
        assertNotNull(actor(s, Scene.ActorType.STRANDS));
        double last = 1;
        for (int t = 0; t <= s.duration; t++) {
            actor(s, Scene.ActorType.COLOSSUS).sample(t, k);
            OrathionDirection.sample(f, s, k, t, t, 0);
            assertEquals("t=" + t, t < 366 ? 0 : 1, f.alpha, 1e-6);
            assertTrue("t=" + t, f.death <= last + 1e-6);
            last = f.death;
        }
        assertEquals(0, last, 0);
    }
}
