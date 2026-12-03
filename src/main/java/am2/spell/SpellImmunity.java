package am2.spell;

import am2.AMCore;
import am2.entities.TornadoLanding;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.world.ExplosionEvent;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom NPCs (CustomNPC+ and its subclasses) are untouched by Ars Magica spells, of any tier and from
 * addons: no components, damage, effects, pushes, lightning or explosions. Config
 * Spells_Ignore_Custom_NPCs (server). The class is matched by name, so CustomNPC+ is not required.
 *
 * <p>Where it applies: SpellHelper (every component and spell damage), the lists of entities gathered by
 * spell entities and components ({@link #filter}), spell explosions and storm lightning (marked), and a
 * last net on spell damage that reaches an NPC some other way.
 */
public final class SpellImmunity {
	static final String CUSTOM_NPC = "noppes.npcs.entity.EntityNPCInterface";
	/** Tag on projectiles the Arcane Hand threw back: what they hit is hit by a spell. */
	public static final String HAND_THROWN = "AM2ArcaneHand";
	/** Tag on lightning bolts made by the mod (spells, affinity, bosses, rituals). */
	private static final String SPELL_BOLT = "AM2SpellBolt";
	/** Spell entities of AM2 and AM2 Playground that deal damage themselves, and the stand-in casters. */
	private static final String[] SPELL_ENTITIES = {
			"am2.entities.EntitySpellEffect", "am2.entities.EntitySpellProjectile", "am2.entities.EntityDummyCaster",
			"am2.utility.DummyEntityPlayer",
			"airburn.am2playground.entities.EntitySpellMissile", "airburn.am2playground.entities.EntityDummySpellEffect",
			"airburn.am2playground.entities.EntitySpellNote", "airburn.am2playground.entities.EntityWhirlwind",
			"airburn.am2playground.entities.EntitySpellSpray", "airburn.am2playground.entities.EntityBrewPool",
			"airburn.am2playground.entities.EntityBloodVortex", "airburn.am2playground.entities.EntityMagicCannonBall"};

	private static final Map<Class<?>, Boolean> NPC_CLASSES = new ConcurrentHashMap<Class<?>, Boolean>();
	/** Spell explosions happening right now (server thread). */
	private static int explosions;

	private SpellImmunity() {}

	/** True when spells must leave this entity alone. */
	public static boolean protects(Entity target){
		return target != null && AMCore.config != null && AMCore.config.spellsIgnoreCustomNpcs() && isCustomNpc(target.getClass());
	}

	/** Whether the entity is a Custom NPC, whatever the immunity option says. */
	public static boolean isNpc(Entity entity){
		return entity != null && isCustomNpc(entity.getClass());
	}

	static boolean isCustomNpc(Class<?> type){
		if (type == null) return false;
		Boolean known = NPC_CLASSES.get(type);
		if (known == null){
			known = extendsNamed(type, CUSTOM_NPC);
			NPC_CLASSES.put(type, known);
		}
		return known;
	}

	static boolean extendsNamed(Class<?> type, String name){
		for (Class<?> c = type; c != null; c = c.getSuperclass())
			if (c.getName().equals(name)) return true;
		return false;
	}

	/** Removes the protected entities from a list of targets (changes and returns the same list). */
	public static <T> List<T> filter(List<T> entities){
		if (entities == null) return null;
		for (Iterator<T> it = entities.iterator(); it.hasNext(); ){
			T e = it.next();
			if (e instanceof Entity && protects((Entity)e)) it.remove();
		}
		return entities;
	}

	/** Around world.newExplosion made by a spell. */
	public static void beginExplosion(){
		explosions++;
	}

	public static void endExplosion(){
		if (explosions > 0) explosions--;
	}

	/**
	 * True when a protected entity stands within {@code range} blocks. A lightning bolt sets fire to the
	 * ground the moment it is created, so spells must not even create one next to a protected NPC.
	 */
	@SuppressWarnings("unchecked")
	public static boolean isNear(World world, double x, double y, double z, double range){
		if (world == null || AMCore.config == null || !AMCore.config.spellsIgnoreCustomNpcs()) return false;
		List<Entity> around = world.getEntitiesWithinAABB(Entity.class,
				AxisAlignedBB.getBoundingBox(x - range, y - range, z - range, x + range, y + range, z + range));
		for (Entity e : around)
			if (protects(e)) return true;
		return false;
	}

	/** Marks a lightning bolt as thrown by a spell and returns it. */
	public static <T extends Entity> T spellBolt(T bolt){
		bolt.getEntityData().setBoolean(SPELL_BOLT, true);
		return bolt;
	}

	static boolean isSpellDamage(DamageSource source){
		if (source == null) return false;
		if (source.getClass().getName().startsWith("am2.damage.")) return true;
		return isSpellEntity(source.getSourceOfDamage()) || isSpellEntity(source.getEntity()) || isHandThrown(source.getSourceOfDamage());
	}

	static boolean isHandThrown(Entity entity){
		return entity != null && entity.getEntityData().getBoolean(HAND_THROWN);
	}

	/**
	 * A hit that reaches a protected entity without naming the projectile: a fireball's explosion names nobody,
	 * and a wither skull's blow names only its thrower. The thrown projectile is still right there.
	 */
	@SuppressWarnings("unchecked")
	private static boolean handThrownNear(World world, double x, double y, double z, double range){
		List<Entity> around = world.getEntitiesWithinAABB(Entity.class,
				AxisAlignedBB.getBoundingBox(x - range, y - range, z - range, x + range, y + range, z + range));
		for (Entity e : around)
			if (isHandThrown(e)) return true;
		return false;
	}

	/** Blocks torn up and thrown by the Tornado, falling on a protected entity. */
	@SuppressWarnings("unchecked")
	private static boolean isTornadoDebris(Entity victim, DamageSource source){
		if (source != DamageSource.fallingBlock && source != DamageSource.anvil) return false;
		List<EntityFallingBlock> blocks = victim.worldObj.getEntitiesWithinAABB(EntityFallingBlock.class,
				victim.boundingBox.expand(1.5D, 2.0D, 1.5D));
		for (EntityFallingBlock block : blocks)
			if (TornadoLanding.isDebris(block)) return true;
		return false;
	}

	/** Tornado debris landing on someone inside a claim its owner may not edit. */
	@SuppressWarnings("unchecked")
	private static boolean isDebrisIntoClaim(Entity victim, DamageSource source){
		if (source != DamageSource.fallingBlock && source != DamageSource.anvil) return false;
		List<EntityFallingBlock> blocks = victim.worldObj.getEntitiesWithinAABB(EntityFallingBlock.class,
				victim.boundingBox.expand(1.5D, 2.0D, 1.5D));
		for (EntityFallingBlock block : blocks){
			java.util.UUID owner = TornadoLanding.ownerOf(block);
			if (owner != null && ClaimGuard.isForeignClaim(victim, victim.worldObj.func_152378_a(owner))) return true;
		}
		return false;
	}

	private static boolean isSpellEntity(Entity entity){
		if (entity == null) return false;
		for (String name : SPELL_ENTITIES)
			if (extendsNamed(entity.getClass(), name)) return true;
		return false;
	}

	/** A thrown fireball's explosion lights no fire (and breaks nothing) right where a protected entity stands. */
	@SuppressWarnings("unchecked")
	private static void noFireBy(ExplosionEvent.Detonate event){
		double x = event.explosion.explosionX, y = event.explosion.explosionY, z = event.explosion.explosionZ;
		for (Object o : event.world.getEntitiesWithinAABB(Entity.class, AxisAlignedBB.getBoundingBox(x - 12, y - 12, z - 12, x + 12, y + 12, z + 12))){
			Entity npc = (Entity)o;
			if (!protects(npc)) continue;
			AxisAlignedBB near = npc.boundingBox.expand(2.0D, 1.5D, 2.0D);
			for (Iterator<ChunkPosition> it = event.getAffectedBlocks().iterator(); it.hasNext(); ){
				ChunkPosition at = it.next();
				if (near.intersectsWith(AxisAlignedBB.getBoundingBox(at.chunkPosX, at.chunkPosY, at.chunkPosZ, at.chunkPosX + 1,
						at.chunkPosY + 1, at.chunkPosZ + 1))) it.remove();
			}
		}
	}

	/** The last nets, registered on the Forge bus. */
	public static final class Handler {
		@SubscribeEvent(priority = EventPriority.HIGHEST)
		public void onAttack(LivingAttackEvent event){
			if (isDebrisIntoClaim(event.entityLiving, event.source)){
				event.setCanceled(true);
				return;
			}
			if (protects(event.entityLiving) && (isSpellDamage(event.source) || isTornadoDebris(event.entityLiving, event.source)
					|| event.source.getSourceOfDamage() instanceof EntityPlayer && handThrownNear(event.entityLiving.worldObj,
					event.entityLiving.posX, event.entityLiving.posY + 1.0D, event.entityLiving.posZ, 2.5D)))
				event.setCanceled(true);
		}

		@SubscribeEvent(priority = EventPriority.HIGHEST)
		public void onExplosion(ExplosionEvent.Detonate event){
			boolean thrown = isHandThrown(event.explosion.exploder) || event.explosion.exploder == null
					&& handThrownNear(event.world, event.explosion.explosionX, event.explosion.explosionY, event.explosion.explosionZ, 1.5D);
			if (explosions > 0 || thrown) filter(event.getAffectedEntities());
			if (thrown) noFireBy(event);
		}

		@SubscribeEvent(priority = EventPriority.HIGHEST)
		public void onLightning(EntityStruckByLightningEvent event){
			if (event.lightning != null && event.lightning.getEntityData().getBoolean(SPELL_BOLT)
					// a villager struck becomes a witch with some mods (Et Futurum), one more for every extra bolt
					&& (protects(event.entity) || event.entity instanceof EntityVillager))
				event.setCanceled(true);
		}
	}
}
