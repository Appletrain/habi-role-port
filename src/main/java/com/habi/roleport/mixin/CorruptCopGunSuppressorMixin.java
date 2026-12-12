package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.event.CorruptCopSuppressorState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.original.GunShootPayload;
import io.wifi.starrailexpress.network.original.ShootMuzzleS2CPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 黑警常驻消音器权威拦截入口（使用 MixinExtras {@link WrapOperation}，零 {@code @Redirect(ordinal=...)}）：
 * <ol>
 *   <li>当黑警已购买且当前处于装上态时，拦截扳机声与枪声（不消耗次数）；</li>
 *   <li>仅跳过 {@link ShootMuzzleS2CPayload} 枪口特效包，保留末尾 {@code addCooldown}；</li>
 *   <li>通过 {@link CorruptCopSuppressorState} 协同 {@link CorruptCopTracerServerMixin} 隐藏弹道；</li>
 *   <li>在 {@code HEAD} 与 {@code RETURN} 无条件清理 {@link ThreadLocal}。</li>
 * </ol>
 */
@Mixin(value = GunShootPayload.Receiver.class, priority = 2000, remap = false)
public abstract class CorruptCopGunSuppressorMixin {
    @Unique
    private static final String TARGET_RECEIVE =
            "receive(Lio/wifi/starrailexpress/network/original/GunShootPayload;"
                    + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V";

    @Inject(method = TARGET_RECEIVE, at = @At("HEAD"), remap = false)
    private void habi$checkSuppressorAtStart(
            GunShootPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci) {
        CorruptCopSuppressorState.clear();
        ServerPlayer player = context.player();
        if (habi$isCorruptCopWithSuppressor(player)) {
            CorruptCopSuppressorState.begin(player.getUUID());
        }
    }

    @WrapOperation(
            method = TARGET_RECEIVE,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void habi$suppressGunSounds(
            Level instance,
            Player player,
            double x,
            double y,
            double z,
            SoundEvent sound,
            SoundSource source,
            float volume,
            float pitch,
            Operation<Void> original) {
        CorruptCopSuppressorState.ShotState state = CorruptCopSuppressorState.current();
        if (state != null) {
            if (sound == TMMSounds.ITEM_REVOLVER_CLICK) {
                return;
            }
            if (sound == TMMSounds.ITEM_REVOLVER_SHOOT && instance instanceof ServerLevel serverLevel) {
                ServerPlayer shooter = serverLevel.getServer().getPlayerList().getPlayer(state.shooterId);
                if (shooter != null) {
                    CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(shooter);
                    if (component != null && component.isSuppressorActive()) {
                        state.suppressed = true;
                        shooter.displayClientMessage(
                                Component.translatable("message.habi_role_port.corrupt_cop.suppressed_shot")
                                        .withStyle(ChatFormatting.DARK_GRAY),
                                true);
                        return;
                    }
                }
                CorruptCopSuppressorState.clear();
            }
        }
        original.call(instance, player, x, y, z, sound, source, volume, pitch);
    }

    @WrapOperation(
            method = TARGET_RECEIVE,
            at = @At(
                    value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/network/PacketTracker;sendToClient(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
                    remap = false))
    private void habi$suppressMuzzleFlash(
            ServerPlayer target, CustomPacketPayload payload, Operation<Void> original) {
        CorruptCopSuppressorState.ShotState state = CorruptCopSuppressorState.current();
        if (state != null && state.suppressed && payload instanceof ShootMuzzleS2CPayload) {
            return;
        }
        original.call(target, payload);
    }

    @Inject(method = TARGET_RECEIVE, at = @At("RETURN"), remap = false)
    private void habi$clearSuppressorState(
            GunShootPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci) {
        CorruptCopSuppressorState.clear();
    }

    @Unique
    private static boolean habi$isCorruptCopWithSuppressor(ServerPlayer player) {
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
