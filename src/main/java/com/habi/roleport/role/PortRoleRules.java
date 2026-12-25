package com.habi.roleport.role;

import com.habi.roleport.HabiRolePort;
import com.habi.roleport.modifier.PortModifiers;
import com.habi.roleport.role.catalog.CorruptCopRole;
import com.habi.roleport.role.catalog.InstantKillerRole;
import com.habi.roleport.role.catalog.VampireRole;
import com.habi.roleport.role.catalog.WerewolfRole;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.moon_duel.MoonDuelWorldComponent;
import com.habi.roleport.role.component.silencer.SilencedPlayerTracker;
import com.habi.roleport.role.component.taotie.SwallowedPlayerComponent;
import com.habi.roleport.role.shop.InstantEffectShopItems;
import com.habitrain.core.api.role.v3.EntitySoundSuppressionApi;
import com.habitrain.core.api.role.v3.MechanicIds;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.WorldInteractionRules;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.combat.ItemCooldownModifierApi;
import io.wifi.starrailexpress.contract.combat.WeaponCombatEvents;
import io.wifi.starrailexpress.contract.combat.WeaponUsePredicates;
import io.wifi.starrailexpress.contract.economy.EconomyEvents;
import io.wifi.starrailexpress.contract.role.RoleBehaviorEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

final class PortRoleRules {
    private PortRoleRules() {}

    static void register() {
        WeaponCombatEvents.BEFORE_GUN_FIRE.register(WeaponCombatEvents.PHASE_ROLE_MECHANIC,
                (ctx, current) -> suppressed(ctx.shooter()) ? current.withSuppressedAudioAndVisuals() : current);
        WeaponCombatEvents.AFTER_GUN_FIRED.register((ctx, applied, eliminated) -> {
            if (applied.suppressSound() && suppressed(ctx.shooter())) {
                ctx.shooter().displayClientMessage(Component.translatable("message.habi_role_port.corrupt_cop.suppressed_shot")
                        .withStyle(ChatFormatting.DARK_GRAY), true);
            }
        });
        WeaponUsePredicates.ALLOW_HANDCUFFS.register((user, stack) -> {
            if (user.isCreative() || !active(user, CorruptCopRole.INSTANCE)) return true;
            if (!user.level().isClientSide) user.displayClientMessage(
                    Component.translatable("message.habi_role_port.corrupt_cop.cannot_use_handcuffs")
                            .withStyle(ChatFormatting.RED), true);
            return false;
        });
        ItemCooldownModifierApi.MODIFY_COOLDOWN.register((player, item, ticks) ->
                item == TMMItems.CROWBAR && active(player, CorruptCopRole.INSTANCE) ? 10 * 20 : ticks);
        ItemCooldownModifierApi.MODIFY_CHARGE_DURATION.register((player, item, ticks) ->
                active(player, InstantKillerRole.INSTANCE) ? 5 : ticks);
        EconomyEvents.BEFORE_SHOP_PURCHASE.register((ctx, offer) -> {
            if (ctx.offer().getClass() != ShopEntry.class || !InstantEffectShopItems.isInstantEffect(offer.grantedStack())) {
                return offer;
            }
            EconomyEvents.CheckedEffect activate = () -> Boolean.TRUE.equals(
                    InstantEffectShopItems.tryActivate(ctx.buyer(), offer.grantedStack()));
            return new EconomyEvents.ShopPurchaseVerdict.AllowInstantEffect(
                    offer.finalPrice(), activate, offer.postPurchaseCooldownTicks());
        });
        RoleBehaviorEvents.KEEP_FAKE_BODY.register(PortModifiers::isConcussionDown);
        RoleBehaviorEvents.LOCK_INVENTORY.register(player -> {
            var state = PortComponents.VAMPIRE.peek(player);
            return state != null && state.isImmobilized();
        });
        RoleBehaviorEvents.BLOCK_SPECTATOR_TELEPORT.register(player -> PortComponents.isSwallowed(player)
                || PortModifiers.isPlayerPendingInsurgentRevive(player.getUUID()));
        WorldInteractionRules.registerDeathChannelOptOut(SwallowedPlayerComponent::isSwallowedById);
        RoleBehaviorEvents.REVOLVER_PICKUP.register((player, allowed) -> {
            if (!active(player, WerewolfRole.INSTANCE)) return allowed;
            var state = PortComponents.WEREWOLF.peek(player);
            return state != null && (state.hasEnhancedPerception() || state.canPickUpRevolver());
        });
        EntitySoundSuppressionApi.register((entity, sound) -> entity instanceof Player player
                && SilencedPlayerTracker.shouldSuppressEmittedSound(player));
        RoleBehaviorEvents.LOCK_ZERO_MOOD.register(SilencedPlayerTracker::isSilenced);
        RoleBehaviorEvents.MODIFY_MOOD.register((player, previous, requested) ->
                SilencedPlayerTracker.isSilenced(player) ? silencedMood(previous, requested) : requested);
        registerMoonDuel();
    }

    static float silencedMood(float previous, float requested) {
        return requested >= previous ? 0.0F : Math.max(0.0F, previous - (previous - requested) * 2.0F);
    }

    private static void registerMoonDuel() {
        MechanicIds.registerDynamicImmunity(HabiRolePort.id("moon_duel_handcuffs"), (target, mechanic) -> {
            if (!MechanicIds.HANDCUFFS.equals(mechanic) || !active(target, VampireRole.INSTANCE)) return false;
            var duel = MoonDuelWorldComponent.get(target.level());
            return duel != null && duel.isMoonDuelActive() && duel.isDuelist(target.getUUID());
        });
        RoleBehaviorEvents.HANDCUFF_IMMUNITY.register((target, user) -> {
            if (!immune(target)) return false;
            if (user != null && !target.level().isClientSide) {
                user.displayClientMessage(Component.translatable("message.habi_role_port.vampire.handcuff_immune_user")
                        .withStyle(ChatFormatting.RED), true);
                target.displayClientMessage(Component.translatable("message.habi_role_port.vampire.handcuff_immune_self")
                        .withStyle(ChatFormatting.GOLD), true);
            }
            return true;
        });
        RoleBehaviorEvents.BLOCK_EFFECT.register((player, effect) ->
                (effect.getEffect().is(MobEffects.MOVEMENT_SLOWDOWN) || effect.getEffect().is(MobEffects.DIG_SLOWDOWN))
                        && active(player, VampireRole.INSTANCE) && immune(player));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof Player victim)) return true;
            var duel = MoonDuelWorldComponent.get(victim.level());
            return duel == null || duel.allowDamageBetween(victim, source.getEntity() instanceof Player p ? p : null);
        });
    }

    private static boolean immune(Player target) {
        var game = SREGameWorldComponent.KEY.getNullable(target.level());
        var role = game == null ? null : game.getRole(target);
        return role != null && MechanicIds.isImmune(target, role.identifier(), MechanicIds.HANDCUFFS);
    }

    private static boolean active(Player player, SRERole role) {
        if (player == null || role == null) return false;
        var game = SREGameWorldComponent.KEY.getNullable(player.level());
        return game != null && game.isRunning() && game.isRole(player, role);
    }

    private static boolean suppressed(Player player) {
        if (!active(player, CorruptCopRole.INSTANCE) || !PlayerParticipation.isActive(player)) return false;
        var state = PortComponents.CORRUPT_COP.peek(player);
        return state != null && state.isSuppressorActive();
    }
}
