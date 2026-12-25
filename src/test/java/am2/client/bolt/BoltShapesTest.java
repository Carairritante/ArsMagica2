package am2.client.bolt;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.*;

public class BoltShapesTest {

	@Test
	public void aCrookedLineKeepsItsEndsAndTheSameSeedGivesTheSameLine() {
		double[] line = BoltShapes.crooked(1, 80, 2, 4, 64, -3, 6, 0.2D, new Random(5));
		assertEquals(65 * 3, line.length);
		assertArrayEquals(new double[]{1, 80, 2}, new double[]{line[0], line[1], line[2]}, 0);
		assertArrayEquals(new double[]{4, 64, -3}, new double[]{line[192], line[193], line[194]}, 0);
		assertArrayEquals(line, BoltShapes.crooked(1, 80, 2, 4, 64, -3, 6, 0.2D, new Random(5)), 0);
	}

	@Test
	public void aLineStaysNearTheWayEvenWhenBothEndsAreTheSame() {
		for (int seed = 0; seed < 200; seed++) {
			double[] line = BoltShapes.crooked(0, 0, 0, 0, 40, 0, 7, 0.19D, new Random(seed));
			for (int i = 0; i < line.length; i += 3) assertTrue(Math.sqrt(line[i] * line[i] + line[i + 2] * line[i + 2]) < 40 * 0.19D * 4);
			for (double v : BoltShapes.crooked(3, 3, 3, 3, 3, 3, 4, 0.2D, new Random(seed))) assertEquals(3, v, 1.0E-6D);
		}
	}

	@Test
	public void branchesStartOnTheTrunkAfterTheLeaderPassedAndAreThinner() {
		List<BoltShapes.Strand> tree = new ArrayList<BoltShapes.Strand>();
		BoltShapes.tree(tree, 0, 100, 0, 5, 60, 5, 7, 0.19D, 13, 2, new Random(9));
		assertTrue(tree.size() > 13);
		assertEquals(1.0D, tree.get(0).size, 0);
		for (BoltShapes.Strand strand : tree.subList(1, tree.size())) {
			assertTrue(strand.size < 1.0D);
			assertTrue(strand.from > 0 && strand.from <= strand.to && strand.to <= 1.0D);
			for (double v : strand.points) assertFalse(Double.isNaN(v) || Double.isInfinite(v));
		}
	}

	@Test
	public void theChannelFlashesThreeTimesAndGoesOut() {
		assertEquals(0, BoltShapes.glow(-0.01D), 0);
		assertEquals(0, BoltShapes.glow(BoltShapes.END), 0);
		assertTrue(BoltShapes.glow(BoltShapes.LEADER) > BoltShapes.glow(BoltShapes.LEADER - 0.01D));
		assertTrue(BoltShapes.glow(BoltShapes.SECOND) > BoltShapes.glow(BoltShapes.SECOND - 0.01D));
		assertTrue(BoltShapes.glow(BoltShapes.THIRD) > BoltShapes.glow(BoltShapes.THIRD - 0.01D));
		assertTrue(BoltShapes.branches(BoltShapes.THIRD) < BoltShapes.glow(BoltShapes.THIRD) / 2);
	}
}
