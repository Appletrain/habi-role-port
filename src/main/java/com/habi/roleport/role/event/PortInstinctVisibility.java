package com.habi.roleport.role.event;

import com.habi.roleport.role.catalog.BloodServantRole;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habi.roleport.role.component.werewolf.WerewolfPlayerComponent;
import io.wifi.starrailexpress.api.RoleVisibilityService;
import io.wifi.starrailexpress.api.RoleVisibilityService.InstinctOverride;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative instinct visibility rules for habi-role-port under SRE Role View v2:
 * - Hides Dracula from all killer/other instincts without leaking Dracula's role ID to clients,
 *   while allowing Moon Duel, Blood Servant (own master), Corrupt Cop Moment, Silencer mark,
 *   Van Helsing mark/5-block sense, and fellow Dracula with vision.
 * - Computes Van Helsing's enhanced 5-block non-innocent perception server-side.
 */
public final class PortInstinctVisibility {
    private static final int DUEL_WHITE = 0xFFFFFFFF;
    private static final int WEREWOLF_SENSE_RED = 0xFFFF0000;
    private static final int MASTER_CRIMSON = 0xFFFF0000;
    private static boolean registered;

    private PortInstinctVisibility() {}

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        RoleVisibilityService.registerInstinctProvider(10, PortInstinctVisibility::evaluate);
    }

    private static InstinctOverride evaluate(
            ServerLevel level,
            ServerPlayer viewer,
            SRERole viewerRole,
            ServerPlayer target,
            SRERole targetRole) {
        if (viewerRole == null || targetRole == null) {
            return InstinctOverride.pass();
        }

        // Explicit skill marks have their own colors in PortRoleView and are independent of ordinary instinct.
        if (viewerRole == SilencerRole.INSTANCE) {
            var silencer = PortComponents.SILENCER.peek(viewer);
            if (silencer != null && target.getUUID().equals(silencer.getMarkedTargetUuid())) {
                return InstinctOverride.allow();
            }
        }
        WerewolfPlayerComponent werewolf = viewerRole == WerewolfRole.INSTANCE
                ? PortComponents.WEREWOLF.peek(viewer) : null;
        if (werewolf != null && target.getUUID().equals(werewolf.getMarkedTarget())) {
            return InstinctOverride.allow();
        }

        if (VampireRole.INSTANCE != null && targetRole.identifier().equals(VampireRole.INSTANCE.identifier())) {
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(level);
            if (duel != null && duel.isDuelist(target.getUUID())) {
                return InstinctOverride.color(DUEL_WHITE);
            }
            if (viewerRole == VampireRole.INSTANCE) {
                var vampire = PortComponents.VAMPIRE.peek(viewer);
                if (vampire != null && vampire.hasInstinctVision()) return InstinctOverride.allow();
            }
            if (viewerRole == BloodServantRole.INSTANCE) {
                var servant = PortComponents.BLOOD_SERVANT.peek(viewer);
                if (servant != null && target.getUUID().equals(servant.getMasterUuid())) {
                    return InstinctOverride.color(MASTER_CRIMSON);
                }
            }
            if (viewerRole == CorruptCopRole.INSTANCE) {
                var cop = PortComponents.CORRUPT_COP.peek(viewer);
                if (cop != null && cop.hasInstinctVision()) return InstinctOverride.allow();
            }
            if (werewolf != null) {
                if (werewolf.hasEnhancedPerception()
                        && viewer.distanceTo(target) <= WerewolfPlayerComponent.VAMPIRE_DETECT_RANGE) {
                    return InstinctOverride.color(WEREWOLF_SENSE_RED);
                }
            }
            return InstinctOverride.hide();
        }

        if (werewolf != null) {
            if (werewolf.hasEnhancedPerception()
                    && viewer.distanceTo(target) <= WerewolfPlayerComponent.VAMPIRE_DETECT_RANGE
                    && !targetRole.isInnocent()
                    && !targetRole.isVigilanteTeam()) {
                return InstinctOverride.color(WEREWOLF_SENSE_RED);
            }
        }

        return InstinctOverride.pass();
    }
}
