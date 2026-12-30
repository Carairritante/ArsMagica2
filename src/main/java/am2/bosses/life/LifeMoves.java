package am2.bosses.life;

import am2.bosses.BossActions;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.buffs.BuffEffectMagicShield;
import am2.buffs.BuffEffectScrambleSynapses;
import am2.buffs.BuffEffectShrink;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.entities.EntityDarkling;
import am2.entities.EntityEarthElemental;
import am2.entities.EntityFireElemental;
import am2.entities.EntityManaElemental;
import am2.network.AMNetHandler;
import am2.utility.EntityUtilities;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The Life Guardian's moves on the server: who is hurt, when and where. The times are in LifeRules. */
public final class LifeMoves {
	/** Something on its way to a place on the ground: a seed, or a feather. */
	private static final class Falling {
		double x, y, z;
		int left;
		boolean seed, spear;
	}

	private static final class Beat {
		double x, y, z;
		int tick;
		final Set<Integer> struck = new HashSet<Integer>();
	}

	private static final class Soul {
		double x, y, z;
		int tick;
	}

	private final EntityLifeGuardian boss;
	private final List<EntityLiving> children = new ArrayList<EntityLiving>();
	private final List<Falling> falling = new ArrayList<Falling>();
	private final List<Beat> beats = new ArrayList<Beat>();
	private final List<Soul> souls = new ArrayList<Soul>();
	private EntityLivingBase target, tied;
	/** Where each player was, x and z, and how far they go in a tick. */
	private final Map<Integer, double[]> steps = new HashMap<Integer, double[]>();
	private int fed;
	private int summonWait, renewWait = 100, tieWait = 60, featherWait, cut, cutAgain, passed, wounds;
	private double[] sky;
	private double turn;

	public LifeMoves(EntityLifeGuardian boss){
		this.boss = boss;
	}

	public LifeRules.State state(){
		LifeRules.State s = new LifeRules.State();
		s.enraged = boss.isEnraged();
		s.hurt = boss.getHealth() < boss.getMaxHealth() * 0.9F;
		s.summon = summonWait <= 0;
		s.renew = renewWait <= 0;
		s.tie = tieWait <= 0;
		s.feathers = featherWait <= 0;
		s.children = children.size();
		return s;
	}

	/** Begins a move against someone. */
	public void begin(BossActions action, EntityLivingBase against){
		target = against;
		wounds = 0;
		boss.getNavigator().clearPathEntity();
		boss.setCurrentAction(action);
		switch (action){
		case CLONE: summonWait = LifeRules.SUMMON_WAIT; break;
		case LONG_CASTING: renewWait = LifeRules.RENEW_WAIT; break;
		case BEAM: tieWait = LifeRules.TIE_WAIT; break;
		case JUDGEMENT: featherWait = LifeRules.FEATHER_WAIT; break;
		default: break;
		}
		if (action != BossActions.RISING && action != BossActions.ENRAGING) show(LifeShow.CALL, boss.posX, boss.posY, boss.posZ, action.ordinal());
	}

	/** Every tick, whatever it is doing. */
	public void tick(){
		if (summonWait > 0 && children.isEmpty()) summonWait--;
		if (renewWait > 0) renewWait--;
		if (tieWait > 0) tieWait--;
		if (featherWait > 0) featherWait--;
		if (cutAgain > 0) cutAgain--;
		if (passed > 0) passed--;
		if (fed > 0) fed--;
		steps();
		if (cut > 0 && --cut == 0 || boss.ticksExisted % 20 == 0) threads();
		children();
		souls();
		falling();
		beats();
		if (target != null && !there(target)) target = null;
		int tick = boss.getTicksInCurrentAction();
		if (tied != null && boss.getCurrentAction() != BossActions.BEAM) release();
		switch (boss.getCurrentAction()){
		case RISING: rising(tick); break;
		case ENRAGING: enraging(tick); break;
		case CLONE: summon(tick); break;
		case VOLLEY: seeds(tick); break;
		case SMASH: heart(tick); break;
		case SHIELD_BASH: clap(tick); break;
		case LONG_CASTING: renew(tick); break;
		case BEAM: tie(tick); break;
		case JUDGEMENT: feathers(tick); break;
		default: break;
		}
		int length = LifeRules.length(boss.getCurrentAction(), boss.isEnraged());
		if (length > 0 && tick >= length) boss.finish();
	}

