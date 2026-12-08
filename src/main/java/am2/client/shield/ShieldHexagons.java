package am2.client.shield;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/**
 * Clean anime-style defensive barrier hexagons: translucent blue-white honeycomb panels
 * on impact and outward-flying shards when the shield shatters.
 */
public final class ShieldHexagons {
	/** Seconds a panel and the shattering last. */
	public static final double PANEL_LIFE = 1.0D, SHATTER_LIFE = 0.9D;

	private static final double HEX_RADIUS = 0.215D, HEX_STEP = 0.40D, BORDER_WIDTH = 0.026D;
	private static final int SHARD_COUNT = 24;
	private static final double GOLDEN_ANGLE = Math.PI * (3.0D - Math.sqrt(5.0D));

	private static final double[] HEX_COS = new double[6];
	private static final double[] HEX_SIN = new double[6];
	private static final double[] RING_COS = new double[6];
	private static final double[] RING_SIN = new double[6];

	static {
		for (int i = 0; i < 6; i++){
			double vertexAngle = Math.toRadians(30.0D + i * 60.0D);
			HEX_COS[i] = Math.cos(vertexAngle);
			HEX_SIN[i] = Math.sin(vertexAngle);
			double neighborAngle = Math.toRadians(i * 60.0D);
			RING_COS[i] = Math.cos(neighborAngle);
			RING_SIN[i] = Math.sin(neighborAngle);
		}
	}

	private ShieldHexagons(){
	}

	/**
	 * One honeycomb panel. The caller has already translated the matrix to the centre of the shielded
	 * entity (camera-relative, world axes).
	 * dx,dy,dz: unit vector from that centre towards where the hit came from.
	 * radius: distance in blocks from the centre to the panel.
	 * age: seconds since the hit, 0..PANEL_LIFE (pop in quickly, then fade out).
	 * alpha: overall opacity 0..1 (the caller lowers it in first person).
	 */
	public static void panel(double dx, double dy, double dz, double radius, double age, float alpha){
		if (age < 0.0D || age >= PANEL_LIFE || alpha <= 0.001F) return;

		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double nx, ny, nz;
		if (len < 1.0E-6D){
			nx = 0.0D;
			ny = 0.0D;
			nz = 1.0D;
		}else{
			nx = dx / len;
			ny = dy / len;
			nz = dz / len;
		}

		// tangent basis perpendicular to normal (handles straight up/down)
		double ux, uy, uz;
		if (Math.abs(ny) < 0.99D){
			ux = nz;
			uy = 0.0D;
			uz = -nx;
		}else{
			ux = 0.0D;
			uy = -nz;
			uz = ny;
		}
		double uLen = Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= uLen;
		uy /= uLen;
		uz /= uLen;
		double vx = ny * uz - nz * uy;
		double vy = nz * ux - nx * uz;
		double vz = nx * uy - ny * ux;

		double t = age / PANEL_LIFE;
		double popIn = Math.min(1.0D, age / 0.075D);
		double scale = 0.72D + 0.28D * (1.0D - (1.0D - popIn) * (1.0D - popIn));
		double fade = t < 0.2D ? 1.0D : 1.0D - smoothstep((t - 0.2D) / 0.8D);
		float masterAlpha = alpha * (float)(popIn * fade);
		if (masterAlpha <= 0.001F) return;

		double cx = nx * radius;
		double cy = ny * radius;
		double cz = nz * radius;

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);

		Tessellator tess = Tessellator.instance;

