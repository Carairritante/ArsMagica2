package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import am2.cinematics.ritual.ShieldRehearsal;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.server.SceneStore;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** A é a cena de abertura. R só substitui B depois de ler e validar a nova versão. */
final class DirectorReview {
    final String name;
    final ReviewClock clock;
    final ShieldReview shield;
    final RigOverlay rig = new RigOverlay();
    DirectorCapture capture;
    int groupCount;
    private final Scene original;
    private Scene edited;
    private boolean useEdited, help = true;
    boolean particles = true, effects = true, free, joints, trails, shake = true;
    private double x, y, z;
    private float yaw, pitch;
    private String note = "";

    DirectorReview(String name, String player, int tick) throws IOException {
        this.name = name;
        shield = "disputa".equals(name) ? new ShieldReview() : null;
        original = read(player);
        clock = new ReviewClock(duration(), tick);
    }

    boolean capturing() {
        return capture != null && !capture.isFinished();
    }

    private Scene read(String player) throws IOException {
        String source = shield == null ? name : "orathion_planeta";
        Scene result = Scene.parse(SceneStore.read(source).replace("{player}", player.replaceAll("[^A-Za-z0-9_ ]", "")));
        if (shield != null && (result.sustain < 0 || result.stand == null || result.pose.isEmpty()))
            throw new IOException("A cena do planeta precisa de sustentação, marca e pose.");
        return result;
    }

    Scene scene() { return useEdited ? edited : original; }

    int duration() { return shield == null ? scene().duration : ShieldReview.END; }
    int sceneTick() { return shield == null ? clock.tick() : scene().sustain; }

    boolean pose(double t, Pose.Key key) {
        if (shield != null) return shield.pose(scene(), t, key);
        if (!Pose.sample(scene().pose, t, key)) return false;
        if (SoloEffort.launchScene(scene())) SoloEffort.launch(key, t - scene().sustain);
        return true;
    }

    private void step(int direction) {
        if (!Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) {
            clock.seek(clock.tick() + direction);
            return;
        }
        if (shield != null) {
            clock.seek(ShieldReview.next(clock.tick(), direction));
            return;
        }
        int target = direction < 0 ? 0 : scene().duration;
        for (Pose.Key pose : scene().pose) {
            if (direction * (pose.t - clock.tick()) > 0 && direction * (target - pose.t) > 0) target = pose.t;
        }
        clock.seek(target);
    }

    /** Retorna true se a preparação dos atores e da câmera deve ser refeita. */
    boolean key(int code, CameraEntity camera, String player) {
        if (capturing()) return false;
        note = "";
        switch (code) {
            case Keyboard.KEY_SPACE: clock.togglePlay(); break;
            case Keyboard.KEY_LEFT: step(-1); break;
            case Keyboard.KEY_RIGHT: step(1); break;
            case Keyboard.KEY_UP: clock.speed(true); break;
            case Keyboard.KEY_DOWN: clock.speed(false); break;
            case Keyboard.KEY_HOME: clock.seek(0); break;
            case Keyboard.KEY_END: clock.seek(duration()); break;
            case Keyboard.KEY_LBRACKET: clock.markIn(); break;
            case Keyboard.KEY_RBRACKET: clock.markOut(); break;
            case Keyboard.KEY_O: clock.toggleLoop(); break;
            case Keyboard.KEY_P: particles = !particles; break;
            case Keyboard.KEY_V: effects = !effects; break;
            case Keyboard.KEY_G: joints = !joints; break;
            case Keyboard.KEY_Y: trails = !trails; break;
            case Keyboard.KEY_N: shake = !shake; break;
            case Keyboard.KEY_H: help = !help; break;
            case Keyboard.KEY_C:
                free = !free;
                x = camera.posX;
                y = camera.posY;
                z = camera.posZ;
                yaw = camera.rotationYaw;
                pitch = camera.rotationPitch;
                break;
            case Keyboard.KEY_R:
                try {
                    edited = read(player);
                } catch (IOException | RuntimeException ex) {
                    note = "JSON recusado. " + ex.getMessage();
                    break;
                }
                useEdited = true;
                clock.resize(duration());
                return true;
            case Keyboard.KEY_B:
                if (edited == null) {
                    note = "Edite o JSON e use R para carregar B.";
                    break;
                }
                useEdited = !useEdited;
                clock.resize(duration());
                return true;
            default: break;
        }
        return false;
    }

    private static int axis(int plus, int minus) {
        return (Keyboard.isKeyDown(plus) ? 1 : 0) - (Keyboard.isKeyDown(minus) ? 1 : 0);
    }

