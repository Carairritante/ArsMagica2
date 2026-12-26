package am2.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;

/** Obsidian with threads of stolen mana inside. It only exists in Orathion's place. */
public class BlockManaVein extends AMBlock{

	protected BlockManaVein(){
		super(Material.rock);
		setHardness(50.0f);
		setResistance(2000.0f);
		setLightLevel(0.55f);
		setStepSound(Block.soundTypePiston);
		setUnlocalizedNameAndID("arsmagica2:manaVein");
	}
}
