package am2.spell.telekinesis;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class ColossusRulesTest {
	private static final double[] EYE = {0, 70, 0}, AHEAD = {0, 0, 1};

	private static double length(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); }

	@Test public void itReachesFurtherThanTheArcaneHand(){
		for (int n = 0; n < 8; n++) assertTrue(ColossusRules.range(n) > HandRules.range(n));
		assertEquals(ColossusRules.MAX_RANGE, ColossusRules.range(50), 0);
	}

	@Test public void theBigAreThrownNearlyAsFarAsTheSmall(){
		double small = length(ColossusRules.throwVelocity(AHEAD, 1, 0)), great = length(ColossusRules.throwVelocity(AHEAD, 500, 0));
		assertTrue(great > small * 0.6);
		assertTrue("the velocity packet must hold it", length(ColossusRules.throwVelocity(AHEAD, 1, 40)) <= ColossusRules.THROW_MAX + 1e-9);
	}

	@Test public void aHeldBodyArrivesAndStays(){
		for (double volume : new double[]{0.7, 5.7, 64, 400}){
			double[] at = {0, 0, 0}, v = {0, 0, 0}, goal = {12, 5, -7};
			for (int t = 0; t < 200; t++){
				v = ColossusRules.pull(at, goal, v, volume, ColossusRules.HOLD);
				for (int i = 0; i < 3; i++) at[i] += v[i];
			}
			for (int i = 0; i < 3; i++) assertEquals("volume " + volume, goal[i], at[i], 0.05);
		}
	}

	@Test public void aSlamGoesUpAndMeetsTheGround(){
		double[] ground = {3, 64, 14};
		double span = 1.4, top = 0;
		for (int t = 0; t <= ColossusRules.RAISE_TICKS; t++) top = Math.max(top, ColossusRules.goal(EYE, AHEAD, 10, span, ColossusRules.SLAM, t, ground)[1]);
		assertTrue("lifted high", top > ground[1] + 5);
		double[] end = ColossusRules.goal(EYE, AHEAD, 10, span, ColossusRules.SLAM, ColossusRules.RAISE_TICKS + ColossusRules.FALL_TICKS, ground);
		assertEquals(3, end[0], 1e-9);
		assertEquals(14, end[2], 1e-9);
		assertTrue("on the ground, not in it", end[1] > ground[1] && end[1] <= ground[1] + span);
	}

	@Test public void anOrderBeginsWhereTheHoldWas(){
		double[] hold = ColossusRules.goal(EYE, AHEAD, 10, 1.4, ColossusRules.HOLD, 0, null);
		assertArrayEquals(hold, ColossusRules.goal(EYE, AHEAD, 10, 1.4, ColossusRules.WIND, 0, null), 1e-9);
		assertArrayEquals(hold, ColossusRules.goal(EYE, AHEAD, 10, 1.4, ColossusRules.SLAM, 0, new double[]{0, 64, 12}), 1e-9);
	}

	@Test public void theGreatAreHeldAboveTheAimAndBlocksOnIt(){
		assertEquals(0, ColossusRules.lift(0.5), 0);
		assertTrue(ColossusRules.lift(2.2) > 1.5);
		assertTrue(ColossusRules.lift(100) <= 6);
	}

	@Test public void giantsFeelItAndNothingIsEndless(){
		assertTrue(ColossusRules.slamDamage(2000, false) > ColossusRules.slamDamage(20, false) * 5);
		assertTrue("bosses lose a smaller share", ColossusRules.slamDamage(2000, true) < ColossusRules.slamDamage(2000, false));
		assertEquals(ColossusRules.MOST_DAMAGE, ColossusRules.slamDamage(1.0E9, true), 0);
		assertEquals("a gentle touch", 0, ColossusRules.throwDamage(HandRules.HIT_SPEED * 0.9, 1000, false), 0);
		assertEquals(0, ColossusRules.areaDamage(3, ColossusRules.areaRadius(3), ColossusRules.areaRadius(3), 100, false), 0);
		assertTrue(ColossusRules.areaDamage(3, 1, 8, 100, false) > ColossusRules.areaDamage(3, 7, 8, 100, false));
	}

	@Test public void aBossBreaksFreeSoonerTheMoreItIsHit(){
		assertTrue(ColossusRules.strain(ColossusRules.BOSS_TICKS - 1, 0) < 1);
		assertEquals(1, ColossusRules.strain(ColossusRules.BOSS_TICKS, 0), 0);
		assertEquals(1, ColossusRules.strain(ColossusRules.BOSS_TICKS - 3 * ColossusRules.BOSS_PER_BLOW, 3), 0);
	}

	@Test public void theHandGrowsWithWhatItHolds(){
		double last = 0;
		for (double w = 0.3; w < 20; w += 0.5){
			double size = ColossusRules.size(w, w * 1.6);
			assertTrue(size >= last && size <= 11);
			last = size;
		}
	}

	@Test public void theBoulderIsSolid(){
		Set<String> places = new HashSet<String>();
		for (int i = 0; i < 24; i++){
			double[] p = ColossusRules.boulder(i);
			assertTrue("two blocks in one place", places.add(p[0] + "," + p[1] + "," + p[2]));
			assertTrue(length(p) < 2.1);
		}
	}

	@Test public void thePrintLooksLikeAHandAndIsBounded(){
		for (double size : new double[]{1.7, 2.5, 4}){
			assertTrue("the palm", ColossusRules.print(0, 0, size) > 0);
			assertTrue("the middle finger", ColossusRules.print(size * 1.2, size * 0.17, size) > 0);
			assertEquals("beyond the fingers", 0, ColossusRules.print(size * 2.5, 0, size));
			assertEquals("beside the palm", 0, ColossusRules.print(0, -size, size));
		}
	}
}
