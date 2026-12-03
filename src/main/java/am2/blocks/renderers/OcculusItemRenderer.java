package am2.blocks.renderers;

import am2.AMCore;
import am2.blocks.BlocksClientProxy;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import org.lwjgl.opengl.GL11;

/**
 * Centres the remastered Oculus held in hand. {@link TechneBlockRenderHandler} draws it from the corner of the
 * block, which suits the inventory icon but leaves the held block half a block up and to the side. The icon,
 * dropped items and the classic look keep going through that handler.
 */
@SideOnly(Side.CLIENT)
public final class OcculusItemRenderer implements IItemRenderer {
	/**
	 * Extra height in first person, in blocks of the item: the model is lower and narrower than a full block,
	 * so centred like one its eye would stay below the edge of the screen.
	 */
	private static final float FIRST_PERSON_LIFT = 0.4F;
	/** Quarter turn in first person: otherwise only the back of the eye shows. */
	private static final float FIRST_PERSON_TURN = -90.0F;

	@Override
	public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
		boolean held = type == ItemRenderType.EQUIPPED || type == ItemRenderType.EQUIPPED_FIRST_PERSON;
		return held && !AMCore.config.classicModels();
	}

	@Override
	public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
		// Forge then moves the origin half a block back on each axis, to where a vanilla block in hand starts
		return helper == ItemRendererHelper.EQUIPPED_BLOCK;
	}

	@Override
	public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
		GL11.glPushMatrix();
		if (type == ItemRenderType.EQUIPPED_FIRST_PERSON) {
			GL11.glTranslatef(0.0F, FIRST_PERSON_LIFT, 0.0F);
			// About the vertical axis through the middle of the item
			GL11.glTranslatef(0.5F, 0.0F, 0.5F);
			GL11.glRotatef(FIRST_PERSON_TURN, 0.0F, 1.0F, 0.0F);
			GL11.glTranslatef(-0.5F, 0.0F, -0.5F);
		}
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		TileEntityRendererDispatcher.instance.renderTileEntityAt(BlocksClientProxy.occulusInventoryRenderer, 0.0D, 0.0D, 0.0D, 0.0F);
		GL11.glPopMatrix();
	}
}
