package com.habi.roleport.client.widget;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.List;

/** 背包选人头像控件共享基类（使用 SRE 的 ShopEntry 避免对 wathe 产生未声明依赖）。 */
public abstract class AbstractRolePlayerWidget extends Button {
    public final LimitedInventoryScreen screen;
    public final PlayerInfo targetPlayer;
    private Component displayText = Component.empty();
    private List<FormattedCharSequence> cachedLines = new ArrayList<>();

    protected AbstractRolePlayerWidget(
            LimitedInventoryScreen screen,
            int x,
            int y,
            PlayerInfo targetPlayer,
            OnPress onPress) {
        super(
                x,
                y,
                16,
                16,
                Component.nullToEmpty(targetPlayer.getProfile().getName()),
                onPress,
                DEFAULT_NARRATION);
        this.screen = screen;
        this.targetPlayer = targetPlayer;
        if (isTargetDead(targetPlayer)) {
            setDisplayText(Component.translatable("hud.general.dead").withStyle(ChatFormatting.DARK_RED));
        } else if (SREClient.gameComponent != null
                && SREClient.gameComponent.isKillerTeam(targetPlayer.getProfile().getId())) {
            setDisplayText(Component.translatable("hud.general.killer_friend").withStyle(ChatFormatting.GOLD));
        }
    }

    /** 与 {@code GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit} 对齐：ADVENTURE 与 SURVIVAL 均视为存活。 */
    public static boolean isTargetDead(PlayerInfo info) {
        if (info == null) {
            return true;
        }
        GameType gm = info.getGameMode();
        return gm != GameType.ADVENTURE && gm != GameType.SURVIVAL;
    }

    protected final void renderUnlockedAvatar(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        context.blitSprite(ShopEntry.Type.POISON.getTexture(), this.getX() - 7, this.getY() - 7, 30, 30);
        PlayerFaceRenderer.draw(context, targetPlayer.getSkin().texture(), this.getX(), this.getY(), 16);
        if (this.isHovered()) {
            drawShopSlotHighlight(context, this.getX(), this.getY());
            Font font = Minecraft.getInstance().font;
            String name = targetPlayer.getProfile().getName();
            context.renderTooltip(
                    font,
                    Component.nullToEmpty(name),
                    this.getX() - 4 - font.width(name) / 2,
                    this.getY() - 9);
        }
    }

    protected final void renderDimmedAvatar(GuiGraphics context) {
        context.setColor(0.25f, 0.25f, 0.25f, 0.5f);
        context.blitSprite(ShopEntry.Type.POISON.getTexture(), this.getX() - 7, this.getY() - 7, 30, 30);
        PlayerFaceRenderer.draw(context, targetPlayer.getSkin().texture(), this.getX(), this.getY(), 16);
        context.setColor(1f, 1f, 1f, 1f);
    }

    protected final void drawShopSlotHighlight(GuiGraphics context, int x, int y) {
        int color = -1862287543;
        context.fillGradient(RenderType.guiOverlay(), x, y, x + 16, y + 14, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), x, y + 14, x + 15, y + 15, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), x, y + 15, x + 14, y + 16, color, color, 0);
    }

    public final void setDisplayText(Component text) {
        this.displayText = text;
        this.cachedLines.clear();
    }

    protected final void renderDisplayText(GuiGraphics context) {
        if (displayText == null || displayText.getString().isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        if (cachedLines.isEmpty()) {
            cachedLines = font.split(displayText, 50);
        }
        int startY = this.getY() + this.getHeight() + 4;
        for (int i = 0; i < cachedLines.size(); i++) {
            var line = cachedLines.get(i);
            int lineWidth = font.width(line);
            int x = this.getX() + (this.getWidth() - lineWidth) / 2;
            int y = startY + i * (font.lineHeight + 1);
            context.fill(x - 2, y - 1, x + lineWidth + 2, y + font.lineHeight + 1, 0x80000000);
            context.drawString(font, line, x, y, 0xFFFFFF, true);
        }
    }

    @Override
    public void renderString(GuiGraphics context, Font textRenderer, int color) {}
}
