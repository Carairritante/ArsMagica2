package am2.entities.elemental;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class ElementalRulesTest {
	@Test
	public void everyActWarnsBeforeItLandsAndEndsAfterwards(){
		for (int act = ElementalRules.STRIKE; act <= ElementalRules.CAST; act++){
			assertTrue(ElementalRules.lands(act) > ElementalRules.COMMITTED);
			assertTrue(ElementalRules.length(act) > ElementalRules.lands(act));
		}
	}

	@Test
	public void theRingGrowsOutToItsRadiusAndStaysThere(){
		assertEquals(0, ElementalRules.ring(-1), 0);
		assertTrue(ElementalRules.ring(3) < ElementalRules.ring(4));
		assertEquals(ElementalRules.BURST_RADIUS, ElementalRules.ring(ElementalRules.RING_TICKS + 5), 1.0E-9D);
	}

	@Test
	public void theRoadHurtsOnlyWhereItsFrontIs(){
		assertTrue(ElementalRules.inLane(0, 5, 0, 1, 5, 0.3D));
		assertFalse("already gone by", ElementalRules.inLane(0, 2, 0, 1, 5, 0.3D));
		assertFalse("not there yet", ElementalRules.inLane(0, 8, 0, 1, 5, 0.3D));
		assertFalse("stepped aside", ElementalRules.inLane(2.5D, 5, 0, 1, 5, 0.3D));
		// nobody in its way is skipped between two ticks
		for (double z = 1; z < 15; z += 0.1D){
			boolean hit = false;
			for (int t = 1; t <= ElementalRules.LANE_TICKS; t++) hit |= ElementalRules.inLane(0, z, 0, 1, t, 0.3D);
			assertTrue("at " + z, hit);
		}
	}

	@Test
	public void everyBodyHasTheBonesThatMoveIt() throws Exception{
		for (ElementalRules kind : ElementalRules.values()){
			String name = "/assets/arsmagica2/models/guardian/elemental_" + kind.name().toLowerCase(java.util.Locale.ROOT) + ".txt";
			Set<String> bones = new HashSet<String>();
			int boxes = 0;
			BufferedReader in = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream(name), "UTF-8"));
			try {
				for (String line; (line = in.readLine()) != null; ){
					String[] w = line.split(" ");
					if (w[0].equals("bone")) bones.add(w[1]);
					if (w[0].equals("box")){
						boxes++;
						assertTrue(name + ": " + line, bones.contains(w[1]));
					}
				}
			} finally {
				in.close();
			}
			assertTrue(name, boxes > 40);
			for (String bone : new String[]{"hips", "chest", "head", "armL", "armR", "foreL", "foreR"}) assertTrue(name + " " + bone, bones.contains(bone));
		}
	}
}
