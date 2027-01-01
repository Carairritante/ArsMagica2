package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * Transição suave (blend-out) da última pose da câmera cinemática de volta para a câmera do jogador
 * quando uma cena termina aberta (sem fade-to-black), evitando salto brusco ao retomar o combate.
 * Também atenua progressivamente o letterbox e o pós-processamento ({@link ScreenPass}) para não
 * haver clarão seco entre a cena e o jogo.
 */
final class CameraBlend {
    static final int DURATION_TICKS = 18;
    private static final int BAR_EXIT_TICKS = 11;

    static final class Sample {
        double x, y, z;
        float yaw, pitch, roll, fovScale, postFade;
        double letterbox;
    }

    private World world;
    private CameraEntity camera;
    private Scene scene;
    private double endTick;
    private double startX, startY, startZ;
    private float startYaw, startPitch, startRoll, startFovScale = 1F;
    private double startLetterbox;
    private int age;
    private boolean active;

    boolean active() {
        return active;
    }

    CameraEntity camera() {
        return camera;
    }

    Scene scene() {
        return scene;
    }

    double endTick() {
        return endTick;
    }

    void start(Minecraft mc, World world, Scene scene, double endTick, CameraEntity from,
            float fromRoll, float fromFovScale, double letterbox) {
        cancel(mc);
        if (mc == null || world == null || from == null || mc.thePlayer == null) return;
        if (mc.gameSettings.thirdPersonView != 0) return;
        this.world = world;
        this.scene = scene;
        this.endTick = endTick;
        this.camera = new CameraEntity(world);
        this.startX = from.posX;
        this.startY = from.posY;
        this.startZ = from.posZ;
        this.startYaw = from.rotationYaw;
        this.startPitch = from.rotationPitch;
        this.startRoll = fromRoll;
        this.startFovScale = fromFovScale > 0.1F ? fromFovScale : 1F;
        this.startLetterbox = Math.max(0, Math.min(0.25, letterbox));
        this.age = 0;
        this.active = true;
        this.camera.setPose(startX, startY, startZ, startYaw, startPitch);
        mc.renderViewEntity = this.camera;
    }

    void cancel(Minecraft mc) {
        if (!active) return;
        active = false;
        if (mc != null && mc.renderViewEntity == camera && mc.thePlayer != null) {
            mc.renderViewEntity = mc.thePlayer;
        }
        camera = null;
        world = null;
        scene = null;
        endTick = 0;
        age = 0;
    }

    /** Avança 1 tick; devolve o ponto de vista ao jogador ao concluir ou se o estado mudar. */
    boolean tick(Minecraft mc) {
        if (!active) return false;
        if (mc == null || mc.theWorld != world || mc.thePlayer == null || !mc.thePlayer.isEntityAlive()
                || mc.renderViewEntity != camera || mc.gameSettings.thirdPersonView != 0) {
            cancel(mc);
            return false;
        }
        if (++age >= DURATION_TICKS) {
            cancel(mc);
            return false;
        }
        return true;
    }

    /** Calcula a pose interpolada para o frame atual e aplica na {@link CameraEntity}. */
    boolean apply(Minecraft mc, float partial, Sample out) {
        if (!active) return false;
        if (mc == null || mc.theWorld != world || mc.thePlayer == null || !mc.thePlayer.isEntityAlive()
                || mc.renderViewEntity != camera || mc.gameSettings.thirdPersonView != 0) {
            cancel(mc);
            return false;
        }
        double ticks = age + Math.max(0, Math.min(1, partial));
        if (ticks >= DURATION_TICKS) {
            cancel(mc);
            return false;
        }
        EntityPlayer p = mc.thePlayer;
        double tx = p.prevPosX + (p.posX - p.prevPosX) * partial;
        double ty = p.prevPosY + (p.posY - p.prevPosY) * partial - (p.isSneaking() ? 0.08 : 0);
        double tz = p.prevPosZ + (p.posZ - p.prevPosZ) * partial;
        float tYaw = p.prevRotationYaw + wrapDelta(p.prevRotationYaw, p.rotationYaw) * partial;
        float tPitch = p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * partial;
        sample(ticks, DURATION_TICKS, startX, startY, startZ, startYaw, startPitch, startRoll, startFovScale,
                startLetterbox, tx, ty, tz, tYaw, tPitch, out);
        camera.setPose(out.x, out.y, out.z, out.yaw, MathHelper.clamp_float(out.pitch, -90F, 90F));
        return true;
    }

    /** Função pura da curva de blend-out, testável sem contexto do Minecraft. */
    static void sample(double ticks, int duration, double sx, double sy, double sz,
            float sYaw, float sPitch, float sRoll, float sFovScale, double sLetterbox,
            double tx, double ty, double tz, float tYaw, float tPitch, Sample out) {
        double u = duration <= 0 ? 1 : Math.max(0, Math.min(1, ticks / (double) duration));
        double k = smoothEase(u);
        out.x = sx + (tx - sx) * k;
        out.y = sy + (ty - sy) * k;
        out.z = sz + (tz - sz) * k;
        out.yaw = sYaw + wrapDelta(sYaw, tYaw) * (float) k;
        out.pitch = sPitch + (tPitch - sPitch) * (float) k;
        out.roll = sRoll * (float) (1 - k);
        out.fovScale = sFovScale + (1F - sFovScale) * (float) k;
        double barU = Math.max(0, Math.min(1, ticks / (double) BAR_EXIT_TICKS));
        double barFade = 1 - barU * barU * (3 - 2 * barU);
        out.letterbox = sLetterbox * barFade;
        // Dissolve suavemente o tratamento de imagem (bloom/grade/vinheta) durante o blend-out.
        out.postFade = (float) Math.max(0, Math.min(1, 1 - u * u * (3 - 2 * u)));
    }

    static double smoothEase(double u) {
        double c = Math.max(0, Math.min(1, u));
        double s = c * c * (3 - 2 * c);
        double o = 1 - Math.pow(1 - c, 3);
        return 0.45 * s + 0.55 * o;
    }

    static float wrapDelta(float fromDeg, float toDeg) {
        float d = (toDeg - fromDeg) % 360F;
        if (d >= 180F) d -= 360F;
        if (d < -180F) d += 360F;
        return d;
    }
}
