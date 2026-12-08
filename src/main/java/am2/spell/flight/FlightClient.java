package am2.spell.flight;

import am2.buffs.BuffList;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;

/**
 * Client half of AM2 Flight: keeps the local player's state and limits flight speed while any
 * AM2 flight (toggled spell or potion) is active, whatever adds the acceleration (boots, armor,
 * potions, other mods). Movement is client-authoritative in 1.7.10, so the limit is applied to
 * the actual displacement at the end of the player tick, averaged over about one second.
 */
@SideOnly(Side.CLIENT)
public final class FlightClient {
	private static final float VANILLA_FLY_SPEED = 0.05F;

	private static volatile float capHorizontal = 28.0F;
	private static volatile float capVertical = 28.0F;
	private static volatile float cruise = 18.0F;
	/** Server says whether the Free/Glide movement is on (config Flight_Physics). */
	private static volatile boolean physics = true;

	/** Current velocity of the Free/Glide movement, blocks per tick. */
	private double[] velocity = new double[3];
	/** Motion the player had at the end of the last tick: any change since then came from outside. */
	private double[] motionAtEnd;
	/** How much of the vertical motion really moves the player here, and what this tick asked for (NaN: none). */
	private final FlightRules.VerticalShare share = new FlightRules.VerticalShare();
	private double askedY = Double.NaN;
	private boolean flySpeedTouched;
	/** Weighted flight: ticks flying (wing beat), jump of the last tick and wing rest after a beat. */
	private int flightTicks, flapCooldown;
	private boolean lastJump;
	/** Pulling up out of a dive (S while diving or gliding); the last tick's ground contact and speed. */
	private boolean pullingUp, lastOnGround = true;
	private double lastSpeed;
	private double brakePunchReady;
	private final FlightPhysics.Input input = new FlightPhysics.Input();
	/** Gliding right now (sprinting forward in the air). */
	private static volatile boolean gliding;

	/** Take-off from the ground: ticks of crouch left (0 = none), then the jump. */
	private static volatile int takeoffTicks;
	private static final int TAKEOFF_CROUCH = 6;
	private static final double TAKEOFF_JUMP = 12.0D / 20.0D;
	/** Screen shake and speed lines (System.nanoTime seconds). */
	private static double shakeUntil, linesUntil;
	private static final double SHAKE_SECONDS = 0.5D, LINES_SECONDS = 0.45D;
	private float shakeYaw, shakePitch;
	private final java.util.Random random = new java.util.Random();

	/** A short camera tremor, as the one after take-off. */
	public static void shake(double seconds){
		shakeUntil = Math.max(shakeUntil, now() + seconds);
	}

	private static double now(){
		return System.nanoTime() / 1.0e9D;
	}

	private final double[] horizontal = new double[FlightRules.WINDOW];
	private final double[] vertical = new double[FlightRules.WINDOW];
	private int slot;

	private FlightClient() {}

	private static FlightClient registered;

	/**
	 * Goes on flying at that velocity (blocks per tick), as after passing through the Recall portal or
	 * logging in in the air: it is not a take-off, so there is no opening beat.
	 */
	public static void resume(double x, double y, double z){
		if (registered == null) return;
		registered.velocity = new double[]{x, y, z};
		registered.motionAtEnd = new double[]{x, y, z};
		registered.flightTicks = Math.max(registered.flightTicks, 1);
		registered.clear();
	}

	public static void register(){
		FlightClient client = new FlightClient();
		registered = client;
		MinecraftForge.EVENT_BUS.register(client);
		FMLCommonHandler.instance().bus().register(client);
		WingClient.register();
	}

	/** Short notice above the hotbar while there are no wings to show the state. */
	private static volatile String notice;
	private static volatile long noticeUntil;
	private static final long NOTICE_MS = 3000L;

	/** Speed potion factor of this tick, applied to the cruise and to both caps. */
	private double boost = 1.0D;
	private static String loggedLimits;

	static int speedLevel(EntityPlayer player){
		net.minecraft.potion.PotionEffect effect = player.getActivePotionEffect(net.minecraft.potion.Potion.moveSpeed);
		return effect == null ? 0 : effect.getAmplifier() + 1;
	}

