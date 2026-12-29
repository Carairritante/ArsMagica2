package am2.entities;

import am2.bosses.magic.SpellElement;
import am2.damage.DamageSources;
import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import am2.items.ItemEssence;
import am2.items.ItemOre;
import am2.items.ItemsCommonProxy;
import am2.spell.SpellHelper;
import am2.utility.NPCSpells;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** Fast and reckless: claws that burn, an eruption around it and three bolts of fire in a row. Water and frost put it out. */
public class EntityFireElemental extends EntityElemental{

	/** Kept for the old way of cooking what lies around: the item that it cooks. */
	private static final int COOKS = 19;

	public EntityFireElemental(World world){
		super(world, ElementalRules.FIRE);
		isImmuneToFire = true;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(COOKS, 0);
	}

	@Override
	protected int lesserLife(){
		return 15;
	}

	@Override
	protected boolean casts(){
		return true;
	}

	@Override
	protected DamageSource source(int which){
		return which == ElementalRules.BURST ? DamageSources.causeEntityFireDamage(this) : super.source(which);
	}

	@Override
	protected void preparing(int which, int tick, EntityLivingBase target){
		if (which == ElementalRules.CAST && !isLesser() && (tick == 6 || tick == 12)) bolt(target);
	}

	@Override
	protected void land(int which, EntityLivingBase target){
		if (which == ElementalRules.CAST) bolt(target);
		else super.land(which, target);
	}

	private void bolt(EntityLivingBase target){
		if (target == null) return;
		double dx = target.posX - posX, dz = target.posZ - posZ, dy = target.boundingBox.minY + target.height * 0.5D - posY - getEyeHeight();
		rotationPitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		playSound("arsmagica2:guardian.fire.bolt", 1.5F, 1.1F);
		SpellHelper.instance.applyStackStage(NPCSpells.instance.fireBolt, this, null, posX, posY, posZ, 0, worldObj, false, false, 0);
	}

	@Override
	protected void struck(EntityLivingBase e){
		e.setFire(isLesser() ? 2 : 5);
		push(e, posX, posZ, 0.4D, 0.2D);
	}

	@Override
	protected void burst(EntityLivingBase e){
		e.setFire(8);
		push(e, posX, posZ, 0.9D, 0.5D);
	}

	@Override
	protected float feels(SpellElement element, DamageSource source){
		return element == SpellElement.FIRE ? 0 : element == SpellElement.FROST || element == SpellElement.WATER ? ElementalRules.WEAK : 1;
	}

	@Override
	public void onLivingUpdate(){
		// rain and water eat it
		if (!worldObj.isRemote && isWet()) attackEntityFrom(DamageSource.drown, isLesser() ? 1 : 4);
		super.onLivingUpdate();
	}

	@Override
	protected void spoils(int looting){
		leaves(ItemsCommonProxy.essence, ItemEssence.META_FIRE, 1, 2, 1, looting);
		leaves(Items.blaze_powder, 0, 2, 4, 1, looting);
		leaves(Items.blaze_rod, 0, 1, 2, 0.5D, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_SUNSTONE, 1, 1, 0.3D, looting);
	}

	/** Its fire is drawn with its body. */
	@Override
	public boolean isBurning(){
		return false;
	}

	@Override
	protected boolean isValidLightLevel(){
		return true;
	}

	@Override
	public int getBrightnessForRender(float partial){
		return 0xF000F0;
	}

	@Override
	public float getBrightness(float partial){
		return 1.0F;
	}

	@Override
	protected String voice(String what){
		return "arsmagica2:" + (what.equals("strike") ? "guardian.fire.claw" : what.equals("gather") ? "guardian.fire.gather" : what.equals("cast") ? "guardian.fire.whoosh"
				: what.equals("hurt") ? "guardian.fire.hit" : what.equals("death") ? "guardian.fire.shatter" : what.equals("idle") ? "mob.fireguardian.idle" : "guardian.earth.impact");
	}
}
