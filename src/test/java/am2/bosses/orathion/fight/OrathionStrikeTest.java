package am2.bosses.orathion.fight;

import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionStrikeTest {
	private static final double EPS = 1e-8;

	@Test public void fistClosesBeforeImpactAndHolds() {
		double[] hit = OrathionStrike.fist(0, 0);
		assertEquals(15.5, hit[1], EPS);
		assertEquals(1, hit[5], EPS);
		assertTrue(OrathionStrike.fist(-6, 0)[5] < hit[5]);
		for (double t = 0; t <= 3; t += .125) assertArrayEquals(hit, OrathionStrike.fist(t, 0), EPS);
		assertTrue(OrathionStrike.fist(6, 0)[1] > hit[1]);
	}

	@Test public void passageArrivesOnContactInsteadOfFiveTicksLater() {
		double prev = -34;
		for (double t = -16; t < 0; t += .125) {
			double y = OrathionStrike.passage(t, 0)[1];
			assertTrue(y >= prev && y < 0);
			prev = y;
		}
		for (double t = 0; t <= 3; t += .125) assertEquals(0, OrathionStrike.passage(t, 0)[1], EPS);
		assertEquals(-40, OrathionStrike.passage(76, 1)[1], EPS);
	}

	@Test public void rescuedHandOpensWithoutMovingTarget() {
		double before = 1;
		for (double t = 0; t <= 6; t += .125) {
			double[] h = OrathionStrike.grasp(20 + t, 0, OrathionRules.smooth(t / 6));
			assertEquals(0, h[0], EPS);
			assertEquals(-3, h[2], EPS);
			assertTrue(h[5] <= before + .01);
			before = h[5];
		}
		assertEquals(.25, before, EPS);
	}

	@Test public void fractionalFramesRemainBoundedAndReversible() {
		double[][] first = new double[1025][];
		for (int i = -256; i <= 768; i++) {
			double t = i / 8., exit = OrathionRules.smooth((t - 60) / 22);
			for (double[] h : new double[][]{OrathionStrike.fist(t, exit), OrathionStrike.passage(t, exit), OrathionStrike.grasp(t, exit, 0)}) {
				for (double x : h) assertTrue(Double.isFinite(x));
				assertTrue(h[5] >= 0 && h[5] <= 1);
			}
			first[i + 256] = OrathionStrike.fist(t, exit);
		}
		for (int i = 768; i >= -256; i--) {
			double t = i / 8.;
			assertArrayEquals(first[i + 256], OrathionStrike.fist(t, OrathionRules.smooth((t - 60) / 22)), 0);
		}
	}

	@Test public void allTargetCountsAndQuartersRoundTrip() {
		for (int count : new int[]{3, 5, 6}) for (int q = 0; q <= 4 * count; q++) {
			int value = OrathionStrike.gauge(count, q * .25);
			assertEquals(count, OrathionStrike.goal(value), 0);
			assertEquals(q * .25, OrathionStrike.earned(value), EPS);
		}
		assertEquals(0, OrathionStrike.goal(-1), 0);
		assertEquals(0, OrathionStrike.earned(-1), 0);
		assertEquals(0, OrathionStrike.gauge(0, 5), 0);
		assertEquals(5, OrathionStrike.earned(OrathionStrike.gauge(5, 5.75)), EPS);
	}

	@Test public void fourRepeatedElementsFillOneSegment() {
		double closed = OrathionRules.closing(true);
		for (int i = 1; i <= 4; i++) {
			closed += OrathionRules.closing(false);
			assertEquals(1 + i * .25, OrathionStrike.earned(OrathionStrike.gauge(5, closed)), EPS);
		}
	}

	@Test public void bothWristsUnwindOnlyAfterTheContactHold() {
		double[] fist = OrathionStrike.fist(0, 0), rise = OrathionStrike.passage(0, 0);
		assertTrue(OrathionStrike.fist(-6, 0)[3] < fist[3] - 10);
		for (double t = 0; t <= 3; t += .125) {
			assertArrayEquals(fist, OrathionStrike.fist(t, 0), EPS);
			assertArrayEquals(rise, OrathionStrike.passage(t, 0), EPS);
		}
		assertTrue(OrathionStrike.fist(6, 0)[3] > fist[3]);
		assertTrue(OrathionStrike.passage(6, 0)[3] > rise[3]);
		assertEquals(fist[3], OrathionStrike.fist(12, 0)[3], EPS);
		assertEquals(rise[3], OrathionStrike.passage(12, 0)[3], EPS);
	}
}
