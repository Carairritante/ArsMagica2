package am2.spell.flight;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/** Rowing, the strong stroke of a jump or take-off, and the rebound of a landing. */
public class WingBeatsTest {
	private static Map<String, float[]> arcane(ArcaneWingPose.State st, double phase){
		final Map<String, float[]> out = new HashMap<String, float[]>();
		ArcaneWingPose.poseState(phase, 0, 0, 1, st, new ArcaneWingPose.Sink() {
			@Override
			public void bone(String bone, float dz, float rx, float ry, float rz){
				out.put(bone, new float[]{rx, ry, rz});
			}
		});
		return out;
	}

	private static ArcaneWingPose.State rowing(){
		ArcaneWingPose.State st = new ArcaneWingPose.State();
		st.rowing = 1;
		return st;
	}

	/** The phase where the rise of the hand is greatest (sign 1) or the fall (sign -1). */
	private static double phaseOf(int sign){
		double best = 0, found = 0;
		for (int i = 0; i < 360; i++){
			double p = Math.toRadians(i), v = sign * ArcaneWingPose.rise(p - 0.4);
			if (v > best){ best = v; found = p; }
		}
		return found;
	}

	@Test public void theWingFoldsGoingUpAndReachesOutGoingDown(){
		ArcaneWingPose.State still = new ArcaneWingPose.State(), row = rowing();
		double up = phaseOf(1), down = phaseOf(-1);
		// the right hand ("d"): negative ry sweeps the tip back
		assertTrue("folds back going up", arcane(row, up).get("mao_d")[1] < arcane(still, up).get("mao_d")[1] - 20);
		assertTrue("droops going up", arcane(row, up).get("mao_d")[2] < arcane(still, up).get("mao_d")[2] - 12);
		assertTrue("reaches out going down", arcane(row, down).get("mao_d")[1] > arcane(still, down).get("mao_d")[1] + 5);
		ArcaneWingPose.State resting = rowing();
		final Map<String, float[]> a = new HashMap<String, float[]>(), b = new HashMap<String, float[]>();
		for (int i = 0; i < 2; i++){
			final Map<String, float[]> into = i == 0 ? a : b;
			ArcaneWingPose.poseState(up, 0, 1, 1, i == 0 ? resting : new ArcaneWingPose.State(), new ArcaneWingPose.Sink() {
				@Override
				public void bone(String bone, float dz, float rx, float ry, float rz){
					into.put(bone, new float[]{rx, ry, rz});
				}
			});
		}
		assertArrayEquals("folded on the ground there is no rowing", b.get("mao_d"), a.get("mao_d"), 1e-4F);
	}

	@Test public void aStrokeShootsUpAndSlamsDown(){
		assertEquals(0, WingBeats.stroke(-1), 0);
		assertEquals(34, WingBeats.stroke(0.14), 1e-9);
		assertEquals(-42, WingBeats.stroke(0.32), 1e-9);
		assertEquals(0, WingBeats.stroke(WingBeats.STROKE_SECONDS), 0);
		double last = 0;
		for (double t = 0; t < 0.7; t += 0.005){
			double now = WingBeats.stroke(t);
			assertTrue("no jumps at " + t, Math.abs(now - last) < 8);
			last = now;
		}
		ArcaneWingPose.State st = rowing();
		WingBeats.apply(st, 0.09, -1, 0);
		assertTrue("the hand trails the arm", st.kickArm > st.kickHand && st.kickHand >= 0 && st.gather > 0.9);
		WingBeats.apply(st, -1, -1, 0);
		assertEquals(0, Math.abs(st.kickArm) + Math.abs(st.kickFore) + Math.abs(st.kickHand) + st.gather, 0);
	}

	@Test public void aLandingWobblesAndDiesOut(){
		double early = 0, late = 0, most = 0, least = 0;
		for (double t = 0; t < 1.0; t += 0.01){
			double v = WingBeats.settle(t, 1, 0);
			most = Math.max(most, v);
			least = Math.min(least, v);
			if (t < 0.3) early = Math.max(early, Math.abs(v));
			if (t > 0.6) late = Math.max(late, Math.abs(v));
		}
		assertTrue("up and down", most > 8 && least < -4);
		assertTrue("dies out", late < early / 4);
		assertEquals(0, WingBeats.settle(1.0, 1, 0), 0);
		assertTrue("harder landings shake more", Math.abs(WingBeats.settle(0.1, 1, 0)) > Math.abs(WingBeats.settle(0.1, 0.5, 0)));
	}

	@Test public void theBiomeAndEarthWingsRowToo(){
		double up = phaseOf(1);
		final Map<String, float[]> a = new HashMap<String, float[]>(), b = new HashMap<String, float[]>();
		for (int i = 0; i < 2; i++){
			final Map<String, float[]> into = i == 0 ? a : b;
			BiomeWingPose.pose(WingKind.NATURE, 1, up, 0, 0, 1, i == 0 ? rowing() : new ArcaneWingPose.State(), new BiomeWingPose.Sink() {
				@Override
				public void bone(String bone, float dx, float dy, float dz, float rx, float ry, float rz, float sx, float sy, float sz){
					into.put(bone, new float[]{rx, ry, rz});
				}
			});
		}
		assertTrue(a.get("mao_d")[1] < b.get("mao_d")[1] - 20);
		// the stone wing: going up its tip comes in
		double earthUp = 0;
		double best = 0;
		for (int i = 0; i < 360; i++){
			double v = ArcaneWingPose.rise(Math.toRadians(i) - 1.0);
			if (v > best){ best = v; earthUp = Math.toRadians(i); }
		}
		List<EarthWing.Block> rowed = EarthWing.pose(earthUp, 0, 0, rowing()), plain = EarthWing.pose(earthUp, 0, 0, new ArcaneWingPose.State());
		assertTrue(EarthWing.tip(rowed, 1)[2] > EarthWing.tip(plain, 1)[2] + 3);
		assertTrue(EarthWing.tip(rowed, 1)[1] < EarthWing.tip(plain, 1)[1] - 2);
		ArcaneWingPose.State kicked = new ArcaneWingPose.State();
		WingBeats.apply(kicked, 0.15, -1, 0);
		assertTrue("a stroke raises the stones", EarthWing.tip(EarthWing.pose(1, 0, 0, kicked), 1)[1]
				> EarthWing.tip(EarthWing.pose(1, 0, 0, new ArcaneWingPose.State()), 1)[1] + 6);
	}
}
