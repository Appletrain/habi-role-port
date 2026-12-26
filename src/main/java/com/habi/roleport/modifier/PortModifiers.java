package com.habi.roleport.modifier;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.DreamerRole;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import com.habi.roleport.util.RoundTaskScheduler;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.AreasWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SRERoleDataPlayerComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.CollisionRuntimeCache;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.game.roles.innocence.voodoo.VoodooDeathHandler;
import org.agmas.noellesroles.game.roles.killer.insane_killer.InsaneKillerPlayerComponent;
import org.agmas.noellesroles.init.ModItems;
import org.agmas.noellesroles.packet.ToggleInsaneSkillC2SPacket;
import org.agmas.noellesroles.role.ModRoles;
import org.agmas.noellesroles.utils.RoleUtils;
import pro.fazeclan.river.stupid_express.constants.SERoles;

import java.awt.Color;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 脑震荡 / 起义军词条注册 + 核心死亡处理。
 * 脑震荡：阻止首次死亡 → 立即转为失忆患者(LOOSE_END) + 60s 倒地 → 站起恢复行动；倒地二次死亡直接死。
 * 起义军：被平民/警长击杀时阻止死亡 → 3s 后复活为普通杀手；击杀者死亡。
 */
public final class PortModifiers {
    public static SREModifier CONCUSSION;
    public static SREModifier INSURGENT;

    private static final Set<UUID> CONCUSSION_TRIGGERED = ConcurrentHashMap.newKeySet();
    /** 倒地中的玩家 UUID：二次死亡直接死亡，不再复活。 */
    private static final Set<UUID> CONCUSSION_DOWN = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> INSURGENT_REVIVED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> INSURGENT_REVIVING_PENDING = ConcurrentHashMap.newKeySet();
    private static final RoundTaskScheduler SCHEDULER = new RoundTaskScheduler();

    private PortModifiers() {}

    public static boolean isPlayerPendingInsurgentRevive(UUID playerId) {
        return playerId != null && INSURGENT_REVIVING_PENDING.contains(playerId);
    }

