package am2.armor;

import am2.armor.water.TideOrbs;
import am2.armor.water.TideRules;
import am2.items.ItemsCommonProxy;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.StatCollector;

import java.util.List;

public class ItemWaterGuardianOrbs extends AMArmor{

	public ItemWaterGuardianOrbs(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial enumarmormaterial, int par3, int par4){
		super(inheritFrom, enumarmormaterial, par3, par4);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, int armorSlot){
		return am2.client.guardian.ModelTideOrbs.INSTANCE;
	}

	@Override
	public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot){
		return 8;
	}

	/** Counted by itself, after the other pieces of the Guardians: with a priority of its own its part multiplies theirs instead of adding up to immunity. */
	@Override
	public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor, DamageSource source, double damage, int slot){
		return new ArmorProperties(TideRules.PRIORITY, TideRules.ABSORB, 1000);
	}

	/** Water does not burn, and it wears at half the pace of the others. */
	@Override
	public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot){
		if (!source.isFireDamage()) super.damageArmor(entity, stack, source, (damage + 1) / 2, slot);
	}

	@Override
	public void addInformation(ItemStack par1ItemStack, EntityPlayer par2EntityPlayer, List par3List, boolean par4){
		par3List.add(StatCollector.translateToLocal("am2.tooltip.water_orbs"));
		for (String power : new String[]{"drops", "step", "body", "tide", "stats"}) par3List.add(StatCollector.translateToLocal("am2.tooltip.water_orbs." + power));
		if (par2EntityPlayer != null && par2EntityPlayer.worldObj != null) par3List.add(StatCollector.translateToLocalFormatted("am2.tooltip.water_orbs.now", TideOrbs.orbs(par1ItemStack), TideRules.ORBS, StatCollector.translateToLocal(TideOrbs.ready(par1ItemStack, par2EntityPlayer.worldObj) ? "am2.tooltip.water_orbs.ready" : "am2.tooltip.water_orbs.resting")));
	}

	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type){
		// the model is drawn without one, but the game binds something
		return "textures/models/armor/gold_layer_2.png";
	}

	@Override
	public void getSubItems(Item par1, CreativeTabs par2CreativeTabs, List par3List){
		par3List.add(ItemsCommonProxy.waterOrbsEnchanted.copy());
	}

	@Override
	public void registerIcons(IIconRegister par1IconRegister){
	}
}
