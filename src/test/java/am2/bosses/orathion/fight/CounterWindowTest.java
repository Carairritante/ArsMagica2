package am2.bosses.orathion.fight;

import org.junit.Test;
import static org.junit.Assert.*;

public class CounterWindowTest {
	@Test public void serverSnapshotPreservesPhaseLawGuardiansAndOriginalSpentFlag() {
		int original = 3 | 3 << 2 | 15 << 4 | 10 << 9;
		for (int span : new int[]{32, 44, 120}) {
			int fall = CounterWindow.fall(span);
			assertTrue(fall == (span == 120 ? 16 : 8));
			for (int n = span; n >= 0; n--) {
				int state = original | CounterWindow.pack(n, span, true, span - n >= fall);
				assertTrue((state & 8191) == (original | (n > 0 ? 256 : 0)));
				assertTrue(CounterWindow.present(state) == (n > 0));
				assertTrue(CounterWindow.ready(state) == (n > 0 && span - n >= fall));
				assertTrue(CounterWindow.left(state) == n);
				assertEquals((double)n / span, CounterWindow.fraction(state), .00001);
			}
		}
	}

	@Test public void missingTargetDoesNotAdvertiseAHand() {
		int state = CounterWindow.pack(19, 44, false, true);
		assertTrue(!CounterWindow.present(state) && !CounterWindow.ready(state));
		assertTrue(CounterWindow.left(state) == 19);
		assertTrue(CounterWindow.landing(new double[0][2], 44.75) == null);
	}

	private static double gap(double x, double z, double[] at) {
		return Math.hypot(Math.max(0, Math.abs(x - at[0]) - 6.5), Math.max(0, Math.abs(z - at[1]) - 6.5));
	}

	@Test public void entireHitBoxStaysInsideAndWithinReachAtEveryBearing() {
		for (int i = 0; i < 360; i++) for (int radius = 0; radius <= 45; radius++) {
			double x = radius * Math.cos(Math.toRadians(i)), z = radius * Math.sin(Math.toRadians(i));
			double[] at = CounterWindow.landing(new double[][]{{x,z}}, 44.75);
			assertTrue(Math.hypot(Math.abs(at[0]) + 6.5, Math.abs(at[1]) + 6.5) <= 44.75001);
			assertTrue(gap(x, z, at) >= .6 && gap(x, z, at) <= 3);
		}
	}

	@Test public void preferOneSharedTargetAndAvoidCoveringEitherPlayer() {
		double[][] team = {{0, 0}, {0, -17}};
		double[] at = CounterWindow.landing(team, 44.75);
		assertEquals(2, gap(0, 0, at), .001);
		assertEquals(2, gap(0, -17, at), .001);
		double[] other = CounterWindow.landing(new double[][]{{0, 0}, {0, -8.5}}, 44.75);
		assertTrue(gap(0, 0, other) >= .6 && gap(0, -8.5, other) >= .6);
	}
}
