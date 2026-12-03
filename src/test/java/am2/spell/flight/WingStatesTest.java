package am2.spell.flight;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Flight states of the arcane wing and the wing-to-world conversion of the effects. */
public class WingStatesTest {
	private static Map<String, float[]> pose(ArcaneWingPose.State s){
		final Map<String, float[]> out = new HashMap<String, float[]>();
		ArcaneWingPose.poseState(1.0, 0, 0, 1, s, new ArcaneWingPose.Sink() {
			@Override public void bone(String bone, float dz, float rx, float ry, float rz){ out.put(bone, new float[]{dz, rx, ry, rz}); }
		});
		return out;
	}

	@Test public void brakeThrowsTheWingsForward(){
		ArcaneWingPose.State brake = new ArcaneWingPose.State();
		brake.brake = 1;
		assertTrue(pose(brake).get("asa_d")[2] > pose(ArcaneWingPose.State.NEUTRAL).get("asa_d")[2] + 20);
	}

	@Test public void diveTucksTheWingsBackWithoutBeating(){
		ArcaneWingPose.State dive = new ArcaneWingPose.State();
		dive.dive = 1;
		assertTrue(pose(dive).get("antebraco_d")[3] < pose(ArcaneWingPose.State.NEUTRAL).get("antebraco_d")[3] - 30);
		assertTrue("swept back", pose(dive).get("asa_d")[2] < pose(ArcaneWingPose.State.NEUTRAL).get("asa_d")[2] - 30);
		assertEquals("no beat", 0, ArcaneWingPose.beatStrength(0, 0, dive), 0.05);
		// still from one beat phase to another
		final java.util.List<Float> a = new java.util.ArrayList<Float>();
		for (double p : new double[]{0, 1.5, 3, 4.5})
			ArcaneWingPose.poseState(p, 0, 0, 1, dive, new ArcaneWingPose.Sink() {
				@Override public void bone(String bone, float dz, float rx, float ry, float rz){ if (bone.equals("asa_d")) a.add(rz); }
			});
		assertTrue("only the slow breathing of a folded wing", java.util.Collections.max(a) - java.util.Collections.min(a) < 1.5F);
	}

	@Test public void backingAwayBeatsForwardAndQuicker(){
		ArcaneWingPose.State back = new ArcaneWingPose.State();
		back.back = 1;
		assertTrue("forward", pose(back).get("asa_d")[2] > pose(ArcaneWingPose.State.NEUTRAL).get("asa_d")[2] + 20);
		assertTrue("quicker", ArcaneWingPose.period(back) < ArcaneWingPose.PERIOD);
		assertTrue("stronger", ArcaneWingPose.beatStrength(0, 0, back) > ArcaneWingPose.beatStrength(0, 0, ArcaneWingPose.State.NEUTRAL));
	}

	@Test public void fastFlightBeatsLessEvenLying(){
		ArcaneWingPose.State s = new ArcaneWingPose.State();
		s.soar = 1;
		s.lying = 1;
		assertTrue(ArcaneWingPose.beatStrength(0, 0, s) < 0.15);
	}

	@Test public void turningDipsTheInnerWing(){
		ArcaneWingPose.State turn = new ArcaneWingPose.State();
		turn.turn = 1;
		Map<String, float[]> t = pose(turn), n = pose(ArcaneWingPose.State.NEUTRAL);
		assertTrue("right (inner) goes down", t.get("asa_d")[3] < n.get("asa_d")[3]);
		assertTrue("left (outer) goes up", t.get("asa_e")[3] < n.get("asa_e")[3]); // mirrored sign: lower value = raised
	}

	@Test public void beatIsSlowerHoveringAndQuickerClimbing(){
		ArcaneWingPose.State hover = new ArcaneWingPose.State(), climb = new ArcaneWingPose.State();
		hover.hover = 1;
		climb.climb = 1;
		assertTrue(ArcaneWingPose.period(hover) > ArcaneWingPose.PERIOD);
		assertTrue(ArcaneWingPose.period(climb) < ArcaneWingPose.PERIOD);
		assertEquals(ArcaneWingPose.PERIOD, ArcaneWingPose.period(ArcaneWingPose.State.NEUTRAL), 1e-9);
	}

	@Test public void wingPointsGoToTheWorld(){
		double[] w = WingEffects.toWorld(new double[]{16, 16, 0}, 1.0, 0, 0, 0.9, 0);
		assertEquals(1, w[0], 1e-9);
		assertEquals(1, w[1], 1e-9);
		// lying forward 90 degrees: the point above the pivot goes to the front (-Z of the body)
		double[] lie = WingEffects.toWorld(new double[]{0, 16 * 1.9, 0}, 1.0, 90, 0, 0.9, 0);
		assertEquals(0.9, lie[1], 1e-9);
		assertEquals(-1.0, lie[2], 1e-9);
	}
	@Test public void trailsAreShortStreaks(){
		WingEffects.Trails trails = new WingEffects.Trails();
		double t = 0;
		for (int i = 0; i < 60; i++, t += 0.025){
			trails.record(new double[][]{{i, 0, 0}, {i, 1, 0}}, t);
			trails.prune(t);
		}
		assertTrue("only the last quarter second", trails.count <= 11);
		trails.record(new double[][]{{0, 0, 0}, {0, 1, 0}}, t + 0.5);
		assertEquals("a gap starts a new streak", 1, trails.count);
	}

	@Test public void lyingRaisesTheWingsIntoAV(){
		ArcaneWingPose.State lying = new ArcaneWingPose.State();
		lying.lying = 1;
		assertEquals(15, pose(lying).get("asa_d")[3] - pose(ArcaneWingPose.State.NEUTRAL).get("asa_d")[3], 1e-4);
	}
}
