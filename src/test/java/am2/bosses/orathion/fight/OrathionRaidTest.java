package am2.bosses.orathion.fight;

import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionRaidTest {
	@Test public void healthShareSurvivesAttributeCaps() {
		assertEquals(108000, OrathionRules.life(15), .001);
		for (int players = 1; players <= 15; players++) {
			double life = OrathionRules.life(players);
			for (double max : new double[]{life, 1024, 32767}) {
				double loss = OrathionRules.healthUnits(100, players, max);
				assertEquals(100 / life, loss / max, 1e-9);
			}
		}
	}

	@Test public void volleysLeaveThreeBlocksBetweenWarnings() {
		for (int standing = 1; standing <= 15; standing++) {
			assertEquals(standing <= 5 ? 1 : standing <= 10 ? 2 : 3, OrathionRules.volley(standing), 0);
		}
		double[] a = {3, 4};
		assertTrue(!OrathionRules.separate(20.99, 4, a));
		assertTrue(OrathionRules.separate(21, 4, a));
		for (int hits = 3; hits <= 8; hits++) {
			int gauge = OrathionStrike.gauge(hits, hits - 1);
			assertEquals(hits, OrathionStrike.goal(gauge), 0);
			assertEquals(hits - 1, OrathionStrike.earned(gauge), 0);
		}
	}
}
