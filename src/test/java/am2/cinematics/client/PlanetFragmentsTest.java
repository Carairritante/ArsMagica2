package am2.cinematics.client;

import am2.cinematics.scene.PlanetCuts;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlanetFragmentsTest {
    private static Scene read(String name) throws Exception {
        byte[] json = Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json"));
        return Scene.parse(new String(json, Scene.UTF8));
    }

    private static Scene.Actor find(Scene s, Scene.ActorType type) {
        for (Scene.Actor a : s.actors) if (a.type == type) return a;
        throw new AssertionError(type);
    }

    @Test public void chipsJumpFromTheGapsAndSlabsFromTheBlast() throws Exception {
        Scene s = read("corte");
        PlanetFragments f = PlanetFragments.prepare(s);
        PlanetCuts cuts = new PlanetCuts(s);
        Scene.Actor planet = find(s, Scene.ActorType.PLANET);
        Scene.ActorKey k = new Scene.ActorKey();
        double blast = PlanetFragments.blast(planet);
        assertEquals(416, blast, 0);
        assertEquals(cuts.all.get(0).land, f.start, 0);
        assertTrue(!f.solo && f.end > blast + 40 && f.end <= s.duration);
        int[] chips = new int[cuts.all.size()];
        int slabs = 0;
        for (PlanetFragments.Piece p : f.pieces) {
            assertTrue(!p.sample(p.born - .01, 0) && p.sample(p.born, 0) && !p.sample(p.born + p.life + .01, 0));
            assertTrue(p.sample(p.born + .95 * p.life, 0) && p.width < p.size * .1);
            assertTrue(planet.sample(p.born, k));
            double away = Math.sqrt(Math.pow(p.origin[0] - k.pos[0], 2) + Math.pow(p.origin[1] - k.pos[1], 2) + Math.pow(p.origin[2] - k.pos[2], 2)) / k.scale;
            if (p.heavy) {
                assertTrue(p.born >= blast && p.born < blast + 3 && away < 1);
                slabs++;
                continue;
            }
            assertTrue(p.born < blast && away > .7 && away < 1.6);
            chips[cuts.all.indexOf(cuts.landed(p.born))]++;
        }
        for (int count : chips) assertTrue(count > 4);
        assertTrue(slabs > 60);
    }

    @Test public void soloOnlyShedsTheLowerCrust() throws Exception {
        Scene s = read("planeta");
        Scene.Actor planet = find(s, Scene.ActorType.PLANET);
        Scene.ActorKey k = new Scene.ActorKey();
        PlanetFragments f = PlanetFragments.prepare(s);
        assertTrue(f.solo && f.start == 737 && f.end == 768);
        for (PlanetFragments.Piece p : f.pieces) {
            assertTrue(!p.heavy && !p.sample(736.99, 0) && !p.sample(768, 0));
            assertTrue(planet.sample(p.born, k));
            assertEquals(0, k.get(Scene.Channel.SPLIT), 0);
            assertTrue(p.origin[1] < k.pos[1]);
            assertTrue(p.sample(p.born, -10));
            assertEquals(p.origin[1] - 10, p.head[1], 1e-7);
        }
    }

    @Test public void debrisSlidesOnTheCurvedWardAtDifferentHeadings() throws Exception {
        Scene s = read("corte");
        PlanetFragments f = PlanetFragments.prepare(s);
        Scene.Actor planet = find(s, Scene.ActorType.PLANET);
        Scene.ActorKey k = new Scene.ActorKey();
        PlanetWard ward = new PlanetWard();
        int contacts = 0;
        for (float yaw : new float[] { 0, 53, -160 }) {
            for (double t = f.start; t < f.end; t += .25) {
                assertTrue(planet.sample(t, k));
                ward.sample(planet, k, s.sustain, t, t, 0, 0, yaw);
                for (PlanetFragments.Piece p : f.pieces) {
                    if (!p.sample(t, 0)) continue;
                    Scene.rotate(p.head, yaw, p.head);
                    Scene.rotate(p.tail, yaw, p.tail);
                    double before = p.head[1];
                    p.deflect(ward, 215);
                    if (p.head[1] > before) contacts++;
                    for (double[] point : new double[][] { p.head, p.tail }) {
                        if (Math.hypot(point[0] - ward.x(), point[2] - ward.z()) > 215) continue;
                        assertTrue(point[1] >= ward.height(215, point[0], point[2]) + p.width * .86);
                    }
                }
            }
        }
        assertTrue(contacts > 0);
    }

    @Test public void scrubbingAndReopeningMatchAtFractionalTicks() throws Exception {
        for (String name : new String[] { "corte", "planeta" }) {
            Scene s = read(name);
            PlanetFragments f = PlanetFragments.prepare(s), fresh = PlanetFragments.prepare(s);
            for (int i = 0; i < f.pieces.length; i++) {
                PlanetFragments.Piece p = f.pieces[i], q = fresh.pieces[i];
                for (double time = f.end; time >= f.start; time -= .25) {
                    p.sample(time + 3, 0);
                    if (!p.sample(time, 0)) {
                        assertEquals(0, p.width, 0);
                        assertTrue(!q.sample(time, 0));
                        continue;
                    }
                    assertTrue(q.sample(time, 0));
                    assertArrayEquals(q.head, p.head, 0);
                    assertArrayEquals(q.tail, p.tail, 0);
                    assertTrue(p.width > 0 && p.width <= p.size && p.heat >= 0 && p.heat <= 1);
                }
            }
        }
    }
}
