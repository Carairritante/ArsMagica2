package am2.cinematics.client;

import am2.cinematics.scene.Scene;
import am2.worldgen.orathion.OrathionRealm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.lwjgl.opengl.GL11;

/**
 * O disco do Orathion sendo erguido pela magia do jogador: primeiro um chão sob os pés dele, bloco a
 * bloco, e depois o resto, em onda, com pedaços que sobem do vazio e se encaixam.
 *
 * Para o servidor o disco existe desde o começo. Só este cliente tira os blocos do lugar durante a cena
 * e os devolve quando a onda termina, ou assim que a cena acaba ou é pulada. A luz do mundo não é tocada.
 */
final class ArenaRaise {
    private static final int REACH = OrathionRealm.ARENA_RADIUS + 4, BOTTOM = 32, HEIGHT = 59, FLOOR = OrathionRealm.FLOOR_Y - 1;
    /** Até onde, em volta do jogador, o chão é feito de blocos soltos; e o lado dos outros pedaços. */
    private static final double NEAR = 6.5, ALONE = NEAR + 2;
    private static final int SIDE = 4;
    /** Ticks de voo de um bloco e de um pedaço, e quanto brilha depois de encaixar. */
    private static final double FLY_BLOCK = 13, FLY_PIECE = 24, COOL = 12;
    /** Ticks em que os pedaços ainda são desenhados depois de o mundo voltar, até ele ser redesenhado. */
    private static final int OVERLAP = 40;

    /** Um pedaço que voa inteiro: a lista com a textura, a lista só da forma e de onde ele vem. */
    private static final class Piece {
        int solid, shape;
        boolean single;
        double x, y, z, launch;
        double fromX, fromY, fromZ, axisX, axisY, axisZ, spin;
    }

    /** A parte do disco que fica num chunk. */
    private static final class Part {
        final int x0, z0;
        /** Os blocos tirados: identidade e metadado, 0 onde já não havia nada. */
        final int[] cells = new int[16 * 16 * HEIGHT];
        final List<Piece> pieces = new ArrayList<Piece>();
        Chunk chunk;
        int mark = -1;

        Part(int x0, int z0) {
            this.x0 = x0;
            this.z0 = z0;
        }
    }

    private final Map<Long, Part> parts = new HashMap<Long, Part>();
    private final Scene.ActorKey key = new Scene.ActorKey();
    private Scene scene;
    private Scene.Actor actor;
    private World world;
    private int middle;
    private double standX, standZ;
    /** Alcance da magia em cada tick da cena. */
    private double[] reach;
    private boolean raised;
    private int overlap;

