package am2.client.phase;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PhaseShapesTest {
	/** A wall one block thick at z = 0, on a floor below y = 0, with some of its blocks open. */
	private static PhaseShapes.Cells wall(final int[]... open){
		final Set<String> holes = new HashSet<String>();
		for (int[] at : open) holes.add(at[0] + "," + at[1] + "," + at[2]);
		return new PhaseShapes.Cells(){
			public boolean open(int x, int y, int z){
				return holes.contains(x + "," + y + "," + z);
			}

			public boolean solid(int x, int y, int z){
				return y < 0 || z == 0;
			}
		};
	}

	private static double length(List<PhaseShapes.Edge> edges){
		double sum = 0;
		for (PhaseShapes.Edge e : edges) sum += Math.abs(e.bx - e.ax) + Math.abs(e.by - e.ay) + Math.abs(e.bz - e.az);
		return sum;
	}

	@Test
	public void oneHoleHasAFrameOnBothFacesOfTheWall(){
		PhaseShapes.Cells cells = wall(new int[]{0, 3, 0});
		assertEquals(4, PhaseShapes.walls(0, 3, 0, cells).size());
		List<PhaseShapes.Edge> edges = PhaseShapes.outline(0, 3, 0, cells);
		assertEquals(8, edges.size());
		int front = 0;
		for (PhaseShapes.Edge e : edges){
			assertEquals(1, Math.abs(e.bx - e.ax) + Math.abs(e.by - e.ay) + Math.abs(e.bz - e.az));
			assertEquals("on the face it looks out of", e.outZ > 0 ? 1 : 0, e.az);
			assertEquals(e.az, e.bz);
			assertTrue(e.ax >= 0 && e.bx <= 1 && e.ay >= 3 && e.by <= 4);
			if (e.outZ < 0) front++;
		}
		assertEquals(4, front);
	}

	@Test
	public void holesSideBySideShareOneFrame(){
		PhaseShapes.Cells cells = wall(new int[]{0, 0, 0}, new int[]{1, 0, 0}, new int[]{0, 1, 0}, new int[]{1, 1, 0});
		double sum = 0;
		for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) sum += length(PhaseShapes.outline(x, y, 0, cells));
		assertEquals("two by two, on both faces, the ground included", 16.0D, sum, 0);
	}

	@Test
	public void deepInsideThereIsNoOutline(){
		PhaseShapes.Cells rock = new PhaseShapes.Cells(){
			public boolean open(int x, int y, int z){
				return x == 0 && y == 0 && z == 0;
			}

			public boolean solid(int x, int y, int z){
				return true;
			}
		};
		assertEquals(6, PhaseShapes.walls(0, 0, 0, rock).size());
		assertTrue(PhaseShapes.outline(0, 0, 0, rock).isEmpty());
	}

	@Test
	public void theCurvesStartAndEndWhereTheyShould(){
		assertEquals(0, PhaseShapes.overshoot(0), 1.0E-9D);
		assertEquals(1, PhaseShapes.overshoot(1), 1.0E-9D);
		double most = 0;
		for (double t = 0; t <= 1; t += 0.01D) most = Math.max(most, PhaseShapes.overshoot(t));
		assertTrue(most > 1.05D && most < 1.2D);
		assertEquals(0, PhaseShapes.bump(0), 0);
		assertEquals(1, PhaseShapes.bump(0.5D), 1.0E-9D);
		assertEquals(0, PhaseShapes.bump(1), 0);
		assertEquals(0, PhaseShapes.clamp(Double.NaN), 0);
	}

	@Test
	public void blocksThatStepAsideLeaveRoomForABody(){
		for (double side = 0; side <= 2.3D; side += 0.1D){
			assertTrue(PhaseShapes.aside(side, 1) - 0.3D * Math.sqrt(3) / 2 > 0.9D);
			assertEquals(-PhaseShapes.aside(side, 1), PhaseShapes.aside(-side, -1), 1.0E-9D);
		}
	}
}
