package am2.client.guardian;

import am2.bosses.earth.EarthShow;
import am2.entities.EntityManaElemental;
import am2.entities.EntitySpellProjectile;
import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import static am2.client.guardian.GuardianShapes.*;

/** The pictures of what the elementals do: the circle that warns, the ring, the spikes, the wave, the eruption, the burst of mana. */
final class ElementalScenes implements EntityElemental.Pictures{

	static final ElementalScenes INSTANCE = new ElementalScenes();
	private static final float[] AMBER = {1.00F, 0.66F, 0.16F}, LAVA = {1.00F, 0.40F, 0.06F}, SEA = {0.20F, 0.70F, 1.00F}, VIOLET = {0.80F, 0.36F, 1.00F};

	private static float[] tint(ElementalRules kind){
		switch (kind){
		case EARTH: return AMBER;
		case FIRE: return LAVA;
		case WATER: return SEA;
		default: return VIOLET;
		}
	}

	// ---------------------------------------------------------------- every tick

	@Override
	public void lives(EntityElemental e){
		World w = e.worldObj;
		float[] c = tint(e.rules);
		double wide = e.width * 0.7D, x = e.posX, y = e.boundingBox.minY, z = e.posZ;
		int n = GuardianBits.many(3);
		if (e.deathTime == 1){
			GuardianBits.burst(w, x, y, z, e.isLesser() ? 0.15D : e.rules == ElementalRules.EARTH ? 0.8D : 0.25D, c);
			for (int i = n * 12; i > 0; i--) GuardianBits.streak(x, y + e.height * 0.5D, z, GuardianBits.jitter(9), 2 + GuardianBits.jitter(7), GuardianBits.jitter(9), 0.7D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : c);
		}
		if (n == 0 || e.isInvisible()) return;
		if (e.rules != ElementalRules.EARTH && e.ticksExisted % (e.rules == ElementalRules.FIRE ? 2 : 4) == 0)
			GuardianBits.mote(x + GuardianBits.jitter(wide), y + e.height * (0.2D + 0.7D * GuardianBits.RANDOM.nextDouble()), z + GuardianBits.jitter(wide), 0, e.rules == ElementalRules.WATER ? -0.6D : 0.9D, 0, 0.9D, 0.045D, c);
		if (e.act() == ElementalRules.BURST && e.actTime(1) < ElementalRules.lands(ElementalRules.BURST) && e.rules != ElementalRules.EARTH)
			for (int i = 0; i < n; i++) GuardianBits.inward(x, y + e.height * 0.55D, z, 4.5D, 0.45D, 0.06D, i == 0 ? GuardianDraw.WHITE : c);
		if (e.trail() == ElementalRules.CAST && e.hasRoad() && e.trailTime(1) <= ElementalRules.LANE_TICKS){
			double[] p = e.trailPlace();
			double k = e.trailTime(1) * ElementalRules.LANE_SPEED, px = p[0] + p[3] * k, pz = p[2] + p[4] * k, py = EarthShow.ground(w, px, p[1] + 1, pz, 2, 6);
			if (e.rules == ElementalRules.EARTH) GuardianBits.burst(w, px, py, pz, 0.12D, c);
			else for (int i = 0; i < n * 2; i++) GuardianBits.streak(px + GuardianBits.jitter(1.4D), py + 1.4D, pz + GuardianBits.jitter(1.4D), p[3] * 5 + GuardianBits.jitter(3), 3 + GuardianBits.jitter(2), p[4] * 5 + GuardianBits.jitter(3), 0.5D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : c);
		}
	}

