package com.habi.roleport.role.event;

import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.component.PortComponents;
import io.wifi.starrailexpress.cca.ExtraSlotComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.content.effects.TimeStopEffect;
import org.agmas.noellesroles.content.item.HandCuffsItem;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.init.ModItems;
import org.agmas.noellesroles.utils.RoleUtils;

/** 黑警事件处理：不掉枪、空手摘取手铐、阵亡退出黑警时刻、击杀音效。 */
public final class CorruptCopEventHandler {
    private static final ResourceLocation HANDCUFFS_SLOT =
            ResourceLocation.fromNamespaceAndPath("starrailexpress", "handcuffs");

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
            if (hand != InteractionHand.MAIN_HAND
                    || player == null
                    || player.isSpectator()
                    || !player.getMainHandItem().isEmpty()
                    || CorruptCopRole.INSTANCE == null) {
                return InteractionResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(level);
            if (game == null || !game.isRunning() || !game.isRole(player, CorruptCopRole.INSTANCE)) {
                return InteractionResult.PASS;
            }
            if (HandCuffsItem.hasHandCuff(player)
                    || player.getCooldowns().isOnCooldown(ModItems.HANDCUFFS)) {
                return InteractionResult.PASS;
            }
            if (!player.isCreative()) {
                if (!PlayerParticipation.isActive(player)
                        || player.hasEffect(ModEffects.SAFE_TIME)
                        || player.hasEffect(ModEffects.USED_BANED)
                        || (player.hasEffect(ModEffects.TIME_STOP)
                                && !TimeStopEffect.canMovePlayers.contains(player.getUUID()))) {
                    return InteractionResult.PASS;
                }
            }
            if (!(entity instanceof Player target) || target == player || !HandCuffsItem.hasHandCuff(target)) {
                return InteractionResult.PASS;
            }
            if (!player.isCreative() && !PlayerParticipation.isActive(target)) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            ItemStack handcuffItem = removeHandcuffs(target);
            if (handcuffItem.isEmpty()) {
                return InteractionResult.FAIL;
            }
            RoleUtils.giveOrDropItem(sp, handcuffItem);
            if (!sp.isCreative()) {
                sp.getCooldowns().addCooldown(ModItems.HANDCUFFS, 20);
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
        });
    }

    private static ItemStack removeHandcuffs(Player target) {
        ExtraSlotComponent extraSlots = ExtraSlotComponent.KEY.getNullable(target);
        if (extraSlots == null) {
            return ItemStack.EMPTY;
        }
        ItemStack existing = extraSlots.SLOTS.get(HANDCUFFS_SLOT);
        if (existing == null || existing.isEmpty() || !existing.is(ModItems.HANDCUFFS)) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = existing.copy();
        extraSlots.setItem(HANDCUFFS_SLOT, ItemStack.EMPTY);
        extraSlots.SLOTS.remove(HANDCUFFS_SLOT);
        return removed;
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
                    && PlayerParticipation.isActive(killer)) {
                PortComponents.CORRUPT_COP.get(killer).onKill();
            }
        });
    }
}
