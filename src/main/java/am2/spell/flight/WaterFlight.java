package am2.spell.flight;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.particle.EntitySplashFX;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Flying over water (client, for every winged player). Skimming close to the surface is a speedboat:
 * two curved walls of water rising to the sides (drawn by WaterWall from the wake kept here), spray on
 * their crests, a rooster tail behind and a V of wake. Only really going into
 * the water or bursting out of it makes a splash, of drops in the colour of that water. The wings drip for
 * a moment after leaving it. Skimming lava throws up walls of molten lava, with sparks, embers and smoke.
 * The particle setting of each player applies.
 */
final class WaterFlight {
	/** Skimming: feet at most this high over the water, and at least SKIM_SPEED blocks per second. */
	static final double SKIM_HEIGHT = 1.6D, SKIM_SPEED = 6.0D;
	/** Going in or out of the water at least this fast (blocks per second) splashes. */
	static final double SPLASH_SPEED = 4.0D;
	static final double DRIP_SECONDS = 1.6D;
	/** Colours of the drops thrown from lava: molten orange and white-hot yellow. */
	private static final float[] EMBER = {1.0F, 0.36F, 0.04F}, SPARK = {1.0F, 0.82F, 0.22F};
	/** Colour of water before the biome tint (the still water texture, on average). */
	private static final float[] WATER = {0.32F, 0.50F, 0.92F};

	private static final Random RANDOM = new Random();

	/** How long a piece of a water wall lasts, seconds. */
	static final double WALL_SECONDS = 0.75D;

	/** Per wing: was in the water last tick, dripping until, ticks since the last skim sound, the wake. */
	static final class State {
		boolean wet;
		double dripUntil = -1;
		int skimSound;
		/** Points of the recent skim, oldest first; the walls of water rise from them. */
		final ArrayDeque<Sample> wake = new ArrayDeque<Sample>();
	}

	/** One point of the wake: on the water, heading, wall height and distance travelled when it was made. */
	static final class Sample {
		final double x, y, z, fx, fz, tall, along, born;
		/** False when it starts a new stretch of wake (not joined to the point before). */
		final boolean joined;
		/** Water colour; ignored on lava. */
		final float[] colour;
		final boolean lava;

		Sample(double x, double y, double z, double fx, double fz, double tall, double along, double born, boolean joined, float[] colour,
				boolean lava){
			this.x = x;
			this.y = y;
			this.z = z;
			this.fx = fx;
			this.fz = fz;
			this.tall = tall;
			this.along = along;
			this.born = born;
			this.joined = joined;
			this.colour = colour;
			this.lava = lava;
		}
	}

	/** Lava is heavier: its walls are lower than water's. */
	static final double LAVA_HEIGHT = 0.8D;

	/** Height of a wall (blocks) for the skim strength and the horizontal speed (blocks per second). */
	static double wallHeight(double strength, double speed){
		return (1.8D + 1.8D * Math.min(1.0D, speed / 28.0D)) * strength;
	}

	/**
	 * Cross section of a water wall at one point of the wake: how far out from the path, how high and how
	 * far back, for s 0 (on the water) to 1 (the curling top), age seconds after the player passed. The
	 * water shoots up, opens outwards and falls back.
	 *
	 * @return {out, up, back}
	 */
	static double[] wall(double s, double age, double tall){
		double life = age / WALL_SECONDS;
		double height = tall * ArcaneWingPose.smooth(age / 0.14D) * (1 - ArcaneWingPose.smooth((life - 0.35D) / 0.65D));
		double out = 0.55D + 3.2D * age - 1.2D * age * age + 0.75D * height * s * s;
		double up = height * Math.sin(s * Math.PI * 0.62D);
		return new double[]{out, up, 0.45D * height * s * s};
	}

	private WaterFlight() {}

	/** Height of the water or lava surface under the feet (looking 3 blocks down), or NaN. */
	static double surfaceBelow(World world, Entity entity){
		int x = MathHelper.floor_double(entity.posX), z = MathHelper.floor_double(entity.posZ);
		int y0 = MathHelper.floor_double(entity.boundingBox.minY);
		for (int y = y0; y >= y0 - 3; y--){
			Material m = world.getBlock(x, y, z).getMaterial();
			if (m == Material.water || m == Material.lava) return world.getBlock(x, y + 1, z).getMaterial() == m ? Double.NaN : y + 0.9D;
			if (m.isSolid()) return Double.NaN;
		}
		return Double.NaN;
	}

	/** How strong the skim is (0..1) for a height over the water and a horizontal speed. */
	static double skim(double height, double speed){
		if (height != height || height < -0.2D || height > SKIM_HEIGHT) return 0;
		return ArcaneWingPose.smooth((speed - SKIM_SPEED) / 10.0D) * (1 - ArcaneWingPose.smooth(height / SKIM_HEIGHT));
	}

