package am2.bosses.orathion.fight;

import java.util.Random;
import org.junit.Test;

import static am2.bosses.orathion.fight.OrathionTactics.*;
import static org.junit.Assert.*;

public class OrathionTacticsTest {
	@Test public void fiveGoldensAreSeparatedByFourDifferentBasics() {
		for (int seed = 0; seed < 256; seed++) {
			OrathionTactics t = new OrathionTactics(2);
			Random r = new Random(seed);
			int seen = 0;
			for (int step = 0; step < 9; step++) {
				int id = t.next(r, r.nextBoolean(), r.nextBoolean());
				if ((step & 1) == 0) assertTrue(id == STORM + step / 2);
				else seen |= 1 << id;
				assertTrue(t.follow(150) == NONE);
			}
			assertTrue(seen == 15);
			assertTrue(t.next(r, false, false) != PASSAGE);
		}
	}

	@Test public void readsFormationWithoutRepeatingThePreferredAttack() {
		Random r = new Random(21);
		OrathionTactics t = new OrathionTactics(1);
		assertTrue(t.next(r, true, true) == GAZE);
		assertTrue(t.next(r, true, false) != GAZE);
		t = new OrathionTactics(3);
		assertTrue(t.next(r, false, true) == FISTS);
		assertTrue(t.next(r, false, true) != FISTS);
	}

	@Test public void fullCyclesNeverLoseACardOrRepeatAcrossTheirBoundary() {
		for (int phase = 1; phase <= 3; phase++) {
			int length = phase == 1 ? 4 : phase == 2 ? 9 : 10;
			int expected = 15 | (phase >= 2 ? 31 << STORM : 0) | (phase == 3 ? 1 << STOP : 0);
			for (int seed = 0; seed < 256; seed++) {
				Random r = new Random(seed);
				OrathionTactics t = new OrathionTactics(phase);
				int last = NONE;
				for (int cycle = 0; cycle < 20; cycle++) {
					int seen = 0;
					for (int i = 0; i < length; i++) {
						int id = t.next(r, r.nextBoolean(), r.nextBoolean());
						assertTrue(id != last);
						seen |= 1 << id;
						last = id;
						int second = t.follow(150);
						if (second != NONE) {
							i++;
							assertTrue(phase == 3 && i < length && second != id);
							seen |= 1 << second;
							last = second;
						}
					}
					assertTrue(seen == expected);
				}
			}
		}
	}

	@Test public void pairsWaitForRecoveryAndKeepTheNextWarningIntact() {
		int[] next = {PASSAGE, PLANETS, GRASP, FISTS};
		int[] when = {116, 120, 116, 126};
		int[] warning = {60, 40, 50 + ArenaRoutes.gripWarning(2), 32};
		int[] lastHit = {135, 142, 148, 150};
		int tested = 0;
		Random r = new Random(77);
		for (int i = 0; i < 512; i++) {
			OrathionTactics t = new OrathionTactics(3);
			int first = t.next(r, false, false);
			if (first > GAZE) {
				assertTrue(t.follow(300) == NONE);
				continue;
			}
			assertTrue(t.follow(when[first] - 1) == NONE);
			assertTrue(t.follow(when[first]) == next[first]);
			assertTrue(when[first] + 1 + warning[first] > lastHit[first]);
			tested |= 1 << first;
		}
		assertTrue(tested == 15);
	}
}
