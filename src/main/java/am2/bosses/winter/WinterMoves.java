package am2.bosses.winter;

import am2.bosses.BossActions;
import am2.bosses.orathion.fight.ArenaRoutes;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.SpellElement;
import am2.buffs.BuffEffectEntangled;
import am2.buffs.BuffEffectFrostSlowed;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.entities.EntitySpellEffect;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The Winter Guardian's moves on the server: who is hurt, when and where. The times are in WinterRules. */
public final class WinterMoves {
	/** A fist away from its arm. It flies straight, and comes back with whoever it caught. */
	private static final class Fist {
		int side, age, drag;
		double[] at, dir;
		double left;
		boolean back;
		EntityLivingBase held;
		/** Where whoever it holds was in the last tick. */
		double[] seen;
		/** Someone's magic sent it back at the Guardian. */
		boolean returned;
	}

	/** A road of ice that grows along the ground. */
	private static final class Road {
		double x, y, z, dx, dz, end;
		float damage;
		int age;
		Set<Integer> hit;
	}

	private static final class Cut {
		double x, y, z, dx, dz, tilt, gone, end;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	private static final class Hail {
		double x, y, z;
		int left;
	}

	/** A ring of the glacier, on its way to the edge. */
	private static final class Ring {
		double x, y, z, gap;
		int age;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	/** A fist of the titan that is falling. */
	private static final class Slam {
		double x, y, z;
		boolean flash;
		int left;
	}

	/** What happens to the ground a little after a blow, so that not everything breaks in the same tick. */
	private static final class Ruin {
		final int kind;
		final double x, y, z, much, depth;
		int wait;

		Ruin(int kind, int wait, double x, double y, double z, double much, double depth){
			this.kind = kind;
			this.wait = wait;
			this.x = x;
			this.y = y;
			this.z = z;
			this.much = much;
			this.depth = depth;
		}
	}

	private static final int CRATER = 0, BALL = 1, FROST = 2, STAR = 3;

	private final EntityWinterGuardian boss;
	private final List<Ruin> ruins = new ArrayList<Ruin>();
	private final List<Fist> fists = new ArrayList<Fist>();
	private final List<Road> roads = new ArrayList<Road>();
	private final List<Cut> cuts = new ArrayList<Cut>();
	private final List<Hail> hail = new ArrayList<Hail>();
	private EntityLivingBase target;
	/** Where the target was in the last tick, and how far it goes in one: the game itself does not know that of a player here. */
	private EntityLivingBase followed;
	private double seenX, seenZ, goesX, goesZ;
	/** The charge: its way, how far is left of it, whom it met. */
	private double[] way;
	private double far;
	private final Set<Integer> met = new HashSet<Integer>();
	/** Absolute zero: its pillars, the heat it took while it gathers, and whom it froze. */
	private final List<double[]> pillars = new ArrayList<double[]>();
	private float warmed;
	private final List<EntityLivingBase> frozen = new ArrayList<EntityLivingBase>();
	private int zeroReady, moonReady;
	private final List<Ring> rings = new ArrayList<Ring>();
	private final List<Slam> slams = new ArrayList<Slam>();
	/** Where the glacier runs from, and the ways through its rings; where the moon falls. */
	private double[] source, gaps, moon;

	public void markFloor(ArenaRoutes routes) {
		for (Hail h : hail) routes.mark(h.x, h.z, WinterRules.HAIL_RADIUS, h.left, h.left);
	}

	public WinterMoves(EntityWinterGuardian boss){
		this.boss = boss;
	}

	public boolean zeroReady(){
		return zeroReady <= 0;
	}

