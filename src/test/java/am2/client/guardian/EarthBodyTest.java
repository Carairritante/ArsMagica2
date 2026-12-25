package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.earth.EarthRules;

public class EarthBodyTest {
	private static GuardianModel model() throws Exception{
		return GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/earth.txt"), "UTF-8")));
	}

	@Test
	public void theModelIsWholeAndItsTexturesFit() throws Exception{
		GuardianModel model = model();
		assertTrue(model.bones.size() >= 5 && model.boxes.size() > 40);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		int cores = 0, eyes = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			for (double uv : box.uv) assertTrue(uv >= 0 && uv <= 1);
			if (box.material == GuardianModel.CORE) cores++;
			if (box.material == GuardianModel.EYE) eyes++;
		}
		assertTrue(cores >= 1 && eyes >= 2);
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.STRIKE, BossActions.SMASH, BossActions.THROWING_ROCK, BossActions.LEAPING, BossActions.FISSURE, BossActions.ROCK_RAIN, BossActions.JUDGEMENT, BossActions.STAGGERED};
		for (BossActions move : moves){
			float[] before = EarthPose.of(move, 0);
			boolean moved = false;
			for (double t = 0; t <= EarthRules.length(move) + 5; t += 0.05){
				float[] now = EarthPose.of(move, t);
				for (int i = 0; i < now.length; i++){
					assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 12);
					moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
				}
				before = now;
			}
			assertTrue(move + " has poses", moved);
		}
	}

	@Test
	public void turningKeepsTheLengths(){
		double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(3, 4, 5), 1, 33), 0, -71), a = GuardianShapes.apply(m, 0, 0, 0), b = GuardianShapes.apply(m, 1, 2, 2);
		assertEquals(3, a[0], 1.0E-9);
		assertEquals(3, Math.sqrt(Math.pow(b[0] - a[0], 2) + Math.pow(b[1] - a[1], 2) + Math.pow(b[2] - a[2], 2)), 1.0E-9);
	}

	@Test
	public void thingsAppearHoldAndLeave(){
		assertEquals(0, GuardianShapes.hold(0, 0.1, 0.2), 1.0E-9);
		assertEquals(0, GuardianShapes.hold(1, 0.1, 0.2), 1.0E-9);
		assertTrue(GuardianShapes.hold(0.5, 0.1, 0.2) > 0.95);
		assertEquals(1, GuardianShapes.overshoot(1), 1.0E-9);
	}
}
