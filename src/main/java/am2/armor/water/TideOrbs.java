package am2.armor.water;

import am2.bosses.water.WaterShow;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellImmunity;
import am2.spell.SpellUtils;
import am2.spell.slash.SlashTargets;
import am2.utility.EntityUtilities;
import am2.api.events.ManaCostEvent;
import am2.api.spell.enums.Affinity;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * What the Water Orbs do for who wears them. The drops and the rests are kept on the item, so everyone sees them and
 * they stay after leaving. Water breathing and standing still in a current are in AffinityHelper.
 */
public final class TideOrbs{
	private static final String ORBS = "TideOrbs", DUE = "TideDue", REBORN = "TideReborn", COPY = "TideCopy";
	private static final UUID LIFE = UUID.fromString("6f7a1c0e-4b52-4d0c-9a3e-7f2b8d1e5a42");

	/** What only matters while it happens. */
	private static final class State{
		int seen, sprinted = -100, surfed = -100, safe = -100;
		boolean sneaking;
		double dx, dz;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	private final Map<EntityPlayer, State> states = new WeakHashMap<EntityPlayer, State>();

	/** The piece on the legs when it has these powers, or null. */
	public static ItemStack worn(EntityLivingBase who){
		if (!(who instanceof EntityPlayer)) return null;
		ItemStack legs = ((EntityPlayer)who).inventory.armorInventory[1];
		return legs != null && (legs.getItem() == ItemsCommonProxy.waterGuardianOrbs || legs.getItem() == ItemsCommonProxy.archmageLeggings) ? legs : null;
	}

	/** How many drops it has. */
	public static int orbs(ItemStack stack){
		return stack.hasTagCompound() && stack.getTagCompound().hasKey(ORBS) ? Math.max(0, Math.min(TideRules.ORBS, stack.getTagCompound().getInteger(ORBS))) : TideRules.ORBS;
	}

	/** Whether Body of Water would save its wearer now. */
	public static boolean ready(ItemStack stack, World world){
		return rested(stack, REBORN, TideRules.REBORN, world.getTotalWorldTime());
	}

	private static boolean rested(ItemStack stack, String key, int rest, long now){
		if (!stack.hasTagCompound() || !stack.getTagCompound().hasKey(key)) return true;
		long at = stack.getTagCompound().getLong(key);
		// a time that is too far ahead is of another world's clock
		return now >= at || at > now + rest;
	}

	private static NBTTagCompound tag(ItemStack stack){
		if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		return stack.getTagCompound();
	}

	private static void orbs(ItemStack stack, int orbs, long due){
		tag(stack).setInteger(ORBS, orbs);
		tag(stack).setLong(DUE, due);
	}

	/** Takes one drop. False when there is none. */
	private static boolean spend(EntityPlayer p, ItemStack stack){
		int had = orbs(stack);
		if (had <= 0) return false;
		long now = p.worldObj.getTotalWorldTime();
		orbs(stack, had - 1, TideRules.due(had, tag(stack).getLong(DUE), now));
		return true;
	}

	private State state(EntityPlayer p){
		State s = states.get(p);
		// who comes back from death has the same number, and a new age
		if (s == null || p.ticksExisted < s.seen) states.put(p, s = new State());
		s.seen = p.ticksExisted;
		return s;
	}

	private static void sound(Entity at, String name, float volume, float pitch){
		at.worldObj.playSoundAtEntity(at, "arsmagica2:guardian.water." + name, volume, pitch);
	}

	// ---------------------------------------------------------------- every tick

