package am2.client.bolt;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.enums.SpellModifiers;
import am2.bosses.earth.EarthShow;
import am2.client.portal.PortalPhoto;
import am2.entities.EntitySpellEffect;
import am2.entities.EntitySpellProjectile;
import am2.spell.SpellUtils;
import am2.spell.components.StrikeForm;
import am2.spell.flight.FlightClient;
import am2.spell.modifiers.Colour;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The lightning of Lightning Strike as each shape shows it. What carries the spell (projectile, beam, zone, wall, wave)
 * is lightning while it is there, and the strike itself is a set of BoltEffect chosen by its StrikeForm. Everything is
 * lines and lights made here: no image is used.
 */
public final class BoltClient {
	private static final int MAX_EFFECTS = 160;
	private static final double FAR = 128.0D;

	private static final List<BoltEffect> EFFECTS = new ArrayList<BoltEffect>();
	private static final Map<Integer, Trail> TRAILS = new HashMap<Integer, Trail>();
	private static final List<EntitySpellEffect> HOLDERS = new ArrayList<EntitySpellEffect>();
	/** When each beam last hit, for its surge. */
	private static final Map<Integer, Double> SURGES = new HashMap<Integer, Double>();
	private static final BoltFrame FRAME = new BoltFrame();
	private static final Random RANDOM = new Random();
	private static World world;
	private static float partial;

	private BoltClient(){}

	/** The way a projectile came: its last places, the newest last. */
	private static final class Trail {
		EntitySpellProjectile entity;
		final List<double[]> places = new ArrayList<double[]>();
		float[] tint;
		boolean strike;
		double gone = -1.0D;
	}

	static double now(){
		return System.nanoTime() / 1.0E9D;
	}

	static double between(double before, double after){
		return before + (after - before) * partial;
	}

	public static void clearAll(){
		EFFECTS.clear();
		TRAILS.clear();
		HOLDERS.clear();
		SURGES.clear();
		BEAMS.clear();
		ARCS.clear();
		world = null;
	}

	/** Through whose eyes the player looks, in first person: nothing is drawn over them. */
	static boolean eyesOf(Entity entity){
		Minecraft mc = Minecraft.getMinecraft();
		return entity == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0;
	}

	/** Whether a projectile is lightning, so that its icon is not drawn. */
	public static boolean draws(EntitySpellProjectile entity){
		if (AMCore.config.NoGFX()) return false;
		Trail trail = TRAILS.get(entity.getEntityId());
		return trail != null ? trail.strike : StrikeForm.carriedBy(entity.getEffectStack());
	}

	private static float[] tint(ItemStack stack){
		int colour = -1;
		if (stack != null && stack.hasTagCompound()){
			for (int stage = 0, stages = Math.min(16, SpellUtils.instance.numStages(stack)); stage < stages; stage++){
				if (!SpellUtils.instance.modifierIsPresent(SpellModifiers.COLOR, stack, stage)) continue;
				int ordinal = 0;
				for (ISpellModifier mod : SpellUtils.instance.getModifiersForStage(stack, stage)){
					if (mod instanceof Colour) colour = (int)mod.getModifier(SpellModifiers.COLOR, null, null, null, SpellUtils.instance.getModifierMetadataFromStack(stack, mod, stage, ordinal++));
				}
				break;
			}
		}
		return BoltFrame.tint(colour);
	}

	// ---- strikes ------------------------------------------------------------------------------------------------

	private static BoltEffect add(BoltEffect effect, double delay, float[] tint){
		effect.born = now() + delay;
		effect.tint = tint;
		if (EFFECTS.size() < MAX_EFFECTS) EFFECTS.add(effect);
		return effect;
	}

