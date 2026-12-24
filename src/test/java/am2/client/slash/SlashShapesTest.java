package am2.client.slash;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class SlashShapesTest {
	private static final double[] SQUARE = {0, 0, 4, 0, 4, 4, 0, 4};

	private static double area(double[] polygon){
		double sum = 0;
		int n = polygon.length / 2;
		for (int i = 0; i < n; i++){
			int k = (i + 1) % n;
			sum += polygon[i * 2] * polygon[k * 2 + 1] - polygon[k * 2] * polygon[i * 2 + 1];
		}
		return Math.abs(sum) / 2;
	}

	@Test
	public void theScreenOpensHoldsAndClosesAgain(){
		assertEquals(0, SlashShapes.split(0), 0);
		assertEquals(1, SlashShapes.split(SlashShapes.SPLIT_OPEN), 1.0E-9);
		assertEquals(1, SlashShapes.split(0.2), 0);
		assertEquals(0, SlashShapes.split(SlashShapes.SPLIT_END), 0);
		double before = 1;
		for (double age = SlashShapes.SPLIT_HOLD; age <= SlashShapes.SPLIT_END; age += 0.01){
			double now = SlashShapes.split(age);
			assertTrue(now <= before + 1.0E-9 && now >= 0);
			before = now;
		}
	}

	@Test
	public void theTwoHalvesOfAPictureCoverAllOfIt(){
		double nx = -0.6, ny = 0.8;
		double[] one = SlashShapes.half(SQUARE, 1, 2, nx, ny), other = SlashShapes.half(SQUARE, 1, 2, -nx, -ny);
		assertTrue(area(one) > 0 && area(other) > 0);
		assertEquals(16, area(one) + area(other), 1.0E-9);
	}

	@Test
	public void aLineOutsideThePictureLeavesAllOrNothing(){
		assertArrayEquals(SQUARE, SlashShapes.half(SQUARE, 0, -1, 0, 1), 0);
		assertEquals(0, SlashShapes.half(SQUARE, 0, -1, 0, -1).length);
	}

	@Test
	public void depthsNeverJumpNorGoFurther(){
		double[] depths = {30, 30, 5, 30, 30, 12}, out = SlashShapes.envelope(depths, 2);
		assertArrayEquals(new double[]{9, 7, 5, 7, 9, 11}, out, 1.0E-9);
		assertEquals(30, depths[0], 0);
	}

	@Test
	public void theCutFaceOfABlockLiesInThePlaneAndInTheBlock(){
		double[][] normals = {{0, 1, 0}, {1, 0, 0}, SlashShapes.unit(new double[]{1, 1, 1}), SlashShapes.unit(new double[]{0.3, 0.9, -0.2})};
		int[] corners = {4, 4, 6, 4};
		for (int i = 0; i < normals.length; i++){
			List<double[]> face = SlashShapes.section(normals[i]);
			assertEquals(corners[i], face.size());
			for (double[] p : face){
				assertEquals(0, SlashShapes.dot(p, normals[i]), 1.0E-9);
				for (double c : p) assertTrue(Math.abs(c) <= 0.5 + 1.0E-9);
			}
		}
	}

	@Test
	public void theUpperHalfSlidesDownhill(){
		double[] normal = SlashShapes.unit(new double[]{-1, 1, 0});
		assertTrue(SlashShapes.slide(normal, SlashShapes.unit(new double[]{1, 1, 0}))[1] < 0);
		assertTrue(SlashShapes.slide(normal, SlashShapes.unit(new double[]{-1, -1, 0}))[1] < 0);
		assertNull(SlashShapes.slide(new double[]{1, 0, 0}, new double[]{0, 1, 0}));
	}
}
