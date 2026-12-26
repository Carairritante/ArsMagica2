package am2.worldgen.orathion;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.Random;

/** What is drawn among the blocks: the golden circle on the disc, the clouds under it and loose sparks of mana. */
@SideOnly(Side.CLIENT)
public final class OrathionScenery {
	private static final float FLOOR = OrathionRealm.FLOOR_Y;
	private static final int REACH = OrathionRealm.ARENA_RADIUS + 1, SIDE = 2 * REACH + 1;

	private int circle = -1, circleSlot;
	/** Whether the figure being drawn is the soft light around the lines, and not the lines. */
	private boolean glow;
	private final boolean[] solid = new boolean[SIDE * SIDE];
	private long lastLook;

	@SubscribeEvent
	public void unload(WorldEvent.Unload event){
		if (event.world.isRemote && OrathionRealm.isRealm(event.world)){
			OrathionSky.forget();
			lastLook = 0;
		}
	}

	/** Far things sink in the purple haze little by little. */
	@SubscribeEvent
	public void fog(EntityViewRenderEvent.RenderFogEvent event){
		if (event.fogMode < 0 || !OrathionRealm.isRealm(event.entity.worldObj)) return;
		float far = event.farPlaneDistance;
		// It never closes completely: the near islands must be as clear as the far ones in the sky behind them.
		GL11.glFogf(GL11.GL_FOG_START, Math.min(70, far * .42F));
		GL11.glFogf(GL11.GL_FOG_END, Math.max(330, far * 1.3F));
	}

