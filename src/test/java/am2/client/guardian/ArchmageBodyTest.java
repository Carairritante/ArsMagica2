package am2.client.guardian;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ArchmageBodyTest {
	@Test
	public void everyBoxBelongsToOneOfTheFourPieces() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/assets/arsmagica2/models/guardian/archmage.txt"), "UTF-8")));
		int[] pieces = ArchmageBody.pieces(model), count = new int[4];
		assertEquals(model.boxes.size(), pieces.length);
		for (int i = 0; i < pieces.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			count[pieces[i]]++;
		}
		for (int i = 0; i < 4; i++) assertTrue("piece " + i + " has only " + count[i], count[i] >= 15);
	}
}