		// base pass with normal blending so the panel stays crisp against a bright blue sky
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addHexagon(tess, cx, cy, cz, ux, uy, uz, vx, vy, vz, HEX_RADIUS * scale, BORDER_WIDTH * scale, masterAlpha, false);
		double ringAlphaFactor = Math.min(1.0D, Math.max(0.0D, (age - 0.025D) / 0.075D));
		float outerAlpha = masterAlpha * 0.72F * (float)ringAlphaFactor;
		if (outerAlpha > 0.001F){
			double step = HEX_STEP * scale;
			for (int i = 0; i < 6; i++){
				double ox = cx + (ux * RING_COS[i] + vx * RING_SIN[i]) * step;
				double oy = cy + (uy * RING_COS[i] + vy * RING_SIN[i]) * step;
				double oz = cz + (uz * RING_COS[i] + vz * RING_SIN[i]) * step;
				addHexagon(tess, ox, oy, oz, ux, uy, uz, vx, vy, vz, HEX_RADIUS * 0.96D * scale, BORDER_WIDTH * scale,
						outerAlpha, false);
			}
		}
		tess.draw();

		// thin additive blue-white rim highlight for anime glow
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addHexagon(tess, cx, cy, cz, ux, uy, uz, vx, vy, vz, HEX_RADIUS * scale, BORDER_WIDTH * 0.55D * scale,
				masterAlpha * 0.65F, true);
		if (outerAlpha > 0.001F){
			double step = HEX_STEP * scale;
			for (int i = 0; i < 6; i++){
				double ox = cx + (ux * RING_COS[i] + vx * RING_SIN[i]) * step;
				double oy = cy + (uy * RING_COS[i] + vy * RING_SIN[i]) * step;
				double oz = cz + (uz * RING_COS[i] + vz * RING_SIN[i]) * step;
				addHexagon(tess, ox, oy, oz, ux, uy, uz, vx, vy, vz, HEX_RADIUS * 0.96D * scale,
						BORDER_WIDTH * 0.55D * scale, outerAlpha * 0.55F, true);
			}
		}
		tess.draw();

