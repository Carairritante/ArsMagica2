package am2.cinematics.client;

import am2.AMCore;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/**
 * O que flutua no ar de uma cena: poeira na luz ou brasas ao vento, sempre em volta da câmera. Cada grão sai só do
 * número dele e da hora, então nada precisa ser guardado e todos veem o mesmo ar.
 */
final class AirMotes {
    /** Um enxame miúdo e perto da lente, outro que dá tamanho ao fundo: metade do cubo, raio do grão, quantos. */
    private static final double[][] SWARMS = { { 5, .024, 110 }, { 36, .17, 170 } };
    private static final int SIDES = 6;

    private AirMotes() {}

    /** Com a matriz da câmera na origem dela. */
    static void draw(ScreenLook.Key look, double clock, float yaw, double x, double y, double z) {
        if (look.air <= 0 || AMCore.config.NoGFX() || AMCore.config.LowGFX()) return;
        double[] wind = new double[3], at = new double[4], camera = { x, y, z };
        Scene.rotate(look.wind, yaw, wind);
        // Os eixos da tela, para cada grão ficar de frente.
        double rx = ActiveRenderInfo.rotationX, rz = ActiveRenderInfo.rotationZ;
        double ux = ActiveRenderInfo.rotationYZ, uy = ActiveRenderInfo.rotationXZ, uz = ActiveRenderInfo.rotationXY;
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        try {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glDepthMask(false);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            Tessellator t = Tessellator.instance;
            t.startDrawing(GL11.GL_TRIANGLES);
            for (int s = 0; s < SWARMS.length; s++) {
                double half = SWARMS[s][0];
                int count = (int) Math.round(SWARMS[s][2] * look.air);
                for (int i = 0; i < count; i++) {
                    mote(s * 1000 + i, clock, half, look.ember, wind, camera, at);
                    if (at[3] <= .01) continue;
                    double size = SWARMS[s][1] * (.6 + 1.1 * hash(i + 1000 * s, 5));
                    int alpha = (int) (255 * Math.min(1, at[3]));
                    int r = channel(look.mote[0]), g = channel(look.mote[1]), b = channel(look.mote[2]);
                    for (int n = 0; n < SIDES; n++) {
                        double a = 2 * Math.PI * n / SIDES, c = 2 * Math.PI * (n + 1) / SIDES;
                        double ax = size * Math.cos(a), ay = size * Math.sin(a), cx = size * Math.cos(c), cy = size * Math.sin(c);
                        // O miolo é cheio, para o grão continuar aceso mesmo fora de foco.
                        t.setColorRGBA(r, g, b, alpha);
                        t.addVertex(at[0], at[1], at[2]);
                        corner(t, at, .45 * ax, .45 * ay, rx, rz, ux, uy, uz);
                        corner(t, at, .45 * cx, .45 * cy, rx, rz, ux, uy, uz);
                        corner(t, at, .45 * ax, .45 * ay, rx, rz, ux, uy, uz);
                        corner(t, at, .45 * cx, .45 * cy, rx, rz, ux, uy, uz);
                        t.setColorRGBA(r, g, b, 0);
                        corner(t, at, cx, cy, rx, rz, ux, uy, uz);
                        corner(t, at, ax, ay, rx, rz, ux, uy, uz);
                        corner(t, at, cx, cy, rx, rz, ux, uy, uz);
                        t.setColorRGBA(r, g, b, alpha);
                        corner(t, at, .45 * ax, .45 * ay, rx, rz, ux, uy, uz);
                    }
                }
            }
            t.draw();
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    private static void corner(Tessellator t, double[] at, double right, double up, double rx, double rz, double ux, double uy, double uz) {
        t.addVertex(at[0] + right * rx + up * ux, at[1] + up * uy, at[2] + right * rz + up * uz);
    }

    /** Onde o grão está em relação à câmera, e em {@code out[3]} quanto ele aparece. */
    static void mote(int id, double clock, double half, double ember, double[] wind, double[] camera, double[] out) {
        double phase = 2 * Math.PI * hash(id, 3), pace = .6 + .8 * hash(id, 4);
        double sway = half * (.012 + .02 * ember);
        double far = 0;
        for (int axis = 0; axis < 3; axis++) {
            double drift = wind[axis] * pace * clock * half / 5 + (axis == 1 ? ember * .02 * pace * clock * half / 5 : 0);
            double turn = sway * Math.sin(clock * (.05 + .06 * ember) * pace + phase + axis * 2.1);
            double at = hash(id, axis) * 2 * half + drift + turn - camera[axis];
            at -= 2 * half * Math.floor(at / (2 * half));
            out[axis] = at - half;
            far = Math.max(far, Math.abs(out[axis]) / half);
        }
        double near = Math.sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2]) / half;
        // Some antes de sair do cubo e antes de encostar na lente; a brasa pisca, a poeira só cintila de leve.
        double edge = Math.min(1, (1 - far) / .25) * Math.max(0, Math.min(1, (near - .12) / .2));
        double blink = 1 - (.25 + .45 * ember) * (.5 + .5 * Math.sin(clock * (.09 + .4 * ember) * pace + 3 * phase));
        out[3] = edge * blink * (.6 + .4 * ember);
    }

    private static int channel(double c) {
        return (int) Math.round(255 * Math.max(0, Math.min(1, c)));
    }

    /** Um número em [0, 1) que depende só dos dois argumentos. */
    static double hash(int id, int salt) {
        int h = id * 0x9E3779B1 ^ (salt + 1) * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0xC2B2AE3D;
        h ^= h >>> 13;
        h *= 0x27D4EB2F;
        h ^= h >>> 16;
        return (h >>> 1) / 2147483648.0;
    }
}
