package am2.preloader;

import java.io.*;
import java.util.*;
import java.util.jar.*;
import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.junit.Assert.*;

public class SpellImmunityTransformerTest {
    private static final String[] TARGETS = {
            "airburn/am2playground/utils/helpers/PGMiscHelper",
            "airburn/am2playground/effects/BuffEffectGalilean",
            "airburn/am2playground/entities/EntitySpellNote",
            "airburn/am2playground/entities/EntityBrewPool"};

    /** A class with one static method that returns what the given owner answers to an entity query. */
    private static byte[] query(String owner) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, "test/Query", null, "java/lang/Object", null);
        String desc = "(Ljava/lang/Class;)Ljava/util/List;";
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run",
                "(L" + owner + ";)Ljava/util/List;", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, "func_72872_a", desc, false);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(2, 1);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    /** Verifies every method and returns how many world lists are passed through the filter. */
    private static int filtered(byte[] bytes) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        int lists = 0, filters = 0;
        for (Object raw : node.methods) {
            MethodNode method = (MethodNode)raw;
            new Analyzer(new BasicVerifier()).analyze(node.name, method);
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (call.owner.equals("net/minecraft/world/World") && call.desc.endsWith(")Ljava/util/List;")) {
                    lists++;
                    assertEquals("am2/spell/SpellImmunity", ((MethodInsnNode)call.getNext()).owner);
                }
                if (call.owner.equals("am2/spell/SpellImmunity") && call.name.equals("filter")) filters++;
            }
        }
        assertEquals(lists, filters);
        return filters;
    }

    @Test public void filtersEveryEntityListAskedToTheWorld() throws Exception {
        assertEquals(1, filtered(SpellImmunityTransformer.transform(query("net/minecraft/world/World"))));
    }

    @Test public void leavesOtherListsAlone() {
        byte[] other = query("some/other/Registry");
        assertSame(other, SpellImmunityTransformer.transform(other));
        assertFalse(SpellImmunityTransformer.isTarget("airburn.am2playground.spell.components.Nullify"));
        for (String target : TARGETS) assertTrue(SpellImmunityTransformer.isTarget(target.replace('/', '.')));
    }

    @Test public void patchesTheInstalledPlaygroundBinaries() throws Exception {
        String paths = System.getenv("PLAYGROUND_TEST_JARS");
        org.junit.Assume.assumeTrue(paths != null && !paths.isEmpty());
        for (String path : paths.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            for (String target : TARGETS) {
                byte[] original;
                try (JarFile jar = new JarFile(path); InputStream in = jar.getInputStream(jar.getJarEntry(target + ".class"))) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192]; int n;
                    while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                    original = out.toByteArray();
                }
                int count = filtered(SpellImmunityTransformer.transform(original));
                assertTrue(path + " " + target, count > 0);
                System.out.println(new File(path).getName() + " " + target + " listas=" + count);
            }
        }
    }
}
