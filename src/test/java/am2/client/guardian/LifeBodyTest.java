package am2.client.guardian;

import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.life.LifeRules;

public class LifeBodyTest {
	@Test
	public void theModelIsWholeAndItsTexturesFit() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/life.txt"), "UTF-8")));
		assertTrue(model.bones.size() >= 5 && model.boxes.size() > 40);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			for (double uv : box.uv) assertTrue(uv >= 0 && uv <= 1);
		}
		// every part that its renderer turns by name
		for (String one : new String[]{"seed", "heart", "cage"}) assertTrue(one, model.bone(one) >= 0);
		for (String four : new String[]{"petal", "leaf", "finger", "hold", "nail", "tip"}) for (int i = 0; i < 4; i++) assertTrue(four + i, model.bone(four + i) >= 0);
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.CLONE, BossActions.VOLLEY, BossActions.SMASH, BossActions.SHIELD_BASH, BossActions.LONG_CASTING, BossActions.BEAM, BossActions.JUDGEMENT, BossActions.STAGGERED};
		for (BossActions move : moves) smooth(move, LifeRules.length(move, true));
		smooth(null, LifeRules.DIE_END);
	}

	/** Null: how it dies. */
	private static void smooth(BossActions move, int length){
		float[] before = move == null ? LifePose.dying(0) : LifePose.of(move, 0);
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05){
			float[] now = move == null ? LifePose.dying(t) : LifePose.of(move, t);
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 14);
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}
}
