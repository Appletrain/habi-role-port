package com.habi.roleport.role;

import com.habi.roleport.role.catalog.AnglerRole;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.agmas.noellesroles.init.FunnyItems;
import org.agmas.noellesroles.init.ModItems;

import java.util.Random;

/** 钓鱼佬专属钓竿收杆逻辑：强校验对局/职业/存活，走 PortKnives 刀耐久与 hurtAndBreak 毁竿。 */
public final class AnglerFishing {
    private static final String ANGLER_TAG = "angler_fishing_rod";

    private AnglerFishing() {}

    public static Integer retrieve(FishingHook hook, ItemStack fishingRod, int nibble) {
        Player owner = hook.getPlayerOwner();
        if (!(owner instanceof ServerPlayer player)) {
            return null;
        }
        String tier = getAnglerTier(fishingRod);
        if (tier == null) {
            return null;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null
                || !game.isRunning()
                || AnglerRole.INSTANCE == null
                || !game.isRole(player, AnglerRole.INSTANCE)
                || !PlayerParticipation.isActive(player)) {
            hook.discard();
            return 0;
        }

        if (!hook.isInWater() || nibble <= 0) {
            hook.discard();
            return 0;
        }
        long seed = player.level().getGameTime() + player.blockPosition().asLong() + hook.getId();
        Random random = new Random(seed);
        ItemStack loot = randomLoot(tier, random);
        if (loot.isEmpty()) {
            hook.discard();
            return 0;
        }
        if (!player.getInventory().add(loot.copy())) {
            player.drop(loot.copy(), false);
        }
        player.displayClientMessage(
                Component.translatable("message.habi_role_port.angler.caught", loot.getHoverName()), true);

        // FishingRodItem#use applies hurtAndBreak(returnValue, player, slot) automatically.
        hook.discard();
        return 1;
    }

    static boolean restrictedRod(ItemStack rod) {
        return getAnglerTier(rod) != null;
    }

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

    private static ItemStack randomLoot(String tier, Random random) {
        return switch (tier) {
            case "silver" -> pick(
                    random,
                    TMMItems.LOCKPICK.getDefaultInstance(),
                    TMMItems.CROWBAR.getDefaultInstance(),
                    ModItems.FIRE_AXE.getDefaultInstance(),
                    PortKnives.freshKnife(),
                    ModItems.DIVING_HELMET.getDefaultInstance(),
                    ModItems.DIVING_BOOTS.getDefaultInstance(),
                    ModItems.HEDINGHONG.getDefaultInstance(),
                    ModItems.HANDCUFFS.getDefaultInstance());
            case "golden" -> pick(
                    random,
                    TMMItems.DEFENSE_VIAL.getDefaultInstance(),
                    TMMItems.REVOLVER.getDefaultInstance(),
                    ModItems.DEFIBRILLATOR.getDefaultInstance(),
                    FunnyItems.SHISIYE.getDefaultInstance(),
                    ModItems.SHORT_SHOTGUN.getDefaultInstance());
            default -> pick(
                    random,
                    ModItems.NIGHT_VISION_GLASSES.getDefaultInstance(),
                    ModItems.MASTER_KEY_P.getDefaultInstance(),
                    ModItems.REINFORCEMENT.getDefaultInstance(),
                    ModItems.LOCK_ITEM.getDefaultInstance(),
                    ModItems.ROPE.getDefaultInstance(),
                    TMMItems.BODY_BAG.getDefaultInstance(),
                    TMMItems.IRON_DOOR_KEY.getDefaultInstance());
        };
    }

    private static ItemStack pick(Random random, ItemStack... items) {
        return items[random.nextInt(items.length)].copy();
    }
}
