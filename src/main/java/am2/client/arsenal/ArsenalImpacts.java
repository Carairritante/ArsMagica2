package am2.client.arsenal;

import am2.AMCore;
import am2.client.arsenal.ArsenalRenderer.Show;
import am2.client.arsenal.ArsenalRenderer.View;
import am2.client.arsenal.ArsenalScene.Gate;
import am2.client.arsenal.ArsenalScene.Shot;
import am2.spell.arsenal.ArsenalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;

/**
 * What a landed sword of the Arsenal does: it strikes with its element (fire, ice or lightning), and the ones left in
 * the ground come apart into golden dust. Only light, worked out from the show's clock: no particles and no entities.
 * Drawn with the other lights (additive blending).
 */
final class ArsenalImpacts {
	private static final double[] FLAME = {255, 130, 35}, EMBER = {255, 55, 10}, FROST = {140, 215, 255}, RIME = {220, 245, 255},
			BOLT = {175, 140, 255}, CORE = {240, 232, 255};
	/** Motes of dust per sword and of flame per fire impact, for quality 0, 1 and 2. */
	private static final int[] MOTES = {4, 7, 11}, FLAMES = {4, 7, 10};
	/** How much of a stuck sword shows above the ground. */
	private static final double SHOWING = ArsenalScene.LENGTH - 1.3D;

	private ArsenalImpacts(){}

	private interface Each {
		void shot(Shot shot, int element, int seed, double passed);
	}

