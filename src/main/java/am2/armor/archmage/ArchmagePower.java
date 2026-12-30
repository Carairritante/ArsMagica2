package am2.armor.archmage;

import am2.api.events.ManaCostEvent;
import am2.api.events.SpellCastingEvent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.AM2Boss;
import am2.damage.DamageSources;
import am2.playerextensions.ExtendedProperties;
import am2.utility.EntityUtilities;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the armour of the Archmage does, on the server. Every piece has all the powers of the Guardian's piece it was made
 * from (FireHelm, EarthArmorPower, TideOrbs and EnderBoots accept it) and more of its own. The whole set has two: four
 * spells light its stones and make the next ones supreme, and with a key he opens his domain.
 */
public final class ArchmagePower {
	/** Saved with the player: the time of the world when each can be used again. */
	private static final String DOMAIN = "am2ArchmageDomain";

	private static final class State {
		int lit, supreme;
		long stoneAt = -100, guardAt = -100, dressAt = -200;
		boolean dressed;
		/** Of his domain: where it is, how long it still lasts and how many blows it has struck. */
		double x, y, z;
		int domain, blows, dimension;
	}

	private static final Map<UUID, State> STATES = new HashMap<UUID, State>();
	/** While his domain strikes: that is not a blow of his hand. */
	private static boolean striking;

	public static boolean striking(){
		return striking;
	}

	private static void strike(EntityLivingBase e, DamageSource source, float damage){
		striking = true;
		try {
			e.attackEntityFrom(source, damage);
		} finally {
			striking = false;
		}
	}

	private static State of(EntityPlayer player){
		State s = STATES.get(player.getUniqueID());
		if (s == null) STATES.put(player.getUniqueID(), s = new State());
		return s;
	}

	private static boolean server(Entity e){
		return e != null && e.worldObj != null && !e.worldObj.isRemote;
	}

	private static long time(Entity e){
		return MinecraftServer.getServer().worldServers[0].getTotalWorldTime();
	}

	/** Ticks until something saved with the player can be used again. */
	private static int left(EntityPlayer player, String what, int most){
		NBTTagCompound kept = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		// a clock that was set back must not lock it for ever
		return (int)Math.max(0, Math.min(most, kept.getLong(what) - time(player)));
	}

	private static void again(EntityPlayer player, String what, int ticks){
		NBTTagCompound data = player.getEntityData(), kept = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		kept.setLong(what, time(player) + ticks);
		data.setTag(EntityPlayer.PERSISTED_NBT_TAG, kept);
	}

	// ---------------------------------------------------------------- spells

	/** How much stronger the spells of someone in the whole set are. */
	public static float spells(EntityPlayer player){
		return ArchmageRules.SPELLS * (server(player) && of(player).supreme > 0 ? ArchmageRules.SUPREME_SPELLS : 1.0F);
	}

	@SubscribeEvent
	public void cost(ManaCostEvent event){
		if (!ArchmageRules.wears(event.caster, ArchmageRules.LEGGINGS)) return;
		event.manaCost *= ArchmageRules.MANA;
		event.burnout *= ArchmageRules.BURNOUT;
	}

	@SubscribeEvent
	public void cast(SpellCastingEvent.Post event){
		if (event.castResult != SpellCastResult.SUCCESS || !(event.caster instanceof EntityPlayerMP) || !server(event.caster) || !ArchmageRules.full(event.caster)) return;
		EntityPlayer player = (EntityPlayer)event.caster;
		State s = of(player);
		if (s.supreme > 0 || time(player) - s.stoneAt < ArchmageRules.STONE_EVERY) return;
		s.stoneAt = time(player);
		if (++s.lit >= ArchmageRules.STONES){
			s.lit = 0;
			s.supreme = ArchmageRules.SUPREME;
			ArchmageShow.send(player, ArchmageShow.SUPREME, player.posX, player.posY, player.posZ);
			sound(player, "archmage.supreme", 1.6F, 1.0F);
			sound(player, "archmage.supreme_hum", 0.8F, 1.0F);
		}else {
			ArchmageShow.send(player, ArchmageShow.STONE, player.posX, player.posY, player.posZ, s.lit - 1);
			sound(player, "archmage.stone" + s.lit, 0.8F, 1.0F);
		}
		tell(player, s);
	}

	// ---------------------------------------------------------------- blows

	/** Inside his domain he takes half. Every blow that comes through is seen and heard on the whole set. */
	@SubscribeEvent(priority = EventPriority.LOW)
	public void hurt(LivingHurtEvent event){
		if (!(event.entityLiving instanceof EntityPlayer) || !server(event.entityLiving) || event.source.canHarmInCreative()) return;
		State s = STATES.get(((EntityPlayer)event.entityLiving).getUniqueID());
		if (s == null) return;
		if (s.domain > 0 && inside(s, event.entityLiving)) event.ammount *= ArchmageRules.DOMAIN_SHELTER;
		if (s.dressed && event.ammount >= ArchmageRules.GUARD_LEAST && time(event.entityLiving) - s.guardAt >= ArchmageRules.GUARD_EVERY) guard((EntityPlayer)event.entityLiving, s, event.source);
	}

