package am2.cinematics.scene;

/** Perfil da barreira e deslocamento do planeta, em blocos. Sem relógio ou estado acumulado. */
public final class PlanetWard {
    public static final double RIM = 62, GOLD_GAP = 2.6;
    /** Onde quem segura a tela fica, para a frente ou para trás do meio da arena. */
    public static final double HOLDER = -28;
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

    // As câmeras da sustentação: o planeta é o assunto, e nenhuma delas para.

    /** Do rosto de quem segura para o mundo inteiro em cima: sai de perto das costas, desce e abre para o alto. */
    public static void crane(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at(held / 54, null), turn = Math.toRadians(-62 - 74 * u), far = 3.6 + 2.9 * u;
        camera.pos[0] = far * Math.cos(turn);
        camera.pos[1] = .55 + .15 * u;
        camera.pos[2] = -28 + far * Math.sin(turn);
        camera.look[0] = 0;
        camera.look[1] = 1.1 + 2.3 * u;
        camera.look[2] = -28;
        camera.fov = 58 + 30 * u;
        camera.roll = 0;
    }

    /** Voo rente à tela, entre ela e as nuvens da crosta, com o planeta tomando o quadro. */
    public static void skim(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at((held - 54) / 32, null), turn = Math.toRadians(205 - 62 * u), far = 240 - 28 * u;
        camera.pos[0] = far * Math.cos(turn);
        camera.pos[1] = 68 - 3 * u;
        camera.pos[2] = -80 + far * Math.sin(turn);
        camera.look[0] = 0;
        camera.look[1] = 72 - 8 * u;
        camera.look[2] = -80;
        camera.fov = 88 - 6 * u;
        camera.roll = 5 - 10 * u;
    }

    /** Do chão, de frente: a tela se partindo em cima de quem a segura, antes de fechar no rosto. */
    public static void breaking(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at(held / 18, null);
        camera.pos[0] = 2.6 - .5 * u;
        camera.pos[1] = .32;
        camera.pos[2] = -23.4 - .7 * u;
        camera.look[0] = -.2;
        camera.look[1] = 2.4 - .7 * u;
        camera.look[2] = HOLDER;
        camera.fov = 86 - 6 * u;
        camera.roll = 4;
    }

    /** Ele se levanta: a câmera recua e sobe com a luz que firma o que sobrou da tela. */
    public static void rally(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at(held / 34, null), rest = held / 78;
        camera.pos[0] = -1.7 - 2.6 * u - .6 * rest;
        camera.pos[1] = .42 + .3 * u;
        camera.pos[2] = -25.3 + 3.4 * u;
        camera.look[0] = 0;
        camera.look[1] = 1.4 + 1.8 * u + .5 * rest;
        camera.look[2] = HOLDER;
        camera.fov = 66 + 20 * u;
        camera.roll = -3 + 3 * u;
    }

    /** Todos juntos: de frente para o grupo, sobe do rosto deles até a tela inteira segurando o mundo. */
    public static void together(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at(held / 80, null);
        camera.pos[0] = -4.2 + 6.2 * u;
        camera.pos[1] = .55 + 1.1 * u;
        camera.pos[2] = -15.5 + 4 * u;
        camera.look[0] = .4 * (1 - u);
        camera.look[1] = 2.6 + 3 * u;
        camera.look[2] = -27;
        camera.fov = 74 + 12 * u;
        camera.roll = -2 + 3 * u;
    }

    /** Volta lenta em torno do mago, quase no chão, com o mundo inteiro acima dele. Dura o quanto a disputa durar. */
    public static void orbit(Scene.Sample camera, double held) {
        double turn = Math.toRadians(-150 + 1.15 * (held - 120)), far = 6.5;
        camera.pos[0] = far * Math.cos(turn);
        camera.pos[1] = .5;
        camera.pos[2] = -28 + far * Math.sin(turn);
        camera.look[0] = 0;
        camera.look[1] = 3.4;
        camera.look[2] = -28;
        camera.fov = 88;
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
