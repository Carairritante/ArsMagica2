package am2.bosses.earth;

import am2.bosses.BossActions;
import am2.bosses.orathion.fight.ArenaRoutes;
import am2.bosses.EntityEarthGuardian;
import am2.bosses.magic.SpellElement;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.entities.EntitySpellEffect;
import am2.network.AMNetHandler;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The Earth Guardian's moves on the server: who is hurt, when and where. The times are in EarthRules. */
public final class EarthMoves {
	private static final class Wave {
		double x, y, z, reach;
		float damage;
		int age;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	private static final class Fissure {
		double x, y, z;
		double[][] lines;
		/** Ticks since the fist landed. */
		int age;
		/** How far each line runs: less when a wall stopped it. */
		double[] ends;
		boolean answered;
		/** The fist never landed. */
		boolean held;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	private static final class Stone {
		double x, y, z;
		int left;
	}

	/** The boulder it throws: straight, until it meets someone or the end of its way. */
	private static final class Boulder {
		double[] from, to;
		double length, gone;
		/** Whose magic sent it back at the Guardian, or null. */
		EntityLivingBase returned;
	}

	private final EntityEarthGuardian boss;
	private final List<Wave> waves = new ArrayList<Wave>();
	private final List<Fissure> fissures = new ArrayList<Fissure>();
	private final List<Stone> stones = new ArrayList<Stone>();
	private final List<Boulder> boulders = new ArrayList<Boulder>();
	private EntityLivingBase target;
	/** Meteor fist: where it jumps from and to. */
	private double[] from, to;
	private double height;
	private double aimX, aimY, aimZ;
	/** Meteor fist: where the target was in the last tick, and whether magic took it out of the way. */
	private double[] seen;
	private boolean escaped;
	/** Blows taken since it began to gather the boulder. */
	private int hurt;
	private int judgementReady;
	/** Whom it watches, where they were in the last tick, and how fast they go. The game's own last position of a player is already the new one when the Guardian thinks. */
	private EntityLivingBase watched;
	private double watchedX, watchedZ, paceX, paceZ;

	public void markFloor(ArenaRoutes routes) {
		for (Stone s : stones) routes.mark(s.x, s.z, EarthRules.RAIN_RADIUS, s.left, s.left);
	}

	public EarthMoves(EntityEarthGuardian boss){
		this.boss = boss;
	}

	public boolean judgementReady(){
		return judgementReady <= 0;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		from = to = null;
		hurt = 0;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		if (action == BossActions.JUDGEMENT) judgementReady = EarthRules.JUDGE_COOLDOWN;
		if (action == BossActions.LEAPING){
			sound("guardian.earth.charge", 2.0F, 1.25F);
			EarthShow.send(boss, EarthShow.CHARGE, boss.posX, boss.posY, boss.posZ, 1, EarthRules.LEAP_JUMP, 0);
		}
		if (action == BossActions.SMASH){
			sound("guardian.earth.charge", 2.0F, 1.0F);
			EarthShow.send(boss, EarthShow.CHARGE, boss.posX, boss.posY, boss.posZ, 0, EarthRules.SMASH_HIT, EarthRules.SMASH_RADIUS);
		}
		if (action == BossActions.FISSURE){
			sound("guardian.earth.charge", 2.0F, 1.0F);
			EarthShow.send(boss, EarthShow.CHARGE, boss.posX, boss.posY, boss.posZ, 1, EarthRules.FISSURE_HIT, 0);
		}
	}

	private void watch(){
		if (target == null || target != watched) paceX = paceZ = 0;
		else {
			paceX = EarthRules.pace(paceX, target.posX - watchedX);
			paceZ = EarthRules.pace(paceZ, target.posZ - watchedZ);
		}
		watched = target;
		if (target == null) return;
		watchedX = target.posX;
		watchedZ = target.posZ;
	}

	/** Whether there is room above to jump. */
	public boolean canLeap(){
		return room() >= 5.0D;
	}

	private double room(){
		World world = boss.worldObj;
		int x = MathHelper.floor_double(boss.posX), y = MathHelper.floor_double(boss.posY), z = MathHelper.floor_double(boss.posZ);
		int free = 0;
		while (free < 18 && !EarthShow.solid(world, x, y + free, z)) free++;
		return Math.min(12.0D, free - 5.0D);
	}

	/** Every tick, whatever it is doing. */
	public void tick(){
		if (judgementReady > 0) judgementReady--;
		waves();
		fissures();
		stones();
		boulders();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		watch();
		int tick = boss.getTicksInCurrentAction();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case STRIKE: strike(tick); break;
		case SMASH: smash(tick); break;
		case THROWING_ROCK: rock(tick); break;
		case LEAPING: leap(tick); break;
		case FISSURE: fissure(tick); break;
		case ROCK_RAIN: rain(tick); break;
		case JUDGEMENT: judgement(tick); break;
		default: break;
		}
		int length = EarthRules.length(boss.getCurrentAction());
		if (length > 0 && tick >= length) boss.finish();
	}

