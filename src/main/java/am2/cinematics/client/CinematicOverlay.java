package am2.cinematics.client;

import am2.cinematics.scene.PlanetCut;
import am2.cinematics.scene.PlanetCuts;
import am2.cinematics.scene.Scene;
import am2.client.slash.SlashScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import org.lwjgl.opengl.GL11;

/** Camada 2D: fades, barras, títulos e a dica de pular. */
final class CinematicOverlay {
    private static final int BAR_TICKS = 10;

    private CinematicOverlay() {}

    /** @param clock o tempo real da cena, que os golpes não seguram */
    /** A dica de pular aparece no começo e some, para não ficar em cima do filme. */
    private static final int HINT_TICKS = 110;

    static void draw(Minecraft mc, Scene scene, double time, double clock, String skipKeyName) {
        draw(mc, scene, time, clock, skipKeyName, true, true);
    }

    static void draw(Minecraft mc, Scene scene, double time, double clock, String skipKeyName,
            boolean showLetterbox, boolean showTitles) {
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = res.getScaledWidth(), height = res.getScaledHeight();
        strokes(mc, res, scene, time);
        ScreenPass.draw(mc, scene, time, clock);
        mc.entityRenderer.setupOverlayRendering();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);

            for (Scene.Event e : scene.events) {
                if (e.type != Scene.Type.FADE || !isActive(e, time)) continue;
                double u = (time - e.t) / e.duration;
                int alpha = (int) Math.round((e.from + (e.to - e.from) * u) * 255);
                if (alpha > 0) Gui.drawRect(0, 0, width, height, alpha << 24 | e.color);
            }

            int bar = NarrativeLayout.letterboxBar(height, scene.letterbox, time, scene.duration, showLetterbox);
            if (bar > 0) {
                Gui.drawRect(0, 0, width, bar, 0xFF000000);
                Gui.drawRect(0, height - bar, width, height, 0xFF000000);
            }

            if (showTitles) {
                for (Scene.Event e : scene.events) {
                    if (e.type == Scene.Type.TITLE && isActive(e, time)) title(mc.fontRenderer, e, time - e.t, width, height, bar);
                }
            }

