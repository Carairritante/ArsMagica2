package am2.cinematics.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class AirMotesTest {
    @Test public void everyMoteStaysAroundTheLensAndIsUnseenWhereItWraps() {
        double[] wind = { .03, -.01, .05 }, camera = { 812.4, 71, -2044.9 }, at = new double[4], next = new double[4];
        for (int id = 0; id < 60; id++) {
            for (double t = 0; t < 400; t += .5) {
                AirMotes.mote(id, t, 5, id % 2, wind, camera, at);
                AirMotes.mote(id, t + .5, 5, id % 2, wind, camera, next);
                double jump = 0;
                for (int i = 0; i < 3; i++) {
                    assertTrue(Math.abs(at[i]) <= 5);
                    jump = Math.max(jump, Math.abs(next[i] - at[i]));
                }
                assertTrue(at[3] >= 0 && at[3] <= 1);
                // Quem dá a volta no cubo já está apagado dos dois lados.
                if (jump > 1) assertTrue(at[3] < .1 && next[3] < .1);
            }
        }
    }

    @Test public void theSameAirForEveryoneAndSpreadOut() {
        double sum = 0;
        for (int id = 0; id < 1000; id++) {
            double h = AirMotes.hash(id, 2);
            assertTrue(h >= 0 && h < 1 && h == AirMotes.hash(id, 2));
            sum += h;
        }
        assertEquals(.5, sum / 1000, .05);
    }
}
