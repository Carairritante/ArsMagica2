package am2.client.guardian;

import am2.armor.archmage.ArchmageRules;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** The powers of the Archmage's armour, as pictures that know their own age. EarthEffects draws them. */
final class ArchmageScenes {
	private static final ResourceLocation RING = new ResourceLocation("arsmagica2", "textures/guardian/arcane_ring.png"), STAR = new ResourceLocation("arsmagica2", "textures/guardian/arcane_seal.png");
	private static final double[] X = {1, 0, 0}, Y = {0, 1, 0}, Z = {0, 0, 1};
	/** Starlight turns white where it lies on something: this one stays gold. */
	private static final float[] GOLD = {1.00F, 0.70F, 0.24F};
	private static final int FIRE = 0, EARTH = 1, TIDE = 2, END = 3;

	private ArchmageScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	/** Seals are drawn in the turn of the Guardians' own: their texture has to be back in place after. */
	private static void done(){
		ArcaneScenes.bind(GuardianDraw.SEAL);
	}

	private static Entity entity(int id){
		World world = Minecraft.getMinecraft().theWorld;
		return world == null ? null : world.getEntityByID(id);
	}

	/** Whether this is who is looking, through his own eyes: nothing may stand in front of them. */
	private static boolean eyes(Entity e){
		Minecraft mc = Minecraft.getMinecraft();
		return e == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0;
	}

	private static double lerp(double a, double b, double t){
		return GuardianShapes.lerp(a, b, t);
	}

	/** What stays with whoever wears the armour. */
	private abstract static class Worn extends EarthScenes.Scene {
		final int who;

		Worn(int who, double x, double y, double z){
			this.who = who;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = ArchmageBody.STARLIGHT;
		}

		/** Where his feet are in this frame, for the eye at 0. */
		double[] feet(double[] cam){
			Entity e = entity(who);
			if (e != null){
				double k = GuardianDraw.partial, down = e.posY - e.boundingBox.minY;
				x = lerp(e.lastTickPosX, e.posX, k);
				y = lerp(e.lastTickPosY, e.posY, k) - down;
				z = lerp(e.lastTickPosZ, e.posZ, k);
			}
			return new double[]{x - cam[0], y - cam[1], z - cam[2]};
		}

		/** Where a stone floats behind his shoulders, from his feet. */
		double[] stone(int which){
			Entity e = entity(who);
			double yaw = e instanceof EntityLivingBase ? Math.toRadians(((EntityLivingBase)e).renderYawOffset) : 0, a = Math.toRadians(ArchmageBody.FAN[which]);
			double aside = Math.cos(a) * 13.5D / 17, high = (21.5D + Math.sin(a) * 12.8D) / 17, back = 9.5D / 17;
			return new double[]{Math.cos(yaw) * aside + Math.sin(yaw) * back, high, Math.sin(yaw) * aside - Math.cos(yaw) * back};
		}
	}

	// ---------------------------------------------------------------- the last piece is put on

	/** A circle opens under him, four lights climb around him and each becomes the stone it is. */
	static final class Dress extends Worn {
		private static final double SET = 0.75D;

