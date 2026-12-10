package com.habi.roleport.client;

import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.GenericWaitingScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;

/** 客户端系统级界面白名单：被绑架或被吞噬时放行暂停、设置、断线、死亡与加载页。 */
public final class PortClientScreens {
    private PortClientScreens() {}

    public static boolean isAllowedSystemScreen(Screen screen) {
        if (screen == null) {
            return true;
        }
        if (screen instanceof PauseScreen
                || screen instanceof OptionsSubScreen
                || screen instanceof DisconnectedScreen
                || screen instanceof DeathScreen
                || screen instanceof ReceivingLevelScreen
                || screen instanceof ProgressScreen
                || screen instanceof GenericMessageScreen
                || screen instanceof GenericWaitingScreen
                || screen instanceof TitleScreen
                || screen instanceof ConfirmScreen
                || screen instanceof AlertScreen
                || screen instanceof ErrorScreen
                || screen instanceof ConnectScreen
                || screen instanceof LevelLoadingScreen
                || screen instanceof ServerReconfigScreen
                || screen instanceof OutOfMemoryScreen
                || screen instanceof BackupConfirmScreen) {
            return true;
        }
        String pkg = screen.getClass().getPackageName();
        return pkg.startsWith("net.minecraft.client.gui.screens.options")
                || pkg.startsWith("net.minecraft.client.gui.screens.multiplayer")
                || pkg.startsWith("net.minecraft.client.gui.screens.worldselection")
                || pkg.startsWith("net.minecraft.client.gui.screens.packs");
    }
}
