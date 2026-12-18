package com.habi.roleport.client.hud;

import com.habi.roleport.role.catalog.KidnapperRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 绑匪 HUD（2026-11-09 用户要求：解绑时间要给个小提示）。
 *  - 绑匪自己：临时护盾剩余秒数（护盾破/到期 -> 人质立刻解绑，见 KidnapperPlayerComponent#breakShield）
 *  - 人质自己：迷药束缚剩余秒数 + 60 秒进度条
 * 数据全部来自 CCA 同步（writeToSyncNbt 有 SedativeTicks / HasShield / ShieldTicks），不额外发包。
 */
public final class KidnapperHud {
    private static final int SEDATIVE_TOTAL_TICKS = 60 * 20;
    private static final int BAR_WIDTH = 132;
    private static final int BAR_HEIGHT = 5;

    private KidnapperHud() {}

    public static void register() {
        // 绑匪视角：护盾剩余
        RoleHudRenderCallback.EVENT.register(KidnapperRole.ID, (guiGraphics, deltaTracker) -> {
            try {
                Minecraft client = Minecraft.getInstance();
                if (client.player == null) {
                    return;
                }
                KidnapperPlayerComponent component = PortComponents.KIDNAPPER.peek(client.player);
                if (component == null || !component.hasTemporaryShield()) {
                    return;
                }
                int x = client.getWindow().getGuiScaledWidth() - 132;
                int y = client.getWindow().getGuiScaledHeight() - 62;
                Component text = Component.translatable("hud.habi_role_port.kidnapper.shield",
                        component.getShieldRemainingSeconds()).withStyle(ChatFormatting.AQUA);
                guiGraphics.drawString(client.font, text, x, y, 0xFFFFFF);
            } catch (RuntimeException ignored) {
                // HUD 渲染失败不能影响游戏
            }
        });

        // 人质视角：迷药束缚剩余（全局 HUD，因为他不是绑匪职业）
        HudRenderCallback.EVENT.register((guiGraphics, tickCounter) -> {
            try {
                Minecraft client = Minecraft.getInstance();
                if (client.player == null || client.options.hideGui || client.screen != null) {
                    return;
                }
                KidnapperPlayerComponent component = PortComponents.KIDNAPPER.peek(client.player);
                if (component == null || !component.isUnderSedativeEffect()) {
                    return;
                }

                int remainingTicks = component.getSedativeRemainingTicks();
                int seconds = Math.max(0, (remainingTicks + 19) / 20);
                Component text = Component.translatable("hud.habi_role_port.kidnapper.sedative", seconds)
                        .withStyle(ChatFormatting.RED);

                int width = client.getWindow().getGuiScaledWidth();
                int height = client.getWindow().getGuiScaledHeight();
                int x = (width - BAR_WIDTH) / 2;
                int y = height - 58;

                guiGraphics.drawCenteredString(client.font, text, width / 2, y - 12, 0xFFFFFF);
                guiGraphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, 0xC0101418);
                guiGraphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xFF2A3038);
                float ratio = Math.max(0.0F, Math.min(1.0F, remainingTicks / (float) SEDATIVE_TOTAL_TICKS));
                int filled = (int) (BAR_WIDTH * ratio);
                if (filled > 0) {
                    guiGraphics.fill(x, y, x + filled, y + BAR_HEIGHT, 0xFFB03A2E);
                }
            } catch (RuntimeException ignored) {
                // HUD 渲染失败不能影响游戏
            }
        });
    }
}