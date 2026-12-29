package am2.progression;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The numbers of the road from level 1 to 99, with nothing of the game in them, so a test can play the whole road
 * in a blink. See {@link MageXp} for where they are used.
 */
public final class ProgressRules{
	private ProgressRules(){}

	public static final int MAX_LEVEL = 99;

	// ------------------------------------------------------------------ experience of one cast

	/** What one unit of fresh reserve is worth with a spell of {@link #COST_REFERENCE} mana. */
	public static final float XP_BASE = 0.05F;
	public static final float COST_REFERENCE = 300F;
	/** The reserve of one component comes back this fast, so clicking faster never pays more (nor less) per minute. */
	public static final float RESERVE_PER_SECOND = 0.4F;
	/** What a small spell can take at once: three seconds of reserve. */
	public static final float RESERVE_TAKE = 1.2F;
	/** What is kept for the big ones: fifteen seconds of reserve. */
	public static final float RESERVE_MAX = 6F;
	/** All the components of a player together: three different ones pay in full, a fourth does not. */
	public static final float SHARED_PER_SECOND = 1.2F, SHARED_MAX = 12F;
	/**
	 * What is taken times {@link #costFactor}, all the spells of a player together: up to this much a second pays in
	 * full, about what one component of 1,300 mana gives, and the rest pays {@link #STRONG_REST}. So a strong mage takes
	 * about ten hours from level 50 to 90, and a simple spell teaches what it always did.
	 */
	public static final float STRONG_PER_SECOND = 0.84F, STRONG_REST = 0.1F;
	/** Kept for a big spell that rested for a minute. It never changes what an hour is worth. */
	public static final float STRONG_MAX = 60F;
	/** A channelled spell applies twice a second and pays mana every tick; this is about what it spends in three seconds. */
	public static final float CHANNEL_COST = 8F;
	/** Out of a fight the same component is worth less and less, down to this. */
	public static final float ROUTINE_FLOOR = 0.25F;
	/** Units taken out of a fight until the floor (about two and a half minutes of one spell), and seconds of rest to forget it all. */
	public static final float ROUTINE_UNITS = 60F, ROUTINE_FORGET_SECONDS = 600F;
	/** A unit taken in a fight forgets this many of those taken out of it. */
	public static final float ROUTINE_FIGHT_RELIEF = 3F;
	public static final int FIGHT_TICKS = 200;

	/** The square root lets a cheap spell teach: 30 mana is worth a third of 300, not a tenth. */
	public static float costFactor(float mana){
		return mana <= 0 ? 0 : (float)Math.sqrt(mana / COST_REFERENCE);
	}

	/** How much reserve a spell may take at once: only the big ones, that nobody casts every three seconds, take more than the common share. */
	public static float maxTake(float mana){
		return Math.max(RESERVE_TAKE, Math.min(RESERVE_MAX, RESERVE_TAKE * costFactor(mana)));
	}

	/** The mana the spell would cost without the discount of the affinities, so that specialising never lowers the lesson. */
	public static float undiscounted(float mana, float depth){
		return mana / (1F - 0.5F * Math.max(0F, Math.min(1F, depth)));
	}

	/** What the caster has left to learn right now. One per player, on the server, never saved. */
	public static final class Reserve{
		private static final class Drop{
			float left = RESERVE_MAX, routine;
			long at;
		}

		private final Map<Integer, Drop> drops = new HashMap<Integer, Drop>();
		private float shared = SHARED_MAX, strong = STRONG_MAX;
		private long sharedAt = Long.MIN_VALUE;

