package am2.cinematics.client;

import am2.AMCore;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import java.nio.FloatBuffer;
import net.minecraft.client.renderer.RenderHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * A luz de cinema sobre quem atua: uma principal, da cor e da direção da luz da cena, e outra por trás, que recorta o
 * corpo contra o fundo. Troca as duas luzes fixas do jogo só enquanto o jogador é desenhado.
 */
final class ActorLight {
    private final FloatBuffer values = BufferUtils.createFloatBuffer(16);
    private final double[] key = new double[3], rim = new double[3];
    private boolean on;

    /**
     * Com a matriz da câmera ativa, antes do corpo.
     *
     * @param look a luz de agora
     * @param stand onde ele está, e {@code camera} o ponto de vista, os dois em blocos da cena
     */
    void begin(ScreenLook.Key look, double[] stand, Scene.Sample camera, float yaw) {
        end();
        if (look.cast <= 0 || AMCore.config.NoGFX()) return;
        aim(look.sun, stand, camera, key, rim);
        double[] turned = new double[3];
        float cast = (float) look.cast, game = 1 - cast;
        Scene.rotate(key, yaw, turned);
        light(GL11.GL_LIGHT0, turned, look.key, 1.5 * cast + .6 * game);
        Scene.rotate(rim, yaw, turned);
        light(GL11.GL_LIGHT1, turned, look.rim, 1.25 * cast + .6 * game);
        // O que nenhuma das duas alcança fica escuro, puxado para a cor da sombra.
        values.clear();
        for (int i = 0; i < 3; i++) values.put((float) (.4 * game + cast * (.30 + .45 * look.shadow[i] + .12 * look.key[i])));
        values.put(1).flip();
        GL11.glLightModel(GL11.GL_LIGHT_MODEL_AMBIENT, values);
        on = true;
    }

    /** As direções das duas luzes a partir de quem atua, com comprimento um. */
    static void aim(double[] sun, double[] stand, Scene.Sample camera, double[] key, double[] rim) {
        for (int i = 0; i < 3; i++) {
            key[i] = sun[i] - stand[i] - (i == 1 ? 1.2 : 0);
            rim[i] = i == 1 ? 0 : stand[i] - camera.pos[i];
        }
        unit(key, 0);
        // Uma luz a pino deixaria o rosto no escuro: ela vem um pouco do lado de quem filma.
        double[] front = { -rim[0], 0, -rim[2] };
        unit(front, 2);
        for (int i = 0; i < 3; i++) key[i] += .55 * front[i];
        unit(key, 0);
        unit(rim, 2);
        // De trás dele em relação à câmera, do lado oposto ao da luz principal e um pouco de cima.
        double side = rim[2] * key[0] - rim[0] * key[2] > 0 ? -1 : 1, x = rim[0], z = rim[2];
        rim[0] = .62 * x + side * .78 * z;
        rim[1] = .45;
        rim[2] = .62 * z - side * .78 * x;
        unit(rim, 1);
    }

    private static void unit(double[] v, int fallback) {
        double size = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (size < 1e-6) {
            v[fallback] = 1;
            return;
        }
        for (int i = 0; i < 3; i++) v[i] /= size;
    }

    private void light(int id, double[] way, double[] color, double power) {
        values.clear();
        values.put((float) way[0]).put((float) way[1]).put((float) way[2]).put(0).flip();
        GL11.glLight(id, GL11.GL_POSITION, values);
        values.clear();
        for (int i = 0; i < 3; i++) values.put((float) (color[i] * power));
        values.put(1).flip();
        GL11.glLight(id, GL11.GL_DIFFUSE, values);
    }

    /** Devolve as luzes do jogo; seguro chamar a qualquer momento em que a matriz seja a da câmera. */
    void end() {
        if (!on) return;
        on = false;
        RenderHelper.enableStandardItemLighting();
    }
}
