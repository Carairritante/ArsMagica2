package am2.spell.arsenal;

import am2.bosses.AM2Boss;
import am2.buffs.BuffEffectEntangled;
import am2.buffs.BuffList;
import am2.spell.telekinesis.HeldPlayers;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The golden chains of the Arsenal of Kings (server): whoever the rain falls on is held where they stood until the
 * giant sword lands. They may fall but not walk, climb or teleport away; leaving the dimension is the only way out.
 */
final class ArsenalChains {

	private static final class Held {
		World world;
		double x, y, z;
		int left;
	}

	private static final Map<EntityLivingBase, Held> HELD = new IdentityHashMap<EntityLivingBase, Held>();

	private ArsenalChains(){}

	/** The guardians shrug off Entangle and the dragon moves in pieces; Spell Reflect turns the chains away. */
	private static boolean holdable(EntityLivingBase target){
		if (target instanceof AM2Boss || target instanceof EntityDragon) return false;
		return !(target instanceof EntityPlayer && target.isPotionActive(BuffList.spellReflect.id));
	}

	/** Holds whoever may be held, for so many ticks. Returns those, for the screens to draw. */
	static List<EntityLivingBase> hold(List<EntityLivingBase> targets, int ticks){
		List<EntityLivingBase> held = new ArrayList<EntityLivingBase>();
		for (EntityLivingBase target : targets){
			if (!holdable(target)) continue;
			Held chain = new Held();
			chain.world = target.worldObj;
			chain.x = target.posX;
			chain.y = target.posY;
			chain.z = target.posZ;
			chain.left = ticks;
			HELD.put(target, chain);
			// the hold below is what keeps them; this lets their own game stand still instead of being pulled back
			target.addPotionEffect(new BuffEffectEntangled(ticks, 0));
			if (target.ridingEntity != null) target.mountEntity(null);
			held.add(target);
		}
		return held;
	}

	static boolean holds(EntityLivingBase entity){
		return HELD.containsKey(entity);
	}

	/** Once a server tick. */
	static void tick(){
		for (Iterator<Map.Entry<EntityLivingBase, Held>> it = HELD.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<EntityLivingBase, Held> each = it.next();
			if (!pull(each.getKey(), each.getValue())) it.remove();
		}
	}

	/** One tick of one chain; false when it lets go. */
	private static boolean pull(EntityLivingBase entity, Held chain){
		if (--chain.left < 0 || entity.isDead || entity.getHealth() <= 0.0F || entity.worldObj != chain.world) return false;
		EntityPlayerMP player = entity instanceof EntityPlayerMP ? (EntityPlayerMP)entity : null;
		if (player != null && (player.playerNetServerHandler == null || player.capabilities.isCreativeMode)) return false;
		if (entity.ridingEntity != null) entity.mountEntity(null);
		// one in the air may come down, never up
		if (entity.posY < chain.y) chain.y = entity.posY;
		if (ArsenalRules.strayed(entity.posX - chain.x, entity.posY - chain.y, entity.posZ - chain.z)){
			if (player != null) player.setPositionAndUpdate(chain.x, chain.y, chain.z);
			else entity.setPosition(chain.x, chain.y, chain.z);
		}
		entity.motionX = 0.0D;
		entity.motionZ = 0.0D;
		if (entity.motionY > 0.0D) entity.motionY = 0.0D;
		if (player != null) HeldPlayers.support(player);
		return true;
	}

	static void forget(EntityPlayer player){
		HELD.remove(player);
	}

	static void forgetWorld(World world){
		for (Iterator<Held> it = HELD.values().iterator(); it.hasNext(); )
			if (it.next().world == world) it.remove();
	}
}
