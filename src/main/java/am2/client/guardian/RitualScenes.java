package am2.client.guardian;

import am2.bosses.magic.BossArena;
import am2.bosses.magic.BossRitual;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** The pictures any Guardian can use around its fight: the ritual that calls it, the barrier, and pieces of its armour. */
final class RitualScenes {
	private RitualScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	/** The picture of an item, or null for one that has none in the sheet of items. */
	static IIcon icon(Item item, int damage){
		return item == null || item instanceof ItemBlock ? null : item.getIconFromDamage(damage);
	}

	// ---------------------------------------------------------------- the ritual

	static final class Ritual extends EarthScenes.Scene {
		private final IIcon[] gems;
		private final double[][] anchors;
		private final double reach;
		private int lit;
		private boolean merged, landed;

		/** v as BossRitual sends it: x, y, z, colour, how many, item and damage of each, x, y, z of each anchor, how far the barrier reaches. */
		Ritual(double[] v){
			x = v[0];
			y = v[1];
			z = v[2];
			tint = GuardianDraw.rgb((int)v[3]);
			gems = new IIcon[(int)v[4]];
			for (int i = 0; i < gems.length; i++) gems[i] = icon(Item.getItemById((int)v[5 + i * 2]), (int)v[6 + i * 2]);
			int at = 5 + gems.length * 2;
			anchors = new double[(v.length - at) / 3][];
			reach = v[v.length - 1];
			for (int i = 0; i < anchors.length; i++) anchors[i] = new double[]{v[at + i * 3] + 0.5D, v[at + i * 3 + 1] + 0.62D, v[at + i * 3 + 2] + 0.5D};
			life = (BossRitual.LENGTH + 14) / 20.0D;
		}

		void end(double px, double pz){
			if (Math.hypot(px - x, pz - z) < 2 && age() * 20 < BossRitual.LENGTH) life = -1;
		}

		private double tick(){
			return age() * 20;
		}

		private double since(int anchor){
			return tick() - BossRitual.ANCHOR - anchor * BossRitual.EVERY;
		}

		private double left(){
			return 1 - GuardianShapes.smooth((tick() - BossRitual.LENGTH) / 12.0D);
		}

		/** Where an offering floats: up, around, faster and faster, and into one. */
		private double[] gem(int i){
			double t = tick(), a = i * Math.PI * 2 / gems.length + 0.05D * t + 0.0016D * t * t, r = 1.25D * GuardianShapes.easeOut(t / 14) * (1 - GuardianShapes.easeIn((t - 58) / (BossRitual.MERGE - 58.0D)));
			return new double[]{x + Math.cos(a) * r, y + 0.25D + 2.5D * GuardianShapes.smooth(t / 26) + 0.12D * Math.sin(t * 0.17D + i * 2), z + Math.sin(a) * r};
		}

		/** What they became: it hangs, and falls into the seal. */
		private double[] core(){
			double k = GuardianShapes.easeIn((tick() - BossRitual.LENGTH + 9) / 9.0D);
			return new double[]{x, y + GuardianShapes.lerp(2.75D, 0.1D, k), z};
		}

		@Override
		void tick(World world){
			double t = tick();
			while (lit < anchors.length && since(lit) >= 0){
				double[] a = anchors[lit++];
				for (int i = GuardianBits.many(22); i > 0; i--) GuardianBits.streak(a[0], a[1], a[2], GuardianBits.jitter(3), 3 + GuardianBits.jitter(3), GuardianBits.jitter(3), 0.6D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
			for (int i = 0; i < lit; i++) if (GuardianBits.RANDOM.nextInt(3) == 0 && t < BossRitual.LENGTH) GuardianBits.mote(anchors[i][0], anchors[i][1], anchors[i][2], (x - anchors[i][0]) * 0.6D, 1.4D, (z - anchors[i][2]) * 0.6D, 1.2D, 0.05D, tint);
			if (t > BossRitual.SEAL && t < BossRitual.LENGTH - 6) for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.inward(x, y + 2.75D, z, 5, 0.4D, 0.05D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
			if (!merged && t >= BossRitual.MERGE){
				merged = true;
				EarthEffects.add(new EarthScenes.Shout(x, y + 2.75D, z, tint, 0.55D));
			}
			if (!landed && t >= BossRitual.LENGTH){
				landed = true;
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.7D, tint));
				GuardianBits.burst(world, x, y, z, 0.6D, tint);
				GuardianScreen.hit(x, y + 1, z, 0.6D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40), tint);
			}
		}

