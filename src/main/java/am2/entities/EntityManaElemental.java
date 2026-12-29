package am2.entities;

import am2.bosses.magic.SpellElement;
import am2.damage.DamageSources;
import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import am2.items.ItemEssence;
import am2.items.ItemOre;
import am2.items.ItemsCommonProxy;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** Lives on the mana of others: it steals it with every blow and heals with it. Take all of its own and it falls apart. */
public class EntityManaElemental extends EntityElemental{

	/** When the first two of its three lashes fall. The third is when the act lands. */
	public static final int[] LASHES = {8, 13};
	private static final int ROBBED = 21;

	public EntityManaElemental(World world){
		super(world, ElementalRules.MANA);
		ExtendedProperties.For(this).setMagicLevelWithMana(15);
		getNavigator().setAvoidsWater(true);
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(ROBBED, 0);
	}

	/** Whom its lashes reach, so that the clients can draw them. 0 when they reach nobody. */
	public final int robbed(){
		return dataWatcher.getWatchableObjectInt(ROBBED);
	}

	@Override
	protected boolean casts(){
		return true;
	}

	@Override
	protected double castRange(){
		return isLesser() ? 5 : 10;
	}

	@Override
	protected float lesserStrike(){
		return 1;
	}

	@Override
	protected DamageSource source(int which){
		return which == ElementalRules.STRIKE ? super.source(which) : DamageSources.causeEntityMagicDamage(this);
	}

	@Override
	protected void preparing(int which, int tick, EntityLivingBase target){
		if (which == ElementalRules.CAST && !isLesser() && (tick == LASHES[0] || tick == LASHES[1])) whip(target);
		if (which == ElementalRules.CAST && tick == 1) dataWatcher.updateObject(ROBBED, 0);
	}

	@Override
	protected void land(int which, EntityLivingBase target){
		if (which == ElementalRules.CAST) whip(target);
		else super.land(which, target);
	}

	/** Raw mana that lashes out. Hiding behind something while it raises its arms avoids it. */
	private void whip(EntityLivingBase target){
		boolean reached = target != null && target.isEntityAlive() && getEntitySenses().canSee(target) && getDistanceToEntity(target) <= castRange() + 5;
		dataWatcher.updateObject(ROBBED, reached ? target.getEntityId() : 0);
		if (!reached) return;
		playSound("arsmagica2:guardian.arcane.lance", 1.4F, 1.2F);
		int damage = isLesser() ? 1 : rules.cast;
		if (target.attackEntityFrom(DamageSources.causeEntityMagicDamage(this), damage)) steal(target, 10 * ExtendedProperties.For(target).getMagicLevel(), 0.04D);
	}

	private void steal(EntityLivingBase from, double least, double share){
		ExtendedProperties theirs = ExtendedProperties.For(from), own = ExtendedProperties.For(this);
		float taken = (float)Math.min(theirs.getCurrentMana(), isLesser() ? least : Math.max(least, theirs.getMaxMana() * share));
		if (taken <= 0) return;
		theirs.setCurrentMana(theirs.getCurrentMana() - taken);
		theirs.forceSync();
		own.setCurrentMana(Math.min(own.getMaxMana(), own.getCurrentMana() + taken));
		heal(isLesser() ? taken > 100 ? 1 : 0 : Math.min(8, 2 + taken / 100));
	}

	@Override
	protected void struck(EntityLivingBase e){
		steal(e, 10 * ExtendedProperties.For(e).getMagicLevel(), 0.05D);
		push(e, posX, posZ, 0.4D, 0.2D);
	}

	@Override
	protected void burst(EntityLivingBase e){
		steal(e, 0, 0.15D);
		push(e, posX, posZ, 0.7D, 0.6D);
	}

	@Override
	protected float feels(SpellElement element, DamageSource source){
		return element == SpellElement.ARCANE ? 0.75F : 1;
	}

	@Override
	public void onUpdate(){
		if (!worldObj.isRemote && isEntityAlive() && ExtendedProperties.For(this).getCurrentMana() <= 0) attackEntityFrom(DamageSource.outOfWorld, 500);
		super.onUpdate();
	}

	@Override
	protected void spoils(int looting){
		leaves(ItemsCommonProxy.essence, ItemEssence.META_ARCANE, 1, 2, 1, looting);
		leaves(ItemsCommonProxy.manaCake, 0, 1, 3, 1, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_PURIFIEDVINTEUM, 1, 3, 0.8D, looting);
		leaves(ItemsCommonProxy.essence, ItemEssence.META_PURE, 1, 1, 0.08D, looting);
	}

	@Override
	protected String voice(String what){
		return "arsmagica2:" + (what.equals("strike") ? "guardian.arcane.cut" : what.equals("gather") ? "guardian.arcane.gather" : what.equals("cast") ? "guardian.arcane.rune"
				: what.equals("hurt") ? "guardian.arcane.hit" : what.equals("death") ? "guardian.arcane.shatter" : what.equals("idle") ? "mob.arcaneguardian.idle" : "guardian.arcane.rune");
	}

	/** It floats. */
	@Override
	protected void func_145780_a(int x, int y, int z, net.minecraft.block.Block block){
	}

	@Override
	protected void fall(float distance){
	}
}
