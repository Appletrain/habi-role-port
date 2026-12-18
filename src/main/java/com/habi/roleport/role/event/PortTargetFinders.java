package com.habi.roleport.role.event;

import com.habitrain.core.api.role.v2.SkillTargetGuardApi;
import io.wifi.starrailexpress.event.AllowPlayerMarked;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 跨职业共享的射线/视线目标查找辅助。 */
public final class PortTargetFinders {
    private PortTargetFinders() {}

    public static ServerPlayer findLookTarget(ServerPlayer player, double range, double minDot) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        AABB box = new AABB(eye, eye.add(look.scale(range))).inflate(1.0);
        List<ServerPlayer> nearby = level.getPlayers(p -> p != player
                && PlayerParticipation.isActive(p)
                && isTargetAllowed(player, p)
                && p.distanceTo(player) <= range
                && box.intersects(p.getBoundingBox()));
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer t : nearby) {
            Vec3 to = t.position().add(0, t.getEyeHeight() / 2, 0).subtract(eye).normalize();
            if (look.dot(to) > minDot && player.hasLineOfSight(t)) {
                double d = player.distanceTo(t);
                if (d < bestDist) {
                    bestDist = d;
                    best = t;
                }
            }
        }
        return best;
    }

    public static Player findLineTarget(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player other : player.level().players()) {
            if (other == player
                    || !PlayerParticipation.isActive(other)
                    || !isTargetAllowed(player, other)
                    || !player.hasLineOfSight(other)) {
                continue;
            }
            Vec3 pos = other.position().add(0, other.getEyeHeight() / 2, 0);
            if (pos.subtract(eye).dot(look) <= 0.0) {
                continue;
            }
            double d = distanceToLine(pos, eye, end);
            if (d < 2.0 && d < bestD) {
                best = other;
                bestD = d;
            }
        }
        return best;
    }

    public static boolean isTargetAllowed(ServerPlayer self, Player target) {
        if (self == null || target == null) {
            return false;
        }
        if (SkillTargetGuardApi.isServerTargetBlocked(self, target.getUUID())) {
            return false;
        }
        return AllowPlayerMarked.EVENT.invoker().allowMarked(self, target);
    }

    private static double distanceToLine(Vec3 point, Vec3 start, Vec3 end) {
        Vec3 line = end.subtract(start);
        double len2 = line.lengthSqr();
        if (len2 == 0) {
            return point.distanceTo(start);
        }
        double t = Math.max(0, Math.min(1, point.subtract(start).dot(line) / len2));
        return point.distanceTo(start.add(line.scale(t)));
    }
}
