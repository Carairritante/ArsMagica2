package am2.spell.components;

import am2.items.ItemsCommonProxy;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * The Golden spell above the Arcane Hand: the same hand, with no limit to how big a creature it takes, up to 24 at
 * once, and, with the Dismembering modifier, a crush that kills the weak outright and breaks the strong.
 */
public class ColossusHandComponent extends ArcaneHandComponent{

	public static final int COLOSSUS_ID = 106;

	@Override
	protected boolean grand(){
		return true;
	}

	@Override
	public float manaCost(net.minecraft.entity.EntityLivingBase caster){
		return 60;
	}

	@Override
	public int getID(){
		return COLOSSUS_ID;
	}

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_PURPLE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE),
				Items.nether_star,
				Blocks.obsidian,
				Blocks.chest
		};
	}
}
