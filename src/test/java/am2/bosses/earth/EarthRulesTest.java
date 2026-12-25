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
	private static final BossActions[] MOVES = {BossActions.STRIKE, BossActions.SMASH, BossActions.THROWING_ROCK, BossActions.FISSURE, BossActions.ROCK_RAIN, BossActions.JUDGEMENT};

	private static Set<BossActions> all(double distance, boolean enraged, boolean judgement, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 100; i++) found.add(EarthRules.choose(distance, enraged, judgement, last, i / 100.0));
		return found;
	}

	@Test
	public void theHeavyMovesWaitForTheSecondPhase(){
		for (double distance : new double[]{2, 8, 25}){
			Set<BossActions> calm = all(distance, false, true, BossActions.IDLE);
			assertTrue(!calm.contains(BossActions.FISSURE) && !calm.contains(BossActions.ROCK_RAIN) && !calm.contains(BossActions.JUDGEMENT));
		}
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(8, true, true, BossActions.IDLE));
		assertTrue(all(8, true, false, BossActions.IDLE).contains(BossActions.ROCK_RAIN));
	}

	@Test
	public void itPunchesOnlyWhatIsNearAndDoesNotRepeatItself(){
		assertTrue(all(2, false, false, BossActions.IDLE).contains(BossActions.STRIKE));
		assertTrue(!all(12, true, false, BossActions.IDLE).contains(BossActions.STRIKE));
		for (BossActions last : MOVES) if (last != BossActions.STRIKE && last != BossActions.JUDGEMENT){
			assertTrue(!all(2, true, false, last).contains(last));
			assertTrue(!all(12, true, false, last).contains(last));
		}
	}

	@Test
	public void itWalksWhenNothingReaches(){
		assertTrue(!all(25, true, false, BossActions.IDLE).contains(BossActions.FISSURE));
		assertNull(EarthRules.choose(31, true, true, BossActions.IDLE, 0.5));
		assertNull(EarthRules.choose(12, false, false, BossActions.THROWING_ROCK, 0.5));
	}

	@Test
	public void everyMoveEndsAfterItHits(){
		for (BossActions move : MOVES) assertTrue(move.name(), EarthRules.length(move) > 0 && EarthRules.length(move) < 200);
		assertEquals(-1, EarthRules.length(BossActions.IDLE));
		assertTrue(EarthRules.PUNCH_TWO < EarthRules.PUNCH_END && EarthRules.SMASH_HIT < EarthRules.SMASH_END && EarthRules.ROCK_THROW < EarthRules.ROCK_END);
		assertTrue(EarthRules.JUDGE_LAND < EarthRules.JUDGE_END && EarthRules.DIE_BURST < EarthRules.DIE_END);
		assertTrue(EarthRules.RAIN_FIRST + (EarthRules.RAIN_COUNT - 1) * EarthRules.RAIN_EVERY < EarthRules.RAIN_END);
	}

	/** The first Guardian of many: a second or more to see each big blow coming, and room to step out of it. */
	@Test
	public void everyWarningLeavesTimeToStepAside(){
		assertTrue(EarthRules.SMASH_HIT - EarthRules.SMASH_AIM >= 20);
		assertTrue(EarthRules.ROCK_THROW - EarthRules.ROCK_LIFT >= 20);
		assertTrue(EarthRules.RAIN_FLIGHT >= 30);
		assertTrue(EarthRules.JUDGE_LAND - EarthRules.JUDGE_AIM >= 30);
		assertTrue(EarthRules.FISSURE_HIT - EarthRules.FISSURE_AIM + EarthRules.fissure(0) >= 25);
		// walking, 0.2 blocks a tick, from the middle of the mark to its rim before it lands
		assertTrue((EarthRules.SMASH_HIT - EarthRules.SMASH_AIM) * 0.2 >= EarthRules.SMASH_RADIUS);
		assertTrue(EarthRules.RAIN_FLIGHT * 0.2 >= EarthRules.RAIN_RADIUS);
		assertTrue((EarthRules.JUDGE_LAND - EarthRules.JUDGE_AIM) * 0.2 >= EarthRules.JUDGE_FAR);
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
