package com.habi.roleport.client.widget;

import com.habi.roleport.net.payload.InstantKillerSelectC2SPacket;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess.CustomSeatState;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess.SeatBadgeKind;
import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.init.ModEffects;

/** 瞬杀师背包头像：点击瞬移到目标身后。 */
public class InstantKillerPlayerWidget extends AbstractRolePlayerWidget {
    public InstantKillerPlayerWidget(LimitedInventoryScreen screen, int x, int y, PlayerInfo targetPlayer) {
        super(
                screen,
                x,
                y,
                targetPlayer,
                button -> {
                    LocalPlayer player = Minecraft.getInstance().player;
                    if (player == null) {
                        return;
                    }
                    if (player.hasEffect(ModEffects.SAFE_TIME)) {
                        player.displayClientMessage(
                                Component.translatable("message.habi_role_port.instant_killer.safe_time")
                                        .withStyle(ChatFormatting.RED),
                                true);
                        return;
                    }
                    ClientPlayNetworking.send(
                            new InstantKillerSelectC2SPacket(targetPlayer.getProfile().getId()));
                });
        syncCustomSeatState();
    }

    public void syncCustomSeatState() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        boolean dead = isTargetDead(targetPlayer);
        boolean safeTime = player.hasEffect(ModEffects.SAFE_TIME);
        boolean dimmed = dead || safeTime;
        InventoryShopLayoutAccess.setCustomSeatState(this, new CustomSeatState(
                dead ? SeatBadgeKind.DEAD : SeatBadgeKind.NONE,
                null,
                safeTime ? Component.translatable("message.habi_role_port.instant_killer.safe_time") : null,
                dimmed
        ));
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.hasEffect(ModEffects.SAFE_TIME)) {
            return;
        }
        renderUnlockedAvatar(context, mouseX, mouseY, delta);
        renderDisplayText(context);
    }
}
