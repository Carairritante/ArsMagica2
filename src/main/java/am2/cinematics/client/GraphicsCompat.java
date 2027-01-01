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
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;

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

    /** Captura a função de blend ativa (RGB + Alpha quando OpenGL 1.4 está disponível) para restauração exata. */
    public static int[] saveBlend() {
        if (GLContext.getCapabilities().OpenGL14) {
            return new int[] {
                    GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),
                    GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
                    GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),
                    GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA)
            };
        }
        int src = GL11.glGetInteger(GL11.GL_BLEND_SRC);
        int dst = GL11.glGetInteger(GL11.GL_BLEND_DST);
        return new int[] { src, dst, src, dst };
    }

    /** Restaura a função de blend capturada por {@link #saveBlend()} sincronizando o GLStateManager. */
    public static void restoreBlend(int[] saved) {
        if (saved == null || saved.length < 4) {
            normalBlend();
            return;
        }
        OpenGlHelper.glBlendFunc(saved[0], saved[1], saved[2], saved[3]);
    }

    /**
     * Transforma uma equação de plano {@code (a, b, c, d)} por {@code (M^-1)^T} (matriz 4x4 column-major
     * {@code mv}) para eye space, equivalente ao {@code glClipPlane} legado sem precisar de {@code gl_ClipVertex}.
     */
    public static void transformPlaneToEye(float[] mv, double a, double b, double c, double d, float[] out) {
        double m00 = mv[0], m01 = mv[4], m02 = mv[8],  m03 = mv[12];
        double m10 = mv[1], m11 = mv[5], m12 = mv[9],  m13 = mv[13];
        double m20 = mv[2], m21 = mv[6], m22 = mv[10], m23 = mv[14];
        double c00 =  (m11 * m22 - m12 * m21);
        double c01 = -(m10 * m22 - m12 * m20);
        double c02 =  (m10 * m21 - m11 * m20);
        double c10 = -(m01 * m22 - m02 * m21);
        double c11 =  (m00 * m22 - m02 * m20);
        double c12 = -(m00 * m21 - m01 * m20);
        double c20 =  (m01 * m12 - m02 * m11);
        double c21 = -(m00 * m12 - m02 * m10);
        double c22 =  (m00 * m11 - m01 * m10);
        double det = m00 * c00 + m01 * c01 + m02 * c02;
        if (Math.abs(det) < 1e-12) {
            out[0] = (float) a; out[1] = (float) b; out[2] = (float) c; out[3] = (float) d;
            return;
        }
        double invDet = 1.0 / det;
        double nx = (c00 * a + c01 * b + c02 * c) * invDet;
        double ny = (c10 * a + c11 * b + c12 * c) * invDet;
        double nz = (c20 * a + c21 * b + c22 * c) * invDet;
        double nd = d - (nx * m03 + ny * m13 + nz * m23);
        out[0] = (float) nx;
        out[1] = (float) ny;
        out[2] = (float) nz;
        out[3] = (float) nd;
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
