package am2.preloader;

import am2.LogHelper;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Soft client integration: Futura replaces the vanilla body render entirely. */
public final class FuturaShrinkTransformer implements Opcodes {
    private FuturaShrinkTransformer() {}

    public static byte[] transform(byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (node.name.equals("com/akashic/futura/client/ViewCamera")) return viewCamera(node, bytes);
        if (!node.name.equals("com/akashic/futura/client/ThirdPersonRenderer")) return bytes;
        for (Object raw : node.methods) {
            MethodNode method = (MethodNode)raw;
            if (!method.name.equals("placement") || (method.access & ACC_STATIC) == 0
                    || !method.desc.equals("(Lnet/minecraft/entity/player/EntityPlayer;DDDFFF[F)V")) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)instruction;
                if (call.owner.equals("am2/utility/RenderUtilities") && call.name.equals("scalePlayerModelMatrix")) return bytes;
            }
            int patched = 0;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != RETURN) continue;
                InsnList hook = new InsnList();
                hook.add(new VarInsnNode(ALOAD, 0));
                hook.add(new VarInsnNode(ALOAD, 10));
                hook.add(new MethodInsnNode(INVOKESTATIC, "am2/utility/RenderUtilities", "scalePlayerModelMatrix",
                        "(Lnet/minecraft/entity/EntityLivingBase;[F)V", false));
                method.instructions.insertBefore(instruction, hook);
                patched++;
            }
            if (patched == 0) break;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            LogHelper.info("Core: Optional Futura3D player shrink placement applied (" + patched + " exits).");
            return writer.toByteArray();
        }
        LogHelper.warn("Core: Optional Futura3D placement signature differs; shrink adapter was not applied.");
        return bytes;
    }

    /**
     * Futura3D lowers the first-person view to its model's eyes, which AM2 already shrank, and AM2 lowers the shrunk
     * camera too: together it ends under the floor. While the local player is shrunk its target becomes NaN, which is
     * how Futura itself says "leave the view alone".
     */
    private static byte[] viewCamera(ClassNode node, byte[] bytes) {
        for (Object raw : node.methods) {
            MethodNode method = (MethodNode)raw;
            if (!method.name.equals("target") || !method.desc.equals("(F)F")) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray())
                if (instruction instanceof MethodInsnNode && ((MethodInsnNode)instruction).name.equals("futuraViewTarget")) return bytes;
            int patched = 0;
            // a call before each return, no new jumps: the stack frames stay as they are
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != FRETURN) continue;
                method.instructions.insertBefore(instruction,
                        new MethodInsnNode(INVOKESTATIC, "am2/utility/RenderUtilities", "futuraViewTarget", "(F)F", false));
                patched++;
            }
            if (patched == 0) break;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            LogHelper.info("Core: Optional Futura3D first-person view yields to AM2 shrink (" + patched + " exits).");
            return writer.toByteArray();
        }
        LogHelper.warn("Core: Optional Futura3D view camera signature differs; shrunk camera adapter was not applied.");
        return bytes;
    }
}
