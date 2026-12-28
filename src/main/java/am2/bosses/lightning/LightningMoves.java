package am2.bosses.lightning;

import am2.bosses.BossActions;
import am2.bosses.orathion.fight.ArenaRoutes;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.buffs.BuffEffectScrambleSynapses;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** The Lightning Guardian's moves on the server: who is hurt, when and where. The times are in LightningRules. */
public final class LightningMoves {
	/** A place that is struck when its time comes, by his hand or by the sky. */
	private static final class Mark {
		double x, y, z, radius;
		float damage;
		boolean sky;
		int left;
	}

	private static final class Rune {
		double x, y, z;
		int number, age;
	}

	private static final class Ring {
		double x, y, z;
		int age;
		final Set<Integer> met = new HashSet<Integer>();
	}

	private final EntityLightningGuardian boss;
	private final List<Mark> marks = new ArrayList<Mark>();
	private final List<Rune> runes = new ArrayList<Rune>();
	private final List<Ring> rings = new ArrayList<Ring>();
	private EntityLivingBase target;
	/** Laying runes, and not dispelling what was cast on him, which has the same gesture. */
	private boolean laying;
	private int staticWait = 60, rodWait = 60, runesWait = 80, ringWait = 140, stepWait = 40, judgeWait, bolts, freed;
	/** Who is held up, and where it was taken. */
	private EntityLivingBase held;
	private double heldX, heldY, heldZ;
	private double[] step, judge;
	private double judgeTurn;

	public void markFloor(ArenaRoutes routes) {
		for (Mark m : marks) routes.mark(m.x, m.z, m.radius, m.left, m.left);
	}

	public LightningMoves(EntityLightningGuardian boss){
		this.boss = boss;
	}

