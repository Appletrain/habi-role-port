package com.habi.roleport.role.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Shop entries that must activate on purchase instead of entering inventory.
 *
 * <p>Official default shop ({@code ShopContent}) overrides {@code onBuy} for these.
 * Custom role shops that forget the override fall back to
 * {@code ShopEntry.onBuy → insertStackInFreeSlot}, which hands the player a usable
 * item (blackout / monitor) or a useless placeholder (psycho).
 *
 * <p>Central list + activation so:
 * <ul>
 *   <li>{@link PortShops} factories stay correct</li>
 *   <li>{@code PortRoleRules} can force the same path for plain shop entries</li>
 * </ul>
 */
public final class InstantEffectShopItems {
    private InstantEffectShopItems() {}

    public static boolean isInstantEffect(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return isInstantEffect(stack.getItem());
    }

    public static boolean isInstantEffect(@Nullable Item item) {
        if (item == null) {
            return false;
        }
        return item == TMMItems.BLACKOUT
                || item == TMMItems.PSYCHO_MODE
                || item == TMMItems.MONITOR_BROKEN;
    }

    /**
     * If {@code stack} is an instant-effect shop item, activate it and return success.
     * Otherwise return {@code null} so the caller can fall through to normal {@code onBuy}.
     */
    @Nullable
    public static Boolean tryActivate(@Nullable Player player, @Nullable ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item == TMMItems.BLACKOUT) {
            return SREPlayerShopComponent.useBlackout(player);
        }
        if (item == TMMItems.PSYCHO_MODE) {
            if (player.getCooldowns().isOnCooldown(TMMItems.PSYCHO_MODE)) {
                return false;
            }
            return SREPlayerShopComponent.usePsychoMode(player);
        }
        if (item == TMMItems.MONITOR_BROKEN) {
            return SREPlayerShopComponent.useMonitorBroken(player, monitorBrokenDurationTicks());
        }
        return null;
    }

    private static int monitorBrokenDurationTicks() {
        return Math.max(1, io.wifi.starrailexpress.SREConfig.instance().monitorBrokenDuration) * 20;
    }
}