	/** Lightning struck. The points are x, y, z and 1 when a creature is there. */
	public static void onStrike(byte form, double x, double y, double z, double radius, int count, int casterId, double[] origin, double[][] points, ItemStack stack){
		World world = Minecraft.getMinecraft().theWorld;
		if (world == null) return;
		if (points.length == 0) points = new double[][]{{x, y, z, 0}};
		double[] main = {points[0][0], points[0][1], points[0][2]};
		int tier = count >= 30 ? 4 : count >= 15 ? 3 : count >= 5 ? 2 : 1;
		double loud = tier == 4 ? 5.0D : tier == 3 ? 3.5D : tier == 2 ? 2.5D : 1.8D, pitch = tier == 4 ? 0.60D : tier == 3 ? 0.75D : tier == 2 ? 0.88D : 1.0D;
		if (AMCore.config.NoGFX()){
			thunder(world, main, loud, pitch, false);
			return;
		}
		if (stack != null && stack.stackSize < 1) stack.stackSize = 1;
		float[] tint = tint(stack);
		Entity caster = world.getEntityByID(casterId);
		switch (form){
		case StrikeForm.PROJECTILE:
			projectile(world, main, origin, loud, tint);
			break;
		case StrikeForm.BEAM:
			SURGES.put(casterId, now());
			add(new BoltEffect.Burst(raised(points[0]), 2.6D, 6, 0.0D, RANDOM), 0, tint);
			add(new BoltEffect.Ground(world, floor(world, main), 4.0D, 0.5D, 0.0D, RANDOM), 0, tint);
			thunder(world, main, 1.0D, 1.25D, false);
			break;
		case StrikeForm.TOUCH:
			double[] hand = hand(caster, origin);
			for (int i = 0; i < 3; i++) stroke(hand, jitter(raised(points[0]), i == 0 ? 0 : 0.5D), i == 0 ? 0.09D : 0.045D, 4, 0.26D, 3, 1, false, 0.03D * i, tint, i == 0 ? loud : 0, 1.15D, false);
			add(new BoltEffect.Burst(raised(points[0]), 2.2D, 7, BoltShapes.LEADER, RANDOM), 0, tint);
			add(new BoltEffect.Ground(world, floor(world, main), 4.0D, 0.7D, BoltShapes.LEADER, RANDOM), 0, tint);
			break;
		case StrikeForm.CHAIN:
			chain(world, hand(caster, origin), points, loud, tint);
			break;
		case StrikeForm.RUNE:
			rune(world, main, loud, tint);
			break;
		case StrikeForm.WALL:
			for (int i = 0; i < points.length; i++){
				double[] end = raised(points[i]), start = wall(end);
				for (int k = 0; k < 2; k++) stroke(new double[]{start[0], start[1] + 0.6D + 1.4D * k, start[2]}, end, k == 0 ? 0.08D : 0.05D, 4, 0.24D, 3, 1, false, 0.04D * k, tint, i + k == 0 ? 1.2D : 0, 1.3D, false);
				add(new BoltEffect.Burst(end, 1.8D, 5, BoltShapes.LEADER, RANDOM), 0, tint);
			}
			break;
		default:
			sky(world, form, main, points, radius, tier, loud, pitch, tint);
		}
		for (Object o : world.getEntitiesWithinAABB(net.minecraft.entity.EntityLivingBase.class, net.minecraft.util.AxisAlignedBB.getBoundingBox(x - radius - 1, y - 6, z - radius - 1, x + radius + 1, y + 16, z + radius + 1))){
			Entity e = (Entity)o;
			for (double[] p : points){
				if (p[3] > 0 && e.getDistanceSq(p[0], p[1], p[2]) < 2.25D){
					add(new BoltEffect.Body(e, BoltShapes.LEADER, 1.1D, RANDOM), 0, tint);
					break;
				}
			}
		}
	}

	/** From the clouds: one bolt for each point, the main one first and the rest rolling over the area after it. */
	private static void sky(World world, byte form, double[] main, double[][] points, double radius, int tier, double loud, double pitch, float[] tint){
		boolean area = form == StrikeForm.AOE || form == StrikeForm.ZONE || form == StrikeForm.WAVE;
		int bolts = Math.min(points.length, area ? tier == 4 ? 12 : tier == 3 ? 8 : tier == 2 ? 5 : 3 : 1);
		if (AMCore.config.LowGFX()) bolts = Math.min(bolts, 5);
		double spread = form == StrikeForm.ZONE ? 1.05D : form == StrikeForm.WAVE ? 0.18D : 0.60D;
		for (int i = 0; i < bolts; i++){
			double[] to = {points[i][0], points[i][1], points[i][2]};
			double delay = i == 0 ? 0 : spread * (i - 0.4D + 0.8D * RANDOM.nextDouble()) / Math.max(1, bolts - 1);
			boolean first = i == 0;
			// one that must be seen from afar, the others thinner
			double half = first ? 0.085D + 0.022D * tier : 0.060D + 0.010D * tier;
			fall(world, to, half, first ? 7 : 6, first ? 13 : 6, first ? 2 : 1, delay, tint, first ? loud : i % 3 == 0 ? loud * 0.6D : 0, first ? pitch : pitch * (1.0D + 0.25D * RANDOM.nextDouble()), first || i % 3 == 0);
			add(new BoltEffect.Ground(world, floor(world, to), first ? Math.max(2.5D, Math.min(6.0D, radius)) : 2.0D, first ? 0.6D + 0.2D * tier : 0.35D, BoltShapes.LEADER, RANDOM), delay, tint);
		}
	}

	private static void fall(World world, double[] to, double half, int levels, int forks, int depth, double delay, float[] tint, double loud, double pitch, boolean flash){
		double top = BoltEffect.ceiling(world, to[0], to[1], to[2], 46), high = top - to[1];
		if (high < 3.5D){
			// no room to fall: it bursts where it is
			add(new BoltEffect.Burst(new double[]{to[0], to[1] + 0.8D, to[2]}, 2.5D, 7, BoltShapes.LEADER, RANDOM), delay, tint);
			thunder(world, to, loud, pitch, false);
			return;
		}
		boolean open = high > 44;
		double lean = open ? 9.0D : Math.min(2.0D, high * 0.15D);
		double[] from = {to[0] + (RANDOM.nextDouble() * 2 - 1) * lean, top, to[2] + (RANDOM.nextDouble() * 2 - 1) * lean};
		stroke(from, to, half, levels, 0.19D, forks, depth, open, delay, tint, loud, pitch, flash && open);
	}

	private static void stroke(double[] from, double[] to, double half, int levels, double rough, int forks, int depth, boolean open, double delay, float[] tint, double loud, double pitch, boolean flash){
		BoltEffect.Stroke s = new BoltEffect.Stroke(from, to, half, levels, rough, forks, depth, open, RANDOM);
		s.loud = loud;
		s.pitch = pitch;
		s.flash = flash;
		add(s, delay, tint);
	}

