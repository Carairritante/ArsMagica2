package am2.client.arsenal;

import am2.AMCore;
import am2.client.arsenal.ArsenalRenderer.Show;
import am2.client.arsenal.ArsenalRenderer.View;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pieces of the ground around the caster that come loose and float while he channels, and are blown away when the show
 * ends. Copies made of light: no block moves.
 */
final class ArsenalDebris {
	private static final int[] MANY = {0, 26, 48};
	private static final double GRAVITY = 24.0D;

	private static final class Chunk {
		double x, y, z, size, rises, delay, spinX, spinY, phase;
		IIcon side, top;
		int tint;
		boolean sides;
	}

	private final Show show;
	private final List<Chunk> chunks = new ArrayList<Chunk>();

	ArsenalDebris(Show show, World world){
		this.show = show;
		if (!show.burst) return;
		Random random = new Random(show.scene.seed);
		int many = MANY[Math.max(0, Math.min(2, AMCore.config.arsenalQuality()))];
		for (int i = 0; i < many; i++){
			double a = random.nextDouble() * Math.PI * 2, r = 4.0D + 20.0D * Math.sqrt(random.nextDouble());
			Chunk chunk = new Chunk();
			chunk.x = Math.cos(a) * r;
			chunk.z = Math.sin(a) * r;
			chunk.size = 0.30D + 0.85D * random.nextDouble() * random.nextDouble();
			chunk.rises = 2.5D + 17.0D * random.nextDouble();
			chunk.delay = 0.4D + 3.6D * random.nextDouble();
			chunk.spinX = random.nextDouble() * 1.4D - 0.7D;
			chunk.spinY = random.nextDouble() * 1.8D - 0.9D;
			chunk.phase = random.nextDouble() * 6.28D;
			int bx = MathHelper.floor_double(show.wx(chunk.x, chunk.z)), bz = MathHelper.floor_double(show.wz(chunk.x, chunk.z));
			if (!world.getChunkProvider().chunkExists(bx >> 4, bz >> 4)) continue;
			int by = world.getHeightValue(bx, bz) - 1;
			while (by > 0 && !world.getBlock(bx, by, bz).isNormalCube()) by--;
			Block block = world.getBlock(bx, by, bz);
			if (by <= 0 || by + 1 < show.oy - 24) continue;
			chunk.side = block.getIcon(world, bx, by, bz, 2);
			chunk.top = block.getIcon(world, bx, by, bz, 1);
			chunk.tint = block.colorMultiplier(world, bx, by, bz);
			chunk.sides = block != Blocks.grass;
			chunk.y = by + 1 - show.oy;
			if (chunk.side != null && chunk.top != null) chunks.add(chunk);
		}
	}

	void draw(Minecraft mc, View view, double t, double fade){
		if (chunks.isEmpty()) return;
		double anim = show.anim(view.partial), thrown = t - (show.quick ? ArsenalScene.QUICK_BURST : ArsenalScene.IMPACT);
		if (show.stopAt >= 0) thrown = anim - show.stopAt;
		if (thrown > 2.2D) return;
		mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		for (Chunk c : chunks){
			double up = ArsenalScene.smooth((anim - c.delay) / 3.2D);
			if (up <= 0.0D) continue;
			double turn = anim * 0.10D * (1.0D + c.phase * 0.12D) * up, cos = Math.cos(turn), sin = Math.sin(turn);
			double x = c.x * cos - c.z * sin, z = c.x * sin + c.z * cos, y = c.y + c.rises * up + 0.5D * Math.sin(anim * 1.3D + c.phase) * up;
			double size = c.size * Math.min(1.0D, up * 4.0D);
			if (thrown > 0.0D){
				// blown away from the blow, or just let go
				double blow = show.fired ? 1.0D : 0.0D, away = Math.max(1.0D, Math.sqrt(x * x + z * z));
				x += blow * thrown * (x / away * 7.0D);
				z += blow * thrown * (z / away * 7.0D - 16.0D);
				y = Math.max(c.y - 1.0D, y + blow * 9.0D * thrown - GRAVITY * thrown * thrown / 2);
				size *= 1.0D - ArsenalScene.smooth((thrown - 1.2D) / 1.0D);
			}
			cube(tess, view, c, show.wx(x, z), show.oy + y, show.wz(x, z), size / 2, c.phase + anim * c.spinY, anim * c.spinX * up, (float)fade);
		}
		tess.draw();
	}

	private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 5, 7, 3}, {0, 1, 5, 4}, {2, 3, 7, 6}};
	private static final double[] SHADE = {0.80D, 0.80D, 0.62D, 0.62D, 0.48D, 1.0D};

	private static void cube(Tessellator tess, View view, Chunk chunk, double x, double y, double z, double half, double yaw, double pitch, float alpha){
		if (half <= 0.01D) return;
		view.place(x, y, z);
		double h = half * view.k, cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
		double[][] corner = new double[8][];
		for (int i = 0; i < 8; i++){
			double a = (i & 1) == 0 ? -h : h, b = (i & 2) == 0 ? -h : h, c = (i & 4) == 0 ? -h : h;
			double b2 = b * cp - c * sp, c2 = b * sp + c * cp;
			corner[i] = new double[]{view.px + a * cy + c2 * sy, view.py + b2, view.pz - a * sy + c2 * cy};
		}
		for (int f = 0; f < 6; f++){
			IIcon icon = f == 5 ? chunk.top : chunk.side;
			int tint = f == 5 || chunk.sides ? chunk.tint : 0xFFFFFF;
			// the light of the gates on it
			double s = SHADE[f] * 0.92D;
			tess.setColorRGBA_F((float)Math.min(1.0D, (tint >> 16 & 255) / 255.0D * s * 1.08D), (float)((tint >> 8 & 255) / 255.0D * s), (float)((tint & 255) / 255.0D * s * 0.88D), alpha);
			int[] face = FACES[f];
			tess.addVertexWithUV(corner[face[0]][0], corner[face[0]][1], corner[face[0]][2], icon.getMinU(), icon.getMaxV());
			tess.addVertexWithUV(corner[face[1]][0], corner[face[1]][1], corner[face[1]][2], icon.getMaxU(), icon.getMaxV());
			tess.addVertexWithUV(corner[face[2]][0], corner[face[2]][1], corner[face[2]][2], icon.getMaxU(), icon.getMinV());
			tess.addVertexWithUV(corner[face[3]][0], corner[face[3]][1], corner[face[3]][2], icon.getMinU(), icon.getMinV());
		}
	}
}
