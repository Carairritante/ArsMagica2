package am2.armor.earth;

import am2.bosses.earth.EarthShow;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.utility.EntityUtilities;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerFlyableFallEvent;

import java.util.List;
import java.util.UUID;

/** What the Earth Guardian's chestplate does for whoever wears it. */
public class EarthArmorPower {
	private static final AttributeModifier HEALTH = new AttributeModifier(UUID.fromString("6f0c6a3e-51d2-4c57-9a43-2f6c1b7de101"), "AM2 earth armour health", EarthArmorRules.HEALTH, 0);
	/** Two, because AMEventHandler may leave the base at minus one. It is never felt as more than one. */
	private static final AttributeModifier FIRM = new AttributeModifier(UUID.fromString("6f0c6a3e-51d2-4c57-9a43-2f6c1b7de102"), "AM2 earth armour firmness", 2.0D, 0).setSaved(false);
	/** Of the player and not of the item, so that a second chestplate does not save them again at once. */
	private static final String BLOW = "AM2EarthBlow", BLOW_AT = "AM2EarthBlowAt", REGROW = "AM2EarthRegrow", REST = "AM2EarthHeart";
	/** A wave of ours is hurting others: what it does is not a punch and breaks nobody's plates back at us. */
	private static boolean waving;

	/** The chestplate this one wears, or null. */
	public static ItemStack worn(Entity entity){
		if (!(entity instanceof EntityPlayer)) return null;
		ItemStack stack = ((EntityPlayer)entity).inventory.armorInventory[2];
		return stack != null && (stack.getItem() == ItemsCommonProxy.earthGuardianArmor || stack.getItem() == ItemsCommonProxy.archmageArmor) ? stack : null;
	}

	private static long now(Entity entity){
		return entity.worldObj.getTotalWorldTime();
	}

	/** Whether this one is diving to the ground, as either side sees it. */
	public static boolean diving(EntityPlayer player){
		return !player.onGround && !player.capabilities.isFlying && player.ridingEntity == null && !player.isInWater() && !player.handleLavaMovement() && !player.isOnLadder()
				&& EarthArmorRules.dives(player.isSneaking(), player.rotationPitch, player.fallDistance);
	}

	@SubscribeEvent
	public void update(LivingUpdateEvent event){
		if (!(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		ItemStack stack = worn(player);
		if (player.worldObj.isRemote){
			// a player moves on their own machine: this does nothing to the others that are seen there
			if (stack != null && diving(player)){
				player.motionY = Math.max(-EarthArmorRules.DIVE_SPEED, player.motionY - EarthArmorRules.DIVE_PULL);
				player.motionX *= 0.85D;
				player.motionZ *= 0.85D;
			}
			return;
		}
		int plates = stack == null ? 0 : EarthArmorState.plates(stack);
		attribute(player, SharedMonsterAttributes.maxHealth, HEALTH, stack != null);
		attribute(player, SharedMonsterAttributes.knockbackResistance, FIRM, plates > 0);
		if (stack == null){
			if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
			return;
		}
		if (player.getHealth() <= 0) return;
		NBTTagCompound data = player.getEntityData();
		int every = EarthArmorState.rage(stack, now(player)) > 0 ? EarthArmorRules.REGROW_RAGE : EarthArmorRules.REGROW, grown = data.getInteger(REGROW) + 1;
		if (grown < every){
			data.setInteger(REGROW, grown);
			return;
		}
		data.setInteger(REGROW, 0);
		if (plates < EarthArmorRules.PLATES){
			EarthArmorState.plates(stack, plates + 1);
			show(player, EarthShow.ARMOR_GROWS, player.posX, player.posY, player.posZ, 0, 0, 0);
			player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.earth.crack", 0.35F, 1.5F);
		}else if (stack.isItemDamaged()) stack.setItemDamage(Math.max(0, stack.getItemDamage() - 20));
	}

	private static void attribute(EntityPlayer player, IAttribute which, AttributeModifier modifier, boolean wanted){
		IAttributeInstance instance = player.getEntityAttribute(which);
		boolean there = instance.getModifier(modifier.getID()) != null;
		if (wanted && !there) instance.applyModifier(modifier);
		if (!wanted && there) instance.removeModifier(modifier);
	}

	// ---------------------------------------------------------------- blows

	@SubscribeEvent(priority = EventPriority.LOW)
	public void hurt(LivingHurtEvent event){
		EntityLivingBase target = event.entityLiving;
		if (target.worldObj.isRemote || event.ammount <= 0) return;
		if (!waving && event.source.getSourceOfDamage() instanceof EntityPlayer && "player".equals(event.source.getDamageType())) punch(event, (EntityPlayer)event.source.getSourceOfDamage());
		ItemStack stack = worn(target);
		if (stack == null || event.source == DamageSource.outOfWorld || event.source == DamageSource.starve || event.source == DamageSource.drown || event.source == DamageSource.inWall) return;
		EntityPlayer player = (EntityPlayer)target;
		int plates = EarthArmorState.plates(stack);
		boolean broken = EarthArmorRules.breaks(event.ammount, plates);
		event.ammount = EarthArmorRules.taken(event.ammount, plates, EarthArmorState.rage(stack, now(player)) > 0);
		if (!broken) return;
		EarthArmorState.plates(stack, plates - 1);
		player.getEntityData().setInteger(REGROW, 0);
		Entity from = event.source.getEntity();
		double dx = from == null ? 0 : from.posX - player.posX, dz = from == null ? 0 : from.posZ - player.posZ, far = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz));
		show(player, EarthShow.ARMOR_BREAKS, player.posX, player.posY + 1.0D, player.posZ, dx / far, dz / far, plates - 1);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.earth.shatter", 0.55F, 1.3F);
		if (!waving && from instanceof EntityLivingBase && from != player && !ally(player, (EntityLivingBase)from) && player.getDistanceToEntity(from) <= EarthArmorRules.SHARDS_REACH) strike(player, (EntityLivingBase)from, EarthArmorRules.SHARDS, 0.7D, 0.25D);
	}

