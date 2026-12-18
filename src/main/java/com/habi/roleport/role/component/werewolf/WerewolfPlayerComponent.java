package com.habi.roleport.role.component.werewolf;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.ConfigWorldComponent;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

/** 范海辛：标记透视 + 感知附近德古拉 + 开局护盾。 */
public class WerewolfPlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final double VAMPIRE_DETECT_RANGE = 5.0;

    private static final int MARK_DURATION_TICKS = 30 * 20;

    private final Player player;
    public UUID markedTarget;
    public boolean detectVampireNearby;
    public boolean hasEnhancedPerception;
    public boolean canPickUpRevolver;
    private int lastDetectTick;
    private int markRemainingTicks;

    public WerewolfPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        markedTarget = null;
        detectVampireNearby = false;
        lastDetectTick = 0;
        markRemainingTicks = 0;
        hasEnhancedPerception = false;
        canPickUpRevolver = false;
        if (player instanceof ServerPlayer serverPlayer) {
            SREArmorPlayerComponent.KEY.get(serverPlayer).giveArmor();
        }
        sync();
    }

    @Override
    public void clear() {
        markedTarget = null;
        detectVampireNearby = false;
        lastDetectTick = 0;
        markRemainingTicks = 0;
        hasEnhancedPerception = false;
        canPickUpRevolver = false;
        sync();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.WEREWOLF, player);
        }
    }

    public void markTarget(UUID target) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        try {
            ConfigWorldComponent.onPlayerUsedSkill(serverPlayer);
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[werewolf] ConfigWorldComponent.onPlayerUsedSkill failed", e);
        }

        markedTarget = target;
        markRemainingTicks = MARK_DURATION_TICKS;
        Player targetPlayer = serverPlayer.server.getPlayerList().getPlayer(target);
        if (targetPlayer != null) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.werewolf.mark_success", targetPlayer.getName())
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
        sync();
    }

    public void upgradePerception() {
        if (!hasEnhancedPerception) {
            hasEnhancedPerception = true;
            sync();
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.werewolf.revolver_ability")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        false);
            }
        }
    }

    public void enableRevolverPickup() {
        if (!canPickUpRevolver) {
            canPickUpRevolver = true;
            sync();
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.werewolf.revolver_pickup_only")
                                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        false);
            }
        }
    }

    public UUID getMarkedTarget() {
        return markedTarget;
    }

    public boolean hasEnhancedPerception() {
        return hasEnhancedPerception;
    }

    public boolean canPickUpRevolver() {
        return canPickUpRevolver;
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRole(player, WerewolfRole.INSTANCE) || !PlayerParticipation.isActive(player)) {
            return;
        }
        lastDetectTick++;
        if (lastDetectTick >= 20) {
            lastDetectTick = 0;
            boolean found = false;
            for (Player other : player.level().players()) {
                if (other == player || !PlayerParticipation.isActive(other)) {
                    continue;
                }
                if (game.isRole(other, VampireRole.INSTANCE)
                        && player.distanceTo(other) <= VAMPIRE_DETECT_RANGE) {
                    found = true;
                    break;
                }
            }
            if (found != detectVampireNearby) {
                detectVampireNearby = found;
                sync();
                if (found && player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                            Component.translatable("message.habi_role_port.werewolf.vampire_nearby")
                                    .withStyle(ChatFormatting.DARK_RED),
                            true);
                }
            }
        }
        if (markedTarget != null && player.getServer() != null) {
            if (markRemainingTicks > 0) {
                markRemainingTicks--;
            }
            Player target = player.getServer().getPlayerList().getPlayer(markedTarget);
            if (markRemainingTicks <= 0
                    || target == null
                    || target.level() != player.level()
                    || !PlayerParticipation.isActive(target)) {
                markedTarget = null;
                markRemainingTicks = 0;
                sync();
            }
        }
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        if (markedTarget != null) {
            tag.putUUID("markedTarget", markedTarget);
            tag.putInt("markRemainingTicks", markRemainingTicks);
        }
        tag.putBoolean("detectVampireNearby", detectVampireNearby);
        tag.putBoolean("hasEnhancedPerception", hasEnhancedPerception);
        tag.putBoolean("canPickUpRevolver", canPickUpRevolver);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        markedTarget = tag.contains("markedTarget") ? tag.getUUID("markedTarget") : null;
        markRemainingTicks = markedTarget != null ? tag.getInt("markRemainingTicks") : 0;
        detectVampireNearby = tag.getBoolean("detectVampireNearby");
        hasEnhancedPerception = tag.getBoolean("hasEnhancedPerception");
        canPickUpRevolver = tag.getBoolean("canPickUpRevolver");
    }
}
