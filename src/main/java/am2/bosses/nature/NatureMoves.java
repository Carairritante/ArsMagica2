package am2.bosses.nature;

import am2.bosses.BossActions;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.SpellElement;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The Nature Guardian's moves on the server: who is hurt, when and where. The times are in NatureRules. */
public final class NatureMoves {
	private static final class Scythe {
		double[] from, to, at;
		double side;
		int tick, ticks;
		/** Sent back by someone's reflection: it flies straight at him. */
		EntityLivingBase by;
	}

	private static final class Crescent {
		double x, y, z, dx, dz, gone;
		int wait;
		final Set<Integer> met = new HashSet<Integer>();
	}

	private static final class Root {
		double x, y, z;
		int left;
	}

	private final EntityNatureGuardian boss;
	private final List<Scythe> scythes = new ArrayList<Scythe>();
	private final List<Crescent> crescents = new ArrayList<Crescent>();
	private final List<Root> roots = new ArrayList<Root>();
	private final List<EntityNatureBlossom> blossoms = new ArrayList<EntityNatureBlossom>();
	private final Set<Integer> bashed = new HashSet<Integer>();
	private EntityLivingBase target;
	private int spinWait = 60, chargeWait, burrowWait = 80, bloomWait, harvestWait = 120, treeWait, reapWait, disarmed, frozen, broken, recover, bloomLeft, sown;
	private double[] way, out;
	private double[] tree;
	/** What is still to be torn out of the ground: x, z, radius, depth. A little every tick. */
	private final ArrayDeque<double[]> digging = new ArrayDeque<double[]>();
	private final Set<Long> dug = new HashSet<Long>();
	/** How far the snow has come, -1 when it does not fall. */
	private double snow = -1;
	private double base;
	private int slices;
	private double spinX, spinZ;
	/** Whom he follows with his eyes, where that was a tick ago, and how fast it goes. The game itself keeps no such thing of a player on the server. */
	private EntityLivingBase watched;
	private double wasX, wasZ, goesX, goesZ;

	public NatureMoves(EntityNatureGuardian boss){
		this.boss = boss;
	}

