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
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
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
		int age;

		Giant(EntityPlayerMP caster, ItemStack sword, List<ArsenalSwords.Sword> swords, ArsenalChannel.Channel at){
			this.caster = caster;
			this.sword = sword;
			this.swords = swords;
			this.at = at;
		}
	}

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
	static int begin(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at){
		// the Infinity Sword is the last: it falls after the rain, with its own reach
		if (arsenal.infinite && arsenal.infinityStack != null) GIANTS.add(new Giant(caster, arsenal.infinityStack, null, at));
		else if (!arsenal.infinite && !arsenal.swords.isEmpty() && AMCore.config.arsenalGiantDamagePercent() > 0)
			GIANTS.add(new Giant(caster, null, arsenal.swords, at));
		// without ordinary swords there is no rain
		if (arsenal.swords.isEmpty()) return 0;
		if (!ArsenalFocus.stillThere(caster, at)) at.focus = null;
		List<Target> targets;
		if (at.focus != null){
			targets = new ArrayList<Target>();
			targets.add(target(arsenal, at.focus));
			ArsenalPackets.showFocus(caster, at);
		}else{
			targets = select(caster, arsenal, at);
		}
		if (!targets.isEmpty()){
			ArsenalRain rain = new ArsenalRain(caster, arsenal.swords, targets, at.focus != null);
			ACTIVE.add(rain);
			boolean noGiant = !arsenal.infinite && AMCore.config.arsenalGiantDamagePercent() <= 0;
			if (AMCore.config.arsenalChains()) chain(caster, targets, noGiant ? rain.blowTick(rain.blows() - 1) + 5 : ArsenalRules.IMPACT_TICK + 5);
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
			if (giant.age < ArsenalRules.IMPACT_TICK) continue;
			it.remove();
			land(giant);
		}
		for (Iterator<ArsenalRain> it = ACTIVE.iterator(); it.hasNext(); ){
			ArsenalRain rain = it.next();
			rain.age++;
			for (int k = 0; k < rain.blows(); k++)
				if (rain.age == rain.blowTick(k)) rain.wave(k);
			if (rain.age > rain.blowTick(rain.blows() - 1)) it.remove();
		}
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

	private static List<Target> select(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at){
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
			targets.add(target(arsenal, entity));
		}
		return targets;
	}

	private static Target target(ArsenalSwords.Arsenal arsenal, EntityLivingBase entity){
		double power = 0;
		for (ArsenalSwords.Sword sword : arsenal.swords) power += ArsenalSwords.attackOf(sword.stack, entity);
		return new Target(entity, ArsenalRules.total(power, AMCore.config.arsenalDamageMultiplier(), AMCore.config.arsenalMinDamage(),
				AMCore.config.arsenalMaxDamage()));
	}

	/** Where the giant lands: on the boss it was turned on, or at the aimed point. x, z and height. */
	private static double[] centre(ArsenalChannel.Channel at){
		if (at.focus != null) return new double[]{at.focus.posX, at.focus.posZ, at.focus.posY};
		double yaw = Math.toRadians(at.yaw);
		return new double[]{at.x - Math.sin(yaw) * at.aimDist, at.z + Math.cos(yaw) * at.aimDist, at.aimY};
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
