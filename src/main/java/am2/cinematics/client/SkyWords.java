package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import am2.bosses.orathion.client.OrathionLines;
import am2.bosses.orathion.client.OrathionSounds;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;

/**
 * As frases que surgem no céu. As de Orathion se acendem em ouro, letra
 * por letra. A última frase da luta não é dele, e usa outra letra e outra cor.
 */
final class SkyWords {
    private static final int GOLD = 0xFFD76A, EMBER = 0xFF8A1E, PALE = 0xBFFFF2, MIST = 0x4FD8C8;

    private SkyWords() {}

    static void draw(FontRenderer font, Scene.Event e, double local, int width, int height, int alpha) {
        boolean orathion = e.voice == Scene.Voice.ORATHION;
        boolean unicode = font.getUnicodeFlag();
        // A letra fina do jogo, que nenhuma outra tela do mod usa.
        if (!orathion) font.setUnicodeFlag(true);
        try {
            OrathionLines line = OrathionLines.find(e.text, e.subtitle, !orathion);
            String[] rows = line != null ? line.rows(OrathionSounds.language())
                    : e.subtitle.isEmpty() ? new String[] { e.text } : new String[] { e.text, e.subtitle };
            double shown = local * (orathion ? 0.9 : 0.55);
            for (int row = 0; row < rows.length; row++) {
                float scale = orathion ? row == 0 ? 1.7F : 1.1F : 2.2F;
                line(font, rows[row], shown, local, width, (int) (height * e.y) + row * 19, scale, alpha, orathion);
                shown -= rows[row].length();
            }
        } finally {
            font.setUnicodeFlag(unicode);
        }
    }

    private static void line(FontRenderer font, String text, double shown, double local, int width, int y, float scale,
            int alpha, boolean orathion) {
        double gap = orathion ? 0.6 : 2.2;
        double full = 0;
        for (int i = 0; i < text.length(); i++) full += font.getCharWidth(text.charAt(i)) + gap;
        if (full <= 0) return;
        float fit = (float) Math.min(scale, (width - 24) / full);
        double x = (width - full * fit) / 2;
        for (int i = 0; i < text.length(); i++) {
            double light = Math.max(0, Math.min(1, (shown - i) / 4));
            int letter = (int) (alpha * light);
            String c = text.substring(i, i + 1);
            if (letter >= 8) {
                // Cada letra chega quente e um pouco acima, e assenta.
                double rise = (1 - light) * (orathion ? -5 : 4) + Math.sin(local * 0.09 + i * 0.5) * 0.5;
                GL11.glPushMatrix();
                GL11.glTranslated(x, y + rise, 0);
                GL11.glScalef(fit, fit, 1);
                int glow = Math.max(8, letter / 5);
                blend(true);
                for (int side = 0; side < 8; side++) {
                    double a = side * Math.PI / 4, r = orathion ? 1.1 : 0.9;
                    GL11.glPushMatrix();
                    GL11.glTranslated(Math.cos(a) * r, Math.sin(a) * r, 0);
                    font.drawString(c, 0, 0, glow << 24 | (orathion ? EMBER : MIST));
                    blend(true);
                    GL11.glPopMatrix();
                }
                blend(false);
                font.drawString(c, 0, 0, letter << 24 | (orathion ? mix(0xFFFFFF, GOLD, light) : PALE));
                GL11.glPopMatrix();
            }
            x += (font.getCharWidth(text.charAt(i)) + gap) * fit;
        }
    }

    private static void blend(boolean additive) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    private static int mix(int a, int b, double u) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            out |= (int) (from + (to - from) * u) << shift;
        }
        return out;
    }
}
