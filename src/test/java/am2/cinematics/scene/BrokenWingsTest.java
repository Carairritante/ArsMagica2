package am2.cinematics.scene;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** As asas que a mão quebra são as mesmas com que o jogador cai na arena. */
public class BrokenWingsTest {
    private static Scene load(String name) throws Exception {
        InputStream in = BrokenWingsTest.class.getResourceAsStream("/assets/amcinematics/scenes/" + name + ".json");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) > 0;) out.write(part, 0, n);
            return Scene.parse(out.toString("UTF-8"));
        } finally {
            in.close();
        }
    }

    private static Scene.ActorKey wings(Scene scene, double time) {
        for (Scene.Actor actor : scene.actors) {
            Scene.ActorKey key = new Scene.ActorKey();
            if (actor.type == Scene.ActorType.WINGS && actor.sample(time, key)) return key;
        }
        return null;
    }

    @Test
    public void theWingsArriveAsTheyWereTaken() throws Exception {
        Scene.ActorKey fallen = wings(load("orathion_chegada"), 0);
        for (String name : new String[] { "orathion_chamado", "orathion_voz" }) {
            Scene scene = load(name);
            assertEquals(0, wings(scene, 290).get(Scene.Channel.BROKEN), 0);
            Scene.ActorKey taken = wings(scene, 399);
            assertEquals(taken.get(Scene.Channel.BROKEN), fallen.get(Scene.Channel.BROKEN), 1e-6);
            assertEquals(taken.get(Scene.Channel.FOLD), fallen.get(Scene.Channel.FOLD), 1e-6);
            assertTrue(fallen.get(Scene.Channel.BROKEN) < 1);
        }
    }

    @Test
    public void theHandHoldsUntilTheSkyCloses() throws Exception {
        for (String name : new String[] { "orathion_chamado", "orathion_voz" }) {
            Scene scene = load(name);
            boolean held = false;
            for (Scene.Actor actor : scene.actors) {
                if (actor.type != Scene.ActorType.HAND || actor.meta != 0) continue;
                Scene.ActorKey key = new Scene.ActorKey();
                for (int t = 296; t < 400; t++) {
                    assertTrue(name + " t=" + t, actor.sample(t, key));
                    assertEquals(name + " t=" + t, 1, key.get(Scene.Channel.HOLD), 1e-9);
                }
                held = true;
            }
            assertTrue(held);
            assertFalse(scene.look.isEmpty());
        }
    }
}