            // Quem faz o ritual não pode pular, então não vê a dica.
            double hinted = Math.min(1, (HINT_TICKS - clock) / 20);
            if (skipKeyName != null && hinted > .05) {
                String hint = I18n.format("amcinematics.skip_hint", skipKeyName);
                GL11.glEnable(GL11.GL_BLEND);
                int hintY = bar >= 14 ? height - bar / 2 - 4 : height - 12;
                mc.fontRenderer.drawStringWithShadow(hint, width - mc.fontRenderer.getStringWidth(hint) - 6,
                        hintY, (int) (0x90 * hinted) << 24 | 0xFFFFFF);
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    /** O golpe na tela: o da mão, quando ela solta a onda, e o de cada corte quando o espaço se abre. */
    private static void strokes(Minecraft mc, ScaledResolution res, Scene scene, double time) {
        if (scene.second.isEmpty()) return;
        if (known != scene) {
            known = scene;
            cuts = new PlanetCuts(scene);
        }
        double aspect = res.getScaledWidth_double() / res.getScaledHeight_double();
        PlanetCuts.Cut cut = cuts.landed(time);
        if (cut != null) {
            double age = (time - cut.land) / 20;
            if (age > 1) return;
            boolean ink = false;
            for (Scene.Event e : scene.events) ink |= e.type == Scene.Type.IMPACT && Math.abs(e.t - cut.land) <= 1;
            double[] line = cuts.stroke(scene, cut, time, aspect);
            // O quadro de tinta já é o clarão deste golpe.
            if (line != null) SlashScreen.cinematic(mc, res, age, line, !ink);
            return;
        }
        for (PlanetCuts.Cut first : cuts.all) {
            if (first.actor.meta != 1) continue;
            int release = PlanetCut.release(first.actor);
            double age = (time - release) / 20;
            if (age < 0 || age > 1) continue;
            double[] line = PlanetCut.stroke(scene, release, aspect);
            if (line != null) SlashScreen.cinematic(mc, res, age, line, true);
        }
    }

    private static Scene known;
    private static PlanetCuts cuts;

    private static boolean isActive(Scene.Event e, double time) {
        return time >= e.t && time < e.t + e.duration;
    }

    private static void title(FontRenderer font, Scene.Event e, double local, int width, int height, int bar) {
        if (e.voice != Scene.Voice.NARRATOR) {
            SkyWords.draw(font, e, local, width, height, bar);
            return;
        }
        float env = NarrativeLayout.envelope(local, e.duration, 10.0, 10.0);
        int alpha = (int) (255F * env);
        // O FontRenderer trata alfa quase zero como opaco.
        if (alpha < 8) return;

        boolean hasSub = !e.subtitle.isEmpty();
        float mainScale = fitScale(font, e.text, 1.75F, width - 40);
        float subScale = hasSub ? fitScale(font, e.subtitle, 1.0F, width - 44) : 1.0F;
        float mainW = font.getStringWidth(e.text) * mainScale;
        float subW = hasSub ? font.getStringWidth(e.subtitle) * subScale : 0F;
        float contentW = Math.max(mainW, subW);
        float boxH = 9F * mainScale + (hasSub ? 6F + 9F * subScale : 0F) + 14F;

        float slide = NarrativeLayout.slideY(local, e.duration, 10.0, 10.0, 5F);
        float requestedTop = (float) (height * e.y) - boxH * 0.5F;
        float top = NarrativeLayout.clampTop(requestedTop, boxH, height, bar) + slide;

        // Faixa sutil esfumada nas bordas: protege contraste sem poluir o centro
        float cx = width * 0.5F;
        float halfCore = Math.min(width * 0.44F, Math.max(70F, contentW * 0.5F + 18F));
        float wing = Math.min(34F, Math.max(12F, width * 0.5F - halfCore));
        ArcaneHud.hGrad(cx - halfCore - wing, top, wing, boxH, 0x070A16, 0F, 0x070A16, 0.72F * env, false);
        ArcaneHud.rect(cx - halfCore, top, halfCore * 2F, boxH, 0x070A16, 0.72F * env);
        ArcaneHud.hGrad(cx + halfCore, top, wing, boxH, 0x070A16, 0.72F * env, 0x070A16, 0F, false);

        int accent = e.glitch ? 0xFF3A7A : ArcaneHud.GOLD_HI;
        ArcaneHud.hGrad(cx - halfCore, top, halfCore, 1F, accent, 0F, accent, 0.62F * env, true);
        ArcaneHud.hGrad(cx, top, halfCore, 1F, accent, 0.62F * env, accent, 0F, true);
        ArcaneHud.hGrad(cx - halfCore * 0.85F, top + boxH - 1F, halfCore * 0.85F, 1F, ArcaneHud.CYAN, 0F, ArcaneHud.CYAN, 0.36F * env, true);
        ArcaneHud.hGrad(cx, top + boxH - 1F, halfCore * 0.85F, 1F, ArcaneHud.CYAN, 0.36F * env, ArcaneHud.CYAN, 0F, true);

        // Efeito de digitação: o título aparece letra por letra.
        int visible = Math.min(e.text.length(), (int) local + 1);
        float textY = top + 7F;
        line(font, e.text, visible, width, textY, mainScale, alpha, e.glitch, local, 0xF5F7FF);
        if (hasSub && local > Math.min(18, e.text.length())) {
            double subLocal = local - Math.min(18, e.text.length());
            int subAlpha = (int) (alpha * NarrativeLayout.easeOutCubic(subLocal / 8.0));
            if (subAlpha >= 8) {
                line(font, e.subtitle, e.subtitle.length(), width, textY + 9F * mainScale + 6F, subScale, subAlpha,
                        e.glitch, local, 0xC8D2EE);
            }
        }
    }

    private static float fitScale(FontRenderer font, String text, float wanted, int maxWidth) {
        int fullWidth = font.getStringWidth(text);
        return fullWidth <= 0 ? wanted : Math.min(wanted, maxWidth / (float) fullWidth);
    }

    private static void line(FontRenderer font, String text, int visible, int width, float y, float scale, int alpha,
            boolean glitch, double local, int rgb) {
        int fullWidth = font.getStringWidth(text);
        if (fullWidth == 0) return;
        String shown = text.substring(0, visible);
        float x = (width - fullWidth * scale) / 2F;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(scale, scale, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        if (glitch) {
            int shift = 1 + (int) (Math.abs(Math.sin(local * 2.3)) * 2);
            font.drawString(shown, -shift, 0, (alpha * 3 / 4) << 24 | 0xFF2060);
            GL11.glEnable(GL11.GL_BLEND);
            font.drawString(shown, shift, 0, (alpha * 3 / 4) << 24 | 0x20E0FF);
            GL11.glEnable(GL11.GL_BLEND);
        }
        font.drawStringWithShadow(shown, 0, 0, alpha << 24 | rgb);
        GL11.glPopMatrix();
    }
}
