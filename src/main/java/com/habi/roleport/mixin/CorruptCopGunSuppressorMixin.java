package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.event.CorruptCopSuppressorState;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.PacketTracker;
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
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 黑警消音器唯一权威拦截入口：
 * <ol>
 *   <li>在开火点（越过冷却/空枪/早退后）原子消耗 1 发消音子弹并静音枪声；</li>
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

    @Redirect(
            method = TARGET_RECEIVE,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 0))
    private void habi$suppressClickSound(
            Level instance,
            Player player,
            double x,
            double y,
            double z,
            SoundEvent sound,
            SoundSource source,
            float volume,
            float pitch) {
        if (CorruptCopSuppressorState.current() != null) {
            return;
        }
        instance.playSound(player, x, y, z, sound, source, volume, pitch);
    }

    @Redirect(
            method = TARGET_RECEIVE,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V",
                    ordinal = 1))
    private void habi$suppressShootSoundAndConsume(
            Level instance,
            Player player,
            double x,
            double y,
            double z,
            SoundEvent sound,
            SoundSource source,
            float volume,
            float pitch) {
        CorruptCopSuppressorState.ShotState state = CorruptCopSuppressorState.current();
        if (state != null && instance instanceof ServerLevel serverLevel) {
            ServerPlayer shooter = serverLevel.getServer().getPlayerList().getPlayer(state.shooterId);
            if (shooter != null) {
                CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(shooter);
                if (component != null && component.useSuppressorBullet()) {
                    state.consumed = true;
                    shooter.displayClientMessage(
                            Component.translatable(
                                            "message.habi_role_port.corrupt_cop.suppressed_shot",
                                            component.getSuppressorBulletCount())
                                    .withStyle(ChatFormatting.DARK_GRAY),
                            true);
                    return;
                }
            }
            CorruptCopSuppressorState.clear();
        }
        instance.playSound(player, x, y, z, sound, source, volume, pitch);
    }

    @Redirect(
            method = TARGET_RECEIVE,
            at = @At(
                    value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/network/PacketTracker;sendToClient(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V",
                    remap = false))
    private void habi$suppressMuzzleFlash(ServerPlayer target, CustomPacketPayload payload) {
        CorruptCopSuppressorState.ShotState state = CorruptCopSuppressorState.current();
        if (state != null && state.consumed && payload instanceof ShootMuzzleS2CPayload) {
            return;
        }
        PacketTracker.sendToClient(target, payload);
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
        return component != null && component.getSuppressorBulletCount() > 0;
    }
}
