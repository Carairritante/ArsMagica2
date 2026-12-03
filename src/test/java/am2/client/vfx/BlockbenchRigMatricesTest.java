package am2.client.vfx;

import am2.spell.flight.ArcaneWingPose;
import org.junit.Test;

import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** Bone matrices of the arcane wing equal the ones the Python prototype (previa_modelo.Rig) computes. */
public class BlockbenchRigMatricesTest {
	private static final String MODEL = "src/main/resources/assets/arsmagica2/models/wings/arcana.bbmodel";

	/** anim, time, bone, row-major matrix printed by the prototype for pose(0.37, glide 0.3, fold 0, force 1). */
	private static final Object[][] PYTHON = {
			{null, 0.0, "lamina_d_p4", new double[]{-0.15036, -0.86498, -0.47875, 51.82473, 0.98863, -0.13294, -0.0703, 10.42097, -0.00283, -0.48388, 0.87513, 16.8612, 0, 0, 0, 1}},
			{null, 0.0, "mao_e", new double[]{0.99089, 0.06144, 0.11986, -0.92662, -0.06002, 0.99808, -0.01538, 1.00176, -0.12058, 0.00805, 0.99267, -0.17849, 0, 0, 0, 1}},
			{null, 0.0, "nucleo", new double[]{0.99647, -0.08393, 0, 1.74575, 0.08393, 0.99647, 0, 0.07339, 0, 0, 1, 0, 0, 0, 0, 1}},
			{"surgir", 1.2, "lamina_d_p4", new double[]{0.30463, -0.3268, -0.46572, 27.02404, 0.95143, 0.1134, 0.108, 1.95177, 0.04454, -0.18723, 0.87832, 7.64269, 0, 0, 0, 1}},
			{"surgir", 1.2, "mao_e", new double[]{0.99256, 0.01674, 0.12057, -0.38283, -0.0159, 0.99984, -0.00786, 0.36159, -0.12068, 0.00589, 0.99267, -0.08623, 0, 0, 0, 1}},
	};

	@Test public void matchPrototype() throws Exception {
		Reader reader = new InputStreamReader(new FileInputStream(MODEL), StandardCharsets.UTF_8);
		BlockbenchRigModel rig = BlockbenchRigModel.parseWithoutTextures(reader);
		reader.close();
		final Map<String, BlockbenchRigModel.BoneOverride> overrides = new HashMap<String, BlockbenchRigModel.BoneOverride>();
		ArcaneWingPose.pose(0.37, 0.3, 0.0, 1.0, new ArcaneWingPose.Sink() {
			@Override public void bone(String bone, float dz, float rx, float ry, float rz){
				BlockbenchRigModel.BoneOverride ov = new BlockbenchRigModel.BoneOverride();
				ov.dz = dz; ov.drx = rx; ov.dry = ry; ov.drz = rz;
				overrides.put(bone, ov);
			}
		});
		Map<String, double[]> out = new HashMap<String, double[]>();
		for (Object[] row : PYTHON){
			rig.computeBoneMatrices((String)row[0], ((Double)row[1]).floatValue(), overrides, out);
			double[] m = out.get(row[2]);
			assertNotNull((String)row[2], m);
			double[] expected = (double[])row[3];
			for (int i = 0; i < 16; i++)
				assertEquals(row[2] + " " + row[0] + " [" + i + "]", expected[i], m[i], 2e-3);
		}
	}
}