	static void lights(Minecraft mc, final ArsenalRenderer.View view, final ArsenalRenderer.Show show, final double t, final double fade){
		final Tessellator tess = Tessellator.instance;
		final int quality = Math.max(0, Math.min(2, AMCore.config.arsenalQuality()));

		// flames: a burst, then a little fire that stays at the foot of the sword
		mc.getTextureManager().bindTexture(ArsenalRenderer.GLOW);
		tess.startDrawingQuads();
		each(show, t, new Each(){
			@Override
			public void shot(Shot shot, int element, int seed, double passed){
				if (element != ArsenalRules.FIRE) return;
				double x = show.wx(shot.tx, shot.tz), y = show.oy + shot.ty, z = show.wz(shot.tx, shot.tz);
				if (passed < 0.7D){
					double q = passed / 0.7D;
					for (int i = 0; i < FLAMES[quality]; i++){
						double a = random(seed, i) * Math.PI * 2, r = (0.3D + 1.6D * random(seed, i + 31)) * (0.4D + q);
						ArsenalRenderer.billboard(tess, view, x + Math.cos(a) * r, y + 0.3D + passed * (2.0D + 4.5D * random(seed, i + 57)), z + Math.sin(a) * r,
								2.4D * (1 - q) + 0.5D, i % 2 == 0 ? FLAME : EMBER, 0.85D * (1 - q) * fade);
					}
				}
				double left = standing(show, shot, t);
				if (left <= 0) return;
				for (int i = 0; i < 2; i++){
					double flicker = 0.7D + 0.3D * Math.sin(passed * (17 + 6 * i) + seed);
					ArsenalRenderer.billboard(tess, view, x, y + 0.35D + 0.55D * i, z, (1.7D - 0.5D * i) * flicker, i == 0 ? EMBER : FLAME, 0.6D * left * fade);
				}
			}
		});
		tess.draw();

		// ice: crystals that burst out of the ground and stay with the sword; lightning: a bolt from above, then sparks
		mc.getTextureManager().bindTexture(ArsenalRenderer.STREAK);
		tess.startDrawingQuads();
		each(show, t, new Each(){
			@Override
			public void shot(Shot shot, int element, int seed, double passed){
				double x = show.wx(shot.tx, shot.tz), y = show.oy + shot.ty, z = show.wz(shot.tx, shot.tz);
				if (element == ArsenalRules.ICE){
					double left = shot.ground ? standing(show, shot, t) : 1.0D - ArsenalScene.smooth((passed - 0.2D) / 0.35D);
					if (left <= 0) return;
					double grown = ArsenalScene.smooth(passed / 0.14D);
					// when the field is full of them, half of the crystals say the same
					for (int i = 0; i < 6; i += passed > 1.5D ? 2 : 1){
						double a = (i + 0.6D * random(seed, i)) * Math.PI / 3, lean = 0.5D + 0.5D * random(seed, i + 7);
						double length = (1.5D + 1.8D * random(seed, i + 13)) * grown;
						double[] up = ArsenalScene.unit(Math.cos(a) * lean, 1.0D, Math.sin(a) * lean);
						ArsenalRenderer.streak(tess, view, x + up[0] * length, y + up[1] * length, z + up[2] * length, up[0], up[1], up[2], length, 0.28D,
								i % 2 == 0 ? FROST : RIME, 0.9D * left * fade);
					}
				}else if (element == ArsenalRules.LIGHTNING){
					if (passed < 0.28D){
						double strength = (1.0D - passed / 0.28D) * fade;
						// the path jumps a few times while it lasts
						int jump = seed + 101 * (int)(passed / 0.07D);
						arc(tess, view, x + (random(jump, 1) - 0.5D) * 4, y + 15.0D, z + (random(jump, 2) - 0.5D) * 4, x, y, z, 7, 1.3D, jump, strength);
					}
					if (!shot.ground || standing(show, shot, t) <= 0) return;
					int spark = (int)(passed / 0.09D);
					if (random(seed, spark) > 0.22D) return;
					double a = random(seed, spark + 3) * Math.PI * 2, h = 0.4D + 2.8D * random(seed, spark + 5);
					double bx = x - wx(show, shot) * h, by = y - shot.dy * h, bz = z - wz(show, shot) * h;
					arc(tess, view, bx, by, bz, bx + Math.cos(a) * 1.5D, by - 0.6D, bz + Math.sin(a) * 1.5D, 3, 0.45D, seed + spark, 0.8D * fade);
				}
			}
		});
		tess.draw();

		// frost spreading on the ground
		mc.getTextureManager().bindTexture(ArsenalRenderer.WAVE);
		tess.startDrawingQuads();
		each(show, t, new Each(){
			@Override
			public void shot(Shot shot, int element, int seed, double passed){
				if (element != ArsenalRules.ICE || !shot.ground) return;
				double left = standing(show, shot, t);
				if (left <= 0) return;
				ArsenalRenderer.disc(tess, view, show.wx(shot.tx, shot.tz), show.oy + shot.ty + 0.06D, show.wz(shot.tx, shot.tz),
						1.0D + 2.0D * ArsenalScene.smooth(passed / 0.5D), seed, 1.0D, 0.0D, 0.0D, FROST, 0.5D * left * fade, false, 1);
			}
		});
		tess.draw();

		// the golden dust a stuck sword comes apart into, the hilt first
		mc.getTextureManager().bindTexture(ArsenalRenderer.STAR);
		tess.startDrawingQuads();
		each(show, t, new Each(){
			@Override
			public void shot(Shot shot, int element, int seed, double passed){
				if (!shot.ground || show.burst) return;
				double since = t - show.gone(shot) + ArsenalScene.DUST;
				if (since <= 0) return;
				for (int i = 0; i < MOTES[quality]; i++){
					double along = (i + random(seed, i)) / MOTES[quality];
					double age = since - (1.0D - along) * 0.35D, life = ArsenalScene.DUST - 0.35D;
					if (age <= 0 || age >= life) continue;
					double h = SHOWING * along, a = random(seed, i + 41) * Math.PI * 2, drift = age * (0.5D + 1.4D * random(seed, i + 43));
					ArsenalRenderer.billboard(tess, view, show.wx(shot.tx, shot.tz) - wx(show, shot) * h + Math.cos(a) * drift,
							show.oy + shot.ty - shot.dy * h + age * (0.8D + 2.2D * random(seed, i + 47)),
							show.wz(shot.tx, shot.tz) - wz(show, shot) * h + Math.sin(a) * drift,
							1.1D - 0.7D * age / life, i % 3 == 0 ? ArsenalRenderer.PALE : ArsenalRenderer.GOLD, (1.0D - age / life) * fade);
				}
			}
		});
		tess.draw();
	}

