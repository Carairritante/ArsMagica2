package am2.client.arsenal;

import am2.AMCore;
import am2.cinematics.client.GoldenPose;
import am2.cinematics.scene.Pose;
import am2.client.arsenal.ArsenalScene.Fake;
import am2.client.arsenal.ArsenalScene.Gate;
import am2.client.arsenal.ArsenalScene.Shot;
import am2.network.AMDataReader;
import am2.spell.arsenal.ArsenalRules;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the Arsenal of Kings: the gates, the swords that wait in them, the volleys and where they land. Nothing is
 * an entity: every frame, each gate and each sword is placed from the show's seed and its clock
 * ({@link ArsenalScene}). The server tells everyone near about a show (ARSENAL_SHOW); they all run it themselves.
 */
public final class ArsenalRenderer {
	static final ResourceLocation CLOUD = light("nuvem"), FISSURE = light("fenda"), GATE = light("portao"), GLOW = light("brilho"), STAR = light("estrela"),
			WAVE = light("onda"), STREAK = light("risco"), ABYSS = light("abismo");
	static final double[] GOLD = {255, 190, 70}, PALE = {255, 236, 170}, EMBER = {255, 120, 40}, WHITE = {255, 255, 255};
	/** Most shows drawn at once. */
	private static final int MAX_SHOWS = 3;
	/** Seconds a show may wait for the caster to let go before it is given up (the server tells when he stops). */
	private static final double WAIT_LIMIT = 300.0D;
	private static final double SQRT2 = Math.sqrt(2.0D);

	private static ResourceLocation light(String name){
		return new ResourceLocation("arsmagica2", "textures/misc/arsenal/luz_" + name + ".png");
	}

	/** One layer of a sword's icon, as the item atlas shows it. */
	static final class Layer {
		final float minU, maxU, minV, maxV, red, green, blue;
		final boolean blocks;
		final IIcon icon;
		/** The outline of the drawing, for the swords near enough to have a thickness, or null. */
		final ArsenalBlades.Outline outline;

		Layer(IIcon icon, int colour, boolean blocks){
			minU = icon.getMinU();
			maxU = icon.getMaxU();
			minV = icon.getMinV();
			maxV = icon.getMaxV();
			red = (colour >> 16 & 255) / 255.0F;
			green = (colour >> 8 & 255) / 255.0F;
			blue = (colour & 255) / 255.0F;
			this.blocks = blocks;
			this.icon = icon;
			outline = ArsenalBlades.outline(icon);
		}
	}

	static final class Show {
		final int casterId, dimension;
		final double ox, oy, oz, fx, fz, rx, rz;
		final ArsenalScene scene;
		final Layer[][] layers;
		/** The colour each sword's impact glows with, taken from its icon. */
		final double[][] tint;
		/** The element each sword strikes with ({@link am2.spell.arsenal.ArsenalRules}). */
		int[] element;
		/** The creatures the golden chains hold, since which tick and for how many. */
		int[] chained;
		int chainFrom, chainTicks;
		/** The boss every gate is turned on, or -1; with it the aimed point may be off to a side. */
		int focus = -1;
		double aimSide;
		volatile int ticks;
		int fireTick = -1, idle;
		volatile boolean fired;
		/** Let go before the 8 seconds: fewer gates and no giant. */
		volatile boolean quick;
		/** The swords in the ground wait for the end and go off together (not in the show of Orathion, whose rules are his own). */
		boolean burst;
		/** Where the giant is aimed, as the server says; what is drawn goes there softly. */
		double wantedSide, wantedDist = 65.0D;
		/** The ground where the giant fell: the crater it digs must not take the lights down with it. */
		double landed = Double.NaN;
		ArsenalDebris debris;
		/** The seal follows the caster up, above where they stood, and stays there when they come down. */
		double haloY = 3.0D;
		/** When it was told to stop, on the clock that never waits ({@link #anim}). */
		volatile double stopAt = -1.0D;
		/** Creatures in the field, in the scene's frame: x, y, z each. */
		double[] targets = new double[0];
		/** The Infinity Sword is among the swords: it is the giant one. How far ahead the caster aimed, and the radius it reaches. */
		boolean infinite;
		double aimDist = 65.0D, radius = ArsenalScene.INFINITY_RADIUS;
		/** Height of the ground at the aimed point, relative to where the caster stood. */
		double aimGround;
		/** Which of the show's sounds were played. */
		final ArsenalSounds.State sounds = new ArsenalSounds.State();

		Show(int casterId, int dimension, double ox, double oy, double oz, float yaw, ArsenalScene scene, Layer[][] layers, double[][] tint){
			this.casterId = casterId;
			this.dimension = dimension;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			double yawRad = Math.toRadians(yaw);
			fx = -Math.sin(yawRad);
			fz = Math.cos(yawRad);
			rx = Math.cos(yawRad);
			rz = Math.sin(yawRad);
			this.scene = scene;
			this.layers = layers;
			this.tint = tint;
		}

		double wx(double x, double z){
			return ox + x * rx + z * fx;
		}

		double wz(double x, double z){
			return oz + x * rz + z * fz;
		}

		/** The clock that always runs: the gates keep turning while they wait. */
		double anim(float partial){
			return (ticks + partial) / 20.0D;
		}

		/** Time on the show's timeline: it waits, ready, until the caster lets go of the button. */
		double time(float partial){
			double t = ArsenalScene.sequence(anim(partial), fired ? (ticks + partial - fireTick) / 20.0D : -1.0D);
			return infinite && burst && !quick ? ArsenalScene.withInfinity(t) : t;
		}

		/** Whether this gate takes part. */
		boolean uses(Gate gate){
			return gate.opens <= scene.limit;
		}

		/** When a sword in the ground is gone: it goes off, or in the old way comes apart after a while. */
		double gone(Shot shot){
			if (!burst) return shot.arrive + Math.min(ArsenalScene.STUCK, ArsenalScene.END - shot.arrive);
			double x = shot.tx - aimSide, z = shot.tz - aimDist;
			return Math.max(shot.arrive + 0.3D, (quick ? ArsenalScene.QUICK_BURST : ArsenalScene.IMPACT) + Math.sqrt(x * x + z * z) / ArsenalScene.BURST_SPEED);
		}
	}

	private static final List<Show> SHOWS = new java.util.concurrent.CopyOnWriteArrayList<Show>();

