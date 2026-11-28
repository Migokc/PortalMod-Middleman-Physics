package dev.sableprops.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Install cleanup after injection, where other mods' synthetic returns exist. */
public final class SableMixinPlugin implements IMixinConfigPlugin {
    private static final String GUARD = "dev/sableprops/GlacierPoseScopes";
    private static final String SNAPSHOT = "Ldev/sableprops/GlacierPoseScopes$Snapshot;";
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (!mixin.endsWith(".GlacierPoseScopeMixin")) return;
        boolean glacier = node.methods.stream().anyMatch(method -> method.name.contains("glacier$beginOrbitRiderPoseFit"));
        if (!glacier) return; // No Glacier: leave the method completely untouched.
        for (MethodNode method : node.methods) {
            if (!(method.name.equals("func_213298_c") || method.name.equals("canEnterPose"))
                || !method.desc.equals("(Lnet/minecraft/entity/Pose;)Z")) continue;
            wrap(method);
            org.apache.logging.log4j.LogManager.getLogger("SableProps").info("Enabled balanced Glacier pose-query scopes");
            return;
        }
        throw new IllegalStateException("Glacier pose hooks exist but the pose query could not be found");
    }

    private static void wrap(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray())
            if (instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).owner.equals(GUARD)) return;
        int snapshot = method.maxLocals++, error = method.maxLocals++;
        LabelNode start = new LabelNode(), end = new LabelNode(), handler = new LabelNode();
        InsnList enter = new InsnList();
        enter.add(new VarInsnNode(Opcodes.ALOAD, 0));
        enter.add(new VarInsnNode(Opcodes.ALOAD, 1));
        enter.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD, "begin",
            "(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Pose;)" + SNAPSHOT, false));
        enter.add(new VarInsnNode(Opcodes.ASTORE, snapshot));
        enter.add(start);
        method.instructions.insert(enter);
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) method.instructions.insertBefore(instruction, close(snapshot));
        }
        method.instructions.add(end);
        method.instructions.add(handler);
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, error));
        method.instructions.add(close(snapshot));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, error));
        method.instructions.add(new InsnNode(Opcodes.ATHROW));
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        method.maxStack += 2;
    }

    private static InsnList close(int snapshot) {
        InsnList result = new InsnList();
        result.add(new VarInsnNode(Opcodes.ALOAD, snapshot));
        result.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD, "close", "(" + SNAPSHOT + ")V", false));
        return result;
    }
}
