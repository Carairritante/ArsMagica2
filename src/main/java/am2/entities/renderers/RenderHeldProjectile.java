package am2.entities.renderers;

import am2.entities.EntityHeldProjectile;
import am2.entities.EntitySpellProjectile;
import am2.entities.EntityThrownRock;
import am2.spell.telekinesis.HandRules;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/** A projectile stopped in the Arcane Hand, drawn by the renderer of the projectile it stands for. */
public class RenderHeldProjectile extends Render {
	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks){
		EntityHeldProjectile held = (EntityHeldProjectile)entity;
		Entity likeness = held.likeness();
		// the spell of a caught spell may arrive a moment after the carrier
		if (likeness == null || likeness.worldObj != held.worldObj || held.ticksExisted < 3){
			likeness = likeness(held);
			held.likeness(likeness);
		}
		float turn = held.prevRotationYaw + net.minecraft.util.MathHelper.wrapAngleTo180_float(held.rotationYaw - held.prevRotationYaw) * partialTicks;
		float tilt = held.prevRotationPitch + (held.rotationPitch - held.prevRotationPitch) * partialTicks;
		likeness.setPosition(held.posX, held.posY, held.posZ);
		likeness.prevPosX = likeness.lastTickPosX = held.posX;
		likeness.prevPosY = likeness.lastTickPosY = held.posY;
		likeness.prevPosZ = likeness.lastTickPosZ = held.posZ;
		likeness.rotationYaw = likeness.prevRotationYaw = turn;
		likeness.rotationPitch = likeness.prevRotationPitch = tilt;
		likeness.ticksExisted = held.ticksExisted;
		// the real fuse waits; the likeness keeps blinking as a lit TNT does
		if (likeness instanceof EntityTNTPrimed) ((EntityTNTPrimed)likeness).fuse = 51 - held.ticksExisted % 40;
		Render render = RenderManager.instance.getEntityRenderObject(likeness);
		// the rock is drawn as a mob is, well above where it stands: brought down into the hand
		if (render != null) render.doRender(likeness, x, held.shot() == HandRules.Shot.ROCK ? y - 1.6D : y, z, turn, partialTicks);
	}

	private static Entity likeness(EntityHeldProjectile held){
		World world = held.worldObj;
		HandRules.Shot shot = held.shot();
		switch (shot){
		case ARROW:
			EntityArrow arrow = new EntityArrow(world);
			arrow.setIsCritical(false);
			return arrow;
		case FIREBALL:
			return new EntityLargeFireball(world);
		case SMALL_FIREBALL:
			return new EntitySmallFireball(world);
		case SKULL:
			EntityWitherSkull skull = new EntityWitherSkull(world);
			skull.setInvulnerable(held.flag());
			return skull;
		case SNOWBALL:
			return new EntitySnowball(world);
		case EGG:
			return new EntityEgg(world);
		case POTION:
			return new EntityPotion(world, held.posX, held.posY, held.posZ, held.extra());
		case SPELL:
			EntitySpellProjectile spell = new EntitySpellProjectile(world);
			spell.setIcon(held.icon());
			spell.setColor(held.extra());
			return spell;
		case MISSILE:
			return missile(held);
		case ROCK:
			return new EntityThrownRock(world);
		default:
			return new EntityTNTPrimed(world);
		}
	}

	/** The Playground's missile, made by name: it draws itself from the spell and the colour. */
	private static Entity missile(EntityHeldProjectile held){
		try {
			Class<?> type = Class.forName("airburn.am2playground.entities.EntitySpellMissile");
			Entity missile = (Entity)type.getConstructor(World.class).newInstance(held.worldObj);
			if (held.spell() != null) type.getMethod("setSpellStack", ItemStack.class).invoke(missile, held.spell());
			missile.getDataWatcher().updateObject(6, held.extra());
			return missile;
		} catch (Exception e){
			am2.LogHelper.warn("Arcane Hand: no likeness of a spell missile: %s", e.toString());
			return new EntitySnowball(held.worldObj);
		}
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return TextureMap.locationItemsTexture;
	}
}
