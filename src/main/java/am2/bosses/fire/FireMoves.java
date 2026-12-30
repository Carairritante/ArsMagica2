package am2.bosses.fire;

import am2.api.spell.component.interfaces.ISpellComponent;
import am2.bosses.BossActions;
import am2.bosses.orathion.fight.ArenaRoutes;
import am2.bosses.EntityFireGuardian;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.SpellElement;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.entities.EntitySpellEffect;
import am2.network.AMNetHandler;
import am2.spell.SkillManager;
import am2.utility.NPCSpells;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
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

/** The Fire Guardian's moves on the server: who is hurt, when and where. The times are in FireRules. */
public final class FireMoves {
	/** A fire on its way: straight, until it meets someone, a wall or the ground. */
	private static final class Bolt {
		double[] from, to;
		double length, gone;
	}

	private static final class Crescent {
		double x, y, z, dx, dz, gone;
		/** The same for all that left one claw: nobody is cut by two of them. */
		Set<Integer> struck;
	}

	/** Fire that runs outwards over the ground. */
	private static final class Ring {
		double x, y, z, r;
		int wait;
		final Set<Integer> struck = new HashSet<Integer>();
	}

	/** The seal of the forge. returned: someone's reflection sent it back at him. */
	private static final class Brand {
		double x, y, z;
		double[] dir;
		int left;
		EntityLivingBase prey, returned;
	}

	/** Something that falls, or that burns on the ground after it. */
	private static final class Meteor {
		double x, y, z;
		int left, pool;
	}

	private final EntityFireGuardian boss;
	private final List<Bolt> bolts = new ArrayList<Bolt>();
	private final List<Crescent> crescents = new ArrayList<Crescent>();
	private final List<Meteor> meteors = new ArrayList<Meteor>();
	private final List<Ring> rings = new ArrayList<Ring>();
	/** Where his prey was a tick ago and how it moves: the game does not know that of a player on the server. */
	private EntityLivingBase watched;
	private double seenX, seenZ, goesX, goesZ;
	private Brand brand;
	private EntityLivingBase target;
	private int diveWait = 100, rainWait = 160, brandWait = 80, sunWait, eruptWait = 240, flyWait = 200, novaWait = 120, novaLeft, rain, rainTick, diveStruck, sunLeft;
	private double[] breath, from, to;
	private double sunTurn, eruptTurn;
	/** The flight he is on, x and z of its two ends; and where he was before it. */
	private double[] lane, before;
	/** What is still to be broken of the arena: ticks from now, x, y, z, radius, how deep. A few a tick. */
	private final List<double[]> wounds = new ArrayList<double[]>();

	public boolean meteorPending() { return rain > 0; }

	public void markFloor(ArenaRoutes routes) {
		for (Meteor m : meteors) {
			if (m.left > 0) routes.mark(m.x, m.z, FireRules.RAIN_RADIUS, m.left, m.left);
			routes.mark(m.x, m.z, FireRules.POOL_RADIUS, m.left, m.left + m.pool);
		}
	}

	public FireMoves(EntityFireGuardian boss){
		this.boss = boss;
	}

