package am2.cinematics.client;

import am2.bosses.orathion.OrathionActing;
import am2.bosses.orathion.OrathionFrame;
import am2.bosses.orathion.OrathionRig;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionDirectionTest {
    private static Scene read(String name) throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json")), Scene.UTF8));
    }

    private static Scene.Actor boss(Scene s) {
        for (Scene.Actor a : s.actors) if (a.type == Scene.ActorType.COLOSSUS) return a;
        throw new AssertionError("Orathion ausente");
    }

    private static double distance(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], Math.hypot(a[1] - b[1], a[2] - b[2]));
    }

    @Test public void silentArrivalAlsoAppliesToOldLocalScripts() throws Exception {
        Scene arrival = read("chegada");
        for (Scene.Event e : arrival.events) {
            assertTrue(e.type != Scene.Type.TITLE);
            assertTrue(!"arsmagica2:orathion.phrase".equals(e.sound));
        }
        // The stock script of the versions with the greeting lasted 491 ticks; the current one is longer.
        String head = "{\"duration\":491,\"camera\":[{\"t\":0,\"pos\":[0,2,-4],\"look\":[0,1,0],\"fov\":60}],\"events\":[";
        String kept = "{\"t\":302,\"type\":\"shake\",\"duration\":34,\"strength\":1.8}]}";
        String old = head + "{\"t\":387,\"type\":\"sound\",\"name\":\"arsmagica2:orathion.phrase\"},"
                + "{\"t\":389,\"type\":\"title\",\"text\":\"Enfim, maduro.\",\"voice\":\"orathion\",\"duration\":62}," + kept;
        int expected = Scene.parse(head + kept).events.size();
        assertEquals(1, expected);
        assertEquals(expected, Scene.parse(old).events.size());
        assertEquals(expected, Scene.parse(old.replace("Enfim, maduro.", "At last… ripe.")).events.size());
        assertEquals(expected + 2, Scene.parse(old.replace("Enfim, maduro.", "Fala personalizada")).events.size());
    }

    @Test public void arrivalLooksIntoTheCloseUpThenDownToTheMage() throws Exception {
        Scene s = read("chegada");
        Scene.Sample camera = new Scene.Sample();
        Scene.ActorKey k = new Scene.ActorKey();
        OrathionFrame f = new OrathionFrame();
        for (int t : new int[]{479, 482, 495, 543, 563, 583}) {
            s.sample(t, camera);
            assertTrue(boss(s).sample(t, k) && k.yaw == 180);
            OrathionDirection.sample(f, s, k, t, t, 0);
            float[] head = new OrathionRig().compute(f).body[OrathionRig.HEAD];
            double[] face = OrathionRig.apply(head, new double[]{0, 13.85, 1.4});
            double[] target = t < 546 ? camera.pos : new double[]{s.stand[0], s.stand[1] + 1.6, s.stand[2]};
            double x = target[0] - k.pos[0] - 10 * face[0], y = target[1] - k.pos[1] - 10 * face[1];
            double z = k.pos[2] - target[2] - 10 * face[2];
            double dot = (x * head[8] + y * head[9] + z * head[10]) / Math.hypot(x, Math.hypot(y, z));
            assertTrue(dot > .98);
        }
    }

    @Test public void armsKeepClearOfTheFaceAndDoNotSnapBetweenShots() throws Exception {
        Scene.ActorKey k = new Scene.ActorKey();
        OrathionFrame f = new OrathionFrame();
        OrathionRig rig = new OrathionRig();
        for (String name : new String[]{"chegada", "planeta", "corte", "derrota"}) {
            Scene s = read(name);
            Scene.Actor a = boss(s);
            double[][] previous = new double[4][];
            for (double t = 0; t <= s.duration; t += .25) {
                if (!a.sample(t, k)) continue;
                OrathionDirection.sample(f, s, k, t, t, 0);
                rig.compute(f);
                double[] face = OrathionRig.apply(rig.body[OrathionRig.HEAD], new double[]{0, 13.85, 1.4});
                for (int i = 0; i < 4; i++) {
                    float given = i < 2 ? f.offer : f.offerBack;   // a hand he gave up no longer covers the face; a burning wrist is thinner than a palm
                    assertTrue(name + " " + t + " " + i, given >= 1 || distance(face, rig.burning(i, given)) > (given > .35f ? 4 : 4.5));
                    double[] elbow = OrathionRig.apply(rig.arms[i][OrathionRig.UPPER], new double[]{0, 3.5, 0});
                    if (previous[i] != null) assertTrue(name + " " + t + " " + i, distance(previous[i], elbow) < .35);
                    previous[i] = elbow;
                }
            }
        }
    }

    @Test public void returningToAnImpactRestoresAllFourBeamOrigins() throws Exception {
        assertEquals(0, OrathionActing.impact(-1), 0);
        assertEquals(1, OrathionActing.impact(2), 0);
        assertEquals(1, OrathionActing.impact(5), 0);
        assertEquals(0, OrathionActing.impact(16), 0);
        for (String name : new String[]{"planeta", "corte"}) {
            Scene s = read(name);
            Scene.Actor a = boss(s);
            Scene.ActorKey k = new Scene.ActorKey();
            OrathionFrame f = new OrathionFrame();
            OrathionRig body = new OrathionRig(), beams = new OrathionRig();
            for (double t : name.equals("planeta") ? new double[]{142, 636, 662, 655} : new double[]{66, 201, 280}) {
                double held = t == 662 ? 118 : 0, wave = held == 0 ? 0 : 1;
                assertTrue(a.sample(t, k));
                OrathionDirection.sample(f, s, k, t, t + held, wave);
                body.compute(f);
                assertTrue(a.sample(t - 12, k));
                OrathionDirection.sample(f, s, k, t - 12, t - 12, 0);
                assertTrue(a.sample(t, k));
                OrathionDirection.sample(f, s, k, t, t + held, wave);
                beams.compute(f);
                for (int i = 0; i < 4; i++) assertArrayEquals(body.palm(i), beams.palm(i), 0);
                f.acting = null;
                beams.compute(f);
                assertTrue(distance(body.palm(0), beams.palm(0)) > .01);
            }
        }
    }
}
