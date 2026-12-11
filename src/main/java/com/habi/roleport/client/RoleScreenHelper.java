package com.habi.roleport.client;

import com.habitrain.core.client.gui.InventoryShopLayoutAccess;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

import java.awt.Point;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** 角色背包界面通用分页逻辑。 */
public class RoleScreenHelper<T> {
    private final LocalPlayer player;
    private final PlayerPaginationHelper<T> paginationHelper;
    private final SRERole role;
    private final BiConsumer<GuiGraphics, Point> extraDrawer;
    private final Supplier<List<T>> entriesSupplier;

    public RoleScreenHelper(
            LocalPlayer player,
            SRERole role,
            PlayerPaginationHelper.PlayerWidgetCreator<T> widgetCreator,
            PlayerPaginationHelper.PaginationTextProvider textProvider,
            BiConsumer<GuiGraphics, Point> extraDrawer,
            Supplier<List<T>> entriesSupplier) {
        this.player = player;
        this.role = role;
        this.paginationHelper = new PlayerPaginationHelper<>(widgetCreator, textProvider);
        this.extraDrawer = extraDrawer;
        this.entriesSupplier = entriesSupplier;
    }

    public boolean isRoleActive() {
        try {
            if (player == null) {
                return false;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            return game != null
                    && game.isRunning()
                    && role != null
                    && game.isRole(player, role)
                    && GameUtils.isPlayerAliveAndSurvival(player);
        } catch (RuntimeException t) {
            return false;
        }
    }

    public void onRender(GuiGraphics context, PlayerPaginationHelper.ScreenWithChildren screen) {
        if (!isRoleActive()) {
            return;
        }
        Screen screenAsScreen = (Screen) screen;
        int y = InventoryShopLayoutAccess.centerY(screenAsScreen);
        int x = screenAsScreen.width / 2;
        if (extraDrawer != null) {
            extraDrawer.accept(context, new Point(x, y));
        }
        paginationHelper.drawPagination(context, screenAsScreen, y);
    }

    public void onInit(PlayerPaginationHelper.ScreenWithChildren screen) {
        if (!isRoleActive()) {
            return;
        }
        paginationHelper.clearManagedWidgets(screen);
        paginationHelper.setPlayerEntries(entriesSupplier.get());
        paginationHelper.addPageWidgets((Screen) screen);
    }

    public PlayerPaginationHelper<T> getPaginationHelper() {
        return paginationHelper;
    }
}