	@SubscribeEvent
	public void tick(LivingUpdateEvent event){
		if (!(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer)event.entityLiving;
		ItemStack legs = worn(p);
		if (p.worldObj.isRemote) return;
		life(p, legs != null && p.getHealth() > 0);
		if (legs == null || p.getHealth() <= 0) return;
		State s = state(p);
		long now = p.worldObj.getTotalWorldTime();
		boolean wet = p.isWet();
		if (standsOver(p) != null) p.fallDistance = 0;
		if (p.isBurning()) p.extinguish();
		if (wet && p.ticksExisted % TideRules.HEAL_EVERY == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1);
		int had = orbs(legs);
		if (had < TideRules.ORBS){
			long due = tag(legs).getLong(DUE);
			if (due > now + TideRules.BACK || wet && due > now + TideRules.BACK_WET) tag(legs).setLong(DUE, due = now + (wet ? TideRules.BACK_WET : TideRules.BACK));
			int orbs = TideRules.orbs(had, due, now);
			if (orbs != had){
				orbs(legs, orbs, now + (wet ? TideRules.BACK_WET : TideRules.BACK));
				WaterShow.send(p, WaterShow.ORB_BACK, p.posX, p.posY, p.posZ);
				if (orbs == TideRules.ORBS) sound(p, "drank", 0.25F, 1.6F);
			}
		}
		if (p.isSprinting()) s.sprinted = p.ticksExisted;
		if (p.isSneaking() && !s.sneaking && p.ticksExisted - s.sprinted <= TideRules.SPRINTED && !p.onGround && !p.capabilities.isFlying && !p.isRiding() && p.ticksExisted - s.surfed >= TideRules.SURF_AGAIN && spend(p, legs)) surf(p, s);
		s.sneaking = p.isSneaking();
		if (p.ticksExisted - s.surfed < TideRules.SURF) sweep(p, s);
	}

	private static void life(EntityPlayer p, boolean worn){
		IAttributeInstance life = p.getEntityAttribute(SharedMonsterAttributes.maxHealth);
		boolean has = life.getModifier(LIFE) != null;
		// kept with the player, or the hearts it gives would be empty after coming back
		if (worn && !has) life.applyModifier(new AttributeModifier(LIFE, "Water Orbs", TideRules.LIFE, 0));
		else if (!worn && has){
			life.removeModifier(life.getModifier(LIFE));
			if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
		}
	}

	// ---------------------------------------------------------------- on the water

	/** The height of the still water its feet are over, or null. Whoever swims, flies or rides stands over nothing. */
	public static Double standsOver(EntityPlayer p){
		if (p.capabilities.isFlying || p.isRiding() || p.isInsideOfMaterial(Material.water) || ExtendedProperties.For(p).getIsFlipped()) return null;
		int x = MathHelper.floor_double(p.posX), z = MathHelper.floor_double(p.posZ);
		double feet = p.boundingBox.minY;
		for (int y = MathHelper.floor_double(feet + 0.3D); y >= MathHelper.floor_double(feet - 0.4D + Math.min(0, p.motionY)); y--){
			if (y < 0 || !p.worldObj.blockExists(x, y, z)) return null;
			Material here = p.worldObj.getBlock(x, y, z).getMaterial();
			if (here == Material.water && p.worldObj.getBlockMetadata(x, y, z) == 0 && p.worldObj.getBlock(x, y + 1, z).getMaterial() != Material.water) return y + 1.0D;
			if (here.blocksMovement()) return null;
		}
		return null;
	}

	@SubscribeEvent
	public void dig(BreakSpeed event){
		EntityPlayer p = event.entityPlayer;
		if (worn(p) == null || !p.isInsideOfMaterial(Material.water)) return;
		// what water takes away
		if (!net.minecraft.enchantment.EnchantmentHelper.getAquaAffinityModifier(p)) event.newSpeed *= 5;
		if (!p.onGround) event.newSpeed *= 5;
	}

	@SubscribeEvent
	public void mana(ManaCostEvent event){
		if (worn(event.caster) == null || event.spell == null) return;
		Float water = SpellUtils.instance.AffinityFor(event.spell).get(Affinity.WATER);
		if (water != null && water > 0) event.manaCost *= TideRules.MANA;
	}

	// ---------------------------------------------------------------- the step

	private static void surf(EntityPlayer p, State s){
		double yaw = Math.toRadians(p.rotationYaw);
		s.dx = -Math.sin(yaw);
		s.dz = Math.cos(yaw);
		s.surfed = p.ticksExisted;
		s.hit.clear();
		p.motionX = s.dx * TideRules.SURF_SPEED;
		p.motionY = TideRules.SURF_UP;
		p.motionZ = s.dz * TideRules.SURF_SPEED;
		p.fallDistance = 0;
		if (p instanceof EntityPlayerMP) ((EntityPlayerMP)p).playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(p));
		WaterShow.send(p, WaterShow.SURF, p.posX, p.posY, p.posZ, s.dx, s.dz);
		sound(p, "wave", 0.8F, 1.35F);
	}

	private static void sweep(EntityPlayer p, State s){
		p.fallDistance = 0;
		for (EntityLivingBase e : near(p, p, TideRules.SURF_REACH)){
			if (!s.hit.add(e.getEntityId()) || !mayHurt(p, e)) continue;
			strike(p, e, TideRules.SURF_HIT);
			double side = (e.posX - p.posX) * -s.dz + (e.posZ - p.posZ) * s.dx;
			side = side < 0 ? -0.55D : 0.55D;
			push(e, s.dx * 0.9D - s.dz * side, 0.55D, s.dz * 0.9D + s.dx * side);
			WaterShow.send(e, WaterShow.SPLASH, e.posX, e.posY, e.posZ, 0x4FC3FF, 1);
		}
	}

	@SuppressWarnings("unchecked")
	static List<EntityLivingBase> near(Entity at, Entity not, double reach){
		return at.worldObj.getEntitiesWithinAABBExcludingEntity(not, at.boundingBox.expand(reach, reach * 0.7D, reach), new net.minecraft.command.IEntitySelector(){
			@Override
			public boolean isEntityApplicable(Entity e){
				return e instanceof EntityLivingBase && e.isEntityAlive() && !(e instanceof EntityWaterCopy);
			}
		});
	}