    public static boolean hasPendingInsurgentRevive(ServerLevel level) {
        if (level == null || INSURGENT_REVIVING_PENDING.isEmpty()) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (INSURGENT_REVIVING_PENDING.contains(player.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** 每局开始清空跨局静态状态，并作废旧延迟回调。 */
    public static void clearRoundState() {
        SCHEDULER.advanceRound();
        CONCUSSION_TRIGGERED.clear();
        CONCUSSION_DOWN.clear();
        INSURGENT_REVIVED.clear();
        INSURGENT_REVIVING_PENDING.clear();
    }

    public static void clearRoundState(ServerLevel level) {
        if (level != null) {
            ConcussionMoveBan.clear(level);
            for (ServerPlayer player : level.players()) {
                if (CONCUSSION_DOWN.contains(player.getUUID())) {
                    deactivateConcussionBody(player);
                }
            }
        }
        clearRoundState();
    }

    public static boolean isConcussionDown(Player player) {
        return player != null && CONCUSSION_DOWN.contains(player.getUUID());
    }

    public static void init() {
        CONCUSSION = HMLModifiers.registerModifier(new SREModifier(
                        HabiRolePort.id("concussion"),
                        new Color(100, 100, 100).getRGB(),
                        null,
                        null,
                        false,
                        true)
                .setDefaultMax(1)
                .setHidden(true));
        HashSet<SRERole> concussionExcluded = new HashSet<>();
        for (SRERole excluded : new SRERole[] {
            ModRoles.INSANE_KILLER,
            VampireRole.INSTANCE,
            BloodServantRole.INSTANCE,
            TaotieRole.INSTANCE,
            DreamerRole.INSTANCE
        }) {
            if (excluded != null) {
                concussionExcluded.add(excluded);
            }
        }
        CONCUSSION.cannotBeAppliedTo = concussionExcluded;

        INSURGENT = HMLModifiers.registerModifier(new SREModifier(
                        HabiRolePort.id("insurgent"),
                        new Color(139, 0, 0).getRGB(),
                        null,
                        null,
                        false,
                        true)
                .setDefaultMax(2)
                .setHidden(true));
        INSURGENT.civilianOnly = true;
        // 起义军修饰符不能出现在巫毒师职业身上
        INSURGENT.cannotBeAppliedTo = new HashSet<>(List.of(ModRoles.VOODOO));

        ConcussionMoveBan.register();
        registerSchedulerHooks();
        // 先注册起义军，再注册脑震荡，确保同时命中时优先结算起义军反杀重生而非转失忆患者。
        registerInsurgent();
        registerConcussion();
        HabiRolePort.LOGGER.info("[habi_role_port] modifiers registered + handlers: concussion, insurgent");
    }

    private static void registerSchedulerHooks() {
        ServerTickEvents.END_SERVER_TICK.register(server ->
                SCHEDULER.tick(server.getTickCount(), dim -> isDimensionRunning(server, dim)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearRoundState());
    }

    private static boolean isDimensionRunning(MinecraftServer server, ResourceKey<Level> dimension) {
        if (server == null || dimension == null) {
            return false;
        }
        ServerLevel level = server.getLevel(dimension);
        if (level == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        return game != null && game.isRunning();
    }

    private static void registerConcussion() {
        // 统一挂载在 AfterShieldAllowPlayerDeathWithKiller（GameMode.killPlayer 无论有无 killer 均触发），
        // 排在绑匪人质救援/赎金、德古拉血仆替死、梦者随机护盾与起义军之后作最后一道保命判定。
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register(
                (player, killer, deathReason) -> handleConcussion(player, killer));
    }

    private static boolean handleConcussion(Player victim, Player killer) {
        if (!(victim instanceof ServerPlayer sp) || sp.level().isClientSide) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(sp.level());
        if (game == null || !game.isRunning()) {
            return true;
        }
        SRERole victimRole = game.getRole(sp);
        if (victimRole == ModRoles.INSANE_KILLER
                || (VampireRole.INSTANCE != null && victimRole == VampireRole.INSTANCE)
                || (BloodServantRole.INSTANCE != null && victimRole == BloodServantRole.INSTANCE)
                || (TaotieRole.INSTANCE != null && victimRole == TaotieRole.INSTANCE)) {
            return true;
        }
        WorldModifierComponent mods = WorldModifierComponent.KEY.get(sp.level());
        if (mods == null || !mods.isModifier(sp.getUUID(), CONCUSSION)) {
            return true;
        }

        // 已触发过：若仍在倒地窗口，二次死亡直接死亡
        if (CONCUSSION_TRIGGERED.contains(sp.getUUID())) {
            if (CONCUSSION_DOWN.contains(sp.getUUID())) {
                deactivateConcussionBody(sp);
                CONCUSSION_DOWN.remove(sp.getUUID());
                CONCUSSION_TRIGGERED.remove(sp.getUUID());
                try {
                    mods.removeModifier(sp.getUUID(), CONCUSSION);
                } catch (RuntimeException e) {
                    HabiRolePort.LOGGER.warn("[concussion] failed to remove modifier on double death", e);
                }
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.concussion.double_death")
                                .withStyle(ChatFormatting.DARK_RED),
                        true);
                return true;
            }
            return true;
        }

        CONCUSSION_TRIGGERED.add(sp.getUUID());
        CONCUSSION_DOWN.add(sp.getUUID());
        // 脑震荡会取消死亡事件，必须在失忆转职清除巫毒组件前结算一次。
        if (victimRole == ModRoles.VOODOO) {
            VoodooDeathHandler.triggerBoundKill(sp, killer);
        }
        final int downTicks = 60 * 20;
        final int fullSilenceTicks = 120 * 20;

        sp.getInventory().clearContent();
        try {
            RoleUtils.changeRole(sp, SERoles.AMNESIAC);
        } catch (RuntimeException t) {
            HabiRolePort.LOGGER.error("[concussion] changeRole amnesiac failed", t);
        }
        sp.stopRiding();
        sp.setGameMode(GameType.ADVENTURE);

        // 激活伪装倒地假尸体状态并定身
        activateConcussionBody(sp, downTicks);

        sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, downTicks, 4, false, false, false));
        sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, downTicks, 0, false, false, false));

        sp.displayClientMessage(
                Component.translatable("message.habi_role_port.concussion.down")
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD),
                true);
        sp.displayClientMessage(
                Component.translatable("message.habi_role_port.concussion.immediate_amnesiac")
                        .withStyle(ChatFormatting.YELLOW),
                false);

