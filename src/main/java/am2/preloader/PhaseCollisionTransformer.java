package am2.preloader;

import cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Passes the result of World.getCollidingBoundingBoxes through the wall passing filter. */
public final class PhaseCollisionTransformer {
	private PhaseCollisionTransformer(){
	}

	public static byte[] transform(byte[] bytes){
		ClassNode node = new ClassNode();
		new ClassReader(bytes).accept(node, 0);
		boolean raw = !node.name.startsWith("net/minecraft/");
		for (Object entry : node.methods){
			MethodNode method = (MethodNode)entry;
			String name = raw ? FMLDeobfuscatingRemapper.INSTANCE.mapMethodName(node.name, method.name, method.desc) : method.name;
			String desc = raw ? FMLDeobfuscatingRemapper.INSTANCE.mapMethodDesc(method.desc) : method.desc;
			if (!(name.equals("getCollidingBoundingBoxes") || name.equals("func_72945_a"))
					|| !desc.equals("(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;")) continue;
			for (AbstractInsnNode instruction : method.instructions.toArray()){
				if (instruction.getOpcode() != Opcodes.ARETURN) continue;
				InsnList hook = new InsnList();
				hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
				hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
				hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "am2/spell/phase/Phasing", "filter",
						"(Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;", false));
				method.instructions.insertBefore(instruction, hook);
			}
			ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
			node.accept(writer);
			return writer.toByteArray();
		}
		return bytes;
	}
}
