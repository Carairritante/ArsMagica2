package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Scene;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import org.lwjgl.opengl.GL11;

/**
 * As magias dos amigos contra o planeta. Cada uma cresce com o relógio da cena do amigo e fica de
 * pé até a tela se apagar. Lugares são locais à cena (direita, cima, frente); só visual.
 */
final class FriendSpells {
    private static final double TWO_PI = Math.PI * 2;
    /** Tick da cena do amigo em que cada magia sai, combinado com as poses. */
    private static final int WATER_AT = 16, EARTH_AT = 26, ROOTS_AT = 24, WIND_AT = 30, BOLT_AT = 34, GOLD_AT = 30, BRACE_AT = 30;
    private static final int SIDES = 8;
    // Ampliar o volume longe das mãos sem multiplicar os segmentos nem atravessar a cúpula.
    private static final double CANOPY = 34, STONE_WIDTH = 1.55, ROOT_WIDTH = 1.5;

    private static double volume(double height) {
        return 1 + .72 * ramp(height, .08, .78);
    }

    private final WorldScreen screen;
    private double wide, ox, oy, oz, anim, fade;
    private float yaw;

    FriendSpells(WorldScreen screen) {
        this.screen = screen;
    }

    /** @param fade quanto da tela ainda existe: as magias somem com ela */
    void place(double wide, double ox, double oy, double oz, float yaw, double anim, double fade) {
        this.wide = wide;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.yaw = yaw;
        this.anim = anim;
        this.fade = fade;
    }

    static double ramp(double value, double from, double to) {
        double u = Math.max(0, Math.min(1, (value - from) / (to - from)));
        return u * u * (3 - 2 * u);
    }

    /** Quanto a lava do planeta já esfriou, de 0 a 1. */
    static double cooled(Effort.View effort) {
        double most = 0;
        for (Friends.Friend f : effort.friends) if (f.role.cools()) most = Math.max(most, ramp(f.at(effort.partial), WATER_AT + 26, WATER_AT + 60));
        return most;
    }

    /** Quanto da segunda tela, a do veterano, já se abriu. */
    static double golden(Effort.View effort) {
        for (Friends.Friend f : effort.friends) if (f.role == FriendRole.VETERAN) return ramp(f.at(effort.partial), GOLD_AT, GOLD_AT + 32);
        return 0;
    }

    /** Quem destrói os pedaços em brasa, ou nulo; já com a magia no ar. */
    static Friends.Friend clearing(Effort.View effort) {
        for (Friends.Friend f : effort.friends) {
            if (f.role.clears() && f.at(effort.partial) > (f.role == FriendRole.AIR ? WIND_AT : BOLT_AT)) return f;
        }
        return null;
    }

    // ---------------------------------------------------------------- lugares

    private double[] at(double x, double y, double z) {
        double[] out = new double[3];
        Scene.rotate(new double[] { x, y, z }, yaw, out);
        out[0] += ox;
        out[1] += oy;
        out[2] += oz;
        return out;
    }

    /** Altura da tela sobre um ponto da arena. */
    private double top(double x, double z) {
        double[] out = new double[3];
        Scene.rotate(new double[] { x, 0, z }, yaw, out);
        return Math.min(70, screen.height(wide, out[0], out[2]));
    }

    /** A palma de um amigo, nas coordenadas da câmera. */
    double[] palm(Friends.Friend friend, Pose.Key pose, boolean right) {
        double[] hand = new double[3];
        Pose.hand(pose, right, hand);
        return at(friend.mark[0] + hand[0], hand[1], friend.mark[1] + hand[2]);
    }

    // ---------------------------------------------------------------- entre os blocos

    /** @param pose a pose do amigo agora */
    void draw(Minecraft mc, Friends.Friend friend, Pose.Key pose, float partial, double[] stand) {
        double age = friend.at(partial);
        if (age < 0 || fade <= 0.02) return;
        double[] right = palm(friend, pose, true), left = palm(friend, pose, false);
        double x = friend.mark[0], z = friend.mark[1], whole = fade;
        // Quem já teve a vez continua segurando, com menos brilho: somadas, as luzes de todos estouravam a imagem.
        if (friend.role == FriendRole.MANA || friend.role == FriendRole.VETERAN || friend.role.clears()) {
            fade *= (friend.role == FriendRole.LIGHTNING ? .72 : 1) * (1 - .6 * ramp(age, FriendRole.ACT_TICKS - 10, FriendRole.ACT_TICKS + 8));
        }
        switch (friend.role) {
        case WATER: water(mc, x, z, age - WATER_AT, right, left); break;
        case ICE: ice(mc, x, z, age - WATER_AT, right, left); break;
        case EARTH:
            pillars(mc, x, z, age - EARTH_AT);
            if (friend.giving && stand != null) earthPulse(x, z, age, stand);
            break;
        case NATURE: roots(mc, x, z, age - ROOTS_AT, right); break;
        case AIR: wind(x, z, age - WIND_AT + 14, right, left); break;
        case LIGHTNING: storm(x, z, age, right, left); break;
        case VETERAN: gold(x, z, age - GOLD_AT, right); break;
        default: brace(x, z, age - BRACE_AT, right); break;
        }
        fade = whole;
    }

    private static int light(double alpha) {
        return (int) Math.max(0, Math.min(255, alpha));
    }

