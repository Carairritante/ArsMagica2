package am2.bosses.life;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

public class LifeRulesTest {
	private static LifeRules.State ready(boolean enraged, int children){
		LifeRules.State s = new LifeRules.State();
		s.enraged = enraged;
		s.children = children;
		s.hurt = s.summon = s.renew = s.tie = true;
		return s;
	}

	private static Set<BossActions> all(double distance, LifeRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 200; i++){
			BossActions a = LifeRules.choose(distance, s, last, i / 200.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void alone_itCallsItsChildrenBeforeAnythingElse(){
		assertEquals(EnumSet.of(BossActions.CLONE), all(10, ready(false, 0), BossActions.IDLE));
		assertFalse(all(10, ready(false, 1), BossActions.IDLE).contains(BossActions.CLONE));
	}

	@Test
	public void whatItCanDoDependsOnWhereAndWhen(){
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.SMASH, BossActions.LONG_CASTING), all(10, ready(false, 3), BossActions.IDLE));
		assertTrue(all(3, ready(false, 3), BossActions.IDLE).contains(BossActions.SHIELD_BASH));
		assertTrue(all(10, ready(true, 3), BossActions.IDLE).contains(BossActions.BEAM));
		assertFalse("the thread would break at once", all(14, ready(true, 3), BossActions.IDLE).contains(BossActions.BEAM));
		LifeRules.State s = ready(true, 3);
		s.feathers = true;
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(10, s, BossActions.IDLE));
		s.enraged = false;
		assertFalse(all(10, s, BossActions.IDLE).contains(BossActions.JUDGEMENT));
		s.hurt = false;
		assertFalse("whole, it has nothing to heal", all(10, s, BossActions.IDLE).contains(BossActions.LONG_CASTING));
		assertNull(LifeRules.choose(31, ready(false, 0), BossActions.IDLE, 0.5));
	}

	@Test
	public void neverTheSameMoveTwice(){
		for (boolean enraged : new boolean[]{false, true}) for (double d : new double[]{3, 10})
			for (BossActions last : all(d, ready(enraged, 2), BossActions.IDLE)) assertFalse(all(d, ready(enraged, 2), last).contains(last));
	}

	@Test
	public void everyMoveEndsAfterItsLastBlow(){
		for (boolean enraged : new boolean[]{false, true}){
			assertTrue(LifeRules.length(BossActions.VOLLEY, enraged) > LifeRules.SEED_FIRST + LifeRules.SEED_EVERY * (LifeRules.seeds(enraged) - 1));
			assertTrue(LifeRules.length(BossActions.SMASH, enraged) > LifeRules.beat(LifeRules.beats(enraged) - 1));
		}
		assertTrue(LifeRules.length(BossActions.JUDGEMENT, true) > LifeRules.FEATHER_FIRST + LifeRules.FEATHER_EVERY * (LifeRules.FEATHER_WAVES - 1));
		assertTrue(LifeRules.TIE_TO < LifeRules.TIE_END && LifeRules.RENEW_TO < LifeRules.RENEW_END && LifeRules.SUMMON_AT < LifeRules.SUMMON_END && LifeRules.CLAP_AT < LifeRules.CLAP_END);
		assertEquals(-1, LifeRules.length(BossActions.IDLE, false));
	}

	@Test
	public void aBeatStrikesOnceAndAJumpClearsIt(){
		// a jump of a player lasts 12 ticks and is over BEAT_HIGH for the most of 6
		for (double far = 2; far < LifeRules.BEAT_REACH - 1; far += 0.5D){
			int under = 0;
			for (int t = 1; t < 40; t++) if (LifeRules.struck(t, far, 0)) under++;
			assertTrue("struck at " + far, under >= 1);
			assertTrue("can be jumped at " + far, under <= 3);
		}
		assertFalse(LifeRules.struck(5, LifeRules.ring(5), LifeRules.BEAT_HIGH));
		assertFalse(LifeRules.struck(100, LifeRules.ring(100), 0));
	}

	@Test
	public void twoBeatsLeaveTimeToLand(){
		for (int i = 1; i < LifeRules.beats(true); i++) assertTrue(LifeRules.beat(i) - LifeRules.beat(i - 1) >= 14);
	}

	@Test
	public void seedsAndSoulsGoFromOneEndToTheOther(){
		double[] a = {1, 2, 3}, b = {9, 1, -4};
		assertArrayEquals(a, LifeRules.seed(a, b, 0), 1.0E-9);
		assertArrayEquals(b, LifeRules.seed(a, b, 1), 1.0E-9);
		assertEquals(1.5D + LifeRules.SEED_HIGH, LifeRules.seed(a, b, 0.5)[1], 1.0E-9);
		assertEquals(0, LifeRules.soul(0), 0);
		assertEquals(1, LifeRules.soul(1), 1.0E-9);
		assertTrue("slow at first, so that it can be caught", LifeRules.soul(0.5) < 0.25);
		double before = 0;
		for (double k = 0; k <= 1; k += 0.01){
			assertTrue(LifeRules.soul(k) >= before);
			before = LifeRules.soul(k);
		}
	}

	@Test
	public void aWaveOfFeathersLeavesRoomBetweenItsMarks(){
		for (int w = 0; w < LifeRules.FEATHER_WAVES; w++){
			double[][] marks = LifeRules.wave(w, 1.3);
			for (int i = 0; i < marks.length; i++){
				assertTrue(Math.hypot(marks[i][0], marks[i][1]) + LifeRules.FEATHER_RADIUS < LifeRules.FEATHER_FIELD);
				double[] next = marks[(i + 1) % marks.length];
				assertTrue("wave " + w, Math.hypot(marks[i][0] - next[0], marks[i][1] - next[1]) > 2 * LifeRules.FEATHER_RADIUS + 0.6D);
			}
		}
	}

	@Test
	public void holyMagicIsNoHarmAndDeathCountsTwice(){
		assertEquals(0, LifeRules.harm(SpellElement.HOLY));
		assertEquals(2, LifeRules.harm(SpellElement.DARK));
		for (SpellElement e : SpellElement.values()) assertTrue(LifeRules.harm(e) <= LifeRules.RENEW_BREAK);
	}

	@Test
	public void theGreatFeatherComesAfterTheOthersAndCanBeOutrun(){
		int last = LifeRules.FEATHER_FIRST + LifeRules.FEATHER_EVERY * (LifeRules.FEATHER_WAVES - 1);
		assertTrue(LifeRules.SPEAR_AT > last);
		assertTrue("walking is enough", LifeRules.SPEAR_RADIUS / LifeRules.SPEAR_WARN < 0.2D);
		assertTrue(LifeRules.length(BossActions.JUDGEMENT, true) > LifeRules.SPEAR_AT + LifeRules.SPEAR_WARN);
	}

	@Test
	public void aimFollowsAWalkButNotATeleport(){
		double[] s = {0, 0, 0, 0};
		for (int i = 1; i <= 20; i++) s = LifeRules.step(s, i * 0.2D, 0);
		assertEquals(0.2D, s[2], 1.0E-3);
		assertEquals(0, s[3], 0);
		s = LifeRules.step(s, 500, 500);
		assertTrue(Math.abs(s[2]) < 0.2D && s[3] == 0);
		for (int i = 0; i < 20; i++) s = LifeRules.step(s, 500, 500);
		assertEquals(0, s[2], 1.0E-3);
	}

	@Test
	public void theRebirthSingsUpwards(){
		assertEquals(-9, LifeRules.note(0));
		for (int i = 1; i < 12; i++) assertTrue(LifeRules.note(i) > LifeRules.note(i - 1));
	}
}
