package am2.cinematics.scene;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlanetWardTest {
    private static final double EPS = 1e-7;
    private final PlanetWard ward = new PlanetWard();
    private final Scene.ActorKey planet = new Scene.ActorKey();

    private static Scene read(String clip) throws Exception {
        return Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_" + clip + ".json")), Scene.UTF8));
    }

    private double sample(Scene s, double time, double held, double push, double danger, float yaw) {
        for (Scene.Actor a : s.actors) {
            if (a.type != Scene.ActorType.PLANET || a.meta != 0) continue;
            assertTrue(a.sample(time, planet));
            ward.sample(a, planet, s.sustain, time, time + held, push, danger, yaw);
            return ward.height(215, ward.x(), ward.z());
        }
        throw new AssertionError("Planeta ausente");
    }

    @Test public void opensFlatTouchesAt674AndSagsWithoutMovingTheRim() throws Exception {
        Scene s = read("planeta");
        for (int frame = 639 * 4; frame <= 702 * 4; frame++) {
            double time = frame / 4.;
            double middle = sample(s, time, 0, 0, 0, 0);
            assertEquals(0, ward.x(), EPS);
            assertEquals(-80, ward.z(), EPS);
            assertEquals(PlanetWard.RIM, ward.height(215, 215, -80), EPS);
            if (time <= 677) {
                assertEquals(PlanetWard.RIM, middle, EPS);
                assertEquals(PlanetWard.RIM, ward.height(215, 27, -28), EPS);
            } else assertTrue(middle < PlanetWard.RIM);
            if (time >= 674) assertEquals(planet.pos[1] - planet.scale - 13, middle, EPS);
        }
    }

    @Test public void shieldStaysBelowTerrainAndAboveTheMageWhileHeStruggles() throws Exception {
        Scene s = read("planeta");
        double first = sample(s, 702, 0, 0, 0, 0);
        double halfway = sample(s, 702, 80, .5, 0, 0);
        double last = sample(s, 702, 160, 1, 0, 0);
        assertTrue(first > halfway + 4 && halfway > last + 4);
        assertTrue(sample(s, 702, 80, 0, .9, 0) < halfway - 5);
        for (float yaw : new float[]{0, 71, 180, -93}) {
            double[] stand = new double[3], center = new double[3];
            Scene.rotate(s.stand, yaw, stand);
            Scene.rotate(new double[]{0, 0, -80}, yaw, center);
            for (int t = 0; t <= 160; t++) {
                double middle = sample(s, 702, t, 0, t / 160., yaw);
                assertEquals(center[0], ward.x(), EPS);
                assertEquals(center[2], ward.z(), EPS);
                assertEquals(planet.pos[1] + ward.shift() - 333, middle, EPS);
                assertTrue(ward.height(215, stand[0], stand[2]) > 3);
                for (int r = 0; r <= 215; r += 5) {
                    double y = ward.height(215, ward.x() + r, ward.z());
                    assertTrue(y <= planet.pos[1] + ward.shift() - Math.sqrt(333 * 333 - r * r) + EPS);
                }
            }
        }
    }

    @Test public void resetsOnReplayAndReleasesAfterLaunch() throws Exception {
        Scene s = read("planeta");
        double solo = sample(s, 702, 160, 1, 0, 0);
        // No corte o mundo desce de novo: a tela mal o toca, e afunda quando ele bate nela.
        Scene cut = read("corte");
        assertTrue(sample(cut, 0, 0, 0, 0, 0) > PlanetWard.RIM - 12);
        assertTrue(sample(cut, 160, 0, 0, 0, 0) < solo);
        assertTrue(sample(read("derrota"), 0, 0, 0, 0, 0) < solo);
        assertEquals(PlanetWard.RIM, sample(s, 754, 160, 1, 0, 0), EPS);
        assertEquals(PlanetWard.RIM, sample(s, 664, 0, 0, 0, 0), EPS);
        assertEquals(0, ward.shift(), EPS);
        assertEquals(solo, sample(s, 702, 160, 1, 0, 0), EPS);
    }
}