	/** How many of the particles to make with the player's particle setting (all, decreased, minimal). */
	private static int count(int n){
		int setting = Minecraft.getMinecraft().gameSettings.particleSetting;
		return setting == 0 ? n : setting == 1 ? Math.max(1, n / 2) : Math.max(0, n / 5);
	}

	/** Colour of the water at a place (the biome tints it: swamps are greener). */
	private static float[] waterColour(World world, int x, int y, int z){
		int tint = 0xFFFFFF;
		try {
			tint = Blocks.water.colorMultiplier(world, x, y, z);
		} catch (RuntimeException ignored) {
		}
		return new float[]{WATER[0] * ((tint >> 16) & 255) / 255F, WATER[1] * ((tint >> 8) & 255) / 255F, WATER[2] * (tint & 255) / 255F};
	}

	/** A drop of water flying with this velocity (blocks per tick); white foam when colour is null. */
	private static void drop(World world, double x, double y, double z, double vx, double vy, double vz, float[] colour, float size){
		EntityFX fx = new EntitySplashFX(world, x, y, z, 0, 0, 0);
		// The vanilla splash drops are dark blue; these white specks of the particle sheet take any tint.
		fx.setParticleTextureIndex(1 + RANDOM.nextInt(4));
		fx.motionX = vx;
		fx.motionY = vy;
		fx.motionZ = vz;
		if (colour != null){
			// thrown water is lighter than the surface: the colour of the water, whitened
			// (embers keep their colour)
			float white = colour == EMBER || colour == SPARK ? 0 : 0.30F + RANDOM.nextFloat() * 0.35F;
			fx.setRBGColorF(Math.min(1, colour[0] + (1 - colour[0]) * white), Math.min(1, colour[1] + (1 - colour[1]) * white),
					Math.min(1, colour[2] + (1 - colour[2]) * white));
		}
		fx.multipleParticleScaleBy(size);
		Minecraft.getMinecraft().effectRenderer.addEffect(fx);
	}

	/**
	 * One client tick.
	 * @param v velocity, blocks per tick (smoothed for other players)
	 * @param facing body yaw, degrees
	 */
	static void tick(World world, Entity entity, State st, double[] v, float facing, boolean resting, double now){
		double feet = entity.boundingBox.minY;
		int bx = MathHelper.floor_double(entity.posX), bz = MathHelper.floor_double(entity.posZ);
		boolean wet = world.getBlock(bx, MathHelper.floor_double(feet + 0.2D), bz).getMaterial() == Material.water;
		double h = Math.sqrt(v[0] * v[0] + v[2] * v[2]) * 20.0D, vy = v[1] * 20.0D;
		double speed = Math.sqrt(h * h + vy * vy);
		while (!st.wake.isEmpty() && now - st.wake.peekFirst().born > WALL_SECONDS) st.wake.pollFirst();
		if (wet && !st.wet && speed > SPLASH_SPEED){
			int y = MathHelper.floor_double(feet + 0.2D);
			splash(world, entity.posX, y + 0.9D, entity.posZ, speed, true, waterColour(world, bx, y, bz));
		}else if (!wet && st.wet && vy > 2.0D){
			int y = MathHelper.floor_double(feet - 0.5D);
			splash(world, entity.posX, y + 0.9D, entity.posZ, speed, false, waterColour(world, bx, y, bz));
			st.dripUntil = now + DRIP_SECONDS;
		}
		st.wet = wet;
		if (wet || resting) return;
		double surface = surfaceBelow(world, entity);
		double strength = skim(feet - surface, h);
		if (strength > 0.02D) boat(world, entity, st, v, h, surface, strength, now);
		// dripping wings after leaving the water
		if (now < st.dripUntil){
			double yaw = Math.toRadians(facing);
			double rx = Math.cos(yaw), rz = Math.sin(yaw);
			for (int i = 0; i < count(2); i++){
				double side = (RANDOM.nextDouble() - 0.5D) * 3.0D;
				world.spawnParticle("dripWater", entity.posX + rx * side, feet + 1.1D + RANDOM.nextDouble() * 0.7D, entity.posZ + rz * side, 0, 0, 0);
			}
		}
	}

