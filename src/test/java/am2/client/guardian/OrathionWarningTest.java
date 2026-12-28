package am2.client.guardian;

import am2.spell.arsenal.ArsenalRules;
import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionWarningTest {
	@Test public void onlyEarnedQuartersLightUp() {
		for (int n = 0; n <= 20; n++) {
			int lit = 0;
			for (int slot = 0; slot < 5; slot++) for (int q = 0; q < 4; q++)
				if (OrathionScenes.Counter.fill(n * .25, slot) * 4 > q) lit++;
			assertEquals(n, lit, 0);
		}
	}

	@Test public void shelterPulsesOnAllEightWavesAndTheGiantSword() {
		for (int i = 0; i < ArsenalRules.WAVES; i++) {
			double left = 20 + ArsenalRules.IMPACT_TICK - ArsenalRules.waveTick(i);
			assertEquals(1, OrathionScenes.Shelter.volley(left), 0);
			assertEquals(0, OrathionScenes.Shelter.volley(left - 5), 0);
		}
		assertEquals(1, OrathionScenes.Shelter.volley(20), 0);
		assertEquals(0, OrathionScenes.Shelter.volley(282), 0);
	}
}
