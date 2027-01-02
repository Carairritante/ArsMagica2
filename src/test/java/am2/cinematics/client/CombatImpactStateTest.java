package am2.cinematics.client;

import org.junit.Test;

import static org.junit.Assert.*;

public class CombatImpactStateTest {
    @Test
    public void blowExpandsSmoothlyAndExpiresCleanly() {
        CombatImpactState state = new CombatImpactState();
        CombatImpactState.Sample s = new CombatImpactState.Sample();

        assertTrue(state.trigger(10.0, CombatImpactState.Kind.BLOW, 1.0F, 0.35, 0.60, new float[]{1F, 0.8F, 0.3F}));
        assertTrue(state.isActive(10.05));

        assertTrue(state.sample(10.02, s));
        assertTrue(s.active);
        float rEarly = s.radius;
        float wEarly = s.warp;
        float cEarly = s.chroma;
        assertEquals(0.35F, s.u, 1e-5F);
        assertEquals(0.60F, s.v, 1e-5F);

        assertTrue(state.sample(10.14, s));
        assertTrue("Shockwave radius should expand over time", s.radius > rEarly);
        assertTrue("Warp should decay after initial peak", s.warp < wEarly);
        assertTrue("Chromatic split should decay rapidly", s.chroma < cEarly);

        assertFalse("Pulse should expire after duration", state.sample(10.30, s));
        assertFalse(s.active);
        assertFalse(state.isActive(10.30));
    }

    @Test
    public void respectsCooldownAndAllowsPriorityOrStrongUpgrade() {
        CombatImpactState state = new CombatImpactState();
        CombatImpactState.Sample s = new CombatImpactState.Sample();

        assertTrue(state.trigger(5.0, CombatImpactState.Kind.BLOW, 0.8F, 0.5, 0.5, null));
        // Spam fraco logo em seguida não deve resetar o pulso ativo.
        assertFalse(state.trigger(5.05, CombatImpactState.Kind.BLOW, 0.5F, 0.2, 0.2, null));
        assertTrue(state.sample(5.05, s));
        assertEquals(0.5F, s.u, 1e-5F);

        // Evento de prioridade mais alta (quebra de Lei) substitui imediatamente.
        assertTrue(state.trigger(5.06, CombatImpactState.Kind.LAW_BREAK, 1.0F, 0.7, 0.4, new float[]{0.6F, 0.3F, 1F}));
        assertTrue(state.sample(5.07, s));
        assertEquals(0.7F, s.u, 1e-5F);
        assertEquals(0.6F, s.r, 1e-5F);

        // Transição de fase tem prioridade máxima e substitui quebra de Lei.
        assertTrue(state.trigger(5.10, CombatImpactState.Kind.PHASE, 0.9F, 0.5, 0.5, new float[]{0.4F, 0.85F, 1F}));
        assertTrue(state.isActive(5.50));
    }

    @Test
    public void updatesFocusClampedAndClearResetsState() {
        CombatImpactState state = new CombatImpactState();
        CombatImpactState.Sample s = new CombatImpactState.Sample();

        assertTrue(state.trigger(1.0, CombatImpactState.Kind.SHIELD_BREAK, 0.95F, 0.5, 0.5, new float[]{0.38F, 0.88F, 1F}));
        state.updateFocus(1.5, -0.4);
        assertTrue(state.sample(1.03, s));
        assertEquals(1.0F, s.u, 1e-5F);
        assertEquals(0.0F, s.v, 1e-5F);
        assertTrue("Shield break should produce noticeable chromatic split", s.chroma > 0.008F);

        state.clear();
        assertFalse(state.isActive(1.05));
        assertFalse(state.sample(1.05, s));
    }
}
