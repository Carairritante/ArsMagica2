package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import com.mojang.authlib.GameProfile;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/** Faz o papel de um amigo num treino. Só existe neste cliente, com a roupa na cor da magia. */
final class StageDouble extends EntityOtherPlayerMP {
    private static final Map<FriendRole, ResourceLocation> SKINS = new EnumMap<FriendRole, ResourceLocation>(FriendRole.class);
    /** Matiz da roupa de cada papel, na ordem deles. */
    private static final float[] HUES = { 0.80F, 0.60F, 0.52F, 0.08F, 0.33F, 0.45F, 0.15F, 0.12F };

    private final FriendRole role;

    StageDouble(World world, FriendRole role, int lane) {
        super(world, new GameProfile(UUID.nameUUIDFromBytes(("am2dublê" + role + lane).getBytes(java.nio.charset.StandardCharsets.UTF_8)), "Amigo"));
        this.role = role;
        noClip = true;
    }

    @Override
    public void onUpdate() {
        // Parado no lugar: quem o mexe é a pose.
        ticksExisted++;
    }

    @Override
    public ResourceLocation getLocationSkin() {
        ResourceLocation skin = SKINS.get(role);
        if (skin == null) SKINS.put(role, skin = dress(role));
        return skin;
    }

    private static ResourceLocation dress(FriendRole role) {
        try {
            InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(AbstractClientPlayer.locationStevePng).getInputStream();
            BufferedImage image;
            try {
                image = ImageIO.read(in);
            } finally {
                in.close();
            }
            BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < image.getWidth(); x++) for (int y = 0; y < image.getHeight(); y++) {
                int c = image.getRGB(x, y);
                float[] hsb = Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
                // Camisa e calça do Steve são azuis; pele e cabelo, não.
                if (hsb[0] > 0.4F && hsb[0] < 0.75F && hsb[1] > 0.3F) {
                    boolean pants = hsb[0] > 0.6F;
                    float dark = role == FriendRole.VETERAN ? 0.45F : 1.25F;
                    c = c & 0xFF000000 | Color.HSBtoRGB(HUES[role.ordinal()], role == FriendRole.ICE ? 0.35F : pants ? 0.6F : 0.8F,
                            Math.min(1, hsb[2] * dark * (pants ? 0.6F : 1))) & 0xFFFFFF;
                }
                out.setRGB(x, y, c);
            }
            return Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("am2double", new DynamicTexture(out));
        } catch (Exception e) {
            return AbstractClientPlayer.locationStevePng;
        }
    }
}
