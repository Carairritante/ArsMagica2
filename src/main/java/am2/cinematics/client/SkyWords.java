package am2.cinematics.client;

import am2.bosses.orathion.client.OrathionLines;
import am2.bosses.orathion.client.OrathionSounds;
import am2.cinematics.scene.Scene;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;

/**
 * Balões de fala cósmicos do Orathion e faixas da voz desconhecida.
 * Usa fundo escuro translúcido com filigrana dourada/violeta para manter contraste
 * tanto sobre clarões quanto sobre o vazio, respeitando a área segura do letterbox.
 */
final class SkyWords {
    private static final int GOLD = 0xFFE08C;
    private static final int EMBER = 0xFF9429;
    private static final int VIOLET_BORDER = 0x6E42C4;
    private static final int VIOLET_GLOW = 0xA86BFF;
    private static final int COSMIC_TOP = 0x160C2E;
    private static final int COSMIC_BOT = 0x090418;
    private static final int PALE = 0xC8FFF5;
    private static final int MIST = 0x4FD8C8;
    private static final int ABYSS_BG = 0x04121A;
    private static final String SPEAKER_NAME = "ORATHION";

    private SkyWords() {}

    static void draw(FontRenderer font, Scene.Event e, double local, int width, int height, int letterboxBar) {
        boolean orathion = e.voice == Scene.Voice.ORATHION;
        float env = NarrativeLayout.envelope(local, e.duration, orathion ? 8.0 : 12.0, 10.0);
        int alpha = (int) (255F * env);
        if (alpha < 8) return;

        boolean unicode = font.getUnicodeFlag();
        if (!orathion) font.setUnicodeFlag(true);
        try {
            OrathionLines line = OrathionLines.find(e.text, e.subtitle, !orathion);
            String[] rows = line != null ? line.rows(OrathionSounds.language())
                    : e.subtitle.isEmpty() ? new String[] { e.text } : new String[] { e.text, e.subtitle };

            double gap = orathion ? 0.65 : 2.0;
            float maxTextW = Math.max(80F, width - 56F);
            float[] rowScales = new float[rows.length];
            float[] rowWidths = new float[rows.length];
            float widest = 0F;
            for (int r = 0; r < rows.length; r++) {
                float baseScale = orathion ? (r == 0 ? 1.45F : 1.12F) : 1.75F;
                double raw = measure(font, rows[r], gap);
                float fit = raw <= 0 ? baseScale : (float) Math.min(baseScale, maxTextW / raw);
                rowScales[r] = fit;
                rowWidths[r] = (float) (raw * fit);
                if (rowWidths[r] > widest) widest = rowWidths[r];
            }

            float headerH = orathion ? 13F : 4F;
            float padX = orathion ? 22F : 26F;
            float padY = orathion ? 10F : 9F;
            float rowGap = 5F;
            float textBlockH = 0F;
            for (int r = 0; r < rows.length; r++) {
                textBlockH += 9F * rowScales[r] + (r > 0 ? rowGap : 0F);
            }
            float boxW = Math.min(width - 24F, Math.max(orathion ? 154F : 130F, widest + padX * 2F));
            float boxH = headerH + textBlockH + padY * 2F;

            float slide = NarrativeLayout.slideY(local, e.duration, 9.0, 10.0, 7F);
            float requestedTop = (float) (height * e.y) - boxH * 0.5F;
            float boxY = NarrativeLayout.clampTop(requestedTop, boxH, height, letterboxBar) + slide;
            float cx = width * 0.5F;

            if (orathion) {
                drawOrathionBubble(font, cx, boxY, boxW, boxH, env, local);
            } else {
                drawUnknownVeil(cx, boxY, boxW, boxH, env, local);
            }

            double shown = local * (orathion ? 1.05 : 0.60);
            float cursorY = boxY + padY + headerH;
            for (int r = 0; r < rows.length; r++) {
                drawRow(font, rows[r], rowWidths[r], rowScales[r], gap, shown, local, cx, cursorY, alpha, orathion);
                shown -= rows[r].length();
                cursorY += 9F * rowScales[r] + rowGap;
            }
        } finally {
            font.setUnicodeFlag(unicode);
        }
    }