	/** The projectile was the leader: its way lights up again from the end, and the charge bursts where it hit. */
	private static void projectile(World world, double[] at, double[] origin, double loud, float[] tint){
		Trail best = null;
		double near = 36.0D;
		for (Trail trail : TRAILS.values()){
			if (!trail.strike || trail.places.isEmpty()) continue;
			double[] p = trail.places.get(trail.places.size() - 1);
			double d = (p[0] - at[0]) * (p[0] - at[0]) + (p[1] - at[1]) * (p[1] - at[1]) + (p[2] - at[2]) * (p[2] - at[2]);
			if (d < near){
				near = d;
				best = trail;
			}
		}
		double[] end = {at[0], at[1] + 0.35D, at[2]};
		List<double[]> way = new ArrayList<double[]>();
		if (best != null){
			for (double[] p : best.places) way.add(p);
			double[] last = way.get(way.size() - 1);
			end = new double[]{last[0], last[1], last[2]};
		}else {
			way.add(origin);
			way.add(end);
		}
		java.util.Collections.reverse(way);
		add(new BoltEffect.Return(joined(way, 0.20D, new Random(at.hashCode()))), 0, tint);
		add(new BoltEffect.Burst(end, 4.0D, 13, 0.0D, RANDOM), 0, tint);
		add(new BoltEffect.Ground(world, floor(world, new double[]{at[0], at[1], at[2]}), 4.0D, 0.9D, 0.03D, RANDOM), 0, tint);
		thunder(world, at, loud, 1.1D, false);
	}

	/** From one to the next, each jump after the one before. */
	private static void chain(World world, double[] from, double[][] points, double loud, float[] tint){
		double[] before = from;
		for (int i = 0; i < points.length; i++){
			double[] to = raised(points[i]);
			double delay = 0.09D * i;
			stroke(before, to, 0.10D, 5, 0.20D, 4, 1, false, delay, tint, i == 0 ? loud : 1.0D, 1.1D + 0.09D * i, false);
			stroke(before, jitter(to, 0.4D), 0.045D, 4, 0.30D, 2, 1, false, delay + 0.05D, tint, 0, 1, false);
			add(new BoltEffect.Burst(to, 1.5D, 5, BoltShapes.LEADER, RANDOM), delay, tint);
			before = to;
		}
	}

	/** Out of the ground and up: the rune was the charge. */
	private static void rune(World world, double[] at, double loud, float[] tint){
		double[] foot = floor(world, at);
		double top = Math.min(foot[1] + 26.0D, BoltEffect.ceiling(world, foot[0], foot[1], foot[2], 46));
		stroke(foot, new double[]{foot[0] + RANDOM.nextDouble() * 3 - 1.5D, top, foot[2] + RANDOM.nextDouble() * 3 - 1.5D}, 0.11D, 7, 0.18D, 11, 2, false, 0, tint, loud, 0.95D, true);
		for (int i = 0; i < 4; i++){
			double angle = Math.PI / 2 * (i + RANDOM.nextDouble() * 0.7D), far = 1.5D + 2.0D * RANDOM.nextDouble();
			stroke(foot, new double[]{foot[0] + Math.cos(angle) * far, Math.min(top, foot[1] + 4.0D + 4.0D * RANDOM.nextDouble()), foot[2] + Math.sin(angle) * far}, 0.06D, 4, 0.22D, 3, 1, false, 0.04D * i, tint, 0, 1, false);
		}
		add(new BoltEffect.Ground(world, foot, 4.0D, 1.0D, 0.02D, RANDOM), 0, tint);
	}

	/** The place of a strike as high as the chest of the creature there, or just over the block. */
	private static double[] raised(double[] point){
		return new double[]{point[0], point[1] + (point[3] > 0 ? 1.0D : 0.15D), point[2]};
	}

	private static double[] jitter(double[] p, double most){
		return new double[]{p[0] + (RANDOM.nextDouble() * 2 - 1) * most, p[1] + (RANDOM.nextDouble() * 2 - 1) * most, p[2] + (RANDOM.nextDouble() * 2 - 1) * most};
	}

	private static double[] floor(World world, double[] p){
		return new double[]{p[0], EarthShow.ground(world, p[0], p[1] + 0.2D, p[2], 2, 5) + 0.02D, p[2]};
	}

	/** The right hand of whoever cast it. */
	private static double[] hand(Entity caster, double[] eyes){
		if (!(caster instanceof net.minecraft.entity.EntityLivingBase)) return new double[]{eyes[0], eyes[1] - 0.4D, eyes[2]};
		double yaw = Math.toRadians(caster.rotationYaw), c = Math.cos(yaw), s = Math.sin(yaw), y = caster.boundingBox.minY + caster.height * 0.72D;
		return new double[]{caster.posX - c * 0.42D - s * 0.55D, y, caster.posZ - s * 0.42D + c * 0.55D};
	}

	/** The nearest point of the nearest wall of lightning. */
	private static double[] wall(double[] to){
		double[] best = {to[0], to[1] - 1.0D, to[2]};
		double near = 9.0D;
		for (EntitySpellEffect e : HOLDERS){
			if (e.isDead || !e.isWall()) continue;
			double yaw = Math.toRadians(e.rotationYaw), dx = Math.cos(yaw), dz = Math.sin(yaw), r = e.getRadius();
			double along = Math.max(-r, Math.min(r, (to[0] - e.posX) * dx + (to[2] - e.posZ) * dz)), x = e.posX + dx * along, z = e.posZ + dz * along;
			double d = (x - to[0]) * (x - to[0]) + (z - to[2]) * (z - to[2]);
			if (d < near){
				near = d;
				best = new double[]{x, e.posY, z};
			}
		}
		return best;
	}

