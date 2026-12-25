package am2.armor.archmage;

import am2.armor.AMArmor;
import am2.armor.ArsMagicaArmorMaterial;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.ISpecialArmor.ArmorProperties;

import java.util.List;
import java.util.UUID;

/** One piece of the Archmage's armour: how it looks when worn, and what it says about itself. Its powers are in ArchmagePower. */
public class ItemArchmageArmor extends AMArmor {
	private static final UUID STEADY = UUID.fromString("6b0c4f1e-3b1c-4c8e-9d52-1f6f0b7d2a31");
	private static final UUID SWIFT = UUID.fromString("6b0c4f1e-3b1c-4c8e-9d52-1f6f0b7d2a32");
	private static final String[] NAMES = {"hood", "robe", "leggings", "boots"};

	public ItemArchmageArmor(ArmorMaterial inheritFrom, ArsMagicaArmorMaterial material, int renderIndex, int type){
		super(inheritFrom, material, renderIndex, type);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public ModelBiped getArmorModel(EntityLivingBase who, ItemStack stack, int slot){
		return am2.client.guardian.ArchmageBody.of(armorType);
	}

	@Override
	public void onArmorTick(World world, EntityPlayer player, ItemStack stack){
		if (armorType != 1 || world.isRemote || player.ticksExisted % 20 != 0) return;
		float shell = player.getAbsorptionAmount();
		if (shell < ArchmageRules.SHELL) player.setAbsorptionAmount(Math.min(ArchmageRules.SHELL, shell + ArchmageRules.SHELL_EACH));
	}

	@Override
	public ArmorProperties getProperties(EntityLivingBase who, ItemStack armor, DamageSource source, double damage, int slot){
		return new ArmorProperties(ArchmageRules.priority(3 - armorType), ArchmageRules.holds(3 - armorType), Integer.MAX_VALUE);
	}

	/** Pure essence does not wear away: a piece that broke on a deadly blow could not stop it. */
	@Override
	public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot){}

	/** The robe stands like a mountain, the boots are swift. As properties of the item they go when it goes. */
	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public Multimap getAttributeModifiers(ItemStack stack){
		Multimap all = HashMultimap.create(super.getAttributeModifiers(stack));
		if (armorType == 1) all.put(SharedMonsterAttributes.knockbackResistance.getAttributeUnlocalizedName(), new AttributeModifier(STEADY, "Archmage robe", 1.0D, 0));
		if (armorType == 3) all.put(SharedMonsterAttributes.movementSpeed.getAttributeUnlocalizedName(), new AttributeModifier(SWIFT, "Archmage boots", ArchmageRules.SPEED, 2));
		return all;
	}

	@Override
	@SideOnly(Side.CLIENT)
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced){
		String key = "am2.tooltip.archmage." + NAMES[armorType];
		for (int i = 1; StatCollector.canTranslate(key + i); i++) lines.add(StatCollector.translateToLocal(key + i));
		lines.add(StatCollector.translateToLocal(ArchmageRules.full(player) ? "am2.tooltip.archmage.full" : "am2.tooltip.archmage.set"));
		for (int i = 1; StatCollector.canTranslate("am2.tooltip.archmage.set" + i); i++) lines.add(StatCollector.translateToLocalFormatted("am2.tooltip.archmage.set" + i, net.minecraft.client.settings.GameSettings.getKeyDisplayString(am2.AMKeyBindings.ArchmageDomainKey.getKeyCode())));
		super.addInformation(stack, player, lines, advanced);
	}

	@Override
	public EnumRarity getRarity(ItemStack stack){
		return EnumRarity.epic;
	}
}
