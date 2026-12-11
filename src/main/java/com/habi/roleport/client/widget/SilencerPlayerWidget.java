package com.habi.roleport.client.widget;

import com.habi.roleport.net.payload.SilencerSelectC2SPacket;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.silencer.SilencerPlayerComponent;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess.CustomSeatState;
import com.habitrain.core.client.gui.InventoryShopLayoutAccess.SeatBadgeKind;
import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import org.agmas.noellesroles.init.ModEffects;

import java.util.UUID;

/** 静语者背包头像：未冷却时点击标记；标记窗口内放行已标记目标的二段点击以完成静语。 */
public class SilencerPlayerWidget extends AbstractRolePlayerWidget {
    public SilencerPlayerWidget(LimitedInventoryScreen screen, int x, int y, PlayerInfo targetPlayer) {
        super(
                screen,
                x,
                y,
                targetPlayer,
                button -> {
                    LocalPlayer player = Minecraft.getInstance().player;
                    if (player == null || player.hasEffect(ModEffects.SAFE_TIME)) {
                        return;
                    }
                    SilencerPlayerComponent comp = PortComponents.SILENCER.get(player);
                    if (comp == null) {
                        return;
                    }
                    UUID targetId = targetPlayer.getProfile().getId();
                    boolean cool = comp.isMarkCooldown();
                    boolean marked = comp.hasMarkedTarget() && targetId.equals(comp.getMarkedTargetUuid());
                    if (!cool || marked) {
                        ClientPlayNetworking.send(new SilencerSelectC2SPacket(targetId));
                    }
                });
        syncCustomSeatState();
    }

    public void syncCustomSeatState() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        SilencerPlayerComponent comp = PortComponents.SILENCER.get(player);
        boolean dead = targetPlayer.getGameMode() != GameType.ADVENTURE;
        boolean cool = comp != null && comp.isMarkCooldown();
        boolean marked = !dead && comp != null
                && comp.hasMarkedTarget()
                && targetPlayer.getProfile().getId().equals(comp.getMarkedTargetUuid());
        boolean dimmed = dead || (cool && !marked) || player.hasEffect(ModEffects.SAFE_TIME);
        InventoryShopLayoutAccess.setCustomSeatState(this, new CustomSeatState(
                dead ? SeatBadgeKind.DEAD : (marked ? SeatBadgeKind.MARKED : SeatBadgeKind.NONE),
                marked ? Component.translatable("inventory.habitrain_core.player_strip.badge.marked") : null,
                marked ? Component.translatable("widget.general.select") : null,
                dimmed
        ));
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        SilencerPlayerComponent comp = PortComponents.SILENCER.get(player);
        boolean cool = comp != null && comp.isMarkCooldown();
        boolean marked = comp != null
                && comp.hasMarkedTarget()
                && targetPlayer.getProfile().getId().equals(comp.getMarkedTargetUuid());

        boolean clickable = !player.hasEffect(ModEffects.SAFE_TIME) && (!cool || marked);
        if (clickable) {
            renderUnlockedAvatar(context, mouseX, mouseY, delta);
            if (marked) {
                context.renderTooltip(
                        Minecraft.getInstance().font,
                        Component.translatable("widget.general.select"),
                        this.getX() - 4,
                        this.getY() - 9);
                drawShopSlotHighlight(context, this.getX(), this.getY());
            }
        } else {
            renderDimmedAvatar(context);
        }
        renderDisplayText(context);
    }
}
