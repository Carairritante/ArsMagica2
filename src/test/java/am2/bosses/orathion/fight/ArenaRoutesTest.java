package am2.bosses.orathion.fight;

import org.junit.Test;
import static org.junit.Assert.*;

public class ArenaRoutesTest {
	@Test public void timeAndPositionMustBothOverlap() {
		ArenaRoutes r = new ArenaRoutes(0);
		r.mark(5.2, 0, 1.7, 20, 20);
		assertTrue(!r.clear(0, 0, 10, 0, 0, 50));
		assertTrue(r.clear(0, 0, 10, 0, 15, 60));
		assertTrue(r.clear(0, 0, 0, 10, 0, 50));
		r.mark(10, 0, 2.9, 54, 154);
		assertTrue(!r.clear(0, 0, 10, 0, 15, 60));
	}

	@Test public void soloShelterAvoidsPoolAndKeepsTheWholeCircleOnTheDisc() {
		ArenaRoutes r = new ArenaRoutes(512);
		r.player(512, 0);
		r.mark(540, 0, 3.8, 0, 126);
		double[] s = r.shelter(0, 178);
		assertTrue(s != null && Math.abs(s[1]) > 1);
		assertTrue(Math.hypot(s[0] - 512, s[1]) + OrathionRules.SHELTER_RADIUS <= 45);
	}

	@Test public void bothEdgesReachTheSameShelterBeforeTheFirstWave() {
		for (int i = 0; i < 64; i++) {
			ArenaRoutes r = new ArenaRoutes(-512);
			r.player(-557, 0);
			r.player(-467, 0);
			double[] s = r.shelter(i * Math.PI / 32, 178);
			assertTrue(s != null);
			for (int x : new int[]{-557, -467})
				assertTrue(Math.hypot(s[0] - x, s[1]) - 6 <= .26 * (178 - 7));
		}
	}

	@Test public void noDestinationIfWaitingInAnActivePoolIsRequired() {
		ArenaRoutes r = new ArenaRoutes(0);
		r.player(0, 0);
		r.mark(0, 0, 2.9, 0, 100);
		assertTrue(r.shelter(0, 178) == null);
		assertTrue(!r.escape(0, 0, 0, 0, 34));
	}

	@Test public void handAllowsTimeForReactionAtBothEdges() {
		for (int n : new int[]{1, 2, 10}) for (int i = 0; i < 360; i++) {
			double x = Math.cos(Math.toRadians(i)), z = Math.sin(Math.toRadians(i));
			ArenaRoutes r = new ArenaRoutes(0);
			assertTrue(r.escape(45 * x, 45 * z, 42 * x, 42 * z, ArenaRoutes.gripWarning(n)));
			assertTrue(!r.escape(0, 0, 0, 0, 14));
			assertTrue(r.escape(0, 0, 0, 0, ArenaRoutes.gripWarning(n)));
		}
	}

	@Test public void ringOfFireClosesAndReopensWithoutChangingAnExistingRoute() {
		ArenaRoutes r = new ArenaRoutes(0);
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			r.mark(6 * Math.cos(a), 6 * Math.sin(a), 2.9, 10, 90);
		}
		assertTrue(!r.escape(0, 0, 0, 0, 34));
		assertTrue(new ArenaRoutes(0).escape(0, 0, 0, 0, 34));
		assertTrue(!r.escape(0, 0, 0, 0, 34));
	}
}
