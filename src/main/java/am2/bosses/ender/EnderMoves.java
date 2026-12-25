package am2.bosses.ender;

import am2.blocks.BlocksCommonProxy;
import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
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
	}

	private final EntityEnderGuardian boss;
	private final List<Flying> flying = new ArrayList<Flying>();
	private final List<Hands> hands = new ArrayList<Hands>();
	private final Set<Integer> struck = new HashSet<Integer>();
	private EntityLivingBase target;
	private int holeWait = 200, roarWait = 100, cocoonWait, rushWait = 60, handsWait, eyeWait, holeStruck;
	private double[] step, lane, eye;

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
		s.struck = boss.getTicksSinceLastAttack() < 40;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		step = lane = eye = null;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case SMASH: holeWait = EnderRules.HOLE_WAIT; holeStruck = 0; break;
		case LONG_CASTING: roarWait = EnderRules.ROAR_WAIT; break;
		case SHIELD_BASH: cocoonWait = EnderRules.COCOON_WAIT; break;
		case CHARGE: rushWait = EnderRules.RUSH_WAIT; break;
		case CASTING: handsWait = EnderRules.HANDS_WAIT; break;
		case JUDGEMENT: eyeWait = EnderRules.EYE_WAIT; break;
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
		flying();
		close();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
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
		default: break;
		}
		int length = EnderRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (length > 0 && tick >= length) boss.finish();
	}

	/** Dead, or changing: nothing of his stays. */
	public void clear(){
		flying.clear();
		hands.clear();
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
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 8.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.1D, 0.4D);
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
		if (tick == 1){
			show(EnderShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("hole", 4.0F, 1.5F);
		}
		if (tick == EnderRules.ENRAGE_BURST){
			show(EnderShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			roarSound(6.0F, 0.65F);
			sound("tear", 5.0F, 0.7F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 10.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.4D, 0.5D);
			eyeWait = 0;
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
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.CLAW_REACH, 3.5D)){
			double dx = e.posX - boss.posX, dz = e.posZ - boss.posZ;
			if (dx * look[0] + dz * look[1] < 0.2D * Math.hypot(dx, dz) || !attack(e, 11)) continue;
			fling(e, look[0] * 0.9D, 0.35D, look[1] * 0.9D);
		}
	}

	/** Behind the back of the target, where he fits. */
	private double[] behind(){
		if (target == null) return new double[]{boss.posX, boss.posY, boss.posZ};
		double yaw = Math.toRadians(target.rotationYaw), x = target.posX + (target.posX - target.lastTickPosX) * 6, z = target.posZ + (target.posZ - target.lastTickPosZ) * 6;
		for (int i = 0; i < 12; i++){
			// straight behind, then ever more to the sides
			double a = yaw + (i % 2 == 0 ? 1 : -1) * Math.PI / 12 * ((i + 1) / 2), px = x + Math.sin(a) * EnderRules.STEP_BEHIND, pz = z - Math.cos(a) * EnderRules.STEP_BEHIND, py = ground(px, target.posY, pz);
			if (fits(px, py, pz)) return new double[]{px, py, pz};
		}
		return new double[]{boss.posX, boss.posY, boss.posZ};
	}

	private boolean fits(double x, double y, double z){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		return within(x, z) && !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz) && !EarthShow.solid(boss.worldObj, bx, by + 2, bz);
	}

	private boolean within(double x, double z){
		return !boss.getArena().isOpen() || Math.hypot(x - boss.getArena().x(), z - boss.getArena().z()) < BossArena.RADIUS - 1.6D;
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
		double[] look = look(), from = {boss.posX + look[0], boss.posY + 1.3D, boss.posZ + look[1]};
		launch(from, aim(from, i % 2 == 0 ? 0 : 1, EnderRules.WAVE_SPEED), false, null, i);
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:mob.enderguardian.flap", 3.0F, 1.0F);
		sound("claw", 2.0F, 1.35F + 0.05F * i);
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
		double k = count < 2 ? 0 : i / (count - 1.0D) * 2 - 1, a = Math.toRadians(yaw), side = 2.7D * Math.sin(k * 1.25D), up = 2.4D + 2.4D * Math.cos(k * 1.25D);
		return new double[]{x - Math.cos(a) * side, y + up, z - Math.sin(a) * side};
	}

	/** At the target, or where it will be. */
	private double[] aim(double[] from, double lead, double speed){
		double t = lead * target.getDistance(from[0], from[1], from[2]) / speed;
		return new double[]{target.posX + (target.posX - target.lastTickPosX) * t, target.boundingBox.minY + target.height * 0.5D, target.posZ + (target.posZ - target.lastTickPosZ) * t};
	}

	private void launch(double[] from, double[] at, boolean pearl, EntityLivingBase returnedBy, int number){
		double dx = at[0] - from[0], dy = at[1] - from[1], dz = at[2] - from[2], far = Math.max(0.01D, Math.sqrt(dx * dx + dy * dy + dz * dz)), most = pearl ? EnderRules.PEARL_LENGTH : EnderRules.WAVE_LENGTH;
		Flying f = new Flying();
		f.from = from;
		f.to = new double[]{from[0] + dx / far * most, from[1] + dy / far * most, from[2] + dz / far * most};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(f.from), vec(f.to));
		if (block != null && block.hitVec != null) f.to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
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
			for (EntityLivingBase e : near(q[0], q[1], q[2], EnderRules.WAVE_HALF + f.speed + 1.0D, 4.0D)){
				if (e == f.by || f.struck.contains(e.getEntityId()) || !meets(f, e.boundingBox, p, q, dx, dz)) continue;
				f.struck.add(e.getEntityId());
				if (f.by == null && reflects(e)){
					launch(new double[]{e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ}, new double[]{boss.posX, boss.posY + 2.0D, boss.posZ}, f.pearl, e, 0);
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
		if (f.pearl) return box.expand(0.55D, 0.55D, 0.55D).calculateIntercept(vec(p), vec(q)) != null || box.expand(0.55D, 0.55D, 0.55D).isVecInside(vec(q));
		double x = (box.minX + box.maxX) / 2, z = (box.minZ + box.maxZ) / 2, half = (box.maxX - box.minX) / 2, along = (x - p[0]) * dx + (z - p[2]) * dz, side = Math.abs((x - p[0]) * dz - (z - p[2]) * dx);
		return along > -half && along < Math.hypot(q[0] - p[0], q[2] - p[2]) + half && side < EnderRules.WAVE_HALF + half && box.minY < q[1] + 1.1D && box.maxY > q[1] - 1.1D;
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
			double a = boss.getRNG().nextDouble() * Math.PI * 2, r = 5.0D + 6.0D * boss.getRNG().nextDouble(), x = MathHelper.floor_double(e.posX + Math.cos(a) * r) + 0.5D, z = MathHelper.floor_double(e.posZ + Math.sin(a) * r) + 0.5D, y = EarthShow.ground(boss.worldObj, x, e.posY, z, 4, 5);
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
			sound("dash", 4.0F, 0.7F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 8.0D, 5.0D)) if (sees(h, e) && attack(e, 9)) push(e, boss.posX, boss.posZ, 1.1D, 0.45D);
			return;
		}
		boolean drains = (tick - EnderRules.HOLE_OPEN) % EnderRules.HOLE_EVERY == 0;
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.HOLE_REACH, 10.0D)){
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
		if (boss.getCurrentAction() != BossActions.SMASH || boss.getTicksInCurrentAction() >= EnderRules.HOLE_STOP || ++holeStruck < EnderRules.HOLE_BREAK) return;
		show(EnderShow.HOLE_BREAK, boss.posX, boss.posY, boss.posZ);
		sound("tear", 5.0F, 1.2F);
		boss.stagger();
	}

	// ---------------------------------------------------------------- the roar

	private void roar(int tick){
		face(target, 10);
		if (tick != EnderRules.ROAR_AT) return;
		show(EnderShow.ROAR, boss.posX, boss.posY, boss.posZ);
		roarSound(6.0F, 0.9F);
		double[] mouth = {boss.posX, boss.posY + 3.2D, boss.posZ};
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.ROAR_REACH, 6.0D)){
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
			sound("step", 3.0F, 0.6F);
		}
		if (tick != EnderRules.COCOON_BURST) return;
		boss.extinguish();
		boss.clearActivePotions();
		show(EnderShow.BURST, boss.posX, boss.posY, boss.posZ);
		sound("dash", 4.0F, 0.9F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, EnderRules.COCOON_RADIUS, 4.0D)) if (attack(e, 7)) push(e, boss.posX, boss.posZ, 1.2D, 0.4D);
	}

	public static boolean wrapped(EntityEnderGuardian boss){
		return boss.getHealth() > 0 && boss.getCurrentAction() == BossActions.SHIELD_BASH && boss.getTicksInCurrentAction() >= EnderRules.COCOON_FROM && boss.getTicksInCurrentAction() < EnderRules.COCOON_BURST;
	}

	/** A spell met his closed wings: it comes back as a pearl. */
	public void returned(EntityLivingBase to){
		if (to != null) launch(new double[]{boss.posX, boss.posY + 2.2D, boss.posZ}, new double[]{to.posX, to.boundingBox.minY + to.height * 0.5D, to.posZ}, true, null, 0);
		sound("pearl", 2.5F, 0.7F);
	}

	/** Dispel, cast near him while his wings are closed. */
	public void dispelled(){
		if (!wrapped(boss)) return;
		show(EnderShow.COCOON_BREAK, boss.posX, boss.posY, boss.posZ);
		sound("tear", 4.0F, 1.3F);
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
				sound("step", 2.5F, 0.8F);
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
			for (EntityLivingBase e : near((x0 + x1) / 2, y1, (z0 + z1) / 2, 6.0D, 3.5D)){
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
			boss.worldObj.playSoundEffect(at[0], at[1], at[2], "arsmagica2:guardian.earth.impact", 2.5F, 1.2F);
		}
	}

	/** Through the target from a side of its own, not further than the barrier. */
	private double[] lane(){
		double cx = target == null ? boss.posX : target.posX + (target.posX - target.lastTickPosX) * 8, cz = target == null ? boss.posZ : target.posZ + (target.posZ - target.lastTickPosZ) * 8, cy = target == null ? boss.posY : target.posY;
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
		h.x = target.posX + (target.posX - target.lastTickPosX) * lead;
		h.z = target.posZ + (target.posZ - target.lastTickPosZ) * lead;
		h.y = ground(h.x, target.posY, h.z);
		h.left = EnderRules.HANDS_WARN;
		hands.add(h);
		show(EnderShow.HANDS, h.x, h.y, h.z, EnderRules.HANDS_RADIUS, EnderRules.HANDS_WARN);
	}

	private void close(){
		for (Iterator<Hands> it = hands.iterator(); it.hasNext(); ){
			Hands h = it.next();
			if (--h.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(h.x, h.y, h.z, "arsmagica2:guardian.ender.claw", 2.0F, 0.7F);
			for (EntityLivingBase e : near(h.x, h.y, h.z, EnderRules.HANDS_RADIUS, 3.0D)){
				// they only reach whoever stands on the ground
				if (e.boundingBox.minY > h.y + EnderRules.HANDS_HIGH || !attack(e, 7)) continue;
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
			// the first one is over him, where one is looking; the others open anywhere around
			eye = new double[]{boss.posX, boss.posY + EnderRules.EYE_HIGH + 4.0D, boss.posZ};
			if (number > 0 && target != null){
				double a = boss.getRNG().nextDouble() * Math.PI * 2;
				eye = new double[]{target.posX + Math.cos(a) * 9.0D, target.posY + EnderRules.EYE_HIGH, target.posZ + Math.sin(a) * 9.0D};
			}
			show(EnderShow.EYE, eye[0], eye[1], eye[2], EnderRules.EYE_OPEN);
			boss.worldObj.playSoundEffect(eye[0], eye[1], eye[2], "arsmagica2:guardian.ender.eye", 4.0F, 1.0F);
		}
		if (at != EnderRules.EYE_OPEN || eye == null) return;
		boolean met = false;
		for (EntityLivingBase e : near(eye[0], eye[1], eye[2], 36.0D, 24.0D)){
			if (!(e instanceof EntityPlayer) || ((EntityPlayer)e).capabilities.isCreativeMode || e.isPotionActive(Potion.blindness.id) || !sees(eye, e)) continue;
			Vec3 look = e.getLookVec();
			if (!EnderRules.meets(look.xCoord, look.yCoord, look.zCoord, eye[0] - e.posX, eye[1] - e.posY - e.getEyeHeight(), eye[2] - e.posZ)) continue;
			if (reflects(e)){
				show(EnderShow.EYE_BREAK, eye[0], eye[1], eye[2]);
				boss.worldObj.playSoundEffect(eye[0], eye[1], eye[2], "arsmagica2:guardian.arcane.shatter", 5.0F, 0.8F);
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

	// ---------------------------------------------------------------- helpers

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
