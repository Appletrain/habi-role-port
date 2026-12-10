package com.habi.roleport.mixin;

import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import com.habi.roleport.role.shop.PortShops;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 迷药手帕右键交互：统一转发至服务端强鉴权入口。 */
@Mixin(Player.class)
public class SedativeHandkerchiefItemUseMixin {
    @Inject(method = "interactOn", at = @At("HEAD"), cancellable = true)
    private void habi$onInteractWithEntity(
            Entity entity, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!(entity instanceof ServerPlayer serverTarget)) {
            return;
        }
        ItemStack itemInHand = player.getItemInHand(hand);
        if (!PortShops.isSedativeHandkerchief(itemInHand)) {
            return;
        }
        boolean success = KidnapperPlayerComponent.tryUseSedativeHandkerchief(
                serverPlayer, serverTarget, itemInHand);
        cir.setReturnValue(success ? InteractionResult.SUCCESS : InteractionResult.FAIL);
    }
}