    private static void drawOrathionBubble(FontRenderer font, float cx, float y, float w, float h, float env, double local) {
        float reveal = (float) (0.78 + 0.22 * NarrativeLayout.easeOutCubic(local / 9.0));
        float rw = w * reveal;
        float x = cx - rw * 0.5F;

        // Sombra suave e abas laterais esfumadas para contraste sobre qualquer fundo
        ArcaneHud.rect(x - 2F, y + 2F, rw + 4F, h + 1F, 0x03010A, 0.52F * env);
        float wing = Math.min(26F, rw * 0.14F);
        ArcaneHud.hGrad(x - wing, y + 2F, wing, h - 4F, COSMIC_BOT, 0F, COSMIC_BOT, 0.62F * env, false);
        ArcaneHud.hGrad(x + rw, y + 2F, wing, h - 4F, COSMIC_BOT, 0.62F * env, COSMIC_BOT, 0F, false);

        // Corpo cósmico escuro-violeta
        ArcaneHud.vGrad(x + 1F, y + 1F, rw - 2F, h - 2F, COSMIC_TOP, 0.86F * env, COSMIC_BOT, 0.92F * env, false);

        // Moldura violeta + cantoneiras douradas
        ArcaneHud.rect(x + 1F, y, rw - 2F, 1F, VIOLET_BORDER, 0.90F * env);
        ArcaneHud.rect(x + 1F, y + h - 1F, rw - 2F, 1F, ArcaneHud.shade(VIOLET_BORDER, 0.72F), 0.90F * env);
        ArcaneHud.rect(x, y + 1F, 1F, h - 2F, VIOLET_BORDER, 0.82F * env);
        ArcaneHud.rect(x + rw - 1F, y + 1F, 1F, h - 2F, VIOLET_BORDER, 0.82F * env);

        float corner = Math.min(10F, rw * 0.10F);
        ArcaneHud.rect(x + 1F, y + 1F, corner, 1F, ArcaneHud.GOLD_HI, 0.95F * env);
        ArcaneHud.rect(x + 1F, y + 1F, 1F, Math.min(7F, h * 0.25F), ArcaneHud.GOLD_HI, 0.95F * env);
        ArcaneHud.rect(x + rw - 1F - corner, y + 1F, corner, 1F, ArcaneHud.GOLD_HI, 0.95F * env);
        ArcaneHud.rect(x + rw - 2F, y + 1F, 1F, Math.min(7F, h * 0.25F), ArcaneHud.GOLD_HI, 0.95F * env);
        ArcaneHud.rect(x + 1F, y + h - 2F, corner, 1F, ArcaneHud.GOLD_MID, 0.85F * env);
        ArcaneHud.rect(x + rw - 1F - corner, y + h - 2F, corner, 1F, ArcaneHud.GOLD_MID, 0.85F * env);

        // Brilho cósmico correndo pelas bordas (determinístico pelos ticks da cena)
        float pulse = 0.70F + 0.30F * (float) Math.sin(local * 0.18);
        float halfTop = rw * 0.45F;
        ArcaneHud.hGrad(cx - halfTop, y + 0.5F, halfTop, 1F, ArcaneHud.GOLD, 0F, ArcaneHud.GOLD_HI, 0.82F * env * pulse, true);
        ArcaneHud.hGrad(cx, y + 0.5F, halfTop, 1F, ArcaneHud.GOLD_HI, 0.82F * env * pulse, ArcaneHud.GOLD, 0F, true);
        ArcaneHud.hGrad(cx - halfTop * 0.85F, y + h - 1.5F, halfTop * 0.85F, 1F, VIOLET_GLOW, 0F, VIOLET_GLOW, 0.55F * env, true);
        ArcaneHud.hGrad(cx, y + h - 1.5F, halfTop * 0.85F, 1F, VIOLET_GLOW, 0.55F * env, VIOLET_GLOW, 0F, true);

        // Rótulo de falante discreto no topo da placa + estrelas arcanas laterais
        float nameScale = 0.78F;
        float nameW = font.getStringWidth(SPEAKER_NAME) * nameScale;
        float headerY = y + 6F;
        float sepLen = Math.max(10F, (rw - nameW) * 0.34F);
        ArcaneHud.hGrad(cx - nameW * 0.5F - 8F - sepLen, headerY + 3F, sepLen, 1F, ArcaneHud.GOLD_MID, 0F, ArcaneHud.GOLD_HI, 0.65F * env, true);
        ArcaneHud.hGrad(cx + nameW * 0.5F + 8F, headerY + 3F, sepLen, 1F, ArcaneHud.GOLD_HI, 0.65F * env, ArcaneHud.GOLD_MID, 0F, true);
        float rot = (float) (local * 0.04);
        ArcaneHud.star(cx - nameW * 0.5F - 6F, headerY + 3F, 3.2F, ArcaneHud.GOLD_HI, 0.90F * env * pulse, rot);
        ArcaneHud.star(cx + nameW * 0.5F + 6F, headerY + 3F, 3.2F, ArcaneHud.GOLD_HI, 0.90F * env * pulse, -rot);

        int nameAlpha = Math.max(8, (int) (235F * env));
        ArcaneHud.textCentered(font, SPEAKER_NAME, cx, headerY, nameScale, (int) (rw - 24F), nameAlpha << 24 | GOLD);
    }

