package com.habi.roleport.mixin.client;

import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habi.roleport.role.component.werewolf.WerewolfPlayerComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;

/**
 * Replaces the removed OnGetInstinctHighlight event (SRE 4.3.0) with mixin-based
 * highlights for werewolf mark, silencer mark, and moon duelists.
 */
@Mixin(value = SREClient.class, remap = false)
public abstract class PortInstinctHighlightMixin {
    private static final int DUEL_WHITE = 0xFFFFFF;
    private static final int WEREWOLF_MARK_BROWN = 0x8B4513;
    private static final int WEREWOLF_SENSE_RED = 0xFF0000;
    private static final int SILENCER_MARK_BLUE = 0x3399FF;

    @Inject(
            method = {"getCachedInstinctHighlight", "getInstinctHighlight"},
            at = @At("RETURN"),
            cancellable = true,
            remap = false)
    private static void habi$addCustomInstinctHighlights(
            Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        if (!(target instanceof Player targetPlayer)) {
            return;
        }

        var self = Minecraft.getInstance().player;
        if (self == null
                || SREClient.gameComponent == null
                || !SREClient.gameComponent.isRunning()) {
            return;
        }

        if (GameUtils.isPlayerAliveAndSurvival(targetPlayer)) {
            MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(self.level());
            if (duel != null && duel.isDuelist(targetPlayer.getUUID())) {
                cir.setReturnValue(OptionalInt.of(DUEL_WHITE));
                return;
            }
        }

        if (!GameUtils.isPlayerAliveAndSurvival(self)
                || !GameUtils.isPlayerAliveAndSurvival(targetPlayer)) {
            return;
        }

        if (SilencerRole.INSTANCE != null
                && SREClient.gameComponent.isRole(self, SilencerRole.INSTANCE)
                && targetPlayer.getUUID().equals(
                        PortComponents.SILENCER.get(self).getMarkedTargetUuid())) {
            cir.setReturnValue(OptionalInt.of(SILENCER_MARK_BLUE));
            return;
        }

        if (WerewolfRole.INSTANCE != null
                && SREClient.gameComponent.isRole(self, WerewolfRole.INSTANCE)) {
            WerewolfPlayerComponent werewolf = PortComponents.WEREWOLF.get(self);
            if (targetPlayer.getUUID().equals(werewolf.getMarkedTarget())) {
                cir.setReturnValue(OptionalInt.of(WEREWOLF_MARK_BROWN));
                return;
            }
            if (werewolf.hasEnhancedPerception()
                    && self.distanceTo(targetPlayer) <= WerewolfPlayerComponent.VAMPIRE_DETECT_RANGE) {
                Integer serverColor = SREClient.gameComponent.getInstinctColorOverride(targetPlayer.getUUID());
                if (serverColor != null) {
                    cir.setReturnValue(OptionalInt.of(serverColor));
                    return;
                }
                var targetRole = SREClient.gameComponent.getRole(targetPlayer);
                if (targetRole != null && !targetRole.isInnocent() && !targetRole.isVigilanteTeam()) {
                    cir.setReturnValue(OptionalInt.of(WEREWOLF_SENSE_RED));
                }
            }
        }
    }
}