		GL11.glDepthMask(true);
		GL11.glPopAttrib();
	}

	/**
	 * The whole-body shell: a honeycomb wrapped on an upright ellipsoid, centred like the panels.
	 * halfWidth/halfHeight in blocks; age: seconds since it rose; alpha: overall opacity 0..1.
	 */
	public static void shell(double halfWidth, double halfHeight, double age, float alpha){
		if (age < 0.0D || alpha <= 0.001F) return;
		double pop = Math.min(1.0D, age / 0.15D);
		double grow = 0.8D + 0.2D * (1.0D - (1.0D - pop) * (1.0D - pop));

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);

		Tessellator tess = Tessellator.instance;
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addShell(tess, halfWidth * grow, halfHeight * grow, age, alpha * (float)pop, false);
		tess.draw();
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addShell(tess, halfWidth * grow, halfHeight * grow, age, alpha * (float)pop * 0.45F, true);
		tess.draw();

		GL11.glDepthMask(true);
		GL11.glPopAttrib();
	}

	private static void addShell(Tessellator tess, double a, double b, double age, float alpha, boolean highlightOnly){
		// nine rows of hexagons, every other one shifted by half a cell, plus one at each pole
		for (int row = -5; row <= 5; row++){
			double lat = Math.abs(row) == 5 ? Math.signum(row) * Math.PI / 2 : row * Math.toRadians(16.5D);
			double cosLat = Math.cos(lat), sinLat = Math.sin(lat);
			int count = Math.abs(row) == 5 ? 1 : (int)Math.round(Math.PI * 2 * a * cosLat / (HEX_RADIUS * 1.75D));
			for (int i = 0; i < count; i++){
				double lon = Math.PI * 2 * (i + 0.5D * (row & 1)) / count;
				double cosLon = Math.cos(lon), sinLon = Math.sin(lon);
				double nx = cosLat * cosLon / a, ny = sinLat / b, nz = cosLat * sinLon / a;
				double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
				nx /= length;
				ny /= length;
				nz /= length;
				double ux = -sinLon, uz = cosLon;
				float shimmer = 0.72F + 0.28F * (float)Math.sin(age * 5.0D + row * 0.9D + lon * 2.0D);
				addHexagon(tess, a * cosLat * cosLon, b * sinLat, a * cosLat * sinLon, ux, 0.0D, uz,
						ny * uz, nz * ux - nx * uz, -ny * ux, HEX_RADIUS * 0.93D, BORDER_WIDTH * 0.8D, alpha * shimmer,
						highlightOnly);
			}
		}
	}

	/** The shield breaking: hexagon shards all around flying outwards and fading. age 0..SHATTER_LIFE. */
	public static void shatter(double radius, double age, float alpha){
		if (age < 0.0D || age >= SHATTER_LIFE || alpha <= 0.001F) return;

		double t = age / SHATTER_LIFE;
		double easeOut = 1.0D - (1.0D - t) * (1.0D - t);
		double fade = t < 0.15D ? 1.0D : 1.0D - smoothstep((t - 0.15D) / 0.85D);
		float masterAlpha = alpha * (float)fade;
		if (masterAlpha <= 0.001F) return;

		double shardScale = 1.0D - 0.35D * t;

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);

		Tessellator tess = Tessellator.instance;

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addShatterShards(tess, radius, t, easeOut, shardScale, masterAlpha, false);
		tess.draw();

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		tess.startDrawing(GL11.GL_TRIANGLES);
		addShatterShards(tess, radius, t, easeOut, shardScale, masterAlpha * 0.65F, true);
		tess.draw();

		GL11.glDepthMask(true);
		GL11.glPopAttrib();
	}

	private static void addShatterShards(Tessellator tess, double radius, double t, double easeOut, double shardScale,
			float alpha, boolean highlightOnly){
		for (int i = 0; i < SHARD_COUNT; i++){
			double ny = 1.0D - (2.0D * (i + 0.5D)) / SHARD_COUNT;
			double rPlane = Math.sqrt(Math.max(0.0D, 1.0D - ny * ny));
			double theta = i * GOLDEN_ANGLE;
			double nx = Math.cos(theta) * rPlane;
			double nz = Math.sin(theta) * rPlane;

			double ux, uy, uz;
			if (Math.abs(ny) < 0.99D){
				ux = nz;
				uy = 0.0D;
				uz = -nx;
			}else{
				ux = 0.0D;
				uy = -nz;
				uz = ny;
			}
			double uLen = Math.sqrt(ux * ux + uy * uy + uz * uz);
			ux /= uLen;
			uy /= uLen;
			uz /= uLen;
			double vx = ny * uz - nz * uy;
			double vy = nz * ux - nx * uz;
			double vz = nx * uy - ny * ux;

			// deterministic spin and outward speed per shard
			double spin = t * (1.8D + 0.7D * (i % 4)) * ((i & 1) == 0 ? 1.0D : -1.0D);
			double cosS = Math.cos(spin);
			double sinS = Math.sin(spin);
			double sux = ux * cosS + vx * sinS;
			double suy = uy * cosS + vy * sinS;
			double suz = uz * cosS + vz * sinS;
			double svx = -ux * sinS + vx * cosS;
			double svy = -uy * sinS + vy * cosS;
			double svz = -uz * sinS + vz * cosS;

			// slight tilt as the shard tumbles outwards
			double tilt = t * 0.65D * ((i % 3) - 1);
			double cosT = Math.cos(tilt);
			double sinT = Math.sin(tilt);
			double tux = sux * cosT + nx * sinT;
			double tuy = suy * cosT + ny * sinT;
			double tuz = suz * cosT + nz * sinT;

			double dist = radius + easeOut * (1.15D + 0.25D * (i % 3));
			double sx = nx * dist;
			double sy = ny * dist;
			double sz = nz * dist;
			double size = HEX_RADIUS * (0.68D + 0.14D * (i % 3)) * shardScale;

			addHexagon(tess, sx, sy, sz, tux, tuy, tuz, svx, svy, svz, size, BORDER_WIDTH * 0.85D * shardScale,
					alpha, highlightOnly);
		}
	}

	/**
	 * Adds one hexagon to an active GL_TRIANGLES Tessellator batch: either the translucent blue fill
	 * with a crisp azure border (highlightOnly=false) or a thin blue-white edge glow (highlightOnly=true).
	 */
	private static void addHexagon(Tessellator tess, double cx, double cy, double cz,
			double ux, double uy, double uz, double vx, double vy, double vz,
			double outerR, double borderW, float alpha, boolean highlightOnly){
		double innerR = Math.max(0.02D, outerR - borderW);

		if (!highlightOnly){
			// translucent sky-blue interior fill
			float fillCenterA = alpha * 0.20F;
			float fillEdgeA = alpha * 0.36F;
			for (int i = 0; i < 6; i++){
				int next = (i + 1) % 6;
				double x1 = cx + (ux * HEX_COS[i] + vx * HEX_SIN[i]) * innerR;
				double y1 = cy + (uy * HEX_COS[i] + vy * HEX_SIN[i]) * innerR;
				double z1 = cz + (uz * HEX_COS[i] + vz * HEX_SIN[i]) * innerR;
				double x2 = cx + (ux * HEX_COS[next] + vx * HEX_SIN[next]) * innerR;
				double y2 = cy + (uy * HEX_COS[next] + vy * HEX_SIN[next]) * innerR;
				double z2 = cz + (uz * HEX_COS[next] + vz * HEX_SIN[next]) * innerR;

				tess.setColorRGBA_F(0.45F, 0.78F, 1.0F, fillCenterA);
				tess.addVertex(cx, cy, cz);
				tess.setColorRGBA_F(0.32F, 0.70F, 0.98F, fillEdgeA);
				tess.addVertex(x1, y1, z1);
				tess.setColorRGBA_F(0.32F, 0.70F, 0.98F, fillEdgeA);
				tess.addVertex(x2, y2, z2);
			}
		}

		// crisp perimeter border (two triangles per edge)
		float r = highlightOnly ? 0.85F : 0.28F;
		float g = highlightOnly ? 0.96F : 0.66F;
		float b = 1.0F;
		float borderA = highlightOnly ? alpha : alpha * 0.88F;

		for (int i = 0; i < 6; i++){
			int next = (i + 1) % 6;
			double ix1 = cx + (ux * HEX_COS[i] + vx * HEX_SIN[i]) * innerR;
			double iy1 = cy + (uy * HEX_COS[i] + vy * HEX_SIN[i]) * innerR;
			double iz1 = cz + (uz * HEX_COS[i] + vz * HEX_SIN[i]) * innerR;
			double ox1 = cx + (ux * HEX_COS[i] + vx * HEX_SIN[i]) * outerR;
			double oy1 = cy + (uy * HEX_COS[i] + vy * HEX_SIN[i]) * outerR;
			double oz1 = cz + (uz * HEX_COS[i] + vz * HEX_SIN[i]) * outerR;

			double ix2 = cx + (ux * HEX_COS[next] + vx * HEX_SIN[next]) * innerR;
			double iy2 = cy + (uy * HEX_COS[next] + vy * HEX_SIN[next]) * innerR;
			double iz2 = cz + (uz * HEX_COS[next] + vz * HEX_SIN[next]) * innerR;
			double ox2 = cx + (ux * HEX_COS[next] + vx * HEX_SIN[next]) * outerR;
			double oy2 = cy + (uy * HEX_COS[next] + vy * HEX_SIN[next]) * outerR;
			double oz2 = cz + (uz * HEX_COS[next] + vz * HEX_SIN[next]) * outerR;

			tess.setColorRGBA_F(r, g, b, borderA);
			tess.addVertex(ix1, iy1, iz1);
			tess.addVertex(ox1, oy1, oz1);
			tess.addVertex(ox2, oy2, oz2);

			tess.addVertex(ix1, iy1, iz1);
			tess.addVertex(ox2, oy2, oz2);
			tess.addVertex(ix2, iy2, iz2);
		}
	}

	private static double smoothstep(double x){
		double c = Math.max(0.0D, Math.min(1.0D, x));
		return c * c * (3.0D - 2.0D * c);
	}
}
