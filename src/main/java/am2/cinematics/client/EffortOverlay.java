package am2.cinematics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import org.lwjgl.opengl.GL11;

/** O que segurar e como vai o escudo, embaixo da tela, enquanto o planeta pesa sobre ele. */
final class EffortOverlay {
    /** O jogo chama este de "Button 2". */
    private static final int RIGHT_CLICK = -99;
    private static final int BAR = 180;

    private EffortOverlay() {}

    static void draw(Minecraft mc, Effort.View effort, boolean mine, boolean pressing, String holder, int age, int steady,
                     boolean watching) {
        // Quem já segura não precisa mais ler: fica só a barra. Ao soltar, o aviso volta na hora.
        draw(mc, effort, mine, pressing && !watching, holder, age, false, watching, 1 - SoloEffort.ease(watching ? age : steady, watching ? 70 : 40, watching ? 90 : 56));
    }

    static void rehearsal(Minecraft mc, Effort.View effort, boolean pressing, int age) {
        draw(mc, effort, true, pressing, "", age, true, false, 1);
    }

    private static void draw(Minecraft mc, Effort.View effort, boolean mine, boolean pressing, String holder,
                             int age, boolean rehearsal, boolean watching, double words) {
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = res.getScaledWidth(), height = res.getScaledHeight();
        mc.entityRenderer.setupOverlayRendering();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            int code = mc.gameSettings.keyBindUseItem.getKeyCode();
            String key = code == RIGHT_CLICK ? I18n.format("amcinematics.orathion.direito")
                    : GameSettings.getKeyDisplayString(code);
            String text = mine ? I18n.format("amcinematics.orathion.segure", key)
                    : I18n.format("amcinematics.orathion.ajude", key, holder);
            if (watching) text = I18n.format("amcinematics.orathion.observe");
            if (rehearsal) text = pressing ? "Ensaio • segurando" : "Ensaio • solto";
            // Pisca até a pessoa apertar.
            int alpha = pressing ? 0xFF : 0xD0 + (int) (0x2F * Math.abs(Math.sin(age * 0.16)));
            int top = (int) (height * 0.79);
            int textWidth = Math.max(1, mc.fontRenderer.getStringWidth(text));
            float scale = Math.min(height >= 320 ? 1.35F : 1F, (width - 18F) / textWidth);
            int half = Math.max(BAR / 2, (int) Math.ceil(textWidth * scale / 2)) + 6;
            int left = (width - BAR) / 2, y = top + (int) Math.ceil(9 * scale) + 3;
            if (words > 0) Gui.drawRect(width / 2 - half, top - 3, width / 2 + half, y + 7, (int) (0xC4 * words) << 24 | 0x080D1A);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(width * .5F, top, 0);
                GL11.glScalef(scale, scale, 1);
                // Com alfa abaixo de 4 a fonte do jogo desenha tudo opaco.
                alpha = (int) (alpha * words);
                if (alpha > 4) mc.fontRenderer.drawStringWithShadow(text, -textWidth / 2, 0,
                        alpha << 24 | (pressing ? 0xD5F7FF : 0xFFFFFF));
            } finally {
                GL11.glPopMatrix();
            }
            Gui.drawRect(left - 1, y - 1, left + BAR + 1, y + 5, 0xB0060212);
            Gui.drawRect(left, y, left + (int) (BAR * effort.push), y + 4, 0xFF6CCBFF);
            int fall = (int) (BAR * effort.danger);
            if (fall > 0) Gui.drawRect(left + BAR - fall, y, left + BAR, y + 4, 0xE0FF5A2A);
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }
}
