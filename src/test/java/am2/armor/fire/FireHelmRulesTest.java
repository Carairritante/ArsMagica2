package am2.armor.fire;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FireHelmRulesTest {
	@Test
	public void theFurnaceCoolsAtRestAndFasterInWater(){
		assertEquals(50, FireHelmRules.cool(50, FireHelmRules.RED, 0, false), 1.0E-9D);
		double rest = FireHelmRules.cool(50, FireHelmRules.RED, FireHelmRules.REST + 1, false);
		assertTrue(rest < 50 && FireHelmRules.cool(50, FireHelmRules.RED, 0, true) < rest);
		assertTrue("blue does not last for ever", FireHelmRules.cool(100, FireHelmRules.BLUE, 0, false) < 100);
		assertEquals(100, FireHelmRules.cool(100, FireHelmRules.STAR, 999, true), 0);
		assertEquals(0, FireHelmRules.cool(0.01D, FireHelmRules.RED, 999, true), 0);
	}

	@Test
	public void blueComesFromAFullFurnaceAndStaysForAWhile(){
		assertEquals(FireHelmRules.RED, FireHelmRules.hue(99, FireHelmRules.RED, 0));
		assertEquals(FireHelmRules.BLUE, FireHelmRules.hue(100, FireHelmRules.RED, 0));
		assertEquals(FireHelmRules.BLUE, FireHelmRules.hue(41, FireHelmRules.BLUE, 0));
		assertEquals(FireHelmRules.RED, FireHelmRules.hue(40, FireHelmRules.BLUE, 0));
		assertEquals(FireHelmRules.STAR, FireHelmRules.hue(0, FireHelmRules.RED, 1));
		assertEquals("a star goes on in blue", FireHelmRules.BLUE, FireHelmRules.hue(100, FireHelmRules.STAR, 0));
	}

	@Test
	public void heatMakesStrongerAndNobodyImmune(){
		assertEquals(1, FireHelmRules.power(0, FireHelmRules.RED, true), 0);
		assertTrue(FireHelmRules.power(100, FireHelmRules.RED, true) > FireHelmRules.power(100, FireHelmRules.RED, false));
		assertTrue(FireHelmRules.power(60, FireHelmRules.BLUE, false) > FireHelmRules.power(60, FireHelmRules.RED, false));
		for (int hue = FireHelmRules.RED; hue <= FireHelmRules.STAR; hue++) for (int heat = 0; heat <= 100; heat += 10){
			float guard = FireHelmRules.guard(heat, hue);
			assertTrue(guard > 0.3F && guard <= 1);
		}
	}

	@Test
	public void theBreathReachesWhatIsAheadOnly(){
		double[] mouth = {0, 0, 0}, dir = {0, 0, 1};
		double length = FireHelmRules.breathLength(FireHelmRules.RED);
		assertTrue(FireHelmRules.breathed(0, 0, 8, mouth, dir, length, 0.3D));
		assertTrue(FireHelmRules.breathed(2, 0, 8, mouth, dir, length, 0.3D));
		assertFalse(FireHelmRules.breathed(5, 0, 8, mouth, dir, length, 0.3D));
		assertFalse(FireHelmRules.breathed(0, 0, -4, mouth, dir, length, 0.3D));
		assertFalse(FireHelmRules.breathed(0, 0, length + 1, mouth, dir, length, 0.3D));
	}

	@Test
	public void theBlastFadesAndTheRebornHasHealth(){
		assertTrue(FireHelmRules.blast(0) > FireHelmRules.blast(8) && FireHelmRules.blast(8) > 0);
		assertEquals(0, FireHelmRules.blast(FireHelmRules.BLAST_REACH + 0.1D), 0);
		assertEquals(10, FireHelmRules.reborn(20), 0);
		assertEquals(50, FireHelmRules.reborn(100), 0);
		assertEquals("never more than there is", 6, FireHelmRules.reborn(6), 0);
	}
}
