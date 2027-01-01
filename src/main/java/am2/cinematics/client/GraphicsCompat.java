package am2.cinematics.client;

import am2.AMCore;
import am2.cinematics.AMCinematics;
import cpw.mods.fml.common.Loader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;

/**
 * Detecção leve em tempo de execução (sem dependências obrigatórias) da pilha gráfica
 * moderna na 1.7.10 — Angelica (Sodium + Iris), OptiFine/ShadersMod e Distant Horizons —
 * mais utilitários de higiene de estado OpenGL compatíveis com o {@code GLStateManager}.
 */
public final class GraphicsCompat {
    /** Política de pós-processamento de tela ({@link ScreenPass}). */
    public enum PostPolicy {
        /** Pipeline completo: FBOs auxiliares, DoF/motion blur, bloom, raios, grade e impactos. */
        FULL,
        /** Shaderpack ativo: preserva a iluminação/tonemapping do pack; mantém apenas golpes (IMPACT) e vinheta leve. */
        IMPACT_ONLY,
        /** Pós-processamento desativado. */
        OFF
    }

    private static final String POST_PROP = "am2.cinematics.post";

    private static boolean probed;
    private static boolean angelicaLoaded;
    private static boolean distantHorizonsLoaded;
    private static Object irisApiInstance;
    private static Method irisPackInUse;
    private static Method irisShadowPass;
    private static Method legacyIrisPackInUse;
    private static Field optifineShaderLoaded;
    private static Field optifineShadowPass;

    private GraphicsCompat() {}

    public static boolean isAngelicaLoaded() {
        probe();
        return angelicaLoaded;
    }

    public static boolean isDistantHorizonsLoaded() {
        probe();
        return distantHorizonsLoaded;
    }

