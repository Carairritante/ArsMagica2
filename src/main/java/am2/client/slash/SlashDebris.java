package am2.client.slash;

import am2.AMCore;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The weight of a World Slash: chips of the very blocks it cut, thrown to the two sides of its plane and out of the
 * wall, and the dust that falls after them. Each lets go a few ticks late, falls, and lies on the ground for a moment.
 * They are only drawn: where one is now is worked out from how it started. Nothing of it exists in the world.
 */
final class SlashDebris {
	private static final int CHIPS = 260, PUFFS = 80;
	private static final double GRAVITY = 17.0D;

	private static final class Chip {
		double x, y, z, vx, vy, vz, born, life, floor, rest, size, spinX, spinY;
		Block block;
		int meta, light;
	}

	private static final class Puff {
		double x, y, z, vx, vy, vz, born, life, size;
		float r, g, b;
	}

	private static final List<Chip> FALLING = new ArrayList<Chip>();
	private static final List<Puff> DUST = new ArrayList<Puff>();
	private static final Random RANDOM = new Random();

	private SlashDebris(){}

	static void clear(){
		FALLING.clear();
		DUST.clear();
	}

	static boolean isEmpty(){
		return FALLING.isEmpty() && DUST.isEmpty();
	}

	/** The top of the ground under a place, at most so many blocks down. */
	static double floor(Minecraft mc, double x, double y, double z){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		for (int k = 1; k < 64; k++) if (mc.theWorld.getBlock(bx, by - k, bz).getMaterial().blocksMovement()) return by - k + 1;
		return by - 64;
	}

	/** The light of the open air before a cut block: inside the wall it was dark. Sky and block light are packed apart. */
	static int light(Minecraft mc, int x, int y, int z, double[] out){
		int a = mc.theWorld.getLightBrightnessForSkyBlocks(x, y, z, 0), b = out == null ? a : mc.theWorld.getLightBrightnessForSkyBlocks(MathHelper.floor_double(x + 0.5D + out[0] * 2.0D), MathHelper.floor_double(y + 0.5D + out[1] * 2.0D), MathHelper.floor_double(z + 0.5D + out[2] * 2.0D), 0);
		return Math.max(a & 0xFFFF0000, b & 0xFFFF0000) | Math.max(a & 0xFFFF, b & 0xFFFF);
	}

	/** A block was cut. out points back to whoever cut, away from the wall. */
	static void block(Minecraft mc, int x, int y, int z, Block block, int meta, double[] normal, double[] out){
		int chips = AMCore.config.LowGFX() ? 1 : 3;
		if (mc.gameSettings.particleSetting == 2) chips = 1;
		int light = light(mc, x, y, z, out);
		for (int i = 0; i < chips && FALLING.size() < CHIPS; i++){
			double side = i % 2 == 0 ? 1 : -1, apart = side * (0.8D + 2.2D * RANDOM.nextDouble()), away = 0.8D + 3.6D * RANDOM.nextDouble();
			Chip c = new Chip();
			c.x = x + 0.5D + normal[0] * side * 0.3D + out[0] * 0.5D + (RANDOM.nextDouble() - 0.5D) * 0.5D;
			c.y = y + 0.5D + normal[1] * side * 0.3D + out[1] * 0.5D + (RANDOM.nextDouble() - 0.5D) * 0.5D;
			c.z = z + 0.5D + normal[2] * side * 0.3D + out[2] * 0.5D + (RANDOM.nextDouble() - 0.5D) * 0.5D;
			c.vx = normal[0] * apart + out[0] * away;
			c.vy = normal[1] * apart + out[1] * away * 0.4D + 0.6D + 1.6D * RANDOM.nextDouble();
			c.vz = normal[2] * apart + out[2] * away;
			// two to four ticks late: the cut is over before the stone knows it
			c.born = SlashEffects.now() + 0.10D + 0.10D * RANDOM.nextDouble();
			c.size = 0.06D + 0.13D * RANDOM.nextDouble() * RANDOM.nextDouble() + 0.02D * RANDOM.nextDouble();
			c.spinX = (RANDOM.nextDouble() - 0.5D) * 16.0D;
			c.spinY = (RANDOM.nextDouble() - 0.5D) * 12.0D;
			c.floor = floor(mc, c.x + c.vx * 0.8D, c.y, c.z + c.vz * 0.8D) + c.size;
			double drop = Math.max(0.0D, c.y - c.floor);
			c.rest = (c.vy + Math.sqrt(c.vy * c.vy + 2.0D * GRAVITY * drop)) / GRAVITY;
			c.life = Math.min(4.2D, c.rest + 0.9D + 0.6D * RANDOM.nextDouble());
			c.block = block;
			c.meta = meta;
			c.light = light;
			FALLING.add(c);
		}
		if (DUST.size() >= PUFFS || mc.gameSettings.particleSetting != 0 || AMCore.config.LowGFX() || RANDOM.nextInt(3) == 0) return;
		int colour = block.getMaterial().getMaterialMapColor().colorValue;
		Puff p = new Puff();
		double side = RANDOM.nextBoolean() ? 1 : -1, apart = side * (0.3D + 0.9D * RANDOM.nextDouble()), away = 0.4D + 1.2D * RANDOM.nextDouble();
		p.x = x + 0.5D + out[0] * 0.7D;
		p.y = y + 0.5D + out[1] * 0.7D;
		p.z = z + 0.5D + out[2] * 0.7D;
		p.vx = normal[0] * apart + out[0] * away;
		p.vy = normal[1] * apart * 0.5D - 0.5D - 1.1D * RANDOM.nextDouble();
		p.vz = normal[2] * apart + out[2] * away;
		p.born = SlashEffects.now() + 0.12D + 0.25D * RANDOM.nextDouble();
		p.life = 1.5D + 1.4D * RANDOM.nextDouble();
		p.size = 0.7D + 0.9D * RANDOM.nextDouble();
		double bright = 0.35D + 0.65D * Math.max(light >> 20 & 15, light >> 4 & 15) / 15.0D;
		p.r = (float)((0.45D * (colour >> 16 & 255) / 255.0D + 0.30D) * bright);
		p.g = (float)((0.45D * (colour >> 8 & 255) / 255.0D + 0.29D) * bright);
		p.b = (float)((0.45D * (colour & 255) / 255.0D + 0.28D) * bright);
		DUST.add(p);
	}

