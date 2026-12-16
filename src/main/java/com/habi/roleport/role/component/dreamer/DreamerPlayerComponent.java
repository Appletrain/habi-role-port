package com.habi.roleport.role.component.dreamer;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.DreamerRole;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import com.habi.roleport.role.component.taotie.SwallowedPlayerComponent;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;
import pro.fazeclan.river.stupid_express.StupidExpress;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 梦者：免疫黑暗/失明/反胃；商店随机护盾一次；
 * 被保护者致命伤时免死传送，梦者转同阵营职业。
 */
public class DreamerPlayerComponent implements RoleComponent, ServerTickingComponent {
    public static final int MAX_PROTECT_TIME = Integer.MAX_VALUE;
    public static final double POTION_AURA_RADIUS = 7.0;
    public static final int POTION_AURA_INTERVAL_TICKS = 40;

    private final Player player;
    private boolean hasPurchasedRandomShield;
    private int auraTickCounter;
    private final List<ProtectedInfo> protectedPlayers = new ArrayList<>();

    public DreamerPlayerComponent(Player player) {
        this.player = player;
    }

    public static class ProtectedInfo {
        public final UUID playerId;
        public final int time;

        public ProtectedInfo(UUID playerId, int time) {
            this.playerId = playerId;
            this.time = time;
        }
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        hasPurchasedRandomShield = false;
        auraTickCounter = 0;
        protectedPlayers.clear();
        sync();
    }

    @Override
    public void clear() {
        init();
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer viewer) {
        return viewer == player;
    }

    public void sync() {
        if (!player.level().isClientSide) {
            PortComponents.sync(PortComponents.DREAMER, player);
        }
    }

    public boolean hasPurchasedRandomShield() {
        return hasPurchasedRandomShield;
    }

    public boolean purchaseRandomShield() {
        if (hasPurchasedRandomShield) {
            player.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.shield_already_purchased")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        List<Player> eligible = new ArrayList<>();
        ServerPlayer self = player instanceof ServerPlayer sp ? sp : null;
        for (Player other : player.level().players()) {
            if (other == player) {
                continue;
            }
            if (GameUtils.isPlayerAliveAndSurvival(other)
                    && (self == null || com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(self, other))) {
                eligible.add(other);
            }
        }

        if (eligible.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.no_eligible_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        hasPurchasedRandomShield = true;
        Player target = eligible.get(player.level().random.nextInt(eligible.size()));
        protectPlayer(target);
        player.displayClientMessage(
                Component.translatable("message.habi_role_port.dreamer.random_shield_purchased")
                        .withStyle(ChatFormatting.GOLD),
                true);
        sync();
        return true;
    }

    private void protectPlayer(Player target) {
        protectedPlayers.add(new ProtectedInfo(target.getUUID(), MAX_PROTECT_TIME));
        sync();
    }

    public boolean hasProtected(Player target) {
        if (target == null) {
            return false;
        }
        UUID id = target.getUUID();
        for (ProtectedInfo info : protectedPlayers) {
            if (id.equals(info.playerId)) {
                return true;
            }
        }
        return false;
    }

    public List<Player> getProtectedPlayersAlive() {
        List<Player> alive = new ArrayList<>();
        if (player == null || player.level() == null) {
            return alive;
        }
        for (ProtectedInfo info : protectedPlayers) {
            if (info.playerId == null) {
                continue;
            }
            Player target = player.level().getPlayerByUUID(info.playerId);
            if (target != null && GameUtils.isPlayerAliveAndSurvival(target)) {
                alive.add(target);
            }
        }
        return alive;
    }

    /**
     * @return true if protection consumed and death should be cancelled
     */
    public boolean triggerProtect(Player protectedPlayer) {
        if (protectedPlayer == null || player.level().isClientSide || !hasProtected(protectedPlayer)) {
            return false;
        }
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld == null || !gameWorld.isRunning()) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player)
                || !GameUtils.isPlayerAliveAndSurvival(protectedPlayer)) {
            return false;
        }

