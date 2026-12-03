package am2.client.telekinesis;

import org.junit.Test;

import static org.junit.Assert.*;

public class HandPoseTest {
	/** x, y, z, pitch, yaw with the sway left out (time 0, nothing held). */
	private static double[] pose(double raise, double sinceThrow, double sinceGrab){
		return HandPose.offsets(raise, 0, 0, 0, sinceThrow, sinceGrab);
	}

	@Test public void restingStaysAsideAndStraight(){
		double[] rest = pose(0, 100, 100);
		assertTrue("low, to the right and a little away", rest[0] > 0 && rest[1] < 0 && rest[2] < 0);
		assertEquals(0, rest[3], 1e-9);
		assertEquals(0, rest[4], 1e-9);
	}

	@Test public void castingReachesTowardsTheMiddle(){
		double[] rest = pose(0, 100, 100), reach = pose(1, 100, 100);
		assertTrue("left, up and forward", reach[0] < rest[0] - 0.2 && reach[1] > rest[1] + 0.1 && reach[2] < rest[2] - 0.2);
	}

	@Test public void aThrowShovesForwardAndComesBack(){
		double[] still = pose(1, 100, 100);
		assertTrue(pose(1, HandPose.THROW_SECONDS * 0.25, 100)[2] < still[2] - 0.3);
		assertArrayEquals(still, pose(1, 0, 100), 1e-9);
		assertArrayEquals(still, pose(1, HandPose.THROW_SECONDS, 100), 1e-9);
	}

	@Test public void aGrabPullsBack(){
		assertTrue(pose(1, 100, HandPose.GRAB_SECONDS / 2)[2] > pose(1, 100, 100)[2] + 0.1);
	}

	@Test public void weightPullsTheArmDown(){
		double light = HandPose.offsets(1, 1, 0, 0, 100, 100)[1], heavy = HandPose.offsets(1, 1, 1, 0, 100, 100)[1];
		assertTrue(heavy < light - 0.03);
	}

	@Test public void movementIsSmoothAndArrives(){
		double v = 0;
		for (int i = 0; i < 60; i++){
			double next = HandPose.approach(v, 1, 12, 1 / 60.0);
			assertTrue(next > v && next <= 1);
			v = next;
		}
		assertEquals(1, v, 1e-4);
		assertEquals(0.5, HandPose.approach(0.5, 1, 12, 0), 1e-9);
	}
}
