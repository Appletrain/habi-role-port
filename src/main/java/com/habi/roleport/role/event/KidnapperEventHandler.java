package com.habi.roleport.role.event;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.event.OnShieldBroken;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 绑匪事件处理：迷药手帕使用、人质护盾后赎金/救援、对绑匪有效击杀行为（破盾/击杀）救走人质、射击被绑人质免掉枪。 */
public final class KidnapperEventHandler {
    private KidnapperEventHandler() {}

    public static void register() {
        registerSedativeHandkerchief();
        registerKidnapperKillAndHostageRules();
        registerHostageNoRevolverDrop();
    }

    private static void registerSedativeHandkerchief() {
        AttackEntityCallback.EVENT.register(KidnapperEventHandler::trySedative);
        UseEntityCallback.EVENT.register(KidnapperEventHandler::trySedative);
    }

    private static InteractionResult trySedative(net.minecraft.world.entity.player.Player attacker,
            net.minecraft.world.level.Level world, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.entity.Entity target, net.minecraft.world.phys.EntityHitResult hitResult) {
        if (world.isClientSide || !(attacker instanceof ServerPlayer serverAttacker)) {
            return InteractionResult.PASS;
        }
        ItemStack stack = attacker.getItemInHand(hand);
        if (!PortShops.isSedativeHandkerchief(stack)) {
            return InteractionResult.PASS;
        }
        if (!(target instanceof ServerPlayer serverTarget)) {
            return InteractionResult.PASS;
        }
        boolean ok = KidnapperPlayerComponent.tryUseSedativeHandkerchief(
                serverAttacker, serverTarget, stack);
        return ok ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private static void registerKidnapperKillAndHostageRules() {
        // 1) 非杀手侧有效击杀行为打破绑匪护盾时，立即解救其控制的人质并结算救人费（不走原版 ALLOW_DAMAGE，避免左键轻击误解救）。
        OnShieldBroken.EVENT.register((victim, killer) -> {
            if (!(victim instanceof ServerPlayer kidnapperPlayer)
                    || !(killer instanceof ServerPlayer attacker)) {
                return;
            }
            rescueHostagesFromKidnapper(kidnapperPlayer, attacker, true);
        });

        // 2) 护盾后判死阶段：先处理非杀手侧对无盾/穿盾绑匪的击杀解救（不拦绑匪死亡），再处理命中人质本人的赎金/救援规则。
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (!(victim instanceof ServerPlayer victimPlayer)) {
                return true;
            }
            if (killer instanceof ServerPlayer killerPlayer && killerPlayer != victimPlayer) {
                rescueHostagesFromKidnapper(victimPlayer, killerPlayer, false);
            }

            KidnapperPlayerComponent hostage = PortComponents.KIDNAPPER.peek(victimPlayer);
            if (hostage == null || !hostage.isUnderSedativeEffect()) {
                return true;
            }
            if (!(killer instanceof ServerPlayer killerPlayer) || killerPlayer == victimPlayer) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victimPlayer.level());
            if (game == null || !game.isRunning()) {
                return true;
            }
            if (isKillerSide(killerPlayer)) {
                if (hostage.tryPayRansom(killerPlayer)) {
                    return false;
                }
                hostage.killedByEnemy(killerPlayer);
                return true;
            }
            hostage.chargeRescueFee();
            hostage.rescueBy(killerPlayer);
            return false;
        });
    }

    private static void registerHostageNoRevolverDrop() {
        AllowShootRevolverDrop.EVENT.register((shooter, target) -> {
            if (!(shooter instanceof ServerPlayer serverShooter)
                    || !(target instanceof ServerPlayer serverTarget)
                    || serverShooter.level().isClientSide
                    || serverShooter == serverTarget
                    || serverShooter.level() != serverTarget.level()) {
                return TrueFalseResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverTarget.level());
            if (game == null || !game.isRunning()) {
                return TrueFalseResult.PASS;
            }
            KidnapperPlayerComponent hostage = PortComponents.KIDNAPPER.peek(serverTarget);
            if (hostage == null || !hostage.isUnderSedativeEffect()) {
                return TrueFalseResult.PASS;
            }
            // 人质每 tick 与绑匪重合，非杀手侧开枪解救命中平民人质时豁免掉枪；杀手侧仍返回 PASS 保留原有枪械规则。
            return isKillerSide(serverShooter) ? TrueFalseResult.PASS : TrueFalseResult.FALSE;
        });
    }

    private static void rescueHostagesFromKidnapper(
            ServerPlayer kidnapperPlayer, ServerPlayer attacker, boolean shieldAlreadyConsumed) {
        if (kidnapperPlayer.level().isClientSide
                || attacker == kidnapperPlayer
                || attacker.level() != kidnapperPlayer.level()
                || kidnapperPlayer.getServer() == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(kidnapperPlayer.level());
        if (game == null || !game.isRunning() || !PlayerParticipation.isActive(attacker)) {
            return;
        }
        if (isKillerSide(attacker)) {
            return;
        }
        try {
            List<KidnapperPlayerComponent> hostages = new ArrayList<>();
            for (ServerPlayer candidate : kidnapperPlayer.getServer().getPlayerList().getPlayers()) {
                KidnapperPlayerComponent hostageComp = PortComponents.KIDNAPPER.peek(candidate);
                if (hostageComp != null
                        && hostageComp.isUnderSedativeEffect()
                        && kidnapperPlayer.getUUID().equals(hostageComp.getSedativeSource())) {
                    hostages.add(hostageComp);
                }
            }
            if (hostages.isEmpty()) {
                return;
            }
            if (shieldAlreadyConsumed) {
                KidnapperPlayerComponent kidnapperComp = PortComponents.KIDNAPPER.peek(kidnapperPlayer);
                if (kidnapperComp != null) {
                    kidnapperComp.consumeTemporaryShieldOnExternalBreak();
                }
            }
            for (KidnapperPlayerComponent hostageComp : hostages) {
                if (!hostageComp.isUnderSedativeEffect()) {
                    continue;
                }
                hostageComp.chargeRescueFee();
                hostageComp.rescueBy(attacker);
            }
        } catch (RuntimeException t) {
            HabiRolePort.LOGGER.warn("[kidnapper] rescue-on-kill-action handling error", t);
        }
    }

    private static boolean isKillerSide(ServerPlayer player) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole role = game != null ? game.getRole(player) : null;
        return role != null && (role.canUseKiller() || role.isNeutralForKiller());
    }
}
