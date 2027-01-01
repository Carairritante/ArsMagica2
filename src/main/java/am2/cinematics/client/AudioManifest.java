package am2.cinematics.client;

import am2.cinematics.AMCinematics;
import am2.cinematics.scene.Scene;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

/**
 * Registra os eventos de áudio (SOUND, score e loops) com timestamps exatos durante a
 * captura offline, resolve os {@code .ogg} a partir do {@code sounds.json} do cliente e
 * gera o comando FFmpeg de mixagem final sobre o {@code .mp4} mudo.
 */
final class AudioManifest {
    private static final double SCORE_FADE_OUT_SEC = 1.5;
    private static final double LOOP_FADE_SEC = 0.6;

    static final class SoundEntry {
        final int tick;
        final double sec;
        final String id;
        final double volume;
        final double pitch;
        String resolvedFile;

        SoundEntry(int tick, double sec, String id, double volume, double pitch) {
            this.tick = tick;
            this.sec = sec;
            this.id = id;
            this.volume = volume;
            this.pitch = pitch;
        }
    }

    static final class ScoreEntry {
        final int startTick;
        int endTick;
        final double startSec;
        double endSec;
        final String name;
        final String id;
        final double volume;
        final boolean loop;
        final double fadeOutSec;
        String resolvedFile;

        ScoreEntry(int startTick, double startSec, String name, double volume, boolean loop) {
            this.startTick = startTick;
            this.endTick = startTick;
            this.startSec = startSec;
            this.endSec = startSec;
            this.name = name;
            this.id = name.indexOf(':') < 0 ? "arsmagica2:orathion." + name : name;
            this.volume = volume;
            this.loop = loop;
            this.fadeOutSec = SCORE_FADE_OUT_SEC;
        }
    }

    static final class LoopEntry {
        final String id;
        final int startTick;
        int endTick;
        final double startSec;
        double endSec;
        double volumeSum;
        int samples;
        final double pitch;
        String resolvedFile;

        LoopEntry(String id, int startTick, double startSec, double volume, double pitch) {
            this.id = id;
            this.startTick = startTick;
            this.endTick = startTick;
            this.startSec = startSec;
            this.endSec = startSec;
            this.volumeSum = volume;
            this.samples = 1;
            this.pitch = pitch;
        }

        double avgVolume() {
            return samples <= 0 ? 0 : volumeSum / samples;
        }
    }

    static final class MixTrack {
        final File file;
        final double startSec;
        final double durationSec; // <= 0 significa tocar até o fim natural do arquivo
        final double volume;
        final double pitch;
        final boolean loop;
        final double fadeInSec;
        final double fadeOutSec;

        MixTrack(File file, double startSec, double durationSec, double volume, double pitch,
                boolean loop, double fadeInSec, double fadeOutSec) {
            this.file = file;
            this.startSec = startSec;
            this.durationSec = durationSec;
            this.volume = volume;
            this.pitch = pitch;
            this.loop = loop;
            this.fadeInSec = fadeInSec;
            this.fadeOutSec = fadeOutSec;
        }
    }

    final String sceneName;
    final int fps, fromTick, toTick;
    final String language;
    final List<SoundEntry> sounds = new ArrayList<SoundEntry>();
    final List<ScoreEntry> scores = new ArrayList<ScoreEntry>();
    final List<LoopEntry> loops = new ArrayList<LoopEntry>();
    final List<String> unresolved = new ArrayList<String>();

    private ScoreEntry openScore;
    private final Map<String, LoopEntry> openLoops = new LinkedHashMap<String, LoopEntry>();

    AudioManifest(String sceneName, int fps, int fromTick, int toTick, String language) {
        this.sceneName = sceneName;
        this.fps = fps;
        this.fromTick = fromTick;
        this.toTick = toTick;
        this.language = language == null ? "pt" : language;
    }

    double totalSeconds() {
        return Math.max(0.05, (toTick - fromTick) / 20.0);
    }

