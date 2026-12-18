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
    private static final int WEREWOLF_MARK_BROWN = 0xFF8B4513;
    private static final int WEREWOLF_SENSE_RED = 0xFFFF0000;
    private static final int SILENCER_MARK_BLUE = 0xFF3399FF;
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

        if (VampireRole.INSTANCE != null && targetRole.identifier().equals(VampireRole.INSTANCE.identifier())) {
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.get(level);
            if (duel != null && duel.isDuelist(target.getUUID())) {
                return InstinctOverride.color(DUEL_WHITE);
            }
            if (viewerRole == VampireRole.INSTANCE
                    && PortComponents.VAMPIRE.get(viewer).hasInstinctVision()) {
                return InstinctOverride.allow();
            }
            if (BloodServantRole.INSTANCE != null
                    && viewerRole == BloodServantRole.INSTANCE
                    && target.getUUID().equals(PortComponents.BLOOD_SERVANT.get(viewer).getMasterUuid())) {
                return InstinctOverride.color(MASTER_CRIMSON);
            }
            if (CorruptCopRole.INSTANCE != null
                    && viewerRole == CorruptCopRole.INSTANCE
                    && PortComponents.CORRUPT_COP.get(viewer).hasInstinctVision()) {
                return InstinctOverride.allow();
            }
            if (SilencerRole.INSTANCE != null
                    && viewerRole == SilencerRole.INSTANCE
                    && target.getUUID().equals(PortComponents.SILENCER.get(viewer).getMarkedTargetUuid())) {
                return InstinctOverride.color(SILENCER_MARK_BLUE);
            }
            if (WerewolfRole.INSTANCE != null && viewerRole == WerewolfRole.INSTANCE) {
                WerewolfPlayerComponent werewolf = PortComponents.WEREWOLF.get(viewer);
                if (target.getUUID().equals(werewolf.getMarkedTarget())) {
                    return InstinctOverride.color(WEREWOLF_MARK_BROWN);
                }
                if (werewolf.hasEnhancedPerception()
                        && viewer.distanceTo(target) <= WerewolfPlayerComponent.VAMPIRE_DETECT_RANGE) {
                    return InstinctOverride.color(WEREWOLF_SENSE_RED);
                }
            }
            return InstinctOverride.hide();
        }

        if (WerewolfRole.INSTANCE != null && viewerRole == WerewolfRole.INSTANCE) {
            WerewolfPlayerComponent werewolf = PortComponents.WEREWOLF.get(viewer);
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
