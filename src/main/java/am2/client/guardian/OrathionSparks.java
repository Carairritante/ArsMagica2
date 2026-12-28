package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;

/** Twelve chips from the outside of a grounded fist. Keep the jumpable wave clear. */
final class OrathionSparks extends OrathionScenes.Warning {
	OrathionSparks(double x, double y, double z) {
		this.x=x;
		this.y=y;
		this.z=z;
		life=.76;
	}

	@Override
	void stars(Tessellator t, double[] cam, double[][] v) {
		int count = GuardianBits.many(12);
		double u = GuardianShapes.clamp(age()/life);
		GuardianDraw.colour(t, OrathionEffects.GOLD, 1-u, .74 * (1-u*u));
		for (int i=0; i<count; i++) {
			double a = i*2*Math.PI/count, r=6.5 + u*(4+i%3);
			double h = .4 + (14+i%5)*u*(1-u);
			GuardianDraw.sprite(t, v, x+r*Math.cos(a)-cam[0], y+h-cam[1], z+r*Math.sin(a)-cam[2],
					.82*(1-u), a+u*4);
		}
	}
}
