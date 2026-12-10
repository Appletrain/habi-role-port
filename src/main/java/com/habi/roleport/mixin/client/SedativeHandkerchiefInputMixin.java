package com.habi.roleport.mixin.client;

import com.habi.roleport.client.PortClientScreens;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 迷药手帕效果期间禁用游戏内交互界面（放行暂停/设置/断线/加载等系统界面）。 */
@Mixin(Minecraft.class)
public class SedativeHandkerchiefInputMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void habi$blockScreensWhileSedated(Screen screen, CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (PortClientScreens.isAllowedSystemScreen(screen) || client.player == null) {
            return;
        }
        KidnapperPlayerComponent component = PortComponents.KIDNAPPER.get(client.player);
        if (component != null && component.isUnderSedativeEffect()) {
            ci.cancel();
        }
    }
}