	@Override
	public void lands(EntityElemental e, int act){
		World w = e.worldObj;
		float[] c = tint(e.rules);
		double yaw = Math.toRadians(e.rotationYaw), far = e.width / 2 + 1, y = e.boundingBox.minY;
		String sound = null;
		if (act == ElementalRules.STRIKE && !e.isLesser()){
			double x = e.posX - Math.sin(yaw) * far, z = e.posZ + Math.cos(yaw) * far;
			if (e.rules == ElementalRules.EARTH) GuardianBits.burst(w, x, y, z, 0.2D, c);
			else for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.streak(x, y + 1.2D, z, GuardianBits.jitter(6), GuardianBits.jitter(5), GuardianBits.jitter(6), 0.4D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : c);
		}
		if (act == ElementalRules.BURST){
			if (e.rules == ElementalRules.EARTH) GuardianBits.burst(w, e.posX, y, e.posZ, 0.8D, c);
			if (e.rules != ElementalRules.EARTH) for (int i = GuardianBits.many(50); i > 0; i--){
				double a = i * 2.4D, v = 7 + 6 * GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(e.posX, y + 1.4D, e.posZ, Math.cos(a) * v, 3 + GuardianBits.jitter(3), Math.sin(a) * v, 0.6D, 0.07D, i % 4 == 0 ? GuardianDraw.WHITE : c);
			}
			sound = e.rules == ElementalRules.EARTH ? "earth.impact" : e.rules == ElementalRules.FIRE ? "fire.burst" : e.rules == ElementalRules.WATER ? "water.burst" : "arcane.burst";
		}
		if (act == ElementalRules.CAST && e.hasRoad()) sound = e.rules == ElementalRules.EARTH ? "earth.crack" : "water.wave";
		if (sound != null) w.playSound(e.posX, y + 1, e.posZ, "arsmagica2:guardian." + sound, 2.0F, 1.1F, false);
	}

	// ---------------------------------------------------------------- every frame

