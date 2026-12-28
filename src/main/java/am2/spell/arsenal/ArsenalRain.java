package am2.spell.arsenal;

import am2.AMCore;
import am2.LogHelper;
import am2.damage.DamageSourceArsenal;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The damage of the Arsenal of Kings. The server decides it per target, not per sword drawn: when the button is let
 * go it lists who is in the field and may be hit, and the rain falls on them in eight waves. In each wave a target
 * takes an eighth of the attack of all the kinds of sword together (half of it through armour), and the power of
 * each kind of sword (what its own {@code hitEntity} does) goes off once, in one of the waves.
 */
final class ArsenalRain {
	private static final List<ArsenalRain> ACTIVE = new ArrayList<ArsenalRain>();
	/** The giant swords on their way down. */
	private static final List<Giant> GIANTS = new ArrayList<Giant>();
	/** Items whose power failed once, so it is said once. */
	private static final Set<String> BROKEN = new HashSet<String>();
	/** The caster while damage of his rain is being dealt: nothing the targets give back reaches him. */
	private static final ThreadLocal<EntityLivingBase> APPLYING = new ThreadLocal<EntityLivingBase>();

	private static final class Target {
		final EntityLivingBase entity;
		final double total;

		Target(EntityLivingBase entity, double total){
			this.entity = entity;
			this.total = total;
		}
	}

	/**
	 * The giant sword, falling. The Infinity Sword hits everyone under it with what its own hit does; the golden one,
	 * when there is no Infinity Sword, lands one last blow as strong as the whole rain.
	 */
	private static final class Giant {
		final EntityPlayerMP caster;
		/** The Infinity Sword, or null for the golden giant. */
		final ItemStack sword;
		/** The swords of the rain, for the golden giant. */
		final List<ArsenalSwords.Sword> swords;
		final ArsenalChannel.Channel at;
		/** Where the caster looked when he let go: until he looks elsewhere the giant falls where he had aimed. */
		final float yaw, pitch;
		boolean steered;
		int age;

		Giant(EntityPlayerMP caster, ItemStack sword, List<ArsenalSwords.Sword> swords, ArsenalChannel.Channel at){
			this.caster = caster;
			this.sword = sword;
			this.swords = swords;
			this.at = at;
			yaw = caster.rotationYaw;
			pitch = caster.rotationPitch;
		}

		int impact(){
			return ArsenalRules.impactTick(sword != null);
		}
	}

	/** The swords left in the ground going off, in a wave from one place: whoever it reaches takes a share of the rain. */
	private static final class Burst {
		final EntityPlayerMP caster;
		final ArsenalSwords.Arsenal arsenal;
		final ArsenalChannel.Channel at;
		final double power;
		int wait;
		/** Who is hit, and at which tick after the start; null until it starts. */
		Map<EntityLivingBase, Integer> reached;
		int age, last;

		Burst(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at, double power, int wait){
			this.caster = caster;
			this.arsenal = arsenal;
			this.at = at;
			this.power = power;
			this.wait = wait;
		}
	}

	private static final List<Burst> BURSTS = new ArrayList<Burst>();

	private final EntityPlayerMP caster;
	private final List<ArsenalSwords.Sword> swords;
	private final List<Target> targets;
	/** Turned on one boss: fewer blows, each the whole arsenal. */
	private final boolean focused;
	private int age;

	private ArsenalRain(EntityPlayerMP caster, List<ArsenalSwords.Sword> swords, List<Target> targets, boolean focused){
		this.caster = caster;
		this.swords = swords;
		this.targets = targets;
		this.focused = focused;
	}

	private int blows(){
		return focused ? ArsenalRules.FOCUS_BLOWS : ArsenalRules.WAVES;
	}

	private int blowTick(int k){
		return focused ? ArsenalRules.focusTick(k) : ArsenalRules.waveTick(k);
	}

	/** True while the caster's own rain is dealing damage to someone. */
	static boolean dealingTo(EntityLivingBase hurt){
		return hurt != null && APPLYING.get() == hurt;
	}