		Dress(int who, double x, double y, double z){
			super(who, x, y, z);
			life = 1.6D;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double[] p = feet(cam);
			double k = GuardianShapes.overshoot(age() / 0.4D), left = 1 - GuardianShapes.smooth((age() - 0.9D) / 0.6D);
			ArcaneScenes.bind(STAR);
			ArcaneScenes.seal(t, p[0], p[1] + 0.05D, p[2], X, Z, 2.1D * k, age() * 1.6D, GOLD, 0, 0.9D * left);
			ArcaneScenes.bind(RING);
			double up = 2.1D * GuardianShapes.smooth(age() / SET);
			ArcaneScenes.seal(t, p[0], p[1] + up, p[2], X, Z, 1.15D, -age() * 3, GOLD, 0.1D, 0.8D * (1 - GuardianShapes.smooth((age() - SET) / 0.3D)));
			ArchmageLight.bind(ArchmageLight.GLOW);
			ArchmageLight.flat(t, p[0], p[1] + 0.07D, p[2], 3.4D * k, 0, GOLD, 0, 0.55D * left);
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (eyes(entity(who))) return;
			double[] p = feet(cam);
			double head = GuardianShapes.smooth(age() / SET), left = 1 - GuardianShapes.smooth((age() - SET) / 0.35D);
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double[] to = stone(i);
				double[][] s = new double[15][];
				for (int j = 0; j < s.length; j++){
					double back = j / (s.length - 1.0D), k = Math.max(0, head - 0.42D * back * left), a = Math.PI / 2 * i + 7.5D * k, r = 1.25D * (1 - k * 0.3D), in = GuardianShapes.smooth((k - 0.65D) / 0.35D);
					s[j] = new double[]{p[0] + lerp(Math.cos(a) * r, to[0], in), p[1] + lerp(1.9D * k, to[1], in), p[2] + lerp(Math.sin(a) * r, to[2], in), 0.17D * (1 - back), 1 - back};
				}
				ArchmageLight.ribbon(t, s, ArchmageBody.TINTS[i], 0.1D, 0.85D * left);
				for (double[] q : s) q[3] *= 0.35D;
				ArchmageLight.ribbon(t, s, ArchmageBody.TINTS[i], 0.85D, left);
			}
			double flash = GuardianShapes.hold((age() - SET) / 0.6D, 0.15D, 0.8D);
			ArchmageLight.beam(t, new double[]{p[0], p[1], p[2]}, new double[]{p[0], p[1] + 7, p[2]}, 1.5D * flash, tint, 0.6D * flash, 0);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (age() - SET) / 0.5D;
			if (k <= 0 || k >= 1 || eyes(entity(who))) return;
			double[] p = feet(cam);
			for (int i = 0; i < 4; i++){
				double[] to = stone(i);
				GuardianDraw.colour(t, ArchmageBody.TINTS[i], 0.5D, 1 - k);
				GuardianDraw.sprite(t, view, p[0] + to[0], p[1] + to[1], p[2] + to[2], 1.3D * GuardianShapes.easeOut(k * 2), 0.8D * k);
			}
		}
	}

	// ---------------------------------------------------------------- a spell lights a stone

	/** From the hand that cast, over the shoulder, into the stone. */
	static final class Stone extends Worn {
		private static final double THERE = 0.28D;
		private final int which;

		Stone(int who, double x, double y, double z, int which){
			super(who, x, y, z);
			this.which = which;
			tint = ArchmageBody.TINTS[which];
			life = 0.85D;
		}

		private double[] path(double k){
			Entity e = entity(who);
			double yaw = e instanceof EntityLivingBase ? Math.toRadians(((EntityLivingBase)e).renderYawOffset) : 0;
			double[] to = stone(which), from = {-Math.cos(yaw) * 0.45D - Math.sin(yaw) * 0.7D, 1.1D, -Math.sin(yaw) * 0.45D + Math.cos(yaw) * 0.7D};
			double wide = Math.sin(Math.PI * k), sign = to[0] * Math.cos(yaw) + to[2] * Math.sin(yaw) > 0 ? 1 : -1;
			return new double[]{lerp(from[0], to[0], k) + Math.cos(yaw) * sign * wide * 0.8D, lerp(from[1], to[1], k) + wide * 0.35D, lerp(from[2], to[2], k) + Math.sin(yaw) * sign * wide * 0.8D};
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = (age() - THERE) / 0.5D;
			if (k <= 0 || k >= 1 || eyes(entity(who))) return;
			double[] p = feet(cam), to = stone(which);
			double[][] view = GuardianDraw.view();
			ArchmageLight.bind(ArchmageLight.WAVE);
			ArchmageLight.facing(t, view, p[0] + to[0], p[1] + to[1], p[2] + to[2], 0.95D * GuardianShapes.easeOut(k), 0, tint, 0.1D, 1 - k * k);
			ArchmageLight.bind(ArchmageLight.GLOW);
			ArchmageLight.facing(t, view, p[0] + to[0], p[1] + to[1], p[2] + to[2], 1.6D, 0, tint, 0.1D, 0.8D * (1 - k));
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double left = 1 - GuardianShapes.smooth((age() - THERE) / 0.25D);
			if (left <= 0 || eyes(entity(who))) return;
			double[] p = feet(cam);
			double head = GuardianShapes.smooth(age() / THERE);
			double[][] s = new double[11][];
			for (int j = 0; j < s.length; j++){
				double back = j / (s.length - 1.0D);
				double[] q = path(Math.max(0, head - 0.55D * back * left));
				s[j] = new double[]{p[0] + q[0], p[1] + q[1], p[2] + q[2], 0.26D * (1 - back), 1 - back};
			}
			t.startDrawingQuads();
			ArchmageLight.ribbon(t, s, tint, 0.1D, 0.9D * left);
			for (double[] q : s) q[3] *= 0.4D;
			ArchmageLight.ribbon(t, s, tint, 0.9D, left);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (age() - THERE) / 0.45D;
			if (k >= 1 || eyes(entity(who))) return;
			double[] p = feet(cam), at = k <= 0 ? path(GuardianShapes.smooth(age() / THERE)) : stone(which);
			GuardianDraw.colour(t, tint, 0.6D, k <= 0 ? 0.9D : 1 - k);
			GuardianDraw.sprite(t, view, p[0] + at[0], p[1] + at[1], p[2] + at[2], k <= 0 ? 0.75D : 2.2D * GuardianShapes.easeOut(k * 3), Math.max(0, k) * 0.7D);
		}
	}

	// ---------------------------------------------------------------- four stones lit

	/** The four lights are drawn in, for a moment nothing, and then all of it at once. */
	static final class Supreme extends Worn {
		static final double BURST = 0.30D;
		private boolean burst;

		Supreme(int who, double x, double y, double z){
			super(who, x, y, z);
			life = 1.9D;
		}

		@Override
		void tick(World world){
			if (burst || age() < BURST) return;
			burst = true;
			for (int i = GuardianBits.many(70); i > 0; i--) GuardianBits.streak(x, y + 1.1D, z, GuardianBits.jitter(13), 1 + GuardianBits.jitter(9), GuardianBits.jitter(13), 0.6D, 0.05D, ArchmageBody.TINTS[i & 3]);
			for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(2.5D), y + 0.2D, z + GuardianBits.jitter(2.5D), GuardianBits.jitter(1), 2.5D + GuardianBits.jitter(1.5D), GuardianBits.jitter(1), 1.5D, 0.05D, i % 5 == 0 ? tint : ArchmageBody.TINTS[i & 3]);
			Minecraft mc = Minecraft.getMinecraft();
			double near = EarthEffects.felt(mc, x, y, z, 24);
			if (who == mc.thePlayer.getEntityId()) GuardianScreen.hit(x, y + 1, z, mc.gameSettings.thirdPersonView == 0 ? 0.40D : 0.55D, tint);
			else if (near > 0) GuardianScreen.hit(x, y + 1, z, 0.3D * near, tint);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double[] p = feet(cam);
			double[][] view = GuardianDraw.view();
			double in = GuardianShapes.easeOut(age() / BURST), after = (age() - BURST) / (life - BURST), out = GuardianShapes.easeOut(after), left = (1 - GuardianShapes.smooth(after)) * (eyes(entity(who)) ? 0.35D : 1);
			boolean mine = eyes(entity(who));
			for (int i = 0; i < 2; i++){
				double high = i == 0 ? 0.05D + 1.0D * in * (1 - out) : 2.6D - 1.5D * in + 0.9D * out, size = 0.6D + 1.0D * in + (i == 0 ? 3.8D : 1.6D) * out;
				ArcaneScenes.bind(i == 0 ? STAR : RING);
				ArcaneScenes.seal(t, p[0], p[1] + high, p[2], X, Z, size, (i == 0 ? 3 : -4.5D) * age(), GOLD, 0.05D, 0.95D * left);
			}
			ArchmageLight.bind(ArchmageLight.GLOW);
			ArchmageLight.facing(t, view, p[0], p[1] + 1.1D, p[2], after <= 0 ? 0.5D + 1.2D * in : 4.2D, 0, GOLD, 0, after <= 0 ? 0.7D * in : 0.80D * Math.pow(1 - GuardianShapes.clamp(after * 1.8D), 2));
			ArchmageLight.flat(t, p[0], p[1] + 0.06D, p[2], 6.5D * Math.max(0, out), 0, GOLD, 0, 0.6D * left);
			if (after > 0){
				ArchmageLight.bind(ArchmageLight.WAVE);
				for (int i = 0; i < 4; i++){
					double k = GuardianShapes.clamp((age() - BURST - 0.07D * i) / 0.8D);
					if (k > 0) ArchmageLight.flat(t, p[0], p[1] + 0.10D + 0.35D * i, p[2], (9.5D - 1.5D * i) * GuardianShapes.easeOut(k), 0, ArchmageBody.TINTS[i], 0.25D, (mine ? 0.6D : 1) * (1 - k));
				}
				double k = GuardianShapes.clamp(after * 2.4D);
				ArchmageLight.facing(t, view, p[0], p[1] + 1.1D, p[2], 6 * GuardianShapes.easeOut(k), 0, tint, 0.4D, 0.8D * (1 - k));
			}
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = feet(cam);
			boolean mine = eyes(entity(who));
			t.startDrawingQuads();
			if (age() < BURST + 0.1D){
				double k = GuardianShapes.smooth(age() / BURST), left = 1 - GuardianShapes.clamp((age() - BURST) / 0.1D);
				for (int i = 0; i < 4; i++){
					double[][] s = new double[13][];
					for (int j = 0; j < s.length; j++){
						double back = j / (s.length - 1.0D), q = Math.max(0, k - 0.5D * back), a = Math.PI / 2 * i + 6 * q, r = 4.2D * (1 - q) + 0.15D;
						s[j] = new double[]{p[0] + Math.cos(a) * r, p[1] + 1.1D + 0.8D * Math.sin(a * 0.7D + i) * (1 - q), p[2] + Math.sin(a) * r, 0.20D * (1 - back), 1 - back};
					}
					ArchmageLight.ribbon(t, s, ArchmageBody.TINTS[i], 0.3D, left);
				}
			}
			double after = (age() - BURST) / 1.1D;
			if (after > 0 && after < 1){
				double left = 1 - GuardianShapes.smooth(after), tall = 22 * GuardianShapes.easeOut(after * 4);
				// he must still see through his own light
				if (!mine) ArchmageLight.beam(t, new double[]{p[0], p[1], p[2]}, new double[]{p[0], p[1] + tall, p[2]}, 1.5D * left, tint, 0.80D * left, 0);
				ArchmageLight.helix(t, p[0], p[1], p[2], 1.5D + after, 2.6D + 2.4D * after, 9 * GuardianShapes.easeOut(after * 2), 1.4D, -age() * 7, 4, 0.34D, ArchmageBody.TINTS, 0, 0.95D * left);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (age() - BURST) / 0.45D;
			if (k <= 0 || k >= 1 || eyes(entity(who))) return;
			double[] p = feet(cam);
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, p[0], p[1] + 1.1D, p[2], 5.2D * GuardianShapes.easeOut(k * 3), 0.4D * k);
		}
	}

	/** While his magic is supreme: four ribbons that never stop running around him. */
	static final class Aura extends Worn {
		Aura(int who, double x, double y, double z){
			super(who, x, y, z);
			life = ArchmageRules.SUPREME / 20.0D + 1;
		}

		private double strength(){
			return GuardianShapes.clamp(ArchmageAura.of(entity(who)).supreme()) * GuardianShapes.smooth((age() - Supreme.BURST) / 0.3D);
		}

		@Override
		void tick(World world){
			if (strength() <= 0.05D) return;
			for (int i = GuardianBits.many(2); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 0.5D + 0.6D * GuardianBits.RANDOM.nextDouble();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 2.2D, 0, 0.9D, 0.045D, ArchmageBody.TINTS[GuardianBits.RANDOM.nextInt(4)]);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double on = strength();
			double[] p = feet(cam);
			ArcaneScenes.bind(RING);
			ArcaneScenes.seal(t, p[0], p[1] + 0.05D, p[2], X, Z, 1.7D, age() * 1.4D, GOLD, 0, 0.80D * on);
			ArchmageLight.bind(ArchmageLight.GLOW);
			ArchmageLight.flat(t, p[0], p[1] + 0.06D, p[2], 2.6D + 0.25D * Math.sin(age() * 7), 0, GOLD, 0, 0.5D * on);
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double on = strength();
			if (on <= 0) return;
			double[] p = feet(cam);
			boolean mine = eyes(entity(who));
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double[][] s = new double[17][];
				for (int j = 0; j < s.length; j++){
					double back = j / (s.length - 1.0D), w = age() - 0.34D * back, a = Math.PI / 2 * i + w * (i % 2 == 0 ? 6.2D : -5.1D), r = 1.05D + 0.18D * Math.sin(w * 3 + i);
					double high = mine ? 0.35D + 0.2D * Math.sin(w * 2.3D + i * 1.6D) : 1.05D + 0.85D * Math.sin(w * 2.3D + i * 1.6D);
					s[j] = new double[]{p[0] + Math.cos(a) * r, p[1] + high, p[2] + Math.sin(a) * r, 0.13D * (1 - 0.7D * back), (1 - back) * Math.min(1, j * 0.5D)};
				}
				ArchmageLight.ribbon(t, s, ArchmageBody.TINTS[i], 0.1D, 0.85D * on);
				for (double[] q : s) q[3] *= 0.35D;
				ArchmageLight.ribbon(t, s, ArchmageBody.TINTS[i], 0.8D, 0.9D * on);
			}
			t.draw();
		}
	}

	/** It leaves him: the four colours let go and rise. */
	static final class Ease extends Worn {
		Ease(int who, double x, double y, double z){
			super(who, x, y, z);
			life = 0.9D;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double[] p = feet(cam);
			double k = age() / life;
			ArchmageLight.bind(ArchmageLight.WAVE);
			ArchmageLight.flat(t, p[0], p[1] + 0.08D, p[2], 0.8D + 2.4D * GuardianShapes.easeOut(k), 0, tint, 0.2D, 0.7D * (1 - k));
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = feet(cam);
			double k = age() / life;
			t.startDrawingQuads();
			ArchmageLight.helix(t, p[0], p[1] + 1.4D * k, p[2], 0.9D + 0.5D * k, 0.5D + 0.9D * k, 1.8D, 0.7D, age() * 4, 4, 0.12D, ArchmageBody.TINTS, 0.4D, (eyes(entity(who)) ? 0.3D : 0.8D) * (1 - k));
			t.draw();
		}
	}

	// ---------------------------------------------------------------- a blow against him

	/** Plates of light on the side the blow came from: they light one after the other from where it landed. */
	static final class Guard extends Worn {
		private static final double[][] PLATES = {{0, 0}, {1, 0}, {-1, 0}, {0.5D, 1}, {-0.5D, 1}, {0.5D, -1}, {-0.5D, -1}, {1.5D, 1}, {-1.5D, 1}, {1.5D, -1}, {-1.5D, -1}, {0, 2}, {1, 2}, {-1, 2}};
		private final double yaw;
		private final int seed;

		Guard(int who, int seed, double x, double y, double z, double dx, double dz){
			super(who, x, y, z);
			this.seed = seed;
			yaw = Math.atan2(dz, dx);
			life = 0.6D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = feet(cam);
			double soft = eyes(entity(who)) ? 0.7D : 1;
			t.startDrawingQuads();
			for (int i = 0; i < PLATES.length; i++){
				double[] c = PLATES[i];
				double far = Math.hypot(c[0], c[1] * 0.87D), k = (age() - 0.05D * far) / 0.42D;
				if (k <= 0 || k >= 1) continue;
				double on = (1 - k) * (1 - 0.22D * far) * soft, size = 0.245D * (0.6D + 0.4D * GuardianShapes.overshoot(k * 4)), r = 1.05D + 0.12D * k;
				float[] tint = i == 0 ? this.tint : i % 3 == 0 ? ArchmageBody.TINTS[(int)(h(seed, i, 1) * 4) & 3] : this.tint;
				double[][] rim = new double[7][];
				for (int j = 0; j <= 6; j++){
					double b = Math.PI / 3 * j + Math.PI / 6, a = yaw + (c[0] * 0.44D + Math.cos(b) * size) / r;
					rim[j] = new double[]{p[0] + Math.cos(a) * r, p[1] + 1.05D + c[1] * 0.38D + Math.sin(b) * size, p[2] + Math.sin(a) * r, 0.035D, 1};
				}
				double[] mid = {p[0] + Math.cos(yaw + c[0] * 0.44D / r) * r, p[1] + 1.05D + c[1] * 0.38D, p[2] + Math.sin(yaw + c[0] * 0.44D / r) * r};
				for (int j = 0; j < 6; j += 2){
					GuardianDraw.colour(t, tint, 0.5D, 0.10D * on);
					t.addVertex(mid[0], mid[1], mid[2]);
					GuardianDraw.colour(t, tint, 0.15D, 0.50D * on);
					for (int m = 0; m < 3; m++) t.addVertex(rim[j + m][0], rim[j + m][1], rim[j + m][2]);
				}
				ArchmageLight.ribbon(t, rim, tint, 0.7D, on);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.25D;
			if (k >= 1 || eyes(entity(who))) return;
			double[] p = feet(cam);
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, p[0] + Math.cos(yaw) * 1.1D, p[1] + 1.05D, p[2] + Math.sin(yaw) * 1.1D, 1.4D * GuardianShapes.easeOut(k * 2), 0.6D);
		}
	}

	// ---------------------------------------------------------------- the domain

	/** The night comes up from the ground and closes over it: a sky of his own, with the sign of each stone in it. In the end it breaks like glass. */
	static final class Domain extends EarthScenes.Scene {
		private static final int AROUND = 32, UP = 8;
		/** Of each stone, its sign in the sky, as strokes between stars: across, up. */
		private static final double[][][] SIGNS = {
				{{-3, 1}, {-1.5D, 2.2D}, {0, 0.6D}, {1.5D, 2.2D}, {3, 1}, {1.2D, 0.2D}, {0, 0.6D}, {-1.2D, 0.2D}, {-3, 1}, {0, 0.6D}, {0, -1.6D}},
				{{-3, -1.4D}, {-1.2D, 1.2D}, {-0.3D, 0.1D}, {1, 2.2D}, {3, -1.4D}, {-3, -1.4D}, {0.2D, -0.7D}, {1, 2.2D}},
				{{-3, -0.8D}, {-1.8D, 1}, {-0.4D, 1.9D}, {0.9D, 1.4D}, {0.8D, 0.3D}, {0, 0.5D}, {0.4D, -0.9D}, {1.8D, -1}, {3, 0.4D}},
				{{-3, 0}, {-1.4D, 1.4D}, {0, 1.8D}, {1.4D, 1.4D}, {3, 0}, {1.4D, -1.4D}, {0, -1.8D}, {-1.4D, -1.4D}, {-3, 0}, {-0.8D, 0}, {0, 0.9D}, {0.8D, 0}, {0, -0.9D}, {-0.8D, 0}}};
		private final double reach = ArchmageRules.DOMAIN_REACH, wall = reach + 1.2D, high = 12.5D;
		private final List<double[]> floor = new ArrayList<double[]>();
		private double last;

		Domain(World world, double x, double y, double z, double last){
			this.x = x;
			this.y = y;
			this.z = z;
			this.last = last;
			tint = ArchmageBody.STARLIGHT;
			life = last + 1.1D;
			int n = (int)reach, bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z);
			for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++){
				double px = bx + i + 0.5D, pz = bz + j + 0.5D, d = Math.hypot(px - x, pz - z);
				if (d < reach - 0.3D) floor.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 4) + 0.025D, pz, d});
			}
		}

		boolean at(double px, double pz){
			return Math.abs(px - x) < 0.6D && Math.abs(pz - z) < 0.6D;
		}

		/** Its master fell: it breaks as soon as its end has been heard to gather. */
		void shut(){
			double now = age() + ArchmageRules.DOMAIN_CLOSE / 20.0D;
			if (now >= last) return;
			last = now;
			life = last + 1.1D;
		}

		private double open(){
			return GuardianShapes.easeOut(age() / 0.8D);
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((age() - last) / 0.6D);
		}

		/** How brightly the sign of a stone burns: it flares as that stone strikes, just before. */
		private double sign(int stone){
			double at = (age() * 20 - ArchmageRules.DOMAIN_FIRST) / ArchmageRules.DOMAIN_EVERY - stone, since = at - 4 * Math.floor(at / 4);
			return 0.35D + (at < 0 ? 0 : 0.65D * Math.exp(-since * 1.6D));
		}

		@Override
		void tick(World world){
			if (age() > last) return;
			boolean ending = age() > last - 0.8D;
			for (int i = GuardianBits.many(ending ? 14 : 5); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = reach * Math.sqrt(GuardianBits.RANDOM.nextDouble()) * open();
				float[] c = i == 0 ? tint : ArchmageBody.TINTS[i & 3];
				if (ending) GuardianBits.streak(x + Math.cos(a) * r, y + 1 + 8 * GuardianBits.RANDOM.nextDouble(), z + Math.sin(a) * r, -Math.cos(a) * r * 1.5D, 2, -Math.sin(a) * r * 1.5D, 0.6D, 0.05D, c);
				else GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 1.6D, 0, 1.8D, 0.05D, c);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			ArchmageLight.bind(ArchmageLight.COSMOS);
			dome(t, cam);
			double k = open(), f = fade(), drift = age() * 0.010D;
			t.startDrawingQuads();
			for (double[] c : floor){
				double in = GuardianShapes.clamp((reach * k - c[3]) * 0.7D) * f;
				if (in <= 0) continue;
				double cx = c[0] - cam[0], cy = c[1] - cam[1], cz = c[2] - cam[2], u = (c[0] - x) / 22 + drift, v = (c[2] - z) / 22, s = 0.5D / 22;
				// darker towards the middle, where the circles have to be read
				float light = (float)(0.34D + 0.36D * GuardianShapes.smooth(c[3] / reach));
				t.setColorRGBA_F(light, light, light * 1.25F, (float)(0.93D * in));
				t.addVertexWithUV(cx - 0.5D, cy, cz - 0.5D, u - s, v - s);
				t.addVertexWithUV(cx - 0.5D, cy, cz + 0.5D, u - s, v + s);
				t.addVertexWithUV(cx + 0.5D, cy, cz + 0.5D, u + s, v + s);
				t.addVertexWithUV(cx + 0.5D, cy, cz - 0.5D, u + s, v - s);
			}
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
		}

		/** The night around it. From outside one still sees what goes on in there. */
		private void dome(Tessellator t, double[] cam){
			double dx = cam[0] - x, dy = (cam[1] - y) * wall / high, dz = cam[2] - z, inside = 1 - GuardianShapes.smooth((Math.sqrt(dx * dx + dy * dy + dz * dz) - wall + 0.4D) / 2.5D);
			double alpha = GuardianShapes.lerp(0.34D, 0.94D, inside), up = age() / 0.75D, gone = GuardianShapes.clamp((age() - last) / 1.0D), drift = age() * 0.004D;
			t.startDrawingQuads();
			for (int j = 0; j < UP; j++) for (int i = 0; i < AROUND; i++){
				double e = (j + 0.5D) / UP, on = GuardianShapes.clamp((up * 1.25D - e) * 4);
				if (on <= 0) continue;
				// each pane falls out of the sky by itself
				double when = gone <= 0 ? 0 : GuardianShapes.clamp((gone - 0.35D * h(3, i, j)) / 0.6D), left = 1 - when;
				if (left <= 0) continue;
				double[] mid = shell((i + 0.5D) / AROUND, e);
				double flash = gone > 0 ? Math.max(0, 1 - Math.abs(when - 0.12D) / 0.12D) : 0, tone = 0.72D + 0.28D * flash + 0.10D * h(4, i, j) * Math.min(1, gone * 20);
				t.setColorRGBA_F((float)tone, (float)tone, (float)Math.min(1, tone * 1.15D), (float)(alpha * on * left));
				for (int c = 0; c < 4; c++){
					int a = c == 1 || c == 2 ? 1 : 0, b = c >= 2 ? 1 : 0;
					double[] p = shell((i + a) / (double)AROUND, (j + b) / (double)UP);
					double s = 1 - 0.55D * when, away = 1 + 0.22D * when;
					double px = (mid[0] + (p[0] - mid[0]) * s) * away, py = mid[1] + (p[1] - mid[1]) * s - 5 * when * when, pz = (mid[2] + (p[2] - mid[2]) * s) * away;
					t.addVertexWithUV(x + px - cam[0], y - 0.6D + py - cam[1], z + pz - cam[2], 0.5D + Math.cos((i + a) * Math.PI * 2 / AROUND) * (1 - (j + b) / (double)UP) * 1.35D + drift, 0.5D + Math.sin((i + a) * Math.PI * 2 / AROUND) * (1 - (j + b) / (double)UP) * 1.35D);
				}
			}
			t.draw();
		}

		/** A point of the sky: how far around and how far up, 0 to 1 each. */
		private double[] shell(double around, double up){
			double a = around * Math.PI * 2, e = up * Math.PI / 2;
			return new double[]{Math.cos(a) * Math.cos(e) * wall, Math.sin(e) * high, Math.sin(a) * Math.cos(e) * wall};
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = GuardianShapes.overshoot((age() - 0.15D) / 0.6D), f = fade(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			ArchmageLight.bind(ArchmageLight.WAVE);
			for (int i = 0; i < 3; i++){
				double w = GuardianShapes.clamp((age() - 0.12D * i) / 0.9D), e = GuardianShapes.clamp((age() - last - 0.08D * i) / 0.7D);
				ArchmageLight.flat(t, cx, cy + 0.12D + 0.1D * i, cz, reach * 1.35D * GuardianShapes.easeOut(w), 0, i == 1 ? ArchmageBody.TINTS[END] : tint, 0.3D, 0.9D * (1 - w));
				if (e > 0) ArchmageLight.flat(t, cx, cy + 0.12D + 0.1D * i, cz, reach * 1.5D * GuardianShapes.easeOut(e), 0, tint, 0.5D, 0.9D * (1 - e));
			}
			if (k <= 0 || f <= 0) {
				done();
				return;
			}
			ArcaneScenes.bind(STAR);
			ArcaneScenes.seal(t, cx, cy + 0.06D, cz, X, Z, reach * 0.60D * k, age() * 0.35D, tint, 0.15D, 0.90D * f);
			ArcaneScenes.bind(RING);
			ArcaneScenes.seal(t, cx, cy + 0.08D, cz, X, Z, reach * k, -age() * 0.22D, tint, 0.05D, 0.75D * f);
			// the same circle looks down from the top of the sky
			ArcaneScenes.seal(t, cx, cy + 10.2D, cz, X, Z, 5.6D * k, age() * 0.3D, tint, 0.1D, 0.45D * f);
			for (int i = 0; i < 4; i++){
				double[] p = pillar(i, k);
				float[] c = ArchmageBody.TINTS[i];
				double on = sign(i);
				ArcaneScenes.seal(t, cx + p[0], cy + 0.10D, cz + p[1], X, Z, 2.0D * k, age() * 1.5D, c, 0.2D, 0.95D * f);
				ArcaneScenes.seal(t, cx + p[0], cy + 4.6D, cz + p[1], X, Z, 1.3D * k, -age() * 2.0D, c, 0.2D, (0.35D + 0.6D * on) * f);
			}
			ArchmageLight.bind(ArchmageLight.GLOW);
			for (int i = 0; i < 4; i++){
				double[] p = pillar(i, k);
				ArchmageLight.flat(t, cx + p[0], cy + 0.09D, cz + p[1], (3.0D + 1.6D * sign(i)) * k, 0, ArchmageBody.TINTS[i], 0.1D, 0.9D * f);
			}
			double burst = 1 - GuardianShapes.clamp(age() / 0.5D);
			ArchmageLight.facing(t, GuardianDraw.view(), cx, cy + 1.2D, cz, 7, 0, tint, 0.4D, 0.9D * burst * burst);
			done();
		}

		/** Where a pillar stands, from the middle. */
		private double[] pillar(int i, double k){
			double a = Math.PI / 2 * i + age() * 0.35D, r = reach * 0.78D * k;
			return new double[]{Math.cos(a) * r, Math.sin(a) * r};
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = open(), f = fade(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (age() < 0.9D) GuardianDraw.wall(t, cx, cy + 0.04D, cz, reach * k, reach * k + 0.4D, 6.5D * (1 - age() / 0.9D), tint, 0.3D, 0.85D * (1 - age() / 0.9D), frame());
			if (f <= 0) return;
			GuardianDraw.ring(t, cx, cy + 0.10D, cz, reach * k - 1.3D, reach * k, tint, 0.1D, 0, 0.45D * f);
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double[] p = pillar(i, k);
				double on = sign(i), tall = 10.5D * GuardianShapes.easeOut((age() - 0.2D - 0.08D * i) / 0.5D), px = cx + p[0], pz = cz + p[1];
				float[] c = ArchmageBody.TINTS[i];
				if (tall <= 0) continue;
				ArchmageLight.beam(t, new double[]{px, cy + 0.1D, pz}, new double[]{px, cy + 0.1D + tall, pz}, (1.0D + 0.5D * on) * f, c, f, 0.12D * f);
				ArchmageLight.helix(t, px, cy + 0.1D, pz, 1.25D, 0.7D, tall * 0.85D, 2.2D, age() * 3.4D + i, 2, 0.13D, new float[][]{c}, 0.35D, (0.45D + 0.5D * on) * f);
			}
			signs(t, cx, cy, cz, f * GuardianShapes.smooth((age() - 0.7D) / 0.5D));
			// stars in the sky under his feet
			for (int i = GuardianBits.many(90); i > 0; i--){
				double a = h(6, i, 1) * Math.PI * 2, r = reach * k * Math.sqrt(h(6, i, 2)), s = (0.03D + 0.10D * Math.pow(h(6, i, 3), 4)) * (0.6D + 0.4D * Math.sin(age() * 4 + i));
				double px = cx + Math.cos(a) * r, pz = cz + Math.sin(a) * r;
				GuardianDraw.colour(t, i % 3 == 0 ? ArchmageBody.TINTS[i & 3] : GuardianDraw.WHITE, 0.5D, 0.9D * f);
				t.addVertex(px - s, cy + 0.05D, pz);
				t.addVertex(px, cy + 0.05D, pz + s);
				t.addVertex(px + s, cy + 0.05D, pz);
				t.addVertex(px, cy + 0.05D, pz - s);
			}
			t.draw();
		}

		/** A star of a sign, a little in front of the sky, for the eye at 0. */
		private double[] star(int stone, double[] at){
			double[] p = shell((stone + 0.5D) / 4 + at[0] * 0.026D, 0.40D + at[1] * 0.075D);
			return new double[]{p[0] * 0.96D, p[1] * 0.96D - 0.6D, p[2] * 0.96D};
		}

		private void signs(Tessellator t, double cx, double cy, double cz, double f){
			for (int i = 0; i < 4 && f > 0; i++){
				double[] before = null;
				for (double[] at : SIGNS[i]){
					double[] p = star(i, at);
					double[] now = {cx + p[0], cy + p[1], cz + p[2], 0.10D, 1};
					if (before != null) ArchmageLight.ribbon(t, new double[][]{before, now}, ArchmageBody.TINTS[i], 0.45D, sign(i) * f);
					before = now;
				}
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double f = fade() * GuardianShapes.smooth((age() - 0.6D) / 0.4D);
			if (f <= 0) return;
			for (int i = 0; i < 4; i++) for (double[] at : SIGNS[i]){
				double[] p = star(i, at);
				GuardianDraw.colour(t, ArchmageBody.TINTS[i], 0.6D, (0.4D + 0.6D * sign(i)) * f);
				GuardianDraw.sprite(t, view, x - cam[0] + p[0], y - cam[1] + p[1], z - cam[2] + p[2], 0.45D + 0.5D * sign(i), 0);
			}
		}

		@Override
		double dark(){
			return 0.35D * GuardianShapes.hold(age() / life, 0.08D, 0.12D);
		}
	}

	// ---------------------------------------------------------------- one stone strikes

	/** Each stone in its own way: fire falls, crystal breaks out of the ground, water closes around, and the end swallows. */
	static final class Blow extends EarthScenes.Scene {
		private static final double FALL = 0.14D, SNAP = 0.40D;
		private final double tall;
		private final int stone, seed;
		private boolean landed;

		Blow(int seed, double x, double y, double z, int stone, double tall){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tall = tall;
			this.stone = stone;
			this.seed = seed;
			tint = ArchmageBody.TINTS[stone];
			life = stone == EARTH ? 1.0D : 0.85D;
		}

		@Override
		void tick(World world){
			if (landed || age() < (stone == FIRE ? FALL : stone == END ? SNAP : 0.02D)) return;
			landed = true;
			for (int i = GuardianBits.many(stone == EARTH ? 8 : 12); i > 0; i--){
				if (stone == TIDE) GuardianBits.streak(x, y + tall * 0.4D, z, GuardianBits.jitter(4), 4 + GuardianBits.jitter(3), GuardianBits.jitter(4), 0.55D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
				else if (stone == FIRE && i % 2 == 0) GuardianBits.mote(x + GuardianBits.jitter(0.7D), y + 0.3D, z + GuardianBits.jitter(0.7D), GuardianBits.jitter(1.5D), 3 + GuardianBits.jitter(1.5D), GuardianBits.jitter(1.5D), 0.9D, 0.06D, tint);
				else GuardianBits.streak(x, y + tall / 2, z, GuardianBits.jitter(8), 2 + GuardianBits.jitter(6), GuardianBits.jitter(8), 0.45D, 0.05D, tint);
			}
			if (stone == EARTH){
				GuardianRock.Look look = GuardianRock.ground(world, x, y, z);
				for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.chip(world, look, x, y + 0.3D, z, GuardianBits.jitter(3), 5 + GuardianBits.jitter(2), GuardianBits.jitter(3), 0.8D, 0.045D);
			}
		}

		/** The hole the end leaves: black, with nothing behind it. */
		@Override
		void marks(Tessellator t, double[] cam){
			if (stone != END) return;
			double in = GuardianShapes.overshoot(age() / 0.2D), out = 1 - GuardianShapes.easeIn((age() - 0.24D) / (SNAP - 0.24D)), r = (0.45D + 0.28D * tall) * in * out;
			if (r <= 0.02D) return;
			double[][] v = GuardianDraw.view();
			double cx = x - cam[0], cy = y + tall / 2 - cam[1], cz = z - cam[2];
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			t.setColorRGBA_F(0.02F, 0, 0.05F, 0.97F);
			t.addVertex(cx, cy, cz);
			for (int i = 0; i <= 24; i++){
				double a = Math.PI * 2 * i / 24, c = Math.cos(a) * r, s = Math.sin(a) * r;
				t.addVertex(cx + v[0][0] * c + v[1][0] * s, cy + v[0][1] * c + v[1][1] * s, cz + v[0][2] * c + v[1][2] * s);
			}
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double hit = age() - (stone == FIRE ? FALL : stone == END ? SNAP : 0), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2], wide = 1.2D + 0.7D * tall;
			double[][] view = GuardianDraw.view();
			ArchmageLight.bind(ArchmageLight.WAVE);
			for (int i = 0; i < (stone == TIDE ? 3 : 1); i++){
				double k = GuardianShapes.clamp((hit - 0.12D * i) / 0.45D);
				if (k > 0) ArchmageLight.flat(t, cx, cy + 0.12D + 0.03D * i, cz, wide * 1.6D * GuardianShapes.easeOut(k), 0, tint, 0.25D, 1 - k);
			}
			if (stone == END && hit < 0){
				double r = 2.1D * (0.45D + 0.28D * tall) * GuardianShapes.overshoot(age() / 0.2D) * (1 - 0.75D * GuardianShapes.easeIn((age() - 0.24D) / (SNAP - 0.24D)));
				ArchmageLight.facing(t, view, cx, cy + tall / 2, cz, r * 0.62D, 0, tint, 0.5D, 1);
			}
			ArchmageLight.bind(ArchmageLight.GLOW);
			if (hit > 0){
				double k = GuardianShapes.clamp(hit / 0.4D);
				ArchmageLight.facing(t, view, cx, cy + tall / 2, cz, wide * 1.2D, 0, tint, 0.05D, 0.55D * (1 - k) * (1 - k));
			}
			ArchmageLight.flat(t, cx, cy + 0.10D, cz, wide * 1.2D, 0, tint, 0, 0.4D * (1 - age() / life));
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			t.startDrawingQuads();
			if (stone == FIRE) fire(t, cx, cy, cz);
			else if (stone == EARTH) crystal(t, cx, cy, cz);
			else if (stone == TIDE) water(t, cx, cy, cz);
			else end(t, cx, cy, cz);
			t.draw();
		}

		private void fire(Tessellator t, double cx, double cy, double cz){
			double a = h(seed, 1, 1) * Math.PI * 2, k = GuardianShapes.clamp(age() / FALL), left = 1 - GuardianShapes.smooth((age() - FALL) / 0.2D), up = 9;
			double[] far = {cx + Math.cos(a) * 3.5D, cy + up, cz + Math.sin(a) * 3.5D}, foot = {cx, cy + 0.2D, cz};
			double[][] s = new double[7][];
			for (int i = 0; i < 7; i++){
				double b = i / 6.0D, q = Math.max(0, k - 0.75D * b);
				s[i] = new double[]{lerp(far[0], foot[0], q), lerp(far[1], foot[1], q), lerp(far[2], foot[2], q), (0.45D + 0.12D * tall) * (1 - b), 1 - b};
			}
			ArchmageLight.ribbon(t, s, tint, 0, left);
			for (double[] q : s) q[3] *= 0.4D;
			ArchmageLight.ribbon(t, s, ArchmageBody.STARLIGHT, 0.6D, left);
			double burn = (age() - FALL) / (life - FALL);
			if (burn <= 0) return;
			long frame = frame();
			for (int i = 0; i < 9; i++){
				double b = Math.PI * 2 * i / 9 + h(seed, i, 2), r = (0.25D + 0.35D * h(seed, i, 3)) * (1 + 0.8D * GuardianShapes.easeOut(burn * 2)), high = (0.9D + 0.7D * tall) * (0.6D + 0.6D * h(frame, i, 4)) * GuardianShapes.hold(burn, 0.12D, 0.75D);
				double[] f = {cx + Math.cos(b) * r, cy + 0.05D, cz + Math.sin(b) * r}, side = GuardianShapes.unit(new double[]{-f[2], 0, f[0]});
				double bend = (h(frame / 2, i, 5) - 0.5D) * 0.8D;
				ArchmageLight.flame(t, f, side, 0.34D, high, bend, tint, 0, 0.9D * (1 - burn * burn));
				ArchmageLight.flame(t, f, side, 0.17D, high * 0.65D, bend, ArchmageBody.STARLIGHT, 0.4D, 0.8D * (1 - burn));
			}
		}

		private void crystal(Tessellator t, double cx, double cy, double cz){
			double out = GuardianShapes.overshoot(age() / 0.14D), left = 1 - GuardianShapes.smooth((age() - 0.5D) / 0.5D);
			for (int i = 0; i < 6; i++){
				double a = Math.PI * 2 * i / 6 + h(seed, i, 1), lean = i == 0 ? 0.1D : 0.45D + 0.35D * h(seed, i, 2), high = (i == 0 ? 1.5D : 0.8D + 0.5D * h(seed, i, 3)) * (0.6D + 0.5D * tall) * out, w = (0.16D + 0.08D * tall) * (i == 0 ? 1.2D : 0.85D), r = i == 0 ? 0 : 0.35D;
				double fx = cx + Math.cos(a) * r, fz = cz + Math.sin(a) * r, tx = fx + Math.cos(a) * lean * high, tz = fz + Math.sin(a) * lean * high;
				for (int j = 0; j < 4; j++){
					// four faces, two in the light and two in the shade
					double b = Math.PI / 2 * j + a, c = b + Math.PI / 2, mid = 0.55D, on = (j == 0 ? 0.62D : j == 1 ? 0.34D : 0.12D) * left;
					double mx = lerp(fx, tx, mid), my = cy + high * mid, mz = lerp(fz, tz, mid);
					GuardianDraw.colour(t, tint, 0, 0.25D * on);
					t.addVertex(fx + Math.cos(b) * w * 0.7D, cy, fz + Math.sin(b) * w * 0.7D);
					t.addVertex(fx + Math.cos(c) * w * 0.7D, cy, fz + Math.sin(c) * w * 0.7D);
					GuardianDraw.colour(t, tint, 0.05D, on);
					t.addVertex(mx + Math.cos(c) * w, my, mz + Math.sin(c) * w);
					t.addVertex(mx + Math.cos(b) * w, my, mz + Math.sin(b) * w);
					t.addVertex(mx + Math.cos(b) * w, my, mz + Math.sin(b) * w);
					t.addVertex(mx + Math.cos(c) * w, my, mz + Math.sin(c) * w);
					GuardianDraw.colour(t, tint, 0.55D, on);
					t.addVertex(tx, cy + high, tz);
					t.addVertex(tx, cy + high, tz);
				}
			}
		}

		private void water(Tessellator t, double cx, double cy, double cz){
			double k = age() / life, up = GuardianShapes.easeOut(k * 2.5D), left = 1 - GuardianShapes.smooth((k - 0.4D) / 0.6D), r = 0.5D + 0.22D * tall;
			ArchmageLight.helix(t, cx, cy, cz, r * 1.5D, r * (0.7D + 0.9D * k), (1.2D + 1.3D * tall) * up, 1.3D, -age() * 11 + seed, 2, 0.20D + 0.05D * tall, new float[][]{tint}, 0, 0.65D * left);
			ArchmageLight.helix(t, cx, cy, cz, r * 1.5D, r * (0.7D + 0.9D * k), (1.2D + 1.3D * tall) * up, 1.3D, -age() * 11 + seed + 0.12D, 2, 0.055D, new float[][]{tint}, 0.7D, 0.9D * left);
			ArchmageLight.beam(t, new double[]{cx, cy, cz}, new double[]{cx, cy + (2 + 1.5D * tall) * up, cz}, (0.30D + 0.12D * tall) * left, tint, 0.45D * left, 0);
		}

		private void end(Tessellator t, double cx, double cy, double cz){
			double my = cy + tall / 2, big = 0.45D + 0.28D * tall;
			if (age() < SNAP){
				double k = age() / SNAP;
				for (int i = 0; i < 7; i++){
					double p = (k * 1.6D + h(seed, i, 1)) % 1.0D, a = h(seed, i, 2) * Math.PI * 2, e = (h(seed, i, 3) - 0.5D) * 2;
					double[][] s = new double[6][];
					for (int j = 0; j < 6; j++){
						double q = GuardianShapes.clamp(p - 0.35D * j / 5), r = lerp(big * 3.6D, big * 0.9D, q), b = a + 3.2D * q;
						s[j] = new double[]{cx + Math.cos(b) * r, my + e * r * 0.6D, cz + Math.sin(b) * r, 0.10D * (1 - j / 5.0D), (1 - j / 5.0D) * Math.min(1, q * 4)};
					}
					ArchmageLight.ribbon(t, s, tint, 0.35D, 0.95D);
				}
				return;
			}
			double k = (age() - SNAP) / (life - SNAP), left = 1 - GuardianShapes.smooth(k), long_ = (1.5D + 1.2D * tall) * GuardianShapes.easeOut(k * 4);
			// it tears open for an instant, straight up
			for (int i = 0; i < 2; i++){
				double w = i == 0 ? 0.42D : 0.13D;
				ArchmageLight.ribbon(t, new double[][]{{cx, my - long_, cz, 0.01D, 0}, {cx, my, cz, w * left, 1}, {cx, my + long_ * 1.5D, cz, 0.01D, 0}}, tint, i == 0 ? 0.05D : 0.95D, left);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double hit = age() - (stone == FIRE ? FALL : stone == END ? SNAP : 0), k = hit / 0.3D;
			if (k <= 0 || k >= 1) return;
			GuardianDraw.colour(t, tint, 0.7D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y + tall / 2 - cam[1], z - cam[2], (1.1D + 0.6D * tall) * (0.5D + 0.5D * GuardianShapes.easeOut(k * 3)), 0.6D * k);
		}
	}
}