	static void tick(){
		double now = SlashEffects.now();
		for (Iterator<Chip> it = FALLING.iterator(); it.hasNext(); ){
			Chip c = it.next();
			if (now - c.born > c.life) it.remove();
		}
		for (Iterator<Puff> it = DUST.iterator(); it.hasNext(); ){
			Puff p = it.next();
			if (now - p.born > p.life) it.remove();
		}
	}

	/** Solid things: the block atlas is bound, the light map is on, blending is off. */
	static void chips(double now, double camX, double camY, double camZ){
		if (FALLING.isEmpty()) return;
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		for (Chip c : FALLING){
			double age = now - c.born;
			if (age > c.life) continue;
			double fall = Math.min(Math.max(0.0D, age), c.rest), slow = (1.0D - Math.exp(-0.6D * fall)) / 0.6D;
			double x = c.x + c.vx * slow - camX, y = c.y + c.vy * fall - 0.5D * GRAVITY * fall * fall - camY, z = c.z + c.vz * slow - camZ;
			double r = c.size * Math.min(1.0D, (c.life - Math.max(0.0D, age)) / 0.35D);
			cube(t, c, x, y, z, r, c.spinX * fall, c.spinY * fall);
		}
		t.draw();
	}

	private static final int[][] FACES = {{1, 1}, {1, -1}, {2, 1}, {2, -1}, {0, 1}, {0, -1}};
	private static final int[] SIDES = {1, 0, 3, 2, 5, 4};
	private static final float[] SHADES = {1.0F, 0.5F, 0.8F, 0.8F, 0.6F, 0.6F};

	private static void cube(Tessellator t, Chip c, double x, double y, double z, double r, double a, double b){
		double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
		int colour = c.block.getRenderColor(c.meta);
		t.setBrightness(c.light);
		double[] p = new double[3];
		for (int f = 0; f < 6; f++){
			IIcon icon = c.block.getIcon(SIDES[f], c.meta);
			if (icon == null) continue;
			float shade = SHADES[f];
			t.setColorOpaque_F((colour >> 16 & 255) / 255.0F * shade, (colour >> 8 & 255) / 255.0F * shade, (colour & 255) / 255.0F * shade);
			int axis = FACES[f][0], u = (axis + 1) % 3, v = (axis + 2) % 3;
			// a chip shows a corner of the texture, as big on it as it is on the block
			double part = Math.min(1.0D, c.size * 2.4D);
			for (int k = 0; k < 4; k++){
				boolean right = k == 1 || k == 2, top = k > 1;
				p[axis] = FACES[f][1] * r;
				p[u] = right ? r : -r;
				p[v] = top ? r : -r;
				double y1 = p[1] * ca - p[2] * sa, z1 = p[1] * sa + p[2] * ca, x2 = p[0] * cb + z1 * sb, z2 = z1 * cb - p[0] * sb;
				t.addVertexWithUV(x + x2, y + y1, z + z2, icon.getMinU() + (icon.getMaxU() - icon.getMinU()) * (right ? part : 0), icon.getMinV() + (icon.getMaxV() - icon.getMinV()) * (top ? part : 0));
			}
		}
	}

	/** Dust: soft round clouds that sink. Blending is on and nothing is written to the depth. */
	static void dust(double now, double camX, double camY, double camZ){
		if (DUST.isEmpty()) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		SlashDraw.normal();
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Tessellator t = Tessellator.instance;
		t.startDrawing(GL11.GL_TRIANGLES);
		for (Puff p : DUST){
			double age = now - p.born;
			if (age <= 0 || age >= p.life) continue;
			double f = age / p.life, slow = (1.0D - Math.exp(-1.1D * age)) / 1.1D;
			double[] at = {p.x + p.vx * slow - camX, p.y + p.vy * age * 1.6D - camY, p.z + p.vz * slow - camZ};
			double[] right = SlashDraw.sideways(new double[]{0, 1, 0}, at), up = SlashDraw.sideways(right, at);
			double r = p.size * (0.5D + 1.3D * Math.sqrt(f));
			float alpha = (float)(0.34D * Math.min(1.0D, f * 6.0D) * (1.0D - f));
			for (int k = 0; k < 10; k++){
				t.setColorRGBA_F(p.r, p.g, p.b, alpha);
				t.addVertex(at[0], at[1], at[2]);
				t.setColorRGBA_F(p.r, p.g, p.b, 0);
				for (int e = 0; e < 2; e++){
					double a = Math.PI * 2 * (k + e) / 10, x = Math.cos(a) * r, y = Math.sin(a) * r;
					t.addVertex(at[0] + right[0] * x + up[0] * y, at[1] + right[1] * x + up[1] * y, at[2] + right[2] * x + up[2] * y);
				}
			}
		}
		t.draw();
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}
}
