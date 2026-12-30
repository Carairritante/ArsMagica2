package am2.bosses.orathion.fight;

import am2.bosses.AM2Boss;
import am2.bosses.magic.SpellElement;
import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.OrathionPose;
import am2.cinematics.server.CinematicServer;
import am2.cinematics.server.SessionController;
import am2.shield.ManaShieldWard;
import am2.worldgen.orathion.OrathionRealm;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The fight against Orathion, from his arrival to the moment he reaches for the planet. Whoever runs
 * the ritual (OrathionRun) makes one, calls {@link #tick()} once a tick and {@link #close()} at the end.
 * <p>
 * Three parts. The Laws: giant blows and rules written in the sky. The five Golden spells he took from
 * their masters. The blank page: all of it at once, and the black sphere. In each he calls back the
 * Guardians the player had beaten, in waves, and all ten together near the end.
 * <p>
 * He stands far from the disc, so he is hurt where he touches it: his hands, the runes, the light in his
 * chest while he is spent. Nobody dies here: who falls waits for a friend, and when all fall, he has won.
 */
public final class OrathionFight {
	public enum State { RUNNING, WON, LOST }

	/** What he forbids while a Law stands. */
	public enum Law { NONE, SILENCE, WEIGHT, MIRROR }

	/** Scenes before each part, in this order. The camera is theirs; he is the real one. */
	public static final String[] SCENES = {"orathion_luta_guardioes", "orathion_luta_douradas", "orathion_luta_pagina"};
	private static final List<OrathionFight> ALL = new ArrayList<OrathionFight>();

	/** One thing he does, from its warning to its end. */
	abstract static class Attack {
		final OrathionFight f;
		int age = -1;
		boolean over;

		Attack(OrathionFight f) {
			this.f = f;
		}

		abstract void tick();

		/** A blow on a limb of this attack. True when it was not a blow on him. */
		boolean struck(EntityOrathionLimb limb, EntityPlayer by, SpellElement element) { return false; }

		/** Whether nothing else may start meanwhile. */
		boolean alone() { return false; }

		boolean protectsRoute() { return false; }

		/** Taken away before its time: gives back what it holds. */
		void stop() {}
	}

	private static final class Fallen {
		int left = OrathionRules.FALLEN_TICKS, helped;
	}

	final WorldServer world;
	final int slot;
	final double cx;
	final EntityOrathion boss;
	final Random random = new Random();
	int time;

	private final UUID host;
	private final String[] scenes;
	private final boolean maySkip;
	private final OrathionEchoes echoes = new OrathionEchoes(this);
	private final List<Attack> attacks = new ArrayList<Attack>();
	private final Map<UUID, Fallen> fallen = new HashMap<UUID, Fallen>();
	/** Place in the last tick and smoothed step of each player: x, z, dx, dz. */
	private final Map<UUID, double[]> strides = new HashMap<UUID, double[]>();
	private final Map<UUID, Integer> hinted = new HashMap<UUID, Integer>();
	private final Map<UUID, Integer> struckAt = new HashMap<UUID, Integer>();
	private OrathionTactics tactics;
	private Attack lead;
	private int pending = OrathionTactics.NONE;
	private boolean pair;
	private int pendingSince;
	private double[] refuge;
	private UUID lastTarget;
	private final List<UUID> recentTargets = new ArrayList<UUID>();
	private EntityOrathionLimb core, resting;
	private int openSpan;
	private int phase, mages = 1, calm, open, wave, waveIn, lostIn = -1, lawIn, session = -1;
	private int lastLaw;
	private Law law = Law.NONE;
	private SpellElement lawElement = SpellElement.NONE;
	private boolean over, inScene, lastCall;

	/**
	 * @param scenes the JSON of the {@link #SCENES}
	 * @param maySkip whoever began has seen them before
	 */
	public OrathionFight(WorldServer world, int slot, UUID host, String[] scenes, boolean maySkip) {
		this.world = world;
		this.slot = slot;
		this.host = host;
		this.scenes = scenes;
		this.maySkip = maySkip;
		cx = OrathionRealm.centerX(slot) + .5D;
		boss = new EntityOrathion(world);
		boss.setLocationAndAngles(OrathionRealm.bossX(slot), OrathionRealm.bossY(), OrathionRealm.bossZ(), 0F, 0F);
		// a limb is found from far away: its box is wider than the game expects of a creature
		World.MAX_ENTITY_RADIUS = Math.max(World.MAX_ENTITY_RADIUS, 9D);
	}

	/** Puts him in the world and begins. */
	public void start() {
		ALL.add(this);
		countMages();
		boss.encounterHealth(boss.getMaxHealth());
		world.spawnEntityInWorld(boss);
		core = limb(null, EntityOrathionLimb.Kind.CORE, 0, 0, 0, 0, 0);
		enter(1);
	}

	/** A body left here by a scene, or by a game that closed in the middle of a fight. */
	private void clearStrays() {
		for (Object o : new ArrayList<Object>(world.loadedEntityList))
			if (o instanceof EntityOrathion && o != boss && Math.abs(((EntityOrathion)o).posX - cx) < 200D) ((EntityOrathion)o).setDead();
	}

	/** The fight a place belongs to, or null. */
	public static OrathionFight of(World world, double x) {
		if (ALL.isEmpty() || !OrathionRealm.isRealm(world)) return null;
		int slot = OrathionRealm.slotOf(x);
		for (OrathionFight f : ALL) if (f.slot == slot && f.world == world) return f;
		return null;
	}

	public boolean isOver() { return over; }

	/** Everything of the fight leaves the world, and the disc is whole again. Safe to call twice. */
	public void close() {
		if (over) return;
		over = true;
		ALL.remove(this);
		clear();
		if (core != null) core.setDead();
		boss.setDead();
		if (inScene) CinematicServer.INSTANCE.close(session);
		for (UUID id : new ArrayList<UUID>(fallen.keySet())) {
			EntityPlayerMP player = CinematicServer.find(id);
			if (player != null) rise(player, 1F);
		}
		fallen.clear();
		OrathionRealm.restore(world, slot);
	}

	// ---------------------------------------------------------------- the course of it

	public State tick() {
		if (over) return State.LOST;
		time++;
		if (inScene) return State.RUNNING;
		List<EntityPlayerMP> here = OrathionRealm.playersIn(slot);
		if (here.isEmpty()) return State.LOST;
		if (time % 40 == 0) countMages();
		if (time % 40 == 1) clearStrays();
		tickFallen(here);
		watchSteps(here);
		List<EntityPlayerMP> ready = standing();
		if (ready.isEmpty()) {
			if (lostIn < 0) lostIn = 50;
		} else lostIn = -1;
		if (lostIn >= 0 && --lostIn < 0) return State.LOST;
		moveCore();
		if (open > 0 && --open == 0) resting = null;
		echoes.tick(ready);
		for (Attack a : new ArrayList<Attack>(attacks)) {
			a.age++;
			if (!a.over) a.tick();
		}
		for (Iterator<Attack> it = attacks.iterator(); it.hasNext(); ) if (it.next().over) it.remove();
		if (boss.getHealth() <= boss.getMaxHealth() * OrathionRules.end(phase) + healthUnits(.5D)) {
			if (phase < 3) {
				enter(phase + 1);
				return State.RUNNING;
			}
			// he does not reach for the planet while one of the last ten still stands
			if (lastCall && echoes.count() == 0) return State.WON;
		}
		if (lostIn < 0) plan();
		tell();
		return State.RUNNING;
	}

	private void countMages() {
		int now = Math.max(1, OrathionRealm.playersIn(slot).size());
		if (time > 0 && now <= mages) return;   // who leaves does not make him weaker
		float share = time == 0 ? 1F : boss.getHealth() / boss.getMaxHealth();
		mages = now;
		boss.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(OrathionRules.life(mages));
		boss.encounterHealth(boss.getMaxHealth() * share);
	}

	int mages() { return mages; }

	private void enter(int next) {
		clear();
		OrathionRealm.restore(world, slot);
		for (UUID id : new ArrayList<UUID>(fallen.keySet())) {
			EntityPlayerMP player = CinematicServer.find(id);
			if (player != null) rise(player, .5F);
		}
		fallen.clear();
		phase = next;
		open = 0;
		tactics = new OrathionTactics(phase);
		lastTarget = null;
		recentTargets.clear();
		wave = 0;
		waveIn = 20;
		calm = 60;
		lawIn = 160;
		tell();
		EntityPlayerMP player = CinematicServer.find(host);
		if (player == null) return;
		inScene = true;
		double[] at = {OrathionRealm.centerX(slot), OrathionRealm.FLOOR_Y, 0};
		player.rotationYaw = 180F;
		session = CinematicServer.INSTANCE.playRitual(player, scenes[phase - 1], 60, at, new Between(phase));
	}

	/** The scene before a part of the fight. The real Orathion acts; everything else is gone and waits. */
	private final class Between implements SessionController {
		private final int part;
		private boolean skipped;

		Between(int part) {
			this.part = part;
		}

		@Override
		public Step tick(int age) {
			if (over || skipped) return Step.STOP;
			if (part == 1) {
				if (age == 14) boss.setPose(OrathionPose.CAST, 26);
			} else if (part == 2) {
				if (age == 6) boss.setPose(OrathionPose.EXHAUSTED, 16);
				if (age == 40) boss.setPose(OrathionPose.FIST, 18);
			} else {
				if (age == 4) boss.setPose(OrathionPose.EXHAUSTED, 14);
				if (age == 38) boss.setBare(true);
				if (age == 64) boss.setPose(OrathionPose.PULL_PLANET, 24);
			}
			return Step.ADVANCE;
		}

		@Override
		public void input(UUID player, int gate, int key, int tick) {}

		@Override
		public void left(UUID player) {
			if (host.equals(player)) skipped = true;
		}

		@Override
		public void admitted(EntityPlayerMP viewer) {}

		@Override
		public int gate() { return 0; }

		@Override
		public boolean practice() { return maySkip; }

		@Override
		public void closed(boolean completed) {
			inScene = false;
			if (over) return;
			if (part == 3) boss.setBare(true);
			boss.setPose(OrathionPose.IDLE, 20);
		}
	}

	/** Never the same Law twice in a row. */
	private Law nextLaw() {
		int next = lastLaw == 0 ? 1 + random.nextInt(3) : 1 + (lastLaw + random.nextInt(2)) % 3;
		lastLaw = next;
		return Law.values()[next];
	}

	/** Every attack, Guardian and Law goes away at once. */
	private void clear() {
		if (resting != null) resting.setDead();
		resting = null;
		open = openSpan = 0;
		for (Attack a : attacks) a.stop();
		attacks.clear();
		lead = null;
		pending = OrathionTactics.NONE;
		refuge = null;
		pair = false;
		pendingSince = 0;
		echoes.dismiss();
		endLaw();
		for (Object o : new ArrayList<Object>(world.loadedEntityList)) {
			if (!(o instanceof EntityOrathionLimb) || o == core) continue;
			EntityOrathionLimb part = (EntityOrathionLimb)o;
			if ((part.owner != null || part.getKind() == EntityOrathionLimb.Kind.REST)
					&& OrathionRealm.slotOf(part.posX) == slot) part.setDead();
		}
	}

	/** What everyone sees over the screen: part, Law, element, spent, Guardians standing. */
	private void tell() {
		boolean hand = resting != null && !resting.isDead;
		boss.setFight(phase | law.ordinal() << 2 | lawElement.ordinal() << 4 | Math.min(15, echoes.count()) << 9
				| CounterWindow.pack(open, openSpan, hand, hand && resting.here()));
	}

	// ---------------------------------------------------------------- what he does next

	private void plan() {
		int active = 0;
		boolean exclusive = false;
		for (Attack a : attacks) {
			if (a instanceof OrathionAttacks.Decree) continue;
			active++;
			exclusive |= a.alone();
		}
		if (active != 1 || (lead != null && lead.over)) lead = null;
		// Drain the current move before calling the ten. Even a burst to the phase floor
		// must pass through the call. An old rune must not hold up the transition.
		if (phase == 3 && !lastCall && boss.getHealth() <= boss.getMaxHealth() * OrathionRules.LAST_CALL) {
			if (active > 0 || open > 0) return;
			for (Attack a : attacks) a.stop();
			attacks.clear();
			pending = OrathionTactics.NONE;
			pair = false;
			refuge = null;
			lastCall = true;
			waveIn = -1;
			calm = 200;
			boss.setPose(OrathionPose.CAST, 20);
			OrathionShow.at(world, 0, OrathionShow.NAME, cx, OrathionRealm.FLOOR_Y, 0, OrathionAttacks.ALL_TEN);
			sound("fight.all_ten", 1F);
			echoes.dismiss();
			echoes.callAll();
			return;
		}

		// Timers can mature during an exclusive attack, but cannot interrupt it.
		if (waveIn > 0) waveIn--;
		if (waveIn == -2 && echoes.count() == 0) waveIn = 200;
		if (phase != 2 && law == Law.NONE && lawIn > 0) lawIn--;
		if (exclusive || echoes.count() > 4 || open > 0) return;
		if (pair && active == 0) {
			pair = false;
			openCounter(null, standing().size() == 1 ? CounterWindow.SOLO : CounterWindow.GROUP);
			boss.setPose(OrathionPose.EXHAUSTED, 12);
			return;
		}
		if (waveIn == 0) {
			if (active > 0) return;
			boss.setPose(OrathionPose.CAST, 16);
			echoes.call(phase, wave);
			calm = Math.max(calm, 70);
			waveIn = ++wave < OrathionEchoes.waves(phase) ? -2 : -1;
			return;
		}
		if (phase != 2 && law == Law.NONE && lawIn == 0) {
			attacks.add(new OrathionAttacks.Decree(this, nextLaw()));
			lawIn = phase == 1 ? 260 : 420;
			calm = Math.max(calm, 24);
			lead = null;
			return;
		}
		if (active > 0) {
			if (lead != null && fallen.isEmpty() && echoes.count() == 0) {
				int follow = tactics.follow(lead.age);
				if (follow != OrathionTactics.NONE) {
					lead = null;
					pair = true;
					attacks.add(move(follow));
				}
			}
			return;
		}
		if (calm > 0 && --calm > 0) return;
		List<EntityPlayerMP> players = standing();
		if (players.isEmpty()) return;
		if (pending == OrathionTactics.NONE) {
			pending = choose(players);
			pendingSince = time;
		}
		// Drawing the card is silent. Its warning and attack clock start only after approval.
		if (routeMove(pending)) {
			// An unreachable player (e.g. off the disc) must not stall a phase forever.
			if (time - pendingSince >= 200) {
				pending = OrathionTactics.NONE;
				calm = 24;
				return;
			}
			if (echoes.windingUp()) return;
			ArenaRoutes routes = floor();
			if (pending == OrathionTactics.ARSENAL) {
				for (EntityPlayerMP p : players) routes.player(p.posX, p.posZ);
				refuge = routes.shelter(random.nextDouble() * 2 * Math.PI, OrathionAttacks.FIRST_VOLLEY);
				if (refuge == null) return;
			} else {
				int warning = ArenaRoutes.gripWarning(players.size());
				for (EntityPlayerMP p : players) {
					double[] aim = onDisc(p.posX, p.posZ, 3D);
					if (!routes.escape(p.posX, p.posZ, aim[0], aim[1], warning)) return;
				}
			}
		} else if (pending <= OrathionTactics.GAZE && echoes.count() > 0) {
			// A short Guardian strike leads into the boss's telegraph, never both on the same beat.
			int gap = players.size() == 1 ? 24 : 14;
			if (echoes.sinceStrike() < gap) return;
		}
		boss.setPose(OrathionPose.IDLE, 16);
		calm = phase == 1 ? 34 : 24;
		lead = move(pending);
		attacks.add(lead);
		pending = OrathionTactics.NONE;
	}

	private static boolean routeMove(int id) {
		return id == OrathionTactics.ARSENAL || id == OrathionTactics.GRASP;
	}

	boolean protectRoute() {
		if (routeMove(pending) || open > 0) return true;
		for (Attack attack : attacks) if (attack.protectsRoute()) return true;
		return false;
	}

	boolean waitingForStrikeGap() {
		return pending >= 0 && pending <= OrathionTactics.GAZE;
	}

	ArenaRoutes floor() {
		ArenaRoutes routes = new ArenaRoutes(cx);
		echoes.markFloor(routes);
		return routes;
	}

	double[] takeShelter() {
		double[] result = refuge;
		refuge = null;
		return result;
	}

	int gripWarning() { return ArenaRoutes.gripWarning(standing().size()); }

	private int choose(List<EntityPlayerMP> players) {
		int high = 0;
		double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
		double minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
		for (EntityPlayerMP p : players) {
			if (p.posY > OrathionRealm.FLOOR_Y + 13D) high++;
			minX = Math.min(minX, p.posX);
			maxX = Math.max(maxX, p.posX);
			minZ = Math.min(minZ, p.posZ);
			maxZ = Math.max(maxZ, p.posZ);
		}
		boolean grouped = players.size() > 1 && Math.hypot(maxX - minX, maxZ - minZ) <= OrathionRules.FIST_RADIUS;
		return tactics.next(random, high * 2 > players.size(), grouped);
	}

	private Attack move(int pick) {
		if (pick >= OrathionTactics.STOP) return new OrathionAttacks.FullStop(this);
		return pick >= OrathionTactics.STORM ? OrathionAttacks.golden(this, pick - OrathionTactics.STORM)
				: OrathionAttacks.common(this, pick);
	}

	void add(Attack attack) { attacks.add(attack); }

	int phase() { return phase; }

	/** For testing and filming: one attack right now (OrathionCommand). */
	public void force(int which) {
		if (which >= 30) attacks.add(new OrathionAttacks.Decree(this, Law.values()[1 + (which - 30) % 3]));
		else if (which >= 20) attacks.add(new OrathionAttacks.FullStop(this));
		else attacks.add(which >= 10 ? OrathionAttacks.golden(this, which - 10) : OrathionAttacks.common(this, which));
	}

	/** A Golden spell of his failed: he pays, and is spent for a while with a hand on the disc. */
	void answered() {
		pair = false; // Spent already grants a longer opening.
		lose(OrathionRules.ANSWER_PRICE);
		for (Attack a : attacks) if (a instanceof OrathionAttacks.Spent && !a.over) return;
		attacks.add(new OrathionAttacks.Spent(this));
	}

	/** One shared target. All damage still goes through struck(), including the Laws and hit cooldown. */
	void openCounter(Attack owner, int ticks) {
		if (ticks <= open) return;
		if (resting != null) resting.setDead();
		resting = null;
		openSpan = open = ticks;
		List<EntityPlayerMP> ready = standing();
		double[][] positions = new double[ready.size()][2];
		for (int i = 0; i < ready.size(); i++) {
			positions[i][0] = ready.get(i).posX - cx;
			positions[i][1] = ready.get(i).posZ;
		}
		double[] at = CounterWindow.landing(positions, OrathionRealm.ARENA_RADIUS - .25D);
		if (at == null) return;
		int fall = CounterWindow.fall(ticks);
		EntityOrathionLimb hand = new EntityOrathionLimb(this, owner, EntityOrathionLimb.Kind.REST,
				cx + at[0], OrathionRealm.FLOOR_Y, at[1], fall, ticks - fall);
		if (world.spawnEntityInWorld(hand)) resting = hand;
	}

	boolean canHitRest(EntityOrathionLimb hand) {
		return hand == resting && !hand.isDead && open > 0 && !over && !inScene;
	}

	// ---------------------------------------------------------------- Laws

	void beginLaw(Law law, SpellElement element) {
		this.law = law;
		lawElement = element;
		OrathionShow.at(world, 0, OrathionShow.LAW, cx, OrathionRealm.FLOOR_Y, 0, law.ordinal(), element.ordinal());
		sound("fight.law" + law.ordinal(), 1F);
	}

	void endLaw() {
		law = Law.NONE;
		lawElement = SpellElement.NONE;
	}

	Law law() { return law; }

	// ---------------------------------------------------------------- blows on him

	EntityOrathionLimb limb(Attack owner, EntityOrathionLimb.Kind kind, double x, double y, double z, int warn, int stay) {
		EntityOrathionLimb limb = new EntityOrathionLimb(this, owner, kind, x, y, z, warn, stay);
		world.spawnEntityInWorld(limb);
		return limb;
	}

	/** The limbs of an attack that is over, except hands, which leave on their own. */
	void dismiss(Attack owner) {
		for (Object o : new ArrayList<Object>(world.loadedEntityList)) {
			if (o instanceof EntityOrathionLimb && ((EntityOrathionLimb)o).owner == owner) ((EntityOrathionLimb)o).setDead();
		}
	}

	private void moveCore() {
		if (core == null || core.isDead) core = limb(null, EntityOrathionLimb.Kind.CORE, 0, 0, 0, 0, 0);
		Vec3 c = boss.getCore();
		core.setPosition(c.xCoord, c.yCoord - core.height / 2, c.zCoord - 2D);
	}

	void magicHint(EntityPlayer by) {
		if (over || inScene || by.worldObj != world || OrathionRealm.slotOf(by.posX) != slot) return;
		Integer last = hinted.get(by.getUniqueID());
		if (last != null && time - last < 100) return;
		hinted.put(by.getUniqueID(), time);
		by.addChatMessage(new net.minecraft.util.ChatComponentTranslation("am2.orathion.magicOnly"));
	}

	void assist(EntityPlayer by, AM2Boss target) {
		if (over || inScene || !by.isEntityAlive() || by.worldObj != world || !standing().contains(by)
				|| !target.isEntityAlive() || by.getDistanceSqToEntity(target) > 36D || !by.canEntityBeSeen(target)) return;
		echoes.assist(target);
	}

	/** A player hit a limb. */
	boolean struck(EntityOrathionLimb limb, EntityPlayer by, DamageSource source, float amount) {
		if (over || inScene || fallen.containsKey(by.getUniqueID()) || !(amount > 0F) || Float.isInfinite(amount)) return false;
		if (!OrathionWeapons.spell(source)) {
			magicHint(by);
			return false;
		}
		SpellElement element = SpellElement.of(source);
		if (element == SpellElement.NONE) return false;
		if (limb.getKind() == EntityOrathionLimb.Kind.REST && (!canHitRest(limb) || !limb.here())) return false;
		Integer last = struckAt.get(by.getUniqueID());
		if (last != null && time - last < OrathionRules.HURT_PAUSE) return false;
		struckAt.put(by.getUniqueID(), time);
		double x = limb.posX, y = limb.posY + limb.height / 2, z = limb.posZ;
		if (limb.owner != null && limb.owner.struck(limb, by, element)) {
			OrathionShow.at(world, limb.getEntityId(), OrathionShow.HURT, x, y, z, 0);
			world.playSoundEffect(x, y, z, "arsmagica2:orathion.pierce", 2F, 1.1F + random.nextFloat() * .3F);
			return true;
		}
		if (law == Law.SILENCE && element == lawElement) {
			boss.encounterHealth(Math.min(boss.getMaxHealth(), boss.getHealth() + (float)healthUnits(Math.min(amount, OrathionRules.BLOW_CAP))));
			return false;
		}
		if (law == Law.MIRROR && element != SpellElement.NONE) {
			hurt(by, .08D);
			return false;
		}
		boolean bare = open > 0 || limb.getKind().hand();
		double took = OrathionRules.blow(amount, bare, echoes.count() > 0);
		lose(took);
		OrathionShow.at(world, limb.getEntityId(), OrathionShow.HURT, x, y, z, took);
		world.playSoundEffect(x, y, z, "arsmagica2:orathion.hurt", 3F, .95F + random.nextFloat() * .1F);
		return true;
	}

	private double healthUnits(double amount) {
		return OrathionRules.healthUnits(amount, mages, boss.getMaxHealth());
	}

	void lose(double amount) {
		if (inScene || phase < 1) return;
		boss.encounterHealth((float)OrathionRules.after(boss.getHealth(), healthUnits(amount), boss.getMaxHealth(), phase));
	}

	// ---------------------------------------------------------------- blows on the players

	/** Who can still fight, and be hit. */
	List<EntityPlayerMP> standing() {
		List<EntityPlayerMP> out = new ArrayList<EntityPlayerMP>();
		for (EntityPlayerMP p : OrathionRealm.playersIn(slot)) if (!fallen.containsKey(p.getUniqueID())) out.add(p);
		return out;
	}

	EntityPlayerMP nearest(double x, double z) {
		EntityPlayerMP best = null;
		double most = Double.MAX_VALUE;
		for (EntityPlayerMP p : standing()) {
			double d = p.getDistanceSq(x, p.posY, z);
			if (d < most) {
				most = d;
				best = p;
			}
		}
		return best;
	}

	/** Someone to aim at, or null. */
	EntityPlayerMP anyone() {
		List<EntityPlayerMP> all = standing();
		if (all.isEmpty()) return null;
		if (all.size() > 5) return raidTarget(all);
		recentTargets.clear();
		if (all.size() > 1 && lastTarget != null) {
			for (Iterator<EntityPlayerMP> it = all.iterator(); it.hasNext(); ) {
				if (lastTarget.equals(it.next().getUniqueID())) {
					it.remove();
					break;
				}
			}
		}
		EntityPlayerMP chosen = all.get(random.nextInt(all.size()));
		lastTarget = chosen.getUniqueID();
		return chosen;
	}

	/** Random among unmarked players first, then the least recently marked eligible one.
	 * A spread volley may have a smaller candidate list than the current team. */
	EntityPlayerMP raidTarget(List<EntityPlayerMP> eligible) {
		EntityPlayerMP chosen = null;
		int best = Integer.MAX_VALUE, ties = 0;
		for (EntityPlayerMP player : eligible) {
			UUID id = player.getUniqueID();
			int score = id.equals(lastTarget) ? recentTargets.size() : recentTargets.indexOf(id);
			if (score < best) {
				best = score;
				ties = 0;
			}
			if (score == best && random.nextInt(++ties) == 0) chosen = player;
		}
		if (chosen != null) {
			lastTarget = chosen.getUniqueID();
			recentTargets.remove(lastTarget);
			recentTargets.add(lastTarget);
		}
		return chosen;
	}

	/** Everyone standing in a circle on the disc, up to a height. Returns how many were hit. */
	int hurtCircle(double x, double z, double r, double tall, double share) {
		int hit = 0;
		for (EntityPlayerMP p : standing()) {
			double dx = p.posX - x, dz = p.posZ - z;
			if (dx * dx + dz * dz <= r * r && p.posY < OrathionRealm.FLOOR_Y + tall && p.posY > OrathionRealm.FLOOR_Y - 12 && hurt(p, share)) hit++;
		}
		return hit;
	}

	/**
	 * Takes a share of a player's whole health, whatever they wear. Only the Mana Shield stands in the way
	 * of it, and pays for it in mana. True when it hit.
	 */
	boolean hurt(EntityPlayer p, double share) {
		if (p.capabilities.disableDamage || fallen.containsKey(p.getUniqueID()) || p.getHealth() <= 0F) return false;
		float before = p.getHealth(), amount = (float)(p.getMaxHealth() * share);
		boolean shielded = ManaShieldWard.active(p);
		p.hurtResistantTime = 0;
		DamageSource source = new EntityDamageSource("orathion", boss).setDamageBypassesArmor().setDamageIsAbsolute().setMagicDamage();
		if (!p.attackEntityFrom(source, amount)) return shielded;
		if (!shielded && !fallen.containsKey(p.getUniqueID()) && p.getHealth() > before - amount) {
			if (before - amount > 0F) p.setHealth(before - amount);
			else fell(p);
		}
		return true;
	}

	static void push(EntityPlayer p, double x, double y, double z) {
		p.motionX = x;
		p.motionY = y;
		p.motionZ = z;
		p.velocityChanged = true;
		p.fallDistance = 0F;
	}

	/** Nobody dies in his place: they fall, and wait. */
	void fell(EntityPlayer p) {
		p.setHealth(1F);
		p.extinguish();
		if (fallen.containsKey(p.getUniqueID())) return;
		fallen.put(p.getUniqueID(), new Fallen());
		if (p.ridingEntity != null) p.mountEntity(null);
		world.playSoundEffect(p.posX, p.posY, p.posZ, "arsmagica2:orathion.fight.fallen", 3F, 1F);
		OrathionShow.at(world, p.getEntityId(), OrathionShow.BREAK, p.posX, p.posY + 1D, p.posZ, 1D);
		boolean friends = !standing().isEmpty();
		p.addChatMessage(new net.minecraft.util.ChatComponentTranslation(friends ? "am2.orathion.fallen" : "am2.orathion.fallen.alone"));
	}

	private void rise(EntityPlayer p, float share) {
		fallen.remove(p.getUniqueID());
		p.removePotionEffect(Potion.moveSlowdown.id);
		p.removePotionEffect(Potion.jump.id);
		p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * share));
		OrathionShow.at(world, p.getEntityId(), OrathionShow.BREAK, p.posX, p.posY + 1D, p.posZ, 1D);
		world.playSoundEffect(p.posX, p.posY, p.posZ, "arsmagica2:orathion.fight.risen", 3F, 1F);
	}

	private void tickFallen(List<EntityPlayerMP> here) {
		for (EntityPlayerMP p : here) {
			Fallen f = fallen.get(p.getUniqueID());
			if (f == null) continue;
			p.setHealth(1F);
			if (time % 10 == 0) {
				p.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 30, 6, true));
				p.addPotionEffect(new PotionEffect(Potion.jump.id, 30, 200, true));
			}
			boolean helped = false;
			for (EntityPlayerMP friend : standing()) helped |= friend.getDistanceSqToEntity(p) < OrathionRules.HELP_RADIUS * OrathionRules.HELP_RADIUS;
			f.helped = helped ? f.helped + 1 : 0;
			if ((--f.left <= 0 || f.helped >= OrathionRules.HELP_TICKS) && !standing().isEmpty()) rise(p, .5F);
		}
	}

	// ---------------------------------------------------------------- small things the attacks use

	/** Heard across the disc. */
	void sound(String name, float pitch) {
		world.playSoundEffect(cx, OrathionRealm.FLOOR_Y + 20, -30D, (name.indexOf('.') < 0 ? "arsmagica2:orathion." : "arsmagica2:") + name, 8F, pitch);
	}

	void sound(String name, double x, double z, float pitch) {
		world.playSoundEffect(x, OrathionRealm.FLOOR_Y + 1, z, (name.indexOf('.') < 0 ? "arsmagica2:orathion." : "arsmagica2:") + name, 5F, pitch);
	}

	/**
	 * Where a player will be if they go on as in the last ticks, never further than the disc nor than a dash.
	 * Measured here, because the server keeps no speed of the players: they move themselves.
	 */
	double[] ahead(EntityPlayerMP p, double ticks, double margin) {
		if (p == null) return onDisc(cx, 0, margin);
		double[] s = strides.get(p.getUniqueID());
		if (s == null) return onDisc(p.posX, p.posZ, margin);
		double[] step = OrathionRules.lead(s[2], s[3], ticks);
		return onDisc(p.posX + step[0], p.posZ + step[1], margin);
	}

	private void watchSteps(List<EntityPlayerMP> here) {
		for (EntityPlayerMP p : here) {
			double[] s = strides.get(p.getUniqueID());
			if (s == null) strides.put(p.getUniqueID(), new double[]{p.posX, p.posZ, 0, 0});
			else {
				double dx = p.posX - s[0], dz = p.posZ - s[1];
				// a step through the void is not a direction
				if (dx * dx + dz * dz > 9D) dx = dz = 0;
				s[2] += (dx - s[2]) * .25D;
				s[3] += (dz - s[3]) * .25D;
				s[0] = p.posX;
				s[1] = p.posZ;
			}
		}
	}

	/** A place pulled back to the disc, this far from its edge. */
	double[] onDisc(double x, double z, double margin) {
		double dx = x - cx, far = Math.sqrt(dx * dx + z * z), most = OrathionRealm.ARENA_RADIUS - margin;
		return far <= most ? new double[]{x, z} : new double[]{cx + dx * most / far, z * most / far};
	}

	// ---------------------------------------------------------------- the rules of the game while it lasts

	boolean isFallen(EntityLivingBase e) { return fallen.containsKey(e.getUniqueID()); }

	boolean isEcho(EntityLivingBase e) { return echoes.has(e); }

	void echoFell(EntityLivingBase e) { echoes.fell(e); }
}
