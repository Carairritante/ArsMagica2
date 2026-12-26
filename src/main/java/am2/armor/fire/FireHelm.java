package am2.armor.fire;

import am2.armor.ItemFireGuardianEars;
import am2.items.ItemsCommonProxy;
import am2.bosses.AM2Boss;
import am2.bosses.earth.EarthShow;
import am2.bosses.fire.FireShow;
import am2.damage.DamageSources;
import am2.playerextensions.ExtendedProperties;
import am2.spell.arsenal.ArsenalProtect;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the Fire Guardian's helm does, all of it on the server. It holds a furnace: blows and fire heat it, the heat makes
 * its wearer stronger, a double tap of sneak breathes some of it out, and once in a while it burns the wearer back to
 * life. What everyone has to see of it (a tenth of the heat, which fire, whether it can still save) is written on the
 * helm itself, which the game already sends to whoever is near.
 */
public final class FireHelm {
	private static final String HEAT = "am2_furnace", HUE = "am2_furnace_fire", SPENT = "am2_furnace_spent", AGAIN = "am2_fire_helm_again";

	/** What is happening to one wearer. */
	private static final class Furnace {
		double heat;
		int hue, idle, star, struck, drunk, tapped = 99, breath = -1;
		boolean sneaking;
		int breathHue;
		/** Who the breath may touch, asked once. */
		final Map<Integer, Boolean> may = new HashMap<Integer, Boolean>();
	}

	private static final Map<UUID, Furnace> LIT = new HashMap<UUID, Furnace>();
	/** While the helm itself deals damage, so that its fire does not feed it nor answer to itself. */
	private static boolean own;

	// ---------------------------------------------------------------- who wears it, and what it shows

	/** Whether an item has these powers. */
	public static boolean has(ItemStack stack){
		return stack != null && (stack.getItem() instanceof ItemFireGuardianEars || stack.getItem() == ItemsCommonProxy.archmageHood);
	}

	/** The helm someone wears, or null. */
	public static ItemStack worn(Entity e){
		ItemStack stack = e instanceof EntityPlayer ? ((EntityPlayer)e).inventory.armorInventory[3] : null;
		return has(stack) ? stack : null;
	}

	/** 0..1, in tenths. */
	public static double heat(ItemStack stack){
		return stack == null || !stack.hasTagCompound() ? 0.0D : stack.stackTagCompound.getByte(HEAT) / 10.0D;
	}

	/** Which fire burns in it (FireHelmRules). */
	public static int hue(ItemStack stack){
		return stack == null || !stack.hasTagCompound() ? FireHelmRules.RED : MathHelper.clamp_int(stack.stackTagCompound.getByte(HUE), FireHelmRules.RED, FireHelmRules.STAR);
	}

	/** Whether it saved its wearer a short time ago and cannot do it yet. */
	public static boolean spent(ItemStack stack){
		return stack != null && stack.hasTagCompound() && stack.stackTagCompound.getBoolean(SPENT);
	}

	/** Written only when it changed: every write is a packet to everyone near. */
	private static void write(EntityPlayer player, ItemStack stack, Furnace f){
		// a furnace that burns at all shows it
		int tenths = f.heat <= 0 ? 0 : Math.max(1, (int)(f.heat / FireHelmRules.MOST * 10.0D + 1.0E-6D));
		boolean spent = again(player) > 0;
		NBTTagCompound tag = stack.stackTagCompound;
		if (tag == null) stack.stackTagCompound = tag = new NBTTagCompound();
		if (tag.getByte(HEAT) != tenths) tag.setByte(HEAT, (byte)tenths);
		if (tag.getByte(HUE) != f.hue) tag.setByte(HUE, (byte)f.hue);
		if (tag.getBoolean(SPENT) != spent) tag.setBoolean(SPENT, spent);
	}

