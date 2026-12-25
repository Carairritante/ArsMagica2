package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.fire.FireRules;

public class FireBodyTest {
	@Test
	public void theBodyIsWholeAndBothSidesMatch() throws Exception{
		GuardianModel model = FireBody.build();
		assertTrue(model.boxes.size() > 80);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		int eyes = 0;
		double side = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			if (box.material == GuardianModel.EYE) eyes++;
			side += box.x * box.hx * box.hy;
		}
		assertEquals(2, eyes);
		assertEquals("as much on the left as on the right", 0, side, 0.01D);
		for (String bone : new String[]{"wingL", "wingR", "gripL", "gripR", "earR", "jaw", "tail" + (FireBody.TAIL - 1)}) assertTrue(model.bone(bone) > 0);
	}

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		BossActions[] moves = {BossActions.RISING, BossActions.ENRAGING, BossActions.VOLLEY, BossActions.STRIKE, BossActions.LONG_CASTING, BossActions.SPINNING, BossActions.CHARGE, BossActions.ROCK_RAIN, BossActions.JUDGEMENT, BossActions.FISSURE, BossActions.LEAPING, BossActions.DOMAIN, BossActions.STAGGERED};
		for (BossActions move : moves) smooth(move, false, FireRules.length(move, 2, false));
		smooth(BossActions.STAGGERED, true, FireRules.OUT_END);
		smooth(null, false, FireRules.DIE_END);
	}

	/** Null: how he dies. */
	private static void smooth(BossActions move, boolean out, int length){
		float[] before = move == null ? FirePose.dying(0) : FirePose.of(move, 0, out);
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05D){
			float[] now = move == null ? FirePose.dying(t) : FirePose.of(move, t, out);
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && Math.abs(now[i] - before[i]) < 14);
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3D;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}
}
