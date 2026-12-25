package am2.bosses.water;

import am2.bosses.BossActions;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The Water Guardian's moves on the server: who is hurt, when and where. The times are in WaterRules. */
public final class WaterMoves{
	/** Water that flies straight until it meets someone or a wall: a needle, or a throw of its fury. */
	private static final class Flying{
		double[] from, to;
		double length, gone, speed;
		float damage;
		int volley;
		boolean fury;
		/** Sent back by someone's reflection: it flies to the Guardian now. */
		EntityLivingBase by;
	}

	private static final class Blade{
		double x, y, z, dx, dz, gone, reach;
		boolean upright;
		final Set<Integer> struck = new HashSet<Integer>();
	}

	private static final class Geyser{
		double x, y, z, radius;
		float damage;
		int left;
	}

	private final EntityWaterGuardian boss;
	private final List<Flying> flying = new ArrayList<Flying>();
	private final List<Blade> blades = new ArrayList<Blade>();
	private final List<Geyser> geysers = new ArrayList<Geyser>();
	private final List<EntityWaterGuardian> clones = new ArrayList<EntityWaterGuardian>();
	private final Set<Integer> reflecting = new HashSet<Integer>();
	private EntityLivingBase target;
	private int diveWait = 60, spinWait, cloneWait = 160, floodWait, volley, clonesLeft, side = 1, seed, floodTick, floodLeft;
	private double[] flood;

	public WaterMoves(EntityWaterGuardian boss){
		this.boss = boss;
	}

	public WaterRules.State state(){
		WaterRules.State s = new WaterRules.State();
		s.enraged = boss.isEnraged();
		s.dive = diveWait <= 0;
		s.spin = spinWait <= 0;
		s.clone = cloneWait <= 0;
		s.flood = floodWait <= 0;
		s.split = !clones.isEmpty();
		s.flooded = floodLeft > 0;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		boss.getNavigator().clearPathEntity();
		boss.glide(0, 0);
		boss.setCurrentAction(action);
		switch (action){
		case VOLLEY: volley++; reflecting.clear(); break;
		case VEIL: diveWait = WaterRules.DIVE_WAIT; break;
		case SPINNING: spinWait = WaterRules.SPIN_WAIT; break;
		case DOMAIN: floodWait = WaterRules.FLOOD_WAIT; break;
		default: break;
		}
		if (boss.isClone()) return;
		if (action != BossActions.RISING && action != BossActions.ENRAGING) show(WaterShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
		// its copies do as it does
		if (action == BossActions.VOLLEY) for (EntityWaterGuardian c : clones) c.getMoves().begin(action, against);
	}

	/** Every tick, whatever it is doing. */
	public void tick(){
		if (diveWait > 0) diveWait--;
		if (spinWait > 0) spinWait--;
		if (cloneWait > 0 && clones.isEmpty()) cloneWait--;
		if (floodWait > 0 && floodLeft <= 0) floodWait--;
		flying();
		blades();
		geysers();
		clones();
		flood();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		int tick = boss.getTicksInCurrentAction();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case VOLLEY: volley(tick); break;
		case RUNE_CUT: cut(tick); break;
		case VEIL: dive(tick); break;
		case SPINNING: spin(tick); break;
		case CLONE: split(tick); break;
		case CASTING: fury(tick); break;
		case DOMAIN: open(tick); break;
		default: break;
		}
		int length = boss.isFrozen() ? WaterRules.FROZEN_END : WaterRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (length > 0 && tick >= length) boss.finish();
	}