	static void thunder(World world, double[] at, double loud, double pitch, boolean flash){
		if (loud > 0){
			world.playSound(at[0], at[1], at[2], "ambient.weather.thunder", (float)loud, (float)pitch, false);
			world.playSound(at[0], at[1], at[2], "random.explode", (float)Math.min(1.6D, loud * 0.5D), (float)(1.5D * pitch), false);
			Entity eye = Minecraft.getMinecraft().renderViewEntity;
			if (eye != null && !AMCore.config.NoGFX()){
				double d = eye.getDistance(at[0], at[1], at[2]), near = 1.0D - d / (12.0D + 6.0D * loud);
				if (near > 0) FlightClient.shake(Math.min(0.45D, 0.12D * loud) * near);
			}
		}
		// the sky and the land light up, as with the lightning of a storm
		if (flash && AMCore.config.slashImpactFrames()) world.lastLightningBolt = 2;
	}

	/** Pieces and smoke of the block that was struck. */
	static void dust(World world, double[] at, double power){
		int x = MathHelper.floor_double(at[0]), y = MathHelper.floor_double(at[1] - 0.1D), z = MathHelper.floor_double(at[2]);
		Block block = world.getBlock(x, y, z);
		if (!block.getMaterial().blocksMovement()) return;
		String name = "blockcrack_" + Block.getIdFromBlock(block) + "_" + world.getBlockMetadata(x, y, z);
		for (int i = 0, n = (int)(6 + 14 * power); i < n; i++){
			double a = RANDOM.nextDouble() * Math.PI * 2, v = 0.10D + 0.25D * RANDOM.nextDouble();
			world.spawnParticle(name, at[0], at[1] + 0.2D, at[2], Math.cos(a) * v, 0.2D + 0.3D * RANDOM.nextDouble(), Math.sin(a) * v);
			if (i % 4 == 0) world.spawnParticle("smoke", at[0] + Math.cos(a) * 0.4D, at[1] + 0.1D, at[2] + Math.sin(a) * 0.4D, 0, 0.03D, 0);
		}
	}

	// ---- what carries the spell ---------------------------------------------------------------------------------

	public static void onClientTick(Minecraft mc){
		if (mc.theWorld != world){
			clearAll();
			world = mc.theWorld;
		}
		if (world == null || mc.isGamePaused()) return;
		double now = now();
		for (int i = 0; i < EFFECTS.size(); i++) EFFECTS.get(i).tick(world, now - EFFECTS.get(i).born);
		HOLDERS.clear();
		if (AMCore.config.NoGFX()){
			EFFECTS.clear();
			TRAILS.clear();
			return;
		}
		for (Object o : world.loadedEntityList){
			if (o instanceof EntitySpellEffect){
				EntitySpellEffect e = (EntitySpellEffect)o;
				if (!e.isDead && (e.isZone() || e.isWall() || e.isWave()) && e.carriesStrike()) HOLDERS.add(e);
			}else if (o instanceof EntitySpellProjectile){
				follow((EntitySpellProjectile)o, now);
			}
		}
		for (Iterator<Trail> it = TRAILS.values().iterator(); it.hasNext(); ){
			Trail trail = it.next();
			if (trail.gone < 0 && (trail.entity.isDead || world.getEntityByID(trail.entity.getEntityId()) != trail.entity)) trail.gone = now;
			if (trail.gone >= 0 && now - trail.gone > 0.4D) it.remove();
		}
		for (Iterator<Double> it = SURGES.values().iterator(); it.hasNext(); ) if (now - it.next() > 1.0D) it.remove();
	}

	private static void follow(EntitySpellProjectile e, double now){
		Trail trail = TRAILS.get(e.getEntityId());
		if (trail == null || trail.entity != e){
			ItemStack stack = e.getEffectStack();
			if (stack == null) return;
			trail = new Trail();
			trail.entity = e;
			trail.strike = StrikeForm.carriedBy(stack);
			trail.tint = tint(stack);
			TRAILS.put(e.getEntityId(), trail);
			if (trail.strike) trail.places.add(new double[]{e.prevPosX, e.prevPosY + 0.1D, e.prevPosZ, now - 0.05D});
		}
		if (!trail.strike || e.isDead) return;
		double[] last = trail.places.get(trail.places.size() - 1);
		if (e.getDistanceSq(last[0], last[1] - 0.1D, last[2]) > 0.04D) trail.places.add(new double[]{e.posX, e.posY + 0.1D, e.posZ, now});
		if (trail.places.size() > 60) trail.places.remove(0);
	}

	/** One crooked line through places. */
	private static double[] joined(List<double[]> way, double rough, Random random){
		double[] out = new double[((way.size() - 1) * 4 + 1) * 3];
		for (int i = 0; i + 1 < way.size(); i++){
			double[] a = way.get(i), b = way.get(i + 1);
			System.arraycopy(BoltShapes.crooked(a[0], a[1], a[2], b[0], b[1], b[2], 2, rough, random), 0, out, i * 12, 15);
		}
		return out;
	}

