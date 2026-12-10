package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 防止德古拉在月圆对决期间受到手铐减速/挖掘疲劳等效果影响（addEffect 定义于 LivingEntity）。 */
@Mixin(LivingEntity.class)
public abstract class VampireHandcuffEffectMixin {
    @Inject(
            method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void habi$preventHandcuffEffectsOnVampireDuringMoonDuel(
            MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Player player) || player.level() == null) {
            return;
        }
        if (effect == null
                || (!effect.getEffect().is(MobEffects.MOVEMENT_SLOWDOWN)
                        && !effect.getEffect().is(MobEffects.DIG_SLOWDOWN))) {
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
