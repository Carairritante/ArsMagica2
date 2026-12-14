package am2.spell.telekinesis;

/**
 * Numbers of the Arcane Hand (Channel + Telekinesis): reach, weight, how a held thing follows the aim, and
 * the throw. Blocks and blocks per tick. Plain arithmetic, unit tested.
 */
public final class HandRules {
	public static final double BASE_RANGE = 16.0D, RANGE_PER_MODIFIER = 6.0D, MAX_RANGE = 40.0D;
	public static final double MIN_DISTANCE = 1.8D, WHEEL_STEP = 0.75D;
	/** Items and experience caught together around the one aimed at. */
	public static final double CLUSTER_RADIUS = 1.5D;
	public static final int CLUSTER_MAX = 16;
	/** A hand not heard from for this many ticks has let go, once its caster no longer holds the use button. */
	public static final int CHANNEL_GAP = 4;
	/** While the button is still held, silence this long is only a lagging game: the hand keeps its grip. */
	public static final int LAG_GAP = 40;
	/** After a throw the same channel waits this long before grabbing again. */
	public static final int AFTER_THROW = 15;
	/** Fastest a held thing is let go with. */
	public static final double LET_GO_MAX = 2.2D, THROW_MAX = 3.2D;

	// ------------------------------------------------------------------ projectiles

	/**
	 * The projectiles the hand takes, and how fast each flies when thrown back (a spell flies on at its own
	 * pace, never slower than this).
	 */
	public enum Shot {
		ARROW(3.0D), FIREBALL(1.0D), SMALL_FIREBALL(1.0D), SKULL(1.0D), SNOWBALL(1.6D), EGG(1.6D), POTION(1.2D), TNT(1.3D),
		SPELL(1.0D), MISSILE(1.0D), ROCK(1.5D);

		/** A spell in flight: limited in the hand and paid for by its strength. */
		public boolean magic(){
			return this == SPELL || this == MISSILE;
		}

		public final double speed;

		Shot(double speed){
			this.speed = speed;
		}
	}

	/** An empty hand catches what is coming at its caster inside this cone ahead (wider close by). */
	public static final double CATCH_RANGE = 7.0D, CATCH_CLOSE = 2.8D;
	private static final double CATCH_CONE = Math.cos(Math.toRadians(40)), CATCH_CLOSE_CONE = Math.cos(Math.toRadians(75));
	/** How many ticks of flight ahead are looked at, the slowest thing that counts as coming, and how near it must head. */
	private static final double CATCH_AHEAD = 2.5D, CATCH_SPEED = 0.12D, CATCH_MISS = 2.0D;
	/** Mana for catching one, and how far from the eyes it is then held. */
	public static final float CATCH_COST = 25.0F;
	public static final double CATCH_HOLD = 3.0D;

	/**
	 * Whether something flying should be caught: heading for the caster and about to be inside the cone.
	 *
	 * @param eye the caster's eyes; look a unit vector; at and motion the projectile, blocks per tick
	 */
	public static boolean incoming(double[] eye, double[] look, double[] at, double[] motion){
		double speed = Math.sqrt(motion[0] * motion[0] + motion[1] * motion[1] + motion[2] * motion[2]);
		if (speed < CATCH_SPEED) return false;
		double tx = eye[0] - at[0], ty = eye[1] - at[1], tz = eye[2] - at[2], away = Math.sqrt(tx * tx + ty * ty + tz * tz);
		// it comes from ahead: what is behind or beside the caster is not seen coming
		if (away > 0.5D && -(tx * look[0] + ty * look[1] + tz * look[2]) / away < CATCH_CLOSE_CONE) return false;
		// and it is on its way to the body, not leaving or passing by
		double nearing = tx * motion[0] + ty * motion[1] + tz * motion[2];
		if (nearing <= 0) return false;
		double when = nearing / (speed * speed), miss = Double.MAX_VALUE;
		for (double drop = 0; drop <= 1.0D; drop += 0.5D){
			double mx = at[0] + motion[0] * when - eye[0], my = at[1] + motion[1] * when - (eye[1] - drop), mz = at[2] + motion[2] * when - eye[2];
			miss = Math.min(miss, Math.sqrt(mx * mx + my * my + mz * mz));
		}
		if (miss > CATCH_MISS) return false;
		int steps = 1 + (int)(speed * CATCH_AHEAD / 0.25D);
		for (int i = 0; i <= steps; i++){
			double s = CATCH_AHEAD * i / steps;
			double x = at[0] + motion[0] * s - eye[0], y = at[1] + motion[1] * s - eye[1], z = at[2] + motion[2] * s - eye[2];
			double distance = Math.sqrt(x * x + y * y + z * z);
			if (distance > CATCH_RANGE) continue;
			double facing = distance < 0.3D ? 1 : (x * look[0] + y * look[1] + z * look[2]) / distance;
			if (facing >= CATCH_CONE || distance <= CATCH_CLOSE && facing >= CATCH_CLOSE_CONE) return true;
		}
		return false;
	}

