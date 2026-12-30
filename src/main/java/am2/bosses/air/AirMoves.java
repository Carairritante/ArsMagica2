package am2.bosses.air;

import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Air Guardian's moves on the server: who is hurt, when and where. The times are in AirRules. */
public final class AirMoves {
	private static final class Whirl {
		double x, y, z, angle;
		int id, left;
		/** Sent back by someone's Repel: it flies to him now. */
		boolean returned;
		EntityLivingBase by;
		final Map<Integer, Integer> met = new HashMap<Integer, Integer>();
	}

	/** An edge of wind: a line from side to side, across the way it goes. */
	private static final class Blade {
		double[] at, d, side;
		double length, gone;
		final Set<Integer> cut = new HashSet<Integer>();
	}

	private static final class Cut {
		double x, y, z, dx, dz, length;
		int left;
	}

	private final EntityAirGuardian boss;
	private final List<Whirl> whirls = new ArrayList<Whirl>();
	private final List<Blade> blades = new ArrayList<Blade>();
	private final List<Cut> cuts = new ArrayList<Cut>();
	/** Who fell off and is being carried back, and for how many ticks. */
	private final Map<Integer, Integer> carried = new HashMap<Integer, Integer>();
	private EntityLivingBase target;
	private int spinWait = 80, diveWait = 100, eyeWait, number;
	private double[] line, mark, storm, aim;
	/** Where the target was, and its pace: a player on the server never says how fast he goes. */
	private double[] seen;
	private final double[] pace = new double[2];
	private int seenId;
	private final List<Integer> swept = new ArrayList<Integer>();
	private double eyeSeed;

	public AirMoves(EntityAirGuardian boss){
		this.boss = boss;
	}