	@SubscribeEvent
	public void draw(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		World world = mc.theWorld;
		if (!OrathionRealm.isRealm(world) || mc.renderViewEntity == null) return;
		int slot = OrathionRealm.slotOf(RenderManager.renderPosX);
		double x = RenderManager.renderPosX - OrathionRealm.centerX(slot), y = RenderManager.renderPosY, z = RenderManager.renderPosZ;
		look(world, slot);

		mc.entityRenderer.disableLightmap(event.partialTicks);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
		GL11.glPushMatrix();
		GL11.glTranslated(-x, -y, -z);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_FOG);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		if (OrathionArt.ready()) clouds(x, y, z);
		circle();
		sparks(x, y, z);
		GL11.glPopMatrix();
		GL11.glPopAttrib();
		GL11.glColor4f(1, 1, 1, 1);
	}

	// ---------------------------------------------------------------- clouds

	private static final double[] LAYERS = { 47, 54, 59.5, 64 };

	/** Four torn sheets, one over the other: from the disc they look like one thick sea. */
	private static void clouds(double x, double y, double z){
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		OrathionArt.bind(OrathionArt.SHEET);
		Minecraft mc = Minecraft.getMinecraft();
		double reach = Math.min(420, mc.gameSettings.renderDistanceChunks * 16 * 1.75);
		// From above, the lowest first; from under them, the highest first.
		int count = LAYERS.length, under = 0;
		while (under < count && LAYERS[under] < y) under++;
		for (int i = 0; i < under; i++) sheet(i, x, y, z, reach);
		for (int i = count - 1; i >= under; i--) sheet(i, x, y, z, reach);
		puffs(x, y, z);
		GL11.glShadeModel(GL11.GL_FLAT);
	}

	private static void tint(Tessellator t, float height, float alpha, float haze){
		float mood = OrathionSky.mood();
		float r = OrathionArt.mix(.40F, .80F, height), g = OrathionArt.mix(.25F, .62F, height), b = OrathionArt.mix(.60F, .97F, height);
		r = OrathionArt.mix(r, .86F * (.45F + .55F * height), mood);
		g = OrathionArt.mix(g, .36F * (.45F + .55F * height), mood);
		b = OrathionArt.mix(b, .30F * (.45F + .55F * height), mood);
		net.minecraft.util.Vec3 far = OrathionSky.haze();
		t.setColorRGBA_F(OrathionArt.mix(r, (float)far.xCoord * 1.2F, haze), OrathionArt.mix(g, (float)far.yCoord * 1.2F, haze), OrathionArt.mix(b, (float)far.zCoord * 1.2F, haze), alpha);
	}

	private static void sheet(int layer, double x, double y, double z, double reach){
		double high = LAYERS[layer], time = OrathionSky.seconds();
		float height = layer / (LAYERS.length - 1F), near = OrathionArt.smooth(.2F, 4, (float)Math.abs(y - high));
		float thick = (1 - .62F * height) * near;
		if (thick <= 0) return;
		double scale = 1 / (150.0 + 21 * layer), u0 = layer * .37 + time * (.0011 + .0004 * layer), v0 = layer * .61 + time * .0007, co = Math.cos(layer * 2.4), si = Math.sin(layer * 2.4);
		Tessellator t = Tessellator.instance;
		double[] rings = { 0, .1, .22, .36, .52, .68, .84, 1 };
		for (int k = 0; k < rings.length - 1; k++){
			t.startDrawing(GL11.GL_QUAD_STRIP);
			for (int i = 0; i <= 40; i++){
				double turn = i * Math.PI / 20, sin = Math.sin(turn), cos = Math.cos(turn);
				for (int e = 0; e < 2; e++){
					double r = rings[k + e] * reach, px = x + sin * r, pz = z + cos * r;
					float f = (float)rings[k + e];
					tint(t, height, thick * (1 - f * f) * .92F, f * .85F);
					// Each sheet is turned its own way: the same shapes at several heights would look like a zoom.
					t.addVertexWithUV(px, high + .8 * Math.sin(px * .05 + time * .2 + layer) * Math.cos(pz * .043), pz, (px * co - pz * si) * scale + u0, (px * si + pz * co) * scale + v0);
				}
			}
			t.draw();
		}
	}

	private static final float[][] PUFFS = new float[84][];

	static {
		Random random = new Random(77);
		for (int i = 0; i < PUFFS.length; i++){
			double turn = random.nextDouble() * Math.PI * 2, far = i < 34 ? 30 + 26 * random.nextDouble() : 60 + 90 * random.nextDouble();
			PUFFS[i] = new float[] { (float)(Math.sin(turn) * far), 54 + 10 * random.nextFloat(), (float)(Math.cos(turn) * far), 9 + 10 * random.nextFloat(), random.nextFloat() * 6.28F, random.nextFloat() };
		}
	}

	/** Round pieces that climb the sides of the disc and of the islands. */
	private static void puffs(double x, double y, double z){
		OrathionArt.bind(OrathionArt.PUFF);
		Tessellator t = Tessellator.instance;
		double time = OrathionSky.seconds();
		float ax = ActiveRenderInfo.rotationX, az = ActiveRenderInfo.rotationZ, bx = ActiveRenderInfo.rotationYZ, by = ActiveRenderInfo.rotationXZ, bz = ActiveRenderInfo.rotationXY;
		t.startDrawingQuads();
		for (float[] p : PUFFS){
			double px = p[0] + 5 * Math.sin(time * .05 + p[4]), py = p[1] + 1.5 * Math.sin(time * .13 + p[4] * 2), pz = p[2] + 5 * Math.cos(time * .043 + p[4]);
			double far = Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
			// Nothing in the face of who flies through it.
			float alpha = .34F * OrathionArt.smooth(p[3] * .8F, p[3] * 2.2F, (float)far);
			if (alpha <= 0) continue;
			tint(t, .45F + .4F * p[5], alpha, (float)Math.min(.7, far / 260));
			double turn = p[4] + time * .02 * (p[5] - .5), co = Math.cos(turn) * p[3], si = Math.sin(turn) * p[3];
			for (int c = 0; c < 4; c++){
				int cu = c == 1 || c == 2 ? 1 : -1, cv = c > 1 ? 1 : -1;
				double u = cu * co - cv * si, v = cu * si + cv * co;
				t.addVertexWithUV(px + ax * u + bx * v, py + by * v, pz + az * u + bz * v, (cu + 1) / 2, (cv + 1) / 2);
			}
		}
		t.draw();
	}

	// ---------------------------------------------------------------- the golden circle

	/** The circle is only drawn over blocks that are still there, so it breaks with the disc. */
	private void look(World world, int slot){
		long now = Minecraft.getSystemTime();
		if (now - lastLook < 500 && now >= lastLook && slot == circleSlot) return;
		lastLook = now;
		boolean changed = circle < 0 || slot != circleSlot;
		int x0 = OrathionRealm.centerX(slot);
		for (int x = 0; x < SIDE; x++)
			for (int z = 0; z < SIDE; z++){
				int wx = x0 + x - REACH, wz = z - REACH;
				Block floor = world.getBlock(wx, OrathionRealm.FLOOR_Y - 1, wz);
				boolean there = floor.isOpaqueCube() && !world.getBlock(wx, OrathionRealm.FLOOR_Y, wz).isOpaqueCube();
				if (solid[x * SIDE + z] != there){
					solid[x * SIDE + z] = there;
					changed = true;
				}
			}
		if (!changed) return;
		circleSlot = slot;
		if (circle < 0) circle = GL11.glGenLists(2);
		for (int pass = 0; pass < 2; pass++){
			GL11.glNewList(circle + pass, GL11.GL_COMPILE);
			Tessellator.instance.startDrawingQuads();
			glow = pass == 0;
			figure();
			Tessellator.instance.draw();
			GL11.glEndList();
		}
	}

	private void circle(){
		if (circle < 0) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
		GL11.glPolygonOffset(-2, -6);
		float beat = (float)(.5 + .5 * Math.sin(OrathionSky.seconds() * 1.3)), mood = OrathionSky.mood();
		float light = .34F + .16F * beat + .3F * mood;
		GL14.glBlendColor(light, light * (1 - .3F * mood), light, 1);
		GL11.glBlendFunc(GL11.GL_CONSTANT_COLOR, GL11.GL_ONE);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glCallList(circle);
		GL11.glShadeModel(GL11.GL_FLAT);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
		GL11.glColor4f(1, .84F - .22F * mood, .46F - .2F * mood, .86F + .10F * beat);
		GL11.glCallList(circle + 1);
		GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
	}

	/** Letters of straight strokes, in a box from 0 to 2 by 0 to 3. */
	private static final int[][] RUNES = {
			{ 0,0,0,3, 0,3,2,2, 2,2,0,1 }, { 1,0,1,3, 1,2,2,3, 1,2,0,3 }, { 0,0,1,3, 1,3,2,0, 0,1,2,1 }, { 0,0,0,3, 0,2,2,3, 0,1,2,2 },
			{ 0,3,2,3, 1,3,1,0, 0,0,2,1 }, { 0,0,2,3, 0,3,2,0, 1,0,1,1 }, { 0,0,0,3, 2,0,2,3, 0,2,2,1 }, { 0,1,1,3, 1,3,2,1, 1,3,1,0 },
			{ 0,3,0,1, 0,1,2,1, 2,3,2,0 }, { 0,0,2,1, 2,1,0,2, 0,2,2,3 }, { 1,0,0,1, 0,1,1,2, 1,2,2,1, 1,2,1,3 }, { 0,0,0,3, 0,3,2,3, 0,0,1,1 } };

	private void figure(){
		ring(0, 0, 40, .34);
		ring(0, 0, 38.9, .16);
		ring(0, 0, 34.2, .20);
		ring(0, 0, 33.4, .13);
		ring(0, 0, 21.5, .15);
		ring(0, 0, 12, .22);
		ring(0, 0, 11.2, .12);
		// Ten long letters, one for each element, and small ones between them.
		for (int i = 0; i < 60; i++) rune(RUNES[(i * 7 + i / 12) % RUNES.length], i * Math.PI / 30, 36.5, i % 6 == 0 ? .92 : .56, .15);
		// The star with ten points, drawn in one stroke, and the two triangles inside it.
		star(10, 3, 33.4, 0, .17);
		star(3, 1, 21.5, 0, .19);
		star(3, 1, 21.5, Math.PI / 3, .19);
		for (int i = 0; i < 10; i++){
			double turn = i * Math.PI / 5, x = Math.sin(turn) * 27.6, z = Math.cos(turn) * 27.6;
			ring(x, z, 2.5, .15);
			rune(RUNES[(i * 5 + 1) % RUNES.length], turn, 27.6, .8, .15);
		}
		for (int i = 0; i < 24; i++){
			double turn = i * Math.PI / 12, from = i % 2 == 0 ? 8.6 : 10;
			line(Math.sin(turn) * from, Math.cos(turn) * from, Math.sin(turn) * 11.2, Math.cos(turn) * 11.2, .12);
		}
		ring(0, 0, 4, .16);
		star(5, 2, 8.6, 0, .13);
	}

	private void star(int points, int jump, double r, double turn, double wide){
		for (int i = 0; i < points; i++){
			double a = turn + i * 2 * Math.PI / points, b = turn + (i + jump) * 2 * Math.PI / points;
			line(Math.sin(a) * r, Math.cos(a) * r, Math.sin(b) * r, Math.cos(b) * r, wide);
		}
	}

	private void ring(double x, double z, double r, double wide){
		int count = (int)Math.max(20, r * 7);
		for (int i = 0; i < count; i++){
			double a = i * 2 * Math.PI / count, b = (i + 1) * 2 * Math.PI / count, in = r - wide / 2, out = r + wide / 2;
			quad(x + Math.sin(a) * in, z + Math.cos(a) * in, x + Math.sin(a) * out, z + Math.cos(a) * out,
					x + Math.sin(b) * out, z + Math.cos(b) * out, x + Math.sin(b) * in, z + Math.cos(b) * in);
		}
	}

	private void rune(int[] strokes, double turn, double far, double size, double wide){
		double sin = Math.sin(turn), cos = Math.cos(turn);
		for (int i = 0; i < strokes.length; i += 4){
			double u0 = (strokes[i] - 1) * size, v0 = far + (strokes[i + 1] - 1.5) * size, u1 = (strokes[i + 2] - 1) * size, v1 = far + (strokes[i + 3] - 1.5) * size;
			line(sin * v0 + cos * u0, cos * v0 - sin * u0, sin * v1 + cos * u1, cos * v1 - sin * u1, wide);
		}
	}

	private void line(double x0, double z0, double x1, double z1, double wide){
		double length = Math.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0));
		if (length < 1e-6) return;
		double sx = -(z1 - z0) / length * wide / 2, sz = (x1 - x0) / length * wide / 2;
		int count = (int)Math.ceil(length / .8);
		for (int i = 0; i < count; i++){
			double a = i / (double)count, b = (i + 1) / (double)count;
			double ax = x0 + (x1 - x0) * a, az = z0 + (z1 - z0) * a, bx = x0 + (x1 - x0) * b, bz = z0 + (z1 - z0) * b;
			quad(ax + sx, az + sz, ax - sx, az - sz, bx - sx, bz - sz, bx + sx, bz + sz);
		}
	}

	private void quad(double x0, double z0, double x1, double z1, double x2, double z2, double x3, double z3){
		// Blocks go from n to n + 1, and the middle of the disc is the middle of block 0.
		int cx = (int)Math.floor((x0 + x1 + x2 + x3) / 4 + .5) + REACH, cz = (int)Math.floor((z0 + z1 + z2 + z3) / 4 + .5) + REACH;
		if (cx < 0 || cz < 0 || cx >= SIDE || cz >= SIDE || !solid[cx * SIDE + cz]) return;
		Tessellator t = Tessellator.instance;
		double y = FLOOR + .015;
		if (glow){
			// Each side of the line fades to nothing a little way off.
			double wx = x1 - x0, wz = z1 - z0, n = .62 / Math.max(1e-6, Math.sqrt(wx * wx + wz * wz));
			double ux = x2 - x3, uz = z2 - z3, m = .62 / Math.max(1e-6, Math.sqrt(ux * ux + uz * uz));
			double ax = (x0 + x1) / 2 + .5, az = (z0 + z1) / 2 + .5, bx = (x2 + x3) / 2 + .5, bz = (z2 + z3) / 2 + .5;
			for (int side = -1; side <= 1; side += 2){
				t.setColorOpaque_F(1, .52F, .12F);
				t.addVertex(ax, y, az);
				t.addVertex(bx, y, bz);
				t.setColorOpaque_F(0, 0, 0);
				t.addVertex(bx + side * ux * m, y, bz + side * uz * m);
				t.addVertex(ax + side * wx * n, y, az + side * wz * n);
			}
			return;
		}
		t.addVertex(x0 + .5, y, z0 + .5);
		t.addVertex(x1 + .5, y, z1 + .5);
		t.addVertex(x2 + .5, y, z2 + .5);
		t.addVertex(x3 + .5, y, z3 + .5);
	}

	// ---------------------------------------------------------------- sparks

	/** Mana that leaks from the stone and climbs slowly. */
	private static void sparks(double x, double y, double z){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.glBlendFunc(770, 1, 1, 0);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Tessellator t = Tessellator.instance;
		double time = OrathionSky.seconds();
		float ax = ActiveRenderInfo.rotationX, az = ActiveRenderInfo.rotationZ, bx = ActiveRenderInfo.rotationYZ, by = ActiveRenderInfo.rotationXZ, bz = ActiveRenderInfo.rotationXY;
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < 130; i++){
			double life = time / (11 + 9 * OrathionArt.hash(i, 0, 0, 61)) + OrathionArt.hash(i, 1, 0, 61);
			int round = (int)Math.floor(life);
			double f = life - round, turn = OrathionArt.hash(i, round, 1, 61) * 6.283, far = 47 * Math.sqrt(OrathionArt.hash(i, round, 2, 61));
			double px = Math.sin(turn) * far + 1.2 * Math.sin(time * .5 + i), pz = Math.cos(turn) * far + 1.2 * Math.cos(time * .43 + i), py = FLOOR - 2 + 22 * f;
			double near = (px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z);
			float alpha = (float)Math.sin(f * Math.PI) * .75F * OrathionArt.smooth(1, 9, (float)near);
			boolean gold = i % 3 == 0;
			double size = .07 + .07 * OrathionArt.hash(i, 3, 0, 61);
			for (int c = 0; c < 4; c++){
				double a = c * Math.PI / 2, b = a + Math.PI / 2;
				t.setColorRGBA_F(gold ? 1 : .85F, gold ? .85F : .62F, gold ? .5F : 1, alpha);
				t.addVertex(px, py, pz);
				t.setColorRGBA_F(gold ? 1 : .6F, gold ? .55F : .25F, gold ? .1F : 1, 0);
				t.addVertex(px + (ax * Math.cos(a) + bx * Math.sin(a)) * size * 1.6, py + by * Math.sin(a) * size * 1.6, pz + (az * Math.cos(a) + bz * Math.sin(a)) * size * 1.6);
				t.addVertex(px + (ax * Math.cos(b) + bx * Math.sin(b)) * size * 1.6, py + by * Math.sin(b) * size * 1.6, pz + (az * Math.cos(b) + bz * Math.sin(b)) * size * 1.6);
			}
		}
		t.draw();
		GL11.glShadeModel(GL11.GL_FLAT);
	}
}
