package com.habi.roleport.mixin.client;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.catalog.VampireRole;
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
 * 防止上游死亡透视/常规直觉高亮暴露德古拉；
 * 同时放行：月圆对决者白框、有透视的德古拉同伴、进入黑警时刻的黑警、标记/近距感知的范海辛、以及标记中的静语者。
 * 在 mixins.json 中必须早于 {@link PortInstinctHighlightMixin} 注册。
 */
@Mixin(value = SREClient.class, remap = false)
public abstract class VampireInstinctImmunityMixin {
    @Inject(
            method = {"getCachedInstinctHighlight", "getInstinctHighlight"},
            at = @At("RETURN"),
            cancellable = true,
            remap = false)
    private static void habi$hideVampireInstinctOutline(
            Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        if (!(target instanceof Player targetPlayer)
                || SREClient.gameComponent == null
                || !SREClient.gameComponent.isRunning()) {
            return;
        }

        Player viewer = Minecraft.getInstance().player;
        if (viewer != null && GameUtils.isPlayerSpectatingOrCreative(viewer)) {
            return;
        }

        if (SREClient.gameComponent.isInstinctHidden(targetPlayer.getUUID())) {
            cir.setReturnValue(OptionalInt.empty());
            return;
        }

        if (VampireRole.INSTANCE == null
                || !SREClient.gameComponent.isRole(targetPlayer, VampireRole.INSTANCE)) {
            return;
        }

        MoonDuelWorldComponent duel = MoonDuelWorldComponent.KEY.get(targetPlayer.level());
        if (duel != null && duel.isDuelist(targetPlayer.getUUID())) {
            return;
        }

        if (viewer != null && GameUtils.isPlayerAliveAndSurvival(viewer)) {
            if (com.habi.roleport.role.catalog.BloodServantRole.INSTANCE != null
                    && SREClient.gameComponent.isRole(viewer, com.habi.roleport.role.catalog.BloodServantRole.INSTANCE)
                    && targetPlayer.getUUID().equals(PortComponents.BLOOD_SERVANT.get(viewer).getMasterUuid())) {
                return;
            }
            if (SREClient.gameComponent.isRole(viewer, VampireRole.INSTANCE)
                    && PortComponents.VAMPIRE.get(viewer).hasInstinctVision()) {
                return;
            }
            if (CorruptCopRole.INSTANCE != null
                    && SREClient.gameComponent.isRole(viewer, CorruptCopRole.INSTANCE)
                    && PortComponents.CORRUPT_COP.get(viewer).hasInstinctVision()) {
                return;
            }
            if (SilencerRole.INSTANCE != null
                    && SREClient.gameComponent.isRole(viewer, SilencerRole.INSTANCE)
                    && targetPlayer.getUUID().equals(PortComponents.SILENCER.get(viewer).getMarkedTargetUuid())) {
                return;
            }
            if (WerewolfRole.INSTANCE != null
                    && SREClient.gameComponent.isRole(viewer, WerewolfRole.INSTANCE)) {
                WerewolfPlayerComponent werewolf = PortComponents.WEREWOLF.get(viewer);
                if (targetPlayer.getUUID().equals(werewolf.getMarkedTarget())) {
                    return;
                }
                if (werewolf.hasEnhancedPerception()
                        && viewer.distanceTo(targetPlayer) <= WerewolfPlayerComponent.VAMPIRE_DETECT_RANGE) {
                    return;
                }
            }
        }

        cir.setReturnValue(OptionalInt.empty());
    }
}
