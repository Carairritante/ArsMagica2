package am2.client.guardian;

import am2.bosses.EntityArcaneGuardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

/** A long sound of the Arcane Guardian's that goes with him and ends when what makes it is broken, not when it is over. */
final class ArcaneSound extends MovingSound {
	private final int boss;
	private boolean fading;
	private int ticks;

	private ArcaneSound(String name, int boss, double x, double y, double z, float loud, float pitch){
		super(new ResourceLocation("arsmagica2", "guardian.arcane." + name));
		this.boss = boss;
		xPosF = (float)x;
		yPosF = (float)y;
		zPosF = (float)z;
		volume = loud;
		field_147663_c = pitch;
		field_147665_h = 0;
		field_147666_i = ISound.AttenuationType.LINEAR;
	}

	/** boss is the entity it goes with, or 0 for one that stays where it is. again: over and over until it fades. */
	static ArcaneSound play(String name, int boss, double x, double y, double z, float loud, float pitch, boolean again){
		ArcaneSound s = new ArcaneSound(name, boss, x, y, z, loud, pitch);
		s.repeat = again;
		Minecraft.getMinecraft().getSoundHandler().playSound(s);
		return s;
	}

	void fade(){
		fading = true;
	}

	@Override
	public void update(){
		// nobody is left to end it: the world was closed, or he was taken away
		if (Minecraft.getMinecraft().theWorld == null || ++ticks > 400) fading = true;
		EntityArcaneGuardian b = boss == 0 ? null : ArcaneScenes.boss(boss);
		if (b != null){
			xPosF = (float)b.posX;
			yPosF = (float)b.posY + 2;
			zPosF = (float)b.posZ;
		}
		if (!fading) return;
		volume = Math.min(volume, 1.0F) - 0.17F;
		if (volume <= 0.0F){
			volume = 0;
			donePlaying = true;
		}
	}
}
