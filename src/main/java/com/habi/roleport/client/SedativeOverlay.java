package com.habi.roleport.client;

import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class SedativeOverlay {
    private SedativeOverlay() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        var minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null
                || RoleClient.game() == null
                || !RoleClient.game().isRunning()
                || !PlayerParticipation.isActive(player)) {
            return;
        }
        KidnapperPlayerComponent component = PortComponents.KIDNAPPER.peek(player);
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

        int balance = SREPlayerShopComponent.KEY.get(player).balance;
        int cost = KidnapperPlayerComponent.RANSOM_COST;
        Component ransom = Component.translatable(balance >= cost
                ? "hud.habi_role_port.sedative.ransom_ready" : "hud.habi_role_port.sedative.ransom_short", balance, cost);
        graphics.drawCenteredString(minecraft.font, ransom, width / 2, height / 2 + 26,
                balance >= cost ? 0xFF55FF55 : 0xFFFFAA55);
    }
}
