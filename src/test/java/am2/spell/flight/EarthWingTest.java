package am2.spell.flight;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** The earth wing against Prototipos/AsasArcanas/blocos.py. */
public class EarthWingTest {
	private static final double T = Math.PI * 2 / EarthWing.PERIOD;
	private static final ArcaneWingPose.State STILL = ArcaneWingPose.State.NEUTRAL;

	private static List<EarthWing.Block> hover(){
		return EarthWing.pose(0.8 * T, 0, 0, STILL);
	}

	private static void near(String what, double[] expected, double[] actual){
		for (int i = 0; i < expected.length; i++) assertEquals(what + " " + i, expected[i], actual[i], 2e-4);
	}

	private static double[] flat(double[][] e){
		return new double[]{e[0][0], e[0][1], e[0][2], e[1][0], e[1][1], e[1][2], e[2][0], e[2][1], e[2][2]};
	}

	private static void block(int index, EarthWing.Block b, double[] c, double[] m, double[] e){
		near("centre " + index, c, b.c);
		if (m != null) near("size " + index, m, b.m);
		near("axes " + index, e, flat(b.e));
	}

	@Test public void thePoseMatchesThePrototype(){
		List<EarthWing.Block> w = hover();
		assertEquals(52, w.size());
		assertEquals(101, w.get(0).k);
		assertEquals(-1, w.get(0).side);
		assertEquals(EarthWing.ARC, w.get(0).layer);
		assertEquals(26, w.get(51).k);
		assertEquals(0.744, w.get(51).order, 1e-4);
		block(0, w.get(0), new double[]{-2.81178, 23.08917, 4.63135}, new double[]{2.47985, 1.9, 1.5},
				new double[]{-0.55964, 0.80356, 0.20273, 0.8206, 0.57151, 0.0, 0.11586, -0.16636, 0.97923});
		block(7, w.get(7), new double[]{-11.3828, 24.8734, 4.12376}, new double[]{1.5792, 5.5566, 0.75},
				new double[]{-0.9209, 0.37113, 0.11915, -0.3738, -0.92751, 0.0, -0.11051, 0.04454, -0.99288});
		block(14, w.get(14), new double[]{-31.0089, 30.09398, 8.19761}, new double[]{1.06596, 6.9972, 0.75},
				new double[]{-0.06363, 0.99043, 0.12248, -0.96896, -0.09069, 0.22997, -0.23887, 0.10404, -0.96546});
		block(20, w.get(20), new double[]{-12.1977, 25.99585, 7.80758}, new double[]{1.81608, 5.3508, 0.85},
				new double[]{-0.94446, 0.30495, 0.12248, -0.2719, -0.93444, 0.22997, -0.18458, -0.18389, -0.96546});
		block(51, w.get(51), new double[]{23.43688, 31.34547, 8.42767}, new double[]{1.34232, 2.14032, 0.95},
				new double[]{0.2354, 0.96415, 0.12248, 0.9383, -0.2583, 0.22997, 0.25336, 0.06079, -0.96546});
		List<EarthWing.Block> fast = EarthWing.pose(1.3 * T, 0.7, 0.25, STILL);
		block(3, fast.get(3), new double[]{-10.27722, 26.45795, 8.42462}, null,
				new double[]{-0.9136, 0.18903, 0.36, 0.20262, 0.97926, 0.0, 0.35254, -0.07294, 0.93295});
		block(30, fast.get(30), new double[]{13.39143, 26.77126, 9.40783}, null,
				new double[]{0.9393, 0.04665, 0.33991, -0.04961, 0.99877, 0.0, -0.3395, -0.01686, 0.94046});
	}

	@Test public void assemblingMatchesThePrototype(){
		List<EarthWing.Block> w = hover();
		assertNull("still in the ground", EarthWing.assembling(w.get(8), 0.3, EarthWing.groundOrigin(w.get(8)), true));
		Object[][] cases = {
				{0.1, 26, new double[]{9.4747, 1.93283, -1.72914}, 2.79034,
						new double[]{-0.99954, 0.0, 0.03047, 0.0, 1.0, 0.0, -0.03047, 0.0, -0.99954}},
				{0.2, 0, new double[]{-34.01002, 6.16291, -5.75796}, 2.93643,
						new double[]{0.01568, 0.00638, -0.99986, -0.00851, 0.99994, 0.00625, 0.99984, 0.00841, 0.01574}},
				{0.62, 8, new double[]{-24.12432, 19.448, 8.65082}, 2.96972,
						new double[]{0.42736, 0.59499, 0.6807, -0.72015, 0.67922, -0.14158, -0.54658, -0.4297, 0.71875}},
				{0.62, 40, new double[]{32.73668, 5.26224, 12.18393}, 3.08239,
						new double[]{-0.35564, 0.002, 0.93462, -0.01437, 0.99987, -0.00761, -0.93451, -0.01614, -0.35557}},
		};
		for (Object[] c : cases){
			EarthWing.Block b = w.get((Integer)c[1]);
			EarthWing.Block placed = EarthWing.assembling(b, (Double)c[0], EarthWing.groundOrigin(b), true);
			double size = (Double)c[3];
			block((Integer)c[1], placed, (double[])c[2], new double[]{size, size, size}, (double[])c[4]);
		}
		for (EarthWing.Block b : w){
			near("assembled", b.c, EarthWing.assembling(b, 1.0, EarthWing.groundOrigin(b), true).c);
			near("assembled in the air", b.c, EarthWing.assembling(b, 1.0, EarthWing.airOrigin(b), false).c);
		}
	}

