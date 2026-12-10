package com.habi.roleport.mixin.client;

import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;

/**
 * Prevents Taotie's swallowed spectator state from granting the upstream
 * death-spectator/instinct outline. No role or vision state is changed, so
 * the viewer's original highlight rules apply again immediately on release.
 */
@Mixin(value = SREClient.class, remap = false)
public abstract class SwallowedInstinctHighlightMixin {
    @Inject(
            method = {"getCachedInstinctHighlight", "getInstinctHighlight"},
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void habi$hideInstinctHighlightsWhileSwallowed(
            Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        var viewer = Minecraft.getInstance().player;
        if (viewer != null && PortComponents.SWALLOWED.get(viewer).isSwallowed()) {
            cir.setReturnValue(OptionalInt.empty());
        }
    }
}
