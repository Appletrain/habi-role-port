package com.habi.roleport.mixin.client;

import com.habi.roleport.client.PortClientScreens;
import com.habi.roleport.role.component.PortComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 被吞噬时禁用游戏内聊天/背包等交互界面，但放行暂停/设置/断线/死亡等系统界面。 */
@Mixin(Minecraft.class)
public class SwallowedPlayerScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void habi$blockScreensWhileSwallowed(Screen screen, CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (PortClientScreens.isAllowedSystemScreen(screen) || client.player == null) {
            return;
        }
        if (PortComponents.SWALLOWED.get(client.player).isSwallowed()) {
            ci.cancel();
        }
    }
}
