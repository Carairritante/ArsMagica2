package am2.spell.slash;

import org.junit.Test;

import static org.junit.Assert.*;

public class SlashRulesTest {
	private static final double TAN = SlashRules.tanHalf(70.0D), ASPECT = 16.0D / 9.0D;

	@Test public void theCentreOfTheScreenIsWhereThePlayerFaces(){
		double[] f = SlashRules.forward(30.0F, -10.0F), r = SlashRules.right(30.0F), u = SlashRules.up(r, f);
		double[] ray = SlashRules.ray(f, r, u, TAN, ASPECT, 0.5D, 0.5D);
		for (int i = 0; i < 3; i++) assertEquals(f[i], ray[i], 1.0E-9D);
	}

	@Test public void theCameraAxesAreAtRightAngles(){
		double[] f = SlashRules.forward(70.0F, 25.0F), r = SlashRules.right(70.0F), u = SlashRules.up(r, f);
		assertEquals(0.0D, f[0] * r[0] + f[1] * r[1] + f[2] * r[2], 1.0E-9D);
		assertEquals(0.0D, f[0] * u[0] + f[1] * u[1] + f[2] * u[2], 1.0E-9D);
		assertTrue(u[1] > 0.5D);
	}

	@Test public void upIsUpAndTheRightSideIsTheRight(){
		double[] f = SlashRules.forward(0.0F, 0.0F), r = SlashRules.right(0.0F), u = SlashRules.up(r, f);
		assertEquals(1.0D, f[2], 1.0E-9D);
		assertEquals(-1.0D, r[0], 1.0E-9D);
		assertEquals(1.0D, u[1], 1.0E-9D);
		double[] right = SlashRules.ray(f, r, u, TAN, ASPECT, 1.0D, 0.5D);
		assertTrue(right[0] < -0.5D);
		double[] top = SlashRules.ray(f, r, u, TAN, ASPECT, 0.5D, 0.0D);
		assertTrue(top[1] > 0.3D);
	}

	@Test public void whatIsOnTheRayOfAPointProjectsBackToIt(){
		double[] f = SlashRules.forward(-40.0F, 12.0F), r = SlashRules.right(-40.0F), u = SlashRules.up(r, f);
		double[] ray = SlashRules.ray(f, r, u, TAN, ASPECT, 0.25D, 0.7D);
		double[] seen = SlashRules.project(f, r, u, TAN, ray[0] * 9.0D, ray[1] * 9.0D, ray[2] * 9.0D, 0.5D);
		double[] want = SlashRules.screen(ASPECT, 0.25D, 0.7D);
		assertEquals(want[0], seen[0], 1.0E-6D);
		assertEquals(want[1], seen[1], 1.0E-6D);
		assertTrue(seen[3] > 6.0D && seen[3] < 9.01D);
	}

	@Test public void somethingBehindIsNotSeen(){
		double[] f = SlashRules.forward(0.0F, 0.0F), r = SlashRules.right(0.0F), u = SlashRules.up(r, f);
		assertNull(SlashRules.project(f, r, u, TAN, 0, 0, -5.0D, 1.0D));
	}

	@Test public void aStrokeThroughACreatureCutsItAndOneBesideItDoesNot(){
		double[] f = SlashRules.forward(0.0F, 0.0F), r = SlashRules.right(0.0F), u = SlashRules.up(r, f);
		// a creature straight ahead, 6 blocks off, 2 tall
		double[] seen = SlashRules.project(f, r, u, TAN, 0, 1.0D, 6.0D, 1.0D);
		double[] through = {0.2D, 0.8D}, throughV = {0.5D, 0.5D};
		assertTrue(SlashRules.crosses(through, throughV, 2, ASPECT, seen, 1.5D, 14.0D));
		double[] aside = {0.0D, 0.1D}, asideV = {0.9D, 0.9D};
		assertFalse(SlashRules.crosses(aside, asideV, 2, ASPECT, seen, 1.5D, 14.0D));
	}

	@Test public void whatIsOutsideTheDistancesIsNotCut(){
		double[] f = SlashRules.forward(0.0F, 0.0F), r = SlashRules.right(0.0F), u = SlashRules.up(r, f);
		double[] us = {0.2D, 0.8D}, vs = {0.5D, 0.5D};
		assertFalse(SlashRules.crosses(us, vs, 2, ASPECT, SlashRules.project(f, r, u, TAN, 0, 1.0D, 30.0D, 1.0D), 1.5D, 14.0D));
		assertFalse(SlashRules.crosses(us, vs, 2, ASPECT, SlashRules.project(f, r, u, TAN, 0, 1.0D, 1.0D, 1.0D), 1.5D, 14.0D));
		assertTrue(SlashRules.crosses(us, vs, 2, ASPECT, SlashRules.project(f, r, u, TAN, 0, 1.0D, 30.0D, 1.0D), 1.5D, 40.0D));
	}

	@Test public void aSinglePointStillMeasures(){
		assertEquals(0.0D, SlashRules.distance(new double[]{0.5D}, new double[]{0.5D}, 1, ASPECT, 0.0D, 0.0D), 1.0E-9D);
		assertEquals(Double.MAX_VALUE, SlashRules.distance(new double[0], new double[0], 0, ASPECT, 0, 0), 0);
	}

