package am2.bosses.ender;

import am2.blocks.BlocksCommonProxy;
import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.earth.EarthShow;
import am2.buffs.BuffEffectEntangled;
import am2.buffs.BuffEffectSilence;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/** The Ender Guardian's moves on the server: who is hurt, when and where. The times are in EnderRules. */
public final class EnderMoves {
	/** A crescent, or a pearl when it has no width: straight, until it meets someone or a wall. */
	private static final class Flying {
		double[] from, to;
		double length, gone, speed;
		boolean pearl;
		/** Whoever sent it back; it flies to him now. */
		EntityLivingBase by;
		final Set<Integer> struck = new HashSet<Integer>();
	}

	private static final class Hands {
		double x, y, z;
		int left;
		boolean big;
	}

	/** One of the pillars of the End, on its way down and then where it stands. */
	private static final class Pillar {
		double x, y, z;
		int falls, stands;
	}

	private static final double S = EnderRules.SIZE;
	/** A pillar is heard to fall this many ticks before it is there. */
	private static final int PILLAR_HEARD = 16;

	private final EntityEnderGuardian boss;
	private final List<Flying> flying = new ArrayList<Flying>();
	private final List<Hands> hands = new ArrayList<Hands>();
	private final List<Pillar> pillars = new ArrayList<Pillar>();
	/** Blocks that are still to break: x, y, z. A few of them each tick. */
	private final LinkedList<int[]> breaking = new LinkedList<int[]>();
	private final Set<Integer> struck = new HashSet<Integer>();
	private EntityLivingBase target;
	private int holeWait = 200, roarWait = 100, cocoonWait, rushWait = 60, handsWait, eyeWait, gashWait, pillarWait = 160, lastWait, holeStruck;
	private double[] step, lane, eye, gash, middle, left;
	/** Where the target was a tick ago, and how it moves. A player's own lastTickPos says on the server that he stands still. */
	private double[] seen;
	private int seenId;
	/** In his last phase he steps twice: the second time without a word. */
	private boolean again;
	private double goesX, goesZ;

	public EnderMoves(EntityEnderGuardian boss){
		this.boss = boss;
	}