	/** It took a blow: enough of them break the boulder it is gathering. */
	public void struck(){
		if (boss.getCurrentAction() != BossActions.JUDGEMENT || boss.getTicksInCurrentAction() >= EarthRules.JUDGE_THROW) return;
		if (++hurt >= EarthRules.JUDGE_BREAK) shatter();
	}

	/** The boulder over its head breaks, and it reels. */
	private void shatter(){
		EarthShow.send(boss, EarthShow.SHATTER, boss.posX, boss.posY, boss.posZ);
		sound("guardian.earth.shatter", 3.0F, 1.25F);
		boss.setCurrentAction(BossActions.STAGGERED);
	}

	// ---------------------------------------------------------------- the magic that answers a move

	/** It reels, unless it is in the air or doing what nothing interrupts. */
	public void stun(){
		BossActions now = boss.getCurrentAction();
		if (now == BossActions.RISING || now == BossActions.ENRAGING || boss.getHealth() <= 0) return;
		if (now == BossActions.LEAPING && boss.getTicksInCurrentAction() >= EarthRules.LEAP_JUMP && boss.getTicksInCurrentAction() < EarthRules.LEAP_LAND) return;
		if (now == BossActions.JUDGEMENT && boss.getTicksInCurrentAction() < EarthRules.JUDGE_THROW) shatter();
		else boss.setCurrentAction(BossActions.STAGGERED);
	}

	/** The right magic met its move: it breaks plates and it reels. */
	private void answered(double x, double y, double z, SpellElement element){
		answered(x, y, z, element, 0);
	}

	private void answered(double x, double y, double z, SpellElement element, int frozen){
		EarthShow.send(boss, EarthShow.ANSWER, x, y, z, element.colour, frozen);
		boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.earth.shatter", 2.5F, 1.5F);
		stun();
		boss.crack(EarthRules.ANSWER);
	}

	/** Whether its fist is up to break the ground, and frost would hold it there. */
	public boolean freezable(){
		int tick = boss.getTicksInCurrentAction();
		return boss.getCurrentAction() == BossActions.SMASH && tick < EarthRules.SMASH_HIT || boss.getCurrentAction() == BossActions.FISSURE && tick < EarthRules.FISSURE_HIT;
	}

	/** Frost caught its fist in the air. */
	public void freeze(){
		double[] look = look();
		for (Fissure f : fissures) if (f.age < 0) f.held = true;
		answered(boss.posX + look[0], boss.posY + 5.0D, boss.posZ + look[1], SpellElement.FROST, boss.getCurrentAction() == BossActions.SMASH ? 2 : 1);
	}

	/** Dig, aimed along a look: breaks the boulder over its head, in its hands or in the air. */
	public boolean dig(double[] eye, double[] dir){
		if (boss.getHealth() <= 0) return false;
		if (boss.getCurrentAction() == BossActions.JUDGEMENT && boss.getTicksInCurrentAction() > 12 && boss.getTicksInCurrentAction() < EarthRules.JUDGE_THROW){
			double[] at = {boss.posX, boss.posY + EarthRules.JUDGE_UP, boss.posZ};
			if (EarthRules.passes(eye, dir, at, EarthRules.JUDGE_SIZE, EarthRules.DIG_REACH) >= 0){
				answered(at[0], at[1], at[2], SpellElement.EARTH);
				return true;
			}
		}
		if (boss.getCurrentAction() == BossActions.THROWING_ROCK && boss.getTicksInCurrentAction() >= EarthRules.ROCK_LIFT && boss.getTicksInCurrentAction() < EarthRules.ROCK_THROW){
			double[] at = {boss.posX, boss.posY + 4.8D, boss.posZ};
			if (EarthRules.passes(eye, dir, at, 2.4D, EarthRules.DIG_REACH) >= 0){
				impact(at[0], at[1], at[2], 0.2D);
				answered(at[0], at[1], at[2], SpellElement.EARTH);
				return true;
			}
		}
		for (Iterator<Boulder> it = boulders.iterator(); it.hasNext(); ){
			Boulder b = it.next();
			double[] at = EarthRules.arc(b.gone / b.length, b.from, b.to, 0);
			if (b.returned != null || EarthRules.passes(eye, dir, at, 2.0D, EarthRules.DIG_REACH) < 0) continue;
			it.remove();
			impact(at[0], at[1], at[2], 0.2D);
			answered(at[0], at[1], at[2], SpellElement.EARTH);
			return true;
		}
		return false;
	}

