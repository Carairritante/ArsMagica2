package am2.client.vfx;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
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
		update();
	}

	@Override
	public void update() {
		double power = storm.over ? 0 : storm.power();
		if (storm.over) donePlaying = true;
		xPosF = (float) storm.x;
		yPosF = (float) (storm.y + 6);
		zPosF = (float) storm.z;
		// above 1 the volume only widens how far it is heard
		volume = (float) (0.05 + power * (1.2 + storm.shownTier * 0.75));
		field_147663_c = (float) (0.92 - storm.shownTier * 0.07 + power * 0.06);
	}
}
