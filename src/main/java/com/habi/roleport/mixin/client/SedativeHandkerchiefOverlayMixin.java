package com.habi.roleport.mixin.client;

import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 迷药手帕效果期间渲染全黑覆盖层（挂在 Gui.render 尾部以兼容 MC 1.21.1 分层渲染并避免遮挡后续 Screen）。 */
@Mixin(Gui.class)
public class SedativeHandkerchiefOverlayMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "render", at = @At("TAIL"))
    private void habi$renderSedativeOverlay(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        Player player = minecraft.player;
        if (player == null
                || SREClient.gameComponent == null
                || !SREClient.gameComponent.isRunning()
                || !GameUtils.isPlayerAliveAndSurvival(player)) {
            return;
        }
        KidnapperPlayerComponent component = PortComponents.KIDNAPPER.get(player);
        if (component == null || !component.isUnderSedativeEffect()) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.fill(0, 0, width, height, 0xFF000000);

        Component title = Component.translatable("hud.habi_role_port.sedative.blackout_title");
        graphics.drawCenteredString(minecraft.font, title, width / 2, height / 2 - 20, 0xFFFF5555);

        int remainingSeconds = component.getSedativeRemainingSeconds();
        Component timeText = Component.translatable("hud.habi_role_port.sedative.remaining_time", remainingSeconds);
        graphics.drawCenteredString(minecraft.font, timeText, width / 2, height / 2 + 10, 0xFFAAAAAA);
    }
}
