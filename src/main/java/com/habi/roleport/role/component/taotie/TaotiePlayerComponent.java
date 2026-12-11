package com.habi.roleport.role.component.taotie;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.TrainVoicePlugin;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/** 饕餮：吞噬、释放、时刻、胜利检测。 */
public class TaotiePlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int SWALLOW_DISTANCE_SQUARED = 9;
    public static final int SWALLOW_COOLDOWN_TICKS = GameConstants.getInTicks(0, 45);
    public static final int TAOTIE_MOMENT_DURATION = GameConstants.getInTicks(2, 0);
    private static final int VOICE_GROUP_BONUS_TICKS = 60 * 20;

    private final Player player;
    private final List<UUID> swallowedPlayers = new ArrayList<>();
    private int swallowCooldown;
    private boolean taotieMomentActive;
    private boolean momentTriggered;
    private int taotieMomentTicks;
    private int triggerThreshold;
    private int calculatedSwallowCooldown = SWALLOW_COOLDOWN_TICKS;
    private boolean momentWinReady;

    private int previousVoiceGroupCount = 0;

    public TaotiePlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        if (player.level() instanceof ServerLevel) {
            releaseAllPlayers(player.position());
        }
        if (taotieMomentActive) {
            endTaotieMoment();
        }
        swallowedPlayers.clear();
        swallowCooldown = 0;
        taotieMomentActive = false;
        momentTriggered = false;
        taotieMomentTicks = 0;
        triggerThreshold = 0;
        momentWinReady = false;
        calculatedSwallowCooldown = SWALLOW_COOLDOWN_TICKS;
        previousVoiceGroupCount = 0;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.TAOTIE, player);
        }
    }

    public void initializeForGame(int totalPlayers) {
        releaseAllPlayers(player.position());
        triggerThreshold = Math.max(2, totalPlayers / 5);
        calculatedSwallowCooldown = SWALLOW_COOLDOWN_TICKS;
        swallowCooldown = 0;
        taotieMomentActive = false;
        momentTriggered = false;
        taotieMomentTicks = 0;
        momentWinReady = false;
        swallowedPlayers.clear();
        previousVoiceGroupCount = 0;
        sync();
    }

    public int getSwallowCooldownTicks() {
        return calculatedSwallowCooldown;
    }

    public boolean swallowPlayer(ServerPlayer target) {
        if (swallowCooldown > 0 || !(player instanceof ServerPlayer taotie)) {
            return false;
        }
        if (target == null || target.level() != taotie.level()) {
            return false;
        }
        if (taotie.distanceToSqr(target) > SWALLOW_DISTANCE_SQUARED) {
            return false;
        }
        if (!taotie.hasLineOfSight(target)) {
            return false;
        }
        SwallowedPlayerComponent targetSwallowed = PortComponents.SWALLOWED.get(target);
        if (targetSwallowed.isSwallowed() || !GameUtils.isPlayerAliveAndSurvival(target)) {
            return false;
        }
        if (!com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(taotie, target)
                || !io.wifi.starrailexpress.event.AllowPlayerDevoured.EVENT.invoker().allowDevoured(taotie, target)) {
            return false;
        }
        targetSwallowed.setSwallowed(taotie.getUUID());
        swallowedPlayers.add(target.getUUID());
        if (player.level() instanceof ServerLevel world) {
            previousVoiceGroupCount = countSwallowedPlayersInVoiceGroup(world);
        }
        swallowCooldown = calculatedSwallowCooldown;
        taotie.displayClientMessage(
                Component.translatable("message.habi_role_port.taotie.swallowed", target.getDisplayName())
                        .withStyle(ChatFormatting.DARK_RED),
                true);
        sync();
        return true;
    }

    public void removeSwallowedPlayer(ServerPlayer p) {
        removeSwallowedPlayer(p, false);
    }

    public void removeSwallowedPlayer(ServerPlayer p, boolean addVoiceTime) {
        if (p == null) {
            return;
        }
        if (swallowedPlayers.remove(p.getUUID())) {
            if (player.level() instanceof ServerLevel world) {
                previousVoiceGroupCount = countSwallowedPlayersInVoiceGroup(world);
                if (addVoiceTime && addGameTimeForVoiceGroupReduction(world) && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                            Component.translatable(
                                            "message.habi_role_port.taotie.player_removed",
                                            p.getName().getString())
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            false);
                }
            }
            sync();
        }
    }

    public void releaseAllPlayers(Vec3 position) {
        if (!(player.level() instanceof ServerLevel world)) {
            return;
        }
        if (swallowedPlayers.isEmpty() && previousVoiceGroupCount == 0) {
            return;
        }
        for (UUID uuid : new ArrayList<>(swallowedPlayers)) {
            Player swallowed = world.getPlayerByUUID(uuid);
            if (swallowed != null) {
                PortComponents.SWALLOWED.get(swallowed).release(position);
            }
        }
        swallowedPlayers.clear();
        previousVoiceGroupCount = 0;
        sync();
    }

    public boolean hasSwallowedEveryone() {
        if (!(player.level() instanceof ServerLevel world)) {
            return false;
        }
        for (ServerPlayer p : world.players()) {
            if (p.getUUID().equals(player.getUUID())) {
                continue;
            }
            if (GameUtils.isPlayerAliveAndSurvival(p) && !swallowedPlayers.contains(p.getUUID())) {
                return false;
            }
        }
        return true;
    }

    public boolean isMomentWinReady() {
        return momentWinReady;
    }

    public void checkAndTriggerMoment(int aliveCount) {
        if (momentTriggered || taotieMomentActive || triggerThreshold < 2) {
            return;
        }
        if (aliveCount <= triggerThreshold) {
            triggerTaotieMoment();
        }
    }

    private void triggerTaotieMoment() {
        momentTriggered = true;
        taotieMomentActive = true;
        taotieMomentTicks = TAOTIE_MOMENT_DURATION;
        if (player instanceof ServerPlayer sp) {
            org.agmas.noellesroles.utils.RoleUtils.giveOrDropItem(sp, TMMItems.CROWBAR.getDefaultInstance());
        }
        if (player.level() instanceof ServerLevel world) {
            Component title = Component.translatable("message.habi_role_port.taotie.moment_title")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
            Component subtitle = Component.translatable("subtitle.habi_role_port.taotie_moment")
                    .withStyle(ChatFormatting.RED);
            for (ServerPlayer p : world.players()) {
                p.connection.send(new ClientboundSetTitleTextPacket(title));
                p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 100, 10));
            }
        }
        sync();
    }

    public void endTaotieMoment() {
        if (!taotieMomentActive) {
            return;
        }
        taotieMomentActive = false;
        taotieMomentTicks = 0;
        if (player.level() instanceof ServerLevel world) {
            for (ServerPlayer p : world.players()) {
                p.connection.send(new ClientboundClearTitlesPacket(false));
            }
        }
        sync();
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning() || TaotieRole.INSTANCE == null || !game.isRole(player, TaotieRole.INSTANCE)) {
            if (!swallowedPlayers.isEmpty()) {
                releaseAllPlayers(player.position());
            }
            if (taotieMomentActive) {
                endTaotieMoment();
            }
            return;
        }
        if (swallowCooldown > 0) {
            swallowCooldown--;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return;
        }
        if (taotieMomentActive) {
            taotieMomentTicks--;
            if (taotieMomentTicks % 20 == 0 && player.level() instanceof ServerLevel world) {
                int sec = Math.max(0, taotieMomentTicks / 20);
                for (ServerPlayer p : world.players()) {
                    p.displayClientMessage(
                            Component.translatable("message.habi_role_port.taotie.moment_countdown", sec)
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
            }
            if (taotieMomentTicks <= 0) {
                momentWinReady = true;
                taotieMomentActive = false;
                if (player.level() instanceof ServerLevel level) {
                    try {
                        RoleUtils.customWinnerWin(
                                level,
                                GameUtils.WinStatus.CUSTOM,
                                TaotieRole.ID.getPath(),
                                OptionalInt.of(TaotieRole.INSTANCE.color()));
                    } catch (RuntimeException t) {
                        HabiRolePort.LOGGER.error("[taotie] moment win failed", t);
                    }
                }
                sync();
            }
        }
        if (player.tickCount % 100 == 0 && player.level() instanceof ServerLevel world) {
            int alive = 0;
            for (ServerPlayer p : world.players()) {
                if (GameUtils.isPlayerAliveAndSurvival(p)) {
                    alive++;
                }
            }
            checkAndTriggerMoment(alive);
            checkVoiceGroupSize(world);
        }
    }

    private void checkVoiceGroupSize(ServerLevel world) {
        if (!(player instanceof ServerPlayer sp)) {
            return;
        }
        if (swallowedPlayers.isEmpty()) {
            previousVoiceGroupCount = 0;
            return;
        }
        int currentVoiceGroupCount = countSwallowedPlayersInVoiceGroup(world);
        if (previousVoiceGroupCount == 0) {
            previousVoiceGroupCount = currentVoiceGroupCount;
            return;
        }
        if (currentVoiceGroupCount < previousVoiceGroupCount) {
            int playersLost = previousVoiceGroupCount - currentVoiceGroupCount;
            int actualAdded = 0;
            for (int i = 0; i < playersLost; i++) {
                if (addGameTimeForVoiceGroupReduction(world)) {
                    actualAdded++;
                }
            }
            if (actualAdded > 0) {
                sp.displayClientMessage(
                        Component.translatable(
                                        "message.habi_role_port.taotie.voice_group_reduced",
                                        actualAdded,
                                        actualAdded * 60)
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        false);
            }
            previousVoiceGroupCount = currentVoiceGroupCount;
        } else if (currentVoiceGroupCount > previousVoiceGroupCount) {
            previousVoiceGroupCount = currentVoiceGroupCount;
        }
    }

    private int countSwallowedPlayersInVoiceGroup(ServerLevel world) {
        int count = 0;
        for (UUID swallowedPlayerId : swallowedPlayers) {
            if (world.getPlayerByUUID(swallowedPlayerId) != null
                    && TrainVoicePlugin.isPlayerInGroup(swallowedPlayerId)) {
                count++;
            }
        }
        return count;
    }

    private boolean addGameTimeForVoiceGroupReduction(ServerLevel world) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            return false;
        }
        SREGameTimeComponent timeComponent = SREGameTimeComponent.KEY.get(world);
        if (timeComponent == null) {
            return false;
        }
        timeComponent.addTime(VOICE_GROUP_BONUS_TICKS);
        serverPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.taotie.voice_group_time_added")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                false);
        return true;
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("swallowCooldown", swallowCooldown);
        tag.putBoolean("taotieMomentActive", taotieMomentActive);
        tag.putBoolean("momentTriggered", momentTriggered);
        tag.putInt("taotieMomentTicks", taotieMomentTicks);
        tag.putInt("triggerThreshold", triggerThreshold);
        tag.putBoolean("momentWinReady", momentWinReady);
        tag.putInt("calculatedSwallowCooldown", calculatedSwallowCooldown);
        ListTag list = new ListTag();
        for (UUID uuid : swallowedPlayers) {
            list.add(StringTag.valueOf(uuid.toString()));
        }
        tag.put("swallowedPlayers", list);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        swallowCooldown = tag.getInt("swallowCooldown");
        taotieMomentActive = tag.getBoolean("taotieMomentActive");
        momentTriggered = tag.getBoolean("momentTriggered");
        taotieMomentTicks = tag.getInt("taotieMomentTicks");
        triggerThreshold = tag.getInt("triggerThreshold");
        momentWinReady = tag.getBoolean("momentWinReady");
        calculatedSwallowCooldown =
                tag.contains("calculatedSwallowCooldown") ? tag.getInt("calculatedSwallowCooldown") : SWALLOW_COOLDOWN_TICKS;
        swallowedPlayers.clear();
        if (tag.contains("swallowedPlayers", Tag.TAG_LIST)) {
            ListTag list = tag.getList("swallowedPlayers", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                try {
                    swallowedPlayers.add(UUID.fromString(list.getString(i)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }
}
