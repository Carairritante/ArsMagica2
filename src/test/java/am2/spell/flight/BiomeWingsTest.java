package am2.spell.flight;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Biome wings: the map of places, the movement of each wing and its magic. */
public class BiomeWingsTest {
	@Test public void placesFollowTheOrderOfTheRules(){
		assertEquals(WingBiomes.Place.MAGICAL, WingBiomes.place(true, true, true, true, true, true));
		assertEquals(WingBiomes.Place.NETHER, WingBiomes.place(false, true, true, true, true, true));
		assertEquals("a cave under a forest or snow is earth", WingBiomes.Place.CAVE, WingBiomes.place(false, false, true, true, true, false));
		assertEquals(WingBiomes.Place.COLD, WingBiomes.place(false, false, false, true, true, true));
		assertEquals(WingBiomes.Place.GREEN, WingBiomes.place(false, false, false, false, true, true));
		assertEquals(WingBiomes.Place.ROUGH, WingBiomes.place(false, false, false, false, false, true));
		assertEquals(WingBiomes.Place.OTHER, WingBiomes.place(false, false, false, false, false, false));
		assertEquals(WingKind.ICE, WingBiomes.of(WingBiomes.Place.COLD));
		assertEquals(WingKind.NATURE, WingBiomes.of(WingBiomes.Place.GREEN));
		assertEquals(WingKind.FIRE, WingBiomes.of(WingBiomes.Place.NETHER));
		assertEquals(WingKind.AIR, WingBiomes.of(WingBiomes.Place.OTHER));
		assertEquals(WingKind.EARTH, WingBiomes.of(WingBiomes.Place.CAVE));
		assertEquals(WingKind.EARTH, WingBiomes.of(WingBiomes.Place.ROUGH));
	}

	@Test public void theConfigSetsTheWingOfABiome(){
		String[] pairs = {"Desert=ar", " Swampland = gelo ", "broken", "=fogo"};
		assertEquals(WingKind.AIR, WingBiomes.configured("Desert", pairs));
		assertEquals(WingKind.ICE, WingBiomes.configured("swampland", pairs));
		assertNull(WingBiomes.configured("Plains", pairs));
		assertEquals(WingKind.FIRE, WingKind.byName("fogo"));
		assertEquals(WingKind.NATURE, WingKind.byId(WingKind.NATURE.id));
	}

	private static Map<String, float[]> pose(WingKind kind, double t, ArcaneWingPose.State st, double glide, double fold){
		final Map<String, float[]> out = new HashMap<String, float[]>();
		BiomeWingPose.pose(kind, t, t * Math.PI * 2 / ArcaneWingPose.PERIOD, glide, fold, 1, st, new BiomeWingPose.Sink() {
			@Override public void bone(String bone, float dx, float dy, float dz, float rx, float ry, float rz, float sx, float sy, float sz){
				out.put(bone, new float[]{dx, dy, dz, rx, ry, rz, sx, sy, sz});
			}
		});
		return out;
	}

	@Test public void oneDrawingOfEachFlameAtATime(){
		for (double t = 0; t < 2; t += 0.037){
			Map<String, float[]> p = pose(WingKind.FIRE, t, ArcaneWingPose.State.NEUTRAL, 0, 0);
			int shown = 0;
			for (int q = 0; q < WingShapes.FIRE_FRAMES; q++) shown += p.get("fogo_d_p0_" + q)[6] > 0 ? 1 : 0;
			assertEquals(1, shown);
		}
	}

	@Test public void everyWingBeatsFoldsAndDives(){
		ArcaneWingPose.State dive = new ArcaneWingPose.State();
		dive.dive = 1;
		for (WingKind kind : new WingKind[]{WingKind.ICE, WingKind.NATURE, WingKind.FIRE, WingKind.AIR}){
			float a = pose(kind, 0.2, ArcaneWingPose.State.NEUTRAL, 0, 0).get("asa_d")[5];
			float b = pose(kind, 0.9, ArcaneWingPose.State.NEUTRAL, 0, 0).get("asa_d")[5];
			assertTrue(kind + " beats", Math.abs(a - b) > 5);
			assertTrue(kind + " folds the forearm", pose(kind, 0.2, ArcaneWingPose.State.NEUTRAL, 0, 1).get("antebraco_d")[5] < -80);
			assertTrue(kind + " sweeps back diving", pose(kind, 0.2, dive, 0, 0).get("asa_d")[4] < -30);
			assertEquals("mirrored", pose(kind, 0.4, ArcaneWingPose.State.NEUTRAL, 0, 0).get("asa_d")[5],
					-pose(kind, 0.4, ArcaneWingPose.State.NEUTRAL, 0, 0).get("asa_e")[5], 1e-4);
		}
		assertTrue("air rings turn", pose(WingKind.AIR, 1.0, ArcaneWingPose.State.NEUTRAL, 0, 0).get("anel_0")[5] > 10);
	}

	/** Bone matrices: identity for any bone. */
	private static Map<String, double[]> anyBone(){
		return new HashMap<String, double[]>() {
			@Override public double[] get(Object key){ return new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0}; }
			@Override public boolean containsKey(Object key){ return true; }
		};
	}

	@Test public void theMagicOfEachWingIsBuiltInEveryMoment(){
		double[] right = {1, 0, 0}, up = {0, 1, 0};
		ArcaneWingMagic.PastPose past = new ArcaneWingMagic.PastPose() {
			@Override public Map<String, double[]> at(double t){ return anyBone(); }
		};
		String[] anims = {"surgir", null, "sumir"};
		for (WingKind kind : new WingKind[]{WingKind.ICE, WingKind.NATURE, WingKind.FIRE, WingKind.AIR}){
			boolean blended = false;
			for (String anim : anims){
				for (double time = 0; time < 2.0; time += 0.13){
					List<ArcaneWingMagic.Quad> quads = BiomeWingMagic.build(kind, 3.0 + time, anyBone(), right, up,
							kind.controls(anim, time)[1], 0.6, 0, anim, time, true, past);
					for (ArcaneWingMagic.Quad q : quads){
						blended |= q.blend;
						for (double c : q.corners) assertFalse(kind + " " + anim + " " + time, Double.isNaN(c) || Double.isInfinite(c));
						for (float c : q.colors) assertTrue(c >= 0 && c <= 1);
					}
					if (anim == null) assertFalse(kind + " has magic at rest", quads.isEmpty());
				}
			}
			assertEquals(kind + " mixes leaves, ash or down", kind != WingKind.ICE, blended);
		}
	}

	@Test public void controlsGrowAndFade(){
		for (WingKind kind : WingKind.values()){
			assertEquals(0, kind.controls("surgir", 0)[1], 1e-6);
			assertEquals(1, kind.controls("surgir", kind.grow + 0.5)[1], 0.05);
			assertEquals(1, kind.controls(null, 0)[0], 1e-9);
			assertTrue(kind.controls("sumir", kind.vanish)[1] < 0.1);
		}
	}
}
