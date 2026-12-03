package am2.spell.flight;

import am2.client.vfx.BlockbenchRigModel;
import org.junit.Test;

import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;

/**
 * The arcane magic pieces equal {@code magia} of the Python prototype for pose t=0.37, glide 0.3,
 * camera right (1,0,0) and up (0,1,0). The prototype keeps round glows in a separate list; here they
 * are quads in the same list (one per tip right before its trail, and the back glow at the end).
 */
public class ArcaneWingMagicTest {
	private static final String MODEL = "src/main/resources/assets/arsmagica2/models/wings/arcana.bbmodel";

	private static BlockbenchRigModel rig() throws Exception {
		Reader reader = new InputStreamReader(new FileInputStream(MODEL), StandardCharsets.UTF_8);
		try {
			return BlockbenchRigModel.parseWithoutTextures(reader);
		} finally {
			reader.close();
		}
	}

	private static Map<String, double[]> bones(BlockbenchRigModel rig, double t, double glide){
		final Map<String, BlockbenchRigModel.BoneOverride> ov = new HashMap<String, BlockbenchRigModel.BoneOverride>();
		ArcaneWingPose.pose(t, glide, 0.0, 1.0, new ArcaneWingPose.Sink() {
			@Override public void bone(String bone, float dz, float rx, float ry, float rz){
				BlockbenchRigModel.BoneOverride o = new BlockbenchRigModel.BoneOverride();
				o.dz = dz; o.drx = rx; o.dry = ry; o.drz = rz;
				ov.put(bone, o);
			}
		});
		Map<String, double[]> out = new HashMap<String, double[]>();
		rig.computeBoneMatrices(null, 0, ov, out);
		return out;
	}

	private static void same(ArcaneWingMagic.Quad q, String tex, double alpha, double[] corners){
		assertEquals(tex, q.texture);
		assertEquals(tex + " alpha", alpha, q.colors[3], 1e-3);
		for (int i = 0; i < 12; i++) assertEquals(tex + " [" + i + "]", corners[i], q.corners[i], 2e-2);
	}

	@Test public void matchesThePrototype() throws Exception {
		final BlockbenchRigModel rig = rig();
		List<ArcaneWingMagic.Quad> q = ArcaneWingMagic.build(0.37, bones(rig, 0.37, 0.3), new double[]{1, 0, 0}, new double[]{0, 1, 0},
				1.0, 0.3, 0.0, null, 0.0, new ArcaneWingMagic.PastPose() {
					@Override public Map<String, double[]> at(double t){ return bones(rig, t, 0.3); }
				});
		assertEquals(109 + 3, q.size());
		same(q.get(0), "arcano_luz", 0.41593, new double[]{13.6955, 28.6994, 7.0305, 18.4279, 34.2935, 7.6886, 28.878, 24.615, 14.8099, 24.1455, 19.021, 14.1518});
		same(q.get(12), "fio", 0.66838, new double[]{2.3204, 21.5159, 4.2921, 0.7388, 22.74, 4.2921, 1.8209, 24.1382, 4.634, 3.4025, 22.9141, 4.634});
		same(q.get(41), "fio", 0.28929, new double[]{31.9326, 32.5946, 14.1429, 31.9326, 29.7946, 14.1429, 32.1311, 28.7827, 14.3878, 32.1311, 31.4113, 14.3878});
		same(q.get(110), "sigilo", 0.55, new double[]{-6.6669, 25.0746, 3.3, 4.2746, 27.4669, 3.3, 6.6669, 16.5254, 3.3, -4.2746, 14.1331, 3.3});
		// tip glow of the right wing: centred on the prototype's light, half size 4.5
		ArcaneWingMagic.Quad glow = q.get(40);
		assertEquals("brilho", glow.texture);
		assertEquals(0.34, glow.colors[3], 1e-3);
		double cx = (glow.corners[0] + glow.corners[3] + glow.corners[6] + glow.corners[9]) / 4;
		double cy = (glow.corners[1] + glow.corners[4] + glow.corners[7] + glow.corners[10]) / 4;
		assertEquals(31.9326, cx, 2e-2);
		assertEquals(31.1946, cy, 2e-2);
		assertEquals(4.5, glow.corners[3] - cx, 1e-6);
	}

	@Test public void chanceMatchesPython(){
		// math.modf(math.sin(i * 12.9898 + k * 78.233) * 43758.5453)[0] % 1.0
		double v = Math.sin(3 * 12.9898 + 2 * 78.233) * 43758.5453;
		double expected = ((v - (long)v) % 1.0 + 1.0) % 1.0;
		assertEquals(expected, ArcaneWingMagic.chance(3, 2), 1e-12);
	}
}