    void move() {
        if (!free) return;
        double step = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) ? 1.5 : 0.12;
        yaw += 2 * axis(Keyboard.KEY_L, Keyboard.KEY_J);
        pitch = Math.max(-90, Math.min(90, pitch + 2 * axis(Keyboard.KEY_K, Keyboard.KEY_I)));
        double a = Math.toRadians(yaw);
        double f = step * axis(Keyboard.KEY_W, Keyboard.KEY_S);
        double r = step * axis(Keyboard.KEY_D, Keyboard.KEY_A);
        x -= Math.sin(a) * f + Math.cos(a) * r;
        z += Math.cos(a) * f - Math.sin(a) * r;
        y += step * axis(Keyboard.KEY_PRIOR, Keyboard.KEY_NEXT);
    }

    void apply(CameraEntity camera) {
        camera.setPose(x, y, z, yaw, pitch);
    }

    void hud(Minecraft mc) {
        FontRenderer font = mc.fontRenderer;
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = res.getScaledWidth();
        String[] lines = {
            (useEdited ? "B " : "A ") + name + "  " + clock.tick() + "/" + duration()
                + (groupCount > 0 ? "  grupo +" + groupCount : "")
                + (shield == null ? "" : ShieldRehearsal.holding(clock.tick()) ? "  segurando" : "  solto")
                + (clock.playing() ? " > " : " || ") + clock.rate() + "x  H ajuda",
            "Espaço tocar | setas tempo/velocidade | Backspace sair",
            "[ ] trecho " + clock.first() + "–" + clock.last() + "  O repetir " + on(clock.looping())
                + "  R reler  B comparar",
            "G rig " + on(joints) + "  Y rastros " + on(trails) + "  P partículas " + on(particles),
            "V efeitos " + on(effects) + "  N shake " + on(shake) + "  C livre " + on(free),
            "Livre: WASD  PgUp/Dn  IJKL girar  Shift rápido"
        };
        mc.entityRenderer.setupOverlayRendering();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            timeline(width, res.getScaledHeight() - 13);
            int count = help ? lines.length : 1;
            Gui.drawRect(2, 2, width - 2, 6 + 10 * count, 0xB0101222);
            for (int i = 0; i < count; i++) {
                font.drawStringWithShadow(font.trimStringToWidth(lines[i], width - 12), 6, 5 + i * 10,
                        i == 0 ? 0x70FFFF : 0xFFFFFF);
            }
            if (!note.isEmpty()) font.drawStringWithShadow(font.trimStringToWidth(note, width - 12),
                    6, 9 + count * 10, 0xFF9988);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private int screenX(int tick, int width) {
        return 8 + (width - 16) * tick / duration();
    }

    private void timeline(int width, int y) {
        Gui.drawRect(3, y - 5, width - 3, y + 9, 0xC0101222);
        Gui.drawRect(8, y, width - 8, y + 2, 0xFF55556A);
        Gui.drawRect(screenX(clock.first(), width), y, screenX(clock.last(), width), y + 2,
                clock.looping() ? 0xFF62E0A7 : 0xFF8793AD);
        if (shield == null) sceneMarks(width, y);
        else {
            Gui.drawRect(screenX(ShieldRehearsal.LET_GO, width), y, screenX(ShieldRehearsal.RESUME, width), y + 2, 0xFFFF704E);
            for (int t = 1; t < ShieldReview.END; t++) if (ShieldReview.mark(t)) {
                int mark = screenX(t, width);
                Gui.drawRect(mark, y - 4, mark + 2, y, PlanetPressure.impact(t) ? 0xFFFFBD55 : 0xFF62D8FF);
            }
        }
        int cursor = screenX(clock.tick(), width);
        Gui.drawRect(cursor - 1, y - 5, cursor + 1, y + 8, 0xFFFFFFFF);
    }

    private void sceneMarks(int width, int y) {
        for (Pose.Key key : scene().pose) {
            int x = screenX(key.t, width);
            Gui.drawRect(x, y - 3, x + 1, y, 0xFF62D8FF);
        }
        for (Scene.Key key : scene().keys) {
            if (!key.cut) continue;
            int x = screenX(key.t, width);
            Gui.drawRect(x, y + 2, x + 1, y + 6, 0xFFDF80FF);
        }
        for (Scene.Event event : scene().events) {
            if (event.type != Scene.Type.FADE && event.type != Scene.Type.SHAKE) continue;
            int x = screenX(event.t, width);
            Gui.drawRect(x, y + 2, x + 2, y + 5, 0xFFFFBD55);
        }
    }

    private static String on(boolean value) { return value ? "+" : "-"; }
}
