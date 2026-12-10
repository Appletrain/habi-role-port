package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.werewolf.WerewolfPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 范海辛仅在月圆对决胜利或德古拉死亡后可拾取左轮。 */
@Mixin(value = SREGameWorldComponent.class, remap = false)
public class WerewolfRevolverPickupMixin {
    @Inject(method = "canPickUpRevolver", at = @At("RETURN"), cancellable = true, remap = false)
    private void habi$allowMoonWinnerPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null || WerewolfRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = (SREGameWorldComponent) (Object) this;
        if (game.isRole(player, WerewolfRole.INSTANCE)) {
            WerewolfPlayerComponent werewolfComp = PortComponents.WEREWOLF.get(player);
            if (werewolfComp != null) {
                cir.setReturnValue(werewolfComp.hasEnhancedPerception() || werewolfComp.canPickUpRevolver());
            }
        }
    }
}