	/** Skimming like a speedboat: two walls, spray on their crests, a rooster tail, a V of wake. */
	private static void boat(World world, Entity entity, State st, double[] v, double h, double surface, double strength, double now){
		double fx = v[0] / (h / 20.0D), fz = v[2] / (h / 20.0D);   // forward, unit
		double sx = -fz, sz = fx;                                 // to one side
		boolean lava = world.getBlock(MathHelper.floor_double(entity.posX), MathHelper.floor_double(surface - 0.5D),
				MathHelper.floor_double(entity.posZ)).getMaterial() == Material.lava;
		float[] colour = lava ? EMBER : waterColour(world, MathHelper.floor_double(entity.posX), MathHelper.floor_double(surface),
				MathHelper.floor_double(entity.posZ));
		// white foam on water; on lava, white-hot yellow
		float[] bright = lava ? SPARK : null;
		double y = surface + 0.05D, fast = Math.min(1.0D, h / 28.0D);
		// the wake the walls rise from
		Sample last = st.wake.peekLast();
		double step = last == null ? 0 : Math.sqrt((entity.posX - last.x) * (entity.posX - last.x) + (entity.posZ - last.z) * (entity.posZ - last.z));
		// a stutter of the game must not cut the wall in two
		boolean joined = last != null && last.lava == lava && now - last.born < 0.35D && step < 5.0D && Math.abs(surface - last.y) < 0.6D;
		st.wake.addLast(new Sample(entity.posX, surface, entity.posZ, fx, fz, wallHeight(strength, h) * (lava ? LAVA_HEIGHT : 1.0D),
				joined ? last.along + step : 0, now, joined, colour, lava));
		// drops torn off the crests of the walls
		for (Sample s : st.wake){
			double age = now - s.born;
			if (age < 0.08D || age > 0.40D || RANDOM.nextFloat() > 0.45F) continue;
			for (int side = -1; side <= 1; side += 2){
				int n = count(1 + RANDOM.nextInt(2));
				for (int i = 0; i < n; i++){
					double[] w = wall(0.65D + 0.35D * RANDOM.nextDouble(), age, s.tall);
					double ox = -s.fz * side, oz = s.fx * side;
					double push = 0.06D + 0.16D * RANDOM.nextDouble();
					drop(world, s.x + ox * w[0] - s.fx * w[2], s.y + w[1], s.z + oz * w[0] - s.fz * w[2],
							ox * push - s.fx * 0.05D, 0.08D + 0.30D * RANDOM.nextDouble() * strength, oz * push - s.fz * 0.05D,
							RANDOM.nextInt(3) == 0 ? s.colour : bright, 0.7F + RANDOM.nextFloat() * 0.7F);
				}
			}
		}
		// spray at the foot of the walls, right behind the player
		int foot = count((int)(2 + 4 * strength));
		for (int side = -1; side <= 1; side += 2)
			for (int i = 0; i < foot; i++){
				double back = 0.3D + RANDOM.nextDouble() * 1.2D, out = 0.4D + RANDOM.nextDouble() * 0.5D;
				double push = (0.12D + 0.25D * RANDOM.nextDouble()) * (0.5D + 0.5D * fast);
				drop(world, entity.posX - fx * back + sx * side * out, y, entity.posZ - fz * back + sz * side * out,
						sx * side * push - fx * 0.08D, (0.25D + 0.40D * RANDOM.nextDouble()) * strength, sz * side * push - fz * 0.08D,
						RANDOM.nextInt(3) == 0 ? colour : bright, 0.9F + RANDOM.nextFloat() * 0.6F);
			}
		// rooster tail: a plume thrown up behind
		int tail = count((int)(2 + 8 * strength * fast));
		for (int i = 0; i < tail; i++){
			double back = 1.2D + RANDOM.nextDouble() * 1.5D, lateral = (RANDOM.nextDouble() - 0.5D) * 0.6D;
			drop(world, entity.posX - fx * back + sx * lateral, y, entity.posZ - fz * back + sz * lateral,
					-fx * (0.05D + 0.15D * RANDOM.nextDouble()), (0.35D + 0.55D * RANDOM.nextDouble()) * strength * (0.6D + 0.4D * fast),
					-fz * (0.05D + 0.15D * RANDOM.nextDouble()), RANDOM.nextInt(3) == 0 ? colour : bright, 0.9F + RANDOM.nextFloat() * 0.7F);
		}
		if (lava){
			molten(world, entity, st, fx, fz, y, strength, now);
			return;
		}
		// the V of wake opening behind
		for (int k = 1; k <= 3; k++)
			for (int side = -1; side <= 1; side += 2)
				if (RANDOM.nextFloat() < 0.7F * strength)
					world.spawnParticle("wake", entity.posX - fx * k * 0.9D + sx * side * k * 0.45D, y, entity.posZ - fz * k * 0.9D + sz * side * k * 0.45D,
							sx * side * 0.05D, 0, sz * side * 0.05D);
		if (++st.skimSound >= 5){
			st.skimSound = 0;
			world.playSound(entity.posX, surface, entity.posZ, "game.player.swim", (float)(0.2D + 0.35D * strength),
					1.2F + RANDOM.nextFloat() * 0.3F, false);
		}
	}

