package am2.spell.arsenal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** The numbers and lists of the Arsenal of Kings, apart from the game so they can be tested alone. */
public final class ArsenalRules {
	/** The channel: 8 seconds holding the right button. */
	public static final int CHANNEL_TICKS = 160;
	/** Most kinds of sword thrown in one cast. */
	public static final int MAX_TYPES = 64;
	/** The rain is damage in this many waves, the first this many ticks after the button is let go, then one every step. */
	public static final int WAVES = 8, WAVE_FIRST = 18, WAVE_STEP = 10;
	/** The giant sword lands this many ticks after the cast (the timeline of the show: 15.6 s, the cast being at 8.0 s). */
	public static final int IMPACT_TICK = 152;
	/** Blocks around the aimed point that the Infinity Sword reaches, sideways. */
	public static final double INFINITY_RADIUS = 60.0D;
	/** The field the swords fall in: blocks ahead of where the caster stood, to each side, and the height around the aimed point. */
	public static final double FIELD_NEAR = 14.0D, FIELD_FAR = 157.0D, FIELD_SIDE = 93.0D, BELOW = 16.0D, ABOVE = 48.0D;

	/** Letting go after this many ticks, but before the 8 seconds, casts a quick rain: weaker, cheaper and without the giant sword. */
	public static final int QUICK_TICKS = 60;
	/** The Infinity Sword takes this many ticks more to come: it leaves its rift slowly. */
	public static final int INFINITY_LATE = 52;
	/** Until this tick after the cast the caster moves the place where the giant lands by looking, this many blocks a tick. */
	public static final int STEER_TICKS = 112;
	public static final double STEER_STEP = 1.6D;
	/** The swords left in the ground go off in a wave that leaves the giant at this many blocks a tick; without a giant, at this tick. */
	public static final double BURST_SPEED = 4.5D;
	public static final int QUICK_BURST_TICK = 117;

	/** The jump of the channel: the least worth rising, blocks per tick going up and down, and how fast the speed may change. */
	public static final int LIFT_MIN = 8;
	/** Ticks the wing takes to open and crouch before the jump begins. */
	public static final int LIFT_DELAY = 6;
	public static final double LIFT_SPEED = 0.5D, LIFT_EASE = 0.12D, LIFT_ACCEL = 0.05D, DESCENT_SPEED = 0.14D, DESCENT_LAST = 0.06D;
	/** After the cast the caster stays up this long, so the whole rain is seen from above, then comes down. */
	public static final int HOVER_AFTER_FIRE = 120;
	/** The jump never lasts longer than this (safety), and the way down never longer than the second. */
	public static final int LIFT_MAX_TICKS = 2400, DESCENT_MAX_TICKS = 900;

	private ArsenalRules(){}

	/**
	 * How many blocks the caster rises: what the options ask, but only if the sky above is free (or nearly, a block
	 * is left over the head) and at least {@link #LIFT_MIN} blocks of it. 0 stays on the ground.
	 */
	public static int liftHeight(int wanted, int free){
		if (wanted <= 0) return 0;
		int height = Math.min(wanted, free - 1);
		return height >= Math.min(LIFT_MIN, wanted) ? height : 0;
	}

	/**
	 * Vertical speed rising to a place {@code toGoal} blocks up (negative: above it): proportional to the distance,
	 * never more than {@link #LIFT_SPEED}, changing by at most {@link #LIFT_ACCEL} a tick so it starts and ends softly.
	 */
	public static double liftSpeed(double toGoal, double current){
		double wanted = Math.max(-DESCENT_SPEED, Math.min(LIFT_SPEED, toGoal * LIFT_EASE));
		return current + Math.max(-2.0D * LIFT_ACCEL, Math.min(LIFT_ACCEL, wanted - current));
	}

	/** Blocks per tick coming down {@code above} blocks over the ground: slower the last two blocks. */
	public static double descentSpeed(double above){
		if (above >= 2.0D) return DESCENT_SPEED;
		return Math.max(DESCENT_LAST, DESCENT_SPEED * Math.max(0.0D, above) / 2.0D);
	}

	/** Vertical speed going down: eases from the current speed to the descent, as rising does. */
	public static double descentStep(double above, double current){
		double wanted = -descentSpeed(above);
		return current + Math.max(-LIFT_ACCEL, Math.min(LIFT_ACCEL, wanted - current));
	}

