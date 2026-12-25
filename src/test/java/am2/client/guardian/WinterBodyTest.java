package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.winter.WinterRules;

public class WinterBodyTest {
	@Test
	public void theModelIsWholeAndItsTexturesFit() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/winter.txt"), "UTF-8")));
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		for (String bone : new String[]{"chest", "belly", "cubeA", "cubeB", "cage", "orn", "head", "shL", "shR", "armL", "armR", "foreL", "foreR", "handL", "handR"}) assertTrue(bone, model.bone(bone) >= 0);
		int cores = 0, eyes = 0, plates = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			for (double uv : box.uv) assertTrue(uv >= 0 && uv <= 1);
			if (box.material == GuardianModel.CORE) cores++;
			if (box.material == GuardianModel.EYE) eyes++;
			if (box.plate >= 0) plates |= 1 << box.plate;
		}
		assertTrue(cores >= 1 && eyes >= 2);
		assertEquals("six pieces of shell that melt in their order", 63, plates);
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.STRIKE, BossActions.SMASH, BossActions.LAUNCHING, BossActions.RUNE_CUT, BossActions.CHARGE, BossActions.ROCK_RAIN, BossActions.DOMAIN, BossActions.FISSURE, BossActions.JUDGEMENT, BossActions.THROWING_ROCK, BossActions.STAGGERED, null};
		for (BossActions move : moves){
			float[] before = move == null ? WinterPose.dying(0) : WinterPose.of(move, 0);
			boolean moved = false;
			double end = move == null ? WinterRules.DIE_BURST : WinterRules.length(move, true) + 5;
			for (double t = 0; t <= end; t += 0.05){
				float[] now = move == null ? WinterPose.dying(t) : WinterPose.of(move, t);
				for (int i = 0; i < now.length; i++){
					assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 12);
					moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
				}
				before = now;
			}
			assertTrue(move + " has poses", moved);
		}
	}
}
