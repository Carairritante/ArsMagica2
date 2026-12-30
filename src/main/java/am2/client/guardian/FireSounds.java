package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityFireGuardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

/**
 * The Fire Guardian's long sounds: they go where he goes, and end when what they belong to is broken. A star that was
 * put out does not go on growing in the ears.
 */
final class FireSounds {
	private FireSounds(){}

	/** A sound of one of his moves, for as long as he does it. */
	static void during(int boss, BossActions action, String name, float volume){
		play(new Held(boss, action, name, volume));
	}

	/** The fire of his body, for as long as he is there. */
	static void burning(FireScenes.Hearth hearth){
		play(new Burning(hearth));
	}

	/** The brand on its way. */
	static void brand(FireScenes.Brand brand){
		play(new Flying(brand));
	}

	private static void play(MovingSound sound){
		Minecraft.getMinecraft().getSoundHandler().playSound(sound);
	}

	private abstract static class Fading extends MovingSound {
		/** Its reach is fixed when it starts; from then on more than 1 is as good as 1. */
		private final float full;
		private float left = 1;

		Fading(String name, float volume){
			super(new ResourceLocation("arsmagica2", "guardian.fire." + name));
			this.volume = full = volume;
		}

		final void at(double x, double y, double z){
			xPosF = (float)x;
			yPosF = (float)y;
			zPosF = (float)z;
		}

		/** power: how loud it is now, 0..1. going: whether what it belongs to still is. */
		final void go(boolean going, double power){
			if (!going) left -= 0.2F;
			if (left <= 0){
				donePlaying = true;
				volume = 0;
				return;
			}
			volume = left >= 1 && power >= 1 ? full : (float)(Math.min(1, full) * left * power);
		}
	}

	private static final class Held extends Fading {
		private final int boss;
		private final BossActions action;
		private int ticks;

		Held(int boss, BossActions action, String name, float volume){
			super(name, volume);
			this.boss = boss;
			this.action = action;
			follow(FireScenes.boss(boss));
		}

		private void follow(EntityFireGuardian b){
			if (b != null) at(b.posX, b.posY + 4, b.posZ);
		}

		@Override
		public void update(){
			EntityFireGuardian b = FireScenes.boss(boss);
			follow(b);
			// the picture may be told before the move itself
			go(b != null && b.getHealth() > 0 && (++ticks < 6 || b.getCurrentAction() == action), 1);
		}
	}

	private static final class Burning extends Fading {
		private final FireScenes.Hearth hearth;

		Burning(FireScenes.Hearth hearth){
			super("burning", 2.0F);
			this.hearth = hearth;
			repeat = true;
			at(hearth.x, hearth.y + 3, hearth.z);
		}

		@Override
		public void update(){
			EntityFireGuardian b = FireScenes.boss(hearth.boss);
			if (b != null){
				at(b.posX, b.posY + 3, b.posZ);
				field_147663_c = b.life() == 0 ? 0.95F : b.life() == 1 ? 1.15F : 0.80F;
			}
			go(b != null && hearth.life > 0, Math.max(0.02D, hearth.shown()));
		}
	}

	private static final class Flying extends Fading {
		private final FireScenes.Brand brand;

		Flying(FireScenes.Brand brand){
			super("brand", 2.5F);
			this.brand = brand;
			repeat = true;
			at(brand.x, brand.y, brand.z);
		}

		@Override
		public void update(){
			at(brand.x, brand.y, brand.z);
			field_147663_c = brand.returned() ? 1.5F : 1.0F;
			go(brand.life > 0, 1);
		}
	}
}
