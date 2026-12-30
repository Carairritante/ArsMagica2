package am2.bosses.orathion;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class OrathionGripTest {
	/** A body across the palm, in the space of the hand: two ends and a radius. */
	private static double[][] body(double width) {
		return new double[][]{{-.4, 1.05, .36, 1.2, 1.05, .36, width}};
	}

	private static double[] middle(float[][] bones, int finger) {
		float[] tip = bones[OrathionRig.FINGERS + 3 * finger + 2];
		return OrathionRig.apply(tip, new double[]{0, OrathionRig.L1 + OrathionRig.L2 + 1.9 * OrathionRig.HAND_SCALE, 0});
	}

	@Test
	public void withoutABodyItIsTheLooseHand() {
		float[][] loose = OrathionRig.looseHand(.3, .5f), held = OrathionRig.heldHand(.3, .5f, 1, null);
		for (int i = OrathionRig.HAND; i < loose.length; i++)
			for (int j = 0; loose[i] != null && j < 16; j++) assertEquals(loose[i][j], held[i][j], 1e-6);
	}

	@Test
	public void aWiderBodyKeepsTheFingersMoreOpen() {
		float[][] thin = OrathionRig.heldHand(0, 1, 1, body(.07)), wide = OrathionRig.heldHand(0, 1, 1, body(.26));
		for (int finger = 0; finger < 4; finger++) {
			double[] a = middle(thin, finger), b = middle(wide, finger);
			assertTrue("finger " + finger, Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) > .05);
		}
	}

	@Test
	public void fingersFollowASmallMovementWithoutJumping() {
		double[] last = null;
		for (int i = 0; i <= 40; i++) {
			double[][] held = body(.12);
			held[0][1] += .002 * i;
			held[0][4] += .002 * i;
			double[] at = middle(OrathionRig.heldHand(0, 1, 1, held), 1);
			if (last != null) assertTrue("step " + i, Math.hypot(at[1] - last[1], at[2] - last[2]) < .12);
			last = at;
		}
	}

	@Test
	public void distanceBetweenSegments() {
		double[] h = {0, 1, 0, 1, 1, 0, 0};
		assertEquals(1, OrathionRig.apart(new double[]{0, 0, 0}, new double[]{1, 0, 0}, h), 1e-9);
		assertEquals(Math.sqrt(2), OrathionRig.apart(new double[]{2, 0, 0}, new double[]{3, 0, 0}, h), 1e-9);
		assertEquals(0, OrathionRig.apart(new double[]{.5, 0, 0}, new double[]{.5, 2, 0}, h), 1e-9);
	}
}
