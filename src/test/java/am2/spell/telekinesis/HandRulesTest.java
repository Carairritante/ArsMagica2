package am2.spell.telekinesis;

import org.junit.Test;

import static org.junit.Assert.*;

public class HandRulesTest {
	private static double length(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); }

	@Test public void aLaggingGameKeepsItsGrip(){
		assertFalse("the usual beat", HandRules.silent(1, true));
		assertFalse("a hiccup with the button held", HandRules.silent(15, true));
		assertTrue("let go", HandRules.silent(HandRules.CHANNEL_GAP + 1, false));
		assertFalse(HandRules.silent(HandRules.CHANNEL_GAP, false));
		assertTrue("silent for too long", HandRules.silent(HandRules.LAG_GAP + 1, true));
		assertTrue("another world's clock", HandRules.silent(-3, true));
	}

	@Test public void reachGrowsWithRange(){
		assertEquals(16, HandRules.range(0), 0);
		assertEquals(28, HandRules.range(2), 0);
		assertEquals(40, HandRules.range(20), 0);
		assertEquals(HandRules.MIN_DISTANCE, HandRules.wheel(2, -10, 16), 0);
		assertEquals(16, HandRules.wheel(15.9, 3, 16), 0);
		assertEquals(5.75, HandRules.wheel(5, 1, 16), 1e-9);
	}

	@Test public void aHeldThingArrivesAndStays(){
		for (double volume : new double[]{0.05, 1.1, 5.7}){
			double[] at = {0, 0, 0}, v = {0, 0, 0}, goal = {6, 3, -2};
			for (int t = 0; t < 120; t++){
				v = HandRules.pull(at, goal, v, volume);
				assertTrue("never faster than it may be dragged", length(v) <= HandRules.followSpeed(volume) + 1e-9);
				for (int i = 0; i < 3; i++) at[i] += v[i];
			}
			assertEquals("arrives, volume " + volume, 6, at[0], 0.05);
			assertTrue("settles", length(v) < 0.05);
		}
	}

	@Test public void heavyThingsLagAndFlyLess(){
		double[] light = HandRules.pull(new double[3], new double[]{10, 0, 0}, new double[3], 0.1);
		double[] heavy = HandRules.pull(new double[3], new double[]{10, 0, 0}, new double[3], 5.7);
		assertTrue(heavy[0] < light[0] * 0.6);
		double[] look = {0, 0, 1};
		double small = length(HandRules.throwVelocity(look, new double[3], 0.1, 0));
		double big = length(HandRules.throwVelocity(look, new double[3], 5.7, 0));
		assertTrue(small > 1.8 && big < small * 0.75);
		assertTrue(length(HandRules.throwVelocity(look, new double[3], 1, 2)) > length(HandRules.throwVelocity(look, new double[3], 1, 0)) * 1.4);
		assertTrue("capped", length(HandRules.throwVelocity(look, new double[]{0, 0, 9}, 0.1, 9)) <= HandRules.THROW_MAX + 1e-9);
		assertTrue("the swing carries", HandRules.throwVelocity(look, new double[]{1, 0, 0}, 1, 0)[0] > 0.3);
	}

	@Test public void weightCostsMana(){
		assertEquals(0, HandRules.weightCost(5, true), 0);
		assertTrue(HandRules.weightCost(1.1, false) > 0 && HandRules.weightCost(5.7, false) > HandRules.weightCost(1.1, false) * 3);
		assertEquals(HandRules.weightCost(10, false), HandRules.weightCost(64, false), 0);
	}

	@Test public void aHandfulSpreadsAroundTheFirst(){
		assertArrayEquals(new double[3], HandRules.spread(0), 0);
		for (int i = 1; i < HandRules.CLUSTER_MAX; i++){
			assertTrue(length(HandRules.spread(i)) < 0.6);
			for (int j = 1; j < i; j++){
				double[] a = HandRules.spread(i), b = HandRules.spread(j);
				assertTrue("not on top of each other", Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) > 0.08);
			}
		}
	}

	@Test public void whoMayBeHeld(){
		HandRules.PlayerMode pvp = HandRules.PlayerMode.parse(" PvP "), consent = HandRules.PlayerMode.parse("consent");
		assertEquals(HandRules.PlayerMode.PVP, pvp);
		assertEquals("a typo opens nothing", HandRules.PlayerMode.OFF, HandRules.PlayerMode.parse("pvpp"));
		assertEquals(HandRules.PlayerMode.OFF, HandRules.PlayerMode.parse(null));
		assertTrue(HandRules.playerAllowed(pvp, true, false, false));
		assertFalse("PvP off on the server", HandRules.playerAllowed(pvp, false, false, true));
		assertFalse("own team", HandRules.playerAllowed(pvp, true, true, false));
		assertTrue("consent: crouching", HandRules.playerAllowed(consent, false, true, true));
		assertFalse(HandRules.playerAllowed(consent, true, false, false));
		assertFalse(HandRules.playerAllowed(HandRules.PlayerMode.OFF, true, false, true));
	}

	@Test public void aThrowHurtsModerately(){
		assertEquals(0, HandRules.impactDamage(0.3), 0);
		assertEquals(6, HandRules.impactDamage(HandRules.PLAYER_THROW_MAX), 1e-5);
		assertEquals("never more than four hearts", 8, HandRules.impactDamage(9), 0);
		assertTrue(HandRules.impactDamage(1.2) > 0 && HandRules.impactDamage(1.2) < HandRules.impactDamage(1.6));
	}

	@Test public void aHookPullsHeavyThingsSlowerAndNeverPastWhatTheHandCanDrag(){
		assertTrue(HandRules.hookSpeed(HandRules.HOOK_SPEED, 0.5, 0) > HandRules.hookSpeed(HandRules.HOOK_SPEED, 8, 0));
		assertTrue(HandRules.hookSpeed(HandRules.HOOK_SPEED, 0.5, 2) >= HandRules.hookSpeed(HandRules.HOOK_SPEED, 0.5, 0));
		assertTrue(HandRules.hookSpeed(HandRules.HOOK_SPEED, 8, 9) <= HandRules.followSpeed(8) + 1e-9);
		assertTrue(HandRules.BEAM_SPEED < HandRules.HOOK_SPEED);
	}

	@Test public void aHookCostsByWeightAndPlayersMore(){
		assertEquals(0, HandRules.hookCost(5, true, 20, false), 0);
		assertTrue(HandRules.hookCost(2, false, 20, false) > 0);
		assertEquals(HandRules.hookCost(2, false, 20, false) * HandRules.PLAYER_COST, HandRules.hookCost(2, false, 20, true), 1e-4);
	}

	@Test public void theTractorPullOutlastsTheTenTicksBetweenBeamTicks(){
		assertTrue(HandRules.BEAM_HOLD > 10);
		assertTrue(HandRules.TOUCH_TICKS < HandRules.TIMED_MAX);
		assertTrue("a pulled player is left alone for a while", HandRules.PLAYER_HOOK_COOL > 0 && HandRules.PLAYER_HOOK_MAX > 0);
	}

	@Test public void aFallIsFasterFromHigherUpButNeverPastTheFastestOne(){
		assertEquals(0, HandRules.fallSpeed(0), 0);
		assertTrue(HandRules.fallSpeed(20) > HandRules.fallSpeed(5));
		assertEquals(3.5, HandRules.fallSpeed(1000), 1e-9);
		assertTrue("the net spares the landing but does not throw anyone up", HandRules.cushionPush(1000) < HandRules.fallSpeed(1000));
	}

	@Test public void aTimedHoldLastsLongEnoughToClickAThrow(){
		assertTrue(HandRules.TOUCH_TICKS >= 60 && HandRules.AOE_TICKS >= 80);
		assertTrue(HandRules.AOE_MAX < HandRules.COLOSSUS_MAX);
	}

	@Test public void theRadiusModifierReachesFartherAndStopsAtAFewBlocks(){
		assertTrue(HandRules.spreadRadius(2) > HandRules.spreadRadius(1));
		assertEquals(0, HandRules.blockHalf(0));
		assertEquals(1, HandRules.blockHalf(1));
		assertEquals(3, HandRules.blockHalf(20));
	}

	@Test public void theGroupGrabHoldsALimitedHandful(){
		assertTrue(HandRules.AOE_MAX > 1 && HandRules.AOE_MAX < HandRules.CLUSTER_MAX);
		assertTrue(HandRules.AOE_TICKS < HandRules.TIMED_MAX && HandRules.AOE_DISTANCE >= HandRules.MIN_DISTANCE);
	}

	@Test public void aCrushKillsTheWeakOutrightAndOnlyHurtsTheStrong(){
		assertTrue(HandRules.crushKills(20, 60, 1));
		assertTrue("a golem is not a zombie", !HandRules.crushKills(100, 90, 1));
		assertTrue(HandRules.crushLimit(90, 3) > HandRules.crushLimit(90, 1));
		assertTrue(HandRules.crushLimit(90, 1) > HandRules.crushLimit(20, 1));
		assertTrue(HandRules.crushDamage(100, 90) >= 25);
		assertTrue(HandRules.crushCost(100) > HandRules.crushCost(2));
		assertEquals(5, HandRules.crushCost(1), 0);
	}

	@Test public void aCrushedPlayerKeepsAtLeastOneHeart(){
		assertEquals(19, HandRules.spareLast(500, 20), 0);
		assertEquals(3, HandRules.spareLast(3, 20), 0);
		assertEquals(0, HandRules.spareLast(10, 1), 0);
		assertTrue(HandRules.COLOSSUS_MAX > HandRules.CLUSTER_MAX);
	}

	@Test public void aZoneLiftsGentlyThenHovers(){
		assertTrue(HandRules.floatLift(0) > 0);
		assertTrue(HandRules.floatLift(1.0) < HandRules.floatLift(0));
		assertEquals(0, HandRules.floatLift(HandRules.FLOAT_RISE), 0);
		assertEquals(0, HandRules.floatLift(5), 0);
	}

	@Test public void aShoveGrowsWithVelocityButHasALimit(){
		assertTrue(HandRules.shoveSpeed(HandRules.WALL_SPEED, 2) > HandRules.shoveSpeed(HandRules.WALL_SPEED, 0));
		assertEquals(HandRules.SHOVE_MAX, HandRules.shoveSpeed(HandRules.WAVE_SPEED, 50), 1e-9);
		assertTrue(HandRules.WAVE_SPEED > HandRules.WALL_SPEED && HandRules.WAVE_TICKS > HandRules.WALL_TICKS);
	}

	@Test public void aHeldPlayerBreaksFreeOnlyByJumpingEightTimes(){
		assertEquals(8, HandRules.STRUGGLES);
		assertTrue("the escape can be done", HandRules.STRUGGLE_GAP > 0 && HandRules.STRUGGLES * HandRules.STRUGGLE_GAP < HandRules.PLAYER_IMMUNITY_TICKS);
		assertTrue(HandRules.STRAY_HARD > HandRules.STRAY_SOFT * 2);
	}

	@Test public void onlyPlainBlocksAreLifted(){
		// air, liquid, contents, hardness, limit, full cube, render type
		assertTrue(HandRules.blockAllowed(false, false, false, 1.5F, 10, true, 0));
		assertTrue("logs", HandRules.blockAllowed(false, false, false, 2, 10, true, 31));
		assertTrue("quartz", HandRules.blockAllowed(false, false, false, 0.8F, 10, true, 39));
		assertFalse("air", HandRules.blockAllowed(true, false, false, 0, 10, true, 0));
		assertFalse("water", HandRules.blockAllowed(false, true, false, 1, 10, true, 0));
		assertFalse("chest", HandRules.blockAllowed(false, false, true, 2.5F, 10, true, 0));
		assertFalse("bedrock", HandRules.blockAllowed(false, false, false, -1, 10, true, 0));
		assertFalse("obsidian", HandRules.blockAllowed(false, false, false, 50, 10, true, 0));
		assertTrue("obsidian when allowed", HandRules.blockAllowed(false, false, false, 50, 60, true, 0));
		assertFalse("slab", HandRules.blockAllowed(false, false, false, 2, 10, false, 0));
		assertFalse("other drawing", HandRules.blockAllowed(false, false, false, 2, 10, true, 26));
	}

	@Test public void harderBlocksAreHeavier(){
		assertTrue(HandRules.blockWeight(0.5F) < HandRules.blockWeight(1.5F));
		assertTrue(HandRules.blockWeight(1.5F) < HandRules.blockWeight(5));
		assertEquals(0.8, HandRules.blockWeight(0), 1e-9);
		assertEquals(6, HandRules.blockWeight(900), 1e-9);
	}

	@Test public void aThrownBlockBreaksAndALetGoOneDoesNot(){
		double[] look = {0, 0, 1};
		for (float hardness : new float[]{0.5F, 1.5F, 5})
			assertTrue("a throw counts as flung", length(HandRules.throwVelocity(look, new double[3], HandRules.blockWeight(hardness), 0))
					> HandRules.BLOCK_FLUNG_SPEED);
		assertTrue(HandRules.BLOCK_BREAK_SPEED < HandRules.BLOCK_FLUNG_SPEED);
	}

	@Test public void impactsGrowWithSpeedAndWeight(){
		assertEquals("a gentle bump hurts nobody", 0, HandRules.bodyDamage(0.4), 0);
		assertEquals(0, HandRules.hitDamage(0.3, 5), 0);
		assertEquals(0, HandRules.blockDamage(0.3, 5), 0);
		assertTrue(HandRules.bodyDamage(1.0) > 0 && HandRules.bodyDamage(1.6) > HandRules.bodyDamage(1.0));
		assertEquals(10, HandRules.bodyDamage(9), 0);
		assertTrue(HandRules.hitDamage(1.4, 5.7) > HandRules.hitDamage(1.4, 0.3));
		assertTrue(HandRules.blockDamage(1.6, HandRules.blockWeight(5)) > HandRules.blockDamage(1.6, HandRules.blockWeight(0.5F)));
		assertEquals(12, HandRules.blockDamage(9, 6), 0);
		float stone = HandRules.blockDamage(1.7, HandRules.blockWeight(1.5F));
		assertTrue("a thrown stone block: a few hearts, " + stone, stone >= 5 && stone <= 9);
	}

	@Test public void damageModifiersAddToHitsOnly(){
		assertEquals("no hit, no bonus", 0, HandRules.withBonus(0, 10, 2), 0);
		assertEquals(8, HandRules.withBonus(5.2F, 2.8F, 1.5), 1e-5);
		assertEquals("a soft hit takes part of it", 6.4F, HandRules.withBonus(5, 2.8F, 0.6), 1e-5);
		assertEquals(HandRules.MOST_DAMAGE, HandRules.withBonus(12, 500, 3), 0);
		assertEquals("never less than without", 5, HandRules.withBonus(5, -3, 2), 0);
	}

	private static final double[] EYE = {0, 1.6, 0}, AHEAD = {0, 0, 1};

	private static boolean incoming(double x, double y, double z, double mx, double my, double mz){
		return HandRules.incoming(EYE, AHEAD, new double[]{x, y, z}, new double[]{mx, my, mz});
	}

	@Test public void theEmptyHandCatchesWhatComesFromTheFront(){
		assertTrue("an arrow straight at the face", incoming(0, 1.6, 6, 0, 0, -2.5));
		assertTrue("a fast one still far, about to arrive", incoming(0, 1.8, 13, 0, 0, -3));
		assertTrue("a slow fireball close by", incoming(0, 1.6, 4, 0, 0, -0.3));
		assertTrue("aimed at the feet", incoming(0, 0.4, 2.4, 0, -0.1, -1.0));
		assertTrue("at a slant, inside the cone", incoming(3, 1.6, 6, -0.9, 0, -1.8));
	}

	@Test public void andNothingElse(){
		assertFalse("from behind", incoming(0, 1.6, -6, 0, 0, 2.5));
		assertFalse("from the side", incoming(6, 1.6, 0, -2.5, 0, 0));
		assertFalse("leaving", incoming(0, 1.6, 3, 0, 0, 2.5));
		assertFalse("passing across", incoming(-3, 1.6, 4, 1.5, 0, 0));
		assertFalse("resting", incoming(0, 1.6, 3, 0, 0, 0));
		assertFalse("still too far", incoming(0, 1.6, 25, 0, 0, -1));
	}

	@Test public void thrownBackProjectilesKeepTheirPace(){
		assertEquals(3.0, HandRules.shotSpeed(HandRules.Shot.ARROW, 0), 1e-9);
		assertTrue(HandRules.shotSpeed(HandRules.Shot.SNOWBALL, 2) > HandRules.shotSpeed(HandRules.Shot.SNOWBALL, 0) * 1.3);
		assertEquals("capped", HandRules.shotSpeed(HandRules.Shot.ARROW, 5), HandRules.shotSpeed(HandRules.Shot.ARROW, 50), 1e-9);
		for (HandRules.Shot shot : HandRules.Shot.values()) assertTrue(shot.speed >= 1);
	}

	@Test public void aStrongerSpellCostsMoreToCatch(){
		assertEquals(HandRules.CATCH_COST, HandRules.catchCost(0), 0);
		assertEquals(HandRules.CATCH_COST + 100, HandRules.catchCost(400), 1e-4);
		assertEquals("never cheaper", HandRules.CATCH_COST, HandRules.catchCost(-50), 0);
		assertTrue(HandRules.Shot.SPELL.magic() && HandRules.Shot.MISSILE.magic());
		assertFalse(HandRules.Shot.ROCK.magic() || HandRules.Shot.ARROW.magic());
	}

	@Test public void teleportsAndTricksOnlyFizzle(){
		String blocked = "Recall, Blink ,CrashToDesktop";
		assertTrue(HandRules.mayReturn(java.util.Arrays.asList("FireDamage", "Ignition"), blocked));
		assertFalse(HandRules.mayReturn(java.util.Arrays.asList("FireDamage", "Recall"), blocked));
		assertFalse("spaces and case do not matter", HandRules.mayReturn(java.util.Arrays.asList("blink"), blocked));
		assertFalse(HandRules.mayReturn(java.util.Arrays.asList("CrashToDesktop"), blocked));
		assertTrue("a part of a name is not the name", HandRules.mayReturn(java.util.Arrays.asList("BlinkDamage"), blocked));
		assertTrue(HandRules.mayReturn(java.util.Arrays.asList("Recall"), ""));
	}
}