		/** @return the base experience of this cast, before talents and armour. */
		public float cast(int component, float mana, boolean fight, float fightBonus, boolean routine, long tick){
			if (mana <= 0) return 0;
			if (sharedAt == Long.MIN_VALUE || tick < sharedAt) sharedAt = tick;
			float rested = (tick - sharedAt) / 20F;
			shared = Math.min(SHARED_MAX, shared + rested * SHARED_PER_SECOND);
			strong = Math.min(STRONG_MAX, strong + rested * STRONG_PER_SECOND);
			sharedAt = tick;

			Drop drop = drops.get(component);
			if (drop == null){
				if (drops.size() > 64) forget(tick);
				drop = new Drop();
				drop.at = tick;
				drops.put(component, drop);
			}
			float seconds = Math.max(0, tick - drop.at) / 20F;
			drop.at = tick;
			drop.left = Math.min(RESERVE_MAX, drop.left + seconds * RESERVE_PER_SECOND);
			drop.routine = Math.max(0, drop.routine - seconds * ROUTINE_UNITS / ROUTINE_FORGET_SECONDS);

			float take = Math.min(shared, Math.min(drop.left, maxTake(mana)));
			drop.left -= take;
			shared -= take;
			float worth;
			if (fight){
				drop.routine = Math.max(0, drop.routine - take * ROUTINE_FIGHT_RELIEF);
				worth = fightBonus;
			}else{
				worth = routine ? 1F - (1F - ROUTINE_FLOOR) * drop.routine / ROUTINE_UNITS : 1F;
				drop.routine = Math.min(ROUTINE_UNITS, drop.routine + take);
			}
			float lesson = take * costFactor(mana), full = Math.min(lesson, strong);
			strong -= full;
			return XP_BASE * (full + (lesson - full) * STRONG_REST) * worth;
		}

		private void forget(long tick){
			for (Iterator<Drop> it = drops.values().iterator(); it.hasNext(); ) if (tick - it.next().at > 1200) it.remove();
		}
	}

	// ------------------------------------------------------------------ deeds

	public static final float DEED_BLUE = 30F, DEED_GREEN = 80F, DEED_RED = 150F;
	public static final float DEED_FUSION = 200F, DEED_AFFINITY = 60F, DEED_SILVER = 15F, DEED_GOLDEN = 100F;
	/** No deed gives more levels than this at once, so a beginner carried by friends still walks the road. */
	public static final int DEED_LEVELS = 3;

	/** The experience missing for that many levels more, from the middle of one. */
	public static float upTo(int level, float xp, int levels){
		float total = -xp;
		for (int l = level; l < Math.min(MAX_LEVEL, level + levels); l++) total += xpToNext(l);
		return Math.max(0F, total);
	}

	/** The level the Compendium recommends for each Guardian. Advice, never a lock. */
	public static int recommendedLevel(String guardian){
		switch (guardian){
			case "WATER": return 10;
			case "EARTH": return 25;
			case "AIR": return 35;
			case "ARCANE": case "WINTER": return 45;
			case "LIFE": return 50;
			case "NATURE": return 60;
			case "LIGHTNING": return 70;
			default: return 90;
		}
	}

	/** Red points after level 50, one every few levels: with four, at 54, 58... 98, twelve in all. */
	public static int redPointsUntil(int level, int every){
		return every <= 0 || level <= 50 ? 0 : (Math.min(level, MAX_LEVEL) - 50) / every;
	}

	/** The mana of the World Fusion when it grows with the mage: half at once, the rest from level 50 to 99. */
	public static int fusionMana(boolean grows, int level){
		return grows ? 40000 + Math.round(40000F * Math.max(0, Math.min(level, MAX_LEVEL) - 50) / (MAX_LEVEL - 50)) : 80000;
	}

	/** Ticks to fill the whole bar with nothing helping: 90 seconds at level 0, 60 at 99. */
	public static int regenTicks(int level){
		return Math.round(2400F * (0.75F - 0.25F * Math.max(0, Math.min(level, MAX_LEVEL)) / MAX_LEVEL));
	}

	// ------------------------------------------------------------------ levels

	public static float xpToNext(int level){
		return (float)Math.pow(level * 0.25F, 1.5F);
	}

	/** Everything a level 1 mage needs to earn until the given level. */
	public static double xpUntil(int level){
		double total = 0;
		for (int l = 1; l < level; l++) total += xpToNext(l);
		return total;
	}
}