		@Override
		void items(Tessellator t, double[] cam, double[][] view){
			if (tick() >= BossRitual.MERGE) return;
			for (int i = 0; i < gems.length; i++){
				double[] p = gem(i);
				if (gems[i] != null) GuardianDraw.icon(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.34D, gems[i]);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double now = tick();
			if (now < BossRitual.MERGE) for (int i = 0; i < gems.length; i++){
				double[] p = gem(i);
				GuardianDraw.colour(t, tint, 0.35D, 0.55D * GuardianShapes.clamp(now / 10));
				GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.75D + 0.1D * Math.sin(now * 0.4D + i), now * 0.03D);
			}else if (now < BossRitual.LENGTH){
				double[] p = core();
				double flash = 1 + 2.2D * Math.max(0, 1 - (now - BossRitual.MERGE) / 5.0D);
				GuardianDraw.colour(t, tint, 0.7D, 1);
				GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 1.7D * flash + 0.15D * Math.sin(now * 1.3D), now * 0.08D);
			}
			for (int i = 0; i < lit; i++){
				double k = GuardianShapes.clamp(since(i) / 7.0D);
				GuardianDraw.colour(t, tint, 0.5D, left());
				GuardianDraw.sprite(t, view, anchors[i][0] - cam[0], anchors[i][1] - cam[1], anchors[i][2] - cam[2], GuardianShapes.lerp(3.0D, 0.9D, GuardianShapes.easeOut(k)), 0);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double now = tick(), a = left();
			t.startDrawingQuads();
			for (int i = 0; i < lit; i++){
				GuardianDraw.colour(t, tint, 0.3D, 0.9D * a);
				GuardianDraw.flat(t, anchors[i][0] - cam[0], y + 0.04D - cam[1], anchors[i][2] - cam[2], 0.95D * GuardianShapes.overshoot(since(i) / 8.0D), now * 0.05D);
			}
			double k = GuardianShapes.overshoot((now - BossRitual.SEAL) / 12.0D);
			if (now > BossRitual.SEAL){
				GuardianDraw.colour(t, tint, 0.2D, 0.95D * a);
				GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 5.6D * k, -now * 0.04D);
				GuardianDraw.colour(t, GuardianDraw.GOLD, 0.2D, 0.8D * a * GuardianShapes.clamp((BossRitual.LENGTH - now) / 6));
				GuardianDraw.flat(t, x - cam[0], y + 2.75D - cam[1], z - cam[2], 1.9D * k, now * 0.09D);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = tick(), a = left(), cx = x - cam[0], cy = y + 0.04D - cam[1], cz = z - cam[2];
			t.startDrawingQuads();
			for (int i = 0; i < lit; i++){
				double s = since(i), out = GuardianShapes.easeOut(s / 8.0D), w = 0.07D + 0.35D * Math.max(0, 1 - s / 8.0D);
				double[] foot = {anchors[i][0] - cam[0], anchors[i][1] - cam[1], anchors[i][2] - cam[2]};
				GuardianDraw.beam(t, foot, new double[]{foot[0], foot[1] + 9 * out, foot[2]}, w, w * 0.5D, tint, 0.45D, 0.9D * a);
				// it runs along the ground to the middle
				double k = GuardianShapes.smooth(s / 10.0D);
				double[] low = {foot[0], cy, foot[2]}, to = {GuardianShapes.lerp(foot[0], cx, k), cy, GuardianShapes.lerp(foot[2], cz, k)};
				GuardianDraw.colour(t, tint, 0.5D, 0.9D * a);
				GuardianDraw.line(t, low, to, 0.06D, 0.06D);
			}
			t.draw();
			if (now > BossRitual.SEAL) GuardianDraw.wall(t, cx, cy, cz, 5.4D, 5.5D, 1.4D, tint, 0.15D, 0.45D * a * GuardianShapes.clamp((now - BossRitual.SEAL) / 10), frame());
			// where the barrier is going to stand
			double k = (now - BossRitual.MERGE) / (BossRitual.LENGTH - BossRitual.MERGE);
			if (k > 0){
				double r = reach * GuardianShapes.smooth(k);
				GuardianDraw.ring(t, cx, cy, cz, Math.max(0, r - 2.5D), r, tint, 0.2D, 0, 0.75D * a);
			}
		}

		@Override
		double dark(){
			return 0.6D * GuardianShapes.clamp((tick() - 20) / 50.0D) * left();
		}
	}

	// ---------------------------------------------------------------- the barrier

	/** Standing stones and a wall of light that shows its cells to whoever comes near. It also holds the player in. */
	static final class Arena extends EarthScenes.Scene {
		private static final double CELL = 0.95D;
		private final double radius, grown;
		private final int stones, parts;
		final int boss;
		private final double[] floor;
		private final GuardianRock.Look[] looks;
		private boolean inside;
		private double closed = -1, touched = -9;