	/** The same random numbers for a while: rate times a second a line gets another shape. */
	private static Random flicker(long what, double rate){
		return new Random((what * 0x9E3779B97F4A7C15L) ^ (long)Math.floor(FRAME.time * rate + (what * 7919L & 1023L) / 1024.0D) * 0x632BE59BD9B4E019L);
	}

	private static void projectile(BoltFrame f, Trail trail){
		EntitySpellProjectile e = trail.entity;
		if (trail.gone >= 0 || trail.places.size() < 1) return;
		double x = between(e.lastTickPosX, e.posX), y = between(e.lastTickPosY, e.posY) + 0.1D, z = between(e.lastTickPosZ, e.posZ);
		int id = e.getEntityId();
		List<double[]> way = new ArrayList<double[]>();
		way.add(new double[]{x, y, z});
		double length = 0;
		for (int i = trail.places.size() - 1; i >= 0 && length < 13.0D; i--){
			double[] p = trail.places.get(i), q = way.get(way.size() - 1);
			double d = BoltEffect.distance(p, q);
			// the newest place is ahead of what is drawn
			if (way.size() == 1 && (p[0] - x) * (e.posX - e.lastTickPosX) + (p[1] - y) * (e.posY - e.lastTickPosY) + (p[2] - z) * (e.posZ - e.lastTickPosZ) > 0) continue;
			if (d < 0.05D) continue;
			way.add(p);
			length += d;
		}
		float[] tint = trail.tint;
		if (way.size() > 1){
			for (int k = 0; k < (f.low ? 1 : 3); k++){
				Random random = flicker(id * 5L + k, 22.0D - 4 * k);
				double[] line = joined(way, k == 0 ? 0.22D : 0.55D, random);
				f.line(line, 1.0D, k == 0 ? 0.10D : 0.035D, 0.012D, k == 0 ? 1.0D : 0.8D, 0.0D, tint);
				// branches thrown back from the bolt
				if (k == 0) for (int i = 0; i < 5; i++){
					int at = random.nextInt(Math.max(1, line.length / 3 * 2 / 3)) * 3;
					double[] back = way.get(Math.min(way.size() - 1, 1));
					double dx = (back[0] - x), dy = (back[1] - y), dz = (back[2] - z), d = Math.max(0.1D, Math.sqrt(dx * dx + dy * dy + dz * dz)), reach = 0.7D + 1.5D * random.nextDouble();
					double[] arm = BoltShapes.crooked(line[at], line[at + 1], line[at + 2], line[at] + (dx / d + random.nextDouble() * 1.6D - 0.8D) * reach, line[at + 1] + (dy / d + random.nextDouble() * 1.6D - 0.8D) * reach, line[at + 2] + (dz / d + random.nextDouble() * 1.6D - 0.8D) * reach, 3, 0.25D, random);
					f.line(arm, 1.0D, 0.035D, 0.006D, 0.85D, 0.1D, tint);
				}
			}
		}
		// the head: a knot of short arcs around a white point
		for (int i = 0; i < (f.low ? 3 : 7); i++){
			Random random = flicker(id * 31L + i, 26.0D);
			double a = random.nextDouble() * Math.PI * 2, up = random.nextDouble() * 2 - 1, s = Math.sqrt(1 - up * up), r = 0.35D + 0.55D * random.nextDouble();
			f.line(BoltShapes.crooked(x, y, z, x + Math.cos(a) * s * r, y + up * r, z + Math.sin(a) * s * r, 3, 0.35D, random), 1.0D, 0.030D, 0.008D, 1.0D, 0.1D, tint);
		}
		f.light(x, y, z, 1.5D, tint, 2, 0.75D);
		f.light(x, y, z, 0.75D, tint, 1, 0.9D);
		f.light(x, y, z, 0.32D, tint, 0, 1.0D);
		ground(f, x, y, z, 4.0D, id, 2, tint);
	}

	/** Arcs from a point in the air to the floor under it, when there is one that near. */
	private static void ground(BoltFrame f, double x, double y, double z, double most, long what, int count, float[] tint){
		for (int i = 0; i < count; i++){
			Random random = flicker(what * 13L + i, 13.0D);
			if (random.nextInt(3) == 0) continue;
			double gx = x + random.nextDouble() * 3 - 1.5D, gz = z + random.nextDouble() * 3 - 1.5D, gy = EarthShow.ground(world, gx, y, gz, 1, (int)most + 1) + 0.05D;
			if (gy > y || y - gy > most || y - gy < 0.1D) continue;
			f.line(BoltShapes.crooked(x, y, z, gx, gy, gz, 4, 0.22D, random), 1.0D, 0.030D, 0.018D, 0.85D, 0.7D, tint);
			f.pool(gx, gy, gz, 0.6D, tint, 1, 0.5D);
		}
	}

	/** A beam: a channel held open from the hand to where it hits. Called by AnimeBeamVFX, which knows both ends. */
	public static void beam(int casterId, double sx, double sy, double sz, double ex, double ey, double ez, float alpha, boolean firstPerson, int colour){
		BEAMS.add(new double[]{casterId, sx, sy, sz, ex, ey, ez, alpha, firstPerson ? 1 : 0, colour});
	}

	private static final List<double[]> BEAMS = new ArrayList<double[]>();

