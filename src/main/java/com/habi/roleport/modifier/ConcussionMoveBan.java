package com.habi.roleport.modifier;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import org.agmas.noellesroles.init.ModEffects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Only release the unmodified effect instance installed for this knockdown. */
final class ConcussionMoveBan {
    private ConcussionMoveBan() {}

    private record OwnedBan(UUID playerId, ServerLevel level, MobEffectInstance effect, long expires) {}
    private static final Map<UUID, OwnedBan> OWNED_MOVE_BANED = new HashMap<>();

    static void register() {
        ServerWorldEvents.UNLOAD.register((server, level) -> clear(level));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> releaseMoveBan(handler.player));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> releaseMoveBan(player));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var level : server.getAllLevels()) clear(level);
            OWNED_MOVE_BANED.clear();
        });
    }

    static void clear(ServerLevel level) {
        var server = level.getServer();
        for (var ban : java.util.List.copyOf(OWNED_MOVE_BANED.values())) {
            if (ban.level == level) {
                ServerPlayer player = server != null ? server.getPlayerList().getPlayer(ban.playerId) : null;
                if (player != null) releaseMoveBan(player);
                else OWNED_MOVE_BANED.remove(ban.playerId);
            }
        }
    }

    public static void claimMoveBan(ServerPlayer player, int ticks) {
        if (player == null || player.hasEffect(ModEffects.MOVE_BANED)) return;
        var effect = new MobEffectInstance(ModEffects.MOVE_BANED, ticks, 0, false, false, false);
        if (player.addEffect(effect)) {
            OWNED_MOVE_BANED.put(player.getUUID(), new OwnedBan(player.getUUID(), player.serverLevel(),
                    player.getEffect(ModEffects.MOVE_BANED), player.level().getGameTime() + ticks));
        }
    }

    public static void releaseMoveBan(ServerPlayer player) {
        if (player == null) return;
        OwnedBan owned = OWNED_MOVE_BANED.remove(player.getUUID());
        var current = player.getEffect(ModEffects.MOVE_BANED);
        // A refreshed/stronger effect now belongs to its new source. Never delete that source's ban.
        if (owned != null && current != null && current == owned.effect && current.getAmplifier() == 0
                && current.getDuration() <= Math.max(0, owned.expires - owned.level.getGameTime()) + 1)
            player.removeEffect(ModEffects.MOVE_BANED);
    }
}