	/** The walls of magic around: their ends, and their height last. */
	private List<double[]> walls(){
		List<double[]> found = new ArrayList<double[]>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntitySpellEffect.class, boss.boundingBox.expand(40, 12, 40))){
			double[] ends = ((EntitySpellEffect)o).wallEnds();
			if (ends != null) found.add(new double[]{ends[0], ends[1], ends[2], ends[3], ((EntitySpellEffect)o).posY});
		}
		return found;
	}

	/** Whether a wall of magic stands between two points near a height. */
	private static boolean shielded(List<double[]> walls, double x, double y, double z, EntityLivingBase e){
		double dx = e.posX - x, dz = e.posZ - z, length = Math.hypot(dx, dz);
		if (length < 0.1D) return false;
		for (double[] w : walls){
			double at = EarthRules.meets(x, z, dx / length, dz / length, w);
			if (at >= 0 && at < length && Math.abs(w[4] - y) < 4.0D) return true;
		}
		return false;
	}

	/** A reflecting target takes nothing from a stone, and its reflection is spent. */
	private boolean reflects(EntityLivingBase e){
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		return true;
	}

	/** A stone goes back to who threw it. */
	private void sendBack(EntityLivingBase by){
		Boulder b = new Boulder();
		b.returned = by;
		b.from = new double[]{by.posX, by.boundingBox.minY + by.height * 0.6D, by.posZ};
		b.to = new double[]{boss.posX, boss.posY + 3.2D, boss.posZ};
		b.length = Math.max(1.0D, Math.sqrt((b.to[0] - b.from[0]) * (b.to[0] - b.from[0]) + (b.to[1] - b.from[1]) * (b.to[1] - b.from[1]) + (b.to[2] - b.from[2]) * (b.to[2] - b.from[2])));
		boulders.add(b);
		EarthShow.at(boss.worldObj, 0, EarthShow.ANSWER, b.from[0], b.from[1], b.from[2], SpellElement.ARCANE.colour);
		EarthShow.send(boss, EarthShow.BOULDER, b.from[0], b.from[1], b.from[2], b.to[0], b.to[1], b.to[2], b.length / EarthRules.ROCK_SPEED);
		boss.worldObj.playSoundEffect(b.from[0], b.from[1], b.from[2], "arsmagica2:guardian.earth.whoosh", 2.5F, 1.3F);
	}

	// ---------------------------------------------------------------- the moves

	private void rising(int tick){
		if (tick == 1){
			EarthShow.send(boss, EarthShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("guardian.earth.rise", 4.0F, 1.0F);
		}
		if (tick == EarthRules.RISE_ROAR) roar(0);
	}

	private void enraging(int tick){
		if (tick == 1){
			EarthShow.send(boss, EarthShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("guardian.earth.enrage", 4.0F, 1.0F);
		}
		if (tick == EarthRules.ENRAGE_BURST){
			roar(1);
			sound("guardian.earth.erupt", 4.0F, 1.0F);
			wave(boss.posX, boss.posY, boss.posZ, 12.0D, 4);
		}
	}

	/** Everyone near is pushed away. */
	private void roar(int power){
		EarthShow.send(boss, EarthShow.ROAR, boss.posX, boss.posY, boss.posZ, power);
		sound("guardian.earth.roar", 5.0F, power == 0 ? 1.0F : 0.82F);
		sound("guardian.earth.impact", 3.0F, 0.8F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 8.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.1D, 0.45D);
	}

	private void strike(int tick){
		if (tick < EarthRules.PUNCH_TWO) face(target, 16);
		if (tick == EarthRules.PUNCH_ONE - 3 || tick == EarthRules.PUNCH_TWO - 3) sound("guardian.earth.whoosh", 1.6F, 1.0F);
		// it steps in behind the first punch, so that the second one arrives
		if (tick > EarthRules.PUNCH_ONE + 2 && tick < EarthRules.PUNCH_TWO && target != null && target.getDistanceToEntity(boss) > 2.8D){
			double[] look = look();
			boss.moveEntity(look[0] * 0.28D, 0.0D, look[1] * 0.28D);
		}
		if (tick != EarthRules.PUNCH_ONE && tick != EarthRules.PUNCH_TWO) return;
		sound(boss.getAttackSound(), 4.0F, 1.0F);
		double[] look = look();
		EarthShow.send(boss, EarthShow.PUNCH, boss.posX + look[0] * 3.0D, boss.posY + 1.9D, boss.posZ + look[1] * 3.0D, look[0], look[1], tick == EarthRules.PUNCH_ONE ? 0 : 1);
		sound("guardian.earth.punch", 2.5F, tick == EarthRules.PUNCH_ONE ? 1.1F : 0.9F);
		for (EntityLivingBase e : near(boss.posX + look[0] * 2.4D, boss.posY + 1.0D, boss.posZ + look[1] * 2.4D, 2.9D, 3.0D))
			if (attack(e, tick == EarthRules.PUNCH_ONE ? 5 : 6)) push(e, boss.posX, boss.posZ, tick == EarthRules.PUNCH_ONE ? 0.35D : 0.95D, 0.25D);
	}

	private void smash(int tick){
		if (tick < EarthRules.SMASH_HIT - 4) face(target, 12);
		boolean again = boss.isEnraged() && tick == EarthRules.SMASH_HIT + EarthRules.SMASH_AGAIN;
		if (tick != EarthRules.SMASH_HIT && !again) return;
		double[] look = look();
		double x = boss.posX + look[0] * EarthRules.SMASH_AHEAD, z = boss.posZ + look[1] * EarthRules.SMASH_AHEAD, y = ground(x, boss.posY, z);
		if (again){
			sound("guardian.earth.erupt", 2.0F, 1.35F);
			EarthShow.send(boss, EarthShow.IMPACT, x, y, z, 0.24D);
			wave(x, y, z, 10.0D, 4);
			return;
		}
		impact(x, y, z, 0.55D);
		for (EntityLivingBase e : near(x, y, z, EarthRules.SMASH_RADIUS, 2.5D)) if (attack(e, 8)) lift(e, 1.0D);
		wave(x, y, z, 10.0D, 4);
	}

	private void rock(int tick){
		if (tick < EarthRules.ROCK_THROW) face(target, 20);
		if (tick == EarthRules.ROCK_LIFT) sound("guardian.earth.crack", 1.6F, 1.1F);
		if (tick != EarthRules.ROCK_THROW || target == null) return;
		sound("guardian.earth.whoosh", 2.0F, 0.7F);
		sound(boss.getAttackSound(), 4.0F, 1.0F);
		double[] look = look();
		Boulder b = new Boulder();
		b.from = new double[]{boss.posX + look[0] * 1.6D, boss.posY + 4.4D, boss.posZ + look[1] * 1.6D};
		double lead = 0.6D * target.getDistanceToEntity(boss) / EarthRules.ROCK_SPEED;
		double dx = target.posX + paceX * lead - b.from[0], dy = target.boundingBox.minY + target.height * 0.4D - b.from[1], dz = target.posZ + paceZ * lead - b.from[2];
		double far = 45.0D / Math.max(0.1D, Math.sqrt(dx * dx + dy * dy + dz * dz));
		b.to = new double[]{b.from[0] + dx * far, b.from[1] + dy * far, b.from[2] + dz * far};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(b.from[0], b.from[1], b.from[2]), Vec3.createVectorHelper(b.to[0], b.to[1], b.to[2]));
		if (block != null && block.hitVec != null) b.to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
		b.length = Math.sqrt((b.to[0] - b.from[0]) * (b.to[0] - b.from[0]) + (b.to[1] - b.from[1]) * (b.to[1] - b.from[1]) + (b.to[2] - b.from[2]) * (b.to[2] - b.from[2]));
		boulders.add(b);
		EarthShow.send(boss, EarthShow.BOULDER, b.from[0], b.from[1], b.from[2], b.to[0], b.to[1], b.to[2], b.length / EarthRules.ROCK_SPEED);
	}

	private void boulders(){
		List<EntityLivingBase> back = new ArrayList<EntityLivingBase>();
		for (Iterator<Boulder> it = boulders.iterator(); it.hasNext(); ){
			Boulder b = it.next();
			double before = b.gone / b.length;
			b.gone += EarthRules.ROCK_SPEED;
			double after = Math.min(1.0D, b.gone / b.length);
			double[] p = EarthRules.arc(before, b.from, b.to, 0), q = EarthRules.arc(after, b.from, b.to, 0);
			if (b.returned != null){
				if (after < 1.0D) continue;
				it.remove();
				impact(q[0], q[1], q[2], 0.35D);
				if (boss.getDistanceSq(q[0], boss.posY, q[2]) < 16.0D) answered(q[0], q[1], q[2], SpellElement.ARCANE);
				continue;
			}
			EntityLivingBase met = null;
			for (EntityLivingBase e : near(q[0], q[1], q[2], EarthRules.ROCK_SPEED + 2.0D, 4.0D))
				if (e.boundingBox.expand(0.7D, 0.7D, 0.7D).calculateIntercept(Vec3.createVectorHelper(p[0], p[1], p[2]), Vec3.createVectorHelper(q[0], q[1], q[2])) != null
						&& (met == null || e.getDistanceSq(p[0], p[1], p[2]) < met.getDistanceSq(p[0], p[1], p[2]))) met = e;
			if (met == null && after < 1.0D) continue;
			it.remove();
			if (met != null) q = new double[]{met.posX, met.boundingBox.minY, met.posZ};
			if (met != null && reflects(met)){
				impact(q[0], q[1], q[2], 0.2D);
				back.add(met);
				continue;
			}
			impact(q[0], q[1], q[2], 0.3D);
			// it breaks: whoever is beside it is hurt too, but less
			for (EntityLivingBase e : near(q[0], q[1], q[2], 2.2D, 2.5D)) if (attack(e, e == met ? 10 : 5)) push(e, b.from[0], b.from[2], 0.7D, 0.35D);
		}
		for (EntityLivingBase e : back) sendBack(e);
	}

	private void leap(int tick){
		if (tick < EarthRules.LEAP_JUMP) face(target, 20);
		if (tick == EarthRules.LEAP_JUMP){
			from = new double[]{boss.posX, boss.posY, boss.posZ};
			to = landing();
			height = Math.max(3.0D, room());
			seen = null;
			escaped = false;
			EarthShow.send(boss, EarthShow.LEAP, from[0], from[1], from[2], to[0], to[1], to[2], height);
			EarthShow.send(boss, EarthShow.AIM, to[0], to[1], to[2], EarthRules.LEAP_RADIUS, EarthRules.LEAP_LAND - tick);
			EarthShow.send(boss, EarthShow.IMPACT, from[0], from[1], from[2], 0.25D);
			sound("guardian.earth.whoosh", 2.5F, 0.6F);
		}
		if (from == null) return;
		if (tick <= EarthRules.LEAP_LAND){
			double[] at = EarthRules.leap(tick, from, to, height);
			boss.setPosition(at[0], at[1], at[2]);
			boss.motionX = boss.motionY = boss.motionZ = 0;
			boss.fallDistance = 0;
			boss.turnTo(to[0], to[2], 20);
			if (target != null){
				// a step of more than three blocks is no step
				if (seen != null && Math.hypot(target.posX - seen[0], target.posZ - seen[1]) > 3.0D) escaped = true;
				seen = new double[]{target.posX, target.posZ};
			}
		}
		if (tick == EarthRules.LEAP_FALL) sound("guardian.earth.whoosh", 3.0F, 1.2F);
		if (tick == EarthRules.LEAP_LAND){
			impact(to[0], to[1], to[2], 1.0D);
			boolean hit = false;
			for (EntityLivingBase e : near(to[0], to[1], to[2], EarthRules.LEAP_RADIUS, 2.5D)){
				hit |= e == target;
				if (attack(e, 12)) push(e, to[0], to[2], 0.6D, 0.9D);
			}
			wave(to[0], to[1], to[2], 12.0D, 5);
			// its fist is stuck in the ground, and whoever flew or teleported away has the time to strike
			boolean flew = target != null && target.posY > to[1] + 2.5D && (target.isPotionActive(BuffList.flight.id) || target.isPotionActive(BuffList.levitation.id));
			if (!hit && target != null && (escaped || flew)) answered(to[0], to[1] + 1.0D, to[2], SpellElement.WIND);
		}
	}

	/** On the ground under the target, or where it stands when it would not fit there. */
	private double[] landing(){
		if (target != null && target.getDistanceSqToEntity(boss) < 900.0D){
			double x = target.posX, z = target.posZ, y = EarthShow.ground(boss.worldObj, x, target.posY, z, 2, 12);
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
			if (EarthShow.solid(boss.worldObj, bx, by - 1, bz) && !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz)) return new double[]{x, y, z};
		}
		return new double[]{boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ};
	}

	private void fissure(int tick){
		if (tick < EarthRules.FISSURE_AIM) face(target, 20);
		if (tick == EarthRules.FISSURE_AIM){
			double[] look = target == null ? look() : unit(target.posX - boss.posX, target.posZ - boss.posZ);
			Fissure f = new Fissure();
			f.x = boss.posX + look[0] * 1.8D;
			f.z = boss.posZ + look[1] * 1.8D;
			f.y = ground(f.x, boss.posY, f.z);
			f.age = tick - EarthRules.FISSURE_HIT;
			f.lines = new double[boss.isEnraged() ? 3 : 1][];
			f.ends = new double[f.lines.length];
			Arrays.fill(f.ends, EarthRules.FISSURE_LENGTH + 1.0D);
			for (int i = 0; i < f.lines.length; i++){
				double a = Math.toRadians(EarthRules.FISSURE_FAN) * ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1), c = Math.cos(a), s = Math.sin(a);
				f.lines[i] = new double[]{look[0] * c - look[1] * s, look[0] * s + look[1] * c};
				EarthShow.send(boss, EarthShow.FISSURE, f.x, f.y, f.z, f.lines[i][0], f.lines[i][1], EarthRules.FISSURE_HIT - tick);
			}
			fissures.add(f);
		}
		if (tick == EarthRules.FISSURE_HIT){
			double[] look = look();
			impact(boss.posX + look[0] * 1.8D, ground(boss.posX, boss.posY, boss.posZ), boss.posZ + look[1] * 1.8D, 0.4D);
			sound("guardian.earth.crack", 3.0F, 0.9F);
		}
	}

	private void fissures(){
		for (Iterator<Fissure> it = fissures.iterator(); it.hasNext(); ){
			Fissure f = it.next();
			f.age++;
			if (f.held){
				it.remove();
				for (double[] line : f.lines) EarthShow.at(boss.worldObj, boss.getEntityId(), EarthShow.STOPPED, f.x, f.y, f.z, line[0], line[1], 0.0D);
				continue;
			}
			if (f.age > EarthRules.fissure(EarthRules.FISSURE_LENGTH) + 2){
				it.remove();
				continue;
			}
			if (f.age < EarthRules.FISSURE_WARNING) continue;
			double front = (f.age - EarthRules.FISSURE_WARNING) * EarthRules.FISSURE_SPEED;
			if (f.age % 4 == 0) boss.worldObj.playSoundEffect(f.x + f.lines[0][0] * front, f.y, f.z + f.lines[0][1] * front, "arsmagica2:guardian.earth.spike", 2.0F, 0.85F + 0.3F * boss.getRNG().nextFloat());
			boolean stopped = false;
			for (double[] w : walls()) for (int i = 0; i < f.lines.length && Math.abs(w[4] - f.y) < 4.0D; i++){
				double[] line = f.lines[i];
				double at = EarthRules.meets(f.x, f.z, line[0], line[1], w);
				if (at < 0 || at >= f.ends[i] || Math.abs(at - front) > EarthRules.FISSURE_SPEED * 1.5D) continue;
				f.ends[i] = at;
				stopped = true;
				EarthShow.at(boss.worldObj, boss.getEntityId(), EarthShow.STOPPED, f.x, f.y, f.z, line[0], line[1], at);
				impact(f.x + line[0] * at, f.y, f.z + line[1] * at, 0.3D);
			}
			if (stopped && !f.answered){
				f.answered = true;
				answered(boss.posX, boss.posY + 1.5D, boss.posZ, SpellElement.ARCANE);
			}
			for (EntityLivingBase e : near(f.x, f.y, f.z, EarthRules.FISSURE_LENGTH + 2.0D, 6.0D)){
				if (f.hit.contains(e.getEntityId())) continue;
				for (int i = 0; i < f.lines.length; i++){
					double[] line = f.lines[i];
					double along = (e.posX - f.x) * line[0] + (e.posZ - f.z) * line[1];
					if (along > f.ends[i] || along < -1.0D || along > EarthRules.FISSURE_LENGTH + 1.0D || Math.abs(along - front) > EarthRules.FISSURE_SPEED * 1.5D) continue;
					if (EarthRules.off(e.posX, e.posZ, f.x, f.z, line[0], line[1], EarthRules.FISSURE_LENGTH) > EarthRules.FISSURE_WIDTH + e.width / 2.0D) continue;
					double floor = ground(e.posX, f.y, e.posZ);
					if (e.boundingBox.minY > floor + 2.0D || e.boundingBox.minY < floor - 1.0D) continue;
					f.hit.add(e.getEntityId());
					if (attack(e, 9)) lift(e, 0.95D);
					break;
				}
			}
		}
	}

	private void rain(int tick){
		face(target, 10);
		if (tick == 4){
			EarthShow.send(boss, EarthShow.MONOLITHS, boss.posX, boss.posY, boss.posZ);
			sound("guardian.earth.raise", 3.0F, 1.0F);
		}
		int since = tick - EarthRules.RAIN_FIRST;
		if (since < 0 || since % EarthRules.RAIN_EVERY != 0 || since / EarthRules.RAIN_EVERY >= EarthRules.RAIN_COUNT || target == null) return;
		int number = since / EarthRules.RAIN_EVERY;
		double a = number * Math.PI * 2.0D / EarthRules.RAIN_COUNT;
		// one falls on the target, the next beside it: standing still is hit, running straight is too
		double lead = number % 3 == 1 ? 14.0D : number % 3 == 2 ? 7.0D : 0.0D, spread = number % 3 == 0 ? 0.0D : 2.0D;
		Stone stone = new Stone();
		stone.x = target.posX + paceX * lead + (boss.getRNG().nextDouble() - 0.5D) * 2 * spread;
		stone.z = target.posZ + paceZ * lead + (boss.getRNG().nextDouble() - 0.5D) * 2 * spread;
		stone.y = ground(stone.x, target.posY, stone.z);
		stone.left = EarthRules.RAIN_FLIGHT;
		stones.add(stone);
		EarthShow.send(boss, EarthShow.MONOLITH, boss.posX + Math.cos(a) * 4.0D, boss.posY + 6.0D, boss.posZ + Math.sin(a) * 4.0D, stone.x, stone.y, stone.z, EarthRules.RAIN_FLIGHT);
		EarthShow.send(boss, EarthShow.AIM, stone.x, stone.y, stone.z, EarthRules.RAIN_RADIUS, EarthRules.RAIN_FLIGHT);
		sound("guardian.earth.whoosh", 1.6F, 0.9F + 0.04F * number);
	}

	private void stones(){
		for (Iterator<Stone> it = stones.iterator(); it.hasNext(); ){
			Stone s = it.next();
			if (--s.left > 0) continue;
			it.remove();
			impact(s.x, s.y, s.z, 0.3D);
			boolean returned = false;
			for (EntityLivingBase e : near(s.x, s.y, s.z, EarthRules.RAIN_RADIUS, 2.5D)) if (!returned && reflects(e)){
				returned = true;
				sendBack(e);
			}else if (attack(e, 8)) push(e, s.x, s.z, 0.5D, 0.5D);
		}
	}

	private void judgement(int tick){
		if (tick < EarthRules.JUDGE_AIM) face(target, 8);
		if (tick == 1){
			EarthShow.send(boss, EarthShow.GATHER, boss.posX, boss.posY, boss.posZ);
			sound("guardian.earth.gather", 4.0F, 1.0F);
		}
		if (tick == EarthRules.JUDGE_AIM){
			double[] look = look();
			aimX = target == null ? boss.posX + look[0] * 10.0D : target.posX;
			aimZ = target == null ? boss.posZ + look[1] * 10.0D : target.posZ;
			aimY = ground(aimX, target == null ? boss.posY : target.posY, aimZ);
			EarthShow.send(boss, EarthShow.AIM, aimX, aimY, aimZ, EarthRules.JUDGE_FAR, EarthRules.JUDGE_LAND - tick);
		}
		if (tick == EarthRules.JUDGE_THROW){
			EarthShow.send(boss, EarthShow.THROW, boss.posX, boss.posY + 9.0D, boss.posZ, aimX, aimY, aimZ, EarthRules.JUDGE_LAND - tick);
			sound("guardian.earth.whoosh", 4.0F, 0.45F);
			sound("guardian.earth.roar", 4.0F, 1.1F);
		}
		if (tick == EarthRules.JUDGE_LAND){
			impact(aimX, aimY, aimZ, 1.5D);
			boss.worldObj.playSoundEffect(aimX, aimY, aimZ, "arsmagica2:guardian.earth.judgement", 6.0F, 1.0F);
			for (EntityLivingBase e : near(aimX, aimY, aimZ, EarthRules.JUDGE_FAR, 6.0D))
				if (attack(e, Math.hypot(e.posX - aimX, e.posZ - aimZ) < EarthRules.JUDGE_NEAR ? 18 : 9)) push(e, aimX, aimZ, 1.2D, 0.9D);
			wave(aimX, aimY, aimZ, 18.0D, 5);
		}
	}

	// ---------------------------------------------------------------- the ring that runs on the ground

	private void wave(double x, double y, double z, double reach, float damage){
		Wave w = new Wave();
		w.x = x;
		w.y = y;
		w.z = z;
		w.reach = reach;
		w.damage = damage;
		waves.add(w);
		EarthShow.send(boss, EarthShow.WAVE, x, y, z, reach);
	}

	/** Whoever has their feet on the ground as it passes is hurt; whoever jumps is not. */
	private void waves(){
		for (Iterator<Wave> it = waves.iterator(); it.hasNext(); ){
			Wave w = it.next();
			double r = EarthRules.wave(++w.age);
			if (r > w.reach){
				it.remove();
				continue;
			}
			List<double[]> walls = null;
			for (EntityLivingBase e : near(w.x, w.y, w.z, r + 1.0D, 3.0D)){
				if (w.hit.contains(e.getEntityId()) || Math.abs(Math.hypot(e.posX - w.x, e.posZ - w.z) - r) > 0.8D) continue;
				if (e.boundingBox.minY > ground(e.posX, w.y, e.posZ) + 0.35D) continue;
				w.hit.add(e.getEntityId());
				if (walls == null) walls = walls();
				if (shielded(walls, w.x, w.y, w.z, e)) continue;
				if (attack(e, w.damage)) lift(e, 0.45D);
			}
		}
	}

	// ---------------------------------------------------------------- helpers

	private void impact(double x, double y, double z, double power){
		EarthShow.send(boss, EarthShow.IMPACT, x, y, z, power);
		boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.earth.impact", (float)(1.5D + 2.5D * power), (float)(1.25D - 0.35D * power));
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, name.indexOf(':') < 0 ? "arsmagica2:" + name : name, volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 3, 6);
	}

	private double[] look(){
		double yaw = Math.toRadians(boss.rotationYaw);
		return new double[]{-Math.sin(yaw), Math.cos(yaw)};
	}

	private double[] unit(double x, double z){
		double length = Math.hypot(x, z);
		return length < 0.01D ? look() : new double[]{x / length, z / length};
	}

	private void face(EntityLivingBase e, float most){
		if (e != null) boss.turnTo(e.posX, e.posZ, most);
	}

	/** Living things in a circle on the ground, the Guardian apart. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e == boss || e.isDead || e.getHealth() <= 0) continue;
			if (Math.hypot(e.posX - x, e.posZ - z) <= radius + e.width / 2.0D) found.add(e);
		}
		return found;
	}

	private boolean attack(EntityLivingBase e, float damage){
		return e.attackEntityFrom(DamageSources.causeDamage(DamageSources.DamageSourceTypes.PHYSICAL, boss, true), damage);
	}

	private void lift(EntityLivingBase e, double up){
		fling(e, 0, up, 0);
	}

	private void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, length = Math.max(0.3D, Math.hypot(dx, dz));
		fling(e, dx / length * away, up, dz / length * away);
	}

	private void fling(EntityLivingBase e, double x, double y, double z){
		if (e instanceof EntityPlayer){
			if (!((EntityPlayer)e).capabilities.disableDamage) AMNetHandler.INSTANCE.sendVelocityAddPacket(e.worldObj, e, x, y, z);
		}else e.addVelocity(x, y, z);
	}
}
