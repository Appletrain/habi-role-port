package com.habi.roleport.role.component.taotie;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.RoundTime;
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
    public static final int SWALLOW_COOLDOWN_TICKS = RoundTime.ticks(0, 45);
    public static final int TAOTIE_MOMENT_DURATION = RoundTime.ticks(2, 0);

    private final Player player;
    private final List<UUID> swallowedPlayers = new ArrayList<>();
    private int swallowCooldown;
    private boolean taotieMomentActive;
    private boolean momentTriggered;
    private int taotieMomentTicks;
    private int triggerThreshold;
    private int calculatedSwallowCooldown = SWALLOW_COOLDOWN_TICKS;
    private boolean momentWinReady;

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
        if (!io.wifi.starrailexpress.contract.match.PlayerRuleEvents.ALLOW_TARGET.invoker()
                .allow(taotie, target, io.wifi.starrailexpress.contract.match.PlayerRuleEvents.Interaction.DEVOUR)) return false;
        if (taotie.distanceToSqr(target) > SWALLOW_DISTANCE_SQUARED) {
            return false;
        }
        if (!taotie.hasLineOfSight(target)) {
            return false;
        }
        SwallowedPlayerComponent targetSwallowed = PortComponents.SWALLOWED.get(target);
        if (targetSwallowed.isSwallowed() || !PlayerParticipation.isActive(target)) {
            return false;
        }
        if (!com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(taotie, target)
                || !io.wifi.starrailexpress.event.AllowPlayerDevoured.EVENT.invoker().allowDevoured(taotie, target)) {
            return false;
        }
        targetSwallowed.setSwallowed(taotie.getUUID());
        swallowedPlayers.add(target.getUUID());
        swallowCooldown = calculatedSwallowCooldown;
        taotie.displayClientMessage(
                Component.translatable("message.habi_role_port.taotie.swallowed", target.getDisplayName())
                        .withStyle(ChatFormatting.DARK_RED),
                true);
        sync();
        return true;
    }

    public void removeSwallowedPlayer(ServerPlayer p) {
        if (p == null) {
            return;
        }
        if (swallowedPlayers.remove(p.getUUID())) {
            sync();
        }
    }

    public void releaseAllPlayers(Vec3 position) {
        if (!(player.level() instanceof ServerLevel world)) {
            return;
        }
        if (swallowedPlayers.isEmpty()) {
            return;
        }
        for (UUID uuid : new ArrayList<>(swallowedPlayers)) {
            Player swallowed = world.getPlayerByUUID(uuid);
            if (swallowed != null) {
                PortComponents.SWALLOWED.get(swallowed).release(position);
            }
        }
        swallowedPlayers.clear();
        sync();
    }

    public boolean hasSwallowedEveryone() {
        if (!(player.level() instanceof ServerLevel world)) {
            return false;
        }
        if (PortModifiers.hasPendingInsurgentRevive(world)) {
            return false;
        }
        for (ServerPlayer p : world.players()) {
            if (p.getUUID().equals(player.getUUID())) {
                continue;
            }
            if (PlayerParticipation.isActive(p) && !swallowedPlayers.contains(p.getUUID())) {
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
        if (!PlayerParticipation.isActive(player)) {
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
                if (player.level() instanceof ServerLevel level
                        && !PortModifiers.hasPendingInsurgentRevive(level)) {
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
                if (PlayerParticipation.isActive(p) && io.wifi.starrailexpress.contract.match.PlayerRuleEvents.WIN_POPULATION.invoker().counts(p)) {
                    alive++;
                }
            }
            checkAndTriggerMoment(alive);
        }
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
