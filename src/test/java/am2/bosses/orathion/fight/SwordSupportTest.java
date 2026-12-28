package am2.bosses.orathion.fight;

import org.junit.Test;
import static org.junit.Assert.*;

public class SwordSupportTest {
	@Test public void oneAllowancePerGuardianEvenAcrossHealingAndPlayerChanges() {
		for (float initial : new float[]{21, 42, 56, 70, 115.5F, 385}) {
			SwordSupport pool = new SwordSupport(initial);
			float total = 0;
			for (int tick = 0; tick < 200; tick++) {
				float hit = pool.take(initial, tick);
				if (tick % 20 != 0) assertTrue(hit == 0);
				assertTrue(pool.take(initial, tick) == 0);
				total += hit;
			}
			assertEquals(initial * .1, total, .0001);
		}
	}

	@Test public void noFinisherAndIndependentEncounters() {
		SwordSupport one = new SwordSupport(70), two = new SwordSupport(70);
		assertTrue(one.take(.5F, 0) == 0);
		assertTrue(one.take(1, 0) == 0);
		assertTrue(one.take(1.5F, 0) == .5F);
		assertTrue(one.take(30, 1) == 0);
		assertTrue(two.take(30, 1) == 1.75F);
		assertTrue(one.take(30, 20) == 1.75F);
	}
}
