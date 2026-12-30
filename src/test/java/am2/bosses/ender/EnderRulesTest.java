package am2.bosses.ender;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;

public class EnderRulesTest {
	private static EnderRules.State ready(boolean enraged){
		EnderRules.State s = new EnderRules.State();
		s.enraged = enraged;
		s.hole = s.roar = s.cocoon = s.rush = s.hands = s.eye = s.struck = s.gash = s.pillars = true;
		return s;
	}

	private static Set<BossActions> all(double distance, EnderRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 200; i++){
			BossActions a = EnderRules.choose(distance, s, last, i / 200.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void theFirstPhaseHasAllTheOldMovesAndNoneTwice(){
		Set<BossActions> moves = all(8, ready(false), BossActions.IDLE);
		assertEquals(EnumSet.of(BossActions.SPINNING, BossActions.STRIKE, BossActions.LAUNCHING, BossActions.SMASH, BossActions.LONG_CASTING, BossActions.SHIELD_BASH, BossActions.CHARGE, BossActions.CASTING), moves);
		for (BossActions last : moves) assertFalse(all(8, ready(false), last).contains(last));
		assertNull(EnderRules.choose(53, ready(false), BossActions.IDLE, 0.5));
	}

	@Test
	public void theEyeComesFirstAndOnlyInTheSecondPhase(){
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(8, ready(true), BossActions.IDLE));
		EnderRules.State s = ready(true);
		s.eye = false;
		assertFalse(all(8, s, BossActions.IDLE).contains(BossActions.JUDGEMENT));
		assertTrue(all(8, s, BossActions.IDLE).containsAll(EnumSet.of(BossActions.RUNE_CUT, BossActions.VOLLEY)));
	}

	@Test
	public void theEndOfAllComesBeforeEverythingElse(){
		EnderRules.State s = ready(true);
		s.last = true;
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(8, s, BossActions.IDLE));
	}

	/** One breath of the last hole ends just before what falls in is heard, and never while the pillars are still falling. */
	@Test
	public void theHoleBreathesTwiceBetweenThePillarsAndTheBlast(){
		int beats = 0;
		for (int tick = 0; tick <= EnderRules.LAST_END; tick++) if (EnderRules.beat(tick)){
			beats++;
			assertTrue(tick > EnderRules.LAST_PILLARS + EnderRules.PILLAR_WARN + 20 && tick < EnderRules.LAST_BLAST - 40);
		}
		assertEquals(2, beats);
	}

	/** Whoever jumps in time is over a crescent for longer than it takes to pass. */
	@Test
	public void aJumpClearsACrescent(){
		double y = 0, speed = 0.42D;
		int over = 0;
		for (int tick = 0; tick < 14; tick++){
			y += speed;
			speed = (speed - 0.08D) * 0.98D;
			if (y > 0.3D * 1.8D + EnderRules.WAVE_THICK) over++;
		}
		assertTrue(over > 2 * (0.6D / EnderRules.WAVE_SPEED + 1));
	}

	@Test
	public void onlyWhatIsBehindAPillarIsHidden(){
		assertTrue(EnderRules.sheltered(12, 0, 0, 0, 9, 0));
		assertTrue(EnderRules.sheltered(12, 1, 0, 0, 9, 0));
		assertFalse("before it", EnderRules.sheltered(6, 0, 0, 0, 9, 0));
		assertFalse("beside it", EnderRules.sheltered(12, 6, 0, 0, 9, 0));
		double corner = EnderRules.SHELTER_FAR + EnderRules.PILLAR_HALF * 1.42D + 0.5D;
		assertTrue("room behind it, in the arena", corner + 3 < EnderRules.ARENA);
		assertTrue("a pillar is as wide as what it hides", EnderRules.SHELTER_WIDTH >= EnderRules.PILLAR_HALF);
		assertFalse("on the other side", EnderRules.sheltered(-12, 0, 0, 0, 9, 0));
	}

	@Test
	public void thereIsRoomBetweenTheClawsAndTimeToReachAPillar(){
		assertTrue(EnderRules.GASH_APART > 2 * EnderRules.GASH_WIDTH + 1);
		assertTrue(EnderRules.LAST_PILLARS + EnderRules.PILLAR_WARN < EnderRules.LAST_PULL);
		assertTrue(EnderRules.LAST_BLAST - EnderRules.LAST_PULL > 80);
	}

	@Test
	public void whatIsLargerCanStillBeEscapedOnFoot(){
		double sprint = 0.28D, reacts = 6;
		assertTrue("hands", EnderRules.HANDS_RADIUS < sprint * (EnderRules.HANDS_WARN - reacts));
		assertTrue("great hands", EnderRules.HANDS_BIG < sprint * (EnderRules.HANDS_BIG_WARN - reacts));
		assertTrue("pillars", EnderRules.PILLAR_RADIUS < sprint * (EnderRules.PILLAR_WARN - reacts));
		assertTrue("claws", EnderRules.GASH_WIDTH < sprint * (EnderRules.GASH_WARN - reacts));
		assertTrue("rush", EnderRules.RUSH_WIDTH < sprint * (EnderRules.RUSH_WARN - reacts));
		// a jump is above 0.9 for some five ticks, and takes twelve
		assertTrue("crescents", 0.3D * 1.8D + EnderRules.WAVE_THICK < 0.95D && EnderRules.WAVE_EVERY >= 12);
	}

