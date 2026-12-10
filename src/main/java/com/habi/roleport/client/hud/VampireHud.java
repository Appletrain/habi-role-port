package com.habi.roleport.client.hud;

import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.vampire.VampirePlayerComponent;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/** 德古拉 HUD：剩余初拥次数 / 冷却 / 定身。 */
public final class VampireHud {
    private VampireHud() {}

    public static void register() {
        RoleHudRenderCallback.EVENT.register(VampireRole.ID, (guiGraphics, deltaTracker) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || SREClient.gameComponent == null) {
                return;
            }
            try {
                if (!SREClient.isPlayerAliveAndInSurvival()) {
                    return;
                }
            } catch (RuntimeException t) {
                if (client.player.isSpectator() || !client.player.isAlive()) {
                    return;
                }
            }

            VampirePlayerComponent component = PortComponents.VAMPIRE.get(client.player);
            int x = client.getWindow().getGuiScaledWidth() - 120;
            int y = client.getWindow().getGuiScaledHeight() - 60;

            int remainingUses = component.getRemainingUses();
            Component usesText = Component.translatable("hud.habi_role_port.vampire.uses_left", remainingUses)
                    .withStyle(remainingUses > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED);
            guiGraphics.drawString(client.font, usesText, x, y, 0xFFFFFF);

            int cooldownRemaining = component.getSkillCooldownRemaining();
            if (cooldownRemaining > 0) {
                Component cooldownText = Component.translatable(
                                "hud.habi_role_port.vampire.cooldown", cooldownRemaining)
                        .withStyle(ChatFormatting.RED);
                guiGraphics.drawString(client.font, cooldownText, x, y + 12, 0xFFFFFF);
            } else if (remainingUses > 0) {
                Component readyText = Component.translatable("hud.habi_role_port.vampire.ready")
                        .withStyle(ChatFormatting.GREEN);
                guiGraphics.drawString(client.font, readyText, x, y + 12, 0xFFFFFF);
            }

            int immobilizeRemaining = component.getImmobilizeDurationRemaining();
            if (immobilizeRemaining > 0) {
                Component immobilizeText = Component.translatable(
                                "hud.habi_role_port.vampire.immobilize", immobilizeRemaining)
                        .withStyle(ChatFormatting.DARK_RED);
                guiGraphics.drawString(client.font, immobilizeText, x, y + 24, 0xFFFFFF);
            }
        });
    }
}
