package com.habi.roleport.modifier;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConcussionFakeBodyContractTest {

    @Test
    void concussionMixinPreservesServerTickAndAvoidsFragileRedirects() throws IOException {
        String src = Files.readString(
                Path.of("src/main/java/com/habi/roleport/mixin/ConcussionFakeBodySyncMixin.java"),
                StandardCharsets.UTF_8);
        String code = src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//.*", "");
        assertTrue(code.contains("method = \"shouldSyncWith\""),
                "ConcussionFakeBodySyncMixin must sync fake body state to all viewers");
        assertTrue(code.contains("method = \"serverTick\""),
                "ConcussionFakeBodySyncMixin must guard InsaneKillerPlayerComponent#serverTick against clearing non-insane concussion fake bodies");
        assertFalse(code.contains("@Redirect"),
                "ConcussionFakeBodySyncMixin must not use @Redirect");
        assertFalse(code.contains("ordinal ="),
                "ConcussionFakeBodySyncMixin must not use brittle ordinal=");
    }

    @Test
    void concussionBodyLifecyclePreservesVanillaOverrideSignaturesAndFlushesSlotsImmediately() throws IOException {
        List<String> activateCalls = new ArrayList<>();
        List<String> deactivateCalls = new ArrayList<>();
        boolean[] foundActivate = {false};
        boolean[] foundDeactivate = {false};

        try (var in = ConcussionFakeBodyContractTest.class.getClassLoader()
                .getResourceAsStream("com/habi/roleport/modifier/PortModifiers.class")) {
            assertNotNull(in, "Missing PortModifiers.class");
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if ("activateConcussionBody".equals(name)
                            && "(Lnet/minecraft/server/level/ServerPlayer;I)V".equals(descriptor)) {
                        foundActivate[0] = true;
                        return recordCalls(activateCalls);
                    }
                    if ("deactivateConcussionBody".equals(name)
                            && "(Lnet/minecraft/server/level/ServerPlayer;)V".equals(descriptor)) {
                        foundDeactivate[0] = true;
                        return recordCalls(deactivateCalls);
                    }
                    return null;
                }

                private MethodVisitor recordCalls(List<String> target) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callName, String callDesc, boolean isInterface) {
                            target.add(owner + "#" + callName);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }

        assertTrue(foundActivate[0], "PortModifiers must preserve exact activateConcussionBody(ServerPlayer, int) signature");
        assertTrue(foundDeactivate[0], "PortModifiers must preserve exact deactivateConcussionBody(ServerPlayer) signature");
        assertTrue(activateCalls.contains("io/wifi/starrailexpress/cca/SRERoleDataPlayerComponent#flushDirtySlots"),
                "activateConcussionBody must flush dirty sparse slots immediately");
        assertTrue(deactivateCalls.contains("io/wifi/starrailexpress/cca/SRERoleDataPlayerComponent#flushDirtySlots"),
                "deactivateConcussionBody must flush dirty sparse slots before CONCUSSION_DOWN removes the player");
    }
}
