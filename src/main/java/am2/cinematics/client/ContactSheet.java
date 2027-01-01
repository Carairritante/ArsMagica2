package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Monta automaticamente uma contact sheet (grade de quadros-chave) com marcação de
 * tick, corte e FOV para revisão rápida de enquadramento e ritmo.
 */
final class ContactSheet {
    private static final int COLUMNS = 4;
    private static final int THUMB_WIDTH = 360;
    private static final int PAD = 10;
    private static final int HEADER_H = 38;
    private static final int CAPTION_H = 20;

    static final class Slot {
        final int tick;
        final int frameIndex;
        final int priority;
        final String label;
        final int fov;
        BufferedImage thumb;

        Slot(int tick, int frameIndex, int priority, String label, int fov) {
            this.tick = tick;
            this.frameIndex = frameIndex;
            this.priority = priority;
            this.label = label;
            this.fov = fov;
        }
    }

    private final List<Slot> slots;
    private final int fromTick, toTick;
    private int captured;

    ContactSheet(Scene scene, int fromTick, int toTick, int fps, int maxCells) {
        this.fromTick = fromTick;
        this.toTick = toTick;
        this.slots = plan(scene, fromTick, toTick, fps, maxCells);
    }

    List<Slot> slots() {
        return Collections.unmodifiableList(slots);
    }

    int capturedCount() {
        return captured;
    }

