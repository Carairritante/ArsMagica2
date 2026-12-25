package am2.client.guardian;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import org.lwjgl.opengl.GL11;

/** The Ender Boots as an item: the pair itself, not a picture of it. */
public final class EnderBootsItemRenderer implements IItemRenderer {
	@Override
	public boolean handleRenderType(ItemStack item, ItemRenderType type){
		return type == ItemRenderType.INVENTORY || type == ItemRenderType.ENTITY || type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper){
		return type == ItemRenderType.ENTITY;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack item, Object... data){
		double age = GuardianDraw.now() * 20.0D % 72000.0D;
		GL11.glPushMatrix();
		if (type == ItemRenderType.INVENTORY){
			// y goes down on a screen
			GL11.glTranslatef(8, 0.6F, 0);
			GL11.glScalef(0.98F, -0.98F, 0.98F);
			GL11.glRotatef(18, 1, 0, 0);
			GL11.glRotatef(-38, 0, 1, 0);
		}else{
			boolean hand = type == ItemRenderType.EQUIPPED_FIRST_PERSON;
			float s = hand ? 0.036F : 0.06F;
			if (type == ItemRenderType.ENTITY) GL11.glTranslatef(0, 0.72F, 0);
			else GL11.glTranslatef(0.5F, 0.9F, 0.5F);
			GL11.glScalef(s, s, s);
			if (type != ItemRenderType.ENTITY) GL11.glRotatef(-45, 0, 1, 0);
		}
		for (int side = 1; side >= -1; side -= 2){
			GL11.glPushMatrix();
			GL11.glTranslatef(3.4F * side, 0, side > 0 ? 0 : -1.0F);
			EnderBootsModel.boot(side, type == ItemRenderType.EQUIPPED_FIRST_PERSON ? 0.0D : 0.35D, age, false);
			GL11.glPopMatrix();
		}
		GL11.glPopMatrix();
	}
}
