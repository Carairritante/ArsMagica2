package am2.client.guardian;

import am2.AMCore;
import am2.armor.water.TideOrbs;
import am2.armor.water.TideRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Water Orbs as they are worn: wide trousers of deep water, golden knees, a twisted rope of water for a belt with
 * the Guardian's drop on it, a coat of streams that opens at the front and flies when one runs, and the drops themselves
 * around the hips. Poured anew for every frame like the Guardian (WaterMesh). In pixels of the model; up is up.
 */
public final class ModelTideOrbs extends ModelBiped{
	public static final ModelTideOrbs INSTANCE = new ModelTideOrbs();
	private static final int CLOTH = 4;
	/** Deep, middle, light, rim, ink. */
	private static final float[][] NIGHT = {{0.02F, 0.06F, 0.20F}, {0.04F, 0.14F, 0.38F}, {0.09F, 0.29F, 0.62F}, {0.38F, 0.74F, 0.98F}, {0.00F, 0.02F, 0.09F}};
	private static final double INK = 0.30D;

	/** How it moves for one wearer: things that hang come late. */
	private static final class Look {
		double run, lift, turn, yaw, orbs = TideRules.ORBS, at = GuardianDraw.now();
	}

	private final Map<Entity, Look> looks = new WeakHashMap<Entity, Look>();

	private ModelTideOrbs(){
		super(0);
	}

