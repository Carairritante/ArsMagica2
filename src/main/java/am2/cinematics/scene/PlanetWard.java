package am2.cinematics.scene;

/** Perfil da barreira e deslocamento do planeta, em blocos. Sem relógio ou estado acumulado. */
public final class PlanetWard {
    public static final double RIM = 62, GOLD_GAP = 2.6;
    // Inclui relevo e árvores no hemisfério inferior do mundo de blocos.
    private static final double TERRAIN = 13;
    private static final double REST_CLEARANCE = 5, SOLO_TICKS = 160;
    private final Scene.ActorKey reference = new Scene.ActorKey();
    private final double[] anchor = new double[3];
    private double depth, shift;

    public void sample(Scene.Actor planet, Scene.ActorKey current, int sustain, double time, double anim,
            double push, double danger, float yaw) {
        sample(planet, current, sustain, time, anim, push, danger, yaw, 0);
    }

    public void sample(Scene.Actor planet, Scene.ActorKey current, int sustain, double time, double anim,
            double push, double danger, float yaw, double wave) {
        depth = shift = 0;
        anchor[0] = anchor[2] = 0;
        if (planet == null || !planet.sample(Math.max(0, sustain), reference)) return;
        // Fixar a borda na vertical do impacto. O disco não segue o planeta arremessado.
        Scene.rotate(reference.pos, yaw, anchor);
        if (sustain >= 0 && time >= sustain) {
            double held = Math.max(0, anim - time);
            double load = Scene.Ease.IN_OUT.at(Math.max(Math.max(push, danger), held / SOLO_TICKS), null);
            // Roteiros antigos já chegavam ao limite de compressão no início da disputa.
            double travel = Math.max(0, reference.pos[1] - reference.scale - TERRAIN - REST_CLEARANCE);
            double shake = .3 * (1 + danger) * Math.sin(anim * 1.9) * Scene.Ease.IN_OUT.at(held / 8, null);
            // Descarregar junto com a subida do planeta, sem depender da duração do roteiro.
            double rise = current.pos[1] - current.scale - (reference.pos[1] - reference.scale);
            double release = Scene.Ease.IN_OUT.at(rise / RIM, null);
            shift = (6 * Scene.Ease.IN_OUT.at(push, null) - 3.5 * danger - travel * load + shake
                    - 3.8 * wave * (1 - danger)) * (1 - release);
        }
        depth = Math.max(0, RIM - (current.pos[1] + shift - current.scale - TERRAIN));
    }

    /** Um único plano de perfil na sustentação solo, sem interromper a leitura do botão. */
    public static void profile(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at((held - 54) / 38, null);
        camera.pos[0] = -365 + 19 * u;
        // Acima do mar de nuvens da arena, que taparia a tela e o planeta.
        camera.pos[1] = 34 + 14 * u;
        camera.pos[2] = -115 + 46 * u;
        camera.look[0] = 0;
        camera.look[1] = 92 - 9 * u;
        camera.look[2] = -80;
        camera.fov = 65 - 4 * u;
        camera.roll = 0;
    }

    /** Contra-plongée sob a folha. A mão já cedeu no plano anterior. */
    public static void underside(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at((held - 106) / 26, null);
        camera.pos[0] = -184 + 18 * u;
        camera.pos[1] = 6 + 10 * u;
        camera.pos[2] = -84 + 12 * u;
        camera.look[0] = 0;
        camera.look[1] = 74;
        camera.look[2] = -62;
        camera.fov = 84 - 4 * u;
        camera.roll = 0;
    }

    public double x() { return anchor[0]; }
    public double z() { return anchor[2]; }
    public double depth() { return depth; }
    public double shift() { return shift; }

    /** Mesmo paraboloide do shader, com centro tangente ao planeta e borda imóvel. */
    public double height(double radius, double x, double z) {
        double dx = x - anchor[0], dz = z - anchor[2];
        double u = (dx * dx + dz * dz) / (radius * radius);
        return RIM - depth * Math.max(0, 1 - u);
    }
}
