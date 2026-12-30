package am2.bosses.fire;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

public class FireRulesTest {
	private static FireRules.State ready(boolean enraged){
		FireRules.State s = new FireRules.State();
		s.enraged = enraged;
		s.dive = s.rain = s.brand = s.sun = true;
		return s;
	}

	private static Set<BossActions> all(double distance, FireRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 100; i++){
			BossActions a = FireRules.choose(distance, s, last, i / 100.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void heChoosesByDistanceAndNeverTheSameTwice(){
		Set<BossActions> near = all(3, ready(false), BossActions.IDLE), far = all(20, ready(false), BossActions.IDLE);
		assertTrue(near.contains(BossActions.STRIKE) && near.contains(BossActions.LONG_CASTING) && !near.contains(BossActions.CHARGE));
		assertEquals(EnumSet.of(BossActions.VOLLEY, BossActions.SPINNING, BossActions.CHARGE, BossActions.ROCK_RAIN), far);
		for (BossActions last : near) assertFalse(all(3, ready(false), last).contains(last));
		assertNull(FireRules.choose(47, ready(false), BossActions.IDLE, 0.5D));
	}

	@Test
	public void theSunIsOnlyOfTheSecondLife(){
		assertEquals(EnumSet.of(BossActions.JUDGEMENT), all(10, ready(true), BossActions.IDLE));
		assertFalse(all(10, ready(false), BossActions.IDLE).contains(BossActions.JUDGEMENT));
	}

	@Test
	public void waterIsHisWeaknessAndTheColdOnlyWhenHeIsOut(){
		for (SpellElement e : SpellElement.values()){
			assertTrue(FireRules.cools(e) <= FireRules.cools(SpellElement.WATER));
			assertTrue(FireRules.force(e, true) >= FireRules.force(e, false));
		}
		assertEquals(0, FireRules.cools(SpellElement.FIRE), 0);
		assertTrue(FireRules.force(SpellElement.FROST, false) < 0.5F && FireRules.force(SpellElement.FROST, true) >= 2.0F);
		assertEquals(2.0F, FireRules.force(SpellElement.WATER, false), 0);
		assertEquals(FireRules.HEAT, FireRules.heat(0));
		assertEquals(FireRules.HEAT_MOST, FireRules.heat(20));
	}

	@Test
	public void everyMoveEndsAfterItsLastBlow(){
		for (int life = 0; life < 3; life++){
			assertTrue(FireRules.length(BossActions.VOLLEY, life, false) > FireRules.leaves(FireRules.bolts(life) - 1));
			assertTrue(FireRules.length(BossActions.FISSURE, life, false) > FireRules.ERUPT_FIRST + (FireRules.waves(life) - 1) * FireRules.ERUPT_EVERY + FireRules.ERUPT_WARN);
			// an action that lasts more than this is ended by AM2Boss
			for (BossActions a : BossActions.values()) assertTrue(a + " " + life, FireRules.length(a, life, true) <= 200);
		}
		assertTrue(FireRules.CLAW_END > FireRules.CLAWS[2]);
		assertTrue(FireRules.length(BossActions.STAGGERED, 0, true) > FireRules.length(BossActions.STAGGERED, 0, false));
		assertEquals(-1, FireRules.length(BossActions.IDLE, 0, false));
	}

	@Test
	public void theDiveGoesUpAndIntoTheGroundWithoutJumps(){
		double before = FireRules.diveHeight(0), most = 0;
		for (double t = 0; t <= FireRules.DIVE_END; t += 0.1D){
			double now = FireRules.diveHeight(t);
			assertTrue("at " + t, Math.abs(now - before) < 0.5D);
			most = Math.max(most, now);
			before = now;
		}
		assertEquals(FireRules.DIVE_HEIGHT, most, 0.1D);
		assertEquals(0, FireRules.diveHeight(FireRules.DIVE_END), 0.01D);
		assertTrue(FireRules.diveHeight(FireRules.DIVE_IN + 5) < -3);
		assertEquals(1, FireRules.diveAlong(FireRules.DIVE_IN), 1.0E-6D);
	}

	@Test
	public void aPillarGivesShadeBehindItAndNotBeforeIt(){
		double turn = 0.7D;
		for (int i = 0; i < FireRules.PILLARS; i++){
			double[] p = FireRules.pillar(i, 100, -50, turn);
			double dx = (p[0] - 100) / FireRules.PILLAR_AT, dz = (p[1] + 50) / FireRules.PILLAR_AT;
			assertTrue(FireRules.shaded(p[0] + dx * 3, 1.5D, p[1] + dz * 3, 100, -50, turn));
			assertFalse(FireRules.shaded(p[0] - dx * 3, 1.5D, p[1] - dz * 3, 100, -50, turn));
			assertFalse("beside it", FireRules.shaded(p[0] + dx * 3 - dz * 5, 1.5D, p[1] + dz * 3 + dx * 5, 100, -50, turn));
			assertFalse("too far behind", FireRules.shaded(p[0] + dx * 18, 1.5D, p[1] + dz * 18, 100, -50, turn));
		}
		assertTrue(FireRules.sunDamage(0) > FireRules.sunDamage(30) && FireRules.sunDamage(30) >= 12);
	}

	@Test
	public void theBreathIsAConeThatEnds(){
		double[] mouth = {0, 0, 0}, dir = {0, 0, 1};
		assertTrue(FireRules.breathed(0, 0, 8, mouth, dir, 0.3D));
		assertTrue(FireRules.breathed(2, 0, 8, mouth, dir, 0.3D));
		assertFalse(FireRules.breathed(5, 0, 8, mouth, dir, 0.3D));
		assertFalse(FireRules.breathed(0, 0, 21, mouth, dir, 0.3D));
		assertFalse(FireRules.breathed(0, 0, -4, mouth, dir, 0.3D));
	}

	@Test
	public void theGroundOpensNextWhereItWasWhole(){
		double step = Math.PI / FireRules.ERUPT_ARMS;
		for (int i = 0; i < FireRules.ERUPT_ARMS; i++){
			double a = 0.4D + Math.PI * 2 * i / FireRules.ERUPT_ARMS, x = 5 + Math.cos(a) * 12, z = 9 + Math.sin(a) * 12;
			assertTrue(FireRules.torn(x, z, 5, 9, 0.4D, FireRules.ERUPT_ARMS, 0.3D));
			assertFalse(FireRules.torn(x, z, 5, 9, 0.4D + step, FireRules.ERUPT_ARMS, 0.3D));
		}
	}

	@Test
	public void theGreatBirdCrossesTheArenaThroughItsPrey(){
		double[] c = FireRules.chord(4, -3, 1.1D, 0, 0, FireRules.FLY_RADIUS);
		assertEquals(FireRules.FLY_RADIUS, Math.hypot(c[0], c[1]), 1.0E-6D);
		assertEquals(FireRules.FLY_RADIUS, Math.hypot(c[2], c[3]), 1.0E-6D);
		double dx = c[2] - c[0], dz = c[3] - c[1], length = Math.hypot(dx, dz);
		assertEquals("on the line", 0, ((4 - c[0]) * dz - (-3 - c[1]) * dx) / length, 1.0E-6D);
		assertEquals(-1, FireRules.flight(FireRules.FLY_UP - 1, 2));
		assertEquals(0, FireRules.flight(FireRules.FLY_UP, 2));
		assertEquals(-1, FireRules.flight(FireRules.FLY_UP + 2 * (FireRules.FLY_WARN + FireRules.FLY_CROSS), 2));
		assertEquals(FireRules.FLY_HEIGHT, FireRules.flightHeight(FireRules.FLY_WARN), 0.01D);
	}

	@Test
	public void onlyTheStarBurstsItself(){
		FireRules.State s = ready(true);
		s.nova = true;
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(10, s, BossActions.IDLE));
		s = ready(false);
		s.flight = s.eruption = true;
		assertTrue(all(10, s, BossActions.IDLE).contains(BossActions.FISSURE) && !all(10, s, BossActions.IDLE).contains(BossActions.LEAPING));
	}

	@Test
	public void hisKindsAreHisOwnAndFitInAByte() throws Exception{
		Set<Integer> seen = new java.util.HashSet<Integer>();
		for (java.lang.reflect.Field f : FireShow.class.getDeclaredFields()){
			if (f.isSynthetic() || f.getType() != int.class || f.getName().equals("LAST")) continue;
			int kind = f.getInt(null);
			assertTrue(f.getName(), kind >= Byte.MIN_VALUE && kind <= FireShow.LAST && seen.add(kind));
		}
	}

	@Test
	public void whatHeDoesFitsInHisArena(){
		assertTrue(FireRules.FLY_RADIUS < FireRules.ARENA - 2);
		assertTrue(FireRules.ERUPT_REACH > FireRules.ARENA && FireRules.SUN_REACH > FireRules.ARENA && FireRules.NOVA_REACH > FireRules.ARENA);
		assertTrue("there is shade inside of it", FireRules.SHADE < FireRules.ARENA);
		assertTrue("the Ender Guardian hits harder", FireRules.novaDamage(0) < 40 && FireRules.LIFE < 490);
	}

	@Test
	public void theClawsLeaveRoomBetweenTheCrescents(){
		assertEquals(1, FireRules.fan(0).length);
		assertEquals(3, FireRules.fan(1).length);
		assertEquals(5, FireRules.fan(2).length);
		// ten blocks away a player still fits between two of them
		double apart = 2 * (2.3D + 10.0D) * Math.sin(Math.toRadians(18));
		assertTrue(apart > 2 * FireRules.CRESCENT_HALF + 0.6D);
	}

	@Test
	public void theRingIsJumpedOver(){
		assertTrue(FireRules.ringed(10, 0, 10, 0.3D));
		assertFalse(FireRules.ringed(10, 1.2D, 10, 0.3D));
		assertFalse(FireRules.ringed(14, 0, 10, 0.3D));
		// it passes under a jump: a player is above its top for longer than it takes to go by
		assertTrue((2 * 0.55D + 0.6D) / FireRules.RING_SPEED < 4.0D);
		assertTrue(FireRules.RING_FROM + FireRules.RING_SPEED < FireRules.ERUPT_RADIUS && FireRules.RING_REACH < FireRules.ARENA);
	}
}