	/** Only a picture and a sound: what the armour holds back is in its numbers. */
	private static void guard(EntityPlayer player, State s, DamageSource source){
		Entity from = source.getSourceOfDamage() != null ? source.getSourceOfDamage() : source.getEntity();
		if (from == null || from == player) return;
		s.guardAt = time(player);
		ArchmageShow.send(player, ArchmageShow.GUARD, player.posX, player.posY, player.posZ, from.posX - player.posX, from.posZ - player.posZ);
		sound(player, "archmage.guard", 0.6F, 0.95F + 0.1F * player.getRNG().nextFloat());
	}

	// ---------------------------------------------------------------- the domain

	/** From the key of whoever wears the set. */
	public static void open(EntityPlayerMP player){
		State s = of(player);
		if (player.isDead || player.getHealth() <= 0 || !ArchmageRules.full(player) || s.domain > 0 || left(player, DOMAIN, ArchmageRules.DOMAIN_AGAIN) > 0) return;
		again(player, DOMAIN, ArchmageRules.DOMAIN_AGAIN);
		s.domain = ArchmageRules.DOMAIN;
		s.blows = 0;
		s.x = player.posX;
		s.y = player.posY;
		s.z = player.posZ;
		s.dimension = player.dimension;
		for (EntityLivingBase e : near(player, s.x, s.y, s.z, ArchmageRules.DOMAIN_REACH, ArchmageRules.DOMAIN_HIGH)){
			if (e instanceof AM2Boss) continue;
			e.motionY = 0.75D;
			e.velocityChanged = true;
		}
		ArchmageShow.send(player, ArchmageShow.DOMAIN, s.x, s.y, s.z, ArchmageRules.DOMAIN);
		sound(player, "archmage.domain", 2.5F, 1.0F);
		// it stays where the domain is, whatever he does
		player.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:archmage.domain_hum", 1.2F, 1.0F);
		tell(player, s);
	}

	private static boolean inside(State s, EntityLivingBase e){
		double dx = e.posX - s.x, dz = e.posZ - s.z;
		return e.dimension == s.dimension && dx * dx + dz * dz < ArchmageRules.DOMAIN_REACH * ArchmageRules.DOMAIN_REACH && Math.abs(e.posY - s.y) < ArchmageRules.DOMAIN_HIGH;
	}

	/** Its end is heard gathering before it is seen. */
	private static void close(EntityPlayer player, State s){
		player.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:archmage.domain_close", 2.2F, 1.0F);
	}

