package com.habi.roleport.mixin;

import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 兜底拦截任何服务端 Player.drop 路径丢出清醒试剂（包括带物品关闭背包界面）。 */
@Mixin(Player.class)
public abstract class ClearMindedPotionPlayerDropMixin {
    @Inject(
            method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"),
            cancellable = true)
    private void habi$preventClearMindedPotionDrop(
            ItemStack stack,
            boolean throwRandomly,
            boolean retainOwnership,
            CallbackInfoReturnable<ItemEntity> cir) {
        Player self = (Player) (Object) this;
        var vampireComp = PortComponents.VAMPIRE.maybeGet(self).orElse(null);
        boolean embraceImmobilized = vampireComp != null && vampireComp.isImmobilized();
        if (self.level().isClientSide || (!PortShops.isClearMindedPotion(stack) && !embraceImmobilized)) {
            return;
        }
        ItemStack copy = stack.copy();
        if (!self.getInventory().add(copy)) {
            for (int i = 0; i < self.getInventory().getContainerSize(); i++) {
                if (self.getInventory().getItem(i).isEmpty()) {
                    self.getInventory().setItem(i, copy);
                    break;
                }
            }
        }
        if (self instanceof ServerPlayer sp) {
            sp.containerMenu.sendAllDataToRemote();
        }
        cir.setReturnValue(null);
    }
}
