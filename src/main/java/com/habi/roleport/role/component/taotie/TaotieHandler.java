package com.habi.roleport.role.component.taotie;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowGameEnd;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.OptionalInt;

public final class TaotieHandler {
    private static final ResourceLocation DIGESTED_REASON = HabiRolePort.id("digested");

    private TaotieHandler() {}

    public static void register() {
        OnGameTrueStarted.EVENT.register((ServerLevel level) -> {
            cleanupAllSwallowed(level);
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null || !game.isRunning() || TaotieRole.INSTANCE == null) {
                return;
            }
            int total = 0;
            for (ServerPlayer p : level.players()) {
                if (GameUtils.isPlayerAliveAndSurvival(p)) {
                    total++;
                }
            }
            for (ServerPlayer p : level.players()) {
                if (game.isRole(p, TaotieRole.INSTANCE)) {
                    PortComponents.TAOTIE.get(p).initializeForGame(total);
                }
            }
        });
        OnGameEnd.EVENT.register((level, game) -> cleanupAllSwallowed(level));

        // 仅注册在 OnPlayerDeath，避免 OnPlayerDeathWithKiller 双监听重复触发。
        OnPlayerDeath.EVENT.register((victim, deathReason) -> onTaotieRelatedDeath(victim));
        OnPlayerDeathWithKiller.EVENT.register(TaotieHandler::onTaotieDirectKill);

        AllowGameEnd.EVENT.register((serverLevel, winStatus, isLooseEndsMode) -> {
            if (isLooseEndsMode || TaotieRole.INSTANCE == null) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverLevel);
            if (game == null || !game.isRunning()) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            for (ServerPlayer p : serverLevel.players()) {
                if (!game.isRole(p, TaotieRole.INSTANCE) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                    continue;
                }
                TaotiePlayerComponent comp = PortComponents.TAOTIE.get(p);
                if (comp.hasSwallowedEveryone() || comp.isMomentWinReady()) {
                    triggerTaotieWin(serverLevel);
                    return GameUtils.WinStatus.CUSTOM;
                }
                if (winStatus == GameUtils.WinStatus.KILLERS || winStatus == GameUtils.WinStatus.PASSENGERS) {
                    return GameUtils.WinStatus.NONE;
                }
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });

