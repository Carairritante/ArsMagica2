package am2.spell.flight;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** The Java wing movement matches {@code sobreposicoes} of Prototipos/AsasArcanas/previa_modelo.py. */
public class ArcaneWingPoseTest {
	/** t, glide, fold, force, bone, dz, ry, rz — values printed by the Python prototype. */
	private static final Object[][] PYTHON = {
			{0.37, 0.0, 0.0, 1.0, "asa_d", 0.0, 1.9294614907189942, 12.978747076683074},
			{0.37, 0.0, 0.0, 1.0, "antebraco_e", 0.0, -5.141484093446604, -5.947674860834901},
			{0.37, 0.0, 0.0, 1.0, "mao_d", 0.0, 6.848460764169944, -3.3265169910828414},
			{0.37, 0.0, 0.0, 1.0, "lamina_d_p3", 0.0, 0.0, -1.550091247901891},
			{0.37, 0.0, 0.0, 1.0, "lamina_e_c2", 0.0, 0.0, 3.44097267853572},
			{0.37, 0.0, 0.0, 1.0, "nucleo", 0.0, 0.0, 4.814520185216386},
			{2.9, 0.8, 0.0, 1.0, "asa_d", 0.0, -25.501447108513197, -9.658740166994122},
			{2.9, 0.8, 0.0, 1.0, "antebraco_e", 0.0, 13.677740637414066, 4.359334372788686},
			{2.9, 0.8, 0.0, 1.0, "mao_d", 0.0, -10.9629159064108, -4.287100360504939},
			{2.9, 0.8, 0.0, 1.0, "lamina_d_p3", 0.0, 0.0, 10.110158550575543},
			{2.9, 0.8, 0.0, 1.0, "lamina_e_c2", 0.0, 0.0, -14.186195464312737},
			{2.9, 0.8, 0.0, 1.0, "nucleo", 0.0, 0.0, -7.517540966287268},
			{5.1, 0.2, 0.9, 0.6, "asa_d", 0.0, -20.227800000000002, 14.440577008099872},
			{5.1, 0.2, 0.9, 0.6, "antebraco_e", 0.54, 8.46626414855408, 84.14823063481866},
			{5.1, 0.2, 0.9, 0.6, "mao_d", 0.45, -2.685331059772316, -32.20387148640784},
			{5.1, 0.2, 0.9, 0.6, "lamina_d_p3", 0.0, 0.0, 41.432739765271855},
			{5.1, 0.2, 0.9, 0.6, "lamina_e_c2", 0.0, 0.0, -67.64559282018035},
			{5.1, 0.2, 0.9, 0.6, "nucleo", 0.0, 0.0, 4.000000000000011},
	};

	@Test public void matchesThePrototype(){
		for (Object[] row : PYTHON){
			final Map<String, float[]> got = new HashMap<String, float[]>();
			ArcaneWingPose.pose((Double)row[0], (Double)row[1], (Double)row[2], (Double)row[3], new ArcaneWingPose.Sink() {
				@Override public void bone(String bone, float dz, float rx, float ry, float rz){
					got.put(bone, new float[]{dz, rx, ry, rz});
				}
			});
			assertEquals(ArcaneWingPose.boneCount(), got.size());
			assertEquals(45, got.size());
			float[] v = got.get(row[4]);
			assertNotNull((String)row[4], v);
			String at = row[4] + " at t=" + row[0];
			assertEquals(at + " dz", (Double)row[5], v[0], 1e-4);
			assertEquals(at + " rx", 0.0, v[1], 1e-6);
			assertEquals(at + " ry", (Double)row[6], v[2], 1e-3);
			assertEquals(at + " rz", (Double)row[7], v[3], 1e-3);
		}
	}

	@Test public void forceFollowsTheAnimations(){
		assertEquals(0.0, ArcaneWingPose.force("surgir", 0.5), 1e-9);
		assertEquals(1.0, ArcaneWingPose.force("surgir", 1.75), 1e-9);
		assertEquals(1.0, ArcaneWingPose.force("sumir", 0.0), 1e-9);
		assertEquals(0.0, ArcaneWingPose.force("sumir", 0.6), 1e-9);
		assertEquals(1.0, ArcaneWingPose.force(null, 0), 1e-9);
	}
}
