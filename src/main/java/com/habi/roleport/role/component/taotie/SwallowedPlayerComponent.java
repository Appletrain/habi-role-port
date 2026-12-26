package com.habi.roleport.role.component.taotie;

import io.wifi.starrailexpress.api.SwallowEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.api.role.RoleVoiceService;
import io.wifi.starrailexpress.contract.match.RoundTime;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 被饕餮吞噬状态：同步给本人供客户端屏蔽聊天/视角/高亮使用。 */
public class SwallowedPlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int DIGESTION_TIME = RoundTime.ticks(3, 0);
    public static final int COUNTDOWN_NOTICE_TICKS = RoundTime.ticks(0, 30);

    /** 服务端权威的被吞噬玩家集合，供语音死亡频道过滤（WorldInteractionRules）安全查询。 */
    private static final Set<UUID> ACTIVE_SWALLOWED_IDS = ConcurrentHashMap.newKeySet();

    private final Player player;
    private boolean isSwallowed;
    private UUID swallowedBy;
    private int swallowedTicks;
    private boolean hasBeenDigested;

    public SwallowedPlayerComponent(Player player) {
        this.player = player;
    }

    public static boolean isSwallowedById(UUID playerId) {
        return playerId != null && ACTIVE_SWALLOWED_IDS.contains(playerId);
    }

    public static void clearSwallowedTracking(UUID playerId) {
        if (playerId != null) {
            ACTIVE_SWALLOWED_IDS.remove(playerId);
        }
    }

    public static void clearAllSwallowedTracking() {
        ACTIVE_SWALLOWED_IDS.clear();
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        isSwallowed = false;
        swallowedBy = null;
        swallowedTicks = 0;
        hasBeenDigested = false;
        syncServerTracking();
        sync();
    }

    @Override
    public void clear() {
        if (isSwallowed) {
            release(player.position());
        } else {
            init();
        }
    }

    public void sync() {
        if (player != null && player.level() != null && !player.level().isClientSide) {
            PortComponents.sync(PortComponents.SWALLOWED, player);
        }
    }

    public boolean isSwallowed() {
        return isSwallowed;
    }

    public UUID getSwallowedBy() {
        return swallowedBy;
    }

    public void setSwallowed(UUID taotieUuid) {
        isSwallowed = true;
        swallowedBy = taotieUuid;
        swallowedTicks = 0;
        hasBeenDigested = false;
        syncServerTracking();
        // 先同步 swallowed 标志再切换旁观模式，避免客户端在旁观态切换瞬间出现一帧聊天/Tab 空窗。
        sync();
        if (player instanceof ServerPlayer serverPlayer && player.level() instanceof ServerLevel world) {
            // sync() only marks sparse slots dirty. Send the flag before the mode packet.
            PortComponents.SWALLOWED.syncWith(serverPlayer, serverPlayer.asComponentProvider());
            SwallowEvents.entered(serverPlayer, taotieUuid);
            leaveSpectatorVoice(serverPlayer.getUUID(), "swallow");
            serverPlayer.setGameMode(GameType.SPECTATOR);
            Player taotie = world.getPlayerByUUID(taotieUuid);
            if (taotie != null) {
                serverPlayer.teleportTo(
                        world,
                        taotie.getX(),
                        taotie.getY(),
                        taotie.getZ(),
                        serverPlayer.getYRot(),
                        serverPlayer.getXRot());
                serverPlayer.setCamera(taotie);
            }
        }
    }

    public void release(Vec3 position) {
        if (!isSwallowed) {
            return;
        }
        UUID host = swallowedBy;
        isSwallowed = false;
        swallowedBy = null;
        swallowedTicks = 0;
        hasBeenDigested = false;
        syncServerTracking();
        if (player instanceof ServerPlayer serverPlayer && player.level() instanceof ServerLevel world) {
            serverPlayer.teleportTo(
                    world, position.x, position.y, position.z, serverPlayer.getYRot(), serverPlayer.getXRot());
            serverPlayer.setGameMode(GameType.ADVENTURE);
            serverPlayer.setCamera(serverPlayer);
            leaveSpectatorVoice(serverPlayer.getUUID(), "release");
            SwallowEvents.released(serverPlayer, host);
        }
        sync();
    }

    public void clearAfterDeath() {
        if (!isSwallowed) {
            syncServerTracking();
            return;
        }
        UUID host = swallowedBy;
        isSwallowed = false;
        swallowedBy = null;
        swallowedTicks = 0;
        hasBeenDigested = false;
        syncServerTracking();
        if (player instanceof ServerPlayer serverPlayer) {
            SwallowEvents.digested(serverPlayer, host);
            serverPlayer.setCamera(serverPlayer);
        }
        sync();
    }

    @Override
    public void serverTick() {
        if (!isSwallowed || hasBeenDigested) {
            return;
        }
        if (!(player instanceof ServerPlayer sp) || !(player.level() instanceof ServerLevel world)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) {
            release(player.position());
            return;
        }
        Player taotie = swallowedBy == null ? null : world.getPlayerByUUID(swallowedBy);
        if (taotie == null
                || !PlayerParticipation.isActive(taotie)
                || com.habi.roleport.role.catalog.TaotieRole.INSTANCE == null
                || !game.isRole(taotie, com.habi.roleport.role.catalog.TaotieRole.INSTANCE)) {
            release(player.position());
            return;
        }
        sp.teleportTo(world, taotie.getX(), taotie.getY(), taotie.getZ(), sp.getYRot(), sp.getXRot());
        if (sp.getCamera() != taotie) {
            sp.setCamera(taotie);
        }
        swallowedTicks++;
        var role = game.getRole(player);
        boolean digestible =
                role != null && (role.isInnocent() || role.isVigilanteTeam()) && !role.isNeutrals();
        int remainingTicks = DIGESTION_TIME - swallowedTicks;
        if (digestible
                && remainingTicks > 0
                && remainingTicks <= COUNTDOWN_NOTICE_TICKS
                && remainingTicks % 20 == 0) {
            sp.displayClientMessage(
                    Component.translatable(
                            "message.habi_role_port.taotie.digestion_countdown",
                            remainingTicks / 20),
                    true);
        }
        if (digestible && swallowedTicks >= DIGESTION_TIME) {
            hasBeenDigested = true;
            UUID host = swallowedBy;
            isSwallowed = false;
            swallowedBy = null;
            swallowedTicks = 0;
            // 必须在 forceKillPlayer 之前移除吞噬追踪，确保真死后能正常加入死亡语音频道。
            syncServerTracking();
            sync();

            // 必须先脱离旁观态并复位视角，GameMode.killPlayer 才会走完整死亡广播/掉落/死人语音/回放。
            sp.setCamera(sp);
            sp.setGameMode(GameType.ADVENTURE);
            PortComponents.TAOTIE.get(taotie).removeSwallowedPlayer(sp);
            SwallowEvents.digested(sp, host);
            GameUtils.forceKillPlayer(sp, false, taotie, TaotieHandler.DIGESTED_REASON);
            taotie.playSound(SoundEvents.PLAYER_BURP, 1.0F, 1.0F);
        }
    }

    private void syncServerTracking() {
        if (player == null || player.level() == null || player.level().isClientSide) {
            return;
        }
        if (isSwallowed) {
            ACTIVE_SWALLOWED_IDS.add(player.getUUID());
        } else {
            ACTIVE_SWALLOWED_IDS.remove(player.getUUID());
        }
    }

    private static void leaveSpectatorVoice(UUID playerId, String phase) {
        try {
            RoleVoiceService.leaveSpectators(playerId);
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[taotie] RoleVoiceService.leaveSpectators failed on {}", phase, e);
        }
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
        syncServerTracking();
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("isSwallowed", isSwallowed);
        tag.putInt("swallowedTicks", swallowedTicks);
        tag.putBoolean("hasBeenDigested", hasBeenDigested);
        if (swallowedBy != null) {
            tag.putUUID("swallowedBy", swallowedBy);
        }
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        isSwallowed = tag.getBoolean("isSwallowed");
        swallowedTicks = tag.getInt("swallowedTicks");
        hasBeenDigested = tag.getBoolean("hasBeenDigested");
        swallowedBy = tag.contains("swallowedBy") ? tag.getUUID("swallowedBy") : null;
    }
}
