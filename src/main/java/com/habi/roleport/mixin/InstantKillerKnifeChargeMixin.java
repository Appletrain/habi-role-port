package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.InstantKillerRole;
import io.wifi.starrailexpress.api.impl.KnifeChargeableItem;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 瞬杀师双端蓄力时间对齐：客户端与服务端同为 5 ticks（约 0.25s）。 */
@Mixin(value = KnifeChargeableItem.class, remap = false)
public class InstantKillerKnifeChargeMixin {
    @Inject(method = "getMaxChargeTime", at = @At("RETURN"), cancellable = true, remap = false)
    private void habi$fixedChargeForInstantKiller(
            ItemStack stack, Player player, CallbackInfoReturnable<Integer> cir) {
        if (player == null || player.level() == null || InstantKillerRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game != null && game.isRole(player, InstantKillerRole.INSTANCE)) {
            cir.setReturnValue(5);
        }
    }
}
