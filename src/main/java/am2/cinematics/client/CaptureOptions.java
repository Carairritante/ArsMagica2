package am2.cinematics.client;

import java.util.Locale;

/** Parâmetros de gravação offline e contact sheet do {@code /amdiretor}. */
final class CaptureOptions {
    static final int DEFAULT_FPS = 60;
    static final int DEFAULT_WARMUP = 30;
    static final int DEFAULT_CELLS = 24;

    final String sceneName;
    int fps = DEFAULT_FPS;
    int width = 0, height = 0;
    double scale = 1.0;
    int warmupTicks = DEFAULT_WARMUP;
    int fromTick = 0, toTick = -1;
    boolean cleanPass = false;
    boolean noText = false;
    boolean lossless = false;
    boolean contactSheet = true;
    boolean sheetOnly = false;
    int maxSheetCells = DEFAULT_CELLS;
    boolean muxAudio = true;
    String ffmpegBin = null;
    int groupCount = 0;

    CaptureOptions(String sceneName) {
        this.sceneName = sceneName;
    }

    String ffmpegExecutable() {
        if (ffmpegBin != null && !ffmpegBin.isEmpty()) return ffmpegBin;
        String prop = System.getProperty("am2.ffmpeg");
        return prop != null && !prop.trim().isEmpty() ? prop.trim() : "ffmpeg";
    }

    /** Calcula a largura/altura de renderização (par, múltiplo de 2 para yuv420p). */
    int[] resolveCaptureSize(int windowW, int windowH) {
        int w = width > 0 ? width : (int) Math.round(windowW * scale);
        int h = height > 0 ? height : (int) Math.round(windowH * scale);
        w = Math.max(64, Math.min(7680, even(w)));
        h = Math.max(64, Math.min(4320, even(h)));
        return new int[] { w, h };
    }

    /** Quando há supersampling (--scale > 1 sem --res), o vídeo final sai na resolução base da janela. */
    int[] resolveOutputSize(int windowW, int windowH) {
        if (width > 0 && height > 0) return new int[] { even(width), even(height) };
        if (scale > 1.001) return new int[] { Math.max(64, even(windowW)), Math.max(64, even(windowH)) };
        return resolveCaptureSize(windowW, windowH);
    }

    private static int even(int v) {
        return (v & 1) == 0 ? v : Math.max(2, v - 1);
    }

    /**
     * Interpreta os argumentos após o subcomando ({@code gravar} ou {@code sheet}).
     * {@code args[startIndex]} é o nome da cena; os demais são flags opcionais.
     */
    static CaptureOptions parse(String[] args, int startIndex, boolean sheetOnly) {
        if (args == null || startIndex >= args.length) {
            throw new IllegalArgumentException("Informe o nome da cena.");
        }
        CaptureOptions opt = new CaptureOptions(args[startIndex]);
        opt.sheetOnly = sheetOnly;
        if (sheetOnly) {
            opt.contactSheet = true;
            opt.muxAudio = false;
            opt.warmupTicks = 12;
        }
        for (int i = startIndex + 1; i < args.length; i++) {
            String flag = args[i].toLowerCase(Locale.ROOT);
            if ("--limpo".equals(flag) || "--clean".equals(flag)) {
                opt.cleanPass = true;
            } else if ("--sem-texto".equals(flag) || "--no-text".equals(flag)) {
                opt.noText = true;
            } else if ("--lossless".equals(flag)) {
                opt.lossless = true;
            } else if ("--sheet".equals(flag)) {
                opt.contactSheet = true;
            } else if ("--no-sheet".equals(flag) || "--sem-sheet".equals(flag)) {
                opt.contactSheet = false;
            } else if ("--no-mux".equals(flag) || "--sem-audio".equals(flag)) {
                opt.muxAudio = false;
            } else if ("--fps".equals(flag)) {
                opt.fps = range(parseInt(flag, nextArg(args, ++i, flag)), 10, 240, flag);
            } else if ("--warmup".equals(flag)) {
                opt.warmupTicks = range(parseInt(flag, nextArg(args, ++i, flag)), 0, 200, flag);
            } else if ("--de".equals(flag) || "--from".equals(flag)) {
                opt.fromTick = range(parseInt(flag, nextArg(args, ++i, flag)), 0, 36000, flag);
            } else if ("--ate".equals(flag) || "--to".equals(flag)) {
                opt.toTick = range(parseInt(flag, nextArg(args, ++i, flag)), 1, 36000, flag);
            } else if ("--cells".equals(flag) || "--quadros".equals(flag)) {
                opt.maxSheetCells = range(parseInt(flag, nextArg(args, ++i, flag)), 4, 48, flag);
            } else if ("--grupo".equals(flag) || "--group".equals(flag)) {
                opt.groupCount = range(parseInt(flag, nextArg(args, ++i, flag)), 0, 14, flag);
            } else if ("--scale".equals(flag) || "--escala".equals(flag)) {
                double s = parseDouble(flag, nextArg(args, ++i, flag));
                if (!(s >= 0.5 && s <= 3.0)) throw new IllegalArgumentException(flag + " deve ficar entre 0.5 e 3.0");
                opt.scale = s;
            } else if ("--res".equals(flag)) {
                String val = nextArg(args, ++i, flag).toLowerCase(Locale.ROOT);
                int sep = val.indexOf('x');
                if (sep <= 0 || sep >= val.length() - 1) throw new IllegalArgumentException("--res deve usar LARGURAxALTURA (ex.: 1920x1080)");
                opt.width = range(parseInt(flag, val.substring(0, sep)), 64, 7680, "--res largura");
                opt.height = range(parseInt(flag, val.substring(sep + 1)), 64, 4320, "--res altura");
            } else if ("--ffmpeg".equals(flag)) {
                opt.ffmpegBin = nextArg(args, ++i, flag);
            } else {
                throw new IllegalArgumentException("Opção desconhecida: " + args[i]);
            }
        }
        if (opt.toTick >= 0 && opt.toTick <= opt.fromTick) {
            throw new IllegalArgumentException("--ate deve ser maior que --de");
        }
        return opt;
    }

    private static String nextArg(String[] args, int index, String flag) {
        if (index >= args.length) throw new IllegalArgumentException("Falta valor para " + flag);
        return args[index];
    }

    private static int parseInt(String flag, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Número inválido em " + flag + ": " + raw);
        }
    }

    private static double parseDouble(String flag, String raw) {
        try {
            return Double.parseDouble(raw.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Número inválido em " + flag + ": " + raw);
        }
    }

    private static int range(int v, int min, int max, String flag) {
        if (v < min || v > max) throw new IllegalArgumentException(flag + " deve ficar entre " + min + " e " + max);
        return v;
    }
}
