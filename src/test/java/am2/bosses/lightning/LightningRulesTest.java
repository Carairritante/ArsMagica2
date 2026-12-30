package am2.bosses.lightning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

public class LightningRulesTest {
	private static LightningRules.State ready(boolean enraged){
		LightningRules.State s = new LightningRules.State();
		s.enraged = enraged;
		s.stat = s.rod = s.runes = s.ring = s.step = s.judgement = true;
		return s;
	}

	private static Set<BossActions> all(double distance, LightningRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 200; i++){
			BossActions a = LightningRules.choose(distance, s, last, i / 200.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void everyMoveHasItsDistanceAndNoneIsTwice(){
		assertEquals(EnumSet.of(BossActions.STRIKE, BossActions.CHARGE, BossActions.LONG_CASTING, BossActions.CASTING, BossActions.SMASH, BossActions.SPINNING), all(6, ready(false), BossActions.IDLE));
		assertFalse("static only near", all(12, ready(false), BossActions.IDLE).contains(BossActions.CHARGE));
		assertEquals("only what reaches", EnumSet.of(BossActions.STRIKE, BossActions.CASTING, BossActions.SPINNING), all(24, ready(false), BossActions.IDLE));
		for (BossActions last : all(6, ready(false), BossActions.IDLE)) assertFalse(all(6, ready(false), last).contains(last));
		assertNull(LightningRules.choose(29, ready(false), BossActions.IDLE, 0.5D));
	}

	@Test
	public void theJudgementIsOfTheSecondPhase(){
		assertFalse(all(10, ready(false), BossActions.IDLE).contains(BossActions.JUDGEMENT));
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(10, ready(true), BossActions.IDLE));
	}

	@Test
	public void withNothingReadyThereAreStillLances(){
		LightningRules.State none = new LightningRules.State();
		assertEquals(EnumSet.of(BossActions.STRIKE), all(10, none, BossActions.IDLE));
		assertEquals(EnumSet.noneOf(BossActions.class), all(10, none, BossActions.STRIKE));
	}

	@Test
	public void litDrumsProtectAndArmHim(){
		assertEquals(0.5F, LightningRules.past(LightningRules.FULL), 1.0E-6F);
		assertEquals(1.0F, LightningRules.past(0), 1.0E-6F);
		assertTrue(LightningRules.bolts(LightningRules.FULL, false) > LightningRules.bolts(0, false));
		assertTrue(LightningRules.bolts(LightningRules.FULL, true) > LightningRules.bolts(LightningRules.FULL, false));
		int sum = 0;
		for (int i = 0; i < LightningRules.DRUMS; i++) sum += LightningRules.marks(7, i);
		assertEquals(7, sum);
	}

	@Test
	public void lightningFeedsAndItsOppositesDrainTheMost(){
		assertTrue(LightningRules.drains(SpellElement.LIGHTNING) < 0);
		int fire = LightningRules.drains(SpellElement.FIRE), sword = LightningRules.drains(SpellElement.NONE);
		for (SpellElement e : new SpellElement[]{SpellElement.FROST, SpellElement.WATER, SpellElement.EARTH, SpellElement.DARK}) assertTrue(LightningRules.drains(e) > fire);
		assertTrue(fire > sword && sword > 0);
	}

	@Test
	public void theRodsStandInsideTheJudgementAndAreReachedInTime(){
		for (int i = 0; i < 4; i++){
			double[] p = LightningRules.shelter(i, 10, -4, 0.7D);
			assertEquals(LightningRules.SHELTER, Math.hypot(p[0] - 10, p[1] + 4), 1.0E-9D);
		}
		// at a walk, 0.21 blocks a tick, from the edge of the judgement to the nearest rod
		assertTrue((LightningRules.JUDGE_FALL - LightningRules.JUDGE_RODS) * 0.21D > LightningRules.JUDGE_RADIUS - LightningRules.SHELTER - LightningRules.SHELTER_RADIUS);
		assertEquals(LightningRules.JUDGE_HEIGHT, LightningRules.height(LightningRules.JUDGE_FALL), 1.0E-6D);
		assertEquals(0, LightningRules.height(LightningRules.JUDGE_END), 0);
	}

	@Test
	public void everyWarningCanBeWalkedOutOf(){
		assertTrue(LightningRules.STRIKE_WARN * 0.21D > LightningRules.STRIKE_RADIUS);
		assertTrue(LightningRules.STEP_WARN * 0.21D > LightningRules.STEP_WIDTH);
		assertTrue(LightningRules.STATIC[0] * 0.21D > LightningRules.STATIC_RADIUS);
		assertTrue(LightningRules.STEP_WARN < LightningRules.STEP_EVERY);
	}

	@Test
	public void movesEndAfterTheirLastBlow(){
		for (int bolts = 2; bolts < 7; bolts++) assertTrue(LightningRules.length(BossActions.STRIKE, true, bolts) > LightningRules.STRIKE_FIRST + LightningRules.STRIKE_EVERY * (bolts - 1) + LightningRules.STRIKE_WARN);
		assertTrue(LightningRules.length(BossActions.SPINNING, true, 0) > LightningRules.STEP_FIRST + LightningRules.STEP_EVERY * 3 + LightningRules.STEP_WARN);
		assertEquals(-1, LightningRules.length(BossActions.IDLE, false, 0));
	}

	@Test
	public void theWalkOfAPlayerIsReadFromItsPlaces(){
		double[] walk = new double[LightningRules.WATCHED * 2], blink = walk.clone();
		for (int i = 0; i < LightningRules.WATCHED; i++){
			walk[i * 2] = 10 - 0.2D * i;
			walk[i * 2 + 1] = 5 + 0.1D * i;
		}
		assertEquals(0.2D, LightningRules.pace(walk)[0], 1.0E-9D);
		assertEquals(-0.1D, LightningRules.pace(walk)[1], 1.0E-9D);
		assertEquals(0, Math.hypot(LightningRules.pace(blink)[0], LightningRules.pace(blink)[1]), 0);
		// a leap is not believed whole
		blink[0] = 40;
		assertTrue(LightningRules.pace(blink)[0] < 1);
	}

	@Test
	public void theRunesGoOffOneByOneAndCanBeLeft(){
		// from the middle of the first to out of its reach
		assertTrue(LightningRules.fuse(0) * 0.28D > LightningRules.RUNE_RADIUS + 1.0D);
		for (int i = 1; i < LightningRules.runes(true); i++) assertTrue(LightningRules.fuse(i) > LightningRules.fuse(i - 1));
	}

	@Test
	public void theSecondPulseLeavesBeforeTheMoveEnds(){
		assertTrue(LightningRules.RING_GO + LightningRules.RING_ECHO < LightningRules.RING_END);
		// a jump over the first is over before the second is there
		assertTrue(LightningRules.RING_ECHO > 12);
	}

	@Test
	public void theLineIsMeasuredFromTheSegment(){
		assertEquals(1, LightningRules.off(3, 1, 0, 0, 10, 0), 1.0E-9D);
		assertEquals(5, LightningRules.off(-3, 4, 0, 0, 10, 0), 1.0E-9D);
		assertEquals(5, LightningRules.off(3, 4, 0, 0, 0, 0), 1.0E-9D);
	}
}
