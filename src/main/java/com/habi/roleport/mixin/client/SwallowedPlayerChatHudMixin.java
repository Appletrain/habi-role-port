package com.habi.roleport.mixin.client;

import com.habi.roleport.role.component.PortComponents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 腹中状态不渲染聊天栏，避免看见文字气泡和聊天事件。 */
@Mixin(Gui.class)
public class SwallowedPlayerChatHudMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
    private void habi$hideChatWhileSwallowed(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (minecraft.player != null && PortComponents.SWALLOWED.get(minecraft.player).isSwallowed()) {
            ci.cancel();
        }
    }
}
