package com.habi.roleport.role.component.silencer;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.agmas.noellesroles.init.ModEffects;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 静语状态全局表：禁吃喝 + 剩余 tick + SAN 值清零与禁恢复。 */
public final class SilencedPlayerTracker {
    private static final Map<UUID, Integer> SILENCED = new ConcurrentHashMap<>();

    private SilencedPlayerTracker() {}

    public static void silence(UUID id, int ticks) {
        if (id != null && ticks > 0) {
            SILENCED.merge(id, ticks, Math::max);
        }
    }

    public static void silence(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        silence(player.getUUID(), ticks);
        player.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, ticks, 0, false, false, false));
        player.addEffect(new MobEffectInstance(ModEffects.CHAT_BAN, ticks, 0, false, false, false));
        clearMoodForRealRole(player);
    }

    private static void clearMoodForRealRole(ServerPlayer player) {
        try {
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
            if (gameWorld == null) {
                return;
            }
            SRERole role = gameWorld.getRole(player);
            if (role == null || role.getMoodType() != SRERole.MoodType.REAL) {
                return;
            }
            SREPlayerMoodComponent moodComponent = SREPlayerMoodComponent.KEY.get(player);
            if (moodComponent != null) {
                moodComponent.setMood(0.0F);
            }
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[silencer] failed to clear mood on silence", e);
        }
    }

    public static boolean isSilenced(UUID id) {
        return id != null && SILENCED.getOrDefault(id, 0) > 0;
    }

    public static boolean isSilenced(Player p) {
        if (p == null) {
            return false;
        }
        if (isSilenced(p.getUUID())) {
            return true;
        }
        try {
            return p.hasEffect(ModEffects.VOICE_SILENCE) && p.hasEffect(ModEffects.CHAT_BAN);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static boolean shouldSuppressEmittedSound(Player player) {
        if (isSilenced(player)) {
            return true;
        }
        if (player == null || player.level().isClientSide) {
            return false;
        }
        try {
            var game = SREGameWorldComponent.KEY.get(player.level());
            return game != null
                    && SilencerRole.INSTANCE != null
                    && game.isRole(player, SilencerRole.INSTANCE)
                    && SREPlayerPsychoComponent.KEY.get(player).getPsychoTicks() > 0;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static void clearRound() {
        SILENCED.clear();
    }

    public static void clearRound(MinecraftServer server) {
        SILENCED.clear();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.removeEffect(ModEffects.VOICE_SILENCE);
            player.removeEffect(ModEffects.CHAT_BAN);
        }
    }

    public static void tickDown(MinecraftServer server) {
        if (SILENCED.isEmpty() || server == null) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = SILENCED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            int left = entry.getValue() - 1;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (left <= 0) {
                it.remove();
                if (player != null) {
                    player.displayClientMessage(
                            Component.translatable("message.habi_role_port.silencer.silence_ended")
                                    .withStyle(ChatFormatting.GREEN),
                            true);
                }
            } else {
                entry.setValue(left);
            }
        }
    }

    public static boolean blockFoodUse(ServerPlayer player, ItemStack stack) {
        if (!isSilenced(player) || stack == null || stack.isEmpty()) {
            return false;
        }
        if (PortShops.isClearMindedPotion(stack)) {
            return false;
        }
        if (stack.has(DataComponents.FOOD)) {
            return true;
        }
        return stack.is(Items.POTION)
                || stack.is(Items.MILK_BUCKET)
                || stack.is(Items.HONEY_BOTTLE)
                || stack.is(Items.SUSPICIOUS_STEW)
                || stack.is(Items.CHORUS_FRUIT);
    }
}