        RoleSkill.register(
                TaotieRole.INSTANCE,
                RoleSkill.skill(
                                HabiRolePort.id("taotie_swallow"),
                                "skill.habi_role_port.taotie.swallow",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
                                    if (game == null
                                            || !game.isRunning()
                                            || !GameUtils.isPlayerAliveAndSurvival(p)) {
                                        return false;
                                    }
                                    if (p.hasEffect(ModEffects.SAFE_TIME)) {
                                        return false;
                                    }
                                    ServerPlayer target = findLookTarget(p, 3.0, 0.75);
                                    if (target == null) {
                                        p.displayClientMessage(
                                                Component.translatable("message.habi_role_port.taotie.no_target")
                                                        .withStyle(ChatFormatting.RED),
                                                true);
                                        return false;
                                    }
                                    boolean ok = PortComponents.TAOTIE.get(p).swallowPlayer(target);
                                    if (ok) {
                                        int cd = PortComponents.TAOTIE.get(p).getSwallowCooldownTicks();
                                        SREAbilityPlayerComponent.KEY
                                                .get(p)
                                                .setSkillCooldown(HabiRolePort.id("taotie_swallow"), cd);
                                    }
                                    return ok;
                                })
                        .cooldownSeconds(45)
                        .showOnHud(true)
                        .announceToSelf(true)
                        .build());
    }

    private static void onTaotieRelatedDeath(Player victim) {
        if (victim == null || victim.level().isClientSide || TaotieRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
        if (game == null || !game.isRunning()) {
            return;
        }
        if (game.isRole(victim, TaotieRole.INSTANCE)) {
            TaotiePlayerComponent comp = PortComponents.TAOTIE.get(victim);
            comp.releaseAllPlayers(victim.position());
            comp.endTaotieMoment();
        }
        SwallowedPlayerComponent swallowed = PortComponents.SWALLOWED.get(victim);
        if (swallowed.isSwallowed()
                && victim instanceof ServerPlayer sp
                && victim.level() instanceof ServerLevel level) {
            Player taotie = swallowed.getSwallowedBy() == null ? null : level.getPlayerByUUID(swallowed.getSwallowedBy());
            if (taotie != null) {
                PortComponents.TAOTIE.get(taotie).removeSwallowedPlayer(sp, false);
            }
            swallowed.clearAfterDeath();
        }
    }

    /** 统一处理饕餮淘汰加时（按 deathReason 严格区分消化与直杀，绝不双倍或三叠加时）。 */
    private static void onTaotieDirectKill(Player victim, Player killer, ResourceLocation deathReason) {
        if (victim == null || killer == null || victim.level().isClientSide || TaotieRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
        if (game == null || !game.isRunning()) {
            return;
        }
        if (!game.isRole(killer, TaotieRole.INSTANCE)) {
            return;
        }
        if (!(victim instanceof ServerPlayer sp) || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        String eliminationMethod;
        if (DIGESTED_REASON.equals(deathReason)) {
            eliminationMethod = "digestion";
        } else if (deathReason != null
                && (deathReason.getPath().contains("knife")
                        || deathReason.getPath().contains("stabbing")
                        || deathReason.getPath().contains("stabbed"))) {
            eliminationMethod = "knife";
        } else {
            eliminationMethod = "direct_kill";
        }
        addGameTimeForTaotieElimination(level, killer, sp, eliminationMethod);
    }

    private static void addGameTimeForTaotieElimination(
            ServerLevel level, Player taotie, ServerPlayer eliminatedPlayer, String eliminationMethod) {
        SREGameTimeComponent timeComponent = SREGameTimeComponent.KEY.get(level);
        if (timeComponent == null) {
            return;
        }
        timeComponent.addTime(30 * 20);

        Component eliminationMessage = switch (eliminationMethod) {
            case "digestion" -> Component.translatable(
                            "message.habi_role_port.taotie.eliminated.digestion",
                            eliminatedPlayer.getName())
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
            case "knife" -> Component.translatable(
                            "message.habi_role_port.taotie.eliminated.knife",
                            eliminatedPlayer.getName())
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            default -> Component.translatable(
                            "message.habi_role_port.taotie.eliminated.direct",
                            eliminatedPlayer.getName())
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        };
        Component timeMessage = Component.translatable(
                        "message.habi_role_port.taotie.player_eliminated",
                        eliminatedPlayer.getName())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

        if (taotie instanceof ServerPlayer taotiePlayer) {
            taotiePlayer.displayClientMessage(eliminationMessage, false);
            taotiePlayer.displayClientMessage(timeMessage, false);
        }
    }

    private static void cleanupAllSwallowed(ServerLevel level) {
        if (level == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        for (ServerPlayer player : level.players()) {
            if (TaotieRole.INSTANCE != null && game != null && game.isRole(player, TaotieRole.INSTANCE)) {
                PortComponents.TAOTIE.get(player).releaseAllPlayers(player.position());
            }
        }
        for (ServerPlayer player : level.players()) {
            SwallowedPlayerComponent swallowed = PortComponents.SWALLOWED.get(player);
            if (swallowed.isSwallowed()) {
                Player owner = swallowed.getSwallowedBy() == null
                        ? null
                        : level.getPlayerByUUID(swallowed.getSwallowedBy());
                swallowed.release(owner == null ? player.position() : owner.position());
            }
        }
    }

    private static void triggerTaotieWin(ServerLevel level) {
        RoleUtils.customWinnerWin(
                level,
                GameUtils.WinStatus.CUSTOM,
                TaotieRole.ID.getPath(),
                OptionalInt.of(TaotieRole.INSTANCE.color()));
    }

    private static ServerPlayer findLookTarget(ServerPlayer player, double range, double threshold) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        ServerPlayer best = null;
        double bestDot = threshold;
        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        for (ServerPlayer other : player.serverLevel().getEntitiesOfClass(ServerPlayer.class, box)) {
            if (other == player
                    || !GameUtils.isPlayerAliveAndSurvival(other)
                    || !com.habi.roleport.role.event.PortTargetFinders.isTargetAllowed(player, other)
                    || !io.wifi.starrailexpress.event.AllowPlayerDevoured.EVENT.invoker().allowDevoured(player, other)) {
                continue;
            }
            Vec3 to = other.getEyePosition().subtract(eye);
            double dist = to.length();
            if (dist > range || dist < 0.01) {
                continue;
            }
            double dot = look.dot(to.normalize());
            if (dot > bestDot && player.hasLineOfSight(other)) {
                bestDot = dot;
                best = other;
            }
        }
        return best;
    }
}
