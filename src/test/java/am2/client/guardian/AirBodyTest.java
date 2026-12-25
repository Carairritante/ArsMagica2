package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.air.AirRules;

public class AirBodyTest {
	@Test
	public void theModelIsWholeAndItsTexturesFit() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/air.txt"), "UTF-8")));
		assertTrue(model.bones.size() >= 5 && model.boxes.size() > 40);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		int eyes = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			for (double uv : box.uv) assertTrue(uv >= 0 && uv <= 1);
			if (box.material == GuardianModel.EYE) eyes++;
		}
		assertEquals(2, eyes);
	}

	@Test
	public void eachPointOfItsConcentrationIsOneFeather(){
		Set<Integer> ranks = new HashSet<Integer>();
		for (int f = 0; f < AirRules.FOCUS; f++) ranks.add(AirBody.rank(f));
		assertEquals(AirRules.FOCUS, ranks.size());
		for (int left = 0; left <= AirRules.FOCUS; left++){
			int shown = 0;
			for (int f = 0; f < AirRules.FOCUS; f++) if (AirBody.has(f, left)) shown++;
			assertEquals(left, shown);
		}
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.LAUNCHING, BossActions.VOLLEY, BossActions.CHARGE, BossActions.SPINNING, BossActions.LEAPING, BossActions.DOMAIN, BossActions.STAGGERED};
		for (BossActions move : moves) smooth(move, AirRules.length(move, true));
		smooth(null, AirRules.DIE_END);
	}

	/** Null: how it dies. */
	private static void smooth(BossActions move, int length){
		float[] before = move == null ? AirPose.dying(0) : AirPose.of(move, 0);
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05){
			float[] now = move == null ? AirPose.dying(t) : AirPose.of(move, t);
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 14);
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}

	@Test
	public void theHurricaneEndsFacingWhereItBegan(){
		float end = AirPose.of(BossActions.SPINNING, AirRules.SPIN_END)[AirPose.SPIN];
		assertEquals(0, end % 360, 0.001F);
	}
}
