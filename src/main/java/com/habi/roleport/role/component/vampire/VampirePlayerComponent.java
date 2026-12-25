package com.habi.roleport.role.component.vampire;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.blood_servant.BloodServantPlayerComponent;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

/** 德古拉：初拥（定身 3s -> 转血仆）。 */
public class VampirePlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int SKILL_COOLDOWN = 60 * 20;
    public static final int IMMOBILIZE_DURATION = 3 * 20;
    public static final double SKILL_RANGE = 3.0;
    public static final int MAX_USE_COUNT = 2;

    private final Player player;
    private int skillCooldown;
    private int immobilizeDuration;
    private UUID targetPlayerUUID;
    private int remainingUses = MAX_USE_COUNT;
    private boolean hasInstinctVision;
    private boolean isInvulnerable;
    private boolean embraceLocked;

    public VampirePlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        skillCooldown = 0;
        immobilizeDuration = 0;
        targetPlayerUUID = null;
        remainingUses = MAX_USE_COUNT;
        hasInstinctVision = false;
        isInvulnerable = false;
        embraceLocked = false;
        sync();
    }

    public void lockFurtherEmbraces() {
        if (!embraceLocked) {
            embraceLocked = true;
            remainingUses = 0;
            sync();
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.vampire.embrace_locked")
                                .withStyle(ChatFormatting.DARK_RED),
                        false);
            }
        }
    }

    public boolean isEmbraceLocked() {
        return embraceLocked;
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.VAMPIRE, player);
        }
    }

    public boolean isInvulnerable() {
        return isInvulnerable;
    }

    public int getRemainingUses() {
        return remainingUses;
    }

    public int getSkillCooldownRemaining() {
        return (skillCooldown + 19) / 20;
    }

    public int getImmobilizeDurationRemaining() {
        return (immobilizeDuration + 19) / 20;
    }

    public boolean isImmobilized() {
        return immobilizeDuration > 0;
    }

    public boolean hasInstinctVision() {
        return hasInstinctVision;
    }

    public void enableInstinctVision() {
        if (!hasInstinctVision) {
            hasInstinctVision = true;
            sync();
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.vampire.instinct_vision_unlocked")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        false);
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.vampire.killer_vision")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        false);
            }
        }
    }

    @Override
    public void serverTick() {
        if (!(player.level() instanceof ServerLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning() || !PlayerParticipation.isActive(player)) {
            if (immobilizeDuration > 0 || isInvulnerable || targetPlayerUUID != null) {
                immobilizeDuration = 0;
                isInvulnerable = false;
                targetPlayerUUID = null;
                clearRestraintEffects(serverPlayer);
                sync();
            }
            return;
        }

        boolean shouldSync = false;
        if (immobilizeDuration > 0) {
            immobilizeDuration--;
            applyRestraintEffects(serverPlayer);
            isInvulnerable = true;
            if (immobilizeDuration == 0) {
                isInvulnerable = false;
                clearRestraintEffects(serverPlayer);
                if (game.isRole(player, VampireRole.INSTANCE)) {
                    performTransformation(serverPlayer);
                }
                shouldSync = true;
            } else if (immobilizeDuration % 20 == 0) {
                shouldSync = true;
            }
        }

        if (game.isRole(player, VampireRole.INSTANCE) && skillCooldown > 0) {
            skillCooldown--;
            if (skillCooldown % 20 == 0) {
                shouldSync = true;
            }
        }
        if (shouldSync) {
            sync();
        }
    }

    public boolean useSkill(ServerPlayer targetPlayer) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null
                || !game.isRunning()
                || VampireRole.INSTANCE == null
                || !game.isRole(serverPlayer, VampireRole.INSTANCE)
                || !PlayerParticipation.isActive(serverPlayer)) {
            return false;
        }
        if (serverPlayer.hasEffect(ModEffects.SAFE_TIME)) {
            return false;
        }
        if (remainingUses <= 0 || embraceLocked) {
            serverPlayer.displayClientMessage(
                    Component.translatable(
                                    embraceLocked
                                            ? "message.habi_role_port.vampire.embrace_locked"
                                            : "message.habi_role_port.vampire.no_uses_left")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (skillCooldown > 0) {
            serverPlayer.displayClientMessage(
                    Component.translatable(
                                    "message.habi_role_port.vampire.cooldown", (skillCooldown + 19) / 20)
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (targetPlayer == null
                || targetPlayer.level() != serverPlayer.level()
                || !PlayerParticipation.isActive(targetPlayer)
                || PortComponents.isSwallowed(targetPlayer)
                || !com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(serverPlayer, targetPlayer)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.invalid_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (targetPlayer.getUUID().equals(player.getUUID())) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.cannot_target_self")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (player.distanceTo(targetPlayer) > SKILL_RANGE) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.too_far").withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (game.isRole(targetPlayer, BloodServantRole.INSTANCE)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.already_blood_servant")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (game.isRole(targetPlayer, WerewolfRole.INSTANCE)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.werewolf_counter")
                            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    false);
            targetPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.werewolf.counter_vampire", serverPlayer.getName())
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    false);
            player.level().playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.WOLF_HOWL,
                    SoundSource.PLAYERS,
                    1.0F,
                    0.7F);
            GameUtils.forceKillPlayer(serverPlayer, true, targetPlayer, HabiRolePort.id("werewolf_counter"));
            if (PlayerParticipation.isActive(serverPlayer)) {
                skillCooldown = SKILL_COOLDOWN;
                sync();
            }
            return false;
        }

        // Fail Fast：先校验目标组件非空再扣减次数并锁定状态。
        VampirePlayerComponent targetComponent = PortComponents.VAMPIRE.get(targetPlayer);
        if (targetComponent == null) {
            return false;
        }

        player.level().playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.WITHER_AMBIENT,
                SoundSource.PLAYERS,
                1.0F,
                0.8F);
        remainingUses--;
        immobilizeDuration = IMMOBILIZE_DURATION;
        targetPlayerUUID = targetPlayer.getUUID();
        skillCooldown = SKILL_COOLDOWN;
        isInvulnerable = true;

        targetComponent.immobilizeDuration = IMMOBILIZE_DURATION;
        targetComponent.isInvulnerable = true;

        serverPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.vampire.embrace_started", targetPlayer.getName().getString())
                        .withStyle(ChatFormatting.DARK_RED),
                true);
        targetPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.vampire.being_embraced", serverPlayer.getName().getString())
                        .withStyle(ChatFormatting.DARK_RED),
                true);
        sync();
        PortComponents.sync(PortComponents.VAMPIRE, targetPlayer);
        return true;
    }

    private void performTransformation(ServerPlayer vampirePlayer) {
        if (targetPlayerUUID == null) {
            return;
        }
        ServerLevel level = vampirePlayer.serverLevel();
        ServerPlayer targetPlayer = level.getServer().getPlayerList().getPlayer(targetPlayerUUID);
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (targetPlayer == null
                || game == null
                || !game.isRunning()
                || targetPlayer.level() != vampirePlayer.level()
                || !PlayerParticipation.isActive(targetPlayer)
                || PortComponents.isSwallowed(targetPlayer)) {
            vampirePlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.transformation_failed")
                            .withStyle(ChatFormatting.RED),
                    true);
            if (targetPlayer != null) {
                clearTargetEmbraceState(targetPlayer);
            }
            targetPlayerUUID = null;
            return;
        }

        var inv = targetPlayer.getInventory();
        java.util.List<net.minecraft.world.item.ItemStack> invBackup = new java.util.ArrayList<>(inv.getContainerSize());
        for (int i = 0; i < inv.getContainerSize(); i++) {
            invBackup.add(inv.getItem(i).copy());
        }
        net.minecraft.world.item.ItemStack carriedBackup = targetPlayer.containerMenu != null
                ? targetPlayer.containerMenu.getCarried().copy()
                : net.minecraft.world.item.ItemStack.EMPTY;
        inv.clearContent();
        if (targetPlayer.containerMenu != null) {
            targetPlayer.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        }

        RoleUtils.changeRole(targetPlayer, BloodServantRole.INSTANCE);
        if (!game.isRole(targetPlayer, BloodServantRole.INSTANCE)) {
            int size = Math.min(inv.getContainerSize(), invBackup.size());
            for (int i = 0; i < size; i++) {
                inv.setItem(i, invBackup.get(i));
            }
            if (targetPlayer.containerMenu != null) {
                targetPlayer.containerMenu.setCarried(carriedBackup);
            }
            inv.setChanged();
            if (targetPlayer.containerMenu != null) {
                targetPlayer.containerMenu.broadcastChanges();
            }
            vampirePlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.transformation_failed")
                            .withStyle(ChatFormatting.RED),
                    true);
            clearTargetEmbraceState(targetPlayer);
            targetPlayerUUID = null;
            return;
        }
        if (!io.wifi.starrailexpress.util.SREItemUtils.hasItem(targetPlayer, io.wifi.starrailexpress.index.TMMItems.KNIFE)) {
            PortKnives.giveFreshKnife(targetPlayer);
        }

        BloodServantPlayerComponent bsc = PortComponents.BLOOD_SERVANT.get(targetPlayer);
        if (bsc != null) {
            bsc.bindMaster(vampirePlayer);
        }
        level.playSound(
                null,
                targetPlayer.getX(),
                targetPlayer.getY(),
                targetPlayer.getZ(),
                SoundEvents.WITHER_SPAWN,
                SoundSource.PLAYERS,
                1.0F,
                1.0F);
        targetPlayer.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, true));

        vampirePlayer.displayClientMessage(
                Component.translatable(
                                "message.habi_role_port.vampire.transformation_success",
                                targetPlayer.getName().getString())
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                true);
        targetPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.vampire.transformed")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                false);

        clearTargetEmbraceState(targetPlayer);
        targetPlayerUUID = null;
    }

    private static void applyRestraintEffects(ServerPlayer target) {
        // MC 1.21.1 中 MobEffects.JUMP 放大倍率 250 不再按有符号 byte 溢出，而是产生 +25.1F 超高跳；
        // 统一使用上游原生 MOVE_BANED / USED_BANED / SKILL_BANED / INVENTORY_BANED 锁定移动、跳跃与按 Q 丢物品。
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 255, false, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, 5, 0, false, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.USED_BANED, 5, 0, false, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.SKILL_BANED, 5, 0, false, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.INVENTORY_BANED, 5, 0, false, false, false));
        target.setDeltaMovement(0.0, Math.min(0.0, target.getDeltaMovement().y), 0.0);
    }

    private static void clearRestraintEffects(ServerPlayer target) {
        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        target.removeEffect(ModEffects.MOVE_BANED);
        target.removeEffect(ModEffects.USED_BANED);
        target.removeEffect(ModEffects.SKILL_BANED);
        target.removeEffect(ModEffects.INVENTORY_BANED);
    }

    private static void clearTargetEmbraceState(ServerPlayer targetPlayer) {
        clearRestraintEffects(targetPlayer);
        VampirePlayerComponent targetComponent = PortComponents.VAMPIRE.get(targetPlayer);
        if (targetComponent != null) {
            targetComponent.immobilizeDuration = 0;
            targetComponent.isInvulnerable = false;
            targetComponent.sync();
        }
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("SkillCooldown", skillCooldown);
        tag.putInt("ImmobilizeDuration", immobilizeDuration);
        tag.putInt("RemainingUses", remainingUses);
        tag.putBoolean("HasInstinctVision", hasInstinctVision);
        tag.putBoolean("IsInvulnerable", isInvulnerable);
        tag.putBoolean("EmbraceLocked", embraceLocked);
        if (targetPlayerUUID != null) {
            tag.putUUID("TargetPlayerUUID", targetPlayerUUID);
        }
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        skillCooldown = tag.getInt("SkillCooldown");
        immobilizeDuration = tag.getInt("ImmobilizeDuration");
        remainingUses = tag.getInt("RemainingUses");
        hasInstinctVision = tag.getBoolean("HasInstinctVision");
        isInvulnerable = tag.getBoolean("IsInvulnerable");
        embraceLocked = tag.getBoolean("EmbraceLocked");
        targetPlayerUUID = tag.contains("TargetPlayerUUID") ? tag.getUUID("TargetPlayerUUID") : null;
    }
}