	/** Lists the targets of a cast now, from where the caster stood, and starts the waves. Returns how many. */
	static int begin(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at, double power){
		boolean whole = power >= 1.0D, infinite = whole && arsenal.infinite && arsenal.infinityStack != null;
		// the Infinity Sword is the last: it falls after the rain, with its own reach
		if (infinite) GIANTS.add(new Giant(caster, arsenal.infinityStack, null, at));
		else if (whole && !arsenal.infinite && !arsenal.swords.isEmpty() && AMCore.config.arsenalGiantDamagePercent() > 0)
			GIANTS.add(new Giant(caster, null, arsenal.swords, at));
		// without ordinary swords there is no rain
		if (arsenal.swords.isEmpty()) return 0;
		if (!ArsenalFocus.stillThere(caster, at)) at.focus = null;
		List<Target> targets;
		if (at.focus != null){
			targets = new ArrayList<Target>();
			targets.add(target(arsenal, at.focus, power));
			ArsenalPackets.showFocus(caster, at);
		}else{
			targets = select(caster, arsenal, at, power);
			// the swords that missed stay in the ground and go off with the giant, or by themselves after a quick rain
			boolean giant = whole && (infinite || AMCore.config.arsenalGiantDamagePercent() > 0);
			if (AMCore.config.arsenalBurstDamagePercent() > 0)
				BURSTS.add(new Burst(caster, arsenal, at, power, giant ? ArsenalRules.impactTick(infinite) : whole ? ArsenalRules.IMPACT_TICK : ArsenalRules.QUICK_BURST_TICK));
		}
		if (!targets.isEmpty()){
			ArsenalRain rain = new ArsenalRain(caster, arsenal.swords, targets, at.focus != null);
			ACTIVE.add(rain);
			boolean noGiant = !whole || !arsenal.infinite && AMCore.config.arsenalGiantDamagePercent() <= 0;
			if (AMCore.config.arsenalChains()) chain(caster, targets, noGiant ? rain.blowTick(rain.blows() - 1) + 5 : ArsenalRules.impactTick(infinite) + 5);
		}
		return targets.size();
	}

	/** Chains whoever the rain falls on, until the giant lands (or, without one, until the last blow). */
	private static void chain(EntityPlayerMP caster, List<Target> targets, int ticks){
		List<EntityLivingBase> entities = new ArrayList<EntityLivingBase>(targets.size());
		for (Target target : targets) entities.add(target.entity);
		List<EntityLivingBase> held = ArsenalChains.hold(entities, ticks);
		if (!held.isEmpty()) ArsenalPackets.showChains(caster, held, ticks);
	}

	/** Once a server tick. */
	static void tick(){
		for (Iterator<Giant> it = GIANTS.iterator(); it.hasNext(); ){
			Giant giant = it.next();
			giant.age++;
			if (giant.age < giant.impact()){
				steer(giant);
				continue;
			}
			it.remove();
			land(giant);
			double[] centre = centre(giant.at);
			double radius = AMCore.config.arsenalCraterRadius() * (giant.sword == null ? 1.0D : 1.4D);
			if (radius > 0) ArsenalCrater.begin(giant.caster, centre[0], centre[2], centre[1], radius);
		}
		for (Iterator<Burst> it = BURSTS.iterator(); it.hasNext(); ){
			Burst burst = it.next();
			if (burst.wait-- > 0) continue;
			if (burst.reached == null) spread(burst);
			burst.age++;
			for (Map.Entry<EntityLivingBase, Integer> each : burst.reached.entrySet())
				if (each.getValue() == burst.age) burn(burst, each.getKey());
			if (burst.age >= burst.last) it.remove();
		}
		for (Iterator<ArsenalRain> it = ACTIVE.iterator(); it.hasNext(); ){
			ArsenalRain rain = it.next();
			rain.age++;
			for (int k = 0; k < rain.blows(); k++)
				if (rain.age == rain.blowTick(k)) rain.wave(k);
			if (rain.age > rain.blowTick(rain.blows() - 1)) it.remove();
		}
	}

