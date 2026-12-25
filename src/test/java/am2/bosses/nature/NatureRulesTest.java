package am2.bosses.nature;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

public class NatureRulesTest {
	private static NatureRules.State ready(boolean enraged){
		NatureRules.State s = new NatureRules.State();
		s.enraged = enraged;
		s.spin = s.charge = s.burrow = s.bloom = s.harvest = true;
		return s;
	}

	private static Set<BossActions> all(double distance, NatureRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 400; i++){
			BossActions a = NatureRules.choose(distance, s, last, i / 400.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	/** AM2Boss puts an end to every move at 200 ticks. */
	@Test
	public void everyMoveEndsByItself(){
		for (BossActions a : BossActions.values()) for (int i = 0; i < 2; i++) assertTrue(a.name(), NatureRules.length(a, i == 1) < 200);
		assertTrue(NatureRules.SWEEPS[2] < NatureRules.STRIKE_END);
		assertTrue(NatureRules.HARVEST_CUT < NatureRules.HARVEST_END && NatureRules.BURROW_AIM < NatureRules.BURROW_OUT - 5);
		assertTrue(NatureRules.DIE_BURST < NatureRules.DIE_END && NatureRules.RISE_OPEN < NatureRules.RISE_END);
	}

	@Test
	public void theGardenAndTheHarvestWaitForAutumn(){
		assertFalse(all(5, ready(false), BossActions.IDLE).contains(BossActions.JUDGEMENT));
		assertFalse(all(5, ready(false), BossActions.IDLE).contains(BossActions.DOMAIN));
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(5, ready(true), BossActions.IDLE));
		NatureRules.State s = ready(true);
		s.bloom = false;
		assertTrue(all(5, s, BossActions.IDLE).contains(BossActions.JUDGEMENT));
	}

	/** As the old one: with no scythe in his hand he can neither sweep, spin nor throw. */
	@Test
	public void withoutTheScytheHeFightsWithTheRest(){
		NatureRules.State s = ready(false);
		s.scythe = false;
		Set<BossActions> found = all(5, s, BossActions.IDLE);
		assertFalse(found.contains(BossActions.STRIKE) || found.contains(BossActions.SPINNING) || found.contains(BossActions.THROWING_SICKLE));
		assertTrue(found.contains(BossActions.SHIELD_BASH) && found.contains(BossActions.FISSURE));
		s.shield = false;
		assertFalse(all(5, s, BossActions.IDLE).contains(BossActions.SHIELD_BASH));
	}

	@Test
	public void neverTheSameTwiceAndUnderTheGroundWhenFar(){
		for (BossActions last : new BossActions[]{BossActions.STRIKE, BossActions.FISSURE, BossActions.VEIL}) assertFalse(all(5, ready(false), last).contains(last));
		assertEquals(BossActions.VEIL, NatureRules.choose(25, ready(false), BossActions.VEIL, 0.5D));
		NatureRules.State s = ready(false);
		s.burrow = false;
		assertNull(NatureRules.choose(25, s, BossActions.IDLE, 0.5D));
		assertNotEquals(null, NatureRules.choose(9, s, BossActions.IDLE, 0.5D));
	}

	@Test
	public void theWeaknessesOfTheOldOneAreKept(){
		assertEquals(2.0F, NatureRules.force(SpellElement.FIRE), 0);
		assertEquals(1.5F, NatureRules.force(SpellElement.FROST), 0);
		assertEquals(1.0F, NatureRules.force(SpellElement.NONE), 0);
		assertTrue(NatureRules.wear(SpellElement.FIRE) > NatureRules.wear(SpellElement.FROST) && NatureRules.wear(SpellElement.FROST) > NatureRules.wear(SpellElement.NONE));
	}

	@Test
	public void theShieldCoversTheFrontOnly(){
		// yaw 0 looks at +z
		assertTrue(NatureRules.covers(0, 0, 5) && NatureRules.covers(0, 3, 3));
		assertFalse(NatureRules.covers(0, 0, -5) || NatureRules.covers(0, 5, 0));
		assertTrue(NatureRules.covers(90, -5, 0));
		assertTrue(NatureRules.swept(0, 0, 4, 0.3D) && NatureRules.swept(0, 4, 0, 0.3D));
		assertFalse(NatureRules.swept(0, 0, -4, 0.3D) || NatureRules.swept(0, 0, 7, 0.3D));
	}

	@Test
	public void theScytheComesBackToHisHandAndPassesOverTheOther(){
		double[] from = {0, 1, 0}, to = {0, 1, 8};
		for (double side = -1; side <= 1; side += 2){
			double[] a = NatureRules.scythe(0, from, to, side), b = NatureRules.scythe(1, from, to, side), middle = NatureRules.scythe(0.5D, from, to, side);
			for (int i = 0; i < 3; i++) assertTrue(Math.abs(a[i] - from[i]) + Math.abs(b[i] - from[i]) < 1.0E-6D);
			// whoever stands still is met halfway, whoever walks is not
			assertEquals(8, middle[2], NatureRules.SCYTHE_RADIUS / 2);
			assertEquals(0, middle[0], 1.0E-6D);
			assertTrue(side * NatureRules.scythe(0.25D, from, to, side)[0] < -4);
		}
		double[] l = NatureRules.line(3, 4, 0, 0, 0, 1);
		assertEquals(4, l[0], 0);
		assertEquals(3, l[1], 0);
		assertEquals(-1, NatureRules.turn(0, 1, 90)[0], 1.0E-9D);
	}

	@Test
	public void theTreeAlwaysLeavesSomewhereToStandNextToWhereYouAre(){
		for (int safe = 0; safe < 8; safe++){
			assertEquals(4, Integer.bitCount(NatureRules.slices(0, safe)));
			assertEquals(0xFF, NatureRules.slices(0, safe) | NatureRules.slices(1, safe));
			assertEquals(6, Integer.bitCount(NatureRules.slices(2, safe)));
			assertEquals(0, NatureRules.slices(2, safe) >> safe & 1);
			double a = Math.toRadians(30 + safe * NatureRules.SLICE);
			assertEquals(safe, NatureRules.slice(Math.sin(a) * 9, Math.cos(a) * 9, 30));
		}
	}

	@Test
	public void theGreatScytheGoesOverEveryAngleOnceEachWay(){
		for (int angle = 0; angle < 360; angle += 5){
			int first = 0, second = 0;
			for (int tick = 1; tick <= NatureRules.REAP_END; tick++) if (NatureRules.reaped(angle, NatureRules.reap(tick - 1), NatureRules.reap(tick)) && tick != NatureRules.REAP_SECOND){
				if (tick < NatureRules.REAP_SECOND) first++;
				else second++;
			}
			assertTrue(angle + ": " + first + " " + second, first >= 1 && first <= 4 && second >= 1 && second <= 4);
		}
	}

	@Test
	public void inWinterHeSowsNoMoreAndTheTreeComesFirst(){
		NatureRules.State s = ready(true);
		s.winter = s.tree = s.reap = true;
		assertEquals(BossActions.ROCK_RAIN, NatureRules.choose(5, s, BossActions.STRIKE, 0.5D));
		s.tree = false;
		Set<BossActions> found = all(5, s, BossActions.STRIKE);
		assertTrue(found.contains(BossActions.RUNE_CUT) && found.contains(BossActions.JUDGEMENT) && !found.contains(BossActions.DOMAIN));
		for (BossActions a : new BossActions[]{BossActions.ROCK_RAIN, BossActions.RUNE_CUT}) assertTrue(NatureRules.length(a, true) > 0 && NatureRules.length(a, true) < 200);
	}
}
