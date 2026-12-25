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
		s.dive = s.spin = s.clone = s.flood = true;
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
	public void theFirstPhaseHasFourMovesAndNoneTwice(){
		WaterRules.State s = ready(false);
		s.clone = false;
		Set<BossActions> moves = all(6, s, BossActions.IDLE);
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.SPINNING, BossActions.VEIL), moves);
		for (BossActions last : moves) assertFalse(all(6, s, last).contains(last));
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
	public void itAlwaysHasSomethingToDo(){
		for (boolean rage : new boolean[]{false, true}) for (double d = 1; d < 30; d += 3){
			WaterRules.State s = new WaterRules.State();
			s.enraged = rage;
			assertEquals(EnumSet.of(BossActions.VOLLEY), all(d, s, rage ? BossActions.RUNE_CUT : BossActions.VEIL));
		}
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
		assertFalse(all(8, s, BossActions.IDLE).contains(BossActions.CLONE));
	}

	/** Whoever comes to it early has little life and no way to fly: each blow is seen coming for more than a second. */
	@Test
	public void everyBlowIsSeenComing(){
		assertTrue(WaterRules.NEEDLE_FIRST >= 24 && WaterRules.CUT_FIRST >= 24 && WaterRules.SPIN_FROM >= 24 && WaterRules.CHAOS_FROM >= 24 && WaterRules.GEYSER_WARN >= 24);
		assertTrue(WaterRules.DIVE_OUT - WaterRules.DIVE_STOP >= 24);
		assertTrue("walking is enough to leave the pool", WaterRules.FLOOD_RADIUS / 0.2D < WaterRules.FLOOD_LAST);
	}

	@Test
	public void everyMoveHasAnEndAndShowsAllItDoes(){
		for (boolean rage : new boolean[]{false, true}){
			for (BossActions a : new BossActions[]{BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.SPINNING, BossActions.VEIL, BossActions.CLONE, BossActions.CASTING, BossActions.DOMAIN, BossActions.STAGGERED})
				// AM2Boss stops anything after 200
				assertTrue(a + "", WaterRules.length(a, rage) > 0 && WaterRules.length(a, rage) < 200);
			assertTrue(WaterRules.fires(WaterRules.needles(rage) - 1) < WaterRules.length(BossActions.VOLLEY, rage));
			assertTrue(WaterRules.CUT_FIRST + WaterRules.CUT_EVERY * (WaterRules.cuts(rage) - 1) < WaterRules.length(BossActions.RUNE_CUT, rage));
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
	public void theFloodRisesAndLeaves(){
		assertEquals(0, WaterRules.flood(0, 200), 1.0E-9D);
		assertEquals(WaterRules.FLOOD_HIGH, WaterRules.flood(100, 100), 1.0E-9D);
		assertEquals(0, WaterRules.flood(200, 0), 1.0E-9D);
	}
}
