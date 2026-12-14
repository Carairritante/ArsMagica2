package am2.spell.components;

import am2.items.ItemsCommonProxy;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * The Golden spell above Dismantle: World Slash. One long drawn line that cuts everything along it, a long way
 * out, and takes a share of the health of what it cuts.
 */
public class WorldSlashComponent extends DismantleComponent{

	public static final int WORLD_SLASH_ID = 108;

	@Override
	protected boolean golden(){
		return true;
	}

	@Override
	public float manaCost(net.minecraft.entity.EntityLivingBase caster){
		return 120;
	}

	@Override
	public int getID(){
		return WORLD_SLASH_ID;
	}

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_PURPLE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE),
				Items.nether_star,
				Items.diamond_sword,
				Blocks.obsidian
		};
	}
}
