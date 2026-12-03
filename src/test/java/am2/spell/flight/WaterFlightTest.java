package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WaterFlightTest {
	@Test public void skimmingNeedsToBeLowAndFast(){
		assertEquals("no water below", 0, WaterFlight.skim(Double.NaN, 20), 1e-9);
		assertEquals("too high", 0, WaterFlight.skim(2.0, 20), 1e-9);
		assertEquals("too slow", 0, WaterFlight.skim(0.3, 5), 1e-9);
		assertTrue("low and fast sprays", WaterFlight.skim(0.3, 18) > 0.4);
		assertTrue("lower sprays more", WaterFlight.skim(0.2, 18) > WaterFlight.skim(1.2, 18));
		assertTrue("faster sprays more", WaterFlight.skim(0.5, 28) > WaterFlight.skim(0.5, 12));
	}
	@Test public void theWallShootsUpOpensAndFalls(){
		double tall = WaterFlight.wallHeight(1, 28);
		assertTrue("tall at top speed", tall > 3);
		assertTrue(WaterFlight.wallHeight(1, 12) < tall);
		assertEquals("starts flat at the player", 0, WaterFlight.wall(0.8, 0, tall)[1], 1e-9);
		double up = WaterFlight.wall(0.8, 0.2, tall)[1];
		assertTrue("rises fast: " + up, up > 2.5);
		assertEquals("gone at the end", 0, WaterFlight.wall(0.8, WaterFlight.WALL_SECONDS, tall)[1], 1e-6);
		assertEquals("foot on the water", 0, WaterFlight.wall(0, 0.2, tall)[1], 1e-9);
		assertTrue("curls outwards", WaterFlight.wall(1, 0.2, tall)[0] > WaterFlight.wall(0.2, 0.2, tall)[0] + 1.5);
		assertTrue("opens with age", WaterFlight.wall(0, 0.5, tall)[0] > WaterFlight.wall(0, 0.1, tall)[0] + 0.7);
		assertTrue("the top curls down a little", WaterFlight.wall(1, 0.2, tall)[1] < WaterFlight.wall(0.8, 0.2, tall)[1]);
	}

}
