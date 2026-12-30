package am2.bosses.orathion.fight;

import org.junit.Test;

import static org.junit.Assert.*;

public class OrathionLeadTest {
	/** Blocks a tick of a player who sprints. */
	private static final double RUN = .28D;

	@Test public void standingStillIsAimedAtWhereOneIs() {
		assertArrayEquals(new double[]{0, 0}, OrathionRules.lead(0, 0, 24), 1E-9);
	}

	@Test public void aHastedPlayerIsNotLedFurtherThanTheLimit() {
		double[] far = OrathionRules.lead(3, -4, OrathionRules.LEAD_PLANET);
		assertEquals(9D, Math.hypot(far[0], far[1]), 1E-9);
		assertTrue(far[0] > 0 && far[1] < 0);
	}

	/** Whoever sees the mark on the ground and turns round is out before it lands, with half a second to think. */
	@Test public void turningRoundIsEnough() {
		escapes(OrathionRules.LEAD_FIST, OrathionRules.FIST_RADIUS, 32);
		escapes(OrathionRules.LEAD_PLANET, OrathionRules.PLANET_RADIUS, 40);
	}

	private static void escapes(double lead, double radius, int warning) {
		double ahead = OrathionRules.lead(RUN, 0, lead)[0], needs = (radius - ahead) / RUN;
		assertTrue("needs " + needs + " of " + warning + " ticks", needs + 10 <= warning);
	}
}
