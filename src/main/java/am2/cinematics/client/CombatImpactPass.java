package am2.cinematics.client;

import am2.AMCore;
import net.minecraft.client.Minecraft;

/**
 * Ponte pública para acionar e desenhar micro-impactos de tela durante o combate
 * (golpes pesados de Guardiões/Orathion, quebra de Lei, janela de contra-ataque,
 * transição de fase e quebra de Mana Shield), reutilizando o shader {@code cinematic_look}
 * com custo zero quando ocioso e respeito total às políticas do Angelica/Iris.
 */
public final class CombatImpactPass {
    private static final CombatImpactState STATE = new CombatImpactState();
    private static final CombatImpactState.Sample SAMPLE = new CombatImpactState.Sample();

    private CombatImpactPass() {}

    public static void clear() {
        STATE.clear();
    }

    public static void trigger(double nowSeconds, CombatImpactState.Kind kind, float strength,
            double screenU, double screenV, float[] tint) {
        if (AMCore.config == null || !AMCore.config.guardianScreenEffects() || AMCore.config.NoGFX()) return;
        STATE.trigger(nowSeconds, kind, strength, screenU, screenV, tint);
    }

    public static void updateFocus(double screenU, double screenV) {
        STATE.updateFocus(screenU, screenV);
    }

    public static boolean isActive(double nowSeconds) {
        return STATE.isActive(nowSeconds);
    }

    /**
     * Desenha o passe de micro-impacto sobre o mundo já renderizado e antes do HUD.
     * Cede automaticamente quando uma cinemática ou blend-out está controlando a tela.
     */
    public static void draw(Minecraft mc, double nowSeconds) {
        if (mc == null || ClientDirector.isScreenControlled()) return;
        if (AMCore.config == null || !AMCore.config.guardianScreenEffects() || AMCore.config.NoGFX() || AMCore.config.LowGFX()) return;
        if (!STATE.sample(nowSeconds, SAMPLE)) return;
        ScreenPass.drawCombatImpact(mc, SAMPLE);
    }
}
