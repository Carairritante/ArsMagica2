package am2.cinematics.client;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.ResourceLocation;

/** Um som da cena, ouvido igual de qualquer lugar: como os de menu, mas com volume. */
final class SceneSound extends PositionedSound {
    SceneSound(ResourceLocation sound, float volume, float pitch) {
        super(sound);
        this.volume = volume;
        this.field_147663_c = pitch;
        this.field_147666_i = ISound.AttenuationType.NONE;
    }
}
