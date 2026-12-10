package com.habi.roleport.mixin;

import com.habi.roleport.role.catalog.AnglerRole;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.agmas.noellesroles.init.FunnyItems;
import org.agmas.noellesroles.init.ModItems;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** 钓鱼佬专属钓竿收杆逻辑：强校验对局/职业/存活，走 PortKnives 刀耐久与 hurtAndBreak 毁竿。 */
@Mixin(value = FishingHook.class, priority = 1500)
public abstract class AnglerFishingMixin {
    @Shadow
    @Nullable
    public abstract Player getPlayerOwner();

    @Unique
    private static final String ANGLER_TAG = "angler_fishing_rod";

    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void habi$anglerRetrieve(ItemStack fishingRod, CallbackInfoReturnable<Integer> cir) {
        FishingHook hook = (FishingHook) (Object) this;
        Player owner = this.getPlayerOwner();
        if (!(owner instanceof ServerPlayer player)) {
            return;
        }
        String tier = getAnglerTier(fishingRod);
        if (tier == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null
                || !game.isRunning()
                || AnglerRole.INSTANCE == null
                || !game.isRole(player, AnglerRole.INSTANCE)
                || !GameUtils.isPlayerAliveAndSurvival(player)) {
            hook.discard();
            cir.setReturnValue(0);
            cir.cancel();
            return;
        }

        if (!hook.isInWater() || hook.tickCount < 40) {
            hook.discard();
            cir.setReturnValue(0);
            cir.cancel();
            return;
        }
        double biteProbability = Math.min(0.7, hook.tickCount / 600.0);
        long seed = player.level().getGameTime() + player.blockPosition().asLong() + hook.getId();
        Random random = new Random(seed);
        if (random.nextDouble() >= biteProbability) {
            hook.discard();
            cir.setReturnValue(0);
            cir.cancel();
            return;
        }
        ItemStack loot = randomLoot(tier, random);
        if (loot.isEmpty()) {
            hook.discard();
            cir.setReturnValue(0);
            cir.cancel();
            return;
        }
        if (!player.getInventory().add(loot.copy())) {
            player.drop(loot.copy(), false);
        }
        player.displayClientMessage(
                Component.translatable("message.habi_role_port.angler.caught", loot.getHoverName()), true);

        if (!player.getAbilities().instabuild) {
            EquipmentSlot slot = player.getOffhandItem() == fishingRod
                    ? EquipmentSlot.OFFHAND
                    : EquipmentSlot.MAINHAND;
            fishingRod.hurtAndBreak(1, player, slot);
        }
        hook.discard();
        cir.setReturnValue(1);
        cir.cancel();
    }

    @Unique
    private static String getAnglerTier(ItemStack rod) {
        CustomData data = rod.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        var tag = data.copyTag();
        if (!tag.contains(ANGLER_TAG)) {
            return null;
        }
        String v = tag.getString(ANGLER_TAG);
        return (v == null || v.isBlank()) ? "wooden" : v;
    }

    @Unique
    private static ItemStack randomLoot(String tier, Random random) {
        return switch (tier) {
            case "silver" -> pick(
                    random,
                    TMMItems.DEFENSE_VIAL.getDefaultInstance(),
                    FunnyItems.SHISIYE.getDefaultInstance(),
                    ModItems.HANDCUFFS.getDefaultInstance(),
                    ModItems.THROWING_AXE.getDefaultInstance(),
                    ModItems.RIOT_SHIELD.getDefaultInstance(),
                    ModItems.MINI_BAGUALU.getDefaultInstance(),
                    ModItems.LIGHTUP.getDefaultInstance());
            case "golden" -> pick(
                    random,
                    TMMItems.REVOLVER.getDefaultInstance(),
                    ModItems.BATON.getDefaultInstance(),
                    TMMItems.NUNCHUCK.getDefaultInstance(),
                    ModItems.DEFIBRILLATOR.getDefaultInstance(),
                    ModItems.HALLUCINATION_BOTTLE.getDefaultInstance());
            default -> pick(
                    random,
                    ModItems.NIGHT_VISION_GLASSES.getDefaultInstance(),
                    TMMItems.IRON_DOOR_KEY.getDefaultInstance(),
                    PortKnives.freshKnife(),
                    ModItems.FIRE_AXE.getDefaultInstance(),
                    TMMItems.CROWBAR.getDefaultInstance(),
                    TMMItems.LOCKPICK.getDefaultInstance(),
                    ModItems.PASSBOOK.getDefaultInstance(),
                    ModItems.DELIVERY_BOX.getDefaultInstance(),
                    ModItems.WREATH.getDefaultInstance(),
                    FunnyItems.PROBLEM_SET.getDefaultInstance(),
                    TMMItems.DRAWING_BOARD.getDefaultInstance(),
                    ModItems.BUCKET_OF_H2SO4.getDefaultInstance());
        };
    }

    @Unique
    private static ItemStack pick(Random random, ItemStack... items) {
        return items[random.nextInt(items.length)].copy();
    }
}
