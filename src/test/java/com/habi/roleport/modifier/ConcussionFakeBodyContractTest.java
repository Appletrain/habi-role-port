package com.habi.roleport.modifier;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConcussionFakeBodyContractTest {

    @Test
    void concussionRulesGuardBothServerTickAndSync() throws IOException {
        String rules = Files.readString(Path.of("src/main/java/com/habi/roleport/role/PortRoleRules.java"));
        assertTrue(rules.contains("KEEP_FAKE_BODY.register(PortModifiers::isConcussionDown)"));
        var guarded = new java.util.HashSet<String>();
        try (var in = getClass().getClassLoader().getResourceAsStream(
                "org/agmas/noellesroles/game/roles/killer/insane_killer/InsaneKillerPlayerComponent.class")) {
            assertNotNull(in);
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                           String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitFieldInsn(int opcode, String owner, String field, String desc) {
                            if (opcode == Opcodes.GETSTATIC && field.equals("KEEP_FAKE_BODY")) guarded.add(name);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        assertEquals(java.util.Set.of("shouldSyncWith", "serverTick"), guarded);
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
