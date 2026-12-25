package am2.client.guardian;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EnderBootsModelTest {
	private static double[] corner(GuardianModel.Box b, int x, int y, int z){
		return GuardianShapes.apply(GuardianShapes.times(GuardianShapes.at(b.x, b.y, b.z), b.turn), x * b.hx, y * b.hy, z * b.hz);
	}

	@Test
	public void theRightBootIsTheLeftOneInAMirror(){
		List<GuardianModel.Box> left = EnderBootsModel.boxes(1), right = EnderBootsModel.boxes(-1);
		assertEquals(left.size(), right.size());
		for (int i = 0; i < left.size(); i++) for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) for (int z = -1; z <= 1; z += 2){
			double[] l = corner(left.get(i), x, y, z), r = corner(right.get(i), -x, y, z);
			assertEquals(-l[0], r[0], 1.0E-9D);
			assertEquals(l[1], r[1], 1.0E-9D);
			assertEquals(l[2], r[2], 1.0E-9D);
		}
	}

	@Test
	public void theyDoNotMeetNorSinkIntoTheGround(){
		// the left leg hangs 1.9 to the side of the middle
		for (GuardianModel.Box b : EnderBootsModel.boxes(1)) for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) for (int z = -1; z <= 1; z += 2){
			double[] c = corner(b, x, y, z);
			assertTrue("under the ground: " + c[1], c[1] > -12.6D);
			assertTrue("over the other boot: " + c[0], c[0] > -2.6D);
		}
	}
}
