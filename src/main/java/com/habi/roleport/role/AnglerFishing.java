package com.habi.roleport.role;

import com.habi.roleport.role.catalog.AnglerRole;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.agmas.noellesroles.init.ModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/** 钓鱼佬专属钓竿收杆逻辑：强校验对局/职业/存活，走 PortKnives 刀耐久与 hurtAndBreak 毁竿。 */
public final class AnglerFishing {
    private static final Logger LOGGER = LoggerFactory.getLogger("habi_role_port:angler");
    private static final String ANGLER_TAG = "angler_fishing_rod";

    static final List<Supplier<ItemStack>> WOODEN_POOL = List.of(
            () -> ModItems.NIGHT_VISION_GLASSES.getDefaultInstance(),
            byId("noellesroles", "sp_knife"),
            () -> ModItems.FIRE_AXE.getDefaultInstance(),
            () -> TMMItems.IRON_DOOR_KEY.getDefaultInstance(),
            () -> ModItems.MASTER_KEY_P.getDefaultInstance(),
            byId("starrailexpress", "drawing_board"),
            byId("noellesroles", "noell_paperclip"),
            () -> TMMItems.CROWBAR.getDefaultInstance(),
            () -> ModItems.BOXING_GLOVE.getDefaultInstance(),
            () -> ModItems.LOCK_ITEM.getDefaultInstance(),
            () -> ModItems.REINFORCEMENT.getDefaultInstance(),
            () -> ModItems.HEDINGHONG.getDefaultInstance(),
            () -> ModItems.ROPE.getDefaultInstance(),
            () -> ModItems.PASSBOOK.getDefaultInstance(),
            byId("noellesroles", "problem_set"));

    static final List<Supplier<ItemStack>> SILVER_POOL = List.of(
            () -> TMMItems.LOCKPICK.getDefaultInstance(),
            () -> ModItems.WREATH.getDefaultInstance(),
            () -> ModItems.SHORT_SHOTGUN.getDefaultInstance(),
            () -> TMMItems.DEFENSE_VIAL.getDefaultInstance(),
            byId("noellesroles", "mini_bagualu"),
            () -> ModItems.DIVING_BOOTS.getDefaultInstance(),
            byId("noellesroles", "danmuku"),
            byId("noellesroles", "delivery_box"),
            PortKnives::freshKnife,
            byId("noellesroles", "bucket_of_h2so4"));

    static final List<Supplier<ItemStack>> GOLDEN_POOL = List.of(
            byId("noellesroles", "scarlet_perception_sword"),
            () -> ModItems.NINJA_KNIFE.getDefaultInstance(),
            byId("noellesroles", "throwing_axe"),
            () -> TMMItems.NUNCHUCK.getDefaultInstance(),
            () -> TMMItems.REVOLVER.getDefaultInstance(),
            byId("noellesroles", "hallucination_bottle"));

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
            case "silver" -> pick(random, SILVER_POOL);
            case "golden" -> pick(random, GOLDEN_POOL);
            default -> pick(random, WOODEN_POOL);
        };
    }

    private static Supplier<ItemStack> byId(String namespace, String path) {
        return () -> {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(namespace, path);
            return BuiltInRegistries.ITEM.getOptional(id)
                    .map(Item::getDefaultInstance)
                    .orElseGet(() -> {
                        LOGGER.warn("[AnglerFishing] Missing registered loot item: {}", id);
                        return ItemStack.EMPTY;
                    });
        };
    }

    private static ItemStack pick(Random random, List<Supplier<ItemStack>> pool) {
        if (pool.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int start = random.nextInt(pool.size());
        for (int i = 0; i < pool.size(); i++) {
            ItemStack candidate = pool.get((start + i) % pool.size()).get();
            if (!candidate.isEmpty()) {
                return candidate.copy();
            }
        }
        return ItemStack.EMPTY;
    }
}
