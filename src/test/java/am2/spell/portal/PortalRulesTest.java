package am2.spell.portal;

import org.junit.Test;

import static am2.spell.portal.PortalRules.Others;
import static am2.spell.portal.PortalRules.Passage;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PortalRulesTest {
	private static boolean crossed(double[] from, double[] to){
		return PortalRules.crossed(from, to, 0);
	}

	@Test public void tenByTwelveGrowingWithRadiusSmallWhenSneaking(){
		assertEquals(3, PortalRules.wanted(0, false));
		assertEquals(4, PortalRules.wanted(1, false));
		assertEquals(6, PortalRules.wanted(3, false));
		assertEquals(6, PortalRules.wanted(20, false));
		assertEquals(0, PortalRules.wanted(3, true));
		assertEquals(22.0D, PortalRules.width(6), 0);
		assertEquals(26.0D, PortalRules.height(6), 0);
		assertEquals(6, PortalRules.size(9));
		assertEquals(2.0D, PortalRules.width(0), 0);
		assertEquals(3.0D, PortalRules.height(0), 0);
		assertEquals(1.5D, PortalRules.middle(0), 0);
		assertEquals(10.0D, PortalRules.width(3), 0);
		assertEquals(12.0D, PortalRules.height(3), 0);
		assertEquals("the top stays at the height", 12.0D, PortalRules.middle(3) + PortalRules.halfHeight(3), 1.0E-9D);
		assertTrue("a big one reaches under the ground", PortalRules.middle(3) - PortalRules.halfHeight(3) < -1.0D);
		assertTrue(PortalRules.openTicks(3) > PortalRules.openTicks(0));
	}

	@Test public void aPortalCostsAThousandAndOtherPartsAndModifiersCountOnTop(){
		assertEquals(1000.0F, PortalRules.manaCost(590, 590, 590), 0.01F);
		assertEquals("one Radius", 2500.0F, PortalRules.manaCost(590, 590, 590 * 2.5F), 0.01F);
		assertEquals("with another component", 1400.0F, PortalRules.manaCost(990, 590, 990), 0.01F);
		assertEquals(1000.0F, PortalRules.manaCost(0, 0, 0), 0.01F);
	}

	@Test public void aBigPortalIsWideToWalkThroughAndTallToFlyThrough(){
		assertTrue("walking far from the middle", PortalRules.crossed(at(-0.5, 3.0, 0), at(0.5, 3.0, 0), 3));
		assertTrue("flying high", PortalRules.crossed(at(-1.0, 0, 8.0), at(1.0, 0, 8.0), 3));
		assertFalse("beside it", PortalRules.crossed(at(-0.5, 5.5, 0), at(0.5, 5.5, 0), 3));
		assertFalse("over it", PortalRules.crossed(at(-0.5, 0, 12.0), at(0.5, 0, 12.0), 3));
		assertFalse("the corner outside the oval", PortalRules.crossed(at(-0.5, 4.0, 10.0), at(0.5, 4.0, 10.0), 3));
	}

	@Test public void anItemOnTheGroundGoesThroughButAPlayerThatLowDoesNot(){
		// the middle of an item lying on the base is about an eighth of a block up
		double height = 0.125D - PortalRules.BODY_MIDDLE;
		for (int size : new int[]{0, 3, 6}){
			assertTrue(PortalRules.crossed(at(-0.3, 0, height), at(0.3, 0, height), size, PortalRules.CARGO_MIN_MIDDLE));
			assertFalse(PortalRules.crossed(at(-0.3, 0, height), at(0.3, 0, height), size));
		}
		assertFalse("an arrow passing beside", PortalRules.crossed(at(-1.5, 2.0, 0), at(1.5, 2.0, 0), 0, PortalRules.CARGO_MIN_MIDDLE));
	}

	@Test public void goingStraightInLeadsOutFacingTheMarkedView(){
		// the portal faces yaw 30; walking in along it must come out looking at 100
		assertEquals(70.0F, PortalRules.turn(30, true, true, 100), 1.0E-4F);
		// from the other side the traveller looks at 210
		assertEquals(-110.0F, PortalRules.turn(30, false, true, 100), 1.0E-4F);
		assertEquals(100.0F, 210 + PortalRules.turn(30, false, true, 100), 1.0E-4F);
		assertEquals(0.0F, PortalRules.turn(30, true, false, 100), 0);
		assertTrue(Math.abs(PortalRules.turn(-170, true, true, 175)) <= 180);
		assertEquals(25.0F, PortalRules.arrivalPitch(5, true, 20), 0);
		assertEquals(90.0F, PortalRules.arrivalPitch(80, true, 40), 0);
		assertEquals(5.0F, PortalRules.arrivalPitch(5, false, 20), 0);
	}

	@Test public void theSpeedGoesOnTurnedAndLimited(){
		// yaw 0 moves to +Z; turned by 90 degrees it moves to -X
		double[] speed = PortalRules.carriedSpeed(at(-1, 0, 0), at(1, 0, 0.5), 2, 0, 90);
		assertEquals(-1.0D, speed[0], 1.0E-9D);
		assertEquals(0.25D, speed[1], 1.0E-9D);
		assertEquals(0.0D, speed[2], 1.0E-9D);
		double[] fast = PortalRules.carriedSpeed(at(-20, 0, 30), at(20, 0, 0), 1, 0, 0);
		assertEquals(PortalRules.MAX_CARRIED_SPEED, fast[2], 1.0E-9D);
		assertEquals(-PortalRules.MAX_CARRIED_SPEED, fast[1], 1.0E-9D);
		assertEquals(0.0D, PortalRules.carriedSpeed(at(0, 0, 0), at(1, 1, 1), 0, 0, 0)[0], 0);
	}

	@Test public void theWindowNeverShowsOutsideThePicture(){
		double[] middle = PortalRules.window(0, 0, -3, 0, 0, 1.5, 1.0);
		assertEquals(0.5D, middle[0], 1.0E-9D);
		assertEquals(0.5D, middle[1], 1.0E-9D);
		assertTrue("up is up", PortalRules.window(0, 0, -3, 0, 1, 1.5, 1.0)[1] < 0.5D);
		assertTrue("the viewer's left is the picture's left", PortalRules.window(0, 0, -3, 0.5, 0, 1.5, 1.0)[0] < 0.5D);
		assertTrue("from behind too", PortalRules.window(0, 0, 3, -0.5, 0, 1.5, 1.0)[0] < 0.5D);
		for (double eye : new double[]{-0.1, -1, -20}){
			double[] edge = PortalRules.window(4, -3, eye, -5, 6.9, 1.5, 1.0);
			assertTrue(edge[0] >= 0 && edge[0] <= 1 && edge[1] >= 0 && edge[1] <= 1);
		}
	}

	private static double[] at(double forward, double side, double height){
		return new double[]{forward, side, height};
	}

	@Test public void staysTenSecondsAndEachDurationAddsFiveUpToThirty(){
		assertEquals(200, PortalRules.openTime(0));
		assertEquals(300, PortalRules.openTime(1));
		assertEquals(500, PortalRules.openTime(3));
		assertEquals(600, PortalRules.openTime(4));
		assertEquals(600, PortalRules.openTime(Integer.MAX_VALUE));
		assertEquals(200, PortalRules.openTime(-1));
		assertEquals(PortalRules.OPEN_TICKS + 200, PortalRules.lifetime(0, 0));
	}

	@Test public void forwardFollowsTheMinecraftYaw(){
		// yaw 0 looks to +Z, yaw 90 to -X
		assertEquals(2.0D, PortalRules.local(0, 2, 0)[0], 1.0E-9D);
		assertEquals(2.0D, PortalRules.local(-2, 0, 90)[0], 1.0E-9D);
		for (float yaw : new float[]{0, 37, 90, 181, -123}){
			double[] offset = PortalRules.offset(1.5D, -0.7D, yaw);
			double[] back = PortalRules.local(offset[0], offset[1], yaw);
			assertEquals(1.5D, back[0], 1.0E-9D);
			assertEquals(-0.7D, back[1], 1.0E-9D);
		}
	}

	@Test public void walkingThroughTheMiddleCountsFromEitherSide(){
		assertTrue(crossed(at(-0.2, 0, 0), at(0.1, 0, 0)));
		assertTrue(crossed(at(0.2, 0.5, 0), at(-0.1, 0.5, 0)));
		assertTrue("a jump", crossed(at(-0.2, 0, 1.2), at(0.2, 0, 1.2)));
		assertTrue("landing exactly on the plane", crossed(at(-0.2, 0, 0), at(0.0, 0, 0)));
	}

	@Test public void goingAroundOverOrAlongDoesNotCount(){
		assertFalse("beside", crossed(at(-0.2, 0.8, 0), at(0.2, 0.8, 0)));
		assertFalse("above", crossed(at(-0.2, 0, 2.0), at(0.2, 0, 2.0)));
		assertFalse("below", crossed(at(-0.2, 0, -1.5), at(0.2, 0, -1.5)));
		assertFalse("along the same side", crossed(at(-0.5, -0.3, 0), at(-0.1, 0.3, 0)));
		assertFalse("starting on the plane", crossed(at(0.0, 0, 0), at(0.3, 0, 0)));
		assertFalse("a teleport", crossed(at(-9, 0, 0), at(9, 0, 0)));
	}

	@Test public void othersMustSneakUnlessTheConfigSaysOtherwise(){
		assertEquals(Others.SNEAK, Others.parse(null));
		assertEquals(Others.SNEAK, Others.parse("whatever"));
		assertEquals(Others.TEAM, Others.parse(" Team "));
		assertEquals(Passage.ALLOWED, PortalRules.passage(Others.NONE, true, false, false));
		assertEquals(Passage.MUST_SNEAK, PortalRules.passage(Others.SNEAK, false, false, true));
		assertEquals(Passage.ALLOWED, PortalRules.passage(Others.SNEAK, false, true, false));
		assertEquals(Passage.ALLOWED, PortalRules.passage(Others.FREE, false, false, false));
		assertEquals(Passage.ALLOWED, PortalRules.passage(Others.TEAM, false, false, true));
		assertEquals(Passage.DENIED, PortalRules.passage(Others.TEAM, false, true, false));
		assertEquals(Passage.DENIED, PortalRules.passage(Others.NONE, false, true, true));
	}
}
