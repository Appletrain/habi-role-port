package com.habi.roleport.util;

import io.wifi.starrailexpress.game.KillerKnifeDurability;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;

/**
 * 杀手刀耐久统一入口。
 * <p>
 * 新版宿主 {@link KillerKnifeDurability} 要求：
 * 1. 购入/发放时 {@link KillerKnifeDurability#applyFreshDurability} 打上 MAX_DAMAGE=3
 * 2. 命中成功后走 {@link KillerKnifeDurability#consumeOne}
 * 3. 商店不能直接用 plain {@code new ShopEntry(KNIFE)}，否则不会打标
 */
public final class PortKnives {
    private PortKnives() {}

    /** 一把已打耐久标记的普通刀（耐久模式开时 3 次；关时打标也无害）。 */
    public static ItemStack freshKnife() {
        ItemStack knife = TMMItems.KNIFE.getDefaultInstance();
        KillerKnifeDurability.applyFreshDurability(knife);
        return knife;
    }

    /** 改名后的耐久刀（瞬杀师之刃等）。 */
    public static ItemStack namedFreshKnife(Component name) {
        ItemStack knife = freshKnife();
        if (name != null) {
            knife.set(DataComponents.CUSTOM_NAME, name);
        }
        return knife;
    }

    /** 把耐久刀塞进玩家背包（满则掉落）。 */
    public static void giveFreshKnife(Player player) {
        ItemStack knife = freshKnife();
        if (!tryInsert(player, knife) && !player.getInventory().add(knife)) {
            player.drop(knife, false);
        }
    }

    public static void giveNamedFreshKnife(Player player, Component name) {
        ItemStack knife = namedFreshKnife(name);
        if (!tryInsert(player, knife) && !player.getInventory().add(knife)) {
            player.drop(knife, false);
        }
    }

    /**
     * 商店用：对齐 {@code KillerKnifeShopEntry}。
     * 耐久模式：优先刷新已耗尽刀；否则发新打标刀。
     * 非耐久：走默认 onBuy。
     */
    public static ShopEntry shopEntry(int price) {
        return shopEntry(price, null);
    }

    public static ShopEntry shopEntry(int price, Component customName) {
        ItemStack template = TMMItems.KNIFE.getDefaultInstance();
        if (customName != null) {
            template.set(DataComponents.CUSTOM_NAME, customName);
        }
        return new ShopEntry(template, price, ShopEntry.Type.WEAPON) {
            @Override
            public boolean onBuy(@NotNull Player player) {
                if (KillerKnifeDurability.isDurabilityModeEnabled(player.level())) {
                    if (KillerKnifeDurability.refreshDepletedKnives(player)) {
                        return true;
                    }
                    ItemStack knife = customName != null ? namedFreshKnife(customName) : freshKnife();
                    return tryInsert(player, knife);
                }
                // 非耐久模式：复制模板（可带名字）
                ItemStack copy = stack().copy();
                return tryInsert(player, copy);
            }
        };
    }

    /**
     * 成功出刀命中后扣 1 点耐久。
     *
     * @return true 若本次击杀后刀已耗尽
     */
    public static boolean consumeAfterHit(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        if (!KillerKnifeDurability.isDurabilityModeEnabled(player.level())) {
            return false;
        }
        if (!KillerKnifeDurability.isMarkedKnife(main)) {
            return false;
        }
        boolean broken = KillerKnifeDurability.consumeOne(main, player);
        if (broken) {
            player.displayClientMessage(
                    Component.translatable("message.sre.knife.broken").withStyle(ChatFormatting.DARK_RED),
                    true);
        }
        return broken;
    }

    /** 主手刀是否已耗尽（耐久模式）。 */
    public static boolean isMainHandDepleted(Player player) {
        if (player == null) {
            return false;
        }
        if (!KillerKnifeDurability.isDurabilityModeEnabled(player.level())) {
            return false;
        }
        return KillerKnifeDurability.isDepleted(player.getMainHandItem());
    }

    private static boolean tryInsert(Player player, ItemStack stack) {
        return RoleUtils.insertStackInFreeSlot(player, stack);
    }
}