        protectedPlayers.removeIf(info -> protectedPlayer.getUUID().equals(info.playerId));

        if (protectedPlayer instanceof ServerPlayer serverProtected
                && player instanceof ServerPlayer serverDreamer) {
            // 传送前清理绑匪迷药或饕餮吞噬状态，避免把控制状态带走。
            KidnapperPlayerComponent kidnapperComp = PortComponents.KIDNAPPER.get(serverProtected);
            if (kidnapperComp != null && kidnapperComp.isUnderSedativeEffect()) {
                kidnapperComp.clearSedativeEffect(false);
            }
            SwallowedPlayerComponent swallowedComp = PortComponents.SWALLOWED.get(serverProtected);
            if (swallowedComp != null && swallowedComp.isSwallowed()) {
                UUID ownerId = swallowedComp.getSwallowedBy();
                if (ownerId != null && serverDreamer.serverLevel().getPlayerByUUID(ownerId) instanceof ServerPlayer taotie) {
                    PortComponents.TAOTIE.get(taotie).removeSwallowedPlayer(serverProtected);
                }
                swallowedComp.release(serverProtected.position());
            }

            serverProtected.teleportTo(
                    serverDreamer.serverLevel(),
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    serverProtected.getYRot(),
                    serverProtected.getXRot());
            serverProtected.setHealth(serverProtected.getMaxHealth());
        }

        player.displayClientMessage(
                Component.translatable(
                                "message.habi_role_port.dreamer.protection_active",
                                protectedPlayer.getDisplayName())
                        .withStyle(ChatFormatting.AQUA),
                true);