	private static Furnace furnace(EntityPlayer player, ItemStack stack){
		Furnace f = LIT.get(player.getUniqueID());
		if (f == null){
			LIT.put(player.getUniqueID(), f = new Furnace());
			f.heat = heat(stack) * FireHelmRules.MOST;
			// a star does not outlive the one it burnt for
			f.hue = hue(stack) == FireHelmRules.RED ? FireHelmRules.RED : FireHelmRules.BLUE;
		}
		return f;
	}

	/** Ticks until it can save the wearer again. Kept on the player, so that a second helm does not help. */
	private static long again(EntityPlayer player){
		NBTTagCompound kept = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		long left = kept.getLong(AGAIN) - player.worldObj.getTotalWorldTime();
		// a world whose clock was turned back
		return left > FireHelmRules.REBORN_EVERY ? 0 : left;
	}

	private static void saved(EntityPlayer player){
		NBTTagCompound kept = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		kept.setLong(AGAIN, player.worldObj.getTotalWorldTime() + FireHelmRules.REBORN_EVERY);
		player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, kept);
	}

	private static void heat(EntityPlayer player, Furnace f, double by){
		f.idle = 0;
		f.heat = FireHelmRules.clamp(f.heat + by);
		if (f.hue == FireHelmRules.RED && f.heat >= FireHelmRules.MOST){
			f.hue = FireHelmRules.BLUE;
			show(player, FireShow.Great.HELM_BLUE);
			player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.fire.ignite", 1.2F, 1.2F);
		}
	}

	private static void show(EntityPlayer player, int what, double... more){
		double[] all = new double[more.length + 1];
		all[0] = what;
		System.arraycopy(more, 0, all, 1, more.length);
		EarthShow.at(player.worldObj, player.getEntityId(), FireShow.GREAT, player.posX, player.boundingBox.minY, player.posZ, all);
	}

	// ---------------------------------------------------------------- time

	@SubscribeEvent
	public void tick(TickEvent.PlayerTickEvent event){
		EntityPlayer player = event.player;
		if (event.phase != TickEvent.Phase.END || player.worldObj.isRemote || player instanceof FakePlayer) return;
		ItemStack stack = worn(player);
		if (stack == null || !player.isEntityAlive()){
			LIT.remove(player.getUniqueID());
			return;
		}
		Furnace f = furnace(player, stack);
		f.idle++;
		f.struck++;
		f.drunk++;
		if (f.star > 0) f.star--;
		if (player.isBurning()){
			if (f.drunk >= FireHelmRules.DRUNK_EVERY) drink(player, f);
			player.extinguish();
		}
		f.heat = FireHelmRules.cool(f.heat, f.hue, f.idle, player.isInWater());
		f.hue = FireHelmRules.hue(f.heat, f.hue, f.star);
		tap(player, f);
		if (f.breath >= 0) breathe(player, f);
		write(player, stack, f);
	}

	/** Out of the game: nobody's furnace is kept. What it held is on the helm. */
	@SubscribeEvent
	public void left(PlayerEvent.PlayerLoggedOutEvent event){
		LIT.remove(event.player.getUniqueID());
	}

	private static void tap(EntityPlayer player, Furnace f){
		boolean now = player.isSneaking();
		f.tapped++;
		if (now && !f.sneaking){
			// whoever flies goes down with the same key
			if (f.tapped <= FireHelmRules.TAP && !player.capabilities.isFlying && f.breath < 0 && !player.isInWater()){
				if (f.heat >= FireHelmRules.BREATH_COST) inhale(player, f);
				else player.worldObj.playSoundAtEntity(player, "random.fizz", 0.4F, 1.4F);
				f.tapped = 99;
			}else f.tapped = 0;
		}
		f.sneaking = now;
	}

	// ---------------------------------------------------------------- breath

	private static void inhale(EntityPlayer player, Furnace f){
		f.breath = 0;
		f.breathHue = f.hue;
		f.may.clear();
		if (f.star <= 0) f.heat -= FireHelmRules.BREATH_COST;
		f.idle = 0;
		show(player, FireShow.Great.HELM_BREATH, f.breathHue);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.fire.gather", 0.7F, 1.6F);
	}

	/** Where the breath comes out of someone's helm. */
	public static double[] mouth(double x, double eye, double z, double[] dir){
		return new double[]{x + dir[0] * 0.45D, eye - 0.22D + dir[1] * 0.35D, z + dir[2] * 0.45D};
	}

	private static void breathe(EntityPlayer player, Furnace f){
		int tick = f.breath++;
		if (tick >= FireHelmRules.BREATH_STOP || player.isInWater()){
			f.breath = -1;
			show(player, FireShow.Great.HELM_BREATH_END);
			return;
		}
		if (tick == FireHelmRules.BREATH_FIRE) player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.fire.breath", 1.6F, 1.25F);
		if (tick < FireHelmRules.BREATH_FIRE || (tick - FireHelmRules.BREATH_FIRE) % FireHelmRules.BREATH_EVERY != 0) return;
		Vec3 look = player.getLookVec();
		double[] dir = {look.xCoord, look.yCoord, look.zCoord}, mouth = mouth(player.posX, player.boundingBox.minY + player.getEyeHeight(), player.posZ, dir);
		double length = FireHelmRules.breathLength(f.breathHue);
		for (EntityLivingBase e : near(player, length + 2.0D)){
			if (!FireHelmRules.breathed(e.posX, e.boundingBox.minY + Math.min(e.height * 0.6D, Math.max(0.3D, mouth[1] - e.boundingBox.minY)), e.posZ, mouth, dir, length, e.width / 2.0D)) continue;
			if (!player.canEntityBeSeen(e) || !may(player, f, e)) continue;
			// it burns them where they stand: so many blows would throw them into the air
			double mx = e.motionX, my = e.motionY, mz = e.motionZ;
			burn(player, e, FireHelmRules.breathDamage(f.breathHue), 5, f.breathHue);
			e.motionX = mx + dir[0] * 0.04D;
			e.motionY = my;
			e.motionZ = mz + dir[2] * 0.04D;
		}
	}

	private static boolean may(EntityPlayer player, Furnace f, EntityLivingBase e){
		Boolean known = f.may.get(e.getEntityId());
		if (known == null) f.may.put(e.getEntityId(), known = player instanceof EntityPlayerMP && ArsenalProtect.mayHit((EntityPlayerMP)player, e) && !ArsenalProtect.tamed(e));
		return known;
	}

	private static List<EntityLivingBase> near(EntityPlayer player, double reach){
		List<EntityLivingBase> found = new ArrayList<EntityLivingBase>();
		for (Object o : player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, player.boundingBox.expand(reach, reach, reach))) if (o != player && ((EntityLivingBase)o).isEntityAlive()) found.add((EntityLivingBase)o);
		return found;
	}

	/** The helm's own fire. Every tongue of it counts, also right after another. */
	private static void burn(EntityPlayer player, EntityLivingBase e, float damage, int seconds, int hue){
		boolean before = own;
		own = true;
		try {
			// what no fire can hurt is hurt by the other two, half as much
			boolean proof = e.isPotionActive(Potion.fireResistance) && hue != FireHelmRules.RED && !(e instanceof AM2Boss);
			e.hurtResistantTime = 0;
			e.attackEntityFrom(proof ? DamageSources.causeEntityMagicDamage(player) : DamageSources.causeEntityFireDamage(player), proof ? damage / 2.0F : damage);
			if (!e.isImmuneToFire()) e.setFire(seconds);
		} finally {
			own = before;
		}
	}

	// ---------------------------------------------------------------- blows

	private static void drink(EntityPlayer player, Furnace f){
		f.drunk = 0;
		heat(player, f, FireHelmRules.DRUNK);
		player.heal(FireHelmRules.DRINK_HEALTH);
		ExtendedProperties mana = ExtendedProperties.For(player);
		if (mana != null) mana.setCurrentMana(Math.min(mana.getMaxMana(), mana.getCurrentMana() + mana.getMaxMana() * FireHelmRules.DRINK_MANA));
	}

	/** Fire does not hurt the wearer: the helm drinks it. */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void attacked(LivingAttackEvent event){
		if (!event.source.isFireDamage() || !(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		ItemStack stack = worn(player);
		if (stack == null) return;
		event.setCanceled(true);
		if (player.worldObj.isRemote || player instanceof FakePlayer) return;
		player.extinguish();
		Furnace f = furnace(player, stack);
		if (f.drunk >= FireHelmRules.DRUNK_EVERY) drink(player, f);
	}

	@SubscribeEvent
	public void hurt(LivingHurtEvent event){
		if (event.entityLiving.worldObj.isRemote || event.ammount <= 0) return;
		Entity by = event.source.getEntity();
		ItemStack stack = worn(by);
		if (stack != null && by != event.entityLiving && !(by instanceof FakePlayer)){
			EntityPlayer player = (EntityPlayer)by;
			Furnace f = furnace(player, stack);
			event.ammount *= FireHelmRules.power(f.heat, f.hue, event.source.isFireDamage());
			if (!own && f.struck >= FireHelmRules.STRUCK_EVERY){
				f.struck = 0;
				heat(player, f, FireHelmRules.STRUCK);
			}
		}
		stack = worn(event.entityLiving);
		if (stack != null && !event.source.canHarmInCreative()){
			EntityPlayer player = (EntityPlayer)event.entityLiving;
			Furnace f = furnace(player, stack);
			event.ammount *= FireHelmRules.guard(f.heat, f.hue);
			heat(player, f, FireHelmRules.HURT);
			if (!own && by instanceof EntityLivingBase && by != player && !thorns(event.source) && by.getDistanceSqToEntity(player) <= FireHelmRules.THORNS_REACH * FireHelmRules.THORNS_REACH)
				burn(player, (EntityLivingBase)by, FireHelmRules.thorns(f.hue), FireHelmRules.THORNS_BURN, f.hue);
		}
	}

	private static boolean thorns(DamageSource source){
		return source instanceof EntityDamageSource && "thorns".equals(source.damageType);
	}

	// ---------------------------------------------------------------- reborn

	/** The phoenix: whoever dies with the helm on burns back to life, once every few minutes. The void and /kill still kill. */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void died(LivingDeathEvent event){
		if (!(event.entityLiving instanceof EntityPlayer) || event.entityLiving instanceof FakePlayer || event.entityLiving.worldObj.isRemote || event.source.canHarmInCreative()) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		ItemStack stack = worn(player);
		if (stack == null || again(player) > 0) return;
		event.setCanceled(true);
		saved(player);
		player.setHealth(FireHelmRules.reborn(player.getMaxHealth()));
		player.hurtResistantTime = 40;
		player.fallDistance = 0;
		player.extinguish();
		player.setAir(300);
		for (Object o : new ArrayList<Object>((Collection<?>)player.getActivePotionEffects())){
			PotionEffect effect = (PotionEffect)o;
			Potion potion = Potion.potionTypes[effect.getPotionID()];
			if (potion != null && potion.isBadEffect) player.removePotionEffect(effect.getPotionID());
		}
		Furnace f = furnace(player, stack);
		f.star = FireHelmRules.STAR_LASTS;
		f.hue = FireHelmRules.STAR;
		f.heat = FireHelmRules.MOST;
		f.idle = 0;
		f.may.clear();
		show(player, FireShow.Great.HELM_REBORN);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.fire.burst", 3.0F, 1.0F);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.fire.roar", 2.0F, 1.25F);
		for (EntityLivingBase e : near(player, FireHelmRules.BLAST_REACH)){
			double dx = e.posX - player.posX, dz = e.posZ - player.posZ, far = Math.sqrt(e.getDistanceSqToEntity(player)), flat = Math.max(0.3D, Math.hypot(dx, dz));
			float damage = FireHelmRules.blast(far);
			if (damage <= 0 || !may(player, f, e)) continue;
			burn(player, e, damage, 8, FireHelmRules.STAR);
			if (!(e instanceof AM2Boss)) e.addVelocity(dx / flat * 1.1D, 0.45D, dz / flat * 1.1D);
		}
		write(player, stack, f);
	}
}
