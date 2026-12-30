package am2.bosses.arcane;

import am2.api.spell.enums.Affinity;
import am2.bosses.BossActions;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.buffs.BuffEffectSilence;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Arcane Guardian's moves on the server: who is hurt, when and where. The times are in ArcaneRules. */
public final class ArcaneMoves {
	/** A lance of light: straight, until it meets someone or a wall. */
	private static final class Lance {
		double[] from, to;
		double length, gone;
		float damage;
		int volley;
		/** Sent back by someone's reflection: it flies to him now. */
		boolean returned;
		EntityLivingBase by;
	}

	private static final class Cut {
		double x, y, z, dx, dz;
		int left;
	}

	private static final class Strike {
		double x, y, z, radius;
		float damage;
		int left;
	}

	private final EntityArcaneGuardian boss;
	private final List<Lance> lances = new ArrayList<Lance>();
	private final List<Cut> cuts = new ArrayList<Cut>();
	private final List<Strike> strikes = new ArrayList<Strike>();
	private final List<EntityArcaneGuardian> mirrors = new ArrayList<EntityArcaneGuardian>();
	/** Where each one was a tick ago and how he moves: x, z, blocks a tick along x and z. */
	private final Map<Integer, double[]> seen = new HashMap<Integer, double[]>();
	private final Set<Integer> reflecting = new HashSet<Integer>();
	private EntityLivingBase target;
	private int veilWait, mirrorsWait = 200, domainWait, beamWait = 160, volley, mirrorsLeft, domainLeft, domainTick, beamStruck, countered = -1;
	private double[] beam, domain, veil;
	private double cutAngle;

	public ArcaneMoves(EntityArcaneGuardian boss){
		this.boss = boss;
	}

