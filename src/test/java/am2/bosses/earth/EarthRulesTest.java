package am2.bosses.earth;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;

public class EarthRulesTest {
	private static final BossActions[] MOVES = {BossActions.STRIKE, BossActions.SMASH, BossActions.THROWING_ROCK, BossActions.LEAPING, BossActions.FISSURE, BossActions.ROCK_RAIN, BossActions.JUDGEMENT};

	private static Set<BossActions> all(double distance, boolean enraged, boolean judgement, boolean canLeap, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 100; i++) found.add(EarthRules.choose(distance, enraged, judgement, canLeap, last, i / 100.0));
		return found;
	}

	@Test
	public void theHeavyMovesWaitForTheSecondPhase(){
		for (double distance : new double[]{2, 8, 25}){
			Set<BossActions> calm = all(distance, false, true, true, BossActions.IDLE);
			assertTrue(!calm.contains(BossActions.ROCK_RAIN) && !calm.contains(BossActions.JUDGEMENT));
		}
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(8, true, true, true, BossActions.IDLE));
		assertTrue(all(8, true, false, true, BossActions.IDLE).contains(BossActions.ROCK_RAIN));
	}

	@Test
	public void itPunchesOnlyWhatIsNearAndDoesNotRepeatItself(){
		assertTrue(all(2, false, false, true, BossActions.IDLE).contains(BossActions.STRIKE));
		assertTrue(!all(12, true, false, true, BossActions.IDLE).contains(BossActions.STRIKE));
		for (BossActions last : MOVES) if (last != BossActions.STRIKE && last != BossActions.JUDGEMENT){
			assertTrue(!all(2, true, false, true, last).contains(last));
			assertTrue(!all(12, true, false, true, last).contains(last));
		}
	}

	@Test
	public void aLowCeilingAndAFarTargetLeaveMovesOut(){
		assertTrue(!all(2, true, false, false, BossActions.IDLE).contains(BossActions.LEAPING));
		assertTrue(!all(12, true, false, false, BossActions.IDLE).contains(BossActions.LEAPING));
		assertTrue(!all(25, true, false, true, BossActions.IDLE).contains(BossActions.FISSURE));
		assertNull(EarthRules.choose(31, true, true, true, BossActions.IDLE, 0.5));
	}

	@Test
	public void everyMoveEndsAfterItHits(){
		for (BossActions move : MOVES) assertTrue(move.name(), EarthRules.length(move) > 0 && EarthRules.length(move) < 200);
		assertEquals(-1, EarthRules.length(BossActions.IDLE));
		assertTrue(EarthRules.PUNCH_TWO < EarthRules.PUNCH_END && EarthRules.SMASH_HIT < EarthRules.SMASH_END && EarthRules.ROCK_THROW < EarthRules.ROCK_END);
		assertTrue(EarthRules.LEAP_LAND < EarthRules.LEAP_END && EarthRules.JUDGE_LAND < EarthRules.JUDGE_END && EarthRules.DIE_BURST < EarthRules.DIE_END);
		assertTrue(EarthRules.RAIN_FIRST + (EarthRules.RAIN_COUNT - 1) * EarthRules.RAIN_EVERY < EarthRules.RAIN_END);
	}

	@Test
	public void theLeapStartsHighAndLandsWhereItSaid(){
		double[] from = {0, 64, 0}, to = {10, 66, -4};
		assertArrayEquals(from, EarthRules.leap(0, from, to, 8), 0);
		assertArrayEquals(to, EarthRules.leap(EarthRules.LEAP_LAND, from, to, 8), 0);
		assertEquals(74, EarthRules.leap(EarthRules.LEAP_TOP, from, to, 8)[1], 1.0E-9);
		double[] above = EarthRules.leap(EarthRules.LEAP_FALL, from, to, 8);
		assertArrayEquals(new double[]{10, 74, -4}, above, 1.0E-9);
		for (double t = 1; t < EarthRules.LEAP_LAND; t += 0.25){
			double[] a = EarthRules.leap(t, from, to, 8), b = EarthRules.leap(t + 0.25, from, to, 8);
			assertTrue("jumps at " + t, Math.abs(a[0] - b[0]) < 1 && Math.abs(a[1] - b[1]) < 2.5);
		}
	}

	@Test
	public void everyWarningLeavesTimeToStepAside(){
		assertTrue(EarthRules.LEAP_LAND - EarthRules.LEAP_JUMP >= 20);
		assertTrue(EarthRules.RAIN_FLIGHT >= 20);
		assertTrue(EarthRules.JUDGE_LAND - EarthRules.JUDGE_AIM >= 20);
		// the strip is shown this many ticks before the first stone comes up
		assertTrue(EarthRules.FISSURE_HIT - EarthRules.FISSURE_AIM + EarthRules.fissure(0) >= 12);
	}

	@Test
	public void itAimsAheadOfARunnerButNotOfATeleport(){
		double pace = 0;
		for (int i = 0; i < 12; i++) pace = EarthRules.pace(pace, 0.25D);
		assertEquals(0.25D, pace, 0.01D);
		for (int i = 0; i < 12; i++) pace = EarthRules.pace(pace, 0);
		assertEquals(0, pace, 0.01D);
		assertEquals(0, EarthRules.pace(0.25D, 40), 0);
	}

	@Test
	public void theSecondRingComesBeforeTheSmashIsOver(){
		assertTrue(EarthRules.SMASH_AGAIN >= 10);
		assertTrue(EarthRules.SMASH_HIT + EarthRules.SMASH_AGAIN < EarthRules.SMASH_END);
	}

	@Test
	public void theDistanceToAFissureIsToItsNearestPoint(){
		assertEquals(3, EarthRules.off(5, 3, 0, 0, 1, 0, 20), 1.0E-9);
		assertEquals(5, EarthRules.off(-3, 4, 0, 0, 1, 0, 20), 1.0E-9);
		assertEquals(5, EarthRules.off(23, 4, 0, 0, 1, 0, 20), 1.0E-9);
	}

	@Test
	public void anArcGoesUpAndEndsAtItsTarget(){
		double[] from = {0, 10, 0}, to = {8, 4, 2};
		assertArrayEquals(from, EarthRules.arc(-1, from, to, 5), 0);
		assertArrayEquals(to, EarthRules.arc(2, from, to, 5), 1.0E-9);
		assertEquals(12, EarthRules.arc(0.5, from, to, 5)[1], 1.0E-9);
		assertNotEquals(EarthRules.wave(1), EarthRules.wave(2), 0.1);
	}
}