    /** Seleciona ticks-chave (cortes, impactos, falas, meio de planos longos, início e fim). */
    static List<Slot> plan(Scene scene, int fromTick, int toTick, int fps, int maxCells) {
        int start = Math.max(0, Math.min(scene.duration, fromTick));
        int end = Math.max(start + 1, Math.min(scene.duration, toTick <= 0 ? scene.duration : toTick));
        int totalFrames = ReviewClock.totalFrames(start, end, fps);
        List<Candidate> raw = new ArrayList<Candidate>();

        raw.add(new Candidate(start, 3, "início"));
        raw.add(new Candidate(Math.max(start, end - 1), 3, "fim"));

        List<Integer> shotStarts = new ArrayList<Integer>();
        shotStarts.add(start);
        int cutNumber = 0;
        for (Scene.Key key : scene.keys) {
            if (!key.cut) continue;
            cutNumber++;
            if (key.t > start && key.t < end) {
                raw.add(new Candidate(key.t, 5, "cut #" + cutNumber));
                shotStarts.add(key.t);
            }
        }
        shotStarts.add(end);
        for (int i = 0; i + 1 < shotStarts.size(); i++) {
            int a = shotStarts.get(i), b = shotStarts.get(i + 1);
            if (b - a >= 60) {
                raw.add(new Candidate((a + b) / 2, 2, "meio"));
            }
        }

        for (Scene.Event e : scene.events) {
            if (e.type == Scene.Type.IMPACT && e.t >= start && e.t < end) {
                raw.add(new Candidate(e.t, 4, "impacto"));
            } else if (e.type == Scene.Type.TITLE) {
                int showTick = Math.min(end - 1, e.t + Math.min(12, Math.max(0, e.duration / 2)));
                if (showTick >= start && showTick < end) {
                    raw.add(new Candidate(showTick, 4, "fala"));
                }
            }
        }

        Collections.sort(raw, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                if (a.tick != b.tick) return Integer.compare(a.tick, b.tick);
                return Integer.compare(b.priority, a.priority);
            }
        });

        // Deduplica pontos muito próximos (<= 2 ticks), preservando o rótulo mais importante.
        List<Candidate> merged = new ArrayList<Candidate>();
        for (Candidate c : raw) {
            if (merged.isEmpty()) {
                merged.add(c);
                continue;
            }
            Candidate prev = merged.get(merged.size() - 1);
            if (c.tick - prev.tick <= 2) {
                if (c.priority > prev.priority) merged.set(merged.size() - 1, c);
            } else {
                merged.add(c);
            }
        }

        int cap = Math.max(2, Math.min(48, maxCells));
        if (merged.size() > cap) {
            merged = thin(merged, cap);
        }

        Scene.Sample sample = new Scene.Sample();
        List<Slot> out = new ArrayList<Slot>(merged.size());
        for (Candidate c : merged) {
            int frameIdx = Math.max(0, Math.min(totalFrames - 1,
                    (int) Math.round((c.tick - start) * (double) fps / 20.0)));
            scene.sample(c.tick, sample);
            out.add(new Slot(c.tick, frameIdx, c.priority, c.label, (int) Math.round(sample.fov)));
        }
        return out;
    }

    private static List<Candidate> thin(List<Candidate> list, int cap) {
        // Mantém início e fim; dos intermediários, prioriza os de maior peso distribuídos ao longo da cena.
        List<Candidate> selected = new ArrayList<Candidate>(cap);
        selected.add(list.get(0));
        selected.add(list.get(list.size() - 1));
        List<Candidate> middle = new ArrayList<Candidate>(list.subList(1, list.size() - 1));
        int want = cap - 2;
        if (middle.size() <= want) {
            selected.addAll(middle);
        } else {
            // Seleciona por prioridade decrescente; dentro da mesma prioridade, distribui por índice.
            List<Candidate> ranked = new ArrayList<Candidate>(middle);
            Collections.sort(ranked, new Comparator<Candidate>() {
                @Override
                public int compare(Candidate a, Candidate b) {
                    if (a.priority != b.priority) return Integer.compare(b.priority, a.priority);
                    return Integer.compare(a.tick, b.tick);
                }
            });
            List<Candidate> kept = new ArrayList<Candidate>(want);
            int i = 0;
            while (i < ranked.size() && kept.size() < want) {
                int p = ranked.get(i).priority;
                int j = i;
                while (j < ranked.size() && ranked.get(j).priority == p) j++;
                int groupSize = j - i;
                int slotsLeft = want - kept.size();
                if (groupSize <= slotsLeft) {
                    for (int k = i; k < j; k++) kept.add(ranked.get(k));
                } else {
                    for (int s = 0; s < slotsLeft; s++) {
                        int pick = i + (int) Math.round(s * (groupSize - 1.0) / Math.max(1, slotsLeft - 1));
                        kept.add(ranked.get(pick));
                    }
                }
                i = j;
            }
            selected.addAll(kept);
        }
        Collections.sort(selected, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                return Integer.compare(a.tick, b.tick);
            }
        });
        return selected;
    }

    /** Se {@code frameIndex} corresponde a algum quadro-chave, guarda a miniatura direto do buffer rgb24. */
    void onVideoFrame(int frameIndex, byte[] rgb24BottomUp, int srcW, int srcH) {
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.thumb == null && slot.frameIndex == frameIndex) {
                acceptRgb24(i, rgb24BottomUp, srcW, srcH);
            }
        }
    }

    /** Reduz e inverte verticalmente um quadro {@code rgb24} (origem inferior esquerda) para a célula {@code slotIndex}. */
    void acceptRgb24(int slotIndex, byte[] rgb24BottomUp, int srcW, int srcH) {
        if (slotIndex < 0 || slotIndex >= slots.size() || rgb24BottomUp == null || srcW <= 0 || srcH <= 0) return;
        Slot slot = slots.get(slotIndex);
        int tw = THUMB_WIDTH;
        int th = Math.max(96, (int) Math.round((double) THUMB_WIDTH * srcH / srcW));
        BufferedImage img = new BufferedImage(tw, th, BufferedImage.TYPE_INT_RGB);
        int stride = srcW * 3;
        for (int y = 0; y < th; y++) {
            // Inverte Y: linha 0 do PNG corresponde ao topo (srcH - 1) no OpenGL.
            int sy = srcH - 1 - Math.min(srcH - 1, (int) ((y + 0.5) * srcH / th));
            int rowOff = sy * stride;
            for (int x = 0; x < tw; x++) {
                int sx = Math.min(srcW - 1, (int) ((x + 0.5) * srcW / tw));
                int off = rowOff + sx * 3;
                if (off + 2 >= rgb24BottomUp.length) continue;
                int r = rgb24BottomUp[off] & 0xFF;
                int g = rgb24BottomUp[off + 1] & 0xFF;
                int b = rgb24BottomUp[off + 2] & 0xFF;
                img.setRGB(x, y, (r << 16) | (g << 8) | b);
            }
        }
        if (slot.thumb == null) captured++;
        slot.thumb = img;
    }

    /** Grava a grade final em PNG. */
    void writePng(File outFile, String sceneName, int srcW, int srcH, int fps) throws IOException {
        int count = slots.size();
        if (count == 0) return;
        int cols = Math.min(COLUMNS, count);
        int rows = (count + cols - 1) / cols;
        int cellW = THUMB_WIDTH;
        int thumbH = Math.max(96, (int) Math.round((double) THUMB_WIDTH * Math.max(1, srcH) / Math.max(1, srcW)));
        for (Slot s : slots) {
            if (s.thumb != null) {
                thumbH = s.thumb.getHeight();
                break;
            }
        }
        int cellH = thumbH + CAPTION_H;
        int totalW = PAD + cols * (cellW + PAD);
        int totalH = HEADER_H + PAD + rows * (cellH + PAD);

        BufferedImage sheet = new BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(new Color(0x0D101B));
            g.fillRect(0, 0, totalW, totalH);

            // Cabeçalho
            g.setColor(new Color(0x161B2E));
            g.fillRect(0, 0, totalW, HEADER_H);
            g.setColor(new Color(0x3D4C8A));
            g.drawLine(0, HEADER_H - 1, totalW, HEADER_H - 1);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            g.setColor(new Color(0xFFE08C));
            g.drawString("AMCinematics • " + sceneName, PAD, 24);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            g.setColor(new Color(0xC5CEE8));
            String meta = srcW + "x" + srcH + "  |  " + fps + " fps  |  ticks " + fromTick + "–" + toTick
                    + "  |  " + captured + "/" + count + " quadros-chave";
            int metaW = g.getFontMetrics().stringWidth(meta);
            g.drawString(meta, Math.max(PAD + 240, totalW - PAD - metaW), 24);

            Font captionFont = new Font(Font.MONOSPACED, Font.BOLD, 12);
            g.setFont(captionFont);
            for (int i = 0; i < count; i++) {
                Slot slot = slots.get(i);
                int col = i % cols, row = i / cols;
                int x = PAD + col * (cellW + PAD);
                int y = HEADER_H + PAD + row * (cellH + PAD);

                g.setColor(new Color(0x181E33));
                g.fillRect(x, y, cellW, cellH);

                if (slot.thumb != null) {
                    g.drawImage(slot.thumb, x, y + CAPTION_H, cellW, thumbH, null);
                } else {
                    g.setColor(new Color(0x090B14));
                    g.fillRect(x, y + CAPTION_H, cellW, thumbH);
                }

                g.setColor(new Color(0x121728));
                g.fillRect(x, y, cellW, CAPTION_H);
                g.setColor(slot.priority >= 5 ? new Color(0xDF80FF) : slot.priority >= 4 ? new Color(0xFFBD55) : new Color(0x7FE3FF));
                String caption = String.format("t=%03d  %s  fov %d", slot.tick, slot.label, slot.fov);
                g.drawString(caption, x + 6, y + 14);

                g.setColor(new Color(0x323D66));
                g.drawRect(x, y, cellW - 1, cellH - 1);
            }
        } finally {
            g.dispose();
        }
        File parent = outFile.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();
        ImageIO.write(sheet, "png", outFile);
    }

    private static final class Candidate {
        final int tick, priority;
        final String label;

        Candidate(int tick, int priority, String label) {
            this.tick = tick;
            this.priority = priority;
            this.label = label;
        }
    }
}
