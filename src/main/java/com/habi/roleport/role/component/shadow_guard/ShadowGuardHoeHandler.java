package com.habi.roleport.role.component.shadow_guard;

import com.habi.roleport.role.catalog.ShadowGuardRole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.agmas.noellesroles.init.ModEffects;

/** 暗卫击退木锄交互：强制校验对局/暗卫角色/安全时间，仅做纯击退而不造成原版致死扣血。 */
public final class ShadowGuardHoeHandler {
    private ShadowGuardHoeHandler() {}

    public static void register() {
        AttackEntityCallback.EVENT.register(ShadowGuardHoeHandler::onEntityDamaged);
    }

    public static boolean isShadowGuardHoe(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.WOODEN_HOE)) {
            return false;
        }
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag().getBoolean("shadow_guard_hoe");
    }

    private static InteractionResult onEntityDamaged(
            Player attacker, Level level, InteractionHand hand, Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide || !(attacker instanceof ServerPlayer sp)) {
            return InteractionResult.PASS;
        }
        ItemStack mainHand = attacker.getItemInHand(hand);
        if (!isShadowGuardHoe(mainHand)) {
            return InteractionResult.PASS;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null
                || !game.isRunning()
                || ShadowGuardRole.INSTANCE == null
                || !game.isRole(sp, ShadowGuardRole.INSTANCE)
                || sp.hasEffect(ModEffects.SAFE_TIME)) {
            return InteractionResult.FAIL;
        }
        if (!(entity instanceof ServerPlayer victim)
                || !PlayerParticipation.isActive(sp)
                || !PlayerParticipation.isActive(victim)) {
            return InteractionResult.PASS;
        }
        if (sp.getCooldowns().isOnCooldown(Items.WOODEN_HOE)) {
            return InteractionResult.FAIL;
        }

        // 仅做击退与音效，不调用原版伤害扣血，避免绕过 SRE 死亡管线。
        victim.knockback(2.0F, sp.getX() - victim.getX(), sp.getZ() - victim.getZ());
        victim.hurtMarked = true;
        level.playSound(
                null,
                victim.getX(),
                victim.getY(),
                victim.getZ(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                SoundSource.PLAYERS,
                1.0F,
                1.0F);

        if (!sp.isCreative()) {
            mainHand.hurtAndBreak(
                    1,
                    sp,
                    hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        sp.getCooldowns().addCooldown(Items.WOODEN_HOE, 10);
        return InteractionResult.SUCCESS;
    }
}