	private static void domain(EntityPlayer player, State s){
		int age = ArchmageRules.DOMAIN - s.domain--;
		if (s.domain == ArchmageRules.DOMAIN_CLOSE && player.dimension == s.dimension) close(player, s);
		if (inside(s, player)){
			ExtendedProperties props = ExtendedProperties.For(player);
			if (age % 10 == 0) props.setCurrentMana(Math.min(props.getMaxMana(), props.getCurrentMana() + props.getMaxMana() * ArchmageRules.DOMAIN_MANA));
		}
		if (player.dimension != s.dimension || age < ArchmageRules.DOMAIN_FIRST || (age - ArchmageRules.DOMAIN_FIRST) % ArchmageRules.DOMAIN_EVERY != 0) return;
		int stone = ArchmageRules.stone(s.blows++), struck = 0;
		for (EntityLivingBase e : near(player, s.x, s.y, s.z, ArchmageRules.DOMAIN_REACH, ArchmageRules.DOMAIN_HIGH)){
			if (++struck > ArchmageRules.DOMAIN_MOST) break;
			boolean guardian = e instanceof AM2Boss;
			if (!guardian) e.hurtResistantTime = 0;
			DamageSource source = stone == 0 ? DamageSources.causeEntityFireDamage(player) : stone == 1 ? DamageSources.causeEntityPhysicalDamage(player) : stone == 2 ? DamageSources.causeEntityFrostDamage(player) : DamageSources.causeEntityMagicDamage(player);
			double vx = e.motionX, vz = e.motionZ;
			strike(e, source, ArchmageRules.domainDamage(e.getMaxHealth(), guardian));
			if (!guardian){
				// a blow from above pushes nobody out of the domain
				e.motionX = vx;
				e.motionZ = vz;
				if (stone == 0) e.setFire(6);
				if (stone == 1) e.motionY = 0.5D;
				if (stone == 2) e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 3));
				// the end draws them in
				if (stone == 3) push(e, s.x, s.z, -0.7D, 0.15D);
				e.velocityChanged = true;
			}
			ArchmageShow.send(player, ArchmageShow.BLOW, e.posX, e.posY, e.posZ, stone, e.height);
		}
		if (struck > 0) player.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:archmage." + new String[]{"fire", "earth", "tide", "end"}[stone], 1.6F, 0.96F + 0.08F * player.getRNG().nextFloat());
	}

	// ---------------------------------------------------------------- each tick

	@SubscribeEvent
	public void tick(TickEvent.PlayerTickEvent event){
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
		State s = STATES.get(event.player.getUniqueID());
		boolean full = ArchmageRules.full(event.player);
		if (s == null){
			if (!full) return;
			s = of(event.player);
		}
		if (s.domain > 0){
			if (event.player.isDead || event.player.getHealth() <= 0){
				if (s.domain > ArchmageRules.DOMAIN_CLOSE && event.player.dimension == s.dimension){
					ArchmageShow.send(event.player, ArchmageShow.SHUT, s.x, s.y, s.z);
					close(event.player, s);
				}
				s.domain = 0;
			}else domain(event.player, s);
		}
		if (full != s.dressed){
			s.dressed = full;
			// not for whoever only comes back into the world with it on
			if (full && event.player.ticksExisted > 40 && time(event.player) - s.dressAt > ArchmageRules.DRESS_EVERY){
				s.dressAt = time(event.player);
				ArchmageShow.send(event.player, ArchmageShow.DRESS, event.player.posX, event.player.posY, event.player.posZ);
				sound(event.player, "archmage.dress", 1.2F, 1.0F);
			}
		}
		if (s.supreme > 0 && --s.supreme == 0){
			tell(event.player, s);
			if (full){
				ArchmageShow.send(event.player, ArchmageShow.EASE, event.player.posX, event.player.posY, event.player.posZ);
				sound(event.player, "archmage.supreme_end", 0.9F, 1.0F);
			}
		}
		if (!full && (s.lit > 0 || s.supreme > 0)){
			s.lit = s.supreme = 0;
			tell(event.player, s);
		}
		// for whoever came near meanwhile, and for his own screen
		if (full && event.player.ticksExisted % 40 == 0) tell(event.player, s);
	}

	private static void tell(EntityPlayer player, State s){
		ArchmageShow.send(player, ArchmageShow.STATE, player.posX, player.posY, player.posZ, s.lit, s.supreme, left(player, DOMAIN, ArchmageRules.DOMAIN_AGAIN));
	}

	/** The old robe wrote its resistance to knockback over the player's own, and every other blow wrote a wrong one. */
	@SubscribeEvent
	public void joined(PlayerEvent.PlayerLoggedInEvent event){
		IAttributeInstance knockback = event.player.getEntityAttribute(SharedMonsterAttributes.knockbackResistance);
		if (knockback != null && (knockback.getBaseValue() == 1.0D || knockback.getBaseValue() < 0)) knockback.setBaseValue(0);
	}

	@SubscribeEvent
	public void left(PlayerEvent.PlayerLoggedOutEvent event){
		STATES.remove(event.player.getUniqueID());
	}

	// ---------------------------------------------------------------- whom it strikes

	/** Creatures that are, or could be, against him: never his own, never one that is only passing by. */
	private static List<EntityLivingBase> near(EntityPlayer player, double x, double y, double z, double reach, double high){
		@SuppressWarnings("unchecked")
		List<EntityLivingBase> all = player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - reach, y - high, z - reach, x + reach, y + high, z + reach));
		for (Iterator<EntityLivingBase> it = all.iterator(); it.hasNext(); ){
			EntityLivingBase e = it.next();
			double dx = e.posX - x, dz = e.posZ - z;
			if (dx * dx + dz * dz > reach * reach || !against(player, e)) it.remove();
		}
		return all;
	}

	private static boolean against(EntityPlayer player, EntityLivingBase e){
		if (e == player || e.isDead || e.getHealth() <= 0) return false;
		if (e instanceof EntityPlayer) return player.canAttackPlayer((EntityPlayer)e) && !((EntityPlayer)e).capabilities.disableDamage && MinecraftServer.getServer().isPVPEnabled();
		if (e instanceof IEntityOwnable && ((IEntityOwnable)e).getOwner() == player) return false;
		if (EntityUtilities.isSummon(e) && EntityUtilities.getOwner(e) == player.getEntityId()) return false;
		return e instanceof IMob || e instanceof AM2Boss || e instanceof EntityLiving && ((EntityLiving)e).getAttackTarget() == player;
	}

	private static void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, far = Math.max(0.3D, MathHelper.sqrt_double(dx * dx + dz * dz));
		e.motionX += dx / far * away;
		e.motionZ += dz / far * away;
		e.motionY += up;
		e.velocityChanged = true;
	}

	private static void sound(EntityPlayer player, String name, float loud, float pitch){
		player.worldObj.playSoundAtEntity(player, "arsmagica2:" + name, loud, pitch);
	}
}
