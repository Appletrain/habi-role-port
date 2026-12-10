package com.habi.roleport.role.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
 *   <li>{@code ShopEntryInstantEffectMixin} can force the same path for plain shop entries</li>
 * </ul>
 */
public final class InstantEffectShopItems {
    private static final Logger LOGGER = LoggerFactory.getLogger(InstantEffectShopItems.class);
    /** Fallback when SREConfig is not on the compile classpath / unavailable at runtime. */
    private static final int DEFAULT_MONITOR_BROKEN_SECONDS = 20;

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
        // Reflect SREConfig so we do not hard-depend on AutoConfig at compile time.
        try {
            Class<?> cfgClass = Class.forName("io.wifi.starrailexpress.SREConfig");
            Object cfg = cfgClass.getMethod("instance").invoke(null);
            Object seconds = cfgClass.getField("monitorBrokenDuration").get(cfg);
            if (seconds instanceof Number n) {
                return Math.max(1, n.intValue()) * 20;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("Failed to read SREConfig.monitorBrokenDuration, using fallback {}s", DEFAULT_MONITOR_BROKEN_SECONDS, e);
        }
        return DEFAULT_MONITOR_BROKEN_SECONDS * 20;
    }
}
