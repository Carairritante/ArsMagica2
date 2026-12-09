package am2.client.arsenal;

import am2.AMCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;

/**
 * The golden chains of the Arsenal: from small gates around each creature the server holds, link by link to its
 * body. Drawn with the other lights (additive blending).
 */
final class ArsenalChainLights {
	/** Seconds the chains take to reach their prey, and to fade when they let go. */
	private static final double REACH = 0.3D, FADE = 0.4D;
	/** Chains on each creature, for quality 0, 1 and 2. */
	private static final int[] CHAINS = {3, 4, 5};
	/** Blocks between links, and how far away they are still worth drawing one by one. */
	private static final double LINK = 0.3D, LINKS_SEEN = 90.0D;

	private ArsenalChainLights(){}

	private interface Each {
		/** One chain: from its gate to the body, how much of it is out, how bright and how thick. */
		void chain(double x, double y, double z, double toX, double toY, double toZ, double out, double alpha, double size);
	}

	static void lights(Minecraft mc, final ArsenalRenderer.View view, ArsenalRenderer.Show show, double fade){
		if (show.chained == null) return;
		double age = (show.ticks + view.partial - show.chainFrom) / 20.0D, lasts = show.chainTicks / 20.0D;
		if (age >= lasts + FADE) return;
		final double strength = fade * (1.0D - ArsenalScene.smooth((age - lasts) / FADE));
		final Tessellator tess = Tessellator.instance;
		final double spin = show.anim(view.partial) * 2.0D;

		mc.getTextureManager().bindTexture(ArsenalRenderer.GATE);
		tess.startDrawingQuads();
		each(mc, view, show, age, strength, new Each(){
			@Override
			public void chain(double x, double y, double z, double toX, double toY, double toZ, double out, double alpha, double size){
				ArsenalRenderer.disc(tess, view, x, y, z, 0.9D * size, spin, 1.0D, 0.0D, 0.0D, ArsenalRenderer.GOLD, 0.9D * alpha, false, 1);
			}
		});
		tess.draw();

		// a thread of light along each chain, so it reads from far off
		mc.getTextureManager().bindTexture(ArsenalRenderer.STREAK);
		tess.startDrawingQuads();
		each(mc, view, show, age, strength, new Each(){
			@Override
			public void chain(double x, double y, double z, double toX, double toY, double toZ, double out, double alpha, double size){
				double dx = toX - x, dy = toY - y, dz = toZ - z, length = Math.sqrt(dx * dx + dy * dy + dz * dz) * out;
				ArsenalRenderer.streak(tess, view, x + dx * out, y + dy * out, z + dz * out, dx, dy, dz, length * 1.15D, 0.07D * size, ArsenalRenderer.GOLD, 0.6D * alpha);
			}
		});
		tess.draw();

		// the links, each turned a quarter from the one before
		mc.getTextureManager().bindTexture(ArsenalRenderer.WAVE);
		tess.startDrawingQuads();
		each(mc, view, show, age, strength, new Each(){
			@Override
			public void chain(double x, double y, double z, double toX, double toY, double toZ, double out, double alpha, double size){
				double dx = toX - x, dy = toY - y, dz = toZ - z, length = Math.sqrt(dx * dx + dy * dy + dz * dz), spacing = LINK * size;
				if (length < spacing || Math.abs(x - view.cx) + Math.abs(z - view.cz) > LINKS_SEEN) return;
				double[] along = ArsenalScene.unit(dx, dy, dz);
				double[] side = ArsenalScene.unit(along[2], 0.0D, -along[0]);
				double[] other = ArsenalScene.unit(along[1] * side[2] - along[2] * side[1], along[2] * side[0] - along[0] * side[2],
						along[0] * side[1] - along[1] * side[0]);
				int links = (int)(length * out / spacing);
				for (int i = 0; i < links; i++){
					double u = (i + 0.5D) * spacing / length;
					double[] face = i % 2 == 0 ? side : other;
					ArsenalRenderer.disc(tess, view, x + dx * u, y + dy * u, z + dz * u, 0.24D * size, 0.0D, face[0], face[1], face[2],
							i % 2 == 0 ? ArsenalRenderer.GOLD : ArsenalRenderer.PALE, alpha, false, 0);
				}
			}
		});
		tess.draw();
	}

	private static void each(Minecraft mc, ArsenalRenderer.View view, ArsenalRenderer.Show show, double age, double strength, Each what){
		int count = CHAINS[Math.max(0, Math.min(2, AMCore.config.arsenalQuality()))];
		double out = ArsenalScene.smooth(age / REACH);
		for (int id : show.chained){
			Entity held = mc.theWorld.getEntityByID(id);
			if (held == null || held.isDead) continue;
			double x = held.lastTickPosX + (held.posX - held.lastTickPosX) * view.partial;
			double z = held.lastTickPosZ + (held.posZ - held.lastTickPosZ) * view.partial;
			double feet = held.boundingBox.minY;
			double size = Math.max(1.0D, Math.min(3.5D, held.width / 3.0D));
			double spread = held.width * 0.5D + 2.4D * size, reach = held.width * 0.4D;
			for (int i = 0; i < count; i++){
				double a = id * 2.399D + i * Math.PI * 2 / count;
				double cos = Math.cos(a), sin = Math.sin(a);
				// some take the legs, some the chest
				double grip = feet + held.height * (i % 2 == 0 ? 0.65D : 0.35D);
				what.chain(x + cos * spread, feet + 0.08D, z + sin * spread, x + cos * reach, grip, z + sin * reach, out, strength, size);
			}
		}
	}
}
