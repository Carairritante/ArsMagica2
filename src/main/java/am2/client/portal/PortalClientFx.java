package am2.client.portal;

import am2.AMCore;
import am2.entities.EntityRecallPortal;
import am2.particles.AMParticle;
import am2.particles.ParticleApproachPoint;
import am2.spell.flight.FlightClient;
import am2.spell.portal.PortalRules;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * What surrounds an open Recall portal on the client: the humming loop, sparks drawn into it from around
 * the oval, and a short camera tremor when a big one tears open nearby.
 */
@SideOnly(Side.CLIENT)
public final class PortalClientFx {
	private static final String HUM = "arsmagica2:portal.hum";
	private static final Map<EntityRecallPortal, Hum> HUMS = new WeakHashMap<EntityRecallPortal, Hum>();
	private static final Random RANDOM = new Random();

	private PortalClientFx(){}

	/** Once per client tick for each portal. */
	public static void tick(EntityRecallPortal portal){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null) return;
		int size = portal.getPortalSize();
		float shown = PortalRules.shown(portal.getAge(), portal.getLifetime(), size);
		Hum hum = HUMS.get(portal);
		if (hum == null){
			if (portal.getAge() < 10 && size >= PortalRules.BASE_SIZE && !AMCore.config.NoGFX()
					&& mc.thePlayer.getDistanceToEntity(portal) < PortalRules.watchDistance(size) * 1.5D)
				FlightClient.shake(0.35D + 0.1D * (size - PortalRules.BASE_SIZE));
		}
		// started again if the sound system dropped it
		if (hum == null || hum.ticks > 40 && !mc.getSoundHandler().isSoundPlaying(hum)){
			hum = new Hum(portal);
			HUMS.put(portal, hum);
			mc.getSoundHandler().playSound(hum);
		}
		if (shown > 0.6F && !AMCore.config.NoGFX()) sparks(portal, size);
	}

	private static void sparks(EntityRecallPortal portal, int size){
		double halfWidth = PortalRules.width(size) / 2.0D, halfHeight = PortalRules.halfHeight(size);
		int color = portal.getColor();
		float r = (color >> 16 & 255) / 255.0F, g = (color >> 8 & 255) / 255.0F, b = (color & 255) / 255.0F;
		int count = (AMCore.config.LowGFX() ? 1 : 2) + size / 2;
		for (int i = 0; i < count; i++){
			double angle = RANDOM.nextDouble() * Math.PI * 2.0D, reach = 1.15D + RANDOM.nextDouble() * 0.35D;
			double up = PortalRules.middle(size) + Math.sin(angle) * halfHeight * reach;
			if (up < 0.05D) continue;
			double[] from = PortalRules.offset((RANDOM.nextDouble() - 0.5D) * (1.2D + 0.3D * size),
					Math.cos(angle) * halfWidth * reach, portal.getFacing());
			double[] to = PortalRules.offset(0.0D, Math.cos(angle) * halfWidth * 0.85D, portal.getFacing());
			double x = portal.posX + from[0], y = portal.posY + up, z = portal.posZ + from[1];
			double tx = portal.posX + to[0], ty = portal.posY + PortalRules.middle(size) + Math.sin(angle) * halfHeight * 0.85D,
					tz = portal.posZ + to[1];
			AMParticle spark = (AMParticle)AMCore.proxy.particleManager.spawn(portal.worldObj, "sparkle2", x, y, z);
			if (spark == null) continue;
			double distance = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
			spark.setMaxAge(18);
			spark.setParticleScale(0.12F + 0.05F * size);
			spark.setRGBColorF(0.5F + r / 2.0F, 0.5F + g / 2.0F, 0.5F + b / 2.0F);
			spark.AddParticleController(new ParticleApproachPoint(spark, tx, ty, tz, Math.max(0.06D, distance / 15.0D), 0.1D, 1, false));
		}
	}

	/** The loop at the portal: swells while it opens and fades while it closes. */
	private static final class Hum extends MovingSound {
		private final EntityRecallPortal portal;
		private final float full;
		int ticks;

		Hum(EntityRecallPortal portal){
			super(new ResourceLocation(HUM));
			this.portal = portal;
			int size = portal.getPortalSize();
			// above 1 the volume also carries farther: 16 blocks per unit
			full = 0.55F + 0.15F * size;
			repeat = true;
			field_147665_h = 0;
			field_147666_i = ISound.AttenuationType.LINEAR;
			field_147663_c = 1.15F - 0.06F * size;
			volume = 0.01F;
			xPosF = (float)portal.posX;
			yPosF = (float)(portal.posY + PortalRules.middle(size));
			zPosF = (float)portal.posZ;
		}

		@Override
		public void update(){
			ticks++;
			if (portal.isDead || portal.worldObj != Minecraft.getMinecraft().theWorld){
				donePlaying = true;
				return;
			}
			volume = Math.max(0.01F, full * PortalRules.shown(portal.getAge(), portal.getLifetime(), portal.getPortalSize()));
		}
	}
}
