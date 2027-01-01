package am2.cinematics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import org.lwjgl.opengl.GL11;

/**
 * Painel arcano do Mana Shield gigante durante a queda do planeta:
 * mostra a tecla estilizada, feedback imediato de pressão/perigo e barra dupla
 * respeitando a área segura do letterbox.
 */
final class EffortOverlay {
    /** O jogo chama este de "Button 2". */
    private static final int RIGHT_CLICK = -99;
    private static final int BAR = 192;
    private static final double SCENE_LETTERBOX = 0.12;

    private EffortOverlay() {}

    static void draw(Minecraft mc, Effort.View effort, boolean mine, boolean pressing, String holder, int age, int steady,
                     boolean watching) {
        // Quem já segura não precisa mais ler: o texto recua e fica só o medidor compacto.
        double words = 1 - SoloEffort.ease(watching ? age : steady, watching ? 70 : 40, watching ? 90 : 56);
        draw(mc, effort, mine, pressing && !watching, holder, age, false, watching, words);
    }

    static void rehearsal(Minecraft mc, Effort.View effort, boolean pressing, int age) {
        draw(mc, effort, true, pressing, "", age, true, false, 1);
    }

    private static void draw(Minecraft mc, Effort.View effort, boolean mine, boolean pressing, String holder,
                             int age, boolean rehearsal, boolean watching, double words) {
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = res.getScaledWidth(), height = res.getScaledHeight();
        int letterboxBar = (int) Math.round(height * SCENE_LETTERBOX);
        mc.entityRenderer.setupOverlayRendering();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);

            FontRenderer font = mc.fontRenderer;
            int code = mc.gameSettings.keyBindUseItem.getKeyCode();
            String keyFull = code == RIGHT_CLICK ? I18n.format("amcinematics.orathion.direito")
                    : GameSettings.getKeyDisplayString(code);
            String keyShort = code == RIGHT_CLICK ? I18n.format("amcinematics.orathion.direito.curto")
                    : GameSettings.getKeyDisplayString(code);
            String text = mine ? I18n.format("amcinematics.orathion.segure", keyFull)
                    : I18n.format("amcinematics.orathion.ajude", keyFull, holder);
            if (watching) text = I18n.format("amcinematics.orathion.observe");
            if (rehearsal) text = pressing ? "Ensaio • segurando" : "Ensaio • solto";

            boolean danger = effort.danger > 0.58;
            int accent = danger ? ArcaneHud.CRIMSON_HI : pressing ? ArcaneHud.CYAN : ArcaneHud.GOLD;
            float wFrac = (float) Math.max(0.0, Math.min(1.0, words));
            boolean showPrompt = wFrac > 0.04F;

            float textScale = height >= 300 ? 1.0F : 0.88F;
            float promptW = showPrompt ? Math.min(width - 42F, font.getStringWidth(text) * textScale + (watching ? 0F : 58F)) : 0F;
            float panelW = Math.min(width - 20F, Math.max(BAR + 26F, promptW + 24F));
            float panelH = showPrompt ? 42F : 22F;
            float cx = width * 0.5F;
            float top = NarrativeLayout.effortTop(panelH, height, letterboxBar);
            float left = cx - panelW * 0.5F;

            // Placa de grimório translúcida
            ArcaneHud.grimoireBanner(left, top, panelW, panelH, accent, 0.84F);

            float gaugeY = top + panelH - 11F;
            if (showPrompt) {
                float pulse = pressing ? 1.0F : (float) (0.76 + 0.24 * Math.abs(Math.sin(age * 0.18)));
                int textAlpha = Math.max(8, (int) (255F * wFrac * pulse));
                if (!watching && !rehearsal) {
                    float keyW = Math.max(36F, font.getStringWidth(keyShort) * 0.82F + 12F);
                    float msgW = Math.min(panelW - keyW - 26F, font.getStringWidth(text) * textScale);
                    float rowTotal = keyW + 8F + msgW;
                    float rowStart = cx - rowTotal * 0.5F;
                    ArcaneHud.arcaneKeycap(font, rowStart + keyW * 0.5F, top + 14F, keyW, 14F,
                            keyShort, accent, pressing, danger && !pressing, 0.82F);
                    int col = danger && !pressing ? ArcaneHud.CRIMSON_HI : pressing ? 0xD5F7FF : ArcaneHud.TEXT;
                    ArcaneHud.textCentered(font, text, rowStart + keyW + 8F + msgW * 0.5F, top + 10.5F,
                            textScale, (int) (panelW - keyW - 24F), textAlpha << 24 | col);
                } else {
                    int col = watching ? ArcaneHud.GOLD_HI : pressing ? ArcaneHud.CYAN : ArcaneHud.TEXT;
                    ArcaneHud.textCentered(font, text, cx, top + 10.5F, textScale, (int) (panelW - 20F),
                            textAlpha << 24 | col);
                }
            } else {
                // Rótulo compacto quando o texto já recuou
                String status = danger ? I18n.format("amcinematics.orathion.escudo.perigo")
                        : I18n.format("amcinematics.orathion.escudo.sustentando");
                int statusCol = danger ? ArcaneHud.CRIMSON_HI : ArcaneHud.CYAN;
                ArcaneHud.textCentered(font, status, cx, top + 3.5F, 0.78F, (int) (panelW - 18F), 0xE6000000 | statusCol);
            }

            // Medidor duplo: força do Mana Shield (esquerda) vs pressão do planeta (direita)
            float barW = Math.min(BAR, panelW - 24F);
            float barX = cx - barW * 0.5F;
            float barH = 5.5F;
            ArcaneHud.rect(barX - 1F, gaugeY - 1F, barW + 2F, barH + 2F, 0x050712, 0.92F);
            ArcaneHud.rect(barX, gaugeY, barW, barH, 0x10152B, 0.88F);

            float pushW = (float) Math.max(0.0, Math.min(barW, barW * effort.push));
            if (pushW > 0.5F) {
                ArcaneHud.hGrad(barX, gaugeY, pushW, barH, 0x2A88E8, 0.96F, 0x9AF0FF, 0.98F, false);
                ArcaneHud.hGrad(barX, gaugeY, pushW, 1.5F, 0xFFFFFF, 0.35F, 0xFFFFFF, 0.75F, true);
            }

            float fallW = (float) Math.max(0.0, Math.min(barW, barW * effort.danger));
            if (fallW > 0.5F) {
                float fx = barX + barW - fallW;
                ArcaneHud.hGrad(fx, gaugeY, fallW, barH, 0xFF7B38, 0.96F, 0xD9243C, 0.96F, false);
                ArcaneHud.glow(fx, gaugeY + barH * 0.5F, 6F, 0xFF6A30, 0.45F);
            }

            // Faísca no ponto de avanço do escudo
            if (pushW > 2F && pushW < barW - 1F) {
                ArcaneHud.star(barX + pushW, gaugeY + barH * 0.5F, 4.2F, 0xFFFFFF, 0.85F, age * 0.12F);
            }

            // Contorno fino da barra
            ArcaneHud.rect(barX - 1F, gaugeY - 1F, barW + 2F, 0.8F, ArcaneHud.BORDER, 0.75F);
            ArcaneHud.rect(barX - 1F, gaugeY + barH + 0.2F, barW + 2F, 0.8F, ArcaneHud.GOLD_LO, 0.80F);
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }
}