	/** A slow bob of the hover, blocks, so the caster does not hang like a statue. */
	public static double bob(int tick){
		return 0.12D * Math.sin(tick * 0.11D);
	}

	/**
	 * Ticks held. The game passes the time LEFT ({@code getMaxItemUseDuration} minus what was held), not the
	 * time used, to the item's use methods.
	 */
	public static int held(int maxUse, int remaining){
		return Math.max(0, Math.min(maxUse, maxUse - remaining));
	}

	public static double seconds(int ticks){
		return ticks / 20.0D;
	}

	public static boolean complete(int heldTicks){
		return heldTicks >= CHANNEL_TICKS;
	}

	/** How much of the spell goes off when the button is let go: 0 nothing, 1 all of it, between them the quick rain. */
	public static double power(int heldTicks){
		if (heldTicks < QUICK_TICKS) return 0.0D;
		return Math.min(1.0D, heldTicks / (double)CHANNEL_TICKS);
	}

	/** The tick after the cast at which the giant lands. */
	public static int impactTick(boolean infinite){
		return IMPACT_TICK + (infinite ? INFINITY_LATE : 0);
	}

	/** Ticks the burst of the swords in the ground takes to reach somebody that far from where it begins. */
	public static int burstDelay(double distance){
		return (int)Math.round(Math.max(0.0D, distance) / BURST_SPEED);
	}

	/**
	 * Where the giant is aimed one tick later: from the place it has now towards the one the caster looks at, no faster
	 * than {@link #STEER_STEP} and never out of the field. {ahead, side}.
	 */
	public static double[] steer(double ahead, double side, double wantedAhead, double wantedSide){
		double da = Math.max(FIELD_NEAR, Math.min(FIELD_FAR, wantedAhead)) - ahead, ds = Math.max(-FIELD_SIDE, Math.min(FIELD_SIDE, wantedSide)) - side;
		double d = Math.sqrt(da * da + ds * ds), part = d <= STEER_STEP ? 1.0D : STEER_STEP / d;
		return new double[]{ahead + da * part, side + ds * part};
	}

	/** Blocks dug at that distance from the middle of the crater: a bowl with a ragged edge ({@code rough} is 0..1). */
	public static int craterDepth(double distance, double radius, double rough){
		if (radius <= 0.0D) return 0;
		double u = distance / (radius * (0.86D + 0.14D * rough));
		return u >= 1.0D ? 0 : (int)Math.round(radius * 0.42D * (1.0D - u * u) + 0.4D * rough);
	}

	public static long readyAt(long now, int seconds){
		return now + 20L * Math.max(0, seconds);
	}

	public static long ticksLeft(long readyAt, long now){
		return Math.max(0L, readyAt - now);
	}

	/** Whole seconds, rounded up, as minutes:seconds. */
	public static String clock(long ticks){
		long seconds = (Math.max(0L, ticks) + 19L) / 20L;
		return (seconds / 60) + ":" + (seconds % 60 < 10 ? "0" : "") + (seconds % 60);
	}

	/**
	 * Whether an item is in a list written as {@code mod:item}, {@code mod:item@meta} or {@code mod:*}, comma
	 * separated (names compared without regard to case).
	 */
	public static boolean listed(String list, String name, int meta){
		if (list == null || name == null) return false;
		for (String raw : list.split(",")){
			String entry = raw.trim();
			if (entry.length() == 0) continue;
			Integer wanted = null;
			int at = entry.lastIndexOf('@');
			if (at > 0){
				try {
					wanted = Integer.valueOf(entry.substring(at + 1).trim());
				} catch (NumberFormatException e){
					continue;
				}
				entry = entry.substring(0, at).trim();
			}
			boolean same = entry.endsWith(":*")
					? name.toLowerCase().startsWith(entry.substring(0, entry.length() - 1).toLowerCase())
					: name.equalsIgnoreCase(entry);
			if (same && (wanted == null || wanted.intValue() == meta)) return true;
		}
		return false;
	}

	/**
	 * What one target takes in all: the attack of every kind of sword, once each, times the multiplier, but never less
	 * than the minimum (a Golden spell) nor, when there is a maximum above 0, more than it.
	 */
	public static double total(double power, double multiplier, double minimum, double maximum){
		double total = Math.max(Math.max(0.0D, minimum), Math.max(0.0D, power) * Math.max(0.0D, multiplier));
		return maximum > 0 ? Math.min(total, maximum) : total;
	}

