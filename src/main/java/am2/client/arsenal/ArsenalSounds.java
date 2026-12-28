package am2.client.arsenal;

import am2.AMCore;
import am2.client.arsenal.ArsenalRenderer.Show;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * What the Arsenal of Kings sounds like, played by every game that draws the show from the same clock: the gates
 * opening, a choir that rises while the caster channels, the release, eight volleys, the giant sword falling and
 * the final blow (and a stranger layer when it is the Infinity Sword). Few sounds, all made for it.
 */
final class ArsenalSounds {
	/** The sounds, in sounds.json. */
	private static final String GATES = "arsmagica2:arsenal.gates", RELEASE = "arsmagica2:arsenal.release", VOLLEY = "arsmagica2:arsenal.volley",
			GIANT = "arsmagica2:arsenal.giant", BOOM = "arsmagica2:arsenal.boom", INFINITY = "arsmagica2:arsenal.infinity";
	/** Volleys with a sound, and the seconds between them. */
	private static final int VOLLEYS = 8;
	private static final double VOLLEY_GAP = 0.6D;
	/** The falling sound lasts 1.9 s and ends on the blow. */
	private static final double GIANT_LENGTH = 1.9D;

	/** Which of the sounds of a show were played. */
	static final class State {
		boolean gates, released, giant, boom, burst;
		int volleys;
		double nextVolley = ArsenalScene.SHOOT_FROM;
		Hum hum;
	}

	private ArsenalSounds(){}

	/** Every client tick of a show that is not paused. */
	static void tick(Minecraft mc, Show show){
		World world = mc.theWorld;
		if (world == null || !AMCore.config.arsenalSounds()) return;
		State state = show.sounds;
		double t = show.time(0);
		double aimX = show.wx(show.aimSide, show.aimDist), aimZ = show.wz(show.aimSide, show.aimDist), aimY = show.oy + show.aimGround;
		if (!state.gates){
			state.gates = true;
			world.playSound(show.ox, show.oy + 1.0D, show.oz, GATES, 3.0F, 1.0F, false);
		}
		if (state.hum == null && !show.fired && show.stopAt < 0){
			state.hum = new Hum(show);
			mc.getSoundHandler().playSound(state.hum);
		}
		if (!show.fired) return;
		Entity caster = world.getEntityByID(show.casterId);
		if (!state.released){
			state.released = true;
			double x = caster != null ? caster.posX : show.ox, y = caster != null ? caster.posY : show.oy, z = caster != null ? caster.posZ : show.oz;
			world.playSound(x, y, z, RELEASE, 3.0F, 1.0F, false);
		}
		if (state.volleys < VOLLEYS && t >= state.nextVolley && t < ArsenalScene.SHOOT_TO + VOLLEY_GAP){
			state.volleys++;
			state.nextVolley = t + VOLLEY_GAP;
			// somewhere in the field, nearer ones louder by distance
			double side = (world.rand.nextDouble() * 2.0D - 1.0D) * 45.0D, ahead = 24.0D + world.rand.nextDouble() * 66.0D;
			world.playSound(show.wx(side, ahead), show.oy + 15.0D + world.rand.nextDouble() * 20.0D, show.wz(side, ahead), VOLLEY, 3.0F,
					0.9F + world.rand.nextFloat() * 0.25F, false);
		}
		double end = show.quick ? ArsenalScene.QUICK_BURST : ArsenalScene.IMPACT;
		if (show.burst && !state.burst && t >= end + 0.12D){
			// the swords in the ground going off, near and far
			state.burst = true;
			world.playSound(show.wx(0, 40), show.oy + 4.0D, show.wz(0, 40), RELEASE, 5.0F, 0.72F, false);
			world.playSound(aimX, aimY, aimZ, VOLLEY, 5.0F, 0.6F, false);
		}
		if (show.quick) return;
		if (!state.giant && t >= ArsenalScene.IMPACT - GIANT_LENGTH){
			state.giant = true;
			world.playSound(aimX, aimY + 25.0D, aimZ, GIANT, 6.0F, 1.0F, false);
		}
		if (!state.boom && t >= ArsenalScene.IMPACT){
			state.boom = true;
			world.playSound(aimX, aimY, aimZ, BOOM, 10.0F, 1.0F, false);
			if (show.infinite) world.playSound(aimX, aimY + 3.0D, aimZ, INFINITY, 7.0F, 1.0F, false);
		}
	}

	/** The choir of the channel: it follows the caster and climbs in pitch and volume until the release, then fades. */
	private static final class Hum extends MovingSound {
		private final Show show;
		private int quiet;

		Hum(Show show){
			super(new ResourceLocation("arsmagica2:arsenal.charge"));
			this.show = show;
			repeat = true;
			field_147665_h = 0;
			field_147666_i = ISound.AttenuationType.LINEAR;
			field_147663_c = 0.75F;
			volume = 0.02F;
			xPosF = (float)show.ox;
			yPosF = (float)show.oy;
			zPosF = (float)show.oz;
		}

		@Override
		public void update(){
			Minecraft mc = Minecraft.getMinecraft();
			Entity caster = mc.theWorld == null ? null : mc.theWorld.getEntityByID(show.casterId);
			boolean holding = caster != null && !caster.isDead && !show.fired && show.stopAt < 0 && ArsenalRenderer.running(show);
			if (caster != null){
				xPosF = (float)caster.posX;
				yPosF = (float)caster.posY;
				zPosF = (float)caster.posZ;
			}
			if (holding){
				quiet = 0;
				float progress = (float)Math.min(1.0D, show.anim(0.0F) / ArsenalScene.FIRE_AT);
				float wantedVolume = 0.10F + 0.55F * progress;
				float wantedPitch = 0.75F + 0.65F * progress;
				volume += (wantedVolume - volume) * 0.15F;
				field_147663_c += (wantedPitch - field_147663_c) * 0.15F;
			}else{
				volume = Math.max(0.0F, volume - 0.1F);
				if (volume <= 0.001F && ++quiet > 1) donePlaying = true;
			}
		}
	}
}