	/** The server moves players when it hears from them, not in its own ticks, so it has to be measured where they go. */
	private void steps(){
		for (Object o : boss.worldObj.playerEntities){
			EntityPlayer e = (EntityPlayer)o;
			if (boss.getDistanceSqToEntity(e) > 48 * 48){
				steps.remove(e.getEntityId());
				continue;
			}
			double[] s = steps.get(e.getEntityId());
			if (s == null) steps.put(e.getEntityId(), new double[]{e.posX, e.posZ, 0, 0});
			else {
				double[] next = LifeRules.step(s, e.posX, e.posZ);
				System.arraycopy(next, 0, s, 0, 4);
			}
		}
	}

	/** Where someone will be some ticks from now, x and z, if they go on as they are. */
	private double[] ahead(EntityLivingBase e, double ticks){
		double[] s = e instanceof EntityPlayer ? steps.get(e.getEntityId()) : null;
		double x = s == null ? e.posX - e.lastTickPosX : s[2], z = s == null ? e.posZ - e.lastTickPosZ : s[3];
		return new double[]{e.posX + x * ticks, e.posZ + z * ticks};
	}

	private boolean there(EntityLivingBase e){
		return !e.isDead && e.getHealth() > 0 && e.worldObj == boss.worldObj;
	}

	/** Dead: nothing of it stays, and its children go with it. */
	public void clear(){
		for (EntityLiving e : children) if (there(e)){
			show(LifeShow.CHILD, e.posX, e.boundingBox.minY, e.posZ, e.width, 0);
			e.setDead();
		}
		children.clear();
		threads();
		souls.clear();
		falling.clear();
		beats.clear();
		if (tied != null) release();
	}

	// ---------------------------------------------------------------- appearing and changing

	private void rising(int tick){
		if (tick == 1){
			show(LifeShow.RISE, boss.posX, boss.posY, boss.posZ);
			sound("rise", 4.0F, 1.0F);
		}
		if (tick == LifeRules.RISE_OPEN){
			show(LifeShow.NAME, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 1.0F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 7.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.0D, 0.4D);
		}
	}