	public LightningRules.State state(){
		LightningRules.State s = new LightningRules.State();
		s.enraged = boss.isEnraged();
		s.stat = staticWait <= 0;
		s.rod = rodWait <= 0 && boss.getHealth() <= boss.getMaxHealth() * 0.75F;
		s.runes = runesWait <= 0 && runes.isEmpty();
		s.ring = ringWait <= 0;
		s.step = stepWait <= 0;
		s.judgement = judgeWait <= 0;
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		release(false);
		target = against;
		step = judge = null;
		freed = 0;
		laying = action == BossActions.CASTING;
		boss.getNavigator().clearPathEntity();
		bolts = LightningRules.bolts(boss.getCharge(), boss.isEnraged());
		boss.setCurrentAction(action);
		switch (action){
		case CHARGE: staticWait = LightningRules.STATIC_WAIT; break;
		case LONG_CASTING: rodWait = LightningRules.rodWait(boss.getHealth() / boss.getMaxHealth()); break;
		case CASTING: runesWait = LightningRules.RUNES_WAIT; break;
		case SMASH: ringWait = LightningRules.RING_WAIT; break;
		case SPINNING: stepWait = LightningRules.STEP_WAIT; break;
		case JUDGEMENT: judgeWait = LightningRules.JUDGE_WAIT; break;
		default: break;
		}
		if (action != BossActions.STRIKE && action != BossActions.ENRAGING && action != BossActions.RISING) show(LightningShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever he is doing. */
	public void tick(){
		BossActions action = boss.getCurrentAction();
		if (staticWait > 0 && action != BossActions.CHARGE) staticWait--;
		if (rodWait > 0 && action != BossActions.LONG_CASTING) rodWait--;
		if (runesWait > 0) runesWait--;
		if (ringWait > 0) ringWait--;
		if (stepWait > 0) stepWait--;
		if (judgeWait > 0 && action != BossActions.JUDGEMENT) judgeWait--;
		marks();
		runes();
		rings();
		if (target != null && (target.isDead || target.getHealth() <= 0 || target.worldObj != boss.worldObj)) target = null;
		// nobody is left hanging, whatever ended the move
		if (held != null && action != BossActions.LONG_CASTING) release(false);
		if (action != BossActions.CASTING) laying = false;
		int tick = boss.getTicksInCurrentAction();
		switch (action){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case STRIKE: strike(tick); break;
		case CHARGE: discharge(tick); break;
		case LONG_CASTING: rod(tick); break;
		case CASTING: if (laying) lay(tick); break;
		case SMASH: ring(tick); break;
		case SPINNING: step(tick); break;
		case JUDGEMENT: judge(tick); break;
		default: break;
		}
		if (boss.getCurrentAction() != action) return;
		int length = LightningRules.length(action, boss.isEnraged(), bolts);
		if (length > 0 && tick >= length) boss.finish();
	}

	/** Dead, staggered or gone: nothing of his stays. */
	public void clear(){
		release(false);
		marks.clear();
		rings.clear();
		wipeRunes();
		if (boss.getCurrentAction() == BossActions.CHARGE) show(LightningShow.STATIC_END, boss.posX, boss.posY, boss.posZ);
		if (judge != null){
			show(LightningShow.JUDGE_BREAK, judge[0], judge[1], judge[2]);
			judge = null;
		}
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		// he comes into the world looking at whoever called him
		boss.face(boss.worldObj.getClosestPlayerToEntity(boss, 40.0D), 16);
		if (tick == 1){
			show(LightningShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		int since = tick - LightningRules.RISE_FIRST;
		if (since >= 0 && since % LightningRules.RISE_EVERY == 0 && since / LightningRules.RISE_EVERY < LightningRules.DRUMS) sound("drum", 3.0F, 0.8F + 0.09F * since / LightningRules.RISE_EVERY);
		if (tick == LightningRules.RISE_BODY) sound("bolt", 5.0F, 0.8F);
		if (tick == LightningRules.RISE_NAME){
			show(LightningShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("roar", 6.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			show(LightningShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			sound("gather", 4.0F, 1.1F);
		}
		if (tick == LightningRules.ENRAGE_BURST){
			show(LightningShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound("roar", 6.0F, 0.8F);
			sound("bolt", 5.0F, 0.7F);
			boss.charge(LightningRules.FULL);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			judgeWait = 60;
		}
	}

	// ---------------------------------------------------------------- thunder lances

	private void strike(int tick){
		boss.face(target, 16);
		int since = tick - LightningRules.STRIKE_FIRST;
		if (target == null || since < 0 || since % LightningRules.STRIKE_EVERY != 0 || since / LightningRules.STRIKE_EVERY >= bolts) return;
		// one where he stands, the next where he is going
		mark(target, since / LightningRules.STRIKE_EVERY % 2 == 0 ? 0 : LightningRules.STRIKE_WARN * 0.8D, false, 7);
	}

	private void mark(EntityLivingBase e, double lead, boolean sky, float damage){
		Mark m = new Mark();
		m.x = e.posX + (e.posX - e.lastTickPosX) * lead;
		m.z = e.posZ + (e.posZ - e.lastTickPosZ) * lead;
		// whoever flies is struck where it flies
		double ground = ground(m.x, e.boundingBox.minY, m.z);
		m.y = e.boundingBox.minY - ground > 3.0D ? e.boundingBox.minY : ground;
		m.radius = LightningRules.STRIKE_RADIUS;
		m.damage = damage;
		m.sky = sky;
		m.left = LightningRules.STRIKE_WARN;
		marks.add(m);
		show(LightningShow.MARK, m.x, m.y, m.z, m.left);
		boss.worldObj.playSoundEffect(m.x, m.y, m.z, SOUND + "mark", 1.6F, 0.95F + 0.1F * boss.getRNG().nextFloat());
	}

	private void marks(){
		for (Iterator<Mark> it = marks.iterator(); it.hasNext(); ){
			Mark m = it.next();
			if (--m.left > 0) continue;
			it.remove();
			if (m.sky){
				show(LightningShow.SKY, m.x, m.y, m.z, 0.8D);
			}else{
				double[] hand = boss.hand();
				// a wall, of stone or of magic, takes the lance instead
				MovingObjectPosition wall = boss.worldObj.rayTraceBlocks(vec(hand[0], hand[1], hand[2]), vec(m.x, m.y + 0.9D, m.z));
				if (wall != null && wall.hitVec != null){
					m.x = wall.hitVec.xCoord;
					m.y = wall.hitVec.yCoord;
					m.z = wall.hitVec.zCoord;
				}
				show(LightningShow.LANCE, hand[0], hand[1], hand[2], m.x, m.y, m.z, 0);
			}
			boss.worldObj.playSoundEffect(m.x, m.y, m.z, SOUND + "bolt", 3.0F, 1.1F + 0.2F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(m.x, m.y, m.z, m.radius, 3.0D)){
				if (m.sky && sheltered(e)) continue;
				if (!m.sky && reflects(e)) continue;
				ground(e);
				if (attack(e, m.damage)) push(e, m.x, m.z, 0.3D, 0.22D);
			}
		}
	}

	/** Spell Reflect sends a lance back into his drums, and is used up by it. */
	private boolean reflects(EntityLivingBase e){
		if (!e.isPotionActive(BuffList.spellReflect.id)) return false;
		e.removePotionEffect(BuffList.spellReflect.id);
		show(LightningShow.LANCE, e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ, boss.posX, boss.posY + 2.4D, boss.posZ, 1);
		boss.struckByHisOwn(e, 6);
		return true;
	}

	/** As his first bolts did: lightning takes away flight, and whatever is ridden. */
	private void ground(EntityLivingBase e){
		if (e instanceof EntityPlayer){
			EntityPlayer p = (EntityPlayer)e;
			if (p.capabilities.disableDamage) return;
			if (p.capabilities.isFlying){
				p.capabilities.isFlying = false;
				p.sendPlayerAbilities();
			}
		}
		if (e.isRiding()) e.mountEntity(null);
	}

	// ---------------------------------------------------------------- static

	private void discharge(int tick){
		boss.face(target, 6);
		if (tick == 1){
			show(LightningShow.STATIC, boss.posX, boss.posY, boss.posZ);
			sound("static", 3.0F, 1.0F);
		}
		for (int at : LightningRules.STATIC){
			if (tick != at) continue;
			show(LightningShow.STATIC_PULSE, boss.posX, boss.posY, boss.posZ);
			sound("bolt", 4.0F, 0.9F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, LightningRules.STATIC_RADIUS, 5.0D)) if (attack(e, 8)) push(e, boss.posX, boss.posZ, 0.25D, 0.2D);
		}
	}

	// ---------------------------------------------------------------- the lightning rod

	private void rod(int tick){
		boss.face(target, 20);
		if (tick == 1) sound("gather", 2.0F, 1.5F);
		if (tick == LightningRules.ROD_GRAB){
			// out of his sight, or far enough, nobody is taken
			if (target == null || target.getDistanceSqToEntity(boss) > LightningRules.ROD_REACH * LightningRules.ROD_REACH || !boss.getEntitySenses().canSee(target) || target instanceof EntityPlayer && ((EntityPlayer)target).capabilities.isCreativeMode){
				boss.finish();
				return;
			}
			held = target;
			heldX = held.posX;
			heldY = held.posY;
			heldZ = held.posZ;
			held.mountEntity(null);
			ExtendedProperties.For(held).setDisableGravity(true);
			show(LightningShow.LIFT, heldX, heldY, heldZ, held.getEntityId());
			sound("lift", 4.0F, 1.0F);
		}
		if (held == null || tick <= LightningRules.ROD_GRAB) return;
		if (held.isDead || held.getHealth() <= 0 || held.worldObj != boss.worldObj){
			release(true);
			boss.finish();
			return;
		}
		if (tick < LightningRules.ROD_THROW){
			double up = LightningRules.ROD_HEIGHT * LightningRules.clamp((tick - LightningRules.ROD_GRAB) / (double)(LightningRules.ROD_TOP - LightningRules.ROD_GRAB)), y = heldY + roof(up);
			// it blinked away, or something stronger took it
			if (Math.hypot(held.posX - heldX, held.posZ - heldZ) > 3.5D || held.posY - y > 5.0D || y - held.posY > 5.0D){
				broke();
				return;
			}
			held.setPositionAndUpdate(heldX, y, heldZ);
			held.motionX = held.motionY = held.motionZ = 0;
			held.fallDistance = 0;
			if (tick > LightningRules.ROD_BURN && tick % 2 == 0) attack(held, 3);
			if (tick > LightningRules.ROD_BURN && tick % 12 == 0) sound("mark", 2.0F, 0.7F);
			return;
		}
		if (tick == LightningRules.ROD_THROW){
			EntityLivingBase e = held;
			release(true);
			held = null;
			fling(e, 0, -2.4D, 0);
			e.fallDistance = 8;
			heldX = e.posX;
			heldZ = e.posZ;
			sound("bolt", 3.0F, 1.2F);
			target = e;
			Mark m = new Mark();
			m.x = heldX;
			m.y = ground(heldX, heldY, heldZ);
			m.z = heldZ;
			m.radius = 2.2D;
			m.damage = 8;
			m.sky = true;
			m.left = LightningRules.ROD_BOLT - LightningRules.ROD_THROW;
			marks.add(m);
			show(LightningShow.MARK, m.x, m.y, m.z, m.left);
		}
	}

	/** How far up there is room for whoever he holds. */
	private double roof(double up){
		World w = boss.worldObj;
		int x = MathHelper.floor_double(heldX), z = MathHelper.floor_double(heldZ), foot = MathHelper.floor_double(heldY);
		for (int y = foot + 2; y <= heldY + up + held.height + 0.2D; y++) if (EarthShow.solid(w, x, y, z)) return Math.max(0, Math.min(up, y - heldY - held.height - 0.1D));
		return up;
	}

	/** Whoever he held is free, without being thrown. */
	private void broke(){
		release(true);
		sound("short", 3.0F, 1.2F);
		boss.drain(3);
		if (boss.getCurrentAction() == BossActions.LONG_CASTING) boss.finish();
	}

	private void release(boolean told){
		if (held == null) return;
		ExtendedProperties.For(held).setDisableGravity(false);
		held.fallDistance = 0;
		show(LightningShow.LIFT_END, held.posX, held.posY, held.posZ);
		held = null;
	}

	public boolean holds(Entity e){
		return held != null && held == e;
	}

	/** Dispel, cast by whoever is held or by someone who helps. */
	public void dispelled(){
		if (held != null) broke();
		wipeRunes();
	}

	// ---------------------------------------------------------------- runes

	private void lay(int tick){
		boss.face(target, 16);
		if (tick == 2) sound("gather", 1.6F, 1.8F);
		if (tick != LightningRules.RUNE_CAST || target == null) return;
		int n = LightningRules.runes(boss.isEnraged());
		double turn = boss.getRNG().nextDouble() * Math.PI * 2;
		wipeRunes();
		for (int i = 0; i < n; i++){
			double[] p = LightningRules.rune(i, n, target.posX, target.posZ, turn);
			Rune r = new Rune();
			r.x = p[0];
			r.z = p[1];
			r.y = ground(r.x, target.boundingBox.minY, r.z);
			r.number = i;
			runes.add(r);
			show(LightningShow.RUNE, r.x, r.y, r.z, i, n);
		}
		sound("rune", 3.0F, 1.0F);
	}

	private void runes(){
		for (Iterator<Rune> it = runes.iterator(); it.hasNext(); ){
			Rune r = it.next();
			if (++r.age > LightningRules.RUNE_LAST){
				it.remove();
				show(LightningShow.RUNE_GONE, r.x, r.y, r.z, r.number);
				continue;
			}
			if (r.age < LightningRules.RUNE_ARM || near(r.x, r.y, r.z, LightningRules.RUNE_RADIUS, 1.4D).isEmpty()) continue;
			it.remove();
			show(LightningShow.RUNE_HIT, r.x, r.y, r.z, r.number);
			boss.worldObj.playSoundEffect(r.x, r.y, r.z, SOUND + "bolt", 3.0F, 1.3F);
			for (EntityLivingBase e : near(r.x, r.y, r.z, LightningRules.RUNE_RADIUS + 1.0D, 3.0D)) if (attack(e, 10)) push(e, r.x, r.z, 0.5D, 0.55D);
		}
	}

	private void wipeRunes(){
		for (Rune r : runes) show(LightningShow.RUNE_GONE, r.x, r.y, r.z, r.number);
		runes.clear();
	}

	/** Whether Dispel, cast by this one, would find something of his. */
	public boolean hasWork(Entity caster){
		if (held != null) return held == caster || caster.getDistanceSqToEntity(held) < 400.0D;
		for (Rune r : runes) if (caster.getDistanceSq(r.x, r.y, r.z) < 225.0D) return true;
		return false;
	}

	// ---------------------------------------------------------------- scrambled synapses

	private void ring(int tick){
		boss.face(target, 10);
		if (tick == 1) sound("gather", 2.0F, 1.7F);
		if (tick != LightningRules.RING_GO) return;
		Ring r = new Ring();
		r.x = boss.posX;
		r.y = ground(boss.posX, boss.posY, boss.posZ);
		r.z = boss.posZ;
		rings.add(r);
		show(LightningShow.RING, r.x, r.y, r.z);
		sound("ring", 4.0F, 1.0F);
	}

	private void rings(){
		for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ){
			Ring r = it.next();
			double from = LightningRules.ring(r.age), to = LightningRules.ring(++r.age);
			if (from > LightningRules.RING_REACH){
				it.remove();
				continue;
			}
			for (EntityLivingBase e : near(r.x, r.y, r.z, to, 5.0D)){
				double d = Math.hypot(e.posX - r.x, e.posZ - r.z);
				if (d < from - 0.5D || r.met.contains(e.getEntityId()) || e.boundingBox.minY - ground(e.posX, e.boundingBox.minY, e.posZ) > LightningRules.RING_HEIGHT) continue;
				r.met.add(e.getEntityId());
				// it was a spell, and still is: Reflect keeps the mind whole
				if (e.isPotionActive(BuffList.spellReflect.id)){
					e.removePotionEffect(BuffList.spellReflect.id);
					continue;
				}
				if (!attack(e, 3)) continue;
				e.addPotionEffect(new BuffEffectScrambleSynapses(LightningRules.RING_SCRAMBLE, 0));
			}
		}
	}

	// ---------------------------------------------------------------- the lightning step

	private void step(int tick){
		int since = tick - LightningRules.STEP_FIRST, i = since / LightningRules.STEP_EVERY, at = since - i * LightningRules.STEP_EVERY;
		if (since < 0 || i >= LightningRules.steps(boss.isEnraged())) return;
		if (at == 0 && target != null){
			boss.face(target, 360);
			step = path(target);
			if (step != null){
				show(LightningShow.STEP_LINE, boss.posX, boss.posY, boss.posZ, step[0], step[1], step[2], LightningRules.STEP_WARN);
				sound("mark", 2.5F, 0.8F + 0.1F * i);
			}
		}
		if (at != LightningRules.STEP_WARN || step == null) return;
		double ax = boss.posX, ay = boss.posY, az = boss.posZ;
		boss.setPositionAndUpdate(step[0], step[1], step[2]);
		show(LightningShow.STEP, ax, ay, az, step[0], step[1], step[2]);
		sound("step", 4.0F, 0.95F + 0.08F * i);
		double cx = (ax + step[0]) / 2, cz = (az + step[2]) / 2, half = Math.hypot(ax - step[0], az - step[2]) / 2;
		for (EntityLivingBase e : near(cx, (ay + step[1]) / 2, cz, half + 2, 4.0D)){
			if (LightningRules.off(e.posX, e.posZ, ax, az, step[0], step[2]) > LightningRules.STEP_WIDTH + e.width / 2) continue;
			if (attack(e, 8)) fling(e, 0, 0.42D, 0);
		}
		step = null;
	}

	/** Through whoever he goes for and out on the other side, as far as there is ground and nothing in the way. */
	private double[] path(EntityLivingBase to){
		World w = boss.worldObj;
		double dx = to.posX - boss.posX, dz = to.posZ - boss.posZ, far = Math.hypot(dx, dz);
		if (far < 0.5D) return null;
		dx /= far;
		dz /= far;
		double most = Math.min(LightningRules.STEP_LONG, far + 6.0D), y = boss.posY;
		double[] last = null;
		for (double d = 0.5D; d <= most; d += 0.5D){
			double x = boss.posX + dx * d, z = boss.posZ + dz * d;
			if (outside(x, z)) break;
			double g = EarthShow.ground(w, x, y, z, 3, 4);
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(g + 0.01D), bz = MathHelper.floor_double(z);
			if (Math.abs(g - y) > 1.6D || !EarthShow.solid(w, bx, by - 1, bz) || EarthShow.solid(w, bx, by, bz) || EarthShow.solid(w, bx, by + 1, bz) || EarthShow.solid(w, bx, by + 2, bz)) break;
			y = g;
			last = new double[]{x, g, z};
		}
		return last == null || Math.hypot(last[0] - boss.posX, last[2] - boss.posZ) < 2.0D ? null : last;
	}

	/** Beyond the barrier of his ritual. */
	private boolean outside(double x, double z){
		return boss.getArena().isOpen() && Math.hypot(x - boss.getArena().x(), z - boss.getArena().z()) > BossArena.RADIUS - 2.0D;
	}

	// ---------------------------------------------------------------- the judgement of thunder

	private void judge(int tick){
		boss.face(target, 8);
		if (tick == 1){
			BossArena a = boss.getArena();
			double x = a.isOpen() ? a.x() : boss.posX, z = a.isOpen() ? a.z() : boss.posZ;
			judge = new double[]{x, ground(x, a.isOpen() ? a.y() : boss.posY, z), z};
			judgeTurn = boss.getRNG().nextDouble() * Math.PI / 2;
			show(LightningShow.JUDGE, judge[0], judge[1], judge[2], judgeTurn);
			sound("judge", 6.0F, 1.0F);
		}
		if (judge == null) return;
		// from where he stood to the middle, and up
		double k = tick < LightningRules.JUDGE_UP ? 0.16D : 1.0D;
		boss.motionX = boss.motionY = boss.motionZ = 0;
		boss.setPosition(boss.posX + (judge[0] - boss.posX) * k, judge[1] + LightningRules.height(tick), boss.posZ + (judge[2] - boss.posZ) * k);
		int since = tick - LightningRules.JUDGE_RAIN;
		if (since >= 0 && since % LightningRules.JUDGE_EVERY == 0 && tick < LightningRules.JUDGE_FALL - LightningRules.STRIKE_WARN - 4){
			for (EntityLivingBase e : near(judge[0], judge[1], judge[2], LightningRules.JUDGE_RADIUS, 14.0D)) if (e instanceof EntityPlayer || e == target) mark(e, since / LightningRules.JUDGE_EVERY % 2 == 0 ? 0 : 10, true, 6);
		}
		if (tick != LightningRules.JUDGE_FALL) return;
		show(LightningShow.SPEAR, judge[0], judge[1], judge[2]);
		sound("spear", 8.0F, 1.0F);
		marks.clear();
		for (EntityLivingBase e : near(judge[0], judge[1], judge[2], LightningRules.JUDGE_RADIUS, 16.0D)){
			if (sheltered(e)) continue;
			ground(e);
			if (attack(e, 18)) push(e, judge[0], judge[2], 1.0D, 0.6D);
		}
		judge = null;
	}

	/** Beside one of the four rods the sky strikes the rod. */
	private boolean sheltered(EntityLivingBase e){
		if (judge == null || boss.getCurrentAction() != BossActions.JUDGEMENT || boss.getTicksInCurrentAction() < LightningRules.JUDGE_RODS + 8) return false;
		for (int i = 0; i < 4; i++){
			double[] p = LightningRules.shelter(i, judge[0], judge[2], judgeTurn);
			if (Math.hypot(e.posX - p[0], e.posZ - p[1]) <= LightningRules.SHELTER_RADIUS + e.width / 2) return true;
		}
		return false;
	}

	/** A spell reached him: some moves do not stand it. True when he is short-circuited by it. */
	public boolean struckBySpell(boolean opposite, boolean water){
		BossActions action = boss.getCurrentAction();
		if (action == BossActions.LONG_CASTING && held != null && ++freed >= (opposite ? 1 : LightningRules.ROD_BREAK)) broke();
		return action == BossActions.CHARGE && water;
	}

	// ---------------------------------------------------------------- helpers

	private static final String SOUND = "arsmagica2:guardian.lightning.";

	private static Vec3 vec(double x, double y, double z){
		return Vec3.createVectorHelper(x, y, z);
	}

	private void show(int what, double x, double y, double z, double... more){
		LightningShow.send(boss, what, x, y, z, more);
	}

	private void sound(String name, float volume, float pitch){
		boss.sound(name, volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 3, 12);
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
		return e.attackEntityFrom(DamageSources.causeEntityLightningDamage(boss), damage);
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
