package am2.armor.ender;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EnderBootsRulesTest {
	@Test
	public void aLowFallHurtsNobodyAndAHighOneHasALimit(){
		assertEquals(0.0F, EnderBootsRules.fallDamage(3.9D), 0);
		assertEquals(18.0F, EnderBootsRules.fallDamage(4.0D), 0.001F);
		assertEquals(EnderBootsRules.FALL_MOST, EnderBootsRules.fallDamage(300.0D), 0);
		assertEquals(4.0D, EnderBootsRules.fallReach(4.0D), 1.0E-9D);
		assertEquals(9.0D, EnderBootsRules.fallReach(300.0D), 1.0E-9D);
	}

	@Test
	public void aLandingIsWeakerFurtherAway(){
		assertEquals(1.0D, EnderBootsRules.fallShare(0, 6), 0);
		assertEquals(0.75D, EnderBootsRules.fallShare(3, 6), 1.0E-9D);
		assertEquals(0.0D, EnderBootsRules.fallShare(6, 6), 0);
	}

	@Test
	public void theWayIsASegmentAndNotALine(){
		double[] a = {0, 0, 0}, b = {0, 0, 10};
		assertEquals(2.0D, EnderBootsRules.fromWay(new double[]{2, 0, 5}, a, b), 1.0E-9D);
		assertEquals(5.0D, EnderBootsRules.fromWay(new double[]{0, 3, 14}, a, b), 1.0E-9D);
		assertEquals(3.0D, EnderBootsRules.fromWay(new double[]{0, 3, 10}, b, b), 1.0E-9D);
	}

	@Test
	public void theArmourNeverMakesImmune(){
		// of its own priority, so that it is multiplied with the other pieces, which use 1
		assertTrue(EnderBootsRules.PRIORITY != 1);
		assertTrue(EnderBootsRules.ABSORB < 1.0D);
	}
}
