package am2.client.arsenal;

import am2.client.arsenal.ArsenalRenderer.Layer;
import am2.client.arsenal.ArsenalRenderer.Show;
import am2.client.arsenal.ArsenalRenderer.View;
import am2.client.arsenal.ArsenalScene.Gate;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The end of the Arsenal of Kings: the last sword of every gate rises into a storm over the aimed point, and a giant
 * sword falls into it. Without the Infinity Sword the giant is golden; with it, it is the Infinity Sword itself, its
 * icon drawn as one prism per pixel. A ring on the ground marks what it reaches, and where it lands the ground
 * lights up and a rainbow rim marks the radius.
 */
final class ArsenalFinale {
	private static final double[] OURO = {240, 176, 48}, CLARO = {255, 240, 196}, RUBI = {230, 44, 32}, LARANJA = {255, 130, 30};
	private static final double[][] RAINBOW = {{255, 70, 90}, {255, 170, 50}, {255, 240, 90}, {90, 255, 140}, {80, 210, 255}, {150, 110, 255}, {255, 100, 220}};
	/** Scale of the golden giant, whose full size is 66 blocks. */
	private static final double GOLD_SCALE = 1.45D;
	/** Height of the Infinity giant. */
	private static final double INFINITY_HEIGHT = 96.0D;

	private ArsenalFinale(){}

	static double[] rainbow(double x){
		int i = (int)Math.floor(x);
		double f = x - Math.floor(x);
		double[] a = RAINBOW[Math.floorMod(i, RAINBOW.length)], b = RAINBOW[Math.floorMod(i + 1, RAINBOW.length)];
		return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
	}

	// ------------------------------------------------------------------ the last sword, rising

	/** A gate's last sword goes up in an arc into the whirlpool over the aimed point. */
	static void risingSword(Tessellator tess, View view, Show show, Gate gate, Layer[] layers, boolean fromBlocks, double part, double fade){
		double a = gate.riseAngle + part * 5.0D;
		double vx = Math.cos(a) * gate.riseRadius, vy = show.aimGround + 92.0D + gate.closeDelay * 18.0D, vz = show.aimDist + Math.sin(a) * gate.riseRadius;
		vx += show.aimSide;
		double u = Math.pow(part / ArsenalScene.RISE_TIME, 1.4D);
		double mx = (gate.x + vx) / 2, my = (gate.y + vy) / 2 + 36.0D, mz = (gate.z + vz) / 2 + 6.0D;
		double[] here = bezier(gate, vx, vy, vz, mx, my, mz, u);
		double[] ahead = bezier(gate, vx, vy, vz, mx, my, mz, Math.min(1.0D, u + 0.02D)), behind = bezier(gate, vx, vy, vz, mx, my, mz, Math.max(0.0D, u - 0.02D));
		double[] dir = ArsenalScene.unit(ahead[0] - behind[0], ahead[1] - behind[1], ahead[2] - behind[2]);
		ArsenalRenderer.sword(tess, view, layers, fromBlocks, show.wx(here[0], here[2]), show.oy + here[1], show.wz(here[0], here[2]),
				ArsenalRenderer.wx(show, dir[0], dir[2]), dir[1], ArsenalRenderer.wz(show, dir[0], dir[2]), ArsenalScene.LENGTH, 1.1F, (float)fade);
	}

	private static double[] bezier(Gate gate, double vx, double vy, double vz, double mx, double my, double mz, double q){
		double a = (1 - q) * (1 - q), b = 2 * (1 - q) * q, c = q * q;
		return new double[]{a * gate.x + b * mx + c * vx, a * gate.y + b * my + c * vy, a * gate.z + b * mz + c * vz};
	}

	// ------------------------------------------------------------------ the giant

