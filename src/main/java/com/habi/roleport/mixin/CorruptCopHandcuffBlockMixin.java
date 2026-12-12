package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.CorruptCopRole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.content.item.HandCuffsItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 禁止黑警使用手铐（与商店移除、拆铐移除及拾取拦截形成完整防线）。 */
@Mixin(HandCuffsItem.class)
public abstract class CorruptCopHandcuffBlockMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void habi$blockCorruptCopUseHandcuffs(
            Level level,
            Player user,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (habi$isCorruptCopBlocked(user)) {
            if (!level.isClientSide) {
                user.displayClientMessage(
                        Component.translatable("message.habi_role_port.corrupt_cop.cannot_use_handcuffs")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            cir.setReturnValue(InteractionResultHolder.fail(user.getItemInHand(hand)));
        }
    }

    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void habi$blockCorruptCopCuffTarget(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (habi$isCorruptCopBlocked(user)) {
            if (!user.level().isClientSide) {
                user.displayClientMessage(
                        Component.translatable("message.habi_role_port.corrupt_cop.cannot_use_handcuffs")
                                .withStyle(ChatFormatting.RED),
                        true);
            }
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Unique
    private static boolean habi$isCorruptCopBlocked(Player user) {
        if (user == null || user.isCreative() || user.level() == null || CorruptCopRole.INSTANCE == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(user.level());
        return game != null && game.isRunning() && game.isRole(user, CorruptCopRole.INSTANCE);
    }
}
