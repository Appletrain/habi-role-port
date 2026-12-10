package com.habi.roleport.mixin.client;

import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.client.gui.RoleNameRenderer;
import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the match visible from Taotie's belly while disabling the upstream
 * death-spectator crosshair HUD that reveals a targeted player's identity.
 */
@Mixin(value = RoleNameRenderer.class, remap = false)
public abstract class SwallowedRoleNameHudMixin {
    @Inject(method = "renderHud", at = @At("HEAD"), cancellable = true, remap = false)
    private static void habi$hideTargetIdentityWhileSwallowed(
            Font font,
            LocalPlayer viewer,
            FakeGuiGraphics graphics,
            DeltaTracker deltaTracker,
            CallbackInfo ci) {
        if (viewer != null && PortComponents.SWALLOWED.get(viewer).isSwallowed()) {
            ci.cancel();
        }
    }
}