	/** Speed of a projectile thrown back: its own, a fifth more per Velocity Added. */
	public static double shotSpeed(Shot shot, int velocityModifiers){
		return shot.speed * (1.0D + 0.2D * Math.max(0, Math.min(5, velocityModifiers)));
	}

	/** Longest the hand keeps a caught spell, so strong ones cannot be stored. */
	public static final int SPELL_HOLD_TICKS = 120;

	/** Mana to catch: the usual price, and for a spell a quarter of what casting it costs. */
	public static float catchCost(float spellMana){
		return CATCH_COST + Math.max(0, spellMana) * 0.25F;
	}

	/**
	 * Whether a caught spell may be sent back: none of its components is one that must only be put out.
	 *
	 * @param components class simple names of every component of the spell
	 * @param blocked class simple names, comma separated
	 */
	public static boolean mayReturn(Iterable<String> components, String blocked){
		if (blocked == null) return true;
		for (String name : blocked.split(","))
			for (String component : components)
				if (component.equalsIgnoreCase(name.trim())) return false;
		return true;
	}

	// ------------------------------------------------------------------ impacts

	/** Slower than this a thrown thing hurts nobody it touches. */
	public static final double HIT_SPEED = 0.4D;
	/** Most damage one impact does, modifiers included. */
	public static final float MOST_DAMAGE = 24.0F;

	/** A thrown creature hitting ground or wall. */
	public static float bodyDamage(double speed){
		return (float)Math.max(0, Math.min(10.0D, (speed - 0.45D) * 7.0D));
	}

	/** Who a thrown creature or player runs into: more for a big one. */
	public static float hitDamage(double speed, double volume){
		return speed < HIT_SPEED ? 0 : (float)(bodyDamage(speed) * Math.max(0.5D, Math.min(1.6D, 0.5D + volume * 0.4D)) + 1.0D);
	}

	/** Who a thrown block runs into: more for a fast and heavy one. */
	public static float blockDamage(double speed, double weight){
		return speed < HIT_SPEED ? 0 : (float)Math.min(12.0D, speed * (2.0D + 1.5D * weight));
	}

	/** The spell's Damage modifiers add in full to a hard hit, less to a soft one; nothing to no hit. */
	public static float withBonus(float damage, float bonus, double speed){
		if (damage <= 0) return 0;
		return (float)Math.min(MOST_DAMAGE, damage + Math.max(0, bonus) * Math.max(0, Math.min(1.0D, speed / 1.2D)));
	}

	// ------------------------------------------------------------------ blocks

	/** Blocks are only lifted in the first ticks of a press, so sweeping the aim around lifts nothing. */
	public static final int PRESS_TICKS = 3;
	/** Loose items this close to the aimed block are taken instead of it. */
	public static final double ITEM_PREFERENCE = 2.0D;
	/** Let go this close to where it came from, a block returns exactly there. */
	public static final double BLOCK_HOME_DISTANCE = 1.5D;
	/** Let go faster than this it was flung; a flung or thrown block breaks on hits faster than the other. */
	public static final double BLOCK_FLUNG_SPEED = 0.9D, BLOCK_BREAK_SPEED = 0.55D;

	/** The weight of a block on the scale of creature volumes: harder is heavier. */
	public static double blockWeight(float hardness){
		return Math.max(0.8D, Math.min(6.0D, 0.7D + Math.max(0, hardness) * 0.45D));
	}

	/**
	 * Plain full cubes only: nothing with contents, liquid, unbreakable or harder than allowed, and only the
	 * ordinary ways of drawing a cube (plain, log-like and quartz-like).
	 */
	public static boolean blockAllowed(boolean air, boolean liquid, boolean tileEntity, float hardness, double maxHardness,
			boolean fullCube, int renderType){
		if (air || liquid || tileEntity || !fullCube) return false;
		if (hardness < 0 || hardness > maxHardness) return false;
		return renderType == 0 || renderType == 31 || renderType == 39;
	}

	// ------------------------------------------------------------------ players

	/** Who the hand may hold: with PvP on and outside the caster's team, only who crouches, or nobody. */
	public enum PlayerMode {
		PVP, CONSENT, OFF;

		/** The config value; anything unknown counts as off, so a typo never opens it up. */
		public static PlayerMode parse(String text){
			for (PlayerMode mode : values())
				if (mode.name().equalsIgnoreCase(text == null ? "" : text.trim())) return mode;
			return OFF;
		}
	}

