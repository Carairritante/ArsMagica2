package am2.bosses.arcane;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import am2.api.spell.enums.Affinity;
import am2.bosses.BossActions;

public class ArcaneRulesTest {
	private static ArcaneRules.State ready(boolean enraged){
		ArcaneRules.State s = new ArcaneRules.State();
		s.enraged = enraged;
		s.veil = s.mirrors = s.domain = s.beam = true;
		return s;
	}

	private static Set<BossActions> all(double distance, ArcaneRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 100; i++){
			BossActions a = ArcaneRules.choose(distance, s, last, i / 100.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void theFirstPhaseHasFourMovesAndNoneTwice(){
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.COUNTER, BossActions.VEIL), all(10, ready(false), BossActions.IDLE));
		for (BossActions last : all(10, ready(false), BossActions.IDLE)) assertFalse(all(10, ready(false), last).contains(last));
		assertNull(ArcaneRules.choose(31, ready(false), BossActions.IDLE, 0.5));
	}

	@Test
	public void theDomainComesFirstAndNeverOverTheReflections(){
		ArcaneRules.State s = ready(true);
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(10, s, BossActions.IDLE));
		s.split = true;
		Set<BossActions> split = all(10, s, BossActions.IDLE);
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.RUNE_CUT), split);
		s.split = false;
		s.inside = true;
		Set<BossActions> inside = all(10, s, BossActions.IDLE);
		assertFalse(inside.contains(BossActions.DOMAIN) || inside.contains(BossActions.MIRRORS));
		assertTrue(inside.contains(BossActions.BEAM));
	}

	@Test
	public void everyMoveEndsAfterItsLastBlow(){
		for (boolean enraged : new boolean[]{false, true}){
			int last = 0;
			Set<Integer> times = new HashSet<Integer>();
			for (int i = 0; i < ArcaneRules.lances(enraged); i++){
				times.add(ArcaneRules.fires(i, ArcaneRules.lances(enraged)));
				last = Math.max(last, ArcaneRules.fires(i, ArcaneRules.lances(enraged)));
			}
			assertEquals("one at a time", ArcaneRules.lances(enraged), times.size());
			assertTrue(last < ArcaneRules.length(BossActions.VOLLEY, enraged));
			assertTrue(ArcaneRules.CUT_FIRST + ArcaneRules.CUT_EVERY * (ArcaneRules.cuts(enraged) - 1) + ArcaneRules.CUT_WARN < ArcaneRules.length(BossActions.RUNE_CUT, enraged));
		}
		assertTrue(ArcaneRules.COUNTER_FROM < ArcaneRules.COUNTER_TO && ArcaneRules.COUNTER_TO < ArcaneRules.COUNTER_END);
		assertTrue(ArcaneRules.BEAM_FIRE < ArcaneRules.BEAM_STOP && ArcaneRules.BEAM_STOP < ArcaneRules.BEAM_END);
		assertTrue(ArcaneRules.DIE_BURST < ArcaneRules.DIE_END);
		assertTrue("the domain is not opened again before it ended", ArcaneRules.DOMAIN_LAST < ArcaneRules.DOMAIN_WAIT);
	}

	@Test
	public void oppositesBreakTheWardFaster(){
		for (Affinity ward : new Affinity[]{Affinity.ARCANE, Affinity.FIRE, Affinity.ICE, Affinity.LIGHTNING}){
			assertTrue(ArcaneRules.breaks(ward, ward.getOpposingAffinity()));
			assertFalse(ArcaneRules.breaks(ward, ward));
			assertFalse(ArcaneRules.breaks(ward, Affinity.NONE));
			assertEquals("its own element does nothing to it", ArcaneRules.WARD_FULL, ArcaneRules.worn(ArcaneRules.WARD_FULL, ward, ward));
			assertEquals(ArcaneRules.WARD_FULL - ArcaneRules.WARD_WEAK, ArcaneRules.worn(ArcaneRules.WARD_FULL, ward, ward.getOpposingAffinity()));
		}
		assertEquals(0, ArcaneRules.worn(1, Affinity.FIRE, Affinity.FIRE.getOpposingAffinity()));
	}

	@Test
	public void theNextWardAnswersWhatStruckHim(){
		assertEquals(Affinity.WATER, ArcaneRules.nextWard(Affinity.ARCANE, Affinity.WATER, 0));
		for (int i = 0; i <= 20; i++){
			assertNotEquals(Affinity.FIRE, ArcaneRules.nextWard(Affinity.FIRE, Affinity.FIRE, i / 20.0D));
			assertNotNull(ArcaneRules.nextWard(Affinity.NONE, Affinity.NONE, i / 20.0D));
		}
	}

	@Test
	public void portalsOpenBehindHimAndToBothSides(){
		// yaw 0 looks along +z
		double left = 0, right = 0;
		for (int i = 0; i < 5; i++){
			double[] p = ArcaneRules.portal(i, 5, 0, 64, 0, 0);
			assertTrue(p[2] < 0 && p[1] > 66);
			left = Math.min(left, p[0]);
			right = Math.max(right, p[0]);
		}
		assertEquals(0, left + right, 1.0E-6);
		assertTrue(right > 2);
	}

	@Test
	public void theCutHasItsLengthAndWidth(){
		assertEquals(0, ArcaneRules.off(5, 0, 0, 0, 1, 0, 14), 1.0E-9);
		assertEquals(2, ArcaneRules.off(-5, 2, 0, 0, 1, 0, 14), 1.0E-9);
		assertEquals(3, ArcaneRules.off(17, 0, 0, 0, 1, 0, 14), 1.0E-9);
	}

	@Test
	public void theBeamTurnsNoFasterThanItMay(){
		double[] a = {0, 0, 1}, b = {1, 0, 0}, now = a;
		for (int i = 0; i < 59; i++){
			double[] next = ArcaneRules.turn(now, b, 1.5D);
			assertEquals(1.5D, Math.toDegrees(Math.acos(next[0] * now[0] + next[1] * now[1] + next[2] * now[2])), 1.0E-3);
			now = next;
		}
		now = ArcaneRules.turn(ArcaneRules.turn(now, b, 1.5D), b, 1.5D);
		assertEquals(1, now[0], 1.0E-9);
		for (double v : ArcaneRules.turn(a, new double[]{0, 0, -1}, 5)) assertFalse(Double.isNaN(v));
		assertEquals(1, ArcaneRules.unit(0, 0, 0)[2], 0);
	}

	@Test
	public void heLeadsWhoWalksAndNotWhoLeapsThroughTheAir(){
		double[] s = {0, 0, 0, 0};
		for (int i = 1; i <= 10; i++) s = ArcaneRules.seen(s, i * 0.28D, 0);
		assertEquals(0.28D, s[2], 0.01D);
		assertEquals(0.0D, s[3], 1.0E-9D);
		// a teleport says nothing of where he goes next
		s = ArcaneRules.seen(s, 40, 0);
		assertEquals(0.0D, s[2], 1.0E-9D);
		// and nobody is led as if he were faster than this
		for (int i = 1; i <= 20; i++) s = ArcaneRules.seen(s, 40, i * 2.0D);
		assertTrue(Math.hypot(s[2], s[3]) <= ArcaneRules.FASTEST + 1.0E-9D);
	}
}
