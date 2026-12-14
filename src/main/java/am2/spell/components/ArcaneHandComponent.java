package am2.spell.components;

import am2.AMCore;
import am2.api.ArsMagicaApi;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.component.interfaces.ISpellShape;
import am2.api.spell.enums.Affinity;
import am2.items.ItemsCommonProxy;
import am2.particles.AMParticle;
import am2.particles.ParticleApproachPoint;
import am2.spell.SpellUtils;
import am2.spell.shapes.AoE;
import am2.spell.shapes.Beam;
import am2.spell.shapes.Chain;
import am2.spell.shapes.Channel;
import am2.spell.shapes.Projectile;
import am2.spell.shapes.Self;
import am2.spell.shapes.Touch;
import am2.spell.telekinesis.ArcaneHand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Random;

/**
 * Silver Spell, the Arcane Hand: grabs, holds and throws what the caster aims at (creatures, players, blocks,
 * items, projectiles). Telekinesis stays what it always was, a pull of items and experience; the hand is this part.
 * It works with the Channel, Touch, Projectile, Beam, AoE and Chain shapes, and with Self inside the Fall contingency; the work is done by {@link ArcaneHand}.
 */
public class ArcaneHandComponent implements ISpellComponent{

	public static final int COMPONENT_ID = 105;

	/** The Golden Colossus Hand overrides this: no size limit, many more things at once, and the crush. */
	protected boolean grand(){
		return false;
	}

	@Override
	public boolean applyEffectBlock(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, double impactX, double impactY, double impactZ, EntityLivingBase caster){
		ArcaneHand.inGrand(grand());
		try{
			return block(stack, world, blockx, blocky, blockz, blockFace, caster);
		}finally{
			ArcaneHand.inGrand(false);
		}
	}

	@Override
	public boolean applyEffectEntity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		ArcaneHand.inGrand(grand());
		try{
			return entity(stack, world, caster, target);
		}finally{
			ArcaneHand.inGrand(false);
		}
	}

	private boolean block(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, EntityLivingBase caster){
		ISpellShape shape = SpellUtils.instance.getShapeForStage(stack, 0);
		// a zone, wave, wall or rune never tears blocks out
		if (ArcaneHand.effectKind() != 0) return false;
		if (world.isRemote || !(caster instanceof EntityPlayerMP) || !ArcaneHand.supports(shape)) return false;
		EntityPlayerMP player = (EntityPlayerMP)caster;
		if (shape instanceof Touch) return ArcaneHand.touchBlock(stack, player, blockx, blocky, blockz, blockFace);
		if (shape instanceof Projectile) return ArcaneHand.hookBlock(stack, player, blockx, blocky, blockz, blockFace);
		if (shape instanceof AoE) return ArcaneHand.groupBlock(stack, player, blockx, blocky, blockz, blockFace);
		return false;
	}

	private boolean entity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		// the shape decides how the hand acts: Channel holds, Touch grabs and throws, Projectile hooks, Beam drags
		ISpellShape shape = SpellUtils.instance.getShapeForStage(stack, 0);
		if (!ArcaneHand.supports(shape)){
			if (!world.isRemote && caster instanceof EntityPlayerMP) ArcaneHand.unsupported((EntityPlayerMP)caster);
			return false;
		}
		if (world.isRemote) return true;
		if (!(caster instanceof EntityPlayerMP)){
			ArcaneHand.trace("%s is not a player: nothing to do", caster == null ? "null" : caster.getClass().getSimpleName());
			return false;
		}
		EntityPlayerMP player = (EntityPlayerMP)caster;
		if (!(shape instanceof Channel)) ArcaneHand.trace("%s reaches %s, effect %d", shape.getClass().getSimpleName(), target == null ? "null" : target.getClass().getSimpleName(), ArcaneHand.effectKind());
		// left on the ground by a zone, wave, wall or rune: only the owner's own hand counts, the rest of the time it does nothing
		if (ArcaneHand.effectKind() != 0) return ArcaneHand.field(stack, player, target, ArcaneHand.effectKind());
		if (shape instanceof Touch) return ArcaneHand.touch(stack, player, target);
		if (shape instanceof Projectile) return ArcaneHand.hook(stack, player, target, false);
		if (shape instanceof Beam) return ArcaneHand.hook(stack, player, target, true);
		if (shape instanceof AoE) return ArcaneHand.group(stack, player, target, false);
		if (shape instanceof Chain) return ArcaneHand.group(stack, player, target, true);
		if (shape instanceof Self) return ArcaneHand.cushion(stack, player);
		ArcaneHand.channel(stack, player);
		return true;
	}

	@Override
	public float manaCost(EntityLivingBase caster){
		return 20;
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
		// holding something, the tether is drawn instead
		if (AMCore.proxy.arcaneHandHolding(caster)) return;
		// right at the caster's eyes one spark fills the view
		if (caster != null && AMCore.proxy.arcaneHandSpell(caster) && caster.getDistanceSq(x, y, z) < 6.25D) return;

		AMParticle effect = (AMParticle)AMCore.instance.proxy.particleManager.spawn(world, "arcane", x - 0.5 + rand.nextDouble(), y - 0.5 + rand.nextDouble(), z - 0.5 + rand.nextDouble());
		if (effect != null){
			effect.AddParticleController(new ParticleApproachPoint(effect, x, y, z, 0.025f, 0.025f, 1, false));
			effect.setRGBColorF(0.8f, 0.3f, 0.7f);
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
				Blocks.sticky_piston,
				Items.ender_eye,
				Blocks.chest
		};
	}

	@Override
	public float getAffinityShift(Affinity affinity){
		return 0.001f;
	}
}
