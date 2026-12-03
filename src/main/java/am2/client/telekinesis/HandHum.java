package am2.client.telekinesis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/** The drone of a hand holding something: follows the caster, deeper under weight, fading in and out. */
final class HandHum extends MovingSound {
	private final int caster;
	private int quiet;
	int ticks;

	HandHum(Entity entity){
		super(new ResourceLocation("arsmagica2:tk.hum"));
		caster = entity.getEntityId();
		repeat = true;
		field_147665_h = 0;
		field_147666_i = ISound.AttenuationType.LINEAR;
		field_147663_c = 1.1F;
		volume = 0.02F;
		follow(entity);
	}

	private void follow(Entity entity){
		xPosF = (float)entity.posX;
		yPosF = (float)entity.posY;
		zPosF = (float)entity.posZ;
	}

	@Override
	public void update(){
		ticks++;
		Minecraft mc = Minecraft.getMinecraft();
		Entity entity = mc.theWorld == null ? null : mc.theWorld.getEntityByID(caster);
		boolean holding = entity != null && !entity.isDead && HandClient.holds(entity);
		if (holding){
			quiet = 0;
			follow(entity);
			volume = Math.min(0.55F, volume + 0.07F);
			// heavier things pull the pitch down
			float wanted = (float)(1.15D - 0.35D * HandClient.weight(entity));
			field_147663_c += (wanted - field_147663_c) * 0.15F;
		}else{
			volume = Math.max(0.0F, volume - 0.12F);
			if (volume <= 0.001F && ++quiet > 1) donePlaying = true;
		}
	}
}
