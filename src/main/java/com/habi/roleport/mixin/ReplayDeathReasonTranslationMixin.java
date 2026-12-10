package com.habi.roleport.mixin;

import com.habi.roleport.HabiRolePort;
import io.wifi.starrailexpress.api.replay.GameReplayUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** 保证全部 6 种本模组自定义死因在战绩回放中可读且可本地化。 */
@Mixin(value = GameReplayUtils.class, remap = false)
public abstract class ReplayDeathReasonTranslationMixin {
    private static final Set<String> KNOWN_DEATH_REASONS = Set.of(
            "werewolf_counter",
            "insurgent_revenge",
            "blood_servant_sacrifice",
            "moon_duel_sacrifice",
            "moon_duel_timeout",
            "digested");

    @Inject(method = "getItemDisplayName", at = @At("HEAD"), cancellable = true, remap = false)
    private static void habi$translatePortedDeathReasons(
            ResourceLocation deathReason, CallbackInfoReturnable<Component> cir) {
        if (deathReason != null
                && HabiRolePort.MOD_ID.equals(deathReason.getNamespace())
                && KNOWN_DEATH_REASONS.contains(deathReason.getPath())) {
            cir.setReturnValue(Component.translatable("death_reason.habi_role_port." + deathReason.getPath()));
        }
    }
}
