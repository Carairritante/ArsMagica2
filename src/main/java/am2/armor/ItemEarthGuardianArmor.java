package am2.armor;

import am2.armor.earth.EarthArmorRules;
import am2.armor.earth.EarthArmorState;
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

public class ItemEarthGuardianArmor extends AMArmor{

	public ItemEarthGuardianArmor(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial enumarmormaterial, int par3, int par4){
		super(inheritFrom, enumarmormaterial, par3, par4);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, int armorSlot){
		return am2.client.guardian.EarthArmorBody.INSTANCE;
	}

	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type){
		return "arsmagica2:textures/guardian/earth_body.png";
	}

	@Override
	public void addInformation(ItemStack par1ItemStack, EntityPlayer par2EntityPlayer, List par3List, boolean par4){
		par3List.add(StatCollector.translateToLocal("am2.tooltip.earth_armor"));
		long now = par2EntityPlayer == null || par2EntityPlayer.worldObj == null ? 0 : par2EntityPlayer.worldObj.getTotalWorldTime();
		int rest = EarthArmorState.rest(par1ItemStack, now);
		par3List.add(StatCollector.translateToLocalFormatted("am2.tooltip.earth_armor.plates", EarthArmorState.plates(par1ItemStack), EarthArmorRules.PLATES));
		par3List.add(rest > 0 ? StatCollector.translateToLocalFormatted("am2.tooltip.earth_armor.rests", (rest + 19) / 20) : StatCollector.translateToLocal("am2.tooltip.earth_armor.ready"));
		for (int i = 1; i <= 4; i++) par3List.add(StatCollector.translateToLocal("am2.tooltip.earth_armor.power" + i));
	}

	@Override
	public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot){
		return 20;
	}

	/** A priority of its own: Forge adds the shares of the pieces that have the same one, and nobody should be untouchable. */
	@Override
	public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor, DamageSource source, double damage, int slot){
		return new ArmorProperties(5, 0.8D, Integer.MAX_VALUE);
	}

	/**
	 * Living rock: it wears out slowly, mends itself (EarthArmorPower) and never breaks, so that a blow that kills does not
	 * take away the heart that would have stopped it.
	 */
	@Override
	public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot){
		if (source == DamageSource.fall || source == DamageSource.inWall || source == DamageSource.drown || source == DamageSource.starve || source == DamageSource.outOfWorld) return;
		if (entity instanceof EntityPlayer && ((EntityPlayer)entity).capabilities.isCreativeMode) return;
		stack.setItemDamage(EarthArmorRules.worn(stack.getItemDamage(), damage, stack.getMaxDamage()));
	}

	@Override
	public void getSubItems(Item par1, CreativeTabs par2CreativeTabs, List par3List){
		par3List.add(ItemsCommonProxy.earthArmorEnchanted.copy());
	}

	@Override
	public void registerIcons(IIconRegister par1IconRegister){
	}
}
