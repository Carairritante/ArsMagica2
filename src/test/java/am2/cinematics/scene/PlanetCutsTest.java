package am2.cinematics.scene;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

/** Os cortes que partem o planeta em pedaços: onde cada um passa, quando abre e o que fica à mostra. */
public class PlanetCutsTest {
    private static Scene read(String name) throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json")), Scene.UTF8));
    }

    private static Scene.ActorKey planet(Scene s, double t) {
        Scene.ActorKey k = new Scene.ActorKey();
        for (Scene.Actor a : s.actors) if (a.type == Scene.ActorType.PLANET && a.meta == 0) assertTrue(a.sample(t, k));
        return k;
    }

    @Test public void theVeteranCutsAgainAndAgainAndEachCutComesSooner() throws Exception {
        Scene s = read("corte");
        PlanetCuts cuts = new PlanetCuts(s);
        assertEquals(PlanetCuts.MOST, cuts.all.size());
        assertNull(cuts.landed(cuts.all.get(0).land - .01));
        int wait = Integer.MAX_VALUE;
        for (int i = 0; i < cuts.all.size(); i++) {
            PlanetCuts.Cut cut = cuts.all.get(i);
            assertEquals(1, PlanetCuts.dot(cut.normal, cut.normal), 1e-9);
            assertTrue(Math.abs(cut.depth) < .6);
            assertSame(cut, cuts.landed(cut.land));
            cuts.sample(cut.land, 320);
            assertEquals(0, cut.gap, 1e-9);
            cuts.sample(cut.land + 3, 320);
            assertTrue(cut.gap > .02);
            if (i == 0) continue;
            int since = cut.land - cuts.all.get(i - 1).land;
            assertTrue(since > 8 && since < wait);
            wait = since;
        }
    }

    @Test public void theGapsOnlyGrowUntilThePlanetBursts() throws Exception {
        Scene s = read("corte");
        PlanetCuts cuts = new PlanetCuts(s);
        double[] before = new double[cuts.all.size()];
        for (double t = 0; t <= s.duration; t += .5) {
            cuts.sample(t, 320);
            for (int i = 0; i < before.length; i++) {
                assertTrue(cuts.all.get(i).gap >= before[i] - 1e-9);
                before[i] = cuts.all.get(i).gap;
            }
            // Nada voa antes de o planeta inteiro estar em pedaços.
            if (planet(s, t).get(Scene.Channel.BURST) > 0) for (double gap : before) assertTrue(gap > .2);
        }
        assertTrue(planet(s, s.duration - 1).get(Scene.Channel.BURST) > 200);
        assertEquals(0, planet(s, cuts.all.get(5).land + 40).get(Scene.Channel.BURST), 0);
    }

    @Test public void aWholePlanetStaysWhereItIs() throws Exception {
        PlanetCuts cuts = new PlanetCuts(read("corte"));
        cuts.sample(0, 320);
        assertFalse(cuts.open());
        double[] p = { .3, -.4, .5 }, out = new double[3];
        cuts.place(p, out);
        assertArrayEquals(p, out, 1e-12);
        final int[] faces = new int[1];
        PlanetCuts.Faces count = new PlanetCuts.Faces() {
            @Override public void face(PlanetCuts.Cut cut, double[][] points, double[][] flat) { faces[0]++; }
        };
        cuts.faces(count);
        assertEquals(0, faces[0]);
        PlanetCuts none = new PlanetCuts(read("planeta"));
        none.sample(700, 320);
        assertTrue(none.all.isEmpty() && !none.open());
    }

    @Test public void eachPieceMovesInOneBlockAndAwayFromTheOthers() throws Exception {
        PlanetCuts cuts = new PlanetCuts(read("corte"));
        cuts.sample(cuts.all.get(5).land + 30, 320);
        Random random = new Random(7);
        Set<String> pieces = new HashSet<String>();
        for (int n = 0; n < 4000; n++) {
            double[] a = new double[3], b = new double[3], ma = new double[3], mb = new double[3];
            for (int k = 0; k < 3; k++) {
                a[k] = random.nextGaussian();
                b[k] = random.nextGaussian();
            }
            a = PlanetCuts.unit(a);
            b = PlanetCuts.unit(b);
            StringBuilder sa = new StringBuilder(), sb = new StringBuilder();
            for (PlanetCuts.Cut cut : cuts.all) {
                sa.append(PlanetCuts.dot(a, cut.normal) < cut.depth ? '-' : '+');
                sb.append(PlanetCuts.dot(b, cut.normal) < cut.depth ? '-' : '+');
            }
            pieces.add(sa.toString());
            cuts.place(a, ma);
            cuts.place(b, mb);
            if (sa.toString().equals(sb.toString())) assertEquals(apart(a, b), apart(ma, mb), 1e-9);
        }
        assertTrue("pedaços: " + pieces.size(), pieces.size() >= 12);
        // Dois pontos colados, um de cada lado de um corte só, ficam separados pelo vão dele.
        for (PlanetCuts.Cut cut : cuts.all) {
            double[] p = new double[3], near = new double[3], far = new double[3];
            for (int k = 0; k < 3; k++) p[k] = cut.normal[k] * (cut.depth - 1e-7);
            cuts.place(p, near);
            for (int k = 0; k < 3; k++) p[k] = cut.normal[k] * (cut.depth + 1e-7);
            cuts.place(p, far);
            assertTrue(apart(near, far) > cut.gap * .6);
        }
    }

    @Test public void theCoreShowsOnBothSidesOfEveryGap() throws Exception {
        final PlanetCuts cuts = new PlanetCuts(read("corte"));
        cuts.sample(cuts.all.get(5).land + 30, 320);
        final double[] area = new double[cuts.all.size()];
        cuts.faces(new PlanetCuts.Faces() {
            @Override public void face(PlanetCuts.Cut cut, double[][] points, double[][] flat) {
                assertEquals(points.length, flat.length);
                double sum = 0;
                for (int k = 0; k < flat.length; k++) {
                    double[] a = flat[k], b = flat[(k + 1) % flat.length];
                    sum += a[0] * b[1] - a[1] * b[0];
                    assertTrue(Math.hypot(a[0], a[1]) <= Math.sqrt(1 - cut.depth * cut.depth) + 1e-9);
                    // O pedaço anda inteiro: a face não estica.
                    assertEquals(Math.hypot(a[0] - b[0], a[1] - b[1]), apart(points[k], points[(k + 1) % points.length]), 1e-9);
                }
                area[cuts.all.indexOf(cut)] += Math.abs(sum) / 2;
            }
        });
        for (int i = 0; i < area.length; i++) {
            double wide = 1 - cuts.all.get(i).depth * cuts.all.get(i).depth;
            assertEquals(2 * Math.PI * wide, area[i], .03);
        }
    }

    @Test public void everyCutIsDrawnAcrossTheScreenWhenItLands() throws Exception {
        Scene s = read("corte");
        PlanetCuts cuts = new PlanetCuts(s);
        for (PlanetCuts.Cut cut : cuts.all) {
            cuts.sample(cut.land, 320);
            double[] line = cuts.stroke(s, cut, cut.land, 16. / 9);
            assertNotNull(line);
            double x = (line[0] + line[2]) / 2, y = (line[1] + line[3]) / 2;
            assertTrue("corte em " + cut.land + ": " + x + " " + y, x > -.1 && x < 1.1 && y > -.1 && y < 1.1);
        }
    }

    private static double apart(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }
}
