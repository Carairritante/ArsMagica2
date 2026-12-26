package am2.cinematics.client;

import am2.bosses.orathion.client.OrathionSounds;
import am2.cinematics.network.AnswerMessage;
import am2.cinematics.network.CallMessage;
import am2.cinematics.network.Net;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * O chamado de mana na tela de quem pode ajudar, e a voz do Orathion para quem acabou a
 * World Fusion. Não abre janela, para não atrapalhar
 * quem está lutando: aceita ou recusa com uma tecla (ou clicando na mensagem do chat).
 */
public class CallClient {
    private static final int ACCEPT = Keyboard.KEY_Y, REFUSE = Keyboard.KEY_N;
    private static final int WIDTH = 214, HEIGHT = 56, TOP = 24, FADE = 8;

    private final ConcurrentLinkedQueue<Object> inbox = new ConcurrentLinkedQueue<Object>();
    private CallMessage call;
    private int age, closing;

    void enqueue(CallMessage message) {
        inbox.add(message);
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        inbox.add(Boolean.FALSE);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Object message;
        while ((message = inbox.poll()) != null) {
            if (!(message instanceof CallMessage)) {
                call = null;
                continue;
            }
            CallMessage next = (CallMessage) message;
            if (next.ticks > 0) {
                call = next;
                age = closing = 0;
                OrathionSounds.scene(next.voice ? "phrase" : "invite", 1, 1);
            } else if (call != null && call.call == next.call && closing == 0) {
                closing = 1;
            }
        }
        if (call == null) return;
        age++;
        if (closing > 0 && ++closing > FADE || age > call.ticks) call = null;
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (call == null || closing > 0 || !Keyboard.getEventKeyState()) return;
        int key = Keyboard.getEventKey();
        if (key != ACCEPT && key != REFUSE) return;
        Net.channel.sendToServer(new AnswerMessage(call.call, key == ACCEPT));
        OrathionSounds.scene(key == ACCEPT ? "accept" : "refuse", 1, 1);
        closing = 1;
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        if (call == null || event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        double time = age + event.partialTicks;
        double in = Math.min(1, time / FADE), out = closing > 0 ? Math.max(0, 1 - (closing + event.partialTicks) / FADE) : 1;
        double show = Math.max(0, Math.min(in, out));
        int alpha = (int) (255 * show);
        if (alpha < 8) return;
        int left = (event.resolution.getScaledWidth() - WIDTH) / 2, top = (int) (TOP - 14 * (1 - show));
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            panel(left, top, alpha, time, call.voice);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            String text = call.voice ? "amcinematics.orathion.voz" : "amcinematics.orathion.chamado";
            centered(mc, I18n.format(text), top + 8, call.voice ? 0xFFC85A : 0x7FD4FF, alpha);
            centered(mc, I18n.format(text + ".texto", call.name), top + 21, 0xFFFFFF, alpha);
            centered(mc, I18n.format(text + ".teclas", Keyboard.getKeyName(ACCEPT),
                    Keyboard.getKeyName(REFUSE)), top + 35, 0xC9B8E8, alpha);
            // O tempo que resta, como mana se esgotando.
            int bar = (int) ((WIDTH - 24) * Math.max(0, 1 - time / call.ticks));
            Gui.drawRect(left + 12, top + HEIGHT - 7, left + 12 + bar, top + HEIGHT - 5, alpha << 24 | (call.voice ? 0xFFC85A : 0x4DB8FF));
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    private static void centered(Minecraft mc, String text, int y, int color, int alpha) {
        int width = mc.fontRenderer.getStringWidth(text);
        int middle = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaledWidth() / 2;
        float fit = Math.min(1, (WIDTH - 14) / (float) width);
        GL11.glPushMatrix();
        GL11.glTranslatef(middle - width * fit / 2, y, 0);
        GL11.glScalef(fit, fit, 1);
        mc.fontRenderer.drawStringWithShadow(text, 0, 0, alpha << 24 | color);
        GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_BLEND);
    }

    /** Placa escura com a borda de mana correndo em volta. */
    private static void panel(int left, int top, int alpha, double time, boolean voice) {
        Gui.drawRect(left, top, left + WIDTH, top + HEIGHT, alpha * 3 / 4 << 24 | 0x0B0620);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        double around = 2.0 * (WIDTH + HEIGHT);
        Tessellator tess = Tessellator.instance;
        for (int pass = 0; pass < 2; pass++) {
            double grow = pass == 0 ? 1 : 5;
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (double s = 0; s <= around; s += 4) {
                double[] p = edge(s, left, top);
                double wave = 0.55 + 0.45 * Math.sin(s * 0.045 - time * 0.22);
                tess.setColorRGBA_I(voice ? 0xFFC85A : 0x58BEFF, (int) (alpha * wave * (pass == 0 ? 1 : 0.35)));
                tess.addVertex(p[0], p[1], 0);
                tess.setColorRGBA_I(0x8A5CFF, pass == 0 ? (int) (alpha * wave) : 0);
                tess.addVertex(p[0] + p[2] * grow, p[1] + p[3] * grow, 0);
            }
            tess.draw();
        }
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    /** Ponto do contorno e a direção para fora. */
    private static double[] edge(double s, double left, double top) {
        if (s < WIDTH) return new double[] { left + s, top, 0, -1 };
        s -= WIDTH;
        if (s < HEIGHT) return new double[] { left + WIDTH, top + s, 1, 0 };
        s -= HEIGHT;
        if (s < WIDTH) return new double[] { left + WIDTH - s, top + HEIGHT, 0, 1 };
        s -= WIDTH;
        return new double[] { left, top + HEIGHT - Math.min(s, HEIGHT), -1, 0 };
    }
}
