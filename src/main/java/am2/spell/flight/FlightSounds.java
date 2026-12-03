package am2.spell.flight;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Sounds of AM2 flight (client only). Made in code with earshot (MIT) and checked by measurement, not recordings:
 * wind in the ears of the flier (loop, louder and higher with speed), wing beats heard by everyone near,
 * the air brake, the take-off and the heavy landing.
 */
final class FlightSounds {
	static final String WIND = "arsmagica2:flight.wind", FLAP = "arsmagica2:flight.flap", BRAKE = "arsmagica2:flight.brake",
			LAND = "arsmagica2:flight.land", TAKEOFF = "arsmagica2:flight.takeoff";
	/** The wind starts above this speed (blocks per second) and is full at WIND_FULL. */
	static final double WIND_START = 6.0D, WIND_FULL = 28.0D;

	private static Wind wind;

	private FlightSounds() {}

	/** Wind volume for a speed (blocks per second), 0..1. */
	static double windVolume(double speed){
		return ArcaneWingPose.smooth((speed - WIND_START) / (WIND_FULL - WIND_START));
	}

	/** Wind pitch for a speed: deeper when slow, rushing higher when fast. */
	static double windPitch(double speed){
		return 0.75D + 0.55D * Math.min(1.0D, Math.max(0, speed / WIND_FULL));
	}

	/** True when the beat phase passed the downstroke (the wing going down fastest) this tick. */
	static boolean downstroke(double prevPhase, double phase){
		return Math.floor((phase - Math.PI) / (Math.PI * 2)) > Math.floor((prevPhase - Math.PI) / (Math.PI * 2));
	}

	static void flap(World world, Entity entity, double strength){
		float volume = (float)Math.min(1.0D, 0.25D + 0.45D * strength);
		world.playSound(entity.posX, entity.posY, entity.posZ, FLAP, volume, 0.9F + world.rand.nextFloat() * 0.2F, false);
	}

	static void brake(World world, Entity entity){
		world.playSound(entity.posX, entity.posY, entity.posZ, BRAKE, 0.8F, 0.95F + world.rand.nextFloat() * 0.1F, false);
	}

	static void takeoff(World world, Entity entity, double feet){
		world.playSound(entity.posX, feet, entity.posZ, TAKEOFF, 0.9F, 0.95F + world.rand.nextFloat() * 0.1F, false);
	}

	static void land(World world, Entity entity, double feet){
		world.playSound(entity.posX, feet, entity.posZ, LAND, 1.0F, 0.9F + world.rand.nextFloat() * 0.15F, false);
	}

	/**
	 * Keeps the wind of the local player going while flying with wings.
	 * @param speed speed of the local player, blocks per second (horizontal and vertical)
	 * @param flying flying with open wings
	 */
	static void tickWind(Minecraft mc, double speed, boolean flying){
		if (wind != null && (wind.isDonePlaying() || !mc.getSoundHandler().isSoundPlaying(wind)) && wind.ticks > 2) wind = null;
		if (wind == null){
			if (!flying || windVolume(speed) < 0.02D || mc.thePlayer == null) return;
			wind = new Wind(mc.thePlayer);
			mc.getSoundHandler().playSound(wind);
		}
		wind.target = flying ? windVolume(speed) : 0;
		wind.targetPitch = windPitch(speed);
	}

	static void stopWind(){
		if (wind != null) wind.stop();
		wind = null;
	}

	/** The wind loop: follows the player and eases to the volume and pitch of the speed; fades out and ends when slow. */
	private static final class Wind extends MovingSound {
		private final EntityPlayer player;
		double target, targetPitch = 1.0D, level = 0.02D, pitch = 1.0D;
		int ticks, quiet;

		Wind(EntityPlayer player){
			super(new ResourceLocation(WIND));
			this.player = player;
			this.repeat = true;
			this.field_147665_h = 0;
			this.field_147666_i = ISound.AttenuationType.NONE;
			this.volume = (float)level;
			this.field_147663_c = 1.0F;
			follow();
		}

		void stop(){
			donePlaying = true;
		}

		private void follow(){
			xPosF = (float)player.posX;
			yPosF = (float)player.posY;
			zPosF = (float)player.posZ;
		}

		@Override
		public void update(){
			ticks++;
			if (player.isDead || player != Minecraft.getMinecraft().thePlayer){
				donePlaying = true;
				return;
			}
			level += (target - level) * (target > level ? 0.12D : 0.08D);
			pitch += (targetPitch - pitch) * 0.1D;
			quiet = level < 0.015D ? quiet + 1 : 0;
			if (quiet > 10){
				donePlaying = true;
				return;
			}
			volume = (float)Math.max(0.001D, level * 0.85D);
			field_147663_c = (float)pitch;
			follow();
		}
	}
}
