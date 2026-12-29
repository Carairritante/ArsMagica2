package am2.spell.components;

import am2.entities.EntitySpellEffect;
import org.junit.Test;

import static org.junit.Assert.*;

public class TornadoShapeTest {
	@Test
	public void strongerStormsAreTallerAndTakeLongerToForm() {
		for (int t = 1; t < 5; t++) {
			assertTrue(TornadoShape.formationTicks(t + 1) > TornadoShape.formationTicks(t));
			assertTrue(TornadoShape.height(t + 1, Tornado.getTierMinRadius(t + 1)) > TornadoShape.height(t, Tornado.getTierMinRadius(t)));
			assertTrue(TornadoShape.hunger(t + 1) > TornadoShape.hunger(t));
		}
		assertEquals(375, TornadoShape.height(5, Tornado.getTierMinRadius(5)), 0.5);
		assertEquals("the one in Orathion's arena keeps its size", 75, TornadoShape.height(5, 15), 0.5);
	}

	@Test
	public void windOnlyReachesFullStrengthAtTheTouchdown() {
		assertEquals(0, TornadoShape.wind(0), 0);
		assertEquals(0, TornadoShape.wind(TornadoShape.CLOUDS), 0);
		assertTrue(TornadoShape.wind(0.99) < 0.5);
		assertEquals(1, TornadoShape.wind(1), 0);
		assertEquals(1, TornadoShape.formed(5, 0), 0);
		assertEquals(0.5, TornadoShape.formed(40, 80), 1e-9);
	}

	@Test
	public void theCraterIsABowl() {
		assertTrue(TornadoShape.craterDepth(5, 0, 40) > TornadoShape.craterDepth(5, 30, 40));
		assertTrue(TornadoShape.craterDepth(5, 0, 40) > TornadoShape.craterDepth(1, 0, 40));
		assertEquals(2, TornadoShape.craterDepth(5, 40, 40));
	}

	@Test
	public void formationAndCollapseAreAddedToTheDuration() {
		EntitySpellEffect fx = new EntitySpellEffect(null);
		fx.setTornado(null, null, 0, 64, 0, 32, 260, 7, 0, 0, 8.5f, 0, 1, Tornado.ELEMENT_AIR, 5);
		assertEquals(260 + TornadoShape.formationTicks(5) + TornadoShape.COLLAPSE, fx.getTicksToExist());
	}
}
