package am2.spell.flight;

import am2.AMCore;
import am2.client.vfx.BlockbenchRigModel;
import am2.playerextensions.ExtendedProperties;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Draws the Flight wings (arcane, fire, ice, nature or air, by WingKind) on every player the server says has
 * AM2 Flight: it grows ({@code surgir}), flaps, lines up in fast flight, folds on the ground and
 * vanishes ({@code sumir}). Drawn after the world, at the player's feet, turning with the body.
 */
@SideOnly(Side.CLIENT)
public final class WingClient {
	private static final double MAX_DISTANCE = 64.0D;
	/** Magic by code: full up to MAGIC_FULL blocks, gone at MAGIC_NONE, and only on the nearest MAGIC_MAX wings. */
	private static final double MAGIC_FULL = 16.0D, MAGIC_NONE = 32.0D;
	private static final int MAGIC_MAX = 8;
	private static final double LATE_ARRIVAL_AGE = 10.0D;
	/** Player model scale in 1.7.10 (RenderPlayer). */
	private static final float PLAYER_SCALE = 0.9375F;

	/** One player's wing. Times in seconds of {@link #now()}. */
	private static final class Wing {
		WingKind kind = WingKind.ARCANE;
		/** Appeared standing on the ground: the growing effects play on it. */
		boolean bornOnGround;
		/** Earth wing: the ground it is made of, its textures, and where and how it was born. */
		int[] ground;
		EarthWingRenderer.Look look;
		double birthX, birthY, birthZ;
		float birthYaw;
		double born, vanishing = -1;
		double glide, fold, prevGlide, prevFold;
		double speed;
		/** Body pose (FlightPose): forward tilt and roll, degrees. */
		double tilt, roll, prevTilt, prevRoll;
		/** Take-off from the ground: crouch until this moment, then the dust burst (seconds of now()). */
		double crouchUntil = -1, burstAt = -1;
		/** Flight states of the wing (ArcaneWingPose.State), smoothed, and the accumulated beat phase. */
		final ArcaneWingPose.State state = new ArcaneWingPose.State();
		double phase, prevPhase, speed3, brakeKick;
		/** 0..1: moving against where the body faces (backing away with S). */
		double backing;
		/** -1 (left) .. 1 (right): flying sideways to where the body faces; and the view last tick. */
		double sideward;
		float lastFacing = Float.NaN;
		/** Moments of the brake "pop" and of the take-off (seconds of now(); -1 = none). */
		double popAt = -1, takeoffAt = -1;
		/** Smoothed movement of a player seen over the network (the local one is exact). */
		final RemoteMotion motion = new RemoteMotion();
		double lastHeading = Double.NaN, lastHorizontal;
		boolean wasResting = true;
		/** Single movements: the last strong stroke and landing (seconds of now(); -1 = none) and how hard it was. */
		double strokeAt = -1, landedAt = -1, landHard;
		/** Skimming, splashing and dripping over water. */
		final WaterFlight.State water = new WaterFlight.State();
		/** Dust raised flying close to the ground. */
		final GroundSkim.State skim = new GroundSkim.State();
		/** The ground burst is a landing (heavier sound, no wing beat sound). */
		boolean landing;
		double groundY;
		float[] dust = {0.6F, 0.55F, 0.45F};
		/** World positions of the wing tips and leading edges for the air-cut trails. */
		final WingEffects.Trails trails = new WingEffects.Trails();
	}

	private static final double CROUCH_SECONDS = 0.3D;
	/** Player whose walking animation (and crouch) is overridden for the current render. */
	private static EntityPlayer frozen;
	private static float savedSwing, savedPrevSwing;
	private static boolean savedSneak, sneakForced;
	/** Player whose head pitch is changed for the current render, and the real values. */
	private static EntityPlayer headTurned;
	private static float savedPitch, savedPrevPitch;

	/** True between the start of a frame and the end of the world (not GUI previews of the player). */
	private static boolean inWorld;
	private static EntityPlayer posed;
	/** Whether the local player was flying on the last tick (null: not known). */
	private static Boolean ownFlying;

	private static final Map<Integer, Wing> WINGS = new HashMap<Integer, Wing>();

	/** The wing this entity is wearing, the arcane one when none is known. */
	public static WingKind kindOf(int entityId){
		Wing wing = WINGS.get(entityId);
		return wing == null ? WingKind.ARCANE : wing.kind;
	}
	private static final java.util.EnumMap<WingKind, BlockbenchRigModel> MODELS = new java.util.EnumMap<WingKind, BlockbenchRigModel>(WingKind.class);
	private static final java.util.EnumSet<WingKind> LOAD_TRIED = java.util.EnumSet.noneOf(WingKind.class);
	private static final Map<String, BlockbenchRigModel.BoneOverride> OVERRIDES = new HashMap<String, BlockbenchRigModel.BoneOverride>();

	private WingClient() {}

	public static void register(){
		WingClient client = new WingClient();
		MinecraftForge.EVENT_BUS.register(client);
		FMLCommonHandler.instance().bus().register(client);
	}

	private static double now(){
		return System.nanoTime() / 1.0e9D;
	}

	/** WING_STATE packet. */
	public static void onState(int entityId, boolean on, byte type, boolean fresh, int[] ground){
		synchronized (WINGS){
			Wing wing = WINGS.get(entityId);
			if (on){
				if (wing == null || wing.vanishing >= 0){
					wing = new Wing();
					wing.state.rowing = 1.0D;
					wing.born = now() - (fresh ? 0 : LATE_ARRIVAL_AGE);
					WINGS.put(entityId, wing);
					// Taking off from the ground: crouch, then jump with a burst of dust.
					Minecraft mc = Minecraft.getMinecraft();
					Entity entity = mc.theWorld != null ? mc.theWorld.getEntityByID(entityId) : null;
					if (fresh && entity != null && resting(mc.theWorld, entity)){
						wing.birthX = entity.posX;
						wing.birthY = entity.boundingBox.minY;
						wing.birthZ = entity.posZ;
						wing.birthYaw = entity instanceof EntityPlayer ? ((EntityPlayer)entity).renderYawOffset : entity.rotationYaw;
						wing.bornOnGround = true;
						wing.crouchUntil = now() + CROUCH_SECONDS;
						wing.burstAt = wing.crouchUntil;
					}
				}
				wing.kind = WingKind.byId(type);
				if (!java.util.Arrays.equals(wing.ground, ground)){
					wing.ground = ground;
					wing.look = null;
				}
			}else if (wing != null && wing.vanishing < 0){
				if (fresh) wing.vanishing = now();
				else WINGS.remove(entityId);
			}
		}
	}

