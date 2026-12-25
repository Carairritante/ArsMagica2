package am2.client.guardian;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import org.lwjgl.opengl.GL11;

/** The Water Orbs in a slot, in a hand and on the ground: the same thing that is worn, with nobody in it. */
public final class TideItemRenderer implements IItemRenderer{
	@Override
	public boolean handleRenderType(ItemStack item, ItemRenderType type){
		return type != ItemRenderType.FIRST_PERSON_MAP;
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper){
		return true;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack item, Object... data){
		GL11.glPushMatrix();
		// a block goes from 0 to 1 in a hand, and around the middle elsewhere
		if (type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON) GL11.glTranslatef(0.5F, 0.5F, 0.5F);
		float size = type == ItemRenderType.INVENTORY ? 1.28F : type == ItemRenderType.ENTITY ? 1.0F : 1.1F;
		GL11.glScalef(size, size, size);
		GL11.glRotatef(type == ItemRenderType.INVENTORY ? 100 : 0, 0, 1, 0);
		// models hang head down
		GL11.glRotatef(180, 1, 0, 0);
		GL11.glTranslatef(0, -1.06F, 0);
		ModelTideOrbs.INSTANCE.item(0.0625F);
		GL11.glPopMatrix();
	}
}