	/** The extras of skimming lava: sparks spat from it and its walls, flames, smoke and the bubbling. */
	private static void molten(World world, Entity entity, State st, double fx, double fz, double y, double strength, double now){
		double sx = -fz, sz = fx;
		// a few spitting sparks (each one trails its own smoke, so not many)
		if (count(1) > 0 && RANDOM.nextFloat() < 0.6F * strength){
			double back = 0.5D + RANDOM.nextDouble() * 2.5D, side = (RANDOM.nextDouble() - 0.5D) * 3.0D;
			world.spawnParticle("lava", entity.posX - fx * back + sx * side, y, entity.posZ - fz * back + sz * side, 0, 0, 0);
		}
		for (Sample s : st.wake){
			double age = now - s.born;
			if (!s.lava || age < 0.10D || age > 0.50D || RANDOM.nextFloat() > 0.35F * strength + 0.05F) continue;
			int side = RANDOM.nextBoolean() ? 1 : -1;
			double[] w = wall(0.5D + 0.5D * RANDOM.nextDouble(), age, s.tall);
			double px = s.x - s.fz * side * w[0] - s.fx * w[2], pz = s.z + s.fx * side * w[0] - s.fz * w[2];
			if (count(1) > 0) world.spawnParticle("flame", px, s.y + w[1], pz, -s.fz * side * 0.04D, 0.03D + 0.05D * RANDOM.nextDouble(), s.fx * side * 0.04D);
		}
		if (count(1) > 0 && RANDOM.nextInt(4) == 0){
			double back = 3.0D + RANDOM.nextDouble() * 4.0D;
			world.spawnParticle("largesmoke", entity.posX - fx * back + (RANDOM.nextDouble() - 0.5D), y + 0.6D + RANDOM.nextDouble(),
					entity.posZ - fz * back + (RANDOM.nextDouble() - 0.5D), 0, 0.04D, 0);
		}
		if (++st.skimSound >= 4){
			st.skimSound = 0;
			world.playSound(entity.posX, y, entity.posZ, "liquid.lavapop", (float)(0.5D + 0.5D * strength), 0.8F + RANDOM.nextFloat() * 0.5F, false);
			if (RANDOM.nextInt(3) == 0)
				world.playSound(entity.posX, y, entity.posZ, "random.fizz", (float)(0.12D + 0.2D * strength), 0.7F + RANDOM.nextFloat() * 0.4F, false);
		}
	}

	/** Going in or bursting out: a crown of drops in the colour of the water, foam, bubbles going in. */
	private static void splash(World world, double x, double surface, double z, double speed, boolean entering, float[] colour){
		double strength = Math.min(1.0D, speed / 24.0D);
		int n = count((int)(30 + 60 * strength));
		for (int i = 0; i < n; i++){
			double a = RANDOM.nextDouble() * Math.PI * 2, r = 0.2D + RANDOM.nextDouble() * (0.5D + 0.9D * strength);
			double out = (0.06D + 0.22D * RANDOM.nextDouble()) * (0.5D + strength);
			drop(world, x + Math.cos(a) * r, surface + 0.1D, z + Math.sin(a) * r, Math.cos(a) * out,
					(0.25D + 0.55D * RANDOM.nextDouble()) * (0.6D + 0.6D * strength), Math.sin(a) * out,
					RANDOM.nextInt(4) == 0 ? null : colour, 1.3F + RANDOM.nextFloat());
		}
		// a column thrown straight up in the middle
		for (int i = 0; i < count((int)(6 + 14 * strength)); i++)
			drop(world, x + (RANDOM.nextDouble() - 0.5D) * 0.6D, surface + 0.1D, z + (RANDOM.nextDouble() - 0.5D) * 0.6D,
					(RANDOM.nextDouble() - 0.5D) * 0.08D, (0.6D + 0.5D * RANDOM.nextDouble()) * (0.5D + 0.6D * strength),
					(RANDOM.nextDouble() - 0.5D) * 0.08D, colour, 1.6F);
		if (entering)
			for (int i = 0; i < count(16); i++)
				world.spawnParticle("bubble", x + (RANDOM.nextDouble() - 0.5D), surface - 0.4D - RANDOM.nextDouble(), z + (RANDOM.nextDouble() - 0.5D), 0, -0.1D, 0);
		world.playSound(x, surface, z, entering ? "game.player.swim.splash" : "random.splash", (float)(0.5D + 0.5D * strength),
				entering ? 0.8F + RANDOM.nextFloat() * 0.2F : 1.1F + RANDOM.nextFloat() * 0.2F, false);
	}
}