	@Test
	public void heWrapsHimselfOnlyWhenStruckAndRoarsOnlyWhenHeard(){
		EnderRules.State s = ready(false);
		s.struck = false;
		assertFalse(all(8, s, BossActions.IDLE).contains(BossActions.SHIELD_BASH));
		assertFalse(all(EnderRules.ROAR_REACH + 1, s, BossActions.IDLE).contains(BossActions.LONG_CASTING));
		assertFalse("the rush needs room", all(3, s, BossActions.IDLE).contains(BossActions.CHARGE));
	}

	@Test
	public void everyMoveEndsAfterItsLastBlow(){
		for (boolean enraged : new boolean[]{false, true}){
			assertTrue(EnderRules.WAVE_FIRST + EnderRules.WAVE_EVERY * (EnderRules.waves(enraged) - 1) < EnderRules.length(BossActions.STRIKE, enraged));
			assertTrue(EnderRules.PEARL_FIRST + EnderRules.PEARL_EVERY * (EnderRules.pearls(enraged) - 1) < EnderRules.length(BossActions.LAUNCHING, enraged));
			assertTrue(EnderRules.HANDS_FIRST + EnderRules.HANDS_EVERY * (EnderRules.hands(enraged) - 1) + EnderRules.HANDS_WARN < EnderRules.length(BossActions.CASTING, enraged));
			assertTrue(EnderRules.stuck(enraged) < EnderRules.length(BossActions.CHARGE, enraged));
		}
		assertTrue(EnderRules.STEP_GO < EnderRules.STEP_OUT && EnderRules.STEP_OUT < EnderRules.STEP_CLAW && EnderRules.STEP_CLAW < EnderRules.STEP_END);
		assertTrue(EnderRules.HOLE_OPEN < EnderRules.HOLE_STOP && EnderRules.HOLE_STOP < EnderRules.HOLE_END);
		assertTrue(EnderRules.ROAR_AT < EnderRules.ROAR_END && EnderRules.COCOON_BURST < EnderRules.COCOON_END);
		assertTrue(EnderRules.EYE_FIRST + EnderRules.EYE_EVERY * (EnderRules.EYE_COUNT - 1) + EnderRules.EYE_OPEN < EnderRules.length(BossActions.JUDGEMENT, true));
		assertTrue(EnderRules.GASH_FIRST + EnderRules.GASH_EVERY * (EnderRules.GASH_COUNT - 1) + EnderRules.GASH_WARN < EnderRules.length(BossActions.RUNE_CUT, true));
		assertTrue(EnderRules.PILLAR_FIRST + EnderRules.PILLAR_EVERY * (EnderRules.PILLAR_COUNT - 1) + EnderRules.PILLAR_WARN < EnderRules.length(BossActions.VOLLEY, true));
		assertTrue(EnderRules.LAST_BLAST < EnderRules.length(BossActions.DOMAIN, true));
		assertTrue(EnderRules.EYE_OPEN < EnderRules.EYE_EVERY && EnderRules.DIE_BURST < EnderRules.DIE_END);
	}

	@Test
	public void heIsGoneWhileInTheGroundAndComesBack(){
		assertFalse(EnderRules.away(BossActions.SPINNING, EnderRules.STEP_GO - 1, false));
		assertTrue(EnderRules.away(BossActions.SPINNING, EnderRules.STEP_GO, false));
		assertFalse(EnderRules.away(BossActions.SPINNING, EnderRules.STEP_OUT, false));
		assertTrue(EnderRules.parry(BossActions.SPINNING, EnderRules.STEP_OUT) && EnderRules.parry(BossActions.SPINNING, EnderRules.STEP_CLAW));
		assertFalse(EnderRules.parry(BossActions.SPINNING, EnderRules.STEP_CLAW + 1) || EnderRules.parry(BossActions.STRIKE, EnderRules.STEP_OUT));
		assertFalse(EnderRules.away(BossActions.CHARGE, EnderRules.stuck(true), true));
	}

	@Test
	public void theRushPassesOnceForEachLane(){
		for (boolean enraged : new boolean[]{false, true}){
			int passes = 0;
			double before = -1;
			for (int t = EnderRules.RUSH_UP; t < EnderRules.stuck(enraged); t++){
				double k = EnderRules.along(t, enraged);
				if (before < 0 && k >= 0) passes++;
				if (before >= 0 && k >= 0) assertTrue(k > before);
				before = k;
			}
			assertEquals(EnderRules.passes(enraged), passes);
			assertEquals(2, EnderRules.along(EnderRules.stuck(enraged), enraged), 0);
		}
	}

	@Test
	public void turningTheFaceAwayIsEnough(){
		assertTrue(EnderRules.meets(0, 0, 1, 0, 0, 9));
		assertTrue(EnderRules.meets(0, 0, 1, 4, 4, 9));
		assertFalse(EnderRules.meets(1, 0, 0, 0, 0, 9));
		assertFalse(EnderRules.meets(0, 0, -1, 0, 0, 9));
	}

	@Test
	public void aLaneHasItsLengthAndWidth(){
		assertEquals(0, EnderRules.off(5, 0, 0, 0, 10, 0), 1.0E-9);
		assertEquals(2, EnderRules.off(5, 2, 0, 0, 10, 0), 1.0E-9);
		assertEquals(3, EnderRules.off(13, 0, 0, 0, 10, 0), 1.0E-9);
		assertEquals(5, EnderRules.off(3, 4, 0, 0, 0, 0), 1.0E-6);
	}
}
