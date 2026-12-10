package com.habi.roleport.mixin;

import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 月圆对决伤害阶段隔离：防止第三方攻击造成伤害、击退或武器命中副作用。 */
@Mixin(LivingEntity.class)
public class MoonDuelDamageMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void habi$isolateMoonDuelCombat(
            DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Player victim) || victim.level().isClientSide) {
            return;
        }
        Player attacker = source.getEntity() instanceof Player player ? player : null;
        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(victim.level());
        if (duel != null && !duel.allowDamageBetween(victim, attacker)) {
            cir.setReturnValue(false);
        }
    }
}