	/** How long after being let go until a player can be held again. A held player is never let go by time. */
	public static final int PLAYER_IMMUNITY_TICKS = 120;
	/** Jump presses that break free (the only way out besides the caster letting go), counted at most once every few ticks. */
	public static final int STRUGGLES = 8, STRUGGLE_GAP = 2;
	/** Touch: how long what is touched is held before it is thrown (Duration lengthens it), and how far in front of the eyes. */
	public static final int TOUCH_TICKS = 80, TIMED_MAX = 200;
	public static final double TOUCH_DISTANCE = 2.5D;
	/** How far round the aimed creature the Radius modifier reaches for more, and how many blocks out round a block. */
	public static double spreadRadius(int radiusModifiers){
		return 2.0D + 2.0D * Math.max(0, radiusModifiers);
	}

	public static int blockHalf(int radiusModifiers){
		return Math.max(0, Math.min(3, radiusModifiers));
	}

	/** The Colossus Hand holds this many creatures at once (AoE and Chain). */
	public static final int COLOSSUS_MAX = 24;

	/** Biggest maximum health the crush kills outright, from the caster's magic level and the Dismembering parts. */
	public static double crushLimit(int magicLevel, int dismemberingParts){
		return 8.0D + 0.45D * Math.max(0, magicLevel) + 6.0D * Math.max(0, dismemberingParts);
	}

	public static boolean crushKills(double maxHealth, int magicLevel, int dismemberingParts){
		return maxHealth <= crushLimit(magicLevel, dismemberingParts);
	}

	/** What a crush does to something too strong to kill at once. */
	public static float crushDamage(double maxHealth, int magicLevel){
		return (float)Math.max(0.25D * maxHealth, 6.0D + 0.2D * Math.max(0, magicLevel));
	}

	/** Mana for one crush: by the health of what is crushed. */
	public static float crushCost(double maxHealth){
		return (float)Math.max(5.0D, 0.5D * maxHealth);
	}

	/** A crushed player is hurt badly but never killed by it. */
	public static float spareLast(float damage, float health){
		return Math.max(0.0F, Math.min(damage, health - 1.0F));
	}

	/** Zone and Rune hold a creature in the air where it is; Wave and Wall shove it away. Each is renewed by the effect. */
	public static final int FIELD_TICKS = 30, RUNE_TICKS = 80, WAVE_TICKS = 20, WALL_TICKS = 8;
	public static final double FLOAT_RISE = 1.5D, FLOAT_LIFT = 0.06D, WAVE_SPEED = 0.7D, WALL_SPEED = 0.45D, SHOVE_MAX = 1.6D;

	/** Upward speed of a creature held in a zone: rises gently to a height above where it was caught, then hovers. */
	public static double floatLift(double risen){
		if (risen >= FLOAT_RISE) return 0.0D;
		return FLOAT_LIFT * (1.0D - risen / (FLOAT_RISE * 1.5D));
	}

	/** Speed of a shove: Velocity Added makes it stronger, never past the limit. */
	public static double shoveSpeed(double base, int velocityModifiers){
		return Math.min(SHOVE_MAX, base * (1.0D + 0.25D * Math.max(0, velocityModifiers)));
	}

	/** AoE lifts up to this many creatures for this long, held this far in front of the eyes; the net of hands softens a fall. */
	public static final int AOE_MAX = 8, AOE_TICKS = 100;
	public static final double AOE_DISTANCE = 4.0D;

	/** How fast a fall is at this height, per tick, never more than the fastest one. */
	public static double fallSpeed(double fallDistance){
		return Math.min(3.5D, Math.sqrt(0.16D * Math.max(0, fallDistance)));
	}

	/** The upward push of the net of hands: most of the fall's speed. */
	public static double cushionPush(double fallDistance){
		return 0.85D * fallSpeed(fallDistance);
	}

	/** Hook (Projectile) and tractor (Beam): blocks per tick, how close they bring things, and how long each pull lasts. */
	public static final double HOOK_SPEED = 1.2D, BEAM_SPEED = 0.5D, HOOK_ARRIVE = 2.2D;
	/** A beam gives its pull every 10 ticks, so one pull outlasts that; a player is pulled for a while at most, then left alone. */
	public static final int HOOK_TICKS = 60, BEAM_HOLD = 12, HOOK_CHARGE_TICKS = 20, PLAYER_HOOK_MAX = 60, PLAYER_HOOK_COOL = 60;

	/** How fast a hook or tractor drags: heavier things slower, Velocity Added faster, never past what the hand can drag. */
	public static double hookSpeed(double base, double volume, int velocityModifiers){
		return Math.min(base * (1.0D + 0.25D * Math.max(0, velocityModifiers)), followSpeed(volume));
	}

	/** Mana for one pull of this many ticks: items are free, creatures by size, players more. */
	public static float hookCost(double volume, boolean item, int ticks, boolean player){
		return weightCost(volume, item) * ticks * (player ? PLAYER_COST : 1.0F);
	}

