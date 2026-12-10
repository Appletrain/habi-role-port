package com.habi.roleport.client;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habi.roleport.sound.PortSounds;
import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.util.MyBackgroundAmbience;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;

/** Client-side, state-driven background music for ported role phases. */
public final class PortClientAmbientSounds {
    private static final MyBackgroundAmbience MOON_DUEL_AMBIENCE =
            new MyBackgroundAmbience(
                    PortSounds.MOON_DUEL_MUSIC,
                    SoundSource.MASTER,
                    PortClientAmbientSounds::shouldPlayMoonDuelMusic,
                    0.5F,
                    10,
                    10);

    private PortClientAmbientSounds() {}

    public static void register() {
        AmbienceUtil.registerBackgroundAmbience(
                new MyBackgroundAmbience(
                        PortSounds.CORRUPT_COP_MOMENT_MUSIC,
                        SoundSource.MASTER,
                        player -> {
                            if (SREClient.gameComponent == null
                                    || !SREClient.gameComponent.isRunning()
                                    || CorruptCopRole.INSTANCE == null) {
                                return false;
                            }
                            var level = Minecraft.getInstance().level;
                            if (level == null) {
                                return false;
                            }
                            return level.players().stream().anyMatch(other ->
                                    GameUtils.isPlayerAliveAndSurvival(other)
                                            && SREClient.gameComponent.isRole(other, CorruptCopRole.INSTANCE)
                                            && PortComponents.CORRUPT_COP.get(other)
                                                    .isCorruptCopMomentActive());
                        },
                        0.1667F,
                        10,
                        10));
        ClientTickEvents.START_WORLD_TICK.register(level -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) {
                MOON_DUEL_AMBIENCE.tryStarting(client.player, client.getSoundManager());
            }
        });
    }

    private static boolean shouldPlayMoonDuelMusic(LocalPlayer player) {
        if (player == null
                || SREClient.gameComponent == null
                || !SREClient.gameComponent.isRunning()) {
            return false;
        }
        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(player.level());
        return duel != null && duel.isMoonDuelActive();
    }
}