	public static boolean castingPose(int caster, int dimension, float partial, Pose.Key pose){
		Show current = null;
		for (Show show : SHOWS)
			if (show.casterId == caster && show.dimension == dimension) current = show;
		if (current == null) return false;
		double age = current.ticks + (double)partial;
		double release = current.fired ? age - current.fireTick :
				current.stopAt < 0 ? -1 : Math.max(0, age - current.stopAt * 20);
		if (release >= 21) return current.fired && !current.quick && current.burst && ArsenalPose.sentence(pose, current.time(partial));
		GoldenPose.arsenal(pose, age, release, current.fired);
		return pose.weight > .001;
	}

	/** ARSENAL_SHOW packet. */
	public static void onPacket(AMDataReader data){
		byte kind = data.getByte();
		int caster = data.getInt();
		// the aim comes ten times a second
		if (kind != 5) am2.LogHelper.info("Arsenal show packet %d for %d", (int)kind, caster);
		if (kind == 0){
			long seed = data.getLong();
			int dimension = data.getInt();
			double x = data.getDouble(), y = data.getDouble(), z = data.getDouble();
			float yaw = data.getFloat();
			int count = data.getInt();
			int[] ids = new int[count], metas = new int[count];
			NBTTagCompound[] looks = new NBTTagCompound[count];
			int[] elements = new int[count];
			for (int i = 0; i < count; i++){
				ids[i] = data.getInt();
				metas[i] = data.getInt();
				if (data.getBoolean()) looks[i] = data.getNBTTagCompound();
				elements[i] = data.getByte();
			}
			boolean infinite = data.getBoolean();
			float aimDist = data.getFloat(), radius = data.getFloat();
			boolean own = data.remaining() >= 8;
			double far = own ? data.getFloat() : ArsenalScene.OLD_FAR, side = own ? data.getFloat() : ArsenalScene.OLD_SIDE;
			Show running = find(caster);
			// the button held after the cast asks for another: the show that is raining goes on
			if (running != null && running.fired && running.time(0) < ArsenalScene.END) return;
			start(caster, seed, dimension, x, y, z, yaw, ids, metas, looks, elements, infinite, aimDist, radius, own, far, side);
		}else{
			Show show = find(caster);
			if (show == null) return;
			if (kind == 5){
				show.wantedSide = data.getFloat();
				show.wantedDist = data.getFloat();
			}else if (kind == 4){
				show.focus = data.getInt();
				show.aimSide = show.wantedSide = data.getFloat();
				show.aimDist = show.wantedDist = data.getFloat();
				if (Minecraft.getMinecraft().theWorld != null) gather(Minecraft.getMinecraft().theWorld, show);
			}else if (kind == 3){
				show.chainTicks = data.getInt();
				int[] chained = new int[data.getInt()];
				for (int i = 0; i < chained.length; i++) chained[i] = data.getInt();
				show.chained = chained;
				show.chainFrom = show.ticks;
			}else if (kind == 1){
				if (show.fired) return;
				double power = data.remaining() >= 4 ? data.getFloat() : 1.0D;
				if (power < 1.0D){
					show.quick = true;
					show.scene.limit = show.anim(0);
				}
				show.fireTick = show.ticks;
				show.fired = true;
				if (isLocal(show)) ArsenalCamera.end(Minecraft.getMinecraft());
			}else if (!show.fired){
				stop(show);
			}
		}
	}

	private static Show find(int caster){
		for (Show show : SHOWS)
			if (show.casterId == caster && show.stopAt < 0) return show;
		return null;
	}

	private static boolean isLocal(Show show){
		EntityPlayer me = Minecraft.getMinecraft().thePlayer;
		return me != null && me.getEntityId() == show.casterId;
	}

	private static void stop(Show show){
		am2.LogHelper.info("Arsenal show stops at tick %d (fired %b)", show.ticks, show.fired);
		if (show.stopAt < 0) show.stopAt = show.anim(0);
		if (isLocal(show)) ArsenalCamera.end(Minecraft.getMinecraft());
	}

	private static void start(int caster, long seed, int dimension, double x, double y, double z, float yaw, int[] ids, int[] metas, NBTTagCompound[] looks, int[] elements, boolean infinite, float aimDist,
			float radius, boolean own, double far, double side){
		Show old = find(caster);
		if (old != null) SHOWS.remove(old);
		if (SHOWS.size() >= MAX_SHOWS) SHOWS.remove(0);
		Layer[][] layers = new Layer[ids.length][];
		double[][] tint = new double[ids.length][];
		for (int i = 0; i < ids.length; i++){
			layers[i] = layersOf(Item.getItemById(ids[i]), metas[i], looks[i]);
			// a weapon drawn from its NBT has no icon of its own: take the colour of the head, the second layer
			IIcon blade = looks[i] != null ? layers[i][Math.min(1, layers[i].length - 1)].icon : null;
			tint[i] = averageColour(layers[i], Item.getItemById(ids[i]), metas[i], blade);
			// a sword that says nothing about its element takes it from the colour of its blade
			if (elements[i] == ArsenalRules.PLAIN && tint[i] != GOLD) elements[i] = ArsenalRules.elementByColour(tint[i][0], tint[i][1], tint[i][2]);
		}
		Show show = new Show(caster, dimension, x, y, z, yaw, new ArsenalScene(seed, ids.length, AMCore.config.arsenalQuality(), far, side), layers, tint);
		show.burst = own;
		show.element = elements;
		show.infinite = infinite;
		show.aimDist = show.wantedDist = aimDist;
		show.radius = radius;
		SHOWS.add(show);
		if (isLocal(show)) ArsenalCamera.begin(Minecraft.getMinecraft());
	}

	/** The layers of an item's icon, each with its colour: a sword of one piece has one. */
	private static Layer[] layersOf(Item item, int meta, NBTTagCompound look){
		if (item == null) item = net.minecraft.init.Items.iron_sword;
		List<Layer> found = new ArrayList<Layer>();
		try {
			ItemStack stack = new ItemStack(item, 1, meta);
			if (look != null) stack.setTagCompound(look);
			int passes = item.requiresMultipleRenderPasses() ? Math.max(1, item.getRenderPasses(meta)) : 1;
			for (int pass = 0; pass < passes; pass++){
				IIcon icon = item.getIcon(stack, pass);
				if (icon == null) icon = item.getIconFromDamageForRenderPass(meta, pass);
				if (icon == null) continue;
				found.add(new Layer(icon, item.getColorFromItemStack(stack, pass), item.getSpriteNumber() == 0));
			}
		} catch (Throwable e){
			am2.LogHelper.warn("Arsenal: cannot read the icon of %s: %s", String.valueOf(item), e.toString());
		}
		if (found.isEmpty()){
			IIcon icon = net.minecraft.init.Items.iron_sword.getIconFromDamage(0);
			if (icon != null) found.add(new Layer(icon, 0xFFFFFF, false));
		}
		return found.toArray(new Layer[found.size()]);
	}

