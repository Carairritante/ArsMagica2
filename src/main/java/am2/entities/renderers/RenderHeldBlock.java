package am2.entities.renderers;

import am2.entities.EntityHeldBlock;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** A block carried by the Arcane Hand: it turns slowly while held and tumbles when thrown. */
public class RenderHeldBlock extends Render {
	private final RenderBlocks blocks = new RenderBlocks();

	public RenderHeldBlock(){
		shadowSize = 0.5F;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks){
		EntityHeldBlock held = (EntityHeldBlock)entity;
		Block block = held.block();
		if (block == Blocks.air) return;
		float age = held.ticksExisted + partialTicks;
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		if (held.state() == EntityHeldBlock.THROWN){
			GL11.glRotatef(age * 23.0F, 1.0F, 0.35F, 0.2F);
		}else if (held.state() == EntityHeldBlock.HELD){
			GL11.glRotatef((float)Math.sin(age * 0.09F) * 6.0F, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef((float)Math.cos(age * 0.07F) * 6.0F, 0.0F, 0.0F, 1.0F);
			GL11.glRotatef(age * 1.6F, 0.0F, 1.0F, 0.0F);
		}
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		bindTexture(TextureMap.locationBlocksTexture);
		blocks.renderBlockAsItem(block, held.meta(), 1.0F);
		GL11.glPopMatrix();
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return TextureMap.locationBlocksTexture;
	}
}
