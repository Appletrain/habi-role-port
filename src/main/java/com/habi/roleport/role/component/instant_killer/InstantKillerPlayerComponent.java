package com.habi.roleport.role.component.instant_killer;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.contract.economy.EconomyEvents;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.UUID;

/** 瞬杀师：花 50 金币瞬移到目标身后 + 隐身（初始 3 次，每击杀 2 人 +1 次）。 */
public class InstantKillerPlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int MAX_USES = 3;
    public static final int COST_PER_USE = 50;
    public static final int KILLS_PER_EXTRA_USE = 2;
    private static final int INVISIBILITY_DURATION = 200;
    private static final int ABILITY_COOLDOWN_TICKS = 20;

    private final Player player;
    private int remainingUses = MAX_USES;
    private int killCount = 0;
    private int abilityCooldownTicks;
    private UUID lockedTarget;
    private long lockUntil;

    public InstantKillerPlayerComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        remainingUses = MAX_USES;
        killCount = 0;
        abilityCooldownTicks = 0;
        lockedTarget = null;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (player != null && !player.level().isClientSide) {
            PortComponents.sync(PortComponents.INSTANT_KILLER, player);
        }
    }

    public int getRemainingUses() {
        return remainingUses;
    }

    public int getKillCount() {
        return killCount;
    }

    public void addKill() {
        killCount++;
        if (killCount % KILLS_PER_EXTRA_USE == 0) {
            remainingUses++;
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(
                        Component.translatable("message.habi_role_port.instant_killer.extra_use_gained", remainingUses)
                                .withStyle(ChatFormatting.GREEN),
                        false);
            }
            sync();
        }
    }

    @Override
    public void serverTick() {
        if (abilityCooldownTicks > 0) {
            abilityCooldownTicks--;
        }
        if (lockedTarget != null && viewTarget() == null) {
            lockedTarget = null;
            sync();
        }
    }

    public @org.jetbrains.annotations.Nullable Player viewTarget() {
        if (lockedTarget == null || player.level().getGameTime() >= lockUntil
                || !GameUtils.isGameRunning(player) || !player.isAlive() || !PlayerParticipation.isActive(player)
                || !SREGameWorldComponent.KEY.get(player.level()).isRole(player, InstantKillerRole.INSTANCE)) return null;
        Player target = player.level().getPlayerByUUID(lockedTarget);
        return target != null && target.isAlive() && !target.isRemoved() && PlayerParticipation.isActive(target)
                ? target : null;
    }

    public boolean useInstantKillAbility(UUID targetUuid) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverPlayer.level());
        if (game == null
                || !GameUtils.isGameRunning(serverPlayer)
                || InstantKillerRole.INSTANCE == null
                || !game.isRole(serverPlayer, InstantKillerRole.INSTANCE)
                || !PlayerParticipation.isActive(serverPlayer)) {
            return false;
        }
        if (serverPlayer.hasEffect(ModEffects.SAFE_TIME)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.safe_time")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (abilityCooldownTicks > 0) {
            return false;
        }
        if (remainingUses <= 0) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.no_uses_left")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(serverPlayer);
        if (shop.balance < COST_PER_USE) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.not_enough_money", COST_PER_USE)
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        ServerPlayer target = serverPlayer.server.getPlayerList().getPlayer(targetUuid);
        if (target == null
                || target.level() != serverPlayer.level()
                || !PlayerParticipation.isActive(target)
                || PortComponents.isSwallowed(target)
                || !com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(serverPlayer, target)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.target_invalid")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (target.getUUID().equals(serverPlayer.getUUID())) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.cannot_teleport_to_self")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        Vec3 destination = computeSafeBehindPosition(serverPlayer, target);
        if (destination == null) {
            serverPlayer.displayClientMessage(Component.translatable("message.habi_role_port.instant_killer.target_invalid")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        float[] rot = computeLookAngles(destination, serverPlayer.getEyeHeight(serverPlayer.getPose()), target);
        shop.mutateBalance(-COST_PER_USE, EconomyEvents.LedgerCategory.ROLE_SKILL_COST,
                EconomyEvents.ADDITION, null);
        serverPlayer.teleportTo(
                target.serverLevel(),
                destination.x,
                destination.y,
                destination.z,
                rot[0],
                rot[1]);
        serverPlayer.fallDistance = 0.0F;
        serverPlayer.setDeltaMovement(Vec3.ZERO);
        serverPlayer.addEffect(
                new MobEffectInstance(MobEffects.INVISIBILITY, INVISIBILITY_DURATION, 0, false, false, false));
        serverPlayer.level().playSound(
                null,
                serverPlayer.blockPosition(),
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS,
                1.0F,
                1.0F);
        serverPlayer.closeContainer();

        abilityCooldownTicks = ABILITY_COOLDOWN_TICKS;
        lockedTarget = targetUuid;
        lockUntil = serverPlayer.level().getGameTime() + 20;

        remainingUses--;
        sync();
        serverPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.instant_killer.ability_used", remainingUses)
                        .withStyle(ChatFormatting.GREEN),
                true);
        return true;
    }

    private static @org.jetbrains.annotations.Nullable Vec3 computeSafeBehindPosition(ServerPlayer killer, ServerPlayer target) {
        Vec3 look = target.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0, look.z);
        if (horizontalLook.lengthSqr() > 1.0E-4) {
            horizontalLook = horizontalLook.normalize();
        } else {
            horizontalLook = Vec3.directionFromRotation(0.0F, target.getYRot()).normalize();
        }
        Vec3 behind = target.position().subtract(horizontalLook.scale(1.5));
        ServerLevel level = target.serverLevel();
        if (isSafeStandPoint(level, killer, behind)) {
            return behind;
        }
        // A target may be airborne, crouching under a low ceiling, or standing at an edge.
        Vec3 closer = target.position().subtract(horizontalLook.scale(0.8));
        return isSafeStandPoint(level, killer, closer) ? closer : null;
    }

    private static boolean isSafeStandPoint(ServerLevel level, ServerPlayer player, Vec3 pos) {
        BlockPos blockPos = BlockPos.containing(pos);
        if (!level.getWorldBorder().isWithinBounds(blockPos)) {
            return false;
        }
        AABB standingBox = player.getDimensions(Pose.STANDING).makeBoundingBox(pos);
        if (!level.noCollision(player, standingBox)) {
            return false;
        }
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos check = blockPos.below(dy);
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static float[] computeLookAngles(Vec3 fromPos, float fromEyeHeight, ServerPlayer target) {
        double dx = target.getX() - fromPos.x;
        double dy = (target.getY() + target.getEyeHeight(target.getPose()))
                - (fromPos.y + fromEyeHeight);
        double dz = target.getZ() - fromPos.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-4) {
            return new float[] {target.getYRot(), target.getXRot()};
        }
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[] {yaw, pitch};
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("remainingUses", remainingUses);
        tag.putInt("killCount", killCount);
    }

    @Override
    public void readFromNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        lockedTarget = null;
        remainingUses = tag.contains("remainingUses") ? tag.getInt("remainingUses") : MAX_USES;
        killCount = tag.getInt("killCount");
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToNbt(tag, registryLookup);
        if (lockedTarget != null) {
            tag.putUUID("ViewTarget", lockedTarget);
            tag.putLong("LockUntil", lockUntil);
        }
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromNbt(tag, registryLookup);
        lockedTarget = tag.hasUUID("ViewTarget") ? tag.getUUID("ViewTarget") : null;
        lockUntil = tag.getLong("LockUntil");
    }
}
