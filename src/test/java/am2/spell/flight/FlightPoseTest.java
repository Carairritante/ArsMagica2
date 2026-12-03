package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FlightPoseTest {
	@Test public void uprightWhenHoveringOrResting(){
		assertEquals(0, FlightPose.target(0, 0, 0, false)[0], 1e-9);
		assertEquals(0, FlightPose.target(1, 0.5, 0, false)[0], 1e-9);
		assertEquals(0, FlightPose.target(10, 0, 10, true)[0], 1e-9);
	}

	@Test public void lyingWhenLevelHeadFirstWhenDiving(){
		double level = FlightPose.target(11, 0, 0, false)[0];
		assertEquals(90 * 0.92, level, 1e-6);
		double dive = FlightPose.target(3, -8, 0, false)[0];
		assertTrue("dive goes past lying", dive > level);
		assertTrue(dive <= FlightPose.MAX_TILT);
		double climb = FlightPose.target(6, 6, 0, false)[0];
		assertTrue("climbing leans less", climb < level && climb > 0);
	}

	@Test public void banksIntoTurnsOnlyWhenMoving(){
		assertEquals(21, FlightPose.target(14, 0, 3, false)[1], 1e-6);
		assertEquals(-35, FlightPose.target(14, 0, -40, false)[1], 1e-6);
		assertEquals(0, FlightPose.target(0, 0, 40, false)[1], 1e-9);
		assertEquals("climbing straight up does not roll", 0, FlightPose.target(2, 15, 40, false)[1], 1e-9);
	}

	@Test public void wrapsAngles(){
		assertEquals(-10, FlightPose.wrap(350), 1e-9);
		assertEquals(10, FlightPose.wrap(-350), 1e-9);
	}
}
