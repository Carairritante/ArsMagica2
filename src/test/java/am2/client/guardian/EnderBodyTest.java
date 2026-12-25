package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.ender.EnderRules;

public class EnderBodyTest {
	@Test
	public void theModelIsWhole() throws Exception{
		GuardianModel model = GuardianModel.read(new BufferedReader(new InputStreamReader(new FileInputStream("src/main/resources/assets/arsmagica2/models/guardian/ender.txt"), "UTF-8")));
		assertTrue(model.bones.size() >= 10 && model.boxes.size() > 100);
		for (int i = 0; i < model.bones.size(); i++) assertTrue("a bone comes after what it hangs from", model.bones.get(i).parent < i);
		int eyes = 0;
		for (GuardianModel.Box box : model.boxes){
			assertTrue(box.bone >= 0 && box.bone < model.bones.size());
			assertTrue(box.hx > 0 && box.hy > 0 && box.hz > 0);
			if (box.material == GuardianModel.EYE) eyes++;
		}
		assertTrue(eyes >= 2);
	}

	@Test
	public void everyMoveHasPoses(){
		for (boolean enraged : new boolean[]{false, true}){
			for (BossActions move : new BossActions[]{BossActions.RISING, BossActions.ENRAGING, BossActions.STAGGERED, BossActions.SPINNING, BossActions.STRIKE, BossActions.LAUNCHING, BossActions.SMASH, BossActions.LONG_CASTING, BossActions.SHIELD_BASH, BossActions.CHARGE, BossActions.CASTING, BossActions.JUDGEMENT, BossActions.RUNE_CUT, BossActions.VOLLEY, BossActions.DOMAIN}) moves(move, enraged, EnderRules.length(move, enraged));
		}
		moves(null, false, EnderRules.DIE_END);
	}

	/** Null: how he dies. Nothing may jump from one twentieth of a tick to the next, but while he is not to be seen. */
	private static void moves(BossActions move, boolean enraged, int length){
		float[] before = null;
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05){
			float[] now = move == null ? EnderPose.dying(t) : EnderPose.of(move, t, enraged);
			assertEquals(EnderPose.SIZE, now.length);
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && !Float.isInfinite(now[i]));
				if (before == null) continue;
				if (move == null || !EnderRules.away(move, t, enraged) && !EnderRules.away(move, t - 0.1, enraged)) assertTrue(move + " " + i + " at " + t + ": " + before[i] + " " + now[i], Math.abs(now[i] - before[i]) < 14);
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}

	@Test
	public void theWingsOpenAndAreTheSameOnBothSides(){
		double shut = EnderWing.flat(0)[EnderWing.TIP][0], open = EnderWing.flat(1)[EnderWing.TIP][0];
		assertTrue(open > shut + 20);
		for (double[] p : EnderWing.flat(0.6)){
			double[] l = EnderWing.placed(p, 1, 10, 20, 3, 0), r = EnderWing.placed(p, -1, 10, 20, 3, 0);
			assertEquals(l[0], -r[0], 1.0E-9);
			assertEquals(l[1], r[1], 1.0E-9);
			assertEquals(l[2], r[2], 1.0E-9);
		}
		double[] straight = EnderWing.placed(new double[]{30, 5}, 1, 0, 0, 0, 0), nearly = EnderWing.placed(new double[]{30, 5}, 1, 0, 0, 0.001, 0);
		for (int i = 0; i < 3; i++) assertEquals(straight[i], nearly[i], 0.02);
	}

	@Test
	public void theSkinIsSewnToItsBones(){
		double[] root = {0, 0}, a = {40, 10}, b = {30, -30};
		for (int i = 0; i < 2; i++){
			assertEquals(a[i], EnderWing.skin(root, a, b, 0, 1)[i], 1.0E-9);
			assertEquals(b[i], EnderWing.skin(root, a, b, 1, 1)[i], 1.0E-9);
			assertEquals(root[i], EnderWing.skin(root, a, b, 0.5, 0)[i], 1.0E-9);
		}
	}
}