    /** Verdadeiro quando algum shaderpack Iris/Angelica/OptiFine está ativo neste momento. */
    public static boolean isShaderPackActive() {
        probe();
        try {
            if (irisApiInstance != null && irisPackInUse != null) {
                Object res = irisPackInUse.invoke(irisApiInstance);
                if (res instanceof Boolean) return ((Boolean) res).booleanValue();
            }
            if (legacyIrisPackInUse != null) {
                Object opt = legacyIrisPackInUse.invoke(null);
                if (opt != null) {
                    Method isPresent = opt.getClass().getMethod("isPresent");
                    Object present = isPresent.invoke(opt);
                    if (present instanceof Boolean) return ((Boolean) present).booleanValue();
                }
            }
            if (optifineShaderLoaded != null) {
                return optifineShaderLoaded.getBoolean(null);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** Verdadeiro durante o passe de mapa de sombras do Iris/ShadersMod. */
    public static boolean isShadowPass() {
        probe();
        try {
            if (irisApiInstance != null && irisShadowPass != null) {
                Object res = irisShadowPass.invoke(irisApiInstance);
                if (res instanceof Boolean) return ((Boolean) res).booleanValue();
            }
            if (optifineShadowPass != null) {
                return optifineShadowPass.getBoolean(null);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Quando um shaderpack está ativo no passe de mundo (GBuffer), efeitos translúcidos com
     * shader próprio que escrevem apenas em {@code gl_FragColor} podem perder dados de GBuffer;
     * preferir o caminho de malha/Tessellator compatível com o shader do pack.
     */
    public static boolean preferShaderPackSafeWorldPath() {
        return isShaderPackActive();
    }

    public static PostPolicy postPolicy() {
        boolean noGfx = AMCore.config != null && AMCore.config.NoGFX();
        boolean lowGfx = AMCore.config != null && AMCore.config.LowGFX();
        return decidePostPolicy(System.getProperty(POST_PROP), isShaderPackActive(), lowGfx, noGfx);
    }

    /** Decisão pura de política de pós-processamento, testável sem contexto OpenGL. */
    static PostPolicy decidePostPolicy(String overrideMode, boolean shaderPackActive, boolean lowGfx, boolean noGfx) {
        if (noGfx) return PostPolicy.OFF;
        if (overrideMode != null) {
            String m = overrideMode.trim().toLowerCase(Locale.ROOT);
            if ("off".equals(m) || "none".equals(m)) return PostPolicy.OFF;
            if ("full".equals(m) || "force".equals(m)) return PostPolicy.FULL;
            if ("safe".equals(m) || "impact".equals(m)) return PostPolicy.IMPACT_ONLY;
        }
        if (shaderPackActive) return PostPolicy.IMPACT_ONLY;
        return PostPolicy.FULL;
    }

    /** Retorna o ID do framebuffer atualmente vinculado (0 = default), sem assumir FBO vanilla. */
    public static int currentFramebuffer() {
        if (!OpenGlHelper.isFramebufferEnabled()) return 0;
        return GL11.glGetInteger(EXTFramebufferObject.GL_FRAMEBUFFER_BINDING_EXT);
    }

    /** Vincula um FBO passando pelo {@link OpenGlHelper} para manter o cache da Angelica sincronizado. */
    public static void bindFramebuffer(int fbo) {
        if (OpenGlHelper.isFramebufferEnabled()) {
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, fbo);
        }
    }

    /** Troca a unidade de textura ativa via {@link OpenGlHelper}. */
    public static void activeTexture(int glTextureUnit) {
        OpenGlHelper.setActiveTexture(glTextureUnit);
    }

    /** Restaura o blend alpha padrão via {@link OpenGlHelper}. */
    public static void normalBlend() {
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    private static void probe() {
        if (probed) return;
        probed = true;
        angelicaLoaded = isModPresent("angelica") || classExists("com.gtnewhorizons.angelica.AngelicaMod")
                || classExists("com.gtnewhorizons.angelica.glsm.GLStateManager");
        distantHorizonsLoaded = isModPresent("distanthorizons") || isModPresent("distant_horizons")
                || classExists("com.seibel.distanthorizons.core.api.internal.ClientApi");

        probeIrisApi("net.irisshaders.iris.api.v0.IrisApi");
        if (irisApiInstance == null) probeIrisApi("net.coderbot.iris.api.v0.IrisApi");
        if (irisApiInstance == null) {
            try {
                Class<?> iris = Class.forName("net.coderbot.iris.Iris");
                legacyIrisPackInUse = iris.getMethod("getCurrentPack");
            } catch (Throwable ignored) {
            }
        }
        probeOptifine("shadersmod.client.Shaders");
        if (optifineShaderLoaded == null) probeOptifine("net.optifine.shaders.Shaders");

        if (angelicaLoaded || distantHorizonsLoaded || irisApiInstance != null || optifineShaderLoaded != null) {
            AMCinematics.log.info("Pilha gráfica detectada: angelica=" + angelicaLoaded
                    + ", irisApi=" + (irisApiInstance != null || legacyIrisPackInUse != null)
                    + ", optifineShaders=" + (optifineShaderLoaded != null)
                    + ", distantHorizons=" + distantHorizonsLoaded);
        }
    }

    private static void probeIrisApi(String className) {
        try {
            Class<?> api = Class.forName(className);
            Object inst = api.getMethod("getInstance").invoke(null);
            Method inUse = api.getMethod("isShaderPackInUse");
            Method shadow = null;
            try { shadow = api.getMethod("isRenderingShadowPass"); } catch (Throwable ignored) {}
            irisApiInstance = inst;
            irisPackInUse = inUse;
            irisShadowPass = shadow;
        } catch (Throwable ignored) {
        }
    }

    private static void probeOptifine(String className) {
        try {
            Class<?> shaders = Class.forName(className);
            Field loaded = shaders.getField("shaderPackLoaded");
            Field shadow = null;
            try { shadow = shaders.getField("isShadowPass"); } catch (Throwable ignored) {}
            optifineShaderLoaded = loaded;
            optifineShadowPass = shadow;
        } catch (Throwable ignored) {
        }
    }

    private static boolean isModPresent(String modId) {
        try {
            return Loader.isModLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, GraphicsCompat.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
