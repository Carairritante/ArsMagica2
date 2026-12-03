package am2.spell.flight;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RemoteMotionTest {
	/** A player flying straight at 0.9 blocks per tick, seen through packets every 2 ticks, 1-4 ticks late. */
	@Test public void unevenPacketsGiveASteadySpeed(){
		RemoteMotion m = new RemoteMotion();
		Random random = new Random(3);
		double shown = 0, target = 0;
		int lastArrival = 0;
		java.util.LinkedList<double[]> inFlight = new java.util.LinkedList<double[]>();
		double min = 99, max = 0;
		for (int tick = 0; tick < 200; tick++){
			if (tick % 2 == 0){
				int arrival = Math.max(lastArrival, tick + 1 + random.nextInt(4));
				lastArrival = arrival;
				inFlight.add(new double[]{arrival, 0.9 * tick});
			}
			while (!inFlight.isEmpty() && inFlight.getFirst()[0] <= tick) target = inFlight.removeFirst()[1];
			shown += (target - shown) / 3; // Minecraft's own easing towards the last packet
			m.add(0, 100, shown);
			if (tick > 30){
				double speed = m.velocity()[2] * 20;
				min = Math.min(min, speed);
				max = Math.max(max, speed);
			}
		}
		assertTrue("speed stays near 18 b/s: " + min + ".." + max, min > 11 && max < 25);
	}

	@Test public void onlyAHardStopIsABrake(){
		RemoteMotion m = new RemoteMotion();
		for (int i = 0; i <= RemoteMotion.WINDOW; i++) m.add(0, 100, i);
		Random random = new Random(1);
		for (int i = 0; i < 100; i++) assertTrue(!m.hardStop(18 + (random.nextDouble() - 0.5) * 12));
		boolean seen = false;
		for (double s = 18; s > 2; s -= 3.8) seen |= m.hardStop(s);
		assertTrue("braking with S is seen", seen);
	}

	@Test public void aJumpStartsOver(){
		RemoteMotion m = new RemoteMotion();
		for (int i = 0; i < 10; i++) m.add(0, 100, i);
		assertEquals(1.0, m.velocity()[2], 1e-9);
		m.add(0, 100, 500);
		assertEquals(0, m.velocity()[2], 1e-9);
		m.add(0, 100, 501);
		assertEquals(1.0, m.velocity()[2], 1e-9);
	}
}
