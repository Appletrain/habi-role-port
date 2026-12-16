package com.habi.roleport.mixin;

import com.habi.roleport.modifier.PortModifiers;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.game.roles.killer.insane_killer.InsaneKillerPlayerComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 上游亡语杀手只把假尸体状态同步给亡语杀手的观察者，且会在 {@code serverTick} 中
 * 对非亡语杀手角色立即清零 {@code isActive} / {@code deathState}。
 * 脑震荡会立即转职为失忆患者，因此倒地期间必须同步给所有客户端并阻止上游每 tick 清零。
 */
@Mixin(value = InsaneKillerPlayerComponent.class, remap = false)
public abstract class ConcussionFakeBodySyncMixin {
    @Inject(method = "shouldSyncWith", at = @At("HEAD"), cancellable = true)
    private void habi$syncConcussionBodyToEveryone(
            ServerPlayer viewer, CallbackInfoReturnable<Boolean> cir) {
        InsaneKillerPlayerComponent component = (InsaneKillerPlayerComponent) (Object) this;
        if (PortModifiers.isConcussionDown(component.getPlayer())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void habi$preserveConcussionFakeBody(CallbackInfo ci) {
        InsaneKillerPlayerComponent component = (InsaneKillerPlayerComponent) (Object) this;
        Player player = component.getPlayer();
        if (player != null && PortModifiers.isConcussionDown(player)) {
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.getNullable(player.level());
            if (gameWorld != null && gameWorld.isRunning() && GameUtils.isPlayerAliveAndSurvival(player)) {
                ci.cancel();
            }
        }
    }
}
