package am2.client.vfx;

import org.junit.Test;

import static org.junit.Assert.*;

public class TornadoFormationTest {
	private final float[] solid = new float[1];

	@Test
	public void theFunnelComesDownFromTheCloud() {
		assertEquals(1, TornadoVFX.tip(0.2), 1e-9);
		assertEquals(0, TornadoVFX.tip(1), 1e-9);
		TornadoVFX.body(0.2, 0.6, 0, 0, solid);
		assertEquals("nothing near the ground yet", 0, solid[0], 0);
		TornadoVFX.body(1.0, 0.6, 0, 0, solid);
		assertTrue("already there under the cloud", solid[0] > 0.9);
	}

	@Test
	public void itSwellsAfterTheTouchdownAndBreaksInTheMiddle() {
		assertTrue(TornadoVFX.body(0.5, 1, 1, 0, solid) > 3 * TornadoVFX.body(0.5, 1, 0, 0, solid));
		assertEquals(1, TornadoVFX.body(0.5, 1, 1, 0, solid), 1e-6);
		TornadoVFX.body(0.42, 1, 1, 0.7, solid);
		assertEquals(0, solid[0], 0);
		TornadoVFX.body(1, 1, 1, 0.7, solid);
		assertTrue(solid[0] > 0.9);
	}

	@Test
	public void theDrawingsRepeatWithoutASeam() {
		int n = TornadoTextures.SIZE;
		for (int which = 0; which < 3; which++) {
			float[] p = TornadoTextures.pixels(which);
			assertEquals(2 * n * n, p.length);
			double seam = 0, inner = 0;
			for (int i = 0; i < p.length; i++) assertTrue(p[i] >= 0 && p[i] <= 1);
			for (int y = 0; y < n; y++) {
				int row = n * n + y * n;
				seam += Math.abs(p[row] - p[row + n - 1]);
				inner += Math.abs(p[row + n / 2] - p[row + n / 2 - 1]);
			}
			assertTrue("seam of " + which, seam < inner * 3 + 1);
		}
	}
}
