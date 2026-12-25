package am2.armor;

import am2.armor.ender.EnderBootsRules;
import am2.playerextensions.ExtendedProperties;
import am2.texture.ResourceManager;
import com.google.common.collect.Multimap;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.List;
import java.util.UUID;

/** Drop of the Ender Guardian. What they do is in am2.armor.ender.EnderBoots. */
public class ItemEnderBoots extends AMArmor{

	private static final UUID SPEED = UUID.fromString("5b0c4a5e-7d0f-4f1e-9a53-2f6b8d1c3e01"), KNOCKBACK = UUID.fromString("5b0c4a5e-7d0f-4f1e-9a53-2f6b8d1c3e02");

	public ItemEnderBoots(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial enumarmormaterial, int par3, int par4){
		super(inheritFrom, enumarmormaterial, par3, par4);
	}

	@Override
	public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor, DamageSource source, double damage, int slot){
		return new ArmorProperties(EnderBootsRules.PRIORITY, EnderBootsRules.ABSORB, 1000);
	}

	@Override
	public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot){
		return 6;
	}

	/** A fifth of what other pieces wear away. */
	@Override
	public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot){
		if (source != DamageSource.outOfWorld && source != DamageSource.inWall && source != DamageSource.drown && source != DamageSource.starve) stack.damageItem(damage * 2, entity);
	}

	@Override
	public Multimap getAttributeModifiers(ItemStack stack){
		Multimap all = super.getAttributeModifiers(stack);
		all.put(SharedMonsterAttributes.movementSpeed.getAttributeUnlocalizedName(), new AttributeModifier(SPEED, "Ender Boots speed", EnderBootsRules.SPEED, 2));
		all.put(SharedMonsterAttributes.knockbackResistance.getAttributeUnlocalizedName(), new AttributeModifier(KNOCKBACK, "Ender Boots footing", EnderBootsRules.KNOCKBACK, 0));
		return all;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public ModelBiped getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, int armorSlot){
		return am2.client.guardian.EnderBootsModel.INSTANCE;
	}

	/** The model brings its own; the game only needs one that exists. */
	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type){
		return "minecraft:textures/blocks/obsidian.png";
	}

	@Override
	public void registerIcons(IIconRegister par1IconRegister){
		this.itemIcon = ResourceManager.RegisterTexture("ender_boots", par1IconRegister);
	}

	@Override
	public void onArmorTick(World world, EntityPlayer player, ItemStack itemStack){
		if (player.posY >= world.getActualHeight() && ExtendedProperties.For(player).getIsFlipped())
			ExtendedProperties.For(player).toggleFlipped();
	}

	@Override
	public void addInformation(ItemStack par1ItemStack, EntityPlayer par2EntityPlayer, List par3List, boolean par4){
		par3List.add(StatCollector.translateToLocal("am2.tooltip.ender_boots"));
		for (int i = 1; i <= 5; i++) par3List.add(StatCollector.translateToLocal("am2.tooltip.ender_boots." + i));
		super.addInformation(par1ItemStack, par2EntityPlayer, par3List, par4);
	}
}
