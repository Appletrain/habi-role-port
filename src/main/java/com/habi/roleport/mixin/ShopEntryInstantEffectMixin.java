package com.habi.roleport.mixin;

import com.habi.roleport.role.shop.InstantEffectShopItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 安全兜底：仅拦截未覆写 {@link ShopEntry#onBuy} 的基础 {@link ShopEntry} 实体购买，
 * 绝不以全局 {@code @Redirect} 劫持第三方模组自定义商店子类的 {@code onBuy}。
 */
@Mixin(value = ShopEntry.class, remap = false)
public class ShopEntryInstantEffectMixin {
    @Inject(method = "onBuy", at = @At("HEAD"), cancellable = true, remap = false)
    private void habi$instantEffectInsteadOfGiveItem(Player player, CallbackInfoReturnable<Boolean> cir) {
        ShopEntry self = (ShopEntry) (Object) this;
        if (player == null || player.level().isClientSide || self.getClass() != ShopEntry.class) {
            return;
        }
        Boolean handled = InstantEffectShopItems.tryActivate(player, self.stack());
        if (handled != null) {
            cir.setReturnValue(handled);
        }
    }
}