	private static void beam(BoltFrame f, double[] b){
		int id = (int)b[0];
		float[] tint = BoltFrame.tint((int)b[9]);
		double dx = b[4] - b[1], dy = b[5] - b[2], dz = b[6] - b[3], length = Math.sqrt(dx * dx + dy * dy + dz * dz), a = b[7];
		Double hit = SURGES.get(id);
		double surge = hit == null ? 0 : Math.exp(-(f.time - hit) / 0.12D);
		// near the eyes it has to be thin, or it covers the view
		double near = b[8] > 0 ? 0.16D : 0.8D, half = 0.075D + 0.075D * surge;
		int levels = length > 20 ? 6 : length > 7 ? 5 : 4;
		double rough = Math.min(0.13D, 0.9D / Math.max(4.0D, length));
		for (int k = 0; k < (f.low ? 2 : 4); k++){
			Random random = flicker(id * 17L + k, k == 0 ? 15.0D : 21.0D);
			double loose = k == 0 ? 1.0D : 1.7D;
			double[] p = BoltShapes.crooked(b[1], b[2], b[3], b[4], b[5], b[6], levels, rough * loose, random);
			double w = k == 0 ? half : 0.028D + 0.03D * surge;
			f.line(p, 1.0D, w * near, w, a * (k == 0 ? 1.0D : 0.75D), a * (k == 0 ? 1.0D : 0.75D), tint);
			if (k == 0) for (int i = 0; i < (int)Math.min(9, 2 + length / 3); i++){
				int at = (2 + random.nextInt(p.length / 3 - 2)) * 3, back = at - 6;
				if (b[8] > 0 && at < p.length / 5) continue;
				double reach = 0.5D + 1.3D * random.nextDouble(), ux = dx / length, uy = dy / length, uz = dz / length;
				double[] arm = BoltShapes.crooked(p[at], p[at + 1], p[at + 2], p[at] + (ux + random.nextDouble() * 2 - 1) * reach, p[at + 1] + (uy + random.nextDouble() * 2 - 1) * reach, p[at + 2] + (uz + random.nextDouble() * 2 - 1) * reach, 3, 0.24D, random);
				f.line(arm, 1.0D, 0.028D, 0.006D, a * 0.85D, 0.1D * a, tint);
			}
		}
		if (b[8] == 0) f.light(b[1], b[2], b[3], 0.55D, tint, 1, 0.8D * a);
		f.light(b[4], b[5], b[6], 1.6D + 2.2D * surge, tint, 2, 0.7D * a);
		f.light(b[4], b[5], b[6], 0.6D + 0.9D * surge, tint, 0, 0.9D * a);
		for (int i = 0; i < 6; i++){
			Random random = flicker(id * 41L + i, 18.0D);
			double r = 0.5D + 1.1D * random.nextDouble();
			f.line(BoltShapes.crooked(b[4], b[5], b[6], b[4] + (random.nextDouble() * 2 - 1) * r, b[5] + (random.nextDouble() * 1.4D - 0.3D) * r, b[6] + (random.nextDouble() * 2 - 1) * r, 3, 0.3D, random), 1.0D, 0.030D, 0.006D, a, 0.1D * a, tint);
		}
	}

	private static void holder(BoltFrame f, EntitySpellEffect e){
		double x = between(e.lastTickPosX, e.posX), y = between(e.lastTickPosY, e.posY), z = between(e.lastTickPosZ, e.posZ);
		double age = (e.ticksExisted + partial) / 20.0D, shown = BoltShapes.clamp(age / 0.25D);
		float[] tint = BoltFrame.tint(e.getSpellColor());
		if (e.isZone()) zone(f, e, x, y, z, shown * BoltShapes.clamp((e.getTicksToExist() / 20.0D - age) / 0.5D), tint);
		else curtain(f, e, x, y, z, shown, tint);
	}