	@Override
	public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale){
		// the shine of an enchantment and the red of a wound draw the same thing again over itself
		if (GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL) return;
		// Body of Water hides its wearer, and this would give them away
		if (entity != null && entity.isInvisible()) return;
		isSneak = entity != null && entity.isSneaking();
		setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
		ItemStack worn = entity instanceof EntityLivingBase ? TideOrbs.worn((EntityLivingBase)entity) : null;
		boolean ready = worn == null || TideOrbs.ready(worn, entity.worldObj);
		Look look = entity == null ? new Look() : look(entity, amount, worn == null ? 0 : TideOrbs.orbs(worn));
		draw(look, scale, ready, entity == null ? 0 : entity.hurtResistantTime > 14 ? 0.25D : 0, true);
	}

	/** On an item: nobody is in it. */
	void item(float scale){
		isSneak = isRiding = false;
		setRotationAngles(0, 0, 0, 0, 0, scale, null);
		bipedRightLeg.rotateAngleX = bipedLeftLeg.rotateAngleX = 0;
		bipedRightLeg.rotateAngleZ = 0.07F;
		bipedLeftLeg.rotateAngleZ = -0.07F;
		draw(new Look(), scale, true, 0, false);
	}

	private Look look(Entity e, double amount, int orbs){
		Look look = looks.get(e);
		if (look == null) looks.put(e, look = new Look());
		double now = GuardianDraw.now(), passed = Math.max(0, Math.min(0.2D, now - look.at)), k = 1 - Math.exp(-passed * 9);
		look.at = now;
		double body = e instanceof EntityLivingBase ? ((EntityLivingBase)e).renderYawOffset : e.rotationYaw, spun = passed <= 0 ? 0 : net.minecraft.util.MathHelper.wrapAngleTo180_double(body - look.yaw) / passed / 360;
		look.yaw = body;
		look.run += (Math.min(1.25D, Math.max(amount, Math.hypot(e.posX - e.prevPosX, e.posZ - e.prevPosZ) * 2.2D)) - look.run) * k;
		look.lift += (Math.max(-0.35D, Math.min(1, -(e.posY - e.prevPosY) * 1.6D)) - look.lift) * k;
		look.turn += (Math.max(-1, Math.min(1, spun)) - look.turn) * k * 0.6D;
		// one that comes back grows; one that is spent is gone at once
		look.orbs = orbs < look.orbs ? orbs : Math.min(orbs, look.orbs + passed * 3);
		return look;
	}

	// ---------------------------------------------------------------- what it is made of

	private static double[] leg(ModelRenderer leg){
		double[] m = GuardianShapes.at(leg.rotationPointX, leg.rotationPointY, leg.rotationPointZ);
		m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 2, Math.toDegrees(leg.rotateAngleZ)), 1, Math.toDegrees(leg.rotateAngleY)), 0, Math.toDegrees(leg.rotateAngleX));
		// from here up is up and +z is ahead
		return GuardianShapes.turned(m, 0, 180);
	}

	private void draw(Look look, float scale, boolean ready, double flash, boolean orbit){
		double time = GuardianDraw.now() % 1000.0D;
		boolean low = AMCore.config.LowGFX() || AMCore.config.NoGFX();
		double[][] legs = {leg(bipedRightLeg), leg(bipedLeftLeg)};
		double[] hip = GuardianShapes.turned(GuardianShapes.at(0, (bipedRightLeg.rotationPointY + bipedLeftLeg.rotationPointY) / 2, (bipedRightLeg.rotationPointZ + bipedLeftLeg.rotationPointZ) / 2), 0, 180);
		// how far each leg is ahead
		double[] ahead = {-bipedRightLeg.rotateAngleX, -bipedLeftLeg.rotateAngleX};
		double[][] view = WaterMesh.of();
		WaterMesh cloth = new WaterMesh(), water = new WaterMesh();
		cloth.look = water.look = view;
		for (int s = 0; s < 2; s++) trousers(cloth, water, legs[s], s == 0 ? -1 : 1, time);
		double[] gem = belt(cloth, water, hip, time);
		coat(water, hip, look, ahead, time, low);
		double[][] at = orbit ? orbs(cloth, water, hip, look, time, low) : new double[0][];

		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			GL11.glScalef(scale, scale, scale);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			cloth.draw(t, NIGHT, 1, INK, time, flash);
			// water shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			water.draw(t, WaterMesh.SEA, 0.86D, INK * 0.8D, time, flash);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GuardianDraw.additive();
			Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			// the drop on its belt goes dark while Body of Water rests
			if (ready){
				double beat = 0.85D + 0.15D * Math.sin(time * 4);
				star(t, view, gem, 4.6D * beat, WaterBody.BLUE, 0.35D, 0.85D, time * 0.6D);
				star(t, view, gem, 1.9D * beat, WaterBody.PALE, 0.8D, 1.0D, -time);
			}
			for (double[] p : at) star(t, view, p, 2.7D, WaterBody.BLUE, 0.3D, 0.55D, time);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			GL11.glPopMatrix();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void star(Tessellator t, double[][] view, double[] p, double size, float[] tint, double white, double alpha, double turn){
		GuardianDraw.colour(t, tint, white, alpha);
		GuardianDraw.sprite(t, view, p[0], p[1], p[2], size, turn);
	}

	/** A place around a square with round corners, as a leg has. */
	private static double[] square(double a, double half){
		double c = Math.cos(a), s = Math.sin(a), r = half / Math.pow(Math.pow(Math.abs(c), 5) + Math.pow(Math.abs(s), 5), 0.2D);
		return new double[]{s * r, c * r};
	}

	/** One leg of the trousers, with its golden knee, its shin and its fins. side: -1 the right one. */
	private static void trousers(WaterMesh cloth, WaterMesh water, double[] m, int side, double time){
		double[] high = {-11.4D, -10.6D, -9.0D, -7.4D, -6.4D, -5.2D, -3.2D, -1.0D, 0.6D}, wide = {2.35D, 2.55D, 2.42D, 2.55D, 2.85D, 3.05D, 2.80D, 2.50D, 2.35D};
		int sides = 16;
		double[][][] rings = new double[high.length][sides][];
		for (int i = 0; i < high.length; i++) for (int j = 0; j < sides; j++){
			double a = Math.PI * 2 * j / sides, fold = i >= 4 && i <= 7 ? 0.10D * Math.sin(a * 8) : 0;
			double[] q = square(a, wide[i] + fold);
			// no wider on the inside, where the other leg is
			rings[i][j] = GuardianShapes.apply(m, q[0] * side < 0 ? Math.max(-2.2D, Math.min(2.2D, q[0])) : q[0], high[i], q[1]);
		}
		cloth.loft(rings, CLOTH, 0);
		band(cloth, m, side, -7.0D, 2.72D, 0.30D, WaterMesh.GOLD, 0, time);
		band(cloth, m, side, -10.9D, 2.60D, 0.34D, WaterMesh.GOLD, 0, time);
		// a cuff that never stands still
		band(water, m, side, -11.5D, 2.75D, 0.52D, WaterMesh.FOAM, 0.28D, time * side);
		// the knee, and the blade down its shin
		cloth.tube(m, new double[][]{{0, -4.0D, 2.75D}, {0, -5.0D, 3.35D}, {0, -6.1D, 3.55D}, {0, -7.3D, 3.05D}, {0, -8.6D, 2.75D}}, new double[]{0, 1.25D, 1.65D, 0.85D, 0}, 6, 0.42D, WaterMesh.GOLD, 0);
		water.tube(m, new double[][]{{0, -5.0D, 3.75D}, {0, -5.8D, 4.05D}, {0, -6.7D, 3.75D}}, new double[]{0, 0.62D, 0}, 6, 0.7D, WaterMesh.WATER, 0);
		cloth.tube(m, new double[][]{{0, -7.4D, 2.75D}, {0, -8.6D, 3.05D}, {0, -10.0D, 2.95D}, {0, -11.2D, 2.6D}}, new double[]{0, 0.75D, 0.62D, 0}, 6, 0.45D, WaterMesh.GOLD, 0);
		for (int i = 0; i < 3; i++){
			double up = -7.6D - 1.15D * i, len = 3.6D - 0.75D * i, wave = 0.25D * Math.sin(time * 3 + i + side);
			water.tube(m, new double[][]{{side * 2.3D, up, 0.6D}, {side * (2.9D + 0.18D * len), up + 0.30D * len, -0.5D}, {side * (3.0D + 0.30D * len), up + 0.72D * len + wave, -1.1D - 0.42D * len}, {side * (2.8D + 0.30D * len), up + 1.15D * len + wave, -1.6D - 0.75D * len}}, new double[]{0.55D, 0.72D, 0.48D, 0}, 6, 0.40D, i == 0 ? WaterMesh.FOAM : WaterMesh.WATER, i);
		}
	}

	private static void band(WaterMesh mesh, double[] m, int side, double high, double half, double thick, int material, double wave, double time){
		int n = 16;
		double[][] c = new double[n + 1][];
		double[] r = new double[n + 1];
		for (int i = 0; i <= n; i++){
			double a = Math.PI * 2 * i / n;
			double[] q = square(a, half);
			c[i] = new double[]{q[0] * side < 0 ? Math.max(-2.3D, Math.min(2.3D, q[0])) : q[0], high + wave * Math.sin(a * 4 + time * 6), q[1]};
			r[i] = thick * (1 + wave * Math.sin(a * 5 - time * 5));
		}
		mesh.tube(m, c, r, 5, 1, material, 0);
	}

	/** Two ropes of water wound around each other, the golden crest before them. Says where its drop is. */
	private static double[] belt(WaterMesh cloth, WaterMesh water, double[] hip, double time){
		int n = 40;
		for (int k = 0; k < 2; k++){
			double[][] c = new double[n + 1][];
			double[] r = new double[n + 1];
			for (int i = 0; i <= n; i++){
				double a = Math.PI * 2 * i / n, w = a * 9 + k * Math.PI + time * 1.2D, out = 0.42D * Math.cos(w);
				c[i] = new double[]{Math.sin(a) * (5.0D + out), 0.9D + 0.52D * Math.sin(w), Math.cos(a) * (3.15D + out)};
				r[i] = 0.72D;
			}
			water.tube(hip, c, r, 6, 1, k == 0 ? WaterMesh.WATER : WaterMesh.FOAM, k);
		}
		for (int s = -1; s <= 1; s += 2){
			// two horns of gold that rise from the crest like a wave that breaks
			cloth.tube(hip, new double[][]{{0, -0.9D, 3.9D}, {s * 1.4D, -0.5D, 4.1D}, {s * 2.6D, 0.7D, 3.9D}, {s * 2.9D, 2.1D, 3.7D}, {s * 2.2D, 3.0D, 3.7D}}, new double[]{0.55D, 0.62D, 0.52D, 0.36D, 0}, 6, 0.6D, WaterMesh.GOLD, 0);
			// and one on each hip, for the coat to hang from
			cloth.tube(hip, new double[][]{{s * 5.1D, 2.3D, 0}, {s * 5.75D, 0.9D, 0}, {s * 5.4D, -1.4D, 0}}, new double[]{0, 1.0D, 0}, 4, 0.55D, WaterMesh.GOLD, 0);
		}
		cloth.tube(hip, new double[][]{{0, -2.6D, 3.75D}, {0, -1.2D, 4.1D}, {0, 0.6D, 4.15D}, {0, 1.5D, 3.9D}}, new double[]{0, 0.6D, 1.05D, 0.5D}, 6, 0.5D, WaterMesh.GOLD, 0);
		water.tube(hip, new double[][]{{0, -0.55D, 4.5D}, {0, 0.05D, 4.7D}, {0, 0.75D, 4.7D}, {0, 1.35D, 4.5D}, {0, 2.2D, 4.3D}}, new double[]{0, 0.78D, 0.72D, 0.36D, 0}, 8, 0.75D, WaterMesh.WATER, 0);
		return GuardianShapes.apply(hip, 0, 0.45D, 5.2D);
	}

	/** Streams that hang from the belt all around but at the front, longer the further back. */
	private static void coat(WaterMesh water, double[] hip, Look look, double[] ahead, double time, boolean low){
		int count = 11;
		for (int i = 0; i < count; i++){
			// around from the front by its left
			double a = Math.toRadians(38 + 284.0D * i / (count - 1)), back = 0.5D - 0.5D * Math.cos(a), sin = Math.sin(a), cos = Math.cos(a);
			double len = 5.2D + 5.6D * Math.pow(back, 0.8D) + 0.8D * GuardianShapes.hash(9, i, 1), leg = ahead[sin > 0 ? 1 : 0] * Math.min(1, Math.abs(sin) * 1.6D);
			int n = low ? 5 : 7;
			double[][] c = new double[n][];
			double[] r = new double[n];
			for (int j = 0; j < n; j++){
				double k = j / (n - 1.0D), wave = (0.35D + 0.9D * look.run) * k * Math.sin(time * (3 + 5 * look.run) - k * 4 + i * 1.1D);
				double fly = Math.max(0, look.run) * 0.75D + 0.55D * Math.max(0, look.lift), out = 0.55D + (0.22D + 0.45D * Math.max(0, look.lift)) * len * k;
				double x = sin * (4.7D + out) + cos * (wave + 2.6D * look.turn * k * k), z = cos * (2.9D + out) - sin * (wave + 2.6D * look.turn * k * k);
				// the wind of running takes the back, a knee that rises takes the front
				z -= fly * len * k * k * (0.35D + 0.55D * back);
				z += Math.sin(leg) * len * k * (cos > 0 ? Math.max(0, leg) > 0 ? 0.9D : 0.35D : leg < 0 ? 0.9D : 0.1D);
				c[j] = new double[]{x, 0.3D - len * k * (1 - 0.42D * Math.min(1, fly * back + 0.5D * Math.max(0, look.lift))), z};
				r[j] = j == n - 1 ? 0 : 1.75D * (0.75D + 0.45D * Math.sin(Math.PI * Math.min(1, k * 1.15D)));
			}
			petal(water, hip, c, r, a, i % 3 == 1 ? WaterMesh.FOAM : WaterMesh.WATER, i);
		}
	}

	/** A stream as flat as cloth: wide along the hips, thin outwards. */
	private static void petal(WaterMesh mesh, double[] m, double[][] c, double[] r, double a, int material, double phase){
		int sides = 8;
		double[][][] rings = new double[c.length][sides][];
		double tx = Math.cos(a), tz = -Math.sin(a), ox = Math.sin(a), oz = Math.cos(a);
		for (int i = 0; i < c.length; i++) for (int j = 0; j < sides; j++){
			double b = Math.PI * 2 * j / sides, w = Math.cos(b) * r[i], h = Math.sin(b) * r[i] * 0.24D;
			rings[i][j] = GuardianShapes.apply(m, c[i][0] + tx * w + ox * h, c[i][1], c[i][2] + tz * w + oz * h);
		}
		mesh.loft(rings, material, phase);
	}

	/** The drops that are left, each with its tail along the way it goes. Says where they are. */
	private static double[][] orbs(WaterMesh cloth, WaterMesh water, double[] hip, Look look, double time, boolean low){
		int n = (int)Math.ceil(look.orbs);
		double[][] out = new double[n][];
		double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.moved(hip, 0, 0.6D, 0), 2, 7 * Math.sin(time * 0.7D)), 0, 6 * Math.sin(time * 0.9D));
		for (int i = 0; i < n; i++){
			double part = GuardianShapes.overshoot(Math.min(1, look.orbs - i)), a = time * 1.35D + i * Math.PI * 2 / TideRules.ORBS, far = 12.0D, y = 1.0D * Math.sin(time * 2 + i * 1.3D);
			out[i] = GuardianShapes.apply(m, Math.sin(a) * far, y, Math.cos(a) * far);
			int q = low ? 5 : 8;
			double[][] c = new double[q][];
			double[] r = new double[q];
			// round ahead, and a tail that thins out behind it
			double[] shape = {0, 0.95D, 1.30D, 1.15D};
			for (int j = 0; j < q; j++){
				double b = a + 0.14D - (j < 4 ? 0.09D * j : 0.27D + 0.46D * (j - 3) / (q - 4.0D));
				c[j] = new double[]{Math.sin(b) * far, y + (j < 4 ? 0 : 0.35D * Math.sin(j * 1.7D - time * 7)), Math.cos(b) * far};
				r[j] = part * (j < 4 ? shape[j] : 0.62D * (1 - (j - 3) / (q - 4.0D)));
			}
			water.tube(m, c, r, 8, 1, WaterMesh.WATER, i);
			double[][] ring = new double[13][];
			double[] w = new double[13];
			for (int j = 0; j <= 12; j++){
				double b = Math.PI * 2 * j / 12, s = 1.75D * part;
				ring[j] = new double[]{Math.sin(a) * (far + Math.cos(b) * s), y + Math.sin(b) * s, Math.cos(a) * (far + Math.cos(b) * s)};
				w[j] = 0.20D * part;
			}
			cloth.tube(m, ring, w, 4, 1, WaterMesh.GOLD, 0);
		}
		return out;
	}
}