	/** Until the sword starts to fall, the place where it lands follows the caster's eyes; on a boss it follows the boss. */
	private static void steer(Giant giant){
		ArsenalChannel.Channel at = giant.at;
		EntityPlayerMP caster = giant.caster;
		if (at.focus != null){
			double[] place = at.local(at.focus.posX, at.focus.posZ);
			if (giant.age % 2 == 0 && !at.focus.isDead) ArsenalPackets.showAim(caster, place[1], place[0]);
			return;
		}
		if (giant.age > ArsenalRules.STEER_TICKS || caster.isDead || caster.playerNetServerHandler == null) return;
		if (!giant.steered){
			float turned = Math.abs(MathHelper.wrapAngleTo180_float(caster.rotationYaw - giant.yaw)) + Math.abs(caster.rotationPitch - giant.pitch);
			if (turned < 3.0F) return;
			giant.steered = true;
		}
		World world = caster.worldObj;
		double eyeY = caster.posY + caster.getEyeHeight(), sight = 190.0D;
		Vec3 look = caster.getLookVec();
		MovingObjectPosition hit = world.rayTraceBlocks(Vec3.createVectorHelper(caster.posX, eyeY, caster.posZ),
				Vec3.createVectorHelper(caster.posX + look.xCoord * sight, eyeY + look.yCoord * sight, caster.posZ + look.zCoord * sight));
		double[] wanted = hit != null ? at.local(hit.hitVec.xCoord, hit.hitVec.zCoord) : at.local(caster.posX + look.xCoord * sight, caster.posZ + look.zCoord * sight);
		double[] next = ArsenalRules.steer(at.landAhead, at.landSide, wanted[0], wanted[1]);
		at.landAhead = next[0];
		at.landSide = next[1];
		double[] place = at.world(next[0], next[1]);
		int x = MathHelper.floor_double(place[0]), z = MathHelper.floor_double(place[1]);
		if (world.blockExists(x, 64, z)) at.landY = world.getHeightValue(x, z);
		if (giant.age % 2 == 0) ArsenalPackets.showAim(caster, at.landSide, at.landAhead);
	}

	/** The swords in the ground begin to go off: who the wave will reach, and when. The giant has already hit those under it. */
	private static void spread(Burst burst){
		burst.reached = new LinkedHashMap<EntityLivingBase, Integer>();
		double[] centre = centre(burst.at);
		double under = burst.power < 1.0D || !burst.arsenal.infinite && AMCore.config.arsenalGiantDamagePercent() <= 0 ? 0.0D
				: burst.arsenal.infinite ? AMCore.config.arsenalInfinityRadius() : AMCore.config.arsenalGiantRadius();
		for (Target target : select(burst.caster, burst.arsenal, burst.at, burst.power)){
			double dx = target.entity.posX - centre[0], dz = target.entity.posZ - centre[1], distance = Math.sqrt(dx * dx + dz * dz);
			if (distance <= under) continue;
			int when = 1 + ArsenalRules.burstDelay(distance);
			burst.reached.put(target.entity, when);
			burst.last = Math.max(burst.last, when);
		}
		LogHelper.info("Arsenal: the swords in the ground go off and reach %d creatures", burst.reached.size());
	}

	private static void burn(Burst burst, EntityLivingBase entity){
		if (entity.worldObj != burst.caster.worldObj || !ArsenalProtect.stillHittable(burst.caster, entity)) return;
		double total = target(burst.arsenal, entity, burst.power).total * AMCore.config.arsenalBurstDamagePercent() / 100.0D;
		double[] parts = ArsenalRules.split(total, AMCore.config.arsenalPiercingPercent());
		dealAs(burst.caster, entity, parts[1], true);
		dealAs(burst.caster, entity, parts[0], false);
	}

	/** A server world is going away: nothing of it falls in the next one. */
	static void forgetWorld(World world){
		for (Iterator<Giant> it = GIANTS.iterator(); it.hasNext(); ) if (it.next().caster.worldObj == world) it.remove();
		for (Iterator<Burst> it = BURSTS.iterator(); it.hasNext(); ) if (it.next().caster.worldObj == world) it.remove();
		for (Iterator<ArsenalRain> it = ACTIVE.iterator(); it.hasNext(); ) if (it.next().caster.worldObj == world) it.remove();
	}