	/** The air of a zone is charged: arcs run on its ground and rise from it, more and more until it strikes. */
	private static void zone(BoltFrame f, EntitySpellEffect e, double x, double y, double z, double shown, float[] tint){
		double r = e.getRadius(), charge = ((e.ticksExisted + partial) % 30.0D) / 30.0D;
		int id = e.getEntityId(), arcs = (int)Math.min(f.low ? 5 : 16, 4 + r * 2);
		for (int i = 0; i < arcs; i++){
			Random random = flicker(id * 53L + i, 7.0D + 3 * (i % 3));
			if (random.nextDouble() > 0.45D + 0.5D * charge) continue;
			double a = random.nextDouble() * Math.PI * 2, d = r * Math.sqrt(random.nextDouble()), ax = x + Math.cos(a) * d, az = z + Math.sin(a) * d;
			double b = random.nextDouble() * Math.PI * 2, reach = 0.8D + 1.6D * random.nextDouble(), bx = ax + Math.cos(b) * reach, bz = az + Math.sin(b) * reach;
			double ay = EarthShow.ground(world, ax, y + 0.3D, az, 2, 3) + 0.06D, by = EarthShow.ground(world, bx, y + 0.3D, bz, 2, 3) + 0.06D;
			double mx = (ax + bx) / 2, mz = (az + bz) / 2, my = Math.max(ay, by) + (i % 3 == 0 ? 0.9D + 1.6D * charge : 0.25D) * random.nextDouble();
			double[] one = BoltShapes.crooked(ax, ay, az, mx, my, mz, 3, 0.22D, random), two = BoltShapes.crooked(mx, my, mz, bx, by, bz, 3, 0.22D, random), p = new double[51];
			System.arraycopy(one, 0, p, 0, 27);
			System.arraycopy(two, 0, p, 24, 27);
			f.line(p, 1.0D, 0.030D, 0.024D, shown, shown, tint);
			f.pool(ax, ay, az, 0.5D, tint, 1, 0.4D * shown);
		}
		// streamers: thin lines that reach up from the ground just before the strike
		if (charge > 0.45D) for (int i = 0; i < (f.low ? 2 : 6); i++){
			Random random = flicker(id * 71L + i, 5.0D);
			double a = random.nextDouble() * Math.PI * 2, d = r * Math.sqrt(random.nextDouble()), ax = x + Math.cos(a) * d, az = z + Math.sin(a) * d, ay = EarthShow.ground(world, ax, y + 0.3D, az, 2, 3) + 0.05D;
			double high = (1.0D + 3.0D * random.nextDouble()) * (charge - 0.35D) * 1.5D;
			f.line(BoltShapes.crooked(ax, ay, az, ax + random.nextDouble() - 0.5D, ay + high, az + random.nextDouble() - 0.5D, 4, 0.16D, random), 1.0D, 0.026D, 0.006D, 0.9D * shown, 0.0D, tint);
		}
		// the edge of the zone, so that one knows where not to stand
		int parts = Math.max(6, (int)Math.round(r * 2.2D));
		for (int i = 0; i < parts; i++){
			Random random = flicker(id * 97L + i, 10.0D);
			double a0 = Math.PI * 2 * i / parts, a1 = Math.PI * 2 * (i + 1) / parts, ax = x + Math.cos(a0) * r, az = z + Math.sin(a0) * r, bx = x + Math.cos(a1) * r, bz = z + Math.sin(a1) * r;
			double ay = EarthShow.ground(world, ax, y + 0.3D, az, 2, 3) + 0.08D, by = EarthShow.ground(world, bx, y + 0.3D, bz, 2, 3) + 0.08D;
			f.line(BoltShapes.crooked(ax, ay, az, bx, by, bz, 3, 0.14D, random), 1.0D, 0.026D, 0.026D, 0.75D * shown, 0.75D * shown, tint);
		}
		f.pool(x, y + 0.05D, z, r * 1.2D, tint, 2, (0.18D + 0.22D * charge) * shown);
	}

	/** A wall stands: posts of lightning with arcs between them. A wave runs: they lean back and drag arcs behind. */
	private static void curtain(BoltFrame f, EntitySpellEffect e, double x, double y, double z, double shown, float[] tint){
		boolean wave = e.isWave();
		double yaw = Math.toRadians(e.rotationYaw), dx = Math.cos(yaw), dz = Math.sin(yaw), fx = -dz, fz = dx, r = Math.max(1.0D, e.getRadius());
		int id = e.getEntityId(), posts = (int)Math.max(3, Math.min(f.low ? 7 : 17, Math.round(r * (wave ? 2.4D : 1.4D)) + 1));
		double[][] tops = new double[posts][], feet = new double[posts][];
		for (int i = 0; i < posts; i++){
			Random random = flicker(id * 59L + i, wave ? 15.0D : 10.0D);
			double along = -r + 2 * r * i / (posts - 1), px = x + dx * along, pz = z + dz * along, foot = EarthShow.ground(world, px, y + 0.2D, pz, 2, 4) + 0.05D;
			double high = (wave ? 2.3D + 1.5D * random.nextDouble() : 2.7D) * shown, back = wave ? 0.5D + 0.5D * random.nextDouble() : 0.0D;
			feet[i] = new double[]{px, foot, pz};
			tops[i] = new double[]{px - fx * back + (random.nextDouble() - 0.5D) * 0.3D, foot + high, pz - fz * back + (random.nextDouble() - 0.5D) * 0.3D};
			List<BoltShapes.Strand> tree = new ArrayList<BoltShapes.Strand>();
			BoltShapes.tree(tree, tops[i][0], tops[i][1], tops[i][2], px, foot, pz, 4, 0.20D, f.low ? 0 : wave ? 2 : 1, 1, random);
			double a = 0.55D + 0.45D * random.nextDouble();
			BoltEffect.draw(f, tree, wave ? 0.065D : 0.055D, 1.0D, a, a * 0.8D, wave ? 0.35D : 1.0D, tint);
			f.pool(px, foot, pz, wave ? 1.3D : 0.9D, tint, 1, 0.45D * a);
			if (wave && !f.low){
				double far = 1.0D + 2.2D * random.nextDouble(), bx = px - fx * far + random.nextDouble() - 0.5D, bz = pz - fz * far + random.nextDouble() - 0.5D;
				f.line(BoltShapes.crooked(px, foot, pz, bx, EarthShow.ground(world, bx, y + 0.2D, bz, 2, 4) + 0.06D, bz, 4, 0.20D, random), 1.0D, 0.04D, 0.008D, 0.9D, 0.0D, tint);
			}
		}
		for (int i = 0; i + 1 < posts; i++){
			for (int k = 0; k < (f.low ? 1 : wave ? 2 : 3); k++){
				Random random = flicker(id * 83L + i * 5L + k, 14.0D);
				// a wall is a net: between two posts the arcs go straight or cross
				double u = wave ? k : random.nextDouble(), v = wave ? k : random.nextDouble();
				double[] a = feet[i], b = tops[i], c = feet[i + 1], d = tops[i + 1];
				f.line(BoltShapes.crooked(a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u, c[0] + (d[0] - c[0]) * v, c[1] + (d[1] - c[1]) * v, c[2] + (d[2] - c[2]) * v, 3, 0.20D, random), 1.0D, 0.030D, 0.030D, 0.9D * shown, 0.9D * shown, tint);
			}
		}
	}

