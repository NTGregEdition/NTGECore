package com.ntge.ntgecore.core;

import java.util.logging.Logger;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import net.minecraft.launchwrapper.IClassTransformer;

public class WindowBrandingTransformer implements IClassTransformer {

    private static final Logger LOG = Logger.getLogger("NtgeCore");

    private static final String MINECRAFT = "net.minecraft.client.Minecraft";
    private static final String DISPLAY = "org/lwjgl/opengl/Display";
    private static final String TITLE_LOADER = "com/ntge/ntgecore/window/WindowTitleLoader";
    private static final String ICON_LOADER = "com/ntge/ntgecore/window/WindowIconLoader";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || !MINECRAFT.equals(transformedName)) {
            return basicClass;
        }

        ClassNode classNode = new ClassNode();
        new ClassReader(basicClass).accept(classNode, 0);

        int patched = 0;
        for (MethodNode method : classNode.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() != Opcodes.INVOKESTATIC) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!DISPLAY.equals(call.owner)) {
                    continue;
                }
                if ("setTitle".equals(call.name) && "(Ljava/lang/String;)V".equals(call.desc)) {
                    method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC, TITLE_LOADER,
                            "replace", "(Ljava/lang/String;)Ljava/lang/String;"));
                    patched++;
                } else if ("setIcon".equals(call.name) && "([Ljava/nio/ByteBuffer;)I".equals(call.desc)) {
                    method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC, ICON_LOADER,
                            "replace", "([Ljava/nio/ByteBuffer;)[Ljava/nio/ByteBuffer;"));
                    patched++;
                }
            }
        }

        if (patched == 0) {
            LOG.warning("Minecraft has no Display.setTitle/setIcon calls to patch, the window keeps its default title and icon.");
            return basicClass;
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        classNode.accept(writer);
        return writer.toByteArray();
    }
}
