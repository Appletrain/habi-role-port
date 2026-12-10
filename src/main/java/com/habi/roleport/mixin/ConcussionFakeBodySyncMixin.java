package com.habi.roleport.mixin;

import com.habi.roleport.modifier.PortModifiers;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.game.roles.killer.insane_killer.InsaneKillerPlayerComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 上游亡语杀手只把假尸体状态同步给亡语杀手的观察者。
 * 脑震荡会立即转职为失忆患者，因此倒地期间必须显式同步给所有客户端。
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
}
