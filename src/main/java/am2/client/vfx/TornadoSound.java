package am2.client.vfx;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

/** The roar of one tornado: a single looping sound that follows it, grows with it and stops with it. */
@SideOnly(Side.CLIENT)
final class TornadoSound extends MovingSound {
	private final TornadoVFX.Storm storm;

	TornadoSound(TornadoVFX.Storm storm) {
		super(new ResourceLocation("arsmagica2", "guardian.air.spin"));
		this.storm = storm;
		this.repeat = true;
		// the game fixes the reach of a sound when it starts, and this one is born almost silent
		this.field_147666_i = ISound.AttenuationType.NONE;
		update();
	}

	@Override
	public void update() {
		double power = storm.over ? 0 : storm.power();
		if (storm.over) donePlaying = true;
		xPosF = (float) storm.x;
		yPosF = (float) (storm.y + 6);
		zPosF = (float) storm.z;
		volume = (float) Math.max(0.01, Math.min(1, power * 1.25) * heard());
		field_147663_c = (float) (0.92 - storm.shownTier * 0.07 + power * 0.06);
	}

	/** 1 at the foot of the funnel, 0 where it is no longer heard: some 240 blocks for an F5. */
	private double heard() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.thePlayer == null) return 0;
		double dx = mc.thePlayer.posX - storm.x, dz = mc.thePlayer.posZ - storm.z, foot = storm.shownRadius * 0.6;
		double far = Math.max(0, Math.sqrt(dx * dx + dz * dz) - foot);
		return Math.pow(Math.max(0, 1 - far / (48 + storm.shownRadius * 2)), 1.3);
	}
}
