package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.event.CorruptCopSuppressorState;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.agmas.noellesroles.gunfx.GunTracers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务器端消音弹道轨迹拦截 Mixin：
 * 当黑警处于已装上消音器状态时取消弹道广播（常驻配件，不扣次数）。
 */
@Mixin(value = GunTracers.class, remap = false)
public abstract class CorruptCopTracerServerMixin {
    @Inject(
            method = "broadcast(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;D)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void habi$suppressAllTracersForCorruptCop(
            ServerPlayer shooter, Entity hit, double range, CallbackInfo ci) {
        if (CorruptCopSuppressorState.isCurrentShotSuppressed(shooter)) {
            ci.cancel();
            return;
        }
        if (CorruptCopSuppressorState.isInGunShootReceive()) {
            return;
        }
        if (!isCorruptCopWithSuppressor(shooter)) {
            return;
        }
        shooter.displayClientMessage(
                Component.translatable("message.habi_role_port.corrupt_cop.suppressed_shot")
                        .withStyle(ChatFormatting.DARK_GRAY),
                true);
        ci.cancel();
    }

    @Unique
    private static boolean isCorruptCopWithSuppressor(ServerPlayer player) {
        if (player == null || player.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning() || !GameUtils.isPlayerAliveAndSurvival(player)) {
            return false;
        }
        if (CorruptCopRole.INSTANCE == null || !game.isRole(player, CorruptCopRole.INSTANCE)) {
            return false;
        }
        CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(player);
        return component != null && component.isSuppressorActive();
    }
}
