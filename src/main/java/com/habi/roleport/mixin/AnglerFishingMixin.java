package com.habi.roleport.mixin;

import com.habi.roleport.role.AnglerFishing;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FishingHook.class, priority = 1500)
public abstract class AnglerFishingMixin {
    @Shadow private int nibble;
    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void habi$anglerRetrieve(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        Integer cost = AnglerFishing.retrieve((FishingHook) (Object) this, rod, nibble);
        if (cost != null) cir.setReturnValue(cost);
    }
}
