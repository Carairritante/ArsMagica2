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

    static void draw(Minecraft mc, Effort.View effort, boolean mine, boolean pressing, String holder, int age) {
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
            // Pisca até a pessoa apertar.
            int alpha = pressing ? 0x90 : 0xB0 + (int) (0x4F * Math.abs(Math.sin(age * 0.16)));
            int top = (int) (height * 0.79);
            mc.fontRenderer.drawStringWithShadow(text, (width - mc.fontRenderer.getStringWidth(text)) / 2, top,
                    alpha << 24 | (pressing ? 0xBFE4FF : 0xFFFFFF));
            int left = (width - BAR) / 2, y = top + 13;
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
