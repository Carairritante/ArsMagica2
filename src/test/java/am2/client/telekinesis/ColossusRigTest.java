package am2.client.telekinesis;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColossusRigTest {
	private static double[] tip(ColossusRig rig, int finger){
		int bone = 4 + finger * 3;
		double[] s = ColossusRig.SEGMENT[bone];
		return ColossusRig.apply(rig.bones[bone], s[3], s[4], s[5]);
	}

	@Test public void theFingersCloseRoundAnythingWithoutGoingThroughIt(){
		ColossusRig rig = new ColossusRig();
		for (double radius : new double[]{0.12D, 0.35D, 0.6D, 1.0D}){
			rig.pose(0, radius);
			for (int f = 0; f < 4; f++){
				double[] p = tip(rig, f);
				double away = Math.sqrt(Math.pow(p[0] - ColossusRig.PALM - radius, 2) + Math.pow(p[2] - ColossusRig.SEAT, 2));
				assertTrue("finger " + f + " at " + away + " of a body of " + radius, away > radius * 0.95D);
			}
			double shut = tip(rig, 1)[0];
			rig.pose(1, radius);
			assertTrue("closed, they come over the palm", shut > tip(rig, 1)[0] + 0.2D);
		}
	}

	@Test public void theSkinIsWholeAndFollowsTheBones(){
		ColossusMesh mesh = ColossusMesh.build(0.115D);
		assertTrue(mesh.count > 300 && mesh.count < 20000);
		assertEquals(0, mesh.quad.length % 4);
		for (int i : mesh.quad) assertTrue(i >= 0 && i < mesh.count);
		float[] at = new float[mesh.count * 3], normal = new float[mesh.count * 3];
		ColossusRig rig = new ColossusRig();
		for (double open = 0; open <= 1; open += 0.25D){
			rig.pose(open, 0.4D, 6.0D, open * 20);
			rig.skin(mesh, at, normal);
			for (float v : at) assertTrue(v > -6 && v < 6);
			for (float v : normal) assertFalse(Float.isNaN(v));
		}
	}
}
