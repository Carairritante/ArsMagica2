package am2.spell.portal;

import am2.AMCore;
import am2.LogHelper;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.component.interfaces.ISpellShape;
import am2.api.spell.enums.SpellModifiers;
import am2.buffs.BuffList;
import am2.entities.EntityRecallPortal;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.spell.RecallTravel;
import am2.spell.SkillTreeManager;
import am2.spell.SpellUtils;
import am2.spell.components.Recall;
import am2.spell.components.Rift;
import am2.spell.modifiers.Colour;
import am2.spell.shapes.Projectile;
import am2.spell.shapes.Self;
import am2.spell.shapes.Touch;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Recall and Rift together in one spell stage open a portal to the caster's mark instead of teleporting
 * at once: cast on oneself, in front of the caster; with Touch or Projectile on a block, standing by it.
 * On any other entity Recall keeps teleporting it immediately. A mark in another dimension needs the same
 * interventions as Recall itself. The portal is 10 by 12 blocks, bigger with Radius, 2 by 3 when cast while
 * sneaking, and the biggest smaller size that fits where there is not enough room. Server side, except {@link #isPortalSpell}.
 */
public final class RecallPortal {
	public static final int DEFAULT_COLOR = 0x9B5CFF;
	private static final String COOLDOWN = "AM2PortalCooldown";
	private static final String CROSS = "arsmagica2:portal.cross";
	/** How far below the aimed height the ground is searched. */
	private static final int GROUND_SEARCH = 3;
	/** Distances tried in front of the caster, per size: farther for bigger portals. */
	private static final double[][] AHEAD = {{2.0D, 2.5D, 3.0D, 1.5D}, {4.0D, 5.0D, 3.0D, 6.0D},
			{6.5D, 8.0D, 5.0D, 9.5D}, {9.0D, 11.0D, 7.0D, 13.0D}, {11.5D, 13.5D, 9.5D, 15.5D},
			{14.5D, 17.0D, 12.0D, 19.0D}, {19.0D, 22.0D, 16.0D, 25.0D}};
	private static final double[] ACROSS = {-0.9D, -0.45D, 0.0D, 0.45D, 0.9D};
	private static final double[] UP = {0.05D, 1.0D, 2.0D, 2.9D};
	private static final double[] DEEP = {-0.35D, 0.0D, 0.35D};

	/** The one open portal of each player. */
	private static final Map<UUID, EntityRecallPortal> OPEN = new HashMap<UUID, EntityRecallPortal>();

	/** Cargo that went through during this tick, delivered once the worlds are done updating. */
	private static final List<Cargo> CARGO = new ArrayList<Cargo>();

	private static final class Cargo {
		final Entity entity;
		final World source;
		final int dimension;
		final double x, y, z;
		final float turn;

		Cargo(Entity entity, EntityRecallPortal portal, float turn){
			this.turn = turn;
			this.entity = entity;
			this.source = entity.worldObj;
			this.dimension = portal.getDestinationDimension();
			this.x = portal.getDestinationX();
			// an arrow at the height of the mark's floor would hit it at once: it leaves about as high as it came
			this.y = portal.getDestinationY() + (PortalCargo.kind(entity) == PortalCargo.Kind.PROJECTILE
					? PortalRules.projectileHeight(entity.posY - portal.posY) : 0.0D);
			this.z = portal.getDestinationZ();
		}
	}

	private RecallPortal(){}

	/** An item, projectile or mob went through: it is sent at the end of the tick. */
	public static boolean carry(EntityRecallPortal portal, Entity entity, float turn){
		long now = entity.worldObj.getTotalWorldTime();
		if (entity.getEntityData().getLong(COOLDOWN) > now) return false;
		entity.getEntityData().setLong(COOLDOWN, now + PortalRules.COOLDOWN_TICKS);
		synchronized (CARGO){
			CARGO.add(new Cargo(entity, portal, turn));
		}
		if (portal.crossingSoundDue())
			entity.worldObj.playSoundEffect(entity.posX, entity.posY, entity.posZ, CROSS, 0.6F, 1.25F);
		return true;
	}

	static void deliverCargo(){
		List<Cargo> load;
		synchronized (CARGO){
			if (CARGO.isEmpty()) return;
			load = new ArrayList<Cargo>(CARGO);
			CARGO.clear();
		}
		for (Cargo cargo : load){
			if (cargo.entity.isDead || cargo.entity.worldObj != cargo.source) continue;
			try {
				PortalCargo.deliver(cargo.entity, cargo.dimension, cargo.x, cargo.y, cargo.z, cargo.turn);
			} catch (Exception failure) {
				LogHelper.error("The Recall portal could not carry %s: %s", cargo.entity.getClass().getName(), failure.toString());
			}
		}
	}

	/** True when this cast opens a portal: a player, Self, Touch or Projectile, with Recall and Rift. */
	public static boolean isPortalSpell(ItemStack stack, EntityLivingBase caster){
		if (stack == null || !(caster instanceof EntityPlayer)) return false;
		return isPortalStage(SpellUtils.instance.getShapeForStage(stack, 0), SpellUtils.instance.getComponentsForStage(stack, 0));
	}

	/** Whether a stage of these parts is a portal stage. */
	public static boolean isPortalStage(ISpellShape shape, ISpellComponent[] components){
		if (!(shape instanceof Self || shape instanceof Touch || shape instanceof Projectile) || components == null) return false;
		boolean recall = false, rift = false;
		for (ISpellComponent component : components){
			if (component == null || SkillTreeManager.instance.isSkillDisabled(component)) continue;
			recall |= component instanceof Recall;
			rift |= component instanceof Rift;
		}
		return recall && rift;
	}

	/** Whether any stage of the spell opens a portal. */
	public static boolean hasPortalStage(ItemStack stack){
		for (int stage = SpellUtils.instance.numStages(stack) - 1; stage >= 0; --stage)
			if (isPortalStage(SpellUtils.instance.getShapeForStage(stack, stage), SpellUtils.instance.getComponentsForStage(stack, stage)))
				return true;
		return false;
	}

	/** Mana of a portal stage ({@link PortalRules#manaCost}). */
	public static float stageCost(ISpellComponent[] components, EntityLivingBase caster, float parts, float modified){
		float own = 0;
		for (ISpellComponent component : components)
			if (component instanceof Recall || component instanceof Rift) own += component.manaCost(caster);
		return PortalRules.manaCost(parts, own, modified);
	}

	/** Opens the portal a couple of blocks ahead of the caster, facing the way the caster looks. */
	public static boolean openInFront(ItemStack stack, EntityPlayer caster, World world){
		if (!canOpen(stack, caster)) return false;
		float yaw = caster.rotationYaw;
		double feet = caster.boundingBox.minY;
		int wanted = wantedSize(stack, caster);
		// without room for the size asked for, the biggest that fits opens
		for (int size = wanted; size >= 0; size--){
			for (double distance : AHEAD[size]){
				double[] step = PortalRules.offset(distance, 0, yaw);
				double x = caster.posX + step[0], z = caster.posZ + step[1];
				Double base = ground(world, x, feet, z, yaw, size);
				if (base != null && !occupied(world, x, base, z, yaw, size))
					return spawn(stack, caster, world, x, base, z, yaw, size, wanted);
			}
		}
		RecallTravel.message(caster, "am2.portal.noSpace");
		return false;
	}

	/** Opens the portal standing by the face of the block that was hit. */
	public static boolean openOnBlock(ItemStack stack, EntityPlayer caster, World world, int x, int y, int z, int face){
		if (!canOpen(stack, caster)) return false;
		// faces: 0 bottom, 1 top, 2 north, 3 south, 4 west, 5 east
		if (face == 0) y--;
		else if (face == 1) y++;
		else if (face == 2) z--;
		else if (face == 3) z++;
		else if (face == 4) x--;
		else if (face == 5) x++;
		float yaw = caster.rotationYaw;
		double cx = x + 0.5D, cz = z + 0.5D;
		int wanted = wantedSize(stack, caster);
		for (int size = wanted; size >= 0; size--){
			Double base = ground(world, cx, y, cz, yaw, size);
			if (base != null && !occupied(world, cx, base, cz, yaw, size))
				return spawn(stack, caster, world, cx, base, cz, yaw, size, wanted);
		}
		RecallTravel.message(caster, "am2.portal.noSpace");
		return false;
	}

	private static boolean canOpen(ItemStack stack, EntityPlayer caster){
		ExtendedProperties properties = ExtendedProperties.For(caster);
		if (!properties.getMarkSet()){
			RecallTravel.message(caster, "am2.tooltip.noMark");
			return false;
		}
		if (properties.getMarkDimension() != caster.dimension){
			if (!RecallTravel.combination(stack)){
				RecallTravel.message(caster, "am2.tooltip.diffDimMark");
				return false;
			}
			if (!RecallTravel.canReach(caster, properties.getMarkDimension(), caster)) return false;
		}
		if (caster.isPotionActive(BuffList.astralDistortion.id)){
			RecallTravel.message(caster, "am2.tooltip.cantTeleport");
			return false;
		}
		if (!RecallTravel.validCoordinates(properties.getMarkX(), properties.getMarkY(), properties.getMarkZ())){
			RecallTravel.message(caster, "am2.recall.invalidDestination");
			return false;
		}
		return true;
	}

	private static int wantedSize(ItemStack stack, EntityPlayer caster){
		return PortalRules.wanted(SpellUtils.instance.countModifiers(SpellModifiers.RADIUS, stack, 0), caster.isSneaking());
	}

	private static boolean spawn(ItemStack stack, EntityPlayer caster, World world, double x, double base, double z, float yaw,
								 int size, int wanted){
		ExtendedProperties properties = ExtendedProperties.For(caster);
		EntityRecallPortal portal = new EntityRecallPortal(world);
		portal.setUp(caster, x, base, z, yaw, size,
				PortalRules.lifetime(SpellUtils.instance.countModifiers(SpellModifiers.DURATION, stack, 0), size),
				color(stack), properties.getMarkX(), properties.getMarkY(), properties.getMarkZ(), properties.getMarkDimension());
		portal.setView(properties.getMarkHasView(), properties.getMarkYaw(), properties.getMarkPitch());
		if (!world.spawnEntityInWorld(portal)) return false;
		EntityRecallPortal old = OPEN.put(caster.getUniqueID(), portal);
		if (old != null) old.close();
		world.playSoundEffect(x, base + PortalRules.middle(size), z, "arsmagica2:portal.open", 0.8F + 0.2F * size, 1.15F - 0.06F * size);
		if (size < wanted) RecallTravel.message(caster, "am2.portal.smaller");
		return true;
	}

	private static int color(ItemStack stack){
		int color = DEFAULT_COLOR;
		if (SpellUtils.instance.modifierIsPresent(SpellModifiers.COLOR, stack, 0)){
			int ordinal = 0;
			for (ISpellModifier modifier : SpellUtils.instance.getModifiersForStage(stack, 0)){
				if (modifier instanceof Colour){
					byte[] meta = SpellUtils.instance.getModifierMetadataFromStack(stack, modifier, 0, ordinal++);
					color = (int)modifier.getModifier(SpellModifiers.COLOR, null, null, null, meta);
				}
			}
		}
		return color;
	}

	/** The top of the ground under (x, z) near height {@code from} where the whole portal fits, or null. */
	private static Double ground(World world, double x, double from, double z, float yaw, int size){
		int bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z), start = MathHelper.floor_double(from + 0.01D);
		for (int y = start + 1; y >= start - GROUND_SEARCH; y--){
			Block block = world.getBlock(bx, y - 1, bz);
			AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, bx, y - 1, bz);
			if (box == null || box.maxY > from + 1.6D) continue;
			if (fits(world, x, box.maxY, z, yaw, size)) return box.maxY;
		}
		return null;
	}

	/** Room for the oval to be walked through, with no lava. */
	private static boolean fits(World world, double x, double base, double z, float yaw, int size){
		if (size == 0){
			for (double across : ACROSS)
				for (double up : UP)
					if (!open(world, x, base + up, z, yaw, across)) return false;
			return true;
		}
		// the entrance in the middle must be free from the ground up
		for (double across : new double[]{-0.8D, 0.0D, 0.8D})
			if (!open(world, x, base + 0.05D, z, yaw, across)) return false;
		// above the first block, so that uneven ground does not matter, the whole oval
		double halfWidth = PortalRules.width(size) / 2.0D, halfHeight = PortalRules.halfHeight(size);
		int columns = (int)Math.ceil(1.9D * halfWidth / 0.9D);
		for (double up = 1.05D; up < PortalRules.height(size); up += 0.95D){
			for (int i = 0; i <= columns; i++){
				double across = -0.95D * halfWidth + 1.9D * halfWidth * i / columns;
				double u = across / halfWidth, v = (up - PortalRules.middle(size)) / halfHeight;
				if (u * u + v * v <= 1.0D && !open(world, x, base + up, z, yaw, across)) return false;
			}
		}
		return true;
	}

	/** Whether a point of the portal plane, and a little before and behind it, is free. */
	private static boolean open(World world, double x, double y, double z, float yaw, double across){
		for (double deep : DEEP){
			double[] o = PortalRules.offset(deep, across, yaw);
			double px = x + o[0], pz = z + o[1];
			int bx = MathHelper.floor_double(px), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(pz);
			Block block = world.getBlock(bx, by, bz);
			if (block.getMaterial() == Material.lava) return false;
			AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, bx, by, bz);
			if (box != null && px > box.minX && px < box.maxX && y > box.minY && y < box.maxY && pz > box.minZ && pz < box.maxZ)
				return false;
		}
		return true;
	}

	/** A portal never opens on top of a player. */
	private static boolean occupied(World world, double x, double base, double z, float yaw, int size){
		double reach = PortalRules.width(size) / 2.0D + 0.2D;
		for (Object entry : world.playerEntities){
			EntityPlayer player = (EntityPlayer)entry;
			double[] local = PortalRules.local(player.posX - x, player.posZ - z, yaw);
			double height = player.boundingBox.minY - base;
			if (Math.abs(local[0]) < 0.7D && Math.abs(local[1]) < reach && height > -1.8D && height < PortalRules.height(size)) return true;
		}
		return false;
	}

	/**
	 * A player walked through an open portal.
	 *
	 * @param fromFront the side they went in from ({@link PortalRules#turn})
	 * @param speed     the velocity to go on with, already turned
	 */
	public static void travel(EntityRecallPortal portal, EntityPlayerMP player, boolean fromFront, double[] speed){
		EntityPlayer owner = portal.getOwner();
		if (owner == null || player.isDead || player.getHealth() <= 0) return;
		long now = player.worldObj.getTotalWorldTime();
		if (player.getEntityData().getLong(COOLDOWN) > now) return;
		boolean isOwner = player.getUniqueID().equals(owner.getUniqueID());
		PortalRules.Passage passage = PortalRules.passage(PortalRules.Others.parse(AMCore.config.getPortalOthers()), isOwner,
				player.isSneaking(), player.isOnSameTeam(owner));
		if (passage != PortalRules.Passage.ALLOWED){
			portal.tell(player, passage == PortalRules.Passage.MUST_SNEAK ? "am2.portal.sneak" : "am2.portal.denied");
			return;
		}
		if (player.ridingEntity != null || player.riddenByEntity != null){
			portal.tell(player, "am2.recall.dismount");
			return;
		}
		if (player.isPotionActive(BuffList.astralDistortion.id) || owner.isPotionActive(BuffList.astralDistortion.id)){
			portal.tell(player, "am2.tooltip.cantTeleport");
			return;
		}
		player.getEntityData().setLong(COOLDOWN, now + PortalRules.COOLDOWN_TICKS);
		World world = player.worldObj;
		double fromX = player.posX, fromY = player.posY, fromZ = player.posZ;
		float yaw = player.rotationYaw + portal.getTurn(fromFront);
		float pitch = portal.getArrivalPitch(player.rotationPitch);
		double x = portal.getDestinationX(), y = portal.getDestinationY(), z = portal.getDestinationZ();
		// the traveller's client covers the change with the picture and carries the speed on
		byte[] arrival = new AMDataWriter().add(portal.getDestinationDimension()).add(x).add(y).add(z).add(portal.getColor())
				.add(speed[0]).add(speed[1]).add(speed[2]).add(player.capabilities.isFlying).generate();
		if (player.dimension != portal.getDestinationDimension()){
			// the transfer happens after the entity updates; it tells the traveller when it refuses
			if (RecallTravel.walkThrough(player, portal.getDestinationDimension(), x, y, z, yaw, pitch, arrival))
				world.playSoundEffect(fromX, fromY, fromZ, CROSS, 1.0F, 1.0F);
			return;
		}
		world.playSoundEffect(fromX, fromY, fromZ, CROSS, 1.0F, 1.0F);
		player.playerNetServerHandler.setPlayerLocation(x, y, z, yaw, pitch);
		player.motionX = player.motionY = player.motionZ = 0;
		player.fallDistance = 0;
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.PORTAL_ARRIVAL, arrival);
		world.playSoundEffect(player.posX, player.posY, player.posZ, CROSS, 1.0F, 1.0F);
	}

	/** The owner died or left: the portal shrinks away and takes nobody else. */
	public static void closeOwned(UUID owner){
		EntityRecallPortal portal = OPEN.remove(owner);
		if (portal != null) portal.close();
	}

	public static void forget(World world){
		synchronized (CARGO){
			for (Iterator<Cargo> it = CARGO.iterator(); it.hasNext(); )
				if (it.next().source == world) it.remove();
		}
		for (Iterator<EntityRecallPortal> it = OPEN.values().iterator(); it.hasNext(); )
			if (it.next().worldObj == world) it.remove();
	}
}
