package am2.spell.arsenal;

import org.junit.Test;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArsenalRulesTest {

	@Test
	public void heldIsMaximumMinusTimeLeft(){
		assertEquals(0, ArsenalRules.held(72000, 72000));
		assertEquals(160, ArsenalRules.held(72000, 71840));
		assertEquals(72000, ArsenalRules.held(72000, 0));
		assertEquals(0, ArsenalRules.held(72000, 80000));
	}

	@Test
	public void completeAfterEightSeconds(){
		assertFalse(ArsenalRules.complete(159));
		assertTrue(ArsenalRules.complete(160));
		assertEquals(8.0D, ArsenalRules.seconds(ArsenalRules.CHANNEL_TICKS), 0.0D);
	}

	@Test
	public void cooldownCountsDown(){
		long ready = ArsenalRules.readyAt(1000L, 300);
		assertEquals(7000L, ready);
		assertEquals(6000L, ArsenalRules.ticksLeft(ready, 1000L));
		assertEquals(0L, ArsenalRules.ticksLeft(ready, 9000L));
		assertEquals("5:00", ArsenalRules.clock(6000L));
		assertEquals("0:01", ArsenalRules.clock(1L));
		assertEquals("4:59", ArsenalRules.clock(5961L));
		assertEquals("0:00", ArsenalRules.clock(0L));
	}

	@Test
	public void listsMatchNamesMetaAndWholeMods(){
		String list = " Avaritia:Infinity_Sword , minecraft:stick@3, tconstruct:* ,broken@x, ";
		assertTrue(ArsenalRules.listed(list, "Avaritia:Infinity_Sword", 0));
		assertTrue(ArsenalRules.listed(list, "avaritia:infinity_sword", 5));
		assertTrue(ArsenalRules.listed(list, "minecraft:stick", 3));
		assertFalse(ArsenalRules.listed(list, "minecraft:stick", 2));
		assertTrue(ArsenalRules.listed(list, "TConstruct:broadsword", 7));
		assertFalse(ArsenalRules.listed(list, "tconstructx:thing", 0));
		assertFalse(ArsenalRules.listed("", "minecraft:stick", 0));
		assertFalse(ArsenalRules.listed(null, "minecraft:stick", 0));
	}

	@Test
	public void theTotalIsTheSwordsTimesTheMultiplierButNotLessThanTheMinimum(){
		assertEquals(500.0D, ArsenalRules.total(26.0D, 1.0D, 500.0D, 0.0D), 0.0D);
		assertEquals(6150.0D, ArsenalRules.total(6150.0D, 1.0D, 500.0D, 0.0D), 0.0D);
		assertEquals(12300.0D, ArsenalRules.total(6150.0D, 2.0D, 500.0D, 0.0D), 0.0D);
		assertEquals(1000.0D, ArsenalRules.total(6150.0D, 1.0D, 500.0D, 1000.0D), 0.0D);
		assertEquals(500.0D, ArsenalRules.total(-5.0D, 1.0D, 500.0D, 0.0D), 0.0D);
		assertEquals(0.0D, ArsenalRules.total(100.0D, 1.0D, 0.0D, 0.0D) - 100.0D, 0.0D);
	}

	@Test
	public void theGoldenGiantBlowIsAPercentOfTheRain(){
		assertEquals(500.0D, ArsenalRules.giantBlow(500.0D, 100.0D), 0.0D);
		assertEquals(250.0D, ArsenalRules.giantBlow(500.0D, 50.0D), 0.0D);
		assertEquals(0.0D, ArsenalRules.giantBlow(500.0D, 0.0D), 0.0D);
		assertEquals(0.0D, ArsenalRules.giantBlow(500.0D, -5.0D), 0.0D);
		assertEquals(1000.0D, ArsenalRules.giantBlow(500.0D, 200.0D), 0.0D);
	}

	@Test
	public void aWaveIsAnEighthAndHalfOfItGoesThroughArmour(){
		assertEquals(62.5D, ArsenalRules.wave(500.0D), 0.0D);
		double[] half = ArsenalRules.split(62.5D, 50.0D);
		assertEquals(31.25D, half[0], 0.0D);
		assertEquals(31.25D, half[1], 0.0D);
		double[] none = ArsenalRules.split(80.0D, 0.0D), all = ArsenalRules.split(80.0D, 100.0D), over = ArsenalRules.split(80.0D, 400.0D);
		assertEquals(80.0D, none[0], 0.0D);
		assertEquals(0.0D, none[1], 0.0D);
		assertEquals(0.0D, all[0], 0.0D);
		assertEquals(80.0D, all[1], 0.0D);
		assertEquals(80.0D, over[1], 0.0D);
		// all the waves together are the total
		double total = 0;
		for (int k = 0; k < ArsenalRules.WAVES; k++) total += ArsenalRules.wave(1234.5D);
		assertEquals(1234.5D, total, 1.0E-9D);
	}

	@Test
	public void wavesAreSpreadOverAboutFourSecondsAndPowersOverTheWaves(){
		assertEquals(18, ArsenalRules.waveTick(0));
		assertEquals(88, ArsenalRules.waveTick(7));
		for (int i = 0; i < 64; i++){
			int wave = ArsenalRules.powerWave(i);
			assertTrue(wave >= 0 && wave < ArsenalRules.WAVES);
		}
		assertEquals(0, ArsenalRules.powerWave(0));
		assertEquals(7, ArsenalRules.powerWave(7));
		assertEquals(0, ArsenalRules.powerWave(8));
	}

	@Test
	public void theFieldIsAheadOfTheCasterAndAroundTheAimedHeight(){
		assertTrue(ArsenalRules.inField(65, 0, 70, 70));
		assertTrue(ArsenalRules.inField(14, 93, 54, 70));
		assertTrue(ArsenalRules.inField(157, -93, 118, 70));
		assertFalse(ArsenalRules.inField(13.9D, 0, 70, 70));
		assertFalse(ArsenalRules.inField(157.1D, 0, 70, 70));
		assertFalse(ArsenalRules.inField(65, 93.1D, 70, 70));
		assertFalse(ArsenalRules.inField(65, 0, 53.9D, 70));
		assertFalse(ArsenalRules.inField(65, 0, 118.1D, 70));
		// behind the caster is never in it
		assertFalse(ArsenalRules.inField(-30, 0, 70, 70));
	}

	@Test
	public void theGiantReachesARadiusAroundTheAimedPoint(){
		assertTrue(ArsenalRules.inRadius(0, 0, 70, 70, 30));
		assertTrue(ArsenalRules.inRadius(30, 0, 70, 70, 30));
		assertTrue(ArsenalRules.inRadius(21.2D, 21.2D, 70, 70, 30));
		assertFalse(ArsenalRules.inRadius(21.3D, 21.3D, 70, 70, 30));
		assertFalse(ArsenalRules.inRadius(30.1D, 0, 70, 70, 30));
		assertFalse(ArsenalRules.inRadius(0, 0, 53.9D, 70, 30));
		assertFalse(ArsenalRules.inRadius(0, 0, 118.1D, 70, 30));
		assertTrue(ArsenalRules.inRadius(0, 0, 118.0D, 70, 30));
	}

	@Test
	public void liftNeedsFreeSkyAndAtLeastEightBlocks(){
		assertEquals(22, ArsenalRules.liftHeight(22, 23));
		assertEquals(22, ArsenalRules.liftHeight(22, 80));
		// a block is kept over the head
		assertEquals(14, ArsenalRules.liftHeight(22, 15));
		assertEquals(8, ArsenalRules.liftHeight(22, 9));
		// under a roof or a thick canopy it stays on the ground
		assertEquals(0, ArsenalRules.liftHeight(22, 8));
		assertEquals(0, ArsenalRules.liftHeight(22, 0));
		// off in the options
		assertEquals(0, ArsenalRules.liftHeight(0, 80));
		assertEquals(0, ArsenalRules.liftHeight(-3, 80));
		// a small wish is not refused for being under eight
		assertEquals(5, ArsenalRules.liftHeight(5, 9));
	}

	@Test
	public void liftReachesTheGoalWithoutOvershootingAndLeavesSoftly(){
		double y = 64.0D, speed = -0.0784D, goal = 86.0D, top = 0.0D, maxSpeed = 0.0D, biggestJump = 0.0D;
		int ticks = 0;
		for (; ticks < 400 && Math.abs(goal - y) > 0.05D; ticks++){
			double next = ArsenalRules.liftSpeed(goal - y, speed);
			biggestJump = Math.max(biggestJump, Math.abs(next - speed));
			speed = next;
			y += speed;
			top = Math.max(top, y);
			maxSpeed = Math.max(maxSpeed, speed);
		}
		assertTrue("reached in " + ticks + " ticks", ticks < 200);
		assertTrue("seconds to arrive " + ticks / 20.0D, ticks >= 40);
		assertTrue(top <= goal + 0.05D);
		assertTrue(maxSpeed <= ArsenalRules.LIFT_SPEED + 1.0E-9D);
		// the speed never changes by more than the acceleration allows going up
		assertTrue(biggestJump <= 2.0D * ArsenalRules.LIFT_ACCEL + 1.0E-9D);
	}

	@Test
	public void descentIsSlowAndSlowerNearTheGround(){
		assertEquals(ArsenalRules.DESCENT_SPEED, ArsenalRules.descentSpeed(30.0D), 0.0D);
		assertEquals(ArsenalRules.DESCENT_SPEED, ArsenalRules.descentSpeed(2.0D), 1.0E-12D);
		assertEquals(ArsenalRules.DESCENT_LAST, ArsenalRules.descentSpeed(0.0D), 1.0E-12D);
		assertTrue(ArsenalRules.descentSpeed(1.0D) < ArsenalRules.descentSpeed(1.5D));
		// from the hover down to the ground: no fast fall, and it takes a while
		double y = 22.0D, speed = 0.0D;
		int ticks = 0;
		for (; ticks < 2000 && y > 0.0D; ticks++){
			speed = ArsenalRules.descentStep(y, speed);
			assertTrue(speed >= -ArsenalRules.DESCENT_SPEED - 1.0E-9D);
			y += speed;
		}
		assertTrue("ticks " + ticks, ticks > 120 && ticks < 300);
		// vanilla takes damage from about 3 blocks at the speed it hits: this is nowhere near
		assertTrue(speed > -0.1D);
	}

	@Test
	public void bobIsSmall(){
		double most = 0.0D;
		for (int tick = 0; tick < 2000; tick++) most = Math.max(most, Math.abs(ArsenalRules.bob(tick)));
		assertTrue(most <= 0.12D + 1.0E-9D && most > 0.1D);
	}

	@Test
	public void keepsTheStrongestUpToTheLimit(){
		List<Integer> power = Arrays.asList(5, 40, 12, 99, 1, 40);
		Comparator<Integer> weakestFirst = new Comparator<Integer>(){
			@Override
			public int compare(Integer a, Integer b){
				return a.compareTo(b);
			}
		};
		assertEquals(Arrays.asList(99, 40, 40), ArsenalRules.strongest(power, weakestFirst, 3));
		assertEquals(6, ArsenalRules.strongest(power, weakestFirst, 64).size());
		assertEquals(0, ArsenalRules.strongest(power, weakestFirst, 0).size());
	}

	@Test
	public void focusedBlowsSurviveASecondOfImmunity(){
		assertTrue(ArsenalRules.FOCUS_GAP > 20);
		// the last one leaves the giant free to land
		assertTrue(ArsenalRules.IMPACT_TICK - ArsenalRules.focusTick(ArsenalRules.FOCUS_BLOWS - 1) > 20);
	}

	@Test
	public void chainsLetSettleButNotLeave(){
		assertFalse(ArsenalRules.strayed(0.2D, 0.0D, 0.2D));
		assertFalse(ArsenalRules.strayed(0.0D, -5.0D, 0.0D));
		assertTrue(ArsenalRules.strayed(1.0D, 0.0D, 0.0D));
		assertTrue(ArsenalRules.strayed(0.0D, 1.2D, 0.0D));
	}

	@Test
	public void elementComesFromWholeWords(){
		assertEquals(ArsenalRules.FIRE, ArsenalRules.elementByName("mod:flamingSword"));
		assertEquals(ArsenalRules.ICE, ArsenalRules.elementByName("mod:ice_sword"));
		assertEquals(ArsenalRules.ICE, ArsenalRules.elementByName("mod:FrostBlade"));
		assertEquals(ArsenalRules.LIGHTNING, ArsenalRules.elementByName("mod:swordThunder"));
		assertEquals(ArsenalRules.PLAIN, ArsenalRules.elementByName("OreSpawn:Slice"));
		assertEquals(ArsenalRules.PLAIN, ArsenalRules.elementByName("minecraft:iron_sword"));
	}

	@Test
	public void elementOfABladeColour(){
		// the mean colours of the vanilla diamond and gold swords
		assertEquals(ArsenalRules.ICE, ArsenalRules.elementByColour(36, 135, 113));
		assertEquals(ArsenalRules.LIGHTNING, ArsenalRules.elementByColour(148, 148, 67));
		assertEquals(ArsenalRules.FIRE, ArsenalRules.elementByColour(220, 70, 40));
		assertEquals(ArsenalRules.LIGHTNING, ArsenalRules.elementByColour(240, 210, 60));
		assertEquals(ArsenalRules.PLAIN, ArsenalRules.elementByColour(180, 180, 185));
		assertEquals(ArsenalRules.PLAIN, ArsenalRules.elementByColour(125, 94, 50));
	}

	@Test
	public void aQuickRainIsWorthTheTimeHeld(){
		assertEquals(0.0D, ArsenalRules.power(ArsenalRules.QUICK_TICKS - 1), 0.0D);
		assertEquals(0.375D, ArsenalRules.power(ArsenalRules.QUICK_TICKS), 1.0E-9D);
		assertEquals(1.0D, ArsenalRules.power(ArsenalRules.CHANNEL_TICKS), 0.0D);
		assertEquals(1.0D, ArsenalRules.power(5000), 0.0D);
	}

	@Test
	public void theGiantIsSteeredWithoutJumpingAndNeverLeavesTheField(){
		double[] at = {65.0D, 0.0D};
		for (int i = 0; i < 400; i++){
			double[] next = ArsenalRules.steer(at[0], at[1], 900.0D, -900.0D);
			assertTrue(Math.hypot(next[0] - at[0], next[1] - at[1]) <= ArsenalRules.STEER_STEP + 1.0E-9D);
			at = next;
		}
		assertEquals(ArsenalRules.FIELD_FAR, at[0], 1.0E-6D);
		assertEquals(-ArsenalRules.FIELD_SIDE, at[1], 1.0E-6D);
		assertTrue(ArsenalRules.STEER_TICKS < ArsenalRules.impactTick(false));
	}

	@Test
	public void theBurstRunsOutwardAndTheCraterIsABowl(){
		assertEquals(0, ArsenalRules.burstDelay(0.0D));
		assertTrue(ArsenalRules.burstDelay(90.0D) > ArsenalRules.burstDelay(45.0D));
		int before = Integer.MAX_VALUE;
		for (double d = 0; d <= 14; d += 0.5D){
			int depth = ArsenalRules.craterDepth(d, 11.0D, 0.5D);
			assertTrue(depth >= 0 && depth <= before);
			before = depth;
		}
		assertEquals(0, before);
		assertEquals(0, ArsenalRules.craterDepth(0.0D, 0.0D, 1.0D));
	}
}
