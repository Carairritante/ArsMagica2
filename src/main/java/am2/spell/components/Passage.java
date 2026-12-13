package am2.spell.components;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.Affinity;
import am2.items.ItemsCommonProxy;
import am2.spell.flight.FlightToggle;
import am2.spell.phase.Phasing;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Random;

/**
 * Golden Spell, the Arcane Passage: a switch for the caster only. Cast once, the caster walks (or flies) through
 * the blocks around them; cast again, the way closes. While it is on it takes a little of the caster's own mana
 * every second ({@link Phasing}), and it ends by itself when the mana is gone.
 */
public class Passage implements ISpellComponent{

	public static final int COMPONENT_ID = 104;

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ENDER),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_EARTH),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_HIGH_CORE),
				Items.nether_star,
				Items.ender_eye,
				Blocks.obsidian,
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE)
		};
	}

	@Override
	public int getID(){
		return COMPONENT_ID;
	}

	@Override
	public boolean applyEffectBlock(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, double impactX, double impactY, double impactZ, EntityLivingBase caster){
		return false;
	}

	@Override
	public boolean applyEffectEntity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		// only one's own body passes through walls
		if (target != caster || !(target instanceof EntityPlayerMP)) return false;
		if (world.isRemote) return true;
		EntityPlayerMP player = (EntityPlayerMP)target;
		if (AMCore.config != null && !AMCore.config.passageEnabled()){
			player.addChatMessage(new ChatComponentTranslation("am2.passage.disabled"));
			return false;
		}
		boolean on = Phasing.isOn(player);
		// shapes that repeat or fire on their own only turn it on, never off
		if (on && FlightToggle.isRepeatingShape(stack)) return false;
		boolean now = Phasing.castToggle(player);
		if (now) player.addChatMessage(new ChatComponentTranslation("am2.passage.on"));
		else if (on) player.addChatMessage(new ChatComponentTranslation("am2.passage.off"));
		return now || on;
	}

	@Override
	public float manaCost(EntityLivingBase caster){
		// turning it off is free
		if (caster != null && caster.worldObj != null && !caster.worldObj.isRemote && Phasing.isOn(caster)) return 0.0f;
		return AMCore.config == null ? 1500.0f : (float)AMCore.config.passageManaCost();
	}

	@Override
	public float burnout(EntityLivingBase caster){
		if (caster != null && caster.worldObj != null && !caster.worldObj.isRemote && Phasing.isOn(caster)) return 0.0f;
		return AMCore.config == null ? 100.0f : (float)AMCore.config.passageBurnout();
	}

	@Override
	public ItemStack[] reagents(EntityLivingBase caster){
		return null;
	}

	@Override
	public void spawnParticles(World world, double x, double y, double z, EntityLivingBase caster, Entity target, Random rand, int colorModifier){
		for (int i = 0; i < 20; ++i){
			am2.particles.AMParticle particle = (am2.particles.AMParticle)AMCore.proxy.particleManager.spawn(world, rand.nextBoolean() ? "wind" : "ember", x, y + 1.0D, z);
			if (particle != null){
				particle.addRandomOffset(1, 1, 1);
				particle.AddParticleController(new am2.particles.ParticleOrbitEntity(particle, target, 0.15f + rand.nextFloat() * 0.2f, 1, false));
				particle.setMaxAge(24);
				particle.setParticleScale(0.12f);
				particle.setRGBColorF(1.0f, 0.82f + rand.nextFloat() * 0.1f, 0.25f);
			}
		}
	}

	@Override
	public EnumSet<Affinity> getAffinity(){
		return EnumSet.of(Affinity.ENDER, Affinity.EARTH);
	}

	@Override
	public float getAffinityShift(Affinity affinity){
		return 0.1f;
	}
}