	/** FLIGHT_STATE packet from the server. */
	public static void onState(int entityId, boolean on, float maxHorizontal, float maxVertical, boolean physicsOn, float cruiseSpeed){
		physics = physicsOn;
		if (cruiseSpeed > 0) cruise = cruiseSpeed;
		boolean changed = FlightToggle.clientEntityId == entityId && FlightToggle.clientOn != on
				|| FlightToggle.clientEntityId != entityId && on;
		FlightToggle.clientEntityId = entityId;
		FlightToggle.clientOn = on;
		if (changed){
			notice = net.minecraft.util.StatCollector.translateToLocal(on ? "am2.flight.hud.on" : "am2.flight.hud.off");
			noticeUntil = Minecraft.getSystemTime() + NOTICE_MS;
			EntityPlayer self = Minecraft.getMinecraft().thePlayer;
			if (on && self != null && self.onGround && !self.capabilities.isCreativeMode) takeoffTicks = TAKEOFF_CROUCH;
			if (!on) takeoffTicks = 0;
		}
		if (maxHorizontal > 0) capHorizontal = maxHorizontal;
		if (maxVertical > 0) capVertical = maxVertical;
		// the server decides these: written down so a slow flight on a server can be explained from the log
		String limits = "horizontal " + maxHorizontal + ", vertical " + maxVertical + ", cruise " + cruiseSpeed + ", physics " + physicsOn;
		if (!limits.equals(loggedLimits)){
			loggedLimits = limits;
			am2.LogHelper.info("AM2.5 Flight limits from the server: %s", limits);
		}
	}

	private static boolean limited(EntityPlayer player){
		if (player.capabilities.isCreativeMode || !player.capabilities.isFlying || player.ridingEntity != null) return false;
		return FlightToggle.isOn(player) || player.isPotionActive(BuffList.flight.id);
	}

	/** Blocks of air under the feet, looking up to 4 blocks down (99 when there is nothing). */
	private static double groundBelow(EntityPlayer player){
		double feet = player.boundingBox.minY;
		int x = (int)Math.floor(player.posX), z = (int)Math.floor(player.posZ);
		int y0 = (int)Math.floor(feet);
		for (int y = y0; y >= y0 - 4; y--){
			if (player.worldObj.getBlock(x, y, z).getMaterial().blocksMovement())
				return Math.max(0, feet - (y + 1));
		}
		return 99;
	}

	public static boolean isGliding(){
		return gliding;
	}

