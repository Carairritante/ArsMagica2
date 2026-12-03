package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FlightPhysicsTest {
	private static double speed(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) * 20; }

	@Test public void freeFlightAcceleratesToCruiseInHalfASecond(){
		double[] v = new double[3];
		for (int t = 0; t < 7; t++) v = FlightPhysics.free(v, 0, 0, 1, 0, 0, FlightPhysics.CRUISE);
		assertTrue("still accelerating", speed(v) < 18.0);
		for (int t = 0; t < 3; t++) v = FlightPhysics.free(v, 0, 0, 1, 0, 0, FlightPhysics.CRUISE);
		assertEquals(18.0, speed(v), 1e-6);
		// yaw 0 looks south (+Z)
		assertTrue(v[2] > 0.5);
	}

	@Test public void goesWhereTheCameraLooks(){
		double[] v = new double[3];
		for (int t = 0; t < 20; t++) v = FlightPhysics.free(v, 0, -45, 1, 0, 0, FlightPhysics.CRUISE);
		assertEquals("climbs at 45 degrees", v[1], v[2], 1e-6);
		assertTrue(v[1] > 0);
	}

	@Test public void brakesToAHover(){
		double[] v = {0, 0, FlightPhysics.CRUISE};
		for (int t = 0; t < 12; t++) v = FlightPhysics.free(v, 0, 0, 0, 0, 0, FlightPhysics.CRUISE);
		assertTrue("almost stopped after 0.6 s", speed(v) < 2.5);
		for (int t = 0; t < 20; t++) v = FlightPhysics.free(v, 0, 0, 0, 0, 0, FlightPhysics.CRUISE);
		assertEquals(0, speed(v), 1e-9);
	}

	@Test public void strafeIsToTheLeft(){
		double[] v = new double[3];
		for (int t = 0; t < 20; t++) v = FlightPhysics.free(v, 0, 0, 0, 1, 0, FlightPhysics.CRUISE);
		assertTrue("A moves to -X... no: facing +Z, left is +X", v[0] > 0.5);
	}

	@Test public void glideKeepsAMinimumAndDivesFaster(){
		double max = 28.0 / 20;
		double[] v = new double[3];
		for (int t = 0; t < 40; t++) v = FlightPhysics.glide(v, 0, 0, 0, max);
		double level = speed(v);
		assertTrue("level glide settles near cruise", level > 14.0 && level <= 28.0);
		assertTrue("sinks slowly when level", v[1] < 0);
		double[] d = v;
		for (int t = 0; t < 60; t++) d = FlightPhysics.glide(d, 0, 70, 0, max);
		assertTrue("diving is faster", speed(d) > level);
		assertTrue("but within the cap", speed(d) <= 28.0 + 1e-6);
		double[] c = d;
		for (int t = 0; t < 60; t++) c = FlightPhysics.glide(c, 0, -40, 0, max);
		assertTrue("climbing slows down", speed(c) < speed(d));
	}

	@Test public void glideBanksWithStrafe(){
		double max = 28.0 / 20;
		double[] v = {0, 0, 0.5};
		for (int t = 0; t < 30; t++) v = FlightPhysics.glide(v, 0, 0, 1, max);
		assertTrue("turns left (+X when facing +Z)", v[0] > 0.1);
	}
	private static FlightPhysics.Input in(double forward, float pitch){
		FlightPhysics.Input i = new FlightPhysics.Input();
		i.forward = forward;
		i.pitch = pitch;
		return i;
	}

	@Test public void weightedReachesCruiseAndPulses(){
		double[] v = new double[3];
		FlightPhysics.Input i = in(1, 0);
		double min = 99, max = 0;
		for (int t = 0; t < 60; t++){
			i.time = t / 20.0;
			v = FlightPhysics.weighted(v, i);
			if (t > 30){ min = Math.min(min, speed(v)); max = Math.max(max, speed(v)); }
		}
		assertTrue("cruise", max <= 18.0 + 1e-6 && max > 17.5);
		assertTrue("steady once at cruise", max - min < 0.5);
	}

	@Test public void weightedClimbingCostsSpeedDivingGives(){
		double[] up = new double[3], down = new double[3], level = new double[3];
		for (int t = 0; t < 80; t++){
			up = FlightPhysics.weighted(up, in(1, -60));
			down = FlightPhysics.weighted(down, in(1, 60));
			level = FlightPhysics.weighted(level, in(1, 0));
		}
		assertTrue(speed(up) < speed(level));
		assertTrue(speed(down) > speed(level));
	}

	@Test public void weightedTurnsWiderWhenFast(){
		double[] fast = {0, 0, FlightPhysics.CRUISE}, slow = {0, 0, FlightPhysics.CRUISE * 0.2};
		FlightPhysics.Input right = in(1, 0);
		right.yaw = 90; // look west (-X)
		fast = FlightPhysics.weighted(fast, right);
		slow = FlightPhysics.weighted(slow, right);
		double angleFast = Math.atan2(-fast[0], fast[2]), angleSlow = Math.atan2(-slow[0], slow[2]);
		assertTrue("slow turns more in one tick", angleSlow > angleFast);
	}

	@Test public void weightedFlapLiftsAndFlareSlowsLanding(){
		FlightPhysics.Input i = in(0, 0);
		i.flap = true;
		double[] v = FlightPhysics.weighted(new double[3], i);
		assertEquals(FlightPhysics.FLAP_LIFT, v[1], 1e-9);
		FlightPhysics.Input fall = in(0, 0);
		fall.vertical = -1;
		fall.forward = 0;
		double[] far = FlightPhysics.weighted(new double[]{0, -0.4, 0}, fall);
		fall.groundBelow = 1.0;
		double[] near = FlightPhysics.weighted(new double[]{0, -0.4, 0}, fall);
		assertTrue("flares near the ground", near[1] > far[1]);
	}

	@Test public void weightedBrakesToABobbingHover(){
		double[] v = {0, 0, FlightPhysics.CRUISE};
		FlightPhysics.Input i = in(0, 0);
		for (int t = 0; t < 40; t++){ i.time = t / 20.0; v = FlightPhysics.weighted(v, i); }
		assertTrue(Math.abs(v[0]) + Math.abs(v[2]) < 0.001);
		assertTrue("bobs gently (under 0.8 blocks per second)", Math.abs(v[1]) < 0.04);
	}
	@Test public void holdingSBacksAwaySlowlyAndNeverDives(){
		for (float pitch : new float[]{-80, 0, 80}){
			double[] v = {0, 0, 0};
			FlightPhysics.Input back = in(-1, pitch);
			for (int t = 0; t < 80; t++) v = FlightPhysics.weighted(v, back);
			assertEquals("slow, pitch " + pitch, FlightPhysics.CRUISE * FlightPhysics.BACK_SHARE * 20, speed(v), 0.3);
			assertEquals("level, pitch " + pitch, 0, v[1] * 20, 0.3);
			assertTrue("backwards (yaw 0 faces +z)", v[2] < 0);
		}
		// from cruise forward, S brakes and then backs away slowly
		double[] v = {0, 0, FlightPhysics.CRUISE};
		FlightPhysics.Input back = in(-1, 70);
		for (int t = 0; t < 60; t++) v = FlightPhysics.weighted(v, back);
		assertEquals(FlightPhysics.CRUISE * FlightPhysics.BACK_SHARE * 20, speed(v), 0.3);
	}

	@Test public void reversingSlowsDownFirstNoSnap(){
		double[] v = {0, -1.4, 0}; // diving at 28 b/s
		FlightPhysics.Input back = in(-1, 60); // S while looking down: asks to go up and back
		double prev = speed(v), min = 99;
		boolean slowedBeforeTurning = false;
		for (int t = 0; t < 40; t++){
			double[] n = FlightPhysics.weighted(v, back);
			double change = Math.sqrt(Math.pow(n[0] - v[0], 2) + Math.pow(n[1] - v[1], 2) + Math.pow(n[2] - v[2], 2)) * 20;
			assertTrue("never changes more than the brake allows per tick", change <= FlightPhysics.CRUISE * 20 / FlightPhysics.ACCEL_TICKS * FlightPhysics.BRAKE * 1.13 + 1e-6);
			v = n;
			min = Math.min(min, speed(v));
			if (speed(v) < 8 && v[1] < 0.05) slowedBeforeTurning = true;
		}
		assertTrue("slows right down (a smooth arc) before going the other way", slowedBeforeTurning);
	}

	@Test public void pullUpBendsUpwardsAndEndsSlow(){
		double[] v = {0, -1.2, 0.5};
		boolean rose = false;
		int t = 0;
		while (Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) > FlightPhysics.PULL_UP_END && t < 200){
			v = FlightPhysics.pullUp(v, 0);
			if (v[1] > 0.05) rose = true;
			t++;
		}
		assertTrue("goes up during the pull-up", rose);
		assertTrue("ends within a few seconds", t < 60);
	}
}