	/** The model of a wing; null for the earth wing, which is drawn by code, or if it did not load. */
	private static BlockbenchRigModel model(WingKind kind){
		if (kind != WingKind.EARTH && LOAD_TRIED.add(kind)){
			BlockbenchRigModel rig = BlockbenchRigModel.load(new ResourceLocation("arsmagica2", "models/wings/" + kind.file + ".bbmodel"),
					"am2_wing_" + kind.file, kind.glass);
			if (rig != null) rig.setEmissiveBones(kind.lit);
			MODELS.put(kind, rig);
		}
		return MODELS.get(kind);
	}

	// ------------------------------------------------------------------ motion state

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		World world = mc.theWorld;
		synchronized (WINGS){
			if (world == null){
				WINGS.clear();
				FlightSounds.stopWind();
				FlightCamera.reset(mc);
				return;
			}
			double cap = Math.max(1.0D, AMCore.config.getFlightMaxHorizontalSpeed());
			Iterator<Map.Entry<Integer, Wing>> it = WINGS.entrySet().iterator();
			while (it.hasNext()){
				Map.Entry<Integer, Wing> e = it.next();
				Wing wing = e.getValue();
				if (wing.vanishing >= 0 && now() - wing.vanishing > wing.kind.vanish){
					it.remove();
					continue;
				}
				Entity entity = world.getEntityByID(e.getKey());
				if (!(entity instanceof EntityPlayer)) continue;
				if (wing.burstAt >= 0 && now() >= wing.burstAt){
					wing.burstAt = -1;
					startGroundBurst(world, entity, wing, false);
				}
				double dx = entity.posX - entity.lastTickPosX, dz = entity.posZ - entity.lastTickPosZ;
				double dy = entity.posY - entity.lastTickPosY;
				if (entity != mc.thePlayer){
					// Other players move in uneven steps (packets every 2 ticks, late): use their average movement.
					wing.motion.add(entity.posX, entity.posY, entity.posZ);
					double[] v = wing.motion.velocity();
					dx = v[0];
					dy = v[1];
					dz = v[2];
				}
				double speed = Math.sqrt(dx * dx + dz * dz) * 20.0D;
				wing.speed = speed < 30 ? speed : wing.speed; // a teleport is not flight
				// Sideways flight (A or D): read before the glide, which it takes away (the wings keep beating).
				float view = ((EntityPlayer)entity).rotationYawHead;
				double turning = wing.lastFacing == wing.lastFacing ? FlightPose.wrap(view - wing.lastFacing) : 0;
				wing.lastFacing = view;
				wing.sideward = resting(world, entity) || wing.vanishing >= 0 ? 0
						: FlightPose.sideShare(dx, dz, view, wing.speed, turning);
				double glideTarget = ArcaneWingPose.smooth((wing.speed - 4.0D) / (cap - 4.0D)) * (1 - Math.abs(wing.sideward));
				double foldTarget = resting(world, entity) ? 1.0D : 0.0D;
				wing.prevGlide = wing.glide;
				wing.prevFold = wing.fold;
				wing.glide = approach(wing.glide, glideTarget, 1.0D / (0.9D * 20));
				wing.fold = approach(wing.fold, foldTarget, 1.0D / (0.7D * 20));
				// Body pose: lying along the flight, banking into turns; upright when vanishing or resting.
				double vy = dy * 20.0D;
				// Flying, the body faces where the player looks: Minecraft would turn it towards the
				// horizontal motion, which jitters when climbing or diving almost straight.
				if (entity instanceof EntityPlayer && foldTarget < 0.5D && wing.vanishing < 0){
					EntityPlayer flyer = (EntityPlayer)entity;
					flyer.renderYawOffset = flyer.rotationYawHead;
				}
				// Turning is read from the heading of the flight, only when moving horizontally.
				double heading = Math.toDegrees(Math.atan2(-dx, dz));
				double yawDelta = wing.speed > 4.0D && wing.lastHeading == wing.lastHeading ? FlightPose.wrap(heading - wing.lastHeading) : 0;
				wing.lastHeading = wing.speed > 4.0D ? heading : Double.NaN;
				double[] target = FlightPose.target(wing.speed, Math.abs(vy) < 30 ? vy : 0, yawDelta,
						foldTarget > 0.5D || wing.vanishing >= 0 || !AMCore.config.flightPose());
				// Backing away (S): upright, leaning back a little, the wings beating forward.
				double hl = Math.sqrt(dx * dx + dz * dz);
				double facing = Math.toRadians(((EntityPlayer)entity).rotationYawHead);
				double against = hl > 1e-6 ? -(dx * -Math.sin(facing) + dz * Math.cos(facing)) / hl : 0;
				wing.backing = foldTarget > 0.5D ? 0 : ArcaneWingPose.smooth((against - 0.3D) / 0.5D) * ArcaneWingPose.smooth((wing.speed - 1.0D) / 2.0D);
				target[0] = target[0] * (1 - wing.backing) - 12.0D * wing.backing;
				target[1] *= 1 - wing.backing;
				if (AMCore.config.flightPose()) target = FlightPose.sideways(target, wing.sideward);
				wing.prevTilt = wing.tilt;
				wing.prevRoll = wing.roll;
				wing.tilt = FlightPose.ease(wing.tilt, target[0], 0.18D);
				wing.roll = FlightPose.ease(wing.roll, target[1], 0.15D);
				updateStates(world, entity, wing, Math.abs(vy) < 30 ? vy : 0, yawDelta, foldTarget > 0.5D);
				// Water: skimming like a speedboat, a splash only going in or bursting out.
				if (wing.vanishing < 0){
					WaterFlight.tick(world, entity, wing.water, new double[]{dx, dy, dz}, ((EntityPlayer)entity).rotationYawHead, foldTarget > 0.5D, now());
					if (!AMCore.config.NoGFX())
						GroundSkim.tick(world, entity, wing.skim, new double[]{dx, dy, dz}, foldTarget > 0.5D, now());
				}
			}
			watchOwnFlight(mc);
			// Wind in the ears of the local player, with open wings.
			Wing mine = mc.thePlayer == null ? null : WINGS.get(mc.thePlayer.getEntityId());
			boolean open = mine != null && mine.vanishing < 0 && mine.fold < 0.5D;
			FlightSounds.tickWind(mc, mine == null ? 0 : mine.speed3, open);
			// Camera: a light tilt into turns and a wider view at speed (first and third person).
			// Flying sideways the camera leans only a few degrees, less than the body's bank would give.
			FlightCamera.tick(mc, open ? mine.speed3 : 0, open ? mine.roll * (1 - 0.55D * Math.abs(mine.state.side)) : 0,
					open ? mine.state.brake : 0);
		}
	}

	/** Hover, climb, brake, dive and turn of one wing, from how its player moves; and the beat phase. */
	private static void updateStates(World world, Entity entity, Wing wing, double vy, double yawDelta, boolean resting){
		ArcaneWingPose.State st = wing.state;
		double speed3 = Math.sqrt(wing.speed * wing.speed + vy * vy);
		double decel = wing.speed3 - speed3;
		// Landing fast: the same burst on the ground as the take-off, with a heavier thud.
		if (resting && !wing.wasResting && wing.speed3 > 12.0D && wing.vanishing < 0) startGroundBurst(world, entity, wing, true);
		wing.wasResting = resting;
		wing.speed3 = speed3;
		double hover = 0, climb = 0, dive = 0, turn = 0, brake;
		if (!resting && wing.vanishing < 0){
			hover = 1.0D - ArcaneWingPose.smooth(speed3 / 4.0D);
			climb = ArcaneWingPose.smooth((vy - 2.0D) / 6.0D);
			dive = ArcaneWingPose.smooth((-vy - 8.0D) / 10.0D);
			turn = Math.max(-1, Math.min(1, yawDelta / 8.0D)) * ArcaneWingPose.smooth(wing.speed / 8.0D);
			// A sudden stop throws the wings forward as an air brake (and a "pop" of air).
			// Brake pose from the horizontal speed only (wing beats and climbing change the vertical).
			double hDecel = wing.lastHorizontal - wing.speed;
			boolean local = entity == Minecraft.getMinecraft().thePlayer;
			if (local ? hDecel > 2.0D && wing.lastHorizontal > 8.0D : wing.motion.hardStop(wing.speed)) wing.brakeKick = 1.0D;
			// Landing: about to touch the ground going down.
			if (vy < -3.0D && groundBelow(world, entity) < 2.5D) wing.brakeKick = Math.max(wing.brakeKick, 0.7D);
		}
		wing.lastHorizontal = wing.speed;
		wing.brakeKick *= 0.88D;
		brake = wing.brakeKick;
		st.hover = FlightPose.ease(st.hover, hover, 0.15D);
		st.climb = FlightPose.ease(st.climb, climb, 0.2D);
		st.dive = FlightPose.ease(st.dive, dive, 0.15D);
		st.turn = FlightPose.ease(st.turn, turn, 0.2D);
		st.brake = FlightPose.ease(st.brake, brake, 0.35D);
		st.back = FlightPose.ease(st.back, wing.backing, 0.2D);
		st.side = FlightPose.ease(st.side, resting ? 0 : wing.sideward, 0.22D);
		st.lying = ArcaneWingPose.smooth(wing.tilt / 70.0D);
		st.soar = wing.glide;
		wing.prevPhase = wing.phase;
		wing.phase += Math.PI * 2 / 20.0D / ArcaneWingPose.period(st);
		// A wing beat sound on each downstroke, as strong as the beat drawn (gliding or tucked: none).
		if (!resting && wing.vanishing < 0 && FlightSounds.downstroke(wing.prevPhase, wing.phase)){
			double glide = wing.glide * (1.0D - ArcaneWingPose.smooth(wing.tilt / 70.0D));
			double strength = ArcaneWingPose.beatStrength(glide, wing.fold, st);
			if (strength > 0.25D) FlightSounds.flap(world, entity, strength);
		}
	}

	/**
	 * A strong stroke (jump or take-off) or a landing of one player: from this client for itself, from the
	 * server for the others. Nothing while the wing is still growing or already going.
	 */
	public static void beat(int entityId, byte kind){
		synchronized (WINGS){
			Wing wing = WINGS.get(entityId);
			double time = now();
			if (wing == null || wing.vanishing >= 0 || time - wing.born < wing.kind.grow) return;
			if (kind == WingBeats.LAND){
				wing.landedAt = time;
				// harder the faster it came down
				wing.landHard = 0.5D + 0.5D * ArcaneWingPose.smooth((wing.speed3 - 3.0D) / 12.0D);
				return;
			}
			if (wing.strokeAt >= 0 && time - wing.strokeAt < 0.3D) return;
			wing.strokeAt = time;
			World world = Minecraft.getMinecraft().theWorld;
			Entity entity = world == null ? null : world.getEntityByID(entityId);
			if (entity != null) FlightSounds.flap(world, entity, 1.4D);
		}
	}

	/** The local player's own take-offs and landings, seen the moment they happen. */
	private static void watchOwnFlight(Minecraft mc){
		if (mc.thePlayer == null){
			ownFlying = null;
			return;
		}
		boolean flies = mc.thePlayer.capabilities.isFlying;
		if (ownFlying != null && ownFlying != flies){
			if (flies) beat(mc.thePlayer.getEntityId(), WingBeats.TAKEOFF);
			else if (mc.thePlayer.onGround) beat(mc.thePlayer.getEntityId(), WingBeats.LAND);
		}
		ownFlying = flies;
	}

	/** Air "pop" in front of a player braking with S (sent by the flight client of that player). */
	static void brakePop(int entityId){
		synchronized (WINGS){
			Wing wing = WINGS.get(entityId);
			if (wing != null && now() - wing.popAt > 1.0D){
				wing.popAt = now();
				wing.brakeKick = 1.0D;
				World world = Minecraft.getMinecraft().theWorld;
				Entity entity = world == null ? null : world.getEntityByID(entityId);
				if (entity != null) FlightSounds.brake(world, entity);
			}
		}
	}

	/** Blocks of air below the feet, up to 4 (99 when nothing is there). */
	private static double groundBelow(World world, Entity entity){
		double feet = entity.boundingBox.minY;
		int x = (int)Math.floor(entity.posX), z = (int)Math.floor(entity.posZ);
		int y0 = (int)Math.floor(feet);
		for (int y = y0; y >= y0 - 4; y--)
			if (world.getBlock(x, y, z).getMaterial().blocksMovement()) return Math.max(0, feet - (y + 1));
		return 99;
	}

	/** Take-off or fast landing: remembers where and the colour of the ground for the drawn effect. */
	private static void startGroundBurst(World world, Entity entity, Wing wing, boolean landing){
		double feet = entity.boundingBox.minY;
		int bx = (int)Math.floor(entity.posX), by = (int)Math.floor(feet - 0.2D), bz = (int)Math.floor(entity.posZ);
		net.minecraft.block.Block block = world.getBlock(bx, by, bz);
		int color = block.getMapColor(world.getBlockMetadata(bx, by, bz)).colorValue;
		if (color == 0) color = 0x9A8A74;
		wing.dust = new float[]{((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F};
		wing.groundY = by + 1;
		wing.takeoffAt = now();
		wing.landing = landing;
		if (landing){
			world.playSound(entity.posX, feet, entity.posZ, block.stepSound.getBreakSound(), 0.6F, 0.6F, false);
			FlightSounds.land(world, entity, feet);
		}else{
			FlightSounds.takeoff(world, entity, feet);
			if (entity == Minecraft.getMinecraft().thePlayer) FlightClient.takeoffKick();
		}
	}

	private static double approach(double value, double target, double step){
		return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
	}

	/** Standing on something (works for other players too, whose onGround the client does not know). */
	private static boolean resting(World world, Entity entity){
		if (entity == Minecraft.getMinecraft().thePlayer) return entity.onGround;
		return !world.getCollidingBoundingBoxes(entity, entity.boundingBox.getOffsetBoundingBox(0, -0.08D, 0)).isEmpty();
	}

	@SubscribeEvent
	public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event){
		synchronized (WINGS){
			WINGS.clear();
		}
	}

	// ------------------------------------------------------------------ drawing

	@SubscribeEvent
	public void onRenderWorldLast(RenderWorldLastEvent event){
		inWorld = false;
		if (posed != null){ // a renderer that skipped Post: never leave the matrix pushed
			GL11.glPopMatrix();
			posed = null;
		}
		if (frozen != null) unfreeze();
		restoreHead();
		if (!AMCore.config.flightWings()) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || mc.renderViewEntity == null) return;
		synchronized (WINGS){
			if (WINGS.isEmpty()) return;
			float pt = event.partialTicks;
			mc.entityRenderer.enableLightmap(pt);
			try {
				// Nearest first: only the closest MAGIC_MAX wings get the magic drawn by code.
				java.util.List<Object[]> shown = new java.util.ArrayList<Object[]>();
				for (Map.Entry<Integer, Wing> e : WINGS.entrySet()){
					Entity entity = mc.theWorld.getEntityByID(e.getKey());
					if (entity instanceof EntityPlayer && visible(mc, (EntityPlayer)entity))
						shown.add(new Object[]{entity, e.getValue(), entity.getDistanceSqToEntity(mc.renderViewEntity)});
				}
				java.util.Collections.sort(shown, new java.util.Comparator<Object[]>() {
					@Override
					public int compare(Object[] a, Object[] b){ return Double.compare((Double)a[2], (Double)b[2]); }
				});
				for (int i = 0; i < shown.size(); i++){
					Object[] s = shown.get(i);
					BlockbenchRigModel rig = model(((Wing)s[1]).kind);
					if (rig == null && ((Wing)s[1]).kind != WingKind.EARTH) continue;
					double fade = i < MAGIC_MAX ? 1.0D - ArcaneWingPose.smooth((Math.sqrt((Double)s[2]) - MAGIC_FULL) / (MAGIC_NONE - MAGIC_FULL)) : 0;
					draw(mc, rig, (EntityPlayer)s[0], (Wing)s[1], pt, fade);
				}
				if (!AMCore.config.NoGFX()){
					// Walls of water of those skimming it, the local player too in first person.
					for (Map.Entry<Integer, Wing> e : WINGS.entrySet()){
						Entity entity = mc.theWorld.getEntityByID(e.getKey());
						if (entity != null && !entity.isInvisible() && entity.getDistanceSqToEntity(mc.renderViewEntity) <= MAX_DISTANCE * MAX_DISTANCE){
							WaterWall.draw(mc, e.getValue().water, entity, pt, now());
							GroundSkim.draw(mc, e.getValue().skim, now());
						}
					}
					for (int i = 0; i < shown.size(); i++){
						Object[] s = shown.get(i);
						BlockbenchRigModel rig = model(((Wing)s[1]).kind);
						if (i < MAGIC_MAX && (rig != null || ((Wing)s[1]).kind == WingKind.EARTH))
							drawEffects(mc, rig, (EntityPlayer)s[0], (Wing)s[1], pt);
					}
				}
			} finally {
				mc.entityRenderer.disableLightmap(pt);
			}
		}
	}

	/** Model pixels of the points that leave air-cut trails: right tip, left tip, right and left leading edge. */
	private static final String[] TRAIL_BONES = {"lamina_d_p4", "lamina_e_p4"};
	private static final double[][] TRAIL_POINTS = {
			{23.536, 27.376 - 11.616, 5.684}, {-23.536, 27.376 - 11.616, 5.684}};

	/** Model pixels of the tip of the blade p4 of a wing (right, left). */
	private static double[][] trailPoints(WingKind kind){
		WingShapes.Blade[] blades = BiomeWingPose.blades(kind);
		if (blades != null)
			for (WingShapes.Blade b : blades)
				if ("p4".equals(b.name))
					return new double[][]{{b.pivot[0], b.pivot[1] - b.length, b.pivot[2]}, {-b.pivot[0], b.pivot[1] - b.length, b.pivot[2]}};
		return TRAIL_POINTS;
	}
	private static final Map<String, double[]> TRAIL_BONES_NOW = new HashMap<String, double[]>();

	/**
	 * Air-cut trails, the brake pop and the take-off, in world space (camera relative). The wing
	 * points come from the same pose as the drawn wing, taken through the player's turn and lean.
	 */
	private static void drawEffects(Minecraft mc, BlockbenchRigModel rig, EntityPlayer player, Wing wing, float pt){
		double fx = player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.renderPosX;
		double fy = player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - RenderManager.renderPosY - player.yOffset;
		double fz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.renderPosZ;
		float yaw = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * pt;
		ExtendedProperties props = ExtendedProperties.For(player);
		float shrink = props.getPrevShrinkPct() + (props.getShrinkPct() - props.getPrevShrinkPct()) * pt;
		float scale = PLAYER_SCALE * (1.0F - 0.75F * shrink);
		double tilt = wing.prevTilt + (wing.tilt - wing.prevTilt) * pt;
		double roll = wing.prevRoll + (wing.roll - wing.prevRoll) * pt;
		double absX = fx + RenderManager.renderPosX, absY = fy + RenderManager.renderPosY, absZ = fz + RenderManager.renderPosZ;

		// Air cut: from cruise speed on (18 b/s is ~90%), stronger diving with the wings tucked.
		double cut = Math.min(1.0D, ArcaneWingPose.smooth((wing.speed3 - 10.0D) / 10.0D) + 0.8D * wing.state.dive);
		if (cut > 0.02D && wing.vanishing < 0){
			double phase = wing.prevPhase + (wing.phase - wing.prevPhase) * pt;
			double glide = (wing.prevGlide + (wing.glide - wing.prevGlide) * pt) * (1.0D - ArcaneWingPose.smooth(tilt / 70.0D));
			double fold = wing.prevFold + (wing.fold - wing.prevFold) * pt;
			double[][] tips = new double[2][];
			if (wing.kind == WingKind.EARTH){
				java.util.List<EarthWing.Block> blocks = EarthWing.pose(phase * ArcaneWingPose.PERIOD / EarthWing.PERIOD, glide, fold, wing.state);
				tips[0] = EarthWing.tip(blocks, 1);
				tips[1] = EarthWing.tip(blocks, -1);
			}else{
				pose(wing.kind, now() - wing.born, phase, glide, fold, 1.0D, wing.state);
				rig.computeBoneMatrices(wing.kind.restClip(), (float)wing.kind.restTime(), OVERRIDES, TRAIL_BONES_NOW);
				double[][] trailPoints = trailPoints(wing.kind);
				for (int i = 0; i < 2; i++){
					double[] m = TRAIL_BONES_NOW.get(TRAIL_BONES[i]);
					if (m != null) tips[i] = BlockbenchRigModel.transform(m, trailPoints[i][0], trailPoints[i][1], trailPoints[i][2]);
				}
			}
			double[][] points = new double[2][];
			for (int i = 0; i < 2; i++){
				double[] local = tips[i];
				if (local == null) continue;
				double[] w = WingEffects.toWorld(local, scale, tilt, roll, FlightPose.PIVOT * scale / PLAYER_SCALE, 180.0F - yaw);
				points[i] = new double[]{absX + w[0], absY + w[1], absZ + w[2]};
			}
			wing.trails.record(points, now());
		}else{
			wing.trails.fade();
		}
		WingEffects.drawTrails(mc, wing.trails, cut, now());
		if (wing.popAt >= 0) {
			if (!WingEffects.drawPop(mc, now() - wing.popAt, fx, fy + 1.1D * scale / PLAYER_SCALE, fz, 180.0F - yaw)) wing.popAt = -1;
		}
		if (wing.takeoffAt >= 0){
			if (!WingEffects.drawTakeoff(mc, now() - wing.takeoffAt, fx, wing.groundY - RenderManager.renderPosY, fz,
					fy + 1.2D * scale / PLAYER_SCALE, wing.dust)) wing.takeoffAt = -1;
		}
	}

	/**
	 * Tilts forward and rolls around a pivot at the chest, in the body's turned frame (the player's
	 * front is -Z there). Used for the player model and for the wing, so both lean together.
	 */
	private static void lean(Wing wing, float pt, float scale){
		double tilt = wing.prevTilt + (wing.tilt - wing.prevTilt) * pt;
		double roll = wing.prevRoll + (wing.roll - wing.prevRoll) * pt;
		if (Math.abs(tilt) < 0.05D && Math.abs(roll) < 0.05D) return;
		double pivot = FlightPose.PIVOT * scale / PLAYER_SCALE;
		GL11.glTranslated(0, pivot, 0);
		// Bank about the flight direction after lying down: rolled first, a lying body would swing sideways.
		GL11.glRotatef((float)-roll, 0, 0, 1);
		GL11.glRotatef((float)-tilt, 1, 0, 0);
		GL11.glTranslated(0, -pivot, 0);
	}

	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event){
		if (event.phase == TickEvent.Phase.START) inWorld = true;
	}

	/**
	 * While flying with AM2 wings: no walking animation (arms and legs still) and the take-off crouch.
	 * Then lays the model down like an elytra flight (the wing applies the same lean).
	 */
	@SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.LOWEST)
	public void onRenderPlayerPre(net.minecraftforge.client.event.RenderPlayerEvent.Pre event){
		if (!inWorld || posed != null || frozen != null) return;
		if (!AMCore.config.flightWings() || event.entityPlayer.getEntityId() == staged) return;
		Wing wing;
		synchronized (WINGS){
			wing = WINGS.get(event.entityPlayer.getEntityId());
		}
		if (wing == null || wing.vanishing >= 0) return;
		EntityPlayer target = event.entityPlayer;
		boolean crouching = wing.crouchUntil > now();
		boolean airborne = wing.fold < 0.5D;
		if (airborne || crouching){
			frozen = target;
			savedSwing = target.limbSwingAmount;
			savedPrevSwing = target.prevLimbSwingAmount;
			target.limbSwingAmount = target.prevLimbSwingAmount = 0;
			// Crouch only for the take-off; in the air, holding sneak (to go down) must not crouch the body.
			sneakForced = crouching || target.isSneaking();
			if (sneakForced){
				savedSneak = target.isSneaking();
				target.setSneaking(crouching);
			}
		}
		if (!AMCore.config.flightPose()) return;
		float pt = event.partialRenderTick;
		if (Math.abs(wing.prevTilt + (wing.tilt - wing.prevTilt) * pt) < 0.05D && Math.abs(wing.prevRoll + (wing.roll - wing.prevRoll) * pt) < 0.05D) return;
		EntityPlayer player = event.entityPlayer;
		Minecraft mc = Minecraft.getMinecraft();
		double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.renderPosX;
		double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - RenderManager.renderPosY - player.yOffset;
		double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.renderPosZ;
		if (player.isSneaking() && player != mc.thePlayer) y -= 0.125D;
		float yaw = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * pt;
		ExtendedProperties props = ExtendedProperties.For(player);
		float shrink = props.getPrevShrinkPct() + (props.getShrinkPct() - props.getPrevShrinkPct()) * pt;
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		GL11.glRotatef(180.0F - yaw, 0, 1, 0);
		lean(wing, pt, PLAYER_SCALE * (1.0F - 0.75F * shrink));
		GL11.glRotatef(-(180.0F - yaw), 0, 1, 0);
		GL11.glTranslated(-x, -y, -z);
		posed = player;
		// The face keeps looking where the player looks although the body lies down (only for this drawing).
		if (headTurned == null){
			headTurned = player;
			savedPitch = player.rotationPitch;
			savedPrevPitch = player.prevRotationPitch;
			player.rotationPitch = (float)FlightPose.headPitch(savedPitch, wing.tilt);
			player.prevRotationPitch = (float)FlightPose.headPitch(savedPrevPitch, wing.prevTilt);
		}
	}

	@SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.LOWEST, receiveCanceled = true)
	public void onRenderPlayerPost(net.minecraftforge.client.event.RenderPlayerEvent.Post event){
		if (posed != null && posed == event.entityPlayer){
			GL11.glPopMatrix();
			posed = null;
		}
		if (frozen != null && frozen == event.entityPlayer) unfreeze();
		if (headTurned == event.entityPlayer) restoreHead();
	}

	private static void restoreHead(){
		if (headTurned == null) return;
		headTurned.rotationPitch = savedPitch;
		headTurned.prevRotationPitch = savedPrevPitch;
		headTurned = null;
	}

	private static void unfreeze(){
		frozen.limbSwingAmount = savedSwing;
		frozen.prevLimbSwingAmount = savedPrevSwing;
		if (sneakForced) frozen.setSneaking(savedSneak);
		sneakForced = false;
		frozen = null;
	}

	private static boolean visible(Minecraft mc, EntityPlayer player){
		if (player.getEntityId() == staged) return false;
		if (player.isInvisible() || player.isDead) return false;
		if (player == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0) return false;
		if (player.getDistanceSqToEntity(mc.renderViewEntity) > MAX_DISTANCE * MAX_DISTANCE) return false;
		try {
			if (net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesMagicka.isPlayerEthereal(player)) return false;
		} catch (Throwable ignored) {
		}
		return true;
	}

	private static void draw(Minecraft mc, BlockbenchRigModel rig, EntityPlayer player, Wing wing, float pt, double magicFade){
		double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.renderPosX;
		double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - RenderManager.renderPosY - player.yOffset;
		double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.renderPosZ;
		if (player.isSneaking() && player != mc.thePlayer) y -= 0.125D;
		float yaw = player.prevRenderYawOffset + (player.renderYawOffset - player.prevRenderYawOffset) * pt;
		ExtendedProperties props = ExtendedProperties.For(player);
		float shrink = props.getPrevShrinkPct() + (props.getShrinkPct() - props.getPrevShrinkPct()) * pt;
		float scale = PLAYER_SCALE * (1.0F - 0.75F * shrink);

		double t = now() - wing.born;
		String anim = null;
		double animTime = 0;
		if (wing.vanishing >= 0){
			anim = "sumir";
			animTime = now() - wing.vanishing;
		}else if (t < wing.kind.grow){
			anim = "surgir";
			animTime = t;
		}
		// The model clip: the nature wing rests on the end of "surgir" (that hides its dry leaves).
		String clip = anim != null ? anim : wing.kind.restClip();
		double clipTime = anim != null ? animTime : wing.kind.restTime();
		double[] controls = wing.kind.controls(anim, animTime);
		double glide = wing.prevGlide + (wing.glide - wing.prevGlide) * pt;
		// The fast-flight sweep pushes the tips behind the back; with the body lying down that would
		// point them up, so it fades as the body tilts and the wings stay spread like a gliding bird.
		double tilt = wing.prevTilt + (wing.tilt - wing.prevTilt) * pt;
		glide *= 1.0D - ArcaneWingPose.smooth(tilt / 70.0D);
		double fold = wing.prevFold + (wing.fold - wing.prevFold) * pt;
		double phase = wing.prevPhase + (wing.phase - wing.prevPhase) * pt;
		// Single movements run on the frame clock: too quick for twenty steps a second.
		double time = now();
		WingBeats.apply(wing.state, wing.strokeAt < 0 ? -1 : time - wing.strokeAt, wing.landedAt < 0 ? -1 : time - wing.landedAt, wing.landHard);
		boolean earth = wing.kind == WingKind.EARTH;
		if (!earth) pose(wing.kind, t, phase, glide, fold, controls[0], wing.state);

		int light = player.getBrightnessForRender(pt);
		// The stones catch a little of the wing's own magic, so they do not vanish at night.
		if (earth) light = light / 65536 * 65536 + Math.max(light % 65536, 112);
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glTranslated(x, y, z);
			GL11.glRotatef(180.0F - yaw, 0, 1, 0);
			lean(wing, pt, scale);
			GL11.glScalef(scale, scale, scale);
			GL11.glEnable(GL12.GL_RESCALE_NORMAL);
			RenderHelper.enableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			GL11.glColor4f(1, 1, 1, 1);
			if (earth){
				double[] feet = {x + RenderManager.renderPosX, y + RenderManager.renderPosY, z + RenderManager.renderPosZ};
				drawEarth(mc, wing, anim, animTime, phase, glide, fold, feet, yaw, scale, magicFade);
			}else{
				rig.render(clip, (float)clipTime, OVERRIDES, 1, 1, 1, 1);
				if (!AMCore.config.NoGFX() && magicFade > 0.01D)
					drawMagic(mc, rig, wing, t, anim, animTime, clip, clipTime, controls[1], glide, fold, cameraAxes(180.0F - yaw), magicFade);
			}
		} finally {
			RenderHelper.disableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	/** The player whose wings a cinematic draws itself (drawInScene), or -1. */
	private static int staged = -1;

	public static void stage(int entityId){ staged = entityId; }

	/** Wings of a cinematic: not in WINGS, so nothing of the spell is switched on. */
	private static final Wing SCENE_WING = new Wing();

	/**
	 * The arcane wing on the back of a player that a cinematic moves, with the look of the spell. Call it with the
	 * player's own transform active (before RenderPlayerEvent.Post gives it back); the body faces renderYawOffset.
	 * @param grown 0..1, how far the wing has come out of the back
	 * @param broken 0..1, how far it has shattered
	 * @param phase of the beat, radians
	 * @param climb 0..1, how strongly it beats
	 * @param lying 0..1, how much the body lies along the flight
	 */
	public static void drawInScene(EntityPlayer player, float pt, double seconds, double grown, double broken, double phase,
			double glide, double fold, double climb, double lying){
		BlockbenchRigModel rig = model(WingKind.ARCANE);
		if (rig == null || grown <= 0 || broken >= 1) return;
		WingKind kind = WingKind.ARCANE;
		String anim = grown < 1 ? "surgir" : null;
		double animTime = grown * ArcaneWingPose.GROW_SECONDS;
		String clip = anim != null ? anim : kind.restClip();
		double clipTime = anim != null ? animTime : kind.restTime();
		double[] controls = kind.controls(anim, animTime);
		ArcaneWingPose.State state = SCENE_WING.state;
		state.climb = climb;
		state.lying = lying;
		state.rowing = 1;
		pose(kind, seconds, phase, glide, fold, controls[0], state);
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		int light = player.getBrightnessForRender(pt);
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glTranslated(player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.renderPosX,
					player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - RenderManager.renderPosY - player.yOffset,
					player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.renderPosZ);
			GL11.glRotatef(180.0F - player.renderYawOffset, 0, 1, 0);
			GL11.glScalef(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
			GL11.glEnable(GL12.GL_RESCALE_NORMAL);
			RenderHelper.enableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			GL11.glColor4f(1, 1, 1, 1);
			rig.renderBroken(clip, (float)clipTime, OVERRIDES, (float)broken);
			// The first half of the break takes the magic with it: what is left is a bare, dead frame.
			double life = Math.max(0, 1 - broken * 2);
			if (!AMCore.config.NoGFX() && life > 0)
				drawMagic(Minecraft.getMinecraft(), rig, SCENE_WING, seconds, anim, animTime, clip, clipTime, controls[1], glide, fold, currentAxes(), life);
		} finally {
			RenderHelper.disableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	/** Camera right and up in the space of the transform in use, whatever turned it. */
	private static double[][] currentAxes(){
		java.nio.FloatBuffer m = org.lwjgl.BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, m);
		double[] right = {m.get(0), m.get(4), m.get(8)}, up = {m.get(1), m.get(5), m.get(9)};
		normalize(right);
		normalize(up);
		return new double[][]{right, up};
	}

	private static final Map<String, double[]> BONES = new HashMap<String, double[]>();
	private static final Map<String, ResourceLocation> MAGIC_TEXTURES = new HashMap<String, ResourceLocation>();

	private static ResourceLocation magicTexture(String name){
		ResourceLocation loc = MAGIC_TEXTURES.get(name);
		if (loc == null){
			loc = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/" + name + ".png");
			MAGIC_TEXTURES.put(name, loc);
		}
		return loc;
	}

	/**
	 * The magic of the wing (ArcaneWingMagic, BiomeWingMagic) on top of the model, still inside the wing's
	 * transform: depth tested without writing depth, no culling or lighting, full bright; the mixed pieces
	 * first, then the added ones.
	 */
	private static void drawMagic(Minecraft mc, final BlockbenchRigModel rig, Wing wing, double t, String anim, double animTime,
			final String clip, final double clipTime, double presence, final double glide, final double fold, double[][] camera, double fade){
		final WingKind kind = wing.kind;
		rig.computeBoneMatrices(clip, (float)clipTime, OVERRIDES, BONES);
		double[] right = camera[0], up = camera[1];
		ArcaneWingMagic.PastPose past = new ArcaneWingMagic.PastPose() {
			@Override
			public Map<String, double[]> at(double when){
				Map<String, BlockbenchRigModel.BoneOverride> ov = new HashMap<String, BlockbenchRigModel.BoneOverride>();
				poseInto(ov, kind, when, when * Math.PI * 2 / ArcaneWingPose.PERIOD, glide, fold, 1.0D, ArcaneWingPose.State.NEUTRAL);
				Map<String, double[]> out = new HashMap<String, double[]>();
				rig.computeBoneMatrices(clip, (float)clipTime, ov, out);
				return out;
			}
		};
		java.util.List<ArcaneWingMagic.Quad> quads = kind == WingKind.ARCANE
				? ArcaneWingMagic.build(t, BONES, right, up, presence * fade, glide, fold, anim, animTime, past)
				: BiomeWingMagic.build(kind, t, BONES, right, up, presence * fade, glide, fold, anim, animTime, wing.bornOnGround, past);
		drawQuads(mc, quads);
	}

	/** Camera right and up in the wing's model space (undo the turn; the scale is uniform). */
	private static double[][] cameraAxes(float turn){
		double a = Math.toRadians(-turn), c = Math.cos(a), s = Math.sin(a);
		double[] right = rotateY(new double[]{net.minecraft.client.renderer.ActiveRenderInfo.rotationX, 0,
				net.minecraft.client.renderer.ActiveRenderInfo.rotationZ}, c, s);
		double[] up = rotateY(new double[]{net.minecraft.client.renderer.ActiveRenderInfo.rotationYZ,
				net.minecraft.client.renderer.ActiveRenderInfo.rotationXZ, net.minecraft.client.renderer.ActiveRenderInfo.rotationXY}, c, s);
		normalize(right);
		normalize(up);
		return new double[][]{right, up};
	}

	/** The earth wing: blocks coming out of the ground, assembled, or falling apart, and their magic. */
	private static void drawEarth(Minecraft mc, Wing wing, String anim, double animTime, double phase, double glide,
			double fold, double[] feet, float yaw, float scale, double magicFade){
		double beat = phase * ArcaneWingPose.PERIOD / EarthWing.PERIOD;
		java.util.List<EarthWing.Block> whole = EarthWing.pose(beat, glide, fold, wing.state);
		double assembly = "surgir".equals(anim) ? Math.min(1.0D, animTime / wing.kind.grow) : 1.0D;
		double fall = "sumir".equals(anim) ? Math.min(1.0D, animTime / wing.kind.vanish) : 0.0D;
		double floor = wing.fold > 0.5D ? 0.0D : EarthWing.NO_FLOOR;
		java.util.List<EarthWing.Block> shown = new java.util.ArrayList<EarthWing.Block>(whole.size());
		java.util.List<EarthWing.Block> loose = new java.util.ArrayList<EarthWing.Block>();
		for (EarthWing.Block block : whole){
			EarthWing.Block placed = block;
			if (assembly < 1){
				double[] origin = wing.bornOnGround ? fromBirth(wing, EarthWing.groundOrigin(block), feet, yaw, scale)
						: EarthWing.airOrigin(block);
				placed = EarthWing.assembling(block, assembly, origin, wing.bornOnGround);
				if (wing.bornOnGround) loose.addAll(EarthWing.soil(block, assembly, origin));
			}else if (fall > 0){
				placed = EarthWing.falling(block, fall, floor);
			}
			if (placed != null) shown.add(placed);
		}
		if (assembly >= 1 && fall <= 0 && fold < 0.5D) loose = EarthWing.dust(now() - wing.born, whole, glide, floor);
		if (wing.look == null) wing.look = EarthWingRenderer.look(mc.theWorld, wing.ground);
		java.util.List<EarthWing.Block> all = new java.util.ArrayList<EarthWing.Block>(shown);
		all.addAll(loose);
		GL11.glPushMatrix();
		GL11.glScalef(1 / 16.0F, 1 / 16.0F, 1 / 16.0F);
		EarthWingRenderer.draw(mc, wing.look, all);
		GL11.glPopMatrix();
		if (!AMCore.config.NoGFX() && magicFade > 0.01D){
			double[][] camera = cameraAxes(180.0F - yaw);
			drawQuads(mc, EarthWing.magic(shown, beat, camera[0], camera[1], assembly, fold, fall, magicFade));
		}
	}

	/**
	 * A point around where the wing was born (in the model pixels of that moment) seen from where the player
	 * is now: the blocks keep coming out of the same ground while the player takes off.
	 */
	private static double[] fromBirth(Wing wing, double[] local, double[] feet, float yaw, float scale){
		double pixel = scale / 16.0D;
		double born = Math.toRadians(180.0F - wing.birthYaw), nowTurn = Math.toRadians(yaw - 180.0F);
		double[] then = rotateY(new double[]{local[0] * pixel, local[1] * pixel, local[2] * pixel}, Math.cos(born), Math.sin(born));
		double[] offset = {wing.birthX + then[0] - feet[0], wing.birthY + then[1] - feet[1], wing.birthZ + then[2] - feet[2]};
		double[] back = rotateY(offset, Math.cos(nowTurn), Math.sin(nowTurn));
		return new double[]{back[0] / pixel, back[1] / pixel, back[2] / pixel};
	}

	/**
	 * Draws the magic pieces (model pixels), still inside the wing's transform: depth tested without writing
	 * depth, no culling or lighting, full bright; the mixed pieces first, then the added ones.
	 */
	private static void drawQuads(Minecraft mc, java.util.List<ArcaneWingMagic.Quad> quads){
		if (quads.isEmpty()) return;
		java.util.Collections.sort(quads, new java.util.Comparator<ArcaneWingMagic.Quad>() {
			@Override
			public int compare(ArcaneWingMagic.Quad x, ArcaneWingMagic.Quad y){
				if (x.blend != y.blend) return x.blend ? -1 : 1;
				return x.texture.compareTo(y.texture);
			}
		});

		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glScalef(1 / 16.0F, 1 / 16.0F, 1 / 16.0F);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			net.minecraft.client.renderer.Tessellator tess = net.minecraft.client.renderer.Tessellator.instance;
			String bound = null;
			boolean drawing = false, blending = false;
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			for (ArcaneWingMagic.Quad q : quads){
				if (!q.texture.equals(bound) || q.blend != blending){
					if (drawing) tess.draw();
					if (q.blend != blending){
						blending = q.blend;
						GL11.glBlendFunc(GL11.GL_SRC_ALPHA, blending ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE);
					}
					mc.renderEngine.bindTexture(magicTexture(q.texture));
					bound = q.texture;
					tess.startDrawingQuads();
					drawing = true;
				}
				double[] v = q.corners;
				float[] col = q.colors;
				double[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
				for (int i = 0; i < 4; i++){
					tess.setColorRGBA_F(col[i * 4], col[i * 4 + 1], col[i * 4 + 2], col[i * 4 + 3]);
					tess.addVertexWithUV(v[i * 3], v[i * 3 + 1], v[i * 3 + 2], uv[i][0], uv[i][1]);
				}
			}
			if (drawing) tess.draw();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	private static double[] rotateY(double[] v, double c, double s){
		return new double[]{v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c};
	}

	private static void normalize(double[] v){
		double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		if (l < 1e-6) return;
		v[0] /= l; v[1] /= l; v[2] /= l;
	}

	/** Poses the wing into OVERRIDES (the drawn wing). */
	private static void pose(WingKind kind, double t, double phase, double glide, double fold, double force, ArcaneWingPose.State state){
		for (BlockbenchRigModel.BoneOverride ov : OVERRIDES.values()) ov.reset();
		poseInto(OVERRIDES, kind, t, phase, glide, fold, force, state);
	}

	/**
	 * Movement of a wing as bone overrides: the arcane one (ArcaneWingPose) or a biome one (BiomeWingPose).
	 * @param t seconds since the wing appeared; phase: accumulated beat phase, radians
	 */
	private static void poseInto(final Map<String, BlockbenchRigModel.BoneOverride> into, WingKind kind, double t, double phase,
			double glide, double fold, double force, ArcaneWingPose.State state){
		if (kind == WingKind.ARCANE){
			ArcaneWingPose.poseState(phase, glide, fold, force, state, new ArcaneWingPose.Sink() {
				@Override
				public void bone(String bone, float dz, float rx, float ry, float rz){
					BlockbenchRigModel.BoneOverride ov = override(into, bone);
					ov.dz = dz;
					ov.drx = rx;
					ov.dry = ry;
					ov.drz = rz;
				}
			});
			return;
		}
		BiomeWingPose.pose(kind, t, phase, glide, fold, force, state, new BiomeWingPose.Sink() {
			@Override
			public void bone(String bone, float dx, float dy, float dz, float rx, float ry, float rz, float sx, float sy, float sz){
				BlockbenchRigModel.BoneOverride ov = override(into, bone);
				ov.dx = dx;
				ov.dy = dy;
				ov.dz = dz;
				ov.drx = rx;
				ov.dry = ry;
				ov.drz = rz;
				ov.sx = sx;
				ov.sy = sy;
				ov.sz = sz;
			}
		});
	}

	private static BlockbenchRigModel.BoneOverride override(Map<String, BlockbenchRigModel.BoneOverride> into, String bone){
		BlockbenchRigModel.BoneOverride ov = into.get(bone);
		if (ov == null){
			ov = new BlockbenchRigModel.BoneOverride();
			into.put(bone, ov);
		}else{
			ov.reset();
		}
		return ov;
	}
}