	/** x, y, z: between its feet, from the camera. */
	static void draw(EntityElemental e, ElementalModel body, double x, double y, double z, float partial){
		boolean flames = e.rules == ElementalRules.FIRE, warns = e.act() == ElementalRules.BURST;
		boolean whips = e.rules == ElementalRules.MANA && e.act() == ElementalRules.CAST;
		if (!flames && !warns && !whips && e.trail() == 0) return;
		Minecraft mc = Minecraft.getMinecraft();
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			double[] p = e.trailPlace();
			// from where it stood then, not from where it is now
			double dx = x + p[0] - lerp(e.lastTickPosX, e.posX, partial), dy = y + p[1] - (lerp(e.lastTickPosY, e.posY, partial) - e.yOffset), dz = z + p[2] - lerp(e.lastTickPosZ, e.posZ, partial);
			double age = e.trailTime(partial);
			if (e.trail() != 0 && e.rules == ElementalRules.EARTH){
				GL11.glDisable(GL11.GL_BLEND);
				GL11.glEnable(GL11.GL_CULL_FACE);
				mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
				t.startDrawingQuads();
				if (e.trail() == ElementalRules.CAST) spikes(t, e, p, dx, dy, dz, age);
				else teeth(t, e, p, dx, dy, dz, age);
				t.draw();
				GuardianRock.ink(t, 0.018D);
			}
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			if (warns) warning(t, e, x, y, z, e.actTime(partial));
			if (e.trail() == ElementalRules.BURST) bursting(t, e, dx, dy, dz, age);
			if (e.trail() == ElementalRules.CAST && e.rules == ElementalRules.WATER) wave(t, e, p, dx, dy, dz, age);
			if (whips) whips(t, e, body, x, y, z, partial);
			if (flames) flames(t, e, body, x, y, z, partial);
			if (flames && (e.act() == ElementalRules.CAST || e.trail() == ElementalRules.CAST)) comets(t, e, x, y, z, partial);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** On the ground, as far as it will reach, filling up until it lands. */
	private static void warning(Tessellator t, EntityElemental e, double x, double y, double z, double tick){
		double k = tick / ElementalRules.lands(ElementalRules.BURST), far = ElementalRules.BURST_RADIUS;
		if (k >= 1) return;
		float[] c = tint(e.rules);
		double seen = smooth(clamp(k * 5)), h = y + 0.07D;
		GuardianDraw.additive();
		GuardianDraw.ring(t, x, h, z, far - 0.14D, far, GuardianDraw.DANGER, 0.3D, 0.9D * seen, 0.9D * seen);
		GuardianDraw.ring(t, x, h, z, far - 1.2D, far, c, 0, 0, 0.4D * seen);
		double full = far * easeIn(k);
		GuardianDraw.ring(t, x, h + 0.01D, z, 0, full, c, 0.1D, 0.06D, 0.34D * seen);
		if (e.rules != ElementalRules.WATER) return;
		// the pull: arms of water that wind into the middle
		WaterMesh m = new WaterMesh();
		for (int i = 0; i < 5; i++){
			double[][] c3 = new double[9][];
			double[] r = new double[9];
			for (int q = 0; q < 9; q++){
				double s = q / 8.0D, a = i * Math.PI * 0.4D + s * 2.2D + tick * 0.24D, d = lerp(ElementalRules.PULL_RADIUS - 1, 1.2D, s);
				c3[q] = new double[]{x + Math.cos(a) * d, y + 0.12D + 0.5D * s * s, z + Math.sin(a) * d};
				r[q] = 0.26D * seen * Math.sin(Math.PI * (0.06D + 0.9D * s));
			}
			m.tube(null, c3, r, 6, 0.7D, i % 2 == 0 ? WaterMesh.WATER : WaterMesh.FOAM, i);
		}
		m.draw(t, WaterMesh.SEA, 0.85D, 0.03D, GuardianDraw.now() % 1000.0D, 0);
	}

	private static void bursting(Tessellator t, EntityElemental e, double x, double y, double z, double age){
		float[] c = tint(e.rules);
		double k = clamp(age / 14), far = ElementalRules.BURST_RADIUS;
		if (e.rules == ElementalRules.EARTH){
			if (k >= 1) return;
			double r = ElementalRules.ring(age);
			GuardianDraw.additive();
			GuardianDraw.ring(t, x, y + 0.08D, z, Math.max(0, r - 1.6D), r, c, 0.3D, 0, 0.9D * (1 - k));
			GuardianDraw.wall(t, x, y, z, r, r + 0.4D, 0.9D, c, 0.4D, 0.7D * (1 - k), FireInk.frame());
			return;
		}
		if (k < 1){
			double r = far * easeOut(k);
			GuardianDraw.additive();
			GuardianDraw.ring(t, x, y + 0.08D, z, r * 0.55D, r, c, 0.2D, 0, 0.9D * (1 - k));
			if (e.rules == ElementalRules.MANA){
				// a shell of raw mana that opens and is gone
				for (int i = 0; i < 3; i++) GuardianDraw.wall(t, x, y, z, r * (1 - 0.22D * i), r * (0.8D - 0.2D * i), 3.4D * (1 - 0.6D * k), c, 0.35D * i, 0.6D * (1 - k), FireInk.frame() + i);
				t.startDrawingQuads();
				for (int i = 0; i < 12; i++){
					double a = Math.PI * i / 6, u = 0.5D + 1.1D * hash(e.getEntityId(), i, 5);
					double[] from = {x, y + 1.6D, z}, to = {x + Math.cos(a) * r, y + 1.6D + u, z + Math.sin(a) * r};
					GuardianDraw.beam(t, from, to, 0.05D, 0.34D * (1 - k), c, 0.7D, 1 - k);
				}
				t.draw();
			}
		}
		GuardianDraw.normal();
		if (e.rules == ElementalRules.FIRE && age < 18){
			FireInk ink = new FireInk(true, 1);
			for (int i = 0; i < 34; i++){
				double a = i * 2.4D, d = far * Math.sqrt((i + 0.5D) / 34), up = Math.sin(Math.PI * clamp((age - d * 0.7D) / 13));
				if (up > 0) ink.lick(x + Math.cos(a) * d, y, z + Math.sin(a) * d, 0.95D * up, (4.8D - d * 0.42D) * up, i);
			}
			ink.draw(t, FireInk.HOT, 0.95D);
		}
		if (e.rules == ElementalRules.WATER && age < 18){
			WaterMesh m = new WaterMesh();
			for (int i = 0; i < 9; i++){
				double a = Math.PI * 2 * i / 9 + 0.2D, d = 2.2D + 1.1D * (i % 2) + 1.4D * easeOut(k), up = Math.sin(Math.PI * clamp((age - i % 3) / 15));
				if (up <= 0.02D) continue;
				double tall = (3.6D - 0.9D * (i % 2)) * up;
				double[][] q = new double[5][];
				for (int j = 0; j < 5; j++) q[j] = new double[]{x + Math.cos(a) * (d + 0.16D * j * j * up), y - 0.1D + tall * j / 4, z + Math.sin(a) * (d + 0.16D * j * j * up)};
				m.tube(null, q, new double[]{0.75D * up, 0.55D * up, 0.45D * up, 0.38D * up, 0}, 7, 1, WaterMesh.WATER, i);
				m.drop(q[4][0], q[4][1] + 0.1D, q[4][2], new double[]{0, 1, 0}, 0.26D * up, 0, WaterMesh.FOAM);
			}
			m.draw(t, WaterMesh.SEA, 0.92D, 0.04D, GuardianDraw.now() % 1000.0D, 0);
		}
	}

	/** Out of the ground one after another, and back into it. */
	private static void spikes(Tessellator t, EntityElemental e, double[] p, double x, double y, double z, double age){
		for (int i = 1; i <= ElementalRules.LANE_TICKS * 2; i++){
			double along = i * 0.5D, since = age - along / ElementalRules.LANE_SPEED;
			if (since <= 0) continue;
			double up = overshoot(clamp(since / 4)) * (1 - smooth(clamp((since - 14) / 10)));
			if (up <= 0.02D) continue;
			long seed = e.getEntityId();
			double aside = (hash(seed, i, 1) - 0.5D) * 2 * ElementalRules.LANE_HALF, ox = p[3] * along - p[4] * aside, oz = p[4] * along + p[3] * aside;
			double gx = p[0] + ox, gz = p[2] + oz, g = EarthShow.ground(e.worldObj, gx, p[1] + 1, gz, 2, 6);
			double[] m = turned(turned(turned(at(x + ox, y + g - p[1] - 0.15D, z + oz), 0, p[4] * 22), 2, -p[3] * 22), 1, 90 * hash(seed, i, 2));
			GuardianRock.spike(t, m, 0.26D + 0.2D * hash(seed, i, 3), (1.1D + 1.3D * hash(seed, i, 4)) * up, 0.1D, GuardianRock.ground(e.worldObj, gx, g, gz), true);
		}
	}

	/** A circle of teeth that rises where the ring of the slam has passed. */
	private static void teeth(Tessellator t, EntityElemental e, double[] p, double x, double y, double z, double age){
		for (int i = 0; i < 30; i++){
			double a = i * 2.4D, d = 1.6D + (ElementalRules.BURST_RADIUS - 1.6D) * Math.sqrt(i / 30.0D), since = age - d / ElementalRules.BURST_RADIUS * ElementalRules.RING_TICKS;
			double up = since <= 0 ? 0 : overshoot(clamp(since / 3)) * (1 - smooth(clamp((since - 10) / 9)));
			if (up <= 0.02D) continue;
			double ox = Math.cos(a) * d, oz = Math.sin(a) * d, g = EarthShow.ground(e.worldObj, p[0] + ox, p[1] + 1, p[2] + oz, 2, 4);
			double[] m = turned(turned(turned(at(x + ox, y + g - p[1] - 0.1D, z + oz), 0, Math.sin(a) * 30), 2, -Math.cos(a) * 30), 1, 90 * hash(7, i, 2));
			GuardianRock.spike(t, m, 0.24D, (0.6D + 0.7D * hash(7, i, 4)) * up, 0.05D, GuardianRock.ground(e.worldObj, p[0] + ox, g, p[2] + oz), true);
		}
	}

	/** A crest that runs along the ground, curls over and leaves lower ones behind. */
	private static void wave(Tessellator t, EntityElemental e, double[] p, double x, double y, double z, double age){
		double last = ElementalRules.LANE_TICKS, end = 1 - smooth(clamp((age - last + 2) / 6)), start = smooth(clamp(age / 3));
		if (end <= 0.02D) return;
		WaterMesh m = new WaterMesh();
		for (int row = 0; row < 4; row++){
			double along = Math.min(age, last + 2) * ElementalRules.LANE_SPEED - row * 0.85D;
			if (along < 0.3D) continue;
			double tall = (2.1D - row * 0.5D) * start * end, g = EarthShow.ground(e.worldObj, p[0] + p[3] * along, p[1] + 1, p[2] + p[4] * along, 2, 6) - p[1];
			for (int s = 0; s < 3; s++){
				// from the foot to the curl
				double lean = new double[]{-0.5D, 0, 0.62D}[s], h = new double[]{0.25D, 0.62D, 0.95D}[s], thick = new double[]{0.62D, 0.5D, 0.3D}[s] * (tall / 2.1D);
				double[][] c = new double[7][];
				double[] r = new double[7];
				for (int q = 0; q < 7; q++){
					double side = (q / 3.0D - 1) * (ElementalRules.LANE_HALF + 0.5D), bow = 1 - 0.55D * (q / 3.0D - 1) * (q / 3.0D - 1), f = along + lean * tall * 0.6D - 0.5D * (1 - bow);
					c[q] = new double[]{x + p[3] * f - p[4] * side, y + g + tall * h * bow, z + p[4] * f + p[3] * side};
					r[q] = q == 0 || q == 6 ? 0 : thick * bow;
				}
				m.tube(null, c, r, 7, 1, s == 2 ? WaterMesh.FOAM : WaterMesh.WATER, row + s);
			}
		}
		GuardianDraw.normal();
		m.draw(t, WaterMesh.SEA, 0.92D, 0.04D, GuardianDraw.now() % 1000.0D, 0);
	}

	/** A point of a bone, from the camera. Null before it was ever drawn. */
	private static double[] placed(EntityElemental e, ElementalModel body, String bone, double[] at, double x, double y, double z, float partial){
		double[] p = body.point(bone, at[0], at[1], at[2]);
		if (p == null) return null;
		double yaw = Math.toRadians(e.prevRenderYawOffset + net.minecraft.util.MathHelper.wrapAngleTo180_float(e.renderYawOffset - e.prevRenderYawOffset) * partial), k = RenderElemental.size(e) / 16;
		return new double[]{x + (p[0] * Math.cos(yaw) - p[2] * Math.sin(yaw)) * k, y + p[1] * k, z + (p[0] * Math.sin(yaw) + p[2] * Math.cos(yaw)) * k};
	}

	/** Raw mana from one hand and the other to whom it is robbing, one lash after another. */
	private static void whips(Tessellator t, EntityElemental e, ElementalModel body, double x, double y, double z, float partial){
		Entity target = e.worldObj.getEntityByID(((EntityManaElemental)e).robbed());
		if (target == null) return;
		double tick = e.actTime(partial);
		double[] to = {x + lerp(target.lastTickPosX, target.posX, partial) - lerp(e.lastTickPosX, e.posX, partial),
				y + target.boundingBox.minY - e.boundingBox.minY + target.height * 0.55D, z + lerp(target.lastTickPosZ, target.posZ, partial) - lerp(e.lastTickPosZ, e.posZ, partial)};
		GuardianDraw.additive();
		for (int i = 0; i < 3; i++){
			double age = tick - (i == 2 ? ElementalRules.lands(ElementalRules.CAST) : EntityManaElemental.LASHES[i]) + 1;
			if (age < 0 || age > 8) continue;
			int side = i == 1 ? 1 : -1;
			double[] from = placed(e, body, side > 0 ? "foreL" : "foreR", new double[]{21 * side, 10, 1}, x, y, z, partial);
			if (from == null) return;
			double seen = 1 - smooth(clamp((age - 2) / 6)), reach = easeOut(clamp(age / 1.6D)), big = e.isLesser() ? 0.4D : 1;
			double[] way = unit(new double[]{to[0] - from[0], to[1] - from[1], to[2] - from[2]}), aside = unit(cross(way, new double[]{0, 1, 0})), up = cross(aside, way);
			// two strands that wind around each other, and a wide glow behind them
			t.startDrawingQuads();
			for (int strand = 0; strand < 3; strand++){
				double[] before = null;
				for (int q = 0; q <= 20; q++){
					double s = q / 20.0D * reach, out = Math.sin(Math.PI * s), turn = s * 13 + strand * Math.PI - tick * 0.9D, w = strand == 2 ? 0 : 0.3D * out * big, bow = 0.9D * side * out * (1 - 0.5D * age / 8);
					double[] now = new double[3];
					for (int k = 0; k < 3; k++) now[k] = lerp(from[k], to[k], s) + aside[k] * (bow + Math.cos(turn) * w) + up[k] * (0.5D * out + Math.sin(turn) * w);
					if (before != null){
						double half = (strand == 2 ? 0.30D : 0.075D) * big;
						GuardianDraw.colour(t, VIOLET, strand == 2 ? 0 : 0.6D, (strand == 2 ? 0.28D : 1) * seen);
						GuardianDraw.line(t, before, now, half, half);
					}
					before = now;
				}
			}
			t.draw();
		}
		GuardianDraw.normal();
	}

	/** Its bolts burn like it does, with a tail behind them. */
	private static void comets(Tessellator t, EntityElemental e, double x, double y, double z, float partial){
		FireInk ink = new FireInk(true, 1);
		boolean any = false;
		for (Object o : e.worldObj.loadedEntityList){
			if (!(o instanceof EntitySpellProjectile)) continue;
			EntitySpellProjectile b = (EntitySpellProjectile)o;
			if (((Entity)b).isDead || b.thrownBy() != e) continue;
			double[] back = {b.lastTickPosX - b.posX, b.lastTickPosY - b.posY, b.lastTickPosZ - b.posZ};
			if (back[0] * back[0] + back[1] * back[1] + back[2] * back[2] < 1.0E-4D) continue;
			back = unit(back);
			double px = x + lerp(b.lastTickPosX, b.posX, partial) - lerp(e.lastTickPosX, e.posX, partial), py = y + lerp(b.lastTickPosY, b.posY, partial) - lerp(e.lastTickPosY, e.posY, partial) + e.yOffset, pz = z + lerp(b.lastTickPosZ, b.posZ, partial) - lerp(e.lastTickPosZ, e.posZ, partial);
			double[] side = unit(cross(back, new double[]{px, py, pz}));
			double front = 0.3D;
			ink.flame(px - back[0] * front, py - back[1] * front, pz - back[2] * front, side, back, 0.42D, 2.2D, 0.1D * Math.sin(e.ticksExisted + partial + b.getEntityId()));
			any = true;
		}
		GuardianDraw.normal();
		if (any) ink.draw(t, FireInk.HOT, 0.95D);
	}

	/** The mane, the shoulders and, while it does something, the fists. */
	private static void flames(Tessellator t, EntityElemental e, ElementalModel body, double x, double y, double z, float partial){
		double yaw = Math.toRadians(e.prevRenderYawOffset + net.minecraft.util.MathHelper.wrapAngleTo180_float(e.renderYawOffset - e.prevRenderYawOffset) * partial);
		double s = RenderElemental.size(e), life = e.deathTime > 0 ? 1 - clamp((e.deathTime + partial) / 12) : 1, hot = e.act() == 0 ? 1 : 1.35D;
		if (life <= 0) return;
		Object[][] from = {{"head", 0.0D, 55.0D, 4.0D, 5.0D, 17.0D}, {"head", 3.0D, 55.0D, 1.0D, 4.0D, 13.0D}, {"head", -3.0D, 55.0D, 1.0D, 4.0D, 13.0D}, {"chest", 0.0D, 47.0D, -7.0D, 5.5D, 17.0D},
				{"armL", 19.0D, 49.0D, 0.0D, 4.5D, 13.0D}, {"armR", -19.0D, 49.0D, 0.0D, 4.5D, 13.0D}, {"armL", 23.0D, 48.0D, -3.0D, 3.5D, 10.0D}, {"armR", -23.0D, 48.0D, -3.0D, 3.5D, 10.0D},
				{"foreL", 20.0D, 12.0D, 0.0D, 5.0D, 13.0D}, {"foreR", -20.0D, 12.0D, 0.0D, 5.0D, 13.0D}};
		FireInk ink = new FireInk(true, 1);
		for (int i = 0; i < (e.act() == 0 ? 8 : from.length); i++){
			Object[] f = from[i];
			double[] p = body.point((String)f[0], (Double)f[1], (Double)f[2], (Double)f[3]);
			if (p == null) return;
			double k = s / 16, px = (p[0] * Math.cos(yaw) - p[2] * Math.sin(yaw)) * k, pz = (p[0] * Math.sin(yaw) + p[2] * Math.cos(yaw)) * k;
			ink.lick(x + px, y + p[1] * k, z + pz, (Double)f[4] * k * life * hot, (Double)f[5] * k * life * hot, e.getEntityId() * 31 + i);
		}
		GuardianDraw.normal();
		ink.draw(t, FireInk.HOT, 0.95D);
	}
}