	public AirRules.State state(){
		AirRules.State s = new AirRules.State();
		s.enraged = boss.isEnraged();
		s.spin = spinWait <= 0;
		s.dive = diveWait <= 0;
		s.eye = eyeWait <= 0;
		s.whirls = whirls.size();
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		line = mark = aim = null;
		swept.clear();
		boss.drift(0, 0);
		boss.setCurrentAction(action);
		switch (action){
		case SPINNING: spinWait = AirRules.SPIN_WAIT; break;
		case LEAPING: diveWait = AirRules.DIVE_WAIT; break;
		case DOMAIN: eyeWait = AirRules.EYE_WAIT; break;
		case LAUNCHING: case VOLLEY: case CHARGE: break;
		default: return;
		}
		show(AirShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		BossActions action = boss.getCurrentAction();
		if (spinWait > 0 && action != BossActions.SPINNING) spinWait--;
		if (diveWait > 0) diveWait--;
		if (eyeWait > 0) eyeWait--;
		whirls();
		blades();
		cuts();
		carry();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		watch();
		int tick = boss.getTicksInCurrentAction();
		switch (action){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case LAUNCHING: launch(tick); break;
		case VOLLEY: volley(tick); break;
		case CHARGE: step(tick); break;
		case SPINNING: spin(tick); break;
		case LEAPING: dive(tick); break;
		case DOMAIN: storm(tick); break;
		default: break;
		}
		if (boss.getCurrentAction() != action) return;
		int length = AirRules.length(action, boss.isEnraged());
		if (length > 0 && tick >= length) boss.finish();
	}

	private void watch(){
		if (target == null || seen == null || seenId != target.getEntityId()) pace[0] = pace[1] = 0;
		else {
			pace[0] = AirRules.pace(pace[0], target.posX - seen[0]);
			pace[1] = AirRules.pace(pace[1], target.posZ - seen[1]);
		}
		seen = target == null ? null : new double[]{target.posX, target.posZ};
		seenId = target == null ? 0 : target.getEntityId();
	}

	/** Dead, or gone, or changed: nothing of his stays in the air. */
	public void clear(){
		for (Whirl w : whirls) show(AirShow.WHIRL_END, w.x, w.y, w.z, w.id);
		whirls.clear();
		blades.clear();
		cuts.clear();
	}

	/** He lost his concentration: what he was holding together falls apart. */
	public void broken(){
		if (AirRules.held(boss.getCurrentAction())) show(AirShow.SPIN_END, boss.posX, boss.posY, boss.posZ, 0);
		cuts.clear();
		if (boss.getCurrentAction() == BossActions.SPINNING || boss.getCurrentAction() == BossActions.DOMAIN) sound("gust", 4.0F, 0.7F);
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		// it appears facing whoever called it; a turn in its first ticks is lost, since the clients do not have it yet
		EntityPlayer near = tick >= 8 && tick < 40 ? boss.worldObj.getClosestPlayerToEntity(boss, 40.0D) : null;
		if (near != null) boss.turnTo(near.posX, near.posZ, tick == 8 ? 180 : 12);
		if (tick == 1){
			show(AirShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick >= 42 && tick < 74 && (tick - 42) % 4 == 0) sound("feather", 1.8F, 0.8F + 0.05F * ((tick - 42) / 4));
		if (tick == AirRules.RISE_OPEN){
			show(AirShow.OPEN, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			clear();
			show(AirShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.arcane.gather", 4.0F, 1.35F);
		}
		if (tick == AirRules.ENRAGE_BURST){
			show(AirShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 0.75F);
			sound("burst", 4.0F, 0.8F);
			boss.focus(AirRules.FOCUS);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			eyeWait = 0;
		}
	}

	// ---------------------------------------------------------------- whirlwinds

	private void launch(int tick){
		face(target, 14);
		int since = tick - AirRules.WHIRL_FIRST, i = since / AirRules.WHIRL_EVERY;
		if (since < 0 || since % AirRules.WHIRL_EVERY != 0 || i >= AirRules.whirls(boss.isEnraged())) return;
		Whirl w = new Whirl();
		double yaw = Math.toRadians(boss.rotationYaw), side = i % 2 == 0 ? 1 : -1;
		w.angle = yaw + Math.PI / 2 + side * (i == 2 ? 0 : 0.9D);
		w.x = boss.posX + Math.cos(w.angle) * 1.8D;
		w.z = boss.posZ + Math.sin(w.angle) * 1.8D;
		w.y = ground(w.x, boss.posY, w.z);
		w.id = boss.getEntityId() * 1000 + ++number % 1000;
		w.left = AirRules.WHIRL_LAST;
		whirls.add(w);
		show(AirShow.WHIRL, w.x, w.y, w.z, w.id, 0);
		sound("whirl", 2.0F, 0.95F + 0.1F * i);
	}

	private void whirls(){
		for (Iterator<Whirl> it = new ArrayList<Whirl>(whirls).iterator(); it.hasNext(); ){
			Whirl w = it.next();
			w.left--;
			EntityLivingBase to = w.returned ? boss : prey(w);
			double speed = w.returned ? AirRules.WHIRL_BACK : AirRules.WHIRL_SPEED * (boss.isEnraged() ? 1.2D : 1.0D);
			if (to != null){
				double wanted = Math.atan2(to.posZ - w.z, to.posX - w.x);
				w.angle = AirRules.turn(w.angle, wanted, w.returned ? 9 : 0.13D);
			}
			double nx = w.x + Math.cos(w.angle) * speed, nz = w.z + Math.sin(w.angle) * speed;
			double floor = ground(nx, w.y, nz), wantY = to != null && Math.abs(to.posY - floor) > 2.5D ? to.posY : floor;
			w.y += Math.max(-0.3D, Math.min(0.3D, wantY - w.y));
			if (blocked(w.x, w.y, w.z, nx, nz)) w.angle += w.returned ? 0 : Math.PI * 0.6D;
			else {
				w.x = nx;
				w.z = nz;
			}
			if (w.returned && Math.hypot(w.x - boss.posX, w.z - boss.posZ) < 1.4D){
				end(w);
				boss.struckByHisOwn(w.by);
				continue;
			}
			if (w.left <= 0){
				end(w);
				continue;
			}
			if (w.left % 3 == 0) show(AirShow.WHIRL, w.x, w.y, w.z, w.id, w.returned ? 1 : 0);
			if (w.left % 34 == 0) boss.worldObj.playSoundEffect(w.x, w.y + 1, w.z, "arsmagica2:guardian.air.whirl", 1.1F, 1.1F);
			if (!w.returned) for (EntityLivingBase e : near(w.x, w.y + 1, w.z, AirRules.WHIRL_RADIUS, 2.2D)) meet(w, e);
		}
	}

	private void meet(Whirl w, EntityLivingBase e){
		Integer last = w.met.get(e.getEntityId());
		if (last != null && last - w.left < 20) return;
		w.met.put(e.getEntityId(), w.left);
		if (!attack(e, 4)) return;
		show(AirShow.STRUCK, e.posX, e.boundingBox.minY, e.posZ);
		if (e instanceof EntityPlayer && boss.getRNG().nextInt(100) < 10) undress((EntityPlayer)e);
		fling(e, Math.cos(w.angle) * 0.2D, 0.8D, Math.sin(w.angle) * 0.2D);
		boss.worldObj.playSoundEffect(e.posX, e.posY, e.posZ, "arsmagica2:guardian.air.gust", 1.6F, 1.2F);
	}

	/** His whirlwinds always did this: now and then the wind takes off a piece of armour. It is never lost. */
	private void undress(EntityPlayer player){
		int slot = player.inventory.mainInventory.length + boss.getRNG().nextInt(4);
		ItemStack worn = player.inventory.getStackInSlot(slot);
		if (worn == null) return;
		player.inventory.setInventorySlotContents(slot, null);
		if (!player.inventory.addItemStackToInventory(worn)) player.dropPlayerItemWithRandomChoice(worn, false);
	}

	private EntityLivingBase prey(Whirl w){
		EntityLivingBase best = target != null ? target : boss.getAttackTarget();
		double far = best == null ? 900 : best.getDistanceSq(w.x, w.y, w.z);
		for (Object o : boss.worldObj.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			double d = p.getDistanceSq(w.x, w.y, w.z);
			if (d < far && p.isEntityAlive() && !p.capabilities.disableDamage){
				far = d;
				best = p;
			}
		}
		return best;
	}

	private void end(Whirl w){
		whirls.remove(w);
		show(AirShow.WHIRL_END, w.x, w.y, w.z, w.id);
	}

	/** Repel, cast near them, turns his own whirlwinds on him. */
	public boolean repel(EntityLivingBase caster){
		boolean any = false;
		for (Whirl w : whirls){
			if (w.returned || Math.hypot(w.x - caster.posX, w.z - caster.posZ) > 9.0D || Math.abs(w.y - caster.posY) > 6.0D) continue;
			w.returned = any = true;
			w.by = caster;
			w.left = 80;
			show(AirShow.WHIRL, w.x, w.y, w.z, w.id, 1);
		}
		if (any) caster.worldObj.playSoundEffect(caster.posX, caster.posY, caster.posZ, "arsmagica2:guardian.air.gust", 3.0F, 1.4F);
		return any;
	}

	// ---------------------------------------------------------------- blades

	private void volley(int tick){
		face(target, 16);
		int since = tick - AirRules.BLADE_FIRST, i = since / AirRules.BLADE_EVERY;
		if (since < 0 || since % AirRules.BLADE_EVERY != 0 || i >= AirRules.blades(boss.isEnraged()) || target == null) return;
		boolean lies = AirRules.lies(i);
		double lead = AirRules.lead(i, Math.sqrt(boss.getDistanceSq(target.posX, boss.posY, target.posZ))), tx = target.posX + pace[0] * lead, tz = target.posZ + pace[1] * lead;
		double floor = ground(target.posX, target.boundingBox.minY, target.posZ), feet = target.boundingBox.minY - floor > 2.5D ? target.boundingBox.minY : floor, up = lies ? AirRules.BLADE_LOW : 1.6D;
		double from = Math.abs(feet - boss.posY) < 1.5D ? feet + up : boss.posY + 1.5D;
		double dx = tx - boss.posX, dy = feet + up - from, dz = tz - boss.posZ, l = Math.max(0.1D, Math.sqrt(dx * dx + dy * dy + dz * dz));
		blade(boss.posX, from, boss.posZ, new double[]{dx / l, dy / l, dz / l}, lies);
		sound("blade", 2.4F, 0.95F + 0.07F * i);
	}

	private void blade(double x, double y, double z, double[] d, boolean lies){
		Blade b = new Blade();
		b.d = d;
		b.at = new double[]{x + b.d[0] * 1.5D, y, z + b.d[2] * 1.5D};
		double flat = Math.max(0.01D, Math.hypot(b.d[0], b.d[2]));
		b.side = lies ? new double[]{-b.d[2] / flat, 0, b.d[0] / flat} : new double[]{0, 1, 0};
		double[] to = {b.at[0] + b.d[0] * AirRules.BLADE_REACH, b.at[1] + b.d[1] * AirRules.BLADE_REACH, b.at[2] + b.d[2] * AirRules.BLADE_REACH};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(b.at), vec(to));
		b.length = block == null || block.hitVec == null ? AirRules.BLADE_REACH : Math.max(0.5D, block.hitVec.distanceTo(vec(b.at)));
		blades.add(b);
		show(AirShow.BLADE, b.at[0], b.at[1], b.at[2], b.d[0], b.d[1], b.d[2], b.length, lies ? 1 : 0);
	}

	private void blades(){
		for (Iterator<Blade> it = blades.iterator(); it.hasNext(); ){
			Blade b = it.next();
			double step = Math.min(AirRules.BLADE_SPEED, b.length - b.gone);
			double[] p = {b.at[0] + b.d[0] * b.gone, b.at[1] + b.d[1] * b.gone, b.at[2] + b.d[2] * b.gone};
			for (EntityLivingBase e : near(p[0], p[1], p[2], AirRules.BLADE_HALF + 2.0D, 5.0D)){
				if (b.cut.contains(e.getEntityId()) || !crosses(b, p, step, e.boundingBox)) continue;
				b.cut.add(e.getEntityId());
				if (!attack(e, 8)) continue;
				fling(e, b.d[0] * 0.6D, 0.25D, b.d[2] * 0.6D);
				show(AirShow.BLADE_END, e.posX, e.boundingBox.minY + 1.0D, e.posZ);
				boss.worldObj.playSoundEffect(e.posX, e.posY, e.posZ, "arsmagica2:guardian.air.cut", 1.8F, 1.1F);
			}
			b.gone += AirRules.BLADE_SPEED;
			if (b.gone < b.length) continue;
			it.remove();
			if (b.length < AirRules.BLADE_REACH - 0.1D) show(AirShow.BLADE_END, b.at[0] + b.d[0] * b.length, b.at[1] + b.d[1] * b.length, b.at[2] + b.d[2] * b.length);
		}
	}

	private static boolean crosses(Blade b, double[] p, double step, AxisAlignedBB box){
		AxisAlignedBB wide = box.expand(0.15D, 0.1D, 0.15D);
		for (int k = -6; k <= 6; k++){
			double s = AirRules.BLADE_HALF * k / 6.0D;
			Vec3 from = Vec3.createVectorHelper(p[0] + b.side[0] * s, p[1] + b.side[1] * s, p[2] + b.side[2] * s), to = Vec3.createVectorHelper(from.xCoord + b.d[0] * step, from.yCoord + b.d[1] * step, from.zCoord + b.d[2] * step);
			if (wide.isVecInside(from) || wide.isVecInside(to) || wide.calculateIntercept(from, to) != null) return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- the step of the wind

	private void step(int tick){
		int i = tick / AirRules.STEP_EVERY, t = tick % AirRules.STEP_EVERY;
		// the last one has a longer end
		if (i >= AirRules.steps(boss.isEnraged())) return;
		if (t < AirRules.STEP_SHOW) face(target, 40);
		if (t == AirRules.STEP_SHOW){
			double dx = target == null ? -Math.sin(Math.toRadians(boss.rotationYaw)) : target.posX - boss.posX, dz = target == null ? Math.cos(Math.toRadians(boss.rotationYaw)) : target.posZ - boss.posZ, l = Math.max(0.1D, Math.hypot(dx, dz));
			dx /= l;
			dz /= l;
			double most = Math.min(AirRules.STEP_LONG, l + AirRules.STEP_PAST), length = 0;
			while (length < most && within(boss.posX + dx * (length + 1), boss.posZ + dz * (length + 1)) && free(boss.posX + dx * (length + 1), boss.posY, boss.posZ + dz * (length + 1))) length += 0.5D;
			line = new double[]{boss.posX, boss.posY, boss.posZ, dx, dz, length};
			boss.turnTo(boss.posX + dx * 5, boss.posZ + dz * 5, 360);
			show(AirShow.STEP, line[0], line[1], line[2], dx, dz, length, AirRules.STEP_GO - AirRules.STEP_SHOW, i == AirRules.steps(boss.isEnraged()) - 1 ? 1 : 0);
			sound("draw", 2.0F, 1.0F + 0.08F * i);
		}
		if (t == AirRules.STEP_GO && line != null){
			boss.setPositionAndUpdate(line[0] + line[3] * line[5], line[1], line[2] + line[4] * line[5]);
			sound("step", 3.0F, 1.0F);
			Cut c = new Cut();
			c.x = line[0];
			c.y = line[1];
			c.z = line[2];
			c.dx = line[3];
			c.dz = line[4];
			c.length = line[5];
			c.left = AirRules.STEP_CUT - AirRules.STEP_GO;
			cuts.add(c);
		}
	}

	private void cuts(){
		for (Iterator<Cut> it = cuts.iterator(); it.hasNext(); ){
			Cut c = it.next();
			if (--c.left > 0) continue;
			it.remove();
			double mx = c.x + c.dx * c.length / 2, mz = c.z + c.dz * c.length / 2;
			boss.worldObj.playSoundEffect(mx, c.y, mz, "arsmagica2:guardian.air.cut", 3.0F, 1.0F);
			for (EntityLivingBase e : near(mx, c.y + 1, mz, c.length / 2 + 2, 3.5D))
				if (AirRules.off(e.posX, e.posZ, c.x, c.z, c.dx, c.dz, c.length) < AirRules.STEP_WIDTH + e.width / 2 && attack(e, 9)){
					fling(e, c.dx * 0.3D, 0.45D, c.dz * 0.3D);
					show(AirShow.STRUCK, e.posX, e.boundingBox.minY, e.posZ);
				}
		}
	}

	// ---------------------------------------------------------------- the hurricane

	private void spin(int tick){
		if (tick == 4) sound("spin", 5.0F, 1.0F);
		if (tick >= AirRules.SPIN_FROM && tick < AirRules.SPIN_BURST){
			for (EntityLivingBase e : near(boss.posX, boss.posY + 1, boss.posZ, AirRules.SPIN_REACH, 7.0D)){
				double dx = boss.posX - e.posX, dz = boss.posZ - e.posZ, d = Math.max(0.3D, Math.hypot(dx, dz)), k = AirRules.draws(d) * (heavy(e) ? 0.4D : 1) * (e instanceof EntityPlayer ? 1 : 1.6D);
				if (d < 1.6D) k = 0;
				// in, and around
				move(e, (dx * 0.86D - dz * 0.5D) / d * k, 0, (dz * 0.86D + dx * 0.5D) / d * k);
				e.fallDistance = 0;
			}
			for (Whirl w : new ArrayList<Whirl>(whirls)) if (Math.hypot(w.x - boss.posX, w.z - boss.posZ) < 5) end(w);
		}
		// the last breath before it bursts
		if (tick == AirRules.SPIN_BURST - 16) sound("draw", 5.0F, 0.6F);
		if (tick == AirRules.SPIN_BURST){
			show(AirShow.SPIN_END, boss.posX, boss.posY, boss.posZ, 1);
			sound("burst", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY + 1, boss.posZ, AirRules.SPIN_RADIUS, 4.0D)){
				if (!attack(e, 12)) continue;
				push(e, boss.posX, boss.posZ, 1.2D, 2.1D);
				e.fallDistance = 0;
			}
		}
	}

	// ---------------------------------------------------------------- the dive

	private void dive(int tick){
		if (tick < AirRules.DIVE_UP) face(target, 14);
		if (tick == AirRules.DIVE_UP - 4){
			show(AirShow.SOAR, boss.posX, boss.posY, boss.posZ);
			sound("soar", 4.0F, 1.0F);
		}
		if (tick >= AirRules.DIVE_UP && tick <= AirRules.DIVE_LOCK){
			double x = target == null ? boss.posX : target.posX, z = target == null ? boss.posZ : target.posZ, y = target == null ? boss.floor() : ground(x, target.posY, z);
			if (mark == null) mark = new double[]{x, y, z};
			// it runs after him, faster than a sprint: one has to leave it once it stops
			double dx = x - mark[0], dz = z - mark[2], d = Math.hypot(dx, dz), k = d < 0.01D ? 0 : Math.min(1, 0.45D / d);
			if (within(mark[0] + dx * k, mark[2] + dz * k)){
				mark[0] += dx * k;
				mark[2] += dz * k;
			}
			mark[1] = y;
			if (tick % 2 == 0) show(AirShow.DIVE_AT, mark[0], mark[1], mark[2], AirRules.DIVE_RADIUS, tick >= AirRules.DIVE_LOCK ? 1 : 0);
			if (tick == AirRules.DIVE_LOCK) sound("dive", 5.0F, 1.0F);
		}
		if (mark == null) return;
		if (tick >= AirRules.DIVE_UP + 6 && tick < AirRules.DIVE_LAND){
			// no one sees him up there
			double k = Math.max(0, (tick - AirRules.DIVE_LOCK) / (double)(AirRules.DIVE_LAND - AirRules.DIVE_LOCK));
			boss.setPosition(mark[0], mark[1] + AirRules.DIVE_HIGH * (1 - k * k), mark[2]);
			boss.motionY = 0;
		}
		if (tick == AirRules.DIVE_LAND){
			boss.setPositionAndUpdate(mark[0], mark[1] + 0.05D, mark[2]);
			show(AirShow.DIVE_LAND, mark[0], mark[1], mark[2]);
			boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.earth.impact", 4.0F, 1.2F);
			sound("burst", 4.0F, 1.2F);
			for (EntityLivingBase e : near(mark[0], mark[1] + 1, mark[2], AirRules.DIVE_RADIUS, 3.5D)) if (attack(e, 12)) push(e, mark[0], mark[2], 0.9D, 0.8D);
			show(AirShow.WAVE, mark[0], mark[1], mark[2]);
			sound("gust", 4.0F, 0.85F);
		}
		if (tick >= AirRules.DIVE_LAND) for (EntityLivingBase e : near(mark[0], mark[1] + 1, mark[2], AirRules.WAVE_REACH + 1, 3.5D)){
			if (swept.contains(e.getEntityId()) || !AirRules.swept(tick - AirRules.DIVE_LAND, Math.hypot(e.posX - mark[0], e.posZ - mark[2]), e.boundingBox.minY - mark[1])) continue;
			swept.add(e.getEntityId());
			if (!attack(e, 6)) continue;
			push(e, mark[0], mark[2], 0.5D, 0.45D);
			show(AirShow.STRUCK, e.posX, e.boundingBox.minY, e.posZ);
		}
	}

	// ---------------------------------------------------------------- the eye of the hurricane

	private void storm(int tick){
		face(target, 6);
		if (tick == 1){
			BossArena a = boss.getArena();
			double[] m = a.isOpen() ? new double[]{a.x(), a.y(), a.z()} : new double[]{boss.homeX(), boss.homeY(), boss.homeZ()};
			storm = m;
			// the eye opens on the side of whoever he fights
			eyeSeed = target == null ? 0 : Math.atan2(target.posZ - m[2], target.posX - m[0]);
			show(AirShow.STORM, m[0], m[1], m[2], eyeSeed);
			sound("storm", 7.0F, 1.0F);
		}
		if (storm == null || tick < AirRules.EYE_OPEN || tick >= AirRules.EYE_STOP) return;
		boss.drift((storm[0] - boss.posX) * 0.08D, (storm[2] - boss.posZ) * 0.08D);
		double[] eye = AirRules.eye(tick, eyeSeed);
		for (EntityLivingBase e : near(storm[0], storm[1] + 4, storm[2], AirRules.EYE_REACH + 1, 14.0D)){
			if (Math.hypot(e.posX - storm[0] - eye[0], e.posZ - storm[2] - eye[1]) <= AirRules.EYE_RADIUS) continue;
			double dx = e.posX - storm[0], dz = e.posZ - storm[2], d = Math.max(1, Math.hypot(dx, dz)), k = 0.045D * (heavy(e) ? 0.3D : 1);
			move(e, (-dz - dx * 0.25D) / d * k, 0, (dx - dz * 0.25D) / d * k);
			if (tick % AirRules.EYE_EVERY == 0) attack(e, 3);
		}
		stormBlades(tick);
	}

	/** From under him, along the ground, to whoever hides in the eye. */
	private void stormBlades(int tick){
		int i = AirRules.stormBlade(tick + AirRules.EYE_AIM);
		if (i >= 0 && target != null){
			double floor = ground(target.posX, target.boundingBox.minY, target.posZ), dx = target.posX - storm[0], dz = target.posZ - storm[2], l = Math.hypot(dx, dz);
			// the eye walks, and so does who is in it: the line is where both are going to be
			double ahead = AirRules.EYE_AIM + Math.min(14.0D, l / AirRules.BLADE_SPEED);
			dx += pace[0] * ahead;
			dz += pace[1] * ahead;
			l = Math.hypot(dx, dz);
			// who stands right under him is not where the eye is
			aim = l < 2.5D ? null : new double[]{storm[0], floor, storm[2], dx / l, dz / l};
			if (aim != null){
				show(AirShow.AIM, aim[0], aim[1], aim[2], aim[3], aim[4], AirRules.EYE_REACH, AirRules.EYE_AIM, AirRules.lies(i) ? 1 : 0);
				boss.worldObj.playSoundEffect(target.posX, target.posY, target.posZ, "arsmagica2:guardian.air.draw", 2.4F, 0.62F);
			}
		}
		i = AirRules.stormBlade(tick);
		if (i < 0 || aim == null) return;
		boolean lies = AirRules.lies(i);
		blade(aim[0], aim[1] + (lies ? AirRules.BLADE_LOW : 1.6D), aim[2], new double[]{aim[3], 0, aim[4]}, lies);
		sound("blade", 4.0F, 0.85F);
		aim = null;
	}

	/** Attract pulls him down out of his storm. */
	public boolean attract(EntityLivingBase caster){
		if (boss.getCurrentAction() != BossActions.DOMAIN || boss.getTicksInCurrentAction() < AirRules.EYE_OPEN || boss.getDistanceSqToEntity(caster) > 32 * 32) return false;
		boss.focus(0);
		boss.stagger();
		return true;
	}

	// ---------------------------------------------------------------- whoever falls off

	/** In the place of his ritual nobody falls out of the sky: the wind brings them back, and takes its price. */
	private void carry(){
		BossArena a = boss.getArena();
		if (!a.isOpen()) return;
		for (Object o : boss.worldObj.playerEntities){
			if (!(o instanceof EntityPlayerMP)) continue;
			EntityPlayerMP p = (EntityPlayerMP)o;
			Integer since = carried.get(p.getEntityId());
			boolean away = !p.isEntityAlive() || p.capabilities.disableDamage || a.distance(p) > BossArena.RADIUS + 12.0D || p.posY < a.y() - 60;
			if (away){
				carried.remove(p.getEntityId());
				continue;
			}
			if (since == null){
				if (p.posY > a.y() - 7.0D || p.onGround) continue;
				carried.put(p.getEntityId(), 0);
				attack(p, 6);
				show(AirShow.UPDRAFT, p.posX, p.posY, p.posZ);
				boss.worldObj.playSoundEffect(p.posX, p.posY, p.posZ, "arsmagica2:guardian.air.soar", 3.0F, 1.2F);
				since = 0;
			}
			p.fallDistance = 0;
			double off = Math.max(0.1D, a.distance(p)), inX = (a.x() - p.posX) / off, inZ = (a.z() - p.posZ) / off;
			if (since > 50){
				// something is in the way: he is simply there again
				p.playerNetServerHandler.setPlayerLocation(a.x() - inX * 6, a.y() + 1.5D, a.z() - inZ * 6, p.rotationYaw, p.rotationPitch);
				carried.remove(p.getEntityId());
			}else if (p.posY > a.y() + 2.5D){
				double in = Math.min(1.1D, off * 0.06D);
				p.playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(p.getEntityId(), inX * in, 0.45D, inZ * in));
				carried.remove(p.getEntityId());
			}else {
				if (since % 4 == 0) p.playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(p.getEntityId(), 0, 1.5D, 0));
				carried.put(p.getEntityId(), since + 1);
			}
		}
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 vec(double[] p){
		return Vec3.createVectorHelper(p[0], p[1], p[2]);
	}

	void show(int what, double... values){
		AirShow.send(boss, what, values);
	}

	void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.air." + name, volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 2, 8);
	}

	private boolean free(double x, double y, double z){
		int bx = (int)Math.floor(x), by = (int)Math.floor(y + 0.6D), bz = (int)Math.floor(z);
		return !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz);
	}

	private boolean blocked(double x, double y, double z, double nx, double nz){
		return !free(nx, y + 0.5D, nz) && free(x, y + 0.5D, z);
	}

	/** Whether he may be there: not outside of the barrier of his ritual, nor far from the place he guards. */
	public boolean within(double x, double z){
		BossArena a = boss.getArena();
		if (a.isOpen()) return Math.hypot(x - a.x(), z - a.z()) <= BossArena.RADIUS - 2.0D;
		return Math.hypot(x - boss.homeX(), z - boss.homeZ()) <= 26.0D;
	}

	public void face(EntityLivingBase e, float most){
		if (e != null) boss.turnTo(e.posX, e.posZ, most);
	}

	/** Living things in a circle on the ground, he apart. */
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
		return e.attackEntityFrom(DamageSources.causeEntityWindDamage(boss), damage);
	}

	/** Gravity Well keeps one on the ground. */
	private static boolean heavy(EntityLivingBase e){
		return e.isPotionActive(BuffList.gravityWell.id);
	}

	private void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, length = Math.max(0.3D, Math.hypot(dx, dz));
		fling(e, dx / length * away, up, dz / length * away);
	}

	private void fling(EntityLivingBase e, double x, double y, double z){
		if (heavy(e)) move(e, x * 0.4D, 0, z * 0.4D);
		else move(e, x, y, z);
	}

	private void move(EntityLivingBase e, double x, double y, double z){
		if (e instanceof EntityPlayer){
			if (!((EntityPlayer)e).capabilities.disableDamage) AMNetHandler.INSTANCE.sendVelocityAddPacket(e.worldObj, e, x, y, z);
		}else e.addVelocity(x, y, z);
	}
}
