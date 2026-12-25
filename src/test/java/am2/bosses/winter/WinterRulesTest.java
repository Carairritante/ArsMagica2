package am2.bosses.winter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

public class WinterRulesTest {
	private static final BossActions[] MOVES = {BossActions.STRIKE, BossActions.SMASH, BossActions.LAUNCHING, BossActions.RUNE_CUT, BossActions.CHARGE, BossActions.ROCK_RAIN, BossActions.DOMAIN, BossActions.FISSURE, BossActions.JUDGEMENT, BossActions.THROWING_ROCK};

	private static Set<BossActions> all(double distance, boolean enraged, boolean zero, int fists, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 200; i++){
			BossActions a = WinterRules.choose(distance, enraged ? 2 : 1, zero, true, fists, last, i / 200.0);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void itFightsAsItAlwaysDid(){
		assertTrue(all(3, false, false, 2, BossActions.IDLE).containsAll(EnumSet.of(BossActions.STRIKE, BossActions.SMASH)));
		assertTrue(all(12, false, false, 2, BossActions.IDLE).contains(BossActions.LAUNCHING));
		assertFalse(all(12, false, false, 2, BossActions.IDLE).contains(BossActions.STRIKE));
		assertFalse(all(3, false, false, 2, BossActions.IDLE).contains(BossActions.LAUNCHING));
	}

	@Test
	public void withAFistAwayItOnlyStrikes(){
		assertEquals(EnumSet.of(BossActions.STRIKE), all(3, true, true, 1, BossActions.IDLE));
		assertTrue(all(3, true, true, 0, BossActions.IDLE).isEmpty());
		assertTrue(all(12, true, true, 1, BossActions.IDLE).isEmpty());
	}

	@Test
	public void theBlizzardBringsTheHailAndAbsoluteZero(){
		for (double d : new double[]{2, 8, 20}){
			Set<BossActions> calm = all(d, false, true, 2, BossActions.IDLE);
			assertTrue(!calm.contains(BossActions.ROCK_RAIN) && !calm.contains(BossActions.DOMAIN));
		}
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(8, true, true, 2, BossActions.IDLE));
		assertTrue(all(8, true, false, 2, BossActions.IDLE).contains(BossActions.ROCK_RAIN));
		assertNull(WinterRules.choose(31, 3, true, true, 2, BossActions.IDLE, 0.5));
	}

	@Test
	public void itDoesNotRepeatItself(){
		for (BossActions last : MOVES) if (last != BossActions.STRIKE && last != BossActions.DOMAIN) for (double d : new double[]{3, 12}) assertFalse(all(d, true, false, 2, last).contains(last));
	}

	@Test
	public void everyMoveEndsAfterItHits(){
		for (boolean enraged : new boolean[]{false, true}){
			for (BossActions move : MOVES) assertTrue(move.name(), WinterRules.length(move, enraged) > 0 && WinterRules.length(move, enraged) < 200);
			assertTrue(WinterRules.CUT_FIRST + (WinterRules.cuts(enraged) - 1) * WinterRules.CUT_EVERY < WinterRules.length(BossActions.RUNE_CUT, enraged));
		}
		assertEquals(-1, WinterRules.length(BossActions.IDLE, false));
		assertTrue(WinterRules.HAIL_FIRST + (WinterRules.HAIL_COUNT - 1) * WinterRules.HAIL_EVERY < WinterRules.HAIL_END);
		assertTrue(WinterRules.ZERO_PILLARS + 15 < WinterRules.ZERO_STAND && WinterRules.ZERO_FREEZE - WinterRules.ZERO_STAND >= 60);
		assertTrue(WinterRules.DIE_STILL < WinterRules.DIE_BURST && WinterRules.DIE_BURST < WinterRules.DIE_END && WinterRules.RISE_ROAR < WinterRules.RISE_END);
	}

	@Test
	public void coldDoesNothingUntilFireMeltsIt(){
		assertEquals(0, WinterRules.force(SpellElement.FROST, false), 0);
		assertTrue(WinterRules.force(SpellElement.FROST, true) > WinterRules.force(SpellElement.FIRE, true));
		assertEquals(2, WinterRules.force(SpellElement.FIRE, false), 0);
		assertTrue(WinterRules.force(SpellElement.LIGHTNING, true) > WinterRules.force(SpellElement.LIGHTNING, false));
		assertTrue(WinterRules.heat(SpellElement.FIRE) > 0 && WinterRules.heat(SpellElement.FROST) < 0 && WinterRules.heat(SpellElement.ARCANE) == 0);
	}

