package am2.armor.water;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TideRulesTest {
	@Test
	public void dropsComeBackOneByOneAndNeverTooMany(){
		assertEquals(3, TideRules.orbs(3, 100, 99));
		assertEquals(4, TideRules.orbs(3, 100, 100));
		assertEquals(TideRules.ORBS, TideRules.orbs(TideRules.ORBS, 0, 100));
		assertEquals(TideRules.ORBS, TideRules.orbs(99, 0, 100));
	}

	@Test
	public void aBlowDoesNotDelayTheDropThatIsOnItsWay(){
		assertEquals(100 + TideRules.BACK, TideRules.due(TideRules.ORBS, 0, 100));
		assertEquals(120, TideRules.due(3, 120, 100));
		// a clock of another world
		assertEquals(100 + TideRules.BACK, TideRules.due(3, 999999, 100));
	}

	@Test
	public void feetEndRightOnTheWater(){
		assertEquals(-0.5D, TideRules.fall(4.5D, -2.0D, 4.0D), 1.0E-9D);
		assertEquals(0.0D, TideRules.fall(4.0D, -0.08D, 4.0D), 1.0E-9D);
		assertEquals(0.2D, TideRules.fall(3.8D, -0.08D, 4.0D), 1.0E-9D);
		// still far above it, jumping, or deep in it
		assertEquals(-0.1D, TideRules.fall(4.5D, -0.1D, 4.0D), 1.0E-9D);
		assertEquals(0.42D, TideRules.fall(4.0D, 0.42D, 4.0D), 1.0E-9D);
		assertEquals(-0.1D, TideRules.fall(3.0D, -0.1D, 4.0D), 1.0E-9D);
	}
}
