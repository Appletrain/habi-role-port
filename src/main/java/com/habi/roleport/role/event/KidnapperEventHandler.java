package com.habi.roleport.role.event;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.kidnapper.KidnapperPlayerComponent;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AfterShieldAllowPlayerDeathWithKiller;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/** 绑匪事件处理：迷药左键使用、人质护盾后赎金/救援、攻击绑匪救走全部人质。 */
public final class KidnapperEventHandler {
    private KidnapperEventHandler() {}

    public static void register() {
        registerSedativeHandkerchief();
        registerKidnapperHostageKillRule();
        registerKidnapperRescueOnHit();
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

    private static void registerKidnapperHostageKillRule() {
        AfterShieldAllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (!(victim instanceof ServerPlayer hostagePlayer)) {
                return true;
            }
            KidnapperPlayerComponent hostage = PortComponents.KIDNAPPER.peek(hostagePlayer);
            if (hostage == null || !hostage.isUnderSedativeEffect()) {
                return true;
            }
            if (!(killer instanceof ServerPlayer killerPlayer) || killerPlayer == hostagePlayer) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(hostagePlayer.level());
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

    private static void registerKidnapperRescueOnHit() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer kidnapperPlayer) || kidnapperPlayer.level().isClientSide) {
                return true;
            }
            if (!(source.getEntity() instanceof ServerPlayer attacker)
                    || attacker == kidnapperPlayer
                    || attacker.level() != kidnapperPlayer.level()) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(kidnapperPlayer.level());
            if (game == null || !game.isRunning() || !PlayerParticipation.isActive(attacker)) {
                return true;
            }
            if (isKillerSide(attacker) || kidnapperPlayer.getServer() == null) {
                return true;
            }
            try {
                for (ServerPlayer candidate : kidnapperPlayer.getServer().getPlayerList().getPlayers()) {
                    KidnapperPlayerComponent hostageComp = PortComponents.KIDNAPPER.peek(candidate);
                    if (hostageComp == null || !hostageComp.isUnderSedativeEffect()) {
                        continue;
                    }
                    if (!kidnapperPlayer.getUUID().equals(hostageComp.getSedativeSource())) {
                        continue;
                    }
                    hostageComp.chargeRescueFee();
                    hostageComp.rescueBy(attacker);
                }
            } catch (RuntimeException t) {
                HabiRolePort.LOGGER.warn("[kidnapper] rescue-on-hit handling error", t);
            }
            return true;
        });
    }

    private static boolean isKillerSide(ServerPlayer player) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole role = game != null ? game.getRole(player) : null;
        return role != null && (role.canUseKiller() || role.isNeutralForKiller());
    }
}
