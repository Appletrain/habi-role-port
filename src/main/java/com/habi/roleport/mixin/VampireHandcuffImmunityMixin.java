package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.content.item.HandCuffsItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 德古拉在月圆对决期间免疫手铐。 */
@Mixin(HandCuffsItem.class)
public abstract class VampireHandcuffImmunityMixin {
    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void habi$preventHandcuffOnVampireDuringMoonDuel(
            ItemStack stack,
            Player user,
            LivingEntity entity,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!(entity instanceof Player target) || target.level() == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        if (game == null || !game.isRunning()) {
            return;
        }
        if (VampireRole.INSTANCE == null || !game.isRole(target, VampireRole.INSTANCE)) {
            return;
        }
        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(target.level());
        if (duel == null || !duel.isMoonDuelActive() || !duel.isDuelist(target.getUUID())) {
            return;
        }
        if (!target.level().isClientSide) {
            user.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.handcuff_immune_user")
                            .withStyle(ChatFormatting.RED),
                    true);
            target.displayClientMessage(
                    Component.translatable("message.habi_role_port.vampire.handcuff_immune_self")
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
        cir.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = "hasHandCuff", at = @At("HEAD"), cancellable = true, remap = false)
    private static void habi$ignoreHandcuffOnVampireDuringMoonDuel(
            Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null || player.level() == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) {
            return;
        }
        if (VampireRole.INSTANCE == null || !game.isRole(player, VampireRole.INSTANCE)) {
            return;
        }
        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(player.level());
        if (duel != null && duel.isMoonDuelActive() && duel.isDuelist(player.getUUID())) {
            cir.setReturnValue(false);
        }
    }
}