	public ArcaneRules.State state(){
		ArcaneRules.State s = new ArcaneRules.State();
		s.enraged = boss.isEnraged();
		s.veil = veilWait <= 0;
		s.mirrors = mirrorsWait <= 0;
		s.domain = domainWait <= 0;
		s.beam = beamWait <= 0;
		s.split = !mirrors.isEmpty();
		s.inside = domainLeft > 0;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		countered = -1;
		veil = null;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case VOLLEY: volley++; reflecting.clear(); break;
		case RUNE_CUT: cutAngle = boss.getRNG().nextDouble() * Math.PI; break;
		case VEIL: veilWait = ArcaneRules.VEIL_WAIT; break;
		case MIRRORS: mirrorsWait = ArcaneRules.MIRRORS_WAIT; break;
		case DOMAIN: domainWait = ArcaneRules.DOMAIN_WAIT; break;
		case BEAM: beamWait = ArcaneRules.BEAM_WAIT; beamStruck = 0; beam = null; break;
		default: break;
		}
		if (boss.isIllusion()) return;
		if (action.ordinal() >= BossActions.VOLLEY.ordinal() && action != BossActions.VEIL) show(ArcaneShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
		// his reflections do as he does
		for (EntityArcaneGuardian m : mirrors) if (action == BossActions.VOLLEY || action == BossActions.RUNE_CUT) m.getMoves().begin(action, against);
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		if (veilWait > 0) veilWait--;
		if (mirrorsWait > 0) mirrorsWait--;
		if (domainWait > 0 && domainLeft <= 0) domainWait--;
		if (beamWait > 0) beamWait--;
		watch();
		lances();
		cuts();
		strikes();
		mirrors();
		domain();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		int tick = boss.getTicksInCurrentAction();
		boolean real = !boss.isIllusion();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case VOLLEY: volley(tick); break;
		case RUNE_CUT: if (real) runes(tick); else face(target, 14); break;
		case COUNTER: if (real) counter(tick); break;
		case VEIL: if (real) veil(tick); break;
		case MIRRORS: if (real) split(tick); break;
		case DOMAIN: if (real) open(tick); break;
		case BEAM: if (real) beam(tick); break;
		default: break;
		}
		int length = ArcaneRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (boss.getCurrentAction() == BossActions.COUNTER && countered >= 0) length = countered + ArcaneRules.COUNTER_HIT_END;
		if (length > 0 && tick >= length) boss.finish();
	}

	/**
	 * Follows whoever he fights with his own eyes: the place of a player comes to the server between two ticks, so his
	 * lastTickPos is always where he is now, and every blow that should have led him was thrown at his heels.
	 */
	private void watch(){
		Set<Integer> now = new HashSet<Integer>();
		if (target != null) watch(target, now);
		if (domainLeft > 0) for (EntityLivingBase e : near(domain[0], domain[1], domain[2], ArcaneRules.DOMAIN_RADIUS + 1.5D, 24.0D)) if (e instanceof EntityPlayer) watch(e, now);
		seen.keySet().retainAll(now);
	}

	private void watch(EntityLivingBase e, Set<Integer> now){
		if (!now.add(e.getEntityId())) return;
		double[] was = seen.get(e.getEntityId());
		seen.put(e.getEntityId(), was == null ? new double[]{e.posX, e.posZ, 0, 0} : ArcaneRules.seen(was, e.posX, e.posZ));
	}

	/** Where he will be so many ticks from now, if he goes on as he does. */
	private double[] ahead(EntityLivingBase e, double ticks){
		double[] s = seen.get(e.getEntityId());
		return s == null ? new double[]{e.posX, e.posZ} : new double[]{e.posX + s[2] * ticks, e.posZ + s[3] * ticks};
	}

	/** Dead, or gone: nothing of his stays. */
	public void clear(){
		for (EntityArcaneGuardian m : new ArrayList<EntityArcaneGuardian>(mirrors)) m.vanish(ArcaneShow.MIRROR_FOUND);
		mirrors.clear();
		lances.clear();
		cuts.clear();
		strikes.clear();
		if (domainLeft > 0) shatterDomain();
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		// he is written with his face to whoever called him, wherever the altar looks; the game never tells the clients of a
		// turn made in the first tick
		if (tick >= 5) face(boss.worldObj.getClosestPlayerToEntity(boss, 40.0D), tick < 9 ? 360 : 6);
		if (tick == 1){
			show(ArcaneShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick == ArcaneRules.RISE_OPEN){
			show(ArcaneShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
			boss.raiseWard(Affinity.ARCANE);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			clear();
			show(ArcaneShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("surge", 4.0F, 1.0F);
		}
		if (tick == ArcaneRules.ENRAGE_BURST){
			show(ArcaneShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 0.8F);
			sound("shatter", 4.0F, 0.8F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			domainWait = 0;
		}
	}

	// ---------------------------------------------------------------- lances

	private void volley(int tick){
		face(target, 12);
		int count = boss.isIllusion() ? 3 : ArcaneRules.lances(boss.isEnraged());
		if (tick == ArcaneRules.VOLLEY_OPEN){
			show(ArcaneShow.PORTALS, boss.posX, boss.posY, boss.posZ, count);
			if (!boss.isIllusion()) sound("seal", 2.5F, 1.1F);
		}
		if (target == null) return;
		for (int i = 0; i < count; i++){
			if (tick != ArcaneRules.fires(i, count)) continue;
			double[] from = ArcaneRules.portal(i, count, boss.posX, boss.posY, boss.posZ, boss.rotationYaw);
			// every other one goes where he will be, so that neither standing nor running straight is safe
			double lead = i % 2 == 0 ? 0 : target.getDistance(from[0], from[1], from[2]) / ArcaneRules.LANCE_SPEED;
			double[] there = ahead(target, lead);
			throwLance(from, new double[]{there[0], target.boundingBox.minY + target.height * 0.5D, there[1]}, boss.isIllusion() ? 3 : 6, null);
			sound("lance", 1.8F, 0.95F + 0.05F * i);
		}
	}

	private void throwLance(double[] from, double[] at, float damage, EntityLivingBase returnedBy){
		double[] d = ArcaneRules.unit(at[0] - from[0], at[1] - from[1], at[2] - from[2]);
		Lance l = new Lance();
		l.from = from;
		l.to = new double[]{from[0] + d[0] * 42.0D, from[1] + d[1] * 42.0D, from[2] + d[2] * 42.0D};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(l.from), vec(l.to));
		if (block != null && block.hitVec != null) l.to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
		l.length = Math.max(0.1D, Math.sqrt(square(l.to[0] - from[0]) + square(l.to[1] - from[1]) + square(l.to[2] - from[2])));
		l.damage = damage;
		l.volley = volley;
		l.returned = returnedBy != null;
		l.by = returnedBy;
		lances.add(l);
		show(ArcaneShow.LANCE, from[0], from[1], from[2], l.to[0], l.to[1], l.to[2], l.length / ArcaneRules.LANCE_SPEED);
	}

	private void lances(){
		List<Lance> flying = new ArrayList<Lance>(lances);
		for (Lance l : flying){
			double[] p = along(l, l.gone);
			l.gone += ArcaneRules.LANCE_SPEED;
			double[] q = along(l, Math.min(l.length, l.gone));
			Entity met = null;
			for (EntityLivingBase e : near(q[0], q[1], q[2], ArcaneRules.LANCE_SPEED + 2.0D, 4.0D))
				if (e != l.by && e.boundingBox.expand(0.35D, 0.35D, 0.35D).calculateIntercept(vec(p), vec(q)) != null && (met == null || e.getDistanceSq(p[0], p[1], p[2]) < met.getDistanceSq(p[0], p[1], p[2]))) met = e;
			if (l.returned && boss.body().expand(0.5D, 0.5D, 0.5D).calculateIntercept(vec(p), vec(q)) != null) met = boss;
			if (met == null && l.gone < l.length) continue;
			lances.remove(l);
			if (met != null) q = new double[]{met.posX, met.boundingBox.minY + 1.0D, met.posZ};
			show(ArcaneShow.LANCE_END, q[0], q[1], q[2]);
			boss.worldObj.playSoundEffect(q[0], q[1], q[2], "arsmagica2:guardian.arcane.hit", 1.4F, 1.0F + 0.2F * boss.getRNG().nextFloat());
			if (met == boss){
				boss.struckByHisOwn(l.by, 4);
			}else if (met instanceof EntityLivingBase){
				EntityLivingBase e = (EntityLivingBase)met;
				if (!l.returned && reflects(e, l.volley)){
					boss.worldObj.playSoundEffect(e.posX, e.posY + 1, e.posZ, "arsmagica2:guardian.arcane.crack", 2.0F, 1.6F);
					throwLance(new double[]{e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ}, new double[]{boss.posX, boss.posY + 2.2D, boss.posZ}, l.damage, e);
					continue;
				}
				if (l.returned ? e.attackEntityFrom(DamageSources.causeEntityMagicDamage(l.by), l.damage) : attack(e, l.damage)) push(e, l.from[0], l.from[2], 0.25D, 0.12D);
			}
		}
	}

	/** Spell Reflect sends back every lance of one volley, and is used up by it. */
	private boolean reflects(EntityLivingBase e, int which){
		if (which == volley && reflecting.contains(e.getEntityId())) return true;
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		if (which == volley) reflecting.add(e.getEntityId());
		return true;
	}

	private static double[] along(Lance l, double gone){
		double k = gone / l.length;
		return new double[]{l.from[0] + (l.to[0] - l.from[0]) * k, l.from[1] + (l.to[1] - l.from[1]) * k, l.from[2] + (l.to[2] - l.from[2]) * k};
	}

	// ---------------------------------------------------------------- cuts

	private void runes(int tick){
		face(target, 14);
		int since = tick - ArcaneRules.CUT_FIRST, count = ArcaneRules.cuts(boss.isEnraged());
		if (since < 0 || since % ArcaneRules.CUT_EVERY != 0 || since / ArcaneRules.CUT_EVERY >= count || target == null) return;
		int i = since / ArcaneRules.CUT_EVERY;
		double a = cutAngle + i * Math.PI * (count == 3 ? 1.0D / 3.0D : 0.4D), lead = i % 2 == 0 ? 0 : 9;
		double[] there = ahead(target, lead);
		Cut c = new Cut();
		c.x = there[0];
		c.z = there[1];
		c.y = ground(c.x, target.posY, c.z);
		c.dx = Math.cos(a);
		c.dz = Math.sin(a);
		c.left = ArcaneRules.CUT_WARN;
		cuts.add(c);
		show(ArcaneShow.CUT, c.x, c.y, c.z, c.dx, c.dz, ArcaneRules.CUT_WARN, i);
		sound("rune", 2.0F, 0.9F + 0.08F * i);
	}

	private void cuts(){
		for (Iterator<Cut> it = cuts.iterator(); it.hasNext(); ){
			Cut c = it.next();
			if (--c.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(c.x, c.y, c.z, "arsmagica2:guardian.arcane.cut", 3.0F, 0.95F + 0.1F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(c.x, c.y, c.z, ArcaneRules.CUT_HALF, 5.0D))
				if (ArcaneRules.off(e.posX, e.posZ, c.x, c.z, c.dx, c.dz, ArcaneRules.CUT_HALF) < ArcaneRules.CUT_WIDTH + e.width / 2.0D && attack(e, 10)) fling(e, 0, 0.3D, 0);
		}
	}

	// ---------------------------------------------------------------- counterspell

	private void counter(int tick){
		if (countered >= 0) return;
		face(target, 10);
		if (tick == 2){
			show(ArcaneShow.COUNTER, boss.posX, boss.posY, boss.posZ);
		}
	}

	/** Whether a spell cast now by someone near would be swallowed. Client and server. */
	public static boolean listening(EntityArcaneGuardian boss){
		return !boss.isIllusion() && boss.getHealth() > 0 && boss.getCurrentAction() == BossActions.COUNTER && boss.getTicksInCurrentAction() >= ArcaneRules.COUNTER_FROM && boss.getTicksInCurrentAction() <= ArcaneRules.COUNTER_TO;
	}

	/** Someone cast a spell while he waited for one. */
	public void counter(EntityLivingBase caster){
		if (countered >= 0) return;
		countered = boss.getTicksInCurrentAction();
		show(ArcaneShow.COUNTERED, caster.posX, caster.posY, caster.posZ);
		caster.worldObj.playSoundEffect(caster.posX, caster.posY, caster.posZ, "arsmagica2:guardian.arcane.countered", 3.0F, 1.0F);
		attack(caster, 6);
		caster.addPotionEffect(new BuffEffectSilence(60, 0));
	}

	/** A blade, or an arm, reached him while he waited for a spell. */
	public boolean pierced(){
		if (boss.getCurrentAction() != BossActions.COUNTER || countered >= 0) return false;
		show(ArcaneShow.COUNTER_BROKEN, boss.posX, boss.posY, boss.posZ);
		sound("shatter", 3.0F, 1.2F);
		boss.stagger();
		return true;
	}

	// ---------------------------------------------------------------- the veil

	private void veil(int tick){
		if (tick < ArcaneRules.VEIL_GO) face(target, 20);
		if (tick == ArcaneRules.VEIL_GO){
			double[] from = {boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ};
			veil = place(8.0D, 13.0D);
			if (veil == null) veil = new double[]{boss.posX, boss.posY, boss.posZ};
			show(ArcaneShow.VEIL, from[0], boss.posY, from[2], veil[0], veil[1], veil[2], ArcaneRules.VEIL_BACK - tick);
			strike(from[0], from[1], from[2], ArcaneRules.VEIL_RADIUS, 7, ArcaneRules.VEIL_BURST - tick);
			sound("veil", 2.5F, 1.0F);
		}
		if (tick == ArcaneRules.VEIL_BACK && veil != null){
			boss.setPositionAndUpdate(veil[0], veil[1], veil[2]);
			face(target, 360);
			sound("veil", 2.0F, 0.8F);
		}
	}

	/** Ground near the target, between two distances, from which it can be seen; null when there is none. */
	private double[] place(double least, double most){
		World world = boss.worldObj;
		double cx = target == null ? boss.posX : target.posX, cy = target == null ? boss.posY : target.posY, cz = target == null ? boss.posZ : target.posZ;
		for (int i = 0; i < 30; i++){
			double a = boss.getRNG().nextDouble() * Math.PI * 2.0D, r = least + (most - least) * boss.getRNG().nextDouble();
			double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
			if (!within(x, z)) continue;
			double y = EarthShow.ground(world, x, cy, z, 4, 6);
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
			if (!EarthShow.solid(world, bx, by - 1, bz) || EarthShow.solid(world, bx, by, bz) || EarthShow.solid(world, bx, by + 1, bz) || EarthShow.solid(world, bx, by + 2, bz)) continue;
			if (world.getBlock(bx, by, bz).getMaterial().isLiquid()) continue;
			if (world.rayTraceBlocks(Vec3.createVectorHelper(x, y + 2.4D, z), Vec3.createVectorHelper(cx, cy + 1.2D, cz)) != null) continue;
			return new double[]{x, y, z};
		}
		return null;
	}

	/** Whether he may be there: not outside of the barrier of his ritual, nor of his domain. */
	private boolean within(double x, double z){
		if (boss.getArena().isOpen() && Math.hypot(x - boss.getArena().x(), z - boss.getArena().z()) > BossArena.RADIUS - 2.5D) return false;
		return domainLeft <= 0 || Math.hypot(x - domain[0], z - domain[2]) <= ArcaneRules.DOMAIN_RADIUS - 3.0D;
	}

	// ---------------------------------------------------------------- reflections

	private void split(int tick){
		face(target, 20);
		if (tick == 3) sound("seal", 3.0F, 0.8F);
		if (tick != ArcaneRules.MIRRORS_SPLIT) return;
		sound("veil", 3.0F, 1.0F);
		double cx = target == null ? boss.posX : target.posX, cy = target == null ? boss.posY : target.posY, cz = target == null ? boss.posZ : target.posZ;
		double start = boss.getRNG().nextDouble() * Math.PI * 2.0D;
		double[][] spots = new double[3][];
		for (int i = 0; i < 3; i++){
			for (double r = 9.0D; r >= 4.0D && spots[i] == null; r -= 1.5D){
				double a = start + i * Math.PI * 2.0D / 3.0D, x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r, y = EarthShow.ground(boss.worldObj, x, cy, z, 4, 6);
				int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
				if (within(x, z) && EarthShow.solid(boss.worldObj, bx, by - 1, bz) && !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz) && !EarthShow.solid(boss.worldObj, bx, by + 2, bz)) spots[i] = new double[]{x, y, z};
			}
		}
		double[] own = {boss.posX, boss.posY, boss.posZ};
		if (spots[0] != null){
			show(ArcaneShow.VEIL, own[0], own[1], own[2], spots[0][0], spots[0][1], spots[0][2], 0);
			boss.setPositionAndUpdate(spots[0][0], spots[0][1], spots[0][2]);
			face(target, 360);
		}
		for (int i = 1; i < 3; i++){
			if (spots[i] == null) continue;
			EntityArcaneGuardian m = new EntityArcaneGuardian(boss.worldObj);
			m.reflect(boss);
			m.setLocationAndAngles(spots[i][0], spots[i][1], spots[i][2], boss.rotationYaw, 0);
			boss.worldObj.spawnEntityInWorld(m);
			m.getMoves().face(target, 360);
			mirrors.add(m);
			show(ArcaneShow.VEIL, own[0], own[1], own[2], spots[i][0], spots[i][1], spots[i][2], -1);
		}
		mirrorsLeft = ArcaneRules.MIRRORS_LAST;
	}

	private void mirrors(){
		if (mirrors.isEmpty()) return;
		for (Iterator<EntityArcaneGuardian> it = mirrors.iterator(); it.hasNext(); ) if (it.next().isDead) it.remove();
		if (--mirrorsLeft > 0) return;
		for (EntityArcaneGuardian m : mirrors) m.vanish(ArcaneShow.MIRROR_FOUND);
		mirrors.clear();
	}

	/** The true one was struck: the others go out. */
	public boolean found(){
		if (mirrors.isEmpty()) return false;
		for (EntityArcaneGuardian m : mirrors) m.vanish(ArcaneShow.MIRROR_FOUND);
		mirrors.clear();
		sound("shatter", 3.0F, 1.1F);
		return true;
	}

	/** This one is only a reflection, and someone struck it: it answers. */
	public void popped(Entity by){
		if (!(by instanceof EntityLivingBase)) return;
		EntityLivingBase e = (EntityLivingBase)by;
		if (e.getDistanceSqToEntity(boss) < 20.0D && attack(e, 5)) push(e, boss.posX, boss.posZ, 0.8D, 0.35D);
	}

	// ---------------------------------------------------------------- the domain

	private void open(int tick){
		face(target, 10);
		if (tick == 1) sound("surge", 4.0F, 1.14F);
		if (tick != ArcaneRules.DOMAIN_OPEN) return;
		BossArena a = boss.getArena();
		// inside the barrier of a ritual the library fills it, wherever he stands
		domain = a.isOpen() ? new double[]{a.x(), a.y(), a.z()} : new double[]{boss.posX, ground(boss.posX, boss.posY, boss.posZ), boss.posZ};
		domainLeft = ArcaneRules.DOMAIN_LAST;
		domainTick = 0;
		show(ArcaneShow.DOMAIN, domain[0], domain[1], domain[2], ArcaneRules.DOMAIN_RADIUS, ArcaneRules.DOMAIN_LAST);
		sound("domain", 6.0F, 1.0F);
	}

	private void domain(){
		if (domainLeft <= 0) return;
		domainLeft--;
		domainTick++;
		if (domainLeft == 0){
			strikes.clear();
			show(ArcaneShow.DOMAIN_BREAK, domain[0], domain[1], domain[2]);
			sound("shatter", 4.0F, 0.9F);
			return;
		}
		boolean anyone = false;
		for (EntityLivingBase e : near(domain[0], domain[1], domain[2], ArcaneRules.DOMAIN_RADIUS + 1.5D, 24.0D)){
			if (!(e instanceof EntityPlayer) || ((EntityPlayer)e).capabilities.isCreativeMode) continue;
			anyone = true;
			// its edge gives way, but pushes back in
			if (Math.hypot(e.posX - domain[0], e.posZ - domain[2]) > ArcaneRules.DOMAIN_RADIUS - 1.2D) push(e, domain[0], domain[2], -0.55D, 0.12D);
			if (domainTick % ArcaneRules.DOMAIN_EVERY == 0 && domainLeft > ArcaneRules.DOMAIN_WARN){
				double lead = domainTick / ArcaneRules.DOMAIN_EVERY % 2 == 0 ? 0 : 12;
				double[] there = ahead(e, lead);
				double x = there[0], z = there[1];
				strike(x, ground(x, e.posY, z), z, ArcaneRules.STRIKE_RADIUS, 8, ArcaneRules.DOMAIN_WARN);
			}
		}
		if (domainTick % 12 == 0 && domainLeft > ArcaneRules.DOMAIN_WARN){
			double a = boss.getRNG().nextDouble() * Math.PI * 2, r = (ArcaneRules.DOMAIN_RADIUS - 3.0D) * Math.sqrt(boss.getRNG().nextDouble()), x = domain[0] + Math.cos(a) * r, z = domain[2] + Math.sin(a) * r;
			strike(x, ground(x, domain[1], z), z, ArcaneRules.STRIKE_RADIUS, 8, ArcaneRules.DOMAIN_WARN);
		}
		if (!anyone && domainTick > 60) domainLeft = Math.min(domainLeft, 20);
	}

	public boolean insideDomain(Entity e){
		return domainLeft > 0 && Math.hypot(e.posX - domain[0], e.posZ - domain[2]) < ArcaneRules.DOMAIN_RADIUS + 2.0D && Math.abs(e.posY - domain[1]) < ArcaneRules.DOMAIN_RADIUS + 2.0D;
	}

	/** Dispelled, or his ward broke inside it. */
	public void shatterDomain(){
		if (domainLeft <= 0) return;
		domainLeft = 0;
		strikes.clear();
		show(ArcaneShow.DOMAIN_BREAK, domain[0], domain[1], domain[2]);
		sound("shatter", 5.0F, 0.75F);
	}

	// ---------------------------------------------------------------- what bursts out of a seal on the ground

	private void strike(double x, double y, double z, double radius, float damage, int ticks){
		Strike s = new Strike();
		s.x = x;
		s.y = y;
		s.z = z;
		s.radius = radius;
		s.damage = damage;
		s.left = ticks;
		strikes.add(s);
		show(ArcaneShow.STRIKE, x, y, z, radius, ticks);
	}

	private void strikes(){
		for (Iterator<Strike> it = strikes.iterator(); it.hasNext(); ){
			Strike s = it.next();
			if (--s.left > 0) continue;
			it.remove();
			boss.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:guardian.arcane.burst", 2.2F, 0.95F + 0.15F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(s.x, s.y, s.z, s.radius, 5.0D)) if (attack(e, s.damage)) push(e, s.x, s.z, 0.35D, 0.55D);
		}
	}

	// ---------------------------------------------------------------- the beam

	/** Where the beam leaves him: in front of the head of his staff. */
	private double[] muzzle(){
		double[] look = look();
		return new double[]{boss.posX + look[0] * 1.9D, boss.posY + 2.3D, boss.posZ + look[1] * 1.9D};
	}

	private void beam(int tick){
		if (tick == 1){
			show(ArcaneShow.BEAM, boss.posX, boss.posY, boss.posZ);
		}
		boolean burns = tick >= ArcaneRules.BEAM_FIRE && tick < ArcaneRules.BEAM_STOP;
		if (tick < ArcaneRules.BEAM_FIRE - 6) face(target, 8);
		double[] from = muzzle(), wanted = beam;
		if (target != null) wanted = ArcaneRules.unit(target.posX - from[0], target.boundingBox.minY + target.height * 0.5D - from[1], target.posZ - from[2]);
		if (wanted == null) wanted = new double[]{look()[0], 0, look()[1]};
		if (beam == null) beam = wanted;
		if (tick < ArcaneRules.BEAM_FIRE - 6) beam = wanted;
		else if (burns){
			beam = ArcaneRules.turn(beam, wanted, ArcaneRules.BEAM_TURN);
			boss.turnTo(boss.posX + beam[0] * 10, boss.posZ + beam[2] * 10, 4);
			from = muzzle();
		}
		if (tick >= ArcaneRules.BEAM_STOP || tick % 2 != 0) return;
		double[] to = {from[0] + beam[0] * ArcaneRules.BEAM_LENGTH, from[1] + beam[1] * ArcaneRules.BEAM_LENGTH, from[2] + beam[2] * ArcaneRules.BEAM_LENGTH};
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(from), vec(to));
		if (block != null && block.hitVec != null) to = new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
		double length = Math.sqrt(square(to[0] - from[0]) + square(to[1] - from[1]) + square(to[2] - from[2]));
		if (burns) for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, length + 4.0D, 40.0D)){
			double px = e.posX - from[0], py = e.boundingBox.minY + e.height * 0.5D - from[1], pz = e.posZ - from[2], along = px * beam[0] + py * beam[1] + pz * beam[2];
			if (along < -0.5D || along > length + 1.0D) continue;
			if (Math.sqrt(square(px - beam[0] * along) + square(py - beam[1] * along) + square(pz - beam[2] * along)) > ArcaneRules.BEAM_WIDTH + e.width / 2.0D) continue;
			if (reflects(e, -1)){
				length = along;
				show(ArcaneShow.BEAM_AT, from[0], from[1], from[2], beam[0], beam[1], beam[2], length, 1);
				breakBeam();
				return;
			}
			if (attack(e, 5)) fling(e, beam[0] * 0.35D, 0.08D, beam[2] * 0.35D);
		}
		show(ArcaneShow.BEAM_AT, from[0], from[1], from[2], beam[0], beam[1], beam[2], length, burns ? 1 : 0);
	}

	/** A spell struck him: enough of them while he holds the beam turn it on himself. */
	public void struckBySpell(){
		if (boss.getCurrentAction() == BossActions.BEAM && boss.getTicksInCurrentAction() < ArcaneRules.BEAM_STOP && ++beamStruck >= ArcaneRules.BEAM_BREAK) breakBeam();
	}

	private void breakBeam(){
		show(ArcaneShow.BEAM_BREAK, boss.posX, boss.posY, boss.posZ);
		sound("shatter", 5.0F, 0.85F);
		boss.stagger();
	}

	// ---------------------------------------------------------------- helpers

	private static double square(double v){
		return v * v;
	}

	private static Vec3 vec(double[] p){
		return Vec3.createVectorHelper(p[0], p[1], p[2]);
	}

	void show(int kind, double... values){
		EarthShow.send(boss, kind, values);
	}

	void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.arcane." + name, volume, pitch);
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

	/** Living things in a circle on the ground, he and his reflections apart. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e == boss || e instanceof EntityArcaneGuardian || e.isDead || e.getHealth() <= 0) continue;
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
