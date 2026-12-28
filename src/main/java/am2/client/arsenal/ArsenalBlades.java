package am2.client.arsenal;

import am2.AMCore;
import am2.client.arsenal.ArsenalRenderer.Layer;
import am2.client.arsenal.ArsenalRenderer.View;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.IIcon;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives the swords of the Arsenal a thickness, as the game does with an item in the hand: the two faces of the icon
 * and a rim along the outline of its pixels. Only for the ones near the camera; the hundreds far away stay flat.
 */
final class ArsenalBlades {
	/** The rim of an icon: x0, y0, x1, y1 from -1 to 1 (up is positive), the place in the icon (0 to 1) of both ends and a shade. */
	static final class Outline {
		final float[][] runs;

		Outline(List<float[]> found){
			runs = found.toArray(new float[found.size()][]);
		}
	}

	/** Solid up to the first distance and flat from the second on, for quality 0, 1 and 2. */
	private static final double[][] NEAR = {{0, 0}, {22, 34}, {34, 50}};
	/** Half of the thickness, in half icons. */
	private static final double HALF = 0.055D;
	/** An icon with more rim than this (a very detailed one) stays flat. */
	private static final int MOST = 260;

	private ArsenalBlades(){}

	/** 1 for a solid sword at that distance, 0 for a flat one. */
	static double solid(double away){
		double[] near = NEAR[Math.max(0, Math.min(2, AMCore.config.arsenalQuality()))];
		if (away >= near[1]) return 0.0D;
		return away <= near[0] ? 1.0D : 1.0D - ArsenalScene.smooth((away - near[0]) / (near[1] - near[0]));
	}

	/** The rim of an icon's drawing, or null when its pixels cannot be read. */
	static Outline outline(IIcon icon){
		try {
			if (!(icon instanceof TextureAtlasSprite)) return null;
			int[][] frames = ((TextureAtlasSprite)icon).getFrameTextureData(0);
			int w = icon.getIconWidth(), h = icon.getIconHeight();
			if (frames == null || frames.length == 0 || frames[0] == null || frames[0].length < w * h) return null;
			int[] pixels = frames[0];
			List<float[]> runs = new ArrayList<float[]>();
			for (int side = -1; side <= 1; side += 2){
				for (int y = 0; y < h; y++)
					for (int x = 0, from = -1; x <= w; x++){
						boolean rim = x < w && solid(pixels, w, h, x, y) && !solid(pixels, w, h, x, y + side);
						if (rim && from < 0) from = x;
						if (rim || from < 0) continue;
						float at = 1.0F - 2.0F * (side < 0 ? y : y + 1) / h, v = (y + 0.5F) / h;
						runs.add(new float[]{2.0F * from / w - 1.0F, at, 2.0F * x / w - 1.0F, at, from / (float)w, v, x / (float)w, v, side < 0 ? 0.92F : 0.55F});
						from = -1;
					}
				for (int x = 0; x < w; x++)
					for (int y = 0, from = -1; y <= h; y++){
						boolean rim = y < h && solid(pixels, w, h, x, y) && !solid(pixels, w, h, x + side, y);
						if (rim && from < 0) from = y;
						if (rim || from < 0) continue;
						float at = 2.0F * (side < 0 ? x : x + 1) / w - 1.0F, u = (x + 0.5F) / w;
						runs.add(new float[]{at, 1.0F - 2.0F * from / h, at, 1.0F - 2.0F * y / h, u, from / (float)h, u, y / (float)h, side < 0 ? 0.78F : 0.66F});
						from = -1;
					}
			}
			return runs.isEmpty() || runs.size() > MOST ? null : new Outline(runs);
		} catch (RuntimeException e){
			return null;
		}
	}

	private static boolean solid(int[] pixels, int w, int h, int x, int y){
		return x >= 0 && y >= 0 && x < w && y < h && (pixels[y * w + x] >>> 24) > 100;
	}

	/** A solid sword around the place of the view; e and f are half of the icon's width and height as vectors. */
	static void draw(Tessellator tess, View view, Layer layer, double ex, double ey, double ez, double fx, double fy, double fz, double solid, float bright, float alpha){
		double nx = ey * fz - ez * fy, ny = ez * fx - ex * fz, nz = ex * fy - ey * fx, n = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (n < 1.0E-12D) return;
		double half = Math.sqrt(ex * ex + ey * ey + ez * ez) * HALF * solid / n;
		nx *= half;
		ny *= half;
		nz *= half;
		colour(tess, layer, bright, alpha);
		for (int side = -1; side <= 1; side += 2){
			double px = view.px + nx * side, py = view.py + ny * side, pz = view.pz + nz * side;
			tess.addVertexWithUV(px - ex - fx, py - ey - fy, pz - ez - fz, layer.minU, layer.maxV);
			tess.addVertexWithUV(px + ex - fx, py + ey - fy, pz + ez - fz, layer.maxU, layer.maxV);
			tess.addVertexWithUV(px + ex + fx, py + ey + fy, pz + ez + fz, layer.maxU, layer.minV);
			tess.addVertexWithUV(px - ex + fx, py - ey + fy, pz - ez + fz, layer.minU, layer.minV);
		}
		double u = layer.maxU - layer.minU, v = layer.maxV - layer.minV;
		for (float[] run : layer.outline.runs){
			colour(tess, layer, bright * run[8], alpha);
			double ax = view.px + ex * run[0] + fx * run[1], ay = view.py + ey * run[0] + fy * run[1], az = view.pz + ez * run[0] + fz * run[1];
			double bx = view.px + ex * run[2] + fx * run[3], by = view.py + ey * run[2] + fy * run[3], bz = view.pz + ez * run[2] + fz * run[3];
			double au = layer.minU + u * run[4], av = layer.minV + v * run[5], bu = layer.minU + u * run[6], bv = layer.minV + v * run[7];
			tess.addVertexWithUV(ax - nx, ay - ny, az - nz, au, av);
			tess.addVertexWithUV(bx - nx, by - ny, bz - nz, bu, bv);
			tess.addVertexWithUV(bx + nx, by + ny, bz + nz, bu, bv);
			tess.addVertexWithUV(ax + nx, ay + ny, az + nz, au, av);
		}
	}

	private static void colour(Tessellator tess, Layer layer, float bright, float alpha){
		tess.setColorRGBA_F(Math.min(1.0F, layer.red * bright), Math.min(1.0F, layer.green * bright), Math.min(1.0F, layer.blue * bright), alpha);
	}
}
