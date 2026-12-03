package am2.entities;

import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class SpellProjectileTest {

	/** The Playground replaces the first constant 1 of onUpdate: it must be the one of the block ray trace. */
	@Test
	public void firstTrueOfOnUpdateIsTheRayTrace() throws Exception {
		ClassNode node = new ClassNode();
		InputStream in = getClass().getResourceAsStream("/am2/entities/EntitySpellProjectile.class");
		assertNotNull(in);
		try {
			new ClassReader(in).accept(node, 0);
		} finally {
			in.close();
		}
		for (Object each : node.methods){
			MethodNode method = (MethodNode)each;
			if (!method.name.equals("onUpdate") && !method.name.equals("func_70071_h_")) continue;
			for (AbstractInsnNode i = method.instructions.getFirst(); i != null; i = i.getNext()){
				if (i.getOpcode() != Opcodes.ICONST_1) continue;
				assertTrue("the first constant 1 is not an argument of a call", i.getNext() instanceof MethodInsnNode);
				String called = ((MethodInsnNode)i.getNext()).name;
				assertTrue(called, called.equals("rayTraceBlocks") || called.equals("func_72901_a"));
				return;
			}
		}
		throw new AssertionError("onUpdate with a constant 1 not found");
	}

	@Test
	public void turnsStraightAtATargetWithinTheTurn(){
		double[] motion = SpellHoming.steer(new double[]{0, 0, 1}, new double[]{3, 0, 3}, Math.toRadians(60), 0.4);
		assertArrayEquals(new double[]{0.4 / Math.sqrt(2), 0, 0.4 / Math.sqrt(2)}, motion, 1.0E-9);
	}

	@Test
	public void turnsNoMoreThanAllowed(){
		double[] motion = SpellHoming.steer(new double[]{0, 0, 2}, new double[]{5, 0, 0}, Math.toRadians(60), 0.4);
		assertArrayEquals(new double[]{0.4 * Math.sin(Math.toRadians(60)), 0, 0.4 * Math.cos(Math.toRadians(60))}, motion, 1.0E-9);
	}

	@Test
	public void reachesATargetFromAnyHeading(){
		double[][] headings = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0.6, 0.2, -0.7}};
		double[][] targets = {{6, 0, 0}, {-4, 2, 5}, {0, -3, -8}, {0, 7, 0}};
		for (double[] heading : headings)
			for (double[] target : targets){
				double[] at = {0, 0, 0};
				double[] motion = heading;
				double closest = Double.MAX_VALUE;
				for (int tick = 0; tick < 60; tick++){
					motion = SpellHoming.steer(motion, new double[]{target[0] - at[0], target[1] - at[1], target[2] - at[2]},
							Math.toRadians(60), 0.4);
					assertEquals(0.4, Math.sqrt(motion[0] * motion[0] + motion[1] * motion[1] + motion[2] * motion[2]), 1.0E-9);
					for (int k = 0; k < 3; k++) at[k] += motion[k];
					double dx = target[0] - at[0], dy = target[1] - at[1], dz = target[2] - at[2];
					closest = Math.min(closest, Math.sqrt(dx * dx + dy * dy + dz * dz));
				}
				assertTrue("missed by " + closest, closest < 0.45);
			}
	}

	@Test
	public void onTheTargetItKeepsFlying(){
		assertArrayEquals(new double[]{0, 0.1, 1}, SpellHoming.steer(new double[]{0, 0.1, 1}, new double[]{0, 0, 0}, 1, 0.4), 0);
	}
}
