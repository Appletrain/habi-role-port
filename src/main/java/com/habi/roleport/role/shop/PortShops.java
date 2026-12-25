package com.habi.roleport.role.shop;

import com.habitrain.core.api.item.BoundItemApi;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.component.corrupt_cop.CorruptCopPlayerComponent;
import com.habi.roleport.role.component.dreamer.DreamerPlayerComponent;
import com.habi.roleport.util.PortKnives;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.agmas.noellesroles.init.ModItems;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** Shared shop factories for ported roles. */
public final class PortShops {
    private static final String ANGLER_ROD_TAG = "angler_fishing_rod";

    private PortShops() {}

    public static ShopEntry blackout(int price) {
        return new ShopEntry(TMMItems.BLACKOUT.getDefaultInstance(), price, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(@NotNull Player player) {
                Boolean ok = InstantEffectShopItems.tryActivate(player, stack());
                return ok != null && ok;
            }
        };
    }

    public static ShopEntry psychoMode(int price) {
        return new ShopEntry(TMMItems.PSYCHO_MODE.getDefaultInstance(), price, ShopEntry.Type.WEAPON) {
            @Override
            public boolean canBuy(@NotNull Player player) {
                if (player.getCooldowns().isOnCooldown(TMMItems.PSYCHO_MODE)) {
                    return false;
                }
                return super.canBuy(player);
            }

            @Override
            public boolean onBuy(@NotNull Player player) {
                Boolean ok = InstantEffectShopItems.tryActivate(player, stack());
                return ok != null && ok;
            }
        };
    }

    public static List<ShopEntry> angler() {
        return List.of(
                anglerRodShopEntry("wooden", ChatFormatting.WHITE, 110),
                anglerRodShopEntry("silver", ChatFormatting.GRAY, 220),
                anglerRodShopEntry("golden", ChatFormatting.GOLD, 330));
    }

    private static ShopEntry anglerRodShopEntry(String tier, ChatFormatting color, int price) {
        ItemStack preview = createAnglerRodTemplate(tier, color);
        return new ShopEntry(preview, price, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(@NotNull Player player) {
                ItemStack rod = createAnglerRodTemplate(tier, color);
                applyLureEnchant(player.registryAccess(), rod);
                return io.wifi.starrailexpress.util.SREItemUtils.insertStackInFreeSlot(player, rod);
            }
        };
    }

    public static ItemStack createAnglerRodTemplate(String tier, ChatFormatting color) {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.set(DataComponents.MAX_DAMAGE, 1);
        rod.set(DataComponents.DAMAGE, 0);
        rod.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.fishing_rod." + tier).withStyle(color));

        var tag = CustomData.EMPTY.copyTag();
        tag.putString(ANGLER_ROD_TAG, tier);
        rod.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        List<Component> loreList = new ArrayList<>();
        loreList.add(Component.translatable("item.habi_role_port.fishing_rod.lore").withStyle(ChatFormatting.GRAY));
        loreList.add(Component.translatable("enchantment.minecraft.lure").append(" II").withStyle(ChatFormatting.AQUA));
        switch (tier) {
            case "wooden" -> loreList.add(
                    Component.translatable("item.habi_role_port.fishing_rod.lore.wooden").withStyle(ChatFormatting.DARK_GREEN));
            case "silver" -> loreList.add(
                    Component.translatable("item.habi_role_port.fishing_rod.lore.silver").withStyle(ChatFormatting.GRAY));
            case "golden" -> loreList.add(
                    Component.translatable("item.habi_role_port.fishing_rod.lore.golden").withStyle(ChatFormatting.GOLD));
            default -> {}
        }
        rod.set(DataComponents.LORE, new ItemLore(loreList));
        return rod;
    }

