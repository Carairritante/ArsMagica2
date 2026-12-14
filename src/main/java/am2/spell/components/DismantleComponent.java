package am2.spell.components;

import am2.AMCore;
import am2.api.ArsMagicaApi;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.Affinity;
import am2.items.ItemsCommonProxy;
import am2.particles.AMParticle;
import am2.particles.ParticleApproachPoint;
import am2.spell.slash.SlashCasting;
import am2.spell.telekinesis.ArcaneHand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Random;

/**
 * Silver Spell, Dismantle: a cut drawn by the caster. Cast, a screen opens for a few seconds and the caster draws,
 * with the mouse, where the cut goes; creatures that line passes over are cut, and so are some blocks along it.
 * On oneself it cuts the whole way ahead; with another shape it cuts a slab round the point that shape reaches.
 * The work is done by {@link SlashCasting}.
 */
public class DismantleComponent implements ISpellComponent{

	public static final int COMPONENT_ID = 107;

	/** The Golden World Slash overrides this: a longer line, a bigger cut, a share of the health. */
	protected boolean golden(){
		return false;
	}

	@Override
	public boolean applyEffectBlock(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, double impactX, double impactY, double impactZ, EntityLivingBase caster){
		if (world.isRemote) return true;
		if (!(caster instanceof EntityPlayerMP) || ArcaneHand.effectKind() != 0) return false;
		double dx = impactX - caster.posX, dy = impactY - (caster.posY + caster.getEyeHeight()), dz = impactZ - caster.posZ;
		return SlashCasting.open((EntityPlayerMP)caster, stack, Math.sqrt(dx * dx + dy * dy + dz * dz), golden());
	}

	@Override
	public boolean applyEffectEntity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		if (world.isRemote) return true;
		// left on the ground by a zone, wave, wall or rune it does nothing: it would open the screen over and over
		if (!(caster instanceof EntityPlayerMP) || ArcaneHand.effectKind() != 0) return false;
		double center = -1;
		if (target != null && target != caster){
			double dx = target.posX - caster.posX, dy = target.posY + target.height / 2 - (caster.posY + caster.getEyeHeight()), dz = target.posZ - caster.posZ;
			center = Math.sqrt(dx * dx + dy * dy + dz * dz);
		}
		return SlashCasting.open((EntityPlayerMP)caster, stack, center, golden());
	}

	@Override
	public float manaCost(EntityLivingBase caster){
		return 25;
	}

	@Override
	public float burnout(EntityLivingBase caster){
		return ArsMagicaApi.getBurnoutFromMana(manaCost(caster));
	}

	@Override
	public ItemStack[] reagents(EntityLivingBase caster){
		return null;
	}

	@Override
	public void spawnParticles(World world, double x, double y, double z, EntityLivingBase caster, Entity target, Random rand, int colorModifier){
		AMParticle effect = (AMParticle)AMCore.instance.proxy.particleManager.spawn(world, "arcane", x - 0.5 + rand.nextDouble(), y - 0.5 + rand.nextDouble(), z - 0.5 + rand.nextDouble());
		if (effect != null){
			effect.AddParticleController(new ParticleApproachPoint(effect, x, y, z, 0.025f, 0.025f, 1, false));
			effect.setRGBColorF(0.8f, 0.1f, 0.15f);
			if (colorModifier > -1){
				effect.setRGBColorF(((colorModifier >> 16) & 0xFF) / 255.0f, ((colorModifier >> 8) & 0xFF) / 255.0f, (colorModifier & 0xFF) / 255.0f);
			}
		}
	}

	@Override
	public EnumSet<Affinity> getAffinity(){
		return EnumSet.of(Affinity.ARCANE);
	}

	@Override
	public int getID(){
		return COMPONENT_ID;
	}

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_PURPLE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE),
				Items.iron_sword,
				Items.flint,
				Blocks.obsidian
		};
	}

	@Override
	public float getAffinityShift(Affinity affinity){
		return 0.001f;
	}
}