    /** Curva da coluna de água ou gelo: sai do chão em volta dele, junta-se acima da cabeça e alarga ao chegar na tela. */
    private double[] stream(double x, double z, double s, double high, double turn, double spin) {
        double side = x < 0 ? -1 : 1, lean = s * s;
        double ring = s < 0.22 ? 2.6 - 6 * s : 1.28 + 6.4 * Math.pow(s, 3);
        double a = turn + s * spin;
        return new double[] { x + side * 3 * lean + Math.cos(a) * ring, -0.3 + high * s, z + 7 * lean + Math.sin(a) * ring };
    }

    private void water(Minecraft mc, double x, double z, double t, double[] right, double[] left) {
        if (t <= 0) return;
        double side = x < 0 ? -1 : 1, high = top(x + side * 3, z + 7) + 0.6;
        // Sobe devagar até a altura das mãos, com elas, e então dispara.
        double grown = 0.17 * ramp(t, 0, 24) + 0.83 * ramp(t, 24, 44), spread = ramp(t, 42, 70);
        textured(mc);
        float[] icon = BlockPlanet.icon(Blocks.flowing_water, 2, 0);
        List<double[][]> foam = new ArrayList<double[][]>();
        for (int arm = 0; arm < 3; arm++) {
            int n = 34;
            double[][] line = new double[n + 1][];
            double[] thick = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                double s = grown * i / n;
                double[] p = stream(x, z, s, high, arm * TWO_PI / 3 - anim * 0.16, 5.5);
                line[i] = at(p[0], p[1], p[2]);
                thick[i] = volume(s) * (0.42 + 0.5 * s + 0.09 * Math.sin(i * 1.3 - anim * 0.8)) * Math.min(1, (n - i) / 3.0 + (spread > 0 ? 1 : 0.15));
            }
            tube(line, thick, icon, 0xFFFFFF, 0.42 * fade, anim * 0.11, 1.4);
            // Por cima, a mesma água correndo mais depressa e somando luz: fica clara e viva.
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            tube(line, thick, icon, 0xB8F0FF, 0.95 * fade, anim * 0.19, 1.1);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            for (int f = 0; f < 3; f++) {
                double[][] edge = new double[n + 1][];
                for (int i = 0; i <= n; i++) {
                    double a = i * 0.42 + f * TWO_PI / 3 - anim * 0.3;
                    edge[i] = new double[] { line[i][0] + Math.cos(a) * thick[i], line[i][1] + 0.2 * Math.sin(a * 2), line[i][2] + Math.sin(a) * thick[i] };
                }
                foam.add(edge);
            }
        }
        // Na tela ela se abre em círculos, e a lava do outro lado vira vapor.
        if (spread > 0) {
            Tessellator tess = Tessellator.instance;
            tess.startDrawingQuads();
            sheet(tess, icon, x + side * 3, z + 7, CANOPY * spread, 0.62 * fade);
            tess.draw();
        }
        steam(x + side * 3, z + 7, (CANOPY + 2) * spread, spread, 0xDFEFFF);
        OrathionStage.additive();
        for (int f = 0; f < foam.size(); f++) OrathionStage.ribbon(foam.get(f), 0.19, 0xD8F8FF, 190 * fade, anim, f, true);
        double pulse = 0.8 + 0.2 * Math.sin(anim * 0.7);
        OrathionStage.star(right, 0.8 * pulse, 0x4FB4FF, light(210 * fade));
        OrathionStage.star(left, 0.8 * pulse, 0x4FB4FF, light(210 * fade));
        // Gotas que sobem junto.
        Random random = new Random(41);
        for (int i = 0; i < 46; i++) {
            double u = (random.nextDouble() + anim * (0.012 + 0.014 * random.nextDouble())) % 1, a = random.nextDouble() * TWO_PI + anim * 0.05;
            double r = 1 + 3 * random.nextDouble();
            if (u > grown * 1.1) continue;
            OrathionStage.star(at(x + Math.cos(a) * r + side * 3 * u * u, high * u, z + 7 * u * u + Math.sin(a) * r), 0.16, 0xBFE8FF, light(230 * fade));
        }
    }

    /** Uma lâmina de água colada na tela por dentro, em volta de um ponto. */
    private void sheet(Tessellator tess, float[] icon, double x, double z, double reach, double alpha) {
        int rings = 9, parts = 28;
        for (int r = 0; r < rings; r++) for (int c = 0; c < parts; c++) {
            double[][] p = new double[4][];
            for (int k = 0; k < 4; k++) {
                double a = TWO_PI * (c + (k == 1 || k == 2 ? 1 : 0)) / parts, far = reach * (r + (k > 1 ? 1 : 0)) / rings;
                double px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
                p[k] = at(px, top(px, pz) - 0.35 - 0.2 * Math.sin(far * 0.9 - anim * 0.35), pz);
            }
            double glow = 0.75 + 0.25 * Math.sin(r * 1.7 - anim * 0.4);
            for (int k = 0; k < 4; k++) {
                double out = (r + (k > 1 ? 1 : 0)) / (double) rings;
                tess.setColorRGBA_F((float) glow, (float) glow, 1, (float) (alpha * (1 - out * out)));
                tess.addVertexWithUV(p[k][0], p[k][1], p[k][2], icon[k == 1 || k == 2 ? 2 : 0], icon[k > 1 ? 3 : 1]);
            }
        }
    }

    private void steam(double x, double z, double reach, double force, int color) {
        if (force <= 0.05) return;
        OrathionStage.additive();
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < 26; i++) {
            Random random = new Random(i * 977L);
            double u = (random.nextDouble() + anim * 0.011) % 1, a = random.nextDouble() * TWO_PI, far = reach * Math.sqrt(random.nextDouble());
            double px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
            OrathionStage.star(at(px + 3 * Math.cos(a) * u, top(px, pz) + 0.5 - 2.6 * u, pz + 3 * Math.sin(a) * u), 1.6 + 3.4 * u, color,
                    light(78 * force * fade * Math.sin(Math.PI * u)));
        }
    }

    private void ice(Minecraft mc, double x, double z, double t, double[] right, double[] left) {
        if (t <= 0) return;
        double side = x < 0 ? -1 : 1, high = top(x + side * 3, z + 7) - 0.4;
        double grown = 0.15 * ramp(t, 0, 20) + 0.85 * ramp(t, 24, 42), spread = ramp(t, 40, 66);
        BlockPlanet.cubes(mc);
        for (int arm = 0; arm < 3; arm++) for (int i = 0; i < 44; i++) {
            double s = i / 43.0, born = ramp(grown - s, 0, 0.05);
            if (born <= 0) continue;
            double[] p = stream(x, z, s, high, (side > 0 ? 2.69 : Math.PI - 2.69) + side * arm * TWO_PI / 3, side * 3.4);
            Random random = new Random(arm * 100 + i);
            double size = volume(s) * (0.34 + 1.5 * s + 0.3 * random.nextDouble()) * born * fade;
            BlockPlanet.cube(at(p[0], p[1], p[2]), size, random.nextDouble() * 6, random.nextDouble() - 0.5, Blocks.packed_ice, 0, random.nextInt(4) == 0 ? 0xF4FCFF : 0x86CCFF, 0);
        }
        // Espinhos de gelo que se espalham pela tela, para baixo e para fora.
        for (int i = 0; i < 64; i++) {
            Random random = new Random(i * 31L + 5);
            double a = random.nextDouble() * TWO_PI, far = CANOPY * Math.sqrt(random.nextDouble()), born = ramp(spread * (CANOPY + 4) - far, 0, 4);
            if (born <= 0) continue;
            double px = x + side * 3 + Math.cos(a) * far, pz = z + 7 + Math.sin(a) * far, y = top(px, pz);
            int long1 = 1 + random.nextInt(3);
            for (int k = 0; k <= long1; k++) {
                double size = (2.25 - 0.62 * k) * born * fade;
                BlockPlanet.cube(at(px + 0.4 * k * Math.cos(a), y - 0.5 - 1.42 * k * born, pz + 0.4 * k * Math.sin(a)), size, a + k, 0.2 * k, Blocks.packed_ice, 0, k == 0 ? 0x86CCFF : 0xE4F8FF, 0);
            }
        }
        Tessellator.instance.draw();
        steam(x + side * 3, z + 7, (CANOPY + 2) * spread, spread, 0xF4FCFF);
        OrathionStage.additive();
        OrathionStage.star(right, 0.9, 0x9FE8FF, light(220 * fade));
        OrathionStage.star(left, 0.9, 0x9FE8FF, light(220 * fade));
        OrathionStage.star(at(x + side * 3, high, z + 7), 13 * spread, 0x8FE0FF, light(90 * fade));
        for (int arm = 0; arm < 3; arm++) for (int i = 0; i < 9; i++) {
            double s = grown * i / 8.0;
            double[] p = stream(x, z, s, high, (side > 0 ? 2.69 : Math.PI - 2.69) + side * arm * TWO_PI / 3, side * 3.4);
            OrathionStage.star(at(p[0], p[1], p[2]), 1.1 + 1.6 * s, 0x4FC3FF, light(80 * fade));
        }
        // Lascas de gelo no ar, girando devagar.
        for (int i = 0; i < 40; i++) {
            Random random = new Random(i * 517L);
            double u = (random.nextDouble() + anim * 0.006) % 1, a = random.nextDouble() * TWO_PI + anim * 0.02, r = 1.5 + 6 * random.nextDouble();
            OrathionStage.star(at(x + Math.cos(a) * r, high * (1 - u), z + 2 + Math.sin(a) * r), 0.14, 0xE8FBFF, light(230 * fade * ramp(t, 0, 24)));
        }
    }

    /** Pilares: direita, frente e meia largura; nenhum em cima do lugar de outro amigo nem na frente da câmera dele. */
    private static final double[][] PILLARS = { { 16, 1, 2 }, { 2, 21, 2.5 }, { 21, 15, 2.5 }, { 27, 6, 3 }, { 11, 27, 3 }, { 24, 26, 3 } };

    private void pillars(Minecraft mc, double x, double z, double t) {
        if (t <= -2) return;
        double side = x < 0 ? -1 : 1;
        textured(mc);
        GL11.glDisable(GL11.GL_BLEND);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        double[] tops = new double[PILLARS.length];
        for (int i = 0; i < PILLARS.length; i++) {
            double[] p = PILLARS[i];
            double u = (t - i * 4) / 15, px = side * p[0], pz = p[1], full = top(px, pz) - 0.3;
            if (u <= 0) continue;
            u = Math.min(1, u);
            // Sobe depressa, bate na tela e estremece.
            double up = full * (1 - Math.pow(1 - u, 3)) * fade;
            tops[i] = up;
            pillar(tess, px, pz, p[2], up, i);
        }
        tess.draw();
        OrathionStage.additive();
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < PILLARS.length; i++) {
            double since = t - i * 4, dust = Math.sin(Math.PI * Math.max(0, Math.min(1, since / 34)));
            for (int k = 0; k < 9 && dust > 0.02; k++) {
                double a = k * 0.7 + i, r = STONE_WIDTH * PILLARS[i][2] * 1.4 + since * 0.11;
                double[] at = { side * PILLARS[i][0] + Math.cos(a) * r, 0.5 + 0.02 * since, PILLARS[i][1] + Math.sin(a) * r };
                OrathionStage.star(at(at[0], at[1], at[2]), 1.8 + 0.06 * since, 0x8A7762, light(110 * dust * fade));
            }
        }
        OrathionStage.additive();
        // As fendas do chão acesas em volta das mãos dele, enquanto a terra responde.
        double lit = Math.sin(Math.PI * Math.max(0, Math.min(1, (t + 2) / 40)));
        if (lit > 0.02) OrathionStage.star(at(x, 0.15, z + 1), 4, 0xFFB04A, light(150 * lit * fade));
        for (int i = 0; i < PILLARS.length; i++) {
            double hit = t - i * 4 - 13;
            if (hit > 0 && hit < 12) OrathionStage.star(at(side * PILLARS[i][0], tops[i], PILLARS[i][1]), 3 + hit * 0.7, 0x9FDCFF, light(210 * (1 - hit / 12) * fade));
        }
    }

    private static final Block[] STONE = { Blocks.stone, Blocks.stone, Blocks.cobblestone, Blocks.stonebrick, Blocks.mossy_cobblestone };

    private void pillar(Tessellator tess, double x, double z, double half, double up, int seed) {
        int rows = (int) Math.ceil(up), columns = (int) Math.round(half * 2);
        half *= STONE_WIDTH;
        for (int row = 0; row < rows; row++) {
            // O topo fica sempre inteiro: quem se mexe é a pilha toda, saindo do chão.
            double high = up - row, low = high - 1;
            double wide = row < 1 ? half + 1 : row < 2 ? half + 0.5 : half;
            for (int face = 0; face < 4; face++) {
                double cos = face == 0 ? 1 : face == 2 ? -1 : 0, sin = face == 1 ? 1 : face == 3 ? -1 : 0;
                double shade = face == 0 ? 0.74 : face == 1 ? 0.92 : face == 2 ? 0.66 : 0.84;
                for (int c = 0; c < columns; c++) {
                    double a = -wide + 2 * wide * c / columns, b = -wide + 2 * wide * (c + 1) / columns;
                    Block block = STONE[(int) ((row * 7919L + c * 104729L + face * 31L + seed * 13L) % 97 % STONE.length)];
                    float[] look = BlockPlanet.icon(block, 2, 0);
                    // O pé mais escuro, a cabeça azul da tela.
                    double near = Math.max(0, 1 - row / 5.0);
                    tess.setColorOpaque_F((float) (shade * (1 - 0.25 * near)), (float) shade, (float) Math.min(1, shade * (1 + 0.35 * near)));
                    corner(tess, x + cos * wide - sin * a, low, z + sin * wide + cos * a, look[0], look[3]);
                    corner(tess, x + cos * wide - sin * b, low, z + sin * wide + cos * b, look[2], look[3]);
                    corner(tess, x + cos * wide - sin * b, high, z + sin * wide + cos * b, look[2], look[1]);
                    corner(tess, x + cos * wide - sin * a, high, z + sin * wide + cos * a, look[0], look[1]);
                }
            }
            if (row == 1 || row == 2) {
                float[] look = BlockPlanet.icon(Blocks.stone, 2, 0);
                double out = row == 1 ? half + 1 : half + 0.5;
                tess.setColorOpaque_F(0.4F, 0.4F, 0.45F);
                corner(tess, x - out, high, z - out, look[0], look[1]);
                corner(tess, x + out, high, z - out, look[2], look[1]);
                corner(tess, x + out, high, z + out, look[2], look[3]);
                corner(tess, x - out, high, z + out, look[0], look[3]);
            }
        }
    }

    private void corner(Tessellator tess, double x, double y, double z, double u, double v) {
        double[] p = at(x, y, z);
        tess.addVertexWithUV(p[0], p[1], p[2], u, v);
    }

    /** Raízes: ângulo em que saem dele, distância do pé e quanto alcançam na tela. */
    private void roots(Minecraft mc, double x, double z, double t, double[] hand) {
        if (t <= 0) return;
        double side = x < 0 ? -1 : 1;
        textured(mc);
        GL11.glDisable(GL11.GL_BLEND);
        List<double[]> buds = new ArrayList<double[]>();
        float[] bark = BlockPlanet.icon(Blocks.log, 2, 0);
        for (int i = 0; i < 9; i++) {
            Random random = new Random(i * 7717L + 3);
            double grown = ramp(t - i * 2.2, 0, 34);
            if (grown <= 0) continue;
            double a = -0.5 + 0.42 * i + random.nextDouble() * 0.2, foot = 4 + 12 * random.nextDouble();
            double fx = x + side * Math.cos(a) * foot, fz = z + Math.sin(a) * foot;
            while (crowded(fx, fz) && foot < 40) {
                foot += 1;
                fx = x + side * Math.cos(a) * foot;
                fz = z + Math.sin(a) * foot;
            }
            int n = 40;
            int shown = Math.max(2, (int) Math.ceil(n * grown));
            double[][] line = new double[shown + 1][];
            double[] thick = new double[shown + 1];
            for (int k = 0; k <= shown; k++) {
                double s = Math.min(grown, k / (double) n), rise = Math.min(1, s / 0.62), along = Math.max(0, (s - 0.55) / 0.45);
                double bend = Math.sin(rise * Math.PI) * (3 + 2 * random0(i)), sway = Math.sin(rise * 5 + i) * 1.1;
                double px = fx + side * Math.cos(a) * (bend + 22 * along) + sway, pz = fz + Math.sin(a) * (bend + 22 * along) + 6 * rise;
                double ceiling = top(px, pz) - 0.9;
                double y = Math.min(ceiling, -1 + (ceiling + 1) * Math.pow(rise, 0.85)) + (along > 0 ? 0.3 * Math.sin(along * 14 + i) : 0);
                line[k] = at(px, y, pz);
                thick[k] = ROOT_WIDTH * (1.25 - 0.85 * s) * Math.min(1, (grown - s) * 9 + 0.12) * (0.4 + 0.6 * fade);
                if (s > 0.3 && k % 3 == 0 && grown - s > 0.04) buds.add(new double[] { line[k][0], line[k][1], line[k][2], thick[k], i * 100 + k });
            }
            tube(line, thick, bark, 0xE8D8C0, 1, 0, 1.6);
        }
        BlockPlanet.cubes(mc);
        for (double[] b : buds) {
            Random random = new Random((long) b[4]);
            for (int k = 0; k < 3; k++) {
                double reach = b[3] + 0.5;
                double[] at = { b[0] + (random.nextDouble() * 2 - 1) * reach, b[1] - reach * random.nextDouble(), b[2] + (random.nextDouble() * 2 - 1) * reach };
                BlockPlanet.cube(at, (0.8 + 1.0 * random.nextDouble()) * fade, random.nextDouble() * 6, random.nextDouble(), Blocks.leaves, 0,
                        random.nextInt(5) == 0 ? 0xA6E05A : 0x4FA83A, 0);
            }
        }
        Tessellator.instance.draw();
        OrathionStage.additive();
        OrathionStage.star(hand, 0.9 + 0.15 * Math.sin(anim * 0.6), 0x7CFF6A, light(210 * fade));
        for (int i = 0; i < 40; i++) {
            Random random = new Random(i * 131L);
            double u = (random.nextDouble() + anim * 0.008) % 1, a = random.nextDouble() * TWO_PI, r = 3 + 16 * random.nextDouble();
            OrathionStage.star(at(x + side * 6 + Math.cos(a) * r, 14 * u, z + 5 + Math.sin(a) * r), 0.17, 0xB8FF7A, light(200 * fade * Math.sin(Math.PI * u) * ramp(t, 0, 30)));
        }
    }

    /** Perto demais de alguém: a raiz cobriria a pessoa ou a câmera dela. */
    private static boolean crowded(double x, double z) {
        if (x * x + square(z + 28) < 81) return true;
        for (double[] mark : FriendRole.MARKS) if (square(x - mark[0]) + square(z - mark[1]) < 64) return true;
        return false;
    }

    private static double random0(int seed) {
        return new Random(seed * 7717L).nextDouble();
    }

    private void wind(double x, double z, double t, double[] right, double[] left) {
        if (t <= 0) return;
        double side = x < 0 ? -1 : 1, high = top(x + side * 2, z + 4), grown = 0.22 * ramp(t, 0, 14) + 0.78 * ramp(t, 14, 34);
        OrathionStage.additive();
        for (int k = 0; k < 13; k++) {
            int n = 44;
            double[][] line = new double[n + 1][];
            double start = k / 13.0 * 0.5, phase = k * 2.39996 - anim * (0.34 + 0.02 * (k % 4));
            for (int i = 0; i <= n; i++) {
                double s = grown * (start + (1 - start) * i / n), r = 1.3 + 11 * s * s + 0.5 * Math.sin(k * 1.7), a = phase + s * 9;
                line[i] = at(x + side * 2 * s + Math.cos(a) * r, high * s, z + 4 * s + Math.sin(a) * r);
            }
            OrathionStage.ribbon(line, 0.50 + 0.30 * (k % 3), k % 3 == 0 ? 0xE8FFF6 : k % 3 == 1 ? 0x7FF0C8 : 0x6FD8E8, (k % 3 == 0 ? 96 : 62) * fade, anim, k, true);
        }
        OrathionStage.star(right, 0.7, 0xD8FFF4, light(200 * fade));
        OrathionStage.star(left, 0.7, 0xD8FFF4, light(200 * fade));
        // O vento bate na tela e corre por baixo dela.
        double run = ramp(t, 30, 50);
        for (int k = 0; k < 10 && run > 0; k++) {
            double clock = anim * 0.03 + k * 0.618034, u = clock - Math.floor(clock), a0 = k * 2.39996;
            double[][] line = new double[23][];
            for (int i = 0; i <= 22; i++) {
                double far = 4 + 40 * u, a = a0 + anim * 0.05 + i * 0.05, px = x + side * 2 + Math.cos(a) * far, pz = z + 4 + Math.sin(a) * far;
                line[i] = at(px, top(px, pz) - 0.6, pz);
            }
            OrathionStage.ribbon(line, 0.8, 0x9FFFE0, 90 * fade * run * Math.sin(Math.PI * u), anim, k, false);
        }
    }

    private void storm(double x, double z, double age, double[] right, double[] left) {
        OrathionStage.additive();
        double charge = ramp(age, 8, BOLT_AT) * fade;
        if (charge <= 0) return;
        double beat = 0.75 + 0.25 * Math.sin(anim * 2.3);
        OrathionStage.star(right, (0.6 + 1.2 * charge) * beat, 0xFFE45A, light(210 * charge));
        OrathionStage.star(right, 0.5 * charge, 0xFFFFFF, light(240 * charge));
        OrathionStage.star(left, 0.6 * charge * beat, 0xFFE45A, light(170 * charge));
        long beatNow = (long) (anim / 2);
        // Fagulhas entre o corpo e o chão enquanto ele carrega.
        for (int k = 0; k < 5; k++) {
            Random random = new Random(beatNow * 31 + k);
            if (random.nextDouble() > 0.35 + 0.5 * charge) continue;
            double a = random.nextDouble() * TWO_PI, r = 1 + 2.4 * random.nextDouble();
            bolt(k % 2 == 0 ? right : left, at(x + Math.cos(a) * r, 0.05, z + Math.sin(a) * r), 0.055, 0.35, 190 * charge, beatNow * 7 + k);
        }
        if (age < BOLT_AT) return;
        // Da mão para a tela, e pela tela em todas as direções.
        double first = 1 - ramp(age, BOLT_AT, BOLT_AT + 14);
        double tx = x + (x < 0 ? -4 : 4), tz = z + 9;
        for (int k = 0; k < 3; k++) {
            Random random = new Random(beatNow * 17 + k * 5);
            if (k > 0 && first <= 0 && random.nextDouble() > 0.55) continue;
            double px = tx + (random.nextDouble() - 0.5) * 12, pz = tz + (random.nextDouble() - 0.5) * 12;
            double[] hit = at(px, top(px, pz), pz);
            bolt(right, hit, 0.22 + 0.32 * first, 1.7, 235 * fade, beatNow * 13 + k);
            OrathionStage.star(hit, 3.2 + 4 * first, 0xFFE890, light(140 * fade));
            for (int leg = 0; leg < 3; leg++) {
                double a = random.nextDouble() * TWO_PI, far = 9 + 20 * random.nextDouble(), ex = px + Math.cos(a) * far, ez = pz + Math.sin(a) * far;
                bolt(hit, at(ex, top(ex, ez) - 0.3, ez), 0.16, 1.6, 170 * fade, beatNow * 19 + k * 7 + leg);
            }
        }
    }

    /** Um raio quebrado de um ponto a outro, na câmera. */
    static void bolt(double[] from, double[] to, double width, double rough, double alpha, long seed) {
        Random random = new Random(seed);
        int n = 12;
        double[][] line = new double[n + 1][3];
        for (int i = 0; i <= n; i++) for (int k = 0; k < 3; k++) {
            double loose = i == 0 || i == n ? 0 : rough;
            line[i][k] = from[k] + (to[k] - from[k]) * i / n + (random.nextDouble() * 2 - 1) * loose;
        }
        OrathionStage.ribbon(line, width * 5, 0xFFD23A, alpha * 0.45, 0, 0, false);
        OrathionStage.ribbon(line, width * 2, 0xFFF3A8, alpha, 0, 0, false);
        OrathionStage.ribbon(line, width, 0xFFFFFF, alpha, 0, 0, false);
    }

    private void gold(double x, double z, double t, double[] right) {
        OrathionStage.additive();
        double ready = ramp(t, -14, 0) * fade, open = ramp(t, 0, 12) * fade;
        OrathionStage.star(right, 0.5 + 0.9 * ready + 0.1 * Math.sin(anim * 0.8), 0xFFB52E, light(220 * ready));
        OrathionStage.star(right, 0.4 * ready, 0xFFFFFF, light(250 * ready));
        if (open <= 0) return;
        double[] hit = at(x, top(x, z) - PlanetWard.GOLD_GAP, z);
        double[][] line = new double[17][3];
        for (int i = 0; i <= 16; i++) for (int k = 0; k < 3; k++) line[i][k] = right[k] + (hit[k] - right[k]) * i / 16 * open;
        OrathionStage.ribbon(line, 1.65, 0xFFA01E, 120 * open, anim, 1, false);
        OrathionStage.ribbon(line, 0.52, 0xFFE9A8, 240 * open, anim, 2, true);
        OrathionStage.star(hit, 8, 0xFFB84A, light(170 * open));
        // Anéis que correm pela segunda tela a partir da mão.
        for (int ring = 0; ring < 3; ring++) {
            double u = (anim * 0.018 + ring / 3.0) % 1, far = 4 + 62 * u;
            double[][] circle = new double[49][];
            for (int i = 0; i <= 48; i++) {
                double a = TWO_PI * i / 48, px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
                circle[i] = at(px, top(px, pz) - PlanetWard.GOLD_GAP, pz);
            }
            OrathionStage.ribbon(circle, 1.25, 0xFFCF6A, 190 * open * (1 - u), anim, ring, false);
        }
    }

    /** A onda percorre o piso e alcança a base do mago enquanto ele se reergue. */
    private void earthPulse(double x, double z, double age, double[] stand) {
        if (age <= Effort.REACTION - 4 || age >= FriendRole.ACT_TICKS) return;
        double reach = ramp(age, Effort.REACTION - 4, Effort.RELIEF + 3);
        double tail = ramp(age, Effort.RELIEF, FriendRole.ACT_TICKS);
        double[][] path = new double[13][];
        for (int i = 0; i < path.length; i++) {
            double u = tail + (reach - tail) * i / (path.length - 1);
            path[i] = at(x + (stand[0] - x) * u, .09 + .05 * Math.sin(13 * u), z + (stand[2] - z) * u);
        }
        OrathionStage.additive();
        double glow = fade * (1 - tail);
        OrathionStage.ribbon(path, .44, 0xFF782B, 142 * glow, anim, 0, false);
        OrathionStage.ribbon(path, .10, 0xFFCD72, 215 * glow, anim, 1, true);
    }

    /** Sem magia própria contra o planeta, ele ergue a mão e sustenta a tela com a própria força, no lugar em que está. */
    private void brace(double x, double z, double t, double[] right) {
        if (t <= -18) return;
        OrathionStage.additive();
        double ready = ramp(t, -18, -2) * fade, open = ramp(t, 0, 4), hold = open * fade, spread = ramp(t, 3, 24);
        double throb = 1 + .10 * Math.sin(anim * .55), kick = 1 + .9 * ramp(t, 0, 3) * (1 - ramp(t, 3, 16));
        OrathionStage.star(right, (.22 + .3 * ready) * throb, 0x8F6BFF, light(170 * ready));
        OrathionStage.star(right, .12 * ready, 0xFFFFFF, light(220 * ready));
        // Dois círculos de conjuração por cima da mão, um girando contra o outro.
        for (int ring = 0; ring < 2; ring++) {
            double size = (ring == 0 ? .34 : .62) * ready * (1 + .12 * (kick - 1)), high = .22 + .34 * ring, spin = anim * (ring == 0 ? .11 : -.07);
            hexagon(right, high, size, spin, .045, 0x9A7CFF, 170 * ready);
            hexagon(right, high, size, spin + Math.PI / 6, .045, 0x9A7CFF, 170 * ready);
            hexagon(right, high, size * 1.16, spin, .022, 0xD9CCFF, 210 * ready);
        }
        if (hold <= 0) return;
        double[] hit = at(x, top(x, z) - .8, z);
        double[][] line = new double[21][3], left = new double[41][3], other = new double[41][3];
        for (int i = 0; i <= 20; i++) for (int k = 0; k < 3; k++) line[i][k] = right[k] + (hit[k] - right[k]) * i / 20 * open;
        for (int i = 0; i <= 40; i++) {
            double u = i / 40., turn = u * 15 - anim * .42, far = (.12 + 1.5 * u) * Math.min(1, 6 * u);
            for (int k = 0; k < 3; k++) left[i][k] = other[i][k] = right[k] + (hit[k] - right[k]) * u * open;
            left[i][0] += Math.cos(turn) * far;
            left[i][2] += Math.sin(turn) * far;
            other[i][0] -= Math.cos(turn) * far;
            other[i][2] -= Math.sin(turn) * far;
        }
        // Nasce fina na palma, para a mão continuar visível, e engrossa ao subir.
        for (int part = 0; part < 4; part++) {
            double wider = (.30 + .30 * part) * throb * kick;
            double[][] piece = java.util.Arrays.copyOfRange(line, part * part, part == 3 ? 21 : (part + 1) * (part + 1) + 1);
            OrathionStage.ribbon(piece, 1.5 * wider, 0x6A4DFF, 100 * hold, anim, 1, false);
            OrathionStage.ribbon(piece, .5 * wider, 0xB9A4FF, 200 * hold, anim, 2, true);
            OrathionStage.ribbon(piece, .17 * wider, 0xFFFFFF, 230 * hold, anim, 3, false);
        }
        OrathionStage.ribbon(left, .16, 0x7FD8FF, 170 * hold, anim, 4, true);
        OrathionStage.ribbon(other, .16, 0xC8A8FF, 170 * hold, anim, 5, true);
        OrathionStage.star(hit, 6 * kick, 0x9C7CFF, light(150 * hold));
        // A escora: raios e hexágonos presos à curva da tela, que ficam enquanto ele segura.
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + .3;
            double[][] rib = new double[13][];
            for (int i = 0; i <= 12; i++) {
                double far = 2 + 40 * spread * i / 12, px = x + Math.cos(a) * far, pz = z + Math.sin(a) * far;
                rib[i] = at(px, top(px, pz) - .7, pz);
            }
            OrathionStage.ribbon(rib, 1.3, 0x8C6CFF, 120 * hold, anim, k, false);
            OrathionStage.ribbon(rib, .36, 0xE4DAFF, 225 * hold, anim, k, true);
        }
        for (int n = 1; n <= 3; n++) {
            double far = 14 * n * ramp(spread, .2 * (n - 1), .4 + .2 * n);
            if (far < 1) continue;
            double[][] cell = new double[31][];
            for (int i = 0; i <= 30; i++) {
                double side = i / 5., a = Math.floor(side) * Math.PI / 3 + .3, b = a + Math.PI / 3, u = side - Math.floor(side);
                double px = x + far * (Math.cos(a) * (1 - u) + Math.cos(b) * u), pz = z + far * (Math.sin(a) * (1 - u) + Math.sin(b) * u);
                cell[i] = at(px, top(px, pz) - .7, pz);
            }
            OrathionStage.ribbon(cell, .5, 0xBFAEFF, (225 - 40 * n) * hold * (.8 + .2 * Math.sin(anim * .3 - n)), anim, n, true);
        }
    }

    private static void hexagon(double[] at, double high, double radius, double spin, double width, int color, double alpha) {
        double[][] line = new double[7][];
        for (int i = 0; i <= 6; i++) {
            double a = spin + i * Math.PI / 3;
            line[i] = new double[] { at[0] + Math.cos(a) * radius, at[1] + high, at[2] + Math.sin(a) * radius };
        }
        OrathionStage.ribbon(line, width, color, alpha, 0, 0, false);
    }

    /** Lascas da tela chovendo sobre a arena enquanto ela está por um fio. Só desenho. */
    void shards(double crisis, double[] stand) {
        double amount = crisis * fade;
        if (amount <= .15 || stand == null) return;
        OrathionStage.additive();
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        Tessellator tess = Tessellator.instance;
        tess.startDrawing(GL11.GL_TRIANGLES);
        for (int i = 0; i < 130; i++) {
            double clock = anim / (34 + i % 9 * 3) + i * .618034, turn = Math.floor(clock), u = clock - turn;
            double luck = luck(i * 7.3 + turn), other = luck(i * 3.1 + turn * 1.7 + 5);
            double power = ramp(amount, .25 + .5 * i / 130, .45 + .5 * i / 130);
            if (power <= 0) continue;
            double far = 2 + 24 * Math.sqrt(luck), a = other * TWO_PI, x = stand[0] + Math.cos(a) * far, z = stand[2] + Math.sin(a) * far;
            double high = top(x, z);
            double[] p = at(x, high * (1 - u * (.35 + .65 * u)), z);
            double size = .22 + .75 * luck * luck, roll = anim * (.12 + .2 * other) + i, tilt = anim * .17 + 2 * i;
            double[] along = { Math.cos(roll) * size, Math.sin(roll) * size * Math.cos(tilt), Math.sin(roll) * size * Math.sin(tilt) };
            double[] across = { -Math.sin(roll) * size * .45, Math.cos(roll) * size * .45 * Math.cos(tilt), Math.cos(roll) * size * .45 * Math.sin(tilt) };
            // Cada face acende quando vira para a câmera, como vidro.
            double glint = .55 + .45 * Math.pow(Math.abs(Math.sin(tilt)), 3);
            tess.setColorRGBA_I(i % 4 == 0 ? 0xFFC79A : 0xD2F2FF, light(235 * power * glint * (1 - ramp(u, .88, 1))));
            tess.addVertex(p[0] + along[0], p[1] + along[1], p[2] + along[2]);
            tess.addVertex(p[0] - .6 * along[0] + across[0], p[1] - .6 * along[1] + across[1], p[2] - .6 * along[2] + across[2]);
            tess.addVertex(p[0] - .8 * along[0] - across[0], p[1] - .8 * along[1] - across[1], p[2] - .8 * along[2] - across[2]);
        }
        tess.draw();
    }

    private static double luck(double seed) {
        double v = Math.sin(seed * 12.9898) * 43758.5453;
        return v - Math.floor(v);
    }

    // ---------------------------------------------------------------- formas

    private static void textured(Minecraft mc) {
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(true);
    }

    /**
     * Um cano ao longo de uma linha, com a textura de um bloco em cada trecho.
     *
     * @param flow quanto a textura já andou, em trechos
     * @param tile comprimento de um trecho, em blocos
     */
    private static void tube(double[][] line, double[] thick, float[] icon, int tint, double alpha, double flow, double tile) {
        int n = line.length;
        double[][] side = new double[n][], up = new double[n][];
        double[] last = { 0.31, 0.12, 0.94 };
        for (int i = 0; i < n; i++) {
            double[] a = line[Math.max(0, i - 1)], b = line[Math.min(n - 1, i + 1)];
            double[] along = unit(new double[] { b[0] - a[0], b[1] - a[1], b[2] - a[2] });
            up[i] = unit(cross(along, last));
            side[i] = unit(cross(up[i], along));
            last = side[i];
        }
        float r = (tint >> 16 & 255) / 255F, g = (tint >> 8 & 255) / 255F, b = (tint & 255) / 255F;
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        double run = -flow;
        for (int i = 0; i + 1 < n; i++) {
            double length = Math.sqrt(square(line[i + 1][0] - line[i][0]) + square(line[i + 1][1] - line[i][1]) + square(line[i + 1][2] - line[i][2]));
            double from = run - Math.floor(run), to = from + length / tile;
            run += length / tile;
            // A textura não se repete dentro do atlas: o trecho que passaria da borda volta do começo.
            if (to > 1) {
                double shift = Math.min(from, to - 1);
                from -= shift;
                to = Math.min(1, to - shift);
            }
            for (int s = 0; s < SIDES; s++) for (int k = 0; k < 4; k++) {
                int at = k == 0 || k == 3 ? i : i + 1, turn = k < 2 ? s : s + 1;
                double a = TWO_PI * turn / SIDES, c = Math.cos(a), e = Math.sin(a);
                double[] n0 = { side[at][0] * c + up[at][0] * e, side[at][1] * c + up[at][1] * e, side[at][2] * c + up[at][2] * e };
                float shade = (float) (0.74 + 0.26 * n0[1] + 0.10 * n0[0]);
                tess.setColorRGBA_F(r * shade, g * shade, b * shade, (float) alpha);
                double u = (turn % 2 == s % 2 ? 0 : 1) , v = at == i ? from : to;
                tess.addVertexWithUV(line[at][0] + n0[0] * thick[at], line[at][1] + n0[1] * thick[at], line[at][2] + n0[2] * thick[at],
                        icon[0] + (icon[2] - icon[0]) * u, icon[1] + (icon[3] - icon[1]) * v);
            }
        }
        tess.draw();
    }

    private static double square(double v) {
        return v * v;
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    private static double[] unit(double[] v) {
        double length = Math.max(1e-9, Math.sqrt(square(v[0]) + square(v[1]) + square(v[2])));
        return new double[] { v[0] / length, v[1] / length, v[2] / length };
    }
}