		Arena(World world, int boss, BossArena arena){
			this.boss = boss;
			radius = arena.radius();
			grown = radius / BossArena.RADIUS;
			stones = (int)Math.round(22 * grown);
			parts = stones * 4;
			floor = new double[parts];
			looks = new GuardianRock.Look[stones];
			x = arena.x();
			y = arena.y();
			z = arena.z();
			tint = GuardianDraw.rgb(arena.colour());
			life = 1.0E9D;
			for (int i = 0; i < parts; i++){
				double a = angle(i);
				floor[i] = EarthShow.ground(world, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 8, 8);
			}
			for (int i = 0; i < stones; i++){
				double a = angle(i * parts / stones);
				looks[i] = GuardianRock.stone(world, x + Math.cos(a) * radius, floor[i * parts / stones] + 1, z + Math.sin(a) * radius, i);
			}
		}

		private double angle(int part){
			return Math.PI * 2 * part / parts;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double up(){
			return closed >= 0 ? 0 : GuardianShapes.smooth(age() / 0.8D);
		}

		@Override
		void tick(World world){
			if (closed >= 0) return;
			Entity e = world.getEntityByID(boss);
			boolean open = e instanceof IArenaBoss && !e.isDead && ((EntityLivingBase)e).getHealth() > 0 && ((IArenaBoss)e).getArena().isOpen();
			if (!open){
				boolean dying = e instanceof EntityLivingBase && !e.isDead && ((EntityLivingBase)e).getHealth() <= 0;
				if (dying && EarthEffects.dying(e)) return;
				close();
				return;
			}
			hold();
		}

		/** It breaks like glass, and the stones go back into the ground. */
		private void close(){
			closed = age();
			life = closed + 1.4D;
			for (int i = GuardianBits.many((int)(320 * grown)); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, up = 9 * grown * GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(x + Math.cos(a) * radius, y + up, z + Math.sin(a) * radius, Math.cos(a) * 3 + GuardianBits.jitter(3), 2 + GuardianBits.jitter(3), Math.sin(a) * 3 + GuardianBits.jitter(3), 1.3D, 0.09D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		private void hold(){
			EntityClientPlayerMP p = Minecraft.getMinecraft().thePlayer;
			double dx = p.posX - x, dz = p.posZ - z, d = Math.hypot(dx, dz);
			if (p.capabilities.disableDamage || p.getHealth() <= 0 || d > radius + 3){
				inside = false;
				return;
			}
			if (d <= radius - 0.5D) inside = true;
			if (!inside || d <= radius - 0.5D) return;
			double nx = dx / d, nz = dz / d, out = p.motionX * nx + p.motionZ * nz;
			if (out > 0){
				p.motionX -= nx * out;
				p.motionZ -= nz * out;
			}
			p.moveEntity(-nx * (d - radius + 0.5D), 0, -nz * (d - radius + 0.5D));
			if (out > 0.02D && age() - touched > 0.5D) touched = age();
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < stones; i++){
				double k = closed >= 0 ? 1 - GuardianShapes.easeIn((age() - closed) / 1.2D) : GuardianShapes.overshoot((age() - 0.03D * i) / 0.45D);
				if (k <= 0.01D) continue;
				int part = i * parts / stones;
				double a = angle(part), tall = (3.4D + 3.2D * h(5, i, 1)) * grown;
				double[] m = GuardianShapes.at(x + Math.cos(a) * (radius + 0.4D) - cam[0], floor[part] - 0.2D - tall * (1 - k) - cam[1], z + Math.sin(a) * (radius + 0.4D) - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(a)), 2, 10 * h(5, i, 2) - 2);
				GuardianRock.spike(t, m, (0.62D + 0.25D * h(5, i, 3)) * grown, tall, (h(5, i, 4) - 0.5D) * 0.7D, looks[i], true);
			}
		}

		private void band(Tessellator t, double[] cam, double low, double high, double white, double alpha, double top){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= parts; i++){
				double a = angle(i), px = x + Math.cos(a) * radius - cam[0], pz = z + Math.sin(a) * radius - cam[2], g = floor[i % parts] - cam[1];
				GuardianDraw.colour(t, tint, white, alpha);
				t.addVertex(px, g + low, pz);
				GuardianDraw.colour(t, tint, white, top);
				t.addVertex(px, g + high, pz);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double up = up();
			if (up <= 0) return;
			band(t, cam, -0.4D, 0.12D, 0.6D, 0.9D * up, 0.9D * up);
			band(t, cam, 0.0D, 9.0D * grown * up, 0.1D, 0.32D * up, 0);
			// the cells of the wall near whoever looks
			double eye = Math.atan2(-(z - cam[2]), -(x - cam[0])), far = Math.hypot(x - cam[0], z - cam[2]);
			if (radius - far > 7 || far - radius > 7) return;
			double hit = Math.max(0, 1 - (age() - touched) / 0.5D);
			int middle = (int)Math.round(eye * radius / (CELL * 1.5D)), row0 = (int)Math.round((cam[1] - y) / (CELL * 1.732D));
			t.startDrawingQuads();
			for (int c = middle - 5; c <= middle + 5; c++) for (int r = row0 - 4; r <= row0 + 4; r++){
				double u = c * CELL * 1.5D, v = (r + (c & 1) * 0.5D) * CELL * 1.732D;
				double[] mid = on(u, v, cam);
				double near = 1 - Math.sqrt(mid[0] * mid[0] + mid[1] * mid[1] + mid[2] * mid[2]) / (6.0D + hit);
				if (near <= 0) continue;
				GuardianDraw.colour(t, tint, 0.35D + 0.5D * hit, Math.min(1, near * (1.1D + hit)));
				for (int e = 0; e < 3; e++){
					double a = Math.PI / 3 * e, b = a + Math.PI / 3;
					GuardianDraw.line(t, on(u + Math.cos(a) * CELL, v + Math.sin(a) * CELL, cam), on(u + Math.cos(b) * CELL, v + Math.sin(b) * CELL, cam), 0.03D + 0.03D * hit, 0.03D + 0.03D * hit);
				}
			}
			t.draw();
		}

		private double[] on(double u, double v, double[] cam){
			double a = u / radius;
			return new double[]{x + Math.cos(a) * radius - cam[0], y + v - cam[1], z + Math.sin(a) * radius - cam[2]};
		}
	}

	// ---------------------------------------------------------------- pieces

	/** Pieces of armour that a blow tore off: they fly, tumble, land and sink. */
	static final class Torn extends EarthScenes.Scene {
		private final List<double[]> pieces = new ArrayList<double[]>();
		private final GuardianRock.Look look;

		/** Around the middle of the body. */
		Torn(World world, double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			life = 2.6D;
			look = GuardianRock.stone(world, x, y, z, 1);
			look.r = 0.78F;
			look.g = 0.87F;
			look.b = 1.0F;
		}

		/** m is where it is in the world. Its halves are in the units of m. */
		void piece(World world, double[] m, double hx, double hy, double hz){
			double[] away = GuardianShapes.unit(new double[]{m[3] - x + GuardianBits.jitter(0.3D), 0, m[11] - z + GuardianBits.jitter(0.3D)});
			double v = 3.5D + 3.0D * GuardianBits.RANDOM.nextDouble(), up = 3.5D + 3.5D * GuardianBits.RANDOM.nextDouble();
			double floor = EarthShow.ground(world, m[3] + away[0] * v * 0.8D, y, m[11] + away[2] * v * 0.8D, 2, 12);
			double[] p = new double[21];
			System.arraycopy(m, 0, p, 0, 12);
			p[12] = hx;
			p[13] = hy;
			p[14] = hz;
			p[15] = away[0] * v;
			p[16] = up;
			p[17] = away[2] * v;
			p[18] = floor + 0.15D;
			p[19] = GuardianBits.jitter(420);
			// when it lands
			p[20] = (up + Math.sqrt(Math.max(0, up * up + 40 * (m[7] - p[18])))) / 20.0D;
			pieces.add(p);
			for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.chip(world, look, m[3], m[7], m[11], p[15] * 0.6D + GuardianBits.jitter(3), up * 0.6D + GuardianBits.jitter(3), p[17] * 0.6D + GuardianBits.jitter(3), 1.4D, 0.12D);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double age = age(), size = 1 - GuardianShapes.easeIn((age - 1.7D) / 0.9D);
			if (size <= 0) return;
			for (double[] p : pieces){
				double s = Math.min(age, p[20]);
				double[] m = new double[12];
				System.arraycopy(p, 0, m, 0, 12);
				m[3] = m[7] = m[11] = 0;
				m = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 0, p[19] * s), 2, p[19] * 0.6D * s), m), size);
				m[3] = p[3] + p[15] * s - cam[0];
				m[7] = Math.max(p[18], p[7] + p[16] * s - 10 * s * s) - cam[1];
				m[11] = p[11] + p[17] * s - cam[2];
				GuardianRock.cube(t, m, p[12], p[13], p[14], look, true);
			}
		}
	}
}