    public static boolean isAnglerFishingRod(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.FISHING_ROD)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(ANGLER_ROD_TAG);
    }

    public static void applyLureEnchant(HolderLookup.Provider registries, ItemStack rod) {
        if (registries == null || rod == null || rod.isEmpty()) {
            return;
        }
        try {
            var enchantmentRegistry = registries.lookupOrThrow(Registries.ENCHANTMENT);
            var lureHolder = enchantmentRegistry.getOrThrow(Enchantments.LURE);
            ItemEnchantments existing = rod.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(existing);
            mutable.set(lureHolder, 2);
            rod.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        } catch (RuntimeException e) {
            HabiRolePort.LOGGER.warn("[angler] failed to apply Lure II enchantment", e);
        }
    }

    public static List<ShopEntry> instantKiller() {
        return List.of(
                PortKnives.shopEntry(
                        130,
                        Component.translatable("item.habi_role_port.instant_killer.voodoo_knife")
                                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)),
                new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(), 30, ShopEntry.Type.TOOL),
                new ShopEntry(ModItems.FLASH_GRENADE.getDefaultInstance(), 50, ShopEntry.Type.WEAPON),
                new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), 75, ShopEntry.Type.TOOL),
                new ShopEntry(TMMItems.GRENADE.getDefaultInstance(), 330, ShopEntry.Type.WEAPON),
                blackout(200));
    }

    /** 梦者商店：随机护盾 50 金（一次）+ 清醒试剂 200 金 + 痊愈试剂 200 金。 */
    public static List<ShopEntry> dreamer() {
        ItemStack shield = Items.TOTEM_OF_UNDYING.getDefaultInstance();
        shield.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.dreamer.random_shield")
                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        shield.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.dreamer.random_shield.lore1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.dreamer.random_shield.lore2")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.dreamer.random_shield.lore3")
                                .withStyle(ChatFormatting.DARK_GRAY))));

        ShopEntry randomShield = new ShopEntry(shield, 50, ShopEntry.Type.TOOL) {
            @Override
            public boolean canBuy(@NotNull Player player) {
                if (!super.canBuy(player)) {
                    return false;
                }
                DreamerPlayerComponent comp = PortComponents.DREAMER.get(player);
                return comp != null && !comp.hasPurchasedRandomShield();
            }

            @Override
            public boolean onBuy(@NotNull Player player) {
                DreamerPlayerComponent comp = PortComponents.DREAMER.get(player);
                return comp != null && comp.purchaseRandomShield();
            }
        };
        return List.of(randomShield, clearMindedPotion(), healingReagent());
    }

    public static ShopEntry clearMindedPotion() {
        ItemStack potion = Items.POTION.getDefaultInstance();
        potion.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.clear_minded_potion")
                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        var tag = CustomData.EMPTY.copyTag();
        tag.putBoolean("habi_role_port_clear_minded_potion", true);
        potion.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        potion.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.clear_minded_potion.lore.other")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.clear_minded_potion.lore.dreamer")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.clear_minded_potion.lore.drop")
                                .withStyle(ChatFormatting.GRAY))));
        BoundItemApi.markPermanentBound(potion);
        return new ShopEntry(potion, 200, ShopEntry.Type.TOOL);
    }

    public static boolean isClearMindedPotion(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.POTION)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean("habi_role_port_clear_minded_potion");
    }

    public static final int DREAMER_HEALING_REAGENT_PRICE = 200;

    public static ShopEntry healingReagent() {
        ItemStack reagent = new ItemStack(Items.GLOWSTONE_DUST);
        reagent.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.healing_reagent")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        var tag = CustomData.EMPTY.copyTag();
        tag.putBoolean("habi_role_port_healing_reagent", true);
        reagent.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        reagent.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.healing_reagent.lore1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.healing_reagent.lore2")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.healing_reagent.lore3")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.healing_reagent.lore4")
                                .withStyle(ChatFormatting.DARK_GRAY),
                        Component.translatable("item.habi_role_port.healing_reagent.lore5")
                                .withStyle(ChatFormatting.GOLD))));
        return new ShopEntry(reagent, DREAMER_HEALING_REAGENT_PRICE, ShopEntry.Type.TOOL) {
            @Override
            public boolean canBuy(@NotNull Player player) {
                if (!super.canBuy(player)) {
                    return false;
                }
                DreamerPlayerComponent comp = PortComponents.DREAMER.get(player);
                return comp != null && !comp.getProtectedPlayersAlive().isEmpty();
            }

            @Override
            public boolean onBuy(@NotNull Player player) {
                DreamerPlayerComponent comp = PortComponents.DREAMER.get(player);
                if (comp == null) {
                    return false;
                }
                List<Player> protectedPlayers = comp.getProtectedPlayersAlive();
                if (protectedPlayers.isEmpty()) {
                    player.displayClientMessage(
                            Component.translatable("message.habi_role_port.dreamer.no_protected_player")
                                    .withStyle(ChatFormatting.RED),
                            true);
                    return false;
                }
                Player target = protectedPlayers.get(player.level().random.nextInt(protectedPlayers.size()));
                boolean success = comp.triggerProtect(target);
                if (success) {
                    player.displayClientMessage(
                            Component.translatable("message.habi_role_port.dreamer.healing_reagent_used")
                                    .withStyle(ChatFormatting.GREEN),
                            true);
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.habi_role_port.dreamer.healing_reagent_failed")
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
                return success;
            }
        };
    }

    public static final int CORRUPT_COP_HANDCUFFS_PRICE = 100;
    public static final int CORRUPT_COP_SUPPRESSOR_PRICE = 150;

    public static List<ShopEntry> corruptCop() {
        return List.of(
                new ShopEntry(ModItems.HANDCUFFS.getDefaultInstance(), CORRUPT_COP_HANDCUFFS_PRICE, ShopEntry.Type.TOOL),
                new ShopEntry(ModItems.MASTER_KEY_P.getDefaultInstance(), 20, ShopEntry.Type.TOOL),
                new ShopEntry(createSuppressorItem(), CORRUPT_COP_SUPPRESSOR_PRICE, ShopEntry.Type.TOOL) {
                    @Override
                    public boolean canBuy(@NotNull Player player) {
                        if (!super.canBuy(player)) {
                            return false;
                        }
                        CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(player);
                        return component != null && !component.isSuppressorOwned();
                    }

                    @Override
                    public boolean onBuy(@NotNull Player player) {
                        CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(player);
                        if (component == null || !component.purchaseSuppressor()) {
                            return false;
                        }
                        player.displayClientMessage(
                                Component.translatable("message.habi_role_port.corrupt_cop.suppressor_added")
                                        .withStyle(ChatFormatting.GREEN),
                                true);
                        return true;
                    }
                },
                new ShopEntry(createToggleSuppressorItem(), 0, ShopEntry.Type.TOOL) {
                    @Override
                    public boolean canBuy(@NotNull Player player) {
                        if (!super.canBuy(player)) {
                            return false;
                        }
                        CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(player);
                        return component != null && component.isSuppressorOwned();
                    }

                    @Override
                    public boolean onBuy(@NotNull Player player) {
                        CorruptCopPlayerComponent component = PortComponents.CORRUPT_COP.get(player);
                        if (component == null || !component.toggleSuppressor()) {
                            return false;
                        }
                        String msgKey = component.isSuppressorEquipped()
                                ? "message.habi_role_port.corrupt_cop.suppressor_equipped"
                                : "message.habi_role_port.corrupt_cop.suppressor_removed";
                        ChatFormatting color = component.isSuppressorEquipped()
                                ? ChatFormatting.GREEN
                                : ChatFormatting.YELLOW;
                        player.displayClientMessage(Component.translatable(msgKey).withStyle(color), true);
                        return true;
                    }
                });
    }

    public static List<ShopEntry> taotie() {
        return List.of(new ShopEntry(ModItems.MASTER_KEY_P.getDefaultInstance(), 20, ShopEntry.Type.TOOL));
    }

    public static List<ShopEntry> bloodServant() {
        ShopEntry onceKnife = new ShopEntry(TMMItems.KNIFE.getDefaultInstance(), 150, ShopEntry.Type.WEAPON) {
            @Override
            public boolean onBuy(@NotNull Player player) {
                ItemStack knife = TMMItems.KNIFE.getDefaultInstance();
                knife.set(DataComponents.MAX_DAMAGE, 1);
                knife.set(DataComponents.DAMAGE, 0);
                knife.set(
                        DataComponents.CUSTOM_NAME,
                        Component.translatable("item.habi_role_port.blood_servant.once_knife")
                                .withStyle(ChatFormatting.RED));
                return io.wifi.starrailexpress.util.SREItemUtils.insertStackInFreeSlot(player, knife);
            }
        };
        return List.of(
                onceKnife,
                new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), 100, ShopEntry.Type.TOOL));
    }

    private static ItemStack createSuppressorItem() {
        ItemStack suppressor = new ItemStack(Items.IRON_NUGGET);
        suppressor.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.corrupt_cop.suppressor")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
        suppressor.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.corrupt_cop.suppressor.lore1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.suppressor.lore2")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.suppressor.lore3")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.suppressor.lore4")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.suppressor.lore5")
                                .withStyle(ChatFormatting.GOLD))));
        return suppressor;
    }

    private static ItemStack createToggleSuppressorItem() {
        ItemStack remover = new ItemStack(Items.BARRIER);
        remover.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.corrupt_cop.remove_suppressor")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
        remover.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.corrupt_cop.remove_suppressor.lore1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.remove_suppressor.lore2")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.corrupt_cop.remove_suppressor.lore3")
                                .withStyle(ChatFormatting.GOLD))));
        return remover;
    }

    public static List<ShopEntry> kidnapper() {
        return List.of(
                PortKnives.shopEntry(105),
                new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), 80, ShopEntry.Type.TOOL),
                new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(), 35, ShopEntry.Type.TOOL),
                blackout(100),
                psychoMode(400),
                sedativeHandkerchief(),
                new ShopEntry(TMMItems.GRENADE.getDefaultInstance(), 330, ShopEntry.Type.WEAPON));
    }

    private static ShopEntry sedativeHandkerchief() {
        return new ShopEntry(sedativeHandkerchiefItem(), 120, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(@NotNull Player player) {
                return io.wifi.starrailexpress.util.SREItemUtils.insertStackInFreeSlot(
                        player, sedativeHandkerchiefItem());
            }
        };
    }

    private static ItemStack sedativeHandkerchiefItem() {
        ItemStack handkerchief = new ItemStack(Items.PAPER);
        handkerchief.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.habi_role_port.sedative_handkerchief")
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));

        var tag = CustomData.EMPTY.copyTag();
        tag.putBoolean("habi_role_port_sedative_handkerchief", true);
        handkerchief.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        handkerchief.set(
                DataComponents.LORE,
                new ItemLore(List.of(
                        Component.translatable("item.habi_role_port.sedative_handkerchief.lore1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.sedative_handkerchief.lore2")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.sedative_handkerchief.lore3")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.habi_role_port.sedative_handkerchief.lore4")
                                .withStyle(ChatFormatting.GOLD))));
        return handkerchief;
    }

    public static boolean isSedativeHandkerchief(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(Items.PAPER)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean("habi_role_port_sedative_handkerchief");
    }

    public static ItemStack createSedativeHandkerchief() {
        return sedativeHandkerchiefItem();
    }
}