	/**
	 * Runs last, before the player moves this tick. With the Free/Glide movement on, vanilla flight
	 * input is switched off (fly speed 0) and the velocity comes from FlightPhysics; otherwise AM2
	 * flight uses the vanilla fly speed, whatever another mod wrote.
	 */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onLivingUpdate(LivingEvent.LivingUpdateEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (event.entityLiving != mc.thePlayer) return;
		EntityPlayer player = mc.thePlayer;
		askedY = Double.NaN;
		if (takeoffTicks > 0){
			// Crouch for a moment (the wings draw it), then jump into the air.
			player.motionX *= 0.3D;
			player.motionZ *= 0.3D;
			if (--takeoffTicks == 0 && FlightToggle.isOn(player)){
				player.capabilities.isFlying = true;
				player.sendPlayerAbilities();
				player.motionY = TAKEOFF_JUMP / share.get();
				velocity = new double[]{player.motionX, TAKEOFF_JUMP, player.motionZ};
				motionAtEnd = null;
				flightTicks = 1; // the jump is the take-off; no extra lift in the air
				shakeUntil = now() + SHAKE_SECONDS;
				linesUntil = now() + LINES_SECONDS;
			}
			return;
		}
		if (!limited(player)){
			gliding = false;
			pullingUp = false;
			lastOnGround = player.onGround;
			lastSpeed = 0;
			velocity = new double[3];
			motionAtEnd = null;
			flightTicks = 0;
			if (flySpeedTouched){
				flySpeedTouched = false;
				if (player.capabilities.getFlySpeed() == 0F) player.capabilities.setFlySpeed(VANILLA_FLY_SPEED);
			}
			return;
		}
		if (!physics){
			gliding = false;
			if (player.capabilities.getFlySpeed() != VANILLA_FLY_SPEED) player.capabilities.setFlySpeed(VANILLA_FLY_SPEED);
			return;
		}
		player.capabilities.setFlySpeed(0F);
		flySpeedTouched = true;
		net.minecraft.util.MovementInput input = mc.thePlayer.movementInput;
		double forward = Math.signum(input.moveForward), strafe = Math.signum(input.moveStrafe);
		double vertical = (input.jump ? 1 : 0) - (input.sneak ? 1 : 0);
		boost = FlightRules.speedFactor(speedLevel(player));
		double cap = capHorizontal * boost / 20.0D;
		double speedNow = Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]);
		// S while diving or gliding pulls up instead of turning back; it ends slow, hovering.
		if (forward < 0 && !pullingUp && (gliding || velocity[1] < -0.45D) && speedNow > FlightPhysics.PULL_UP_END) pullingUp = true;
		if (pullingUp && (forward >= 0 || speedNow <= FlightPhysics.PULL_UP_END || player.onGround)) pullingUp = false;
		gliding = !pullingUp && player.isSprinting() && forward > 0 && !player.onGround;
		// Landing fast: a short slide on the ground, a light shake and the wings fold (walking again).
		if (player.onGround && !lastOnGround && lastSpeed > 12.0D / 20.0D){
			velocity[0] *= 0.22D;
			velocity[2] *= 0.22D;
			velocity[1] = 0;
			pullingUp = false;
			player.capabilities.isFlying = false;
			player.sendPlayerAbilities();
			shakeUntil = now() + SHAKE_SECONDS * 0.7D;
			fovPunch(0.08D);
			lastOnGround = true;
			lastSpeed = 0;
			player.motionX = velocity[0];
			player.motionY = 0;
			player.motionZ = velocity[2];
			return;
		}
		lastOnGround = player.onGround;
		if (motionAtEnd != null){
			// Knockback, explosions, boots and other mods push between ticks: keep their push. Only real
			// impulses count; small differences of the player's own motion must not pile up every tick.
			double px = player.motionX - motionAtEnd[0], py = player.motionY - motionAtEnd[1], pz = player.motionZ - motionAtEnd[2];
			if (px * px + py * py + pz * pz > 0.08D * 0.08D){
				velocity[0] += px;
				velocity[1] += py;
				velocity[2] += pz;
			}
		}
		boolean jumpEdge = input.jump && !lastJump;
		lastJump = input.jump;
		if (flapCooldown > 0) flapCooldown--;
		if (pullingUp){
			velocity = FlightPhysics.pullUp(velocity, player.rotationYaw);
		}else if (gliding){
			velocity = FlightPhysics.glide(velocity, player.rotationYaw, player.rotationPitch, strafe, cap,
					Math.min(FlightPhysics.CRUISE * boost, cap));
		}else{
			FlightPhysics.Input in = this.input;
			in.yaw = player.rotationYaw;
			in.pitch = player.rotationPitch;
			in.forward = forward;
			in.strafe = strafe;
			in.vertical = vertical;
			in.time = flightTicks / 20.0D;
			in.cruise = Math.min(cruise * boost / 20.0D, cap);
			in.max = cap;
			in.groundBelow = groundBelow(player);
			in.flap = jumpEdge && flapCooldown == 0 && flightTicks > 2;
			if (in.flap){
				flapCooldown = FlightPhysics.FLAP_COOLDOWN;
				WingClient.beat(player.getEntityId(), WingBeats.JUMP);
				am2.network.AMNetHandler.INSTANCE.sendPacketToServer(am2.network.AMPacketIDs.WING_BEAT, new byte[0]);
			}
			velocity = FlightPhysics.weighted(velocity, in);
		}
		// Taking off in the air: the wings open with a strong beat.
		if (flightTicks == 0 && !player.onGround) velocity[1] = Math.max(velocity[1], FlightPhysics.TAKEOFF_LIFT);
		flightTicks++;
		// A hard brake narrows the view for a moment (once per brake).
		double speedAfter = Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]);
		if (forward < 0 && !pullingUp && speedNow - speedAfter > 0.11D && speedNow > 0.6D && now() > brakePunchReady){
			fovPunch(-0.06D);
			brakePunchReady = now() + 0.8D;
			WingClient.brakePop(player.getEntityId());
		}
		lastSpeed = speedAfter;
		player.motionX = velocity[0];
		// Right after this event, vanilla flight (EntityPlayerSP.onLivingUpdate) adds a fixed 0.15 per
		// tick down for sneak and up for jump. Cancel it in advance, or holding the key piles speed on
		// top of ours until the limiter cuts it (the "stutter" when descending with shift). It reads
		// the keys of this tick, so the same keys are read here.
		double vanillaPush = 0;
		if (player.capabilities.isFlying){
			if (mc.gameSettings.keyBindSneak.getIsKeyPressed()) vanillaPush -= 0.15D;
			if (mc.gameSettings.keyBindJump.getIsKeyPressed()) vanillaPush += 0.15D;
		}
		// Where the game moves only part of the vertical motion (a pack patch), ask for more of it.
		askedY = player.capabilities.isFlying ? velocity[1] / share.get() : Double.NaN;
		player.motionY = (askedY == askedY ? askedY : velocity[1]) - vanillaPush;
		player.motionZ = velocity[2];
	}

	@SubscribeEvent
	public void onPlayerTick(TickEvent.PlayerTickEvent event){
		if (event.phase != TickEvent.Phase.END || event.side != cpw.mods.fml.relauncher.Side.CLIENT) return;
		EntityPlayer player = event.player;
		if (player != Minecraft.getMinecraft().thePlayer) return;
		if (!limited(player)){
			clear();
			return;
		}
		if (askedY == askedY && !player.isCollidedVertically && !player.onGround) share.sample(askedY, player.posY - player.prevPosY);
		askedY = Double.NaN;
		try {
			limit(player);
		} finally {
			// The next step starts from what really happened (walls, the limiter, other mods).
			double dx = player.posX - player.prevPosX, dy = player.posY - player.prevPosY, dz = player.posZ - player.prevPosZ;
			velocity = Math.abs(dx) > FlightRules.TELEPORT_JUMP || Math.abs(dy) > FlightRules.TELEPORT_JUMP || Math.abs(dz) > FlightRules.TELEPORT_JUMP
					? new double[3] : new double[]{dx, dy, dz};
			motionAtEnd = new double[]{player.motionX, player.motionY, player.motionZ};
		}
	}

	private void limit(EntityPlayer player){
		double dx = player.posX - player.prevPosX;
		double dz = player.posZ - player.prevPosZ;
		double dy = player.posY - player.prevPosY;
		double h = Math.sqrt(dx * dx + dz * dz);
		if (h > FlightRules.TELEPORT_JUMP || Math.abs(dy) > FlightRules.TELEPORT_JUMP){
			clear();
			return;
		}

		double allowH = FlightRules.allowedStep(sumExceptCurrent(horizontal), capHorizontal * boost);
		double allowV = FlightRules.allowedStep(sumExceptCurrent(vertical), capVertical * boost);
		double nx = player.posX, ny = player.posY, nz = player.posZ;
		boolean moved = false;
		if (h > allowH){
			double scale = h > 0 ? allowH / h : 0;
			nx = player.prevPosX + dx * scale;
			nz = player.prevPosZ + dz * scale;
			player.motionX *= scale;
			player.motionZ *= scale;
			h = allowH;
			moved = true;
		}
		if (Math.abs(dy) > allowV){
			double scale = allowV / Math.abs(dy);
			ny = player.prevPosY + dy * scale;
			player.motionY *= scale;
			dy = Math.signum(dy) * allowV;
			moved = true;
		}
		if (moved) player.setPosition(nx, ny, nz);

		// Keep the next tick's velocity inside the cap too, so the limiter rarely has to pull back.
		double perTickH = capHorizontal * boost / 20.0D;
		double motionH = Math.sqrt(player.motionX * player.motionX + player.motionZ * player.motionZ);
		if (motionH > perTickH){
			player.motionX *= perTickH / motionH;
			player.motionZ *= perTickH / motionH;
		}
		double perTickV = capVertical * boost / 20.0D;
		if (Math.abs(player.motionY) > perTickV) player.motionY = Math.signum(player.motionY) * perTickV;

		horizontal[slot] = h;
		vertical[slot] = Math.abs(dy);
		slot = (slot + 1) % FlightRules.WINDOW;
	}

	/** Field of view punch: opens (take-off, landing) or narrows (hard brake) and settles back. */
	private static double fovKickAt = -1, fovKickAmount;
	private static final double FOV_KICK_SECONDS = 0.45D;

	static void takeoffKick(){
		fovPunch(0.12D);
	}

	static void fovPunch(double amount){
		fovKickAt = now();
		fovKickAmount = amount;
	}

	@SubscribeEvent
	public void onFov(net.minecraftforge.client.event.FOVUpdateEvent event){
		// Wider view at speed with open wings (eased by FlightCamera, then by Minecraft's own FOV smoothing).
		if (event.entity == Minecraft.getMinecraft().thePlayer) event.newfov *= FlightCamera.fovFactor();
		if (fovKickAt < 0) return;
		double t = now() - fovKickAt;
		if (t > FOV_KICK_SECONDS){ fovKickAt = -1; return; }
		event.newfov *= (float)(1.0D + fovKickAmount * Math.sin(Math.PI * t / FOV_KICK_SECONDS));
	}

	/** Light camera shake after take-off: a random offset only while the frame is drawn. */
	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event){
		EntityPlayer player = Minecraft.getMinecraft().thePlayer;
		if (player == null) return;
		if (event.phase == TickEvent.Phase.START){
			double left = shakeUntil - now();
			if (left <= 0){ shakeYaw = shakePitch = 0; return; }
			float amount = (float)(1.4D * left / SHAKE_SECONDS);
			shakeYaw = (float)random.nextGaussian() * amount;
			shakePitch = (float)random.nextGaussian() * amount;
			player.rotationYaw += shakeYaw; player.prevRotationYaw += shakeYaw;
			player.rotationPitch += shakePitch; player.prevRotationPitch += shakePitch;
		}else if (shakeYaw != 0 || shakePitch != 0){
			player.rotationYaw -= shakeYaw; player.prevRotationYaw -= shakeYaw;
			player.rotationPitch -= shakePitch; player.prevRotationPitch -= shakePitch;
			shakeYaw = shakePitch = 0;
		}
	}

	/**
	 * Speed lines: thin white streaks from the screen edges towards the centre, strong for a moment
	 * at take-off and faint when flying near top speed.
	 */
	private void drawSpeedLines(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null || mc.gameSettings.thirdPersonView != 0 && mc.gameSettings.hideGUI) return;
		double burst = Math.max(0, (linesUntil - now()) / LINES_SECONDS);
		double speed = Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]) * 20.0D;
		double fast = limited(mc.thePlayer) ? ArcaneWingPose.smooth((speed - 20.0D) / 8.0D) * 0.45D : 0;
		double strength = Math.max(burst, fast);
		if (strength < 0.02D || am2.AMCore.config.NoGFX()) return;
		int w = event.resolution.getScaledWidth(), h = event.resolution.getScaledHeight();
		double cx = w / 2.0D, cy = h / 2.0D, far = Math.sqrt(cx * cx + cy * cy);
		org.lwjgl.opengl.GL11.glPushAttrib(org.lwjgl.opengl.GL11.GL_ENABLE_BIT | org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT);
		org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_TEXTURE_2D);
		org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
		org.lwjgl.opengl.GL11.glBlendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
		net.minecraft.client.renderer.Tessellator tess = net.minecraft.client.renderer.Tessellator.instance;
		tess.startDrawingQuads();
		int count = (int)(18 + 26 * strength);
		for (int i = 0; i < count; i++){
			double a = random.nextDouble() * Math.PI * 2;
			double c = Math.cos(a), s = Math.sin(a);
			double outer = far * (1.02D + random.nextDouble() * 0.1D);
			double inner = far * (0.62D + random.nextDouble() * 0.25D) - far * 0.15D * strength;
			double width = 0.6D + random.nextDouble() * 1.4D;
			double px = -s * width, py = c * width;
			float alpha = (float)(strength * (0.25D + random.nextDouble() * 0.45D));
			tess.setColorRGBA_F(1F, 1F, 1F, 0F);
			tess.addVertex(cx + c * inner, cy + s * inner, 0);
			tess.addVertex(cx + c * inner, cy + s * inner, 0);
			tess.setColorRGBA_F(1F, 1F, 1F, alpha);
			tess.addVertex(cx + c * outer + px, cy + s * outer + py, 0);
			tess.addVertex(cx + c * outer - px, cy + s * outer - py, 0);
		}
		tess.draw();
		org.lwjgl.opengl.GL11.glPopAttrib();
		org.lwjgl.opengl.GL11.glColor4f(1F, 1F, 1F, 1F);
	}

	@SubscribeEvent
	public void onOverlay(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event){
		if (event.type != net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) return;
		drawSpeedLines(event);
		String text = notice;
		long left = noticeUntil - Minecraft.getSystemTime();
		if (text == null || left <= 0) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null || mc.gameSettings.hideGUI) return;
		int alpha = (int)Math.min(255, left * 255 / 500);
		if (alpha < 8) return;
		int width = event.resolution.getScaledWidth(), height = event.resolution.getScaledHeight();
		org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND);
		org.lwjgl.opengl.GL11.glBlendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
		mc.fontRenderer.drawStringWithShadow(text, (width - mc.fontRenderer.getStringWidth(text)) / 2, height - 72, (alpha << 24) | 0xBFE4FF);
		org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_BLEND);
	}

	@SubscribeEvent
	public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event){
		FlightToggle.clientOn = false;
		FlightToggle.clientEntityId = Integer.MIN_VALUE;
		clear();
	}

	/** Sum of the window except the slot about to be overwritten (the oldest tick). */
	private double sumExceptCurrent(double[] window){
		double sum = 0;
		for (int i = 0; i < window.length; i++)
			if (i != slot) sum += window[i];
		return sum;
	}

	private void clear(){
		for (int i = 0; i < FlightRules.WINDOW; i++){
			horizontal[i] = 0;
			vertical[i] = 0;
		}
	}
}