	/** The colour of the blade, to tint where it lands: the mean of the icon's solid pixels. */
	private static double[] averageColour(Layer[] layers, Item item, int meta, IIcon blade){
		try {
			if (item != null){
				IIcon icon = blade != null ? blade : item.getIconFromDamage(meta);
				if (icon instanceof TextureAtlasSprite){
					int[][] frames = ((TextureAtlasSprite)icon).getFrameTextureData(0);
					if (frames != null && frames.length > 0){
						double r = 0, g = 0, b = 0;
						int n = 0;
						for (int pixel : frames[0]){
							if ((pixel >>> 24) < 128) continue;
							r += pixel >> 16 & 255;
							g += pixel >> 8 & 255;
							b += pixel & 255;
							n++;
						}
						if (n > 0) return new double[]{Math.min(255, r / n * 1.25D), Math.min(255, g / n * 1.25D), Math.min(255, b / n * 1.25D)};
					}
				}
			}
		} catch (Throwable e){
			// the glow stays golden
		}
		return GOLD;
	}

	// ------------------------------------------------------------------ the clock

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		ArsenalSky.clouds(mc, SHOWS);
		if (SHOWS.isEmpty()) return;
		for (Show show : SHOWS){
			if (mc.theWorld == null || mc.theWorld.provider.dimensionId != show.dimension){
				am2.LogHelper.info("Arsenal show dropped: other dimension");
				if (isLocal(show)) ArsenalCamera.end(mc);
				SHOWS.remove(show);
				continue;
			}
			if (mc.isGamePaused()) continue;
			show.ticks++;
			double anim = show.ticks / 20.0D, t = show.time(0);
			show.aimSide += (show.wantedSide - show.aimSide) * 0.45D;
			show.aimDist += (show.wantedDist - show.aimDist) * 0.45D;
			if (isLocal(show) && !show.fired && show.stopAt < 0) ArsenalCamera.tick(mc, anim);
			Entity king = mc.theWorld.getEntityByID(show.casterId);
			if (king != null && t < ArsenalScene.CLOSE_FROM) show.haloY += (Math.max(1.2D, king.boundingBox.minY + 1.2D - show.oy) - show.haloY) * 0.5D;
			if (show.debris == null) show.debris = new ArsenalDebris(show, mc.theWorld);
			// the caster's own game: not holding the spell any more and nothing said about it for two seconds
			if (!show.fired && show.stopAt < 0 && isLocal(show)){
				show.idle = mc.thePlayer != null && mc.thePlayer.getItemInUse() == null ? show.idle + 1 : 0;
				if (show.idle > 40) stop(show);
			}
			if (!show.fired && show.stopAt < 0 && anim > WAIT_LIMIT) stop(show);
			boolean over = show.stopAt >= 0 ? anim > show.stopAt + 1.2D : t > (show.quick ? ArsenalScene.QUICK_BURST + 3.0D : ArsenalScene.END);
			if (over){
				am2.LogHelper.info("Arsenal show over at tick %d", show.ticks);
				if (isLocal(show)) ArsenalCamera.end(mc);
				SHOWS.remove(show);
				continue;
			}
			if (show.fired && show.stopAt < 0 && show.ticks % 4 == 0 && t < ArsenalScene.SHOOT_TO) gather(mc.theWorld, show);
			ArsenalSounds.tick(mc, show);
		}
	}

	/** Whether a show is still being drawn (its sounds end with it). */
	static boolean running(Show show){
		return SHOWS.contains(show);
	}

	/** The creatures in the field, now, for the volleys to aim at. */
	private static void gather(World world, Show show){
		if (show.focus >= 0){
			gatherFocus(world, show);
			return;
		}
		double[] found = new double[180];
		int n = 0;
		for (Object each : world.loadedEntityList){
			if (!(each instanceof EntityLivingBase) || ((Entity)each).isDead || ((Entity)each).getEntityId() == show.casterId) continue;
			Entity e = (Entity)each;
			double dx = e.posX - show.ox, dz = e.posZ - show.oz;
			double x = dx * show.rx + dz * show.rz, z = dx * show.fx + dz * show.fz;
			if (Math.abs(x) > (show.burst ? ArsenalScene.FIELD_SIDE : ArsenalScene.OLD_SIDE) + 4 || z < ArsenalScene.FIELD_NEAR - 6
					|| z > (show.burst ? ArsenalScene.FIELD_FAR : ArsenalScene.OLD_FAR) + 4) continue;
			if (n + 3 > found.length) break;
			found[n++] = x;
			found[n++] = e.posY + e.height * 0.6D - show.oy;
			found[n++] = z;
		}
		double[] copy = new double[n];
		System.arraycopy(found, 0, copy, 0, n);
		show.targets = copy;
	}

	/** Places all over the boss, so the swords cover it. A boss that is gone keeps the last ones. */
	private static void gatherFocus(World world, Show show){
		Entity boss = world.getEntityByID(show.focus);
		if (boss == null || boss.isDead) return;
		double[] found = new double[24 * 3];
		for (int i = 0; i < 24; i++){
			double x = boss.posX + boss.width * 0.8D * ((i * 0.618D) % 1.0D - 0.5D) - show.ox;
			double z = boss.posZ + boss.width * 0.8D * ((i * 0.755D) % 1.0D - 0.5D) - show.oz;
			found[i * 3] = x * show.rx + z * show.rz;
			found[i * 3 + 1] = boss.boundingBox.minY + boss.height * (0.2D + 0.75D * ((i * 0.57D) % 1.0D)) - show.oy;
			found[i * 3 + 2] = x * show.fx + z * show.fz;
		}
		show.targets = found;
	}

	// ------------------------------------------------------------------ what the scene may ask of the world

	static final class Ground implements ArsenalScene.Terrain {
		private final World world;
		private final Show show;

		Ground(World world, Show show){
			this.world = world;
			this.show = show;
		}

		@Override
		public double ground(double x, double z){
			int bx = MathHelper.floor_double(show.wx(x, z)), bz = MathHelper.floor_double(show.wz(x, z));
			if (!world.getChunkProvider().chunkExists(bx >> 4, bz >> 4)) return 0.0D;
			return world.getHeightValue(bx, bz) - show.oy;
		}

		@Override
		public int creatures(){
			return show.targets.length / 3;
		}

		@Override
		public double creatureX(int i){
			return show.targets[i * 3];
		}

		@Override
		public double creatureY(int i){
			return show.targets[i * 3 + 1];
		}

		@Override
		public double creatureZ(int i){
			return show.targets[i * 3 + 2];
		}
	}

	// ------------------------------------------------------------------ drawing

	/** The view while drawing one show: where the camera is, its axes and how far the far plane lets anything be. */
	static final class View {
		double cx, cy, cz, rightX, rightY, rightZ, upX, upY, upZ, reach;
		float partial;
		/** The camera itself, from the point everything is drawn from: apart from it in third person. */
		double ex, ey, ez;
		/** Set by place(): the centre relative to the camera, pulled in if too far, and the factor that shrank it. */
		double px, py, pz, k;

		/** Blocks from the camera to a world point. */
		double away(double x, double y, double z){
			double dx = x - cx - ex, dy = y - cy - ey, dz = z - cz - ez;
			return Math.sqrt(dx * dx + dy * dy + dz * dz);
		}

		/** A world point, relative to the camera. Beyond the far plane it moves along its line of sight, and so must the size. */
		void place(double x, double y, double z){
			double dx = x - cx, dy = y - cy, dz = z - cz;
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			k = d > reach ? reach / d : 1.0D;
			px = dx * k;
			py = dy * k;
			pz = dz * k;
		}
	}

	@SubscribeEvent
	public void render(RenderWorldLastEvent event){
		if (SHOWS.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		Entity eye = mc.renderViewEntity;
		if (mc.theWorld == null || eye == null) return;
		View view = new View();
		view.partial = event.partialTicks;
		view.cx = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * event.partialTicks;
		view.cy = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * event.partialTicks;
		view.cz = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * event.partialTicks;
		view.ex = ActiveRenderInfo.objectX;
		view.ey = ActiveRenderInfo.objectY;
		view.ez = ActiveRenderInfo.objectZ;
		view.rightX = ActiveRenderInfo.rotationX;
		view.rightY = 0;
		view.rightZ = ActiveRenderInfo.rotationZ;
		view.upX = ActiveRenderInfo.rotationYZ;
		view.upY = ActiveRenderInfo.rotationXZ;
		view.upZ = ActiveRenderInfo.rotationXY;
		view.reach = mc.gameSettings.renderDistanceChunks * 32.0D * 0.9D;

		boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
		GL11.glPushMatrix();
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		if (fog) GL11.glDisable(GL11.GL_FOG);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glColor4f(1, 1, 1, 1);
		try {
			ArsenalSky.draw(mc, view, SHOWS);
			for (Show show : SHOWS){
				if (mc.theWorld.provider.dimensionId != show.dimension) continue;
				Ground ground = new Ground(mc.theWorld, show);
				double t = show.time(event.partialTicks);
				double fade = show.stopAt < 0 ? 1.0D : 1.0D - ArsenalScene.smooth((show.anim(event.partialTicks) - show.stopAt) / 0.8D);
				if (fade <= 0.01D) continue;
				launch(show, t, ground);
				if (Double.isNaN(show.landed)){
					show.aimGround = ground.ground(show.aimSide, show.aimDist);
					if (t >= ArsenalScene.IMPACT){
						show.landed = show.aimGround;
						double fx = show.wx(show.aimSide, show.aimDist) - view.cx, fz = show.wz(show.aimSide, show.aimDist) - view.cz, away = Math.sqrt(fx * fx + fz * fz);
						if (show.burst && !show.quick && away < 200.0D) am2.spell.flight.FlightClient.shake((show.infinite ? 1.1D : 0.8D) * (1.0D - away / 260.0D));
					}
				}
				ArsenalRift.interior(mc, view, show, t, fade);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
				GL11.glDepthMask(true);
				GL11.glEnable(GL11.GL_ALPHA_TEST);
				GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
				swords(mc, view, show, t, fade, false);
				swords(mc, view, show, t, fade, true);
				if (show.debris != null) show.debris.draw(mc, view, t, fade);
				if (!show.quick) ArsenalFinale.giant(mc, view, show, t, fade);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
				GL11.glDepthMask(false);
				GL11.glDisable(GL11.GL_ALPHA_TEST);
				abysses(mc, view, show, t, fade);
				if (!show.quick) ArsenalFinale.clouds(mc, view, show, t, fade);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
				GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
				GL11.glPolygonOffset(-1.0F, -2.0F);
				ArsenalSky.halo(mc, view, show, t, fade);
				lights(mc, view, show, t, fade);
				ArsenalImpacts.lights(mc, view, show, t, fade);
				ArsenalImpacts.bursts(mc, view, show, t, fade);
				steering(mc, view, show, t, fade);
				ArsenalChainLights.lights(mc, view, show, fade);
				if (!show.quick){
					ArsenalFinale.lights(mc, view, show, t, fade);
					ArsenalRift.lights(mc, view, show, t, fade);
				}
				GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
			}
		} finally {
			GL11.glDepthMask(true);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glColor4f(1, 1, 1, 1);
			if (fog) GL11.glEnable(GL11.GL_FOG);
			GL11.glPopMatrix();
		}
	}

	/** Settles where every volley that has just left its gate goes. */
	private static void launch(Show show, double t, Ground ground){
		for (Gate gate : show.scene.gates){
			if (!show.uses(gate)) continue;
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				shot.resolve(ground, show.focus >= 0);
			}
		}
	}

	// the swords

	static void swords(Minecraft mc, View view, Show show, double t, double fade, boolean fromBlocks){
		mc.getTextureManager().bindTexture(fromBlocks ? TextureMap.locationBlocksTexture : TextureMap.locationItemsTexture);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		ArsenalScene scene = show.scene;
		double anim = show.anim(view.partial);
		for (int g = 0; g < scene.gates.size(); g++){
			Gate gate = scene.gates.get(g);
			if (gate.sword < 0 || gate.sword >= show.layers.length || !show.uses(gate)) continue;
			Layer[] layers = show.layers[gate.sword];
			double open = ArsenalScene.open(gate, t);
			double rising = show.quick ? -1.0D : ArsenalScene.rise(gate, t);
			// the last sword rises to the storm
			if (rising >= 0 && rising < ArsenalScene.RISE_TIME && fade > 0.02D) ArsenalFinale.risingSword(tess, view, show, gate, layers, fromBlocks, rising, fade);
			// the sword that waits in the gate, and comes out between volleys
			if (rising < 0 && open > 0.02D && fade > 0.02D){
				Shot last = null, next = null;
				for (Shot shot : gate.shots){
					if (shot.t <= t) last = shot;
					else {
						next = shot;
						break;
					}
				}
				double since = t - (last != null ? last.t : gate.opens + 0.18D);
				if (!(last == null && since < 0)){
					double shown = ArsenalScene.EMERGE * ArsenalScene.smooth((since - (last != null ? 0.12D : 0.0D)) / (last != null || show.fired ? 0.38D : 1.3D)) * open;
					double dx = gate.wx, dy = gate.wy, dz = gate.wz;
					// the sentence: before the first volley every blade turns to where the king points, from the middle out
					double turned = show.fired ? ArsenalScene.smooth((t - ArsenalScene.FIRE_AT - gate.far * 0.16D) / 0.24D) : 0.0D;
					if (turned > 0.0D){
						double[] to = ArsenalScene.unit(show.aimSide + gate.x * 0.25D - gate.x, show.aimGround - gate.y, show.aimDist - gate.z);
						dx = gate.wx * (1 - turned) + to[0] * turned;
						dy = gate.wy * (1 - turned) + to[1] * turned;
						dz = gate.wz * (1 - turned) + to[2] * turned;
					}
					if (next != null && next.t - t < 0.35D && next.resolved){
						double turn = ArsenalScene.smooth(1 - (next.t - t) / 0.35D);
						double[] aim = ArsenalScene.unit(dx * (1 - turn) + next.dx * turn, dy * (1 - turn) + next.dy * turn, dz * (1 - turn) + next.dz * turn);
						dx = aim[0];
						dy = aim[1];
						dz = aim[2];
					}
					if (shown > 0.03D){
						double[] straight = ArsenalScene.unit(dx, dy, dz);
						dx = straight[0];
						dy = straight[1];
						dz = straight[2];
						double length = ArsenalScene.LENGTH * shown - 0.9D * kick(gate, t);
						double wobble = Math.sin(anim * 31 + g) * 0.03D;
						sword(tess, view, layers, fromBlocks, show.wx(gate.x, gate.z) + (wobble + dx * length) * 1, show.oy + gate.y + dy * length + wobble,
								show.wz(gate.x, gate.z) + dz * length, wx(show, dx, dz), dy, wz(show, dx, dz), Math.max(0.3D, length), 1.0F + (float)(0.5D * ArsenalScene.wave(gate, t)), (float)fade,
								0.65D * Math.sin(anim * 0.9D + g * 1.7D) * (1 - turned), false);
					}
				}
			}
			// the ones in flight, and the ones left in the ground
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				if (!shot.resolved) continue;
				double passed = t - shot.arrive;
				if (passed < 0){
					double done = Math.min(shot.dist, (t - shot.t) * ArsenalScene.SPEED + ArsenalScene.LENGTH * 0.45D);
					double lx = gate.x + shot.dx * done, ly = gate.y + shot.dy * done, lz = gate.z + shot.dz * done;
					sword(tess, view, layers, fromBlocks, show.wx(lx, lz), show.oy + ly, show.wz(lx, lz), wx(show, shot.dx, shot.dz), shot.dy, wz(show, shot.dx, shot.dz),
							ArsenalScene.LENGTH, 1.12F, (float)fade, (t - shot.t) * 9.0D + g, false);
				}else if (shot.ground && t < show.gone(shot)){
					double gone = show.gone(shot);
					double lx = shot.tx + shot.dx * 1.3D, ly = shot.ty + shot.dy * 1.3D, lz = shot.tz + shot.dz * 1.3D;
					// before it goes off the blade lights up
					float dim = (float)(1.15D - 0.35D * ArsenalScene.smooth(passed / 1.2D) + (show.burst ? 0.9D * ArsenalScene.smooth(1.0D - (gone - t) / 0.5D) : 0.0D));
					float alpha = show.burst ? 1.0F : (float)(1.0D - ArsenalScene.smooth((t - gone + ArsenalScene.DUST) / (ArsenalScene.DUST * 0.8D)));
					sword(tess, view, layers, fromBlocks, show.wx(lx, lz), show.oy + ly, show.wz(lx, lz), wx(show, shot.dx, shot.dz), shot.dy, wz(show, shot.dx, shot.dz),
							ArsenalScene.LENGTH, dim, alpha * (float)fade, g * 2.399D + shot.t * 7.0D, true);
				}
			}
		}
		tess.draw();
	}

	/** The push a gate gives when it throws a sword: 1 at once, gone in a fifth of a second. */
	static double kick(Gate gate, double t){
		double since = 9.0D;
		for (Shot shot : gate.shots){
			if (shot.t > t) break;
			since = t - shot.t;
		}
		return since > 0.6D ? 0.0D : Math.exp(-since / 0.10D);
	}

	/** The dark behind every gate: seen through it, not the sky but a deep place. */
	private static void abysses(Minecraft mc, View view, Show show, double t, double fade){
		mc.getTextureManager().bindTexture(ABYSS);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		double anim = show.anim(view.partial);
		for (Gate gate : show.scene.gates){
			if (!show.uses(gate)) continue;
			double open = ArsenalScene.open(gate, t);
			if (open <= 0.02D) continue;
			double x = show.wx(gate.x, gate.z), y = show.oy + gate.y, z = show.wz(gate.x, gate.z), back = 0.05D + 0.5D * kick(gate, t);
			double fx = face(show, gate.fx, gate.fz), fz = face2(show, gate.fx, gate.fz);
			double dist = view.away(x, y, z);
			disc(tess, view, x - fx * back, y - gate.fy * back, z - fz * back, gate.radius * open, gate.spin - anim * 0.5D, fx, gate.fy, fz, WHITE,
					0.94D * open * fade * ArsenalScene.smooth((dist - 5.0D) / 9.0D), false, 0);
		}
		tess.draw();
	}

	/** The mark on the ground that follows where the caster looks while the giant can still be aimed. Only they see it. */
	private static void steering(Minecraft mc, View view, Show show, double t, double fade){
		if (!show.burst || show.quick || show.focus >= 0 || !show.fired || !isLocal(show)) return;
		double force = ArsenalScene.smooth((t - ArsenalScene.FIRE_AT - 0.2D) / 0.4D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.CLOSE_FROM - 0.4D) / 0.6D)) * fade;
		if (force <= 0.01D) return;
		double x = show.wx(show.aimSide, show.aimDist), y = show.oy + show.aimGround, z = show.wz(show.aimSide, show.aimDist), anim = show.anim(view.partial);
		Tessellator tess = Tessellator.instance;
		mc.getTextureManager().bindTexture(GATE);
		tess.startDrawingQuads();
		disc(tess, view, x, y + 0.2D, z, 9.0D, anim * 1.3D, 1, 0, 0, EMBER, 0.75D * force, false, 1);
		tess.draw();
		mc.getTextureManager().bindTexture(STREAK);
		tess.startDrawingQuads();
		streak(tess, view, x, y, z, 0, -1, 0, 42.0D, 0.9D, EMBER, 0.65D * force * (0.8D + 0.2D * Math.sin(anim * 6)));
		tess.draw();
	}

	/** A local direction's horizontal part, in the world. */
	static double wx(Show show, double dx, double dz){
		return dx * show.rx + dz * show.fx;
	}

	static double wz(Show show, double dx, double dz){
		return dx * show.rz + dz * show.fz;
	}

	/**
	 * One sword: its icon as a square tilted so the blade (the icon's diagonal, from the hilt at the lower left to the
	 * point at the upper right) runs along the direction of flight and turns to face the camera around it.
	 * The tip is at the given point.
	 */
	static void sword(Tessellator tess, View view, Layer[] layers, boolean fromBlocks, double tipX, double tipY, double tipZ,
			double dirX, double dirY, double dirZ, double length, float bright, float alpha){
		sword(tess, view, layers, fromBlocks, tipX, tipY, tipZ, dirX, dirY, dirZ, length, bright, alpha, 0.0D, false);
	}

	/**
	 * The same, turned around its own length by an angle. Near the camera it is a solid thing with a thickness and keeps
	 * that angle ({@code planted}: from the world, not from the viewer); farther away it flattens and faces the camera.
	 */
	static void sword(Tessellator tess, View view, Layer[] layers, boolean fromBlocks, double tipX, double tipY, double tipZ,
			double dirX, double dirY, double dirZ, double length, float bright, float alpha, double angle, boolean planted){
		if (alpha <= 0.01F) return;
		double n = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
		if (n < 1.0E-6D) return;
		dirX /= n;
		dirY /= n;
		dirZ /= n;
		double midX = tipX - dirX * length / 2, midY = tipY - dirY * length / 2, midZ = tipZ - dirZ * length / 2;
		view.place(midX, midY, midZ);
		// the side to the viewer: across the direction and the line of sight
		double lx = view.px - view.ex, ly = view.py - view.ey, lz = view.pz - view.ez;
		double sx = dirY * lz - dirZ * ly, sy = dirZ * lx - dirX * lz, sz = dirX * ly - dirY * lx;
		double sn = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (sn < 1.0E-9D) return;
		sx /= sn;
		sy /= sn;
		sz /= sn;
		double away = Math.sqrt(lx * lx + ly * ly + lz * lz);
		// one that flies past the eye must not cover what the caster aims at
		if (!planted) alpha *= (float)ArsenalScene.smooth((away - 4.0D) / 7.0D);
		if (alpha <= 0.01F) return;
		double solid = view.k < 1.0D ? 0.0D : ArsenalBlades.solid(away);
		double shade = 1.0D;
		if (solid > 0.0D){
			double nx = dirY * sz - dirZ * sy, ny = dirZ * sx - dirX * sz, nz = dirX * sy - dirY * sx;
			double a = angle;
			if (planted){
				// the angle is measured from a direction of the world: find it from the side that faces the camera
				double[] flat = ArsenalScene.unit(dirZ, 0.0D, -dirX);
				a += Math.atan2(flat[0] * nx + flat[1] * ny + flat[2] * nz, flat[0] * sx + flat[1] * sy + flat[2] * sz);
			}
			// both faces are the same, so the short way round is enough when it flattens
			a -= Math.PI * Math.round(a / Math.PI);
			a *= solid;
			double c = Math.cos(a), s = Math.sin(a);
			sx = sx * c + nx * s;
			sy = sy * c + ny * s;
			sz = sz * c + nz * s;
			double fx = dirY * sz - dirZ * sy, fy = dirZ * sx - dirX * sz, fz = dirX * sy - dirY * sx;
			shade = 1.0D - solid * 0.34D * (1.0D - Math.abs(fx * 0.36D + fy * 0.74D + fz * 0.57D));
		}
		bright *= (float)shade;
		double h = length * view.k / (2 * SQRT2);
		double inv = 1.0D / SQRT2;
		// the icon's right edge and its upper edge, in the plane of the blade
		double exX = (dirX - sx) * inv, exY = (dirY - sy) * inv, exZ = (dirZ - sz) * inv;
		double eyX = (dirX + sx) * inv, eyY = (dirY + sy) * inv, eyZ = (dirZ + sz) * inv;
		for (Layer layer : layers){
			if (layer.blocks != fromBlocks) continue;
			if (solid > 0.0D && layer.outline != null){
				ArsenalBlades.draw(tess, view, layer, exX * h, exY * h, exZ * h, eyX * h, eyY * h, eyZ * h, solid, bright, alpha);
				continue;
			}
			tess.setColorRGBA_F(Math.min(1.0F, layer.red * bright), Math.min(1.0F, layer.green * bright), Math.min(1.0F, layer.blue * bright), alpha);
			tess.addVertexWithUV(view.px + (-exX - eyX) * h, view.py + (-exY - eyY) * h, view.pz + (-exZ - eyZ) * h, layer.minU, layer.maxV);
			tess.addVertexWithUV(view.px + (exX - eyX) * h, view.py + (exY - eyY) * h, view.pz + (exZ - eyZ) * h, layer.maxU, layer.maxV);
			tess.addVertexWithUV(view.px + (exX + eyX) * h, view.py + (exY + eyY) * h, view.pz + (exZ + eyZ) * h, layer.maxU, layer.minV);
			tess.addVertexWithUV(view.px + (-exX + eyX) * h, view.py + (-exY + eyY) * h, view.pz + (-exZ + eyZ) * h, layer.minU, layer.minV);
		}
	}

	// the lights

	private static void lights(Minecraft mc, View view, Show show, double t, double fade){
		ArsenalScene scene = show.scene;
		Tessellator tess = Tessellator.instance;
		double anim = show.anim(view.partial);
		boolean waiting = !show.fired;

		// the gates
		mc.getTextureManager().bindTexture(GATE);
		tess.startDrawingQuads();
		for (Fake fake : scene.fakes){
			if (fake.opens > scene.limit) continue;
			double open = ArsenalScene.smooth((t - fake.opens) / 0.5D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.CLOSE_FROM - 0.6D) / 0.9D));
			if (open <= 0.02D) continue;
			disc(tess, view, show.wx(fake.x, fake.z), show.oy + fake.y, show.wz(fake.x, fake.z), fake.radius * open, fake.spin + anim * 0.7D,
					face(show, fake.fx, fake.fz), fake.fy, face2(show, fake.fx, fake.fz), GOLD, 0.42D * fake.strength * open * fade, false, 0);
		}
		for (Gate gate : scene.gates){
			double open = ArsenalScene.open(gate, t);
			if (open <= 0.01D || !show.uses(gate)) continue;
			double kick = kick(gate, t);
			double age = t - gate.opens;
			double wave = ArsenalScene.wave(gate, t);
			double gx = show.wx(gate.x, gate.z), gy = show.oy + gate.y, gz = show.wz(gate.x, gate.z);
			double dist = view.away(gx, gy, gz);
			double near = 0.45D + 0.55D * ArsenalScene.smooth((dist - 14.0D) / 46.0D);
			double alpha = open * (0.74D + 0.45D * wave + 0.5D * Math.exp(-age / 0.2D)) * near * fade;
			// ready and waiting: the gates breathe
			if (waiting && t > ArsenalScene.OPEN_TO) alpha *= 0.9D + 0.1D * Math.sin(anim * 2.6D + gate.spin * 3);
			double radius = gate.radius * (0.35D + 0.65D * open) * (1 + 0.25D * wave + 0.16D * kick);
			double spin = gate.spin + anim * 1.1D;
			double fxw = face(show, gate.fx, gate.fz), fzw = face2(show, gate.fx, gate.fz);
			disc(tess, view, gx, gy, gz, radius, spin, fxw, gate.fy, fzw, GOLD, alpha, false, 0);
			// two more behind it, smaller and slower, give the hole its depth
			if (dist < 90.0D)
				for (int k = 1; k <= 2; k++){
					double back = k * 0.95D + 0.9D * kick;
					disc(tess, view, gx - fxw * back, gy - gate.fy * back, gz - fzw * back, radius * (1.0D - 0.27D * k), spin, fxw, gate.fy, fzw, k == 1 ? GOLD : EMBER,
							alpha * (0.62D - 0.12D * k), k == 1, 0);
				}
		}
		tess.draw();

		// glows: the gates as they open and as the flash passes, the muzzle of every volley and where it lands
		mc.getTextureManager().bindTexture(GLOW);
		tess.startDrawingQuads();
		for (Gate gate : scene.gates){
			if (!show.uses(gate)) continue;
			double age = t - gate.opens;
			double wave = ArsenalScene.wave(gate, t);
			double gx = show.wx(gate.x, gate.z), gy = show.oy + gate.y, gz = show.wz(gate.x, gate.z);
			if (age >= 0 && (age < 0.3D || wave > 0.1D)){
				double strength = 0.5D * Math.max(Math.exp(-age / 0.12D), wave * 0.22D) * fade;
				billboard(tess, view, gx, gy, gz, gate.radius * 1.7D, PALE, strength);
			}
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				if (!shot.resolved) continue;
				double passed = t - shot.arrive;
				if (passed >= 0 && passed < 0.30D){
					double q = passed / 0.30D, size = (1.2D + 4.2D * q) * 1.1D;
					double lx = shot.tx, lz = shot.tz;
					double[] tint = shot.ground || gate.sword < 0 || gate.sword >= show.tint.length ? GOLD : show.tint[gate.sword];
					billboard(tess, view, show.wx(lx, lz), show.oy + shot.ty + 0.5D, show.wz(lx, lz), size, tint, (1 - q) * 0.55D * fade);
				}
				if (passed >= 0 && passed < 0.55D && gate.sword >= 0 && gate.sword < show.tint.length){
					// the blade's own colour, spreading where it hit
					double q = passed / 0.55D;
					billboard(tess, view, show.wx(shot.tx, shot.tz), show.oy + shot.ty + 0.8D, show.wz(shot.tx, shot.tz), 2.4D + 2 * q,
							show.tint[gate.sword], 0.6D * (1 - q) * fade);
				}
			}
		}
		tess.draw();

		// the star of a muzzle and of an impact
		mc.getTextureManager().bindTexture(STAR);
		tess.startDrawingQuads();
		for (Gate gate : scene.gates){
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				if (!show.uses(gate)) break;
				if (t - shot.t < 0.14D){
					double f = (t - shot.t) / 0.14D;
					double x = gate.x + gate.wx * 1.5D, z = gate.z + gate.wz * 1.5D;
					billboard(tess, view, show.wx(x, z), show.oy + gate.y + gate.wy * 1.5D, show.wz(x, z), 2.2D + 3 * f, PALE, 0.9D * (1 - f) * fade);
				}
				if (!shot.resolved) continue;
				double passed = t - shot.arrive;
				if (passed >= 0 && passed < 0.30D){
					double q = passed / 0.30D;
					billboard(tess, view, show.wx(shot.tx, shot.tz), show.oy + shot.ty + 0.5D, show.wz(shot.tx, shot.tz), 1.2D + 4.2D * q, PALE, (1 - q) * 0.95D * fade);
				}
			}
		}
		tess.draw();

		// the trails of the swords in flight
		mc.getTextureManager().bindTexture(STREAK);
		tess.startDrawingQuads();
		for (Gate gate : scene.gates){
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				if (!shot.resolved || t >= shot.arrive) continue;
				double done = Math.min(shot.dist, (t - shot.t) * ArsenalScene.SPEED + ArsenalScene.LENGTH * 0.45D);
				double trail = Math.min(18.0D, (t - shot.t) * ArsenalScene.SPEED * 0.8D);
				double lx = gate.x + shot.dx * (done - ArsenalScene.LENGTH * 0.7D), ly = gate.y + shot.dy * (done - ArsenalScene.LENGTH * 0.7D);
				double lz = gate.z + shot.dz * (done - ArsenalScene.LENGTH * 0.7D);
				streak(tess, view, show.wx(lx, lz), show.oy + ly, show.wz(lx, lz), wx(show, shot.dx, shot.dz), shot.dy, wz(show, shot.dx, shot.dz),
						trail, 0.55D, GOLD, 0.72D * fade);
			}
		}
		tess.draw();

		// rings on the ground where the swords landed, and the ripple of a gate that has just thrown one
		mc.getTextureManager().bindTexture(WAVE);
		tess.startDrawingQuads();
		for (Gate gate : scene.gates){
			if (!show.uses(gate)) continue;
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				double q = (t - shot.t) / 0.38D;
				if (q >= 1.0D) continue;
				disc(tess, view, show.wx(gate.x, gate.z), show.oy + gate.y, show.wz(gate.x, gate.z), gate.radius * (0.4D + 1.5D * q), 0.0D, face(show, gate.fx, gate.fz), gate.fy,
						face2(show, gate.fx, gate.fz), PALE, 0.8D * (1 - q) * (1 - q) * fade, false, 0);
			}
		}
		for (Gate gate : scene.gates){
			for (Shot shot : gate.shots){
				if (shot.t > t) break;
				if (!shot.resolved || !shot.ground) continue;
				double passed = t - shot.arrive;
				if (passed >= 0 && passed < 0.30D){
					double q = passed / 0.30D;
					disc(tess, view, show.wx(shot.tx, shot.tz), show.oy + shot.ty + 0.08D, show.wz(shot.tx, shot.tz), 0.8D + 4.5D * q, 0.0D,
							1.0D, 0.0D, 0.0D, GOLD, (1 - q) * 0.9D * fade, false, 1);
				}
			}
		}
		tess.draw();
	}

	/** The side of a face given in the scene, in the world: its x component. */
	private static double face(Show show, double fx, double fz){
		return fx * show.rx + fz * show.fx;
	}

	private static double face2(Show show, double fx, double fz){
		return fx * show.rz + fz * show.fz;
	}

	/**
	 * A disc facing the way given (ground = 1: lying flat), turning by an angle. {@code inner} only marks the inner
	 * disc of a near gate, which turns the other way.
	 */
	static void disc(Tessellator tess, View view, double x, double y, double z, double radius, double spin, double faceX, double faceY, double faceZ,
			double[] colour, double alpha, boolean inner, int ground){
		if (alpha <= 0.01D || radius <= 0.01D) return;
		view.place(x, y, z);
		double ex, ey, ez, fx, fy, fz;
		if (ground == 1){
			ex = Math.cos(spin);
			ey = 0;
			ez = Math.sin(spin);
			fx = -Math.sin(spin);
			fy = 0;
			fz = Math.cos(spin);
		}else{
			double[] front = ArsenalScene.unit(faceX, faceY, faceZ);
			// the axes of the disc: across the front and up, then turned
			double ax = front[2], ay = 0, az = -front[0];
			double an = Math.sqrt(ax * ax + az * az);
			if (an < 1.0E-6D){
				ax = 1;
				az = 0;
			}else{
				ax /= an;
				az /= an;
			}
			double bx = front[1] * az - front[2] * ay, by = front[2] * ax - front[0] * az, bz = front[0] * ay - front[1] * ax;
			double a = inner ? -spin * 1.7D : spin, c = Math.cos(a), s = Math.sin(a);
			ex = ax * c + bx * s;
			ey = ay * c + by * s;
			ez = az * c + bz * s;
			fx = bx * c - ax * s;
			fy = by * c - ay * s;
			fz = bz * c - az * s;
		}
		double r = radius * view.k;
		tess.setColorRGBA_F((float)(colour[0] / 255.0D), (float)(colour[1] / 255.0D), (float)(colour[2] / 255.0D), (float)Math.min(1.0D, alpha));
		tess.addVertexWithUV(view.px - (ex - fx) * r, view.py - (ey - fy) * r, view.pz - (ez - fz) * r, 0, 1);
		tess.addVertexWithUV(view.px + (ex + fx) * r, view.py + (ey + fy) * r, view.pz + (ez + fz) * r, 1, 1);
		tess.addVertexWithUV(view.px + (ex - fx) * r, view.py + (ey - fy) * r, view.pz + (ez - fz) * r, 1, 0);
		tess.addVertexWithUV(view.px - (ex + fx) * r, view.py - (ey + fy) * r, view.pz - (ez + fz) * r, 0, 0);
	}

	/** A light that always faces the camera. */
	static void billboard(Tessellator tess, View view, double x, double y, double z, double size, double[] colour, double alpha){
		if (alpha <= 0.01D || size <= 0.01D) return;
		view.place(x, y, z);
		double s = size * 0.5D * view.k;
		tess.setColorRGBA_F((float)(colour[0] / 255.0D), (float)(colour[1] / 255.0D), (float)(colour[2] / 255.0D), (float)Math.min(1.0D, alpha));
		tess.addVertexWithUV(view.px - view.rightX * s - view.upX * s, view.py - view.rightY * s - view.upY * s, view.pz - view.rightZ * s - view.upZ * s, 0, 1);
		tess.addVertexWithUV(view.px + view.rightX * s - view.upX * s, view.py + view.rightY * s - view.upY * s, view.pz + view.rightZ * s - view.upZ * s, 1, 1);
		tess.addVertexWithUV(view.px + view.rightX * s + view.upX * s, view.py + view.rightY * s + view.upY * s, view.pz + view.rightZ * s + view.upZ * s, 1, 0);
		tess.addVertexWithUV(view.px - view.rightX * s + view.upX * s, view.py - view.rightY * s + view.upY * s, view.pz - view.rightZ * s + view.upZ * s, 0, 0);
	}

	/** A streak behind a point, along a direction, turned to the camera around it. The point is its front end. */
	static void streak(Tessellator tess, View view, double x, double y, double z, double dirX, double dirY, double dirZ, double length, double width,
			double[] colour, double alpha){
		if (length <= 0.3D || alpha <= 0.01D) return;
		double n = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
		if (n < 1.0E-6D) return;
		dirX /= n;
		dirY /= n;
		dirZ /= n;
		view.place(x - dirX * length / 2, y - dirY * length / 2, z - dirZ * length / 2);
		double lx = view.px - view.ex, ly = view.py - view.ey, lz = view.pz - view.ez;
		double sx = dirY * lz - dirZ * ly, sy = dirZ * lx - dirX * lz, sz = dirX * ly - dirY * lx;
		double sn = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (sn < 1.0E-9D) return;
		double side = Math.max(width, Math.sqrt(view.px * view.px + view.py * view.py + view.pz * view.pz) / view.k * 0.0022D) * view.k / sn;
		sx *= side;
		sy *= side;
		sz *= side;
		double hx = dirX * length * view.k / 2, hy = dirY * length * view.k / 2, hz = dirZ * length * view.k / 2;
		tess.setColorRGBA_F((float)(colour[0] / 255.0D), (float)(colour[1] / 255.0D), (float)(colour[2] / 255.0D), (float)Math.min(1.0D, alpha));
		tess.addVertexWithUV(view.px + hx - sx, view.py + hy - sy, view.pz + hz - sz, 0, 0);
		tess.addVertexWithUV(view.px + hx + sx, view.py + hy + sy, view.pz + hz + sz, 1, 0);
		tess.addVertexWithUV(view.px - hx + sx, view.py - hy + sy, view.pz - hz + sz, 1, 1);
		tess.addVertexWithUV(view.px - hx - sx, view.py - hy - sy, view.pz - hz - sz, 0, 1);
	}
}
