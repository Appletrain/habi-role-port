package com.habi.roleport.client;

import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.client.SREClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;

/** 客户端游戏声音隔离，以及静语者疯魔环境音的全局抑制。 */
public final class PortClientSilence {
    private static final ResourceLocation PSYCHO_DRONE =
            ResourceLocation.fromNamespaceAndPath("starrailexpress", "ambient.psycho_drone");
    private static boolean wasFullySilenced;

    private PortClientSilence() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean fullySilenced =
                    client.player != null && SilencedPlayerTracker.isSilenced(client.player);
            if (fullySilenced && !wasFullySilenced) {
                client.getSoundManager().stop();
            }
            wasFullySilenced = fullySilenced;

            // 疯魔无人声的要求是全服视角一致；每个客户端都停掉仅由静语者触发的 drone。
            if (isOnlySilencerPsychoActive()) {
                client.getSoundManager().stop(PSYCHO_DRONE, null);
            }
        });
    }

    public static boolean shouldBlock(SoundInstance sound) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && SilencedPlayerTracker.isSilenced(client.player)) {
            return true;
        }
        return sound != null
                && PSYCHO_DRONE.equals(sound.getLocation())
                && isOnlySilencerPsychoActive();
    }

    private static boolean isOnlySilencerPsychoActive() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null
                || SREClient.gameComponent == null
                || SilencerRole.INSTANCE == null) {
            return false;
        }
        boolean foundSilencerPsycho = false;
        for (var player : client.level.players()) {
            int psychoTicks;
            try {
                psychoTicks = SREPlayerPsychoComponent.KEY.get(player).getPsychoTicks();
            } catch (RuntimeException ignored) {
                continue;
            }
            if (psychoTicks <= 0) {
                continue;
            }
            if (!SREClient.gameComponent.isRole(player, SilencerRole.INSTANCE)) {
                return false;
            }
            foundSilencerPsycho = true;
        }
        return foundSilencerPsycho;
    }
}
