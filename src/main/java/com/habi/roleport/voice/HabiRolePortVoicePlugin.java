package com.habi.roleport.voice;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import com.habi.roleport.role.component.taotie.SwallowedPlayerComponent;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.init.ModEffects;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Simple Voice Chat 2.6.x integration.
 *
 * <p>语音事件运行在 Simple Voice Chat UDP 音频线程，绝不直接读取服务端非线程安全的
 * {@code ServerLevel.players()}、{@code LivingEntity.activeEffects} 或 CCA 组件；
 * 统一由服务端主线程 tick 发布的只读不可变快照 {@link #SNAPSHOT} 驱动路由决策。</p>
 */
public final class HabiRolePortVoicePlugin implements VoicechatPlugin {
    public record PlayerVoiceState(
            boolean silenced,
            boolean isTaotie,
            UUID swallowedBy,
            ResourceKey<Level> dimension,
            double x,
            double y,
            double z) {}

    public record VoiceSnapshot(
            Map<UUID, PlayerVoiceState> players,
            Map<UUID, Set<UUID>> bellyGroups,
            Set<ResourceKey<Level>> runningDimensions) {
        public static final VoiceSnapshot EMPTY = new VoiceSnapshot(Map.of(), Map.of(), Set.of());
    }

    private static volatile VoiceSnapshot SNAPSHOT = VoiceSnapshot.EMPTY;

    @Override
    public String getPluginId() {
        return HabiRolePort.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        HabiRolePort.LOGGER.info("[habi_role_port] Simple Voice Chat integration initialized");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::handleMicrophone);
        registration.registerEvent(LocationalSoundPacketEvent.class, this::filterLocational);
        registration.registerEvent(StaticSoundPacketEvent.class, this::filterStatic);
        registration.registerEvent(EntitySoundPacketEvent.class, this::filterEntity);
    }

    /** 仅在服务端主线程调用，生成不可变语音路由快照。 */
    public static void refreshSnapshot(MinecraftServer server) {
        if (server == null) {
            SNAPSHOT = VoiceSnapshot.EMPTY;
            return;
        }
        boolean anyNeedSnapshot = false;
        for (ServerLevel level : server.getAllLevels()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game != null && game.isRunning()) {
                anyNeedSnapshot = true;
                break;
            }
            for (ServerPlayer player : level.players()) {
                if (isFullySilencedMainThread(player)) {
                    anyNeedSnapshot = true;
                    break;
                }
            }
            if (anyNeedSnapshot) {
                break;
            }
        }
        if (!anyNeedSnapshot) {
            SNAPSHOT = VoiceSnapshot.EMPTY;
            return;
        }
        Map<UUID, PlayerVoiceState> players = new HashMap<>();
        Map<UUID, Set<UUID>> bellyGroups = new HashMap<>();
        Set<ResourceKey<Level>> runningDimensions = new HashSet<>();

        for (ServerLevel level : server.getAllLevels()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            boolean running = game != null && game.isRunning();
            ResourceKey<Level> dim = level.dimension();
            if (running) {
                runningDimensions.add(dim);
            }
            for (ServerPlayer player : level.players()) {
                boolean silenced = isFullySilencedMainThread(player);
                boolean isTaotie = running && TaotieRole.INSTANCE != null && game.isRole(player, TaotieRole.INSTANCE);
                UUID swallowedBy = null;
                if (running) {
                    SwallowedPlayerComponent swallowed = PortComponents.SWALLOWED.peek(player);
                    if (swallowed != null && swallowed.isSwallowed()) {
                        swallowedBy = swallowed.getSwallowedBy();
                    }
                }
                UUID playerId = player.getUUID();
                players.put(
                        playerId,
                        new PlayerVoiceState(
                                silenced, isTaotie, swallowedBy, dim, player.getX(), player.getY(), player.getZ()));
                if (swallowedBy != null) {
                    bellyGroups.computeIfAbsent(swallowedBy, ignored -> new HashSet<>()).add(playerId);
                }
            }
        }

        Map<UUID, Set<UUID>> frozenGroups = new HashMap<>(bellyGroups.size());
        for (Map.Entry<UUID, Set<UUID>> entry : bellyGroups.entrySet()) {
            frozenGroups.put(entry.getKey(), Set.copyOf(entry.getValue()));
        }
        SNAPSHOT = new VoiceSnapshot(
                Map.copyOf(players), Map.copyOf(frozenGroups), Set.copyOf(runningDimensions));
    }

    public static void clearSnapshot() {
        SNAPSHOT = VoiceSnapshot.EMPTY;
    }

    private static boolean isFullySilencedMainThread(ServerPlayer player) {
        if (SilencedPlayerTracker.isSilenced(player)) {
            return true;
        }
        try {
            return player.hasEffect(ModEffects.VOICE_SILENCE);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private void handleMicrophone(MicrophonePacketEvent event) {
        VoiceSnapshot snap = SNAPSHOT;
        UUID senderId = uuidOf(event.getSenderConnection());
        if (senderId == null) {
            event.cancel();
            return;
        }
        PlayerVoiceState senderState = snap.players().get(senderId);
        if (senderState == null) {
            return;
        }
        if (senderState.silenced()) {
            event.cancel();
            return;
        }
        if (!snap.runningDimensions().contains(senderState.dimension())) {
            return;
        }

        VoicechatServerApi api = event.getVoicechat();
        if (senderState.isTaotie()) {
            // 饕餮保留外界广播（腹中接收者在 mustBlock 中屏蔽，由下面单次投递以避免双倍回声）。
            Set<UUID> group = snap.bellyGroups().get(senderId);
            if (group != null) {
                for (UUID memberId : group) {
                    sendTo(api, event, snap, memberId);
                }
            }
            return;
        }

        UUID ownerId = senderState.swallowedBy();
        if (ownerId == null) {
            return;
        }

        // 被吞噬者取消外部默认广播，仅单次投递给所属饕餮和同一腹中成员。
        event.cancel();
        sendTo(api, event, snap, ownerId);
        Set<UUID> group = snap.bellyGroups().get(ownerId);
        if (group != null) {
            for (UUID memberId : group) {
                if (!memberId.equals(senderId)) {
                    sendTo(api, event, snap, memberId);
                }
            }
        }
    }

    private void filterLocational(LocationalSoundPacketEvent event) {
        if (mustBlock(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    private void filterStatic(StaticSoundPacketEvent event) {
        if (mustBlock(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    private void filterEntity(EntitySoundPacketEvent event) {
        if (mustBlock(event.getSenderConnection(), event.getReceiverConnection())) {
            event.cancel();
        }
    }

    private static boolean mustBlock(VoicechatConnection senderConnection, VoicechatConnection receiverConnection) {
        UUID senderId = uuidOf(senderConnection);
        UUID receiverId = uuidOf(receiverConnection);
        if (senderId == null || receiverId == null) {
            return false;
        }
        return shouldBlock(SNAPSHOT, senderId, receiverId);
    }

    /** 纯函数语音隔离判据（不接触 MC 实体/世界，可独立单测）。 */
    public static boolean shouldBlock(VoiceSnapshot snap, UUID senderId, UUID receiverId) {
        if (snap == null || senderId == null || receiverId == null) {
            return false;
        }
        PlayerVoiceState sender = snap.players().get(senderId);
        PlayerVoiceState receiver = snap.players().get(receiverId);
        if (sender == null || receiver == null) {
            return false;
        }
        if (sender.silenced() || receiver.silenced()) {
            return true;
        }
        if (!snap.runningDimensions().contains(sender.dimension())
                || !sender.dimension().equals(receiver.dimension())) {
            return false;
        }
        if (sender.isTaotie()) {
            // 腹中成员通过 handleMicrophone 的单次 sendTo 接收所属饕餮语音；
            // 拦截默认广播对全部腹中成员的投递，消除双倍回声与多饕餮串音。
            return receiver.swallowedBy() != null;
        }
        if (sender.swallowedBy() != null) {
            UUID owner = sender.swallowedBy();
            if (receiver.isTaotie()) {
                return !owner.equals(receiverId);
            }
            return !owner.equals(receiver.swallowedBy());
        }
        return receiver.swallowedBy() != null;
    }

    private static UUID uuidOf(VoicechatConnection connection) {
        if (connection == null || connection.getPlayer() == null) {
            return null;
        }
        return connection.getPlayer().getUuid();
    }

    private static void sendTo(
            VoicechatServerApi api, MicrophonePacketEvent event, VoiceSnapshot snap, UUID receiverId) {
        if (api == null || receiverId == null) {
            return;
        }
        PlayerVoiceState receiver = snap.players().get(receiverId);
        if (receiver == null || receiver.silenced()) {
            return;
        }
        VoicechatConnection connection = api.getConnectionOf(receiverId);
        if (connection == null || !connection.isInstalled() || !connection.isConnected()) {
            return;
        }
        api.sendLocationalSoundPacketTo(
                connection,
                event.getPacket()
                        .locationalSoundPacketBuilder()
                        .position(api.createPosition(receiver.x(), receiver.y(), receiver.z()))
                        .distance((float) api.getVoiceChatDistance())
                        .build());
    }
}
