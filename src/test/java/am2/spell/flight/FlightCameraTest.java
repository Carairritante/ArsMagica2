package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FlightCameraTest {
	@Test public void tiltFollowsTheBankCappedAndSigned(){
		assertEquals(0, FlightCamera.rollFor(0, 4), 1e-9);
		assertEquals(4.5, FlightCamera.rollFor(10, 10), 1e-9);
		assertEquals("full bank of the body is capped", 10, FlightCamera.rollFor(FlightPose.MAX_ROLL, 10), 1e-9);
		assertEquals(-10, FlightCamera.rollFor(-FlightPose.MAX_ROLL, 10), 1e-9);
		assertEquals("0 turns it off", 0, FlightCamera.rollFor(30, 0), 1e-9);
	}

	@Test public void viewWidensWithSpeed(){
		assertEquals(0, FlightCamera.fovFor(5, 0.1), 1e-9);
		assertEquals(0.1, FlightCamera.fovFor(FlightCamera.FOV_FULL, 0.1), 1e-9);
		double cruise = FlightCamera.fovFor(18, 0.1);
		assertTrue("cruise is about half", cruise > 0.03 && cruise < 0.07);
		assertEquals(0, FlightCamera.fovFor(28, 0), 1e-9);
	}
}
