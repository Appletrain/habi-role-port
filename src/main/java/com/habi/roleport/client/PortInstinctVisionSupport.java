package com.habi.roleport.client;

import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/** 共享客户端增强透视逻辑（德古拉月圆胜出透视 & 黑警时刻透视），强校验观察者存活且无热路径日志。 */
public final class PortInstinctVisionSupport {
    private PortInstinctVisionSupport() {}

    public static TrueFalseAndCustomResult<Integer> tryHighlight(
            Player self,
            Entity target,
            SRERole requiredRole,
            Predicate<Player> hasVision,
            int highlightColor) {
        if (self == null || !(target instanceof Player targetPlayer)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (requiredRole == null
                || !GameUtils.isPlayerAliveAndSurvival(self)
                || !SREClient.gameComponent.isRole(self, requiredRole)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!hasVision.test(self)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (targetPlayer.getUUID().equals(self.getUUID())
                || !GameUtils.isPlayerAliveAndSurvival(targetPlayer)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (PortComponents.SWALLOWED.get(targetPlayer).isSwallowed()) {
            return TrueFalseAndCustomResult.pass();
        }
        return TrueFalseAndCustomResult.custom(highlightColor);
    }
}