    void recordSound(int tick, String soundId, double volume, double pitch) {
        if (soundId == null || soundId.isEmpty() || tick < fromTick || tick > toTick) return;
        double sec = Math.max(0.0, (tick - fromTick) / 20.0);
        String normalized = soundId.indexOf(':') < 0 ? "minecraft:" + soundId : soundId;
        sounds.add(new SoundEntry(tick, round3(sec), normalized, round3(volume), round3(pitch)));
    }

    void tickScore(int tick, Scene.Cue cue) {
        if (tick < fromTick || tick > toTick) return;
        double sec = Math.max(0.0, (tick - fromTick) / 20.0);
        if (cue == null || cue.name == null || cue.name.isEmpty()) {
            if (openScore != null) {
                openScore.endTick = tick;
                openScore.endSec = round3(sec);
                openScore = null;
            }
            return;
        }
        if (openScore == null || !openScore.name.equals(cue.name)) {
            if (openScore != null) {
                openScore.endTick = tick;
                openScore.endSec = round3(sec);
            }
            openScore = new ScoreEntry(tick, round3(sec), cue.name, round3(cue.volume), cue.loop);
            scores.add(openScore);
        }
        openScore.endTick = tick + 1;
        openScore.endSec = round3((tick + 1 - fromTick) / 20.0);
    }

    void tickLoop(int tick, String name, double volume, double pitch) {
        if (name == null || name.isEmpty() || volume <= 0.01 || tick < fromTick || tick > toTick) return;
        String id = name.indexOf(':') < 0 ? "arsmagica2:orathion." + name : name;
        LoopEntry cur = openLoops.get(id);
        if (cur != null && tick - cur.endTick <= 2) {
            cur.endTick = tick + 1;
            cur.endSec = round3((tick + 1 - fromTick) / 20.0);
            cur.volumeSum += volume;
            cur.samples++;
        } else {
            LoopEntry next = new LoopEntry(id, tick, round3((tick - fromTick) / 20.0), volume, round3(pitch));
            next.endTick = tick + 1;
            next.endSec = round3((tick + 1 - fromTick) / 20.0);
            openLoops.put(id, next);
            loops.add(next);
        }
    }

    void finish() {
        double endSec = round3(totalSeconds());
        if (openScore != null) {
            openScore.endTick = Math.max(openScore.endTick, toTick);
            openScore.endSec = Math.min(endSec, Math.max(openScore.endSec, endSec));
            openScore = null;
        }
        openLoops.clear();
    }

