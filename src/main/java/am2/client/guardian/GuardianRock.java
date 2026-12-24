package am2.client.guardian;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Stone that is only a picture: cubes and spikes with the textures of blocks. They are put in one batch; the ones that
 * ask for it get a dark line around them, like ink.
 */
final class GuardianRock {
	/** What a piece looks like: the block it is, with the tint and the light of a place. */
	static final class Look {
		Block block = Blocks.stone;
		int meta, light = 0xF000F0;
		float r = 1, g = 1, b = 1;
		boolean onlyTop;
		private final IIcon[] icons = new IIcon[6];

		IIcon icon(int side){
			if (icons[side] == null) icons[side] = block.getIcon(side, meta);
			return icons[side];
		}
	}

	private static final List<double[]> INK = new ArrayList<double[]>();

	private GuardianRock(){}

	/** The block under a point on the ground. */
	static Look ground(World world, double x, double y, double z){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y - 0.5D), bz = MathHelper.floor_double(z);
		Look look = new Look();
		Block block = world.getBlock(bx, by, bz);
		look.light = Blocks.stone.getMixedBrightnessForBlock(world, bx, by + 1, bz);
		if (block.getMaterial().blocksMovement() && block.getRenderType() == 0){
			look.block = block;
			look.meta = world.getBlockMetadata(bx, by, bz);
			int c = block.colorMultiplier(world, bx, by, bz);
			look.r = (c >> 16 & 255) / 255.0F;
			look.g = (c >> 8 & 255) / 255.0F;
			look.b = (c & 255) / 255.0F;
			look.onlyTop = block == Blocks.grass;
		}
		return look;
	}

	/** The warm grey stone the Guardian is made of. */
	static Look stone(World world, double x, double y, double z, int kind){
		Look look = new Look();
		look.block = kind % 3 == 0 ? Blocks.cobblestone : Blocks.stone;
		look.r = 0.80F;
		look.g = 0.72F;
		look.b = 0.67F;
		look.light = Blocks.stone.getMixedBrightnessForBlock(world, MathHelper.floor_double(x), MathHelper.floor_double(y + 0.5D), MathHelper.floor_double(z));
		if ((look.light & 0xFFFF) < 0x60) look.light = look.light & 0xFFFF0000 | 0x60;
		return look;
	}

	static void cube(Tessellator t, double[] m, double hx, double hy, double hz, Look look, boolean ink){
		double size = Math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]);
		if (size < 1.0E-4D) return;
		t.setBrightness(look.light);
		for (int f = 0; f < 6; f++){
			double[] n = GuardianModel.NORMALS[f];
			double s = GuardianModel.shade((m[0] * n[0] + m[1] * n[1] + m[2] * n[2]) / size, (m[4] * n[0] + m[5] * n[1] + m[6] * n[2]) / size, (m[8] * n[0] + m[9] * n[1] + m[10] * n[2]) / size);
			boolean tinted = !look.onlyTop || f == 1;
			t.setColorOpaque_F((float)(s * (tinted ? look.r : 1)), (float)(s * (tinted ? look.g : 1)), (float)(s * (tinted ? look.b : 1)));
			IIcon icon = look.icon(f);
			double w = Math.min(1.0D, 2 * (f < 4 ? hx : hz)), h = Math.min(1.0D, 2 * (f < 2 ? hz : hy));
			double u0 = icon.getMinU(), v0 = icon.getMinV(), u1 = u0 + (icon.getMaxU() - u0) * w, v1 = v0 + (icon.getMaxV() - v0) * h;
			for (int c = 0; c < 4; c++){
				int[] q = GuardianModel.CORNERS[f][c];
				double x = q[0] * hx, y = q[1] * hy, z = q[2] * hz;
				t.addVertexWithUV(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11], c == 0 || c == 3 ? u0 : u1, c < 2 ? v1 : v0);
			}
		}
		if (ink) INK.add(new double[]{m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], hx, hy, hz});
	}

	/** A spike on a square foot that narrows to a point, bent a little. m is its foot, y the way it grows. */
	static void spike(Tessellator t, double[] m, double half, double height, double bend, Look look, boolean ink){
		t.setBrightness(look.light);
		IIcon icon = look.icon(2);
		double u0 = icon.getMinU(), v0 = icon.getMinV(), du = icon.getMaxU() - u0, dv = icon.getMaxV() - v0;
		double[] w = {1.0D, 0.62D, 0.03D}, y = {0, 0.5D * height, height}, x = {0, bend * 0.35D, bend};
		if (ink) spikes(t, m, half, w, y, x, 0, null, u0, v0, du, dv);
		spikes(t, m, half, w, y, x, 0, look, u0, v0, du, dv);
	}

	private static void spikes(Tessellator t, double[] m, double half, double[] w, double[] y, double[] x, double grow, Look look, double u0, double v0, double du, double dv){
		if (look == null){
			INK.add(new double[]{m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], half, w[1], y[1], y[2], x[1], x[2]});
			return;
		}
		double size = Math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]);
		for (int f = 2; f < 6; f++){
			double[] n = GuardianModel.NORMALS[f];
			double s = 0.10D + GuardianModel.shade((m[0] * n[0] + m[2] * n[2]) / size, 0.2D, (m[8] * n[0] + m[10] * n[2]) / size) * (f < 4 ? 1.0D : 0.86D);
			for (int part = 0; part < 2; part++){
				double p = s * (part == 0 ? 0.88D : 1.12D);
				t.setColorOpaque_F((float)Math.min(1, p * look.r), (float)Math.min(1, p * look.g), (float)Math.min(1, p * look.b));
				for (int c = 0; c < 4; c++) corner(t, m, f, c, part, half, w, y, x, u0, v0, du, dv);
			}
		}
	}

	private static void corner(Tessellator t, double[] m, int f, int c, int part, double half, double[] w, double[] y, double[] x, double u0, double v0, double du, double dv){
		int[] q = GuardianModel.CORNERS[f][c];
		int level = part + (q[1] > 0 ? 1 : 0);
		double px = q[0] * half * w[level] + x[level], pz = q[2] * half * w[level], py = y[level];
		t.addVertexWithUV(m[0] * px + m[1] * py + m[2] * pz + m[3], m[4] * px + m[5] * py + m[6] * pz + m[7], m[8] * px + m[9] * py + m[10] * pz + m[11], c == 0 || c == 3 ? u0 : u0 + du, c < 2 ? v0 + dv : v0);
	}

	/** The dark lines of everything since the last time: the same shapes, a little larger, only their far sides. */
	static void ink(Tessellator t, double thick){
		if (INK.isEmpty()) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glCullFace(GL11.GL_FRONT);
		t.startDrawingQuads();
		t.setColorOpaque_F(0.07F, 0.05F, 0.07F);
		for (double[] k : INK){
			double size = Math.sqrt(k[0] * k[0] + k[4] * k[4] + k[8] * k[8]), grow = thick / size;
			if (k.length > 15){
				double[] w = {1.0D + grow / k[12], k[13] + grow / k[12], grow / k[12]}, y = {0, k[14], k[15] + grow * 3}, x = {0, k[16], k[17]};
				for (int f = 2; f < 6; f++) for (int part = 0; part < 2; part++) for (int c = 0; c < 4; c++) corner(t, k, f, c, part, k[12], w, y, x, 0, 0, 0, 0);
				continue;
			}
			for (int f = 0; f < 6; f++) for (int c = 0; c < 4; c++){
				int[] q = GuardianModel.CORNERS[f][c];
				double x = q[0] * (k[12] + grow), y = q[1] * (k[13] + grow), z = q[2] * (k[14] + grow);
				t.addVertex(k[0] * x + k[1] * y + k[2] * z + k[3], k[4] * x + k[5] * y + k[6] * z + k[7], k[8] * x + k[9] * y + k[10] * z + k[11]);
			}
		}
		t.draw();
		INK.clear();
		GL11.glCullFace(GL11.GL_BACK);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** A lump of a few cubes around the middle of m. The same seed is always the same lump. */
	static void boulder(Tessellator t, double[] m, double radius, double tall, long seed, Look look){
		for (int i = 0; i < 4; i++){
			double[] q = GuardianShapes.moved(m, (GuardianShapes.hash(seed, i, 0) - 0.5D) * radius * 0.7D, (i - 1.5D) * radius * 0.42D * tall, (GuardianShapes.hash(seed, i, 1) - 0.5D) * radius * 0.7D);
			q = GuardianShapes.turned(GuardianShapes.turned(q, 1, GuardianShapes.hash(seed, i, 2) * 90), 0, (GuardianShapes.hash(seed, i, 3) - 0.5D) * 40);
			double s = radius * (0.52D + 0.22D * GuardianShapes.hash(seed, i, 4));
			cube(t, q, s, s * (0.7D + 0.25D * tall), s * 0.92D, look, true);
		}
	}
}