    private static void drawUnknownVeil(float cx, float y, float w, float h, float env, double local) {
        float half = w * 0.5F;
        float wing = 34F;
        ArcaneHud.hGrad(cx - half - wing, y, wing, h, ABYSS_BG, 0F, ABYSS_BG, 0.72F * env, false);
        ArcaneHud.rect(cx - half, y, w, h, ABYSS_BG, 0.72F * env);
        ArcaneHud.hGrad(cx + half, y, wing, h, ABYSS_BG, 0.72F * env, ABYSS_BG, 0F, false);

        float pulse = 0.65F + 0.35F * (float) Math.sin(local * 0.14);
        ArcaneHud.hGrad(cx - half, y, half, 1F, MIST, 0F, MIST, 0.58F * env * pulse, true);
        ArcaneHud.hGrad(cx, y, half, 1F, MIST, 0.58F * env * pulse, MIST, 0F, true);
        ArcaneHud.hGrad(cx - half, y + h - 1F, half, 1F, MIST, 0F, MIST, 0.42F * env, true);
        ArcaneHud.hGrad(cx, y + h - 1F, half, 1F, MIST, 0.42F * env, MIST, 0F, true);
    }

    private static double measure(FontRenderer font, String text, double gap) {
        double full = 0;
        for (int i = 0; i < text.length(); i++) {
            full += font.getCharWidth(text.charAt(i)) + (i + 1 < text.length() ? gap : 0);
        }
        return full;
    }

    private static void drawRow(FontRenderer font, String text, float fullWidth, float fit, double gap,
            double shown, double local, float cx, float y, int alpha, boolean orathion) {
        if (fullWidth <= 0F) return;
        double x = cx - fullWidth * 0.5F;
        for (int i = 0; i < text.length(); i++) {
            double light = Math.max(0.0, Math.min(1.0, (shown - i) / 4.0));
            int letter = (int) (alpha * light);
            String c = text.substring(i, i + 1);
            if (letter >= 8) {
                double rise = (1.0 - light) * (orathion ? -3.5 : 3.0) + Math.sin(local * 0.08 + i * 0.45) * 0.35;
                GL11.glPushMatrix();
                GL11.glTranslated(x, y + rise, 0);
                GL11.glScalef(fit, fit, 1F);
                GL11.glEnable(GL11.GL_TEXTURE_2D);

                // Sombra escura garantindo leitura mesmo sob clarões
                blend(false);
                int shadowAlpha = Math.max(8, (int) (letter * 0.85));
                font.drawString(c, 1, 1, shadowAlpha << 24 | (orathion ? 0x0A0416 : 0x020A0E));

                // Halo quente controlado
                int glowAlpha = Math.max(8, letter / 5);
                blend(true);
                for (int side = 0; side < 4; side++) {
                    double a = side * Math.PI * 0.5 + Math.PI * 0.25;
                    double r = orathion ? 0.95 : 0.8;
                    GL11.glPushMatrix();
                    GL11.glTranslated(Math.cos(a) * r, Math.sin(a) * r, 0);
                    font.drawString(c, 0, 0, glowAlpha << 24 | (orathion ? EMBER : MIST));
                    GL11.glPopMatrix();
                }

                blend(false);
                font.drawString(c, 0, 0, letter << 24 | (orathion ? mix(0xFFFFFF, GOLD, light) : PALE));
                GL11.glPopMatrix();
            }
            x += (font.getCharWidth(text.charAt(i)) + gap) * fit;
        }
        GL11.glColor4f(1F, 1F, 1F, 1F);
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