	private static void punch(LivingHurtEvent event, EntityPlayer player){
		ItemStack stack = worn(player);
		if (stack == null || player.getCurrentEquippedItem() != null || player instanceof FakePlayer) return;
		EntityLivingBase target = event.entityLiving;
		NBTTagCompound data = player.getEntityData();
		long now = now(player);
		int blow = EarthArmorRules.blow(data.getInteger(BLOW), now - data.getLong(BLOW_AT));
		data.setInteger(BLOW, blow);
		data.setLong(BLOW_AT, now);
		boolean rage = EarthArmorState.rage(stack, now) > 0, meteor = blow == 3;
		event.ammount += EarthArmorRules.punch(blow, rage);
		double yaw = Math.toRadians(player.rotationYaw), dx = -Math.sin(yaw), dz = Math.cos(yaw);
		// the first two keep it near for the third, unless one runs into it
		push(target, dx, dz, meteor ? 2.6D : player.isSprinting() ? 2.0D : 0.35D, meteor ? 0.6D : player.isSprinting() ? 0.4D : 0.1D);
		// the domain of the Archmage strikes through here too, with pictures and sounds of its own
		if (!am2.armor.archmage.ArchmagePower.striking()){
			show(player, meteor ? EarthShow.ARMOR_METEOR : EarthShow.ARMOR_PUNCH, target.posX, target.posY, target.posZ, dx, dz, blow);
			player.worldObj.playSoundAtEntity(target, meteor ? "arsmagica2:guardian.earth.impact" : "arsmagica2:spell.cast.earth", meteor ? 0.9F : 0.5F, meteor ? 1.15F : 0.9F + 0.15F * blow);
		}
		if (meteor) wave(player, target, target.posX, target.posY, target.posZ, EarthArmorRules.METEOR_RADIUS, EarthArmorRules.METEOR_WAVE * (rage ? EarthArmorRules.RAGE_BLOWS : 1.0F), 1.1D, 0.45D);
	}

	@SubscribeEvent
	public void fall(LivingFallEvent event){
		if (event.entityLiving instanceof EntityPlayer && lands((EntityPlayer)event.entityLiving, event.distance)) event.setCanceled(true);
	}

	/** The same for those who may fly and are not flying. */
	@SubscribeEvent
	public void fall(PlayerFlyableFallEvent event){
		lands(event.entityPlayer, event.distance);
	}

