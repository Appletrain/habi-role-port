package com.habi.roleport.role.event;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import com.habi.roleport.role.component.taotie.SwallowedPlayerComponent;
import com.habi.roleport.voice.HabiRolePortVoicePlugin;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameInitialized;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** 对局开始/结束跨局状态清理与语音线程快照刷新。 */
public final class PortRoundLifecycleEvents {
    private PortRoundLifecycleEvents() {}

    public static void register() {
        // 分配职业与 RoleComponent.init() 之前：全员全量清理上一局可能残留的组件状态。
        OnGameInitialized.EVENT.register(level -> {
            PortModifiers.clearRoundState(level);
            SilencedPlayerTracker.clearRound(level.getServer());
            SwallowedPlayerComponent.clearAllSwallowedTracking();
            clearAllPlayerComponents(level);
            MoonDuelWorldComponent.end(level);
        });

        // 安全时间结束后：刷新词条/静语清理并初始化月圆阈值。
        OnGameTrueStarted.EVENT.register(level -> {
            PortModifiers.clearRoundState();
            SilencedPlayerTracker.clearRound(level.getServer());
            try {
                SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
                int total = 0;
                for (ServerPlayer p : level.players()) {
                    if (PlayerParticipation.isActive(p)) {
                        total++;
                        if (WerewolfRole.INSTANCE != null
                                && game != null
                                && game.isRole(p, WerewolfRole.INSTANCE)
                                && SREArmorPlayerComponent.KEY.get(p).getArmor() <= 0) {
                            SREArmorPlayerComponent.KEY.get(p).giveArmor();
                        }
                    }
                }
                MoonDuelWorldComponent.start(level, total);
            } catch (RuntimeException e) {
                HabiRolePort.LOGGER.warn("[habi_role_port] OnGameTrueStarted init failed", e);
            }
        });

        // 对局结束：立刻释放全员所有职业组件（含人质/初拥目标/被吞噬者/血仆等非职业持有者）。
        OnGameEnd.EVENT.register((level, game) -> {
            PortModifiers.clearRoundState(level);
            SilencedPlayerTracker.clearRound(level.getServer());
            SwallowedPlayerComponent.clearAllSwallowedTracking();
            clearAllPlayerComponents(level);
            MoonDuelWorldComponent.end(level);
        });

        ServerTickEvents.END_WORLD_TICK.register(level -> {
            var state = MoonDuelWorldComponent.get(level);
            if (state != null) state.serverTick();
        });
        ServerTickEvents.END_SERVER_TICK.register(HabiRolePortVoicePlugin::refreshSnapshot);
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            SwallowedPlayerComponent.clearSwallowedTracking(player.getUUID());
            if (PortComponents.ANT_MAN.peek(player) != null) PortComponents.ANT_MAN.remove(player);
            if (PortComponents.TAOTIE.peek(player) != null) PortComponents.TAOTIE.remove(player);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            HabiRolePortVoicePlugin.clearSnapshot();
            SilencedPlayerTracker.clearRound();
            SwallowedPlayerComponent.clearAllSwallowedTracking();
        });
    }

    private static void clearAllPlayerComponents(ServerLevel level) {
        if (level == null) {
            return;
        }
        MinecraftServer server = level.getServer();
        Iterable<? extends Player> targets =
                server != null ? server.getPlayerList().getPlayers() : level.players();
        for (Player player : targets) {
            PortComponents.clear(player);
        }
    }
}
