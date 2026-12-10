package com.habi.roleport.role.component.instant_killer;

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
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.Set;
import java.util.UUID;

/** 瞬杀师：花金币瞬移到目标身后 + 隐身。 */
public class InstantKillerPlayerComponent implements RoleComponent, ServerTickingComponent {
    private static final int MAX_USES = 3;
    private static final int COST_PER_USE = 50;
    private static final int INVISIBILITY_DURATION = 200;
    private static final int LOCK_VIEW_TICKS = 20;
    private static final int ABILITY_COOLDOWN_TICKS = 20;
    private static final int KILLS_PER_EXTRA_USE = 2;

    private final Player player;
    private int remainingUses = MAX_USES;
    private int killCount = 0;
    private int lockViewTicks;
    private int abilityCooldownTicks;
    private UUID lockViewTarget;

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
        lockViewTicks = 0;
        abilityCooldownTicks = 0;
        lockViewTarget = null;
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.INSTANT_KILLER, player);
        }
    }

    public int getRemainingUses() {
        return remainingUses;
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
        if (lockViewTicks <= 0 || !(player instanceof ServerPlayer self) || lockViewTarget == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(self.level());
        if (game == null
                || !game.isRunning()
                || InstantKillerRole.INSTANCE == null
                || !game.isRole(self, InstantKillerRole.INSTANCE)
                || !GameUtils.isPlayerAliveAndSurvival(self)) {
            lockViewTicks = 0;
            lockViewTarget = null;
            return;
        }
        ServerPlayer target = self.server.getPlayerList().getPlayer(lockViewTarget);
        if (target == null
                || target.level() != self.level()
                || !GameUtils.isPlayerAliveAndSurvival(target)) {
            lockViewTicks = 0;
            lockViewTarget = null;
            return;
        }
        lockViewTicks--;
        float[] rot = computeLookAngles(self, target);
        // 仅锁定朝向，保持 X/Y/Z 相对位移为 0，避免把玩家拉回原坐标阻碍移动。
        self.connection.teleport(
                0.0,
                0.0,
                0.0,
                rot[0],
                rot[1],
                Set.of(RelativeMovement.X, RelativeMovement.Y, RelativeMovement.Z));
        if (lockViewTicks <= 0) {
            lockViewTarget = null;
        }
    }

    public boolean useInstantKillAbility(UUID targetUuid) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverPlayer.level());
        if (game == null
                || !game.isRunning()
                || InstantKillerRole.INSTANCE == null
                || !game.isRole(serverPlayer, InstantKillerRole.INSTANCE)
                || !GameUtils.isPlayerAliveAndSurvival(serverPlayer)) {
            return false;
        }
        if (serverPlayer.hasEffect(ModEffects.SAFE_TIME) || abilityCooldownTicks > 0) {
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
                || !GameUtils.isPlayerAliveAndSurvival(target)
                || PortComponents.SWALLOWED.get(target).isSwallowed()) {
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
        shop.addToBalance(-COST_PER_USE);
        serverPlayer.teleportTo(
                target.serverLevel(),
                destination.x,
                destination.y,
                destination.z,
                serverPlayer.getYRot(),
                serverPlayer.getXRot());
        serverPlayer.addEffect(
                new MobEffectInstance(MobEffects.INVISIBILITY, INVISIBILITY_DURATION, 0, false, false, false));
        serverPlayer.level().playSound(
                null,
                serverPlayer.blockPosition(),
                SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS,
                1.0F,
                1.0F);

        float[] rot = computeLookAngles(serverPlayer, target);
        serverPlayer.connection.teleport(
                serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), rot[0], rot[1]);

        lockViewTarget = target.getUUID();
        lockViewTicks = LOCK_VIEW_TICKS;
        abilityCooldownTicks = ABILITY_COOLDOWN_TICKS;

        remainingUses--;
        sync();
        serverPlayer.displayClientMessage(
                Component.translatable("message.habi_role_port.instant_killer.ability_used", remainingUses)
                        .withStyle(ChatFormatting.GREEN),
                true);
        return true;
    }

    private static Vec3 computeSafeBehindPosition(ServerPlayer killer, ServerPlayer target) {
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
        return target.position();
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

    private static float[] computeLookAngles(ServerPlayer self, ServerPlayer target) {
        double dx = target.getX() - self.getX();
        double dy = (target.getY() + target.getEyeHeight(target.getPose()))
                - (self.getY() + self.getEyeHeight(self.getPose()));
        double dz = target.getZ() - self.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[] {yaw, pitch};
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("remainingUses", remainingUses);
        tag.putInt("killCount", killCount);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        remainingUses = tag.contains("remainingUses") ? tag.getInt("remainingUses") : MAX_USES;
        killCount = tag.contains("killCount") ? tag.getInt("killCount") : 0;
    }
}