	private void enraging(int tick){
		if (tick == 1){
			falling.clear();
			beats.clear();
			show(LifeShow.ENRAGE, boss.posX, boss.posY, boss.posZ);
			// what swells in it ends when it hatches
			sound("gather", 4.0F, 1.18F);
		}
		if (tick == LifeRules.ENRAGE_BURST){
			show(LifeShow.ENRAGED, boss.posX, boss.posY, boss.posZ);
			sound("open", 5.0F, 0.8F);
			for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, 9.0D, 4.0D)) push(e, boss.posX, boss.posZ, 1.3D, 0.5D);
			featherWait = 0;
		}
	}

	// ---------------------------------------------------------------- its children, and the threads that tie them to it

	private void summon(int tick){
		if (tick == 2) sound("call", 3.0F, 1.0F);
		if (tick != LifeRules.SUMMON_AT) return;
		sound("summon", 4.0F, 1.0F);
		int count = LifeRules.children(boss.isEnraged());
		double start = boss.getRNG().nextDouble() * Math.PI * 2.0D;
		for (int i = 0; i < count; i++){
			EntityCreature mob = child(boss.worldObj, boss.getRNG().nextInt(4));
			double[] at = place(start + Math.PI * 2.0D * i / count);
			mob.setLocationAndAngles(at[0], at[1], at[2], boss.rotationYaw, 0);
			mob.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 99999, 1));
			mob.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 99999, 1));
			mob.addPotionEffect(new PotionEffect(Potion.regeneration.id, 99999, 1));
			mob.addPotionEffect(new BuffEffectMagicShield(99999, 1));
			if (boss.isEnraged()) mob.addPotionEffect(new BuffEffectShrink(99999, 1));
			EntityUtilities.makeSummon_MonsterFaction(mob, false);
			EntityUtilities.setOwner(mob, boss);
			EntityUtilities.setSummonDuration(mob, 1800);
			if (!boss.worldObj.spawnEntityInWorld(mob)) continue;
			if (target != null) mob.setAttackTarget(target);
			children.add(mob);
			show(LifeShow.CHILD, at[0], at[1], at[2], mob.width, 1);
		}
		threads();
	}

	private static EntityCreature child(World world, int which){
		switch (which){
		case 0: return new EntityEarthElemental(world).lesser();
		case 1: return new EntityFireElemental(world).lesser();
		case 2: return new EntityManaElemental(world).lesser();
		default: return new EntityDarkling(world);
		}
	}

	/** Free ground a few blocks away in a direction, or right under it. */
	private double[] place(double angle){
		for (double r = 4.0D; r >= 1.0D; r -= 1.0D){
			double x = boss.posX + Math.cos(angle) * r, z = boss.posZ + Math.sin(angle) * r, y = ground(x, boss.posY, z);
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
			if (within(x, z) && EarthShow.solid(boss.worldObj, bx, by - 1, bz) && !EarthShow.solid(boss.worldObj, bx, by, bz) && !EarthShow.solid(boss.worldObj, bx, by + 1, bz) && sees(x, y + 1.0D, z)) return new double[]{x, y, z};
		}
		return new double[]{boss.posX, boss.posY, boss.posZ};
	}

	private boolean within(double x, double z){
		BossArena a = boss.getArena();
		return !a.isOpen() || Math.hypot(x - a.x(), z - a.z()) < BossArena.RADIUS - 1.5D;
	}

	private boolean sees(double x, double y, double z){
		return boss.worldObj.rayTraceBlocks(Vec3.createVectorHelper(boss.posX, boss.posY + LifeRules.HEART, boss.posZ), Vec3.createVectorHelper(x, y, z)) == null;
	}

	/** Those whose life is over give it back. */
	private void children(){
		if (children.isEmpty()) return;
		boolean lost = false;
		for (Iterator<EntityLiving> it = children.iterator(); it.hasNext(); ){
			EntityLiving e = it.next();
			if (there(e)) continue;
			it.remove();
			lost = true;
			if (e.worldObj != boss.worldObj) continue;
			Soul s = new Soul();
			s.x = e.posX;
			s.y = e.boundingBox.minY + 0.9D;
			s.z = e.posZ;
			souls.add(s);
			show(LifeShow.SOUL, s.x, s.y, s.z);
			sound("soul", 2.5F, 1.0F);
		}
		if (!lost) return;
		threads();
		if (children.isEmpty() && boss.canBeStaggered()) boss.stagger();
	}

	/** Tells the clients who is tied to it. */
	private void threads(){
		StringBuilder ids = new StringBuilder();
		if (cut <= 0) for (EntityLiving e : children) ids.append(e.getEntityId()).append(' ');
		boss.setThreads(children.size(), ids.toString().trim());
	}

	/** Whether what strikes it goes to its children instead. */
	public boolean shielded(){
		return cut <= 0 && !children.isEmpty();
	}

	/** Its own element heals it, and it lets one see that. */
	public void feed(){
		if (fed > 0) return;
		fed = 8;
		show(LifeShow.FED, boss.posX, boss.posY, boss.posZ);
		sound("grow", 2.5F, 1.3F);
	}

	/** A blow that one of its children takes for it, as strong as it was. */
	public void pass(DamageSource source, float amount){
		if (source.getEntity() instanceof EntityLivingBase) for (EntityLiving e : children) e.setAttackTarget((EntityLivingBase)source.getEntity());
		if (passed > 0) return;
		passed = LifeRules.THREAD_PAUSE;
		EntityLiving e = children.get(boss.getRNG().nextInt(children.size()));
		e.hurtResistantTime = 0;
		e.attackEntityFrom(source, amount);
		show(LifeShow.PASSED, boss.posX, boss.posY, boss.posZ, e.getEntityId());
		sound("thread", 2.2F, 0.95F + 0.15F * boss.getRNG().nextFloat());
	}

	/** Dispel. */
	public void dispelled(){
		boolean any = false;
		if (tied != null){
			show(LifeShow.CUT, boss.posX, boss.posY, boss.posZ);
			boss.stagger();
			any = true;
		}
		if (!children.isEmpty() && cutAgain <= 0){
			cut = LifeRules.THREAD_CUT;
			cutAgain = LifeRules.THREAD_AGAIN;
			show(LifeShow.CUT, boss.posX, boss.posY, boss.posZ);
			threads();
			any = true;
		}
		if (any) sound("snap", 4.0F, 1.0F);
	}

	private void souls(){
		for (Iterator<Soul> it = souls.iterator(); it.hasNext(); ){
			Soul s = it.next();
			s.tick++;
			double k = LifeRules.soul(s.tick / (double)LifeRules.SOUL_TIME), x = s.x + (boss.posX - s.x) * k, y = s.y + (boss.posY + LifeRules.HEART - s.y) * k, z = s.z + (boss.posZ - s.z) * k;
			// a moment to see it before it can be caught
			EntityPlayer by = null;
			if (s.tick > 8) for (EntityLivingBase e : near(x, y, z, LifeRules.SOUL_REACH, 2.6D)) if (e instanceof EntityPlayer) by = (EntityPlayer)e;
			if (by != null){
				it.remove();
				by.heal(LifeRules.SOUL_GIFT);
				show(LifeShow.SOUL_END, x, y, z, 1, s.tick);
				boss.worldObj.playSoundAtEntity(by, "arsmagica2:guardian.life.caught", 1.6F, 1.0F);
			}else if (s.tick >= LifeRules.SOUL_TIME){
				it.remove();
				boss.heal(LifeRules.SOUL_HEAL);
				show(LifeShow.SOUL_END, x, y, z, 0, s.tick);
				sound("soul", 2.5F, 0.75F);
			}
		}
	}

	// ---------------------------------------------------------------- seeds and feathers

	private void seeds(int tick){
		face(target, 12);
		int since = tick - LifeRules.SEED_FIRST;
		if (since < 0 || since % LifeRules.SEED_EVERY != 0 || since / LifeRules.SEED_EVERY >= LifeRules.seeds(boss.isEnraged()) || target == null) return;
		int i = since / LifeRules.SEED_EVERY;
		// one where it stands, one where it is going, one anywhere near
		double[] to = ahead(target, i % 3 == 1 ? LifeRules.SEED_FLY * 0.8D : 0);
		double off = i % 3 == 2 ? 3.5D : 0, a = boss.getRNG().nextDouble() * Math.PI * 2.0D;
		Falling f = new Falling();
		f.x = to[0] + Math.cos(a) * off;
		f.z = to[1] + Math.sin(a) * off;
		f.y = ground(f.x, target.posY, f.z);
		f.left = LifeRules.SEED_FLY;
		f.seed = true;
		falling.add(f);
		show(LifeShow.SEED, boss.posX, boss.posY + LifeRules.HEART + 0.8D, boss.posZ, f.x, f.y, f.z);
		sound("seed", 1.8F, 0.95F + 0.05F * i);
	}

	private void feathers(int tick){
		face(target, 6);
		if (tick == 1){
			sky = boss.getArena().isOpen() ? new double[]{boss.getArena().x(), boss.getArena().y(), boss.getArena().z()} : new double[]{boss.posX, boss.posY, boss.posZ};
			turn = boss.getRNG().nextDouble() * Math.PI * 2.0D;
			show(LifeShow.FEATHERS, sky[0], sky[1], sky[2]);
			sound("gather", 4.0F, 0.85F);
		}
		if (tick == LifeRules.SPEAR_AT && target != null){
			double[] to = ahead(target, 8);
			Falling f = feather(to[0], target.posY, to[1], LifeRules.SPEAR_WARN, true);
			// what falls in it strikes when the feather does
			boss.worldObj.playSoundEffect(f.x, f.y, f.z, "arsmagica2:guardian.life.plunge", 5.0F, 1.0F);
		}
		int since = tick - LifeRules.FEATHER_FIRST;
		if (sky == null || since < 0 || since % LifeRules.FEATHER_EVERY != 0 || since / LifeRules.FEATHER_EVERY >= LifeRules.FEATHER_WAVES) return;
		int wave = since / LifeRules.FEATHER_EVERY;
		sound("feather", 3.0F, 0.9F + 0.04F * wave);
		for (double[] p : LifeRules.wave(wave, turn)) feather(sky[0] + p[0], sky[1], sky[2] + p[1], LifeRules.FEATHER_WARN, false);
		for (EntityLivingBase e : near(sky[0], sky[1], sky[2], BossArena.RADIUS, 12.0D)) if (e instanceof EntityPlayer && !((EntityPlayer)e).capabilities.isCreativeMode){
			double[] to = ahead(e, wave % 2 == 0 ? 0 : 12);
			feather(to[0], e.posY, to[1], LifeRules.FEATHER_WARN, false);
		}
	}

	private Falling feather(double x, double y, double z, int warn, boolean spear){
		Falling f = new Falling();
		f.x = x;
		f.z = z;
		f.y = ground(x, y, z);
		f.left = warn;
		f.spear = spear;
		falling.add(f);
		show(LifeShow.FEATHER, f.x, f.y, f.z, warn, spear ? 1 : 0);
		return f;
	}

	private void falling(){
		int sounds = 0;
		for (Iterator<Falling> it = falling.iterator(); it.hasNext(); ){
			Falling f = it.next();
			if (--f.left > 0) continue;
			it.remove();
			if (f.seed || !f.spear && sounds++ < 3) boss.worldObj.playSoundEffect(f.x, f.y, f.z, "arsmagica2:guardian.life." + (f.seed ? "bloom" : "strike"), 2.0F, 0.9F + 0.2F * boss.getRNG().nextFloat());
			for (EntityLivingBase e : near(f.x, f.y, f.z, f.seed ? LifeRules.SEED_RADIUS : f.spear ? LifeRules.SPEAR_RADIUS : LifeRules.FEATHER_RADIUS, f.spear ? 6.0D : 3.5D)){
				if (f.spear){
					if (attack(e, 14)) push(e, f.x, f.z, 1.2D, 0.7D);
				}else if (!f.seed){
					if (attack(e, 10)) push(e, f.x, f.z, 0.3D, 0.35D);
				}else if (e.isPotionActive(BuffList.spellReflect.id)){
					// a seed sent back finds its heart, whoever is tied to it
					e.removePotionEffect(BuffList.spellReflect.id);
					show(LifeShow.RETURNED, e.posX, e.boundingBox.minY + 1.0D, e.posZ);
					sound("snap", 3.0F, 1.2F);
					boss.struckByItsOwn(e, 8);
				}else if (attack(e, 6)){
					e.addPotionEffect(new PotionEffect(Potion.confusion.id, 140, 0));
					e.addPotionEffect(new BuffEffectScrambleSynapses(70, 0));
					push(e, f.x, f.z, 0.3D, 0.3D);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the heartbeat

	private void heart(int tick){
		face(target, 5);
		for (int i = 0; i < LifeRules.beats(boss.isEnraged()); i++) if (tick == LifeRules.beat(i)){
			Beat b = new Beat();
			b.x = boss.posX;
			b.z = boss.posZ;
			b.y = ground(b.x, boss.posY, b.z);
			beats.add(b);
			show(LifeShow.BEAT, b.x, b.y, b.z);
			sound("beat", 5.0F, i % 2 == 0 ? 1.0F : 0.86F);
		}
	}

	private void beats(){
		for (Iterator<Beat> it = beats.iterator(); it.hasNext(); ){
			Beat b = it.next();
			b.tick++;
			if (LifeRules.ring(b.tick) > LifeRules.BEAT_REACH){
				it.remove();
				continue;
			}
			for (EntityLivingBase e : near(b.x, b.y, b.z, LifeRules.BEAT_REACH + 1.0D, 5.0D)){
				double high = e.boundingBox.minY - ground(e.posX, e.posY, e.posZ);
				if (b.struck.contains(e.getEntityId()) || !LifeRules.struck(b.tick, Math.hypot(e.posX - b.x, e.posZ - b.z), high)) continue;
				b.struck.add(e.getEntityId());
				if (attack(e, 8)) push(e, b.x, b.z, 0.5D, 0.4D);
			}
		}
	}

	// ---------------------------------------------------------------- its wings

	private void clap(int tick){
		if (tick < LifeRules.CLAP_AT - 3) face(target, 20);
		if (tick == 2) sound("sweep", 2.5F, 0.8F);
		if (tick != LifeRules.CLAP_AT) return;
		show(LifeShow.CLAP, boss.posX, boss.posY, boss.posZ);
		sound("clap", 4.0F, 1.0F);
		for (EntityLivingBase e : near(boss.posX, boss.posY, boss.posZ, LifeRules.CLAP_REACH, 5.0D)) if (attack(e, 7)) push(e, boss.posX, boss.posZ, 1.7D, 0.75D);
	}

	// ---------------------------------------------------------------- rebirth

	private void renew(int tick){
		if (tick == 1){
			show(LifeShow.RENEW, boss.posX, boss.posY, boss.posZ);
			sound("renew", 4.0F, 1.0F);
		}
		int since = tick - LifeRules.RENEW_FROM;
		if (since >= 0 && tick <= LifeRules.RENEW_TO && since % LifeRules.RENEW_EVERY == 0){
			boss.heal(LifeRules.RENEW_HEAL);
			// each beat a note higher: one hears how far it is, and it falls silent when it is stopped
			sound("grow", 3.5F, (float)Math.pow(2, LifeRules.note(since / LifeRules.RENEW_EVERY) / 12.0D));
		}
		if (tick == LifeRules.RENEW_TO){
			show(LifeShow.RENEW_END, boss.posX, boss.posY, boss.posZ, 0);
			sound("reborn", 4.0F, 1.0F);
		}
	}

	/** Its heart is out in the open: no thread keeps a blow from it. */
	public boolean heartBare(){
		return boss.getCurrentAction() == BossActions.LONG_CASTING && boss.getTicksInCurrentAction() >= LifeRules.RENEW_FROM - 6 && boss.getTicksInCurrentAction() <= LifeRules.RENEW_TO;
	}

	/** It was struck, and it hurt. */
	public void wounded(int harm){
		if (harm <= 0) return;
		if (heartBare()){
			wounds += harm;
			show(LifeShow.WOUND, boss.posX, boss.posY, boss.posZ, wounds);
			if (wounds < LifeRules.RENEW_BREAK) return;
			show(LifeShow.RENEW_END, boss.posX, boss.posY, boss.posZ, 1);
			sound("snap", 4.0F, 0.85F);
			boss.stagger();
		}else if (tied != null && ++wounds >= LifeRules.TIE_BREAK){
			show(LifeShow.CUT, boss.posX, boss.posY, boss.posZ);
			sound("snap", 4.0F, 1.0F);
			boss.stagger();
		}
	}

	// ---------------------------------------------------------------- the red thread

	private void tie(int tick){
		face(target, 10);
		if (tick == 2) sound("thread", 3.0F, 0.6F);
		if (tick == LifeRules.TIE_AT){
			if (target == null || !reaches(target)){
				boss.finish();
				return;
			}
			tied = target;
			show(LifeShow.TIE, boss.posX, boss.posY, boss.posZ, tied.getEntityId());
			sound("tie", 4.0F, 1.0F);
		}
		if (tied == null) return;
		if (tick >= LifeRules.TIE_TO || !there(tied) || !reaches(tied)){
			boolean got = tick < LifeRules.TIE_TO;
			release();
			if (got) boss.finish();
			return;
		}
		if ((tick - LifeRules.TIE_AT) % LifeRules.TIE_EVERY == LifeRules.TIE_EVERY - 1 && tied.attackEntityFrom(DamageSources.causeEntityMagicDamage(boss), 3)){
			boss.heal(3);
			show(LifeShow.DRINK, boss.posX, boss.posY, boss.posZ, tied.getEntityId());
			boss.worldObj.playSoundAtEntity(tied, "arsmagica2:guardian.life.drink", 1.6F, 0.94F + 0.12F * boss.getRNG().nextFloat());
			// a blow throws one back, and that would break the thread by itself: this one pulls
			double dx = boss.posX - tied.posX, dz = boss.posZ - tied.posZ, length = Math.max(1.0D, Math.hypot(dx, dz));
			tied.motionX = dx / length * 0.18D;
			tied.motionY = Math.min(tied.motionY, 0.1D);
			tied.motionZ = dz / length * 0.18D;
			tied.velocityChanged = true;
		}
	}

	private boolean reaches(EntityLivingBase e){
		return boss.getDistanceToEntity(e) <= LifeRules.TIE_REACH && sees(e.posX, e.boundingBox.minY + e.height * 0.6D, e.posZ);
	}

	private void release(){
		tied = null;
		show(LifeShow.TIE_END, boss.posX, boss.posY, boss.posZ);
		// what cuts it has a sound of its own
		if (boss.getCurrentAction() != BossActions.STAGGERED) sound("snap", 2.5F, 1.3F);
	}

	// ---------------------------------------------------------------- helpers

	private void show(int what, double... values){
		LifeShow.send(boss, what, values);
	}

	private void sound(String name, float volume, float pitch){
		boss.worldObj.playSoundAtEntity(boss, "arsmagica2:guardian.life." + name, volume, pitch);
	}

	private double ground(double x, double y, double z){
		return EarthShow.ground(boss.worldObj, x, y, z, 3, 6);
	}

	private void face(EntityLivingBase e, float most){
		if (e != null) boss.turnTo(e.posX, e.posZ, most);
	}

	/** Living things in a circle on the ground, it and its children apart. */
	private List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : boss.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - radius - 1, y - tall, z - radius - 1, x + radius + 1, y + tall, z + radius + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e instanceof EntityLifeGuardian || children.contains(e) || e.isDead || e.getHealth() <= 0) continue;
			if (Math.hypot(e.posX - x, e.posZ - z) <= radius + e.width / 2.0D) found.add(e);
		}
		return found;
	}

	private boolean attack(EntityLivingBase e, float damage){
		return e.attackEntityFrom(DamageSources.causeEntityMagicDamage(boss), damage);
	}

	private void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, length = Math.max(0.3D, Math.hypot(dx, dz));
		if (e instanceof EntityPlayer){
			if (!((EntityPlayer)e).capabilities.disableDamage) AMNetHandler.INSTANCE.sendVelocityAddPacket(e.worldObj, e, dx / length * away, up, dz / length * away);
		}else e.addVelocity(dx / length * away, up, dz / length * away);
	}
}
