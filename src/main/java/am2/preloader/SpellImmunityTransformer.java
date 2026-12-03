package am2.preloader;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.util.Arrays;
import java.util.List;

/**
 * Some AM2 Playground effects gather nearby entities and push, change or retarget them directly, without
 * going through SpellHelper or spell damage (Whirlwind, Blood Vortex, Galilean gravity, spell notes, brew
 * pools). Every entity list these classes ask the world for goes through
 * {@code SpellImmunity.filter}, which removes the protected Custom NPCs.
 */
public final class SpellImmunityTransformer {
    private static final List<String> TARGETS = Arrays.asList(
            "airburn.am2playground.utils.helpers.PGMiscHelper",
            "airburn.am2playground.effects.BuffEffectGalilean",
            "airburn.am2playground.entities.EntitySpellNote",
            "airburn.am2playground.entities.EntityBrewPool");

    private SpellImmunityTransformer() {}

    public static boolean isTarget(String transformedName) {
        return TARGETS.contains(transformedName);
    }

    public static byte[] transform(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = false;
        for (Object entry : node.methods) {
            MethodNode method = (MethodNode)entry;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode)instruction;
                // mod classes already name World this way; the method name does not matter
                if (!call.owner.equals("net/minecraft/world/World") || !call.desc.endsWith(")Ljava/util/List;")) continue;
                // one list in, the same list out: stack depth and frames stay as they were
                method.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC, "am2/spell/SpellImmunity",
                        "filter", "(Ljava/util/List;)Ljava/util/List;", false));
                changed = true;
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }
}
