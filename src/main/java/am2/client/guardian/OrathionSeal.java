package am2.client.guardian;

import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.client.OrathionSounds;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.World;

/** Camera-facing heraldry in the gap beyond the shoulders. Never draw across the face or the floor.
 * The sound cue survives reduced graphics and does not depend on a render callback. */
final class OrathionSeal extends OrathionScenes.Warning {
	// Stroke endpoints in a 20 x 20 square. Vortex, slash, crown, grasp, gate, closed eye.
	private static final int[][] GLYPHS = {
		{-9,7,9,7, 9,7,-6,3, -6,3,6,2, 6,2,-3,-2, -3,-2,3,-3, 3,-3,-2,-9},
		{-9,-9,9,9, -6,-9,9,6, -8,0,-8,8, -8,8,0,8, 0,-8,8,-8, 8,-8,8,0},
		{-9,5,-6,-5, -6,-5,6,-5, 6,-5,9,5, 9,5,4,0, 4,0,0,9, 0,9,-4,0, -4,0,-9,5, -5,-8,5,-8},
		{-6,0,-6,6, -2,0,-2,9, 2,0,2,8, 6,0,6,5, -6,0,-9,2, -9,2,-3,-8, -3,-8,4,-8, 4,-8,6,0},
		{-8,-8,-8,3, -8,3,0,10, 0,10,8,3, 8,3,8,-8, -4,-8,-4,1, -4,1,0,5, 0,5,4,1, 4,1,4,-8},
		{-10,0,0,6, 0,6,10,0, 10,0,0,-6, 0,-6,-10,0, 0,-3,0,3, -4,10,4,10, -4,-10,4,-10}
	};
	private static final int[] SOUND_TICKS = {5, 35, 14, 12, 33, 3};
	private final int id;
	private final String cue;
	private boolean played;
	private double cx, cy, cz;

	OrathionSeal(int id, String cue) {
		this.id = id;
		this.cue = cue;
		life = 2.2;
	}

	@Override
	void tick(World world) {
		if (!played && age() * 20 + 1e-6 >= SOUND_TICKS[id]) {
			played = true;
			OrathionSounds.scene("impact." + cue, .45F, 1);
		}
	}

	private boolean place(double[] cam) {
		EntityOrathion boss = OrathionEffects.boss();
		if (boss == null || boss.getFightPhase() == 0 || GuardianBits.many(1) == 0) return false;
		cx = boss.posX - cam[0];
		cy = boss.posY + 113 - cam[1];
		cz = boss.posZ - 26 - cam[2];
		return true;
	}

	private void vertex(Tessellator t, double[][] v, double x, double y) {
		t.addVertex(cx + v[0][0]*x + v[1][0]*y, cy + v[0][1]*x + v[1][1]*y, cz + v[0][2]*x + v[1][2]*y);
	}

	private void stroke(Tessellator t, double[][] v, double x, double y, double u, double w, double half) {
		double scale = half / Math.max(.001, Math.hypot(u-x, w-y));
		double a = (w-y)*scale, b = (x-u)*scale;
		vertex(t, v, x+a, y+b);
		vertex(t, v, u+a, w+b);
		vertex(t, v, u-a, w-b);
		vertex(t, v, x-a, y-b);
	}

	@Override
	void lights(Tessellator t, double[] cam, double[][] v) {
		if (!place(cam)) return;
		double time = age(), k = GuardianShapes.hold(time / life, .17, .27);
		if (k <= 0) return;
		double radius = 66 + 6*k, turn = time * .62;
		int n = GuardianBits.many(12) < 12 ? 36 : 72;
		t.startDrawingQuads();
		for (int i = 0; i < n; i++) {
			double a = turn + i * 2*Math.PI/n, b = a + 1.84*Math.PI/n;
			GuardianDraw.colour(t, OrathionEffects.VIOLET, .18, .58*k);
			stroke(t, v, radius*Math.cos(a), radius*Math.sin(a), radius*Math.cos(b), radius*Math.sin(b), .48);
			if (i % (n/12) == 0) {
				GuardianDraw.colour(t, OrathionEffects.GOLD, .34, .86*k);
				stroke(t, v, (radius-3)*Math.cos(a), (radius-3)*Math.sin(a),
						(radius+6)*Math.cos(a), (radius+6)*Math.sin(a), .73);
			}
		}
		int[] strokes = GLYPHS[id];
		for (int side = -1; side <= 1; side += 2) {
			double x = side * radius;
			for (int layer = 0; layer < 2; layer++) {
				GuardianDraw.colour(t, OrathionEffects.GOLD, layer == 0 ? 0 : .58, k*(layer == 0 ? .26 : .94));
				for (int j = 0; j < strokes.length; j += 4)
					stroke(t, v, x+k*strokes[j], k*strokes[j+1], x+k*strokes[j+2], k*strokes[j+3], layer == 0 ? 1.38 : .56);
			}
		}
		t.draw();
	}

	@Override
	void stars(Tessellator t, double[] cam, double[][] v) {
		if (!place(cam)) return;
		double time = age(), k = GuardianShapes.hold(time/life, .17, .27);
		GuardianDraw.colour(t, OrathionEffects.GOLD, .27, .55*k);
		int n = GuardianBits.many(12);
		for (int i = 0; i < n; i++) {
			double a = time*.62 + i*2*Math.PI/n, x = Math.cos(a)*78, y = Math.sin(a)*78;
			GuardianDraw.sprite(t, v, cx + v[0][0]*x + v[1][0]*y, cy + v[0][1]*x + v[1][1]*y,
					cz + v[0][2]*x + v[1][2]*y, k*(3+.9*Math.sin(5*time+i)), a);
		}
	}
}
