package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import am2.armor.earth.EarthArmorRules;

public class EarthArmorModelTest {
	@Test
	public void everyPieceIsWholeAndItsTextureFits(){
		int[] plates = new int[EarthArmorRules.PLATES];
		int right = 0, left = 0, cores = 0;
		for (EarthArmorModel.Piece piece : EarthArmorModel.PIECES){
			assertTrue(piece.box.hx > 0 && piece.box.hy > 0 && piece.box.hz > 0);
			for (int i = 0; i < 24; i++) assertTrue(piece.box.uv[i] >= 0 && piece.box.uv[i] <= 1 && (i % 4 < 2 || piece.box.uv[i] > piece.box.uv[i - 2]));
			assertEquals(piece.bone == EarthArmorModel.PLATES, piece.plate >= 0);
			if (piece.plate >= 0) plates[piece.plate]++;
			if (piece.bone == EarthArmorModel.RIGHT) right++;
			if (piece.bone == EarthArmorModel.LEFT) left++;
			if (piece.box.material == GuardianModel.CORE) cores++;
		}
		assertEquals(right, left);
		assertEquals(1, cores);
		for (int n : plates) assertTrue(n > 0);
	}
}
