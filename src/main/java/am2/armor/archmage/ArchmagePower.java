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
 * What the armour of the Archmage does, on the server. Every piece has a power of its own, and the whole set has three:
 * four spells light its stones and make the next ones supreme, a mortal blow lets him rise from the ashes, and with a
 * key he opens his domain.
 */
public final class ArchmagePower {
	/** Saved with the player: the time of the world when each can be used again. */
	private static final String REBIRTH = "am2ArchmageRebirth", DOMAIN = "am2ArchmageDomain";

	private static final class State {
		int lit, supreme, safe;
		long stoneAt = -100, stepAt = -100, burnAt = -100;
		/** Of his domain: where it is, how long it still lasts and how many blows it has struck. */
		double x, y, z;
		int domain, blows, dimension;
	}

	private static final Map<UUID, State> STATES = new HashMap<UUID, State>();
	/** A blow in answer to a blow is not answered. */
	private static boolean answering;
	/** While his domain, his fire or his rebirth strikes: that is not a blow of his hand. */
	private static boolean striking;

	public static boolean striking(){
		return striking || answering;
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
			sound(player, "guardian.arcane.burst", 1.4F, 1.25F);
		}else sound(player, "guardian.arcane.rune", 0.7F, 0.9F + 0.15F * s.lit);
		tell(player, s);
	}

	// ---------------------------------------------------------------- blows

	@SubscribeEvent(priority = EventPriority.HIGH)
	public void attacked(LivingAttackEvent event){
		if (!(event.entityLiving instanceof EntityPlayer) || !server(event.entityLiving)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		if (event.source.canHarmInCreative()) return;
		State s = of(player);
		if (s.safe > 0){
			event.setCanceled(true);
			return;
		}
		Entity from = event.source.getEntity();
		if (from == null || from == player || !ArchmageRules.wears(player, ArchmageRules.BOOTS)) return;
		if (player.hurtResistantTime > player.maxHurtResistantTime / 2 || time(player) - s.stepAt < ArchmageRules.STEP_EVERY || player.getRNG().nextFloat() >= ArchmageRules.STEP_CHANCE) return;
		s.stepAt = time(player);
		event.setCanceled(true);
		double dx = from.posX - player.posX, dz = from.posZ - player.posZ, far = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz)), side = player.getRNG().nextBoolean() ? 1 : -1;
		ArchmageShow.send(player, ArchmageShow.STEP, player.posX, player.posY, player.posZ, -dz / far * side, dx / far * side);
		sound(player, "guardian.arcane.veil", 0.8F, 1.6F);
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public void hurt(LivingHurtEvent event){
		if (!server(event.entityLiving)) return;
		Entity from = event.source.getEntity();
		if (from instanceof EntityPlayer && from != event.entityLiving && ArchmageRules.wears((EntityPlayer)from, ArchmageRules.HOOD) && !answering){
			if (event.entityLiving.isBurning()) event.ammount *= ArchmageRules.BURNING;
			event.entityLiving.setFire(ArchmageRules.IGNITE_SECONDS);
		}
		if (!(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		State s = of(player);
		if (s.domain > 0 && inside(s, player)) event.ammount *= ArchmageRules.DOMAIN_SHELTER;
		if (!answering && from instanceof EntityLivingBase && from != player && ArchmageRules.wears(player, ArchmageRules.HOOD) && time(player) - s.burnAt >= ArchmageRules.RETALIATION_EVERY){
			s.burnAt = time(player);
			answering = true;
			try {
				from.attackEntityFrom(DamageSources.causeEntityFireDamage(player), ArchmageRules.RETALIATION);
				from.setFire(8);
			} finally {
				answering = false;
			}
		}
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void death(LivingDeathEvent event){
		if (!(event.entityLiving instanceof EntityPlayerMP) || event.source.canHarmInCreative() || !ArchmageRules.full(event.entityLiving)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		if (left(player, REBIRTH, ArchmageRules.REBIRTH_EVERY) > 0) return;
		event.setCanceled(true);
		again(player, REBIRTH, ArchmageRules.REBIRTH_EVERY);
		State s = of(player);
		s.safe = ArchmageRules.REBIRTH_SAFE;
		player.isDead = false;
		player.deathTime = 0;
		player.setHealth(Math.max(1.0F, player.getMaxHealth() * ArchmageRules.REBIRTH_LIFE));
		player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), ArchmageRules.SHELL / 2));
		player.extinguish();
		for (Object o : player.getActivePotionEffects().toArray()){
			int id = ((PotionEffect)o).getPotionID();
			if (id == Potion.poison.id || id == Potion.wither.id || id == Potion.moveSlowdown.id || id == Potion.weakness.id || id == Potion.blindness.id) player.removePotionEffect(id);
		}
		for (EntityLivingBase e : near(player, player.posX, player.posY, player.posZ, ArchmageRules.REBIRTH_REACH, ArchmageRules.REBIRTH_REACH)){
			e.hurtResistantTime = 0;
			strike(e, DamageSources.causeEntityFireDamage(player), ArchmageRules.REBIRTH_FIRE);
			e.setFire(8);
			if (!(e instanceof AM2Boss)) push(e, player.posX, player.posZ, 1.3D, 0.55D);
		}
		ArchmageShow.send(player, ArchmageShow.REBIRTH, player.posX, player.posY, player.posZ);
		sound(player, "guardian.fire.phoenix", 2.5F, 1.0F);
		tell(player, s);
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
		sound(player, "guardian.arcane.domain", 2.5F, 1.1F);
		tell(player, s);
	}

	private static boolean inside(State s, EntityLivingBase e){
		double dx = e.posX - s.x, dz = e.posZ - s.z;
		return e.dimension == s.dimension && dx * dx + dz * dz < ArchmageRules.DOMAIN_REACH * ArchmageRules.DOMAIN_REACH && Math.abs(e.posY - s.y) < ArchmageRules.DOMAIN_HIGH;
	}

	private static void domain(EntityPlayer player, State s){
		int age = ArchmageRules.DOMAIN - s.domain--;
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
		if (struck > 0) player.worldObj.playSoundEffect(s.x, s.y, s.z, "arsmagica2:guardian." + new String[]{"fire.hit", "earth.impact", "arcane.lance", "arcane.hit"}[stone], 1.6F, 1.1F);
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
		if (s.safe > 0) s.safe--;
		if (s.domain > 0){
			if (event.player.isDead || event.player.getHealth() <= 0) s.domain = 0;
			else domain(event.player, s);
		}
		if (s.supreme > 0 && --s.supreme == 0) tell(event.player, s);
		if (!full && (s.lit > 0 || s.supreme > 0)){
			s.lit = s.supreme = 0;
			tell(event.player, s);
		}
		// for whoever came near meanwhile, and for his own screen
		if (full && event.player.ticksExisted % 40 == 0) tell(event.player, s);
	}

	private static void tell(EntityPlayer player, State s){
		ArchmageShow.send(player, ArchmageShow.STATE, player.posX, player.posY, player.posZ, s.lit, s.supreme, left(player, DOMAIN, ArchmageRules.DOMAIN_AGAIN), left(player, REBIRTH, ArchmageRules.REBIRTH_EVERY));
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
