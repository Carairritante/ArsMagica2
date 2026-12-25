package am2.armor.earth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EarthArmorRulesTest {
	@Test
	public void aPlateStopsAStrongBlowAndNotAWeakOne(){
		assertEquals(8.0F, EarthArmorRules.taken(20, 1, false), 1.0E-4F);
		assertEquals(20.0F, EarthArmorRules.taken(20, 0, false), 1.0E-4F);
		assertEquals(4.0F, EarthArmorRules.taken(20, 4, true), 1.0E-4F);
		assertFalse(EarthArmorRules.breaks(1, 4));
		assertEquals(1.0F, EarthArmorRules.taken(1, 4, false), 1.0E-4F);
	}

	@Test
	public void theThirdBlowInARowIsTheGreatOne(){
		assertEquals(1, EarthArmorRules.blow(0, 5));
		assertEquals(2, EarthArmorRules.blow(1, 10));
		assertEquals(3, EarthArmorRules.blow(2, EarthArmorRules.COMBO));
		assertEquals(1, EarthArmorRules.blow(3, 10));
		assertEquals("too late", 1, EarthArmorRules.blow(2, EarthArmorRules.COMBO + 1));
		assertEquals("another world's clock", 1, EarthArmorRules.blow(2, -7));
		assertTrue(EarthArmorRules.punch(3, false) > EarthArmorRules.punch(2, true));
	}

	@Test
	public void theDiveNeedsAllThreeAndGrowsWithTheFall(){
		assertTrue(EarthArmorRules.dives(true, 60, 5));
		assertFalse(EarthArmorRules.dives(false, 60, 5));
		assertFalse(EarthArmorRules.dives(true, 20, 5));
		assertFalse(EarthArmorRules.dives(true, 60, 2));
		assertTrue(EarthArmorRules.dive(20, false) > EarthArmorRules.dive(5, false));
		assertEquals(60.0F, EarthArmorRules.dive(500, false), 1.0E-4F);
		assertEquals(9.0D, EarthArmorRules.diveRadius(500), 1.0E-9D);
	}

	@Test
	public void aWaveFadesToHalfAndEnds(){
		assertEquals(1.0F, EarthArmorRules.felt(0, 6), 1.0E-4F);
		assertEquals(0.5F, EarthArmorRules.felt(6, 6), 1.0E-4F);
		assertEquals(0.0F, EarthArmorRules.felt(6.01D, 6), 0);
	}

	@Test
	public void itNeverBreaksAndOneBlowDoesNotWearItOut(){
		assertEquals(3199, EarthArmorRules.worn(3190, 5000, 3200));
		assertEquals(200, EarthArmorRules.worn(0, Integer.MAX_VALUE, 3200));
		assertEquals("one that another mod wore out is not mended by a blow", 3300, EarthArmorRules.worn(3300, 5, 3200));
	}

	@Test
	public void aMomentOfAnotherWorldIsOver(){
		assertEquals(10, EarthArmorRules.left(110, 100, 200));
		assertEquals(0, EarthArmorRules.left(100, 100, 200));
		assertEquals(0, EarthArmorRules.left(900000, 100, 200));
	}
}