	public FireRules.State state(){
		FireRules.State s = new FireRules.State();
		s.enraged = boss.isEnraged();
		s.dive = diveWait <= 0;
		s.rain = rainWait <= 0;
		s.brand = brandWait <= 0 && brand == null;
		s.sun = sunWait <= 0;
		s.eruption = eruptWait <= 0;
		s.flight = flyWait <= 0;
		s.nova = boss.isStar() && novaWait <= 0;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		breath = null;
		from = to = lane = before = null;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case SPINNING: diveWait = FireRules.DIVE_WAIT; diveStruck = 0; break;
		case ROCK_RAIN: rainWait = FireRules.RAIN_WAIT; break;
		case CHARGE: brandWait = FireRules.BRAND_WAIT; break;
		case JUDGEMENT: sunWait = FireRules.SUN_WAIT; sunLeft = FireRules.SUN_BREAK; break;
		case FISSURE: eruptWait = FireRules.ERUPT_WAIT; break;
		case LEAPING: flyWait = FireRules.FLY_WAIT; break;
		case DOMAIN: novaWait = FireRules.NOVA_WAIT; novaLeft = FireRules.NOVA_BREAK; break;
		default: break;
		}
		show(FireShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		if (diveWait > 0) diveWait--;
		if (rainWait > 0) rainWait--;
		if (brandWait > 0) brandWait--;
		if (sunWait > 0) sunWait--;
		if (eruptWait > 0) eruptWait--;
		if (flyWait > 0) flyWait--;
		if (novaWait > 0 && boss.isStar()) novaWait--;
		if (boss.isStar() && boss.mayShedFire() && rain <= 0 && boss.ticksExisted % FireRules.STAR_RAIN == 0 && boss.getCurrentAction() != BossActions.ENRAGING && boss.getCurrentAction() != BossActions.DOMAIN){
			// a star sheds its fire all the time
			rain = 1;
			rainTick = 0;
		}
		watch();
		wounds();
		bolts();
		crescents();
		rings();
		brand();
		rain();
		meteors();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		int tick = boss.getTicksInCurrentAction();
		aura();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case VOLLEY: volley(tick); break;
		case STRIKE: claws(tick); break;
		case LONG_CASTING: breath(tick); break;
		case SPINNING: dive(tick); break;
		case CHARGE: forge(tick); break;
		case ROCK_RAIN: call(tick); break;
		case JUDGEMENT: sun(tick); break;
		case FISSURE: eruption(tick); break;
		case LEAPING: flights(tick); break;
		case DOMAIN: nova(tick); break;
		default: break;
		}
		int length = FireRules.length(boss.getCurrentAction(), boss.life(), boss.isOut());
		if (length > 0 && boss.getTicksInCurrentAction() >= length) boss.finish();
	}

	/** Dead, or born again: nothing of his stays. */
	public void clear(){
		bolts.clear();
		crescents.clear();
		rings.clear();
		meteors.clear();
		rain = 0;
		if (brand != null) show(FireShow.BRAND_END, brand.x, brand.y, brand.z, 0);
		brand = null;
	}

	private void watch(){
		if (target != watched){
			watched = target;
			goesX = goesZ = 0;
		}else if (target != null){
			double dx = target.posX - seenX, dz = target.posZ - seenZ;
			// what is faster than this was moved by magic
			if (Math.hypot(dx, dz) > 2.0D) dx = dz = 0;
			goesX += (dx - goesX) * 0.35D;
			goesZ += (dz - goesZ) * 0.35D;
		}
		if (target == null) return;
		seenX = target.posX;
		seenZ = target.posZ;
	}

	/** What he was doing was broken: he reels, or goes out. */
	public void interrupted(){
		switch (boss.getCurrentAction()){
		case LONG_CASTING: show(FireShow.BREATH_END, boss.posX, boss.posY, boss.posZ); break;
		case JUDGEMENT: show(FireShow.SUN_END, boss.posX, boss.posY, boss.posZ, 0); break;
		case DOMAIN: great(FireShow.Great.NOVA_END, 0); break;
		default: break;
		}
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			if (boss.getArena().isOpen()) coolLava();
			show(FireShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick == FireRules.RISE_BURST){
			show(FireShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("roar", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 10.0D, 6.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	/** As always when he is called: the lava around becomes rock, so that there is a floor to fight on. */
	private void coolLava(){
		BossArena a = boss.getArena();
		int x = MathHelper.floor_double(a.x()), y = MathHelper.floor_double(a.y()), z = MathHelper.floor_double(a.z()), r = (int)a.radius() + 2;
		for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++) for (int h = -1; h <= 0; h++){
			if (i * i + k * k > r * r) continue;
			Block block = boss.worldObj.getBlock(x + i, y + h, z + k);
			if (block == Blocks.lava || block == Blocks.flowing_lava) boss.worldObj.setBlock(x + i, y + h, z + k, Blocks.netherrack, 0, 2);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			clear();
			if (boss.isStar()) great(FireShow.Great.DAWN);
			else show(FireShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("quench", 3.0F, 0.7F);
			sound("gather", 4.0F, 1.0F);
		}
		if (tick == FireRules.ENRAGE_BURST){
			if (boss.isStar()) great(FireShow.Great.STAR);
			else show(FireShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound(boss.isStar() ? "dawn" : "reborn", 6.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 13.0D, 7.0D)) push(e, boss.posX, boss.posZ, 1.4D, 0.5D);
			sunWait = boss.isStar() ? 500 : 60;
			if (boss.isStar()) eruptWait = Math.min(eruptWait, 40);
		}
	}

	/** Whoever stands right by him burns, as always; not while his fire is out or he is under the ground. */
	private void aura(){
		if (boss.getCurrentAction() == BossActions.RISING || boss.getCurrentAction() == BossActions.STAGGERED || boss.getCurrentAction() == BossActions.LEAPING || boss.isUnder()) return;
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.AURA, FireRules.AURA)) if (e instanceof EntityPlayer) attack(e, 3, 0);
	}

	// ---------------------------------------------------------------- fires

	private void volley(int tick){
		face(target, 12);
		int count = FireRules.bolts(boss.life());
		if (tick == 2){
			show(FireShow.BOLTS, boss.posX, boss.posY, boss.posZ, count);
			sound("ignite", 2.5F, 1.0F);
		}
		if (target == null) return;
		for (int i = 0; i < count; i++){
			if (tick != FireRules.leaves(i)) continue;
			Bolt b = new Bolt();
			b.from = FireRules.bolt(i, count, boss.posX, boss.posY, boss.posZ, boss.rotationYaw);
			// every other one goes where he will be
			double lead = i % 2 == 0 ? 0 : target.getDistance(b.from[0], b.from[1], b.from[2]) / FireRules.BOLT_SPEED;
			double[] d = unit(target.posX + goesX * lead - b.from[0], target.boundingBox.minY + 0.5D - b.from[1], target.posZ + goesZ * lead - b.from[2]);
			b.to = hit(b.from, new double[]{b.from[0] + d[0] * 58.0D, b.from[1] + d[1] * 58.0D, b.from[2] + d[2] * 58.0D});
			b.length = Math.max(0.1D, distance(b.from, b.to));
			bolts.add(b);
			show(FireShow.BOLT, b.from[0], b.from[1], b.from[2], b.to[0], b.to[1], b.to[2], b.length / FireRules.BOLT_SPEED);
			sound("bolt", 2.0F, 0.95F + 0.04F * i);
		}
	}

	private void bolts(){
		if (bolts.isEmpty()) return;
		List<double[]> walls = walls();
		for (Bolt b : new ArrayList<Bolt>(bolts)){
			double[] p = along(b, b.gone);
			b.gone += FireRules.BOLT_SPEED;
			double[] q = along(b, Math.min(b.length, b.gone));
			boolean over = b.gone >= b.length;
			for (EntityLivingBase e : near(q[0], q[1], q[2], 2.5D, 4.0D)) if (e.boundingBox.expand(0.45D, 0.45D, 0.45D).calculateIntercept(vec(p), vec(q)) != null || e.boundingBox.isVecInside(vec(q))) over = true;
			double wall = crosses(walls, p, q);
			if (wall >= 0){
				over = true;
				q = p;
			}
			if (!over) continue;
			bolts.remove(b);
			show(FireShow.BURST, q[0], q[1], q[2], FireRules.BOLT_RADIUS);
			boss.worldObj.playSoundEffect(q[0], q[1], q[2], "arsmagica2:guardian.fire.hit", 1.8F, 0.95F + 0.2F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : around(q[0], q[1], q[2], FireRules.BOLT_RADIUS)){
				if (shielded(walls, q[0], q[1], q[2], e) || reflects(e)) continue;
				if (attack(e, 7, 3)) push(e, b.from[0], b.from[2], 0.3D, 0.15D);
			}
		}
	}

	private static double[] along(Bolt b, double gone){
		double k = gone / b.length;
		return new double[]{b.from[0] + (b.to[0] - b.from[0]) * k, b.from[1] + (b.to[1] - b.from[1]) * k, b.from[2] + (b.to[2] - b.from[2]) * k};
	}

	// ---------------------------------------------------------------- claws

	private void claws(int tick){
		if (tick < FireRules.CLAWS[2]) face(target, 16);
		for (int i = 0; i < 3; i++){
			if (tick != FireRules.CLAWS[i]) continue;
			double[] look = look();
			show(FireShow.CLAW, boss.posX, boss.posY, boss.posZ, boss.rotationYaw, i);
			sound("claw", 2.5F, i == 2 ? 0.8F : 1.0F + 0.1F * i);
			// each one carries him a step forward
			if (target != null && boss.getDistanceToEntity(target) > 4.0D) boss.lunge(look[0] * 0.85D, look[1] * 0.85D);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.CLAW_REACH, 6.0D)){
				double dx = e.posX - boss.posX, dz = e.posZ - boss.posZ, far = Math.hypot(dx, dz);
				if (far > 1.8D && (dx * look[0] + dz * look[1]) / far < 0.25D) continue;
				if (attack(e, i == 2 ? 11 : 7, 2)) push(e, boss.posX, boss.posZ, i == 2 ? 0.8D : 0.25D, i == 2 ? 0.35D : 0.1D);
			}
			if (i < 2) continue;
			Set<Integer> struck = new HashSet<Integer>();
			for (double turn : FireRules.fan(boss.life())){
				double a = Math.toRadians(turn), cos = Math.cos(a), sin = Math.sin(a);
				Crescent c = new Crescent();
				c.struck = struck;
				c.dx = look[0] * cos - look[1] * sin;
				c.dz = look[0] * sin + look[1] * cos;
				c.x = boss.posX + c.dx * 2.3D;
				c.z = boss.posZ + c.dz * 2.3D;
				c.y = ground(c.x, boss.posY, c.z);
				crescents.add(c);
				show(FireShow.CRESCENT, c.x, c.y, c.z, c.dx, c.dz, crescentLength(c));
			}
		}
	}

	/** Until a block or a wall of magic. */
	private double crescentLength(Crescent c){
		double[] a = {c.x, c.y + 1.2D, c.z}, b = hit(a, new double[]{c.x + c.dx * FireRules.CRESCENT_LENGTH, c.y + 1.2D, c.z + c.dz * FireRules.CRESCENT_LENGTH});
		double length = distance(a, b), wall = crosses(walls(), a, b);
		return wall >= 0 ? Math.min(length, wall) : length;
	}

	private void crescents(){
		for (Iterator<Crescent> it = crescents.iterator(); it.hasNext(); ){
			Crescent c = it.next();
			double length = crescentLength(c);
			c.gone += FireRules.CRESCENT_SPEED;
			c.x += c.dx * FireRules.CRESCENT_SPEED;
			c.z += c.dz * FireRules.CRESCENT_SPEED;
			for (EntityLivingBase e : near(c.x, c.y, c.z, FireRules.CRESCENT_HALF + 1.5D, 4.6D)){
				double px = e.posX - c.x, pz = e.posZ - c.z;
				if (Math.abs(px * c.dx + pz * c.dz) > 1.0D || Math.abs(px * c.dz - pz * c.dx) > FireRules.CRESCENT_HALF + e.width / 2.0D || !c.struck.add(e.getEntityId())) continue;
				if (!reflects(e) && attack(e, 11, 3)) fling(e, c.dx * 0.7D, 0.35D, c.dz * 0.7D);
			}
			if (length < FireRules.CRESCENT_SPEED || c.gone >= FireRules.CRESCENT_LENGTH) it.remove();
		}
	}

	private void ring(int wait){
		Ring r = new Ring();
		r.x = boss.posX;
		r.y = boss.posY;
		r.z = boss.posZ;
		r.r = FireRules.RING_FROM;
		r.wait = wait;
		rings.add(r);
	}

	private void rings(){
		for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ){
			Ring r = it.next();
			if (r.wait-- > 0) continue;
			if (r.wait == -1){
				show(FireShow.GREAT, r.x, r.y, r.z, FireShow.Great.RING, FireRules.RING_REACH);
				boss.worldObj.playSoundEffect(r.x, r.y + 1, r.z, "arsmagica2:guardian.fire.ring", 4.0F, 0.95F + 0.1F * boss.getRNG().nextFloat());
			}
			r.r += FireRules.RING_SPEED;
			if (r.r > FireRules.RING_REACH){
				it.remove();
				continue;
			}
			List<double[]> walls = null;
			for (EntityLivingBase e : near(r.x, r.y, r.z, r.r + 1.5D, 6.0D)){
				if (r.struck.contains(e.getEntityId()) || !FireRules.ringed(Math.hypot(e.posX - r.x, e.posZ - r.z), e.boundingBox.minY - r.y, r.r, e.width / 2.0D)) continue;
				if (walls == null) walls = walls();
				r.struck.add(e.getEntityId());
				if (!shielded(walls, r.x, e.boundingBox.minY, r.z, e) && !reflects(e) && attack(e, 9, 4)) push(e, r.x, r.z, 0.5D, 0.4D);
			}
		}
	}

	/** Ground that goes on burning. */
	private void scorch(double x, double y, double z, int ticks){
		Meteor m = new Meteor();
		m.x = x;
		m.y = y;
		m.z = z;
		m.pool = ticks;
		meteors.add(m);
	}

	// ---------------------------------------------------------------- breath

	private double[] mouth(){
		double[] look = look();
		return new double[]{boss.posX + look[0] * 2.3D, boss.posY + 4.65D, boss.posZ + look[1] * 2.3D};
	}

	private void breath(int tick){
		if (tick == 1){
			show(FireShow.BREATH, boss.posX, boss.posY, boss.posZ);
			sound("gather", 3.5F, 1.4F);
		}
		boolean burns = tick >= FireRules.BREATH_FIRE && tick < FireRules.BREATH_STOP;
		if (tick >= FireRules.BREATH_STOP) return;
		double[] at = mouth(), wanted = target == null ? null : unit(target.posX - at[0], target.boundingBox.minY + target.height * 0.5D - at[1], target.posZ - at[2]);
		if (wanted == null) wanted = breath == null ? new double[]{look()[0], -0.2D, look()[1]} : breath;
		if (breath == null || tick < FireRules.BREATH_FIRE - 6){
			face(target, 12);
			breath = wanted;
		}else if (burns){
			breath = am2.bosses.arcane.ArcaneRules.turn(breath, wanted, FireRules.BREATH_TURN);
			boss.turnTo(boss.posX + breath[0] * 10, boss.posZ + breath[2] * 10, 5);
			at = mouth();
		}
		if (tick % 2 == 0) show(FireShow.BREATH_AT, at[0], at[1], at[2], breath[0], breath[1], breath[2], burns ? 1 : 0);
		if (burns && boss.isEnraged() && tick % 9 == 0){
			// blue fire stays where it met the ground
			double[] end = hit(at, new double[]{at[0] + breath[0] * FireRules.BREATH_LENGTH, at[1] + breath[1] * FireRules.BREATH_LENGTH, at[2] + breath[2] * FireRules.BREATH_LENGTH});
			double y = ground(end[0], end[1], end[2]);
			if (distance(at, end) < FireRules.BREATH_LENGTH - 0.1D && Math.abs(end[1] - y) < 2.5D){
				scorch(end[0], y, end[2], FireRules.SCORCH);
				show(FireShow.GREAT, end[0], y, end[2], FireShow.Great.FLAMES, FireRules.POOL_RADIUS, FireRules.SCORCH);
			}
		}
		if (!burns || tick % 5 != 0) return;
		List<double[]> walls = walls();
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.BREATH_LENGTH + 2.0D, FireRules.BREATH_LENGTH)){
			double my = e.boundingBox.minY + e.height * 0.5D;
			if (!FireRules.breathed(e.posX, my, e.posZ, at, breath, e.width / 2.0D) || shielded(walls, boss.posX, boss.posY, boss.posZ, e)) continue;
			if (boss.worldObj.rayTraceBlocks(vec(at), Vec3.createVectorHelper(e.posX, my, e.posZ)) != null) continue;
			if (attack(e, 6, 4)) fling(e, breath[0] * 0.18D, 0.02D, breath[2] * 0.18D);
		}
	}

	// ---------------------------------------------------------------- dive

	private void dive(int tick){
		if (tick < FireRules.DIVE_TOP - 4) face(target, 20);
		if (tick == 1) sound("ignite", 2.5F, 0.8F);
		if (tick == FireRules.DIVE_UP) sound("whoosh", 3.5F, 0.9F);
		if (tick == FireRules.DIVE_UP){
			from = new double[]{boss.posX, boss.posY, boss.posZ};
			double x = boss.posX, z = boss.posZ;
			if (target != null){
				x = target.posX;
				z = target.posZ;
				double far = Math.hypot(x - from[0], z - from[2]);
				if (far > FireRules.DIVE_FAR){
					x = from[0] + (x - from[0]) * FireRules.DIVE_FAR / far;
					z = from[2] + (z - from[2]) * FireRules.DIVE_FAR / far;
				}
			}
			to = within(x, z);
			to = new double[]{to[0], ground(to[0], target == null ? boss.posY : target.posY, to[1]), to[1]};
			show(FireShow.DIVE, from[0], from[1], from[2], to[0], to[1], to[2]);
		}
		if (to == null) return;
		if (tick >= FireRules.DIVE_UP && tick <= FireRules.DIVE_IN){
			double k = FireRules.diveAlong(tick);
			boss.setPosition(from[0] + (to[0] - from[0]) * k, from[1] + (to[1] - from[1]) * k, from[2] + (to[2] - from[2]) * k);
		}
		if (tick == FireRules.DIVE_IN){
			sound("impact", 4.0F, 1.0F);
			show(FireShow.BURST, to[0], to[1] + 0.2D, to[2], FireRules.DIVE_RADIUS + 1.0D);
			wound(1, to[0], to[1], to[2], 4.0D, 2.0D);
			for (EntityLivingBase e : near(to[0], to[1], to[2], FireRules.DIVE_RADIUS, 5.0D)) if (attack(e, 11, 3)) push(e, to[0], to[2], 0.7D, 0.45D);
		}
		if (tick > FireRules.DIVE_IN && tick < FireRules.DIVE_STOP && target != null){
			double dx = target.posX - boss.posX, dz = target.posZ - boss.posZ, far = Math.hypot(dx, dz), step = Math.min(far, FireRules.BURROW * (boss.isEnraged() ? 1.2D : 1.0D));
			if (far > 0.1D){
				double[] p = within(boss.posX + dx / far * step, boss.posZ + dz / far * step);
				double y = ground(p[0], boss.posY, p[1]);
				if (Math.abs(y - boss.posY) < 3.0D) boss.setPosition(p[0], y, p[1]);
			}
			if (tick % 9 == 0) sound("burrow", 2.0F, 0.9F + 0.2F * boss.getRNG().nextFloat());
			if (tick % 4 == 0) for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 2.0D, 1.4D)) if (e.onGround) attack(e, 3, 2);
		}
		if (tick == FireRules.DIVE_STOP) sound("gather", 3.0F, 1.9F);
		if (tick == FireRules.DIVE_OUT){
			show(FireShow.DIVE_OUT, boss.posX, boss.posY, boss.posZ, 0);
			wound(1, boss.posX, boss.posY, boss.posZ, 5.2D, 3.0D);
			sound("burst", 5.0F, 1.0F);
			for (int i = 0; i < boss.life(); i++) ring(4 + i * FireRules.RING_AGAIN);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.ERUPT_RADIUS, 10.0D)) if (attack(e, 15, 5)) push(e, boss.posX, boss.posZ, 0.4D, 0.95D);
		}
	}

	/** A blow found him in his dive. True when it was the one that ends it. */
	public boolean struckInDive(){
		return boss.getCurrentAction() == BossActions.SPINNING && boss.getTicksInCurrentAction() < FireRules.DIVE_OUT && ++diveStruck >= FireRules.DIVE_HITS && unearth();
	}

	/** Dug out, or beaten out of the ground. */
	public boolean unearth(){
		if (boss.getCurrentAction() != BossActions.SPINNING || boss.getTicksInCurrentAction() >= FireRules.DIVE_OUT) return false;
		show(FireShow.DIVE_OUT, boss.posX, boss.posY, boss.posZ, 1);
		sound("impact", 4.0F, 0.8F);
		boss.stun();
		return true;
	}

	// ---------------------------------------------------------------- the brand of the forge

	private void forge(int tick){
		face(target, 14);
		if (tick == 2) sound("forge", 3.0F, 1.0F);
		if (tick != FireRules.BRAND_THROW || target == null) return;
		double[] look = look();
		Brand b = new Brand();
		b.x = boss.posX + look[0] * 3.0D;
		b.y = boss.posY + 3.9D;
		b.z = boss.posZ + look[1] * 3.0D;
		b.prey = target;
		b.dir = toward(b, target);
		b.left = FireRules.BRAND_LAST;
		brand = b;
		sound("bolt", 3.0F, 0.6F);
		tellBrand();
	}

	private static double[] toward(Brand b, EntityLivingBase e){
		return unit(e.posX - b.x, e.boundingBox.minY + e.height * 0.55D - b.y, e.posZ - b.z);
	}

	private void tellBrand(){
		show(FireShow.BRAND, brand.x, brand.y, brand.z, brand.dir[0], brand.dir[1], brand.dir[2], brand.returned != null ? boss.getEntityId() : brand.prey.getEntityId());
	}

	private void brand(){
		if (brand == null) return;
		Brand b = brand;
		double speed = FireRules.BRAND_SPEED * (b.returned != null ? 2.2D : 1.0D);
		if (b.returned != null) b.dir = unit(boss.posX - b.x, boss.posY + 3.3D - b.y, boss.posZ - b.z);
		else if (b.prey.isEntityAlive()) b.dir = am2.bosses.arcane.ArcaneRules.turn(b.dir, toward(b, b.prey), FireRules.BRAND_TURN);
		double[] p = {b.x, b.y, b.z}, q = {b.x + b.dir[0] * speed, b.y + b.dir[1] * speed, b.z + b.dir[2] * speed};
		boolean over = --b.left <= 0 || boss.worldObj.rayTraceBlocks(vec(p), vec(q)) != null || crosses(walls(), p, q) >= 0;
		b.x = q[0];
		b.y = q[1];
		b.z = q[2];
		if (b.returned != null && boss.getDistanceSq(b.x, b.y - 3.3D, b.z) < 7.0D){
			brand = null;
			show(FireShow.BRAND_END, b.x, b.y, b.z, 2);
			sound("melt", 5.0F, 1.0F);
			boss.melt();
			return;
		}
		if (b.returned == null) for (EntityLivingBase e : around(b.x, b.y, b.z, 1.0D)){
			if (reflects(e)){
				b.returned = e;
				b.left = 100;
				tellBrand();
				boss.worldObj.playSoundEffect(b.x, b.y, b.z, "arsmagica2:guardian.fire.forge", 2.5F, 1.8F);
				return;
			}
			brand = null;
			show(FireShow.BRAND_END, b.x, b.y, b.z, 1);
			boss.worldObj.playSoundEffect(b.x, b.y, b.z, "arsmagica2:guardian.fire.forge", 3.0F, 1.2F);
			attack(e, 6, 2);
			// the same spell he always cast
			Object melt = SkillManager.instance.getSkill("MeltArmor");
			if (melt instanceof ISpellComponent) ((ISpellComponent)melt).applyEffectEntity(NPCSpells.instance.meltArmor, boss.worldObj, boss, e);
			return;
		}
		if (over){
			brand = null;
			show(FireShow.BRAND_END, b.x, b.y, b.z, 0);
		}else if (b.left % 3 == 0) tellBrand();
	}

	// ---------------------------------------------------------------- the rain

	private void call(int tick){
		face(target, 10);
		if (tick == 1) sound("gather", 3.0F, 1.1F);
		if (tick != FireRules.RAIN_CALL) return;
		sound("roar", 3.5F, 1.4F);
		rain = FireRules.meteors(boss.life());
		rainTick = 0;
	}

	private void rain(){
		if (rain <= 0 || rainTick++ % FireRules.RAIN_EVERY != 0) return;
		rain--;
		EntityLivingBase e = target != null ? target : boss.getAttackTarget();
		double cx = e == null ? boss.posX : e.posX, cy = e == null ? boss.posY : e.posY, cz = e == null ? boss.posZ : e.posZ, a = boss.getRNG().nextDouble() * Math.PI * 2, r = rain % 3 == 0 ? 0 : 3.5D + (FireRules.RAIN_FIELD - 3.5D) * Math.sqrt(boss.getRNG().nextDouble());
		// one of those that are meant for him falls where he will be
		if (r == 0 && rain % 2 == 0 && e != null && e == watched){
			cx += goesX * FireRules.RAIN_WARN;
			cz += goesZ * FireRules.RAIN_WARN;
		}
		double[] p = within(cx + Math.cos(a) * r, cz + Math.sin(a) * r);
		Meteor m = new Meteor();
		m.x = p[0];
		m.z = p[1];
		m.y = ground(m.x, cy, m.z);
		m.left = FireRules.RAIN_WARN;
		m.pool = FireRules.POOL;
		meteors.add(m);
		show(FireShow.METEOR, m.x, m.y, m.z, FireRules.RAIN_WARN, FireRules.POOL);
		boss.worldObj.playSoundEffect(m.x, m.y + 4, m.z, "arsmagica2:guardian.fire.falling", 1.6F, 0.92F + 0.16F * boss.getRNG().nextFloat());
	}

	private void meteors(){
		for (Iterator<Meteor> it = meteors.iterator(); it.hasNext(); ){
			Meteor m = it.next();
			if (m.left > 0){
				if (--m.left > 0) continue;
				boss.worldObj.playSoundEffect(m.x, m.y, m.z, "arsmagica2:guardian.fire.impact", 2.6F, 1.1F + 0.2F * boss.getRNG().nextFloat());
				if (boss.isEnraged()) wound(1, m.x, m.y, m.z, 2.8D, 1.0D);
				for (EntityLivingBase e : near(m.x, m.y, m.z, FireRules.RAIN_RADIUS, 5.0D)) if (attack(e, 10, 4)) push(e, m.x, m.z, 0.35D, 0.35D);
				continue;
			}
			if (m.pool % 10 == 0) for (EntityLivingBase e : near(m.x, m.y, m.z, FireRules.POOL_RADIUS, 1.0D)) if (e.onGround) attack(e, 3, 2);
			if (--m.pool <= 0) it.remove();
		}
	}

	// ---------------------------------------------------------------- the little sun

	private void sun(int tick){
		if (tick == 1){
			sunTurn = boss.getRNG().nextDouble() * Math.PI * 2;
			show(FireShow.SUN, boss.posX, boss.posY, boss.posZ, sunTurn);
		}
		if (tick == FireRules.SUN_PILLARS) sound("impact", 3.0F, 0.7F);
		if (tick != FireRules.SUN_BURST) return;
		show(FireShow.SUN_END, boss.posX, boss.posY, boss.posZ, 1);
		sound("sunburst", 9.0F, 1.0F);
		wound(3, boss.posX, boss.posY, boss.posZ, 8.0D, 3.0D);
		// under a low roof it hangs lower
		double up = 3.0D;
		while (up < FireRules.SUN_UP && !EarthShow.solid(boss.worldObj, MathHelper.floor_double(boss.posX), MathHelper.floor_double(boss.posY + up + 1), MathHelper.floor_double(boss.posZ))) up++;
		Vec3 centre = Vec3.createVectorHelper(boss.posX, boss.posY + Math.min(up, FireRules.SUN_UP), boss.posZ);
		List<double[]> walls = walls();
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.SUN_REACH, 20.0D)){
			double eye = e.boundingBox.minY + e.height * 0.8D;
			if (FireRules.shaded(e.posX, eye - boss.posY, e.posZ, boss.posX, boss.posZ, sunTurn) || shielded(walls, boss.posX, e.boundingBox.minY, boss.posZ, e)) continue;
			if (boss.worldObj.rayTraceBlocks(centre, Vec3.createVectorHelper(e.posX, eye, e.posZ)) != null) continue;
			if (attack(e, FireRules.sunDamage(Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ)), 8)) push(e, boss.posX, boss.posZ, 1.1D, 0.45D);
		}
	}

	/** A spell found him while he holds the sun. True when it went out. */
	public boolean dim(SpellElement element){
		int tick = boss.getTicksInCurrentAction();
		if (boss.getCurrentAction() != BossActions.JUDGEMENT || tick >= FireRules.SUN_BURST) return false;
		sunLeft -= FireRules.dims(element);
		if (sunLeft > 0){
			show(FireShow.SUN_DIM, boss.posX, boss.posY, boss.posZ, sunLeft / (double)FireRules.SUN_BREAK);
			return false;
		}
		sound("quench", 5.0F, 0.8F);
		return true;
	}

	// ---------------------------------------------------------------- what he does to the place

	/** Breaks the ground of his arena, that comes back when it closes. Outside of one no block is touched. */
	private void wound(int in, double x, double y, double z, double radius, double deep){
		// a place that is low already does not get lower with every small one
		if (boss.getArena().isOpen() && (deep != 1.0D || y > boss.getArena().y() - 1.5D)) wounds.add(new double[]{in, x, y, z, radius, deep});
	}

	private void wounds(){
		if (!boss.getArena().isOpen()) wounds.clear();
		int done = 0;
		for (Iterator<double[]> it = wounds.iterator(); it.hasNext(); ){
			double[] w = it.next();
			if (--w[0] > 0 || done >= 6) continue;
			done++;
			it.remove();
			if (w[5] < 0) boss.getArena().ball(w[1], w[2], w[3], w[4]);
			else boss.getArena().crater(w[1], w[2], w[3], w[4], w[5]);
		}
	}

	// ---------------------------------------------------------------- the great moves

	private void great(int which, double... more){
		double[] values = new double[more.length + 4];
		values[0] = boss.posX;
		values[1] = boss.posY;
		values[2] = boss.posZ;
		values[3] = which;
		System.arraycopy(more, 0, values, 4, more.length);
		show(FireShow.GREAT, values);
	}

	/** The arena tears open from his fists to its end. What was whole opens next. */
	private void eruption(int tick){
		if (tick == 1){
			eruptTurn = boss.getRNG().nextDouble() * Math.PI * 2;
			sound("gather", 4.0F, 0.7F);
		}
		int since = tick - FireRules.ERUPT_FIRST, wave = since < 0 ? -1 : since / FireRules.ERUPT_EVERY, at = since < 0 ? -1 : since % FireRules.ERUPT_EVERY;
		if (wave < 0 || wave >= FireRules.waves(boss.life())) return;
		double turn = eruptTurn + wave * Math.PI / FireRules.ERUPT_ARMS;
		if (at == 0){
			great(FireShow.Great.ERUPTION, turn, FireRules.ERUPT_ARMS);
			sound("forge", 4.0F, 0.6F + 0.08F * wave);
		}
		if (at != FireRules.ERUPT_WARN) return;
		sound("eruption", 7.0F, 0.95F + 0.06F * wave);
		List<double[]> walls = walls();
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.ERUPT_REACH, 7.0D)){
			if (!FireRules.torn(e.posX, e.posZ, boss.posX, boss.posZ, turn, FireRules.ERUPT_ARMS, e.width / 2.0D) || shielded(walls, boss.posX, e.boundingBox.minY, boss.posZ, e)) continue;
			if (attack(e, 17, 6)) fling(e, 0, 0.9D, 0);
		}
		// what opened stays open
		for (int i = 0; i < FireRules.ERUPT_ARMS; i++) for (int j = 0; j < 9; j++){
			double a = turn + Math.PI * 2 * i / FireRules.ERUPT_ARMS, far = 5.0D + 2.6D * j, x = boss.posX + Math.cos(a) * far, z = boss.posZ + Math.sin(a) * far;
			wound(1 + j, x, ground(x, boss.posY, z), z, 0.9D + 0.05D * far, 1.0D);
		}
	}

	/** He is the great bird: lane after lane across the arena, and each stays burning for a while. */
	private void flights(int tick){
		if (tick < FireRules.FLY_UP - 2) face(target, 14);
		if (tick == 2) sound("gather", 4.0F, 1.5F);
		int all = FireRules.flights(boss.life()), which = FireRules.flight(tick, all);
		if (which < 0) return;
		int at = (int)FireRules.flown(tick);
		if (at == 0){
			before = new double[]{boss.posX, boss.posZ};
			BossArena a = boss.getArena();
			double px = target == null ? boss.posX : target.posX, pz = target == null ? boss.posZ : target.posZ, turn = boss.getRNG().nextDouble() * Math.PI * 2;
			lane = FireRules.chord(px, pz, turn, a.isOpen() ? a.x() : px, a.isOpen() ? a.z() : pz, FireRules.FLY_RADIUS);
			// from the end that is nearer to him
			if (Math.hypot(lane[2] - boss.posX, lane[3] - boss.posZ) < Math.hypot(lane[0] - boss.posX, lane[1] - boss.posZ)) lane = new double[]{lane[2], lane[3], lane[0], lane[1]};
			great(FireShow.Great.FLIGHT, lane[0], lane[1], lane[2], lane[3], which == all - 1 ? 1 : 0);
			// he calls out the first time; after that one hears only the wings
			if (which == 0) sound("phoenix", 6.0F, 1.1F);
			sound("wings", 5.0F, 1.0F + 0.06F * which);
		}
		if (lane == null) return;
		double[] was = {boss.posX, boss.posZ}, now;
		if (at < FireRules.FLY_WARN){
			double k = FireRules.smooth(at / (double)FireRules.FLY_WARN);
			now = new double[]{before[0] + (lane[0] - before[0]) * k, before[1] + (lane[1] - before[1]) * k};
		}else {
			double k = (at - FireRules.FLY_WARN + 1) / (double)FireRules.FLY_CROSS;
			now = new double[]{lane[0] + (lane[2] - lane[0]) * k, lane[1] + (lane[3] - lane[1]) * k};
		}
		if (at == 0) return;
		boss.setPosition(now[0], ground(now[0], boss.posY, now[1]), now[1]);
		boss.turnTo(lane[2] * 2 - lane[0], lane[3] * 2 - lane[1], 40);
		if (at == FireRules.FLY_WARN) sound("crossing", 7.0F, 1.0F);
		if (at < FireRules.FLY_WARN) return;
		double dx = lane[2] - lane[0], dz = lane[3] - lane[1], length = Math.max(0.1D, Math.hypot(dx, dz));
		dx /= length;
		dz /= length;
		double step = Math.hypot(now[0] - was[0], now[1] - was[1]);
		for (EntityLivingBase e : near(now[0], boss.posY, now[1], FireRules.FLY_HALF + step, 7.0D)){
			double ex = e.posX - now[0], ez = e.posZ - now[1], along = ex * dx + ez * dz, side = ex * -dz + ez * dx;
			if (along > 1.5D || along < -step - 0.5D || Math.abs(side) > FireRules.FLY_HALF) continue;
			if (attack(e, 18, 6)) fling(e, dx * 0.5D - dz * Math.signum(side) * 0.7D, 0.6D, dz * 0.5D + dx * Math.signum(side) * 0.7D);
		}
		// nothing that stands in his way is left standing
		wound(1, now[0], boss.posY + 4.4D, now[1], 4.0D, -1);
		if (at % 2 == 0){
			scorch(now[0], boss.posY, now[1], 70);
		}
	}

	/** He becomes a star that is too heavy for itself. */
	private void nova(int tick){
		BossArena a = boss.getArena();
		if (a.isOpen() && tick <= FireRules.NOVA_PULL){
			double k = 0.25D, x = boss.posX + (a.x() - boss.posX) * k, z = boss.posZ + (a.z() - boss.posZ) * k;
			boss.setPosition(x, ground(x, boss.posY, z), z);
		}
		if (tick == 1){
			great(FireShow.Great.NOVA);
		}
		if (tick < FireRules.NOVA_PULL) return;
		if (tick < FireRules.NOVA_BURST){
			double k = (tick - FireRules.NOVA_PULL) / (double)(FireRules.NOVA_BURST - FireRules.NOVA_PULL), size = FireRules.NOVA_SIZE * k;
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.NOVA_REACH, 18.0D)){
				double far = Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ);
				if (far < 1.0D + size && tick % 10 == 0) attack(e, 7, 3);
				if (tick % 2 == 0 && far > 1.5D) push(e, boss.posX, boss.posZ, -(0.06D + 0.085D * k), 0);
			}
			if (tick % 3 == 0){
				// the floor goes to it piece by piece
				double turn = boss.getRNG().nextDouble() * Math.PI * 2, far = 7.0D + 17.0D * Math.sqrt(boss.getRNG().nextDouble()), x = boss.posX + Math.cos(turn) * far, z = boss.posZ + Math.sin(turn) * far;
				wound(1, x, ground(x, boss.posY, z), z, 1.9D, 1.0D);
			}
			return;
		}
		if (tick != FireRules.NOVA_BURST) return;
		great(FireShow.Great.NOVA_END, 1);
		sound("supernova", 10.0F, 1.0F);
		Vec3 centre = Vec3.createVectorHelper(boss.posX, boss.posY + 4.5D, boss.posZ);
		List<double[]> walls = walls();
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, FireRules.NOVA_REACH, 20.0D)){
			if (shielded(walls, boss.posX, e.boundingBox.minY, boss.posZ, e) || boss.worldObj.rayTraceBlocks(centre, Vec3.createVectorHelper(e.posX, e.boundingBox.minY + e.height * 0.7D, e.posZ)) != null) continue;
			if (attack(e, FireRules.novaDamage(Math.hypot(e.posX - boss.posX, e.posZ - boss.posZ)), 8)) push(e, boss.posX, boss.posZ, 1.6D, 0.6D);
		}
		wound(2, boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D);
		for (int i = 0; i < 12; i++) wound(4 + i, boss.posX + Math.cos(i * Math.PI / 6) * 9.0D, boss.posY, boss.posZ + Math.sin(i * Math.PI / 6) * 9.0D, 4.6D, 2.0D);
		// he gave it all: one spell more and he is out
		boss.spend(1.0F);
	}

	/** A spell found the star. True when nothing holds it together any more. */
	public boolean dimNova(SpellElement element){
		int tick = boss.getTicksInCurrentAction();
		if (boss.getCurrentAction() != BossActions.DOMAIN || tick >= FireRules.NOVA_BURST) return false;
		novaLeft -= FireRules.dims(element);
		if (novaLeft <= 0) return true;
		great(FireShow.Great.NOVA_DIM, novaLeft / (double)FireRules.NOVA_BREAK);
		return false;
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 vec(double[] p){
		return Vec3.createVectorHelper(p[0], p[1], p[2]);
	}

	private static double[] unit(double x, double y, double z){
		return am2.bosses.arcane.ArcaneRules.unit(x, y, z);
	}

	private static double distance(double[] a, double[] b){
		return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
	}

	/** Where a line meets a block, or its end. */
	private double[] hit(double[] a, double[] b){
		MovingObjectPosition block = boss.worldObj.rayTraceBlocks(vec(a), vec(b));
		return block == null || block.hitVec == null ? b : new double[]{block.hitVec.xCoord, block.hitVec.yCoord, block.hitVec.zCoord};
	}

	public void show(int kind, double... values){
		EarthShow.send(boss, kind, values);
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.fire." + name, volume, pitch);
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

	/** The nearest place to this that is inside of the barrier of his ritual. */
	private double[] within(double x, double z){
		BossArena a = boss.getArena();
		if (!a.isOpen()) return new double[]{x, z};
		double dx = x - a.x(), dz = z - a.z(), far = Math.hypot(dx, dz), most = a.radius() - 2.0D;
		return far <= most ? new double[]{x, z} : new double[]{a.x() + dx / far * most, a.z() + dz / far * most};
	}

	/** The walls of magic around: their ends, and their height last. */
	private List<double[]> walls(){
		List<double[]> found = new ArrayList<double[]>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntitySpellEffect.class, boss.boundingBox.expand(56, 14, 56))){
			double[] ends = ((EntitySpellEffect)o).wallEnds();
			if (ends != null) found.add(new double[]{ends[0], ends[1], ends[2], ends[3], ((EntitySpellEffect)o).posY});
		}
		return found;
	}

	/** How far along a line it meets a wall of magic, or -1. */
	private static double crosses(List<double[]> walls, double[] a, double[] b){
		double dx = b[0] - a[0], dz = b[2] - a[2], length = Math.hypot(dx, dz), least = -1;
		if (length < 1.0E-3D) return -1;
		for (double[] w : walls){
			double at = EarthRules.meets(a[0], a[2], dx / length, dz / length, w);
			if (at >= 0 && at <= length && Math.abs(w[4] - a[1]) < 4.5D && (least < 0 || at < least)) least = at;
		}
		return least;
	}

	/** Whether a wall of magic stands between a point and someone. */
	private static boolean shielded(List<double[]> walls, double x, double y, double z, EntityLivingBase e){
		return crosses(walls, new double[]{x, y, z}, new double[]{e.posX, y, e.posZ}) >= 0;
	}

	/** A reflection turns one thing of his aside, and is spent. */
	private boolean reflects(EntityLivingBase e){
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		return true;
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

	/** Living things that a ball touches. */
	private List<EntityLivingBase> around(double x, double y, double z, double radius){
		List<EntityLivingBase> found = near(x, y, z, radius, radius + 2.0D);
		for (Iterator<EntityLivingBase> it = found.iterator(); it.hasNext(); ){
			EntityLivingBase e = it.next();
			if (y + radius < e.boundingBox.minY || y - radius > e.boundingBox.maxY) it.remove();
		}
		return found;
	}

	/** His fire. Blue, it burns also those whom no fire can hurt, half as much. */
	private boolean attack(EntityLivingBase e, float damage, int burns){
		boolean proof = e.isImmuneToFire() || e.isPotionActive(Potion.fireResistance);
		if (proof && !boss.isEnraged()) return false;
		if (!e.attackEntityFrom(proof ? DamageSources.causeEntityMagicDamage(boss) : DamageSources.causeEntityFireDamage(boss), proof ? damage / 2.0F : damage)) return false;
		if (burns > 0 && !proof) e.setFire(burns);
		return true;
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
