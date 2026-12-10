package com.habi.roleport.voice;

import com.habi.roleport.voice.HabiRolePortVoicePlugin.PlayerVoiceState;
import com.habi.roleport.voice.HabiRolePortVoicePlugin.VoiceSnapshot;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceRoutingTest {
    private static final ResourceKey<Level> RUNNING_DIM = ResourceKey.create(
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("minecraft", "dimension")),
            ResourceLocation.fromNamespaceAndPath("habi_role_port", "running"));
    private static final ResourceKey<Level> LOBBY_DIM = ResourceKey.create(
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("minecraft", "dimension")),
            ResourceLocation.fromNamespaceAndPath("habi_role_port", "lobby"));

    @Test
    void blocksSilencedPlayersAndAllowsNormalNonRunningVoice() {
        UUID silenced = UUID.randomUUID();
        UUID normal = UUID.randomUUID();
        UUID anotherLobby = UUID.randomUUID();

        VoiceSnapshot snap = new VoiceSnapshot(
                Map.of(
                        silenced, new PlayerVoiceState(true, false, null, RUNNING_DIM, 0, 64, 0),
                        normal, new PlayerVoiceState(false, false, null, RUNNING_DIM, 1, 64, 0),
                        anotherLobby, new PlayerVoiceState(false, false, silenced, LOBBY_DIM, 2, 64, 0)
                ),
                Map.of(),
                Set.of(RUNNING_DIM));

        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, silenced, normal));
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, normal, silenced));
        assertFalse(HabiRolePortVoicePlugin.shouldBlock(snap, normal, anotherLobby));
    }

    @Test
    void enforcesTaotieBellyIsolationWithoutCrossTalkOrDoubleEcho() {
        UUID taotie1 = UUID.randomUUID();
        UUID taotie2 = UUID.randomUUID();
        UUID swallowed1a = UUID.randomUUID();
        UUID swallowed1b = UUID.randomUUID();
        UUID swallowed2 = UUID.randomUUID();
        UUID outsider = UUID.randomUUID();

        VoiceSnapshot snap = new VoiceSnapshot(
                Map.of(
                        taotie1, new PlayerVoiceState(false, true, null, RUNNING_DIM, 0, 64, 0),
                        taotie2, new PlayerVoiceState(false, true, null, RUNNING_DIM, 5, 64, 0),
                        swallowed1a, new PlayerVoiceState(false, false, taotie1, RUNNING_DIM, 0, 64, 0),
                        swallowed1b, new PlayerVoiceState(false, false, taotie1, RUNNING_DIM, 0, 64, 0),
                        swallowed2, new PlayerVoiceState(false, false, taotie2, RUNNING_DIM, 5, 64, 0),
                        outsider, new PlayerVoiceState(false, false, null, RUNNING_DIM, 2, 64, 0)
                ),
                Map.of(
                        taotie1, Set.of(swallowed1a, swallowed1b),
                        taotie2, Set.of(swallowed2)
                ),
                Set.of(RUNNING_DIM));

        // Same belly communicates cleanly
        assertFalse(HabiRolePortVoicePlugin.shouldBlock(snap, swallowed1a, swallowed1b));
        assertFalse(HabiRolePortVoicePlugin.shouldBlock(snap, swallowed1a, taotie1));

        // Taotie default broadcast is blocked toward all swallowed players (single sendTo avoids double echo)
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, taotie1, swallowed1a));
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, taotie1, swallowed2));
        // Taotie -> outsider stays audible
        assertFalse(HabiRolePortVoicePlugin.shouldBlock(snap, taotie1, outsider));

        // Different Taotie bellies cannot hear each other
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, swallowed1a, swallowed2));
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, swallowed1a, taotie2));

        // Outsiders and swallowed cannot hear each other
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, swallowed1a, outsider));
        assertTrue(HabiRolePortVoicePlugin.shouldBlock(snap, outsider, swallowed1a));
    }
}