    /** Interpreta {@code sounds.json} em um mapa chave -> lista de caminhos relativos de {@code .ogg}. */
    static Map<String, List<String>> parseSoundsJson(String jsonText) {
        Map<String, List<String>> map = new HashMap<String, List<String>>();
        if (jsonText == null || jsonText.isEmpty()) return map;
        JsonObject root = new JsonParser().parse(jsonText).getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject def = entry.getValue().getAsJsonObject();
            if (!def.has("sounds") || !def.get("sounds").isJsonArray()) continue;
            JsonArray arr = def.getAsJsonArray("sounds");
            List<String> paths = new ArrayList<String>(arr.size());
            for (JsonElement el : arr) {
                if (el.isJsonPrimitive()) {
                    paths.add(el.getAsString());
                } else if (el.isJsonObject() && el.getAsJsonObject().has("name")) {
                    paths.add(el.getAsJsonObject().get("name").getAsString());
                }
            }
            if (!paths.isEmpty()) map.put(entry.getKey(), paths);
        }
        return map;
    }

    /** Resolve os {@code .ogg} via {@link IResourceManager} do cliente e copia para {@code audioDir}. */
    List<MixTrack> resolveAndExtract(IResourceManager resources, File audioDir) {
        finish();
        List<MixTrack> tracks = new ArrayList<MixTrack>();
        if (resources == null) return tracks;
        Map<String, Map<String, List<String>>> domains = new HashMap<String, Map<String, List<String>>>();
        Map<String, File> extracted = new HashMap<String, File>();

        for (SoundEntry s : sounds) {
            File f = resolveOne(resources, domains, extracted, audioDir, s.id, s.tick);
            if (f != null) {
                s.resolvedFile = f.getName();
                tracks.add(new MixTrack(f, s.sec, 0, s.volume, s.pitch, false, 0, 0));
            }
        }
        for (ScoreEntry sc : scores) {
            File f = resolveOne(resources, domains, extracted, audioDir, sc.id, sc.startTick);
            if (f != null) {
                sc.resolvedFile = f.getName();
                double dur = Math.max(0.1, sc.endSec - sc.startSec);
                tracks.add(new MixTrack(f, sc.startSec, sc.loop ? dur : Math.min(dur, totalSeconds() - sc.startSec),
                        sc.volume, 1.0, sc.loop, 0, sc.endTick < toTick ? sc.fadeOutSec : 0));
            }
        }
        for (LoopEntry lp : loops) {
            File f = resolveOne(resources, domains, extracted, audioDir, lp.id, lp.startTick);
            if (f != null) {
                lp.resolvedFile = f.getName();
                double dur = Math.max(0.1, lp.endSec - lp.startSec);
                tracks.add(new MixTrack(f, lp.startSec, dur, lp.avgVolume(), lp.pitch, true,
                        Math.min(LOOP_FADE_SEC, dur * 0.35), Math.min(LOOP_FADE_SEC, dur * 0.35)));
            }
        }
        return tracks;
    }

    private File resolveOne(IResourceManager resources, Map<String, Map<String, List<String>>> domains,
            Map<String, File> extracted, File audioDir, String soundId, int seedTick) {
        int colon = soundId.indexOf(':');
        String domain = colon > 0 ? soundId.substring(0, colon) : "minecraft";
        String key = colon > 0 ? soundId.substring(colon + 1) : soundId;
        Map<String, List<String>> table = domains.get(domain);
        if (table == null) {
            table = loadSoundsJson(resources, domain);
            domains.put(domain, table);
        }
        List<String> variants = table.get(key);
        if (variants == null || variants.isEmpty()) {
            if (!unresolved.contains(soundId)) unresolved.add(soundId);
            return null;
        }
        int idx = Math.abs(seedTick * 31 + key.hashCode()) % variants.size();
        String rel = variants.get(idx);
        String oggDomain = domain;
        int rColon = rel.indexOf(':');
        if (rColon > 0) {
            oggDomain = rel.substring(0, rColon);
            rel = rel.substring(rColon + 1);
        }
        String cacheKey = oggDomain + ":" + rel;
        File cached = extracted.get(cacheKey);
        if (cached != null) return cached;

        ResourceLocation loc = new ResourceLocation(oggDomain, "sounds/" + rel + ".ogg");
        try {
            IResource res = resources.getResource(loc);
            if (!audioDir.isDirectory()) audioDir.mkdirs();
            String safe = (oggDomain + "__" + rel).replaceAll("[^A-Za-z0-9._-]", "_") + ".ogg";
            File outFile = new File(audioDir, safe);
            copyStream(res.getInputStream(), outFile);
            extracted.put(cacheKey, outFile);
            return outFile;
        } catch (IOException e) {
            if (!unresolved.contains(soundId)) unresolved.add(soundId);
            AMCinematics.log.warn("Áudio não encontrado no ResourceManager: " + loc);
            return null;
        }
    }

    private static Map<String, List<String>> loadSoundsJson(IResourceManager resources, String domain) {
        try {
            IResource res = resources.getResource(new ResourceLocation(domain, "sounds.json"));
            InputStream in = res.getInputStream();
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return parseSoundsJson(new String(out.toByteArray(), Scene.UTF8));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            return new HashMap<String, List<String>>();
        }
    }

    private static void copyStream(InputStream in, File dest) throws IOException {
        OutputStream out = new BufferedOutputStream(new FileOutputStream(dest));
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (IOException ignored) {}
            out.close();
        }
    }

    /** Monta o comando FFmpeg para mixar todas as faixas no vídeo mudo ({@code -c:v copy}). */
    static List<String> buildMuxCommand(String ffmpegBin, File rawVideo, File finalVideo,
            List<MixTrack> tracks, double totalSeconds) {
        List<String> cmd = new ArrayList<String>();
        cmd.add(ffmpegBin);
        cmd.add("-y");
        cmd.add("-i");
        cmd.add(rawVideo.getAbsolutePath());
        for (MixTrack tr : tracks) {
            if (tr.loop) {
                cmd.add("-stream_loop");
                cmd.add("-1");
            }
            cmd.add("-i");
            cmd.add(tr.file.getAbsolutePath());
        }

        StringBuilder fc = new StringBuilder();
        for (int i = 0; i < tracks.size(); i++) {
            MixTrack tr = tracks.get(i);
            fc.append('[').append(i + 1).append(":a]aformat=sample_rates=44100:channel_layouts=stereo");
            if (Math.abs(tr.pitch - 1.0) > 0.005) {
                int rate = Math.max(8000, Math.min(192000, (int) Math.round(44100.0 * tr.pitch)));
                fc.append(",asetrate=").append(rate).append(",aresample=44100");
            }
            if (tr.durationSec > 0) {
                fc.append(String.format(Locale.ROOT, ",atrim=0:%.3f,asetpts=PTS-STARTPTS", tr.durationSec));
            }
            if (tr.fadeInSec > 0.01) {
                fc.append(String.format(Locale.ROOT, ",afade=t=in:st=0:d=%.3f", tr.fadeInSec));
            }
            if (tr.fadeOutSec > 0.01 && tr.durationSec > tr.fadeOutSec + 0.02) {
                fc.append(String.format(Locale.ROOT, ",afade=t=out:st=%.3f:d=%.3f",
                        tr.durationSec - tr.fadeOutSec, tr.fadeOutSec));
            }
            fc.append(String.format(Locale.ROOT, ",volume=%.3f", Math.max(0.0, Math.min(4.0, tr.volume))));
            long delayMs = Math.round(tr.startSec * 1000.0);
            if (delayMs > 0) {
                fc.append(",adelay=").append(delayMs).append('|').append(delayMs);
            }
            fc.append("[a").append(i).append("];");
        }

        if (tracks.size() == 1) {
            fc.append(String.format(Locale.ROOT, "[a0]atrim=0:%.3f,alimiter=limit=0.95[aout]", totalSeconds));
        } else {
            for (int i = 0; i < tracks.size(); i++) fc.append("[a").append(i).append(']');
            fc.append("amix=inputs=").append(tracks.size())
                    .append(":duration=longest:dropout_transition=0:normalize=0,")
                    .append(String.format(Locale.ROOT, "atrim=0:%.3f,alimiter=limit=0.95[aout]", totalSeconds));
        }

        cmd.add("-filter_complex");
        cmd.add(fc.toString());
        cmd.add("-map");
        cmd.add("0:v:0");
        cmd.add("-map");
        cmd.add("[aout]");
        cmd.add("-c:v");
        cmd.add("copy");
        cmd.add("-c:a");
        cmd.add("aac");
        cmd.add("-b:a");
        cmd.add("192k");
        cmd.add("-shortest");
        cmd.add("-movflags");
        cmd.add("+faststart");
        cmd.add(finalVideo.getAbsolutePath());
        return cmd;
    }

    String toJson() {
        finish();
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("scene", sceneName);
        root.put("fps", fps);
        root.put("fromTick", fromTick);
        root.put("toTick", toTick);
        root.put("durationSeconds", round3(totalSeconds()));
        root.put("language", language);
        root.put("sounds", sounds);
        root.put("score", scores);
        root.put("loops", loops);
        if (!unresolved.isEmpty()) root.put("unresolved", unresolved);
        return gson.toJson(root);
    }

    void writeJson(File file) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();
        OutputStream out = new BufferedOutputStream(new FileOutputStream(file));
        try {
            out.write(toJson().getBytes(Scene.UTF8));
        } finally {
            out.close();
        }
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
