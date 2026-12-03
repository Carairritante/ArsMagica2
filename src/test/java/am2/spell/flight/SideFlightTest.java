package am2.spell.flight;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/** Flying sideways: slower and sharp to start, the body banking and the two wings doing different jobs. */
public class SideFlightTest {
	private static double speed(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) * 20; }

	private static FlightPhysics.Input keys(double forward, double strafe){
		FlightPhysics.Input i = new FlightPhysics.Input();
		i.forward = forward;
		i.strafe = strafe;
		return i;
	}

	@Test public void sidewaysIsSlowerAndQuickToStart(){
		double[] v = new double[3];
		for (int t = 0; t < 3; t++) v = FlightPhysics.weighted(v, keys(0, 1));
		assertTrue("already moving after 3 ticks: " + speed(v), speed(v) > 9);
		for (int t = 0; t < 60; t++) v = FlightPhysics.weighted(v, keys(0, 1));
		assertEquals(18 * FlightPhysics.SIDE_SHARE, speed(v), 0.4);
		assertTrue("A goes left (+x facing +z)", v[0] > 0.4 && Math.abs(v[2]) < 0.01);
	}

	@Test public void forwardAndSidewaysTogetherStayFast(){
		double[] v = new double[3];
		for (int t = 0; t < 60; t++) v = FlightPhysics.weighted(v, keys(1, 1));
		assertEquals(18, speed(v), 0.6);
	}

	@Test public void fromCruiseASideStepTakesOverFast(){
		double[] v = {0, 0, FlightPhysics.CRUISE};
		for (int t = 0; t < 8; t++) v = FlightPhysics.weighted(v, keys(0, -1));
		assertTrue("going right: " + v[0] + " " + v[2], v[0] < -0.45 && Math.abs(v[2]) < 0.1);
	}

	@Test public void howSidewaysAFlightIs(){
		// facing +z (yaw 0) the right is -x
		assertEquals(1, FlightPose.sideShare(-1, 0, 0, 11, 0), 1e-9);
		assertEquals(-1, FlightPose.sideShare(1, 0, 0, 11, 0), 1e-9);
		assertEquals(0, FlightPose.sideShare(0, 1, 0, 18, 0), 1e-9);
		assertEquals("backing away is not sideways", 0, FlightPose.sideShare(0, -1, 0, 7, 0), 1e-9);
		double diagonal = FlightPose.sideShare(-1, 1, 0, 18, 0);
		assertTrue("a diagonal shows: " + diagonal, diagonal > 0.5 && diagonal < 0.8);
		assertEquals("the lag behind a gentle turn does not count", 0, FlightPose.sideShare(-0.3, 1, 0, 18, 0), 1e-9);
		assertEquals("nor while the view swings round", 0, FlightPose.sideShare(-1, 0, 0, 11, 12), 1e-9);
		assertEquals("nor hovering", 0, FlightPose.sideShare(-1, 0, 0, 1.5, 0), 1e-9);
		assertEquals("yaw 90 faces -x, its right is -z", 1, FlightPose.sideShare(0, -1, 90, 11, 0), 1e-9);
	}

	@Test public void theBodyStandsUpAndBanksThatWay(){
		double[] ahead = {80, 0};
		double[] right = FlightPose.sideways(ahead, 1), left = FlightPose.sideways(ahead, -1);
		assertEquals(20, right[0], 1e-9);
		assertEquals(FlightPose.SIDE_ROLL, right[1], 1e-9);
		assertEquals(-FlightPose.SIDE_ROLL, left[1], 1e-9);
		assertArrayEquals("going ahead nothing changes", ahead, FlightPose.sideways(ahead, 0), 1e-9);
		assertTrue(Math.abs(FlightPose.sideways(new double[]{80, 35}, 1)[1]) <= FlightPose.MAX_ROLL);
	}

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

	@Test public void theWingsPushAndLead(){
		ArcaneWingPose.State st = new ArcaneWingPose.State();
		st.side = 1; // to the right: the left wing ("e", mirrored) pushes, the right one ("d") leads
		double leadsUp = 0, pushesUp = 0, leadsSwing = 0, pushesSwing = 0;
		double leadsMin = 999, leadsMax = -999, pushesMin = 999, pushesMax = -999;
		for (int i = 0; i < 40; i++){
			Map<String, float[]> p = arcane(st, i * Math.PI / 20);
			double d = p.get("asa_d")[2], e = -p.get("asa_e")[2];
			leadsUp += d / 40;
			pushesUp += e / 40;
			leadsMin = Math.min(leadsMin, d);
			leadsMax = Math.max(leadsMax, d);
			pushesMin = Math.min(pushesMin, e);
			pushesMax = Math.max(pushesMax, e);
		}
		leadsSwing = leadsMax - leadsMin;
		pushesSwing = pushesMax - pushesMin;
		assertTrue("the pushing wing is raised", pushesUp > leadsUp + 20);
		assertTrue("and beats much wider: " + pushesSwing + " vs " + leadsSwing, pushesSwing > leadsSwing * 2);
		assertTrue("beats harder and quicker than hanging still",
				ArcaneWingPose.beatStrength(0, 0, st) > 1.2 && ArcaneWingPose.period(st) < ArcaneWingPose.PERIOD);
	}

	@Test public void theBiomeAndEarthWingsToo(){
		ArcaneWingPose.State st = new ArcaneWingPose.State();
		st.side = -1; // to the left: the left wing leads
		final Map<String, float[]> bones = new HashMap<String, float[]>();
		BiomeWingPose.pose(WingKind.ICE, 1, 0.7, 0, 0, 1, st, new BiomeWingPose.Sink() {
			@Override
			public void bone(String bone, float dx, float dy, float dz, float rx, float ry, float rz, float sx, float sy, float sz){
				bones.put(bone, new float[]{rx, ry, rz});
			}
		});
		assertTrue(bones.get("asa_d")[2] > -bones.get("asa_e")[2] + 10);
		List<EarthWing.Block> earth = EarthWing.pose(0.7, 0, 0, st);
		assertTrue("the leading stone wing hangs lower", EarthWing.tip(earth, -1)[1] < EarthWing.tip(earth, 1)[1] - 3);
		st.side = 0;
		assertEquals("flying ahead the wings are alike", EarthWing.tip(EarthWing.pose(0.7, 0, 0, st), -1)[1],
				EarthWing.tip(EarthWing.pose(0.7, 0, 0, st), 1)[1], 0.7);
	}
}
