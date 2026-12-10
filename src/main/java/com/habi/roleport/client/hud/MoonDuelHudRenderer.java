package com.habi.roleport.client.hud;

import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 月圆对决倒计时 HUD 渲染器：直接读取组件时间，无每帧反射开销。 */
public final class MoonDuelHudRenderer {
    private MoonDuelHudRenderer() {}

    public static void render(GuiGraphics guiGraphics, float tickDelta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || mc.player == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(mc.level);
        if (game == null || !game.isRunning()) {
            return;
        }
        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(mc.level);
        if (duel == null || !duel.isMoonDuelActive()) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        renderCountdown(guiGraphics, mc, screenWidth, screenHeight, duel);
        renderDuelStatus(guiGraphics, mc, screenWidth, screenHeight);
    }

    private static void renderCountdown(
            GuiGraphics guiGraphics,
            Minecraft mc,
            int screenWidth,
            int screenHeight,
            MoonDuelWorldComponent duel) {
        int timeRemaining = Math.max(0, duel.getDuelTimeRemaining());
        int totalSeconds = timeRemaining / 20;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;

        String timeText = String.format("%02d:%02d", minutes, seconds);
        ChatFormatting color;
        if (minutes > 1) {
            color = ChatFormatting.GREEN;
        } else if (minutes > 0 || seconds > 30) {
            color = ChatFormatting.YELLOW;
        } else {
            color = ChatFormatting.RED;
        }

        Component timeComponent = Component.literal(timeText).withStyle(color, ChatFormatting.BOLD);
        int x = screenWidth / 2;
        int y = screenHeight / 4;

        guiGraphics.fill(x - 50, y - 10, x + 50, y + 20, 0x80000000);
        guiGraphics.drawCenteredString(mc.font, timeComponent, x, y, 0xFFFFFF);

        Component title = Component.translatable("message.habi_role_port.moon_duel.title")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        guiGraphics.drawCenteredString(mc.font, title, x, y - 20, 0xFFFFFF);
    }

    private static void renderDuelStatus(
            GuiGraphics guiGraphics, Minecraft mc, int screenWidth, int screenHeight) {
        Component status = Component.translatable("hud.habi_role_port.moon_duel.status")
                .withStyle(ChatFormatting.GOLD);
        guiGraphics.drawCenteredString(mc.font, status, screenWidth / 2, screenHeight / 4 + 30, 0xFFFFFF);
    }
}
