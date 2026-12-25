package am2.client.guardian;

import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.nature.NatureRules;

public class NatureBodyTest {
	@Test
	public void theModelIsWholeAndItsTexturesFit() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/nature.txt"), "UTF-8")));
		assertTrue(model.bones.size() >= 5 && model.boxes.size() > 40);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		int eyes = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			for (double uv : box.uv) assertTrue(uv >= 0 && uv <= 1);
			if (box.material == GuardianModel.EYE) eyes++;
		}
		assertTrue(eyes >= 2);
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.STRIKE, BossActions.THROWING_SICKLE, BossActions.SPINNING, BossActions.SHIELD_BASH, BossActions.FISSURE, BossActions.VEIL, BossActions.DOMAIN, BossActions.JUDGEMENT, BossActions.ROCK_RAIN, BossActions.RUNE_CUT, BossActions.STAGGERED};
		for (BossActions move : moves) smooth(move, NatureRules.length(move, true));
		smooth(null, NatureRules.DIE_END);
	}

	/** Null: how he dies. */
	private static void smooth(BossActions move, int length){
		float[] before = move == null ? NaturePose.dying(0) : NaturePose.of(move, 0);
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05){
			float[] now = move == null ? NaturePose.dying(t) : NaturePose.of(move, t);
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 14);
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}
}