	// ---- for other effects ----------------------------------------------------------------------------------------
	// Points are x, y, z in the world; colour is 0xRRGGBB or -1 for the blue-white of the spell. Client thread only.

	/** A bolt from the sky, or from the ceiling, that hits here after a delay in seconds, with thunder and burnt ground. Size 1 is that of one spell. */
	public static void skyBolt(double[] to, double size, double delay, int colour, double loud){
		World world = Minecraft.getMinecraft().theWorld;
		if (world == null || AMCore.config.NoGFX()) return;
		float[] tint = BoltFrame.tint(colour);
		fall(world, to, 0.107D * size, 7, 13, 2, delay, tint, loud, 1.0D / Math.max(1.0D, Math.sqrt(size)), true);
		add(new BoltEffect.Ground(world, floor(world, to), 2.5D * size, Math.min(1.4D, 0.8D * size), BoltShapes.LEADER, RANDOM), delay, tint);
	}

	/** One branched discharge between two points, which lives for BoltShapes.END seconds. Half is half of its width, in blocks. */
	public static void discharge(double[] from, double[] to, double half, int forks, double delay, int colour, double loud){
		if (AMCore.config.NoGFX()) return;
		stroke(from, to, half, 6, 0.20D, forks, 1, false, delay, BoltFrame.tint(colour), loud, 1.1D, false);
	}

	/** Arcs thrown out of a point in every direction, and a flash. */
	public static void burst(double[] at, double reach, int arms, double delay, int colour){
		if (!AMCore.config.NoGFX()) add(new BoltEffect.Burst(at, reach, arms, 0.0D, RANDOM), delay, BoltFrame.tint(colour));
	}

	/** Lightning running out over the floor under a point, which stays hot for a while. */
	public static void scar(double[] at, double reach, double power, double delay, int colour){
		World world = Minecraft.getMinecraft().theWorld;
		if (world != null && !AMCore.config.NoGFX()) add(new BoltEffect.Ground(world, floor(world, at), reach, power, 0.0D, RANDOM), delay, BoltFrame.tint(colour));
	}

	/** An arc for this frame only, to be asked for again in each one while it is held. The same seed keeps the same line until it flickers, rate times a second. */
	public static void arc(double[] from, double[] to, double half, double alpha, long seed, double rate, int colour){
		if (AMCore.config.NoGFX() || ARCS.size() >= 256) return;
		ARCS.add(new Arc(from, to, half, alpha, seed, rate, BoltFrame.tint(colour)));
	}

	private static final class Arc {
		final double[] from, to;
		final double half, alpha, rate;
		final long seed;
		final float[] tint;

		Arc(double[] from, double[] to, double half, double alpha, long seed, double rate, float[] tint){
			this.from = from;
			this.to = to;
			this.half = half;
			this.alpha = alpha;
			this.seed = seed;
			this.rate = rate;
			this.tint = tint;
		}
	}

	private static final List<Arc> ARCS = new ArrayList<Arc>();

	private static void arc(BoltFrame f, Arc a){
		double length = BoltEffect.distance(a.from, a.to);
		f.line(BoltShapes.crooked(a.from[0], a.from[1], a.from[2], a.to[0], a.to[1], a.to[2], length > 7 ? 5 : length > 2 ? 4 : 3, 0.20D, flicker(a.seed, a.rate)), 1.0D, a.half, a.half * 0.6D, a.alpha, a.alpha, a.tint);
	}

	public static void renderAll(float partialTicks){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || mc.renderViewEntity == null || mc.theWorld != world || AMCore.config.NoGFX()){
			BEAMS.clear();
			ARCS.clear();
			return;
		}
		if (EFFECTS.isEmpty() && HOLDERS.isEmpty() && TRAILS.isEmpty() && BEAMS.isEmpty() && ARCS.isEmpty()) return;
		partial = partialTicks;
		Entity view = mc.renderViewEntity;
		double x = between(view.lastTickPosX, view.posX), y = between(view.lastTickPosY, view.posY), z = between(view.lastTickPosZ, view.posZ), now = now();
		FRAME.begin(x, y, z, now, AMCore.config.LowGFX());
		boolean photo = PortalPhoto.capturing();
		for (Iterator<BoltEffect> it = EFFECTS.iterator(); it.hasNext(); ){
			BoltEffect e = it.next();
			double age = now - e.born;
			if (age >= e.life() && !photo) it.remove();
			else if (age >= 0) e.draw(FRAME, age);
		}
		for (Trail trail : TRAILS.values()) if (trail.strike && trail.entity.getDistanceSq(x, y, z) < FAR * FAR) projectile(FRAME, trail);
		for (EntitySpellEffect e : HOLDERS) if (!e.isDead && e.getDistanceSq(x, y, z) < FAR * FAR) holder(FRAME, e);
		for (double[] b : BEAMS) beam(FRAME, b);
		BEAMS.clear();
		for (Arc a : ARCS) arc(FRAME, a);
		ARCS.clear();
		FRAME.draw();
	}
}
