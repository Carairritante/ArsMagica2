package am2.client.vfx;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class PsychedelicFogTest {
	@Test public void everyPhaseIsItsOwnFogThatLetsTheWorldShow() {
		Set<Integer> seen = new HashSet<Integer>();
		for (int phase = 0; phase < PsychedelicFog.PHASES; phase++) {
			int[] fog = PsychedelicFog.paint(phase, 160, 90);
			long alpha = 0;
			for (int pixel : fog) alpha += pixel >>> 24;
			alpha /= fog.length;
			assertTrue("phase " + phase + ": " + alpha, alpha > 60 && alpha < 150);
			seen.add(Arrays.hashCode(fog));
		}
		assertEquals(PsychedelicFog.PHASES, seen.size());
	}
}
