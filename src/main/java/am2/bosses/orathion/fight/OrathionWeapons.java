package am2.bosses.orathion.fight;

import am2.bosses.AM2Boss;
import am2.bosses.orathion.EntityOrathion;
import am2.spell.SpellHelper;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSword;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

/** Cancel ordinary swings before an item's hitEntity can execute the target directly. */
public final class OrathionWeapons {
	private static boolean body(Entity e) {
		return e instanceof EntityOrathion || e instanceof EntityOrathionLimb;
	}

	private static OrathionFight encounter(Entity e) {
		if (e == null || e.worldObj == null || e.worldObj.isRemote) return null;
		return OrathionFight.of(e.worldObj, e.posX);
	}

	/** Arsenal invokes sword effects itself, including the giant's execution. */
	public static boolean protectedTarget(Entity e) {
		if (body(e)) return true;
		if (!(e instanceof AM2Boss)) return false;
		OrathionFight f = encounter(e);
		return f != null && f.isEcho((AM2Boss)e);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void swing(AttackEntityEvent event) {
		Entity target = event.target;
		if (target instanceof EntityDragonPart) {
			Object parent = ((EntityDragonPart)target).entityDragonObj;
			if (parent instanceof AM2Boss) target = (AM2Boss)parent;
		}
		if (body(target)) {
			event.setCanceled(true);
			OrathionFight f = encounter(target);
			if (f != null) f.magicHint(event.entityPlayer);
			return;
		}
		if (!(target instanceof AM2Boss)) return;
		OrathionFight f = encounter(target);
		if (f == null || !f.isEcho((AM2Boss)target)) return;
		event.setCanceled(true);
		EntityPlayer by = event.entityPlayer;
		if (by.getHeldItem() != null && by.getHeldItem().getItem() instanceof ItemSword)
			f.assist(by, (AM2Boss)target);
	}

	/** Physical spell components also report "player". Only accept them inside the AM2 cast. */
	public static boolean spell(DamageSource source) {
		String type = source.getDamageType();
		if ("infinity".equals(type) || "arsenal".equals(type)) return false;
		if (SpellHelper.striking) return true;
		return source instanceof am2.damage.DamageSourceFire || source instanceof am2.damage.DamageSourceFrost
				|| source instanceof am2.damage.DamageSourceLightning || source instanceof am2.damage.DamageSourceWind
				|| source instanceof am2.damage.DamageSourceHoly || "slash".equals(type) || "worldSlash".equals(type)
				|| type != null && type.startsWith("arcanehand");
	}
}
