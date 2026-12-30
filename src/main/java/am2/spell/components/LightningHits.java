package am2.spell.components;

import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Whom Lightning Damage hit in this tick, told to the clients at its end: only for the looks. */
public final class LightningHits {
	private static final double TOGETHER = 40.0D;
	private static final List<LightningHits> PENDING = new ArrayList<LightningHits>();

	private final World world;
	private final ItemStack stack;
	private final byte form;
	private final int caster;
	private final double[] origin;
	private final List<double[]> points = new ArrayList<double[]>();
	private double reach;

	private LightningHits(World world, ItemStack stack, byte form, int caster, double[] origin){
		this.world = world;
		this.stack = stack;
		this.form = form;
		this.caster = caster;
		this.origin = origin;
	}

	static void add(World world, ItemStack stack, EntityLivingBase caster, Entity target){
		if (world.isRemote) return;
		byte form = (byte)(StrikeForm.of(stack) | StrikeForm.ARC);
		int id = caster == null ? -1 : caster.getEntityId();
		double[] at = {target.posX, target.boundingBox.minY, target.posZ, 1};
		synchronized (PENDING){
			for (LightningHits hits : PENDING){
				if (hits.world != world || hits.form != form || hits.caster != id) continue;
				double[] first = hits.points.get(0);
				double x = at[0] - first[0], y = at[1] - first[1], z = at[2] - first[2], d = Math.sqrt(x * x + y * y + z * z);
				if (d > TOGETHER) continue;
				hits.points.add(at);
				hits.reach = Math.max(hits.reach, d);
				return;
			}
			LightningHits hits = new LightningHits(world, stack, form, id, caster == null ? null : new double[]{caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ});
			hits.points.add(at);
			PENDING.add(hits);
		}
	}

	/** Called at the end of each server tick. */
	public static void flush(){
		synchronized (PENDING){
			if (PENDING.isEmpty()) return;
			for (LightningHits hits : PENDING){
				double[] at = hits.points.get(0);
				AMNetHandler.INSTANCE.sendLightningImpactToClients(at[0], at[1], at[2], hits.world, hits.stack, hits.points.size(), hits.reach + 1.0D, hits.form, hits.caster, hits.origin, hits.points);
			}
			PENDING.clear();
		}
	}
}
