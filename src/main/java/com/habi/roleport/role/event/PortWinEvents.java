package com.habi.roleport.role.event;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.contract.match.PlayerRuleEvents;
import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.TaotieRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowGameEnd;
import io.wifi.starrailexpress.event.AllowPlayerControlled;
import io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowPlayerDevoured;
import io.wifi.starrailexpress.event.AllowPlayerMarked;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.OptionalInt;

/**
 * 第三方自定义胜利与月圆战斗隔离事件。
 *
 * <p>严格遵循上游范式：模组初始化时向 {@link GameUtils#CustomWinnersPredicates}
 * 一次性注册无状态静态谓词，校验 {@code entry.getValue()} 与各自 {@code CustomWinnerID} 匹配，
 * 绝不在对局结束动态追加闭包或捕获 {@link ServerLevel}。</p>
 */
public final class PortWinEvents {
    private static boolean predicatesRegistered = false;

    private PortWinEvents() {}

    public static void register() {
        registerCustomWinnerPredicatesOnce();
        registerInsurgentReviveGuard();
        registerVampireBloodServantWin();
        registerCorruptCopWin();
        registerMoonDuelCombatRules();
    }

    private static void registerInsurgentReviveGuard() {
        AllowGameEnd.EVENT.register((serverLevel, winStatus, isLooseEndsMode) -> {
            if (!isLooseEndsMode
                    && (winStatus == GameUtils.WinStatus.KILLERS || winStatus == GameUtils.WinStatus.PASSENGERS)
                    && PortModifiers.hasPendingInsurgentRevive(serverLevel)) {
                return GameUtils.WinStatus.NONE;
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });
    }

    private static void registerCustomWinnerPredicatesOnce() {
        if (predicatesRegistered) {
            return;
        }
        predicatesRegistered = true;

        GameUtils.CustomWinnersPredicates.add(entry -> {
            if (!(entry.getKey() instanceof ServerPlayer player)
                    || !VampireRole.ID.getPath().equals(entry.getValue())) {
                return false;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            return game != null
                    && ((VampireRole.INSTANCE != null && game.isRole(player, VampireRole.INSTANCE))
                            || (BloodServantRole.INSTANCE != null && game.isRole(player, BloodServantRole.INSTANCE)));
        });

        GameUtils.CustomWinnersPredicates.add(entry -> {
            if (!(entry.getKey() instanceof ServerPlayer player)
                    || !CorruptCopRole.ID.getPath().equals(entry.getValue())) {
                return false;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            return game != null
                    && CorruptCopRole.INSTANCE != null
                    && game.isRole(player, CorruptCopRole.INSTANCE);
        });

        GameUtils.CustomWinnersPredicates.add(entry -> {
            if (!(entry.getKey() instanceof ServerPlayer player)
                    || !TaotieRole.ID.getPath().equals(entry.getValue())) {
                return false;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            return game != null
                    && TaotieRole.INSTANCE != null
                    && game.isRole(player, TaotieRole.INSTANCE);
        });
    }

    private static void registerVampireBloodServantWin() {
        AllowGameEnd.EVENT.register((serverLevel, winStatus, isLooseEndsMode) -> {
            if (isLooseEndsMode) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverLevel);
            if (game == null || !game.isRunning()) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            int vampires = 0;
            int servants = 0;
            int others = 0;
            for (ServerPlayer p : serverLevel.players()) {
                if (!PlayerParticipation.isActive(p) || !PlayerRuleEvents.WIN_POPULATION.invoker().counts(p)) {
                    continue;
                }
                if (VampireRole.INSTANCE != null && game.isRole(p, VampireRole.INSTANCE)) {
                    vampires++;
                } else if (BloodServantRole.INSTANCE != null && game.isRole(p, BloodServantRole.INSTANCE)) {
                    servants++;
                } else {
                    others++;
                }
            }
            if (others == 0 && (vampires > 0 || servants > 0) && !PortModifiers.hasPendingInsurgentRevive(serverLevel)) {
                RoleUtils.customWinnerWin(
                        serverLevel,
                        GameUtils.WinStatus.CUSTOM,
                        VampireRole.ID.getPath(),
                        OptionalInt.of(VampireRole.INSTANCE.color()));
                return GameUtils.WinStatus.CUSTOM;
            }
            if ((vampires > 0 || servants > 0)
                    && (winStatus == GameUtils.WinStatus.KILLERS || winStatus == GameUtils.WinStatus.PASSENGERS)) {
                return GameUtils.WinStatus.NONE;
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });
    }

    private static void registerCorruptCopWin() {
        AllowGameEnd.EVENT.register((serverLevel, winStatus, isLooseEndsMode) -> {
            if (isLooseEndsMode || CorruptCopRole.INSTANCE == null) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverLevel);
            if (game == null || !game.isRunning()) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            ServerPlayer cop = null;
            int alive = 0;
            for (ServerPlayer p : serverLevel.players()) {
                if (!PlayerParticipation.isActive(p) || !PlayerRuleEvents.WIN_POPULATION.invoker().counts(p)) {
                    continue;
                }
                alive++;
                if (game.isRole(p, CorruptCopRole.INSTANCE)) {
                    cop = p;
                }
            }
            if (cop != null && alive == 1 && !PortModifiers.hasPendingInsurgentRevive(serverLevel)) {
                RoleUtils.customWinnerWin(
                        serverLevel,
                        GameUtils.WinStatus.CUSTOM,
                        CorruptCopRole.ID.getPath(),
                        OptionalInt.of(CorruptCopRole.INSTANCE.color()));
                return GameUtils.WinStatus.CUSTOM;
            }
            if (cop != null
                    && (winStatus == GameUtils.WinStatus.KILLERS || winStatus == GameUtils.WinStatus.PASSENGERS)) {
                return GameUtils.WinStatus.NONE;
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });
    }

    private static void registerMoonDuelCombatRules() {
        AllowPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (victim == null || victim.level().isClientSide) {
                return true;
            }
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(victim.level());
            return duel == null || duel.allowDeathBetween(victim, killer instanceof Player kp ? kp : null);
        });

        AllowPlayerDevoured.EVENT.register((devourer, target) -> {
            if (target == null || target.level().isClientSide) {
                return true;
            }
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(target.level());
            if (duel == null || !duel.isMoonDuelActive()) {
                return true;
            }
            return !(devourer != null && duel.isDuelist(devourer.getUUID()))
                    && !duel.isDuelist(target.getUUID());
        });

        AllowPlayerControlled.EVENT.register((controller, target) -> {
            if (target == null || target.level().isClientSide) {
                return true;
            }
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(target.level());
            if (duel == null || !duel.isMoonDuelActive()) {
                return true;
            }
            return !(controller != null && duel.isDuelist(controller.getUUID()))
                    && !duel.isDuelist(target.getUUID());
        });

        AllowPlayerMarked.EVENT.register((marker, target) -> {
            if (marker == null || target == null || target.level().isClientSide) {
                return true;
            }
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(target.level());
            if (duel == null || !duel.isMoonDuelActive()) {
                return true;
            }
            return duel.isDuelist(marker.getUUID()) == duel.isDuelist(target.getUUID());
        });
    }
}