	@Test public void fallingMatchesThePrototype(){
		List<EarthWing.Block> w = hover();
		block(2, EarthWing.falling(w.get(2), 0.55, 0), new double[]{-9.86931, 6.48583, 5.08255},
				new double[]{2.22856, 1.63333, 1.31667},
				new double[]{-0.28322, -0.48427, -0.82781, -0.86298, -0.24786, 0.44026, 0.41839, -0.83907, 0.34772});
		block(36, EarthWing.falling(w.get(36), 0.55, 0), new double[]{24.7396, 1.59653, 10.23535},
				new double[]{1.35924, 8.694, 0.75},
				new double[]{-0.24528, 0.17824, 0.95293, -0.4818, 0.83056, -0.27937, -0.84125, -0.52764, -0.11784});
		block(26, EarthWing.falling(w.get(26), 0.9, 0), new double[]{7.29959, 1.7, 9.30114},
				new double[]{1.122, 0.85965, 0.67867},
				new double[]{-0.84801, -0.51566, -0.12236, 0.45802, -0.82924, 0.32028, -0.26662, 0.21556, 0.93939});
		assertNull("gone", EarthWing.falling(w.get(30), 0.97, 0));
		assertTrue("in the air nothing stops the stones", EarthWing.falling(w.get(26), 0.9, EarthWing.NO_FLOOR).c[1] < 1.0);
	}

	@Test public void theFlightStatesMoveTheWing(){
		double[] still = EarthWing.tip(hover(), 1);
		ArcaneWingPose.State dive = new ArcaneWingPose.State();
		dive.dive = 1;
		assertTrue("diving sweeps back", EarthWing.tip(EarthWing.pose(0.8 * T, 0, 0, dive), 1)[2] > still[2] + 4);
		ArcaneWingPose.State brake = new ArcaneWingPose.State();
		brake.brake = 1;
		assertTrue("braking throws forward", EarthWing.tip(EarthWing.pose(0.8 * T, 0, 0, brake), 1)[2] < still[2] - 4);
		ArcaneWingPose.State right = new ArcaneWingPose.State();
		right.turn = 1;
		List<EarthWing.Block> turning = EarthWing.pose(0.8 * T, 0, 0, right);
		assertTrue("the inner wing dips", EarthWing.tip(turning, 1)[1] < still[1] - 2);
		assertTrue("the outer wing rises", EarthWing.tip(turning, -1)[1] > EarthWing.tip(hover(), -1)[1] + 2);
	}

	@Test public void facesKeepTheTextureDensity(){
		for (EarthWing.Block b : hover())
			for (int n = 0; n < 3; n++){
				double[] uv = EarthWing.crop(b, n, false);
				assertTrue(uv[0] >= 0 && uv[1] >= 0 && uv[2] <= 16.0001 && uv[3] <= 16.0001);
				assertEquals(0, EarthWing.crop(b, n, true)[1], 0);
				double[][] f = EarthWing.face(b, n, 1);
				double width = Math.sqrt(Math.pow(f[1][0] - f[0][0], 2) + Math.pow(f[1][1] - f[0][1], 2) + Math.pow(f[1][2] - f[0][2], 2));
				assertEquals("one texture pixel per model pixel", Math.min(16.0, width), uv[2] - uv[0], 1e-3);
			}
	}

	@Test public void chipsAndMagic(){
		List<EarthWing.Block> w = hover();
		assertFalse(EarthWing.dust(0.8, w, 0, EarthWing.NO_FLOOR).isEmpty());
		double[] right = {1, 0, 0}, up = {0, 1, 0};
		List<ArcaneWingMagic.Quad> full = EarthWing.magic(w, 0.8 * T, right, up, 1, 0, 0, 1);
		boolean runes = false, threads = false;
		for (ArcaneWingMagic.Quad q : full){
			runes |= q.texture.startsWith("runa");
			threads |= q.texture.equals("fio");
			assertFalse(q.blend);
		}
		assertTrue(runes && threads);
		for (ArcaneWingMagic.Quad q : EarthWing.magic(w, 0.8 * T, right, up, 0.5, 0, 0, 1))
			assertFalse("no vein before the stones arrive", q.texture.equals("fio"));
		assertTrue(EarthWing.magic(w, 0.8 * T, right, up, 1, 0, 1, 1).isEmpty());
	}
}