    void start(Scene scene, World world, double x, double y, double z, float yaw) {
        stop();
        if (!OrathionRealm.isRealm(world)) return;
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.ARENA) actor = a;
        if (actor == null) return;
        this.scene = scene;
        this.world = world;
        middle = OrathionRealm.centerX(OrathionRealm.slotOf(x));
        double[] stand = new double[3];
        if (scene.stand != null) Scene.rotate(scene.stand, yaw, stand);
        standX = x + stand[0];
        standZ = z + stand[2];
        reach = new double[scene.duration + 1];
        for (int t = 0; t <= scene.duration; t++) reach[t] = actor.sample(t, key) ? key.get(Scene.Channel.REACH) : t == 0 ? 0 : reach[t - 1];
        tick(0);
    }

    /** Devolve tudo. Seguro chamar a qualquer momento. */
    void stop() {
        if (actor == null) return;
        if (!raised) restore();
        for (Part part : parts.values()) forget(part);
        parts.clear();
        actor = null;
        scene = null;
        world = null;
        raised = false;
        overlap = 0;
    }

    /** Enquanto só existe o chão de quem ergue a arena, os outros ainda não têm onde ficar. */
    boolean alone(double time) {
        return actor != null && !raised && reach[(int) Math.max(0, Math.min(reach.length - 1, time))] <= ALONE;
    }

    /** A cada tick do cliente. */
    void tick(double time) {
        if (actor == null) return;
        if (raised) {
            if (overlap > 0 && --overlap == 0) {
                for (Part part : parts.values()) forget(part);
            }
            return;
        }
        if (time >= actor.keys.get(actor.keys.size() - 1).t) {
            restore();
            raised = true;
            overlap = OVERLAP;
            return;
        }
        // Os pedaços do mundo podem chegar, ou chegar de novo, com a cena já em andamento.
        for (int cx = middle - REACH >> 4; cx <= middle + REACH >> 4; cx++) {
            for (int cz = -REACH >> 4; cz <= REACH >> 4; cz++) hide(cx, cz);
        }
        // Quem assiste está de pé onde agora não há chão.
        Entity watcher = Minecraft.getMinecraft().thePlayer;
        watcher.motionX = watcher.motionY = watcher.motionZ = 0;
        watcher.fallDistance = 0;
    }

    private boolean inside(int x, int z) {
        return x * x + z * z <= REACH * REACH;
    }

    private void hide(int cx, int cz) {
        if (!world.getChunkProvider().chunkExists(cx, cz)) return;
        Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
        long id = (long) cx << 32 | cz & 0xffffffffL;
        Part part = parts.get(id);
        if (part == null) parts.put(id, part = new Part(cx << 4, cz << 4));
        if (part.chunk == chunk && (part.mark < 0 || chunk.getBlock(part.mark >> 4 & 15, BOTTOM + (part.mark >> 8), part.mark & 15).getMaterial()
                == net.minecraft.block.material.Material.air)) return;
        part.chunk = chunk;
        boolean found = false;
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int h = 0; h < HEIGHT; h++) {
            int y = BOTTOM + h;
            ExtendedBlockStorage section = sections[y >> 4];
            if (section == null) continue;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    if (!inside(part.x0 + x - middle, part.z0 + z)) continue;
                    Block block = section.getBlockByExtId(x, y & 15, z);
                    if (block == net.minecraft.init.Blocks.air) continue;
                    int cell = h << 8 | x << 4 | z;
                    part.cells[cell] = Block.getIdFromBlock(block) << 4 | section.getExtBlockMetadata(x, y & 15, z);
                    part.mark = cell;
                    section.func_150818_a(x, y & 15, z, net.minecraft.init.Blocks.air);
                    section.setExtBlockMetadata(x, y & 15, z, 0);
                    found = true;
                }
            }
        }
        if (!found) return;
        redraw(part);
        forget(part);
        cut(part);
    }

    private void restore() {
        for (Part part : parts.values()) {
            // Um chunk que já saiu da memória volta do servidor com os blocos dele.
            if (part.mark < 0 || !world.getChunkProvider().chunkExists(part.x0 >> 4, part.z0 >> 4)
                    || world.getChunkFromChunkCoords(part.x0 >> 4, part.z0 >> 4) != part.chunk) continue;
            ExtendedBlockStorage[] sections = part.chunk.getBlockStorageArray();
            for (int cell = 0; cell < part.cells.length; cell++) {
                if (part.cells[cell] == 0) continue;
                int y = BOTTOM + (cell >> 8), x = cell >> 4 & 15, z = cell & 15;
                ExtendedBlockStorage section = sections[y >> 4];
                // Um bloco que o servidor mudou no meio da cena vale mais do que o guardado.
                if (section == null || section.getBlockByExtId(x, y & 15, z) != net.minecraft.init.Blocks.air) continue;
                section.func_150818_a(x, y & 15, z, Block.getBlockById(part.cells[cell] >> 4));
                section.setExtBlockMetadata(x, y & 15, z, part.cells[cell] & 15);
            }
            redraw(part);
        }
    }

    private void redraw(Part part) {
        world.markBlockRangeForRenderUpdate(part.x0, BOTTOM, part.z0, part.x0 + 15, BOTTOM + HEIGHT - 1, part.z0 + 15);
    }

    private static void forget(Part part) {
        for (Piece piece : part.pieces) GL11.glDeleteLists(piece.solid, 2);
        part.pieces.clear();
    }

    // ---------------------------------------------------------------- os pedaços

    private double fromStand(double x, double z) {
        double dx = x - standX, dz = z - standZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** O pedaço a que uma célula pertence: os blocos soltos do chão de perto têm o próprio. */
    private int owner(Part part, int x, int h, int z) {
        int wx = part.x0 + x, wz = part.z0 + z;
        if (BOTTOM + h == FLOOR && fromStand(wx + 0.5, wz + 0.5) < NEAR) return 1 << 20 | x << 4 | z;
        return Math.floorDiv(wx - middle + 2, SIDE) + 64 << 8 | Math.floorDiv(wz + 2, SIDE) + 64;
    }

    private void cut(Part part) {
        Map<Integer, List<Integer>> owned = new HashMap<Integer, List<Integer>>();
        for (int cell = 0; cell < part.cells.length; cell++) {
            if (part.cells[cell] == 0) continue;
            int owner = owner(part, cell >> 4 & 15, cell >> 8, cell & 15);
            List<Integer> cells = owned.get(owner);
            if (cells == null) owned.put(owner, cells = new ArrayList<Integer>());
            cells.add(cell);
        }
        for (Map.Entry<Integer, List<Integer>> e : owned.entrySet()) {
            Piece piece = new Piece();
            int owner = e.getKey();
            piece.single = owner >> 20 == 1;
            if (piece.single) {
                piece.x = part.x0 + (owner >> 4 & 15) + 0.5;
                piece.z = part.z0 + (owner & 15) + 0.5;
                piece.y = FLOOR + 0.5;
            } else {
                // O mesmo centro dos dois lados de uma divisa, para as metades voarem juntas.
                piece.x = middle + ((owner >> 8) - 64) * SIDE;
                piece.z = ((owner & 255) - 64) * SIDE;
                piece.y = FLOOR - 3;
            }
            path(piece);
            piece.solid = GLAllocation.generateDisplayLists(2);
            piece.shape = piece.solid + 1;
            compile(part, piece, owner, e.getValue(), false);
            compile(part, piece, owner, e.getValue(), true);
            part.pieces.add(piece);
        }
    }

    /** De onde vem e quando parte, sempre igual para o mesmo lugar. */
    private void path(Piece piece) {
        java.util.Random random = new java.util.Random((long) (piece.x * 2) * 73856093L ^ (long) (piece.z * 2) * 19349663L);
        random.nextInt();
        double far = fromStand(piece.x, piece.z), turn = random.nextDouble() * 6.283;
        if (piece.single) {
            far = Math.min(NEAR + 0.8, far + random.nextDouble() * 1.2);
            piece.fromX = Math.cos(turn) * (4 + 4 * random.nextDouble());
            piece.fromZ = Math.sin(turn) * (4 + 4 * random.nextDouble());
            piece.fromY = -3 - 8 * random.nextDouble();
            piece.spin = 200 + 400 * random.nextDouble();
        } else {
            far = Math.max(far, NEAR + 1) + random.nextDouble() * 5;
            piece.fromX = Math.cos(turn) * 5 + (piece.x - standX) * 0.12;
            piece.fromZ = Math.sin(turn) * 5 + (piece.z - standZ) * 0.12;
            piece.fromY = -34 - 26 * random.nextDouble();
            piece.spin = 50 + 90 * random.nextDouble();
        }
        piece.axisX = random.nextDouble() - 0.5;
        piece.axisY = random.nextDouble() - 0.5;
        piece.axisZ = random.nextDouble() - 0.5;
        piece.launch = scene.duration + 1;
        for (int t = 1; t < reach.length; t++) {
            if (reach[t] < far) continue;
            piece.launch = t - 1 + (reach[t] > reach[t - 1] ? Math.max(0, (far - reach[t - 1]) / (reach[t] - reach[t - 1])) : 0);
            // O último bloco da área de pouso deve encaixar antes do contato das três fileiras.
            if (scene.groupArrival && piece.single) piece.launch = Math.min(piece.launch, 104 - FLY_BLOCK);
            break;
        }
    }

    private static final int[][] SIDES = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };
    private static final float[] SHADE = { 0.5F, 1, 0.8F, 0.8F, 0.6F, 0.6F };

    private void compile(Part part, Piece piece, int owner, List<Integer> cells, boolean shape) {
        Tessellator tess = Tessellator.instance;
        GL11.glNewList(shape ? piece.shape : piece.solid, GL11.GL_COMPILE);
        tess.startDrawingQuads();
        tess.setTranslation(-piece.x, -piece.y, -piece.z);
        try {
            for (int cell : cells) {
                int h = cell >> 8, x = cell >> 4 & 15, z = cell & 15;
                Block block = Block.getBlockById(part.cells[cell] >> 4);
                for (int side = 0; side < 6; side++) {
                    int nx = x + SIDES[side][0], nh = h + SIDES[side][1], nz = z + SIDES[side][2];
                    if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16 && nh >= 0 && nh < HEIGHT && part.cells[nh << 8 | nx << 4 | nz] != 0
                            && owner(part, nx, nh, nz) == owner) continue;
                    int wx = part.x0 + x, wy = BOTTOM + h, wz = part.z0 + z;
                    if (!shape) {
                        tess.setBrightness(world.getLightBrightnessForSkyBlocks(wx + SIDES[side][0], wy + SIDES[side][1],
                                wz + SIDES[side][2], block.getLightValue()));
                        tess.setColorOpaque_F(SHADE[side], SHADE[side], SHADE[side]);
                    }
                    face(tess, side, wx, wy, wz, shape ? null : block.getIcon(side, part.cells[cell] & 15));
                }
            }
        } finally {
            tess.draw();
            tess.setTranslation(0, 0, 0);
            GL11.glEndList();
        }
    }

    private static void face(Tessellator tess, int side, int x, int y, int z, IIcon icon) {
        double u0 = 0, u1 = 0, v0 = 0, v1 = 0;
        if (icon != null) {
            u0 = icon.getMinU();
            u1 = icon.getMaxU();
            v0 = icon.getMinV();
            v1 = icon.getMaxV();
        }
        switch (side) {
            case 0:
                corner(tess, icon, x, y, z + 1, u0, v1);
                corner(tess, icon, x, y, z, u0, v0);
                corner(tess, icon, x + 1, y, z, u1, v0);
                corner(tess, icon, x + 1, y, z + 1, u1, v1);
                break;
            case 1:
                corner(tess, icon, x + 1, y + 1, z + 1, u1, v1);
                corner(tess, icon, x + 1, y + 1, z, u1, v0);
                corner(tess, icon, x, y + 1, z, u0, v0);
                corner(tess, icon, x, y + 1, z + 1, u0, v1);
                break;
            case 2:
                corner(tess, icon, x, y + 1, z, u1, v0);
                corner(tess, icon, x + 1, y + 1, z, u0, v0);
                corner(tess, icon, x + 1, y, z, u0, v1);
                corner(tess, icon, x, y, z, u1, v1);
                break;
            case 3:
                corner(tess, icon, x, y + 1, z + 1, u0, v0);
                corner(tess, icon, x, y, z + 1, u0, v1);
                corner(tess, icon, x + 1, y, z + 1, u1, v1);
                corner(tess, icon, x + 1, y + 1, z + 1, u1, v0);
                break;
            case 4:
                corner(tess, icon, x, y + 1, z + 1, u1, v0);
                corner(tess, icon, x, y + 1, z, u0, v0);
                corner(tess, icon, x, y, z, u0, v1);
                corner(tess, icon, x, y, z + 1, u1, v1);
                break;
            default:
                corner(tess, icon, x + 1, y, z + 1, u0, v1);
                corner(tess, icon, x + 1, y, z, u1, v1);
                corner(tess, icon, x + 1, y + 1, z, u1, v0);
                corner(tess, icon, x + 1, y + 1, z + 1, u0, v0);
        }
    }

    private static void corner(Tessellator tess, IIcon icon, double x, double y, double z, double u, double v) {
        if (icon == null) tess.addVertex(x, y, z);
        else tess.addVertexWithUV(x, y, z, u, v);
    }

    // ---------------------------------------------------------------- desenho

    /** Com a matriz da câmera ativa e a profundidade do mundo ainda valendo. */
    void draw(Minecraft mc, double time, float partial) {
        if (actor == null || parts.isEmpty()) return;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        mc.entityRenderer.enableLightmap(partial);
        try {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glColor4f(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            for (Part part : parts.values()) {
                for (Piece piece : part.pieces) call(piece, time, false);
            }
        } finally {
            mc.entityRenderer.disableLightmap(partial);
        }
        // A mana dele em volta de cada pedaço, que esfria depois do encaixe.
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glDepthMask(false);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1, -1);
        for (Part part : parts.values()) {
            for (Piece piece : part.pieces) {
                double age = time - piece.launch, fly = piece.single ? FLY_BLOCK : FLY_PIECE;
                double light = age < fly ? 0.5 - 0.25 * age / fly : 0.45 * (1 - (age - fly) / COOL);
                if (age <= 0 || light <= 0) continue;
                GL11.glColor4f((actor.color >> 16 & 255) / 255F, (actor.color >> 8 & 255) / 255F, (actor.color & 255) / 255F, (float) light);
                call(piece, time, true);
            }
        }
        GL11.glPopAttrib();
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void call(Piece piece, double time, boolean shape) {
        double p = (time - piece.launch) / (piece.single ? FLY_BLOCK : FLY_PIECE);
        if (p <= 0) return;
        GL11.glPushMatrix();
        double x = piece.x - RenderManager.renderPosX, y = piece.y - RenderManager.renderPosY, z = piece.z - RenderManager.renderPosZ;
        if (p < 1) {
            double left = Math.pow(1 - p, piece.single ? 2.2 : 1.7);
            // Passa um pouco do lugar e assenta.
            double over = (piece.single ? 0.35 : 0.9) * Math.sin(Math.PI * Math.max(0, (p - 0.55) / 0.45));
            GL11.glTranslated(x + piece.fromX * left, y + piece.fromY * left + over, z + piece.fromZ * left);
            GL11.glRotated(piece.spin * left, piece.axisX, piece.axisY, piece.axisZ);
            double size = Math.min(1, 0.15 + p * 3);
            GL11.glScaled(size, size, size);
        } else {
            GL11.glTranslated(x, y, z);
        }
        GL11.glCallList(shape ? piece.shape : piece.solid);
        GL11.glPopMatrix();
    }
}
