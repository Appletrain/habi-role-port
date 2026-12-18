package com.habi.roleport.net;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.net.payload.InstantKillerSelectC2SPacket;
import com.habi.roleport.net.payload.SilencerSelectC2SPacket;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.instant_killer.InstantKillerPlayerComponent;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import com.habi.roleport.role.component.silencer.SilencerPlayerComponent;
import com.habi.roleport.role.event.PortTargetFinders;
import com.habitrain.core.api.role.v2.SkillTargetGuardApi;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.init.ModEffects;

import java.util.UUID;

/** C2S 背包选人包注册 + 服务端处理。 */
public final class PortPackets {
    private PortPackets() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(SilencerSelectC2SPacket.ID, SilencerSelectC2SPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(InstantKillerSelectC2SPacket.ID, InstantKillerSelectC2SPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SilencerSelectC2SPacket.ID, (payload, context) -> {
            ServerPlayer silencer = context.player();
            context.server().execute(() -> handleSilencerSelect(silencer, payload.targetPlayer()));
        });
        ServerPlayNetworking.registerGlobalReceiver(InstantKillerSelectC2SPacket.ID, (payload, context) -> {
            ServerPlayer killer = context.player();
            context.server().execute(() -> handleInstantKillerSelect(killer, payload.targetPlayer()));
        });
        HabiRolePort.LOGGER.info("[habi_role_port] C2S packets registered: silencer/instant_killer");
    }

    /** Shared by the G-key skill and the inventory-avatar selector. */
    public static boolean handleSilencerSelect(ServerPlayer silencer, UUID targetUuid) {
        if (silencer == null
                || targetUuid == null
                || silencer.level().isClientSide
                || !(silencer.level() instanceof ServerLevel level)) {
            return false;
        }
        if (silencer.hasEffect(ModEffects.SAFE_TIME)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || !GameUtils.isGameRunning(silencer) || SilencerRole.INSTANCE == null) {
            return false;
        }
        if (!game.isRole(silencer, SilencerRole.INSTANCE) || !PlayerParticipation.isActive(silencer)) {
            return false;
        }
        SilencerPlayerComponent comp = PortComponents.SILENCER.get(silencer);
        ServerPlayer target = level.getServer().getPlayerList().getPlayer(targetUuid);
        if (target == null
                || target.level() != silencer.level()
                || !PlayerParticipation.isActive(target)
                || PortComponents.isSwallowed(target)) {
            if (comp.hasMarkedTarget() && targetUuid.equals(comp.getMarkedTargetUuid())) {
                comp.clearMarkAndCooldown();
            }
            silencer.displayClientMessage(
                    Component.translatable("message.habi_role_port.silencer.target_invalid")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (!PortTargetFinders.isTargetAllowed(silencer, target)) {
            silencer.displayClientMessage(
                    Component.translatable("message.habi_role_port.silencer.target_invalid")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        // 第一次：标记（须同维度 3 格内）
        if (!comp.hasMarkedTarget()) {
            if (comp.isMarkCooldown()) {
                silencer.displayClientMessage(
                        Component.translatable("message.habi_role_port.silencer.cooldown")
                                .withStyle(ChatFormatting.RED),
                        true);
                return false;
            }
            if (silencer.distanceTo(target) > 3.0) {
                silencer.displayClientMessage(
                        Component.translatable("message.habi_role_port.silencer.too_far")
                                .withStyle(ChatFormatting.RED),
                        true);
                return false;
            }
            if (target.getUUID().equals(silencer.getUUID())) {
                return false;
            }
            comp.markTarget(target.getUUID(), target.getName().getString());
            silencer.displayClientMessage(
                    Component.translatable("message.habi_role_port.silencer.marked", target.getName().getString())
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return true;
        }

        // 第二次：对同一标记目标静语（可同维度任意位置）
        if (!targetUuid.equals(comp.getMarkedTargetUuid())) {
            silencer.displayClientMessage(
                    Component.translatable("message.habi_role_port.silencer.wrong_target")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        SilencedPlayerTracker.silence(target, 60 * 20);
        silencer.displayClientMessage(
                Component.translatable("message.habi_role_port.silencer.silenced", target.getName().getString())
                        .withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
        target.displayClientMessage(
                Component.translatable("message.habi_role_port.silencer.you_are_silenced")
                        .withStyle(ChatFormatting.DARK_PURPLE),
                true);
        comp.clearMark();
        return true;
    }

    private static void handleInstantKillerSelect(ServerPlayer killer, UUID targetUuid) {
        if (killer == null || targetUuid == null || killer.level().isClientSide) {
            return;
        }
        if (killer.hasEffect(ModEffects.SAFE_TIME)) {
            killer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.safe_time")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(killer.level());
        if (game == null || !GameUtils.isGameRunning(killer) || InstantKillerRole.INSTANCE == null) {
            return;
        }
        if (!game.isRole(killer, InstantKillerRole.INSTANCE) || !PlayerParticipation.isActive(killer)) {
            return;
        }
        if (SkillTargetGuardApi.isServerTargetBlocked(killer, targetUuid)) {
            killer.displayClientMessage(
                    Component.translatable("message.habi_role_port.instant_killer.target_invalid")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        InstantKillerPlayerComponent comp = PortComponents.INSTANT_KILLER.get(killer);
        comp.useInstantKillAbility(targetUuid);
    }
}
