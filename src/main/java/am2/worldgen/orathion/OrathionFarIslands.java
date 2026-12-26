package am2.worldgen.orathion;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.Map;

/**
 * Islands too far for the game to show, whatever the render distance. They are made by the same
 * plan as the near ones, turned once into plain coloured faces, and drawn as part of the sky.
 */
@SideOnly(Side.CLIENT)
public final class OrathionFarIslands {
	/** Size, seed and height of the tower of each shape. */
	private static final int[][] SHAPES = { { 19, 131, 27 }, { 15, 149, 21 }, { 12, 167, 0 }, { 17, 181, 24 } };
	/** Shape, then the place from the centre of the disc and a turn in quarters. */
	private static final int[][] PLACES = {
			{ 0, -196, 92, -214, 0 }, { 3, 212, 86, -196, 1 }, { 2, -262, 118, -96, 2 }, { 1, 268, 124, -84, 0 }, { 1, -128, 128, -330, 3 },
			{ 2, 142, 134, -318, 1 }, { 3, -232, 96, 110, 2 }, { 0, 226, 104, 132, 3 }, { 2, -96, 122, 262, 0 }, { 1, 118, 90, 268, 2 }, { 2, 12, 140, -372, 1 } };
	private static final double NEAR = 150, FAR = 420;
	private static int lists = -1;
	private static final java.nio.FloatBuffer COLOUR = org.lwjgl.BufferUtils.createFloatBuffer(4);

	private OrathionFarIslands(){
	}

	static void draw(float partialTicks, float seen){
		if (lists < 0) build();
		EntityLivingBase eye = Minecraft.getMinecraft().renderViewEntity;
		if (eye == null) return;
		double ex = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * partialTicks, ey = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * partialTicks,
				ez = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * partialTicks;
		ex -= OrathionRealm.centerX(OrathionRealm.slotOf(ex));
		Vec3 haze = OrathionSky.haze();
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glDepthMask(true);
		// The colours of the list are mixed with the haze by the game's own fog, all at one distance.
		GL11.glEnable(GL11.GL_FOG);
		GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_LINEAR);
		COLOUR.clear();
		COLOUR.put((float)haze.xCoord * .92F).put((float)haze.yCoord * .92F).put((float)haze.zCoord * .92F).put(1).flip();
		GL11.glFog(GL11.GL_FOG_COLOR, COLOUR);
		double time = OrathionSky.seconds();
		for (int i = 0; i < PLACES.length; i++){
			int[] p = PLACES[i];
			double x = p[1] - ex, y = p[2] - 80 + 1.6 * Math.sin(time * .16 + i * 2.1) - ey, z = p[3] - ez, d = Math.sqrt(x * x + y * y + z * z);
			// Drawn small and close, which looks the same as big and far, inside what the game can show.
			double scale = 48 / Math.max(NEAR, d);
			float lost = Math.max(1 - seen, .30F + .55F * OrathionArt.clamp((float)((d - NEAR) / (FAR - NEAR))));
			GL11.glFogf(GL11.GL_FOG_START, -1000 * lost);
			GL11.glFogf(GL11.GL_FOG_END, 1000 * (1 - lost) + 48);
			GL11.glPushMatrix();
			GL11.glScaled(scale, scale, scale);
			GL11.glTranslated(x, y, z);
			GL11.glRotatef(p[4] * 90, 0, 1, 0);
			GL11.glCallList(lists + p[0]);
			GL11.glPopMatrix();
		}
		GL11.glDisable(GL11.GL_FOG);
		GL11.glDisable(GL11.GL_CULL_FACE);
		// Everything real is in front of them.
		GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
		GL11.glDepthMask(false);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private static int world = -1;

	/** The whole place, disc and islands, for a scene seen from farther than the game shows. Origin on the floor of the disc's centre. */
	public static void drawWorld(){
		if (world < 0){
			world = GL11.glGenLists(1);
			GL11.glNewList(world, GL11.GL_COMPILE);
			faces(OrathionStage.plan());
			GL11.glEndList();
		}
		GL11.glPushMatrix();
		GL11.glTranslated(0, -80, 0);
		GL11.glCallList(world);
		GL11.glPopMatrix();
	}

	private static final int[][] SIDES = { { 0, 1, 0 }, { 0, -1, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
	private static final float[] SHADE = { .84F, .30F, .46F, .52F, .68F, .60F };

	private static void build(){
		lists = GL11.glGenLists(SHAPES.length);
		for (int s = 0; s < SHAPES.length; s++){
			OrathionStage plan = new OrathionStage(SHAPES[s][0], SHAPES[s][1], SHAPES[s][2]);
			GL11.glNewList(lists + s, GL11.GL_COMPILE);
			faces(plan);
			GL11.glEndList();
		}
	}

	private static void faces(OrathionStage plan){
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		for (Map.Entry<Long, byte[]> part : plan.parts()){
			int cx = (int)(part.getKey() >> 32) << 4, cz = (int)(long)part.getKey() << 4;
			for (int x = cx; x < cx + 16; x++)
				for (int z = cz; z < cz + 16; z++)
					for (int y = OrathionStage.BOTTOM; y < OrathionStage.TOP; y++) block(t, plan, x, y, z);
		}
		t.draw();
	}

	private static void block(Tessellator t, OrathionStage plan, int x, int y, int z){
		Block block = OrathionStage.block(plan.get(x, y, z));
		if (!block.isOpaqueCube() && block != Blocks.stained_glass) return;
		boolean lamp = block == Blocks.stained_glass;
		MapColor map = block.getMapColor(OrathionStage.meta(plan.get(x, y, z)));
		int colour = lamp ? 0xffb347 : block == Blocks.grass ? 0x5c7a3e : block == Blocks.dirt ? 0x7a5238 : block == Blocks.stonebrick ? 0x6f6a78 : map.colorValue;
		float grain = .88F + .24F * OrathionArt.hash(x, y, z, 71);
		for (int s = 0; s < 6; s++){
			int[] n = SIDES[s];
			if (OrathionStage.block(plan.get(x + n[0], y + n[1], z + n[2])).isOpaqueCube()) continue;
			float shade = lamp ? 1.3F : SHADE[s] * grain;
			t.setColorOpaque_F(Math.min(1, (colour >> 16 & 255) / 255F * shade), Math.min(1, (colour >> 8 & 255) / 255F * shade), Math.min(1, (colour & 255) / 255F * shade * 1.1F));
			// Two directions along the face, in the order that makes it look outwards.
			int ax = n[1] != 0 ? 1 : 0, ay = n[0] != 0 ? 1 : 0, az = n[2] != 0 ? 1 : 0;
			if (n[2] != 0){ ax = 1; az = 0; }
			int bx = n[1] * az - n[2] * ay, by = n[2] * ax - n[0] * az, bz = n[0] * ay - n[1] * ax;
			double mx = x + .5 + n[0] * .5, my = y + .5 + n[1] * .5, mz = z + .5 + n[2] * .5;
			t.addVertex(mx + (-ax - bx) * .5, my + (-ay - by) * .5, mz + (-az - bz) * .5);
			t.addVertex(mx + (ax - bx) * .5, my + (ay - by) * .5, mz + (az - bz) * .5);
			t.addVertex(mx + (ax + bx) * .5, my + (ay + by) * .5, mz + (az + bz) * .5);
			t.addVertex(mx + (-ax + bx) * .5, my + (-ay + by) * .5, mz + (-az + bz) * .5);
		}
	}
}
