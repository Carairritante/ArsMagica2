package am2.bosses.orathion.fight;

import java.util.Random;

/** One deck per phase. Only a committed cast consumes a card. IDs match /orathion ataque. */
final class OrathionTactics {
	static final int NONE = -1, FISTS = 0, SWEEP = 1, PLANETS = 2, GAZE = 3;
	static final int STORM = 10, CUT = 11, ARSENAL = 12, GRASP = 13, PASSAGE = 14, STOP = 20;
	private static final int COMMON = (1 << (GAZE + 1)) - 1;
	private static final int GOLDEN = ((1 << (PASSAGE - STORM + 1)) - 1) << STORM;
	private final int phase;
	private int remaining, previous = NONE, lesson;

	OrathionTactics(int phase) {
		this.phase = phase;
	}

	/** First show the five Goldens in order. The four intervals use four different common attacks. */
	int next(Random random, boolean airborne, boolean grouped) {
		if (phase == 2 && lesson < 9) {
			int step = lesson++;
			if ((step & 1) == 0) return previous = STORM + step / 2;
			if (remaining == 0) remaining = COMMON;
		}
		if (remaining == 0) {
			remaining = COMMON;
			if (phase >= 2) remaining |= GOLDEN;
			if (phase == 3) remaining |= 1 << STOP;
		}
		int options = remaining;
		if (previous != NONE && Integer.bitCount(options) > 1) options &= ~(1 << previous);
		// Read only the visible formation at cast time. Do not track an escape after the warning.
		int preferred = airborne ? GAZE : grouped ? FISTS : NONE;
		if (preferred != NONE && (options & (1 << preferred)) != 0) return take(preferred);
		int index = random.nextInt(Integer.bitCount(options));
		while (index-- > 0) options &= options - 1;
		return take(Integer.numberOfTrailingZeros(options));
	}

	private int take(int id) {
		remaining &= ~(1 << id);
		return previous = id;
	}

	/**
	 * The first cast is still visible when the second is announced. The new hit comes after
	 * the last wave (84 + 51), sweep (142), planet (148) or gaze (150), even in solo.
	 * No deck refill here. Only a new independent cast can begin another pair.
	 */
	int follow(int age) {
		if (phase != 3) return NONE;
		int id;
		switch (previous) {
			case FISTS: if (age < 116) return NONE; id = PASSAGE; break;
			case SWEEP: if (age < 120) return NONE; id = PLANETS; break;
			case PLANETS: if (age < 116) return NONE; id = GRASP; break;
			case GAZE: if (age < 126) return NONE; id = FISTS; break;
			default: return NONE;
		}
		return (remaining & (1 << id)) == 0 ? NONE : take(id);
	}
}