	/** A held player costs this many times the mana of a creature of the same size. */
	public static final float PLAYER_COST = 2.5F;
	/** Fastest a player is thrown or let go with. */
	public static final double PLAYER_THROW_MAX = 1.8D;
	/** Blocks away from the hand's goal from which the server corrects a held player, and gives up. */
	public static final double STRAY_SOFT = 3.0D, STRAY_HARD = 10.0D;
	public static final int STRAY_SOFT_TICKS = 15, STRAY_HARD_TICKS = 30;

	public static boolean playerAllowed(PlayerMode mode, boolean serverPvp, boolean sameTeam, boolean crouching){
		if (mode == PlayerMode.PVP) return serverPvp && !sameTeam;
		return mode == PlayerMode.CONSENT && crouching;
	}

	/** Damage when a thrown player hits ground or wall, from the speed of the throw: moderate, at most 4 hearts. */
	public static float impactDamage(double throwSpeed){
		return (float)Math.max(0, Math.min(8.0D, (throwSpeed - 0.8D) * 6.0D));
	}

	private HandRules(){}

	/** Whether the cast is over: silent since too long for the button being held or not. */
	public static boolean silent(long ticks, boolean stillUsing){
		return ticks < 0 || ticks > LAG_GAP || ticks > CHANNEL_GAP && !stillUsing;
	}

	public static double range(int rangeModifiers){
		return Math.min(MAX_RANGE, BASE_RANGE + RANGE_PER_MODIFIER * Math.max(0, rangeModifiers));
	}

	/** The holding distance after turning the wheel. */
	public static double wheel(double distance, int notches, double range){
		return Math.max(MIN_DISTANCE, Math.min(range, distance + WHEEL_STEP * Math.max(-8, Math.min(8, notches))));
	}

	/** Size as weight: the volume of the body in blocks. */
	public static double volume(double width, double height){
		return Math.max(0, width * width * height);
	}

	/** Mana per tick on top of the spell's own cost: nearly nothing for items, more for big creatures. */
	public static float weightCost(double volume, boolean item){
		return item ? 0.0F : (float)(0.8D * Math.min(volume, 10.0D));
	}

	/** The fastest the hand can drag something of this weight. */
	public static double followSpeed(double volume){
		return 2.0D / (1.0D + 0.14D * volume);
	}

	/**
	 * One tick of holding: the thing is pulled towards the goal like on a spring, heavier ones lagging.
	 *
	 * @param centre middle of the thing; goal where the hand wants it; motion its velocity
	 * @return its new velocity
	 */
	public static double[] pull(double[] centre, double[] goal, double[] motion, double volume){
		double[] wish = {(goal[0] - centre[0]) * 0.45D, (goal[1] - centre[1]) * 0.45D, (goal[2] - centre[2]) * 0.45D};
		cap(wish, followSpeed(volume));
		// heavy things answer more slowly
		double answer = 0.75D / (1.0D + 0.09D * volume);
		return new double[]{motion[0] + (wish[0] - motion[0]) * answer, motion[1] + (wish[1] - motion[1]) * answer,
				motion[2] + (wish[2] - motion[2]) * answer};
	}

	/**
	 * Velocity of a throw: along the look, weaker for heavy things, plus part of the swing it had.
	 *
	 * @param look unit vector
	 */
	public static double[] throwVelocity(double[] look, double[] swing, double volume, int velocityModifiers){
		double power = 2.0D / (1.0D + 0.09D * volume) * (1.0D + 0.25D * Math.max(0, velocityModifiers));
		double[] v = {look[0] * power + swing[0] * 0.35D, look[1] * power + swing[1] * 0.35D, look[2] * power + swing[2] * 0.35D};
		cap(v, THROW_MAX);
		return v;
	}

	public static void cap(double[] v, double max){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		if (length > max){
			v[0] *= max / length;
			v[1] *= max / length;
			v[2] *= max / length;
		}
	}

	/** Held things ride a little above the aim point: grabbed off the ground they rise at once. */
	public static final double LIFT = 0.5D;

	/** Where the hand holds things: {@code distance} along the look from the eyes, lifted a little. */
	public static double[] goal(double[] eye, double[] look, double distance){
		return new double[]{eye[0] + look[0] * distance, eye[1] + look[1] * distance + LIFT, eye[2] + look[2] * distance};
	}

	/** Places of a handful of items around the goal: the first in the middle, the others in a loose ball. */
	public static double[] spread(int index){
		if (index <= 0) return new double[3];
		double y = 1 - 2 * ((index - 0.5D) / (CLUSTER_MAX - 1)), r = Math.sqrt(Math.max(0, 1 - y * y)), a = index * 2.399963D;
		return new double[]{0.55D * r * Math.cos(a), 0.4D * y, 0.55D * r * Math.sin(a)};
	}
}
