package com.habi.roleport.role.event;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.content.item.HandCuffsItem;
import org.agmas.noellesroles.utils.RoleUtils;

/** 黑警事件处理：不掉枪、空手取手铐、阵亡退出黑警时刻、击杀音效。 */
public final class CorruptCopEventHandler {
    private CorruptCopEventHandler() {}

    public static void register() {
        registerCorruptCopNoGunDrop();
        registerCorruptCopHandcuffRemoval();
        registerCorruptCopDeathAndKill();
    }

    private static void registerCorruptCopNoGunDrop() {
        AllowShootRevolverDrop.EVENT.register((shooter, victim) -> {
            if (shooter == null || shooter.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return TrueFalseResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(shooter.level());
            if (game != null && game.isRole(shooter, CorruptCopRole.INSTANCE)) {
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });
    }

    private static void registerCorruptCopHandcuffRemoval() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide
                    || hand != InteractionHand.MAIN_HAND
                    || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(sp) || !sp.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null
                    || !game.isRunning()
                    || CorruptCopRole.INSTANCE == null
                    || !game.isRole(sp, CorruptCopRole.INSTANCE)) {
                return InteractionResult.PASS;
            }
            if (HandCuffsItem.hasHandCuff(sp)) {
                return InteractionResult.PASS;
            }
            if (entity instanceof Player target && HandCuffsItem.hasHandCuff(target)) {
                ItemStack handcuffItem = HandCuffsItem.putOffHandCuff(target);
                if (handcuffItem == null || handcuffItem.isEmpty()) {
                    return InteractionResult.FAIL;
                }
                ItemStack copy = handcuffItem.copy();
                if (!RoleUtils.insertStackInFreeSlot(sp, copy) && !sp.getInventory().add(copy)) {
                    sp.drop(copy, false);
                }
                sp.displayClientMessage(
                        Component.translatable("item.noellesroles.handcuffs.put_off", target.getName())
                                .withStyle(ChatFormatting.GREEN),
                        true);
                target.displayClientMessage(
                        Component.translatable("item.noellesroles.handcuffs.reciever_put_off", sp.getName())
                                .withStyle(ChatFormatting.GREEN),
                        true);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    private static void registerCorruptCopDeathAndKill() {
        OnPlayerDeath.EVENT.register((victim, deathReason) -> {
            if (victim == null || victim.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
            if (game != null && game.isRole(victim, CorruptCopRole.INSTANCE)) {
                PortComponents.CORRUPT_COP.get(victim).endCorruptCopMoment();
            }
        });

        OnPlayerDeathWithKiller.EVENT.register((victim, killer, deathReason) -> {
            if (killer == null || killer.level().isClientSide || CorruptCopRole.INSTANCE == null) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(killer.level());
            if (game != null
                    && game.isRunning()
                    && game.isRole(killer, CorruptCopRole.INSTANCE)
                    && GameUtils.isPlayerAliveAndSurvival(killer)) {
                PortComponents.CORRUPT_COP.get(killer).onKill();
            }
        });
    }
}
