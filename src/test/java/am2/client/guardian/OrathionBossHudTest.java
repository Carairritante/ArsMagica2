package am2.client.guardian;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class OrathionBossHudTest {
    @Test
    public void phasePalettesAreDistinctAndBrightenWhenSpent() {
        OrathionBossHud.BarPalette p1 = OrathionBossHud.barPalette(1, false, 0D, false, 0D);
        OrathionBossHud.BarPalette p2 = OrathionBossHud.barPalette(2, false, 0D, false, 0D);
        OrathionBossHud.BarPalette p3 = OrathionBossHud.barPalette(3, false, 0D, false, 0D);

        assertNotEquals(p1.titleColor, p2.titleColor);
        assertNotEquals(p2.titleColor, p3.titleColor);
        assertTrue("Phase 1 should lean violet on the left", p1.leftB > p1.leftG);
        assertTrue("Phase 2 should lean warm gold on the left", p2.leftR > p2.leftB);
        assertTrue("Phase 3 should lean cyan on the left", p3.leftB > p3.leftR);

        OrathionBossHud.BarPalette spent = OrathionBossHud.barPalette(1, true, 1D, false, 0D);
        assertTrue("Spent bar should brighten toward gold", spent.leftR > p1.leftR && spent.leftG > p1.leftG);
    }

    @Test
    public void relativeBearingMatchesMinecraftCardinalYaw() {
        // Yaw 0 = olhando para +Z (Sul): +Z à frente, -X à direita, +X à esquerda, -Z atrás.
        assertEquals(0D, OrathionBossHud.relativeBearing(0, 0, 0F, 0, 20), 1e-6);
        assertEquals(Math.PI / 2D, OrathionBossHud.relativeBearing(0, 0, 0F, -20, 0), 1e-6);
        assertEquals(-Math.PI / 2D, OrathionBossHud.relativeBearing(0, 0, 0F, 20, 0), 1e-6);
        assertEquals(Math.PI, Math.abs(OrathionBossHud.relativeBearing(0, 0, 0F, 0, -20)), 1e-6);

        // Yaw 90 = olhando para -X (Oeste): -Z fica à direita, +Z fica à esquerda.
        assertEquals(0D, OrathionBossHud.relativeBearing(0, 0, 90F, -20, 0), 1e-6);
        assertEquals(Math.PI / 2D, OrathionBossHud.relativeBearing(0, 0, 90F, 0, -20), 1e-6);
        assertEquals(-Math.PI / 2D, OrathionBossHud.relativeBearing(0, 0, 90F, 0, 20), 1e-6);

        // Yaw 180 = olhando para -Z (Norte): +X fica à direita.
        assertEquals(Math.PI / 2D, OrathionBossHud.relativeBearing(0, 0, 180F, 20, 0), 1e-6);
    }

    @Test
    public void radarFiltersFrontConeOrdersByPriorityAndCapsCount() {
        List<OrathionBossHud.Target> targets = Arrays.asList(
                new OrathionBossHud.Target(0, 25, OrathionBossHud.MarkerRole.STRIKE),     // bem à frente -> ignorado
                new OrathionBossHud.Target(15, 0, OrathionBossHud.MarkerRole.LAW_RUNE),   // esquerda
                new OrathionBossHud.Target(-20, 0, OrathionBossHud.MarkerRole.STRIKE),    // direita
                new OrathionBossHud.Target(0, -18, OrathionBossHud.MarkerRole.CRITICAL),  // atrás
                new OrathionBossHud.Target(-12, -12, OrathionBossHud.MarkerRole.COUNTER), // atrás-direita (prioridade máxima)
                new OrathionBossHud.Target(30, -10, OrathionBossHud.MarkerRole.STRIKE),   // excedente -> cortado pelo teto de 4
                new OrathionBossHud.Target(200, 0, OrathionBossHud.MarkerRole.CRITICAL)   // fora de alcance
        );

        List<OrathionBossHud.Indicator> list = OrathionBossHud.computeIndicators(0, 0, 0F, 480, 270, targets);
        assertEquals(OrathionBossHud.MAX_INDICATORS, list.size());
        assertEquals(OrathionBossHud.MarkerRole.COUNTER, list.get(0).role);
        assertEquals(OrathionBossHud.MarkerRole.CRITICAL, list.get(1).role);
        assertEquals(OrathionBossHud.MarkerRole.STRIKE, list.get(2).role);
        assertEquals(OrathionBossHud.MarkerRole.STRIKE, list.get(3).role);
        assertTrue("Closer strike should precede farther strike", list.get(2).distance < list.get(3).distance);

        for (OrathionBossHud.Indicator ind : list) {
            assertTrue(ind.screenX > 10 && ind.screenX < 470);
            assertTrue(ind.screenY > 10 && ind.screenY < 260);
        }
    }

    @Test
    public void lowManaAlertAndCounterUrgencyBehaveAtBoundaries() {
        assertEquals(0D, OrathionBossHud.lowManaAlertStrength(false, 5F, 100F), 1e-6);
        assertEquals(0D, OrathionBossHud.lowManaAlertStrength(true, 25F, 100F), 1e-6);
        assertEquals(0.5D, OrathionBossHud.lowManaAlertStrength(true, 12.5F, 100F), 1e-6);
        assertEquals(1.0D, OrathionBossHud.lowManaAlertStrength(true, 0F, 100F), 1e-6);

        assertFalse(OrathionBossHud.isCounterUrgent(0));
        assertTrue(OrathionBossHud.isCounterUrgent(24));
        assertFalse(OrathionBossHud.isCounterUrgent(25));
    }
}
