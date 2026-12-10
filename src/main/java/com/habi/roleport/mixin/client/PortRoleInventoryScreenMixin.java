package com.habi.roleport.mixin.client;

import com.habi.roleport.client.PlayerPaginationHelper;
import com.habi.roleport.client.RoleScreenHelper;
import com.habi.roleport.client.widget.InstantKillerPlayerWidget;
import com.habi.roleport.client.widget.SilencerPlayerWidget;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.catalog.SilencerRole;
import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedHandledScreen;
import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.Color;
import java.awt.Point;
import java.util.Comparator;
import java.util.List;

/** 合并瞬杀师与静语者的背包玩家头像选择界面（消除在 LimitedInventoryScreen 上重复实现接口的方法冲突）。 */
@Mixin(LimitedInventoryScreen.class)
public abstract class PortRoleInventoryScreenMixin extends LimitedHandledScreen<InventoryMenu>
        implements PlayerPaginationHelper.ScreenWithChildren {
    @Unique
    private static final PlayerPaginationHelper.PaginationTextProvider TEXT_PROVIDER =
            new PlayerPaginationHelper.PaginationTextProvider() {
                @Override
                public String getPageTranslationKey() {
                    return "hud.pagination.page";
                }

                @Override
                public String getPrevTranslationKey() {
                    return "hud.pagination.prev";
                }

                @Override
                public String getNextTranslationKey() {
                    return "hud.pagination.next";
                }
            };

    @Shadow
    @Final
    public LocalPlayer player;

    @Unique
    private RoleScreenHelper<PlayerInfo> instantKillerHelper;

    @Unique
    private RoleScreenHelper<PlayerInfo> silencerHelper;

    public PortRoleInventoryScreenMixin(InventoryMenu handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
    }

    @Unique
    private RoleScreenHelper<PlayerInfo> getInstantKillerHelper() {
        if (instantKillerHelper == null) {
            instantKillerHelper = new RoleScreenHelper<>(
                    player,
                    InstantKillerRole.INSTANCE,
                    this::createInstantKillerWidget,
                    TEXT_PROVIDER,
                    (ctx, pt) -> drawHint(ctx, pt, "hud.habi_role_port.instant_killer.player_selection", Color.CYAN),
                    this::getEligiblePlayers);
        }
        return instantKillerHelper;
    }

    @Unique
    private RoleScreenHelper<PlayerInfo> getSilencerHelper() {
        if (silencerHelper == null) {
            silencerHelper = new RoleScreenHelper<>(
                    player,
                    SilencerRole.INSTANCE,
                    this::createSilencerWidget,
                    TEXT_PROVIDER,
                    (ctx, pt) -> drawHint(ctx, pt, "hud.habi_role_port.silencer.player_selection", Color.GRAY),
                    this::getEligiblePlayers);
        }
        return silencerHelper;
    }

    @Unique
    private InstantKillerPlayerWidget createInstantKillerWidget(int x, int y, PlayerInfo info, int index) {
        InstantKillerPlayerWidget widget =
                new InstantKillerPlayerWidget((LimitedInventoryScreen) (Object) this, x, y, info);
        habi$addDrawableChild(widget);
        return widget;
    }

    @Unique
    private SilencerPlayerWidget createSilencerWidget(int x, int y, PlayerInfo info, int index) {
        SilencerPlayerWidget widget =
                new SilencerPlayerWidget((LimitedInventoryScreen) (Object) this, x, y, info);
        habi$addDrawableChild(widget);
        return widget;
    }

    @Unique
    private static void drawHint(GuiGraphics context, Point point, String key, Color color) {
        Minecraft client = Minecraft.getInstance();
        Component text = Component.translatable(key);
        int textWidth = client.font.width(text);
        context.drawString(client.font, text, point.x - textWidth / 2, point.y + 40, color.getRGB());
    }

    @Unique
    private List<PlayerInfo> getEligiblePlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null || client.player == null) {
            return List.of();
        }
        return client.getConnection().getListedOnlinePlayers().stream()
                .filter(a -> !a.getProfile().getId().equals(player.getUUID()))
                .sorted(Comparator.<PlayerInfo, Boolean>comparing(a -> a.getGameMode() != GameType.ADVENTURE)
                        .thenComparing(a -> a.getProfile().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void habi$onRender(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        getInstantKillerHelper().onRender(context, this);
        getSilencerHelper().onRender(context, this);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void habi$onInit(CallbackInfo ci) {
        if (instantKillerHelper != null) {
            instantKillerHelper.getPaginationHelper().clearManagedWidgets(this);
        }
        if (silencerHelper != null) {
            silencerHelper.getPaginationHelper().clearManagedWidgets(this);
        }
        getInstantKillerHelper().onInit(this);
        getSilencerHelper().onInit(this);
    }

    @Unique
    @Override
    public void habi$addDrawableChild(Button button) {
        super.addRenderableWidget(button);
    }

    @Unique
    @Override
    public void habi$removeDrawableChild(Button button) {
        super.removeWidget(button);
    }

    @Unique
    @Override
    public void habi$clearChildren() {
        super.clearWidgets();
    }
}