	private static boolean lands(EntityPlayer player, float fallen){
		ItemStack stack = worn(player);
		if (stack == null || !EarthArmorRules.dives(player.isSneaking(), player.rotationPitch, fallen)) return false;
		if (player.worldObj.isRemote) return true;
		boolean rage = EarthArmorState.rage(stack, now(player)) > 0;
		double radius = EarthArmorRules.diveRadius(fallen);
		show(player, EarthShow.ARMOR_LANDS, player.posX, player.posY, player.posZ, radius, 0, fallen);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.earth.impact", 1.4F, 0.85F);
		wave(player, null, player.posX, player.posY, player.posZ, radius, EarthArmorRules.dive(fallen, rage), 1.0D, 0.75D);
		return true;
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void death(LivingDeathEvent event){
		ItemStack stack = worn(event.entityLiving);
		if (stack == null || event.entityLiving.worldObj.isRemote || event.source == DamageSource.outOfWorld) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		long now = now(player);
		if (EarthArmorState.rest(stack, now) > 0 || EarthArmorRules.left(player.getEntityData().getLong(REST), now, EarthArmorRules.HEART_REST) > 0) return;
		event.setCanceled(true);
		player.getEntityData().setLong(REST, now + EarthArmorRules.HEART_REST);
		EarthArmorState.awake(stack, now);
		EarthArmorState.plates(stack, EarthArmorRules.PLATES);
		player.setHealth(player.getMaxHealth() * EarthArmorRules.HEART_HEALTH);
		player.hurtResistantTime = 40;
		player.extinguish();
		player.fallDistance = 0;
		player.removePotionEffect(Potion.poison.id);
		player.removePotionEffect(Potion.wither.id);
		player.addChatMessage(new ChatComponentTranslation("am2.armor.earth.wakes"));
		show(player, EarthShow.ARMOR_WAKES, player.posX, player.posY, player.posZ, 0, 0, 0);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.earth.roar", 1.0F, 1.2F);
		wave(player, null, player.posX, player.posY, player.posZ, EarthArmorRules.HEART_RADIUS, EarthArmorRules.HEART_WAVE, 1.6D, 0.6D);
	}

	// ---------------------------------------------------------------- others

	/** Hurts the enemies around a point and throws them away from it. Animals and villagers are left alone. */
	private static void wave(EntityPlayer player, EntityLivingBase except, double x, double y, double z, double radius, float most, double speed, double up){
		List<?> near = player.worldObj.getEntitiesWithinAABBExcludingEntity(player, player.boundingBox.getOffsetBoundingBox(x - player.posX, y - player.posY, z - player.posZ).expand(radius, 2.5D, radius));
		for (Object o : near){
			if (o == except || !(o instanceof EntityLivingBase) || !enemy(player, (EntityLivingBase)o)) continue;
			EntityLivingBase e = (EntityLivingBase)o;
			float felt = EarthArmorRules.felt(Math.max(0.0D, Math.hypot(e.posX - x, e.posZ - z) - e.width / 2), radius);
			if (felt > 0) strike(player, e, most * felt, speed * felt, up * felt);
		}
	}

	private static void strike(EntityPlayer player, EntityLivingBase target, float amount, double speed, double up){
		boolean before = waving;
		waving = true;
		try {
			if (!target.attackEntityFrom(DamageSource.causePlayerDamage(player), amount)) return;
		} finally {
			waving = before;
		}
		double dx = target.posX - player.posX, dz = target.posZ - player.posZ, far = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz));
		push(target, dx / far, dz / far, speed, up);
	}

	private static void push(EntityLivingBase target, double dx, double dz, double speed, double up){
		double held = 1.0D - Math.min(1.0D, Math.max(0.0D, target.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).getAttributeValue()));
		if (held <= 0) return;
		if (target instanceof EntityPlayer) AMNetHandler.INSTANCE.sendVelocityAddPacket(target.worldObj, target, dx * speed * held, up * held, dz * speed * held);
		else target.addVelocity(dx * speed * held, up * held, dz * speed * held);
	}

	private static boolean enemy(EntityPlayer player, EntityLivingBase e){
		if (e.isDead || e.getHealth() <= 0 || ally(player, e)) return false;
		if (e instanceof EntityPlayer) return player instanceof EntityPlayerMP && ((EntityPlayerMP)player).mcServer.isPVPEnabled() && player.canAttackPlayer((EntityPlayer)e);
		return e instanceof IMob || e instanceof EntityLiving && ((EntityLiving)e).getAttackTarget() == player;
	}

	private static boolean ally(EntityPlayer player, EntityLivingBase e){
		return e instanceof IEntityOwnable && ((IEntityOwnable)e).getOwner() == player || EntityUtilities.isSummon(e) && EntityUtilities.getOwner(e) == player.getEntityId() || player.isOnSameTeam(e);
	}

	private static void show(EntityPlayer player, int what, double x, double y, double z, double a, double b, double c){
		ItemStack stack = worn(player);
		EarthShow.at(player.worldObj, player.getEntityId(), EarthShow.ARMOR, x, y, z, what, a, b, c, stack != null && EarthArmorState.rage(stack, now(player)) > 0 ? 1 : 0);
	}
}