	public NatureRules.State state(boolean sees){
		NatureRules.State s = new NatureRules.State();
		s.enraged = boss.isEnraged();
		s.sees = sees;
		s.scythe = boss.hasScythe();
		s.shield = boss.shieldLeft() > 0;
		s.spin = spinWait <= 0;
		s.charge = chargeWait <= 0;
		s.burrow = burrowWait <= 0;
		s.bloom = bloomWait <= 0 && blossoms.isEmpty();
		s.harvest = harvestWait <= 0;
		s.winter = boss.isWinter();
		s.tree = treeWait <= 0;
		s.reap = reapWait <= 0;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		way = null;
		out = null;
		recover = 0;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case SPINNING: spinWait = NatureRules.SPIN_WAIT; frozen = 0; spinX = spinZ = 0; break;
		case SHIELD_BASH: chargeWait = NatureRules.CHARGE_WAIT; bashed.clear(); break;
		case VEIL: burrowWait = NatureRules.BURROW_WAIT; break;
		case DOMAIN: bloomWait = NatureRules.BLOOM_WAIT; break;
		case JUDGEMENT: harvestWait = NatureRules.HARVEST_WAIT; broken = 0; break;
		case ROCK_RAIN: treeWait = NatureRules.TREE_WAIT; broken = 0; tree = null; break;
		case RUNE_CUT: reapWait = NatureRules.REAP_WAIT; break;
		default: break;
		}
		if (action != BossActions.RISING && action != BossActions.ENRAGING && action != BossActions.STAGGERED && action != BossActions.VEIL) show(NatureShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		if (spinWait > 0) spinWait--;
		if (chargeWait > 0) chargeWait--;
		if (burrowWait > 0) burrowWait--;
		if (bloomWait > 0 && blossoms.isEmpty()) bloomWait--;
		if (harvestWait > 0) harvestWait--;
		if (treeWait > 0) treeWait--;
		if (reapWait > 0) reapWait--;
		scythes();
		crescents();
		roots();
		blossoms();
		ground();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		watch(target != null ? target : boss.getAttackTarget());
		int tick = boss.getTicksInCurrentAction();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case STRIKE: strike(tick); break;
		case THROWING_SICKLE: throwing(tick); break;
		case SPINNING: spin(tick); break;
		case SHIELD_BASH: bash(tick); break;
		case FISSURE: sprout(tick); break;
		case VEIL: burrow(tick); break;
		case DOMAIN: bloom(tick); break;
		case JUDGEMENT: harvest(tick); break;
		case ROCK_RAIN: tree(tick); break;
		case RUNE_CUT: reap(tick); break;
		default: break;
		}
		int length = NatureRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (length > 0 && tick >= length + recover) boss.finish();
	}

	private void watch(EntityLivingBase e){
		if (e == null || e != watched){
			goesX = goesZ = 0;
		}else{
			double dx = e.posX - wasX, dz = e.posZ - wasZ;
			// further than anybody runs: it was moved
			if (dx * dx + dz * dz > 2.25D) dx = dz = 0;
			goesX += (dx - goesX) * 0.35D;
			goesZ += (dz - goesZ) * 0.35D;
		}
		watched = e;
		if (e == null) return;
		wasX = e.posX;
		wasZ = e.posZ;
	}

	/** Staggered: what he was doing stops. What already left his hand does not. */
	public void stop(){
		if (boss.getCurrentAction() == BossActions.SPINNING) show(NatureShow.SPIN_END, boss.posX, boss.posY, boss.posZ);
		if (boss.getCurrentAction() == BossActions.JUDGEMENT){
			show(NatureShow.HARVEST_BREAK, boss.posX, boss.posY, boss.posZ);
			sound("shatter", 4.0F, 1.25F);
		}
		if (boss.getCurrentAction() == BossActions.ROCK_RAIN && tree != null){
			show(NatureShow.TREE_END, tree[0], tree[1], tree[2], 1);
			boss.worldObj.playSoundEffect(tree[0], tree[1], tree[2], "arsmagica2:guardian.nature.treefall", 8.0F, 1.0F);
		}
		if (boss.getCurrentAction() == BossActions.RUNE_CUT){
			show(NatureShow.REAP_END, boss.posX, boss.posY, boss.posZ);
			disarmed = 0;
		}
		boss.hide(false);
	}

	/** Dead, or gone: nothing of his stays. */
	public void clear(){
		scythes.clear();
		crescents.clear();
		roots.clear();
		for (EntityNatureBlossom b : new ArrayList<EntityNatureBlossom>(blossoms)) b.wither(false);
		blossoms.clear();
		boss.arm(true);
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			show(NatureShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick == NatureRules.RISE_OPEN){
			show(NatureShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			clear();
			show(NatureShow.ENRAGE, boss.posX, boss.posY, boss.posZ, boss.isWinter() ? 1 : 0);
			sound(boss.isWinter() ? "freeze" : "turn", 5.0F, 1.0F);
		}
		if (tick == NatureRules.ENRAGE_BURST){
			show(NatureShow.ENRAGED, boss.posX, boss.posY, boss.posZ, boss.isWinter() ? 1 : 0);
			if (boss.isWinter()) sound("winter", 7.0F, 1.0F);
			else sound("open", 5.0F, 0.85F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			boss.growShield();
			bloomWait = 0;
			treeWait = 0;
			if (boss.isWinter()) snow = 0;
			reapWait = 60;
		}
	}

	// ---------------------------------------------------------------- the three sweeps

	private void strike(int tick){
		int[] at = NatureRules.SWEEPS;
		boolean free = tick < at[0] - 3 || tick > at[0] && tick < at[1] - 3 || tick > at[1] && tick < at[2] - NatureRules.CRESCENT_WARN;
		if (free) face(target, 16);
		for (int i = 0; i < 3; i++){
			int seen = i == 0 ? 2 : at[i] - (i == 1 ? 11 : NatureRules.CRESCENT_WARN);
			if (tick == seen) show(NatureShow.SWEEP_WARN, boss.posX, boss.posY, boss.posZ, at[i] - seen, i);
			if (tick == at[i] - 4) step(i == 2 ? 0.25D : 0.55D);
			if (i == 2 && tick == at[i] - NatureRules.CRESCENT_WARN){
				double[] look = look();
				for (int j = boss.isEnraged() ? -1 : 0; j <= (boss.isEnraged() ? 1 : 0); j++) crescent(NatureRules.turn(look[0], look[1], j * 24.0D), NatureRules.CRESCENT_WARN);
			}
			if (tick != at[i]) continue;
			show(NatureShow.SWEEP, boss.posX, boss.posY, boss.posZ, boss.rotationYaw, i);
			sound("sweep", 3.0F, 1.05F - 0.12F * i);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, NatureRules.SWEEP_REACH, 4.0D))
				if (NatureRules.swept(boss.rotationYaw, e.posX - boss.posX, e.posZ - boss.posZ, e.width / 2.0D) && cut(e, 12)) push(e, boss.posX, boss.posZ, 0.45D, 0.2D);
		}
	}

	/** Goes toward his target at once, unless he is there. */
	private void step(double speed){
		if (target == null || boss.getDistanceToEntity(target) < 2.6D) return;
		double[] look = look();
		boss.addVelocity(look[0] * speed, 0, look[1] * speed);
	}

	private void crescent(double[] d, int wait){
		Crescent c = new Crescent();
		c.x = boss.posX + d[0] * 1.5D;
		c.z = boss.posZ + d[1] * 1.5D;
		c.y = boss.posY;
		c.dx = d[0];
		c.dz = d[1];
		c.wait = wait;
		crescents.add(c);
		show(NatureShow.CRESCENT, c.x, c.y, c.z, c.dx, c.dz, wait, NatureRules.CRESCENT_FAR);
	}

	private void crescents(){
		for (Iterator<Crescent> it = crescents.iterator(); it.hasNext(); ){
			Crescent c = it.next();
			if (--c.wait > 0) continue;
			if (c.wait == 0) boss.worldObj.playSoundEffect(c.x, c.y + 1, c.z, "arsmagica2:guardian.nature.crescent", 2.5F, 0.95F + 0.1F * boss.getRNG().nextFloat());
			double before = c.gone;
			c.gone += NatureRules.CRESCENT_SPEED;
			double x = c.x + c.dx * c.gone, z = c.z + c.dz * c.gone;
			c.y = EarthShow.ground(boss.worldObj, x, c.y, z, 3, 4);
			for (EntityLivingBase e : near(x, c.y, z, 4.0D, 5.0D)){
				double[] l = NatureRules.line(e.posX, e.posZ, c.x, c.z, c.dx, c.dz);
				if (l[1] < NatureRules.CRESCENT_HALF + e.width / 2.0D && l[0] > before - 0.7D && l[0] < c.gone + 0.5D && !c.met.contains(e.getEntityId()) && cut(e, 12)){
					c.met.add(e.getEntityId());
					push(e, c.x, c.z, 0.5D, 0.3D);
				}
			}
			if (c.gone >= NatureRules.CRESCENT_FAR) it.remove();
		}
	}

	// ---------------------------------------------------------------- the thrown scythe

	private double[] hand(){
		return new double[]{boss.posX, boss.posY + 1.5D, boss.posZ};
	}

	private void throwing(int tick){
		if (tick < NatureRules.THROW_GO - 6) face(target, 16);
		if (tick == NatureRules.THROW_GO - 10 && target != null){
			for (int i = 0; i < (boss.isEnraged() ? 2 : 1); i++){
				Scythe s = new Scythe();
				s.from = hand();
				s.to = new double[]{target.posX + goesX * 10, target.boundingBox.minY + 1.1D, target.posZ + goesZ * 10};
				s.at = s.from;
				s.side = i == 0 ? boss.ticksExisted % 2 * 2 - 1 : -scythes.get(scythes.size() - 1).side;
				s.tick = -10;
				s.ticks = NatureRules.THROW_FLY;
				scythes.add(s);
				show(NatureShow.SCYTHE, s.from[0], s.from[1], s.from[2], s.to[0], s.to[1], s.to[2], s.side, 10, s.ticks);
			}
		}
		if (tick == NatureRules.THROW_GO && !scythes.isEmpty()){
			boss.arm(false);
			disarmed = NatureRules.THROW_FLY + 4;
			sound("throw", 3.0F, 1.0F);
		}
	}

	private void scythes(){
		if (!boss.hasScythe() && --disarmed <= 0 && scythes.isEmpty()){
			boss.arm(true);
			sound("grow", 2.0F, 1.3F);
		}
		for (Iterator<Scythe> it = scythes.iterator(); it.hasNext(); ){
			Scythe s = it.next();
			if (++s.tick <= 0) continue;
			double k = s.tick / (double)s.ticks;
			double[] before = s.at;
			if (s.by != null){
				double[] home = hand();
				s.at = new double[]{s.from[0] + (home[0] - s.from[0]) * k, s.from[1] + (home[1] - s.from[1]) * k, s.from[2] + (home[2] - s.from[2]) * k};
				if (k < 1) continue;
				it.remove();
				boss.struckByHisOwn(s.by);
				disarmed = NatureRules.DISARMED;
				continue;
			}
			s.at = NatureRules.scythe(k, s.from, s.to, s.side);
			if (s.tick % 9 == 0) boss.worldObj.playSoundEffect(s.at[0], s.at[1], s.at[2], "arsmagica2:guardian.nature.whirl", 1.6F, 1.1F);
			if (k >= 1){
				it.remove();
				continue;
			}
			for (EntityLivingBase e : near(s.at[0], s.at[1], s.at[2], NatureRules.SCYTHE_RADIUS, 4.0D)){
				if (Math.abs(e.boundingBox.minY + e.height * 0.5D - s.at[1]) > 1.6D) continue;
				if (e.isPotionActive(BuffList.spellReflect.id)){
					e.removePotionEffect(BuffList.spellReflect.id);
					s.by = e;
					s.from = s.at;
					s.tick = 0;
					s.ticks = Math.max(4, (int)(e.getDistanceToEntity(boss) / 1.6D));
					show(NatureShow.SCYTHE_BACK, s.at[0], s.at[1], s.at[2], boss.posX, boss.posY + 2.6D, boss.posZ, s.ticks);
					boss.worldObj.playSoundEffect(s.at[0], s.at[1], s.at[2], "arsmagica2:guardian.nature.clang", 3.0F, 1.1F);
					// the other one falls with it
					for (Scythe o : scythes) if (o != s) o.ticks = Math.min(o.ticks, Math.max(o.tick + 1, 2));
					break;
				}
				if (cut(e, 12)) fling(e, (s.at[0] - before[0]) * 0.5D, 0.25D, (s.at[2] - before[2]) * 0.5D);
			}
		}
	}

	// ---------------------------------------------------------------- the whirl

	private void spin(int tick){
		if (tick < NatureRules.SPIN_FROM) face(target, 14);
		if (tick == 1){
			show(NatureShow.SPIN, boss.posX, boss.posY, boss.posZ);
			sound("grow", 3.0F, 0.8F);
		}
		if (tick < NatureRules.SPIN_FROM || tick > NatureRules.SPIN_TO) return;
		if ((tick - NatureRules.SPIN_FROM) % 18 == 0) sound("whirl", 3.0F, 0.8F + 0.002F * tick);
		double speed = (boss.isEnraged() ? 0.27D : 0.22D) + 0.0008D * tick;
		if (target != null){
			double dx = target.posX - boss.posX, dz = target.posZ - boss.posZ, length = Math.max(0.5D, Math.hypot(dx, dz));
			// it is heavy: it turns slowly toward whoever it follows
			spinX += (dx / length * speed - spinX) * 0.10D;
			spinZ += (dz / length * speed - spinZ) * 0.10D;
		}
		boss.motionX = spinX;
		boss.motionZ = spinZ;
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, boss.isEnraged() ? 9.0D : NatureRules.SPIN_RADIUS, 4.5D)){
			double d = Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ);
			if (d <= NatureRules.SPIN_RADIUS + e.width / 2.0D){
				if (e.attackEntityFrom(DamageSource.causeMobDamage(boss), 8)) push(e, boss.posX, boss.posZ, 0.55D, 0.32D);
			}else if (tick % 4 == 0) push(e, boss.posX, boss.posZ, -0.11D, 0.0D);
		}
		if (boss.isEnraged() && tick % 24 == 0) crescent(NatureRules.turn(1, 0, boss.getRNG().nextDouble() * 360.0D), 10);
		if (tick == NatureRules.SPIN_TO) show(NatureShow.SPIN_END, boss.posX, boss.posY, boss.posZ);
	}

	// ---------------------------------------------------------------- the shield

	private void bash(int tick){
		if (tick < NatureRules.CHARGE_GO - 8) face(target, 18);
		if (tick == NatureRules.CHARGE_GO - 8){
			way = look();
			show(NatureShow.CHARGE, boss.posX, boss.posY, boss.posZ, way[0], way[1], 8, NatureRules.CHARGE_FAR);
		}
		if (way == null || tick < NatureRules.CHARGE_GO || recover > 0) return;
		int run = tick - NatureRules.CHARGE_GO;
		if (run == 0) sound("charge", 3.0F, 1.0F);
		if (run >= NatureRules.CHARGE_FOR){
			boss.motionX *= 0.5D;
			boss.motionZ *= 0.5D;
			return;
		}
		boss.motionX = way[0] * NatureRules.CHARGE_SPEED;
		boss.motionZ = way[1] * NatureRules.CHARGE_SPEED;
		for (EntityLivingBase e : near(boss.posX + way[0] * 1.4D, boss.posY, boss.posZ + way[1] * 1.4D, 1.9D, 4.0D)){
			if (!bashed.add(e.getEntityId())) continue;
			e.attackEntityFrom(DamageSource.causeMobDamage(boss), 2);
			// as it always threw them
			fling(e, way[0] * 4.0D, 0.325D, way[1] * 4.0D);
			hit(e.posX, e.boundingBox.minY + 1.0D, e.posZ);
		}
		if (run > 1 && boss.isCollidedHorizontally){
			// a trunk, or a wall of somebody's, in his way
			boss.motionX = -way[0] * 0.4D;
			boss.motionZ = -way[1] * 0.4D;
			recover = 26;
			hit(boss.posX + way[0] * 1.5D, boss.posY + 2.0D, boss.posZ + way[1] * 1.5D);
			boss.wearShield(NatureRules.SHIELD_WALL, false);
		}
	}

	private void hit(double x, double y, double z){
		show(NatureShow.BASH, x, y, z);
		boss.worldObj.playSoundEffect(x, y, z, "arsmagica2:guardian.nature.clang", 3.0F, 0.75F);
	}

	// ---------------------------------------------------------------- roots

	private void sprout(int tick){
		face(target, 10);
		if (tick == 7) sound("ground", 2.5F, 1.0F);
		int since = tick - NatureRules.ROOTS_FIRST, count = NatureRules.roots(boss.isEnraged());
		if (since < 0 || since % NatureRules.ROOTS_EVERY != 0 || since / NatureRules.ROOTS_EVERY >= count || target == null) return;
		int i = since / NatureRules.ROOTS_EVERY;
		double lead = i % 3 == 0 ? 0 : i % 3 == 1 ? 12 : 5, a = boss.getRNG().nextDouble() * Math.PI * 2.0D, off = i % 3 == 2 ? 3.2D : 0;
		root(target.posX + goesX * lead + Math.cos(a) * off, target.posY, target.posZ + goesZ * lead + Math.sin(a) * off);
	}

	private void root(double x, double y, double z){
		Root r = new Root();
		r.x = x;
		r.z = z;
		r.y = ground(x, y, z);
		r.left = NatureRules.ROOTS_WARN;
		roots.add(r);
		show(NatureShow.ROOTS, r.x, r.y, r.z, NatureRules.ROOTS_RADIUS, r.left, 0);
	}

	private void roots(){
		for (Iterator<Root> it = roots.iterator(); it.hasNext(); ){
			Root r = it.next();
			if (--r.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(r.x, r.y, r.z, "arsmagica2:guardian.nature.root", 2.2F, 0.9F + 0.2F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(r.x, r.y, r.z, NatureRules.ROOTS_RADIUS, 4.0D)) if (cut(e, 8)) push(e, r.x, r.z, 0.2D, 0.6D);
		}
	}

	// ---------------------------------------------------------------- under the ground

	private void burrow(int tick){
		if (tick < NatureRules.BURROW_IN) face(target, 20);
		if (tick == 2) sound("ground", 3.0F, 0.85F);
		if (tick == 3) show(NatureShow.SINK, boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ);
		if (tick == NatureRules.BURROW_IN){
			boss.hide(true);
			sound("root", 3.0F, 0.8F);
		}
		if (tick == NatureRules.BURROW_AIM){
			out = target == null ? new double[]{boss.posX, boss.posY, boss.posZ} : place(target.posX + goesX * 7, target.posY, target.posZ + goesZ * 7);
			int left = NatureRules.BURROW_OUT - tick;
			show(NatureShow.BURROW, boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ, out[0], out[1], out[2], left);
			show(NatureShow.ROOTS, out[0], out[1], out[2], NatureRules.BURROW_RADIUS, left, 1);
			boss.worldObj.playSoundEffect(out[0], out[1], out[2], "arsmagica2:guardian.nature.burrow", 3.0F, 1.0F);
		}
		// there a little before he is seen, so that nobody sees him slide
		if (tick == NatureRules.BURROW_OUT - 5 && out != null) boss.setPositionAndUpdate(out[0], out[1], out[2]);
		if (tick == NatureRules.BURROW_OUT - 4) face(target, 360);
		if (tick != NatureRules.BURROW_OUT) return;
		if (out == null) out = new double[]{boss.posX, boss.posY, boss.posZ};
		boss.hide(false);
		sound("root", 4.0F, 0.6F);
		for (EntityLivingBase e : near(out[0], out[1], out[2], NatureRules.BURROW_RADIUS, 4.5D)) if (cut(e, 10)) push(e, out[0], out[2], 0.4D, 0.85D);
	}

	/** Where he can stand near a point: there, or around it. Never outside of the barrier. */
	private double[] place(double x, double y, double z){
		World world = boss.worldObj;
		for (int i = 0; i < 25; i++){
			double a = i * 2.4D, r = 0.55D * Math.sqrt(i) * 1.6D, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
			if (boss.getArena().isOpen() && Math.hypot(px - boss.getArena().x(), pz - boss.getArena().z()) > BossArena.RADIUS - 2.5D) continue;
			double py = EarthShow.ground(world, px, y, pz, 4, 7);
			int bx = MathHelper.floor_double(px), by = MathHelper.floor_double(py), bz = MathHelper.floor_double(pz);
			if (EarthShow.solid(world, bx, by - 1, bz) && !EarthShow.solid(world, bx, by, bz) && !EarthShow.solid(world, bx, by + 1, bz) && !world.getBlock(bx, by, bz).getMaterial().isLiquid()) return new double[]{px, py, pz};
		}
		return new double[]{boss.posX, boss.posY, boss.posZ};
	}

	// ---------------------------------------------------------------- the garden

	private void bloom(int tick){
		if (tick == 2) sound("grow", 4.0F, 1.25F);
		if (tick != NatureRules.BLOOM_SOW) return;
		show(NatureShow.BLOOM, boss.posX, boss.posY, boss.posZ);
		sound("bloom", 4.0F, 1.0F);
		double start = boss.getRNG().nextDouble() * Math.PI * 2.0D;
		sown = 0;
		for (int i = 0; i < 3; i++){
			double a = start + i * Math.PI * 2.0D / 3.0D;
			double[] at = place(boss.posX + Math.cos(a) * 7.5D, boss.posY, boss.posZ + Math.sin(a) * 7.5D);
			EntityNatureBlossom b = new EntityNatureBlossom(boss.worldObj);
			b.sow(boss);
			b.setPosition(at[0], at[1], at[2]);
			if (!boss.worldObj.spawnEntityInWorld(b)) continue;
			blossoms.add(b);
			sown++;
		}
		bloomLeft = NatureRules.BLOOM_LAST;
	}

	private void blossoms(){
		if (blossoms.isEmpty()) return;
		for (Iterator<EntityNatureBlossom> it = blossoms.iterator(); it.hasNext(); ) if (it.next().isDead) it.remove();
		if (blossoms.isEmpty()){
			// every one of them was cut down: what held him up is gone
			if (sown > 0 && bloomLeft > 1) boss.stagger();
			return;
		}
		if (--bloomLeft <= 0){
			for (EntityNatureBlossom b : new ArrayList<EntityNatureBlossom>(blossoms)) b.wither(false);
			blossoms.clear();
			return;
		}
		if (bloomLeft % NatureRules.BLOOM_EVERY == 0 && boss.getHealth() < boss.getMaxHealth() * 0.5F) boss.heal(NatureRules.BLOOM_HEAL * blossoms.size());
	}

	// ---------------------------------------------------------------- the last harvest

	private void harvest(int tick){
		if (tick < NatureRules.HARVEST_AIM) face(target, 14);
		if (tick == 1){
			show(NatureShow.HARVEST, boss.posX, boss.posY, boss.posZ);
			sound("gather", 5.0F, 0.96F);
		}
		if (tick == NatureRules.HARVEST_AIM){
			way = look();
			for (double[] d : lines()) show(NatureShow.HARVEST_LINE, boss.posX, boss.posY, boss.posZ, d[0], d[1], NatureRules.HARVEST_CUT - tick);
		}
		if (tick != NatureRules.HARVEST_CUT || way == null) return;
		show(NatureShow.HARVEST_CUT, boss.posX, boss.posY, boss.posZ, way[0], way[1]);
		sound("harvest", 8.0F, 1.0F);
		for (double[] d : lines()) trench(boss.posX, boss.posZ, d[0], d[1], 3.0D, 1.5D);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, NatureRules.HARVEST_FAR, 16.0D)){
			for (double[] d : lines()){
				double[] l = NatureRules.line(e.posX, e.posZ, boss.posX, boss.posZ, d[0], d[1]);
				if (l[0] <= -2.0D || l[0] >= NatureRules.HARVEST_FAR || l[1] >= NatureRules.HARVEST_HALF + e.width / 2.0D) continue;
				if (cut(e, 18)) fling(e, d[0] * 0.9D, 0.6D, d[1] * 0.9D);
				break;
			}
		}
	}

	/** Where the harvest falls: one line, and in winter one more to each side. */
	private double[][] lines(){
		return !boss.isWinter() ? new double[][]{way} : new double[][]{way, NatureRules.turn(way[0], way[1], NatureRules.HARVEST_FAN), NatureRules.turn(way[0], way[1], -NatureRules.HARVEST_FAN)};
	}

	// ---------------------------------------------------------------- winter

	/** He takes root, and the tree at the end of the world grows behind him. */
	private void tree(int tick){
		if (tick < 6) face(target, 20);
		if (tick == 6){
			double[] look = look();
			double x = boss.posX - look[0] * NatureRules.TREE_BACK, z = boss.posZ - look[1] * NatureRules.TREE_BACK;
			tree = new double[]{x, ground(x, boss.posY, z), z};
			base = Math.toDegrees(Math.atan2(look[0], look[1]));
			show(NatureShow.TREE, tree[0], tree[1], tree[2], base, look[0], look[1]);
			boss.worldObj.playSoundEffect(tree[0], tree[1], tree[2], "arsmagica2:guardian.nature.treerise", 7.0F, 1.0F);
		}
		if (tree == null) return;
		for (int i = 0; i < 3; i++){
			if (tick == NatureRules.SLAMS[i] - NatureRules.SLAM_WARN[i]){
				int at = target == null ? 0 : NatureRules.slice(target.posX - tree[0], target.posZ - tree[2], base);
				slices = NatureRules.slices(i, at + (boss.getRNG().nextBoolean() ? 1 : 7));
				show(NatureShow.SLAM, tree[0], tree[1], tree[2], slices, NatureRules.SLAM_WARN[i]);
				boss.worldObj.playSoundEffect(tree[0], tree[1], tree[2], "arsmagica2:guardian.nature.lift", 6.0F, 28.0F / NatureRules.SLAM_WARN[i]);
			}
			if (tick != NatureRules.SLAMS[i]) continue;
			boss.worldObj.playSoundEffect(tree[0], tree[1], tree[2], "arsmagica2:guardian.nature.slam", 8.0F, 1.05F - 0.08F * i);
			for (int j = 0; j < 8; j++) if ((slices >> j & 1) != 0){
				double a = Math.toRadians(base + j * NatureRules.SLICE);
				trench(tree[0], tree[2], Math.sin(a), Math.cos(a), 6.5D, 1.9D);
			}
			for (EntityLivingBase e : near(tree[0], tree[1], tree[2], NatureRules.TREE_FAR, 6.0D)){
				double dx = e.posX - tree[0], dz = e.posZ - tree[2];
				if ((slices >> NatureRules.slice(dx, dz, base) & 1) != 0 && cut(e, 16)) push(e, tree[0], tree[2], 0.7D, 0.8D);
			}
		}
		if (tick != NatureRules.TREE_END - 1) return;
		show(NatureShow.TREE_END, tree[0], tree[1], tree[2], 0);
		boss.worldObj.playSoundEffect(tree[0], tree[1], tree[2], "arsmagica2:guardian.nature.ground", 6.0F, 0.6F);
	}

	/** The scythe grows until it reaches from one side of the field to the other, and he turns. */
	private void reap(int tick){
		if (tick < 6) face(target, 20);
		if (tick == 6){
			double[] look = look();
			base = Math.toDegrees(Math.atan2(look[0], look[1])) + 90.0D;
			show(NatureShow.REAP, boss.posX, boss.posY, boss.posZ, base);
			sound("grow", 5.0F, 0.6F);
		}
		if (tick == NatureRules.REAP_GROW){
			boss.arm(false);
			disarmed = NatureRules.REAP_END - 8 - tick;
		}
		if (tick == NatureRules.REAP_FIRST || tick == NatureRules.REAP_SECOND) sound("reap", 7.0F, tick == NatureRules.REAP_FIRST ? 1.0F : (float)NatureRules.REAP_LAP / NatureRules.REAP_LAP2);
		double from = NatureRules.reap(tick - 1), to = NatureRules.reap(tick);
		if (from == to || tick == NatureRules.REAP_SECOND) return;
		mow(from, to);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, NatureRules.REAP_FAR, 5.0D)){
			double dx = e.posX - boss.posX, dz = e.posZ - boss.posZ;
			if (Math.hypot(dx, dz) < NatureRules.REAP_NEAR || !NatureRules.reaped(Math.toDegrees(Math.atan2(dx, dz)) - base, from, to)) continue;
			// over it, if his feet are off the ground
			if (e.boundingBox.minY - ground(e.posX, e.boundingBox.minY, e.posZ) >= NatureRules.REAP_JUMP) continue;
			if (cut(e, 16)) push(e, boss.posX, boss.posZ, 0.8D, 0.5D);
		}
	}

	// ---------------------------------------------------------------- the field

	/** A furrow from a point to the barrier. Only inside of an arena, that puts it all back. */
	private void trench(double x, double z, double dx, double dz, double from, double radius){
		if (!boss.getArena().isOpen()) return;
		for (double d = from; d < BossArena.RADIUS * 2; d += radius * 1.3D){
			double px = x + dx * d, pz = z + dz * d;
			if (Math.hypot(px - boss.getArena().x(), pz - boss.getArena().z()) < BossArena.RADIUS - 1.0D && dug.add((long)MathHelper.floor_double(px / 2) << 32 ^ MathHelper.floor_double(pz / 2) & 0xFFFFFFFFL)) digging.add(new double[]{px, pz, radius, 2});
		}
	}

	/** What stands in the way of the great scythe is cut down: two blocks above the ground he stands on. */
	private void mow(double from, double to){
		if (!boss.getArena().isOpen()) return;
		int y = MathHelper.floor_double(boss.posY + 0.1D);
		for (double r = NatureRules.REAP_NEAR; r < NatureRules.REAP_FAR; r += 0.9D) for (double a = Math.min(from, to); a <= Math.max(from, to); a += 50.0D / r){
			double q = Math.toRadians(base + a);
			int x = MathHelper.floor_double(boss.posX + Math.sin(q) * r), z = MathHelper.floor_double(boss.posZ + Math.cos(q) * r);
			for (int i = 0; i < 2; i++) if (!boss.worldObj.isAirBlock(x, y + i, z)) boss.getArena().take(x, y + i, z);
		}
	}

	private void ground(){
		BossArena arena = boss.getArena();
		if (!arena.isOpen()){
			digging.clear();
			dug.clear();
			snow = -1;
			return;
		}
		for (int i = 0; i < 4 && !digging.isEmpty(); i++){
			double[] d = digging.poll();
			arena.crater(d[0], ground(d[0], arena.y(), d[1]), d[1], d[2], d[3]);
		}
		if (snow < 0) return;
		double before = snow;
		snow += 0.45D;
		for (int x = MathHelper.floor_double(-snow); x <= snow; x++) for (int z = MathHelper.floor_double(-snow); z <= snow; z++){
			double far = Math.hypot(x, z);
			if (far < before || far >= snow || boss.getRNG().nextInt(6) == 0) continue;
			int bx = MathHelper.floor_double(arena.x()) + x, bz = MathHelper.floor_double(arena.z()) + z, by = MathHelper.floor_double(ground(bx + 0.5D, arena.y(), bz + 0.5D) + 0.1D) - 1;
			arena.put(bx, by, bz, Blocks.snow, 0);
		}
		if (snow > BossArena.RADIUS) snow = -1;
	}

	/** A spell got to him: some of them stop what he is doing. */
	public void struckBySpell(SpellElement element){
		int tick = boss.getTicksInCurrentAction();
		if (boss.getCurrentAction() == BossActions.JUDGEMENT && tick < NatureRules.HARVEST_CUT){
			broken += element == SpellElement.FIRE ? 2 : 1;
			if (broken >= NatureRules.HARVEST_BREAK) boss.stagger();
		}
		if (boss.getCurrentAction() == BossActions.ROCK_RAIN && tick < NatureRules.SLAMS[2]){
			broken += element == SpellElement.FIRE ? 2 : 1;
			if (broken >= NatureRules.TREE_BREAK) boss.stagger();
		}
		if (boss.getCurrentAction() == BossActions.SPINNING && tick < NatureRules.SPIN_TO && element == SpellElement.FROST && ++frozen >= NatureRules.SPIN_FREEZE) boss.stagger();
	}

	// ---------------------------------------------------------------- helpers

	void show(int what, double... values){
		NatureShow.send(boss, what, values);
	}

	void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.nature." + name, volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 3, 6);
	}

	private double[] look(){
		double yaw = Math.toRadians(boss.rotationYaw);
		return new double[]{-Math.sin(yaw), Math.cos(yaw)};
	}

	public void face(EntityLivingBase e, float most){
		if (e != null) boss.turnTo(e.posX, e.posZ, most);
	}

	/** Living things in a circle on the ground, he and what is his apart. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e == boss || e instanceof EntityNatureGuardian || e instanceof EntityNatureBlossom || e.isDead || e.getHealth() <= 0) continue;
			if (Math.hypot(e.posX - x, e.posZ - z) <= radius + e.width / 2.0D) found.add(e);
		}
		return found;
	}

	/** Thorns, that no armour stops: the scythe always cut like that. */
	private boolean cut(EntityLivingBase e, float damage){
		return e.attackEntityFrom(DamageSources.causeEntityCactusDamage(boss, true), damage);
	}

	private void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, length = Math.max(0.3D, Math.hypot(dx, dz));
		fling(e, dx / length * away, up, dz / length * away);
	}

	private void fling(Entity e, double x, double y, double z){
		if (e instanceof EntityPlayer){
			if (!((EntityPlayer)e).capabilities.disableDamage) AMNetHandler.INSTANCE.sendVelocityAddPacket(e.worldObj, (EntityLivingBase)e, x, y, z);
		}else e.addVelocity(x, y, z);
	}
}