	/** The giant sword, as solid pieces, falling point first. */
	static void giant(Minecraft mc, View view, Show show, double t, double fade){
		boolean rift = ArsenalRift.edge(show) != Double.MAX_VALUE;
		if (t < (rift ? ArsenalScene.SLOW_FROM : ArsenalScene.GIANT_FROM - 0.5D) || t > ArsenalScene.IMPACT + 2.0D || fade <= 0.02D) return;
		// out of the rift it comes whole; without one it takes shape in the clouds
		double born = rift ? 1.0D : ArsenalScene.smooth((t - ArsenalScene.GIANT_FROM + 0.5D) / 0.6D);
		double fadeOut = 1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT - 1.2D) / 0.8D);
		double alpha = Math.min(fade, fadeOut);
		if (alpha <= 0.02D) return;
		double tip = tip(show, t);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		if (show.infinite){
			List<Piece> pieces = infinityPieces();
			if (pieces != null) infinity(tess, view, show, pieces, tip, born, t, alpha);
			else golden(tess, view, show, tip, born, t, alpha);
		}else{
			golden(tess, view, show, tip, born, t, alpha);
		}
		tess.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** The height of the giant's point, in the show's frame. */
	private static double tip(Show show, double t){
		return show.aimGround + (ArsenalRift.edge(show) != Double.MAX_VALUE ? ArsenalScene.infinityTip(t, ArsenalRift.HEIGHT) : ArsenalScene.giantTip(t));
	}

	/** An axis-aligned box in the caster's frame, in solid colour. */
	private static void box(Tessellator tess, View view, Show show, double x0, double y0, double z0, double x1, double y1, double z1, double[] colour, double alpha){
		double[][] c = new double[8][];
		int n = 0;
		for (int i = 0; i < 8; i++){
			double x = (i & 1) == 0 ? x0 : x1, y = (i & 2) == 0 ? y0 : y1, z = (i & 4) == 0 ? z0 : z1;
			view.place(show.wx(x, z), show.oy + y, show.wz(x, z));
			c[n++] = new double[]{view.px, view.py, view.pz};
		}
		// faces: -z, +z, -x, +x, -y, +y with a fixed shade each
		int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 5, 7, 3}, {0, 1, 5, 4}, {2, 3, 7, 6}};
		double[] shade = {0.82D, 0.82D, 0.68D, 0.68D, 0.55D, 1.0D};
		for (int f = 0; f < 6; f++){
			double s = shade[f];
			tess.setColorRGBA_F((float)Math.min(1.0D, colour[0] * s / 255.0D), (float)Math.min(1.0D, colour[1] * s / 255.0D), (float)Math.min(1.0D, colour[2] * s / 255.0D),
					(float)alpha);
			for (int k = 0; k < 4; k++) tess.addVertex(c[faces[f][k]][0], c[faces[f][k]][1], c[faces[f][k]][2]);
		}
	}

	private static final double[] ACO = {255, 232, 170}, FIO = {255, 250, 226}, COURO = {120, 34, 34};
	/** The blade from the point up: height, half width and half depth at the middle ridge. */
	private static final double[][] BLADE = {{0, 0.05D, 0.05D}, {3, 1.15D, 0.45D}, {8, 2.7D, 0.85D}, {15, 3.35D, 1.05D}, {27, 2.75D, 1.05D}, {36, 3.25D, 1.15D}, {40, 4.1D, 1.25D}};

	/** The golden giant, 66 high at scale 1: a blade with a ridge and sharp edges, a winged guard, a ruby and a pommel like a crown. */
	private static void golden(Tessellator tess, View view, Show show, double tip, double born, double t, double alpha){
		double s = GOLD_SCALE * born, cx = show.aimSide, cz = show.aimDist;
		for (int i = 0; i + 1 < BLADE.length; i++){
			double[] a = BLADE[i], b = BLADE[i + 1];
			for (int side = -1; side <= 1; side += 2)
				for (int face = -1; face <= 1; face += 2){
					// the flat between the ridge and the edge, then the sharpened edge itself
					double lit = side * face > 0 ? 1.0D : 0.68D;
					quad(tess, view, show, cx, cz, tip, s, new double[][]{{0, a[0], face * a[2]}, {side * a[1] * 0.72D, a[0], face * a[2] * 0.62D},
							{side * b[1] * 0.72D, b[0], face * b[2] * 0.62D}, {0, b[0], face * b[2]}}, ACO, lit, alpha);
					quad(tess, view, show, cx, cz, tip, s, new double[][]{{side * a[1] * 0.72D, a[0], face * a[2] * 0.62D}, {side * a[1], a[0], 0},
							{side * b[1], b[0], 0}, {side * b[1] * 0.72D, b[0], face * b[2] * 0.62D}}, FIO, lit * 0.92D, alpha);
				}
		}
		// the inscription along the ridge: it burns from the hilt down while the sword falls
		double lit = ArsenalScene.smooth((t - ArsenalScene.GIANT_FROM) / 0.9D) * 15.0D;
		for (int k = 0; k < 14; k++){
			double y = 37.0D - k * 2.0D, burning = Math.max(0.0D, Math.min(1.0D, lit - k));
			double[] colour = {150 + 105 * burning, 92 + 60 * burning, 20 + 24 * burning};
			double wide = k % 3 == 1 ? 0.75D : 0.38D, high = k % 3 == 1 ? 0.35D : 0.75D;
			for (int face = -1; face <= 1; face += 2)
				quad(tess, view, show, cx, cz, tip, s, new double[][]{{-wide, y, face * 1.28D}, {0, y - high, face * 1.28D}, {wide, y, face * 1.28D}, {0, y + high, face * 1.28D}},
						colour, 1.0D, alpha);
		}
		// the guard: a block in the middle and two wings of three feathers each, that point at the enemy
		piece(tess, view, show, cx, cz, tip, s, 4.6D, 40, 44.2D, 1.9D, OURO, alpha);
		for (int side = -1; side <= 1; side += 2)
			for (int k = 0; k < 3; k++){
				double reach = 14.5D - 3.4D * k, low = 40.2D + k * 1.55D, drop = 4.6D - 2.0D * k, thick = 1.45D - 0.25D * k;
				double[][] spine = {{4.2D, low, 0}, {reach * 0.62D, low + 1.3D, 0}, {reach, low - drop, 0}};
				for (int p = 0; p < 2; p++){
					double[] a = spine[p], b = spine[p + 1];
					double ha = p == 0 ? 0.95D : 0.85D, hb = p == 0 ? 0.85D : 0.08D;
					for (int face = -1; face <= 1; face += 2)
						for (int half = -1; half <= 1; half += 2)
							quad(tess, view, show, cx, cz, tip, s, new double[][]{{side * a[0], a[1], face * thick}, {side * b[0], b[1], face * thick * (p == 0 ? 0.9D : 0.2D)},
									{side * b[0], b[1] + half * hb, 0}, {side * a[0], a[1] + half * ha, 0}}, k == 1 ? CLARO : OURO, half > 0 ? 1.0D : 0.66D, alpha);
				}
			}
		// the ruby, cut
		for (int face = -1; face <= 1; face += 2)
			for (int side = -1; side <= 1; side += 2){
				quad(tess, view, show, cx, cz, tip, s, new double[][]{{0, 42.1D, face * 3.1D}, {side * 2.2D, 42.1D, face * 1.95D}, {0, 45.0D, face * 1.95D}, {0, 42.1D, face * 3.1D}},
						RUBI, side > 0 ? 1.15D : 0.85D, alpha);
				quad(tess, view, show, cx, cz, tip, s, new double[][]{{0, 42.1D, face * 3.1D}, {side * 2.2D, 42.1D, face * 1.95D}, {0, 39.2D, face * 1.95D}, {0, 42.1D, face * 3.1D}},
						RUBI, side > 0 ? 0.75D : 0.55D, alpha);
			}
		for (int k = 0; k < 5; k++){
			piece(tess, view, show, cx, cz, tip, s, 1.35D, 44.2D + k * 3, 46.4D + k * 3, 1.1D, COURO, alpha);
			piece(tess, view, show, cx, cz, tip, s, 1.1D, 46.4D + k * 3, 47.2D + k * 3, 0.9D, OURO, alpha);
		}
		piece(tess, view, show, cx, cz, tip, s, 2.6D, 59.2D, 61.4D, 1.9D, OURO, alpha);
		for (int k = -1; k <= 1; k++)
			for (int face = -1; face <= 1; face += 2)
				quad(tess, view, show, cx, cz, tip, s, new double[][]{{k * 1.8D - 0.85D, 61.4D, face * 1.2D}, {k * 1.8D + 0.85D, 61.4D, face * 1.2D},
						{k * 2.3D, 66 - Math.abs(k) * 1.2D, 0}, {k * 2.3D, 66 - Math.abs(k) * 1.2D, 0}}, CLARO, face > 0 ? 1.0D : 0.8D, alpha);
	}

	/** Four points of the giant, given from its tip at scale 1. */
	private static void quad(Tessellator tess, View view, Show show, double cx, double cz, double tip, double s, double[][] at, double[] colour, double lit, double alpha){
		tess.setColorRGBA_F((float)Math.min(1.0D, colour[0] * lit / 255.0D), (float)Math.min(1.0D, colour[1] * lit / 255.0D), (float)Math.min(1.0D, colour[2] * lit / 255.0D), (float)alpha);
		for (double[] p : at) vertex(tess, view, show, cx + p[0] * s, tip + p[1] * s, cz + p[2] * s);
	}

	private static void piece(Tessellator tess, View view, Show show, double cx, double cz, double tip, double s, double halfX, double y0, double y1, double halfZ,
			double[] colour, double alpha){
		box(tess, view, show, cx - halfX * s, tip + y0 * s, cz - halfZ * s, cx + halfX * s, tip + y1 * s, cz + halfZ * s, colour, alpha);
	}

	// the Infinity Sword: its icon, one prism per pixel

	/** One pixel of the icon, as a square in the plane of the giant. */
	private static final class Piece {
		final double[][] quad;
		final double[] colour;
		final boolean cosmic;
		final int px, py;
		/** Pairs of corners (indices into quad) along the edges where the next pixel is empty. */
		final List<int[]> edges = new ArrayList<int[]>();

		Piece(double[][] quad, double[] colour, boolean cosmic, int px, int py){
			this.quad = quad;
			this.colour = colour;
			this.cosmic = cosmic;
			this.px = px;
			this.py = py;
		}
	}

	private static List<Piece> pieces;
	private static boolean pieceFailed;

	/** Builds the prisms once: from the icon of the Infinity Sword and its cosmic mask. Null when the sword cannot be read. */
	private static List<Piece> infinityPieces(){
		if (pieces != null || pieceFailed) return pieces;
		try {
			Item item = GameRegistry.findItem("Avaritia", "Infinity_Sword");
			if (item == null) throw new IllegalStateException("no Infinity Sword");
			IIcon icon = item.getIconFromDamage(0);
			int[] pixels = pixelsOf(icon);
			int width = icon.getIconWidth(), height = icon.getIconHeight();
			int[] mask = null;
			try {
				Object masked = item.getClass().getMethod("getMaskTexture", ItemStack.class, net.minecraft.entity.player.EntityPlayer.class).invoke(item, new ItemStack(item), null);
				if (masked instanceof IIcon) mask = pixelsOf((IIcon)masked);
			} catch (Throwable e){
				// the dark parts stand in for the mask
			}
			Set<Long> filled = new HashSet<Long>();
			for (int y = 0; y < height; y++)
				for (int x = 0; x < width; x++)
					if ((pixels[y * width + x] >>> 24) > 100 || mask != null && mask.length == pixels.length && (mask[y * width + x] >>> 24) > 100) filled.add(key(x, y));
			if (filled.isEmpty()) throw new IllegalStateException("empty icon");
			int tipX = 0, tipY = 0, rootX = 0, rootY = 0, best = Integer.MIN_VALUE, worst = Integer.MAX_VALUE;
			for (long k : filled){
				int x = (int)(k >> 16), y = (int)(k & 0xFFFF);
				if (x - y > best){
					best = x - y;
					tipX = x;
					tipY = y;
				}
				if (x - y < worst){
					worst = x - y;
					rootX = x;
					rootY = y;
				}
			}
			double length = Math.hypot(tipX - rootX + 1, tipY - rootY + 1), side = INFINITY_HEIGHT / length;
			double cos = Math.cos(Math.toRadians(-135)), sin = Math.sin(Math.toRadians(-135));
			List<Piece> built = new ArrayList<Piece>();
			for (long k : filled){
				int x = (int)(k >> 16), y = (int)(k & 0xFFFF);
				int argb = pixels[y * width + x];
				boolean cosmic = mask != null && mask.length == pixels.length ? (mask[y * width + x] >>> 24) > 100
						: (argb >>> 24) > 100 && ((argb >> 16 & 255) + (argb >> 8 & 255) + (argb & 255)) < 150;
				double[] colour = (argb >>> 24) > 100 ? new double[]{argb >> 16 & 255, argb >> 8 & 255, argb & 255} : new double[]{20, 10, 40};
				double[][] quad = new double[4][];
				int[][] corner = {{x, y}, {x + 1, y}, {x + 1, y + 1}, {x, y + 1}};
				for (int i = 0; i < 4; i++){
					double u = corner[i][0] - (tipX + 1.0D), v = tipY - corner[i][1];
					quad[i] = new double[]{(u * cos - v * sin) * side, (u * sin + v * cos) * side};
				}
				Piece piece = new Piece(quad, colour, cosmic, x, y);
				int[][] next = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
				int[][] ends = {{0, 1}, {1, 2}, {2, 3}, {3, 0}};
				for (int i = 0; i < 4; i++)
					if (!filled.contains(key(x + next[i][0], y + next[i][1]))) piece.edges.add(ends[i]);
				built.add(piece);
			}
			Collections.sort(built, new Comparator<Piece>(){
				@Override
				public int compare(Piece a, Piece b){
					return a.py != b.py ? a.py - b.py : a.px - b.px;
				}
			});
			pieces = built;
		} catch (Throwable e){
			pieceFailed = true;
			am2.LogHelper.warn("Arsenal: the Infinity Sword icon cannot be drawn, the golden giant is used instead: %s", e.toString());
		}
		return pieces;
	}

	private static long key(int x, int y){
		return ((long)x << 16) | (y & 0xFFFF);
	}

	private static int[] pixelsOf(IIcon icon){
		int[][] frames = ((TextureAtlasSprite)icon).getFrameTextureData(0);
		return frames[0];
	}

	private static void infinity(Tessellator tess, View view, Show show, List<Piece> list, double tip, double born, double t, double alpha){
		double half = 1.8D * born, cz = show.aimDist, beyond = ArsenalRift.edge(show);
		for (Piece piece : list){
			// still on the other side of the rift
			if (tip + piece.quad[0][1] * born > beyond) continue;
			double[] colour = piece.colour;
			if (piece.cosmic){
				double flick = 0.5D + 0.5D * Math.sin(t * 3.1D + piece.px * 1.7D + piece.py * 2.3D);
				boolean star = (piece.px * 7 + piece.py * 13) % 6 == 0;
				double[] glow = rainbow(piece.px * 0.35D + piece.py * 0.2D + t * 2.5D);
				colour = star ? new double[]{Math.min(255, 120 + glow[0] * 0.5D + 70 * flick), Math.min(255, 120 + glow[1] * 0.5D + 70 * flick), Math.min(255, 150 + glow[2] * 0.4D + 60 * flick)}
						: new double[]{46 + 34 * flick + glow[0] * 0.12D, 18 + 18 * flick + glow[1] * 0.10D, 104 + 56 * flick + glow[2] * 0.14D};
			}else{
				colour = new double[]{Math.min(255, colour[0] * 1.18D + 18), Math.min(255, colour[1] * 1.18D + 18), Math.min(255, colour[2] * 1.18D + 18)};
			}
			tess.setColorRGBA_F((float)(colour[0] / 255.0D), (float)(colour[1] / 255.0D), (float)(colour[2] / 255.0D), (float)alpha);
			for (int face = -1; face <= 1; face += 2)
				for (int i = 0; i < 4; i++)
					vertex(tess, view, show, show.aimSide + piece.quad[i][0] * born, tip + piece.quad[i][1] * born, cz + face * half);
			tess.setColorRGBA_F((float)(colour[0] * 0.7D / 255.0D), (float)(colour[1] * 0.7D / 255.0D), (float)(colour[2] * 0.7D / 255.0D), (float)alpha);
			for (int[] edge : piece.edges){
				double[] a = piece.quad[edge[0]], b = piece.quad[edge[1]];
				vertex(tess, view, show, show.aimSide + a[0] * born, tip + a[1] * born, cz - half);
				vertex(tess, view, show, show.aimSide + b[0] * born, tip + b[1] * born, cz - half);
				vertex(tess, view, show, show.aimSide + b[0] * born, tip + b[1] * born, cz + half);
				vertex(tess, view, show, show.aimSide + a[0] * born, tip + a[1] * born, cz + half);
			}
		}
	}

	private static void vertex(Tessellator tess, View view, Show show, double x, double y, double z){
		view.place(show.wx(x, z), show.oy + y, show.wz(x, z));
		tess.addVertex(view.px, view.py, view.pz);
	}

	// ------------------------------------------------------------------ the sky and the ground

	/** The storm over the aimed point: dark clouds that turn, with a gold underside near the middle. */
	static void clouds(Minecraft mc, View view, Show show, double t, double fade){
		double force = ArsenalScene.smooth((t - (ArsenalScene.CLOSE_FROM - 0.15D)) / 1.2D) * (1.0D - 0.4D * ArsenalScene.smooth((t - ArsenalScene.IMPACT - 0.7D) / 0.8D));
		force *= 1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT - 2.2D) / 1.2D);
		if (force * fade <= 0.01D) return;
		final double[][] spots = new double[show.scene.clouds.size()][];
		for (int i = 0; i < spots.length; i++){
			double[] c = show.scene.clouds.get(i);
			double a = c[0] + (t - 9.0D) * (0.35D + 0.25D * c[4]) * (1.4D - c[1] / 90.0D);
			double lx = show.aimSide + Math.cos(a) * c[1], lz = show.aimDist + Math.sin(a) * c[1], ly = show.aimGround + 112.0D + c[2] - (74.0D - c[1]) * 0.10D;
			view.place(show.wx(lx, lz), show.oy + ly, show.wz(lx, lz));
			spots[i] = new double[]{lx, ly, lz, c[3], c[1], view.px * view.px + view.py * view.py + view.pz * view.pz};
		}
		java.util.Arrays.sort(spots, new Comparator<double[]>(){
			@Override
			public int compare(double[] a, double[] b){
				return Double.compare(b[5], a[5]);
			}
		});
		mc.getTextureManager().bindTexture(ArsenalRenderer.CLOUD);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		double[] dark = {72, 46, 86};
		for (double[] s : spots) flat(tess, view, show, s[0], s[1], s[2], s[3], s[3] * 0.55D, dark, 0.92D * force * fade);
		tess.draw();
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		tess.startDrawingQuads();
		for (double[] s : spots)
			if (s[4] < 44) flat(tess, view, show, s[0], s[1] - 5, s[2], s[3] * 0.8D, s[3] * 0.4D, ArsenalRenderer.GOLD, 0.75D * force * fade * (1 - s[4] / 48.0D));
		tess.draw();
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	/** A cloud sprite facing the camera, given in the caster's frame. */
	private static void flat(Tessellator tess, View view, Show show, double lx, double ly, double lz, double width, double height, double[] colour, double alpha){
		if (alpha <= 0.01D) return;
		view.place(show.wx(lx, lz), show.oy + ly, show.wz(lx, lz));
		double w = width * 0.5D * view.k, h = height * 0.5D * view.k;
		tess.setColorRGBA_F((float)(colour[0] / 255.0D), (float)(colour[1] / 255.0D), (float)(colour[2] / 255.0D), (float)Math.min(1.0D, alpha));
		tess.addVertexWithUV(view.px - view.rightX * w - view.upX * h, view.py - view.rightY * w - view.upY * h, view.pz - view.rightZ * w - view.upZ * h, 0, 1);
		tess.addVertexWithUV(view.px + view.rightX * w - view.upX * h, view.py + view.rightY * w - view.upY * h, view.pz + view.rightZ * w - view.upZ * h, 1, 1);
		tess.addVertexWithUV(view.px + view.rightX * w + view.upX * h, view.py + view.rightY * w + view.upY * h, view.pz + view.rightZ * w + view.upZ * h, 1, 0);
		tess.addVertexWithUV(view.px - view.rightX * w + view.upX * h, view.py - view.rightY * w + view.upY * h, view.pz - view.rightZ * w + view.upZ * h, 0, 0);
	}

	/** The lights of the finale: the trails of the rising swords, the mark on the ground, the glow of the giant and the blast. */
	static void lights(Minecraft mc, View view, Show show, double t, double fade){
		if (t < ArsenalScene.CLOSE_FROM - 0.2D) return;
		ArsenalScene scene = show.scene;
		Tessellator tess = Tessellator.instance;
		double gx = show.aimSide, gz = show.aimDist, ground = show.aimGround;
		double wx = show.wx(gx, gz), wz = show.wz(gx, gz), wy = show.oy + ground;

		// the trails of the swords that rise
		mc.getTextureManager().bindTexture(ArsenalRenderer.GLOW);
		tess.startDrawingQuads();
		double mark = ArsenalScene.smooth((t - ArsenalScene.CLOSE_FROM) / 0.8D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT) / 0.15D));
		if (t < ArsenalScene.IMPACT){
			double born = ArsenalScene.smooth((t - ArsenalScene.GIANT_FROM + 0.5D) / 0.6D);
			if (born > 0.01D){
				double tip = tip(show, t);
				double size = show.infinite ? 34.0D : 18.0D * GOLD_SCALE;
				double[] tint = show.infinite ? rainbow(t * 2.2D) : ArsenalRenderer.GOLD;
				ArsenalRenderer.billboard(tess, view, wx, show.oy + tip + (show.infinite ? 46.0D : 24.0D * GOLD_SCALE), wz, size * 1.8D, tint, 0.34D * born * fade);
			}
		}
		double d = t - ArsenalScene.IMPACT;
		if (d >= 0 && d < 1.0D){
			double q = Math.min(1.0D, d / 0.9D);
			ArsenalRenderer.billboard(tess, view, wx, wy + 6, wz, 10 + 34 * ArsenalScene.smooth(q), show.infinite ? RAINBOW[(int)(t * 7) % 7] : LARANJA, 1.1D * Math.pow(1 - q, 1.5D) * fade);
			ArsenalRenderer.billboard(tess, view, wx, wy + 40, wz, 6 + 10 * Math.exp(-d * 2), CLARO, 0.7D * Math.exp(-d / 0.7D) * fade);
		}
		tess.draw();

		mc.getTextureManager().bindTexture(ArsenalRenderer.STAR);
		tess.startDrawingQuads();
		if (d >= 0 && d < 1.0D){
			double q = Math.min(1.0D, d / 0.9D);
			ArsenalRenderer.billboard(tess, view, wx, wy + 3, wz, 6 + 50 * ArsenalScene.smooth(q), ArsenalRenderer.PALE, Math.pow(1 - q, 2.0D) * fade);
		}
		tess.draw();

		// what the giant falls with: streaks of light down the sky
		mc.getTextureManager().bindTexture(Streaks.TEXTURE);
		tess.startDrawingQuads();
		double falling = ArsenalScene.smooth((t - ArsenalScene.GIANT_FROM) / 0.6D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT) / 0.25D));
		if (falling > 0.01D){
			double tip = tip(show, t);
			double[][] lines = {{0, 0, 4.0D}, {-9, 2, 1.1D}, {9, -2, 1.1D}, {-4, -5, 0.8D}, {5, 5, 0.8D}, {-14, -1, 0.6D}, {14, 1, 0.6D}};
			for (int i = 0; i < lines.length; i++){
				double lx = gx + lines[i][0], lz = gz + lines[i][1];
				double[] c = show.infinite ? rainbow(i + t * 4) : CLARO;
				ArsenalRenderer.streak(tess, view, show.wx(lx, lz), show.oy + tip + 10, show.wz(lx, lz), 0, -1, 0, 75 + Math.abs(lines[i][0]) * 3, lines[i][2], c, 0.55D * falling * fade);
			}
		}
		tess.draw();

		// the mark on the ground, and what the blast does to it
		mc.getTextureManager().bindTexture(ArsenalRenderer.WAVE);
		tess.startDrawingQuads();
		// the golden ring shrinks onto the radius the blow reaches
		double radius = show.infinite ? show.radius : show.radius + 8.0D * (1.0D - ArsenalScene.smooth((t - ArsenalScene.CLOSE_FROM) / 2.4D));
		if (mark > 0.01D){
			ArsenalRenderer.disc(tess, view, wx, wy + 0.12D, wz, radius / 0.86D, 0, 1, 0, 0, show.infinite ? rainbow(t * 2) : ArsenalRenderer.GOLD, mark * fade, false, 1);
		}
		if (d >= 0){
			double[][] rings = {{0.0D, 92.0D, 1.1D}, {0.16D, 66.0D, 0.8D}, {0.34D, 44.0D, 0.6D}};
			for (double[] ring : rings){
				double q = (d - ring[0]) / 1.0D;
				if (q > 0 && q < 1) ArsenalRenderer.disc(tess, view, wx, wy + 0.2D, wz, 4 + ring[1] * ArsenalScene.smooth(q), 0, 1, 0, 0, CLARO, Math.pow(1 - q, 1.3D) * ring[2] * fade, false, 1);
			}
			if (show.infinite){
				double firm = 1.0D - ArsenalScene.smooth((d - 1.6D) / 0.8D);
				for (int k = 0; k < 3; k++)
					ArsenalRenderer.disc(tess, view, wx, wy + 0.3D + k * 0.05D, wz, (show.radius + k * 0.7D) / 0.86D, 0, 1, 0, 0, rainbow(t * 3 + k * 2.3D),
							0.75D * firm * ArsenalScene.smooth(d / 0.15D) * fade, false, 1);
			}
		}
		tess.draw();

		mc.getTextureManager().bindTexture(ArsenalRenderer.GATE);
		tess.startDrawingQuads();
		if (mark > 0.01D){
			ArsenalRenderer.disc(tess, view, wx, wy + 0.16D, wz, show.infinite ? show.radius * 0.92D : 13.0D, t * 1.1D, 1, 0, 0, show.infinite ? new double[]{200, 170, 255} : ArsenalRenderer.PALE,
					0.55D * mark * fade, false, 1);
			ArsenalRenderer.disc(tess, view, wx, wy + 0.2D, wz, 13.0D, -t * 2.4D, 1, 0, 0, ArsenalRenderer.PALE, 0.5D * mark * fade, false, 1);
		}
		// the whirlpool of gold above the aimed point
		double storm = ArsenalScene.smooth((t - (ArsenalScene.CLOSE_FROM - 0.15D)) / 1.2D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT) / 0.6D));
		if (storm > 0.01D)
			for (int k = 0; k < 3; k++)
				if (ArsenalRift.edge(show) == Double.MAX_VALUE) ArsenalRenderer.disc(tess, view, wx, show.oy + ground + 100.0D + k * 2, wz, 20 + 14 * k, t * (k == 1 ? -0.5D : 0.8D - 0.25D * k), 0, 1, 0, GOLD_RING(), 0.18D * storm * fade, false, 1);
		tess.draw();

		mc.getTextureManager().bindTexture(ArsenalRenderer.FISSURE);
		tess.startDrawingQuads();
		if (d >= 0){
			ArsenalRenderer.disc(tess, view, wx, wy + 0.10D, wz, 12 + 34 * ArsenalScene.smooth(d / 0.45D), 0.6D, 1, 0, 0, LARANJA, (1.0D - 0.45D * ArsenalScene.smooth((d - 0.8D) / 1.0D)) * (1.0D - ArsenalScene.smooth((d - 2.4D) / 1.3D)), false, 1);
			ArsenalRenderer.disc(tess, view, wx, wy + 0.14D, wz, 10 + 20 * ArsenalScene.smooth(d / 0.3D), 2.2D, 1, 0, 0, CLARO, 0.8D * (1 - ArsenalScene.smooth((d - 0.2D) / 0.9D)), false, 1);
		}
		tess.draw();

		// dust thrown up by the blast
		if (d >= 0 && d < 2.0D){
			mc.getTextureManager().bindTexture(ArsenalRenderer.CLOUD);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			tess.startDrawingQuads();
			for (int k = 0; k < 26; k++){
				double a = k * 2.4D, r = 6 + (k % 7) * 3 + 20 * ArsenalScene.smooth(d / 1.2D);
				flat(tess, view, show, gx + Math.cos(a) * r, ground + 2 + (k % 5) * 2.2D + 8 * d, gz + Math.sin(a) * r, 4 + 7 * d, 3 + 5 * d, new double[]{116, 82, 56},
						0.75D * (1 - ArsenalScene.smooth((d - 0.5D) / 1.4D)) * fade);
			}
			tess.draw();
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		}
	}

	private static double[] GOLD_RING(){
		return ArsenalRenderer.GOLD;
	}

	/** The texture of the streaks, the same light as the trails of the swords. */
	private static final class Streaks {
		static final net.minecraft.util.ResourceLocation TEXTURE = new net.minecraft.util.ResourceLocation("arsmagica2", "textures/misc/arsenal/luz_risco.png");
	}
}
