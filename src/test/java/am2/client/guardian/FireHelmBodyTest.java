package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FireHelmBodyTest {
	@Test
	public void theHelmIsWholeAndBothSidesMatch() throws Exception{
		GuardianModel model = FireHelmBody.build();
		int eyes = 0, gems = 0;
		double side = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			if (box.material == GuardianModel.EYE) eyes++;
			if (box.material == GuardianModel.CORE && box.x == 0 && box.y > 7) gems++;
			side += box.x * box.hx * box.hy;
		}
		assertTrue(model.boxes.size() > 50);
		assertEquals(2, eyes);
		assertEquals("one gem that can go dark", 1, gems);
		assertEquals("as much on the left as on the right", 0, side, 0.01D);
	}
}
