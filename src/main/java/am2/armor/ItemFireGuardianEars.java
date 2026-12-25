package am2.armor;

import am2.armor.fire.FireHelm;
import am2.armor.fire.FireHelmRules;
import am2.items.ItemsCommonProxy;
import am2.proxy.gui.ModelLibrary;
import am2.texture.ResourceManager;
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

/** The helm of the Fire Guardian. What it does is in FireHelm, and how it looks in FireHelmBody. */
public class ItemFireGuardianEars extends AMArmor{
	/** Each piece of a Guardian has a priority of its own, so that what they absorb is multiplied and never adds up to all of it. */
	private static final int PRIORITY = 3;
	private static final double ABSORBS = 0.35D;
	private static final int ARMOUR = 5;

	public ItemFireGuardianEars(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial enumarmormaterial, int par3, int par4){
		super(inheritFrom, enumarmormaterial, par3, par4);
		setMaxDamage(getMaxDamage() * 2);
	}

	@Override
	public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor, DamageSource source, double damage, int slot){
		return new ArmorProperties(PRIORITY, ABSORBS, 1000);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, int armorSlot){
		return ModelLibrary.instance.fireHelm.wear(itemStack);
	}

	@Override
	public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot){
		return ARMOUR;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings("unchecked")
	public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced){
		lines.add(StatCollector.translateToLocal("am2.tooltip.fire_ears"));
		for (int i = 1; i <= 5; i++) lines.add(StatCollector.translateToLocal("am2.tooltip.fire_ears." + i));
		lines.add(StatCollector.translateToLocalFormatted("am2.tooltip.fire_ears.heat", Math.round(FireHelm.heat(stack) * FireHelmRules.MOST)));
		lines.add(StatCollector.translateToLocal(FireHelm.spent(stack) ? "am2.tooltip.fire_ears.spent" : "am2.tooltip.fire_ears.ready"));
	}

	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type){
		return "arsmagica2:" + ResourceManager.getMobTexturePath("bosses/fire_guardian.png");
	}

	@Override
	public void getSubItems(Item par1, CreativeTabs par2CreativeTabs, List par3List){
		par3List.add(ItemsCommonProxy.fireEarsEnchanted.copy());
	}

	@Override
	public void registerIcons(IIconRegister par1IconRegister){
	}
}