	/** The swords left in the ground going off, one after the other as the wave of the blow passes: a flash, sparks and a ring in each one's colour. */
	static void bursts(Minecraft mc, View view, Show show, double t, double fade){
		if (!show.burst || t < (show.quick ? ArsenalScene.QUICK_BURST : ArsenalScene.IMPACT)) return;
		int quality = Math.max(0, Math.min(2, AMCore.config.arsenalQuality()));
		Tessellator tess = Tessellator.instance;
		net.minecraft.util.ResourceLocation[] textures = {ArsenalRenderer.STAR, ArsenalRenderer.GLOW, ArsenalRenderer.STREAK, ArsenalRenderer.WAVE};
		for (int pass = 0; pass < 4; pass++){
			mc.getTextureManager().bindTexture(textures[pass]);
			tess.startDrawingQuads();
			for (int g = 0; g < show.scene.gates.size(); g++){
				Gate gate = show.scene.gates.get(g);
				if (gate.sword < 0 || gate.sword >= show.tint.length || !show.uses(gate)) continue;
				for (int i = 0; i < gate.shots.size(); i++){
					Shot shot = gate.shots.get(i);
					if (!shot.resolved || !shot.ground || shot.t > t) continue;
					double q = (t - show.gone(shot)) / 0.75D;
					if (q < 0 || q >= 1) continue;
					double x = show.wx(shot.tx, shot.tz), y = show.oy + shot.ty, z = show.wz(shot.tx, shot.tz), left = (1 - q) * (1 - q) * fade, out = 1 - (1 - q) * (1 - q);
					double[] tint = show.tint[gate.sword];
					int seed = g * 31 + i * 7;
					if (pass == 0) ArsenalRenderer.billboard(tess, view, x, y + 1.6D, z, 3.0D + 9.0D * out, ArsenalRenderer.PALE, left);
					else if (pass == 1){
						ArsenalRenderer.billboard(tess, view, x, y + 1.8D, z, 4.0D + 8.0D * out, tint, 0.85D * left);
						ArsenalRenderer.billboard(tess, view, x, y + 1.2D + 3.0D * q, z, 3.0D + 6.0D * out, FLAME, 0.55D * left);
					}else if (pass == 2)
						for (int k = 0; k < 3 + 2 * quality; k++){
							double a = random(seed, k) * Math.PI * 2, up = 0.35D + 1.1D * random(seed, k + 9), speed = 6.0D + 7.0D * random(seed, k + 17);
							double[] way = ArsenalScene.unit(Math.cos(a), up, Math.sin(a));
							ArsenalRenderer.streak(tess, view, x + way[0] * speed * out, y + 1.0D + way[1] * speed * out - 5.0D * q * q, z + way[2] * speed * out, way[0], way[1] - q, way[2],
									2.6D * (1 - q) + 0.4D, 0.22D, k % 2 == 0 ? ArsenalRenderer.PALE : tint, left);
						}
					else ArsenalRenderer.disc(tess, view, x, y + 0.1D, z, 1.0D + 6.0D * out, 0, 1, 0, 0, tint, 0.8D * left, false, 1);
				}
			}
			tess.draw();
		}
	}

	/** Every sword that has landed and whose effects may still be seen. */
	private static void each(ArsenalRenderer.Show show, double t, Each what){
		for (int g = 0; g < show.scene.gates.size(); g++){
			Gate gate = show.scene.gates.get(g);
			if (gate.sword < 0 || gate.sword >= show.element.length || !show.uses(gate)) continue;
			for (int s = 0; s < gate.shots.size(); s++){
				Shot shot = gate.shots.get(s);
				if (shot.t > t) break;
				if (!shot.resolved) continue;
				double passed = t - shot.arrive;
				if (passed < 0 || (shot.ground ? t >= show.gone(shot) : passed >= 1.0D)) continue;
				what.shot(shot, show.element[gate.sword], g * 31 + s, passed);
			}
		}
	}

	/** How much of what stays with a stuck sword is left: nothing for one that hit a creature. */
	private static double standing(ArsenalRenderer.Show show, Shot shot, double t){
		if (!shot.ground) return 0.0D;
		if (show.burst) return t < show.gone(shot) ? 1.0D : 0.0D;
		return 1.0D - ArsenalScene.smooth((t - show.gone(shot) + ArsenalScene.DUST) / (ArsenalScene.DUST * 0.8D));
	}

	/** A jagged bolt from one point to another. */
	private static void arc(Tessellator tess, ArsenalRenderer.View view, double x, double y, double z, double toX, double toY, double toZ, int pieces,
			double spread, int seed, double alpha){
		double ax = x, ay = y, az = z;
		for (int i = 1; i <= pieces; i++){
			double u = i / (double)pieces, wild = i == pieces ? 0.0D : spread;
			double bx = x + (toX - x) * u + (random(seed, i * 3) - 0.5D) * 2 * wild;
			double by = y + (toY - y) * u + (random(seed, i * 3 + 1) - 0.5D) * wild;
			double bz = z + (toZ - z) * u + (random(seed, i * 3 + 2) - 0.5D) * 2 * wild;
			double dx = bx - ax, dy = by - ay, dz = bz - az, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
			// longer than the piece: the ends of the streak fade out and would leave gaps
			ArsenalRenderer.streak(tess, view, bx, by, bz, dx, dy, dz, length * 1.3D, 0.3D, BOLT, alpha);
			ArsenalRenderer.streak(tess, view, bx, by, bz, dx, dy, dz, length * 1.15D, 0.1D, CORE, alpha);
			ax = bx;
			ay = by;
			az = bz;
		}
	}

	private static double wx(ArsenalRenderer.Show show, Shot shot){
		return ArsenalRenderer.wx(show, shot.dx, shot.dz);
	}

	private static double wz(ArsenalRenderer.Show show, Shot shot){
		return ArsenalRenderer.wz(show, shot.dx, shot.dz);
	}

	/** The same number in 0..1 for the same two, every frame. */
	private static double random(int seed, int i){
		long h = seed * 73856093L ^ i * 83492791L;
		h ^= h >>> 13;
		h *= 0x5bd1e995L;
		h ^= h >>> 15;
		return (h & 0xFFFF) / 65536.0D;
	}
}
