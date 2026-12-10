package com.habi.roleport.mixin.client;

import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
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

/** 迷药手帕效果期间不渲染聊天栏 */
@Mixin(Gui.class)
public class SedativeHandkerchiefChatHudMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
    private void habi$hideChatWhileSedated(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (minecraft.player != null) {
            KidnapperPlayerComponent component = PortComponents.KIDNAPPER.get(minecraft.player);
            if (component != null && component.isUnderSedativeEffect()) {
                ci.cancel();
            }
        }
    }
}