	/** The last blow of the golden giant: the same total as the rain, times the percent of the options. */
	public static double giantBlow(double total, double percent){
		return total * Math.max(0.0D, percent) / 100.0D;
	}

	/** One wave of the total. */
	public static double wave(double total){
		return total / WAVES;
	}

	/** A wave split into what armour and resistance reduce, and what goes through them: {normal, piercing}. */
	public static double[] split(double wave, double piercingPercent){
		double share = Math.max(0.0D, Math.min(100.0D, piercingPercent)) / 100.0D;
		return new double[]{wave * (1.0D - share), wave * share};
	}

	/** The tick after the cast at which wave k happens. */
	public static int waveTick(int k){
		return WAVE_FIRST + k * WAVE_STEP;
	}

	/** Which wave the power of the n-th kind of sword goes off in: once each, spread over the waves. */
	public static int powerWave(int swordIndex){
		return Math.floorMod(swordIndex, WAVES);
	}

	/** Whether a place is in the field: ahead and to the side of the caster, and within the height around the aimed point. */
	public static boolean inField(double ahead, double side, double y, double aimY){
		return ahead >= FIELD_NEAR && ahead <= FIELD_FAR && Math.abs(side) <= FIELD_SIDE && y >= aimY - BELOW && y <= aimY + ABOVE;
	}

	/** Whether a place is under the giant sword: within the radius of the aimed point, sideways, and within the height around it. */
	public static boolean inRadius(double dx, double dz, double y, double aimY, double radius){
		return dx * dx + dz * dz <= radius * radius && y >= aimY - BELOW && y <= aimY + ABOVE;
	}

	/** The strongest first, at most {@code limit} of them. */
	public static <T> List<T> strongest(List<T> items, Comparator<T> weakestFirst, int limit){
		List<T> sorted = new ArrayList<T>(items);
		Collections.sort(sorted, Collections.reverseOrder(weakestFirst));
		return new ArrayList<T>(sorted.subList(0, Math.min(Math.max(0, limit), sorted.size())));
	}

	/** Blows of the focused Arsenal on its boss, and the ticks between them: more than the second a boss may ignore. */
	public static final int FOCUS_BLOWS = 6, FOCUS_GAP = 21;

	public static int focusTick(int k){
		return WAVE_FIRST + k * FOCUS_GAP;
	}

	/** A chained creature that is this far from where it was held is pulled back (a step of walking is not). */
	public static boolean strayed(double dx, double dy, double dz){
		return dx * dx + dz * dz > 0.6D * 0.6D || dy > 0.6D;
	}

	/** What a sword of the rain strikes with (only how it looks). */
	public static final int PLAIN = 0, FIRE = 1, ICE = 2, LIGHTNING = 3;

	/** The element a sword's registry name speaks of, word by word: "OreSpawn:Slice" is not ice. */
	public static int elementByName(String name){
		String own = name.substring(name.indexOf(':') + 1);
		for (String word : own.split("[^A-Za-z]+|(?<=[a-z])(?=[A-Z])")){
			String w = word.toLowerCase(java.util.Locale.ROOT);
			if (w.matches("(fire|fiery|flam|blaz|inferno|magma|ember|phoenix).*|lava|solar|sun")) return FIRE;
			if (w.matches("(frost|froz|freez|glaci).*|ice|icy|snow")) return ICE;
			if (w.matches("(thunder|lightning|electr|tempest).*|storm|shock|volt")) return LIGHTNING;
		}
		return PLAIN;
	}

	/** The element a blade of this colour suggests: red and orange burn, blue freezes, yellow and violet strike. */
	public static int elementByColour(double red, double green, double blue){
		double most = Math.max(red, Math.max(green, blue)), least = Math.min(red, Math.min(green, blue));
		// greys and dark browns say nothing
		if (most < 120.0D || most - least < most * 0.3D) return PLAIN;
		double hue;
		if (most == red) hue = 60.0D * (green - blue) / (most - least);
		else if (most == green) hue = 60.0D * (blue - red) / (most - least) + 120.0D;
		else hue = 60.0D * (red - green) / (most - least) + 240.0D;
		if (hue < 0) hue += 360.0D;
		// a dim orange is leather or wood, not flame
		if (hue < 40.0D || hue >= 330.0D) return most < 150.0D ? PLAIN : FIRE;
		if (hue < 70.0D || hue >= 255.0D) return LIGHTNING;
		return hue >= 165.0D ? ICE : PLAIN;
	}
}
