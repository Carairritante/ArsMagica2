package am2.cinematics.client;

import am2.cinematics.scene.PlanetCut;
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

    @Test public void shardsStartAtTheWaveAndNeverAheadOfIt() throws Exception {
        Scene s = read("corte");
        PlanetFragments f = PlanetFragments.prepare(s);
        Scene.Actor wave = find(s, Scene.ActorType.SLASH);
        Scene.ActorKey k = new Scene.ActorKey();
        assertEquals(185, f.start, 0);
        assertEquals(226, f.end, 0);
        int first = 0, last = 0;
        for (PlanetFragments.Piece p : f.pieces) {
            assertTrue(p != null && !p.sample(184.99, 0));
            if (p.heavy) continue;
            if (p.born == 185) first++;
            if (p.born > 193) last++;
            assertTrue(wave.sample(p.born, k));
            assertTrue(k.open >= PlanetCut.CONTACT && PlanetCut.span(k.open) >= Math.abs(p.angle));
            double[] point = PlanetCut.wave(new double[3], k.pos, k.scale, PlanetCut.CONTACT)[0];
            double x = p.origin[0] - k.pos[0], y = p.origin[1] - k.pos[1], z = p.origin[2] - k.pos[2];
            assertEquals(k.scale * 1.012, Math.sqrt(x * x + y * y + z * z), 1e-7);
            assertEquals(0, x * (point[1] - k.pos[1]) - y * (point[0] - k.pos[0]), 1e-7);
            if (p.born > 185) {
                assertTrue(wave.sample(p.born - .001, k));
                assertTrue(PlanetCut.span(k.open) < Math.abs(p.angle));
            }
        }
        assertTrue(first > 0 && last > 0);
    }

    @Test public void slabsCarryThroughThePauseAndCoolBeforeTheCameraReturns() throws Exception {
        Scene s = read("corte");
        Scene.Actor planet = find(s, Scene.ActorType.PLANET);
        Scene.ActorKey k = new Scene.ActorKey();
        for (int t = 199; t <= 202; t++) {
            assertTrue(planet.sample(t, k));
            assertEquals(10, k.get(Scene.Channel.SPLIT), 1e-8);
        }
        int slabs = 0;
        for (PlanetFragments.Piece p : PlanetFragments.prepare(s).pieces) {
            assertTrue(!p.sample(226, 0));
            if (!p.heavy) continue;
            slabs++;
            assertTrue(p.born >= 199 && p.born < 202);
            assertTrue(p.sample(p.born, 0));
            double turn = p.turn;
            assertTrue(p.sample(202, 0) && p.turn != turn);
            assertTrue(p.sample(p.born + .95 * p.life, 0));
            assertTrue(p.heat == 0 && p.width < p.size * .1);
        }
        assertTrue(slabs > 0);
    }

    @Test public void soloOnlyShedsTheLowerCrust() throws Exception {
        Scene s = read("planeta");
        Scene.Actor planet = find(s, Scene.ActorType.PLANET);
        Scene.ActorKey k = new Scene.ActorKey();
        PlanetFragments f = PlanetFragments.prepare(s);
        assertTrue(f.solo && f.start == 437 && f.end == 468);
        for (PlanetFragments.Piece p : f.pieces) {
            assertTrue(!p.heavy && !p.sample(436.99, 0) && !p.sample(468, 0));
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