	public boolean moonReady(){
		return moonReady <= 0;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		way = null;
		met.clear();
		warmed = 0;
		pillars.clear();
		moon = null;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		if (action == BossActions.DOMAIN) zeroReady = WinterRules.ZERO_COOLDOWN;
		if (action == BossActions.JUDGEMENT) moonReady = WinterRules.MOON_COOLDOWN;
		if (action != BossActions.STRIKE && action != BossActions.SMASH && action != BossActions.ENRAGING) show(WinterShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever it is doing. */
	public void tick(){
		if (zeroReady > 0) zeroReady--;
		if (moonReady > 0) moonReady--;
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		follow();
		fists();
		roads();
		cuts();
		hail();
		rings();
		slams();
		ruins();
		int tick = boss.getTicksInCurrentAction();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case STRIKE: strike(tick); break;
		case SMASH: smash(tick); break;
		case LAUNCHING: launch(tick); break;
		case RUNE_CUT: cut(tick); break;
		case CHARGE: charge(tick); break;
		case ROCK_RAIN: rain(tick); break;
		case DOMAIN: zero(tick); break;
		case FISSURE: glacier(tick); break;
		case JUDGEMENT: moon(tick); break;
		case THROWING_ROCK: titan(tick); break;
		default: break;
		}
		int length = WinterRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (length > 0 && tick >= length) boss.finish();
	}

	/** How fast the target runs. What a player's game tells comes unevenly, so it is a mean; a spell that carries them off is not running. */
	private void follow(){
		if (target == null || target != followed){
			followed = target;
			goesX = goesZ = 0;
		}else{
			double dx = target.posX - seenX, dz = target.posZ - seenZ;
			boolean ran = Math.hypot(dx, dz) < 1.5D;
			goesX += ((ran ? dx : 0) - goesX) * 0.3D;
			goesZ += ((ran ? dz : 0) - goesZ) * 0.3D;
		}
		if (target == null) return;
		seenX = target.posX;
		seenZ = target.posZ;
	}

	// ---------------------------------------------------------------- the magic that answers a move

	/** It took a blow of this element. */
	public void struck(SpellElement element){
		if (element == SpellElement.FIRE) for (Fist f : fists) if (f.held != null){
			// the ice of the fist melts, and whoever it held is free
			free(f, SpellElement.FIRE);
			return;
		}
		int tick = boss.getTicksInCurrentAction();
		if (boss.getCurrentAction() == BossActions.JUDGEMENT && tick < WinterRules.MOON_FALL && element != SpellElement.FROST){
			warmed += element == SpellElement.FIRE ? WinterRules.HEAT_FIRE : element == SpellElement.NONE ? 0.5F : 0.9F;
			if (warmed < WinterRules.MOON_BREAK) return;
			breakMoon();
			answered(boss.posX, boss.posY + 4.0D, boss.posZ, SpellElement.FIRE);
			return;
		}
		if (boss.getCurrentAction() != BossActions.DOMAIN || tick >= WinterRules.ZERO_FREEZE || element == SpellElement.FROST) return;
		warmed += element == SpellElement.FIRE ? WinterRules.HEAT_FIRE : element == SpellElement.NONE ? 0.5F : 0.9F;
		if (warmed < WinterRules.ZERO_BREAK) return;
		show(WinterShow.ZERO_ENDS, boss.posX, boss.posY, boss.posZ, 1);
		answered(boss.posX, boss.posY + 3.0D, boss.posZ, SpellElement.FIRE);
	}

	/** It reels, unless it is doing what nothing interrupts. */
	public void stun(){
		BossActions now = boss.getCurrentAction();
		if (now == BossActions.RISING || now == BossActions.ENRAGING || boss.getHealth() <= 0) return;
		if (now == BossActions.DOMAIN && boss.getTicksInCurrentAction() < WinterRules.ZERO_FREEZE && warmed < WinterRules.ZERO_BREAK) show(WinterShow.ZERO_ENDS, boss.posX, boss.posY, boss.posZ, 1);
		if (now == BossActions.JUDGEMENT && boss.getTicksInCurrentAction() < WinterRules.MOON_LAND) breakMoon();
		for (Fist f : fists) f.held = null;
		// an answer and the last of its ice may come together: it reels once
		if (now != BossActions.STAGGERED || boss.getTicksInCurrentAction() > 5) sound("stagger", 2.5F, 1.0F);
		boss.setCurrentAction(BossActions.STAGGERED);
	}

	/** The right magic met its move: its ice loses heat, and it reels. */
	private void answered(double x, double y, double z, SpellElement element){
		show(WinterShow.ANSWER, x, y, z, element.colour);
		boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.winter.shatter", 2.5F, 1.4F);
		stun();
		boss.heat(WinterRules.HEAT_ANSWER);
	}

	/** Whoever the fist holds gets away from it. */
	private void free(Fist f, SpellElement element){
		show(WinterShow.FREED, f.at[0], f.at[1], f.at[2], f.side, f.held.getEntityId());
		f.held = null;
		answered(f.at[0], f.at[1], f.at[2], element);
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

	/** How far along a line a wall of magic stands, or -1. A wall rises where its caster is, so whoever asks looks a little ahead: it must stop them before they touch the caster. */
	private double wall(double x, double y, double z, double dx, double dz, double from, double to){
		double nearest = -1;
		for (double[] w : walls()){
			double at = EarthRules.meets(x, z, dx, dz, w);
			if (at >= from && at <= to && Math.abs(w[4] - y) < 5.0D && (nearest < 0 || at < nearest)) nearest = at;
		}
		return nearest;
	}

	private boolean reflects(EntityLivingBase e){
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		return true;
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			show(WinterShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick != WinterRules.RISE_ROAR) return;
		show(WinterShow.NAME, boss.posX, boss.posY, boss.posZ);
		sound("roar", 5.0F, 1.0F);
		away(1.1D);
	}

	private void enraging(int tick){
		if (tick == 1){
			show(boss.isTitan() ? WinterShow.TITAN_GATHER : WinterShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			// they gather and burst in one sound
			sound(boss.isTitan() ? "titan" : "blizzard", 5.0F, 1.0F);
		}
		if (tick != WinterRules.ENRAGE_BURST) return;
		show(boss.isTitan() ? WinterShow.TITAN : WinterShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
		// the moon does not wait long
		if (boss.isTitan()) moonReady = 60;
		away(1.2D);
		if (boss.isTitan()){
			// the ground gives way under its weight
			ruins.add(new Ruin(CRATER, 0, boss.posX, floor(boss.posX, boss.posY, boss.posZ), boss.posZ, 6.0D, 1.6D));
			ruins.add(new Ruin(FROST, 2, boss.posX, floor(boss.posX, boss.posY, boss.posZ), boss.posZ, 8.0D, 0.55D));
		}
		star(boss.posX, boss.posY, boss.posZ, look(), 8, 5);
	}

	private void away(double much){
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 8.0D, 4.0D)) push(e, boss.posX, boss.posZ, much, 0.45D);
	}

	// ---------------------------------------------------------------- close

	private void strike(int tick){
		if (tick < WinterRules.STRIKE_TWO) face(target, 16);
		if (tick == WinterRules.STRIKE_ONE - 3 || tick == WinterRules.STRIKE_TWO - 3) sound("whoosh", 1.6F, 1.1F);
		if (tick > WinterRules.STRIKE_ONE + 2 && tick < WinterRules.STRIKE_TWO && target != null && target.getDistanceToEntity(boss) > 2.6D){
			double[] look = look();
			boss.moveEntity(look[0] * 0.30D, 0.0D, look[1] * 0.30D);
		}
		if (tick != WinterRules.STRIKE_ONE && tick != WinterRules.STRIKE_TWO) return;
		sound(boss.getAttackSound(), 4.0F, 1.0F);
		boolean first = tick == WinterRules.STRIKE_ONE;
		double[] look = look();
		for (EntityLivingBase e : near(boss.posX + look[0] * 2.2D, boss.posY + 1.0D, boss.posZ + look[1] * 2.2D, 2.9D, 3.0D))
			if (attack(e, 6)){
				chill(e, 60, 1);
				push(e, boss.posX, boss.posZ, first ? 0.3D : 0.9D, 0.25D);
			}
	}

	private void smash(int tick){
		if (tick < WinterRules.SMASH_HIT - 4) face(target, 12);
		if (tick == 1){
			show(WinterShow.HANDS, boss.posX, boss.posY, boss.posZ, WinterRules.SMASH_HIT, WinterRules.SMASH_REACH);
			sound("raise", 3.0F, 1.0F);
		}
		if (tick != WinterRules.SMASH_HIT) return;
		double[] look = look();
		double x = boss.posX + look[0] * 1.8D, z = boss.posZ + look[1] * 1.8D, y = floor(x, boss.posY, z);
		impact(x, y, z, 0.6D);
		sound(boss.getAttackSound(), 4.0F, 0.8F);
		for (EntityLivingBase e : near(x, y, z, WinterRules.SMASH_REACH, 3.5D)) if (attack(e, 8)){
			chill(e, 60, 1);
			fling(e, 0, 1.1D, 0);
		}
		if (boss.isTitan()) ruins.add(new Ruin(CRATER, 0, x, y, z, 2.8D, 1.0D));
		star(x, y, z, look, boss.isEnraged() ? 8 : 4, 4);
	}

	/** Roads of ice in a cross, as its shockwaves always ran, or in a star. */
	private void star(double x, double y, double z, double[] look, int count, float damage){
		Set<Integer> hit = new HashSet<Integer>();
		for (int i = 0; i < count; i++){
			double a = Math.PI * 2 * i / count, c = Math.cos(a), s = Math.sin(a);
			Road r = new Road();
			r.x = x;
			r.y = y;
			r.z = z;
			r.dx = look[0] * c - look[1] * s;
			r.dz = look[0] * s + look[1] * c;
			r.end = WinterRules.SPIKES_LENGTH;
			r.damage = damage;
			r.hit = hit;
			roads.add(r);
			show(WinterShow.SPIKES, x, y, z, r.dx, r.dz);
		}
		sound("spikes", 3.0F, 1.0F);
	}

	private void roads(){
		for (Iterator<Road> it = roads.iterator(); it.hasNext(); ){
			Road r = it.next();
			double before = r.age * WinterRules.SPIKES_SPEED, front = ++r.age * WinterRules.SPIKES_SPEED;
			double wall = wall(r.x, r.y, r.z, r.dx, r.dz, before, front);
			if (wall >= 0){
				show(WinterShow.SPIKES_STOP, r.x, r.y, r.z, r.dx, r.dz, wall);
				it.remove();
				continue;
			}
			if (front > r.end){
				it.remove();
				continue;
			}
			double px = r.x + r.dx * front, pz = r.z + r.dz * front;
			for (EntityLivingBase e : near(px, r.y, pz, WinterRules.SPIKES_WIDTH, 4.0D)){
				if (r.hit.contains(e.getEntityId())) continue;
				double floor = ground(e.posX, r.y, e.posZ);
				if (e.boundingBox.minY > floor + 1.1D || e.boundingBox.minY < floor - 1.0D) continue;
				r.hit.add(e.getEntityId());
				if (attack(e, r.damage)){
					chill(e, 60, 1);
					fling(e, 0, 0.55D, 0);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the fists that bring back

	private void launch(int tick){
		if (tick < WinterRules.LAUNCH_SECOND) face(target, 20);
		if (tick == 1) show(WinterShow.HANDS, boss.posX, boss.posY, boss.posZ, WinterRules.LAUNCH, 0);
		if (tick == 4) sound("charge", 2.0F, 1.2F);
		if (target == null) return;
		if (tick == WinterRules.LAUNCH) send(boss.hasLeftArm() ? 0 : 1);
		if (tick == WinterRules.LAUNCH_SECOND && boss.isEnraged() && boss.hasRightArm()) send(1);
	}

	private void send(int side){
		if (side == 0 ? !boss.hasLeftArm() : !boss.hasRightArm()) return;
		double[] look = look();
		double k = side == 0 ? 1.0D : -1.0D;
		Fist f = new Fist();
		f.side = side;
		// its left is on the right of whoever looks at it
		f.at = new double[]{boss.posX + look[0] * 1.6D + look[1] * k * 1.5D, boss.posY + 2.6D, boss.posZ + look[1] * 1.6D - look[0] * k * 1.5D};
		double lead = 0.6D * target.getDistanceToEntity(boss) / WinterRules.FIST_SPEED;
		double dx = target.posX + goesX * lead - f.at[0], dy = target.boundingBox.minY + target.height * 0.55D - f.at[1], dz = target.posZ + goesZ * lead - f.at[2];
		double length = Math.max(0.1D, Math.sqrt(dx * dx + dy * dy + dz * dz));
		f.dir = new double[]{dx / length, dy / length, dz / length};
		f.left = WinterRules.FIST_REACH;
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(f.at[0], f.at[1], f.at[2]), Vec3.createVectorHelper(f.at[0] + f.dir[0] * f.left, f.at[1] + f.dir[1] * f.left, f.at[2] + f.dir[2] * f.left));
		if (block != null && block.hitVec != null) f.left = Math.sqrt(block.hitVec.squareDistanceTo(f.at[0], f.at[1], f.at[2]));
		fists.add(f);
		boss.setArm(side, false);
		show(WinterShow.FIST, f.at[0], f.at[1], f.at[2], f.at[0] + f.dir[0] * f.left, f.at[1] + f.dir[1] * f.left, f.at[2] + f.dir[2] * f.left, side);
		sound("launch", 3.0F, 1.0F);
		sound(boss.getAttackSound(), 4.0F, 1.1F);
	}

	private void fists(){
		for (Fist f : new ArrayList<Fist>(fists)){
			f.age++;
			if (f.back) home(f);
			else out(f);
		}
	}

	private void turnBack(Fist f, EntityLivingBase held){
		f.back = true;
		f.held = held;
		f.drag = 0;
		f.seen = held == null ? null : new double[]{held.posX, held.posZ};
		show(WinterShow.FIST_BACK, f.at[0], f.at[1], f.at[2], f.side, held == null ? -1 : held.getEntityId());
	}

	private void out(Fist f){
		double step = Math.min(WinterRules.FIST_SPEED, f.left);
		double[] p = f.at, q = {p[0] + f.dir[0] * step, p[1] + f.dir[1] * step, p[2] + f.dir[2] * step};
		f.at = q;
		f.left -= step;
		double flat = Math.hypot(f.dir[0], f.dir[2]);
		double wall = flat < 0.01D ? -1 : wall(p[0], p[1], p[2], f.dir[0] / flat, f.dir[2] / flat, 0, step * flat + 1.6D);
		if (wall >= 0){
			impact(q[0], q[1] - 0.5D, q[2], 0.3D);
			turnBack(f, null);
			answered(q[0], q[1], q[2], SpellElement.ARCANE);
			return;
		}
		EntityLivingBase met = null;
		for (EntityLivingBase e : near(q[0], q[1], q[2], WinterRules.FIST_SPEED + 1.5D, 4.0D))
			if (e.boundingBox.expand(0.55D, 0.55D, 0.55D).calculateIntercept(Vec3.createVectorHelper(p[0], p[1], p[2]), Vec3.createVectorHelper(q[0], q[1], q[2])) != null
					&& (met == null || e.getDistanceSq(p[0], p[1], p[2]) < met.getDistanceSq(p[0], p[1], p[2]))) met = e;
		if (met != null && reflects(met)){
			f.returned = true;
			show(WinterShow.ANSWER, q[0], q[1], q[2], SpellElement.ARCANE.colour);
			sound("whoosh", 3.0F, 1.3F);
			turnBack(f, null);
			return;
		}
		if (met != null){
			boss.worldObj.playSoundEffect(q[0], q[1], q[2], "arsmagica2:guardian.winter.grab", 3.0F, 1.0F);
			if (!attack(met, 5)){
				turnBack(f, null);
				return;
			}
			ExtendedProperties his = ExtendedProperties.For(met);
			if (his != null && !(met instanceof EntityPlayer && ((EntityPlayer)met).capabilities.isCreativeMode)) his.deductMana(his.getMaxMana() * WinterRules.FIST_DRAIN);
			met.addPotionEffect(new PotionEffect(Potion.weakness.id, 60, 2));
			met.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 60, 2));
			chill(met, 70, 2);
			turnBack(f, met.isEntityAlive() ? met : null);
			return;
		}
		if (f.left > 0.01D) return;
		impact(q[0], q[1] - 0.3D, q[2], 0.35D);
		turnBack(f, null);
	}

	/** Back to its arm, and whoever it holds with it. */
	private void home(Fist f){
		double[] look = look();
		double tx = boss.posX + (f.held == null ? 0 : look[0] * 1.9D), ty = boss.posY + (f.held == null ? 2.6D : 1.2D), tz = boss.posZ + (f.held == null ? 0 : look[1] * 1.9D);
		double dx = tx - f.at[0], dy = ty - f.at[1], dz = tz - f.at[2], length = Math.sqrt(dx * dx + dy * dy + dz * dz), speed = f.held != null ? WinterRules.FIST_BACK : WinterRules.FIST_SPEED;
		if (length <= speed + 0.6D){
			arrive(f);
			return;
		}
		f.at = new double[]{f.at[0] + dx / length * speed, f.at[1] + dy / length * speed, f.at[2] + dz / length * speed};
		if (f.held == null) return;
		EntityLivingBase e = f.held;
		f.drag++;
		face(e, 20);
		if (e.isDead || e.getHealth() <= 0 || e.worldObj != boss.worldObj || f.drag > WinterRules.FIST_DRAG){
			if (!e.isDead) show(WinterShow.FREED, f.at[0], f.at[1], f.at[2], f.side, e.getEntityId());
			f.held = null;
			return;
		}
		// a step like that is a spell: Blink took them out of its hand
		if (Math.hypot(e.posX - f.seen[0], e.posZ - f.seen[1]) > 4.0D){
			free(f, SpellElement.WIND);
			return;
		}
		// Dispel took the cold from them, and its hand with it
		if (!e.isPotionActive(BuffList.frostSlowed.id)){
			free(f, SpellElement.ARCANE);
			return;
		}
		f.seen = new double[]{e.posX, e.posZ};
		e.fallDistance = 0;
		if (!(e instanceof EntityPlayer)) e.setPosition(f.at[0], f.at[1] - e.height * 0.5D, f.at[2]);
		else if (!((EntityPlayer)e).capabilities.disableDamage && e.getDistance(f.at[0], e.posY, f.at[2]) > 8.0D){
			// their own game pulls them (WinterEffects): this is for one that did not
			e.setPositionAndUpdate(f.at[0], ground(f.at[0], f.at[1], f.at[2]), f.at[2]);
			f.seen = new double[]{e.posX, e.posZ};
		}
	}

	private void arrive(Fist f){
		fists.remove(f);
		boss.setArm(f.side, true);
		show(WinterShow.FIST_HOME, f.at[0], f.at[1], f.at[2], f.side);
		sound("dock", 1.8F, 1.0F);
		if (f.returned){
			impact(boss.posX, boss.posY + 2.0D, boss.posZ, 0.4D);
			answered(boss.posX, boss.posY + 2.4D, boss.posZ, SpellElement.ARCANE);
			return;
		}
		if (f.held == null || f.held.isDead || f.held.getDistanceToEntity(boss) > 5.0D) return;
		// the other hand is waiting for them
		impact(f.held.posX, f.held.boundingBox.minY, f.held.posZ, 0.45D);
		f.held.hurtResistantTime = 0;
		if (attack(f.held, 8)) push(f.held, boss.posX, boss.posZ, 1.3D, 0.55D);
	}

	/** Its arms are whole again, wherever the fists were, and nothing of its moves is left in the air. */
	public void recall(){
		if (boss.getCurrentAction() == BossActions.JUDGEMENT && boss.getTicksInCurrentAction() < WinterRules.MOON_LAND) breakMoon();
		rings.clear();
		slams.clear();
		ruins.clear();
		fists.clear();
		boss.setArm(0, true);
		boss.setArm(1, true);
	}

	// ---------------------------------------------------------------- the cuts of cold

	private void cut(int tick){
		face(target, 14);
		int since = tick - WinterRules.CUT_FIRST, number = since / WinterRules.CUT_EVERY;
		if (since == -5) sound("charge", 1.6F, 1.6F);
		if (since < 0 || since % WinterRules.CUT_EVERY != 0 || number >= WinterRules.cuts(boss.isEnraged())) return;
		double[] look = target == null ? look() : unit(target.posX - boss.posX, target.posZ - boss.posZ);
		Cut c = new Cut();
		c.dx = look[0];
		c.dz = look[1];
		c.x = boss.posX + look[0] * 1.4D;
		c.z = boss.posZ + look[1] * 1.4D;
		c.y = ground(c.x, boss.posY, c.z);
		c.tilt = WinterRules.tilt(number, boss.isEnraged());
		c.end = WinterRules.CUT_LENGTH;
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(c.x, c.y + 1.6D, c.z), Vec3.createVectorHelper(c.x + c.dx * c.end, c.y + 1.6D, c.z + c.dz * c.end));
		if (block != null && block.hitVec != null) c.end = Math.max(1.0D, Math.hypot(block.hitVec.xCoord - c.x, block.hitVec.zCoord - c.z));
		cuts.add(c);
		show(WinterShow.CUT, c.x, c.y, c.z, c.dx, c.dz, c.tilt, c.end);
		sound("cut", 3.0F, 0.95F + 0.08F * number);
	}

	private void cuts(){
		for (Iterator<Cut> it = cuts.iterator(); it.hasNext(); ){
			Cut c = it.next();
			double before = c.gone;
			c.gone = Math.min(c.end, c.gone + WinterRules.CUT_SPEED);
			double wall = wall(c.x, c.y, c.z, c.dx, c.dz, before, c.gone + 1.2D);
			if (wall >= 0){
				show(WinterShow.CUT_STOP, c.x, c.y, c.z, c.dx, c.dz, wall);
				it.remove();
				continue;
			}
			double px = c.x + c.dx * c.gone, pz = c.z + c.dz * c.gone;
			for (EntityLivingBase e : near(px, c.y, pz, WinterRules.CUT_HALF + 1.0D, 6.0D)){
				double ex = e.posX - c.x, ez = e.posZ - c.z, along = ex * c.dx + ez * c.dz, aside = ex * -c.dz + ez * c.dx;
				if (c.hit.contains(e.getEntityId()) || along < before - 0.5D || along > c.gone + 0.5D) continue;
				double floor = ground(e.posX, c.y, e.posZ), low = e.boundingBox.minY - Math.min(floor, c.y + 1.0D);
				if (!WinterRules.cuts(c.tilt, aside, e.width / 2.0D, low, low + e.height)) continue;
				c.hit.add(e.getEntityId());
				if (!reflects(e) && attack(e, 7)){
					chill(e, 60, 1);
					fling(e, c.dx * 0.5D, 0.3D, c.dz * 0.5D);
				}
			}
			if (c.gone >= c.end) it.remove();
		}
	}

	// ---------------------------------------------------------------- the avalanche

	private void charge(int tick){
		if (tick < WinterRules.CHARGE_GO - 7) face(target, 20);
		if (tick == WinterRules.CHARGE_GO - 7){
			double[] look = target == null ? look() : unit(target.posX - boss.posX, target.posZ - boss.posZ);
			way = look;
			far = Math.min(WinterRules.CHARGE_MOST * WinterRules.CHARGE_SPEED, target == null ? 10.0D : target.getDistanceToEntity(boss) + 5.0D);
			boss.turnTo(boss.posX + look[0] * 5, boss.posZ + look[1] * 5, 360);
			show(WinterShow.CHARGE, boss.posX, boss.posY, boss.posZ, look[0], look[1], far, 7);
			sound("charge", 3.0F, 0.8F);
		}
		if (way == null || tick < WinterRules.CHARGE_GO || far <= 0) return;
		if (tick == WinterRules.CHARGE_GO) sound("avalanche", 4.0F, 1.0F);
		double step = Math.min(far, WinterRules.CHARGE_SPEED), x = boss.posX, z = boss.posZ;
		double wall = wall(x, boss.posY, z, way[0], way[1], 0, step + 2.8D);
		if (wall >= 0){
			far = 0;
			impact(x + way[0] * wall, boss.posY, z + way[1] * wall, 0.7D);
			answered(x + way[0] * wall, boss.posY + 1.5D, z + way[1] * wall, SpellElement.ARCANE);
			return;
		}
		boss.moveEntity(way[0] * step, 0.0D, way[1] * step);
		far -= step;
		for (EntityLivingBase e : near(boss.posX, boss.posY + 0.5D, boss.posZ, WinterRules.CHARGE_WIDTH, 3.0D)){
			if (!met.add(e.getEntityId()) || !attack(e, 10)) continue;
			chill(e, 60, 1);
			double side = (e.posX - x) * -way[1] + (e.posZ - z) * way[0] >= 0 ? 1 : -1;
			fling(e, way[0] * 0.7D - way[1] * side * 0.6D, 0.6D, way[1] * 0.7D + way[0] * side * 0.6D);
		}
		// something solid stopped it
		if (Math.hypot(boss.posX - x, boss.posZ - z) < step * 0.4D) far = 0;
		if (far <= 0){
			impact(boss.posX + way[0] * 1.5D, ground(boss.posX, boss.posY, boss.posZ), boss.posZ + way[1] * 1.5D, 0.5D);
			if (boss.isEnraged()) star(boss.posX, boss.posY, boss.posZ, way, 6, 4);
		}
	}

	// ---------------------------------------------------------------- the glacier

	/** The middle of the arena, or where it stands when there is none. */
	private double[] middle(){
		boolean closed = boss.getArena().isOpen();
		double x = closed ? boss.getArena().x() : boss.posX, z = closed ? boss.getArena().z() : boss.posZ;
		return new double[]{x, floor(x, boss.posY, z), z};
	}

	/** The ground there, or the floor of the arena over a hole in it: a sign at the bottom of a crater would not be seen, and the next crater would only go deeper. */
	private double floor(double x, double y, double z){
		double ground = ground(x, y, z);
		return boss.getArena().isOpen() ? Math.max(ground, boss.getArena().y()) : ground;
	}

	private void glacier(int tick){
		int count = WinterRules.rings(boss.phase()), every = WinterRules.ringsEvery(boss.phase());
		if (tick == 1){
			source = new double[]{boss.posX, floor(boss.posX, boss.posY, boss.posZ), boss.posZ};
			gaps = new double[count];
			double[] told = new double[count + 2];
			told[0] = count;
			told[1] = every;
			double at = target == null ? boss.getRNG().nextDouble() * Math.PI : Math.atan2(target.posZ - source[2], target.posX - source[0]);
			for (int i = 0; i < count; i++){
				// never where the target already is, and never too far to run to
				at += (boss.getRNG().nextBoolean() ? 1 : -1) * (0.65D + 0.35D * boss.getRNG().nextDouble());
				gaps[i] = told[i + 2] = at;
			}
			show(WinterShow.GLACIER, source[0], source[1], source[2], told);
			show(WinterShow.HANDS, boss.posX, boss.posY, boss.posZ, WinterRules.GLACIER_GO, 0);
			sound("glacier", 5.0F, 1.0F);
		}
		int since = tick - WinterRules.GLACIER_GO;
		if (source == null || since < 0 || since % every != 0 || since / every >= count) return;
		Ring r = new Ring();
		r.x = source[0];
		r.y = source[1];
		r.z = source[2];
		r.gap = gaps[since / every];
		rings.add(r);
		// only the first one flashes: the others come too soon after it
		burst(r.x, r.y, r.z, 0.9D, since == 0 ? 1.0D : 0.5D);
		boss.worldObj.playSoundEffect(r.x, r.y, r.z, "arsmagica2:guardian.winter.wave", 6.0F, 1.0F - 0.06F * (since / every));
	}

	private void rings(){
		for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ){
			Ring r = it.next();
			double front = 1.5D + ++r.age * WinterRules.GLACIER_SPEED;
			if (front > WinterRules.GLACIER_REACH){
				it.remove();
				continue;
			}
			freezeUnder(r, front);
			for (EntityLivingBase e : near(r.x, r.y, r.z, front + 2.0D, 8.0D)){
				double dx = e.posX - r.x, dz = e.posZ - r.z, off = Math.hypot(dx, dz);
				if (r.hit.contains(e.getEntityId()) || Math.abs(off - front) > WinterRules.GLACIER_THICK + e.width / 2.0D || off < 0.5D) continue;
				if (e.boundingBox.minY > ground(e.posX, r.y, e.posZ) + WinterRules.GLACIER_TALL) continue;
				r.hit.add(e.getEntityId());
				if (WinterRules.through(Math.atan2(dz, dx), r.gap) || wall(r.x, e.posY, r.z, dx / off, dz / off, 0, off + 1.5D) >= 0) continue;
				if (attack(e, 14)){
					chill(e, 80, 2);
					fling(e, dx / off * 0.9D, 0.8D, dz / off * 0.9D);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the moon of ice

	private void moon(int tick){
		if (tick < WinterRules.MOON_AIM) face(target, 6);
		if (tick == 1){
			moon = middle();
			show(WinterShow.MOON, moon[0], moon[1], moon[2]);
		}
		if (moon == null) return;
		if (tick == WinterRules.MOON_AIM){
			if (target != null) moon = new double[]{target.posX, floor(target.posX, target.posY, target.posZ), target.posZ};
			show(WinterShow.MOON_AIMS, moon[0], moon[1], moon[2], WinterRules.MOON_RADIUS, WinterRules.MOON_LAND - WinterRules.MOON_AIM);
		}
		// it falls and lands in one sound
		if (tick == WinterRules.MOON_FALL) boss.worldObj.playSoundEffect(moon[0], moon[1], moon[2], "arsmagica2:guardian.winter.moonfall", 8.0F, 1.0F);
		if (tick != WinterRules.MOON_LAND) return;
		show(WinterShow.MOON_ENDS, moon[0], moon[1], moon[2], 0);
		burst(moon[0], moon[1], moon[2], 1.6D, 1.0D);
		for (EntityLivingBase e : near(moon[0], moon[1], moon[2], WinterRules.MOON_RADIUS, 12.0D)){
			double off = Math.hypot(e.posX - moon[0], e.posZ - moon[2]);
			if (attack(e, off < WinterRules.MOON_HEART ? 26 : 16)){
				chill(e, 100, 2);
				push(e, moon[0], moon[2], 1.4D, 0.9D);
			}
		}
		// a great bowl made of smaller ones, then ice over all of it
		double x = moon[0], y = moon[1], z = moon[2];
		ruins.add(new Ruin(BALL, 0, x, y + 4.5D, z, 6.0D, 0));
		ruins.add(new Ruin(CRATER, 1, x, y, z, 5.5D, 4.0D));
		for (int i = 0; i < 7; i++) ruins.add(new Ruin(CRATER, 2 + i / 2, x + Math.cos(i * 0.898D) * 5.8D, y, z + Math.sin(i * 0.898D) * 5.8D, 3.4D, 2.2D));
		ruins.add(new Ruin(FROST, 6, x, y, z, 11.5D, 0.85D));
		ruins.add(new Ruin(STAR, 7, x, y, z, 12, 6));
	}

	/** Its moon comes apart in the air. */
	private void breakMoon(){
		if (moon == null) return;
		show(WinterShow.MOON_ENDS, moon[0], moon[1], moon[2], 1);
		sound("moonbreak", 6.0F, 1.0F);
		moon = null;
	}

	// ---------------------------------------------------------------- the fists of the titan

	private void titan(int tick){
		face(target, 10);
		if (tick == 1) show(WinterShow.HANDS, boss.posX, boss.posY, boss.posZ, WinterRules.TITAN_FIRST, 0);
		if (tick == 3) sound(boss.getAttackSound(), 5.0F, 0.7F);
		int since = tick - WinterRules.TITAN_FIRST, number = since / WinterRules.TITAN_EVERY;
		if (since < 0 || since % WinterRules.TITAN_EVERY != 0 || number >= WinterRules.TITAN_COUNT || target == null) return;
		Slam s = new Slam();
		// the first where they are, the others where they are going
		double lead = number == 0 ? 0 : 12.0D;
		s.x = target.posX + goesX * lead;
		s.z = target.posZ + goesZ * lead;
		s.y = floor(s.x, target.posY, s.z);
		s.left = WinterRules.TITAN_FLIGHT;
		s.flash = number == 0 || number == WinterRules.TITAN_COUNT - 1;
		slams.add(s);
		show(WinterShow.TITAN_FIST, s.x, s.y, s.z, WinterRules.TITAN_RADIUS, s.left, number % 2);
		boss.worldObj.playSoundEffect(s.x, s.y + 4.0D, s.z, "arsmagica2:guardian.winter.comet", 4.0F, 1.0F);
	}

	private void slams(){
		for (Iterator<Slam> it = slams.iterator(); it.hasNext(); ){
			Slam s = it.next();
			if (--s.left > 0) continue;
			it.remove();
			// the first and the last flash
			burst(s.x, s.y, s.z, 1.0D, s.flash ? 1.0D : 0.45D);
			boss.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:guardian.winter.hammer", 5.0F, 1.0F);
			for (EntityLivingBase e : near(s.x, s.y, s.z, WinterRules.TITAN_RADIUS, 5.0D)) if (attack(e, 15)){
				chill(e, 60, 1);
				push(e, s.x, s.z, 0.8D, 0.8D);
			}
			ruins.add(new Ruin(BALL, 0, s.x, s.y + 2.5D, s.z, 3.0D, 0));
			ruins.add(new Ruin(CRATER, 0, s.x, s.y, s.z, 3.6D, 2.4D));
			ruins.add(new Ruin(FROST, 2, s.x, s.y, s.z, 4.8D, 0.75D));
			ruins.add(new Ruin(STAR, 3, s.x, s.y, s.z, 4, 5));
		}
	}

	// ---------------------------------------------------------------- the ground, which comes back after the fight

	private void ruins(){
		for (Ruin r : new ArrayList<Ruin>(ruins)){
			if (--r.wait >= 0) continue;
			ruins.remove(r);
			if (r.kind == CRATER) boss.getArena().crater(r.x, r.y, r.z, r.much, r.depth);
			else if (r.kind == BALL) boss.getArena().ball(r.x, r.y, r.z, r.much);
			else if (r.kind == STAR) star(r.x, r.y, r.z, look(), (int)r.much, (float)r.depth);
			else for (int x = MathHelper.floor_double(r.x - r.much); x <= r.x + r.much; x++) for (int z = MathHelper.floor_double(r.z - r.much); z <= r.z + r.much; z++){
				double off = Math.hypot(x + 0.5D - r.x, z + 0.5D - r.z) / r.much;
				if (off < 1 && WinterRules.patch(x, z) < r.depth * (1.3D - 0.8D * off)) freeze(x, r.y, z);
			}
		}
	}

	/** A ring of the glacier leaves the ground it passed frozen, and torn up when a titan sent it. The ways through stay as they were. */
	private void freezeUnder(Ring r, double front){
		if (!boss.getArena().isOpen()) return;
		int steps = (int)Math.ceil(front * 9);
		Set<Long> done = new HashSet<Long>();
		for (int i = 0; i < steps; i++){
			double a = Math.PI * 2 * i / steps;
			if (WinterRules.through(a, r.gap)) continue;
			int x = MathHelper.floor_double(r.x + Math.cos(a) * front), z = MathHelper.floor_double(r.z + Math.sin(a) * front);
			if (!done.add((long)x << 32 ^ z & 0xFFFFFFFFL)) continue;
			double patch = WinterRules.patch(x, z);
			if (patch < 0.4D) freeze(x, r.y, z);
			else if (patch > 0.86D && boss.isTitan()){
				int y = top(x, r.y, z);
				if (y > 0) boss.getArena().take(x, y, z);
			}
		}
	}

	private void freeze(int x, double floor, int z){
		int y = top(x, floor, z);
		if (y <= 0) return;
		// a flower or a layer of snow does not stand on ice
		if (!boss.worldObj.isAirBlock(x, y + 1, z) && !boss.getArena().take(x, y + 1, z)) return;
		boss.getArena().put(x, y, z, Blocks.packed_ice, 0);
	}

	/** The height of the block somebody would stand on, or -1. */
	private int top(int x, double floor, int z){
		int y = MathHelper.floor_double(floor + 0.01D);
		for (int down = 1; down > -6; down--) if (boss.worldObj.getBlock(x, y + down, z).getMaterial().blocksMovement())
			return boss.worldObj.getBlock(x, y + down + 1, z).getMaterial().blocksMovement() ? -1 : y + down;
		return -1;
	}

	// ---------------------------------------------------------------- the hail of great icicles

	private void rain(int tick){
		face(target, 10);
		if (tick == 4) sound("call", 4.0F, 1.0F);
		int since = tick - WinterRules.HAIL_FIRST, number = since / WinterRules.HAIL_EVERY;
		if (since < 0 || since % WinterRules.HAIL_EVERY != 0 || number >= WinterRules.HAIL_COUNT || target == null) return;
		// one on the target, the next where it runs to, the next beside it
		double lead = number % 3 == 1 ? 14.0D : number % 3 == 2 ? 6.0D : 0.0D, spread = number % 3 == 0 ? 0.0D : 2.4D;
		fall(target.posX + goesX * lead + (boss.getRNG().nextDouble() - 0.5D) * 2 * spread, target.posY,
				target.posZ + goesZ * lead + (boss.getRNG().nextDouble() - 0.5D) * 2 * spread);
	}

	private void fall(double x, double y, double z){
		Hail h = new Hail();
		h.x = x;
		h.z = z;
		h.y = floor(x, y, z);
		h.left = WinterRules.HAIL_FLIGHT;
		hail.add(h);
		show(WinterShow.HAIL, h.x, h.y, h.z, WinterRules.HAIL_RADIUS, h.left);
	}

	private void hail(){
		for (Iterator<Hail> it = hail.iterator(); it.hasNext(); ){
			Hail h = it.next();
			if (--h.left > 0) continue;
			it.remove();
			burst(h.x, h.y, h.z, 0.3D, 1.0D);
			boss.worldObj.playSoundEffect(h.x, h.y, h.z, "arsmagica2:guardian.winter.icicle", 2.0F, 0.92F + 0.16F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(h.x, h.y, h.z, WinterRules.HAIL_RADIUS, 4.5D)) if (!reflects(e) && attack(e, 8)){
				chill(e, 60, 1);
				push(e, h.x, h.z, 0.4D, 0.45D);
			}
		}
	}

	// ---------------------------------------------------------------- absolute zero

	private void zero(int tick){
		if (tick < WinterRules.ZERO_FREEZE) face(target, 6);
		if (tick == 1){
			boolean closed = boss.getArena().isOpen();
			double x = closed ? boss.getArena().x() : boss.posX, z = closed ? boss.getArena().z() : boss.posZ, turn = boss.getRNG().nextDouble() * Math.PI / 2;
			for (int i = 0; i < 4; i++){
				double[] p = WinterRules.pillar(x, z, turn, i);
				pillars.add(new double[]{p[0], floor(p[0], boss.posY, p[1]), p[1]});
			}
			show(WinterShow.ZERO, x, boss.posY, z, turn);
		}
		int fallen = tick - WinterRules.ZERO_PILLARS;
		if (fallen >= 0 && fallen % 5 == 0 && fallen / 5 < pillars.size()){
			double[] p = pillars.get(fallen / 5);
			impact(p[0], p[1], p[2], 0.4D);
			for (EntityLivingBase e : near(p[0], p[1], p[2], 2.0D, 2.5D)) if (attack(e, 8)) push(e, p[0], p[2], 0.6D, 0.4D);
		}
		if (tick == WinterRules.ZERO_FREEZE) freeze();
		if (tick == WinterRules.ZERO_SHATTER){
			sound("shatter", 5.0F, 1.0F);
			for (EntityLivingBase e : frozen) if (e.isEntityAlive() && e.worldObj == boss.worldObj){
				e.removePotionEffect(BuffList.entangled.id);
				e.hurtResistantTime = 0;
				impact(e.posX, e.boundingBox.minY, e.posZ, 0.4D);
				if (attack(e, 10)) fling(e, 0, 0.6D, 0);
			}
			frozen.clear();
		}
	}

	/** Everything the cold can see from where it stands. */
	private void freeze(){
		show(WinterShow.ZERO_ENDS, boss.posX, boss.posY, boss.posZ, 0);
		sound("freeze", 5.0F, 1.0F);
		frozen.clear();
		boolean hid = false;
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 24.0D, 14.0D)){
			boolean safe = e.isBurning();
			for (double[] p : pillars) safe |= WinterRules.hidden(boss.posX, boss.posZ, e.posX, e.posZ, p[0], p[2]);
			double dx = e.posX - boss.posX, dz = e.posZ - boss.posZ, length = Math.max(0.1D, Math.hypot(dx, dz));
			safe |= wall(boss.posX, e.posY, boss.posZ, dx / length, dz / length, 0, length) >= 0;
			if (safe){
				hid |= e == target;
				continue;
			}
			if (!attack(e, 12) || !e.isEntityAlive()) continue;
			int ticks = WinterRules.ZERO_SHATTER - WinterRules.ZERO_FREEZE;
			e.addPotionEffect(new BuffEffectEntangled(ticks, 0));
			chill(e, 100, 2);
			frozen.add(e);
			show(WinterShow.ENCASED, e.posX, e.boundingBox.minY, e.posZ, e.getEntityId(), ticks);
		}
		// nothing froze: it spent all of its cold
		if (hid && frozen.isEmpty()){
			show(WinterShow.ANSWER, boss.posX, boss.posY + 3.0D, boss.posZ, SpellElement.FROST.colour);
			boss.heat(WinterRules.HEAT_ANSWER);
			stun();
		}
	}

	// ---------------------------------------------------------------- helpers

	private void show(int what, double x, double y, double z, double... more){
		WinterShow.send(boss, what, x, y, z, more);
	}

	/** How a blow looks, for one with a sound of its own. screen: how much of it reaches the picture itself. */
	private void burst(double x, double y, double z, double power, double screen){
		show(WinterShow.IMPACT, x, y, z, power, screen);
	}

	private void impact(double x, double y, double z, double power){
		burst(x, y, z, power, 1.0D);
		boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.winter.impact", (float)(1.5D + 2.5D * power), (float)(1.25D - 0.35D * power));
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, name.indexOf(':') < 0 ? "arsmagica2:guardian.winter." + name : name, volume, pitch);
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
		return e.attackEntityFrom(DamageSources.causeDamage(DamageSources.DamageSourceTypes.FROST, boss, true), damage);
	}

	/** The cold it leaves on whoever it touches. */
	private static void chill(EntityLivingBase e, int ticks, int level){
		e.addPotionEffect(new BuffEffectFrostSlowed(ticks, level));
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
