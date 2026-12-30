package am2.bosses.air;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;

public class AirRulesTest {
	private static AirRules.State ready(boolean enraged){
		AirRules.State s = new AirRules.State();
		s.enraged = enraged;
		s.spin = s.dive = s.eye = true;
		return s;
	}

	private static Set<BossActions> all(double distance, AirRules.State s, BossActions last){
		Set<BossActions> found = EnumSet.noneOf(BossActions.class);
		for (int i = 0; i <= 100; i++){
			BossActions a = AirRules.choose(distance, s, last, i / 100.0D);
			if (a != null) found.add(a);
		}
		return found;
	}

	@Test
	public void theFirstPhaseHasFourMovesAndNoneTwice(){
		assertEquals(EnumSet.of(BossActions.LAUNCHING, BossActions.VOLLEY, BossActions.CHARGE, BossActions.SPINNING), all(5, ready(false), BossActions.IDLE));
		for (BossActions last : all(5, ready(false), BossActions.IDLE)) assertFalse(all(5, ready(false), last).contains(last));
		assertFalse("from afar the hurricane reaches nobody", all(14, ready(false), BossActions.IDLE).contains(BossActions.SPINNING));
		assertNull(AirRules.choose(33, ready(false), BossActions.IDLE, 0.5));
	}

	@Test
	public void theStormComesFirstWhenItIsReady(){
		AirRules.State s = ready(true);
		assertEquals(EnumSet.of(BossActions.DOMAIN), all(10, s, BossActions.IDLE));
		s.eye = false;
		assertTrue(all(10, s, BossActions.IDLE).contains(BossActions.LEAPING));
		s.whirls = AirRules.WHIRL_MOST;
		assertFalse(all(10, s, BossActions.IDLE).contains(BossActions.LAUNCHING));
	}

	@Test
	public void everyMoveEndsAfterItsLastBlowAndBeforeTheGameCutsIt(){
		for (boolean enraged : new boolean[]{false, true}){
			for (BossActions a : BossActions.values()) assertTrue(a + "", AirRules.length(a, enraged) <= 200);
			assertTrue(AirRules.WHIRL_FIRST + AirRules.WHIRL_EVERY * (AirRules.whirls(enraged) - 1) < AirRules.length(BossActions.LAUNCHING, enraged));
			assertTrue(AirRules.BLADE_FIRST + AirRules.BLADE_EVERY * (AirRules.blades(enraged) - 1) < AirRules.length(BossActions.VOLLEY, enraged));
			assertTrue(AirRules.STEP_GO + AirRules.STEP_EVERY * (AirRules.steps(enraged) - 1) < AirRules.length(BossActions.CHARGE, enraged));
		}
		assertTrue(AirRules.STEP_SHOW + 12 <= AirRules.STEP_GO && AirRules.STEP_GO < AirRules.STEP_EVERY);
	}

	@Test
	public void lightningAndTheHeldMovesCostMore(){
		assertEquals(1, AirRules.costs(false, false));
		assertEquals(3, AirRules.costs(true, false));
		assertEquals(2, AirRules.costs(false, true));
		assertEquals(4, AirRules.costs(true, true));
		assertTrue(AirRules.held(BossActions.SPINNING) && AirRules.held(BossActions.DOMAIN) && !AirRules.held(BossActions.VOLLEY));
	}

	@Test
	public void theEyeStaysInTheArenaAndCanBeWalkedWith(){
		for (double seed = -3; seed <= 3; seed += 0.25D){
			double[] before = AirRules.eye(0, seed);
			for (int t = 1; t <= AirRules.EYE_STOP; t++){
				double[] now = AirRules.eye(t, seed);
				assertTrue(Math.hypot(now[0], now[1]) + AirRules.EYE_RADIUS < 18);
				// a player walks 0.215 blocks a tick
				assertTrue("too fast at " + t, Math.hypot(now[0] - before[0], now[1] - before[1]) < 0.215D * 1.2D);
				before = now;
			}
		}
	}

	@Test
	public void theHurricaneCanBeLeftBySprinting(){
		// drag of 0.91 in the air and 0.546 on the ground: what is added each tick settles below a sprint of 0.28
		for (double d = 0; d <= AirRules.SPIN_REACH; d += 0.5D) assertTrue(AirRules.draws(d) / (1 - 0.546D) < 0.25D);
		assertEquals(0, AirRules.draws(AirRules.SPIN_REACH + 1), 0);
	}

	@Test
	public void theDiveCanBeLeftOnceItIsRed(){
		// the mark is under the player when it stops; a sprint is 0.28 blocks a tick and half a player is 0.3
		assertTrue(0.28D * (AirRules.DIVE_LAND - AirRules.DIVE_LOCK) > AirRules.DIVE_RADIUS + 0.3D);
	}

	@Test
	public void theRingOfTheDiveIsJumpedOver(){
		int took = (int)Math.ceil((AirRules.WAVE_REACH - AirRules.WAVE_FROM) / AirRules.WAVE_SPEED);
		assertTrue(AirRules.DIVE_LAND + took < AirRules.DIVE_END);
		for (double far = 4; far < 13; far += 0.37D){
			int under = 0;
			for (int t = 0; t <= took; t++){
				if (AirRules.swept(t, far, 0)) under++;
				assertFalse(AirRules.swept(t, far, 0.8D));
			}
			// a jump is higher than the ring for about eight ticks
			assertTrue(far + ": " + under, under >= 1 && under <= 3);
		}
		assertFalse(AirRules.swept(took + 1, AirRules.WAVE_REACH + 1, 0));
	}

	@Test
	public void theBladesOfTheStormAreAllShownAndThrownInsideOfIt(){
		int blades = 0;
		for (int t = 0; t <= AirRules.EYE_END; t++) if (AirRules.stormBlade(t) >= 0){
			assertEquals(blades++, AirRules.stormBlade(t));
			assertTrue(t - AirRules.EYE_AIM > AirRules.EYE_OPEN && t < AirRules.EYE_STOP);
		}
		assertEquals(AirRules.EYE_BLADES, blades);
	}

	@Test
	public void everyOtherStandingBladeGoesAheadOfWhoRuns(){
		assertEquals(0, AirRules.lead(0, 10), 0);
		assertEquals(0, AirRules.lead(1, 10), 0);
		assertEquals(10 / AirRules.BLADE_SPEED, AirRules.lead(2, 10), 1.0E-9D);
		assertEquals(14, AirRules.lead(4, 90), 1.0E-9D);
		double pace = 0;
		for (int i = 0; i < 12; i++) pace = AirRules.pace(pace, 0.28D);
		assertEquals(0.28D, pace, 0.01D);
		assertEquals(0, AirRules.pace(pace, 20), 0);
	}

	@Test
	public void aTurnTakesTheShortWay(){
		assertEquals(Math.PI + 0.1D, AirRules.turn(Math.PI, -Math.PI + 0.5D, 0.1D), 1.0E-9D);
		assertEquals(1.0D, AirRules.turn(0.9D, 1.0D, 0.5D), 1.0E-9D);
	}

	@Test
	public void theDistanceToALineStopsAtItsEnds(){
		assertEquals(2, AirRules.off(5, 2, 0, 0, 1, 0, 10), 1.0E-9D);
		assertEquals(3, AirRules.off(13, 0, 0, 0, 1, 0, 10), 1.0E-9D);
	}
}
