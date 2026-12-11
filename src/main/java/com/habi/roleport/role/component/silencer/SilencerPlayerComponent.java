package com.habi.roleport.role.component.silencer;

import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

/** 静语者：标记目标（30s 窗口 / 30s 冷却），二段静语目标 60 秒。 */
public class SilencerPlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int MARK_DURATION_TICKS = GameConstants.getInTicks(0, 30);
    public static final int MARK_COOLDOWN_TICKS = GameConstants.getInTicks(0, 30);

    private final Player player;
    private UUID markedTargetUuid;
    private String markedTargetName;
    private int markTicksRemaining;
    private int markCooldownRemaining;

    public SilencerPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        markedTargetUuid = null;
        markedTargetName = null;
        markTicksRemaining = 0;
        markCooldownRemaining = 0;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.SILENCER, player);
        }
    }

    public void markTarget(UUID targetUuid, String targetName) {
        markedTargetUuid = targetUuid;
        markedTargetName = targetName;
        markTicksRemaining = MARK_DURATION_TICKS;
        markCooldownRemaining = MARK_COOLDOWN_TICKS;
        sync();
    }

    public void clearMark() {
        markedTargetUuid = null;
        markedTargetName = null;
        markTicksRemaining = 0;
        sync();
    }

    public void clearMarkAndCooldown() {
        markedTargetUuid = null;
        markedTargetName = null;
        markTicksRemaining = 0;
        markCooldownRemaining = 0;
        sync();
    }

    public boolean isMarkCooldown() {
        return markCooldownRemaining > 0;
    }

    public boolean hasMarkedTarget() {
        return markedTargetUuid != null && markTicksRemaining > 0;
    }

    public UUID getMarkedTargetUuid() {
        return markedTargetUuid;
    }

    public String getMarkedTargetName() {
        return markedTargetName;
    }

    @Override
    public void serverTick() {
        boolean shouldSync = false;
        if (markedTargetUuid != null && player instanceof ServerPlayer sp) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(sp.level());
            boolean casterValid = game != null
                    && game.isRunning()
                    && SilencerRole.INSTANCE != null
                    && game.isRole(sp, SilencerRole.INSTANCE)
                    && GameUtils.isPlayerAliveAndSurvival(sp);
            ServerPlayer target = sp.getServer() != null
                    ? sp.getServer().getPlayerList().getPlayer(markedTargetUuid)
                    : null;
            boolean targetValid = target != null
                    && target.level() == sp.level()
                    && GameUtils.isPlayerAliveAndSurvival(target)
                    && !PortComponents.SWALLOWED.get(target).isSwallowed();
            if (!casterValid || !targetValid) {
                markedTargetUuid = null;
                markedTargetName = null;
                markTicksRemaining = 0;
                if (!targetValid) {
                    markCooldownRemaining = 0;
                }
                shouldSync = true;
            }
        }
        if (markTicksRemaining > 0) {
            markTicksRemaining--;
            if (markTicksRemaining <= 0) {
                markedTargetUuid = null;
                markedTargetName = null;
                shouldSync = true;
            } else if (markTicksRemaining % 20 == 0) {
                shouldSync = true;
            }
        }
        if (markCooldownRemaining > 0) {
            markCooldownRemaining--;
            if (markCooldownRemaining == 0 || markCooldownRemaining % 20 == 0) {
                shouldSync = true;
            }
        }
        if (shouldSync) {
            sync();
        }
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("markTicksRemaining", markTicksRemaining);
        tag.putInt("markCooldownRemaining", markCooldownRemaining);
        if (markedTargetUuid != null) {
            tag.putUUID("markedTargetUuid", markedTargetUuid);
        }
        if (markedTargetName != null) {
            tag.putString("markedTargetName", markedTargetName);
        }
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        markTicksRemaining = tag.contains("markTicksRemaining") ? tag.getInt("markTicksRemaining") : 0;
        markCooldownRemaining = tag.contains("markCooldownRemaining") ? tag.getInt("markCooldownRemaining") : 0;
        markedTargetUuid = tag.hasUUID("markedTargetUuid") ? tag.getUUID("markedTargetUuid") : null;
        markedTargetName = tag.contains("markedTargetName") ? tag.getString("markedTargetName") : null;
    }
}
