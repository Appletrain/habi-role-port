package com.habi.roleport.client;

import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.contract.client.RoleViewEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** 共享客户端增强透视逻辑（德古拉月圆胜出透视 & 黑警时刻透视），强校验观察者存活且无热路径日志。 */
public final class PortInstinctVisionSupport {
    private PortInstinctVisionSupport() {}

    static void register(Supplier<SRERole> role, Predicate<Player> hasVision, int highlightColor) {
        RoleViewEvents.InstinctGrant grant = self -> {
            var game = RoleClient.game();
            var required = role.get();
            return self != null && game != null && game.isRunning() && required != null
                    && game.isRole(self, required) && PlayerParticipation.isActive(self)
                    && !PortComponents.isSwallowed(self) && hasVision.test(self);
        };
        RoleViewEvents.GRANT_INSTINCT.register(grant);
        CommonInstinctEvents.ALIVE_COMMON_AFTER_EVENT.register((self, target, enabled) -> {
            if (!enabled || !(target instanceof Player other) || !grant.active(self)) {
                return TrueFalseAndCustomResult.pass();
            }
            if (other.getUUID().equals(self.getUUID()) || !PlayerParticipation.isActive(other)
                    || PortComponents.isSwallowed(other)) {
                return TrueFalseAndCustomResult.disallow();
            }
            return TrueFalseAndCustomResult.custom(highlightColor);
        });
    }
}
