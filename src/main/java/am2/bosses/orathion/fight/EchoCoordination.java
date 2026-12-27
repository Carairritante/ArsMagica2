package am2.bosses.orathion.fight;

import am2.bosses.BossActions;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One clock per arena. Starting a move never shortens a Guardian's own cooldown. */
final class EchoCoordination {
	private final Map<UUID, Integer> freeAt = new HashMap<UUID, Integer>();
	private int next, major;

	/** Prefer a nearby player among ties. Keep the old target for small changes in distance. */
	static int choose(int[] load, double[] distanceSq, int current) {
		int best = 0;
		for (int i = 1; i < load.length; i++) {
			if (load[i] < load[best] || load[i] == load[best] && distanceSq[i] < distanceSq[best]) best = i;
		}
		if (current >= 0 && load[current] == load[best]
				&& Math.sqrt(distanceSq[current]) <= Math.sqrt(distanceSq[best]) + 5D) return current;
		return best;
	}

	static boolean attacking(BossActions action) {
		return action != BossActions.IDLE && action != BossActions.RISING
				&& action != BossActions.ENRAGING && action != BossActions.STAGGERED;
	}

	static boolean large(BossActions action) {
		return action == BossActions.DOMAIN || action == BossActions.JUDGEMENT || action == BossActions.ROCK_RAIN;
	}

	boolean begin(int tick, UUID player, BossActions action, int count, int focused, boolean largeActive) {
		boolean large = large(action);
		if (focused >= 2 || tick < next || large && (largeActive || tick < major)) return false;
		Integer until = freeAt.get(player);
		if (until != null && tick < until) return false;
		// Distinct players can be challenged sooner. The final ring still takes turns in solo.
		next = tick + 5;
		freeAt.put(player, tick + (large ? 24 : count > 4 ? 12 : 16));
		if (large) major = tick + 60;
		return true;
	}

	void clear() {
		freeAt.clear();
		next = major = 0;
	}
}
