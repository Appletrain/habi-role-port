package com.habi.roleport.role.event;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.net.PortPackets;
import com.habi.roleport.role.catalog.SilencerRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** 静语者事件处理：技能注册、禁聊、禁吃喝与静语计时。 */
public final class SilencerEventHandler {
    private SilencerEventHandler() {}

    public static void register() {
        registerSilencerSkill();
        registerRestrictedChat();
        registerSilencerFoodBlock();
        registerSilencerTick();
    }

    private static void registerSilencerSkill() {
        RoleSkill.register(
                SilencerRole.INSTANCE,
                RoleSkill.skill(
                                HabiRolePort.id("silencer_silence"),
                                "skill.habi_role_port.silencer.silence",
                                ctx -> {
                                    ServerPlayer p = ctx.player();
                                    SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
                                    if (game == null
                                            || !game.isRunning()
                                            || !GameUtils.isPlayerAliveAndSurvival(p)) {
                                        return false;
                                    }
                                    var component = PortComponents.SILENCER.get(p);
                                    UUID targetId;
                                    if (component.hasMarkedTarget()) {
                                        targetId = component.getMarkedTargetUuid();
                                    } else {
                                        ServerPlayer target = PortTargetFinders.findLookTarget(p, 3.0, 0.8);
                                        if (target == null) {
                                            p.displayClientMessage(
                                                    Component.translatable("message.habi_role_port.silencer.no_target")
                                                            .withStyle(ChatFormatting.RED),
                                                    true);
                                            return false;
                                        }
                                        targetId = target.getUUID();
                                    }
                                    return PortPackets.handleSilencerSelect(p, targetId);
                                })
                        .showOnHud(true)
                        .announceToSelf(false)
                        .build());
    }

    private static void registerRestrictedChat() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, parameters) -> {
            if (SilencedPlayerTracker.isSilenced(sender)) {
                return false;
            }
            return !PortComponents.SWALLOWED.get(sender).isSwallowed();
        });
    }

    private static void registerSilencerFoodBlock() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!world.isClientSide
                    && player instanceof ServerPlayer sp
                    && SilencedPlayerTracker.blockFoodUse(sp, stack)) {
                sp.displayClientMessage(
                        Component.translatable("message.habi_role_port.silencer.food_blocked")
                                .withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.pass(stack);
        });
    }

    private static void registerSilencerTick() {
        ServerTickEvents.END_SERVER_TICK.register(SilencedPlayerTracker::tickDown);
    }
}
