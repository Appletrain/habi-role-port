package com.habi.roleport.role.catalog;

import com.habi.roleport.role.PortRoles;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habi.roleport.HabiRolePort;
import com.habi.roleport.role.shop.PortShops;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;

import java.awt.Color;
import java.util.List;

/** 钓鱼佬 — 商店钓竿 + 开局木钓竿（在发放时一次性附加饵钓 II）。 */
public final class AnglerRole {
    public static final ResourceLocation ID = HabiRolePort.id("angler");
    public static SRERole INSTANCE;

    private AnglerRole() {}

    public static void register(RoleExtensionRegistrar registrar) {
        INSTANCE = PortRoles.add(registrar, new NormalRole(
                ID,
                new Color(135, 206, 250).getRGB(),
                true,
                false,
                SRERole.MoodType.REAL,
                TMMRoles.CIVILIAN.getMaxSprintTime(),
                false) {
            @Override
            public List<ItemStack> getDefaultItems() {
                return List.of(PortShops.createAnglerRodTemplate("wooden", ChatFormatting.WHITE));
            }

            @Override
            public List<ShopEntry> getShopEntries() {
                return PortShops.angler();
            }
        }.setCanSeeCoin(true).setDefaultMax(1));

        // 开局发放木钓竿后一次性附加 Lure II 附魔（替代 Player.tick 全背包轮询）。
        ModdedRoleAssigned.EVENT.register((player, role) -> {
            if (role.equals(INSTANCE)) {
                var inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack stack = inv.getItem(i);
                    if (PortShops.isAnglerFishingRod(stack)) {
                        PortShops.applyLureEnchant(player.registryAccess(), stack);
                    }
                }
            }
        });
    }
}
