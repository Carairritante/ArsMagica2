package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.*;

/** Dive momentum, the head on a leaning body, the camera distance and the ground skim. */
public class FlightFeelTest {
	private static final double CAP = 28.0D / 20.0D;

	private static double speed(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) * 20; }

	private static FlightPhysics.Input input(double forward, float pitch){
		FlightPhysics.Input i = new FlightPhysics.Input();
		i.forward = forward;
		i.pitch = pitch;
		i.max = CAP;
		return i;
	}

	private static double[] fly(double[] v, int ticks, double forward, float pitch){
		FlightPhysics.Input i = input(forward, pitch);
		for (int t = 0; t < ticks; t++){
			i.time = t / 20.0;
			v = FlightPhysics.weighted(v, i);
			assertTrue("never above the cap", speed(v) <= CAP * 20 + 1e-6);
		}
		return v;
	}

	private static double[] cruising(){
		return fly(new double[3], 60, 1, 0);
	}

	@Test public void divingBuildsSpeedUpToTheCap(){
		double[] start = cruising();
		double half = speed(fly(start, 10, 1, 70));
		double full = speed(fly(start, 60, 1, 70));
		assertTrue("gaining: " + half, half > 21 && half < full);
		assertEquals(28, full, 0.5);
	}

	@Test public void theSpeedOfADiveFadesSlowlyLevel(){
		double[] fast = fly(cruising(), 60, 1, 70);
		double[] level = fly(fast, 10, 1, 0);
		assertTrue("still fast half a second after: " + speed(level), speed(level) > 23);
		double[] later = fly(level, 40, 1, 0);
		assertTrue("fading: " + speed(later), speed(later) < speed(level) - 2 && speed(later) > 19);
		assertEquals("back to cruise", 18, speed(fly(later, 300, 1, 0)), 0.5);
	}

	@Test public void momentumClimbsHigherThanCruise(){
		// out of the dive and level again, then up
		double[] fast = fly(fly(cruising(), 60, 1, 70), 15, 1, 0), calm = cruising();
		double high = 0, low = 0;
		FlightPhysics.Input up = input(1, -45);
		for (int t = 0; t < 30; t++){
			fast = FlightPhysics.weighted(fast, up);
			calm = FlightPhysics.weighted(calm, up);
			high += fast[1];
			low += calm[1];
		}
		assertTrue("dive then climb " + high + " vs " + low, high > low + 2.0);
		for (int t = 0; t < 200; t++) fast = FlightPhysics.weighted(fast, up);
		assertTrue("spent in the end", speed(fast) < 15);
	}

	@Test public void pullingOutOfADiveIsAQuickSwoop(){
		double[] v = fly(cruising(), 60, 1, 70);
		double lost = 0;
		int ticks = 0;
		FlightPhysics.Input level = input(1, 0);
		while (v[1] < -0.05D && ticks < 60){
			v = FlightPhysics.weighted(v, level);
			lost -= v[1];
			ticks++;
		}
		assertTrue("level within a second: " + ticks, ticks <= 20);
		assertTrue("loses little height: " + lost, lost < 10);
		assertTrue("and keeps the speed: " + speed(v), speed(v) > 23);
	}

	@Test public void onlyFlyingForwardKeepsMomentum(){
		double[] down = new double[3];
		FlightPhysics.Input shift = input(0, 0);
		shift.vertical = -1;
		for (int t = 0; t < 80; t++) down = FlightPhysics.weighted(down, shift);
		assertTrue("going down with shift does not build speed: " + speed(down), speed(down) <= 21);
		double[] fast = fly(cruising(), 60, 1, 70);
		assertTrue("letting go still brakes to a hover", speed(fly(fast, 60, 0, 0)) < 1.0);
	}

	@Test public void glidingKeepsTheSpeedOfADive(){
		double[] v = {0, 0, CAP};
		for (int t = 0; t < 20; t++) v = FlightPhysics.glide(v, 0, 0, 0, CAP);
		assertTrue("a second later still fast: " + speed(v), speed(v) > 24);
	}

	@Test public void theHeadKeepsLookingAhead(){
		assertEquals("upright body: as the player looks", 30, FlightPose.headPitch(30, 0), 1e-9);
		assertEquals(-90, FlightPose.headPitch(-90, 0), 1e-9);
		assertEquals("lying level the neck bends up as far as it goes", -75, FlightPose.headPitch(0, 83), 1e-9);
		assertEquals("diving head first it looks along the dive", -75, FlightPose.headPitch(35, 135), 1e-9);
		assertEquals(10, FlightPose.headPitch(60, 50), 1e-9);
		assertEquals("backing away, leaning back", 12, FlightPose.headPitch(0, -12), 1e-9);
	}

	@Test public void theCameraFallsBackWithSpeedAndClosesInBraking(){
		assertEquals(0, FlightCamera.distanceFor(0, 0, 2), 1e-9);
		assertEquals(0, FlightCamera.distanceFor(8, 0, 2), 1e-9);
		assertEquals(2, FlightCamera.distanceFor(28, 0, 2), 1e-9);
		assertTrue(FlightCamera.distanceFor(18, 0, 2) > 0.5 && FlightCamera.distanceFor(18, 0, 2) < 1.5);
		assertEquals(-1, FlightCamera.distanceFor(5, 1, 2), 1e-9);
		assertEquals("off", 0, FlightCamera.distanceFor(28, 1, 0), 1e-9);
	}

	@Test public void theGroundIsOnlyRaisedLowAndFast(){
		assertEquals(0, GroundSkim.strength(1.0, 9), 1e-9);
		assertEquals(0, GroundSkim.strength(3.5, 25), 1e-9);
		assertEquals(0, GroundSkim.strength(Double.NaN, 25), 1e-9);
		assertEquals(1, GroundSkim.strength(0, 20), 1e-9);
		assertTrue(GroundSkim.strength(0.5, 20) > GroundSkim.strength(2.0, 20));
	}
}
