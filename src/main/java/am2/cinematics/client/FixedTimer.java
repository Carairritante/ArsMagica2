package am2.cinematics.client;

import am2.cinematics.AMCinematics;
import cpw.mods.fml.relauncher.ReflectionHelper;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;

/**
 * Substitui {@code Minecraft.timer} durante a captura offline para avançar o mundo,
 * partículas e céu em passo fixo, desacoplado do FPS real da máquina.
 */
final class FixedTimer extends Timer {
    private static Field timerField;
    private static boolean fieldUnavailable;
    private static Timer saved;
    private static FixedTimer installed;

    private final Schedule schedule;

    private FixedTimer(int fps) {
        super(20.0F);
        this.schedule = new Schedule(fps);
        this.timerSpeed = 1.0F;
        this.elapsedTicks = 0;
        this.renderPartialTicks = 0.0F;
        this.elapsedPartialTicks = 20.0F / Math.max(10, Math.min(240, fps));
    }

    @Override
    public void updateTimer() {
        schedule.step();
        this.elapsedTicks = schedule.elapsedTicks;
        this.renderPartialTicks = schedule.renderPartialTicks;
        this.elapsedPartialTicks = schedule.elapsedPartialTicks;
    }

    /** Instala o relógio fixo no cliente. Seguro chamar mais de uma vez; devolve false se o campo não estiver acessível. */
    static boolean install(Minecraft mc, int fps) {
        uninstall(mc);
        if (mc == null || fieldUnavailable) return false;
        try {
            if (timerField == null) {
                timerField = ReflectionHelper.findField(Minecraft.class, "timer", "field_71428_T");
            }
            Timer current = (Timer) timerField.get(mc);
            if (current == null) return false;
            saved = current;
            installed = new FixedTimer(fps);
            timerField.set(mc, installed);
            return true;
        } catch (Throwable t) {
            fieldUnavailable = true;
            AMCinematics.log.warn("Relógio fixo do Minecraft indisponível; captura seguirá usando apenas o ReviewClock: " + t);
            return false;
        }
    }

    /** Restaura o relógio original do Minecraft, se estiver instalado. */
    static void uninstall(Minecraft mc) {
        if (saved == null || timerField == null) {
            installed = null;
            saved = null;
            return;
        }
        try {
            if (mc != null && timerField.get(mc) == installed) {
                timerField.set(mc, saved);
            }
        } catch (Throwable t) {
            AMCinematics.log.error("Falha ao restaurar Minecraft.timer após captura", t);
        } finally {
            installed = null;
            saved = null;
        }
    }

    static boolean active() {
        return installed != null;
    }

    /** Cronograma racional exato (20 ticks/s) por índice de quadro, testável sem nativos LWJGL. */
    static final class Schedule {
        private final int fps;
        private long frameIndex = -1;
        private long prevWholeTick = 0;
        int elapsedTicks;
        float renderPartialTicks;
        float elapsedPartialTicks;

        Schedule(int fps) {
            this.fps = Math.max(10, Math.min(240, fps));
            this.elapsedPartialTicks = 20.0F / this.fps;
        }

        void step() {
            frameIndex++;
            long numerator = frameIndex * 20L;
            long currentWhole = numerator / fps;
            long remainder = numerator % fps;
            elapsedTicks = (int) Math.max(0L, currentWhole - prevWholeTick);
            prevWholeTick = currentWhole;
            renderPartialTicks = (float) ((double) remainder / fps);
            elapsedPartialTicks = 20.0F / fps;
        }

        long frameIndex() {
            return frameIndex;
        }
    }
}
