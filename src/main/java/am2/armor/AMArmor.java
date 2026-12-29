package am2.armor;

import am2.api.items.armor.ArmorTextureEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.ISpecialArmor;
import net.minecraftforge.common.MinecraftForge;

import java.util.List;

public class AMArmor extends ItemArmor implements ISpecialArmor{

	private static final int maxDamageArray[] = {
			11, 16, 15, 13
	};
	public final int armorType;
	public final int damageReduceAmount;
	private final ArsMagicaArmorMaterial material;
	private final int damageReduction;
	private final float infusionCost;
	private final float infusionRepair;

	public static final String NBT_KEY_AMPROPS = "AMArmorProperties";
	public static final String NBT_KEY_EFFECTS = "armorEffects";
	public static final String NBT_KEY_TOTALXP = "infusedXP";
	public static final String NBT_KEY_ARMORLEVEL = "XPLevel";
	public static final String INFUSION_DELIMITER = "\\|";

	public AMArmor(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial enumarmormaterial, int par3, int par4){
		super(inheritFrom, par3, par4);
		material = enumarmormaterial;
		armorType = par4;
		damageReduceAmount = 0;
		setMaxDamage(enumarmormaterial.func_40576_a(par4));
		maxStackSize = 1;
		damageReduction = enumarmormaterial.getDamageReductionAmount(par4);
		infusionCost = enumarmormaterial.getInfusionCost();
		infusionRepair = enumarmormaterial.getInfusionRepair();
	}

	public AMArmor setUnlocalizedAndTextureName(String name){
		this.setUnlocalizedName(name);
		setTextureName(name);
		return this;
	}

	@Override
	public int getItemEnchantability(){
		return material.getEnchantability();
	}

	static int[] getMaxDamageArray(){
		return maxDamageArray;
	}

	public int GetDamageReduction(){
		return damageReduction;
	}

	public float GetInfusionCost(){
		return infusionCost;
	}

	public float GetInfusionRepair(){
		return infusionRepair;
	}

	public int getMaterialID(){
		return material.getMaterialID();
	}

	@Override
	public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot){
		return GetDamageReduction();
	}

	private int GetArsMagicatArmorReductionFromSlot(EntityPlayer player, int armorSlot){
		AMArmor armor = (AMArmor)player.inventory.armorInventory[armorSlot].getItem();
		return armor.GetDamageReduction();
	}

	@Override
	public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor, DamageSource source, double damage, int slot){
		AMArmor armorItem = (AMArmor)armor.getItem();
		ArmorProperties ap = new ArmorProperties(1, material.getDamageReduceRatio(slot), 1000);
		return ap;
	}

	@Override
	public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot){
		if (source == DamageSource.onFire){
			stack.damageItem(damage * 7, entity);
		}else if (source == DamageSource.fall || source == DamageSource.inWall || source == DamageSource.drown || source == DamageSource.starve || source == DamageSource.outOfWorld){
			return;
		}else if (source == DamageSource.magic){
			stack.damageItem(damage * 7, entity);
		}else{
			stack.damageItem(damage * 10, entity);
		}
	}

	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, int slot){
		if (material != ArsMagicaArmorMaterial.MAGE) return super.getArmorModel(wearer, stack, slot);
		return am2.client.armor.MageVestments.forPiece(armorType);
	}

	/** Shared by the inventory and NEI. A recipe preview can have no player or equipment. */
	@Override
	@cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
	@SuppressWarnings({"rawtypes", "unchecked"})
	public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced){
		super.addInformation(stack, player, lines, advanced);
		if (material != ArsMagicaArmorMaterial.MAGE) return;

		final String key = "am2.tooltip.mage.";
		// Item types start at the head, Forge's equipped slots start at the feet.
		int reduction = Math.round(100 * material.getDamageReduceRatio(3 - armorType));
		lines.add(StatCollector.translateToLocalFormatted(key + "protection", reduction));
		lines.add(StatCollector.translateToLocal(key + "repair"));

		int worn = 0;
		boolean known = player != null && player.inventory != null && player.inventory.armorInventory != null;
		if (known){
			for (ItemStack piece : player.inventory.armorInventory){
				if (piece != null && piece.getItem() instanceof AMArmor
						&& ((AMArmor)piece.getItem()).material == ArsMagicaArmorMaterial.MAGE) worn++;
			}
		}
		if (!known) lines.add(StatCollector.translateToLocal(key + "requires"));
		else if (worn == 4) lines.add(StatCollector.translateToLocal(key + "active"));
		else lines.add(StatCollector.translateToLocalFormatted(key + "progress", worn));

		String color = worn == 4 ? "\u00a7a" : "\u00a77";
		lines.add(color + StatCollector.translateToLocal(key + "damage"));
		lines.add(color + StatCollector.translateToLocal(key + "duration"));
		lines.add(color + StatCollector.translateToLocal(key + "regeneration"));
		lines.add(color + StatCollector.translateToLocal(key + "upkeep"));
	}

	@Override
	public String getArmorTexture(ItemStack stack, Entity entity, int slot, String type){
		int armorType = -1;
		if (stack.getItem() instanceof AMArmor){
			armorType = ((AMArmor)stack.getItem()).renderIndex;
		}

		ArmorTextureEvent event = new ArmorTextureEvent(slot, armorType);
		MinecraftForge.EVENT_BUS.post(event);

		return event.texture;
	}

	@Override
	public boolean hasEffect(ItemStack stack, int pass){
		if (stack.hasTagCompound() && stack.stackTagCompound.hasKey(NBT_KEY_AMPROPS)){
			String s = ((NBTTagCompound)stack.stackTagCompound.getTag(NBT_KEY_AMPROPS)).getString(NBT_KEY_EFFECTS);
			return s != null && s.length() > 0;
		}
		return false;

	}
}