	/**
	 * The Infinity Sword lands: everyone within its radius of the aimed point that the caster may hit takes the hit of
	 * the sword itself, which is the item's own rule (its execution option; whoever wears the whole infinity armour
	 * takes 4; whoever blocks with the sword is not hit; the rest dies). Never the item's left click.
	 */
	private static void land(Giant giant){
		if (giant.sword == null){
			landGolden(giant);
			return;
		}
		EntityPlayerMP caster = giant.caster;
		ArsenalChannel.Channel at = giant.at;
		double[] centre = centre(at);
		double radius = Math.max(1.0D, Math.min(100.0D, AMCore.config.arsenalInfinityRadius()));
		int hit = 0;
		for (Object each : new ArrayList<Object>(caster.worldObj.loadedEntityList)){
			if (!(each instanceof EntityLivingBase)) continue;
			EntityLivingBase target = (EntityLivingBase)each;
			if (!ArsenalRules.inRadius(target.posX - centre[0], target.posZ - centre[1], target.posY, centre[2], radius)) continue;
			if (ArsenalProtect.sparedFromTheGiant(target) || !ArsenalProtect.mayHit(caster, target)) continue;
			hitWith(caster, giant.sword, "Infinity_Sword", target);
			hit++;
		}
		LogHelper.info("Arsenal: the Infinity Sword landed and reached %d creatures", hit);
	}