	@Test public void aSelfCastCutsTheWholeWayAndAnAimedOneASlab(){
		double[] whole = SlashRules.window(-1, 3.0D, 14.0D);
		assertEquals(SlashRules.NEAR, whole[0], 0);
		assertEquals(14.0D, whole[1], 0);
		double[] slab = SlashRules.window(10.0D, 3.0D, 14.0D);
		assertEquals(7.0D, slab[0], 1.0E-9D);
		assertEquals(13.0D, slab[1], 1.0E-9D);
		double[] close = SlashRules.window(1.0D, 3.0D, 14.0D);
		assertTrue(close[1] > close[0]);
	}

	@Test public void theGoldenSlashReachesFartherCutsMoreAndDrawsLonger(){
		assertTrue(SlashRules.far(true, 0) > SlashRules.far(false, 0));
		assertTrue(SlashRules.blocks(true, 0) > SlashRules.blocks(false, 0));
		assertTrue(SlashRules.depth(true, 0) > SlashRules.depth(false, 0));
		assertTrue(SlashRules.hardness(true) > SlashRules.hardness(false));
		assertTrue(SlashRules.seconds(true, 0) > SlashRules.seconds(false, 0));
		assertTrue(SlashRules.strokes(false) > SlashRules.strokes(true));
	}

	@Test public void theModifiersHelpButAreCapped(){
		assertTrue(SlashRules.far(false, 2) > SlashRules.far(false, 0));
		assertEquals(SlashRules.far(false, 4), SlashRules.far(false, 50), 0);
		assertEquals(SlashRules.MAX_FAR, SlashRules.far(true, 4), 0);
		assertTrue(SlashRules.seconds(false, 99) <= SlashRules.MAX_SECONDS);
		assertTrue(SlashRules.slab(false, 3) > SlashRules.slab(false, 0));
	}

	@Test public void aLongerLineCostsMoreMana(){
		assertTrue(SlashRules.mana(2.0D, false, 8000) > SlashRules.mana(0.5D, false, 8000));
		assertTrue(SlashRules.mana(1.0D, true, 8000) > SlashRules.mana(1.0D, false, 8000));
		assertEquals(SlashRules.mana(3.0D, false, 8000), SlashRules.mana(30.0D, false, 8000), 1.0E-6F);
		assertEquals(4000.0F, SlashRules.mana(0, true, 8000), 1.0E-3F);
		assertEquals(8000.0F, SlashRules.mana(SlashRules.GOLDEN_STROKE, true, 8000), 1.0E-3F);
		assertEquals(8000.0F, SlashRules.mana(30.0D, true, 8000), 1.0E-3F);
	}

	@Test public void theGoldenSlashTakesAShareOfHealthButAPlayerOnlySoMuch(){
		assertEquals(6.0F, SlashRules.damage(false, 0, 200.0D, false), 1.0E-6F);
		assertEquals(150.0F, SlashRules.damage(true, 0, 200.0D, false), 1.0E-4F);
		assertEquals(100.0F, SlashRules.damage(true, 0, 20.0D, false), 1.0E-4F);
		assertEquals(12.0F, SlashRules.damage(true, 0, 20.0D, true), 1.0E-4F);
		assertEquals(9.0F, SlashRules.damage(false, 3.0F, 20.0D, false), 1.0E-6F);
	}

	@Test public void numbersFromTheNetworkAreClamped(){
		assertEquals(0.5D, SlashRules.unit(Double.NaN), 0);
		assertEquals(0.0D, SlashRules.unit(-4.0D), 0);
		assertEquals(1.0D, SlashRules.unit(9.0D), 0);
	}

	@Test public void aLongStrokeMeasuresItsLength(){
		double[] us = {0.0D, 1.0D}, vs = {0.5D, 0.5D};
		assertEquals(2.0D * ASPECT, SlashRules.length(us, vs, 2, ASPECT), 1.0E-9D);
	}

	@Test
	public void aStraightSlashIsKept(){
		int n = 20;
		double[] us = new double[n], vs = new double[n];
		for (int i = 0; i < n; i++){
			us[i] = 0.3 + 0.2 * i / (n - 1);
			vs[i] = 0.3 + 0.2 * i / (n - 1);
		}
		assertEquals(n, SlashRules.allowed(us, vs, n, 1.78D, false));
	}

	@Test
	public void aStrokeLongerThanTheLimitIsCutShort(){
		int n = 40;
		double[] us = new double[n], vs = new double[n];
		for (int i = 0; i < n; i++){
			us[i] = 0.02 + 0.96 * i / (n - 1);
			vs[i] = 0.5;
		}
		int silver = SlashRules.allowed(us, vs, n, 1.78D, false), golden = SlashRules.allowed(us, vs, n, 1.78D, true);
		assertTrue(silver < n);
		assertTrue(golden > silver);
		double length = SlashRules.length(us, vs, silver, 1.78D);
		assertTrue(length <= SlashRules.SILVER_STROKE + 1.0E-9D);
	}

