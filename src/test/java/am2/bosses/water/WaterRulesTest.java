package am2.bosses.water;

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

public class WaterRulesTest {
	private static WaterRules.State ready(boolean enraged){
		WaterRules.State s = new WaterRules.State();
		s.enraged = enraged;
		s.dive = s.spin = s.clone = s.wave = s.flood = s.dragon = true;
		return s;
	}

	private static Set<BossActions> all(double distance, WaterRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 200; i++){
			BossActions a = WaterRules.choose(distance, s, last, i / 200.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void theFirstPhaseHasItsOldMovesAndNoneTwice(){
		WaterRules.State s = ready(false);
		s.clone = false;
		Set<BossActions> moves = all(8, s, BossActions.IDLE);
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.SPINNING, BossActions.VEIL, BossActions.FISSURE), moves);
		for (BossActions last : moves) assertFalse(all(8, s, last).contains(last));
		assertNull(WaterRules.choose(31, s, BossActions.IDLE, 0.5));
	}

	@Test
	public void itHidesAmongCopiesWheneverItCan(){
		WaterRules.State s = ready(false);
		assertEquals(EnumSet.of(BossActions.CLONE), all(6, s, BossActions.VOLLEY));
		s.enraged = true;
		s.flood = false;
		assertEquals(EnumSet.of(BossActions.CLONE), all(6, s, BossActions.VOLLEY));
		s.split = true;
		assertFalse(all(6, s, BossActions.VOLLEY).contains(BossActions.CLONE));
	}

	@Test
	public void theFloodComesFirstAndNeverOverItsCopies(){
		WaterRules.State s = ready(true);
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(8, s, BossActions.IDLE));
		s.split = true;
		assertEquals("its copies can do these too", EnumSet.of(BossActions.VOLLEY, BossActions.RUNE_CUT), all(8, s, BossActions.IDLE));
		s.split = false;
		s.flooded = true;
		assertFalse(all(8, s, BossActions.IDLE).contains(BossActions.DOMAIN));
		assertTrue(all(8, s, BossActions.IDLE).contains(BossActions.BEAM));
	}

	@Test
	public void everyMoveHasAnEndAndShowsAllItDoes(){
		for (boolean rage : new boolean[]{false, true}){
			for (BossActions a : new BossActions[]{BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.SPINNING, BossActions.VEIL, BossActions.FISSURE, BossActions.CLONE, BossActions.BEAM, BossActions.CASTING, BossActions.DOMAIN, BossActions.STAGGERED})
				// AM2Boss stops anything after 200
				assertTrue(a + "", WaterRules.length(a, rage) > 0 && WaterRules.length(a, rage) < 200);
			assertTrue(WaterRules.fires(WaterRules.needles(rage) - 1) < WaterRules.length(BossActions.VOLLEY, rage));
			assertTrue(WaterRules.CUT_FIRST + WaterRules.CUT_EVERY * (WaterRules.cuts(rage) - 1) < WaterRules.length(BossActions.RUNE_CUT, rage));
			assertTrue(WaterRules.WAVE_FIRST + WaterRules.WAVE_AGAIN * (WaterRules.waves(rage) - 1) < WaterRules.length(BossActions.FISSURE, rage));
		}
		assertEquals(-1, WaterRules.length(BossActions.IDLE, false));
	}

	@Test
	public void theFlowIsWornByMagicAndFedByWater(){
		int full = WaterRules.FLOW_FULL;
		assertEquals(5, WaterRules.drops(full));
		assertEquals(5, WaterRules.drops(WaterRules.worn(full, SpellElement.NONE)));
		assertEquals(4, WaterRules.drops(WaterRules.worn(full, SpellElement.FIRE)));
		assertEquals(3, WaterRules.drops(WaterRules.worn(full, SpellElement.LIGHTNING)));
		assertEquals(full, WaterRules.worn(full, SpellElement.WATER));
		assertEquals(8, WaterRules.worn(4, SpellElement.WATER));
		assertEquals(4, WaterRules.worn(4, SpellElement.FROST));
		for (SpellElement e : SpellElement.values()) if (e != SpellElement.WATER) assertTrue(WaterRules.worn(0, e) == 0 && WaterRules.worn(1, e) >= 0);
		assertEquals(0, WaterRules.drops(0));
		assertEquals(1, WaterRules.drops(1));
	}

	@Test
	public void theWaveHasOneGapAndCanBeJumpedByNobody(){
		assertTrue(WaterRules.wets(10, 10, 0, 0, 4));
		assertFalse("the gap", WaterRules.wets(10, 10, 4, 0, 4));
		assertFalse("already past", WaterRules.wets(10, 6, 0, 0, 4));
		assertFalse("not there yet", WaterRules.wets(10, 12, 0, 0, 4));
		assertFalse("beside it", WaterRules.wets(10, 10, 12, 0, 4));
		assertTrue("a jump is not enough", WaterRules.wets(10, 10, 0, 1.25D, 4));
		assertFalse("who flies", WaterRules.wets(10, 10, 0, 3, 4));
		// it never steps over anyone
		for (double at = 1; at < 30; at += 0.13D){
			boolean met = false;
			for (double front = WaterRules.WAVE_SPEED; front < WaterRules.WAVE_REACH; front += WaterRules.WAVE_SPEED) met |= WaterRules.wets(front, at, 0, 0, 4);
			assertTrue("" + at, met);
		}
	}

	@Test
	public void theFuryIsTheSameForAllWhoSeeIt(){
		int n = WaterRules.bullets(3);
		for (int i = 0; i < n; i++){
			double[] b = WaterRules.bullet(77, 3, i);
			assertArrayEquals(b, WaterRules.bullet(77, 3, i), 0);
			assertEquals(1, Math.hypot(b[1], b[2]), 1.0E-9D);
			assertTrue(b[0] >= WaterRules.CHAOS_FROM && b[0] <= WaterRules.CHAOS_TO);
		}
	}

	@Test
	public void theDragonTurnsSlowly(){
		double[] way = {0, 0, 1}, back = {0, 0, -1};
		int steps = 0;
		while (way[2] > -0.999D && steps < 500){
			double[] next = WaterRules.turn(way, back, WaterRules.DRAGON_TURN);
			assertEquals(1, Math.sqrt(next[0] * next[0] + next[1] * next[1] + next[2] * next[2]), 1.0E-9D);
			assertTrue(Math.toDegrees(Math.acos(Math.min(1, way[0] * next[0] + way[1] * next[1] + way[2] * next[2]))) < WaterRules.DRAGON_TURN + 0.01D);
			way = next;
			steps++;
		}
		assertTrue("a full turn takes a while, and ends: " + steps, steps > 40 && steps < 70);
	}

	@Test
	public void theFloodRisesAndLeaves(){
		assertEquals(0, WaterRules.flood(0, 280), 1.0E-9D);
		assertEquals(WaterRules.FLOOD_HIGH, WaterRules.flood(100, 100), 1.0E-9D);
		assertEquals(0, WaterRules.flood(280, 0), 1.0E-9D);
	}
}
