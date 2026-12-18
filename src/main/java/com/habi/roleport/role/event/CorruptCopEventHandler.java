package com.habi.roleport.role.event;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseResult;

/** 黑警事件处理：不掉枪、阵亡退出黑警时刻、击杀音效（已禁止购买、摘取、拾取或使用手铐）。 */
public final class CorruptCopEventHandler {
    private CorruptCopEventHandler() {}

    public static void register() {
        registerCorruptCopNoGunDrop();
        registerCorruptCopDeathAndKill();
    }

    private static void registerCorruptCopNoGunDrop() {
        AllowShootRevolverDrop.EVENT.register((shooter, victim) -> {
            if (shooter == null || shooter.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return TrueFalseResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(shooter.level());
            if (game != null && game.isRole(shooter, CorruptCopRole.INSTANCE)) {
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });
    }

    private static void registerCorruptCopDeathAndKill() {
        OnPlayerDeath.EVENT.register((victim, deathReason) -> {
            if (victim == null || victim.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
            if (game != null && game.isRole(victim, CorruptCopRole.INSTANCE)) {
                PortComponents.CORRUPT_COP.get(victim).endCorruptCopMoment();
            }
        });

        OnPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (killer == null || killer.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(killer.level());
            if (game != null
                    && game.isRunning()
                    && game.isRole(killer, CorruptCopRole.INSTANCE)
                    && PlayerParticipation.isActive(killer)) {
                PortComponents.CORRUPT_COP.get(killer).onKill();
            }
        });
    }
}