	@Test
	public void aScribbleEndsWhereItStartsToWindBack(){
		int n = 60;
		double[] us = new double[n], vs = new double[n];
		for (int i = 0; i < n; i++){
			us[i] = 0.4 + (i % 2 == 0 ? 0.0 : 0.08);
			vs[i] = 0.4 + 0.004 * i;
		}
		assertTrue(SlashRules.allowed(us, vs, n, 1.78D, true) < 8);
	}

	@Test
	public void solarAndLunarCountInTheUnitsOfTheirPlainModifier(){
		assertEquals(SlashRules.far(false, 4.0D), SlashRules.far(false, 400.0D), 0);
		assertTrue(SlashRules.far(false, 1.5D) > SlashRules.far(false, 1.0D));
		assertEquals(SlashRules.far(false, 0), SlashRules.far(false, Double.NaN), 0);
		assertTrue(SlashRules.damage(true, 10.0F, 200.0D, false) > SlashRules.damage(true, 0.0F, 200.0D, false) + 10.0F);
	}

	@Test
	public void theDirectionOfAStrokeIsFoundWhereItIsNearest(){
		double[] us = {0.2, 0.8}, vs = {0.5, 0.5};
		double[] along = SlashRules.tangent(us, vs, 2, 1.78D, 0.0D, 0.0D);
		assertEquals(1.0D, along[0], 1.0E-9D);
		assertEquals(0.0D, along[1], 1.0E-9D);
		double[] up = {0.2, 0.2}, down = {0.2, 0.8};
		double[] vertical = SlashRules.tangent(up, down, 2, 1.78D, -1.0D, 0.0D);
		assertEquals(0.0D, vertical[0], 1.0E-9D);
		assertEquals(-1.0D, vertical[1], 1.0E-9D);
	}

	@Test
	public void theCutPlaneHoldsTheViewAndTheStroke(){
		double[] ray = {0, 0, 1}, direction = {1, 0, 0};
		double[] normal = SlashRules.planeNormal(ray, direction);
		assertEquals(0.0D, normal[0] * ray[0] + normal[1] * ray[1] + normal[2] * ray[2], 1.0E-9D);
		assertEquals(0.0D, normal[0] * direction[0] + normal[1] * direction[1] + normal[2] * direction[2], 1.0E-9D);
		assertEquals(1.0D, Math.sqrt(normal[0] * normal[0] + normal[1] * normal[1] + normal[2] * normal[2]), 1.0E-9D);
		double[] same = SlashRules.planeNormal(ray, ray);
		assertEquals(1.0D, Math.sqrt(same[0] * same[0] + same[1] * same[1] + same[2] * same[2]), 1.0E-9D);
	}

	@Test
	public void theGoldenCutLandsLaterAndBleedsLonger(){
		assertTrue(SlashRules.delay(true) > SlashRules.delay(false));
		assertTrue(SlashRules.bleedTicks(true) > SlashRules.bleedTicks(false));
		assertTrue(SlashRules.bleedDamage(true, 0, 400.0D) > SlashRules.bleedDamage(false, 0, 400.0D));
		assertTrue(SlashRules.bleedDamage(false, 10.0F, 20.0D) > SlashRules.bleedDamage(false, 0, 20.0D));
	}

	@Test
	public void theCameraStandsBehindAndAboveOnTheScreenOfTheCaster(){
		double[] f = SlashRules.forward(35.0F, -25.0F), r = SlashRules.right(35.0F), u = SlashRules.up(r, f);
		double[] c = SlashRules.camera(35.0F, -25.0F, SlashRules.CAMERA_BACK, SlashRules.CAMERA_LIFT);
		double[] caster = SlashRules.project(f, r, u, TAN, -c[0], -c[1], -c[2], 1.0D);
		assertEquals(0.0D, caster[0], 1.0E-9D);
		assertTrue(caster[1] < -0.3D && caster[1] > -0.7D);
		assertEquals(SlashRules.CAMERA_BACK, caster[3], 1.0E-9D);
	}

	@Test
	public void nothingBesideOrBehindTheCasterIsCutFromTheFarCamera(){
		double[] f = SlashRules.forward(0.0F, 0.0F), r = SlashRules.right(0.0F), u = SlashRules.up(r, f);
		for (double x = 0.0D; x <= 1.0D; x += 0.1D){
			double[] ray = SlashRules.ray(f, r, u, TAN, ASPECT, x, 1.0D);
			double t = SlashRules.along(SlashRules.NEAR + 16.0D, 16.0D, ray, f);
			assertTrue(t * ray[2] - 16.0D >= SlashRules.NEAR - 1.0E-9D);
			assertEquals(5.0D, SlashRules.along(5.0D, 0.0D, ray, f), 0);
		}
	}

	@Test
	public void aCameraFromTheNetworkStaysWhereItMayBe(){
		assertEquals(16.0D, SlashRules.within(900.0D, 16.0D), 0);
		assertEquals(0.0D, SlashRules.within(-3.0D, 16.0D), 0);
		assertEquals(0.0D, SlashRules.within(Double.NaN, 16.0D), 0);
	}
}
