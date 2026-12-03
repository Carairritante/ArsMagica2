package am2.spell.telekinesis;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.entities.EntityHeldProjectile;
import am2.entities.EntitySpellProjectile;
import am2.entities.EntityThrownRock;
import am2.spell.SpellImmunity;
import am2.spell.SpellUtils;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.entity.projectile.EntityWitherSkull;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Projectiles and the Arcane Hand (server side): which ones it takes, how one is stopped in the hand, sent
 * back as the thrower's own, or left to fizzle. The game's own projectiles, spells in flight (AM2's and the
 * Playground's missile) and the rock a boss throws; other mods' come later.
 */
public final class Projectiles {
	/** The Playground's spell missile, known by name: the Playground is not needed to build. */
	private static final String MISSILE = "airburn.am2playground.entities.EntitySpellMissile";
	/** Where the missile keeps its thrower's entity id. */
	private static final int MISSILE_THROWER = 5;

	private Projectiles(){}

	/** What it is to the hand, or null when the hand does not take it. Exact classes: no one's variations. */
	public static HandRules.Shot shot(Entity entity){
		if (entity == null) return null;
		Class<?> type = entity.getClass();
		if (type == EntityArrow.class) return HandRules.Shot.ARROW;
		if (type == EntityLargeFireball.class) return HandRules.Shot.FIREBALL;
		if (type == EntitySmallFireball.class) return HandRules.Shot.SMALL_FIREBALL;
		if (type == EntityWitherSkull.class) return HandRules.Shot.SKULL;
		if (type == EntitySnowball.class) return HandRules.Shot.SNOWBALL;
		if (type == EntityEgg.class) return HandRules.Shot.EGG;
		if (type == EntityPotion.class) return HandRules.Shot.POTION;
		if (type == EntityTNTPrimed.class) return HandRules.Shot.TNT;
		if (type == EntitySpellProjectile.class) return HandRules.Shot.SPELL;
		if (MISSILE.equals(type.getName())) return HandRules.Shot.MISSILE;
		// a boss's thrown rock; the meteors falling from the sky are not stopped
		if (type == EntityThrownRock.class && !((EntityThrownRock)entity).getIsMoonstoneMeteor() && !((EntityThrownRock)entity).getIsShootingStar())
			return HandRules.Shot.ROCK;
		return null;
	}

	/**
	 * Whether the hand of {@code catcher} may take it now: still flying (an arrow stuck somewhere is just picked
	 * up), and a spell only of someone else, or throwing it again would cost nothing.
	 */
	public static boolean catchable(Entity entity, EntityLivingBase catcher){
		HandRules.Shot shot = shot(entity);
		if (!AMCore.config.telekinesisProjectiles() || shot == null || entity.isDead) return false;
		if (shot.magic()) return AMCore.config.telekinesisSpells() && spell(entity) != null && caster(entity) != catcher;
		return !(entity instanceof EntityArrow) || !((EntityArrow)entity).inGround;
	}

	/** Mana to catch it: more for a stronger spell. */
	static float cost(Entity entity, EntityLivingBase catcher){
		ItemStack spell = shot(entity) != null && shot(entity).magic() ? spell(entity) : null;
		if (spell == null) return HandRules.CATCH_COST;
		try {
			// the requirements are written into the stack asked about: ask on a copy
			return HandRules.catchCost(SpellUtils.instance.getSpellRequirements(spell.copy(), catcher).manaCost);
		} catch (RuntimeException e){
			return HandRules.CATCH_COST;
		}
	}

	/** The spell a spell in flight carries. */
	static ItemStack spell(Entity entity){
		if (entity instanceof EntitySpellProjectile) return ((EntitySpellProjectile)entity).getEffectStack();
		return (ItemStack)call(entity, "getSpellStack");
	}

	private static EntityLivingBase caster(Entity entity){
		if (entity instanceof EntitySpellProjectile) return ((EntitySpellProjectile)entity).thrownBy();
		Entity found = entity.worldObj.getEntityByID(entity.getDataWatcher().getWatchableObjectInt(MISSILE_THROWER));
		return found instanceof EntityLivingBase ? (EntityLivingBase)found : null;
	}

	/** Whether a carried spell may go back, or only be put out (teleports and the like). */
	public static boolean mayReturn(EntityHeldProjectile carrier){
		Entity it = carrier.original();
		if (it == null || !carrier.shot().magic()) return true;
		ItemStack spell = spell(it);
		if (spell == null) return false;
		List<String> names = new ArrayList<String>();
		try {
			for (int stage = 0; stage < SpellUtils.instance.numStages(spell); stage++)
				for (ISpellComponent component : SpellUtils.instance.getComponentsForStage(spell, stage))
					names.add(component.getClass().getSimpleName());
		} catch (RuntimeException e){
			return false;
		}
		return HandRules.mayReturn(names, AMCore.config.telekinesisSpellsNotReturned());
	}

	/** Takes it out of the world into a carrier that stands in for it; null if that failed. */
	static EntityHeldProjectile take(Entity projectile){
		World world = projectile.worldObj;
		HandRules.Shot shot = shot(projectile);
		if (shot == null) return null;
		int extra = projectile instanceof EntityPotion ? ((EntityPotion)projectile).getPotionDamage()
				: projectile instanceof EntityTNTPrimed ? ((EntityTNTPrimed)projectile).fuse : 0;
		boolean flag = projectile instanceof EntityArrow && ((EntityArrow)projectile).getIsCritical()
				|| projectile instanceof EntityWitherSkull && ((EntityWitherSkull)projectile).isInvulnerable();
		double speed = Math.sqrt(projectile.motionX * projectile.motionX + projectile.motionY * projectile.motionY
				+ projectile.motionZ * projectile.motionZ);
		String icon = "";
		ItemStack spell = null;
		if (shot.magic()){
			spell = spell(projectile);
			if (projectile instanceof EntitySpellProjectile){
				icon = ((EntitySpellProjectile)projectile).iconName();
				extra = ((EntitySpellProjectile)projectile).getColor();
			}else{
				Object colour = call(projectile, "getColor");
				extra = colour instanceof Integer ? (Integer)colour : 0xFFFFFF;
			}
		}
		EntityHeldProjectile carrier = new EntityHeldProjectile(world, projectile, shot, extra, flag);
		carrier.carry(speed, icon, spell);
		if (!world.spawnEntityInWorld(carrier)) return null;
		world.removePlayerEntityDangerously(projectile);
		return carrier;
	}

	/** The carried projectile goes back into the world, flying along the look and belonging to the thrower. */
	public static void send(EntityPlayerMP thrower, EntityHeldProjectile carrier, double[] look, int velocityModifiers, int colour){
		Entity it = carrier.original();
		HandRules.Shot shot = carrier.shot();
		// a spell flies on at the pace it was cast with
		double speed = shot.magic() ? Math.max(shot.speed, carrier.speed()) : HandRules.shotSpeed(shot, velocityModifiers);
		double middle = (carrier.boundingBox.minY + carrier.boundingBox.maxY) / 2;
		it.isDead = false;
		it.setPosition(carrier.posX, middle - it.height / 2.0F + it.yOffset, carrier.posZ);
		it.prevPosX = it.lastTickPosX = it.posX;
		it.prevPosY = it.lastTickPosY = it.posY;
		it.prevPosZ = it.lastTickPosZ = it.posZ;
		if (it instanceof EntitySpellProjectile){
			((EntitySpellProjectile)it).returnedBy(thrower, look, speed);
		}else if (shot == HandRules.Shot.MISSILE){
			it.ticksExisted = 0;
			call(it, "setThrower", EntityLivingBase.class, thrower);
			call(it, "setHomingTarget", EntityLivingBase.class, null);
			forgetHits(it);
			// its own heading call: the vanilla one on the missile takes the vector as the velocity and the rest as angles
			heading(it, look, speed);
		}else if (it instanceof EntityThrownRock){
			it.ticksExisted = 0;
			((EntityThrownRock)it).setThrowingEntity(thrower);
			((EntityThrownRock)it).setHeading(look[0], look[1], look[2], speed, 0);
		}else if (it instanceof EntityArrow){
			EntityArrow arrow = (EntityArrow)it;
			arrow.shootingEntity = thrower;
			arrow.inGround = false;
			arrow.arrowShake = 0;
			// newly shot: it cannot hit whoever shot it in the first moments
			set(EntityArrow.class, arrow, 0, "ticksInAir", "field_70257_an");
			arrow.setThrowableHeading(look[0], look[1], look[2], (float)speed, 0.0F);
			arrow.setIsCritical(carrier.flag());
		}else if (it instanceof EntityFireball){
			EntityFireball ball = (EntityFireball)it;
			ball.shootingEntity = thrower;
			set(EntityFireball.class, ball, 0, "ticksInAir", "field_70234_an");
			ball.motionX = look[0] * speed;
			ball.motionY = look[1] * speed;
			ball.motionZ = look[2] * speed;
			ball.accelerationX = look[0] * 0.1D;
			ball.accelerationY = look[1] * 0.1D;
			ball.accelerationZ = look[2] * 0.1D;
		}else if (it instanceof EntityThrowable){
			EntityThrowable thrown = (EntityThrowable)it;
			set(EntityThrowable.class, thrown, thrower, "thrower", "field_70192_c");
			set(EntityThrowable.class, thrown, null, "throwerName", "field_85053_h");
			set(EntityThrowable.class, thrown, 0, "ticksInAir", "field_70195_i");
			thrown.setThrowableHeading(look[0], look[1], look[2], (float)speed, 0.0F);
		}else if (it instanceof EntityTNTPrimed){
			set(EntityTNTPrimed.class, (EntityTNTPrimed)it, thrower, "tntPlacedBy", "field_94084_b");
			it.motionX = look[0] * speed;
			it.motionY = look[1] * speed + 0.1D;
			it.motionZ = look[2] * speed;
		}
		it.velocityChanged = true;
		// what it hits from now on is hit by a spell: Custom NPCs stay out of it
		it.getEntityData().setBoolean(SpellImmunity.HAND_THROWN, true);
		if (!carrier.worldObj.spawnEntityInWorld(it)) return;
		Impacts.fx(it.worldObj, Impacts.THROW, it.posX, it.posY, it.posZ, speed, it.getEntityId(), colour, null, 0);
		thrower.worldObj.playSoundAtEntity(thrower, "arsmagica2:tk.throw", 0.9F, 1.2F);
	}

	/** Smoke where it was; an arrow that could be picked up stays as the item. */
	public static void fizzle(EntityHeldProjectile carrier){
		World world = carrier.worldObj;
		double y = (carrier.boundingBox.minY + carrier.boundingBox.maxY) / 2;
		Entity it = carrier.original();
		if (it instanceof EntityArrow && ((EntityArrow)it).canBePickedUp == 1)
			world.spawnEntityInWorld(new EntityItem(world, carrier.posX, y, carrier.posZ, new ItemStack(Items.arrow)));
		if (world instanceof WorldServer)
			((WorldServer)world).func_147487_a("smoke", carrier.posX, y, carrier.posZ, 12, 0.15D, 0.15D, 0.15D, 0.02D);
		world.playSoundEffect(carrier.posX, y, carrier.posZ, "random.fizz", 0.35F, 1.4F);
	}

	private static Object call(Object target, String method){
		try {
			return target.getClass().getMethod(method).invoke(target);
		} catch (Exception e){
			am2.LogHelper.warn("Arcane Hand: cannot call %s of %s: %s", method, target.getClass().getName(), e.toString());
			return null;
		}
	}

	private static void call(Object target, String method, Class<?> type, Object value){
		try {
			target.getClass().getMethod(method, type).invoke(target, value);
		} catch (Exception e){
			am2.LogHelper.warn("Arcane Hand: cannot call %s of %s: %s", method, target.getClass().getName(), e.toString());
		}
	}

	private static void heading(Entity missile, double[] look, double speed){
		try {
			missile.getClass().getMethod("setThrowableHeading", double.class, double.class, double.class, double.class)
					.invoke(missile, look[0], look[1], look[2], speed);
		} catch (Exception e){
			am2.LogHelper.warn("Arcane Hand: cannot aim a missile: %s", e.toString());
		}
	}

	/** The missile keeps who it already hit; sent back it may hit anyone again. */
	private static void forgetHits(Entity missile){
		for (String list : new String[]{"entityHits", "blockHits"}){
			try {
				Field field = missile.getClass().getDeclaredField(list);
				field.setAccessible(true);
				((List<?>)field.get(missile)).clear();
			} catch (Exception e){
				am2.LogHelper.warn("Arcane Hand: cannot clear %s of a missile: %s", list, e.toString());
			}
		}
	}

	private static <T> void set(Class<? super T> owner, T target, Object value, String... names){
		try {
			ReflectionHelper.findField(owner, names).set(target, value);
		} catch (Exception e){
			am2.LogHelper.warn("Arcane Hand: cannot set %s of a projectile: %s", names[0], e.toString());
		}
	}
}