	public EnderRules.State state(){
		EnderRules.State s = new EnderRules.State();
		s.enraged = boss.isEnraged();
		s.hole = holeWait <= 0;
		s.roar = roarWait <= 0;
		s.cocoon = cocoonWait <= 0;
		s.rush = rushWait <= 0;
		s.hands = handsWait <= 0;
		s.eye = eyeWait <= 0;
		s.gash = gashWait <= 0;
		s.pillars = pillarWait <= 0;
		s.last = boss.isUnbound() && lastWait <= 0;
		s.struck = boss.getTicksSinceLastAttack() < 40;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		again = false;
		step = lane = eye = gash = middle = null;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case SMASH: holeWait = EnderRules.HOLE_WAIT; holeStruck = 0; break;
		case LONG_CASTING: roarWait = EnderRules.ROAR_WAIT; break;
		case SHIELD_BASH: cocoonWait = EnderRules.COCOON_WAIT; break;
		case CHARGE: rushWait = EnderRules.RUSH_WAIT; break;
		case CASTING: handsWait = EnderRules.HANDS_WAIT; break;
		case JUDGEMENT: eyeWait = EnderRules.EYE_WAIT; break;
		case RUNE_CUT: gashWait = EnderRules.GASH_WAIT; break;
		case VOLLEY: pillarWait = EnderRules.PILLAR_WAIT; break;
		case DOMAIN: lastWait = EnderRules.LAST_WAIT; holeStruck = 0; break;
		default: break;
		}
		if (EnderRules.length(action, false) > 0 && action != BossActions.RISING && action != BossActions.ENRAGING && action != BossActions.STAGGERED) show(EnderShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		if (holeWait > 0) holeWait--;
		if (roarWait > 0) roarWait--;
		if (cocoonWait > 0) cocoonWait--;
		if (rushWait > 0) rushWait--;
		if (handsWait > 0) handsWait--;
		if (eyeWait > 0) eyeWait--;
		if (gashWait > 0) gashWait--;
		if (pillarWait > 0) pillarWait--;
		if (lastWait > 0) lastWait--;
		flying();
		close();
		pillars();
		crumble();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		watch(target == null ? boss.getAttackTarget() : target);
		int tick = boss.getTicksInCurrentAction();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case SPINNING: step(tick); break;
		case STRIKE: waves(tick); break;
		case LAUNCHING: pearls(tick); break;
		case SMASH: hole(tick); break;
		case LONG_CASTING: roar(tick); break;
		case SHIELD_BASH: cocoon(tick); break;
		case CHARGE: rush(tick); break;
		case CASTING: hands(tick); break;
		case JUDGEMENT: eye(tick); break;
		case RUNE_CUT: gashes(tick); break;
		case VOLLEY: fall(tick); break;
		case DOMAIN: last(tick); break;
		default: break;
		}
		int length = EnderRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (boss.getCurrentAction() == BossActions.SPINNING && boss.isUnbound() && !again && tick >= EnderRules.STEP_AGAIN && target != null){
			again = true;
			step = null;
			boss.setCurrentAction(BossActions.SPINNING);
			return;
		}
		if (length > 0 && tick >= length) boss.finish();
	}

	/** How the target moves, evened out over the last ticks: its steps do not come in evenly. */
	private void watch(EntityLivingBase e){
		if (e == null){
			seen = null;
			goesX = goesZ = 0;
			return;
		}
		double dx = seen == null || seenId != e.getEntityId() ? 0 : e.posX - seen[0], dz = seen == null || seenId != e.getEntityId() ? 0 : e.posZ - seen[1];
		// thrown somewhere else, or faster than anyone can be led
		if (dx * dx + dz * dz > 4.0D) dx = dz = 0;
		goesX += (dx - goesX) * 0.35D;
		goesZ += (dz - goesZ) * 0.35D;
		seen = new double[]{e.posX, e.posZ};
		seenId = e.getEntityId();
	}

	/** Dead, or changing: nothing of his stays. */
	public void clear(){
		flying.clear();
		hands.clear();
		pillars.clear();
		breaking.clear();
		if (boss.getCurrentAction() == BossActions.DOMAIN) more(EnderShow.LAST_BREAK, boss.posX, boss.posY, boss.posZ);
		if (boss.getCurrentAction() == BossActions.SMASH) show(EnderShow.HOLE_BREAK, boss.posX, boss.posY, boss.posZ);
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			show(EnderShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 5.0F, 1.0F);
			swallow();
		}
		if (tick == EnderRules.RISE_OUT) sound("tear", 5.0F, 0.8F);
		if (tick == EnderRules.RISE_OPEN){
			show(EnderShow.NAME, boss.posX, boss.posY, boss.posZ);
			roarSound(6.0F, 0.8F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 13.0D, 6.0D)) push(e, boss.posX, boss.posZ, 1.1D, 0.4D);
		}
	}

	/** The Black Aurem and the fires of his ritual are what he comes out of: they are used up. */
	private void swallow(){
		if (!boss.getArena().isOpen()) return;
		World world = boss.worldObj;
		int x = MathHelper.floor_double(boss.getArena().x()), y = MathHelper.floor_double(boss.getArena().y()), z = MathHelper.floor_double(boss.getArena().z());
		if (world.getBlock(x, y, z) == BlocksCommonProxy.blackAurem) world.setBlockToAir(x, y, z);
		int[][] fires = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}};
		for (int[] f : fires) if (world.getBlock(x + f[0], y, z + f[1]) == Blocks.fire) world.setBlockToAir(x + f[0], y, z + f[1]);
	}

	private void enraging(int tick){
		boolean last = boss.isUnbound();
		if (tick == 1){
			if (last) more(EnderShow.UNBINDING, boss.posX, boss.posY, boss.posZ);
			else show(EnderShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("fallin", 5.0F, 40.0F / EnderRules.ENRAGE_BURST);
		}
		if (tick == EnderRules.ENRAGE_BURST){
			if (last) more(EnderShow.UNBOUND, boss.posX, boss.posY, boss.posZ);
			else show(EnderShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			roarSound(6.0F, last ? 0.5F : 0.65F);
			sound("tear", 5.0F, 0.7F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 16.0D, 6.0D)) push(e, boss.posX, boss.posZ, 1.4D, 0.5D);
			// what he begins the phase with
			if (last){
				lastWait = 0;
				eyeWait = 300;
			}else eyeWait = 0;
		}
	}

	// ---------------------------------------------------------------- Shadowstep

	private void step(int tick){
		if (tick < EnderRules.STEP_GO) face(target, 25);
		if (tick == EnderRules.STEP_GO){
			step = behind();
			show(EnderShow.STEP, boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ, step[0], step[1], step[2], EnderRules.STEP_OUT - tick);
			sound("step", 2.5F, 1.0F);
		}
		if (tick == EnderRules.STEP_OUT - 3 && step != null) place(step);
		if (tick == EnderRules.STEP_OUT){
			face(target, 360);
			sound("step", 2.5F, 1.35F);
		}
		if (tick > EnderRules.STEP_OUT && tick < EnderRules.STEP_CLAW - 3) face(target, 18);
		if (tick != EnderRules.STEP_CLAW) return;
		double[] look = look();
		show(EnderShow.CLAW, boss.posX, boss.posY, boss.posZ, look[0], look[1]);
		sound("claw", 3.0F, 1.0F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.CLAW_REACH, 6.0D)){
			double dx = e.posX - boss.posX, dz = e.posZ - boss.posZ;
			if (dx * look[0] + dz * look[1] < 0.2D * Math.hypot(dx, dz) || !attack(e, 11)) continue;
			fling(e, look[0] * 0.9D, 0.35D, look[1] * 0.9D);
		}
	}

	/** Behind the back of the target, where he fits. */
	private double[] behind(){
		if (target == null) return new double[]{boss.posX, boss.posY, boss.posZ};
		double yaw = Math.toRadians(target.rotationYaw), x = target.posX + goesX * 6, z = target.posZ + goesZ * 6;
		for (int i = 0; i < 12; i++){
			// straight behind, then ever more to the sides
			double a = yaw + (i % 2 == 0 ? 1 : -1) * Math.PI / 12 * ((i + 1) / 2), px = x + Math.sin(a) * EnderRules.STEP_BEHIND, pz = z - Math.cos(a) * EnderRules.STEP_BEHIND, py = ground(px, target.posY, pz);
			if (fits(px, py, pz)) return new double[]{px, py, pz};
		}
		return new double[]{boss.posX, boss.posY, boss.posZ};
	}

	private boolean fits(double x, double y, double z){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		if (!within(x, z)) return false;
		for (int up = 0; up < 5; up++) if (EarthShow.solid(boss.worldObj, bx, by + up, bz)) return false;
		return true;
	}

	private boolean within(double x, double z){
		return !boss.getArena().isOpen() || Math.hypot(x - boss.getArena().x(), z - boss.getArena().z()) < boss.getArena().radius() - 1.6D;
	}

	private void place(double[] at){
		boss.setPositionAndUpdate(at[0], at[1], at[2]);
		boss.fallDistance = 0;
	}

	// ---------------------------------------------------------------- what flies: crescents and pearls

	private void waves(int tick){
		face(target, 14);
		int since = tick - EnderRules.WAVE_FIRST, count = EnderRules.waves(boss.isEnraged());
		if (since < 0 || since % EnderRules.WAVE_EVERY != 0 || since / EnderRules.WAVE_EVERY >= count || target == null) return;
		int i = since / EnderRules.WAVE_EVERY;
		double[] look = look(), from = {boss.posX + look[0] * S, boss.posY + 0.9D * S, boss.posZ + look[1] * S}, at = aim(from, i % 2 == 0 ? 0 : 1, EnderRules.WAVE_SPEED);
		// at the shins of who stands, too wide to step aside from: it is to be jumped over, or sent back
		at[1] = EarthShow.ground(boss.worldObj, target.posX, target.boundingBox.minY, target.posZ, 1, 2) + 0.3D * target.height;
		if (target.boundingBox.minY > at[1] + 1.5D) at[1] = target.boundingBox.minY + target.height / 2;
		launch(from, at, false, null, i);
		sound("wave", 4.0F, 0.95F + 0.05F * i);
	}

	private void pearls(int tick){
		face(target, 14);
		int since = tick - EnderRules.PEARL_FIRST, count = EnderRules.pearls(boss.isEnraged());
		if (since < 0 || since % EnderRules.PEARL_EVERY != 0 || since / EnderRules.PEARL_EVERY >= count || target == null) return;
		int i = since / EnderRules.PEARL_EVERY;
		double[] from = pearl(i, count, boss.posX, boss.posY, boss.posZ, boss.rotationYaw);
		launch(from, aim(from, i % 2 == 0 ? 0 : 1, EnderRules.PEARL_SPEED), true, null, i);
		sound("pearl", 2.0F, 0.9F + 0.05F * i);
	}

	/** Where a pearl waits before it goes: an arc over his wings. Yaw in degrees. Client and server. */
	public static double[] pearl(int i, int count, double x, double y, double z, double yaw){
		double k = count < 2 ? 0 : i / (count - 1.0D) * 2 - 1, a = Math.toRadians(yaw), side = 2.9D * S * Math.sin(k * 1.35D), up = (2.4D + 2.6D * Math.cos(k * 1.25D)) * S;
		return new double[]{x - Math.cos(a) * side, y + up, z - Math.sin(a) * side};
	}

	/** At the target, or where it will be. */
	private double[] aim(double[] from, double lead, double speed){
		double t = lead * target.getDistance(from[0], from[1], from[2]) / speed;
		return new double[]{target.posX + goesX * t, target.boundingBox.minY + target.height * 0.5D, target.posZ + goesZ * t};
	}

	private void launch(double[] from, double[] at, boolean pearl, EntityLivingBase returnedBy, int number){
		double dx = at[0] - from[0], dy = at[1] - from[1], dz = at[2] - from[2], far = Math.max(0.01D, Math.sqrt(dx * dx + dy * dy + dz * dz)), most = pearl ? EnderRules.PEARL_LENGTH : EnderRules.WAVE_LENGTH;
		Flying f = new Flying();
		f.from = from;
		f.to = new double[]{from[0] + dx / far * most, from[1] + dy / far * most, from[2] + dz / far * most};
		// a crescent goes through the lips of the craters; only what stands higher than that stops it
		double over = pearl ? 0 : EnderRules.WAVE_CUTS;
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(f.from[0], f.from[1] + over, f.from[2]), Vec3.createVectorHelper(f.to[0], f.to[1] + over, f.to[2]));
		if (block != null && block.hitVec != null) f.to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord - over, block.hitVec.zCoord};
		f.length = Math.max(0.1D, Math.sqrt(square(f.to[0] - from[0]) + square(f.to[1] - from[1]) + square(f.to[2] - from[2])));
		f.speed = pearl ? EnderRules.PEARL_SPEED : EnderRules.WAVE_SPEED;
		f.pearl = pearl;
		f.by = returnedBy;
		flying.add(f);
		show(pearl ? EnderShow.PEARL : EnderShow.CRESCENT, from[0], from[1], from[2], f.to[0], f.to[1], f.to[2], f.length / f.speed, number);
	}

	private void flying(){
		for (Flying f : new ArrayList<Flying>(flying)){
			double[] p = along(f, f.gone);
			f.gone += f.speed;
			double[] q = along(f, Math.min(f.length, f.gone));
			double flat = Math.max(1.0E-4D, Math.hypot(f.to[0] - f.from[0], f.to[2] - f.from[2])), dx = (f.to[0] - f.from[0]) / flat, dz = (f.to[2] - f.from[2]) / flat;
			boolean over = f.gone >= f.length;
			for (EntityLivingBase e : near(q[0], q[1], q[2], EnderRules.WAVE_HALF + f.speed + 1.0D, 5.0D)){
				if (e == f.by || f.struck.contains(e.getEntityId()) || !meets(f, e.boundingBox, p, q, dx, dz)) continue;
				f.struck.add(e.getEntityId());
				if (f.by == null && reflects(e)){
					launch(new double[]{e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ}, new double[]{boss.posX, boss.posY + 2.0D * S, boss.posZ}, f.pearl, e, 0);
					boss.worldObj.playSoundAtEntity(e, "arsmagica2:guardian.ender.back", 3.0F, f.pearl ? 1.15F : 1.0F);
					over = true;
					q = new double[]{e.posX, e.boundingBox.minY + 1.0D, e.posZ};
					break;
				}
				if (f.by != null){
					e.attackEntityFrom(DamageSources.causeEntityMagicDamage(f.by), f.pearl ? 7 : 8);
				}else if (f.pearl){
					if (attack(e, 7)) thrown(e);
				}else if (attack(e, 8)) fling(e, dx * 0.55D, 0.25D, dz * 0.55D);
				if (!f.pearl) continue;
				over = true;
				q = new double[]{e.posX, e.boundingBox.minY + 1.0D, e.posZ};
				break;
			}
			if (f.by != null && !over && meets(f, boss.body(), p, q, dx, dz)){
				over = true;
				boss.struckByHisOwn(f.by, f.pearl ? 12 : 10);
			}
			if (!over) continue;
			flying.remove(f);
			show(EnderShow.ENDED, q[0], q[1], q[2], f.pearl ? 1 : 0);
			boss.worldObj.playSoundEffect(q[0], q[1], q[2], "arsmagica2:guardian.arcane.hit", 1.4F, 0.6F + 0.2F * boss.getRNG().nextFloat());
		}
	}

	/** Whether what flew from p to q went through this box. A crescent is as wide as it looks. */
	private static boolean meets(Flying f, AxisAlignedBB box, double[] p, double[] q, double dx, double dz){
		if (f.pearl) return box.expand(EnderRules.PEARL_RADIUS, EnderRules.PEARL_RADIUS, EnderRules.PEARL_RADIUS).calculateIntercept(vec(p), vec(q)) != null || box.expand(EnderRules.PEARL_RADIUS, EnderRules.PEARL_RADIUS, EnderRules.PEARL_RADIUS).isVecInside(vec(q));
		double x = (box.minX + box.maxX) / 2, z = (box.minZ + box.maxZ) / 2, half = (box.maxX - box.minX) / 2, along = (x - p[0]) * dx + (z - p[2]) * dz, side = Math.abs((x - p[0]) * dz - (z - p[2]) * dx);
		return along > -half && along < Math.hypot(q[0] - p[0], q[2] - p[2]) + half && side < EnderRules.WAVE_HALF + half && box.minY < q[1] + EnderRules.WAVE_THICK && box.maxY > q[1] - EnderRules.WAVE_THICK;
	}

	/** Spell Reflect sends one back, and is used up by it. */
	private static boolean reflects(EntityLivingBase e){
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		return true;
	}

	private static double[] along(Flying f, double gone){
		double k = gone / f.length;
		return new double[]{f.from[0] + (f.to[0] - f.from[0]) * k, f.from[1] + (f.to[1] - f.from[1]) * k, f.from[2] + (f.to[2] - f.from[2]) * k};
	}

	/** Through the void and out of it somewhere else near him, on ground that holds. */
	private void thrown(EntityLivingBase e){
		if (e.isDead || e.getHealth() <= 0) return;
		for (int i = 0; i < 24; i++){
			double a = boss.getRNG().nextDouble() * Math.PI * 2, r = 7.0D + 9.0D * boss.getRNG().nextDouble(), x = MathHelper.floor_double(e.posX + Math.cos(a) * r) + 0.5D, z = MathHelper.floor_double(e.posZ + Math.sin(a) * r) + 0.5D, y = EarthShow.ground(boss.worldObj, x, e.posY, z, 4, 5);
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
			if (!fits(x, y, z) || !EarthShow.solid(boss.worldObj, bx, by - 1, bz)) continue;
			show(EnderShow.THROWN, e.posX, e.boundingBox.minY, e.posZ, x, y, z);
			e.setPositionAndUpdate(x, y, z);
			e.fallDistance = 0;
			boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.ender.step", 1.5F, 1.6F);
			return;
		}
	}

	// ---------------------------------------------------------------- the black hole

	/** The middle of it. */
	private double[] hole(){
		return new double[]{boss.posX, boss.posY + EnderRules.HOLE_HIGH, boss.posZ};
	}

	private void hole(int tick){
		face(target, 5);
		if (tick == 1){
			show(EnderShow.HOLE, boss.posX, boss.posY, boss.posZ);
			sound("hole", 6.0F, 1.0F);
		}
		if (tick < EnderRules.HOLE_OPEN || tick > EnderRules.HOLE_STOP) return;
		double[] h = hole();
		if (tick == EnderRules.HOLE_STOP){
			// nobody broke it: what it swallowed comes out
			show(EnderShow.BURST, boss.posX, boss.posY, boss.posZ);
			sound("blast", 5.0F, 0.95F);
			bowl(boss.posX, boss.posY, boss.posZ, 7.0D, 3);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.HOLE_BURST, 8.0D)) if (sees(h, e) && attack(e, 9)) push(e, boss.posX, boss.posZ, 1.1D, 0.45D);
			return;
		}
		boolean drains = (tick - EnderRules.HOLE_OPEN) % EnderRules.HOLE_EVERY == 0;
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.HOLE_REACH, 14.0D)){
			if (!sees(h, e)) continue;
			double far = Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ);
			if (tick % 2 == 0 && far > 1.0D) push(e, boss.posX, boss.posZ, -0.05D - 0.08D * (1 - far / EnderRules.HOLE_REACH), 0);
			if (!drains) continue;
			if (e instanceof EntityPlayer && !((EntityPlayer)e).capabilities.isCreativeMode) ExtendedProperties.For(e).deductMana(ExtendedProperties.For(e).getMaxMana() * 0.04F);
			// it is nobody's blow: one with a source would knock them away from the hole
			if (e.attackEntityFrom(DamageSource.magic, far < EnderRules.HOLE_NEAR ? 5 : 2)) boss.heal(3);
		}
	}

	/** A spell reached him while the hole is there: it cannot hold them all. */
	public void struckBySpell(){
		if (boss.getCurrentAction() == BossActions.DOMAIN && boss.getTicksInCurrentAction() < EnderRules.LAST_BLAST){
			if (++holeStruck < EnderRules.LAST_BREAK) return;
			double[] at = middle == null ? new double[]{boss.posX, boss.posY, boss.posZ} : middle;
			more(EnderShow.LAST_BREAK, at[0], at[1], at[2]);
			sound("shatter", 8.0F, 0.75F);
			place(at);
			boss.stagger();
			return;
		}
		if (boss.getCurrentAction() != BossActions.SMASH || boss.getTicksInCurrentAction() >= EnderRules.HOLE_STOP || ++holeStruck < EnderRules.HOLE_BREAK) return;
		show(EnderShow.HOLE_BREAK, boss.posX, boss.posY, boss.posZ);
		sound("shatter", 5.0F, 1.0F);
		boss.stagger();
	}

	// ---------------------------------------------------------------- the roar

	private void roar(int tick){
		face(target, 10);
		if (tick != EnderRules.ROAR_AT) return;
		show(EnderShow.ROAR, boss.posX, boss.posY, boss.posZ);
		roarSound(6.0F, 0.9F);
		double[] mouth = {boss.posX, boss.posY + 3.2D * S, boss.posZ};
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.ROAR_REACH, 9.0D)){
			// behind a wall it is only noise
			if (!sees(mouth, e)) continue;
			attack(e, 4);
			push(e, boss.posX, boss.posZ, 1.5D, 0.45D);
			e.addPotionEffect(new BuffEffectSilence(60, 0));
			if (!e.isPotionActive(BuffList.trueSight.id)) e.addPotionEffect(new PotionEffect(Potion.blindness.id, 60, 0));
		}
	}

	// ---------------------------------------------------------------- the cocoon

	private void cocoon(int tick){
		if (tick == 1){
			show(EnderShow.COCOON, boss.posX, boss.posY, boss.posZ);
			sound("wrap", 3.5F, 1.0F);
		}
		if (tick != EnderRules.COCOON_BURST) return;
		boss.extinguish();
		boss.clearActivePotions();
		show(EnderShow.BURST, boss.posX, boss.posY, boss.posZ);
		sound("blast", 4.0F, 1.15F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.COCOON_RADIUS, 6.0D)) if (attack(e, 7)) push(e, boss.posX, boss.posZ, 1.2D, 0.4D);
	}

	public static boolean wrapped(EntityEnderGuardian boss){
		return boss.getHealth() > 0 && boss.getCurrentAction() == BossActions.SHIELD_BASH && boss.getTicksInCurrentAction() >= EnderRules.COCOON_FROM && boss.getTicksInCurrentAction() < EnderRules.COCOON_BURST;
	}

	/** A spell met his closed wings: it comes back as a pearl. */
	public void returned(EntityLivingBase to){
		if (to != null) launch(new double[]{boss.posX, boss.posY + 2.2D * S, boss.posZ}, new double[]{to.posX, to.boundingBox.minY + to.height * 0.5D, to.posZ}, true, null, 0);
		sound("back", 3.0F, 0.85F);
	}

	/** Dispel, cast near him while his wings are closed. */
	public void dispelled(){
		if (!wrapped(boss)) return;
		show(EnderShow.COCOON_BREAK, boss.posX, boss.posY, boss.posZ);
		sound("shatter", 4.0F, 1.15F);
		boss.stagger();
	}

	// ---------------------------------------------------------------- the rush

	private void rush(int tick){
		boolean enraged = boss.isEnraged();
		int passes = EnderRules.passes(enraged);
		if (tick < EnderRules.RUSH_UP) face(target, 20);
		if (tick == EnderRules.RUSH_UP - 6) boss.worldObj.playSoundAtEntity(boss, "arsmagica2:mob.enderguardian.flap", 3.0F, 0.8F);
		for (int pass = 0; pass < passes; pass++){
			int since = tick - EnderRules.lane(pass);
			if (since == 0){
				lane = lane();
				struck.clear();
				show(EnderShow.LANE, lane[0], lane[1], lane[2], lane[3], lane[4], lane[5], EnderRules.RUSH_WARN, EnderRules.RUSH_PASS);
				boss.worldObj.playSoundEffect(lane[0], lane[1], lane[2], "arsmagica2:guardian.ender.stalk", 4.0F, 1.0F);
			}
			if (lane == null || since < 0) continue;
			if (since == EnderRules.RUSH_WARN - 4) place(lane);
			int run = since - EnderRules.RUSH_WARN;
			if (run < 0 || run > EnderRules.RUSH_PASS) continue;
			if (run == 0){
				boss.turnTo(lane[3], lane[5], 360);
				sound("dash", 5.0F, 1.0F);
				boss.worldObj.playSoundAtEntity(boss, boss.getAttackSound(), 3.0F, 0.9F);
			}
			double k0 = Math.max(0, (run - 1.0D) / EnderRules.RUSH_PASS), k1 = run / (double)EnderRules.RUSH_PASS;
			double x0 = lane[0] + (lane[3] - lane[0]) * k0, z0 = lane[2] + (lane[5] - lane[2]) * k0, x1 = lane[0] + (lane[3] - lane[0]) * k1, z1 = lane[2] + (lane[5] - lane[2]) * k1, y1 = lane[1] + (lane[4] - lane[1]) * k1;
			boss.setPosition(x1, y1, z1);
			for (EntityLivingBase e : near((x0 + x1) / 2, y1, (z0 + z1) / 2, 8.0D, 6.0D)){
				if (EnderRules.off(e.posX, e.posZ, x0, z0, x1, z1) > EnderRules.RUSH_WIDTH + e.width / 2 || !struck.add(e.getEntityId())) continue;
				if (!e.attackEntityFrom(DamageSource.causeMobDamage(boss), 15)) continue;
				// as it always was: whoever dies of it feeds him
				if (e.getHealth() <= 0) boss.heal(200);
				double dx = lane[3] - lane[0], dz = lane[5] - lane[2], far = Math.max(0.1D, Math.hypot(dx, dz));
				fling(e, dx / far * 0.8D, 0.55D, dz / far * 0.8D);
			}
		}
		if (tick == EnderRules.stuck(enraged)){
			double[] at = {boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ};
			if (lane != null) for (double k = 1; k > 0 && !fits(at[0], at[1], at[2]); k -= 0.1D){
				at[0] = lane[0] + (lane[3] - lane[0]) * k;
				at[2] = lane[2] + (lane[5] - lane[2]) * k;
				at[1] = ground(at[0], lane[1], at[2]);
			}
			place(at);
			boss.worldObj.playSoundEffect(at[0], at[1], at[2], "arsmagica2:guardian.ender.pillar", 2.5F, 1.25F);
		}
	}

	/** Through the target from a side of its own, not further than the barrier. */
	private double[] lane(){
		double cx = target == null ? boss.posX : target.posX + goesX * 8, cz = target == null ? boss.posZ : target.posZ + goesZ * 8, cy = target == null ? boss.posY : target.posY;
		double a = boss.getRNG().nextDouble() * Math.PI * 2, dx = Math.cos(a), dz = Math.sin(a), back = EnderRules.RUSH_HALF, on = EnderRules.RUSH_HALF;
		while (back > 0.5D && !within(cx - dx * back, cz - dz * back)) back -= 0.5D;
		while (on > 0.5D && !within(cx + dx * on, cz + dz * on)) on -= 0.5D;
		double y = ground(cx, cy, cz);
		return new double[]{cx - dx * back, y, cz - dz * back, cx + dx * on, y, cz + dz * on};
	}

	// ---------------------------------------------------------------- the Hands of the Dead

	private void hands(int tick){
		face(target, 8);
		if (tick == 2) sound("hands", 3.0F, 1.0F);
		int since = tick - EnderRules.HANDS_FIRST;
		if (since < 0 || since % EnderRules.HANDS_EVERY != 0 || since / EnderRules.HANDS_EVERY >= EnderRules.hands(boss.isEnraged()) || target == null) return;
		double lead = since / EnderRules.HANDS_EVERY % 2 == 0 ? 0 : 14;
		Hands h = new Hands();
		h.x = target.posX + goesX * lead;
		h.z = target.posZ + goesZ * lead;
		h.y = ground(h.x, target.posY, h.z);
		h.big = boss.isUnbound();
		h.left = h.big ? EnderRules.HANDS_BIG_WARN : EnderRules.HANDS_WARN;
		hands.add(h);
		show(EnderShow.HANDS, h.x, h.y, h.z, h.big ? EnderRules.HANDS_BIG : EnderRules.HANDS_RADIUS, h.left);
	}

	private void close(){
		for (Iterator<Hands> it = hands.iterator(); it.hasNext(); ){
			Hands h = it.next();
			if (--h.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(h.x, h.y, h.z, "arsmagica2:guardian.ender.grab", h.big ? 5.0F : 3.0F, h.big ? 0.65F : 1.0F);
			double size = h.big ? EnderRules.HANDS_BIG / EnderRules.HANDS_RADIUS : 1;
			for (EntityLivingBase e : near(h.x, h.y, h.z, EnderRules.HANDS_RADIUS * size, 4.0D)){
				// they only reach whoever stands on the ground
				if (e.boundingBox.minY > h.y + EnderRules.HANDS_HIGH * size || !attack(e, h.big ? 14 : 7)) continue;
				e.addPotionEffect(new BuffEffectEntangled(30, 0));
			}
		}
	}

	// ---------------------------------------------------------------- the Eye of the End

	private void eye(int tick){
		face(target, 6);
		int since = tick - EnderRules.EYE_FIRST;
		if (since < 0 || since / EnderRules.EYE_EVERY >= EnderRules.EYE_COUNT) return;
		int number = since / EnderRules.EYE_EVERY, at = since % EnderRules.EYE_EVERY;
		if (at == 0){
			// the first one is over his back, where one is looking; the others open anywhere around
			double[] look = look();
			eye = new double[]{boss.posX - look[0] * 8.0D, boss.posY + EnderRules.EYE_HIGH + 10.0D, boss.posZ - look[1] * 8.0D};
			if (number > 0 && target != null){
				double a = boss.getRNG().nextDouble() * Math.PI * 2;
				eye = new double[]{target.posX + Math.cos(a) * EnderRules.EYE_FAR, target.posY + EnderRules.EYE_HIGH, target.posZ + Math.sin(a) * EnderRules.EYE_FAR};
			}
			show(EnderShow.EYE, eye[0], eye[1], eye[2], EnderRules.EYE_OPEN);
			boss.worldObj.playSoundEffect(eye[0], eye[1], eye[2], "arsmagica2:guardian.ender.eye", 4.0F, 1.0F);
		}
		if (at != EnderRules.EYE_OPEN || eye == null) return;
		boolean met = false;
		for (EntityLivingBase e : near(eye[0], eye[1], eye[2], 60.0D, 34.0D)){
			if (!(e instanceof EntityPlayer) || ((EntityPlayer)e).capabilities.isCreativeMode || e.isPotionActive(Potion.blindness.id) || !sees(eye, e)) continue;
			Vec3 look = e.getLookVec();
			if (!EnderRules.meets(look.xCoord, look.yCoord, look.zCoord, eye[0] - e.posX, eye[1] - e.posY - e.getEyeHeight(), eye[2] - e.posZ)) continue;
			if (reflects(e)){
				show(EnderShow.EYE_BREAK, eye[0], eye[1], eye[2]);
				boss.worldObj.playSoundEffect(eye[0], eye[1], eye[2], "arsmagica2:guardian.ender.shatter", 5.0F, 0.9F);
				boss.worldObj.playSoundAtEntity(e, "arsmagica2:guardian.ender.back", 4.0F, 0.9F);
				boss.stagger();
				return;
			}
			met = true;
			if (!attack(e, 13)) continue;
			ExtendedProperties.For(e).deductMana(ExtendedProperties.For(e).getMaxMana() * 0.25F);
			e.addPotionEffect(new PotionEffect(Potion.blindness.id, 40, 0));
			push(e, eye[0], eye[2], 0.9D, 0.35D);
		}
		show(EnderShow.GAZE, eye[0], eye[1], eye[2], met ? 1 : 0);
		boss.worldObj.playSoundEffect(eye[0], eye[1], eye[2], "arsmagica2:guardian.ender.gaze", 5.0F, met ? 0.8F : 1.1F);
	}

	// ---------------------------------------------------------------- the Claws of the Abyss

	private void gashes(int tick){
		int since = tick - EnderRules.GASH_FIRST;
		if (gash == null) face(target, 20);
		if (since < 0) return;
		if (since % EnderRules.GASH_EVERY == 0 && since / EnderRules.GASH_EVERY < EnderRules.GASH_COUNT){
			// the one in the middle goes through the target, each set from another side
			double a = gash == null ? boss.getRNG().nextDouble() * Math.PI : Math.atan2(gash[4], gash[3]) + Math.PI / 3 + boss.getRNG().nextDouble() * Math.PI / 3;
			double[] m = target == null ? new double[]{boss.posX, boss.posY, boss.posZ} : new double[]{target.posX, target.posY, target.posZ};
			// over the ground as it was, not in the hole somebody stands in
			gash = new double[]{m[0], boss.getArena().isOpen() ? boss.getArena().y() : ground(m[0], m[1], m[2]), m[2], Math.cos(a), Math.sin(a)};
			more(EnderShow.GASHES, gash[0], gash[1], gash[2], gash[3], gash[4], EnderRules.GASH_WARN);
			boss.worldObj.playSoundEffect(gash[0], gash[1], gash[2], "arsmagica2:guardian.ender.crack", 5.0F, 1.0F);
		}
		int open = since - EnderRules.GASH_WARN;
		if (gash == null || open < 0 || open % EnderRules.GASH_EVERY != 0) return;
		boss.worldObj.playSoundEffect(gash[0], gash[1], gash[2], "arsmagica2:guardian.ender.tear", 6.0F, 0.75F);
		boss.worldObj.playSoundEffect(gash[0], gash[1], gash[2], "arsmagica2:guardian.ender.claw", 6.0F, 0.55F);
		for (int i = -(EnderRules.GASH_LINES / 2); i <= EnderRules.GASH_LINES / 2; i++) trench(i);
		for (EntityLivingBase e : near(gash[0], gash[1], gash[2], EnderRules.GASH_HALF, 7.0D)){
			double aside = (e.posX - gash[0]) * -gash[4] + (e.posZ - gash[2]) * gash[3], line = Math.max(-(EnderRules.GASH_LINES / 2), Math.min(EnderRules.GASH_LINES / 2, Math.rint(aside / EnderRules.GASH_APART))), off = aside - line * EnderRules.GASH_APART;
			if (Math.abs(off) > EnderRules.GASH_WIDTH + e.width / 2 || !attack(e, 18)) continue;
			double side = off < 0 ? -1 : 1;
			fling(e, -gash[4] * side * 0.7D, 0.7D, gash[3] * side * 0.7D);
		}
	}

	// ---------------------------------------------------------------- the pillars

	private void fall(int tick){
		face(target, 8);
		if (tick == 2) sound("hands", 4.0F, 0.6F);
		int since = tick - EnderRules.PILLAR_FIRST;
		if (since < 0 || since % EnderRules.PILLAR_EVERY != 0 || since / EnderRules.PILLAR_EVERY >= EnderRules.PILLAR_COUNT) return;
		double x = target == null ? boss.posX : target.posX, z = target == null ? boss.posZ : target.posZ, y = target == null ? boss.posY : target.posY;
		if (since / EnderRules.PILLAR_EVERY % 3 != 0 || target == null) for (int i = 0; i < 12; i++){
			double a = boss.getRNG().nextDouble() * Math.PI * 2, r = 5.0D + 17.0D * boss.getRNG().nextDouble(), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
			if (!within(px, pz)) continue;
			x = px;
			z = pz;
			break;
		}
		pillar(x, y, z, EnderRules.PILLAR_WARN, EnderRules.PILLAR_STANDS);
	}

	private void pillar(double x, double y, double z, int falls, int stands){
		Pillar p = new Pillar();
		p.x = x;
		p.y = EarthShow.ground(boss.worldObj, x, y, z, 4, 8);
		p.z = z;
		p.falls = falls;
		p.stands = stands;
		pillars.add(p);
		more(EnderShow.PILLAR, p.x, p.y, p.z, falls, stands);
	}

	private void pillars(){
		for (Iterator<Pillar> it = pillars.iterator(); it.hasNext(); ){
			Pillar p = it.next();
			if (p.falls > 0){
				if (--p.falls == PILLAR_HEARD) boss.worldObj.playSoundEffect(p.x, p.y, p.z, "arsmagica2:guardian.ender.fall", 3.0F, 0.9F + 0.2F * boss.getRNG().nextFloat());
				if (p.falls > 0) continue;
				boss.worldObj.playSoundEffect(p.x, p.y, p.z, "arsmagica2:guardian.ender.pillar", 4.0F, 0.9F + 0.2F * boss.getRNG().nextFloat());
				bowl(p.x, p.y, p.z, EnderRules.PILLAR_RADIUS, 3);
				for (EntityLivingBase e : near(p.x, p.y, p.z, EnderRules.PILLAR_RADIUS, 6.0D)) if (attack(e, 16)) push(e, p.x, p.z, 1.1D, 0.5D);
			}else if (--p.stands <= 0){
				it.remove();
				boss.worldObj.playSoundEffect(p.x, p.y, p.z, "arsmagica2:guardian.earth.shatter", 2.0F, 0.8F);
			}
		}
	}

	// ---------------------------------------------------------------- the End of All

	private void last(int tick){
		if (middle == null){
			boolean open = boss.getArena().isOpen();
			double x = open ? boss.getArena().x() : boss.posX, z = open ? boss.getArena().z() : boss.posZ;
			left = new double[]{boss.posX, boss.posY, boss.posZ};
			middle = new double[]{x, EarthShow.ground(boss.worldObj, x, open ? boss.getArena().y() : boss.posY, z, 4, 8), z};
			more(EnderShow.ALL, middle[0], middle[1], middle[2]);
			sound("last", 9.0F, 1.0F);
			roarSound(8.0F, 0.6F);
		}
		face(target, 3);
		if (tick < EnderRules.LAST_BLAST + 6){
			double k = Math.min(1.0D, tick / (double)EnderRules.LAST_UP), s = k * k * (3 - 2 * k);
			boss.setPosition(left[0] + (middle[0] - left[0]) * s, left[1] + (middle[1] + EnderRules.LAST_HOVER - left[1]) * s, left[2] + (middle[2] - left[2]) * s);
			boss.motionY = 0;
			boss.fallDistance = 0;
		}
		if (tick == EnderRules.LAST_PILLARS){
			double a = boss.getRNG().nextDouble() * Math.PI * 2;
			for (int i = 0; i < EnderRules.LAST_SHELTERS; i++){
				double w = a + Math.PI * 2 * i / EnderRules.LAST_SHELTERS;
				pillar(middle[0] + Math.cos(w) * EnderRules.SHELTER_FAR, middle[1], middle[2] + Math.sin(w) * EnderRules.SHELTER_FAR, EnderRules.PILLAR_WARN, EnderRules.LAST_BLAST - EnderRules.LAST_PILLARS - EnderRules.PILLAR_WARN + 3);
			}
		}
		if (tick < EnderRules.LAST_PULL || tick > EnderRules.LAST_BLAST) return;
		// it breathes in twice, and what is not behind a pillar when the breath ends is torn off its feet; the third one is the end
		if (tick == EnderRules.LAST_PULL || tick == EnderRules.LAST_PULL + 40) sound("pull", 9.0F, 1.0F);
		if (tick == EnderRules.LAST_BLAST - 40) sound("fallin", 9.0F, 1.0F);
		boolean beat = EnderRules.beat(tick);
		boolean blast = tick == EnderRules.LAST_BLAST;
		if (blast){
			more(EnderShow.LAST_BLAST, middle[0], middle[1], middle[2]);
			sound("tear", 10.0F, 0.5F);
			sound("blast", 10.0F, 0.75F);
			// outwards, as the wave goes
			for (int ring = 0; ring < 4; ring++) for (int i = 0; i < 3 + 3 * ring; i++){
				double a = boss.getRNG().nextDouble() * 0.6D + Math.PI * 2 * i / (3 + 3 * ring), r = 3.0D + 6.8D * ring;
				bowl(middle[0] + Math.cos(a) * r, middle[1], middle[2] + Math.sin(a) * r, 3.6D + 1.6D * boss.getRNG().nextDouble(), 3);
			}
		}
		for (EntityLivingBase e : near(middle[0], middle[1], middle[2], EnderRules.LAST_REACH, 34.0D)){
			if (hidden(e)) continue;
			if (blast){
				if (attack(e, 40)) push(e, middle[0], middle[2], 2.2D, 0.9D);
				continue;
			}
			if (beat && Math.hypot(e.posX - middle[0], e.posZ - middle[2]) > 6.0D) push(e, middle[0], middle[2], -0.55D, 0.28D);
			else if (tick % 2 == 0 && Math.hypot(e.posX - middle[0], e.posZ - middle[2]) > 2.0D) push(e, middle[0], middle[2], -0.09D, 0);
			if (tick % 20 == 0 && e instanceof EntityPlayer && !((EntityPlayer)e).capabilities.isCreativeMode) ExtendedProperties.For(e).deductMana(ExtendedProperties.For(e).getMaxMana() * 0.05F);
		}
	}

	// ---------------------------------------------------------------- the ground breaks, and comes back when it is over

	/** A bowl in the ground, no deeper than one can climb out of. Nothing happens outside the arena of his ritual. */
	private void bowl(double x, double y, double z, double radius, int deep){
		if (!boss.getArena().isOpen()) return;
		int r = MathHelper.ceiling_double_int(radius);
		for (int far = 0; far <= r; far++) for (int dx = -far; dx <= far; dx++) for (int dz = -far; dz <= far; dz++){
			if (Math.max(Math.abs(dx), Math.abs(dz)) != far) continue;
			double k = Math.hypot(dx, dz) / radius + 0.15D * boss.getRNG().nextDouble();
			if (k < 1) column(x + dx, y, z + dz, (int)Math.ceil(deep * (1 - k * k)));
		}
	}

	/** Three deep along the middle of a claw mark, less at its sides. */
	private void trench(int side){
		if (!boss.getArena().isOpen()) return;
		double ox = gash[0] - gash[4] * side * EnderRules.GASH_APART, oz = gash[2] + gash[3] * side * EnderRules.GASH_APART;
		Set<Long> done = new HashSet<Long>();
		for (int deep = 3; deep > 0; deep--) for (double f = -EnderRules.GASH_HALF; f <= EnderRules.GASH_HALF; f += 0.7D) for (int w = deep - 3; w <= 3 - deep; w++){
			double x = ox + gash[3] * f - gash[4] * w, z = oz + gash[4] * f + gash[3] * w;
			if (done.add((long)MathHelper.floor_double(x) << 32 ^ MathHelper.floor_double(z) & 0xFFFFFFFFL)) column(x, gash[1], z, deep);
		}
	}

	private void column(double x, double y, double z, int deep){
		if (!within(x, z)) return;
		int by = MathHelper.floor_double(EarthShow.ground(boss.worldObj, x, y, z, 3, 5) + 0.01D) - 1;
		for (int i = 0; i < deep; i++) breaking.add(new int[]{MathHelper.floor_double(x), by - i, MathHelper.floor_double(z)});
	}

	private void crumble(){
		int least = MathHelper.floor_double(boss.getArena().isOpen() ? boss.getArena().y() : 0) - 4;
		for (int i = 0; i < 140 && !breaking.isEmpty(); i++){
			int[] b = breaking.removeFirst();
			// the islands of the End are thin: there is always a floor left under what breaks
			if (b[1] >= least && EarthShow.solid(boss.worldObj, b[0], b[1] - 1, b[2]) && EarthShow.solid(boss.worldObj, b[0], b[1] - 2, b[2])) boss.getArena().take(b[0], b[1], b[2]);
		}
	}

	/** Behind one of the pillars, as seen from the middle. */
	private boolean hidden(EntityLivingBase e){
		for (Pillar p : pillars) if (p.falls <= 0 && EnderRules.sheltered(e.posX, e.posZ, middle[0], middle[2], p.x, p.z)) return true;
		return false;
	}

	// ---------------------------------------------------------------- helpers

	private void more(int which, double x, double y, double z, double... values){
		double[] all = new double[4 + values.length];
		all[0] = x;
		all[1] = y;
		all[2] = z;
		all[3] = which;
		System.arraycopy(values, 0, all, 4, values.length);
		show(EnderShow.MORE, all);
	}

	private static double square(double v){
		return v * v;
	}

	private static Vec3 vec(double[] p){
		return Vec3.createVectorHelper(p[0], p[1], p[2]);
	}

	private void show(int kind, double... values){
		EarthShow.send(boss, kind, values);
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.ender." + name, volume, pitch);
	}

	private void roarSound(float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:mob.enderguardian.roar", volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 3, 6);
	}

	private double[] look(){
		double yaw = Math.toRadians(boss.rotationYaw);
		return new double[]{-Math.sin(yaw), Math.cos(yaw)};
	}

	private void face(EntityLivingBase e, float most){
		if (e != null) boss.turnTo(e.posX, e.posZ, most);
	}

	private boolean sees(double[] from, EntityLivingBase e){
		return boss.worldObj.rayTraceBlocks(vec(from), Vec3.createVectorHelper(e.posX, e.boundingBox.minY + e.height * 0.8D, e.posZ)) == null;
	}

	/** Living things in a circle on the ground; not him, nor what else is of the End. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e instanceof EntityEnderGuardian || e instanceof EntityEnderman || e instanceof EntityDragon || e.isDead || e.getHealth() <= 0) continue;
			if (Math.hypot(e.posX - x, e.posZ - z) <= radius + e.width / 2.0D) found.add(e);
		}
		return found;
	}

	private boolean attack(EntityLivingBase e, float damage){
		return e.attackEntityFrom(DamageSources.causeEntityMagicDamage(boss), damage);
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