	/** Dead, or gone: nothing of its stays. */
	public void clear(){
		found();
		flying.clear();
		blades.clear();
		geysers.clear();
		if (floodLeft > 0) drain(WaterShow.FLOOD_END);
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			face(boss.worldObj.getClosestPlayerToEntity(boss, 48.0D), 360);
			show(WaterShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick == WaterRules.RISE_FORM){
			show(WaterShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			clear();
			show(WaterShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("gather", 4.0F, 0.9F);
		}
		if (tick == WaterRules.ENRAGE_BURST){
			show(WaterShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 0.75F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			floodWait = 0;
		}
	}

	// ---------------------------------------------------------------- needles, and whatever flies straight

	private void volley(int tick){
		boss.glide(0, 0);
		face(target, 12);
		int count = boss.isClone() ? 3 : WaterRules.needles(boss.isEnraged());
		if (tick == WaterRules.NEEDLE_OPEN && !boss.isClone()) sound("gather", 2.0F, 1.6F);
		if (target == null) return;
		for (int i = 0; i < count; i++){
			if (tick != WaterRules.fires(i)) continue;
			double[] from = WaterRules.drop(i, count, boss.posX, boss.posY, boss.posZ, boss.rotationYaw);
			// every other one goes where they will be, so that neither standing nor running straight is safe
			double lead = i % 2 == 0 ? 0 : target.getDistance(from[0], from[1], from[2]) / WaterRules.NEEDLE_SPEED;
			needle(from, new double[]{target.posX + (target.posX - target.lastTickPosX) * lead, target.boundingBox.minY + target.height * 0.5D, target.posZ + (target.posZ - target.lastTickPosZ) * lead}, boss.isClone() ? 3 : 5, null);
			sound("needle", 1.8F, 0.95F + 0.04F * i);
		}
	}

	/** Frost while the drops still wait: they are ice, and fall. The needles that had left fly on. */
	public boolean freezeNeedles(){
		int count = WaterRules.needles(boss.isEnraged()), tick = boss.getTicksInCurrentAction();
		if (boss.getCurrentAction() != BossActions.VOLLEY || tick >= WaterRules.fires(count - 1)) return false;
		for (int i = 0; i < count; i++) if (tick < WaterRules.fires(i)){
			double[] p = WaterRules.drop(i, count, boss.posX, boss.posY, boss.posZ, boss.rotationYaw);
			show(WaterShow.ICE, p[0], p[1] - 1.8D, p[2], 1);
		}
		boss.setCurrentAction(BossActions.IDLE);
		for (EntityWaterGuardian c : clones) c.setCurrentAction(BossActions.IDLE);
		return true;
	}

	private void needle(double[] from, double[] at, float damage, EntityLivingBase returnedBy){
		Flying f = fly(from, WaterRules.unit(at[0] - from[0], at[1] - from[1], at[2] - from[2]), WaterRules.NEEDLE_REACH, WaterRules.NEEDLE_SPEED, damage);
		f.volley = volley;
		f.by = returnedBy;
		show(WaterShow.NEEDLE, from[0], from[1], from[2], f.to[0], f.to[1], f.to[2], f.length / f.speed);
	}

	private Flying fly(double[] from, double[] d, double reach, double speed, float damage){
		Flying f = new Flying();
		f.from = from;
		f.to = new double[]{from[0] + d[0] * reach, from[1] + d[1] * reach, from[2] + d[2] * reach};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(f.from), vec(f.to));
		if (block != null && block.hitVec != null) f.to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
		f.length = Math.max(0.1D, Math.sqrt(square(f.to[0] - from[0]) + square(f.to[1] - from[1]) + square(f.to[2] - from[2])));
		f.speed = speed;
		f.damage = damage;
		flying.add(f);
		return f;
	}

	private void flying(){
		if (flying.isEmpty()) return;
		for (Flying f : new ArrayList<Flying>(flying)){
			double[] p = along(f, f.gone);
			f.gone += f.speed;
			double[] q = along(f, Math.min(f.length, f.gone));
			Entity met = null;
			for (EntityLivingBase e : near(q[0], q[1], q[2], f.speed + 2.0D, 4.0D))
				if (e != f.by && e.boundingBox.expand(0.35D, 0.35D, 0.35D).calculateIntercept(vec(p), vec(q)) != null && (met == null || e.getDistanceSq(p[0], p[1], p[2]) < met.getDistanceSq(p[0], p[1], p[2]))) met = e;
			if (f.by != null && boss.body().expand(0.5D, 0.5D, 0.5D).calculateIntercept(vec(p), vec(q)) != null) met = boss;
			if (met == null && f.gone < f.length) continue;
			flying.remove(f);
			if (met != null) q = new double[]{met.posX, met.boundingBox.minY + 1.0D, met.posZ};
			if (!f.fury || met != null) show(WaterShow.NEEDLE_END, q[0], q[1], q[2]);
			if (!f.fury || met != null) boss.worldObj.playSoundEffect(q[0], q[1], q[2], "arsmagica2:guardian.water.hit", 1.2F, 1.0F + 0.2F * boss.getRNG().nextFloat());
			if (met == boss) boss.struckByItsOwn(f.by, 2, 1);
			else if (met instanceof EntityLivingBase){
				EntityLivingBase e = (EntityLivingBase)met;
				if (f.by == null && reflects(e, f.fury ? -1 - volley : f.volley)){
					needle(new double[]{e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ}, new double[]{boss.posX, boss.posY + 2.0D, boss.posZ}, f.damage, e);
					continue;
				}
				if (f.by != null ? e.attackEntityFrom(DamageSources.causeEntityMagicDamage(f.by), f.damage) : attack(e, f.damage)) push(e, f.from[0], f.from[2], f.fury ? 0.5D : 0.25D, 0.12D);
			}
		}
	}

	/** Spell Reflect sends back all the water of one move, and is used up by it. */
	private boolean reflects(EntityLivingBase e, int which){
		int key = e.getEntityId() * 31 + which;
		if (reflecting.contains(key)) return true;
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		reflecting.add(key);
		return true;
	}

	private static double[] along(Flying f, double gone){
		double k = gone / f.length;
		return new double[]{f.from[0] + (f.to[0] - f.from[0]) * k, f.from[1] + (f.to[1] - f.from[1]) * k, f.from[2] + (f.to[2] - f.from[2]) * k};
	}

	// ---------------------------------------------------------------- blades

	private void cut(int tick){
		face(target, 14);
		int since = tick - WaterRules.CUT_FIRST, i = since / WaterRules.CUT_EVERY;
		if (since < 0 || since % WaterRules.CUT_EVERY != 0 || i >= WaterRules.cuts(boss.isEnraged())) return;
		double[] d = look();
		if (target != null){
			double length = Math.max(0.1D, Math.hypot(target.posX - boss.posX, target.posZ - boss.posZ));
			d = new double[]{(target.posX - boss.posX) / length, (target.posZ - boss.posZ) / length};
		}
		Blade b = new Blade();
		b.x = boss.posX;
		b.y = ground(boss.posX, boss.posY, boss.posZ);
		b.z = boss.posZ;
		b.dx = d[0];
		b.dz = d[1];
		b.upright = WaterRules.upright(i);
		b.gone = 0.8D;
		double high = b.y + 0.7D;
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(b.x, high, b.z), Vec3.createVectorHelper(b.x + d[0] * WaterRules.CUT_REACH, high, b.z + d[1] * WaterRules.CUT_REACH));
		b.reach = block == null || block.hitVec == null ? WaterRules.CUT_REACH : Math.hypot(block.hitVec.xCoord - b.x, block.hitVec.zCoord - b.z);
		blades.add(b);
		show(WaterShow.CUT, b.x, b.y, b.z, b.dx, b.dz, b.upright ? 1 : 0, b.reach);
		sound("cut", 3.0F, b.upright ? 1.12F : 0.92F);
	}

	private void blades(){
		for (Iterator<Blade> it = blades.iterator(); it.hasNext(); ){
			Blade b = it.next();
			double before = b.gone;
			b.gone += WaterRules.CUT_SPEED;
			double x = b.x + b.dx * b.gone, z = b.z + b.dz * b.gone;
			for (EntityLivingBase e : near(x, b.y, z, WaterRules.CUT_WIDE + 1.0D, 7.0D)){
				double along = (e.posX - b.x) * b.dx + (e.posZ - b.z) * b.dz, off = Math.abs((e.posX - b.x) * b.dz - (e.posZ - b.z) * b.dx), foot = e.boundingBox.minY - b.y;
				if (along < before - 0.4D || along > b.gone + 0.4D || off > (b.upright ? WaterRules.CUT_THIN : WaterRules.CUT_WIDE) + e.width / 2.0D) continue;
				if (foot > (b.upright ? WaterRules.CUT_TALL : WaterRules.CUT_LOW) - 0.15D || foot < -2.5D || b.struck.contains(e.getEntityId())) continue;
				b.struck.add(e.getEntityId());
				if (attack(e, 8)) fling(e, b.dx * 0.5D, 0.25D, b.dz * 0.5D);
			}
			if (b.gone >= b.reach) it.remove();
		}
	}

	// ---------------------------------------------------------------- the dive

	private void dive(int tick){
		if (tick < WaterRules.DIVE_GO){
			face(target, 20);
			return;
		}
		if (tick == WaterRules.DIVE_GO){
			show(WaterShow.MELT, boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ);
			sound("melt", 3.0F, 1.0F);
		}
		if (tick < WaterRules.DIVE_STOP && target != null){
			double dx = target.posX - boss.posX, dz = target.posZ - boss.posZ, far = Math.hypot(dx, dz), speed = Math.min(WaterRules.DIVE_SPEED, far * 0.5D) / Math.max(0.1D, far);
			boss.glide(dx * speed, dz * speed);
			boss.turnTo(target.posX, target.posZ, 30);
		}else boss.glide(0, 0);
		if (tick == WaterRules.DIVE_STOP){
			boss.motionX = boss.motionZ = 0;
			geyser(boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ, WaterRules.DIVE_RADIUS, 9, WaterRules.DIVE_OUT - tick);
		}
		if (tick == WaterRules.DIVE_OUT){
			show(WaterShow.EMERGE, boss.posX, boss.posY, boss.posZ);
			face(target, 360);
		}
	}

	private void geyser(double x, double y, double z, double radius, float damage, int ticks){
		Geyser g = new Geyser();
		g.x = x;
		g.y = y;
		g.z = z;
		g.radius = radius;
		g.damage = damage;
		g.left = ticks;
		geysers.add(g);
		show(WaterShow.GEYSER, x, y, z, radius, ticks);
	}

	private void geysers(){
		for (Iterator<Geyser> it = geysers.iterator(); it.hasNext(); ){
			Geyser g = it.next();
			if (--g.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(g.x, g.y, g.z, "arsmagica2:guardian.water.geyser", g.radius > 2.5D ? 3.5F : 2.2F, 0.9F + 0.2F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(g.x, g.y, g.z, g.radius, 5.0D)) if (attack(e, g.damage)) push(e, g.x, g.z, 0.3D, 0.75D);
		}
	}

	// ---------------------------------------------------------------- the whirlpool

	/** Whoever breathes in water, or swims well, is not drawn by it. */
	private static boolean swims(EntityLivingBase e){
		return e.isPotionActive(BuffList.swiftSwim.id) || e.isPotionActive(BuffList.waterBreathing.id) || e.isPotionActive(Potion.waterBreathing.id);
	}

	private void spin(int tick){
		if (tick == 1){
			show(WaterShow.SPIN, boss.posX, boss.posY, boss.posZ);
			sound("spin", 4.0F, 1.0F);
		}
		if (tick < WaterRules.SPIN_FROM) return;
		if (tick < WaterRules.SPIN_TO){
			if (target != null){
				double dx = target.posX - boss.posX, dz = target.posZ - boss.posZ, far = Math.max(0.1D, Math.hypot(dx, dz)), speed = far < 1.0D ? 0 : boss.isEnraged() ? 0.2D : 0.15D;
				boss.glide(dx / far * speed, dz / far * speed);
			}
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, WaterRules.SPIN_PULL, 5.0D)){
				double d = Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ);
				if (tick % 3 == 0 && !swims(e)){
					double k = 0.17D * (1.0D - 0.5D * d / WaterRules.SPIN_PULL), nx = (boss.posX - e.posX) / Math.max(0.3D, d), nz = (boss.posZ - e.posZ) / Math.max(0.3D, d);
					fling(e, (nx + nz * 0.5D) * k, 0, (nz - nx * 0.5D) * k);
				}
				if (d < WaterRules.SPIN_RADIUS && Math.abs(e.boundingBox.minY - boss.posY) < 3.0D) attack(e, 4);
			}
			return;
		}
		boss.glide(0, 0);
		if (tick != WaterRules.SPIN_TO) return;
		show(WaterShow.NEEDLE_END, boss.posX, boss.posY + 1.0D, boss.posZ);
		sound("burst", 3.0F, 1.0F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, WaterRules.SPIN_BURST, 4.0D)){
			attack(e, 6);
			push(e, boss.posX, boss.posZ, 1.2D, 0.5D);
		}
	}

	// ---------------------------------------------------------------- copies, and its fury

	private void split(int tick){
		face(target, 20);
		if (tick == 2) sound("gather", 3.0F, 1.2F);
		if (tick != WaterRules.CLONE_SPLIT) return;
		// stopped before this, it tries again soon
		cloneWait = WaterRules.CLONE_WAIT;
		sound("melt", 3.0F, 1.3F);
		double cx = target == null ? boss.posX : target.posX, cy = target == null ? boss.posY : target.posY, cz = target == null ? boss.posZ : target.posZ, start = boss.getRNG().nextDouble() * Math.PI * 2.0D;
		double[] own = {boss.posX, boss.posY, boss.posZ};
		double[][] spots = new double[3][];
		for (int i = 0; i < 3; i++) for (double r = 8.0D; r >= 4.0D && spots[i] == null; r -= 1.5D){
			double a = start + i * Math.PI * 2.0D / 3.0D;
			spots[i] = spot(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r);
		}
		if (spots[0] != null){
			show(WaterShow.SPLIT, own[0], own[1], own[2], spots[0][0], spots[0][1], spots[0][2]);
			boss.setPositionAndUpdate(spots[0][0], spots[0][1], spots[0][2]);
			face(target, 360);
		}
		side = boss.getRNG().nextBoolean() ? 1 : -1;
		for (int i = 1; i < 3; i++){
			if (spots[i] == null) continue;
			EntityWaterGuardian c = new EntityWaterGuardian(boss.worldObj);
			c.copy(boss);
			c.setLocationAndAngles(spots[i][0], spots[i][1], spots[i][2], boss.rotationYaw, 0);
			boss.worldObj.spawnEntityInWorld(c);
			c.getMoves().target = target;
			c.getMoves().face(target, 360);
			clones.add(c);
			show(WaterShow.SPLIT, own[0], own[1], own[2], spots[i][0], spots[i][1], spots[i][2]);
		}
		clonesLeft = WaterRules.CLONE_LAST;
	}

	/** Free ground there, inside of the barrier; null when there is none. */
	private double[] spot(double x, double from, double z){
		BossArena a = boss.getArena();
		if (a.isOpen() && Math.hypot(x - a.x(), z - a.z()) > BossArena.RADIUS - 2.5D) return null;
		double y = EarthShow.ground(boss.worldObj, x, from, z, 4, 6);
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		return EarthShow.solid(boss.worldObj, bx, by - 1, bz) && !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz) && !EarthShow.solid(boss.worldObj, bx, by + 2, bz) ? new double[]{x, y, z} : null;
	}

	private void clones(){
		if (boss.isClone()){
			// a copy flows around the same one as its master
			if (boss.getCurrentAction() == BossActions.IDLE && target != null) boss.circle(target, side, 6.0D, 9.0D, 0.15D);
			return;
		}
		if (clones.isEmpty()) return;
		for (Iterator<EntityWaterGuardian> it = clones.iterator(); it.hasNext(); ) if (it.next().isDead) it.remove();
		if (--clonesLeft <= 0) scatter(WaterShow.CLONE_GONE);
	}

	private void scatter(int how){
		for (EntityWaterGuardian c : new ArrayList<EntityWaterGuardian>(clones)) c.vanish(how);
		clones.clear();
	}

	/** The true one was struck: the others fall apart. */
	public boolean found(){
		if (clones.isEmpty()) return false;
		scatter(WaterShow.CLONE_GONE);
		return true;
	}

	/** Someone struck a copy: that sets its fury free, as it always did. */
	public void deceived(Entity by){
		scatter(WaterShow.CLONE_BURST);
		if (boss.getHealth() > 0) begin(BossActions.CASTING, by instanceof EntityLivingBase ? (EntityLivingBase)by : target);
	}

	private void fury(int tick){
		int arms = WaterRules.arms(boss.isEnraged());
		if (tick == 1){
			volley++;
			seed = boss.getRNG().nextInt(1 << 20);
			boss.motionX = boss.motionZ = 0;
			show(WaterShow.CHAOS, boss.posX, boss.posY, boss.posZ, seed, arms);
			sound("fury", 5.0F, 1.0F);
		}
		if (tick < WaterRules.CHAOS_FROM || tick > WaterRules.CHAOS_TO || (tick - WaterRules.CHAOS_FROM) % WaterRules.CHAOS_EVERY != 0) return;
		int first = (tick - WaterRules.CHAOS_FROM) / WaterRules.CHAOS_EVERY * arms;
		for (int i = first; i < first + arms; i++){
			double[] b = WaterRules.bullet(seed, arms, i);
			fly(new double[]{boss.posX + b[1], boss.posY + WaterRules.CHAOS_HIGH, boss.posZ + b[2]}, new double[]{b[1], 0, b[2]}, WaterRules.CHAOS_REACH, WaterRules.CHAOS_SPEED, 5).fury = true;
		}
		if (first % (arms * 4) == 0) sound("needle", 1.6F, 0.7F + 0.5F * boss.getRNG().nextFloat());
	}

	// ---------------------------------------------------------------- the flood

	private void open(int tick){
		face(target, 10);
		if (tick == 1) sound("gather", 4.0F, 0.8F);
		if (tick != WaterRules.FLOOD_OPEN) return;
		flood = new double[]{boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ};
		floodLeft = WaterRules.FLOOD_LAST;
		floodTick = 0;
		show(WaterShow.FLOOD, flood[0], flood[1], flood[2], WaterRules.FLOOD_RADIUS, WaterRules.FLOOD_LAST);
		sound("flood", 6.0F, 1.0F);
	}

	private void flood(){
		if (floodLeft <= 0) return;
		floodTick++;
		if (--floodLeft == 0){
			drain(WaterShow.FLOOD_END);
			return;
		}
		double high = WaterRules.flood(floodTick, floodLeft);
		for (EntityLivingBase e : near(flood[0], flood[1], flood[2], WaterRules.FLOOD_RADIUS, 6.0D)){
			if (!(e instanceof EntityPlayer) || ((EntityPlayer)e).capabilities.isCreativeMode) continue;
			double dx = e.posX - flood[0], dz = e.posZ - flood[2], d = Math.max(0.5D, Math.hypot(dx, dz));
			// a current that goes around, and a little inward
			if (floodTick % 4 == 0 && e.boundingBox.minY < flood[1] + high * 0.8D && !swims(e)) fling(e, (dz - dx * 0.4D) / d * 0.10D, 0, (-dx - dz * 0.4D) / d * 0.10D);
			if (floodTick % WaterRules.FLOOD_EVERY == 0 && floodLeft > WaterRules.GEYSER_WARN){
				double lead = floodTick / WaterRules.FLOOD_EVERY % 2 == 0 ? 0 : 12, x = e.posX + (e.posX - e.lastTickPosX) * lead, z = e.posZ + (e.posZ - e.lastTickPosZ) * lead;
				geyser(x, ground(x, e.posY, z), z, WaterRules.GEYSER_RADIUS, 8, WaterRules.GEYSER_WARN);
			}
		}
		if (floodTick % 30 == 0 && floodTick > 40 && floodLeft > WaterRules.GEYSER_WARN){
			double a = boss.getRNG().nextDouble() * Math.PI * 2, r = (WaterRules.FLOOD_RADIUS - 1.5D) * Math.sqrt(boss.getRNG().nextDouble()), x = flood[0] + Math.cos(a) * r, z = flood[2] + Math.sin(a) * r;
			geyser(x, ground(x, flood[1], z), z, WaterRules.GEYSER_RADIUS, 8, WaterRules.GEYSER_WARN);
		}
	}

	private void drain(int how){
		floodLeft = 0;
		geysers.clear();
		show(how, flood[0], flood[1], flood[2]);
	}

	public boolean floods(){
		return floodLeft > 0;
	}

	/** Frost on it, and all of its flood is ice. */
	public boolean freezeFlood(){
		if (floodLeft <= 0) return false;
		drain(WaterShow.FLOOD_ICE);
		return true;
	}

	// ---------------------------------------------------------------- helpers

	private static double square(double v){
		return v * v;
	}

	private static Vec3 vec(double[] p){
		return Vec3.createVectorHelper(p[0], p[1], p[2]);
	}

	private void show(int what, double... values){
		WaterShow.send(boss, what, values);
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.water." + name, volume, pitch);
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

	/** Living things in a circle on the ground, it and its copies apart. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e == boss || e instanceof EntityWaterGuardian || e.isDead || e.getHealth() <= 0) continue;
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