        transformToSameFactionRole(protectedPlayer);
        sync();
        return true;
    }

    private void transformToSameFactionRole(Player targetPlayer) {
        try {
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
            if (gameWorld == null) {
                return;
            }
            SRERole targetRole = gameWorld.getRole(targetPlayer);
            if (targetRole == null) {
                player.displayClientMessage(
                        Component.translatable("message.habi_role_port.dreamer.target_no_role")
                                .withStyle(ChatFormatting.RED),
                        true);
                return;
            }

            boolean isTargetInnocent = targetRole.isInnocent();
            boolean isTargetKiller = targetRole.canUseKiller();
            boolean isTargetNeutral = targetRole.isNeutrals();

            List<SRERole> eligible = new ArrayList<>();
            for (SRERole role : getEligibleRandomRoles()) {
                if ("gambler".equals(role.identifier().getPath())) {
                    continue;
                }
                if (role.identifier().equals(CorruptCopRole.ID)
                        || role.identifier().equals(BloodServantRole.ID)
                        || role.identifier().equals(VampireRole.ID)
                        || role.identifier().equals(TaotieRole.ID)) {
                    continue;
                }
                if (role.defaultMaxCount == 0) {
                    continue;
                }
                if (isTargetInnocent && role.isInnocent()) {
                    eligible.add(role);
                } else if (isTargetKiller && role.canUseKiller()) {
                    eligible.add(role);
                } else if (isTargetNeutral && role.isNeutrals()) {
                    eligible.add(role);
                }
            }

            if (eligible.isEmpty()) {
                player.displayClientMessage(
                        Component.translatable("message.habi_role_port.dreamer.no_eligible_role")
                                .withStyle(ChatFormatting.RED),
                        true);
                return;
            }

            SRERole newRole = eligible.get(player.level().random.nextInt(eligible.size()));
            RoleUtils.changeRole(player, newRole);
            if (player instanceof ServerPlayer serverPlayer) {
                RoleUtils.sendWelcomeAnnouncement(serverPlayer);
            }
            player.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.transformed", RoleUtils.getRoleName(newRole))
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    true);
        } catch (Exception e) {
            HabiRolePort.LOGGER.error("[dreamer] transform failed", e);
            player.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.transform_failed")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    private List<SRERole> getEligibleRandomRoles() {
        List<SRERole> eligible = new ArrayList<>(StupidExpress.getEnableRoles(true));
        eligible.removeIf(role -> role == null
                || role.identifier() == null
                || role.identifier().equals(DreamerRole.ID)
                || role.getOccupiedRoleCount() > 1
                || role.hasOccupationRole()
                || !role.getOpposingRoles().isEmpty()
                || TMMRoles.ROLES.values().stream().anyMatch(other ->
                        other != null && other != role && other.isOccupationRole(role)));
        return eligible;
    }

    @Override
    public void serverTick() {
        if (player.level().isClientSide) {
            return;
        }
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld == null
                || !gameWorld.isRunning()
                || DreamerRole.INSTANCE == null
                || !gameWorld.isRole(player, DreamerRole.INSTANCE)
                || !GameUtils.isPlayerAliveAndSurvival(player)) {
            auraTickCounter = 0;
            return;
        }

        if (player.hasEffect(MobEffects.DARKNESS)) {
            player.removeEffect(MobEffects.DARKNESS);
        }
        if (player.hasEffect(MobEffects.BLINDNESS)) {
            player.removeEffect(MobEffects.BLINDNESS);
        }
        if (player.hasEffect(MobEffects.CONFUSION)) {
            player.removeEffect(MobEffects.CONFUSION);
        }

        tickClearMindedPotionAura();

        if (player.level().getGameTime() % 200 == 0) {
            sync();
        }
    }

    private void tickClearMindedPotionAura() {
        if (!(player instanceof ServerPlayer serverDreamer)) {
            auraTickCounter = 0;
            return;
        }
        boolean holdingPotion = PortShops.isClearMindedPotion(serverDreamer.getMainHandItem())
                || PortShops.isClearMindedPotion(serverDreamer.getOffhandItem());
        if (!holdingPotion) {
            auraTickCounter = 0;
            return;
        }
        auraTickCounter++;
        if (auraTickCounter < POTION_AURA_INTERVAL_TICKS) {
            return;
        }
        auraTickCounter = 0;

        List<ServerPlayer> affected = new ArrayList<>();
        for (ServerPlayer other : serverDreamer.serverLevel().players()) {
            if (other == serverDreamer
                    || !GameUtils.isPlayerAliveAndSurvival(other)
                    || PortComponents.SWALLOWED.get(other).isSwallowed()) {
                continue;
            }
            if (other.distanceTo(serverDreamer) <= POTION_AURA_RADIUS) {
                affected.add(other);
            }
        }
        for (ServerPlayer target : affected) {
            target.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.potion_aura")
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    false);
        }
        if (!affected.isEmpty()) {
            serverDreamer.displayClientMessage(
                    Component.translatable("message.habi_role_port.dreamer.potion_aura.feedback", affected.size())
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC),
                    false);
        }
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putBoolean("hasPurchasedRandomShield", hasPurchasedRandomShield);
        ListTag list = new ListTag();
        for (ProtectedInfo info : protectedPlayers) {
            CompoundTag infoTag = new CompoundTag();
            infoTag.putUUID("playerId", info.playerId);
            infoTag.putInt("time", info.time);
            list.add(infoTag);
        }
        tag.put("protectedPlayers", list);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        hasPurchasedRandomShield =
                tag.contains("hasPurchasedRandomShield") && tag.getBoolean("hasPurchasedRandomShield");
        protectedPlayers.clear();
        if (tag.contains("protectedPlayers", Tag.TAG_LIST)) {
            ListTag list = tag.getList("protectedPlayers", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag infoTag = list.getCompound(i);
                if (infoTag.hasUUID("playerId")) {
                    protectedPlayers.add(new ProtectedInfo(infoTag.getUUID("playerId"), infoTag.getInt("time")));
                }
            }
        }
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        writeToSyncNbt(tag, registryLookup);
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        readFromSyncNbt(tag, registryLookup);
    }
}
