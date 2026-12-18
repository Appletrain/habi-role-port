package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.component.PortComponents;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModItems;

import java.awt.Color;
import java.util.List;
import java.util.function.Predicate;

/** 黑警 — 中立，开局左轮；黑警时刻由 CCA 触发。 */
public final class CorruptCopRole {
    public static final ResourceLocation ID = HabiRolePort.id("corrupt_cop");
    public static SRERole INSTANCE;

    private CorruptCopRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                ID,
                new Color(139, 0, 0).getRGB(),
                false,
                false,
                SRERole.MoodType.FAKE,
                TMMRoles.CIVILIAN.getMaxSprintTime() * 2, // 体力上限为原来的两倍
                false) {
            @Override
            public List<ItemStack> getDefaultItems() {
                return List.of(new ItemStack(TMMItems.REVOLVER));
            }

            @Override
            public List<ShopEntry> getShopEntries() {
                return PortShops.corruptCop();
            }

            @Override
            public Predicate<Item> cantPickupItem(Player player) {
                return item -> item == ModItems.HANDCUFFS;
            }

            @Override
            public InteractionResult onPickUpItem(Player player, ItemStack item) {
                if (item != null && item.is(ModItems.HANDCUFFS)) {
                    return InteractionResult.FAIL;
                }
                return InteractionResult.PASS;
            }
        }.setComponentKey(PortComponents.CORRUPT_COP)
                .setCanPickUpRevolver(true)
                .setCanSeeCoin(true)
                .setNeutrals(true)
                .setDefaultMax(1)
                .setDefaultEnableNeededPlayerCount(10));
    }
}
