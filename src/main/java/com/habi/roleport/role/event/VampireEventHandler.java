package com.habi.roleport.role.event;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.blood_servant.BloodServantPlayerComponent;
import com.habi.roleport.role.component.vampire.VampirePlayerComponent;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowPlayerDeath;
import io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** 德古拉 / 血仆 / 范海辛事件与技能。 */
public final class VampireEventHandler {
    private VampireEventHandler() {}

    public static void register() {
        registerSkills();
        registerVampireInvulnerability();
        registerBloodServantCombatAndSacrifice();
        registerVampireServantCapOnDeath();
        registerWerewolfRevolverOnVampireDeath();
    }

    private static void registerSkills() {
        RoleSkill.register(
                VampireRole.INSTANCE,
                RoleSkill.skill(
                                HabiRolePort.id("vampire_embrace"),
                                "skill.habi_role_port.vampire.embrace",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
                                    if (game == null
                                            || !game.isRunning()
                                            || !GameUtils.isPlayerAliveAndSurvival(p)) {
                                        return false;
                                    }
                                    ServerPlayer target =
                                            PortTargetFinders.findLookTarget(p, VampirePlayerComponent.SKILL_RANGE, 0.8);
                                    if (target == null) {
                                        p.displayClientMessage(
                                                Component.translatable("message.habi_role_port.vampire.invalid_target")
                                                        .withStyle(ChatFormatting.RED),
                                                true);
                                        return false;
                                    }
                                    return PortComponents.VAMPIRE.get(p).useSkill(target);
                                })
                        .cooldownSeconds(60)
                        .showOnHud(true)
                        .announceToSelf(false)
                        .build());

        RoleSkill.register(
                WerewolfRole.INSTANCE,
                RoleSkill.skill(
                                HabiRolePort.id("werewolf_mark"),
                                "skill.habi_role_port.werewolf.mark",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
                                    if (game == null
                                            || !game.isRunning()
                                            || !GameUtils.isPlayerAliveAndSurvival(p)) {
                                        return false;
                                    }
                                    Player target = PortTargetFinders.findLineTarget(p, 100.0);
                                    if (target == null) {
                                        p.displayClientMessage(
                                                Component.translatable("message.habi_role_port.werewolf.no_target")
                                                        .withStyle(ChatFormatting.RED),
                                                true);
                                        return false;
                                    }
                                    PortComponents.WEREWOLF.get(p).markTarget(target.getUUID());
                                    return true;
                                })
                        .cooldownSeconds(5)
                        .showOnHud(true)
                        .announceToSelf(true)
                        .build());
    }

    private static void registerVampireInvulnerability() {
        AllowPlayerDeath.EVENT.register((player, deathReason) -> !isInvulnerableWhileRunning(player));
        AllowPlayerDeathWithKiller.EVENT.register(
                (player, killer, deathReason) -> !isInvulnerableWhileRunning(player));
    }

    private static boolean isInvulnerableWhileRunning(Player player) {
        if (player == null || player.level().isClientSide) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null || !game.isRunning()) {
            return false;
        }
        VampirePlayerComponent comp = PortComponents.VAMPIRE.get(player);
        return comp != null && comp.isInvulnerable();
    }

    private static void registerBloodServantCombatAndSacrifice() {
        // 血仆不可击杀主君或范海辛（在护盾前直接拦截）。
        AllowPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (victim == null || killer == null || victim.level().isClientSide) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
            if (game == null || !game.isRunning() || BloodServantRole.INSTANCE == null) {
                return true;
            }
            if (!game.isRole(killer, BloodServantRole.INSTANCE)) {
                return true;
            }
            if (VampireRole.INSTANCE != null && game.isRole(victim, VampireRole.INSTANCE)) {
                if (killer instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                            Component.translatable("message.habi_role_port.blood_servant.cannot_hurt_vampire")
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
                return false;
            }
            if (WerewolfRole.INSTANCE != null && game.isRole(victim, WerewolfRole.INSTANCE)) {
                if (killer instanceof ServerPlayer sp) {
                    sp.displayClientMessage(
                            Component.translatable("message.habi_role_port.blood_servant.cannot_hurt_werewolf")
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
                return false;
            }
            return true;
        });

        // 血仆替死挂载在护盾结算之后：先消耗德古拉自身护盾，再由绑定该主君的血仆替死。
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (ForceKillContext.isForced()) {
                return true;
            }
            if (victim == null || victim.level().isClientSide || VampireRole.INSTANCE == null) {
                return true;
            }
            if (HabiRolePort.id("werewolf_counter").equals(deathReason)) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
            if (game == null || !game.isRunning() || !game.isRole(victim, VampireRole.INSTANCE)) {
                return true;
            }
            return !BloodServantPlayerComponent.trySacrificeFor(victim);
        });
    }

    private static void registerVampireServantCapOnDeath() {
        // 仅监听 OnPlayerDeath，避免 OnPlayerDeathWithKiller 双触发调度两次任务。
        OnPlayerDeath.EVENT.register((dead, deathReason) -> onBloodServantDeath(dead));
    }

    private static void onBloodServantDeath(Player dead) {
        if (dead == null
                || dead.level().isClientSide
                || BloodServantRole.INSTANCE == null
                || VampireRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dead.level());
        if (game == null || !game.isRunning() || !game.isRole(dead, BloodServantRole.INSTANCE)) {
            return;
        }
        if (!(dead instanceof ServerPlayer sp) || sp.getServer() == null) {
            return;
        }
        sp.getServer().execute(() -> {
            SREGameWorldComponent currentGame = SREGameWorldComponent.KEY.get(sp.serverLevel());
            if (currentGame == null || !currentGame.isRunning()) {
                return;
            }
            int aliveServants = 0;
            ServerPlayer master = null;
            for (ServerPlayer p : sp.serverLevel().players()) {
                if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                    continue;
                }
                if (currentGame.isRole(p, BloodServantRole.INSTANCE)) {
                    aliveServants++;
                }
                if (currentGame.isRole(p, VampireRole.INSTANCE)) {
                    master = p;
                }
            }
            if (master != null
                    && aliveServants == 0
                    && PortComponents.VAMPIRE.get(master).getRemainingUses() <= 0) {
                PortComponents.VAMPIRE.get(master).lockFurtherEmbraces();
            }
        });
    }

    private static void registerWerewolfRevolverOnVampireDeath() {
        // 仅监听 OnPlayerDeath，避免德古拉死亡时向范海辛发双份提示。
        OnPlayerDeath.EVENT.register((victim, deathReason) -> handleVampireDeath(victim));
    }

    private static void handleVampireDeath(Player victim) {
        if (victim == null
                || victim.level().isClientSide
                || VampireRole.INSTANCE == null
                || WerewolfRole.INSTANCE == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
        if (game == null || !game.isRunning() || !game.isRole(victim, VampireRole.INSTANCE)) {
            return;
        }
        for (Player player : victim.level().players()) {
            if (player == victim || !GameUtils.isPlayerAliveAndSurvival(player)) {
                continue;
            }
            if (game.isRole(player, WerewolfRole.INSTANCE)) {
                PortComponents.WEREWOLF.get(player).enableRevolverPickup();
            }
        }
    }
}
