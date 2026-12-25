package am2.client.guardian;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import am2.bosses.BossActions;
import am2.bosses.water.WaterRules;

public class WaterBodyTest {
	private static final BossActions[] MOVES = {BossActions.RISING, BossActions.ENRAGING, BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.VEIL, BossActions.SPINNING, BossActions.CLONE, BossActions.CASTING, BossActions.FISSURE, BossActions.DOMAIN, BossActions.BEAM, BossActions.STAGGERED};

	@Test
	public void everyPoseIsReadAndNoneJumps(){
		for (BossActions move : MOVES) smooth(move, WaterRules.length(move, true));
		smooth(null, WaterRules.DIE_END);
	}

	/** Null: how it dies. */
	private static void smooth(BossActions move, int length){
		float[] before = move == null ? WaterPose.dying(0) : WaterPose.of(move, 0);
		boolean moved = false;
		for (double t = 0; t <= length + 5; t += 0.05){
			float[] now = move == null ? WaterPose.dying(t) : WaterPose.of(move, t);
			// while it is a puddle none of this is seen
			boolean seen = now[WaterPose.MELT] < 0.97F && before[WaterPose.MELT] < 0.97F;
			for (int i = 0; i < now.length; i++){
				assertTrue(move + " " + i + " at " + t, !Float.isNaN(now[i]) && (!seen || Math.abs(now[i] - before[i]) < (i == WaterPose.LEAN || i == WaterPose.HEAD ? 6 : 0.6F)));
				moved |= Math.abs(now[i] - before[i]) > 1.0E-3;
			}
			before = now;
		}
		assertTrue(move + " has poses", moved);
	}

	@Test
	public void itLooksWhereItDidOnceItHasSpun(){
		for (BossActions move : new BossActions[]{BossActions.SPINNING, BossActions.CASTING}){
			assertEquals(0, WaterPose.turn(move, 0), 1.0E-6D);
			assertEquals(0, WaterPose.turn(move, WaterRules.length(move, false)) % 360, 1.0E-6D);
			for (double t = 0, last = 0; t < 120; t++){
				assertTrue(WaterPose.turn(move, t) >= last - 1.0E-6D);
				last = WaterPose.turn(move, t);
			}
		}
	}
}
