package am2.bosses.orathion.fight;

import org.junit.Test;

import java.util.UUID;
import java.util.Random;

import static am2.bosses.BossActions.*;
import static org.junit.Assert.*;

public class EchoCoordinationTest {
	private final UUID a = new UUID(0L, 1L), b = new UUID(0L, 2L);

	@Test public void balancesEvenWhenEveryoneIsClosestToTheSameMage() {
		Random random = new Random(42);
		for (int n = 1; n <= 16; n++) {
			int[] load = new int[n];
			double[] distance = new double[n];
			for (int i = 0; i < 10; i++) {
				for (int j = 1; j < n; j++) distance[j] = 1 + 900 * random.nextDouble();
				load[EchoCoordination.choose(load, distance, -1)]++;
				for (int v : load) assertTrue(v >= (i + 1) / n && v <= (i + n) / n);
			}
		}
	}

	@Test public void avoidsTargetFlickerAndRespectsCommittedAttacks() {
		int[] load = {1, 1};
		assertTrue(EchoCoordination.choose(load, new double[]{25, 100}, 1) == 1);
		assertTrue(EchoCoordination.choose(load, new double[]{25, 101}, 1) == 0);
		assertTrue(EchoCoordination.choose(new int[]{2, 1}, new double[]{1, 400}, 0) == 1);
	}

	@Test public void perPlayerSpacingAndCommonClockAreIndependent() {
		EchoCoordination e = new EchoCoordination();
		assertTrue(e.begin(10, a, STRIKE, 3, 0, false));
		assertTrue(!e.begin(14, b, STRIKE, 3, 0, false));
		assertTrue(e.begin(15, b, STRIKE, 3, 0, false));
		assertTrue(!e.begin(25, a, STRIKE, 3, 1, false));
		assertTrue(e.begin(26, a, STRIKE, 10, 1, false));
		assertTrue(!e.begin(37, a, STRIKE, 10, 1, false));
		assertTrue(!e.begin(38, a, STRIKE, 10, 2, false));
		assertTrue(e.begin(38, a, STRIKE, 10, 1, false));
	}

	@Test public void areaCastsWaitUntilBothTheTimerAndPreviousCastAreDone() {
		EchoCoordination e = new EchoCoordination();
		assertTrue(e.begin(1, a, DOMAIN, 10, 0, false));
		assertTrue(!e.begin(24, a, STRIKE, 10, 1, true));
		assertTrue(e.begin(25, a, STRIKE, 10, 1, true));
		assertTrue(!e.begin(60, b, JUDGEMENT, 10, 0, false));
		assertTrue(!e.begin(61, b, ROCK_RAIN, 10, 0, true));
		assertTrue(e.begin(61, b, ROCK_RAIN, 10, 0, false));
	}

	@Test public void arenasAndPhaseResetsAreIndependent() {
		EchoCoordination e = new EchoCoordination();
		assertTrue(e.begin(42, a, DOMAIN, 10, 1, false));
		assertTrue(new EchoCoordination().begin(42, a, DOMAIN, 10, 0, false));
		e.clear();
		assertTrue(e.begin(43, a, DOMAIN, 2, 0, false));
	}

	@Test public void recoveryAndEntranceDoNotConsumeAnAttackSlot() {
		assertTrue(!EchoCoordination.attacking(IDLE) && !EchoCoordination.attacking(RISING));
		assertTrue(!EchoCoordination.attacking(STAGGERED) && !EchoCoordination.attacking(ENRAGING));
		assertTrue(EchoCoordination.attacking(BEAM) && EchoCoordination.attacking(CHARGE));
	}
}
