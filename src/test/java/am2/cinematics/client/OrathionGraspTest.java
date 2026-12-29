package am2.cinematics.client;

import am2.bosses.orathion.OrathionFrame;
import am2.bosses.orathion.OrathionRig;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** As mãos dele cercam a cópia do planeta, e o planeta de verdade só anda depois que elas se fecham. */
public class OrathionGraspTest {
    private static Scene read(String name) throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json")), Scene.UTF8));
    }

    private static Scene.Actor actor(Scene s, Scene.ActorType type) {
        for (Scene.Actor a : s.actors) if (a.type == type && a.meta == 0) return a;
        throw new AssertionError(type);
    }

    private static double far(double[] a, double[] b) {
        return Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
    }

    @Test public void bothPalmsStayOnTheCopyFromOppositeSides() throws Exception {
        Scene.ActorKey k = new Scene.ActorKey();
        OrathionFrame f = new OrathionFrame();
        OrathionRig rig = new OrathionRig();
        int seen = 0;
        for (String name : new String[] { "planeta", "corte", "derrota" }) {
            Scene s = read(name);
            for (int t = 0; t <= s.duration; t++) {
                if (!actor(s, Scene.ActorType.COLOSSUS).sample(t, k)) continue;
                OrathionDirection.sample(f, s, k, t, t, 0);
                if (f.grip < 1 || f.squeeze < 0) continue;
                rig.compute(f);
                double right = far(rig.palm(0), rig.ball), left = far(rig.palm(1), rig.ball);
                assertTrue(name + " " + t + " " + right + " " + left, right > .7 * OrathionRig.BALL && right < 1.7 * OrathionRig.BALL
                        && left > .7 * OrathionRig.BALL && left < 1.7 * OrathionRig.BALL);
                assertTrue(name + " " + t, far(rig.palm(0), rig.palm(1)) > 1.2 * OrathionRig.BALL);
                seen++;
            }
        }
        assertTrue(seen > 300);
    }

    @Test public void theWorldWaitsForTheHandsAndLeavesItsOrbitWithThem() throws Exception {
        Scene s = read("planeta");
        Scene.ActorKey world = new Scene.ActorKey(), boss = new Scene.ActorKey();
        Scene.Actor planet = actor(s, Scene.ActorType.PLANET), colossus = actor(s, Scene.ActorType.COLOSSUS);
        assertTrue(planet.sample(0, world));
        double[] orbit = world.pos.clone();
        for (int t = 0; t <= 138; t++) {
            assertTrue(planet.sample(t, world));
            assertEquals("t=" + t, 0, far(orbit, world.pos), 1e-9);
        }
        assertTrue(colossus.sample(127, boss) && boss.get(Scene.Channel.GRIP) == 1 && boss.get(Scene.Channel.SQUEEZE) > .8);
        assertTrue(planet.sample(161, world) && far(orbit, world.pos) > 20);
    }

    @Test public void withoutTheGraspNothingInTheBodyChanges() {
        OrathionFrame plain = new OrathionFrame(), aimed = new OrathionFrame();
        aimed.aimX = 40;
        aimed.aimY = 50;
        aimed.over = aimed.haul = aimed.squeeze = 1;
        plain.time = aimed.time = 77;
        OrathionRig a = new OrathionRig().compute(plain), b = new OrathionRig().compute(aimed);
        for (int i = 0; i < 4; i++) assertEquals(0, far(a.palm(i), b.palm(i)), 0);
    }
}