        SilencedPlayerTracker.silence(sp, fullSilenceTicks);

        try {
            SREPlayerShopComponent.KEY.get(sp).replaceBalance(0, LedgerCategory.MODIFIER_EFFECT);
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[concussion] failed to clear shop balance", e);
        }

        final MinecraftServer server = sp.getServer();
        final UUID id = sp.getUUID();
        final ResourceKey<Level> roundDim = sp.level().dimension();
        SCHEDULER.schedule(server.getTickCount(), downTicks, roundDim, () -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.level().dimension().equals(roundDim)) {
                CONCUSSION_DOWN.remove(id);
                CONCUSSION_TRIGGERED.remove(id);
                return;
            }
            SREGameWorldComponent currentGame = SREGameWorldComponent.KEY.get(p.level());
            if (currentGame == null || !currentGame.isRunning()) {
                CONCUSSION_DOWN.remove(id);
                CONCUSSION_TRIGGERED.remove(id);
                return;
            }
            if (!CONCUSSION_DOWN.contains(id)) {
                return;
            }

            deactivateConcussionBody(p);
            CONCUSSION_DOWN.remove(id);
            CONCUSSION_TRIGGERED.remove(id);

            if (p.isSpectator()) {
                return;
            }

            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.BLINDNESS);

            try {
                WorldModifierComponent currentMods = WorldModifierComponent.KEY.get(p.level());
                if (currentMods != null) {
                    currentMods.removeModifier(p.getUUID(), CONCUSSION);
                }
            } catch (RuntimeException e) {
                HabiRolePort.LOGGER.warn("[concussion] failed to remove modifier on revive", e);
            }

            p.displayClientMessage(
                    Component.translatable("message.habi_role_port.concussion.revived")
                            .withStyle(ChatFormatting.GREEN),
                    true);
        });

        return false;
    }

    private static void activateConcussionBody(ServerPlayer player, int ticks) {
        ConcussionMoveBan.claimMoveBan(player, ticks);
        try {
            var fakeDeath = InsaneKillerPlayerComponent.KEY.get(player);
            fakeDeath.deathState = ticks;
            fakeDeath.isActive = true;
            CollisionRuntimeCache.invalidateEntity(player);
            fakeDeath.sync();
            SRERoleDataPlayerComponent.KEY.get(player).flushDirtySlots();
            if (player.connection != null) {
                ServerPlayNetworking.send(player, new ToggleInsaneSkillC2SPacket(true));
            }
        } catch (RuntimeException t) {
            HabiRolePort.LOGGER.error("[concussion] failed to activate controllable fake body", t);
        }
    }

    private static void deactivateConcussionBody(ServerPlayer player) {
        ConcussionMoveBan.releaseMoveBan(player);
        try {
            var fakeDeath = InsaneKillerPlayerComponent.KEY.get(player);
            fakeDeath.deathState = -1;
            fakeDeath.isActive = false;
            CollisionRuntimeCache.invalidateEntity(player);
            fakeDeath.sync();
            SRERoleDataPlayerComponent.KEY.get(player).flushDirtySlots();
            if (player.connection != null) {
                ServerPlayNetworking.send(player, new ToggleInsaneSkillC2SPacket(false));
            }
        } catch (RuntimeException t) {
            HabiRolePort.LOGGER.error("[concussion] failed to deactivate controllable fake body", t);
        }
    }

    private static void registerInsurgent() {
        var config = PortModifiersConfig.load();
        // 挂载在护盾结算之后，尊重受害者护盾后再触发起义军反杀。
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (!(victim instanceof ServerPlayer victimPlayer) || victim.level().isClientSide) {
                return true;
            }
            if (!(killer instanceof ServerPlayer killerPlayer)
                    || victimPlayer.level() != killerPlayer.level()) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victimPlayer.level());
            if (game == null || !game.isRunning()) {
                return true;
            }
            WorldModifierComponent mods = WorldModifierComponent.KEY.get(victimPlayer.level());
            if (mods == null || !mods.isModifier(victimPlayer.getUUID(), INSURGENT)) {
                return true;
            }
            if (INSURGENT_REVIVED.contains(victimPlayer.getUUID())) {
                return true;
            }
            SRERole victimRole = game.getRole(victimPlayer);
            SRERole killerRole = game.getRole(killerPlayer);
            if (victimRole == null || killerRole == null || victimRole == ModRoles.VOODOO) {
                return true;
            }
            if (!(victimRole.isInnocent() || victimRole.isVigilanteTeam())) {
                return true;
            }
            if (!(killerRole.isInnocent() || killerRole.isVigilanteTeam())) {
                return true;
            }

            INSURGENT_REVIVED.add(victimPlayer.getUUID());
            INSURGENT_REVIVING_PENDING.add(victimPlayer.getUUID());
            final MinecraftServer server = victimPlayer.getServer();
            final UUID victimId = victimPlayer.getUUID();
            final UUID killerId = killerPlayer.getUUID();
            final ResourceKey<Level> roundDim = victimPlayer.level().dimension();

            // 3 秒复活等待期间切为旁观态，禁止自由移动或继续操作。
            victimPlayer.stopRiding();
            victimPlayer.setGameMode(GameType.SPECTATOR);

            SCHEDULER.schedule(server.getTickCount(), 60, roundDim, () -> {
                INSURGENT_REVIVING_PENDING.remove(victimId);
                ServerPlayer p = server.getPlayerList().getPlayer(victimId);
                if (p == null || !p.level().dimension().equals(roundDim)) {
                    return;
                }
                SREGameWorldComponent currentGame = SREGameWorldComponent.KEY.get(p.level());
                if (currentGame == null || !currentGame.isRunning()) {
                    return;
                }
                AreasWorldComponent areas = AreasWorldComponent.KEY.get(p.level());
                int room = GameUtils.roomToPlayer.getOrDefault(p.getUUID(), 1);
                Vec3 pos = GameUtils.getSpawnPos(areas, room);
                double x = pos != null ? pos.x : p.getX();
                double y = pos != null ? pos.y + 1 : p.getY();
                double z = pos != null ? pos.z : p.getZ();
                GameUtils.revivePlayer(p, x, y, z);
                p.getInventory().clearContent();
                try {
                    WorldModifierComponent currentMods = WorldModifierComponent.KEY.get(p.level());
                    if (currentMods != null) {
                        currentMods.removeModifier(p.getUUID(), INSURGENT);
                    }
                } catch (RuntimeException e) {
                    HabiRolePort.LOGGER.warn("[insurgent] failed to remove modifier on revive", e);
                }
                RoleUtils.changeRole(p, TMMRoles.KILLER);
                SREPlayerShopComponent.KEY.get(p).replaceBalance(0, LedgerCategory.MODIFIER_EFFECT);
                // 仅发放短管散弹枪，不发 BLACKOUT 商店即时触发占位物。
                RoleUtils.giveOrDropItem(p, ModItems.SHORT_SHOTGUN.getDefaultInstance());
                p.displayClientMessage(
                        Component.translatable("message.habi_role_port.insurgent.revived")
                                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        false);
                p.serverLevel().playSound(
                        null,
                        p.getX(),
                        p.getY(),
                        p.getZ(),
                        SoundEvents.WITHER_SPAWN,
                        SoundSource.PLAYERS,
                        1.0F,
                        1.0F);
            });

            SCHEDULER.schedule(server.getTickCount(), config.modifierRevealDelayTicks(), roundDim, () -> {
                ServerPlayer k = server.getPlayerList().getPlayer(killerId);
                if (k == null
                        || !k.level().dimension().equals(roundDim)
                        || !PlayerParticipation.isActive(k)) {
                    return;
                }
                SREGameWorldComponent currentGame = SREGameWorldComponent.KEY.get(k.level());
                if (currentGame == null || !currentGame.isRunning()) {
                    return;
                }
                k.displayClientMessage(
                        Component.translatable("message.habi_role_port.insurgent.killer_death")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        false);
                GameUtils.killPlayer(k, true, null, HabiRolePort.id("insurgent_revenge"));
            });

            return false;
        });
    }
}