	/** Not the wearer's own, not pets, and not animals and villagers that only stand there. */
	static boolean mayHurt(EntityPlayer p, EntityLivingBase e){
		if (e == p || p.isOnSameTeam(e) || SlashTargets.tamed(e) || e instanceof EntityAgeable || SpellImmunity.protects(e)) return false;
		if (EntityUtilities.isSummon(e) && EntityUtilities.getOwner(e) == p.getEntityId()) return false;
		if (e instanceof EntityPlayer){
			MinecraftServer server = MinecraftServer.getServer();
			if (server == null || !server.isPVPEnabled() || !p.canAttackPlayer((EntityPlayer)e)) return false;
		}
		// places that are someone's say no through this
		return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(p, e));
	}

	static void strike(EntityPlayer p, EntityLivingBase e, float amount){
		e.extinguish();
		e.attackEntityFrom(DamageSources.causeEntityDrownDamage(p), amount);
	}

	static void push(EntityLivingBase e, double x, double y, double z){
		double left = 1 - Math.min(1, e.getEntityAttribute(SharedMonsterAttributes.knockbackResistance).getAttributeValue());
		if (left <= 0) return;
		e.motionX = x * left;
		e.motionY = y * left;
		e.motionZ = z * left;
		e.velocityChanged = true;
	}

	// ---------------------------------------------------------------- blows

	private static boolean absolute(DamageSource source){
		return source.canHarmInCreative() || source.isDamageAbsolute() || source == DamageSource.starve;
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public void struck(LivingAttackEvent event){
		if (event.entityLiving.worldObj.isRemote || absolute(event.source) || worn(event.entityLiving) == null) return;
		State s = state((EntityPlayer)event.entityLiving);
		int now = event.entityLiving.ticksExisted;
		if (now - s.surfed < TideRules.SURF || now - s.safe < TideRules.SAFE) event.setCanceled(true);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void hurt(LivingHurtEvent event){
		ItemStack legs = worn(event.entityLiving);
		if (legs == null || event.entityLiving.worldObj.isRemote || event.ammount < TideRules.LEAST || absolute(event.source)) return;
		EntityPlayer p = (EntityPlayer)event.entityLiving;
		if (!spend(p, legs)) return;
		event.ammount = TideRules.blow(event.ammount);
		int left = orbs(legs);
		WaterShow.send(p, WaterShow.ORB_BURST, p.posX, p.posY, p.posZ, left);
		sound(p, "through", 0.7F, 1.0F + 0.08F * (TideRules.ORBS - left));
		long now = p.worldObj.getTotalWorldTime();
		if (left == 0 && rested(legs, COPY, TideRules.COPY_AGAIN, now)){
			tag(legs).setLong(COPY, now + TideRules.COPY_AGAIN);
			copy(p, event.source.getEntity(), 0);
		}
	}

	private static void copy(EntityPlayer p, Entity from, double turn){
		double yaw = Math.toRadians(p.rotationYaw) + turn;
		if (from != null && turn == 0) yaw = Math.atan2(-(from.posX - p.posX), from.posZ - p.posZ);
		EntityWaterCopy copy = new EntityWaterCopy(p.worldObj);
		copy.of(p);
		copy.setLocationAndAngles(p.posX, p.posY, p.posZ, (float)Math.toDegrees(yaw), 0);
		copy.leap(-Math.sin(yaw) * 0.55D, Math.cos(yaw) * 0.55D);
		p.worldObj.spawnEntityInWorld(copy);
	}

	/** Body of Water: what would have killed goes through, and copies stay where one was. */
	@SubscribeEvent(priority = EventPriority.HIGH)
	public void dies(LivingDeathEvent event){
		ItemStack legs = worn(event.entityLiving);
		if (legs == null || event.entityLiving.worldObj.isRemote || absolute(event.source)) return;
		EntityPlayer p = (EntityPlayer)event.entityLiving;
		if (!ready(legs, p.worldObj)) return;
		event.setCanceled(true);
		long now = p.worldObj.getTotalWorldTime();
		p.setHealth(Math.max(1, p.getMaxHealth() * TideRules.REBORN_LIFE));
		p.extinguish();
		p.fallDistance = 0;
		orbs(legs, TideRules.ORBS, now);
		tag(legs).setLong(REBORN, now + TideRules.REBORN);
		state(p).safe = p.ticksExisted;
		p.addPotionEffect(new PotionEffect(Potion.invisibility.id, TideRules.SAFE + 10, 0, true));
		WaterShow.send(p, WaterShow.REBORN, p.posX, p.posY, p.posZ);
		sound(p, "collapse", 1.0F, 1.1F);
		for (int i = 0; i < TideRules.COPIES; i++) copy(p, event.source.getEntity(), Math.PI * (2 * i + 1) / TideRules.COPIES);
		for (EntityLivingBase e : near(p, p, TideRules.BURST_REACH)){
			if (!mayHurt(p, e)) continue;
			strike(p, e, TideRules.BURST_HIT);
			double x = e.posX - p.posX, z = e.posZ - p.posZ, far = Math.max(0.3D, Math.sqrt(x * x + z * z));
			push(e, x / far * 0.9D, 0.4D, z / far * 0.9D);
		}
	}
}