	/**
	 * The golden giant lands: everyone within its radius of the aimed point that the caster may hit takes one last blow, as
	 * strong as everything the rain gave (times the percent of the options), half of it through armour.
	 */
	private static void landGolden(Giant giant){
		EntityPlayerMP caster = giant.caster;
		ArsenalChannel.Channel at = giant.at;
		double[] centre = centre(at);
		final double aimX = centre[0], aimZ = centre[1];
		double radius = Math.max(1.0D, Math.min(100.0D, AMCore.config.arsenalGiantRadius()));
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object each : new ArrayList<Object>(caster.worldObj.loadedEntityList)){
			if (!(each instanceof EntityLivingBase)) continue;
			EntityLivingBase target = (EntityLivingBase)each;
			if (!ArsenalRules.inRadius(target.posX - aimX, target.posZ - aimZ, target.posY, centre[2], radius)) continue;
			if (ArsenalProtect.mayHit(caster, target)) found.add(target);
		}
		Collections.sort(found, new Comparator<EntityLivingBase>(){
			@Override
			public int compare(EntityLivingBase a, EntityLivingBase b){
				return Double.compare(a.getDistanceSq(aimX, a.posY, aimZ), b.getDistanceSq(aimX, b.posY, aimZ));
			}
		});
		int hit = 0;
		for (EntityLivingBase target : found){
			if (hit >= Math.max(1, AMCore.config.arsenalMaxTargets())) break;
			double power = 0;
			for (ArsenalSwords.Sword sword : giant.swords) power += ArsenalSwords.attackOf(sword.stack, target);
			double total = ArsenalRules.giantBlow(ArsenalRules.total(power, AMCore.config.arsenalDamageMultiplier(), AMCore.config.arsenalMinDamage(),
					AMCore.config.arsenalMaxDamage()), AMCore.config.arsenalGiantDamagePercent());
			double[] parts = ArsenalRules.split(total, AMCore.config.arsenalPiercingPercent());
			if (!ArsenalProtect.stillHittable(caster, target)) continue;
			dealAs(caster, target, parts[1], true);
			dealAs(caster, target, parts[0], false);
			hit++;
		}
		LogHelper.info("Arsenal: the golden giant landed and reached %d creatures", hit);
	}

	// ------------------------------------------------------------------ who

	private static List<Target> select(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at, double strength){
		World world = caster.worldObj;
		double yaw = Math.toRadians(at.yaw);
		double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw), rightX = Math.cos(yaw), rightZ = Math.sin(yaw);
		double aimX = at.x + forwardX * at.aimDist, aimZ = at.z + forwardZ * at.aimDist;
		final List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object each : new ArrayList<Object>(world.loadedEntityList)){
			if (!(each instanceof EntityLivingBase)) continue;
			EntityLivingBase entity = (EntityLivingBase)each;
			double dx = entity.posX - at.x, dz = entity.posZ - at.z;
			if (!ArsenalRules.inField(dx * forwardX + dz * forwardZ, dx * rightX + dz * rightZ, entity.posY, at.aimY)) continue;
			if (!ArsenalProtect.mayHit(caster, entity)) continue;
			found.add(entity);
		}
		final double centreX = aimX, centreZ = aimZ;
		Collections.sort(found, new Comparator<EntityLivingBase>(){
			@Override
			public int compare(EntityLivingBase a, EntityLivingBase b){
				return Double.compare(a.getDistanceSq(centreX, a.posY, centreZ), b.getDistanceSq(centreX, b.posY, centreZ));
			}
		});
		List<Target> targets = new ArrayList<Target>();
		int most = Math.max(1, AMCore.config.arsenalMaxTargets());
		for (EntityLivingBase entity : found){
			if (targets.size() >= most) break;
			targets.add(target(arsenal, entity, strength));
		}
		return targets;
	}

	/** What a creature takes from the whole rain; {@code strength} below 1 is the quick one. */
	private static Target target(ArsenalSwords.Arsenal arsenal, EntityLivingBase entity, double strength){
		double power = 0;
		for (ArsenalSwords.Sword sword : arsenal.swords) power += ArsenalSwords.attackOf(sword.stack, entity);
		return new Target(entity, strength * ArsenalRules.total(power, AMCore.config.arsenalDamageMultiplier(), AMCore.config.arsenalMinDamage(),
				AMCore.config.arsenalMaxDamage()));
	}

	/** Where the giant lands: on the boss it was turned on, or where the caster last aimed it. x, z and height. */
	private static double[] centre(ArsenalChannel.Channel at){
		if (at.focus != null) return new double[]{at.focus.posX, at.focus.posZ, at.focus.posY};
		double[] place = at.world(at.landAhead, at.landSide);
		return new double[]{place[0], place[1], at.landY};
	}

	// ------------------------------------------------------------------ what

	private void wave(int k){
		for (Target target : targets){
			EntityLivingBase hit = target.entity;
			if (!ArsenalProtect.stillHittable(caster, hit)) continue;
			double[] parts = ArsenalRules.split(focused ? target.total : ArsenalRules.wave(target.total), AMCore.config.arsenalPiercingPercent());
			deal(hit, parts[1], true);
			deal(hit, parts[0], false);
			if (!AMCore.config.arsenalPowers()) continue;
			for (int i = 0; i < swords.size(); i++)
				if (ArsenalRules.powerWave(i) % blows() == k && hit.getHealth() > 0.0F) power(swords.get(i), hit);
		}
	}

	/** One blow, without the push: a rain does not carry anyone off, and a hit that was still in its frame of invulnerability would be lost. */
	private void deal(EntityLivingBase target, double amount, boolean piercing){
		dealAs(caster, target, amount, piercing);
	}

	private static void dealAs(EntityPlayerMP caster, EntityLivingBase target, double amount, boolean piercing){
		if (amount <= 0.0D || target.isDead) return;
		double mx = target.motionX, my = target.motionY, mz = target.motionZ;
		boolean wasMoved = target.velocityChanged;
		EntityLivingBase before = APPLYING.get();
		APPLYING.set(caster);
		try {
			target.hurtResistantTime = 0;
			target.attackEntityFrom(new DamageSourceArsenal(caster, piercing), (float)Math.min(amount, Float.MAX_VALUE / 4));
		} catch (RuntimeException e){
			LogHelper.warn("Arsenal: damage to %s failed: %s", target.getClass().getName(), e.toString());
		} finally {
			if (before == null) APPLYING.remove();
			else APPLYING.set(before);
		}
		target.motionX = mx;
		target.motionY = my;
		target.motionZ = mz;
		target.velocityChanged = wasMoved;
	}

	private void power(ArsenalSwords.Sword sword, EntityLivingBase target){
		hitWith(caster, sword.stack, sword.name, target);
	}

	/** What the sword itself does to what it hits: a copy of it, so the one in the chest is never touched. */
	private static void hitWith(EntityPlayerMP caster, ItemStack stack, String name, EntityLivingBase target){
		ItemStack copy = stack.copy();
		// a copy that wears out and breaks would be a sound and a stat of the caster's
		if (copy.isItemStackDamageable()) copy.setItemDamage(0);
		Item item = copy.getItem();
		EntityLivingBase before = APPLYING.get();
		APPLYING.set(caster);
		try {
			target.hurtResistantTime = 0;
			item.hitEntity(copy, target, caster);
			int fire = EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, copy);
			if (fire > 0) target.setFire(fire * 4);
		} catch (Throwable e){
			if (BROKEN.add(name))
				LogHelper.warn("Arsenal: the power of %s failed and is skipped from now on in the log: %s", name, e.toString());
		} finally {
			if (before == null) APPLYING.remove();
			else APPLYING.set(before);
		}
	}
}