	@Test
	public void aPillarHidesOnlyWhatIsBehindIt(){
		assertTrue(WinterRules.hidden(0, 0, 11, 0.5, 8.5, 0));
		assertFalse("before it", WinterRules.hidden(0, 0, 6, 0, 8.5, 0));
		assertFalse("beside it", WinterRules.hidden(0, 0, 11, 5, 8.5, 0));
		assertFalse("on the other side", WinterRules.hidden(0, 0, -11, 0, 8.5, 0));
		for (int i = 0; i < 4; i++) assertEquals(WinterRules.PILLAR_RING, Math.hypot(WinterRules.pillar(3, 4, 0.7, i)[0] - 3, WinterRules.pillar(3, 4, 0.7, i)[1] - 4), 1.0E-9);
	}

	@Test
	public void theLowCutIsJumpedAndTheUprightOneSteppedAside(){
		assertTrue(WinterRules.cuts(0, 0, 0.3, 0, 1.8));
		assertFalse(WinterRules.cuts(0, 0, 0.3, 1.0, 2.8));
		assertTrue(WinterRules.cuts(90, 0, 0.3, 1.0, 2.8));
		assertFalse(WinterRules.cuts(90, 1.5, 0.3, 0, 1.8));
		assertFalse(WinterRules.cuts(0, WinterRules.CUT_HALF + 1, 0.3, 0, 1.8));
	}

	@Test
	public void theGreatMovesWaitForTheirPhase(){
		for (double d : new double[]{3, 12}) for (int i = 0; i <= 200; i++){
			BossActions one = WinterRules.choose(d, 1, true, true, 2, BossActions.IDLE, i / 200.0), two = WinterRules.choose(d, 2, false, true, 2, BossActions.IDLE, i / 200.0);
			assertTrue(one != BossActions.FISSURE && one != BossActions.JUDGEMENT && one != BossActions.THROWING_ROCK);
			assertTrue(two != BossActions.JUDGEMENT && two != BossActions.THROWING_ROCK);
			assertEquals(BossActions.JUDGEMENT, WinterRules.choose(d, 3, true, true, 2, BossActions.IDLE, i / 200.0));
		}
		assertTrue(all(12, true, false, 2, BossActions.IDLE).contains(BossActions.FISSURE));
	}

	@Test
	public void everyRingHasTwoWaysThroughAndTimeToReachThem(){
		assertTrue(WinterRules.through(1.0, 1.0) && WinterRules.through(1.0 + Math.PI, 1.0) && WinterRules.through(1.0 - 3 * Math.PI, 1.0));
		assertFalse(WinterRules.through(1.0 + Math.PI / 2, 1.0));
		for (int phase = 2; phase <= 3; phase++){
			double last = WinterRules.GLACIER_GO + (WinterRules.rings(phase) - 1) * WinterRules.ringsEvery(phase);
			assertTrue(last + WinterRules.GLACIER_REACH / WinterRules.GLACIER_SPEED < WinterRules.GLACIER_END + 12);
		}
		assertTrue(WinterRules.MOON_LAND - WinterRules.MOON_AIM >= 55);
		assertTrue(WinterRules.TITAN_FIRST + (WinterRules.TITAN_COUNT - 1) * WinterRules.TITAN_EVERY + WinterRules.TITAN_FLIGHT < WinterRules.TITAN_END);
	}

	@Test
	public void theColdTakesTheSameBlocksEveryTimeAndAboutAsManyAsItSays(){
		int few = 0;
		for (int x = -50; x < 50; x++) for (int z = -50; z < 50; z++){
			double patch = WinterRules.patch(x, z);
			assertTrue(patch >= 0 && patch < 1);
			assertEquals(patch, WinterRules.patch(x, z), 0);
			if (patch < 0.4) few++;
		}
		assertTrue(few > 3500 && few < 4500);
	}
}
